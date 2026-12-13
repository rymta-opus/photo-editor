package com.example.photoeditor.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.photoeditor.editor.ImageProcessor
import com.example.photoeditor.model.CropRatio
import com.example.photoeditor.model.EditorTool
import com.example.photoeditor.model.EditorUiState
import com.example.photoeditor.model.EditorViewModel
import com.example.photoeditor.model.PhotoFilter
import com.example.photoeditor.model.PhotoViewModel
import com.example.photoeditor.ui.theme.screens.CropOverlay
import com.example.photoeditor.ui.theme.screens.SavePreviewScreen
import com.example.photoeditor.ui.theme.screens.SaveSuccessScreen
import kotlinx.coroutines.launch

private val EditorBackground = Color(0xFF17191E)
private val EditorAccent = Color(0xFFA6CDFF)
private val EditorButton = Color(0xFF283A55)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    photoViewModel: PhotoViewModel,
    editorViewModel: EditorViewModel,
    onBack: () -> Unit,
    onOpenGallery: () -> Unit
) {
    val photos by photoViewModel.photos.collectAsState()
    val selectedPhoto by photoViewModel.selected.collectAsState()
    val state by editorViewModel.state.collectAsState()

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showExitDialog by remember { mutableStateOf(false) }

    fun requestExit() {
        if (state.hasUnsavedChanges) {
            showExitDialog = true
        } else {
            onBack()
        }
    }

    LaunchedEffect(selectedPhoto?.uri) {
        selectedPhoto?.uri?.let(editorViewModel::loadPhoto)
    }

    // errs
    LaunchedEffect(state.error) {
        state.error?.let { message ->
            snackbar.showSnackbar(message)
            editorViewModel.clearError()
        }
    }

    // <- back arrow
    BackHandler {
        when {
            showExitDialog -> showExitDialog = false
            state.showSaveSuccess -> editorViewModel.continueEditing()
            state.showSavePreview -> editorViewModel.cancelSavePreview()
            state.hasUnsavedChanges -> showExitDialog = true
            else -> onBack()
        }
    }

    if (state.showSaveSuccess) {
        SaveSuccessScreen(
            savedUri = state.savedUri,
            onGallery = onOpenGallery,
            onContinue = editorViewModel::continueEditing
        )
        return
    }

    if (state.showSavePreview) {
        SavePreviewScreen(
            bitmap = state.savePreviewBitmap,
            isSaving = state.isSaving,
            onBack = editorViewModel::cancelSavePreview,
            onConfirm = {
                scope.launch {
                    editorViewModel.confirmSave()
                        .onSuccess {
                            photoViewModel.loadPhotos()
                        }
                        .onFailure { error ->
                            Toast.makeText(
                                context,
                                error.message ?: "Помилка збереження",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                }
            }
        )
        return
    }

    Scaffold(
        containerColor = EditorBackground,
        snackbarHost = { SnackbarHost(hostState = snackbar) }
    ) { padding ->

        if (selectedPhoto == null) {

            // pic sleection
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(EditorBackground)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Виберіть фотографію",
                        color = Color.White,
                        fontSize = 20.sp
                    )
                }

                if (photos.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Фотографій поки немає.\nСпочатку зробіть фото або додайте його до галереї.",
                            color = Color.White
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(photos, key = { it.id }) { photo ->
                            AsyncImage(
                                model = photo.uri,
                                contentDescription = photo.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { photoViewModel.select(photo) }
                            )
                        }
                    }
                }
            }
        } else {

            // editor part
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(EditorBackground)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 3.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactActionButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        description = "Назад",
                        enabled = true,
                        onClick = ::requestExit
                    )
                    CompactActionButton(
                        icon = Icons.AutoMirrored.Filled.Undo,
                        description = "Скасувати",
                        enabled = state.canUndo,
                        onClick = editorViewModel::undo
                    )
                    CompactActionButton(
                        icon = Icons.AutoMirrored.Filled.Redo,
                        description = "Повторити",
                        enabled = state.canRedo,
                        onClick = editorViewModel::redo
                    )
                    CompactActionButton(
                        icon = Icons.Default.Compare,
                        description = "Порівняти з оригіналом",
                        enabled = state.bitmap != null,
                        tint = if (state.isComparing) EditorAccent else Color.White,
                        onClick = {
                            editorViewModel.setComparing(!state.isComparing)
                        }
                    )
                    CompactActionButton(
                        icon = Icons.Default.Refresh,
                        description = "Скинути",
                        enabled = state.bitmap != null,
                        onClick = editorViewModel::resetEdits
                    )

                    Spacer(Modifier.weight(1f))

                    // SAVEE THE WORLD!!!
                    Button(
                        onClick = {
                            scope.launch {
                                editorViewModel.prepareSavePreview()
                                    .onFailure { error ->
                                        Toast.makeText(
                                            context,
                                            error.message ?: "Не вдалося підготувати фото",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                            }
                        },
                        enabled = state.bitmap != null && !state.isSaving,
                        contentPadding = PaddingValues(
                            horizontal = 9.dp,
                            vertical = 7.dp
                        ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EditorButton
                        )
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(17.dp),
                                color = EditorAccent,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                                tint = Color.White
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Зберегти", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        state.isLoading -> {
                            CircularProgressIndicator(color = EditorAccent)
                        }

                        state.bitmap != null -> {
                            val originalBitmap = state.bitmap!!
                            val displayBitmap = when {
                                state.isComparing -> originalBitmap
                                state.previewBitmap != null -> state.previewBitmap!!
                                else -> originalBitmap
                            }

                            val imageRatio = (
                                    displayBitmap.width.toFloat() /
                                            displayBitmap.height.toFloat()
                                    ).coerceIn(0.1f, 10f)

                            val availableRatio = if (maxHeight.value > 0f) {
                                maxWidth / maxHeight
                            } else {
                                imageRatio
                            }

                            val imageWidth = if (availableRatio > imageRatio) {
                                maxHeight * imageRatio
                            } else {
                                maxWidth
                            }
                            val imageHeight = if (availableRatio > imageRatio) {
                                maxHeight
                            } else {
                                maxWidth / imageRatio
                            }

                            Box(
                                modifier = Modifier
                                    .width(imageWidth)
                                    .height(imageHeight)
                                    .align(Alignment.Center)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF282C35))
                            ) {
                                Image(
                                    bitmap = displayBitmap.asImageBitmap(),
                                    contentDescription = "Попередній перегляд",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // frame
                                if (
                                    state.activeTool == EditorTool.CROP &&
                                    !state.isComparing
                                ) {
                                    CropOverlay(
                                        bounds = state.cropBounds,
                                        ratio = state.cropRatio.ratio,
                                        imageAspectRatio = imageRatio,
                                        onBoundsChange = editorViewModel::setCropBounds,
                                        onDragFinished = editorViewModel::finishContinuousEdit
                                    )
                                }

                                // orign mark
                                if (state.isComparing) {
                                    Text(
                                        text = "ОРИГІНАЛ",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp)
                                            .background(
                                                Color(0xCC17191E),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        else -> {
                            Text(
                                state.error ?: "Не вдалося відкрити фотографію",
                                color = Color.White
                            )
                        }
                    }
                }
                // panel main tools
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorTool.entries.forEach { tool ->
                        EditorToolButton(
                            tool = tool,
                            selected = state.activeTool == tool,
                            onClick = { editorViewModel.selectTool(tool) }
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 3.dp, bottom = 5.dp),
                    color = Color.DarkGray
                )

                // tool panel 2: electric boogaloo
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 205.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            bottom = 8.dp
                        )
                ) {
                    when (state.activeTool) {
                        EditorTool.CROP -> {
                            Text(
                                "Пропорції фотографії",
                                color = Color.White,
                                fontSize = 14.sp
                            )

                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                CropRatio.entries.forEach { ratio ->
                                    FilterChip(
                                        selected = state.cropRatio == ratio,
                                        onClick = { editorViewModel.setCropRatio(ratio) },
                                        label = { Text(ratio.title) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = EditorButton,
                                            selectedLabelColor = EditorAccent,
                                            labelColor = Color.White
                                        )
                                    )
                                }
                            }

                            Text(
                                "Перетягуйте кути рамки для зміни розміру, " +
                                        "або її середину для переміщення.",
                                color = Color.LightGray,
                                fontSize = 11.sp
                            )

                            TextButton(
                                onClick = editorViewModel::resetCropSelection
                            ) {
                                Text("Скинути рамку", color = EditorAccent)
                            }
                        }

                        EditorTool.ROTATE -> {
                            Text("Поворот фотографії", color = Color.White)

                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = editorViewModel::rotateLeft,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("↶ 90°", color = EditorAccent)
                                }
                                OutlinedButton(
                                    onClick = editorViewModel::rotateRight,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("↻ 90°", color = EditorAccent)
                                }
                            }

                            Text("Віддзеркалення", color = Color.White)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = editorViewModel::toggleMirrorHorizontal,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("↔ Горизонтально", color = EditorAccent)
                                }
                                OutlinedButton(
                                    onClick = editorViewModel::toggleMirrorVertical,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("↕ Вертикально", color = EditorAccent)
                                }
                            }
                        }

                        EditorTool.LIGHT -> {
                            Text(
                                "Налаштування світла та кольору",
                                color = Color.White,
                                fontSize = 14.sp
                            )

                            SliderControl(
                                title = "Яскравість",
                                value = state.brightness,
                                range = -100f..100f,
                                valueText = state.brightness.toInt().toString(),
                                onChange = editorViewModel::setBrightness,
                                onChangeFinished = editorViewModel::finishContinuousEdit
                            )
                            SliderControl(
                                title = "Контрастність",
                                value = state.contrast,
                                range = 0.5f..1.8f,
                                valueText = "%.2f".format(state.contrast),
                                onChange = editorViewModel::setContrast,
                                onChangeFinished = editorViewModel::finishContinuousEdit
                            )
                            SliderControl(
                                title = "Насиченість",
                                value = state.saturation,
                                range = 0f..2f,
                                valueText = "%.2f".format(state.saturation),
                                onChange = editorViewModel::setSaturation,
                                onChangeFinished = editorViewModel::finishContinuousEdit
                            )
                        }

                        EditorTool.SHARPNESS -> {
                            SliderControl(
                                title = "Різкість",
                                value = state.sharpness,
                                range = 0f..1.5f,
                                valueText = "%.2f".format(state.sharpness),
                                onChange = editorViewModel::setSharpness,
                                onChangeFinished = editorViewModel::finishContinuousEdit
                            )
                        }

                        EditorTool.FILTERS -> {
                            Text(
                                "Виберіть фільтр",
                                color = Color.White,
                                fontSize = 14.sp
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PhotoFilter.entries.forEach { filter ->
                                    FilterOption(
                                        bitmap = state.bitmap,
                                        state = state,
                                        filter = filter,
                                        selected = state.filter == filter,
                                        onClick = { editorViewModel.setFilter(filter) }
                                    )
                                }
                            }

                            SliderControl(
                                title = "Інтенсивність",
                                value = state.filterIntensity,
                                range = 0f..1f,
                                valueText = "${(state.filterIntensity * 100).toInt()}%",
                                onChange = editorViewModel::setFilterIntensity,
                                onChangeFinished = editorViewModel::finishContinuousEdit
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Вийти з редактора?") },
            text = {
                Text(
                    "У вас є незбережені зміни. " +
                            "Вийти без збереження?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitDialog = false
                        editorViewModel.discardEdits()
                        onBack()
                    }
                ) {
                    Text("Вийти без збереження")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExitDialog = false }
                ) {
                    Text("Продовжити редагування")
                }
            }
        )
    }
}

@Composable
private fun CompactActionButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(36.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) tint else Color.DarkGray,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun EditorToolButton(
    tool: EditorTool,
    selected: Boolean,
    onClick: () -> Unit
) {
    val icon = when (tool) {
        EditorTool.CROP -> Icons.Default.Crop
        EditorTool.ROTATE -> Icons.AutoMirrored.Filled.RotateRight
        EditorTool.LIGHT -> Icons.Default.WbSunny
        EditorTool.SHARPNESS -> Icons.Default.CenterFocusStrong
        EditorTool.FILTERS -> Icons.Default.Palette
    }

    Column(
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) EditorButton else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tool.title,
            tint = if (selected) EditorAccent else Color.LightGray,
            modifier = Modifier.size(23.dp)
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = tool.title,
            color = if (selected) EditorAccent else Color.White,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FilterOption(
    bitmap: Bitmap?,
    state: EditorUiState,
    filter: PhotoFilter,
    selected: Boolean,
    onClick: () -> Unit
) {
    val previewColorFilter = remember(
        state.brightness,
        state.contrast,
        state.saturation,
        filter
    ) {
        ColorFilter.colorMatrix(
            ColorMatrix(
                ImageProcessor.colorMatrix(
                    state.copy(
                        filter = filter,
                        filterIntensity = 1f
                    )
                ).array.copyOf()
            )
        )
    }

    val icon = when (filter) {
        PhotoFilter.NONE -> Icons.Default.Image
        PhotoFilter.GRAYSCALE -> Icons.Default.FilterBAndW
        PhotoFilter.SEPIA -> Icons.Default.FilterVintage
        PhotoFilter.WARM -> Icons.Default.WbSunny
        PhotoFilter.COOL -> Icons.Default.AcUnit
    }

    Column(
        modifier = Modifier
            .width(84.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) EditorButton else Color(0xFF282C35))
            .clickable(onClick = onClick)
            .padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(70.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.DarkGray)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = filter.title,
                    contentScale = ContentScale.Crop,
                    colorFilter = previewColorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(23.dp)
                    .background(Color(0xCC17191E), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = EditorAccent,
                    modifier = Modifier.size(15.dp)
                )
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Вибрано",
                    tint = EditorAccent,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(5.dp))

        Text(
            text = filter.title,
            color = if (selected) EditorAccent else Color.White,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SliderControl(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit = {}
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = Color.White, fontSize = 12.sp)
            Text(valueText, color = EditorAccent, fontSize = 12.sp)
        }

        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onChangeFinished,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = EditorAccent,
                activeTrackColor = EditorAccent,
                inactiveTrackColor = Color.DarkGray
            )
        )
    }
}
