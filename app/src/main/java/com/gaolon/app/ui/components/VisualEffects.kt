package com.gaolon.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*

private val Cyan = Color(0xFF18A6E6)
private val Navy = Color(0xFF0A223D)
@Composable private fun isDark() = MaterialTheme.colorScheme.background.luminance() < .5f

@Composable fun AmbientMeshBackground(dark: Boolean, scrollOffsetPx: () -> Float) =
    Canvas(Modifier.fillMaxSize().graphicsLayer { translationY = -scrollOffsetPx() * .16f }) {
        fun orb(c: Color, o: Offset) = drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), o, size.width), size.width, o)
        orb(Cyan.copy(alpha = if (dark) .16f else .14f), Offset.Zero)
        orb(Color(0xFF6366F1).copy(alpha = if (dark) .12f else .10f), Offset(size.width, size.height))
    }

@Composable fun GrainTextureOverlay(dark: Boolean) {
    val brush = remember {
        val random = java.util.Random(7)
        val pixels = IntArray(128 * 128) { val v = random.nextInt(256); android.graphics.Color.rgb(v, v, v) }
        val image = Bitmap.createBitmap(pixels, 128, 128, Bitmap.Config.ARGB_8888).asImageBitmap()
        ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
    }
    Canvas(Modifier.fillMaxSize()) { drawRect(brush, alpha = if (dark) .04f else .025f) }
}

@Composable fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val dark = isDark()
    val shape = RoundedCornerShape(24.dp)
    val soft = Color(0x1A0A223D)
    Column(modifier.shadow(2.dp, shape, ambientColor = soft, spotColor = soft)
        .background(if (dark) Color(0xFF0F243E).copy(alpha = .82f) else Color.White.copy(alpha = .84f))
        .border(1.dp, Brush.linearGradient(if (dark) listOf(Color(0xA624476E), Color(0x3324476E))
            else listOf(Color(0xE6FFFFFF), Color(0x8CDCE6F0))), shape)
        .padding(18.dp), content = content)
}

@Composable fun GlassHeroNavy(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Navy, Color(0xFF113B66))))
            .background(Brush.radialGradient(listOf(Cyan.copy(alpha = .35f), Color.Transparent), Offset(900f, 80f), 650f))
            .border(1.dp, Cyan.copy(alpha = .3f), shape).padding(20.dp),
            Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable fun Modifier.inset(): Modifier {
    val dark = isDark()
    val shape = RoundedCornerShape(16.dp)
    return clip(shape).background(if (dark) Color(0xC7142E4D) else Color(0xD9F3F7FB))
        .border(1.dp, if (dark) Color(0xFF1E4068) else Color(0xFFE1EAF3), shape)
}

@Composable fun Modifier.bouncyClickable(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .97f else 1f, spring(), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }.clickable(source, null, onClick = onClick)
}

@Composable fun Segmented(items: List<String>, selected: String, pick: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().clip(CircleShape)
        .background(if (isDark()) Color(0xFF10263F) else Color(0xFFE5EDF5)).padding(4.dp)) {
        val width = maxWidth / items.size
        val x by animateDpAsState(width * items.indexOf(selected).coerceAtLeast(0), spring(dampingRatio = .82f), label = "seg")
        Box(Modifier.offset(x = x).width(width).height(36.dp).background(Navy, CircleShape))
        Row {
            items.forEach {
                Box(Modifier.width(width).height(36.dp).clickable { pick(it) }, Alignment.Center) {
                    Text(it, fontSize = 12.sp, maxLines = 1,
                        color = if (it == selected) Color.White else MaterialTheme.colorScheme.onBackground)
                }
            }
        }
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
