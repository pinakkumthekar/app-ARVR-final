package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

object BrickColors {
    val Bg = Color(0xFFFAF9F6)
    val Surface = Color(0xFFF0EFEC)
    val Ink = Color(0xFF111111)
    val LegoRed = Color(0xFFE3000B)
    val LegoRedDark = Color(0xFFA60008)
    val LegoRedLip = Color(0xFF7E0006)
    val LegoYellow = Color(0xFFFFED00)
    val LegoYellowDark = Color(0xFFE6B800)
    val LegoYellowLip = Color(0xFFB89000)
    val LegoWhiteTop = Color(0xFFFFFFFF)
    val LegoWhiteMid = Color(0xFFF5F4F0)
    val LegoWhiteBot = Color(0xFFE2E0DA)
    val LegoWhiteLip = Color(0xFFBDBAB1)
    val LegoCyan = Color(0xFF29DDF5)
    val Emerald = Color(0xFF10B981)
    val EmeraldDark = Color(0xFF047857)
    val Amber = Color(0xFFF59E0B)
    val AmberDark = Color(0xFFD97706)
    val CyanDark = Color(0xFF0891B2)
}

val ChakraPetchFontFamily = FontFamily(
    Font(R.font.chakra_petch, FontWeight.Normal),
    Font(R.font.chakra_petch, FontWeight.Medium),
    Font(R.font.chakra_petch, FontWeight.SemiBold),
    Font(R.font.chakra_petch, FontWeight.Bold)
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private val BrickLightColorScheme = lightColorScheme(
    primary = BrickColors.LegoRed,
    onPrimary = Color.White,
    secondary = BrickColors.LegoYellow,
    onSecondary = BrickColors.Ink,
    tertiary = BrickColors.LegoCyan,
    background = BrickColors.Bg,
    onBackground = BrickColors.Ink,
    surface = BrickColors.Surface,
    onSurface = BrickColors.Ink,
    surfaceVariant = BrickColors.Surface,
    onSurfaceVariant = BrickColors.Ink.copy(alpha = 0.72f),
    error = BrickColors.LegoRed,
    onError = Color.White
)

val BrickTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = ChakraPetchFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = ChakraPetchFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = ChakraPetchFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = ChakraPetchFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun BrickShipTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BrickLightColorScheme,
        typography = BrickTypography,
        content = content
    )
}
