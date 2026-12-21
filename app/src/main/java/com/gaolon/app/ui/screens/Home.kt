package com.gaolon.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.*
import com.gaolon.app.data.*
import com.gaolon.app.data.source.WatchDataSource
import com.gaolon.app.domain.*
import com.gaolon.app.ui.components.*
import com.gaolon.app.ui.theme.*
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val LOCALE = Locale("id", "ID")
private class Look(val label: String, val icon: String, val color: Color)
private val LOOKS = mapOf("steps" to Look("Langkah", "↟", Color(0xFF10B981)), "hr" to Look("HR", "♥", Color(0xFFF43F5E)),
    "spo2" to Look("SpO2", "◉", Color(0xFF0EA5E9)), "sleep" to Look("Tidur", "☾", Color(0xFF6366F1)),
    "stress" to Look("Stres", "≋", Color(0xFFF59E0B)))
private fun dateOf(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
fun Beranda(vm: MainViewModel, s: Settings, source: WatchDataSource, scroll: () -> Float,
            open: (String) -> Unit, quick: (String) -> Unit) {
    val samples by remember { vm.allSamples }.collectAsState(emptyList())
    val steps by remember { vm.allSteps }.collectAsState(emptyList())
    val sleep by remember { vm.allSleep }.collectAsState(emptyList())
    val prefs by remember { vm.prefs }.collectAsState(null)
    val battery by source.batteryLevel.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var back by rememberSaveable { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val on = prefs?.get(stringSetPreferencesKey("on")).orEmpty()
    val kcalTarget = prefs?.get(intPreferencesKey("kcal")) ?: 300
    val sleepTarget = prefs?.get(intPreferencesKey("sleeph")) ?: 8
    val last = prefs?.get(longPreferencesKey("sync"))
    val today = LocalDate.now()
    val day = today.minusDays(back.toLong())
    val daySamples = remember(samples, day) { samples.filter { dateOf(it.time) == day } }
    val daySteps = remember(steps, day) { steps.filter { dateOf(it.time) == day }.map { it.rawSteps } }
    val minutes = sleep.filter { !it.isNap && it.stage != "Terjaga" && dateOf(it.start + 6 * 3_600_000L) == day }.sumOf { it.minutes }
    fun values(type: String) = daySamples.filter { it.type == type }.map { it.value }
    val total = daySteps.sum()
    val stride = Distance.stride(s.height, s.stride.takeIf { it > 0 })
    val meters = Distance.meters(daySteps, stride)
    val cal = Calories.active(meters, s.weight)

    GlassHeroNavy {
        Text("HUAFIT S12 PLUS • MODE ${if (s.ble) "BLUETOOTH" else "SIMULASI"}", color = Color(0xFF5BD0FF), fontSize = 11.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(buildAnnotatedString {
                append(if (back == 0) "Kondisi hari ini\n" else "Kondisi tanggal ini\n")
                withStyle(SpanStyle(color = Color(0xFF5BD0FF), fontStyle = FontStyle.Italic)) {
                    append(if (daySamples.isEmpty()) "belum ada." else if ((values("SPO2").lastOrNull() ?: 99) < 95) "perlu dicek."
                        else if ((values("STRESS").lastOrNull() ?: 0) >= 60) "tegang." else "stabil.")
                }
            }, Modifier.weight(1f), fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.parallaxItem(scroll, .12f)) {
                Rings(listOf(total.toFloat() / s.target.coerceAtLeast(1), cal.toFloat() / kcalTarget.coerceAtLeast(1),
                    (meters / (s.target * stride).coerceAtLeast(1.0)).toFloat()))
            }
        }
        Text("${"%,d".format(LOCALE, total)} langkah • ${Distance.format(meters)} • $cal/$kcalTarget kkal",
            color = Color(0xFFB7CBE0), fontSize = 12.sp)
        Button({ busy = true; scope.launch { vm.sync(source); busy = false } }, Modifier.fillMaxWidth(), enabled = !busy && !s.ble,
            colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = OnCyan,
                disabledContainerColor = Color.White.copy(alpha = .12f), disabledContentColor = Color(0xBFB7CBE0)),
            border = if (s.ble) BorderStroke(1.dp, Color.White.copy(alpha = .18f)) else null) {
            Text(if (busy) "Menyinkronkan…" else "⟳  Sinkronisasi Sekarang", fontWeight = FontWeight.Bold)
        }
        val time = last?.let { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(it)) }
        Text("• Baterai ${battery ?: "-"}% · Sinkron ${time ?: "belum pernah"}", fontSize = 12.sp,
            modifier = Modifier.background(Color.White.copy(alpha = .1f), CircleShape).padding(12.dp, 6.dp))
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(day.format(DateTimeFormatter.ofPattern("MMMM, yyyy", LOCALE)), Modifier.weight(1f), fontWeight = FontWeight.Bold)
            TextButton({ back += 7 }) { Text("<") }
            TextButton({ back = (back - 7).coerceAtLeast(0) }, enabled = back > 0) { Text(">") }
        }
        val sunday = day.minusDays((day.dayOfWeek.value % 7).toLong())
        Row {
            listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab").forEachIndexed { i, name ->
                val d = sunday.plusDays(i.toLong())
                val active = d == day
                val color = if (active) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = if (d.isAfter(today)) .35f else 1f)
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(if (active) Navy else Color.Transparent)
                    .clickable(enabled = !d.isAfter(today)) { back = ChronoUnit.DAYS.between(d, today).toInt() }
                    .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(name, color = color, fontSize = 10.sp)
                    Text("${d.dayOfMonth}", color = color, fontWeight = FontWeight.Bold)
                    Box(Modifier.size(5.dp).background(if (active) Cyan else Color.Transparent, CircleShape))
                }
            }
        }
    }

    @Composable fun tile(key: String, m: Modifier) = GlassCard(m.bouncyClickable { open(key) }) {
        val look = LOOKS.getValue(key)
        val all = values(when (key) { "hr" -> "HR"; "spo2" -> "SPO2"; else -> "STRESS" })
        val v = all.lastOrNull()
        val (value, badge) = when (key) {
            "sleep" -> (if (minutes == 0) "–" else "${minutes / 60}j ${minutes % 60}m") to
                (if (minutes >= sleepTarget * 48) "PULIH BAIK" else if (minutes >= sleepTarget * 36) "CUKUP" else "KURANG")
            "hr" -> (v?.let { "$it bpm" } ?: "–") to "TERBARU"
            "spo2" -> (v?.let { "$it%" } ?: "–") to (if (v == null) "–" else if (v < 95) "PERLU CEK" else "AMAN")
            else -> (v?.toString() ?: "–") to
                (if (v == null) "–" else if (v < 30) "RILEKS" else if (v < 60) "NORMAL" else if (v < 80) "TEGANG" else "TINGGI")
        }
        Column(Modifier.fillMaxWidth().drawBehind {
            drawCircle(look.color.copy(alpha = .09f), 34.dp.toPx(), Offset(size.width, size.height * .4f), style = Stroke(9.dp.toPx()))
        }, Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(28.dp).background(look.color.copy(alpha = .14f), RoundedCornerShape(9.dp)), Alignment.Center) {
                    Text(look.icon, color = look.color)
                }
                Text(look.label, fontSize = 12.sp)
            }
            Text(value, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
            Text(badge, color = look.color, fontSize = 10.sp,
                modifier = Modifier.background(look.color.copy(alpha = .14f), CircleShape).padding(8.dp, 2.dp))
            if (key == "hr") Spark(all)
            if (key == "stress") StressBar(all)
        }
    }

    val order = s.order.split(",")
    val gap = Arrangement.spacedBy(14.dp)
    order.filter { it != "steps" && "hide_$it" !in on }.chunked(2).forEach { pair ->
        Row(Modifier.height(IntrinsicSize.Min), gap) { pair.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) } }
    }
    if ("hide_steps" !in on) GlassCard(Modifier.fillMaxWidth().bouncyClickable { open("steps") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Langkah & Kalori", fontSize = 12.sp)
                Text("%,d".format(LOCALE, total), fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("${Distance.format(meters)}\n$cal kkal", fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator({ (total.toFloat() / s.target.coerceAtLeast(1)).coerceAtMost(1f) },
            Modifier.fillMaxWidth(), color = Color(0xFF10B981))
    }

    Text("Aksi Cepat", fontWeight = FontWeight.Bold)
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        listOf(Triple("Ukur HR", "♥", "±3 dtk"), Triple("Ukur SpO2", "◉", "±3 dtk"), Triple("Ukur Stres", "≋", "±3 dtk"),
            Triple("Mulai Lari", "➜", "GPS sim"), Triple("Striking", "✊\uFE0E", "Indoor"), Triple("Catat Momen", "✎", "Catatan"))
            .forEach { (name, icon, tag) ->
                GlassCard(Modifier.width(120.dp).bouncyClickable { quick(name) }) {
                    Text(tag, color = Color.White, fontSize = 9.sp,
                        modifier = Modifier.align(Alignment.End).background(Navy, CircleShape).padding(7.dp, 2.dp))
                    Text(icon, color = Cyan, fontSize = 26.sp)
                    Text(name, fontSize = 12.sp, maxLines = 1)
                }
            }
    }

    TextButton({ editing = !editing }) { Text(if (editing) "Selesai" else "Edit kartu") }
    if (editing) order.forEachIndexed { i, k ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(LOOKS[k]?.label ?: k, Modifier.weight(1f))
            Switch("hide_$k" !in on, { vm.toggle("hide_$k") })
            if (k != "steps") TextButton({
                if (i > 0) vm.save(s.copy(order = order.toMutableList().apply { add(i - 1, removeAt(i)) }.joinToString(",")))
            }) { Text("▲") }
        }
    }
}
