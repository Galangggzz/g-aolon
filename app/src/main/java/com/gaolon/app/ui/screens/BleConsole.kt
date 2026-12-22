@file:SuppressLint("MissingPermission")
package com.gaolon.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.gaolon.app.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private class Ch(val uuid: String, val props: String, val ref: BluetoothGattCharacteristic, val danger: Boolean, val writable: Boolean)
private class Svc(val uuid: String, val chars: List<Ch>, val danger: Boolean)

private fun risky(u: String) = u.lowercase().let { "fe59" in it || it.startsWith("00001530") || "dfu" in it || "ota" in it }
private fun hex(b: ByteArray?) = b?.joinToString(" ") { "%02X".format(it) } ?: ""
private fun ascii(b: ByteArray?) = b?.map { val i = it.toInt() and 0xFF; if (i in 32..126) i.toChar() else '.' }?.joinToString("") ?: ""
private fun props(p: Int) = listOf(2 to "READ", 4 to "WRITE_NR", 8 to "WRITE", 16 to "NOTIFY", 32 to "INDICATE")
    .filter { p and it.first != 0 }.joinToString(" ") { it.second }

@Composable
fun BleConsole() {
    val context = LocalContext.current
    val clip = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val main = remember { Handler(Looper.getMainLooper()) }
    val perms = remember {
        if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    fun granted() = perms.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    var ok by remember { mutableStateOf(granted()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { ok = granted() }
    val devices = remember { mutableStateMapOf<String, Pair<String, Int>>() }
    val services = remember { mutableStateListOf<Svc>() }
    val log = remember { mutableStateListOf<String>() }
    var status by remember { mutableStateOf("Belum terhubung") }
    var scanning by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf(false) }
    var gatt by remember { mutableStateOf<BluetoothGatt?>(null) }
    var selected by remember { mutableStateOf<Ch?>(null) }
    var notifyOn by remember(selected) { mutableStateOf(false) }
    var hexIn by remember { mutableStateOf("") }
    val adapter: BluetoothAdapter? = remember { (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter }
    fun add(dir: String, b: ByteArray?) {
        val t = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        main.post { log.add("$t $dir ${hex(b)} | ${ascii(b)}") }
    }
    val scanCb = remember {
        object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val d = result.device
                main.post { devices[d.address] = (d.name ?: "") to result.rssi }
            }
        }
    }
    val gattCb = remember {
        object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, st: Int, ns: Int) {
                main.post { status = if (ns == BluetoothProfile.STATE_CONNECTED) "Terhubung ke ${g.device.address}" else "Terputus ($st)" }
                if (ns == BluetoothProfile.STATE_CONNECTED) g.discoverServices()
            }
            override fun onServicesDiscovered(g: BluetoothGatt, st: Int) {
                val list = g.services.map { s ->
                    val bad = risky(s.uuid.toString())
                    Svc(s.uuid.toString(), s.characteristics.map { c ->
                        Ch(c.uuid.toString(), props(c.properties), c, bad || risky(c.uuid.toString()), c.properties and 12 != 0)
                    }, bad)
                }
                main.post { services.clear(); services.addAll(list); selected = null }
            }
            @Suppress("DEPRECATION")
            override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) { add("RX", c.value) }
            @Suppress("DEPRECATION")
            override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, st: Int) { add("RX", c.value) }
            override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, st: Int) {
                main.post { log.add("… tulis selesai, status $st") }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { adapter?.bluetoothLeScanner?.stopScan(scanCb); gatt?.close() } }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("BLE Debug Console", fontWeight = FontWeight.Bold)
        Text(status, fontSize = 12.sp)
        if (adapter == null || !adapter.isEnabled) Text("Bluetooth belum aktif.", color = Color(0xFFF59E0B))
        if (!ok) Button({ ask.launch(perms) }) { Text("Beri izin Bluetooth") }
        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                scope.launch {
                    scanning = true; devices.clear()
                    adapter?.bluetoothLeScanner?.startScan(scanCb)
                    delay(10_000)
                    adapter?.bluetoothLeScanner?.stopScan(scanCb)
                    scanning = false
                }
            }, enabled = !scanning && adapter?.isEnabled == true) { Text(if (scanning) "Memindai…" else "Scan") }
            Switch(all, { all = it }); Text("Semua", fontSize = 12.sp)
        }
    }
    devices.entries.filter { e -> all || e.value.first.lowercase().let { "huafit" in it || "s12" in it } }
        .sortedByDescending { it.value.second }.forEach { e ->
            Row(Modifier.fillMaxWidth().inset().clickable {
                adapter?.bluetoothLeScanner?.stopScan(scanCb); gatt?.close()
                gatt = adapter?.getRemoteDevice(e.key)?.connectGatt(context, false, gattCb, BluetoothDevice.TRANSPORT_LE)
                status = "Menghubungkan…"
            }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(e.value.first.ifBlank { "(tanpa nama)" }, fontWeight = FontWeight.Bold); Text(e.key, fontSize = 11.sp) }
                Text("${e.value.second} dBm", fontSize = 12.sp)
            }
        }
    services.forEach { svc ->
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Service ${svc.uuid}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (svc.danger) Text("BAHAYA: OTA/DFU — JANGAN DITULIS", color = Color.White, fontSize = 11.sp,
                modifier = Modifier.background(Color(0xFFDC2626), androidx.compose.foundation.shape.CircleShape).padding(8.dp, 3.dp))
            svc.chars.forEach { c ->
                Column(Modifier.fillMaxWidth().inset().clickable { selected = c }.padding(10.dp)) {
                    Text(c.uuid, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    Text(c.props + if (selected === c) "  ✓" else "", fontSize = 11.sp)
                    if (c.danger) Text("BAHAYA: OTA/DFU — JANGAN DITULIS", color = Color(0xFFDC2626), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    selected?.let { c ->
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Terpilih: ${c.uuid}", fontSize = 11.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ gatt?.readCharacteristic(c.ref) }) { Text("Baca") }
                Switch(notifyOn, { on ->
                    notifyOn = on
                    gatt?.setCharacteristicNotification(c.ref, on)
                    c.ref.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))?.let { d ->
                        @Suppress("DEPRECATION")
                        d.value = if (!on) BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                            else if (c.ref.properties and 16 != 0) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                        @Suppress("DEPRECATION")
                        gatt?.writeDescriptor(d)
                    }
                })
                Text("Notify", fontSize = 12.sp)
            }
            OutlinedTextField(hexIn, { hexIn = it }, Modifier.fillMaxWidth(), label = { Text("Hex, contoh: 01 0A FF") }, singleLine = true)
            Button({
                val clean = hexIn.replace(" ", "")
                if (clean.isEmpty() || clean.length % 2 != 0 || !clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                    log.add("Hex tidak valid")
                } else {
                    val bytes = ByteArray(clean.length / 2) { clean.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
                    @Suppress("DEPRECATION")
                    c.ref.value = bytes
                    c.ref.writeType = if (c.ref.properties and 8 != 0) BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        else BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    @Suppress("DEPRECATION")
                    gatt?.writeCharacteristic(c.ref)
                    add("TX", bytes)
                }
            }, Modifier.fillMaxWidth(), enabled = !c.danger && c.writable) {
                Text(if (c.danger) "Write dinonaktifkan (OTA/DFU)" else "Kirim Hex")
            }
        }
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ clip.setText(AnnotatedString(log.joinToString("\n"))) }) { Text("Copy Log") }
            OutlinedButton({ log.clear() }) { Text("Clear Log") }
        }
        if (log.isEmpty()) Text("Log kosong.", fontSize = 12.sp)
        log.takeLast(200).forEach { Text(it, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
    }
}
