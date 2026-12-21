@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.gaolon.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.gaolon.app.data.local.*
import com.gaolon.app.ui.components.GlassCard
import java.text.DateFormat
import java.util.Date

@Composable
fun Detail(metric: String, raw: List<Sample>, segs: List<SleepSegment>, moments: List<Moment>, age: Int) {
    var history by remember { mutableStateOf(false) }
    fun stamp(t: Long) = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(t))
    if (metric in listOf("hr", "spo2", "stress") && raw.isNotEmpty()) {
        val v = raw.map { it.value }
        val rest = raw.filter { java.util.Calendar.getInstance().apply { timeInMillis = it.time }.get(java.util.Calendar.HOUR_OF_DAY) < 6 }
        val stats = listOf("Rata-rata" to "${v.average().toInt()}", "Min" to "${v.min()}", "Maks" to "${v.max()}",
            if (metric == "hr") "HR Istirahat" to (if (rest.isEmpty()) "–" else "${rest.map { it.value }.average().toInt()}")
            else "Sampel" to "${v.size}")
        stats.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (label, value) ->
                    GlassCard(Modifier.weight(1f)) { Text(label); Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
        if (metric == "hr") GlassCard(Modifier.fillMaxWidth()) {
            Text("Zona BPM (perkiraan, 1 sampel = 60 menit)", fontWeight = FontWeight.Bold)
            val max = (220 - age).coerceAtLeast(1)
            listOf("Santai", "Pemanasan", "Ringan", "Bakar Lemak", "Kardio Berat", "Puncak").forEachIndexed { i, name ->
                val n = v.count { (it * 100 / max / 10 - 4).coerceIn(0, 5) == i }
                Text("$name • ${n * 60} menit • ${n * 100 / v.size}%")
                LinearProgressIndicator({ n.toFloat() / v.size }, Modifier.fillMaxWidth())
            }
        }
        if (metric == "spo2") OutlinedButton({ history = true }) { Text("Lihat Riwayat Lengkap") }
    }
    if (metric == "sleep" && segs.isNotEmpty()) GlassCard(Modifier.fillMaxWidth()) {
        val parts = listOf("Nyenyak" to Color(0xFF4338CA), "Ringan" to Color(0xFF818CF8),
            "REM" to Color(0xFF0EA5E9), "Terjaga" to Color(0xFFF59E0B))
        val sum = segs.sumOf { it.minutes }.coerceAtLeast(1)
        Canvas(Modifier.size(130.dp).padding(12.dp)) {
            var start = -90f
            parts.forEach { (name, c) ->
                val sweep = segs.filter { it.stage == name }.sumOf { it.minutes } * 360f / sum
                drawArc(c, start, sweep, false, style = Stroke(20.dp.toPx()))
                start += sweep
            }
        }
        parts.forEach { (name, c) -> Text("● $name ${segs.filter { it.stage == name }.sumOf { it.minutes } * 100 / sum}%", color = c) }
    }
    if (metric == "stress") GlassCard(Modifier.fillMaxWidth()) {
        Text("Catat Momen", fontWeight = FontWeight.Bold)
        if (moments.isEmpty()) Text("Belum ada momen di tanggal ini.")
        moments.forEach { Text("${stamp(it.time)} • ${it.note}") }
    }
    if (history) ModalBottomSheet({ history = false }) {
        LazyColumn(Modifier.fillMaxWidth().padding(20.dp)) {
            items(raw.sortedByDescending { it.time }) { Text("${stamp(it.time)} • ${it.value}%", Modifier.padding(vertical = 6.dp)) }
        }
    }
}
