package com.rattle.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun RattleTheme(
    palette: RattlePalette = RattlePalettes.VintageBrass,
    content: @Composable () -> Unit
) {
    val dynamicColorScheme = darkColorScheme(
        primary = palette.primaryAccent,
        onPrimary = palette.deepBackground,
        primaryContainer = palette.primaryAccentDark,
        onPrimaryContainer = palette.onSurfaceText,
        secondary = palette.primaryAccentLight,
        onSecondary = palette.deepBackground,
        background = palette.deepBackground,
        onBackground = palette.onSurfaceText,
        surface = palette.surfaceColor,
        onSurface = palette.onSurfaceText,
        surfaceVariant = palette.cardColor,
        onSurfaceVariant = palette.onSurfaceMuted,
        outline = palette.cardBorderColor,
        error = ExpenseRed,
        onError = Color.White
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = palette.deepBackground.toArgb()
            window.navigationBarColor = palette.deepBackground.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
        }
    }

    CompositionLocalProvider(LocalRattlePalette provides palette) {
        MaterialTheme(
            colorScheme = dynamicColorScheme,
            typography = Typography,
            content = content
        )
    }
}
