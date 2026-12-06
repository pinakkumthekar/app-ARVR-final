package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.input.applyAxisDeadzone
import com.example.ui.theme.BrickColors
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun HorizontalRotationSlider(
    disabled: Boolean = false,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val maxTravelCapPx = with(density) { 42.dp.toPx() }
    val knobInsetPx = with(density) { 22.dp.toPx() }

    var offsetPx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(disabled) {
        if (disabled) {
            dragging = false
            offsetPx = 0f
            onChange(0f)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(bottom = 4.dp)
            .width(180.dp)
            .height(48.dp)
            .alpha(if (disabled) 0.6f else 1f)
            .semantics { contentDescription = "Spaceship horizontal rotation slider" }
            .testTag("horizontal_rotation_slider")
            .pointerInput(disabled) {
                if (disabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    dragging = true

                    fun update(px: Float) {
                        val maxTravel = min(maxTravelCapPx, size.width * 0.5f - knobInsetPx).coerceAtLeast(24f)
                        val cx = size.width * 0.5f
                        val dx = (px - cx).coerceIn(-maxTravel, maxTravel)
                        offsetPx = dx
                        val normalized = dx / maxTravel
                        val yawRate = applyAxisDeadzone(-normalized, 0.05f)
                        onChange(yawRate)
                    }

                    update(down.position.x)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        change.consume()
                        update(change.position.x)
                    }

                    dragging = false
                    offsetPx = 0f
                    onChange(0f)
                }
            }
    ) {
        val shape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = 4.dp)
                .shadow(4.dp, shape)
                .clip(shape)
                .background(BrickColors.LegoWhiteLip)
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(BrickColors.LegoWhiteTop, BrickColors.LegoWhiteMid, BrickColors.LegoWhiteBot)
                    )
                )
                .border(
                    if (dragging) 2.dp else 1.dp,
                    if (dragging) BrickColors.LegoYellow else Color.White.copy(alpha = 0.92f),
                    shape
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.RotateLeft,
                contentDescription = null,
                tint = BrickColors.Ink.copy(alpha = if (offsetPx < -3f) 1f else 0.85f),
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 10.dp).size(18.dp)
            )
            Icon(
                imageVector = Icons.Rounded.RotateRight,
                contentDescription = null,
                tint = BrickColors.Ink.copy(alpha = if (offsetPx > 3f) 1f else 0.85f),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp).size(18.dp)
            )

            // Recessed horizontal slot
            Box(
                modifier = Modifier
                    .width(106.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.12f))
                    .border(0.75.dp, Color.Black.copy(alpha = 0.15f), CircleShape)
            )

            // Spring-loaded yellow stud knob
            LegoYellowKnob(
                outerSize = 36.dp,
                capSize = 24.dp,
                modifier = Modifier.offset { IntOffset(offsetPx.roundToInt(), 0) }
            )
        }
    }
}
