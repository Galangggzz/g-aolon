@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.gaolon.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.gaolon.app.data.*
import com.gaolon.app.ui.components.GlassCard
import com.gaolon.app.domain.*
import com.gaolon.app.ui.theme.Navy
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class Pt(val label: String, val value: Int, val weight: Int = 1, val low: Int? = null)
private fun Long.at() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())
private val HM = DateTimeFormatter.ofPattern("HH:mm")
private val DM = DateTimeFormatter.ofPattern("d MMM", Locale("id", "ID"))
private val KEYS = listOf("hr" to "HR", "spo2" to "SpO2", "stress" to "Stres", "sleep" to "Tidur", "steps" to "Langkah")
private val STAGES = mapOf("Terjaga" to 4, "REM" to 3, "Ringan" to 2, "Nyenyak" to 1)
private val Rose = Color(0xFFF43F5E)
private val Amber = Color(0xFFF59E0B)
private val Mint = Color(0xFF10B981)
private val Sky = Color(0xFF0EA5E9)

@Composable
fun Analisis(vm: MainViewModel, s: Settings, metric: String, onMetric: (String) -> Unit) {
    val samples by remember { vm.allSamples }.collectAsState(emptyList())
    val steps by remember { vm.allSteps }.collectAsState(emptyList())
    val sleep by remember { vm.allSleep }.collectAsState(emptyList())
    val moments by remember { vm.allMoments }.collectAsState(emptyList())
    var days by rememberSaveable { mutableStateOf(1) }
    var back by rememberSaveable { mutableStateOf(0) }
    val end = LocalDate.now().minusDays(back.toLong())
    val type = when (metric) { "hr" -> "HR"; "spo2" -> "SPO2"; else -> "STRESS" }
    val byDay = remember(samples, type) { samples.filter { it.type == type }.groupBy { it.time.at().toLocalDate() } }
    val stepDay = remember(steps) { steps.groupBy { it.time.at().toLocalDate() } }
    // Tidur malam dihitung untuk tanggal bangun.
    val sleepDay = remember(sleep) { sleep.filter { !it.isNap }.groupBy { (it.start + 6 * 3_600_000L).at().toLocalDate() } }
    fun daily(d: LocalDate): Int? = when (metric) {
        "steps" -> stepDay[d]?.sumOf { it.rawSteps }
        "sleep" -> sleepDay[d]?.filter { it.stage != "Terjaga" }?.sumOf { it.minutes }
        else -> byDay[d]?.map { it.value }?.average()?.toInt()
    }
    fun text(v: Int) = when (metric) {
        "hr" -> "$v bpm"; "spo2" -> "$v%"; "stress" -> "$v/100"
        "sleep" -> "${v / 60} j ${v % 60} m"; else -> "%,d langkah".format(Locale("id", "ID"), v)
    }
    val hypno = metric == "sleep" && days == 1
    val pts = if (days > 1) (days - 1 downTo 0).mapNotNull { n ->
        val d = end.minusDays(n.toLong()); daily(d)?.let { Pt(d.format(DM), it) }
    } else when (metric) {
        "sleep" -> sleepDay[end].orEmpty().sortedBy { it.start }
            .map { Pt("${it.start.at().format(HM)} ${it.stage}", STAGES[it.stage] ?: 1, it.minutes) }
        "steps" -> stepDay[end].orEmpty().groupBy { it.time.at().hour }.toSortedMap()
            .map { (h, l) -> Pt("%02d:00".format(h), l.sumOf { it.rawSteps }) }
        else -> byDay[end].orEmpty().sortedBy { it.time }.map { Pt(it.time.at().format(HM), it.value) }
    }
    val past = (1..7).mapNotNull { daily(end.minusDays(it.toLong())) }
    val avg7 = if (past.isEmpty()) null else past.average().toInt()

    @Composable fun chip(on: Boolean, label: String, click: () -> Unit) = FilterChip(on, click, { Text(label) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy, selectedLabelColor = Color.White))
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        KEYS.forEach { (k, label) -> chip(metric == k, label) { onMetric(k) } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1 to "Hari", 7 to "7 Hari", 30 to "30 Hari").forEach { (n, label) -> chip(days == n, label) { days = n } }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        TextButton({ back++ }) { Text("<") }
        Text(if (days == 1) end.format(DM) else "${end.minusDays(days - 1L).format(DM)} – ${end.format(DM)}")
        TextButton({ back-- }, enabled = back > 0) { Text(">") }
    }
    if (pts.isEmpty()) { Text("Belum ada data di rentang ini."); return }

    val shown = if (metric != "spo2") pts else {
        val groups = if (days == 1) byDay[end].orEmpty().groupBy { it.time.at().hour }.toSortedMap().map { (h, l) -> "%02d:00".format(h) to l }
            else (days - 1 downTo 0).map { end.minusDays(it.toLong()) }.map { it.format(DM) to byDay[it].orEmpty() }
        groups.filter { it.second.isNotEmpty() }.map { (label, l) -> Pt(label, l.maxOf { it.value }, 1, l.minOf { it.value }) }
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val v = pts.map { it.value }
            val total = daily(end) ?: 0
            Text(when {
                hypno -> {
                    val score = (total * 100 / 480).coerceAtMost(100)
                    val label = if (score >= 80) "Pulih Baik" else if (score >= 60) "Cukup" else "Kurang Nyenyak"
                    "Skor $score • $label • ${text(total)}"
                }
                metric == "steps" -> {
                    val m = Distance.meters(v, Distance.stride(s.height, s.stride.takeIf { it > 0 }))
                    "${text(v.sum())} • ${Distance.format(m)} • ${Calories.active(m, s.weight)} kkal"
                }
                else -> "Rata-rata ${text(v.average().toInt())}\nMin ${text(v.min())} • Maks ${text(v.max())}"
            }, fontWeight = FontWeight.Bold)
            Chart(shown, lo = if (metric == "hr") 40 else if (metric == "spo2") 85 else 0,
                hi = if (hypno) 4 else if (metric == "spo2" || metric == "stress") 100 else maxOf(v.max(), 1),
                line = metric == "hr", ref = if (metric == "hr") avg7 else null,
                color = { x -> when (metric) {
                    "hr" -> Rose; "spo2" -> if (x < 95) Amber else Sky; "sleep" -> Color(0xFF6366F1); "steps" -> Mint
                    else -> if (x < 30) Mint else if (x < 60) Color(0xFF38BDF8) else if (x < 80) Amber else Rose
                } },
                tip = { if (hypno) "${it.label} • ${it.weight} menit" else "${it.label} • " + (it.low?.let { low -> "$low–" } ?: "") + text(it.value) })
        }
    }
    val dates = (0 until days).map { end.minusDays(it.toLong()) }
    val raw = dates.flatMap { byDay[it].orEmpty() }
    if (metric == "stress" && raw.isNotEmpty()) {
        listOf("Rileks" to 0..29, "Normal" to 30..59, "Tegang" to 60..79, "Tinggi" to 80..100).forEach { (name, range) ->
            val part = raw.count { it.value in range }.toFloat() / raw.size
            Text("$name ${(part * 100).toInt()}%")
            LinearProgressIndicator({ part }, Modifier.fillMaxWidth())
        }
    }
    if (metric == "sleep" && days > 1) sleep.filter { it.isNap && it.start.at().toLocalDate() in dates }
        .forEach { Text("Tidur siang ${it.start.at().format(DM)}: ${it.minutes} menit") }
    val now = daily(end)
    if (now != null && avg7 != null) Text("Insight: ${end.format(DM)} ${text(now)}, " +
        (if (now > avg7) "di atas" else if (now < avg7) "di bawah" else "sama dengan") +
        " rata-rata 7 hari sebelumnya (${text(avg7)})." + if (back == 0 && metric == "steps") " Hari ini belum selesai." else "")
    Detail(metric, raw, dates.flatMap { sleepDay[it].orEmpty() }, moments.filter { it.time.at().toLocalDate() in dates }, s.age)
    if (metric in listOf("hr", "spo2", "stress"))
        Text("Referensi kebugaran, bukan diagnosis medis.", fontSize = 12.sp)
}

@Composable
private fun Chart(pts: List<Pt>, lo: Int, hi: Int, line: Boolean, ref: Int?, color: (Int) -> Color, tip: (Pt) -> String) {
    var sel by remember(pts) { mutableStateOf(pts.lastIndex) }
    val total = pts.sumOf { it.weight }
    fun pick(x: Float, width: Int) {
        var a = x / width * total
        sel = pts.indexOfFirst { a -= it.weight; a <= 0 }.takeIf { it >= 0 } ?: pts.lastIndex
    }
    Text(tip(pts[sel.coerceIn(pts.indices)]))
    Canvas(Modifier.fillMaxWidth().height(180.dp)
        .pointerInput(pts) { detectTapGestures { pick(it.x, size.width) } }
        .pointerInput(pts) { detectHorizontalDragGestures { change, _ -> pick(change.position.x, size.width) } }) {
        fun y(v: Int) = size.height - (v - lo).coerceAtLeast(0).toFloat() / (hi - lo).coerceAtLeast(1) * size.height
        var x = 0f
        var prev: Offset? = null
        pts.forEachIndexed { i, p ->
            val w = size.width * p.weight / total
            val point = Offset(x + w / 2, y(p.value))
            if (line) {
                prev?.let { drawLine(color(p.value), it, point, 3.dp.toPx()) }
                drawCircle(color(p.value), 2.dp.toPx(), point)
            } else drawRect(color(p.low ?: p.value), Offset(x, point.y),
                Size(w * 0.8f, (p.low?.let { y(it) - point.y } ?: (size.height - point.y)).coerceAtLeast(4f)))
            if (i == sel) drawLine(Color.Gray, Offset(point.x, 0f), Offset(point.x, size.height))
            prev = point
            x += w
        }
        ref?.let { drawLine(Color.Gray, Offset(0f, y(it)), Offset(size.width, y(it)), 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f))) }
    }
}
