package com.example.photoeditor.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.example.photoeditor.model.CropBounds
import com.example.photoeditor.model.EditorUiState
import com.example.photoeditor.model.GeometryOperation
import kotlin.math.abs
import kotlin.math.roundToInt

object ImageProcessor {

    fun colorMatrix(state: EditorUiState): ColorMatrix {
        val saturationMatrix = ColorMatrix().apply {
            setSaturation(state.saturation)
        }

        val contrastValue = state.contrast
        val brightnessOffset =
            128f * (1f - contrastValue) + state.brightness

        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrastValue, 0f, 0f, 0f, brightnessOffset,
                0f, contrastValue, 0f, 0f, brightnessOffset,
                0f, 0f, contrastValue, 0f, brightnessOffset,
                0f, 0f, 0f, 1f, 0f
            )
        )

        return ColorMatrix().apply {
            postConcat(saturationMatrix)
            postConcat(contrastMatrix)
            postConcat(
                FilterManager.createMatrix(
                    state.filter,
                    state.filterIntensity
                )
            )
        }
    }

    fun dimensionsAfterOperations(state: EditorUiState): Pair<Float, Float> {
        val source = requireNotNull(state.bitmap) {
            "Фотографію не завантажено"
        }

        var width = source.width.toFloat()
        var height = source.height.toFloat()

        state.geometryOperations.forEach { operation ->
            when (operation) {
                is GeometryOperation.Crop -> {
                    width *= (operation.bounds.right - operation.bounds.left)
                        .coerceIn(0.001f, 1f)
                    height *= (operation.bounds.bottom - operation.bounds.top)
                        .coerceIn(0.001f, 1f)
                }

                is GeometryOperation.Rotate -> {
                    val normalized = ((operation.degrees % 360f) + 360f) % 360f
                    if (abs(normalized - 90f) < 0.01f ||
                        abs(normalized - 270f) < 0.01f
                    ) {
                        val oldWidth = width
                        width = height
                        height = oldWidth
                    }
                }

                is GeometryOperation.Mirror -> Unit
            }
        }

        return width to height
    }

    fun render(
        state: EditorUiState,
        maxDimension: Int? = null,
        applyCrop: Boolean = true
    ): Bitmap {
        val source = requireNotNull(state.bitmap) {
            "Фотографію не завантажено"
        }

        var result = if (maxDimension != null) {
            resize(source, maxDimension)
        } else {
            source
        }
        state.geometryOperations.forEach { operation ->
            result = when (operation) {
                is GeometryOperation.Crop ->
                    crop(result, operation.bounds)

                is GeometryOperation.Rotate ->
                    rotate(result, operation.degrees)

                is GeometryOperation.Mirror ->
                    mirror(result, operation.horizontal, operation.vertical)
            }
        }
        if (applyCrop) {
            result = crop(result, state.cropBounds)
        }
        val colored = createBitmap(result.width, result.height)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(colorMatrix(state))
        }
        Canvas(colored).drawBitmap(result, 0f, 0f, paint)
        return if (state.sharpness > 0f) {
            sharpen(colored, state.sharpness)
        } else {
            colored
        }
    }

    private fun resize(source: Bitmap, maxDimension: Int): Bitmap {
        val largest = maxOf(source.width, source.height)
        if (largest <= maxDimension) return source
        val scale = maxDimension.toFloat() / largest
        val targetWidth = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (source.height * scale).roundToInt().coerceAtLeast(1)

        return source.scale(targetWidth, targetHeight)
    }

    private fun rotate(source: Bitmap, degrees: Float): Bitmap {
        val normalized = ((degrees % 360f) + 360f) % 360f
        if (abs(normalized) < 0.001f) return source

        val matrix = Matrix().apply {
            postRotate(normalized)
        }
        return Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            matrix,
            true
        )
    }

    private fun mirror(
        source: Bitmap,
        horizontal: Boolean,
        vertical: Boolean
    ): Bitmap {
        if (!horizontal && !vertical) return source

        val matrix = Matrix().apply {
            setScale(
                if (horizontal) -1f else 1f,
                if (vertical) -1f else 1f
            )
        }

        return Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            matrix,
            true
        )
    }

    private fun crop(source: Bitmap, bounds: CropBounds): Bitmap {
        val width = source.width
        val height = source.height
        val left = (bounds.left.coerceIn(0f, 0.999f) * width)
            .toInt().coerceIn(0, width - 1)
        val top = (bounds.top.coerceIn(0f, 0.999f) * height)
            .toInt().coerceIn(0, height - 1)
        val right = (bounds.right.coerceIn(0.001f, 1f) * width)
            .toInt().coerceIn(left + 1, width)
        val bottom = (bounds.bottom.coerceIn(0.001f, 1f) * height)
            .toInt().coerceIn(top + 1, height)
        val cropWidth = right - left
        val cropHeight = bottom - top
        if (left == 0 && top == 0 &&
            cropWidth == width && cropHeight == height
        ) {
            return source
        }

        return Bitmap.createBitmap(
            source,
            left,
            top,
            cropWidth,
            cropHeight
        )
    }

    private fun sharpen(source: Bitmap, strength: Float): Bitmap {
        val amount = strength.coerceIn(0f, 1.5f)
        if (amount <= 0f) return source

        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        val output = IntArray(width * height)

        source.getPixels(pixels, 0, width, 0, 0, width, height)

        fun channel(pixel: Int, shift: Int): Int =
            (pixel shr shift) and 0xFF

        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                val center = pixels[index]

                val top = pixels[(y - 1).coerceAtLeast(0) * width + x]
                val bottom = pixels[(y + 1).coerceAtMost(height - 1) * width + x]
                val left = pixels[y * width + (x - 1).coerceAtLeast(0)]
                val right = pixels[y * width + (x + 1).coerceAtMost(width - 1)]

                fun sharpenChannel(shift: Int): Int {
                    val centerValue = channel(center, shift).toFloat()
                    val neighbours = (
                            channel(top, shift) +
                                    channel(bottom, shift) +
                                    channel(left, shift) +
                                    channel(right, shift)
                            ).toFloat()

                    return (
                            centerValue * (1f + 4f * amount) -
                                    neighbours * amount
                            ).roundToInt().coerceIn(0, 255)
                }

                output[index] = Color.argb(
                    channel(center, 24),
                    sharpenChannel(16),
                    sharpenChannel(8),
                    sharpenChannel(0)
                )
            }
        }

        return createBitmap(width, height).also {
            it.setPixels(output, 0, width, 0, 0, width, height)
        }
    }
}
