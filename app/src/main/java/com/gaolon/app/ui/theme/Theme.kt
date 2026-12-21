package com.gaolon.app.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    val spec = androidx.compose.animation.core.tween<Color>(350)
    val background by androidx.compose.animation.animateColorAsState(colors.background, spec, label = "bg")
    val surface by androidx.compose.animation.animateColorAsState(colors.surface, spec, label = "surface")
    val ink by androidx.compose.animation.animateColorAsState(colors.onBackground, spec, label = "ink")
    MaterialTheme(colorScheme = colors.copy(background = background, surface = surface, onBackground = ink, onSurface = ink), content = content)
}
