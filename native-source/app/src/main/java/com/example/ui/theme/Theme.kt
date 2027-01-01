package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun MuslimProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeType: AppThemeType? = null,
    content: @Composable () -> Unit
) {
    val activeTheme by ThemeManager.currentTheme.collectAsStateWithLifecycle()
    val chosenTheme = themeType ?: activeTheme
    val colorScheme = ThemeManager.getColorScheme(chosenTheme, darkTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}


/**
 * Consistent component geometry for cards, dialogs, inputs and buttons.
 */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
