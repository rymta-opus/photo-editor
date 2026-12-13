package com.example.photoeditor.editor

import android.graphics.Bitmap
import com.example.photoeditor.model.EditorTool
import com.example.photoeditor.model.EditorUiState

object PreviewRenderer {
    private const val PREVIEW_SIZE = 1200
    fun render(state: EditorUiState): Bitmap {
        return ImageProcessor.render(
            state = state,
            maxDimension = PREVIEW_SIZE,
            applyCrop = state.activeTool != EditorTool.CROP
        )
    }
}
