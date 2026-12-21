package com.gaolon.app.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.gaolon.app.ui.components.bouncyClickable
import com.gaolon.app.ui.theme.*

@Composable fun Dock(tab: String, go: (String) -> Unit, measure: () -> Unit) = Box(Modifier.fillMaxWidth().height(78.dp)) {
    val shape = RoundedCornerShape(26.dp)
    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(64.dp).clip(shape).background(Navy.copy(alpha = .92f))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .35f), Color.Transparent)), shape),
        verticalAlignment = Alignment.CenterVertically) {
        listOf("Beranda" to "⌂", "Analisis" to "▥", "" to "", "Olahraga" to "⚑", "Perangkat" to "⌚\uFE0E").forEach { (name, icon) ->
            val color = if (tab == name) Color(0xFF5BD0FF) else Color(0xFFB7CBE0)
            Column(Modifier.weight(1f).clickable(enabled = name != "") { go(name) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(14.dp, 3.dp).background(if (tab == name) color else Color.Transparent))
                Text(icon, color = color, fontSize = 18.sp)
                Text(name, color = color, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
    val squircle = RoundedCornerShape(18.dp)
    Box(Modifier.align(Alignment.TopCenter).bouncyClickable(measure).size(52.dp)
        .shadow(12.dp, squircle, ambientColor = Cyan, spotColor = Cyan)
        .background(Brush.verticalGradient(listOf(Color(0xFF5BD0FF), Cyan))), Alignment.Center) {
        Text("+", color = OnCyan, fontSize = 30.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable fun Splash() {
    var done by rememberSaveable { mutableStateOf(false) }
    if (done) return
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(650)); done = true }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = ((1f - t.value) * 4f).coerceIn(0f, 1f) }.background(Navy), Alignment.Center) {
        Box(Modifier.graphicsLayer { scaleX = .8f + .2f * (t.value * 2).coerceAtMost(1f); scaleY = scaleX }
            .size(120.dp).background(Color(0xFF113B66), RoundedCornerShape(30.dp)), Alignment.Center) {
            Text("G-AOLON", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
    }
}
