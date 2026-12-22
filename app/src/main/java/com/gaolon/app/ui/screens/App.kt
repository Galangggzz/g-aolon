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
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gaolon.app.data.*
import com.gaolon.app.ui.components.*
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
        ModalNavigationDrawer(drawerState = drawer,
            scrimColor = Color.Black.copy(alpha = if (android.os.Build.VERSION.SDK_INT >= 31) .35f else .45f), drawerContent = {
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
                                modifier = if (tab == item) Modifier.background(Brush.horizontalGradient(listOf(Color(0xE08EE0FF), Cyan.copy(alpha = .35f))), RoundedCornerShape(14.dp)) else Modifier,
                                shape = RoundedCornerShape(14.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = Color.Transparent, unselectedContainerColor = Color.Transparent,
                                    selectedTextColor = OnCyan, unselectedTextColor = Color.White),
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
            Surface(Modifier.fillMaxSize().then(if (drawer.targetValue == DrawerValue.Open) Modifier.blur(4.dp) else Modifier), color = MaterialTheme.colorScheme.background) {
                val scroll = key(tab) { rememberScrollState() }
                AmbientMeshBackground(s.dark) { scroll.value.toFloat() }
                Column(Modifier.statusBarsPadding().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val top = if (s.dark) Navy else Color.White
                    val rot by animateFloatAsState(if (s.dark) 360f else 0f, label = "rot")
                    val onTop = if (s.dark) Color.White else Navy
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Circle("≡", Navy, Color.White) { scope.launch { drawer.open() } }
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = .7f)) {
                            Text("G-AOLON", Modifier.padding(24.dp, 10.dp), fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        }
                        Box(Modifier.graphicsLayer { rotationZ = rot }) { Circle(if (s.dark) "☀\uFE0E" else "☾", top, onTop) { vm.save(s.copy(dark = !s.dark)) } }
                    }
                    val enter = remember(tab) { Animatable(0f) }
                    LaunchedEffect(tab) { enter.animateTo(1f, tween(220)) }
                    Column(Modifier.weight(1f).graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * size.height / 28 }.verticalScroll(scroll),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (tab) {
                            "Beranda" -> Beranda(vm, s, source, { scroll.value.toFloat() }, { metric = it; tab = "Analisis" }) { a ->
                                if (a == "Mulai Lari" || a == "Striking") {
                                    if (vm.sport == null) vm.start(if (a == "Striking") a else "Lari Luar Ruangan")
                                    tab = "Olahraga"
                                } else { sheet = true }
                                Unit
                            }
                            "Profil & Kalibrasi Jarak" -> Profil(vm, s)
                            "Analisis" -> Analisis(vm, s, metric) { metric = it }
                            "Arsip Kalender" -> Arsip(vm, s) { tab = "Analisis" }
                            "Export JSON/CSV" -> Ekspor(vm)
                            "Katalog Watchface (Tahap 2)" -> Watchface()
                            "BLE Debug Console" -> BleConsole()
                            "Olahraga" -> Olahraga(vm, s)
                            "Perangkat" -> Perangkat(vm, source, { scope.launch { vm.sync(source) } }, { vm.reset() })
                            else -> Text("$tab belum dibuat (tahap berikutnya).")
                        }
                    }
                    Dock(tab, { tab = it }) { sheet = true }
                }
            }
        }
        GrainTextureOverlay(s.dark)
        Splash()
        // State pengukuran hidup di dalam sheet: otomatis batal & bersih saat ditutup.
        if (sheet) ModalBottomSheet({ sheet = false }, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .96f)) {
            var status by remember { mutableStateOf("Pilih pengukuran") }
            var measuring by remember { mutableStateOf(false) }
            var note by remember { mutableStateOf("") }
            val job = rememberCoroutineScope()
            val colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(status, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricType.entries.forEach { m ->
                        Column(Modifier.weight(1f).bouncyClickable {
                            if (!measuring) {
                                measuring = true
                                status = if (s.ble) "Bluetooth belum didukung" else "Mengukur ${m.label}…"
                                job.launch {
                                    source.measureNow(m).collect {
                                        if (it is MeasurementState.Done) { status = "${m.label}: ${fmt(m, it.value)}"; vm.record(m, it.value) }
                                    }
                                    measuring = false
                                }
                            }
                        }.inset().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(listOf("♥", "◉", "≋")[m.ordinal], fontSize = 26.sp,
                                color = listOf(Color(0xFFF43F5E), Color(0xFF0EA5E9), Color(0xFFF59E0B))[m.ordinal])
                            Text("Ukur ${m.label}", fontSize = 12.sp)
                        }
                    }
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
