package com.gaolon.app.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Navy = Color(0xFF0A223D)
val Cyan = Color(0xFF18A6E6)
val OnCyan = Color(0xFF072038)

@Composable
fun GaolonTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) darkColorScheme(
        primary = Cyan, onPrimary = OnCyan, background = Color(0xFF071426),
        surface = Color(0xFF0F243E), onBackground = Color(0xFFF1F6FB),
        onSurface = Color(0xFFF1F6FB), outline = Color(0xFF1D3A5C)
    ) else lightColorScheme(
        primary = Cyan, onPrimary = OnCyan, background = Color(0xFFEEF3F8),
        surface = Color.White, onBackground = Navy, onSurface = Navy, outline = Color(0xFFDCE6F0)
    )
    MaterialTheme(colorScheme = colors, content = content)
}
