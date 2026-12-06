package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.OffscreenIndicatorState
import com.example.ui.theme.BrickColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun OffscreenSpaceshipArrow(
    indicator: OffscreenIndicatorState,
    hudHidden: Boolean,
    uiRotated: Boolean,
    modifier: Modifier = Modifier
) {
    if (!indicator.visible) return

    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        val cx = w * 0.5f
        val cy = h * 0.5f

        val padLeft = with(density) { 34.dp.toPx() }
        val padRight = with(density) { (if (hudHidden) 34.dp else 88.dp).toPx() }
        val topPad = with(density) { 74.dp.toPx() }
        val bottomPad = with(density) { (if (hudHidden) 40.dp else 142.dp).toPx() }

        val minX = padLeft
        val maxX = (w - padRight).coerceAtLeast(minX + 1f)
        val minY = topPad
        val maxY = (h - bottomPad).coerceAtLeast(minY + 1f)

        // When container is rotated +90deg for portrait, physical screen (dirX, dirY) maps to local (+dirY, -dirX)
        val dx = if (uiRotated) indicator.dirY else indicator.dirX
        val dy = if (uiRotated) -indicator.dirX else indicator.dirY

        val tx = when {
            dx > 1e-4f -> (maxX - cx) / dx
            dx < -1e-4f -> (minX - cx) / dx
            else -> Float.POSITIVE_INFINITY
        }
        val ty = when {
            dy > 1e-4f -> (maxY - cy) / dy
            dy < -1e-4f -> (minY - cy) / dy
            else -> Float.POSITIVE_INFINITY
        }

        val t = min(tx, ty)
        val px = (cx + dx * (if (t.isFinite()) t else 0f)).coerceIn(minX, maxX)
        val py = (cy + dy * (if (t.isFinite()) t else 0f)).coerceIn(minY, maxY)
        val angleDeg = (atan2(dy, dx) * 180.0 / PI).toFloat()
        val halfSizePx = with(density) { 22.dp.toPx() }

        Canvas(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (px - halfSizePx).roundToInt(),
                        (py - halfSizePx).roundToInt()
                    )
                }
                .size(44.dp)
                .graphicsLayer { rotationZ = angleDeg }
        ) {
            val sx = size.width / 44f
            val sy = size.height / 44f
            val path = Path().apply {
                moveTo(7f * sx, 14.5f * sy)
                lineTo(21.5f * sx, 14.5f * sy)
                lineTo(21.5f * sx, 7.5f * sy)
                cubicTo(21.5f * sx, 6.3f * sy, 22.9f * sx, 5.6f * sy, 23.9f * sx, 6.4f * sy)
                lineTo(38.2f * sx, 19.8f * sy)
                cubicTo(39.3f * sx, 20.8f * sy, 39.3f * sx, 22.6f * sy, 38.2f * sx, 23.6f * sy)
                lineTo(23.9f * sx, 37.0f * sy)
                cubicTo(22.9f * sx, 37.8f * sy, 21.5f * sx, 37.1f * sy, 21.5f * sx, 35.9f * sy)
                lineTo(21.5f * sx, 28.9f * sy)
                lineTo(7f * sx, 28.9f * sy)
                cubicTo(5.6f * sx, 28.9f * sy, 4.5f * sx, 27.8f * sy, 4.5f * sx, 26.4f * sy)
                lineTo(4.5f * sx, 17f * sy)
                cubicTo(4.5f * sx, 15.6f * sy, 5.6f * sx, 14.5f * sy, 7f * sx, 14.5f * sy)
                close()
            }
            drawPath(path, color = BrickColors.LegoYellow, style = Fill)
            drawPath(
                path,
                color = BrickColors.Ink,
                style = Stroke(width = 3f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
