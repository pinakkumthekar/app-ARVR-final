package com.example.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ar.QrCodeGenerator
import com.example.config.QrConfig
import com.example.model.XRSupportInfo
import com.example.model.XRSupportStatus
import com.example.render.SpaceshipPreviewCanvas
import com.example.ui.components.LegoBrandMark
import com.example.ui.theme.BrickColors
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun WelcomeScreen(
    supportInfo: XRSupportInfo,
    isStarting: Boolean,
    errorMessage: String?,
    onStartAR: () -> Unit,
    onRecheckSupport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSupported = supportInfo.status == XRSupportStatus.SUPPORTED
    val isChecking = supportInfo.status == XRSupportStatus.CHECKING
    var menuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrickColors.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Compact BrickShip Header + Secondary Menu Trigger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LegoBrandMark(size = 36.dp)
                    Text(
                        text = stringResource(id = R.string.brand_name),
                        fontFamily = ChakraPetchFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = BrickColors.Ink
                    )
                }

                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(BrickColors.Surface)
                        .border(1.dp, Color.Black.copy(alpha = 0.1f), CircleShape)
                        .testTag("menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(id = R.string.menu_button_desc),
                        tint = BrickColors.Ink.copy(alpha = 0.78f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 2. Short Heading with Yellow Highlight Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(id = R.string.hero_title_prefix),
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            lineHeight = 29.sp,
                            color = BrickColors.Ink,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .shadow(2.dp, RoundedCornerShape(8.dp))
                                .clip(RoundedCornerShape(8.dp))
                                .background(BrickColors.LegoYellow)
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.hero_title_accent),
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = BrickColors.Ink
                            )
                        }
                    }
                }

                // 3. Interactive 3D Spaceship Model Card with LEGO stud-grid backdrop
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 210.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(BrickColors.Surface)
                        .border(1.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val spacing = 24.dp.toPx()
                        val radius = 2.5.dp.toPx()
                        val dotColor = Color(0xFF111111).copy(alpha = 0.065f)
                        var y = spacing * 0.5f
                        while (y < size.height) {
                            var x = spacing * 0.5f
                            while (x < size.width) {
                                drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                                x += spacing
                            }
                            y += spacing
                        }
                    }

                    SpaceshipPreviewCanvas(modifier = Modifier.fillMaxSize())
                }

                // Error or unsupported device banner (shown only when required)
                if (!errorMessage.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(BrickColors.LegoRed.copy(alpha = 0.1f))
                            .border(1.dp, BrickColors.LegoRed.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = BrickColors.LegoRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8A0007),
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else if (!isChecking && !isSupported) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFFFFBEB))
                            .border(1.dp, BrickColors.Amber.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = BrickColors.AmberDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = supportInfo.headline,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = BrickColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = stringResource(id = R.string.recheck_action),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = BrickColors.LegoRed,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onRecheckSupport)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("recheck_support_button")
                        )
                    }
                }

                // 4. Two Compact Side-by-Side Game Mode Cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Solo Play (Active Yellow)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .shadow(3.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(BrickColors.LegoYellow)
                            .border(1.dp, BrickColors.Ink.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                            .testTag("solo_mode_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.85f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Gamepad,
                                        contentDescription = null,
                                        tint = BrickColors.Ink,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = BrickColors.Ink,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Column {
                                Text(
                                    text = stringResource(id = R.string.mode_solo_title),
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = BrickColors.Ink
                                )
                                Text(
                                    text = stringResource(id = R.string.mode_solo_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrickColors.Ink.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }

                    // Battle Mode (Disabled / Coming Soon)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .background(BrickColors.Surface)
                            .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.8f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = BrickColors.Ink.copy(alpha = 0.6f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(BrickColors.Bg)
                                        .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.mode_coming_soon),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrickColors.Ink.copy(alpha = 0.68f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Column {
                                Text(
                                    text = stringResource(id = R.string.mode_battle_title),
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = BrickColors.Ink.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = stringResource(id = R.string.mode_battle_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrickColors.Ink.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }
                }

                // 5. Primary LEGO Red Start AR Experience CTA
                val ctaEnabled = !isStarting && !isChecking && isSupported
                val interactionSource = remember { MutableInteractionSource() }
                val ctaPressed by interactionSource.collectIsPressedAsState()
                val lipOffset = if (ctaEnabled && ctaPressed) 2.dp else 4.dp
                val topShift = if (ctaEnabled && ctaPressed) 2.dp else 0.dp

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    if (ctaEnabled) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .offset(y = lipOffset)
                                .clip(RoundedCornerShape(16.dp))
                                .background(BrickColors.LegoRedDark)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .offset(y = topShift)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (ctaEnabled) BrickColors.LegoRed else BrickColors.Surface)
                            .then(
                                if (!ctaEnabled) {
                                    Modifier.border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(
                                enabled = ctaEnabled,
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true),
                                role = Role.Button,
                                onClick = onStartAR
                            )
                            .padding(horizontal = 24.dp)
                            .testTag("start_ar_button")
                    ) {
                        when {
                            isStarting -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = BrickColors.Ink.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(id = R.string.cta_starting_ar),
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = BrickColors.Ink.copy(alpha = 0.55f)
                                )
                            }
                            isChecking -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = BrickColors.Ink.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(id = R.string.cta_checking_ar),
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = BrickColors.Ink.copy(alpha = 0.55f)
                                )
                            }
                            isSupported -> {
                                Text(
                                    text = stringResource(id = R.string.cta_start_ar),
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ArrowOutward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            else -> {
                                Text(
                                    text = stringResource(id = R.string.cta_unavailable_ar),
                                    fontFamily = ChakraPetchFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = BrickColors.Ink.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (menuOpen) {
        LaunchMarkerSetupDialog(
            supportInfo = supportInfo,
            onRecheckSupport = onRecheckSupport,
            onDismiss = { menuOpen = false }
        )
    }
}

@Composable
private fun LaunchMarkerSetupDialog(
    supportInfo: XRSupportInfo,
    onRecheckSupport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var downloading by remember { mutableStateOf(false) }

    val markerCm = (QrConfig.QR_MARKER_SIZE_METERS * 100f).roundToInt()
    val isSupported = supportInfo.status == XRSupportStatus.SUPPORTED
    val isChecking = supportInfo.status == XRSupportStatus.CHECKING

    LaunchedEffect(Unit) {
        qrBitmap = QrCodeGenerator.generateQrBitmap(QrConfig.AUTHORIZED_QR_CODE_VALUE, 600)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = BrickColors.Bg,
            tonalElevation = 8.dp,
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LegoBrandMark(size = 28.dp)
                        Text(
                            text = stringResource(id = R.string.menu_title),
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = BrickColors.Ink
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(BrickColors.Surface)
                            .border(1.dp, Color.Black.copy(alpha = 0.1f), CircleShape)
                            .testTag("close_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(id = R.string.menu_close_desc),
                            tint = BrickColors.Ink,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Printable QR Code Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BrickColors.Surface)
                        .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .padding(6.dp)
                    ) {
                        val bmp = qrBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = QrConfig.AUTHORIZED_QR_CODE_VALUE,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column {
                            Text(
                                text = stringResource(id = R.string.qr_card_title),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = BrickColors.Ink
                            )
                            Text(
                                text = "${QrConfig.AUTHORIZED_QR_CODE_VALUE} · ${markerCm}×${markerCm} cm",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = BrickColors.Ink.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .border(1.dp, Color.Black.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .clickable(enabled = !downloading) {
                                    downloading = true
                                    scope.launch {
                                        val ok = QrCodeGenerator.saveQrPngToPictures(context)
                                        downloading = false
                                        val msgRes = if (ok) R.string.qr_saved_toast else R.string.qr_save_failed_toast
                                        Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("download_qr_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = BrickColors.Ink,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(
                                    id = if (downloading) R.string.qr_downloading_button else R.string.qr_download_button
                                ),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrickColors.Ink
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.Black.copy(alpha = 0.1f))

                // 3-step concise instructions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Print, contentDescription = null, tint = BrickColors.Ink, modifier = Modifier.size(15.dp))
                            Text(stringResource(R.string.step_1_title), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrickColors.Ink)
                        }
                        Text("${markerCm} × ${markerCm} cm flat on table", fontSize = 11.sp, lineHeight = 14.sp, color = BrickColors.Ink.copy(alpha = 0.65f))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = BrickColors.LegoRed, modifier = Modifier.size(15.dp))
                            Text(stringResource(R.string.step_2_title), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrickColors.Ink)
                        }
                        Text(stringResource(R.string.step_2_desc), fontSize = 11.sp, lineHeight = 14.sp, color = BrickColors.Ink.copy(alpha = 0.65f))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = BrickColors.CyanDark, modifier = Modifier.size(15.dp))
                            Text(stringResource(R.string.step_3_title), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrickColors.Ink)
                        }
                        Text(stringResource(R.string.step_3_desc), fontSize = 11.sp, lineHeight = 14.sp, color = BrickColors.Ink.copy(alpha = 0.65f))
                    }
                }

                HorizontalDivider(color = Color.Black.copy(alpha = 0.1f))

                // ARCore Capability Status Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BrickColors.Surface)
                        .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when {
                        isChecking -> CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = BrickColors.CyanDark
                        )
                        isSupported -> Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = BrickColors.Emerald,
                            modifier = Modifier.size(20.dp)
                        )
                        else -> Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = BrickColors.AmberDark,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = supportInfo.headline,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrickColors.Ink,
                                modifier = Modifier.weight(1f)
                            )
                            if (!isChecking && !isSupported) {
                                Text(
                                    text = stringResource(id = R.string.recheck_action),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrickColors.LegoRed,
                                    modifier = Modifier
                                        .clickable(onClick = onRecheckSupport)
                                        .padding(start = 8.dp)
                                )
                            }
                        }
                        Text(
                            text = supportInfo.detail,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = BrickColors.Ink.copy(alpha = 0.72f)
                        )
                        if (supportInfo.recommendations.isNotEmpty()) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = Color.Black.copy(alpha = 0.1f)
                            )
                            supportInfo.recommendations.forEach { tip ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Explore,
                                        contentDescription = null,
                                        tint = BrickColors.Ink.copy(alpha = 0.55f),
                                        modifier = Modifier.size(14.dp).padding(top = 2.dp)
                                    )
                                    Text(
                                        text = tip,
                                        fontSize = 12.sp,
                                        color = BrickColors.Ink.copy(alpha = 0.65f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
