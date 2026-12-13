package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.CardColorPreset

// Core Dark Wallet Surfaces
val ObsidianBackground = Color(0xFF0B0F17)
val ObsidianSurface = Color(0xFF111827)
val ObsidianSurfaceVariant = Color(0xFF1A2334)
val ObsidianSurfaceElevated = Color(0xFF222E44)
val ObsidianOutline = Color(0xFF2E3C56)

// Light Wallet Surfaces
val PorcelainBackground = Color(0xFFF4F7FB)
val PorcelainSurface = Color(0xFFFFFFFF)
val PorcelainSurfaceVariant = Color(0xFFE7EEF7)
val PorcelainOutline = Color(0xFFC8D5E6)

// Brand & Semantic Accents
val ElectricCyan = Color(0xFF38BDF8)
val ElectricCyanDeep = Color(0xFF0284C7)
val EmeraldPulse = Color(0xFF34D399)
val EmeraldDeep = Color(0xFF059669)
val AmberSignal = Color(0xFFFBBF24)
val AmberDeep = Color(0xFFD97706)
val CrimsonAlert = Color(0xFFFB7185)
val CrimsonDeep = Color(0xFFE11D48)

val OnDarkPrimary = Color(0xFF04131E)
val TextDarkPrimary = Color(0xFFF1F5F9)
val TextDarkSecondary = Color(0xFF94A3B8)
val TextLightPrimary = Color(0xFF0F172A)
val TextLightSecondary = Color(0xFF475569)

data class CardGradientPalette(
    val start: Color,
    val end: Color,
    val accent: Color,
    val content: Color
)

fun CardColorPreset.toGradientPalette(): CardGradientPalette = when (this) {
    CardColorPreset.MIDNIGHT_CYAN -> CardGradientPalette(
        start = Color(0xFF0F2942),
        end = Color(0xFF0B1528),
        accent = Color(0xFF38BDF8),
        content = Color(0xFFF8FAFC)
    )
    CardColorPreset.EMERALD_PULSE -> CardGradientPalette(
        start = Color(0xFF064E3B),
        end = Color(0xFF062822),
        accent = Color(0xFF34D399),
        content = Color(0xFFF0FDF4)
    )
    CardColorPreset.SUNSET_AMBER -> CardGradientPalette(
        start = Color(0xFF78350F),
        end = Color(0xFF291408),
        accent = Color(0xFFFBBF24),
        content = Color(0xFFFFFBEB)
    )
    CardColorPreset.CRIMSON_VELVET -> CardGradientPalette(
        start = Color(0xFF6B102E),
        end = Color(0xFF270815),
        accent = Color(0xFFFB7185),
        content = Color(0xFFFFF1F2)
    )
    CardColorPreset.TITANIUM_SLATE -> CardGradientPalette(
        start = Color(0xFF334155),
        end = Color(0xFF1E293B),
        accent = Color(0xFFCBD5E1),
        content = Color(0xFFF8FAFC)
    )
    CardColorPreset.VIOLET_NEON -> CardGradientPalette(
        start = Color(0xFF3B1D6E),
        end = Color(0xFF1B0D3B),
        accent = Color(0xFFA78BFA),
        content = Color(0xFFF5F3FF)
    )
}
