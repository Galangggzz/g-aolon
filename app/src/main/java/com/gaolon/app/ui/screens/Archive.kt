package com.gaolon.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.gaolon.app.data.*
import com.gaolon.app.domain.Distance
import com.gaolon.app.ui.components.*
import com.gaolon.app.ui.theme.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val IDN = Locale("id", "ID")
private fun dayOf(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate()
private fun between(d: LocalDate, a: LocalDate, b: LocalDate) = !d.isBefore(a) && !d.isAfter(b)

@Composable
fun Arsip(vm: MainViewModel, s: Settings, go: () -> Unit) {
    val samples by remember { vm.allSamples }.collectAsState(emptyList())
    val steps by remember { vm.allSteps }.collectAsState(emptyList())
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()
    val withData = remember(samples, steps) { (samples.map { dayOf(it.time) } + steps.map { dayOf(it.time) }).toSet() }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", IDN)), Modifier.weight(1f), fontWeight = FontWeight.Bold)
            TextButton({ month = month.minusMonths(1) }) { Text("<") }
            TextButton({ month = month.plusMonths(1) }, enabled = month < YearMonth.now()) { Text(">") }
        }
        Row { listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab").forEach { Text(it, Modifier.weight(1f), fontSize = 11.sp) } }
        val cells = List<LocalDate?>(month.atDay(1).dayOfWeek.value % 7) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        cells.chunked(7).forEach { week ->
            Row {
                (0..6).forEach { i ->
                    val d = week.getOrNull(i)
                    Column(Modifier.weight(1f).height(44.dp).clickable(enabled = d != null && !d.isAfter(today)) {
                        vm.jump = ChronoUnit.DAYS.between(d!!, today).toInt(); go()
                    }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (d != null) {
                            Text("${d.dayOfMonth}", fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal)
                            Box(Modifier.size(6.dp).background(if (d in withData) Cyan else Color.Transparent, CircleShape))
                        }
                    }
                }
            }
        }
    }
    fun stats(from: LocalDate, to: LocalDate): List<String> {
        val ss = samples.filter { between(dayOf(it.time), from, to) }
        fun v(t: String) = ss.filter { it.type == t }.map { it.value }
        val rest = ss.filter { it.type == "HR" && Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).hour < 6 }.map { it.value }
        val sp = v("SPO2"); val st = v("STRESS")
        val raw = steps.filter { between(dayOf(it.time), from, to) }.map { it.rawSteps }
        val m = Distance.meters(raw, Distance.stride(s.height, s.stride.takeIf { it > 0 }))
        return listOf(if (rest.isEmpty()) "–" else "${rest.average().toInt()} bpm",
            if (sp.isEmpty()) "–" else "${sp.average().toInt()}% (min ${sp.min()}%)",
            if (st.isEmpty()) "–" else "${st.average().toInt()}/100",
            "${"%,d".format(IDN, raw.sum())} • ${Distance.format(m)}")
    }
    val now = stats(today.minusDays(6), today)
    val prev = stats(today.minusDays(13), today.minusDays(7))
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Minggu Ini vs Minggu Lalu", fontWeight = FontWeight.Bold)
        listOf("HR istirahat", "SpO2", "Stres", "Langkah & jarak").forEachIndexed { i, label ->
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).inset().padding(12.dp)) {
                Text(label, fontSize = 12.sp)
                Row { Text(now[i], Modifier.weight(1f), fontWeight = FontWeight.Bold); Text(prev[i], Modifier.weight(1f)) }
            }
        }
        Text("Kiri: minggu ini • Kanan: minggu lalu", fontSize = 11.sp)
    }
}

@Composable
fun Ekspor(vm: MainViewModel) {
    val samples by remember { vm.allSamples }.collectAsState(emptyList())
    val steps by remember { vm.allSteps }.collectAsState(emptyList())
    val sleep by remember { vm.allSleep }.collectAsState(emptyList())
    val workouts by remember { vm.workouts }.collectAsState(emptyList())
    val moments by remember { vm.allMoments }.collectAsState(emptyList())
    val context = LocalContext.current
    var status by remember { mutableStateOf("") }
    fun write(uri: Uri?, text: String) {
        status = if (uri == null) "Dibatalkan" else try {
            context.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) }; "Berhasil diekspor"
        } catch (e: Exception) { "Gagal: ${e.message}" }
    }
    fun json() = JSONObject()
        .put("samples", JSONArray(samples.map { JSONObject().put("type", it.type).put("time", it.time).put("value", it.value) }))
        .put("steps", JSONArray(steps.map { JSONObject().put("time", it.time).put("rawSteps", it.rawSteps) }))
        .put("sleep", JSONArray(sleep.map { JSONObject().put("start", it.start).put("minutes", it.minutes).put("stage", it.stage).put("nap", it.isNap) }))
        .put("workouts", JSONArray(workouts.map { JSONObject().put("type", it.type).put("start", it.start).put("durationSec", it.durationSec) }))
        .put("moments", JSONArray(moments.map { JSONObject().put("time", it.time).put("note", it.note) })).toString(2)
    fun csv() = (listOf("kind,time_ms,a,b") + samples.map { "${it.type},${it.time},${it.value}," } +
        steps.map { "STEPS,${it.time},${it.rawSteps}," } + sleep.map { "SLEEP,${it.start},${it.stage},${it.minutes}" } +
        workouts.map { "WORKOUT,${it.start},${it.type},${it.durationSec}" } +
        moments.map { "MOMENT,${it.time},\"${it.note.replace("\"", "\"\"")}\"," }).joinToString("\n")
    val jsonOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { write(it, json()) }
    val csvOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { write(it, csv()) }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Export data lokal", fontWeight = FontWeight.Bold)
        Text("${samples.size} pengukuran • ${steps.size} langkah • ${sleep.size} tidur • ${workouts.size} olahraga • ${moments.size} momen", fontSize = 12.sp)
        Button({ jsonOut.launch("gaolon-export.json") }, Modifier.fillMaxWidth()) { Text("Simpan sebagai JSON") }
        OutlinedButton({ csvOut.launch("gaolon-export.csv") }, Modifier.fillMaxWidth()) { Text("Simpan sebagai CSV") }
        if (status.isNotEmpty()) Text(status, color = if (status.startsWith("Gagal")) Color(0xFFF43F5E) else Color(0xFF10B981))
    }
}

@Composable
fun Watchface() {
    val context = LocalContext.current
    var picked by remember { mutableStateOf<Uri?>(null) }
    var dial by remember { mutableStateOf("Dial 1") }
    var tint by remember { mutableStateOf("Putih") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked = it }
    val photo = remember(picked) {
        picked?.let { u -> runCatching {
            context.contentResolver.openInputStream(u)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 })
            }?.asImageBitmap()
        }.getOrNull() }
    }
    val colors = mapOf("Putih" to Color.White, "Cyan" to Color(0xFF38BDF8), "Kuning" to Color(0xFFFACC15), "Merah" to Color(0xFFF43F5E))
    val ink = colors.getValue(tint)
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Pratinjau Watchface", fontWeight = FontWeight.Bold)
        Box(Modifier.align(Alignment.CenterHorizontally).width(180.dp).aspectRatio(.82f)
            .background(Navy, RoundedCornerShape(30.dp)).border(3.dp, Color(0xFF113B66), RoundedCornerShape(30.dp)), Alignment.Center) {
            photo?.let { Image(it, null, Modifier.fillMaxSize().padding(3.dp), contentScale = ContentScale.Crop) }
            if (dial == "Dial 1") Text("10:09", color = ink, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            else Column(Modifier.align(Alignment.TopStart).padding(16.dp)) {
                Text("10:09", color = ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Sel, 22 Des", color = ink, fontSize = 11.sp)
            }
        }
        Button({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth()) {
            Text("Pilih foto dari galeri")
        }
        Segmented(listOf("Dial 1", "Dial 2"), dial) { dial = it }
        Segmented(colors.keys.toList(), tint) { tint = it }
        Text("Kirim ke jam menunggu pemetaan protokol Bluetooth.", fontSize = 12.sp)
    }
}
