@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.gaolon.app.ui.screens

import android.content.Intent
import android.media.RingtoneManager
import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.*
import com.gaolon.app.data.*
import com.gaolon.app.ui.components.*
import com.gaolon.app.data.source.*
import com.gaolon.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private val Mint = Color(0xFF10B981)
private val Amber = Color(0xFFF59E0B)
private val Rose = Color(0xFFF43F5E)
private val Sky = Color(0xFF38BDF8)

@Composable fun Rings(values: List<Float>) = Canvas(Modifier.size(96.dp)) {
    listOf(Mint, Amber, Cyan).forEachIndexed { i, c ->
        val pad = i * 12.dp.toPx() + 5.dp.toPx()
        val area = Size(size.width - pad * 2, size.height - pad * 2)
        val st = Stroke(8.dp.toPx())
        drawArc(c.copy(alpha = .2f), 0f, 360f, false, Offset(pad, pad), area, style = st)
        drawArc(c, -90f, 360f * values[i].coerceIn(0f, 1f), false, Offset(pad, pad), area, style = st)
    }
}

@Composable fun Spark(v: List<Int>) = Canvas(Modifier.fillMaxWidth().height(40.dp)) {
    if (v.size < 2) return@Canvas
    val low = v.min(); val span = (v.max() - low).coerceAtLeast(1)
    fun p(i: Int) = Offset(i * size.width / (v.size - 1), size.height * (1 - (v[i] - low) / span.toFloat()))
    for (i in 1 until v.size) drawLine(Rose, p(i - 1), p(i), 2.dp.toPx())
}

@Composable fun StressBar(v: List<Int>) = Row(Modifier.fillMaxWidth().height(8.dp)) {
    listOf(0..29 to Mint, 30..59 to Sky, 60..79 to Amber, 80..100 to Rose).forEach { (r, c) ->
        val n = v.count { it in r }
        if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(c))
    }
}

@Composable private fun Block(title: String, content: @Composable ColumnScope.() -> Unit) =
    GlassCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.Bold); content()
        }
    }

@Composable private fun Chips(items: List<String>, selected: String, pick: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        items.forEach { FilterChip(it == selected, { pick(it) }, { Text(it) }) }
    }

private val MET = linkedMapOf("Lari Luar Ruangan" to 9.0, "Bersepeda" to 7.0, "Latihan Bebas" to 5.0,
    "Lompat Tali" to 11.0, "Striking" to 8.0, "Jalan Kaki" to 3.5, "Badminton" to 5.5, "Yoga" to 2.8,
    "Angkat Beban" to 5.0, "Futsal" to 8.0)
private fun kcal(type: String, sec: Long, kg: Int) = ((MET[type] ?: 5.0) * kg * sec / 3600).toInt()
private fun clock(s: Long) = "%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)

@Composable fun Olahraga(vm: MainViewModel, s: Settings) {
    val history by remember { vm.workouts }.collectAsState(emptyList())
    var outdoor by remember { mutableStateOf(true) }
    var more by remember { mutableStateOf(false) }
    val active = vm.sport
    if (active == null) {
        Segmented(listOf("Luar Ruangan", "Dalam Ruangan"), if (outdoor) "Luar Ruangan" else "Dalam Ruangan") {
            outdoor = it == "Luar Ruangan"
        }
        val names = MET.keys.toList()
        (if (outdoor) names.take(2) else names.subList(2, 5)).forEach {
            Button({ vm.start(it) }, Modifier.fillMaxWidth()) { Text("Mulai $it") }
        }
        Box {
            OutlinedButton({ more = true }) { Text("+ Olahraga lain") }
            DropdownMenu(more, { more = false }) {
                names.drop(5).forEach { DropdownMenuItem({ Text(it) }, { more = false; vm.start(it) }) }
            }
        }
        Block("Riwayat Sesi Olahraga") {
            if (history.isEmpty()) Text("Belum ada sesi.")
            history.take(15).forEach {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp).inset().padding(12.dp),
                    Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Text(if ("Lari" in it.type) "🏃" else if (it.type == "Bersepeda") "🚴" else "🏅",
                        Modifier.background(Cyan.copy(alpha = .14f), RoundedCornerShape(10.dp)).padding(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(it.type, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it.start)), fontSize = 11.sp)
                        Text(clock(it.durationSec.toLong()), fontSize = 11.sp, color = Cyan)
                    }
                    Text("${kcal(it.type, it.durationSec.toLong(), s.weight)} kkal", fontWeight = FontWeight.Bold)
                }
            }
        }
    } else {
        var now by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
        var hr by remember { mutableStateOf(95) }
        LaunchedEffect(vm.since) {
            while (true) {
                now = SystemClock.elapsedRealtime()
                if (vm.since > 0) hr = (hr + (-3..4).random()).coerceIn(90, 175)
                delay(1000)
            }
        }
        val sec = (vm.acc + if (vm.since > 0) (now - vm.since).coerceAtLeast(0) else 0) / 1000
        val pct = hr * 100 / (220 - s.age).coerceAtLeast(1)
        val zone = listOf("Santai", "Pemanasan", "Ringan", "Bakar Lemak", "Kardio Berat", "Puncak")[(pct / 10 - 4).coerceIn(0, 5)]
        Block(active) {
            Text(clock(sec), fontSize = 48.sp, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
            Text("HR $hr bpm (simulasi) • $zone")
            Text("${kcal(active, sec, s.weight)} kkal (estimasi)")
            val speed = when (active) { "Lari Luar Ruangan" -> 2.5; "Bersepeda" -> 5.0; else -> 0.0 }
            if (speed > 0) {
                Text("GPS: simulasi, belum memakai lokasi asli")
                Text("Jarak ${"%.2f".format(sec * speed / 1000)} km • Pace ${clock((1000 / speed).toLong()).drop(3)} /km")
                Canvas(Modifier.fillMaxWidth().height(120.dp).background(Navy)) {
                    val n = (sec % 60).toInt()
                    fun p(i: Int) = Offset(size.width * i / 60, size.height * (.5f + .3f * kotlin.math.sin(i / 6f)))
                    for (i in 1..n) drawLine(Cyan, p(i - 1), p(i), 4.dp.toPx())
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button({ vm.pause() }) { Text(if (vm.since > 0) "Pause" else "Resume") }
            OutlinedButton({ vm.finish(sec.toInt()) }) { Text("Akhiri & Simpan") }
        }
    }
}

@Composable fun ResetDialog(step: Int, set: (Int) -> Unit, reset: () -> Unit) {
    if (step > 0) AlertDialog({ set(0) },
        title = { Text(if (step == 1) "Hapus semua data lokal?" else "Yakin? Tidak bisa dibatalkan") },
        text = { Text("Langkah, pengukuran, tidur, olahraga, dan momen akan dihapus.") },
        confirmButton = { TextButton({ if (step == 1) set(2) else { reset(); set(0) } }) { Text(if (step == 1) "Lanjut" else "Hapus permanen") } },
        dismissButton = { TextButton({ set(0) }) { Text("Batal") } })
}

@Composable fun Perangkat(vm: MainViewModel, source: WatchDataSource, sync: () -> Unit, reset: () -> Unit) {
    val prefs by remember { vm.prefs }.collectAsState(null)
    val p = prefs ?: return
    val on = p[stringSetPreferencesKey("on")].orEmpty()
    fun int(k: String, d: Int) = p[intPreferencesKey(k)] ?: d
    val interval = int("interval", 10); val from = int("from", 8); val to = int("to", 22); val secs = int("screen", 10)
    val state by source.connectionState.collectAsState()
    val battery by source.batteryLevel.collectAsState()
    val context = LocalContext.current
    val clip = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf("") }
    var timing by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf(0) }
    val off = "disconnected" in on
    LaunchedEffect(on, interval, secs, source) {
        source.updateHealthSettings(WatchHealthSettings("hr" in on, "spo2" in on, interval))
        source.updateDeviceSettings(WatchDeviceSettings("raise" in on, secs))
        source.updateNotificationSettings(WatchNotificationSettings("call" in on, "sms" in on))
    }
    @Composable fun toggle(key: String, label: String) =
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f)); Switch(key in on, { vm.toggle(key) }, colors = SwitchDefaults.colors(checkedTrackColor = Cyan, checkedThumbColor = Color.White,
                uncheckedTrackColor = Color(0x6694ADC7), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent))
        }

    Column(Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(28.dp)).padding(20.dp)) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Text("huafit S12 Plus", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("${if (off) "Terputus" else state.name} • Baterai ${battery ?: "-"}%")
            TextButton({ clip.setText(AnnotatedString("AA:BB:CC:12:34:56")); info = "MAC disalin" }) {
                Text("MAC (contoh) AA:BB:CC:12:34:56  ⧉", color = Cyan)
            }
            Button(sync, enabled = !off) { Text("Sinkronisasi Sekarang") }
        }
    }
    if (info.isNotEmpty()) Text(info, color = Cyan)
    Block("Pemantauan Kesehatan Otomatis") {
        toggle("hr", "Detak jantung otomatis"); toggle("spo2", "Oksigen darah otomatis")
        toggle("sit", "Pengingat duduk lama"); toggle("mood", "Mood & Stres otomatis")
        OutlinedButton({ timing = true }) { Text("Tiap $interval menit • $from.00–$to.00") }
    }
    Block("Notifikasi & Komunikasi") {
        toggle("call", "Panggilan masuk"); toggle("sms", "SMS")
        val extra = on.filter { it.startsWith("app_") }.map { it.drop(4) }
        (listOf("WhatsApp", "Telegram", "Gmail", "Instagram", "YouTube") + extra).distinct().forEach { toggle("app_$it", it) }
        OutlinedButton({ picker = true }) { Text("+ Pilih aplikasi") }
    }
    Block("Pengaturan Perangkat") {
        toggle("raise", "Angkat pergelangan nyalakan layar")
        toggle("camera", "Rana kamera jarak jauh")
        Text("Kamera jarak jauh baru bekerja setelah protokol Bluetooth dipetakan.", fontSize = 12.sp)
        OutlinedButton({ scope.launch { info = if (source.findWatch().isSuccess) "Perintah cari jam terkirim (simulasi)" else "Belum didukung" } }) {
            Text("Temukan jam tangan saya")
        }
        toggle("phone", "Cari ponsel saya")
        OutlinedButton({
            scope.launch {
                RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
                    ?.let { it.play(); try { delay(3000) } finally { it.stop() } }
            }
        }, enabled = "phone" in on) { Text("Uji dering") }
        Text("Durasi layar menyala (detik)")
        Chips(listOf("5", "10", "15", "30"), "$secs") { vm.setInt("screen", it.toInt()) }
        Text("Bahasa perangkat")
        Chips(listOf("Indonesia", "English"), if ("english" in on) "English" else "Indonesia") {
            if ((it == "English") != ("english" in on)) vm.toggle("english")
        }
    }
    Block("Segera Hadir (Tahap 2)") {
        listOf("Kustomisasi Watchface", "Buku Alamat & Panggilan SOS", "Panggilan Bluetooth Jam").forEach { Text("🔒 $it") }
    }
    Block("Data & Koneksi") {
        OutlinedButton({ ask = 1 }) { Text("Hapus Data Lokal") }
        OutlinedButton({ vm.toggle("disconnected"); scope.launch { source.disconnect() } }) {
            Text(if (off) "Sambungkan Lagi" else "Putuskan Sambungan")
        }
    }
    ResetDialog(ask, { ask = it }, reset)
    if (timing) {
        val f = remember { mutableStateListOf("$interval", "$from", "$to") }
        AlertDialog({ timing = false }, title = { Text("Interval & jam aktif") },
            text = {
                Column {
                    listOf("Interval (menit)", "Mulai (0–23)", "Selesai (0–23)").forEachIndexed { i, l ->
                        OutlinedTextField(f[i], { f[i] = it }, label = { Text(l) })
                    }
                }
            },
            confirmButton = {
                TextButton({
                    vm.setInt("interval", (f[0].toIntOrNull() ?: interval).coerceIn(1, 120))
                    vm.setInt("from", (f[1].toIntOrNull() ?: from).coerceIn(0, 23))
                    vm.setInt("to", (f[2].toIntOrNull() ?: to).coerceIn(0, 23))
                    timing = false
                }) { Text("Simpan") }
            })
    }
    if (picker) {
        val apps = remember {
            val pm = context.packageManager
            runCatching {
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .map { it.loadLabel(pm).toString() }.distinct().sorted()
            }.getOrDefault(emptyList()).ifEmpty { listOf("LINE", "Facebook", "TikTok") }
        }
        AlertDialog({ picker = false }, title = { Text("Pilih aplikasi") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { apps.forEach { toggle("app_$it", it) } } },
            confirmButton = { TextButton({ picker = false }) { Text("Selesai") } })
    }
}
