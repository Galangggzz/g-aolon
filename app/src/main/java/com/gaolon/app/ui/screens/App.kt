@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.gaolon.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gaolon.app.data.*
import com.gaolon.app.data.source.*
import com.gaolon.app.domain.Distance
import com.gaolon.app.domain.Calories
import com.gaolon.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private fun num(n: Int) = NumberFormat.getIntegerInstance(Locale("id", "ID")).format(n)
private fun fmt(t: MetricType, v: Int) = when (t) {
    MetricType.HR -> "$v bpm"; MetricType.SPO2 -> "$v%"; MetricType.STRESS -> "$v/100" }

@Composable
private fun Panel(title: String, value: String, note: String, up: () -> Unit, open: () -> Unit, extra: @Composable () -> Unit = {}) =
    Card(Modifier.fillMaxWidth().clickable(onClick = open), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(title); Text("▲", Modifier.clickable(onClick = up).padding(4.dp))
            }
            Text(value, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
            Text(note, Modifier.background(Color(0xFFE0F2FE), RoundedCornerShape(12.dp)).padding(10.dp, 4.dp), color = Color(0xFF0369A1))
            extra()
        }
    }

@Composable
private fun Circle(label: String, bg: Color, fg: Color, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
        Alignment.Center) { Text(label, color = fg, fontSize = 22.sp) }

@Composable
fun App(vm: MainViewModel = viewModel()) {
    val loaded by remember { vm.settings }.collectAsState(null)
    val s = loaded ?: return
    val steps by vm.steps.collectAsState(emptyList())
    val samples by vm.samples.collectAsState(emptyList())
    val sleep by vm.sleep.collectAsState(emptyList())
    var tab by rememberSaveable { mutableStateOf("Beranda") }
    var metric by rememberSaveable { mutableStateOf("hr") }
    var reset by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    val prefs by remember { vm.prefs }.collectAsState(null)
    var sheet by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val source: WatchDataSource = if (s.ble) vm.ble else vm.mock
    val battery by source.batteryLevel.collectAsState()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    GaolonTheme(s.dark) {
        ModalNavigationDrawer(drawerState = drawer, drawerContent = {
            ModalDrawerSheet(Modifier.fillMaxWidth(0.78f), drawerContainerColor = Navy,
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Column {
                            Text("G-AOLON", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                            Text("Companion Huafit S12 Plus", color = Color(0xFFB7CBE0), fontSize = 12.sp)
                        }
                        Circle("✕", Color(0xFF1B3757), Color.White) { scope.launch { drawer.close() } }
                    }
                    listOf(
                        "MENU UTAMA" to listOf("Beranda", "Analisis", "Olahraga", "Perangkat"),
                        "DATA & ARSIP" to listOf("Profil & Kalibrasi Jarak", "Arsip Kalender", "Export JSON/CSV", "Katalog Watchface (Tahap 2)"),
                        "DEVELOPER" to listOf("BLE Debug Console", "Mode Simulasi / Bluetooth", "Generate Dummy 30 Hari", "Reset Database")
                    ).forEach { (group, items) ->
                        Text(group, Modifier.padding(12.dp, 16.dp, 0.dp, 4.dp), color = Color(0xFFB7CBE0), fontSize = 11.sp)
                        items.forEach { item ->
                            NavigationDrawerItem(
                                label = { Text(item, fontWeight = FontWeight.Bold) }, selected = tab == item,
                                shape = RoundedCornerShape(14.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = Cyan, unselectedContainerColor = Color.Transparent,
                                    selectedTextColor = Color.White, unselectedTextColor = Color.White),
                                onClick = {
                                    when (item) {
                                        "Mode Simulasi / Bluetooth" -> vm.save(s.copy(ble = !s.ble))
                                        "Generate Dummy 30 Hari" -> confirm = true
                                        "Reset Database" -> reset = 1
                                        else -> tab = item
                                    }
                                    scope.launch { drawer.close() }
                                })
                        }
                    }
                }
            }
        }) {
            Surface(Modifier.fillMaxSize().then(if (drawer.targetValue == DrawerValue.Open) Modifier.blur(8.dp) else Modifier), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.statusBarsPadding().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val top = if (s.dark) Navy else Color.White
                    val onTop = if (s.dark) Color.White else Navy
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Circle("≡", Navy, Color.White) { scope.launch { drawer.open() } }
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                            Text("G-AOLON", Modifier.padding(24.dp, 10.dp), fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        }
                        Circle(if (s.dark) "☀\uFE0E" else "☾", top, onTop) { vm.save(s.copy(dark = !s.dark)) }
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (tab) {
                            "Beranda" -> {
                                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Navy).padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("HUAFIT S12 PLUS • MODE ${if (s.ble) "BLUETOOTH" else "SIMULASI"}", color = Cyan, fontSize = 12.sp)
                                    Text("Ringkasan\nHari Ini.", color = Color.White, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                                    Button({ busy = true; scope.launch { vm.sync(source); busy = false } },
                                        Modifier.fillMaxWidth(), enabled = !busy && !s.ble) {
                                        Text(if (busy) "Menyinkronkan…" else "Sinkronisasi Sekarang")
                                    }
                                    val total = steps.sumOf { it.rawSteps }
                                    val meters = Distance.meters(steps.map { it.rawSteps }, Distance.stride(s.height, s.stride.takeIf { it > 0 }))
                                    val cal = Calories.active(meters, s.weight)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Rings(listOf(total.toFloat() / s.target.coerceAtLeast(1), cal / 300f,
                                            (meters / (s.target * Distance.stride(s.height, s.stride.takeIf { it > 0 })).coerceAtLeast(1.0)).toFloat()))
                                        Text("● Langkah ${num(total)}\n● Kalori $cal kkal\n● Jarak ${Distance.format(meters)}", color = Color.White)
                                    }
                                    Text(if (total >= s.target) "Target langkah hari ini tercapai." else "Masih ${num(s.target - total)} langkah lagi menuju target.", color = Color(0xFFB7CBE0))
                                    val last = prefs?.get(androidx.datastore.preferences.core.longPreferencesKey("sync"))
                                    Text("• Baterai ${battery?.let { "$it%" } ?: "-"} • Sinkron ${last?.let { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(it)) } ?: "belum pernah"}", color = Color(0xFFB7CBE0))
                                }
                                val order = s.order.split(",")
                                val on = prefs?.get(androidx.datastore.preferences.core.stringSetPreferencesKey("on")).orEmpty()
                                TextButton({ editing = !editing }) { Text(if (editing) "Selesai" else "Edit kartu") }
                                if (editing) order.forEach { k ->
                                    FilterChip("hide_$k" !in on, { vm.toggle("hide_$k") }, { Text("Tampilkan " + mapOf("steps" to "Langkah", "sleep" to "Tidur", "hr" to "HR", "spo2" to "SpO2", "stress" to "Stres")[k]) })
                                }
                                order.forEachIndexed { i, key ->
                                    if ("hide_$key" in on) return@forEachIndexed
                                    val up = {
                                        if (i > 0) vm.save(s.copy(order = order.toMutableList()
                                            .apply { add(i - 1, removeAt(i)) }.joinToString(",")))
                                        Unit
                                    }
                                    val open = { metric = key; tab = "Analisis" }
                                    fun last(t: MetricType) = samples.lastOrNull { it.type == t.name }?.value
                                    when (key) {
                                        "steps" -> {
                                            val total = steps.sumOf { it.rawSteps }
                                            val m = Distance.meters(steps.map { it.rawSteps },
                                                Distance.stride(s.height, s.stride.takeIf { it > 0 }))
                                            Panel("Langkah & Jarak", "${num(total)} langkah",
                                                "${Distance.format(m)} • ${Calories.active(m, s.weight)} kkal • target ${num(s.target)}", up, open)
                                        }
                                        "sleep" -> {
                                            val min = sleep.filter { !it.isNap && it.stage != "Terjaga" }.sumOf { it.minutes }
                                            val score = (min * 100 / 480).coerceAtMost(100)
                                            val badge = if (score >= 80) "PULIH BAIK" else if (score >= 60) "CUKUP" else "KURANG NYENYAK"
                                            Panel("Tidur", "${min / 60} j ${min % 60} m",
                                                if (min == 0) "Belum ada data" else "Skor $score • $badge", up, open)
                                        }
                                        else -> {
                                            val t = when (key) { "hr" -> MetricType.HR; "spo2" -> MetricType.SPO2; else -> MetricType.STRESS }
                                            val v = last(t)
                                            val all = samples.filter { it.type == t.name }.map { it.value }
                                            val badge = if (v == null) "Belum ada data" else when (t) {
                                                MetricType.HR -> "Min ${all.min()} • Maks ${all.max()}"
                                                MetricType.SPO2 -> if (v < 95) "PERLU CEK" else "AMAN"
                                                MetricType.STRESS -> if (v < 30) "RILEKS" else if (v < 60) "NORMAL" else if (v < 80) "TEGANG" else "TINGGI"
                                            }
                                            Panel(t.label, v?.let { fmt(t, it) } ?: "–", badge, up, open) {
                                                if (t == MetricType.HR) Spark(all)
                                                if (t == MetricType.STRESS) StressBar(all)
                                            }
                                        }
                                    }
                                }
                            }
                            "Profil & Kalibrasi Jarak" -> {
                                val f = remember { mutableStateListOf("${s.height}", "${s.weight}", "${s.age}", if (s.stride > 0) "${s.stride}" else "", "${s.target}") }
                                listOf("Tinggi (cm)", "Berat (kg)", "Umur", "Panjang langkah manual (m), opsional", "Target langkah")
                                    .forEachIndexed { i, label ->
                                        OutlinedTextField(f[i], { f[i] = it }, Modifier.fillMaxWidth(), label = { Text(label) })
                                    }
                                Button({
                                    vm.save(s.copy(height = f[0].toIntOrNull() ?: s.height, weight = f[1].toIntOrNull() ?: s.weight,
                                        age = f[2].toIntOrNull() ?: s.age, stride = f[3].replace(',', '.').toDoubleOrNull() ?: 0.0,
                                        target = f[4].toIntOrNull() ?: s.target))
                                    tab = "Beranda"
                                }) { Text("Simpan") }
                            }
                            "Analisis" -> Analisis(vm, s, metric) { metric = it }
                            "Olahraga" -> Olahraga(vm, s)
                            "Perangkat" -> Perangkat(vm, source, { scope.launch { vm.sync(source) } }, { vm.reset() })
                            else -> Text("$tab belum dibuat (tahap berikutnya).")
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(94.dp)) {
                        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(64.dp).clip(CircleShape).background(Navy),
                            verticalAlignment = Alignment.CenterVertically) {
                            listOf("Beranda", "Analisis", "", "Olahraga", "Perangkat").forEach { name ->
                                Text(name, Modifier.weight(1f).clickable(enabled = name != "") { tab = name }.padding(vertical = 20.dp),
                                    color = if (tab == name) Cyan else Color.White, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1)
                            }
                        }
                        Box(Modifier.align(Alignment.TopCenter).size(72.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background).padding(7.dp)
                            .clip(CircleShape).background(Color(0xFF2BB9F5)).clickable { sheet = true },
                            Alignment.Center) { Text("Ukur", color = OnCyan, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        // State pengukuran hidup di dalam sheet: otomatis batal & bersih saat ditutup.
        if (sheet) ModalBottomSheet({ sheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            var status by remember { mutableStateOf("Pilih pengukuran") }
            var measuring by remember { mutableStateOf(false) }
            var note by remember { mutableStateOf("") }
            val job = rememberCoroutineScope()
            val colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(status, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                MetricType.entries.forEach { m ->
                    Button({
                        measuring = true
                        status = if (s.ble) "Bluetooth belum didukung" else "Mengukur ${m.label}…"
                        job.launch {
                            source.measureNow(m).collect {
                                if (it is MeasurementState.Done) { status = "${m.label}: ${fmt(m, it.value)}"; vm.record(m, it.value) }
                            }
                            measuring = false
                        }
                    }, Modifier.fillMaxWidth().height(52.dp), enabled = !measuring, colors = colors) { Text("Ukur ${m.label}") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    listOf("Baru bangun", "Habis latihan", "Kurang tidur", "Sibuk", "Santai").forEach { tag ->
                        AssistChip({ note = tag }, { Text(tag) })
                    }
                }
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Catatan momen") })
                Button({ vm.moment(note.ifBlank { "Momen" }); note = ""; status = "Momen tersimpan" },
                    Modifier.fillMaxWidth().height(52.dp), enabled = !measuring) { Text("+ Catat Momen") }
                Text("Data jam adalah referensi kebugaran, bukan diagnosis medis.", fontSize = 12.sp)
            }
        }
        ResetDialog(reset, { reset = it }) { vm.reset() }
        if (confirm) AlertDialog({ confirm = false },
            title = { Text("Buat ulang data dummy?") },
            text = { Text("Semua data lokal, termasuk hasil ukur dan momen, akan diganti.") },
            confirmButton = { TextButton({ vm.regenerate(); confirm = false }) { Text("Ganti") } },
            dismissButton = { TextButton({ confirm = false }) { Text("Batal") } })
    }
}
