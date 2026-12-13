package com.example.photoeditor.model

import android.graphics.Bitmap
import android.net.Uri

enum class EditorTool(val title: String) {
    CROP("Обрізання"),
    ROTATE("Поворот"),
    LIGHT("Світло"),
    SHARPNESS("Різкість"),
    FILTERS("Фільтри")
}

enum class CropRatio(val title: String, val ratio: Float?) {
    FREE("Довільно", null),
    SQUARE("1:1", 1f),
    FOUR_FIVE("4:5", 4f / 5f),
    THREE_TWO("3:2", 3f / 2f),
    SIXTEEN_NINE("16:9", 16f / 9f)
}

enum class PhotoFilter(val title: String) {
    NONE("Оригінал"),
    GRAYSCALE("Ч/Б"),
    SEPIA("Сепія"),
    WARM("Теплий"),
    COOL("Холодний")
}

data class CropBounds(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
)

sealed interface GeometryOperation {
    data class Crop(val bounds: CropBounds) : GeometryOperation
    data class Rotate(val degrees: Float) : GeometryOperation
    data class Mirror(
        val horizontal: Boolean,
        val vertical: Boolean
    ) : GeometryOperation
}

data class EditorUiState(
    val sourceUri: Uri? = null,
    val bitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,

    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,

    val activeTool: EditorTool = EditorTool.LIGHT,

    val geometryOperations: List<GeometryOperation> = emptyList(),
    val cropRatio: CropRatio = CropRatio.FREE,
    val cropBounds: CropBounds = CropBounds(),

    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val sharpness: Float = 0f,

    val filter: PhotoFilter = PhotoFilter.NONE,
    val filterIntensity: Float = 1f,

    val isComparing: Boolean = false,
    val hasUnsavedChanges: Boolean = false,

    val canUndo: Boolean = false,
    val canRedo: Boolean = false,

    val savePreviewBitmap: Bitmap? = null,
    val showSavePreview: Boolean = false,
    val showSaveSuccess: Boolean = false,
    val savedUri: Uri? = null
)

data class EditSnapshot(
    val geometryOperations: List<GeometryOperation>,
    val cropRatio: CropRatio,
    val cropBounds: CropBounds,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val sharpness: Float,
    val filter: PhotoFilter,
    val filterIntensity: Float
)

fun EditorUiState.toSnapshot() = EditSnapshot(
    geometryOperations = geometryOperations.toList(),
    cropRatio = cropRatio,
    cropBounds = cropBounds,
    brightness = brightness,
    contrast = contrast,
    saturation = saturation,
    sharpness = sharpness,
    filter = filter,
    filterIntensity = filterIntensity
)

fun EditorUiState.applySnapshot(snapshot: EditSnapshot) = copy(
    geometryOperations = snapshot.geometryOperations.toList(),
    cropRatio = snapshot.cropRatio,
    cropBounds = snapshot.cropBounds,
    brightness = snapshot.brightness,
    contrast = snapshot.contrast,
    saturation = snapshot.saturation,
    sharpness = snapshot.sharpness,
    filter = snapshot.filter,
    filterIntensity = snapshot.filterIntensity
)
