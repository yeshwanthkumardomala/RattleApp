package com.rattle.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val RattleColorScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = NavyDeep,
    primaryContainer = BrassGoldDark,
    onPrimaryContainer = PaperCream,
    secondary = BrassGoldLight,
    onSecondary = NavyDeep,
    background = NavyDeep,
    onBackground = PaperCream,
    surface = NavySurface,
    onSurface = PaperCream,
    surfaceVariant = NavyCard,
    onSurfaceVariant = PaperCreamDark,
    outline = NavyCardBorder,
    error = ExpenseRed,
    onError = Color.White
)

@Composable
fun RattleTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = NavyDeep.toArgb()
            window.navigationBarColor = NavyDeep.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
        }
    }

    MaterialTheme(
        colorScheme = RattleColorScheme,
        typography = Typography,
        content = content
    )
}
