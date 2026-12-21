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
