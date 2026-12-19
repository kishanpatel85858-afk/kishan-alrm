package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode { DARK, LIGHT, SYSTEM }

enum class AccentTheme(
    val displayName: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val isProOnly: Boolean
) {
    COSMIC_NEON("Cosmic Neon", NeonPurple, ElectricBlue, CobaltBlue, false),
    CYBER_EMERALD("Cyber Emerald", CyberEmerald, CyberTeal, ElectricBlue, true),
    SOLAR_FLARE("Solar Flare", SolarOrange, SolarGold, CrimsonAlert, true),
    MIDNIGHT_GOLD("Midnight Gold", MidnightGold, MidnightViolet, NeonPurple, true)
}

data class KishanExtendedColors(
    val accentPrimary: Color,
    val accentSecondary: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val success: Color,
    val warning: Color,
    val isDark: Boolean
)

val LocalExtendedColors = staticCompositionLocalOf {
    KishanExtendedColors(
        accentPrimary = NeonPurple,
        accentSecondary = ElectricBlue,
        glassSurface = GlassSurface,
        glassBorder = GlassBorderLight,
        success = EmeraldSuccess,
        warning = AmberGlow,
        isDark = true
    )
}

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun KishanAlarmTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentTheme: AccentTheme = AccentTheme.COSMIC_NEON,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accentTheme.primary,
            onPrimary = Color.White,
            primaryContainer = accentTheme.primary.copy(alpha = 0.22f),
            onPrimaryContainer = TextPrimaryDark,
            secondary = accentTheme.secondary,
            onSecondary = VoidBlack,
            secondaryContainer = accentTheme.secondary.copy(alpha = 0.18f),
            onSecondaryContainer = TextPrimaryDark,
            tertiary = accentTheme.tertiary,
            onTertiary = Color.White,
            background = VoidBlack,
            onBackground = TextPrimaryDark,
            surface = CosmicNight,
            onSurface = TextPrimaryDark,
            surfaceVariant = GlassSurface,
            onSurfaceVariant = TextSecondaryDark,
            outline = GlassBorderLight,
            error = CrimsonAlert,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = DeepPurple,
            onPrimary = Color.White,
            primaryContainer = NeonPurple.copy(alpha = 0.14f),
            onPrimaryContainer = TextPrimaryLight,
            secondary = CobaltBlue,
            onSecondary = Color.White,
            secondaryContainer = ElectricBlue.copy(alpha = 0.14f),
            onSecondaryContainer = TextPrimaryLight,
            tertiary = accentTheme.tertiary,
            onTertiary = Color.White,
            background = LightBackground,
            onBackground = TextPrimaryLight,
            surface = LightSurface,
            onSurface = TextPrimaryLight,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = TextSecondaryLight,
            outline = Color(0x260F172A),
            error = CrimsonAlert,
            onError = Color.White
        )
    }

    val extendedColors = KishanExtendedColors(
        accentPrimary = accentTheme.primary,
        accentSecondary = accentTheme.secondary,
        glassSurface = if (isDark) GlassSurface.copy(alpha = 0.78f) else LightSurface.copy(alpha = 0.92f),
        glassBorder = if (isDark) GlassBorderLight else Color(0x1F3A86FF),
        success = EmeraldSuccess,
        warning = AmberGlow,
        isDark = isDark
    )

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
