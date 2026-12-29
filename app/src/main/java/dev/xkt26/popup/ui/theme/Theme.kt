package dev.xkt26.popup.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xkt26.popup.R
import dev.xkt26.popup.domain.ThemeMode

// Sampled directly from the Monster Airmars XKT26 charging case LED logo
val MonsterCyan = Color(0xFF34BEEC)
val MonsterCyanDark = Color(0xFF0E86B3)
val MonsterCyanSoft = Color(0x2634BEEC)
val MonsterCyanBorder = Color(0x5234BEEC)
val AlertRed = Color(0xFFFF453A)

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

object DesignTokens {
    val CardRadius = 24.dp
    val TileRadius = 20.dp
    val ScreenHorizontalPadding = 18.dp
    val BentoGap = 12.dp
    val BorderAlphaDark = 0.08f
    val BorderAlphaLight = 0.55f

    val TabularNumberStyle = TextStyle(
        fontFamily = InterFontFamily,
        fontFeatureSettings = "tnum"
    )
}

private val BaseTypography = Typography()

private val AppTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = InterFontFamily),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = InterFontFamily),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = InterFontFamily),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = InterFontFamily),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = InterFontFamily),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        lineHeight = 32.sp
    ),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = InterFontFamily),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
        lineHeight = 20.sp
    ),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = InterFontFamily),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = InterFontFamily),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    ),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = InterFontFamily),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = InterFontFamily),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = InterFontFamily),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        lineHeight = 16.sp
    )
)

private val DarkColors = darkColorScheme(
    primary = MonsterCyan,
    onPrimary = Color(0xFF05131A),
    background = Color(0xFF0A0B0E),
    onBackground = Color(0xFFF4F7FA),
    surface = Color(0xFF14161A),
    onSurface = Color(0xFFF4F7FA),
    surfaceVariant = Color(0xFF1D2026),
    onSurfaceVariant = Color(0xFF8A94A3),
    outline = Color(0xFF2B313B)
)

private val LightColors = lightColorScheme(
    primary = MonsterCyanDark,
    onPrimary = Color.White,
    background = Color(0xFFF2F5F8),
    onBackground = Color(0xFF0F141A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F141A),
    surfaceVariant = Color(0xFFE6ECF2),
    onSurfaceVariant = Color(0xFF5D6977),
    outline = Color(0xFFCBD5E0)
)

@Composable
fun Xkt26Theme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
