package dev.xkt26.popup.system

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import java.io.IOException
import java.util.UUID

/**
 * Read-only Classic Bluetooth RFCOMM/SPP probe for Zhuhai Jieli (0x05D6) RCSP devices.
 * Only connects and sends non-destructive status/info query frames; never writes firmware or settings.
 */
object RcspProbe {

    val JIELI_SPP_UUID: UUID = UUID.fromString("fe010000-1234-5678-abcd-00805f9b34fb")
    val STANDARD_SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")

    @SuppressLint("MissingPermission")
    fun listenPassive(
        context: Context,
        targetAddress: String,
        durationMs: Long = 20_000L,
        onLog: (String) -> Unit
    ) {
        val device = resolveDevice(context, targetAddress, onLog) ?: return
        val socket = openSppSocket(device, onLog) ?: return

        try {
            val input = socket.inputStream
            val start = System.currentTimeMillis()
            val deadline = start + durationMs
            val buffer = ByteArray(1024)
            onLog("\nLISTENING (${durationMs / 1000}s, ZERO TX).")
            onLog("Now toggle Game Mode / ANC or put a bud in the case!")
            while (System.currentTimeMillis() < deadline) {
                val avail = runCatching { input.available() }.getOrDefault(0)
                if (avail > 0) {
                    val read = runCatching { input.read(buffer, 0, minOf(avail, buffer.size)) }.getOrDefault(0)
                    if (read > 0) {
                        val elapsed = System.currentTimeMillis() - start
                        onLog("[+${elapsed}ms] RX ($read B): ${buffer.copyOf(read).toHex()}")
                    }
                } else {
                    Thread.sleep(40)
                }
            }
            onLog("\nDONE: Passive listen complete.")
        } catch (err: IOException) {
            onLog("IO ERROR: ${err.message}")
        } finally {
            runCatching { socket.close() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveDevice(
        context: Context,
        targetAddress: String,
        onLog: (String) -> Unit
    ): BluetoothDevice? {
        if (!PermissionHelper.checkStatus(context).bluetoothConnectGranted) {
            onLog("ERROR: Bluetooth Connect permission is missing.")
            return null
        }
        val adapter: BluetoothAdapter? =
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter == null || !adapter.isEnabled) {
            onLog("ERROR: Bluetooth is disabled.")
            return null
        }
        return runCatching { adapter.getRemoteDevice(targetAddress) }.getOrElse {
            onLog("ERROR: Invalid device address $targetAddress")
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun openSppSocket(
        device: BluetoothDevice,
        onLog: (String) -> Unit
    ): BluetoothSocket? {
        onLog("Target: ${runCatching { device.name }.getOrNull() ?: "Unknown"} (${device.address})")
        val candidates = listOf(
            "JL_SPP (fe010000)" to JIELI_SPP_UUID,
            "Standard SPP (00001101)" to STANDARD_SPP_UUID
        )
        for ((label, uuid) in candidates) {
            onLog("Trying RFCOMM connect -> $label ...")
            val connectedSocket = tryConnect(device, uuid, secure = true, onLog)
                ?: tryConnect(device, uuid, secure = false, onLog)
            if (connectedSocket != null) {
                onLog("CONNECTED via $label!")
                return connectedSocket
            }
        }
        onLog("\nDONE: Could not open RFCOMM socket on either UUID.")
        return null
    }

    @SuppressLint("MissingPermission")
    fun probe(
        context: Context,
        targetAddress: String,
        onLog: (String) -> Unit
    ) {
        val device = resolveDevice(context, targetAddress, onLog) ?: return
        val uuids = runCatching { device.uuids?.map { it.uuid.toString() }.orEmpty() }.getOrDefault(emptyList())
        onLog("Cached UUIDs (${uuids.size}):")
        uuids.forEach { onLog("  $it") }
        val socket = openSppSocket(device, onLog) ?: return

        try {
            val input = socket.inputStream
            val output = socket.outputStream

            // First check if device sends unsolicited greeting bytes upon connect
            readAvailable(input, timeoutMs = 800, label = "Initial", onLog = onLog)

            // Safe, read-only Jieli RCSP query frames:
            // Format: FE DC BA | flags(C0=cmd+resp) | opcode | len(2B BE, includes sn) | sn | payload | EF
            val queries = listOf(
                "0x02 GET_TARGET_FEATURE_MAP" to buildRcspFrame(opcode = 0x02, sn = 0x01, payload = byteArrayOf()),
                "0x03 GET_TARGET_INFO (all)" to buildRcspFrame(
                    opcode = 0x03,
                    sn = 0x02,
                    payload = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
                ),
                "0xC1 GET_ADV_INFO (all)" to buildRcspFrame(
                    opcode = 0xC1.toByte(),
                    sn = 0x03,
                    payload = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
                ),
                "0x07 GET_SYS_INFO (mask=FF)" to buildRcspFrame(
                    opcode = 0x07,
                    sn = 0x04,
                    payload = byteArrayOf(0x00, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
                )
            )

            for ((label, frame) in queries) {
                onLog("\nTX $label: ${frame.toHex()}")
                runCatching {
                    output.write(frame)
                    output.flush()
                }.onFailure { err ->
                    onLog("TX ERROR: ${err.message}")
                    break
                }
                readAvailable(input, timeoutMs = 1200, label = "RX", onLog = onLog)
            }
            onLog("\nDONE: Probe complete (read-only).")
        } catch (err: IOException) {
            onLog("IO ERROR: ${err.message}")
        } finally {
            runCatching { socket.close() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun tryConnect(
        device: BluetoothDevice,
        uuid: UUID,
        secure: Boolean,
        onLog: (String) -> Unit
    ): BluetoothSocket? {
        return runCatching {
            val s = if (secure) {
                device.createRfcommSocketToServiceRecord(uuid)
            } else {
                device.createInsecureRfcommSocketToServiceRecord(uuid)
            }
            s.connect()
            s
        }.onFailure { err ->
            onLog("  ${if (secure) "secure" else "insecure"} failed: ${err.message}")
        }.getOrNull()
    }

    private fun readAvailable(
        input: java.io.InputStream,
        timeoutMs: Long,
        label: String,
        onLog: (String) -> Unit
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        val buffer = ByteArray(1024)
        var gotAny = false
        while (System.currentTimeMillis() < deadline) {
            val avail = runCatching { input.available() }.getOrDefault(0)
            if (avail > 0) {
                val read = runCatching { input.read(buffer, 0, minOf(avail, buffer.size)) }.getOrDefault(0)
                if (read > 0) {
                    gotAny = true
                    onLog("$label ($read B): ${buffer.copyOf(read).toHex()}")
                }
            } else {
                Thread.sleep(50)
            }
        }
        if (!gotAny) {
            onLog("$label: (no bytes within ${timeoutMs}ms)")
        }
    }

    fun buildRcspFrame(opcode: Byte, sn: Byte, payload: ByteArray): ByteArray {
        val length = 1 + payload.size // sn + payload
        val frame = ByteArray(3 + 1 + 1 + 2 + length + 1)
        frame[0] = 0xFE.toByte()
        frame[1] = 0xDC.toByte()
        frame[2] = 0xBA.toByte()
        frame[3] = 0xC0.toByte() // command packet, expects response
        frame[4] = opcode
        frame[5] = ((length shr 8) and 0xFF).toByte()
        frame[6] = (length and 0xFF).toByte()
        frame[7] = sn
        payload.copyInto(frame, destinationOffset = 8)
        frame[frame.lastIndex] = 0xEF.toByte()
        return frame
    }

    private fun ByteArray.toHex(): String = joinToString(" ") { "%02X".format(it) }
}
