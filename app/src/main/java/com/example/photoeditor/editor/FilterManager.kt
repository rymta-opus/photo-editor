package com.example.photoeditor.editor

import android.graphics.ColorMatrix
import com.example.photoeditor.model.PhotoFilter

object FilterManager {

    private val identity = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    fun createMatrix(
        filter: PhotoFilter,
        intensity: Float
    ): ColorMatrix {

        val target = when (filter) {

            PhotoFilter.NONE -> ColorMatrix()

            PhotoFilter.GRAYSCALE -> ColorMatrix().apply {
                setSaturation(0f)
            }

            PhotoFilter.SEPIA -> ColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )

            PhotoFilter.WARM -> ColorMatrix(
                floatArrayOf(
                    1.08f, 0f, 0f, 0f, 4f,
                    0f, 1.02f, 0f, 0f, 0f,
                    0f, 0f, 0.90f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )

            PhotoFilter.COOL -> ColorMatrix(
                floatArrayOf(
                    0.92f, 0f, 0f, 0f, 0f,
                    0f, 1.01f, 0f, 0f, 0f,
                    0f, 0f, 1.10f, 0f, 4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }

        val amount = intensity.coerceIn(0f, 1f)

        val result = FloatArray(20)
        val targetValues = target.array

        for (i in result.indices) {
            result[i] = identity[i] +
                    (targetValues[i] - identity[i]) * amount
        }

        return ColorMatrix(result)
    }
}
