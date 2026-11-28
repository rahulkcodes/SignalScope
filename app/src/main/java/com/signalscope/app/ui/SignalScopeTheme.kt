package com.signalscope.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat
import android.app.Activity

private val DarkColors = darkColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFF80CBC4),
    secondary = androidx.compose.ui.graphics.Color(0xFF90CAF9),
    background = androidx.compose.ui.graphics.Color(0xFF0D1B2A),
    surface = androidx.compose.ui.graphics.Color(0xFF14283A)
)

private val LightColors = lightColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFF00695C),
    secondary = androidx.compose.ui.graphics.Color(0xFF1565C0),
    background = androidx.compose.ui.graphics.Color(0xFFF4F7FA),
    surface = androidx.compose.ui.graphics.Color(0xFFFFFFFF)
)

@Composable
fun SignalScopeTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        AppThemeMode.DEVICE -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val activity = context as? Activity
    val colorScheme = if (useDarkTheme) DarkColors else LightColors

    SideEffect {
        activity?.window?.let { window ->
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightStatusBars = !useDarkTheme
                isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
