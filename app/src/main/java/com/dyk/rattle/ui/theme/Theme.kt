package com.dyk.rattle.ui.theme

import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dyk.rattle.R

/*
 * Rattle design tokens.
 * Colours come from the Rattle icon (deep pine + emerald) on warm neutrals. One accent only;
 * red is reserved for errors/overspending and green for income/under-budget.
 */

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun plex(weight: Int) = Font(
    R.font.plex_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Plex = FontFamily(plex(400), plex(500), plex(600), plex(700))

private val Light = lightColorScheme(
    primary = Color(0xFF10483B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5EADF),
    onPrimaryContainer = Color(0xFF07291F),
    secondary = Color(0xFF52615A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4EAE5),
    onSecondaryContainer = Color(0xFF1A2420),
    tertiary = Color(0xFF8A6A1F),
    background = Color(0xFFF5F3EE),
    onBackground = Color(0xFF191C1B),
    surface = Color(0xFFF5F3EE),
    onSurface = Color(0xFF191C1B),
    surfaceVariant = Color(0xFFE8E5DD),
    onSurfaceVariant = Color(0xFF5B605C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFAF7),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEFECE5),
    surfaceContainerHighest = Color(0xFFE8E5DD),
    outline = Color(0xFFC9C5BB),
    outlineVariant = Color(0xFFE2DED5),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF2B302D),
    inverseOnSurface = Color(0xFFEFF1EE),
    inversePrimary = Color(0xFF7FD6B0),
    scrim = Color(0xFF000000),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF7FD6B0),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF13503F),
    onPrimaryContainer = Color(0xFFB7F0D5),
    secondary = Color(0xFFB4C4BB),
    onSecondary = Color(0xFF1F2C26),
    secondaryContainer = Color(0xFF2A3530),
    onSecondaryContainer = Color(0xFFD0E0D7),
    tertiary = Color(0xFFE3C171),
    background = Color(0xFF0F1211),
    onBackground = Color(0xFFE3E6E3),
    surface = Color(0xFF0F1211),
    onSurface = Color(0xFFE3E6E3),
    surfaceVariant = Color(0xFF242927),
    onSurfaceVariant = Color(0xFFA9B0AC),
    surfaceContainerLowest = Color(0xFF0B0D0C),
    surfaceContainerLow = Color(0xFF151917),
    surfaceContainer = Color(0xFF181C1A),
    surfaceContainerHigh = Color(0xFF212624),
    surfaceContainerHighest = Color(0xFF2B312E),
    outline = Color(0xFF454D49),
    outlineVariant = Color(0xFF2E3532),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    inverseSurface = Color(0xFFE3E6E3),
    inverseOnSurface = Color(0xFF2B302D),
    inversePrimary = Color(0xFF10483B),
    scrim = Color(0xFF000000),
)

/** Semantic colours not covered by Material roles. */
@Immutable
data class Semantic(val income: Color, val overspend: Color, val warning: Color, val track: Color)

private val LightSemantic = Semantic(income = Color(0xFF237A57), overspend = Color(0xFFB3261E), warning = Color(0xFF9A6B00), track = Color(0xFFE6E2D9))
private val DarkSemantic = Semantic(income = Color(0xFF7FD6B0), overspend = Color(0xFFF2B8B5), warning = Color(0xFFE3C171), track = Color(0xFF2B312E))

val LocalSemantic = staticCompositionLocalOf { LightSemantic }

private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
private fun style(size: Int, line: Int, w: Int, track: Double = 0.0) =
    TextStyle(fontFamily = Plex, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(w), letterSpacing = track.sp, lineHeightStyle = trim)

val RattleType = Typography(
    displayLarge = style(44, 52, 600, -0.5),
    displayMedium = style(36, 44, 600, -0.4),
    displaySmall = style(30, 38, 600, -0.3),
    headlineLarge = style(28, 36, 600, -0.2),
    headlineMedium = style(24, 32, 600, -0.1),
    headlineSmall = style(21, 28, 600),
    titleLarge = style(19, 26, 600),
    titleMedium = style(16, 22, 600),
    titleSmall = style(14, 20, 600),
    bodyLarge = style(16, 24, 400),
    bodyMedium = style(14, 20, 400),
    bodySmall = style(12, 16, 400),
    labelLarge = style(14, 20, 500),
    labelMedium = style(12, 16, 500, 0.2),
    labelSmall = style(11, 14, 500, 0.4),
)

/** Tabular figures so amounts line up in columns. */
val TextStyle.tabular: TextStyle get() = copy(fontFeatureSettings = "tnum")

val RattleShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object Space {
    val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp; val xxl = 32.dp
    /** Screen side padding. */
    val page = 20.dp
}

/** Colour themes: Rupee green (default), Midnight (indigo) and Saffron (orange). Only the brand colours change. */
object Accents {
    val all = listOf("green" to "Rupee green", "midnight" to "Midnight", "saffron" to "Saffron")
    /** Swatch shown in Settings. */
    fun swatch(key: String) = when (key) { "midnight" -> Color(0xFF27346B); "saffron" -> Color(0xFFB4520B); else -> Color(0xFF10483B) }
    fun apply(s: ColorScheme, key: String, dark: Boolean): ColorScheme = when (key) {
        "midnight" -> if (!dark) s.copy(primary = Color(0xFF27346B), primaryContainer = Color(0xFFDDE1F7), onPrimaryContainer = Color(0xFF0E1638), inversePrimary = Color(0xFFB7C3FF),
                secondaryContainer = Color(0xFFE3E6F2), onSecondaryContainer = Color(0xFF181C2C))
            else s.copy(primary = Color(0xFFB7C3FF), onPrimary = Color(0xFF1B2556), primaryContainer = Color(0xFF2F3C74), onPrimaryContainer = Color(0xFFDDE1FF), inversePrimary = Color(0xFF27346B),
                secondaryContainer = Color(0xFF2A2F42), onSecondaryContainer = Color(0xFFD9DDF0))
        "saffron" -> if (!dark) s.copy(primary = Color(0xFFB4520B), primaryContainer = Color(0xFFFFDCC2), onPrimaryContainer = Color(0xFF3A1600), inversePrimary = Color(0xFFFFB68A),
                secondaryContainer = Color(0xFFF6E7DC), onSecondaryContainer = Color(0xFF2E1E12))
            else s.copy(primary = Color(0xFFFFB68A), onPrimary = Color(0xFF542100), primaryContainer = Color(0xFF7A3305), onPrimaryContainer = Color(0xFFFFDCC2), inversePrimary = Color(0xFFB4520B),
                secondaryContainer = Color(0xFF3E3027), onSecondaryContainer = Color(0xFFF1DFD2))
        else -> s
    }
}

@Composable
fun RattleTheme(theme: String = "system", content: @Composable () -> Unit) {
    val accent = com.dyk.rattle.data.Prefs.state.collectAsState().value.accent
    val dark = when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val scheme: ColorScheme = Accents.apply(if (dark) Dark else Light, accent, dark)
    CompositionLocalProvider(LocalSemantic provides if (dark) DarkSemantic else LightSemantic) {
        MaterialTheme(colorScheme = scheme, typography = RattleType, shapes = RattleShapes, content = content)
    }
}

@Composable
fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminanceApprox() < 0.5f

private fun Color.luminanceApprox(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
