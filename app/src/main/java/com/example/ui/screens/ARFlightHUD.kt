package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.config.QrConfig
import com.example.model.ARSessionPhase
import com.example.model.FlightPhase
import com.example.model.FlightTelemetry
import com.example.model.JoystickVector
import com.example.model.OffscreenIndicatorState
import com.example.ui.components.HorizontalRotationSlider
import com.example.ui.components.LegoBrandMark
import com.example.ui.components.LegoBrickButton
import com.example.ui.components.LegoBrickSurface
import com.example.ui.components.LegoBrickVariant
import com.example.ui.components.LegoFaceStud
import com.example.ui.components.OffscreenSpaceshipArrow
import com.example.ui.components.VerticalAltitudeLever
import com.example.ui.components.VirtualJoystick
import com.example.ui.theme.BrickColors
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.hypot

@Composable
fun ARFlightHUD(
    phase: ARSessionPhase,
    telemetry: FlightTelemetry,
    offscreenIndicator: OffscreenIndicatorState,
    errorMessage: String?,
    showLandscapeTip: Boolean,
    onDismissLandscapeTip: () -> Unit,
    onSpawnAircraft: () -> Unit,
    onResetGame: () -> Unit,
    onJoystickChange: (JoystickVector) -> Unit,
    onThrottleChange: (Float) -> Unit,
    onTakeOff: () -> Unit,
    onLand: () -> Unit,
    onToggleEngines: () -> Unit,
    onRotateRate: (Float) -> Unit,
    onResetFlight: () -> Unit,
    onFireLaser: () -> Unit,
    onExitAR: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hudHidden by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val uiRotated = maxWidth < maxHeight

        val contentModifier = if (uiRotated) {
            Modifier
                .layout { measurable, constraints ->
                    val w = constraints.maxWidth
                    val h = constraints.maxHeight
                    val placeable = measurable.measure(Constraints.fixed(h, w))
                    layout(w, h) {
                        placeable.placeRelative((w - h) / 2, (h - w) / 2)
                    }
                }
                .graphicsLayer { rotationZ = 90f }
        } else {
            Modifier.fillMaxSize()
        }

        Box(modifier = contentModifier) {
            ARFlightHUDContent(
                phase = phase,
                telemetry = telemetry,
                offscreenIndicator = offscreenIndicator,
                hudHidden = hudHidden,
                uiRotated = uiRotated,
                errorMessage = errorMessage,
                showLandscapeTip = showLandscapeTip,
                onToggleHud = { hudHidden = !hudHidden },
                onDismissLandscapeTip = onDismissLandscapeTip,
                onSpawnAircraft = onSpawnAircraft,
                onResetGame = onResetGame,
                onJoystickChange = onJoystickChange,
                onThrottleChange = onThrottleChange,
                onTakeOff = onTakeOff,
                onLand = onLand,
                onToggleEngines = onToggleEngines,
                onRotateRate = onRotateRate,
                onResetFlight = onResetFlight,
                onFireLaser = onFireLaser,
                onExitAR = onExitAR
            )
        }
    }
}

@Composable
private fun ARFlightHUDContent(
    phase: ARSessionPhase,
    telemetry: FlightTelemetry,
    offscreenIndicator: OffscreenIndicatorState,
    hudHidden: Boolean,
    uiRotated: Boolean,
    errorMessage: String?,
    showLandscapeTip: Boolean,
    onToggleHud: () -> Unit,
    onDismissLandscapeTip: () -> Unit,
    onSpawnAircraft: () -> Unit,
    onResetGame: () -> Unit,
    onJoystickChange: (JoystickVector) -> Unit,
    onThrottleChange: (Float) -> Unit,
    onTakeOff: () -> Unit,
    onLand: () -> Unit,
    onToggleEngines: () -> Unit,
    onRotateRate: (Float) -> Unit,
    onResetFlight: () -> Unit,
    onFireLaser: () -> Unit,
    onExitAR: () -> Unit
) {
    val distanceFromOrigin = hypot(telemetry.offsetX, telemetry.offsetZ)
    val isAirborne = telemetry.phase != FlightPhase.LANDED
    val isScanningPhase = phase == ARSessionPhase.SEARCHING_QR || phase == ARSessionPhase.QR_DETECTED

    Box(modifier = Modifier.fillMaxSize()) {
        if (phase == ARSessionPhase.SPAWNED) {
            OffscreenSpaceshipArrow(
                indicator = offscreenIndicator,
                hudHidden = hudHidden,
                uiRotated = uiRotated
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar + Landscape Recommendation Toast
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Elongated White LEGO Brick Header with 4 Raised Studs
                    LegoBrickSurface(
                        variant = LegoBrickVariant.WHITE,
                        studCount = 4,
                        studWidth = 14.dp,
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LegoBrandMark(size = 26.dp)
                            Text(
                                text = stringResource(id = R.string.app_name),
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = BrickColors.Ink,
                                maxLines = 1
                            )

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(16.dp)
                                    .background(Color.Black.copy(alpha = 0.15f))
                            )

                            when (phase) {
                                ARSessionPhase.SPAWNED -> {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "ALT %.2fm · DIST %.2fm",
                                            telemetry.altitude,
                                            distanceFromOrigin
                                        ),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = BrickColors.Ink.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                ARSessionPhase.QR_DETECTED -> {
                                    val distTxt = telemetry.qrDistanceMeters?.let {
                                        String.format(Locale.US, " · %.2fm", it)
                                    } ?: ""
                                    Text(
                                        text = stringResource(R.string.hud_qr_locked) + distTxt,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrickColors.EmeraldDark,
                                        maxLines = 1
                                    )
                                }
                                else -> {
                                    Text(
                                        text = stringResource(
                                            if (phase == ARSessionPhase.STARTING) R.string.hud_starting_camera
                                            else R.string.hud_scanning_qr
                                        ),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = BrickColors.Ink.copy(alpha = 0.7f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Utility LEGO Brick Buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (phase == ARSessionPhase.SPAWNED) {
                            LegoBrickButton(
                                onClick = onResetGame,
                                variant = LegoBrickVariant.RED,
                                studCount = 2,
                                studWidth = 11.dp,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reset_game_button")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.hud_reset_game_desc),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            LegoBrickButton(
                                onClick = onToggleHud,
                                variant = LegoBrickVariant.WHITE,
                                studCount = 2,
                                studWidth = 11.dp,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_hud_button")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp)) {
                                    Icon(
                                        imageVector = if (hudHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        contentDescription = stringResource(
                                            if (hudHidden) R.string.hud_show_controls_desc else R.string.hud_hide_controls_desc
                                        ),
                                        tint = BrickColors.Ink,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        LegoBrickButton(
                            onClick = onExitAR,
                            variant = LegoBrickVariant.WHITE,
                            studCount = 2,
                            studWidth = 11.dp,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("exit_ar_button")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.hud_exit_ar_desc),
                                    tint = BrickColors.Ink,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Non-blocking temporary landscape recommendation toast
                if (showLandscapeTip) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .widthIn(max = 420.dp)
                            .shadow(6.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.88f))
                            .border(1.dp, Color.Black.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BrickColors.LegoYellow)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenRotation,
                                contentDescription = null,
                                tint = BrickColors.Ink,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.hud_landscape_tip_title),
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = BrickColors.Ink
                            )
                            Text(
                                text = stringResource(R.string.hud_landscape_tip_body),
                                fontSize = 11.sp,
                                color = BrickColors.Ink.copy(alpha = 0.75f)
                            )
                        }
                        IconButton(
                            onClick = onDismissLandscapeTip,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .testTag("dismiss_landscape_tip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.hud_dismiss_tip_desc),
                                tint = BrickColors.Ink.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Center QR Viewfinder & Non-Blocking Floating Alerts
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (isScanningPhase) {
                    val isDetected = phase == ARSessionPhase.QR_DETECTED
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(136.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (isDetected) BrickColors.LegoYellow.copy(alpha = 0.10f)
                                else Color.White.copy(alpha = 0.05f)
                            )
                            .border(
                                width = 2.dp,
                                color = if (isDetected) BrickColors.LegoYellow else BrickColors.LegoCyan.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(24.dp)
                            )
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(3.dp, CircleShape)
                                .clip(CircleShape)
                                .background(if (isDetected) BrickColors.LegoYellow else Color.White.copy(alpha = 0.82f))
                        ) {
                            Icon(
                                imageVector = if (isDetected) Icons.Rounded.CheckCircle else Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = BrickColors.Ink,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                if (telemetry.trackingLost) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FloatingAlertBanner(
                        iconColor = BrickColors.AmberDark,
                        borderColor = BrickColors.Amber.copy(alpha = 0.4f),
                        text = stringResource(R.string.hud_tracking_paused)
                    )
                }

                val rejectedMsg = telemetry.rejectedQrMessage
                if (!rejectedMsg.isNullOrBlank() && isScanningPhase) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FloatingAlertBanner(
                        iconColor = BrickColors.LegoRed,
                        borderColor = BrickColors.LegoRed.copy(alpha = 0.4f),
                        text = rejectedMsg
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FloatingAlertBanner(
                        iconColor = BrickColors.LegoRed,
                        borderColor = BrickColors.LegoRed.copy(alpha = 0.4f),
                        text = errorMessage
                    )
                }
            }

            // Bottom Area: QR Spawn Prompt OR Moulded LEGO Drone Controller
            if (isScanningPhase) {
                LegoBrickSurface(
                    variant = LegoBrickVariant.WHITE,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = 580.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (phase == ARSessionPhase.SEARCHING_QR) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = stringResource(R.string.hud_scan_prompt),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrickColors.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Authorized marker: ${QrConfig.AUTHORIZED_QR_CODE_VALUE}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = BrickColors.Ink.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = BrickColors.EmeraldDark,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.hud_qr_verified),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrickColors.EmeraldDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        val ready = phase == ARSessionPhase.QR_DETECTED
                        LegoBrickButton(
                            onClick = onSpawnAircraft,
                            enabled = ready,
                            variant = if (ready) LegoBrickVariant.RED else LegoBrickVariant.WHITE,
                            studCount = 0,
                            cornerRadius = 12.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("spawn_aircraft_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RocketLaunch,
                                    contentDescription = null,
                                    tint = if (ready) Color.White else BrickColors.Ink.copy(alpha = 0.45f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.hud_spawn_aircraft),
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (ready) Color.White else BrickColors.Ink.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            } else if (phase == ARSessionPhase.SPAWNED && !hudHidden) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Bottom-Left: Circular White LEGO Movement Joystick
                    VirtualJoystick(
                        disabled = !telemetry.enginesOn || !isAirborne,
                        onChange = onJoystickChange
                    )

                    // Bottom Center: 4 LEGO Brick Action Buttons + Wide Red SHOOT Brick
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ActionLegoBrick(
                                label = stringResource(R.string.hud_take_off),
                                icon = Icons.Rounded.ArrowUpward,
                                variant = LegoBrickVariant.YELLOW,
                                enabled = telemetry.phase != FlightPhase.HOVERING && telemetry.phase != FlightPhase.TAKING_OFF,
                                onClick = onTakeOff,
                                testTag = "take_off_button"
                            )
                            ActionLegoBrick(
                                label = stringResource(R.string.hud_land),
                                icon = Icons.Rounded.ArrowDownward,
                                variant = LegoBrickVariant.WHITE,
                                enabled = telemetry.phase != FlightPhase.LANDED && telemetry.phase != FlightPhase.LANDING,
                                onClick = onLand,
                                testTag = "land_button"
                            )
                            ActionLegoBrick(
                                label = stringResource(if (telemetry.enginesOn) R.string.hud_eng_on else R.string.hud_eng_off),
                                icon = Icons.Rounded.LocalFireDepartment,
                                variant = if (telemetry.enginesOn) LegoBrickVariant.YELLOW else LegoBrickVariant.WHITE,
                                enabled = true,
                                onClick = onToggleEngines,
                                testTag = "toggle_engines_button"
                            )
                            ActionLegoBrick(
                                label = stringResource(R.string.hud_home),
                                icon = Icons.Rounded.Undo,
                                variant = LegoBrickVariant.WHITE,
                                enabled = true,
                                onClick = onResetFlight,
                                contentDesc = stringResource(R.string.hud_home_desc),
                                testTag = "home_button"
                            )
                        }

                        // Wide Red LEGO Brick SHOOT Button with instant pointer-down firing
                        ShootLegoBrickButton(
                            onFireLaser = onFireLaser,
                            modifier = Modifier.width(248.dp)
                        )
                    }

                    // Bottom-Right: Vertical Altitude Lever above Horizontal Rotation Slider
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.padding(end = 4.dp)) {
                            VerticalAltitudeLever(
                                value = telemetry.throttle,
                                onChange = onThrottleChange
                            )
                        }
                        HorizontalRotationSlider(
                            onChange = onRotateRate
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingAlertBanner(
    iconColor: Color,
    borderColor: Color,
    text: String
) {
    Row(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .shadow(6.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.88f))
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = BrickColors.Ink
        )
    }
}

@Composable
private fun ActionLegoBrick(
    label: String,
    icon: ImageVector,
    variant: LegoBrickVariant,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    contentDesc: String? = null
) {
    LegoBrickButton(
        onClick = onClick,
        enabled = enabled,
        variant = variant,
        studCount = 2,
        studWidth = 11.dp,
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(
                if (contentDesc != null) Modifier.semantics { contentDescription = contentDesc }
                else Modifier
            )
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .width(50.dp)
                .height(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = BrickColors.Ink,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = BrickColors.Ink,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ShootLegoBrickButton(
    onFireLaser: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val lipOffset = if (pressed) 1.dp else 4.dp
    val topShift = if (pressed) 3.dp else 0.dp

    Box(
        modifier = modifier
            .height(50.dp)
            .padding(bottom = 4.dp)
            .semantics {
                role = Role.Button
                contentDescription = "Shoot laser"
            }
            .testTag("shoot_button")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onFireLaser()
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = lipOffset)
                .shadow(4.dp, shape)
                .clip(shape)
                .background(BrickColors.LegoRedLip)
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = topShift)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFF333D), BrickColors.LegoRed, Color(0xFFB30008))
                    )
                )
                .border(1.dp, Color(0xFFFF8287).copy(alpha = 0.55f), shape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LegoFaceStud(variant = LegoBrickVariant.RED, size = 14.dp)
                LegoFaceStud(variant = LegoBrickVariant.RED, size = 14.dp)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GpsFixed,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(id = R.string.hud_shoot),
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LegoFaceStud(variant = LegoBrickVariant.RED, size = 14.dp)
                LegoFaceStud(variant = LegoBrickVariant.RED, size = 14.dp)
            }
        }
    }
}
