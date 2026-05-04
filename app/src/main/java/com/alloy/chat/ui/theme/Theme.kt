package com.alloy.chat.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.alloy.chat.R
import com.alloy.chat.core.datastore.ThemeMode
import com.alloy.chat.core.datastore.ThemePalette

private val ClaudeDarkColors = darkColorScheme(
    primary = Color(0xFFAE5630),
    onPrimary = Color(0xFFFFFBF6),
    primaryContainer = Color(0xFF5C2F1F),
    onPrimaryContainer = Color(0xFFFFE0CE),
    background = Color(0xFF2B2A27),
    onBackground = Color(0xFFF4F1E8),
    surface = Color(0xFF30302D),
    onSurface = Color(0xFFF4F1E8),
    surfaceVariant = Color(0xFF393937),
    onSurfaceVariant = Color(0xFFD0C8BB),
    outline = Color(0xFF6F6860),
    outlineVariant = Color(0xFF47443F),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF5C2018),
    onErrorContainer = Color(0xFFFFDAD6),
    secondaryContainer = Color(0xFF393937),
    onSecondaryContainer = Color(0xFFF1EDE4),
    tertiaryContainer = Color(0xFF403A33),
    onTertiaryContainer = Color(0xFFF8E8D8),
    inverseSurface = Color(0xFFF5F5F0),
    inverseOnSurface = Color(0xFF272622)
)

private val ClaudeLightColors = lightColorScheme(
    primary = Color(0xFFAE5630),
    onPrimary = Color(0xFFFFFBF7),
    primaryContainer = Color(0xFFE8C7B7),
    onPrimaryContainer = Color(0xFF35150A),
    background = Color(0xFFF5F5F0),
    onBackground = Color(0xFF25231F),
    surface = Color(0xFFFFFEF8),
    onSurface = Color(0xFF25231F),
    surfaceVariant = Color(0xFFDDD9CE),
    onSurfaceVariant = Color(0xFF6C655D),
    outline = Color(0xFFC9C1B4),
    outlineVariant = Color(0xFFE6E0D4),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF6D6CF),
    onErrorContainer = Color(0xFF4A140F),
    secondaryContainer = Color(0xFFDDD9CE),
    onSecondaryContainer = Color(0xFF2E2A24),
    tertiaryContainer = Color(0xFFECE6D8),
    onTertiaryContainer = Color(0xFF302920),
    inverseSurface = Color(0xFF2B2A27),
    inverseOnSurface = Color(0xFFF5F5F0)
)

private val DeepSeekDarkColors = darkColorScheme(
    primary = Color(0xFF7C95FF),
    onPrimary = Color(0xFF07133D),
    primaryContainer = Color(0xFF1D2B66),
    onPrimaryContainer = Color(0xFFE3E8FF),
    background = Color(0xFF0F1423),
    onBackground = Color(0xFFE9ECF8),
    surface = Color(0xFF171D2F),
    onSurface = Color(0xFFE9ECF8),
    surfaceVariant = Color(0xFF222A40),
    onSurfaceVariant = Color(0xFFC2C8DD),
    outline = Color(0xFF596173),
    outlineVariant = Color(0xFF30384F),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF5A1F1B),
    onErrorContainer = Color(0xFFFFDAD6),
    secondaryContainer = Color(0xFF20283D),
    onSecondaryContainer = Color(0xFFE5EAFF),
    tertiaryContainer = Color(0xFF172F3D),
    onTertiaryContainer = Color(0xFFD2F2FF),
    inverseSurface = Color(0xFFEFF2FF),
    inverseOnSurface = Color(0xFF141A2A)
)

private val DeepSeekLightColors = lightColorScheme(
    primary = Color(0xFF4D6BFE),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5EAFF),
    onPrimaryContainer = Color(0xFF101B4D),
    background = Color(0xFFF7F8FF),
    onBackground = Color(0xFF171B2A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171B2A),
    surfaceVariant = Color(0xFFE8ECF9),
    onSurfaceVariant = Color(0xFF596174),
    outline = Color(0xFFC8CEDD),
    outlineVariant = Color(0xFFE0E5F2),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF7DAD7),
    onErrorContainer = Color(0xFF4A140F),
    secondaryContainer = Color(0xFFE9EDFB),
    onSecondaryContainer = Color(0xFF1D263F),
    tertiaryContainer = Color(0xFFE4F3FA),
    onTertiaryContainer = Color(0xFF162A34),
    inverseSurface = Color(0xFF202638),
    inverseOnSurface = Color(0xFFF0F3FF)
)

@Composable
fun AlloyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themePalette: ThemePalette = ThemePalette.CLAUDE,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val colorScheme = when (themePalette) {
        ThemePalette.CLAUDE -> if (darkTheme) ClaudeDarkColors else ClaudeLightColors
        ThemePalette.DEEPSEEK -> if (darkTheme) DeepSeekDarkColors else DeepSeekLightColors
    }
    val appFont = FontFamily(
        Font(R.font.noto_sans_cjk_sc_regular, FontWeight.Normal),
        Font(R.font.noto_sans_cjk_sc_medium, FontWeight.Medium),
        Font(R.font.noto_sans_cjk_sc_medium, FontWeight.SemiBold),
        Font(R.font.noto_sans_cjk_sc_medium, FontWeight.Bold)
    )
    val typography = Typography(
        displayLarge = TextStyle(fontFamily = appFont, fontSize = 52.sp, lineHeight = 58.sp, fontWeight = FontWeight.Medium),
        headlineLarge = TextStyle(fontFamily = appFont, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Medium),
        headlineMedium = TextStyle(fontFamily = appFont, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Medium),
        titleLarge = TextStyle(fontFamily = appFont, fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium),
        titleMedium = TextStyle(fontFamily = appFont, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium),
        titleSmall = TextStyle(fontFamily = appFont, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontFamily = appFont, fontSize = 16.sp, lineHeight = 25.sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontFamily = appFont, fontSize = 14.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
        bodySmall = TextStyle(fontFamily = appFont, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
        labelLarge = TextStyle(fontFamily = appFont, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontFamily = appFont, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontFamily = appFont, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
    )
    MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
}
