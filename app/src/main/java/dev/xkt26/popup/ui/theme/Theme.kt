package dev.xkt26.popup.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.xkt26.popup.domain.ThemeMode

// Sampled directly from the Monster Airmars XKT26 charging case LED logo
val MonsterCyan = Color(0xFF34BEEC)
val MonsterCyanDark = Color(0xFF0E86B3)
val MonsterCyanSoft = Color(0x2834BEEC)
val MonsterCyanBorder = Color(0x5234BEEC)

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
        content = content
    )
}
