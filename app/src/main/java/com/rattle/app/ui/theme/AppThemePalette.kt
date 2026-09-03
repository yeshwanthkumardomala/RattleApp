package com.rattle.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Dynamic UI/UX Theme Palette Model for Rattle.
 * Allows instant customization of the entire app interface across all screens.
 */
data class RattlePalette(
    val id: String,
    val displayName: String,
    val description: String,
    val primaryAccent: Color,
    val primaryAccentLight: Color,
    val primaryAccentDark: Color,
    val deepBackground: Color,
    val surfaceColor: Color,
    val cardColor: Color,
    val cardBorderColor: Color,
    val onSurfaceText: Color,
    val onSurfaceMuted: Color,
    val previewGradient: List<Color>
)

object RattlePalettes {
    val VintageBrass = RattlePalette(
        id = "VINTAGE_BRASS",
        displayName = "Vintage Brass & Navy",
        description = "Classic dark navy ledger with polished brass gold accents (Default)",
        primaryAccent = Color(0xFFD4AF37),
        primaryAccentLight = Color(0xFFEBD074),
        primaryAccentDark = Color(0xFFA68014),
        deepBackground = Color(0xFF0B1320),
        surfaceColor = Color(0xFF131F33),
        cardColor = Color(0xFF1A2A44),
        cardBorderColor = Color(0xFF263D60),
        onSurfaceText = Color(0xFFFAF7F0),
        onSurfaceMuted = Color(0xFF94A3B8),
        previewGradient = listOf(Color(0xFFD4AF37), Color(0xFF0B1320))
    )

    val EmeraldLedger = RattlePalette(
        id = "EMERALD_LEDGER",
        displayName = "Emerald Ledger",
        description = "Lush botanical emerald & jade on deep forest obsidian",
        primaryAccent = Color(0xFF10B981),
        primaryAccentLight = Color(0xFF34D399),
        primaryAccentDark = Color(0xFF059669),
        deepBackground = Color(0xFF071912),
        surfaceColor = Color(0xFF0C291E),
        cardColor = Color(0xFF133B2C),
        cardBorderColor = Color(0xFF1E5641),
        onSurfaceText = Color(0xFFF0FDF4),
        onSurfaceMuted = Color(0xFF86EFAC),
        previewGradient = listOf(Color(0xFF10B981), Color(0xFF071912))
    )

    val CyberAmber = RattlePalette(
        id = "CYBER_AMBER",
        displayName = "Cyber Amber & Carbon",
        description = "High-contrast neon solar amber with OLED carbon black",
        primaryAccent = Color(0xFFF59E0B),
        primaryAccentLight = Color(0xFFFBBF24),
        primaryAccentDark = Color(0xFFD97706),
        deepBackground = Color(0xFF0E0E10),
        surfaceColor = Color(0xFF18181B),
        cardColor = Color(0xFF27272A),
        cardBorderColor = Color(0xFF3F3F46),
        onSurfaceText = Color(0xFFFFFBEB),
        onSurfaceMuted = Color(0xFFA1A1AA),
        previewGradient = listOf(Color(0xFFF59E0B), Color(0xFF0E0E10))
    )

    val RoyalAmethyst = RattlePalette(
        id = "ROYAL_AMETHYST",
        displayName = "Royal Amethyst",
        description = "Ethereal luminous purple with velvety midnight violet",
        primaryAccent = Color(0xFFA855F7),
        primaryAccentLight = Color(0xFFC084FC),
        primaryAccentDark = Color(0xFF7E22CE),
        deepBackground = Color(0xFF0F0B1E),
        surfaceColor = Color(0xFF1A1333),
        cardColor = Color(0xFF261D47),
        cardBorderColor = Color(0xFF3B2E68),
        onSurfaceText = Color(0xFFFAF5FF),
        onSurfaceMuted = Color(0xFFC4B5FD),
        previewGradient = listOf(Color(0xFFA855F7), Color(0xFF0F0B1E))
    )

    val CrimsonNoir = RattlePalette(
        id = "CRIMSON_NOIR",
        displayName = "Crimson Noir",
        description = "Fiery ruby and rose gold on dark velvet charcoal",
        primaryAccent = Color(0xFFF43F5E),
        primaryAccentLight = Color(0xFFFB7185),
        primaryAccentDark = Color(0xFFBE123C),
        deepBackground = Color(0xFF17080B),
        surfaceColor = Color(0xFF260D12),
        cardColor = Color(0xFF38131B),
        cardBorderColor = Color(0xFF541C29),
        onSurfaceText = Color(0xFFFFF1F2),
        onSurfaceMuted = Color(0xFFFDA4AF),
        previewGradient = listOf(Color(0xFFF43F5E), Color(0xFF17080B))
    )

    val OceanicCyan = RattlePalette(
        id = "OCEANIC_CYAN",
        displayName = "Oceanic Abyss",
        description = "Bioluminescent cyan over deep oceanic abyss",
        primaryAccent = Color(0xFF06B6D4),
        primaryAccentLight = Color(0xFF22D3EE),
        primaryAccentDark = Color(0xFF0891B2),
        deepBackground = Color(0xFF07151E),
        surfaceColor = Color(0xFF0C2230),
        cardColor = Color(0xFF133347),
        cardBorderColor = Color(0xFF1E4C69),
        onSurfaceText = Color(0xFFECFEFF),
        onSurfaceMuted = Color(0xFF67E8F9),
        previewGradient = listOf(Color(0xFF06B6D4), Color(0xFF07151E))
    )

    val allPalettes = listOf(
        VintageBrass,
        EmeraldLedger,
        CyberAmber,
        RoyalAmethyst,
        CrimsonNoir,
        OceanicCyan
    )

    fun fromId(id: String?, customHex: String? = null): RattlePalette {
        if (id == "CUSTOM_HEX" && !customHex.isNullOrBlank()) {
            return createCustomPalette(customHex)
        }
        return allPalettes.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: VintageBrass
    }

    fun createCustomPalette(hex: String): RattlePalette {
        val parsedColor = try {
            val cleanHex = if (hex.startsWith("#")) hex else "#$hex"
            Color(android.graphics.Color.parseColor(cleanHex))
        } catch (_: Exception) {
            Color(0xFFD4AF37)
        }
        return RattlePalette(
            id = "CUSTOM_HEX",
            displayName = "Custom Accent ($hex)",
            description = "Personalized custom palette",
            primaryAccent = parsedColor,
            primaryAccentLight = parsedColor.copy(alpha = 0.85f),
            primaryAccentDark = parsedColor.copy(alpha = 0.65f),
            deepBackground = Color(0xFF0B1320),
            surfaceColor = Color(0xFF131F33),
            cardColor = Color(0xFF1A2A44),
            cardBorderColor = parsedColor.copy(alpha = 0.35f),
            onSurfaceText = Color(0xFFFAF7F0),
            onSurfaceMuted = Color(0xFF94A3B8),
            previewGradient = listOf(parsedColor, Color(0xFF0B1320))
        )
    }
}

val LocalRattlePalette = staticCompositionLocalOf { RattlePalettes.VintageBrass }
