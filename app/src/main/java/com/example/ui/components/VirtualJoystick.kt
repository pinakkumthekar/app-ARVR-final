package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import com.example.model.JoystickVector
import com.example.ui.theme.BrickColors
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun VirtualJoystick(
    disabled: Boolean,
    onChange: (JoystickVector) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val maxRadiusPx = with(density) { 34.dp.toPx() }

    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    var active by remember { mutableStateOf(false) }

    LaunchedEffect(disabled) {
        if (disabled) {
            active = false
            knobX = 0f
            knobY = 0f
            onChange(JoystickVector(0f, 0f))
        }
    }

    val ringColor = if (!disabled && active) BrickColors.LegoYellow else Color.White.copy(alpha = 0.92f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(112.dp)
            .alpha(if (disabled) 0.6f else 1f)
            .semantics { contentDescription = "Flight direction joystick" }
            .testTag("virtual_joystick")
            .pointerInput(disabled) {
                if (disabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    active = true
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f

                    fun update(px: Float, py: Float) {
                        var dx = px - cx
                        var dy = py - cy
                        val dist = hypot(dx, dy)
                        if (dist > maxRadiusPx) {
                            val s = maxRadiusPx / dist
                            dx *= s
                            dy *= s
                        }
                        knobX = dx
                        knobY = dy
                        onChange(
                            JoystickVector(
                                x = (dx / maxRadiusPx).coerceIn(-1f, 1f),
                                y = (dy / maxRadiusPx).coerceIn(-1f, 1f)
                            )
                        )
                    }

                    update(down.position.x, down.position.y)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            break
                        }
                        change.consume()
                        update(change.position.x, change.position.y)
                    }

                    active = false
                    knobX = 0f
                    knobY = 0f
                    onChange(JoystickVector(0f, 0f))
                }
            }
    ) {
        // Bottom plastic lip
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = 4.dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(BrickColors.LegoWhiteLip)
        )
        // White circular LEGO brick body
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(BrickColors.LegoWhiteTop, BrickColors.LegoWhiteMid, BrickColors.LegoWhiteBot)
                    )
                )
                .border(if (active && !disabled) 2.dp else 1.dp, ringColor, CircleShape)
        ) {
            // 4 circular face studs
            LegoFaceStud(
                variant = LegoBrickVariant.WHITE,
                size = 15.dp,
                modifier = Modifier.align(Alignment.TopStart).padding(19.dp)
            )
            LegoFaceStud(
                variant = LegoBrickVariant.WHITE,
                size = 15.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(19.dp)
            )
            LegoFaceStud(
                variant = LegoBrickVariant.WHITE,
                size = 15.dp,
                modifier = Modifier.align(Alignment.BottomStart).padding(19.dp)
            )
            LegoFaceStud(
                variant = LegoBrickVariant.WHITE,
                size = 15.dp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(19.dp)
            )

            // 4 bold directional arrows
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = null,
                tint = BrickColors.Ink,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp).size(18.dp)
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = BrickColors.Ink,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(18.dp)
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowLeft,
                contentDescription = null,
                tint = BrickColors.Ink,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(18.dp)
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = BrickColors.Ink,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).size(18.dp)
            )

            // Recessed center socket
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.08f))
            )

            // Draggable yellow LEGO stud knob
            LegoYellowKnob(
                outerSize = 48.dp,
                capSize = 32.dp,
                modifier = Modifier.offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
            )
        }
    }
}
