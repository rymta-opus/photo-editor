package com.example.photoeditor.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.roundToInt
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.example.photoeditor.model.CropBounds
import com.example.photoeditor.model.EditorUiState
import kotlin.compareTo

object ImageProcessor {

    fun colorMatrix(state: EditorUiState): ColorMatrix {

        val saturation = ColorMatrix().apply {
            setSaturation(state.saturation)
        }

        val c = state.contrast
        val b = 128f * (1f - c) + state.brightness

        val contrast = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, b,
                0f, c, 0f, 0f, b,
                0f, 0f, c, 0f, b,
                0f, 0f, 0f, 1f, 0f
            )
        )

        return ColorMatrix().apply {
            postConcat(saturation)
            postConcat(contrast)

            postConcat(
                FilterManager.createMatrix(
                    state.filter,
                    state.filterIntensity
                )
            )
        }
    }

    fun render(
        state: EditorUiState,
        maxDimension: Int? = null,
        applyCrop: Boolean = true
    ): Bitmap {

        val source = requireNotNull(state.bitmap) {
            "Фотографію не завантажено"
        }

        // make preview
        var result = if (maxDimension != null) {
            resize(source, maxDimension)
        } else {
            source
        }

        // rotate (spin (spinning, spinning! itsumo to kawarinai my brain, kouyou de kakimidashite))
        result = rotate(result, state.rotationDegrees)

        // flip hor & vert
        result = mirror(
            result,
            state.mirrorHorizontal,
            state.mirrorVertical
        )

        // cropppp
        if (applyCrop) {
            result = crop(
                result,
                state.cropBounds,
                state.cropRatio.ratio
            )
        }

        // color corr
        val colored = createBitmap(result.width, result.height)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(
                colorMatrix(state)
            )
        }
        Canvas(colored).drawBitmap(result, 0f, 0f, paint)
        return if (state.sharpness > 0f) {
            sharpen(colored, state.sharpness)
        } else {
            colored
        }
    }

    private fun resize(
        source: Bitmap,
        maxDimension: Int
    ): Bitmap {
        val largest = maxOf(source.width, source.height)
        if (largest <= maxDimension) return source
        val scale = maxDimension.toFloat() / largest
        return source.scale(
            (source.width * scale).roundToInt().coerceAtLeast(1),
            (source.height * scale).roundToInt().coerceAtLeast(1)
        )
    }

    private fun rotate(
        source: Bitmap,
        degrees: Float
    ): Bitmap {
        val normalized = ((degrees % 360f) + 360f) % 360f
        if (normalized == 0f) return source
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

    private fun crop(
        source: Bitmap,
        bounds: CropBounds,
        targetRatio: Float?
    ): Bitmap {
        val width = source.width
        val height = source.height
        var left = (
                bounds.left.coerceIn(0f, 1f) * width
                ).toInt()
        var top = (
                bounds.top.coerceIn(0f, 1f) * height
                ).toInt()
        var right = (
                bounds.right.coerceIn(0f, 1f) * width
                ).toInt()
        var bottom = (
                bounds.bottom.coerceIn(0f, 1f) * height
                ).toInt()

        left = left.coerceIn(0, width - 1)
        top = top.coerceIn(0, height - 1)
        right = right.coerceIn(left + 1, width)
        bottom = bottom.coerceIn(top + 1, height)

        var cropWidth = right - left
        var cropHeight = bottom - top

        // Дотримуємося заданих пропорцій.
        if (targetRatio != null && targetRatio > 0f) {
            val currentRatio =
                cropWidth.toFloat() / cropHeight
            if (currentRatio > targetRatio) {
                val newWidth = (
                        cropHeight * targetRatio
                        ).toInt().coerceAtLeast(1)
                left += (cropWidth - newWidth) / 2
                cropWidth = newWidth

            } else {
                val newHeight = (
                        cropWidth / targetRatio
                        ).toInt().coerceAtLeast(1)
                top += (cropHeight - newHeight) / 2
                cropHeight = newHeight
            }
        }

        return Bitmap.createBitmap(
            source,
            left,
            top,
            cropWidth,
            cropHeight
        )
    }

    private fun sharpen(
        source: Bitmap,
        strength: Float
    ): Bitmap {

        val amount = strength.coerceIn(0f, 1.5f)

        if (amount <= 0f) return source

        val width = source.width
        val height = source.height

        val pixels = IntArray(width * height)
        val output = IntArray(width * height)

        source.getPixels(
            pixels,
            0,
            width,
            0,
            0,
            width,
            height
        )

        fun channel(pixel: Int, shift: Int): Int =
            (pixel shr shift) and 0xFF

        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                val center = pixels[index]
                val top = pixels[
                    (y - 1).coerceAtLeast(0) * width + x
                ]
                val bottom = pixels[
                    (y + 1).coerceAtMost(height - 1) * width + x
                ]
                val left = pixels[
                    y * width + (x - 1).coerceAtLeast(0)
                ]
                val right = pixels[
                    y * width + (x + 1).coerceAtMost(width - 1)
                ]
                fun sharpenChannel(shift: Int): Int {
                    val centerValue = channel(center, shift)
                    val neighbors =
                        channel(top, shift) +
                                channel(bottom, shift) +
                                channel(left, shift) +
                                channel(right, shift)
                    val result =
                        centerValue * (1f + 4f * amount) -
                                neighbors * amount
                    return result.roundToInt().coerceIn(0, 255)
                }

                output[index] = Color.argb(
                    channel(center, 24),
                    sharpenChannel(16),
                    sharpenChannel(8),
                    sharpenChannel(0)
                )
            }
        }
        val result = createBitmap(width, height)

        result.setPixels(
            output,
            0,
            width,
            0,
            0,
            width,
            height
        )

        return result
    }
}
