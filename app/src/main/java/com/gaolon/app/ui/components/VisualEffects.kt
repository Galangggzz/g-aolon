package com.gaolon.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp

private val Cyan = Color(0xFF18A6E6)

@Composable fun AmbientMeshBackground(dark: Boolean, scrollOffsetPx: () -> Float) =
    Canvas(Modifier.fillMaxSize().graphicsLayer { translationY = -scrollOffsetPx() * .16f }) {
        listOf(Triple(Cyan, .9f, .12f), Triple(Color(0xFF6366F1), 0f, .5f), Triple(Color(0xFF10B981), .95f, .85f))
            .forEach { (c, x, y) ->
                val o = Offset(size.width * x, size.height * y)
                val r = size.width * .75f
                drawCircle(Brush.radialGradient(listOf(c.copy(alpha = if (dark) .22f else .15f), Color.Transparent), o, r), r, o)
            }
    }

@Composable fun GrainTextureOverlay(dark: Boolean) {
    val brush = remember {
        val random = java.util.Random(7)
        val pixels = IntArray(128 * 128) { val v = random.nextInt(256); android.graphics.Color.rgb(v, v, v) }
        val image = Bitmap.createBitmap(pixels, 128, 128, Bitmap.Config.ARGB_8888).asImageBitmap()
        ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
    }
    Canvas(Modifier.fillMaxSize()) { drawRect(brush, alpha = if (dark) .05f else .035f) }
}

@Composable fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.clip(shape)
        .background(if (dark) Color(0xFF0F243E).copy(alpha = .62f) else Color.White.copy(alpha = .68f))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) .35f else .95f), Cyan.copy(alpha = .18f))), shape)
        .padding(14.dp), content = content)
}

@Composable fun GlassHeroNavy(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(modifier.fillMaxWidth().clip(shape).background(Color(0xFF0A223D).copy(alpha = .9f))
            .background(Brush.radialGradient(listOf(Cyan.copy(alpha = .35f), Color.Transparent), Offset(900f, 100f), 700f))
            .border(1.dp, Cyan.copy(alpha = .4f), shape).padding(20.dp),
            Arrangement.spacedBy(10.dp), content = content)
    }
}

fun Modifier.parallaxItem(scroll: () -> Float, factor: Float = .35f) = graphicsLayer {
    val v = scroll()
    val t = (v / 600f).coerceIn(0f, 1f)
    translationY = v * factor
    scaleX = 1f - .04f * t
    scaleY = scaleX
    alpha = 1f - .2f * t
}
