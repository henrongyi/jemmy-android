package com.alloy.chat.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.alloy.chat.core.datastore.ThemeMode
import com.alloy.chat.core.datastore.ThemePalette

val LocalThemePalette = staticCompositionLocalOf { ThemePalette.NEUTRAL }

private val LightBase = lightColorScheme(
    primary = Color(0xFF111111),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDEDED),
    onPrimaryContainer = Color(0xFF111111),
    secondary = Color(0xFF5F6368),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F1F1),
    onSecondaryContainer = Color(0xFF1F1F1F),
    tertiary = Color(0xFF5F6368),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF2F2F2),
    onTertiaryContainer = Color(0xFF1F1F1F),
    background = Color.White,
    onBackground = Color(0xFF111111),
    surface = Color.White,
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFF3F3F3),
    onSurfaceVariant = Color(0xFF6F6F6F),
    outline = Color(0xFFDCDCDC),
    outlineVariant = Color(0xFFEAEAEA),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF8DEDA),
    onErrorContainer = Color(0xFF4A140F),
    inverseSurface = Color(0xFF1F1F1F),
    inverseOnSurface = Color.White
)

private val DarkBase = darkColorScheme(
    primary = Color(0xFFEDEDED),
    onPrimary = Color(0xFF111111),
    primaryContainer = Color(0xFF303030),
    onPrimaryContainer = Color(0xFFF4F4F4),
    secondary = Color(0xFFBDBDBD),
    onSecondary = Color(0xFF111111),
    secondaryContainer = Color(0xFF272727),
    onSecondaryContainer = Color(0xFFF2F2F2),
    tertiary = Color(0xFFBDBDBD),
    onTertiary = Color(0xFF111111),
    tertiaryContainer = Color(0xFF272727),
    onTertiaryContainer = Color(0xFFF2F2F2),
    background = Color(0xFF0C0C0C),
    onBackground = Color(0xFFF4F4F4),
    surface = Color(0xFF1C1C1C),
    onSurface = Color(0xFFF5F5F5),
    surfaceVariant = Color(0xFF1F1F1F),
    onSurfaceVariant = Color(0xFFB8B8B8),
    outline = Color(0xFF5A5A5A),
    outlineVariant = Color(0xFF3A3A3A),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF5C2018),
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color.White,
    inverseOnSurface = Color(0xFF111111)
)

private fun accentFor(palette: ThemePalette): Color = when (palette) {
    ThemePalette.BLUE -> Color(0xFF2563EB)
    ThemePalette.GREEN -> Color(0xFF147A4B)
    ThemePalette.ORANGE -> Color(0xFFC45F1B)
    ThemePalette.RED -> Color(0xFFC92A2A)
    ThemePalette.MATERIAL,
    ThemePalette.NEUTRAL -> Color(0xFF111111)
}

private fun lightManualScheme(palette: ThemePalette) = LightBase.let { base ->
    val accent = accentFor(palette)
    val subtle = accent.copy(alpha = if (palette == ThemePalette.NEUTRAL) 0.045f else 0.07f).compositeOver(Color.White)
    val container = accent.copy(alpha = if (palette == ThemePalette.NEUTRAL) 0.08f else 0.12f).compositeOver(Color.White)
    val outline = accent.copy(alpha = 0.10f).compositeOver(Color.White)
    base.copy(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = container,
        onPrimaryContainer = Color(0xFF111111),
        secondary = accent,
        secondaryContainer = subtle,
        tertiaryContainer = container,
        surfaceVariant = base.surfaceVariant,
        outlineVariant = if (palette == ThemePalette.NEUTRAL) base.outlineVariant else outline,
        surfaceTint = Color.Transparent
    )
}

private fun darkManualScheme(palette: ThemePalette) = DarkBase.let { base ->
    val accent = when (palette) {
        ThemePalette.BLUE -> Color(0xFF8AB4FF)
        ThemePalette.GREEN -> Color(0xFF7FD8A4)
        ThemePalette.ORANGE -> Color(0xFFFFB978)
        ThemePalette.RED -> Color(0xFFFF9A9A)
        ThemePalette.MATERIAL,
        ThemePalette.NEUTRAL -> Color(0xFFEDEDED)
    }
    val bg = Color(0xFF0C0C0C)
    val subtle = accent.copy(alpha = if (palette == ThemePalette.NEUTRAL) 0.14f else 0.16f).compositeOver(bg)
    val container = accent.copy(alpha = if (palette == ThemePalette.NEUTRAL) 0.18f else 0.22f).compositeOver(bg)
    base.copy(
        primary = accent,
        onPrimary = Color(0xFF111111),
        primaryContainer = container,
        onPrimaryContainer = Color(0xFFF5F5F5),
        secondary = accent,
        secondaryContainer = subtle,
        tertiaryContainer = container,
        surfaceVariant = base.surfaceVariant,
        outlineVariant = if (palette == ThemePalette.NEUTRAL) base.outlineVariant else accent.copy(alpha = 0.14f).compositeOver(bg),
        surfaceTint = Color.Transparent
    )
}

@Composable
fun AlloyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themePalette: ThemePalette = ThemePalette.NEUTRAL,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val context = LocalContext.current
    val colorScheme = when {
        themePalette == ThemePalette.MATERIAL && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkManualScheme(themePalette)
        else -> lightManualScheme(themePalette)
    }

    val typography = Typography(
        displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 42.sp, lineHeight = 48.sp, fontWeight = FontWeight.Medium),
        headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 27.sp, lineHeight = 33.sp, fontWeight = FontWeight.Medium),
        headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
        titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
        titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
        bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
        bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
        labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
    )
    CompositionLocalProvider(LocalThemePalette provides themePalette) {
        MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
    }
}
