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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.gaolon.app.data.source.*
import com.gaolon.app.domain.Distance
import com.gaolon.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun App() {
    var dark by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf("Beranda") }
    var sheet by remember { mutableStateOf(false) }
    var steps by remember { mutableStateOf(listOf(45, 46, 79)) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("Pilih pengukuran") }
    val source: WatchDataSource = remember { MockWatchSource() }
    val battery by source.batteryLevel.collectAsState()
    val scope = rememberCoroutineScope()

    GaolonTheme(dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("G-AOLON", fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    TextButton({ dark = !dark }) { Text(if (dark) "☀" else "☾", fontSize = 22.sp) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (tab == "Beranda") {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                            .background(Navy).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("HUAFIT S12 PLUS • MODE SIMULASI", color = Cyan, fontSize = 12.sp)
                            Text("Data Simulasi\nSiap Dicoba.", color = Color.White, fontSize = 28.sp,
                                lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                            Button({
                                busy = true
                                scope.launch {
                                    source.syncHistory(0).onSuccess { steps = steps + it.rawSteps }
                                    busy = false
                                }
                            }, Modifier.fillMaxWidth(), enabled = !busy) {
                                Text(if (busy) "Menyinkronkan…" else "Sinkronisasi Sekarang", fontWeight = FontWeight.Bold)
                            }
                            Text("• Baterai ${battery ?: "-"}%", color = Color(0xFFB7CBE0))
                        }
                        val meters = Distance.meters(steps, Distance.stride(180))
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                            Column(Modifier.padding(18.dp)) {
                                Text("Langkah & Jarak")
                                Text("${steps.sum()} langkah", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
                                Text("${Distance.format(meters)} • tinggi contoh 180 cm")
                            }
                        }
                    } else Text("Layar $tab belum dibuat.")
                }
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(Navy).padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    @Composable fun Item(name: String) = Text(name, Modifier.weight(1f)
                        .clickable { tab = name }.padding(vertical = 16.dp),
                        color = if (tab == name) Cyan else Color.White, fontSize = 11.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Item("Beranda"); Item("Analisis")
                    FloatingActionButton({ sheet = true }, shape = CircleShape,
                        containerColor = Color(0xFF2BB9F5), contentColor = OnCyan) { Text("Ukur") }
                    Item("Olahraga"); Item("Perangkat")
                }
            }
        }
        if (sheet) ModalBottomSheet({ sheet = false }) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text(result, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                MetricType.entries.forEach { m ->
                    TextButton({
                        scope.launch {
                            source.measureNow(m).collect {
                                result = if (it is MeasurementState.Done) "${m.label}: ${it.value} ${m.unit}"
                                else "Mengukur ${m.label}…"
                            }
                        }
                    }, enabled = !result.startsWith("Mengukur")) { Text("Ukur ${m.label}") }
                }
                Text("Angka simulasi. Data jam adalah referensi kebugaran, bukan diagnosis medis.", fontSize = 12.sp)
            }
        }
    }
}
