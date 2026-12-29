package dev.xkt26.popup.ui.screens

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xkt26.popup.system.PermissionHelper
import dev.xkt26.popup.system.RcspProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import dev.xkt26.popup.Xkt26Application

private data class BleSighting(
    val address: String,
    val name: String,
    val rssi: Int,
    val serviceUuids: List<String>,
    val manufacturerDataHex: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticScanScreen(
    onBack: () -> Unit,
    onRequestScanPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val adapter = remember {
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var autoStopRunnable by remember { mutableStateOf<Runnable?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var probing by remember { mutableStateOf(false) }
    var probeLog by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("Run RCSP Probe for XKT26 (Classic SPP) or Start Scan for BLE.") }
    val sightings = remember { mutableStateMapOf<String, BleSighting>() }

    @SuppressLint("MissingPermission")
    fun recordResult(result: ScanResult) {
        val device = result.device ?: return
        val record = result.scanRecord
        val name = record?.deviceName
            ?: runCatching { device.name }.getOrNull()
            ?: "Unknown"
        val uuids = record?.serviceUuids?.map { it.toString() }.orEmpty()
        val mfgData = buildString {
            val array = record?.manufacturerSpecificData
            if (array != null && array.size() > 0) {
                for (i in 0 until array.size()) {
                    val companyId = array.keyAt(i)
                    val bytes = array.valueAt(i) ?: continue
                    if (isNotEmpty()) append("\n")
                    append("0x")
                    append(companyId.toString(16).uppercase().padStart(4, '0'))
                    append(": ")
                    append(bytes.joinToString(" ") { b -> "%02X".format(b) })
                }
            }
        }
        val sighting = BleSighting(
            address = device.address,
            name = name,
            rssi = result.rssi,
            serviceUuids = uuids,
            manufacturerDataHex = mfgData
        )
        mainHandler.post { sightings[device.address] = sighting }
    }

    val callback = remember {
        object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                recordResult(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { recordResult(it) }
            }

            override fun onScanFailed(errorCode: Int) {
                mainHandler.post {
                    autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
                    autoStopRunnable = null
                    scanning = false
                    statusMessage = "Scan failed (error $errorCode)."
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan(timedOut: Boolean = false) {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        autoStopRunnable = null
        if (scanning) {
            runCatching { adapter?.bluetoothLeScanner?.stopScan(callback) }
            scanning = false
            statusMessage = if (sightings.isEmpty()) {
                if (timedOut) {
                    "Scan complete (20s). No BLE devices found."
                } else {
                    "Scan stopped. No BLE devices found."
                }
            } else {
                val prefix = if (timedOut) "Scan complete (20s)." else "Scan stopped."
                "$prefix ${sightings.size} device(s) seen."
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!PermissionHelper.checkStatus(context).bluetoothScanGranted) {
            statusMessage = "Bluetooth Scan permission is required."
            onRequestScanPermission()
            return
        }
        if (adapter?.isEnabled != true) {
            statusMessage = "Bluetooth is turned off. Enable Bluetooth first."
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            statusMessage = "BLE scanner is not available on this device."
            return
        }
        sightings.clear()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        runCatching {
            scanner.startScan(null, settings, callback)
            scanning = true
            statusMessage = "Scanning (read-only, auto-stops in 20s)..."
            val timeoutTask = Runnable { stopScan(timedOut = true) }
            autoStopRunnable = timeoutTask
            mainHandler.postDelayed(timeoutTask, 20_000L)
        }.onFailure { error ->
            statusMessage = "Unable to start scan: ${error.message}"
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopScan() }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text("Diagnostic Scan", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = {
                        stopScan()
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = statusMessage,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { startScan() },
                        enabled = !scanning && !probing,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("BLE Scan")
                    }
                    OutlinedButton(
                        onClick = { stopScan() },
                        enabled = scanning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Stop")
                    }
                }

                // Classic RFCOMM / Jieli RCSP Probe (read-only)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(20.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "XKT26 RCSP/SPP Probe (Read-Only)",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    stopScan()
                                    probing = true
                                    probeLog = "Starting passive 20s listen...\n"
                                    scope.launch(Dispatchers.IO) {
                                        val app = context.applicationContext as Xkt26Application
                                        val settings = app.settingsStore.settings.value
                                        val target = settings.selectedTargetAddress
                                            ?: app.bluetoothMonitor.getBondedTargets().firstOrNull {
                                                app.coordinator.matchesTarget(it.name, it.address, null)
                                            }?.address
                                        if (target == null) {
                                            mainHandler.post {
                                                probeLog += "ERROR: No paired XKT26/Monster target found.\n"
                                                probing = false
                                            }
                                        } else {
                                            RcspProbe.listenPassive(
                                                context = context,
                                                targetAddress = target,
                                                durationMs = 20_000L
                                            ) { line ->
                                                mainHandler.post {
                                                    probeLog += "$line\n"
                                                }
                                            }
                                            mainHandler.post { probing = false }
                                        }
                                    }
                                },
                                enabled = !probing,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (probing) "Listening..." else "Listen 20s")
                            }
                            OutlinedButton(
                                onClick = {
                                    stopScan()
                                    probing = true
                                    probeLog = "Starting probe...\n"
                                    scope.launch(Dispatchers.IO) {
                                        val app = context.applicationContext as Xkt26Application
                                        val settings = app.settingsStore.settings.value
                                        val target = settings.selectedTargetAddress
                                            ?: app.bluetoothMonitor.getBondedTargets().firstOrNull {
                                                app.coordinator.matchesTarget(it.name, it.address, null)
                                            }?.address
                                        if (target == null) {
                                            mainHandler.post {
                                                probeLog += "ERROR: No paired XKT26/Monster target found.\n"
                                                probing = false
                                            }
                                        } else {
                                            RcspProbe.probe(
                                                context = context,
                                                targetAddress = target
                                            ) { line ->
                                                mainHandler.post {
                                                    probeLog += "$line\n"
                                                }
                                            }
                                            mainHandler.post { probing = false }
                                        }
                                    }
                                },
                                enabled = !probing
                            ) {
                                Text("Probe")
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(probeLog))
                                    statusMessage = "Probe log copied to clipboard."
                                },
                                enabled = probeLog.isNotEmpty()
                            ) {
                                Text("Copy")
                            }
                        }
                        if (probeLog.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = probeLog.trimEnd(),
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .verticalScroll(rememberScrollState())
                            )
                        }
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val sorted = sightings.values.sortedByDescending { it.rssi }
                    items(sorted, key = { it.address }) { item ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.name,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${item.rssi} dBm",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = item.address,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (item.serviceUuids.isNotEmpty()) {
                                    Text(
                                        text = "UUIDs: ${item.serviceUuids.joinToString()}",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (item.manufacturerDataHex.isNotEmpty()) {
                                    Text(
                                        text = "Mfg: ${item.manufacturerDataHex}",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
