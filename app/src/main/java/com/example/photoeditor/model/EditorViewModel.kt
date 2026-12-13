package com.example.photoeditor.model

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.photoeditor.data.PhotoRepository
import com.example.photoeditor.editor.ImageProcessor
import com.example.photoeditor.editor.PreviewRenderer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

class EditorViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = PhotoRepository(app)
    private val editHistory = EditHistory()

    private var baselineSnapshot: EditSnapshot? = null
    private var previewJob: Job? = null
    private var activeGestureSnapshot: EditSnapshot? = null

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    fun loadPhoto(uri: Uri) {
        if (_state.value.sourceUri == uri && _state.value.bitmap != null) return

        previewJob?.cancel()

        viewModelScope.launch {
            _state.update {
                it.copy(
                    sourceUri = uri,
                    bitmap = null,
                    previewBitmap = null,
                    isLoading = true,
                    error = null,
                    hasUnsavedChanges = false,
                    showSavePreview = false,
                    showSaveSuccess = false,
                    savedUri = null
                )
            }

            try {
                val bitmap = withContext(Dispatchers.IO) {
                    decodeBitmap(uri)
                }

                // prevent old req over/replacin
                if (_state.value.sourceUri != uri) {
                    bitmap.recycle()
                    return@launch
                }

                editHistory.clear()
                activeGestureSnapshot = null

                val initialState = EditorUiState(
                    sourceUri = uri,
                    bitmap = bitmap
                )

                baselineSnapshot = initialState.toSnapshot()
                _state.value = initialState
                refreshPreview()

            } catch (e: Exception) {
                if (_state.value.sourceUri == uri) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = "Не вдалося відкрити фотографію: " +
                                    (e.message ?: e.javaClass.simpleName)
                        )
                    }
                }
            }
        }
    }

    // continuous = true означає, що зміни є частиною
    private fun updateEdit(
        continuous: Boolean = false,
        transform: (EditorUiState) -> EditorUiState
    ) {
        val before = _state.value
        val after = transform(before)

        if (before.toSnapshot() == after.toSnapshot()) return

        if (continuous) {
            if (activeGestureSnapshot == null) {
                editHistory.record(before.toSnapshot())
                activeGestureSnapshot = before.toSnapshot()
            }
        } else {
            activeGestureSnapshot = null
            editHistory.record(before.toSnapshot())
        }

        _state.value = after.copy(
            hasUnsavedChanges = after.toSnapshot() != baselineSnapshot,
            canUndo = editHistory.canUndo(),
            canRedo = editHistory.canRedo(),
            showSavePreview = false,
            savePreviewBitmap = null
        )

        refreshPreview()
    }

    //finish edit (no over)
    fun finishContinuousEdit() {
        activeGestureSnapshot = null
    }

    // preview
    private fun refreshPreview() {
        val snapshot = _state.value
        if (snapshot.bitmap == null) return

        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            // delay
            delay(80.milliseconds)

            try {
                val preview = withContext(Dispatchers.Default) {
                    PreviewRenderer.render(snapshot)
                }

                val current = _state.value
                val stillCurrent =
                    current.sourceUri == snapshot.sourceUri &&
                            current.toSnapshot() == snapshot.toSnapshot() &&
                            current.activeTool == snapshot.activeTool

                if (stillCurrent) {
                    _state.update { it.copy(previewBitmap = preview) }
                } else {
                    preview.recycle()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(error = "Помилка попереднього перегляду: ${e.message}")
                }
            }
        }
    }

    // from uri bitmap gen
    private fun decodeBitmap(uri: Uri): Bitmap {
        val resolver = getApplication<Application>().contentResolver
        val maxDimension = 3072

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                if (width <= 0 || height <= 0) {
                    throw IOException("Некоректний розмір фотографії")
                }

                val scale = min(
                    1.0,
                    maxDimension.toDouble() / maxOf(width, height)
                )

                decoder.setTargetSize(
                    (width * scale).roundToInt().coerceAtLeast(1),
                    (height * scale).roundToInt().coerceAtLeast(1)
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }


        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: throw IOException("Не вдалося відкрити файл")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Файл не є підтримуваним зображенням")
        }
        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > maxDimension ||
            bounds.outHeight / sampleSize > maxDimension
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        return resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw IOException("Не вдалося декодувати фотографію")
    }

    fun selectTool(tool: EditorTool) {
        val before = _state.value
        if (before.activeTool == tool) return

        activeGestureSnapshot = null

        var operations = before.geometryOperations

        if (before.activeTool == EditorTool.CROP &&
            before.cropBounds != CropBounds()
        ) {
            operations = operations + GeometryOperation.Crop(before.cropBounds)
        }

        val next = before.copy(
            geometryOperations = operations,
            activeTool = tool,
            cropRatio = CropRatio.FREE,
            cropBounds = CropBounds()
        )

        _state.value = next.copy(
            hasUnsavedChanges = next.toSnapshot() != baselineSnapshot,
            canUndo = editHistory.canUndo(),
            canRedo = editHistory.canRedo(),
            showSavePreview = false,
            savePreviewBitmap = null
        )

        refreshPreview()
    }

    // SETTINGS (LIGHT) !!!

    fun setBrightness(value: Float) {
        updateEdit(continuous = true) {
            it.copy(brightness = value.coerceIn(-100f, 100f))
        }
    }

    fun setContrast(value: Float) {
        updateEdit(continuous = true) {
            it.copy(contrast = value.coerceIn(0.5f, 1.8f))
        }
    }

    fun setSaturation(value: Float) {
        updateEdit(continuous = true) {
            it.copy(saturation = value.coerceIn(0f, 2f))
        }
    }

    fun setSharpness(value: Float) {
        updateEdit(continuous = true) {
            it.copy(sharpness = value.coerceIn(0f, 1.5f))
        }
    }

    // FILTERS ! !!

    fun setFilter(filter: PhotoFilter) {
        updateEdit {
            it.copy(filter = filter)
        }
    }

    fun setFilterIntensity(value: Float) {
        updateEdit(continuous = true) {
            it.copy(filterIntensity = value.coerceIn(0f, 1f))
        }
    }

    // crop
    private fun defaultCropBounds(
        state: EditorUiState,
        targetRatio: Float?
    ): CropBounds {
        if (targetRatio == null || state.bitmap == null) {
            return state.cropBounds
        }

        val (imageWidth, imageHeight) =
            ImageProcessor.dimensionsAfterOperations(state)

        if (imageWidth <= 0f || imageHeight <= 0f) {
            return state.cropBounds
        }
        val current = state.cropBounds
        val centerX = (current.left + current.right) / 2f
        val centerY = (current.top + current.bottom) / 2f
        val currentWidth = (current.right - current.left).coerceAtLeast(0.01f)
        val currentHeight = (current.bottom - current.top).coerceAtLeast(0.01f)
        val normalizedTargetRatio = targetRatio * imageHeight / imageWidth

        var newWidth = currentWidth
        var newHeight = currentHeight

        if (currentWidth / currentHeight > normalizedTargetRatio) {
            newHeight = currentWidth / normalizedTargetRatio
        } else {
            newWidth = currentHeight * normalizedTargetRatio
        }
        val maxWidth = (2f * min(centerX, 1f - centerX)).coerceAtLeast(0.01f)
        val maxHeight = (2f * min(centerY, 1f - centerY)).coerceAtLeast(0.01f)
        val scale = min(
            1f,
            min(maxWidth / newWidth, maxHeight / newHeight)
        )

        newWidth *= scale
        newHeight *= scale

        return CropBounds(
            left = (centerX - newWidth / 2f).coerceAtLeast(0f),
            top = (centerY - newHeight / 2f).coerceAtLeast(0f),
            right = (centerX + newWidth / 2f).coerceAtMost(1f),
            bottom = (centerY + newHeight / 2f).coerceAtMost(1f)
        )
    }

    private fun boundsForRatio(
        state: EditorUiState,
        targetRatio: Float?
    ): CropBounds {

        if (targetRatio == null || state.bitmap == null) {
            return state.cropBounds
        }

        val (imageWidth, imageHeight) =
            ImageProcessor.dimensionsAfterOperations(state)

        if (imageWidth <= 0f || imageHeight <= 0f) {
            return state.cropBounds
        }
        val current = state.cropBounds
        val centerX = (current.left + current.right) / 2f
        val centerY = (current.top + current.bottom) / 2f
        val currentWidth =
            (current.right - current.left).coerceAtLeast(0.01f)
        val currentHeight =
            (current.bottom - current.top).coerceAtLeast(0.01f)
        val normalizedTargetRatio =
            targetRatio * imageHeight / imageWidth
        var newWidth = currentWidth
        var newHeight = currentHeight
        if (currentWidth / currentHeight > normalizedTargetRatio) {
            newHeight = currentWidth / normalizedTargetRatio
        } else {
            newWidth = currentHeight * normalizedTargetRatio
        }
        val maxWidth = (
                2f * minOf(centerX, 1f - centerX)
                ).coerceAtLeast(0.01f)

        val maxHeight = (
                2f * minOf(centerY, 1f - centerY)
                ).coerceAtLeast(0.01f)

        val scale = minOf(
            1f,
            maxWidth / newWidth,
            maxHeight / newHeight
        )

        newWidth *= scale
        newHeight *= scale

        return CropBounds(
            left = centerX - newWidth / 2f,
            top = centerY - newHeight / 2f,
            right = centerX + newWidth / 2f,
            bottom = centerY + newHeight / 2f
        )
    }

    fun setCropRatio(ratio: CropRatio) {
        updateEdit {
            it.copy(
                cropRatio = ratio,
                cropBounds = boundsForRatio(it, ratio.ratio)
            )
        }
    }

    fun setCropBounds(bounds: CropBounds) {
        val normalized = CropBounds(
            left = bounds.left.coerceIn(0f, 0.99f),
            top = bounds.top.coerceIn(0f, 0.99f),
            right = bounds.right.coerceIn(0.01f, 1f),
            bottom = bounds.bottom.coerceIn(0.01f, 1f)
        )

        if (
            normalized.right - normalized.left < 0.05f ||
            normalized.bottom - normalized.top < 0.05f
        ) return

        updateEdit(continuous = true) {
            it.copy(cropBounds = normalized)
        }
    }

    fun resetCropSelection() {
        updateEdit {
            it.copy(
                cropRatio = CropRatio.FREE,
                cropBounds = CropBounds()
            )
        }
        finishContinuousEdit()
    }

    fun rotateRight() {
        updateEdit {
            it.copy(
                geometryOperations = it.geometryOperations +
                        GeometryOperation.Rotate(90f)
            )
        }
    }

    fun rotateLeft() {
        updateEdit {
            it.copy(
                geometryOperations = it.geometryOperations +
                        GeometryOperation.Rotate(-90f)
            )
        }
    }

    fun toggleMirrorHorizontal() {
        updateEdit {
            it.copy(
                geometryOperations = it.geometryOperations +
                        GeometryOperation.Mirror(
                            horizontal = true,
                            vertical = false
                        )
            )
        }
    }

    fun toggleMirrorVertical() {
        updateEdit {
            it.copy(
                geometryOperations = it.geometryOperations +
                        GeometryOperation.Mirror(
                            horizontal = false,
                            vertical = true
                        )
            )
        }
    }

    fun setComparing(value: Boolean) {
        _state.update { it.copy(isComparing = value) }
    }

    fun undo() {
        activeGestureSnapshot = null
        val current = _state.value
        val previous = editHistory.undo(current.toSnapshot()) ?: return
        val updated = current.applySnapshot(previous)
        _state.value = updated.copy(
            hasUnsavedChanges = previous != baselineSnapshot,
            canUndo = editHistory.canUndo(),
            canRedo = editHistory.canRedo(),
            showSavePreview = false,
            savePreviewBitmap = null
        )

        refreshPreview()
    }

    fun redo() {
        activeGestureSnapshot = null

        val current = _state.value
        val next = editHistory.redo(current.toSnapshot()) ?: return
        val updated = current.applySnapshot(next)

        _state.value = updated.copy(
            hasUnsavedChanges = next != baselineSnapshot,
            canUndo = editHistory.canUndo(),
            canRedo = editHistory.canRedo(),
            showSavePreview = false,
            savePreviewBitmap = null
        )

        refreshPreview()
    }

    // !!! RESET EVERYTHING !!!
    fun resetEdits() {
        updateEdit {
            it.copy(
                geometryOperations = emptyList(),
                cropRatio = CropRatio.FREE,
                cropBounds = CropBounds(),
                brightness = 0f,
                contrast = 1f,
                saturation = 1f,
                sharpness = 0f,
                filter = PhotoFilter.NONE,
                filterIntensity = 1f
            )
        }
    }

    fun discardEdits() {
        val current = _state.value
        val baseline = baselineSnapshot ?: return

        activeGestureSnapshot = null
        editHistory.clear()

        val restored = current.applySnapshot(baseline)

        _state.value = restored.copy(
            hasUnsavedChanges = false,
            canUndo = false,
            canRedo = false,
            isComparing = false,
            showSavePreview = false,
            showSaveSuccess = false,
            savePreviewBitmap = null,
            savedUri = null
        )

        refreshPreview()
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }


    // prepare save preview
    suspend fun prepareSavePreview(): Result<Unit> {
        val snapshot = _state.value

        return try {
            _state.update { it.copy(isSaving = true) }

            val preview = withContext(Dispatchers.Default) {
                ImageProcessor.render(
                    state = snapshot,
                    maxDimension = 1800,
                    applyCrop = true
                )
            }

            if (_state.value.toSnapshot() != snapshot.toSnapshot()) {
                preview.recycle()
                _state.update { it.copy(isSaving = false) }
                return Result.failure(
                    IllegalStateException("Налаштування змінилися. Спробуйте ще раз.")
                )
            }

            _state.update {
                it.copy(
                    isSaving = false,
                    savePreviewBitmap = preview,
                    showSavePreview = true
                )
            }

            Result.success(Unit)
        } catch (e: Exception) {
            _state.update { it.copy(isSaving = false) }
            Result.failure(e)
        }
    }

    // return from preview (restore)
    fun cancelSavePreview() {
        _state.update {
            it.copy(
                showSavePreview = false,
                savePreviewBitmap = null
            )
        }
    }

    // save final
    suspend fun confirmSave(): Result<Uri> {
        val snapshot = _state.value

        return try {
            _state.update { it.copy(isSaving = true) }

            val rendered = withContext(Dispatchers.Default) {
                ImageProcessor.render(
                    state = snapshot,
                    maxDimension = null,
                    applyCrop = true
                )
            }

            val uri = try {
                withContext(Dispatchers.IO) {
                    repository.saveEditedBitmap(rendered)
                }
            } finally {
                rendered.recycle()
            }

            baselineSnapshot = snapshot.toSnapshot()
            editHistory.clear()
            activeGestureSnapshot = null

            _state.update {
                it.copy(
                    isSaving = false,
                    showSavePreview = false,
                    savePreviewBitmap = null,
                    showSaveSuccess = true,
                    savedUri = uri,
                    hasUnsavedChanges = false,
                    canUndo = false,
                    canRedo = false
                )
            }

            Result.success(uri)

        } catch (e: Exception) {
            _state.update { it.copy(isSaving = false) }
            Result.failure(e)
        }
    }

    // that one button that triggers when u edit the phot n save and decide to continue
    fun continueEditing() {
        _state.update { it.copy(showSaveSuccess = false) }
    }
}
