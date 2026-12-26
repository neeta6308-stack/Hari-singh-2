package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Midnight Indigo Spectrum Surfaces
val VoidIndigo = Color(0xFF0A1026)
val DeepSpace = Color(0xFF0F1633)
val ArenaGlass = Color(0xFF131B3A)
val GlassElevated = Color(0xFF1C264F)
val GlassBorder = Color(0xFF2D3C75)
val GridDotColor = Color(0xFF233060)

// Ink & Contrast Neutrals
val IvoryInk = Color(0xFFF8F4EC)
val MutedMist = Color(0xFF9AA8CE)
val SubtleSlate = Color(0xFF6473A3)

// Signature Refracted Spectrum Accents
val SolarAmber = Color(0xFFFFB830)
val CoralSunset = Color(0xFFFF6B4A)
val MagentaPulse = Color(0xFFFF4D8D)
val VioletPrism = Color(0xFFA26BFF)
val ElectricSky = Color(0xFF4DB5FF)
val SeafoamMint = Color(0xFF3CE3B5)
val DangerCrimson = Color(0xFFFF3B5C)

/** Returns a vivid spectrum color matching a prism block's remaining hit points. */
fun prismColorForHp(hp: Int, maxTierRef: Int = 24): Color {
    val ratio = (hp.toFloat() / maxTierRef.coerceAtLeast(10)).coerceIn(0f, 1.5f)
    return when {
        hp <= 2 -> SeafoamMint
        hp <= 5 || ratio < 0.22f -> ElectricSky
        hp <= 10 || ratio < 0.42f -> SolarAmber
        hp <= 18 || ratio < 0.68f -> CoralSunset
        hp <= 30 || ratio < 0.98f -> MagentaPulse
        else -> VioletPrism
    }
}
