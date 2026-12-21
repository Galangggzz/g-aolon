@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.gaolon.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.*
import com.gaolon.app.data.*
import com.gaolon.app.data.source.WatchDataSource
import com.gaolon.app.domain.*
import com.gaolon.app.ui.components.*
import kotlinx.coroutines.launch
import java.util.Locale

private val ID = Locale("id", "ID")
private val NAMES = mapOf("steps" to "Langkah", "sleep" to "Tidur", "hr" to "HR", "spo2" to "SpO2", "stress" to "Stres")

@Composable
fun Beranda(vm: MainViewModel, s: Settings, source: WatchDataSource, scroll: () -> Float, open: (String) -> Unit) {
    val samples by remember { vm.samples }.collectAsState(emptyList())
    val steps by remember { vm.steps }.collectAsState(emptyList())
    val sleep by remember { vm.sleep }.collectAsState(emptyList())
    val prefs by remember { vm.prefs }.collectAsState(null)
    val battery by source.batteryLevel.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val on = prefs?.get(stringSetPreferencesKey("on")).orEmpty()
    val kcalTarget = prefs?.get(intPreferencesKey("kcal")) ?: 300
    val sleepTarget = prefs?.get(intPreferencesKey("sleeph")) ?: 8
    val last = prefs?.get(longPreferencesKey("sync"))
    val total = steps.sumOf { it.rawSteps }
    val stride = Distance.stride(s.height, s.stride.takeIf { it > 0 })
    val meters = Distance.meters(steps.map { it.rawSteps }, stride)
    val cal = Calories.active(meters, s.weight)

    GlassHeroNavy(Modifier.parallaxItem(scroll, 0f)) {
        Text("HUAFIT S12 PLUS • MODE ${if (s.ble) "BLUETOOTH" else "SIMULASI"}", color = Color(0xFF2BB9F5), fontSize = 12.sp)
        Text("Ringkasan\nHari Ini.", fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.parallaxItem(scroll, .15f), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Rings(listOf(total.toFloat() / s.target.coerceAtLeast(1), cal.toFloat() / kcalTarget.coerceAtLeast(1),
                (meters / (s.target * stride).coerceAtLeast(1.0)).toFloat()))
            Text("● Langkah\n● Kalori $cal/$kcalTarget\n● Jarak ${Distance.format(meters)}")
        }
        Text(if (total >= s.target) "Target langkah hari ini tercapai." else "Masih ${"%,d".format(ID, s.target - total)} langkah menuju target.",
            color = Color(0xFFB7CBE0))
        Button({ busy = true; scope.launch { vm.sync(source); busy = false } }, Modifier.fillMaxWidth(), enabled = !busy && !s.ble) {
            Text(if (busy) "Menyinkronkan…" else "Sinkronisasi Sekarang")
        }
        val time = last?.let { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(it)) }
        Text("• Baterai ${battery ?: "-"}% • Sinkron ${time ?: "belum pernah"}",
            Modifier.fillMaxWidth().background(Color.White.copy(alpha = .1f), RoundedCornerShape(16.dp)).padding(12.dp), fontSize = 12.sp)
    }

    @Composable fun tile(key: String, m: Modifier) = GlassCard(m.clip(RoundedCornerShape(22.dp)).clickable { open(key) }) {
        val type = mapOf("hr" to "HR", "spo2" to "SPO2", "stress" to "STRESS")[key]
        val all = samples.filter { it.type == type }.map { it.value }
        val v = all.lastOrNull()
        val min = sleep.filter { !it.isNap && it.stage != "Terjaga" }.sumOf { it.minutes }
        val score = (min * 100 / (sleepTarget * 60).coerceAtLeast(1)).coerceAtMost(100)
        val (title, value, note) = when (key) {
            "steps" -> Triple("Langkah & Kalori", "%,d".format(ID, total), "${Distance.format(meters)} • $cal kkal")
            "sleep" -> Triple("Tidur", "${min / 60}j ${min % 60}m",
                if (min == 0) "Belum ada data" else "Skor $score • " + if (score >= 80) "PULIH BAIK" else if (score >= 60) "CUKUP" else "KURANG NYENYAK")
            "hr" -> Triple("HR", v?.let { "$it bpm" } ?: "–", "Terbaru")
            "spo2" -> Triple("SpO2", v?.let { "$it%" } ?: "–", if (v == null) "Belum ada data" else if (v < 95) "PERLU CEK" else "AMAN")
            else -> Triple("Stres", v?.let { "$it/100" } ?: "–",
                if (v == null) "Belum ada data" else if (v < 30) "RILEKS" else if (v < 60) "NORMAL" else if (v < 80) "TEGANG" else "TINGGI")
        }
        Text(title, fontSize = 13.sp)
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
        Text(note, fontSize = 11.sp, color = Color(0xFF0369A1),
            modifier = Modifier.background(Color(0xFFE0F2FE), RoundedCornerShape(10.dp)).padding(8.dp, 3.dp))
        if (key == "steps") LinearProgressIndicator({ (total.toFloat() / s.target.coerceAtLeast(1)).coerceAtMost(1f) },
            Modifier.fillMaxWidth().padding(top = 12.dp))
        if (key == "hr") Spark(all)
        if (key == "stress") StressBar(all)
    }

    val order = s.order.split(",")
    val shown = order.filter { "hide_$it" !in on }
    val gap = Arrangement.spacedBy(12.dp)
    if (shown.size == 5) {
        Row(Modifier.height(IntrinsicSize.Min), gap) {
            tile(shown[0], Modifier.weight(1.1f).fillMaxHeight())
            Column(Modifier.weight(.9f), gap) {
                tile(shown[1], Modifier.fillMaxWidth()); tile(shown[2], Modifier.fillMaxWidth())
            }
        }
        Row(Modifier.height(IntrinsicSize.Min), gap) { shown.drop(3).forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) } }
    } else shown.forEach { tile(it, Modifier.fillMaxWidth()) }

    TextButton({ editing = !editing }) { Text(if (editing) "Selesai" else "Edit kartu") }
    if (editing) order.forEachIndexed { i, k ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip("hide_$k" !in on, { vm.toggle("hide_$k") }, { Text(NAMES[k] ?: k) })
            TextButton({
                if (i > 0) vm.save(s.copy(order = order.toMutableList().apply { add(i - 1, removeAt(i)) }.joinToString(",")))
            }) { Text("▲") }
        }
    }
}

@Composable
fun Profil(vm: MainViewModel, s: Settings) {
    val prefs by remember { vm.prefs }.collectAsState(null)
    val p = prefs ?: return
    val female = "female" in p[stringSetPreferencesKey("on")].orEmpty()
    val f = remember {
        mutableStateListOf("${s.height}", "${s.weight}", "${s.age}", if (s.stride > 0) "${s.stride}" else "", "${s.target}",
            "${p[intPreferencesKey("kcal")] ?: 300}", "${p[intPreferencesKey("sleeph")] ?: 8}", "", "")
    }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    @Composable fun field(i: Int, label: String) =
        OutlinedTextField(f[i], { f[i] = it }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true)
    fun number(i: Int) = f[i].replace(',', '.').toDoubleOrNull()

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Panjang Langkah Aktif")
        Text("%.3f m/langkah".format(ID, Distance.stride(s.height, s.stride.takeIf { it > 0 })), fontSize = 28.sp, fontWeight = FontWeight.Bold)
    }
    listOf("Tinggi (cm)", "Berat (kg)", "Umur", "Panjang langkah manual (m), opsional", "Target langkah",
        "Target kalori aktif (kkal)", "Target jam tidur").forEachIndexed { i, label -> field(i, label) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!female, { if (female) vm.toggle("female") }, { Text("Laki-laki") })
        FilterChip(female, { if (!female) vm.toggle("female") }, { Text("Perempuan") })
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Kalibrasi cepat", fontWeight = FontWeight.Bold)
        field(7, "Jarak nyata (meter)"); field(8, "Jumlah langkah tercatat")
        Button({
            val d = number(7); val n = number(8)
            if (d != null && n != null && d > 0 && n > 0) f[3] = "%.3f".format(Locale.US, d / n)
        }) { Text("Terapkan, lalu Simpan") }
    }
    Button({
        vm.save(s.copy(height = f[0].toIntOrNull() ?: s.height, weight = f[1].toIntOrNull() ?: s.weight,
            age = f[2].toIntOrNull() ?: s.age, stride = number(3) ?: 0.0, target = f[4].toIntOrNull() ?: s.target))
        vm.setInt("kcal", f[5].toIntOrNull() ?: 300); vm.setInt("sleeph", f[6].toIntOrNull() ?: 8)
        scope.launch { snack.showSnackbar("Profil tersimpan") }
    }, Modifier.fillMaxWidth()) { Text("Simpan") }
    SnackbarHost(snack)
}
