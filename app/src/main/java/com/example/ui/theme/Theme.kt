package com.example.ui.theme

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

data class TapDeckExtendedColors(
    val success: Color,
    val warning: Color,
    val cyanAccent: Color,
    val cardBorderActive: Color
)

val LocalTapDeckColors = staticCompositionLocalOf {
    TapDeckExtendedColors(
        success = EmeraldPulse,
        warning = AmberSignal,
        cyanAccent = ElectricCyan,
        cardBorderActive = ElectricCyan
    )
}

private val TapDeckDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnDarkPrimary,
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = EmeraldPulse,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = AmberSignal,
    onTertiary = Color(0xFF271702),
    background = ObsidianBackground,
    onBackground = TextDarkPrimary,
    surface = ObsidianSurface,
    onSurface = TextDarkPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextDarkSecondary,
    surfaceContainerHigh = ObsidianSurfaceElevated,
    outline = ObsidianOutline,
    error = CrimsonAlert,
    onError = Color(0xFF2B0610)
)

private val TapDeckLightColorScheme = lightColorScheme(
    primary = ElectricCyanDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF082F49),
    secondary = EmeraldDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = AmberDeep,
    onTertiary = Color.White,
    background = PorcelainBackground,
    onBackground = TextLightPrimary,
    surface = PorcelainSurface,
    onSurface = TextLightPrimary,
    surfaceVariant = PorcelainSurfaceVariant,
    onSurfaceVariant = TextLightSecondary,
    surfaceContainerHigh = Color(0xFFF1F5F9),
    outline = PorcelainOutline,
    error = CrimsonDeep,
    onError = Color.White
)

private val TapDeckShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TapDeckTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TapDeckDarkColorScheme else TapDeckLightColorScheme
    val extendedColors = if (darkTheme) {
        TapDeckExtendedColors(
            success = EmeraldPulse,
            warning = AmberSignal,
            cyanAccent = ElectricCyan,
            cardBorderActive = ElectricCyan
        )
    } else {
        TapDeckExtendedColors(
            success = EmeraldDeep,
            warning = AmberDeep,
            cyanAccent = ElectricCyanDeep,
            cardBorderActive = ElectricCyanDeep
        )
    }

    CompositionLocalProvider(LocalTapDeckColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TapDeckTypography,
            shapes = TapDeckShapes,
            content = content
        )
    }
}
