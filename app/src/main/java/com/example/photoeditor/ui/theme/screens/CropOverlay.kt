package com.example.photoeditor.ui.theme.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.photoeditor.model.CropBounds

@Composable
fun CropOverlay(
    bounds: CropBounds, onBoundsChange: (CropBounds) -> Unit, onDragFinished: () -> Unit
) {
    val currentBounds = rememberUpdatedState(bounds)
    val updateBounds = rememberUpdatedState(onBoundsChange)
    val finishDrag = rememberUpdatedState(onDragFinished)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {

                var mode = "MOVE"

                detectDragGestures(
                    onDragStart = { offset ->

                        val b = currentBounds.value

                        val corners = listOf(
                            "TL" to Offset(
                                b.left * size.width, b.top * size.height
                            ), "TR" to Offset(
                                b.right * size.width, b.top * size.height
                            ), "BL" to Offset(
                                b.left * size.width, b.bottom * size.height
                            ), "BR" to Offset(
                                b.right * size.width, b.bottom * size.height
                            )
                        )

                        val nearest = corners.minByOrNull {
                            (it.second - offset).getDistance()
                        }

                        val threshold = 52.dp.toPx()

                        mode =
                            if (nearest != null && (nearest.second - offset).getDistance() < threshold) {
                                nearest.first
                            } else {
                                "MOVE"
                            }
                    },

                    onDragEnd = {
                        finishDrag.value()
                    },

                    onDragCancel = {
                        finishDrag.value()
                    },

                    onDrag = { change, dragAmount ->
                        change.consume()

                        val b = currentBounds.value

                        val dx = dragAmount.x / size.width
                        val dy = dragAmount.y / size.height

                        val minSize = 0.06f

                        val updated = when (mode) {

                            "TL" -> b.copy(
                                left = (b.left + dx).coerceIn(
                                    0f, b.right - minSize
                                ), top = (b.top + dy).coerceIn(
                                    0f, b.bottom - minSize
                                )
                            )

                            "TR" -> b.copy(
                                right = (b.right + dx).coerceIn(
                                    b.left + minSize, 1f
                                ), top = (b.top + dy).coerceIn(
                                    0f, b.bottom - minSize
                                )
                            )

                            "BL" -> b.copy(
                                left = (b.left + dx).coerceIn(
                                    0f, b.right - minSize
                                ), bottom = (b.bottom + dy).coerceIn(
                                    b.top + minSize, 1f
                                )
                            )

                            "BR" -> b.copy(
                                right = (b.right + dx).coerceIn(
                                    b.left + minSize, 1f
                                ), bottom = (b.bottom + dy).coerceIn(
                                    b.top + minSize, 1f
                                )
                            )

                            else -> {
                                val width = b.right - b.left
                                val height = b.bottom - b.top

                                val left = (b.left + dx).coerceIn(0f, 1f - width)

                                val top = (b.top + dy).coerceIn(0f, 1f - height)

                                b.copy(
                                    left = left,
                                    right = left + width,
                                    top = top,
                                    bottom = top + height
                                )
                            }
                        }

                        updateBounds.value(updated)
                    })
            }) {
        val b = currentBounds.value

        val left = b.left * size.width
        val top = b.top * size.height
        val right = b.right * size.width
        val bottom = b.bottom * size.height

        val white = Color.White

        // Затемнення за межііі
        drawRect(
            Color.Black.copy(alpha = 0.48f), Offset.Zero, Size(size.width, top)
        )

        drawRect(
            Color.Black.copy(alpha = 0.48f),
            Offset(0f, bottom),
            Size(size.width, size.height - bottom)
        )

        drawRect(
            Color.Black.copy(alpha = 0.48f), Offset(0f, top), Size(left, bottom - top)
        )

        drawRect(
            Color.Black.copy(alpha = 0.48f),
            Offset(right, top),
            Size(size.width - right, bottom - top)
        )

        // Межі області
        drawRect(
            color = white,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            style = Stroke(width = 2.dp.toPx())
        )
        // Точки для зміни розміру рамки.
        val handleRadius = 7.dp.toPx()
        listOf(
            Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom)
        ).forEach { point ->

            drawCircle(
                color = white, radius = handleRadius, center = point
            )
        }
    }
}
