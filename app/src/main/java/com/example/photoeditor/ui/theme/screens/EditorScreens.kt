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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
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

    var showExitDialog by remember {
        mutableStateOf(false)
    }

    // Запит на вихід із редактора.
    val requestExit: () -> Unit = {
        if (state.hasUnsavedChanges) {
            showExitDialog = true
        } else {
            onBack()
        }
    }

    LaunchedEffect(selectedPhoto?.uri) {
        selectedPhoto?.uri?.let { uri ->
            editorViewModel.loadPhoto(uri)
        }
    }

    // errs
    LaunchedEffect(state.error) {
        val error = state.error

        if (error != null) {
            snackbar.showSnackbar(error)
            editorViewModel.clearError()
        }
    }

    // <- back arrow
    BackHandler {
        when {
            showExitDialog -> {
                showExitDialog = false
            }

            state.showSaveSuccess -> {
                editorViewModel.continueEditing()
            }

            state.showSavePreview -> {
                editorViewModel.cancelSavePreview()
            }

            state.hasUnsavedChanges -> {
                showExitDialog = true
            }

            else -> {
                onBack()
            }
        }
    }

    if (state.showSaveSuccess) {
        SaveSuccessScreen(
            onGallery = onOpenGallery,
            onContinue = {
                editorViewModel.continueEditing()
            }
        )
        return
    }

    if (state.showSavePreview) {
        SavePreviewScreen(
            bitmap = state.savePreviewBitmap,
            isSaving = state.isSaving,
            onBack = {
                editorViewModel.cancelSavePreview()
            },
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
        snackbarHost = {
            SnackbarHost(hostState = snackbar)
        }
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
                        .statusBarsPadding()
                        .padding(12.dp),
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
                        "Виберіть фотографію",
                        color = Color.White,
                        fontSize = 20.sp
                    )
                }

                if (photos.isEmpty()) {
                    Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Фотографій поки немає.\n" +
                                    "Спочатку зробіть фото або додайте його до галереї.",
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
                                    .clickable {
                                        photoViewModel.select(photo)
                                    }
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
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { requestExit() },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                            tint = Color.White
                        )
                    }

                    // undo
                    IconButton(
                        onClick = { editorViewModel.undo() },
                        enabled = state.canUndo,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Скасувати",
                            tint = if (state.canUndo) EditorAccent else Color.DarkGray
                        )
                    }

                    //redo
                    IconButton(
                        onClick = { editorViewModel.redo() },
                        enabled = state.canRedo,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Повторити",
                            tint = if (state.canRedo) EditorAccent else Color.DarkGray
                        )
                    }

                    // compare w/ orig
                    IconButton(
                        onClick = {
                            editorViewModel.setComparing(!state.isComparing)
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Default.Compare,
                            contentDescription = "Порівняти з оригіналом",
                            tint = if (state.isComparing) EditorAccent else Color.White
                        )
                    }
                    IconButton(
                        onClick = { editorViewModel.resetEdits() },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Скинути",
                            tint = Color.White
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    // SAVEE THE WORLD!!!
                    Button(
                        onClick = {
                            scope.launch {
                                editorViewModel.prepareSavePreview()
                                    .onFailure {
                                        Toast.makeText(
                                            context,
                                            it.message ?: "Не вдалося підготувати фото",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                            }
                        },
                        enabled = state.bitmap != null && !state.isSaving,
                        contentPadding = PaddingValues(
                            horizontal = 10.dp,
                            vertical = 6.dp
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
                            Text(
                                "Зберегти",
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // prev
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {

                    when {
                        state.isLoading -> {
                            CircularProgressIndicator(color = EditorAccent)
                        }

                        // pic loaded
                        state.bitmap != null -> {

                            val originalBitmap = state.bitmap!!

                            val displayBitmap = when {
                                state.isComparing -> originalBitmap
                                state.previewBitmap != null -> state.previewBitmap!!
                                else -> originalBitmap
                            }

                            val imageRatio =
                                displayBitmap.width.toFloat() /
                                        displayBitmap.height.toFloat()

                            // same containers
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(imageRatio.coerceIn(0.1f, 10f))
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
                                        onBoundsChange = editorViewModel::setCropBounds,
                                        onDragFinished = editorViewModel::finishContinuousEdit
                                    )
                                }

                                // orign mark
                                if (state.isComparing) {
                                    Text(
                                        text = "ОРИГІНАЛ",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(10.dp)
                                            .background(
                                                Color(0xCC17191E),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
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
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorTool.entries.forEach { tool ->
                        EditorToolButton(
                            tool = tool,
                            selected = state.activeTool == tool,
                            onClick = {
                                editorViewModel.selectTool(tool)
                            }
                        )
                    }
                }


                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = Color.DarkGray
                )

                // tool panel 2: electric boogaloo
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 12.dp
                        )
                ) {
                    when (state.activeTool) {
                        EditorTool.CROP -> {
                            Text(
                                "Пропорції фотографії",
                                color = Color.White,
                                fontSize = 14.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CropRatio.entries.forEach { ratio ->
                                    FilterChip(
                                        selected = state.cropRatio == ratio,
                                        onClick = {
                                            editorViewModel.setCropRatio(ratio)
                                        },
                                        label = {
                                            Text(ratio.title)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = EditorButton,
                                            selectedLabelColor = EditorAccent,
                                            labelColor = Color.White
                                        )
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Перетягніть кути рамки, щоб змінити область. " +
                                        "Перетягніть середину, щоб перемістити її.",
                                color = Color.LightGray,
                                fontSize = 11.sp
                            )
                            TextButton(
                                onClick = {
                                    editorViewModel.setCropRatio(CropRatio.FREE)
                                }
                            ) {
                                Text(
                                    "Скинути рамку",
                                    color = EditorAccent
                                )
                            }
                        }
                        EditorTool.ROTATE -> {
                            Text(
                                "Поворот фотографії",
                                color = Color.White
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        editorViewModel.rotateLeft()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("↶ 90°", color = EditorAccent)
                                }
                                OutlinedButton(
                                    onClick = {
                                        editorViewModel.rotateRight()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("↻ 90°", color = EditorAccent)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Віддзеркалення",
                                color = Color.White
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        editorViewModel.toggleMirrorHorizontal()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("↔ Горизонтально", color = EditorAccent)
                                }
                                OutlinedButton(
                                    onClick = {
                                        editorViewModel.toggleMirrorVertical()
                                    },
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
                            Spacer(Modifier.height(4.dp))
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
                        EditorTool.FILTERS -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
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
                                            onClick = {
                                                editorViewModel.setFilter(filter)
                                            }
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
                    }
                }
            }
        }
        if (showExitDialog) {
            AlertDialog(
                onDismissRequest = {
                    showExitDialog = false
                },
                title = {
                    Text("Вийти з редактора?")
                },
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
                        onClick = {
                            showExitDialog = false
                        }
                    ) {
                        Text("Продовжити редагування")
                    }
                }
            )
        }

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
    val previewColorFilter = remember(state, filter) {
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
            .width(88.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) EditorButton
                else Color(0xFF282C35)
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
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
                    .padding(4.dp)
                    .size(25.dp)
                    .background(
                        Color(0xCC17191E),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = EditorAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Вибрано",
                        tint = EditorAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = filter.title,
            color = if (selected) EditorAccent else Color.White,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
        EditorTool.LIGHT -> Icons.Default.Tune
        EditorTool.SHARPNESS -> Icons.Default.AutoFixHigh
        EditorTool.FILTERS -> Icons.Default.PhotoFilter
    }

    Column(
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) EditorButton
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tool.title,
            tint = if (selected) EditorAccent else Color.LightGray,
            modifier = Modifier.size(24.dp)
        )

        Spacer(Modifier.height(5.dp))

        Text(
            text = tool.title,
            color = if (selected) EditorAccent else Color.White,
            fontSize = 11.sp,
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
            Text(
                title,
                color = Color.White
            )
            Text(
                valueText,
                color = EditorAccent
            )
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

