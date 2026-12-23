package com.zoozy.link.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Brand palette: warm pastels with a deep plum ink for readable contrast. */
object ZoozyColors {
    val Tangerine = Color(0xFFFF8A5B)
    val TangerineDark = Color(0xFFE5643A)
    val Mint = Color(0xFF4CC9B0)
    val MintDark = Color(0xFF2FA58E)
    val Lavender = Color(0xFF8E7CFF)
    val LavenderDark = Color(0xFF6A58E0)
    val Bubblegum = Color(0xFFFF7EB6)
    val BubblegumDark = Color(0xFFE0558F)
    val Sky = Color(0xFF5BB8FF)
    val SkyDark = Color(0xFF3392DD)
    val Sunflower = Color(0xFFFFC93C)
    val SunflowerDark = Color(0xFFE5A50F)
    val Cream = Color(0xFFFFF7EC)
    val Paper = Color(0xFFFFFFFF)
    val Ink = Color(0xFF3D2C4E)
    val InkSoft = Color(0xFF7A6A8A)
    val Line = Color(0xFFEDE2D6)
    val Danger = Color(0xFFFF5D6C)
    val DangerDark = Color(0xFFD93B4B)
    val Success = Color(0xFF5BCB6B)
    val SuccessDark = Color(0xFF3AA84B)
    val Coin = Color(0xFFFFC93C)
    val CoinDark = Color(0xFFE09A12)
    val Locked = Color(0xFFB9AFC4)
    val Scrim = Color(0x993D2C4E)
}

val Fredoka = FontFamily(
    Font(R.font.fredoka_regular, FontWeight.Normal),
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
)

private val ZoozyTypography = Typography(
    displayLarge = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 50.sp),
    displayMedium = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineLarge = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

private val ZoozyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** App-wide preferences that affect rendering. */
@Immutable
data class ZoozyUiPrefs(val reducedMotion: Boolean = false)

val LocalZoozyUiPrefs = staticCompositionLocalOf { ZoozyUiPrefs() }

@Composable
fun ZoozyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = ZoozyColors.Tangerine,
            onPrimary = Color.White,
            secondary = ZoozyColors.Mint,
            onSecondary = Color.White,
            tertiary = ZoozyColors.Lavender,
            background = ZoozyColors.Cream,
            onBackground = ZoozyColors.Ink,
            surface = ZoozyColors.Paper,
            onSurface = ZoozyColors.Ink,
            surfaceVariant = Color(0xFFFFEEDD),
            onSurfaceVariant = ZoozyColors.InkSoft,
            outline = ZoozyColors.Line,
            error = ZoozyColors.Danger,
        ),
        typography = ZoozyTypography,
        shapes = ZoozyShapes,
        content = content,
    )
}
