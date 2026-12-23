package com.angeloapps.tipsbook.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val TipsColors = lightColorScheme(
    primary = Color(0xFF147D70),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1F1E9),
    onPrimaryContainer = Color(0xFF063B34),
    secondary = Color(0xFF50645F),
    background = Color(0xFFF6F8F7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE9EFED),
    error = Color(0xFFB3261E)
)

@Composable
fun TipsBookTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TipsColors, content = content)
}
