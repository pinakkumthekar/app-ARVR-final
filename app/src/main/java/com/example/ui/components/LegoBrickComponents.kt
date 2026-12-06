package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BrickColors

enum class LegoBrickVariant {
    WHITE,
    YELLOW,
    RED
}

@Composable
fun LegoBrandMark(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.lego_logo),
        contentDescription = stringResource(id = R.string.lego_logo_desc),
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(3.dp))
    )
}

@Composable
fun LegoTopStudStrip(
    variant: LegoBrickVariant,
    studCount: Int,
    studWidth: Dp = 12.dp,
    horizontalPadding: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val brush = when (variant) {
        LegoBrickVariant.WHITE -> Brush.horizontalGradient(
            listOf(Color(0xFFDAD7CF), Color.White, Color(0xFFF3F2EE), Color(0xFFC8C5BC))
        )
        LegoBrickVariant.YELLOW -> Brush.horizontalGradient(
            listOf(Color(0xFFD4A900), Color(0xFFFFF46B), Color(0xFFFFED00), Color(0xFFC49800))
        )
        LegoBrickVariant.RED -> Brush.horizontalGradient(
            listOf(Color(0xFFA80008), Color(0xFFFF5961), Color(0xFFE3000B), Color(0xFF960007))
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        repeat(studCount) {
            Box(
                modifier = Modifier
                    .width(studWidth)
                    .height(6.dp)
                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                    .background(brush)
                    .border(
                        width = 0.5.dp,
                        color = Color.White.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
                    )
            )
        }
    }
}

@Composable
fun LegoFaceStud(
    variant: LegoBrickVariant,
    size: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val brush = when (variant) {
        LegoBrickVariant.RED -> Brush.linearGradient(
            listOf(Color(0xFFFF4D55), Color(0xFFE3000B), Color(0xFFAB0008))
        )
        LegoBrickVariant.YELLOW -> Brush.linearGradient(
            listOf(Color(0xFFFFF56B), Color(0xFFFFED00), Color(0xFFD1A400))
        )
        LegoBrickVariant.WHITE -> Brush.linearGradient(
            listOf(Color.White, Color(0xFFEAE8E2), Color(0xFFD0CDC4))
        )
    }
    val lipColor = when (variant) {
        LegoBrickVariant.RED -> BrickColors.LegoRedLip
        LegoBrickVariant.YELLOW -> BrickColors.LegoYellowLip
        LegoBrickVariant.WHITE -> Color(0xFFB8B5AC)
    }
    Box(
        modifier = modifier
            .size(size)
            .shadow(2.dp, CircleShape, ambientColor = lipColor, spotColor = lipColor)
            .clip(CircleShape)
            .background(brush)
            .border(0.75.dp, Color.White.copy(alpha = 0.45f), CircleShape)
    )
}

@Composable
fun LegoYellowKnob(
    outerSize: Dp,
    capSize: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(outerSize)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFFFF66B), BrickColors.LegoYellow, BrickColors.LegoYellowDark)
                )
            )
            .border(1.dp, Color(0xFFFFFAAB), CircleShape)
    ) {
        Box(
            modifier = Modifier
                .size(capSize)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFFF88A), BrickColors.LegoYellow, Color(0xFFF0C600))
                    )
                )
                .border(0.75.dp, Color(0xFFB89000).copy(alpha = 0.45f), CircleShape)
        )
    }
}

@Composable
fun LegoBrickSurface(
    variant: LegoBrickVariant,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    studCount: Int = 0,
    studWidth: Dp = 12.dp,
    pressed: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val gradient = when (variant) {
        LegoBrickVariant.WHITE -> Brush.verticalGradient(
            listOf(BrickColors.LegoWhiteTop, BrickColors.LegoWhiteMid, BrickColors.LegoWhiteBot)
        )
        LegoBrickVariant.YELLOW -> Brush.verticalGradient(
            listOf(Color(0xFFFFF552), BrickColors.LegoYellow, BrickColors.LegoYellowDark)
        )
        LegoBrickVariant.RED -> Brush.verticalGradient(
            listOf(Color(0xFFFF333D), BrickColors.LegoRed, Color(0xFFB30008))
        )
    }
    val lipColor = when (variant) {
        LegoBrickVariant.WHITE -> BrickColors.LegoWhiteLip
        LegoBrickVariant.YELLOW -> BrickColors.LegoYellowLip
        LegoBrickVariant.RED -> BrickColors.LegoRedLip
    }
    val borderColor = when (variant) {
        LegoBrickVariant.WHITE -> Color.White.copy(alpha = 0.92f)
        LegoBrickVariant.YELLOW -> Color(0xFFFFF591).copy(alpha = 0.9f)
        LegoBrickVariant.RED -> Color(0xFFFF8287).copy(alpha = 0.55f)
    }

    val shape = RoundedCornerShape(cornerRadius)
    val lipOffset = if (pressed) 1.dp else 4.dp
    val topShift = if (pressed) 3.dp else 0.dp

    Box(modifier = modifier.padding(top = if (studCount > 0) 6.dp else 0.dp, bottom = 4.dp)) {
        if (studCount > 0) {
            LegoTopStudStrip(
                variant = variant,
                studCount = studCount,
                studWidth = studWidth,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-6).dp + topShift)
            )
        }
        // Bottom plastic lip shadow
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = lipOffset)
                .shadow(4.dp, shape)
                .clip(shape)
                .background(lipColor)
        )
        // Main moulded brick body
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = topShift)
                .clip(shape)
                .background(gradient)
                .border(1.dp, borderColor, shape)
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LegoBrickButton(
    onClick: () -> Unit,
    variant: LegoBrickVariant,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    studCount: Int = 2,
    studWidth: Dp = 11.dp,
    cornerRadius: Dp = 12.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val gradient = when (variant) {
        LegoBrickVariant.WHITE -> Brush.verticalGradient(
            listOf(BrickColors.LegoWhiteTop, BrickColors.LegoWhiteMid, BrickColors.LegoWhiteBot)
        )
        LegoBrickVariant.YELLOW -> Brush.verticalGradient(
            listOf(Color(0xFFFFF552), BrickColors.LegoYellow, BrickColors.LegoYellowDark)
        )
        LegoBrickVariant.RED -> Brush.verticalGradient(
            listOf(Color(0xFFFF333D), BrickColors.LegoRed, Color(0xFFB30008))
        )
    }
    val lipColor = when (variant) {
        LegoBrickVariant.WHITE -> BrickColors.LegoWhiteLip
        LegoBrickVariant.YELLOW -> BrickColors.LegoYellowLip
        LegoBrickVariant.RED -> BrickColors.LegoRedLip
    }
    val borderColor = when (variant) {
        LegoBrickVariant.WHITE -> Color.White.copy(alpha = 0.92f)
        LegoBrickVariant.YELLOW -> Color(0xFFFFF591).copy(alpha = 0.9f)
        LegoBrickVariant.RED -> Color(0xFFFF8287).copy(alpha = 0.55f)
    }

    val shape = RoundedCornerShape(cornerRadius)
    val pressedNow = enabled && isPressed
    val lipOffset = if (pressedNow) 1.dp else 4.dp
    val topShift = if (pressedNow) 3.dp else 0.dp

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.58f)
            .padding(top = if (studCount > 0) 6.dp else 0.dp, bottom = 4.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        if (studCount > 0) {
            LegoTopStudStrip(
                variant = variant,
                studCount = studCount,
                studWidth = studWidth,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-6).dp + topShift)
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = lipOffset)
                .shadow(4.dp, shape)
                .clip(shape)
                .background(lipColor)
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(y = topShift)
                .clip(shape)
                .background(gradient)
                .border(1.dp, borderColor, shape)
                .padding(contentPadding),
            content = content
        )
    }
}
