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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
fun CropOverlay(
    bounds: CropBounds,
    ratio: Float?,
    imageAspectRatio: Float,
    onBoundsChange: (CropBounds) -> Unit,
    onDragFinished: () -> Unit
) {
    val currentBounds = rememberUpdatedState(bounds)
    val currentRatio = rememberUpdatedState(ratio)
    val currentImageRatio = rememberUpdatedState(imageAspectRatio)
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
                            "TL" to Offset(b.left * size.width, b.top * size.height),
                            "TR" to Offset(b.right * size.width, b.top * size.height),
                            "BL" to Offset(b.left * size.width, b.bottom * size.height),
                            "BR" to Offset(b.right * size.width, b.bottom * size.height)
                        )

                        val nearest = corners.minByOrNull {
                            (it.second - offset).getDistance()
                        }

                        mode = if (
                            nearest != null &&
                            (nearest.second - offset).getDistance() < 52.dp.toPx()
                        ) {
                            nearest.first
                        } else {
                            "MOVE"
                        }
                    },
                    onDragEnd = { finishDrag.value() },
                    onDragCancel = { finishDrag.value() },
                    onDrag = { change, dragAmount ->
                        change.consume()

                        val b = currentBounds.value
                        val dx = dragAmount.x / size.width
                        val dy = dragAmount.y / size.height
                        val minSize = 0.06f

                        val updated = if (mode == "MOVE") {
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
                        } else {
                            val targetRatio = currentRatio.value
                            if (targetRatio == null || targetRatio <= 0f) {
                                resizeFree(b, mode, dx, dy, minSize)
                            } else {
                                resizeFixed(
                                    bounds = b,
                                    mode = mode,
                                    dx = dx,
                                    dy = dy,
                                    minSize = minSize,
                                    normalizedRatio = targetRatio /
                                        currentImageRatio.value.coerceAtLeast(0.001f)
                                )
                            }
                        }

                        updateBounds.value(updated)
                    }
                )
            }
    ) {
        val b = currentBounds.value
        val left = b.left * size.width
        val top = b.top * size.height
        val right = b.right * size.width
        val bottom = b.bottom * size.height

        val shade = Color.Black.copy(alpha = 0.48f)

        drawRect(shade, Offset.Zero, Size(size.width, top))
        drawRect(
            shade,
            Offset(0f, bottom),
            Size(size.width, size.height - bottom)
        )
        drawRect(shade, Offset(0f, top), Size(left, bottom - top))
        drawRect(
            shade,
            Offset(right, top),
            Size(size.width - right, bottom - top)
        )

        drawRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            style = Stroke(width = 2.dp.toPx())
        )

        // Допоміжна сітка 3x3.
        val lineColor = Color.White.copy(alpha = 0.55f)
        for (i in 1..2) {
            val x = left + (right - left) * i / 3f
            val y = top + (bottom - top) * i / 3f
            drawLine(lineColor, Offset(x, top), Offset(x, bottom), 1.dp.toPx())
            drawLine(lineColor, Offset(left, y), Offset(right, y), 1.dp.toPx())
        }

        val handleRadius = 7.dp.toPx()
        listOf(
            Offset(left, top),
            Offset(right, top),
            Offset(left, bottom),
            Offset(right, bottom)
        ).forEach { point ->
            drawCircle(Color.White, handleRadius, point)
        }
    }
}

private fun resizeFree(
    b: CropBounds,
    mode: String,
    dx: Float,
    dy: Float,
    minSize: Float
): CropBounds = when (mode) {
    "TL" -> b.copy(
        left = (b.left + dx).coerceIn(0f, b.right - minSize),
        top = (b.top + dy).coerceIn(0f, b.bottom - minSize)
    )
    "TR" -> b.copy(
        right = (b.right + dx).coerceIn(b.left + minSize, 1f),
        top = (b.top + dy).coerceIn(0f, b.bottom - minSize)
    )
    "BL" -> b.copy(
        left = (b.left + dx).coerceIn(0f, b.right - minSize),
        bottom = (b.bottom + dy).coerceIn(b.top + minSize, 1f)
    )
    else -> b.copy(
        right = (b.right + dx).coerceIn(b.left + minSize, 1f),
        bottom = (b.bottom + dy).coerceIn(b.top + minSize, 1f)
    )
}

private fun resizeFixed(
    bounds: CropBounds,
    mode: String,
    dx: Float,
    dy: Float,
    minSize: Float,
    normalizedRatio: Float
): CropBounds {
    val anchorX: Float
    val anchorY: Float
    val directionX: Float
    val directionY: Float
    val movingX: Float
    val movingY: Float

    when (mode) {
        "TL" -> {
            anchorX = bounds.right
            anchorY = bounds.bottom
            directionX = -1f
            directionY = -1f
            movingX = bounds.left + dx
            movingY = bounds.top + dy
        }
        "TR" -> {
            anchorX = bounds.left
            anchorY = bounds.bottom
            directionX = 1f
            directionY = -1f
            movingX = bounds.right + dx
            movingY = bounds.top + dy
        }
        "BL" -> {
            anchorX = bounds.right
            anchorY = bounds.top
            directionX = -1f
            directionY = 1f
            movingX = bounds.left + dx
            movingY = bounds.bottom + dy
        }
        else -> {
            anchorX = bounds.left
            anchorY = bounds.top
            directionX = 1f
            directionY = 1f
            movingX = bounds.right + dx
            movingY = bounds.bottom + dy
        }
    }

    val rawWidth = max(minSize, abs(movingX - anchorX))
    val rawHeight = max(minSize, abs(movingY - anchorY))

    var width = rawWidth
    var height = rawHeight

    if (width / height > normalizedRatio) {
        height = width / normalizedRatio
    } else {
        width = height * normalizedRatio
    }

    val availableWidth = if (directionX > 0f) 1f - anchorX else anchorX
    val availableHeight = if (directionY > 0f) 1f - anchorY else anchorY

    val scale = min(
        1f,
        min(
            availableWidth / width,
            availableHeight / height
        )
    ).coerceAtLeast(0.01f)

    width = (width * scale).coerceAtLeast(minSize)
    height = (height * scale).coerceAtLeast(minSize)

    val x = anchorX + directionX * width
    val y = anchorY + directionY * height

    return CropBounds(
        left = min(anchorX, x).coerceIn(0f, 0.99f),
        top = min(anchorY, y).coerceIn(0f, 0.99f),
        right = max(anchorX, x).coerceIn(0.01f, 1f),
        bottom = max(anchorY, y).coerceIn(0.01f, 1f)
    )
}
