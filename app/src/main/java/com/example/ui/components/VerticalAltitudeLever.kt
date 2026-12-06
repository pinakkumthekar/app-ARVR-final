package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.theme.BrickColors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun VerticalAltitudeLever(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val knobHalfPx = with(density) { 18.dp.toPx() }
    var dragging by remember { mutableStateOf(false) }
    val clampedValue = value.coerceIn(0f, 1f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(top = 6.dp, bottom = 4.dp)
            .width(48.dp)
            .height(134.dp)
            .semantics { contentDescription = "Altitude throttle lever" }
            .testTag("vertical_altitude_lever")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    dragging = true

                    fun update(py: Float) {
                        val halfSpan = max(1f, size.height * 0.5f - knobHalfPx)
                        val cy = size.height * 0.5f
                        val dy = (py - cy).coerceIn(-halfSpan, halfSpan)
                        val ratio = (0.5f - dy / (2f * halfSpan)).coerceIn(0f, 1f)
                        onChange(ratio)
                    }

                    update(down.position.y)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        change.consume()
                        update(change.position.y)
                    }
                    dragging = false
                }
            }
    ) {
        // Two raised white LEGO studs at top
        LegoTopStudStrip(
            variant = LegoBrickVariant.WHITE,
            studCount = 2,
            studWidth = 12.dp,
            horizontalPadding = 8.dp,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-6).dp)
        )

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
            // Recessed yellow altitude track
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .fillMaxHeight()
                    .padding(vertical = 12.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFE6C500), Color(0xFFFFED00), Color(0xFFD4A700))
                        )
                    )
                    .border(1.dp, Color(0xFF9C7A00).copy(alpha = 0.4f), CircleShape)
            )

            // Knob travel offset from center (-44dp top .. +44dp bottom)
            val travelPx = with(density) { 44.dp.toPx() }
            val yOffset = (0.5f - clampedValue) * 2f * travelPx
            LegoYellowKnob(
                outerSize = 32.dp,
                capSize = 20.dp,
                modifier = Modifier.offset { IntOffset(0, yOffset.roundToInt()) }
            )
        }
    }
}
