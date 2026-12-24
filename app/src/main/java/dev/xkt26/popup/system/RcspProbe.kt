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

        val queries = listOf(
            // Safe TLV zero-length queries matching the 24-byte init packet format (XX YY 00 00)
            "TLV 03 00 00 00" to byteArrayOf(0x03, 0x00, 0x00, 0x00),
            "TLV 03 01 00 00" to byteArrayOf(0x03, 0x01, 0x00, 0x00),
            "TLV 03 02 00 00" to byteArrayOf(0x03, 0x02, 0x00, 0x00),
            "TLV 03 03 00 00" to byteArrayOf(0x03, 0x03, 0x00, 0x00),
            "TLV 01 01 00 00" to byteArrayOf(0x01, 0x01, 0x00, 0x00),
            "TLV 02 01 00 00" to byteArrayOf(0x02, 0x01, 0x00, 0x00),
            "TLV 04 01 00 00" to byteArrayOf(0x04, 0x01, 0x00, 0x00),
            "TLV 00 01 00 00" to byteArrayOf(0x00, 0x01, 0x00, 0x00),
            // Alternate Jieli RCSP framing variants (flag 0x80 / 0x00)
            "RCSP 80/02" to byteArrayOf(0xFE.toByte(), 0xDC.toByte(), 0xBA.toByte(), 0x80.toByte(), 0x02, 0x00, 0x00, 0xEF.toByte()),
            "RCSP 00/02" to byteArrayOf(0xFE.toByte(), 0xDC.toByte(), 0xBA.toByte(), 0x00, 0x02, 0x00, 0x01, 0x01, 0xEF.toByte()),
            "RCSP C0/02" to buildRcspFrame(opcode = 0x02, sn = 0x01, payload = byteArrayOf()),
            // Plain AT query
            "AT\\r\\n" to "AT\r\n".toByteArray(Charsets.US_ASCII)
        )

        val candidates = listOf(
            "JL_SPP (fe010000)" to JIELI_SPP_UUID,
            "Standard SPP (00001101)" to STANDARD_SPP_UUID
        )

        for ((label, uuid) in candidates) {
            onLog("\n=== $label ===")
            val socket = tryConnect(device, uuid, secure = true, onLog)
                ?: tryConnect(device, uuid, secure = false, onLog)
            if (socket == null) {
                onLog("Skipped (could not connect).")
                continue
            }

            try {
                val input = socket.inputStream
                val output = socket.outputStream
                readAvailable(input, timeoutMs = 500, label = "Initial", onLog = onLog)

                val channelQueries = if (uuid == JIELI_SPP_UUID) {
                    queries
                } else {
                    listOf(
                        "TLV 03 01 00 00" to byteArrayOf(0x03, 0x01, 0x00, 0x00),
                        "RCSP C0/02" to buildRcspFrame(opcode = 0x02, sn = 0x01, payload = byteArrayOf()),
                        "AT\\r\\n" to "AT\r\n".toByteArray(Charsets.US_ASCII)
                    )
                }

                for ((qLabel, frame) in channelQueries) {
                    runCatching {
                        output.write(frame)
                        output.flush()
                    }.onFailure { err ->
                        onLog("TX $qLabel ERROR: ${err.message}")
                        return@onFailure
                    }
                    readAvailable(input, timeoutMs = 350, label = "RX[$qLabel]", onLog = onLog, quietIfEmpty = true)
                }
            } catch (err: IOException) {
                onLog("IO ERROR: ${err.message}")
            } finally {
                runCatching { socket.close() }
            }
        }
        onLog("\nDONE: Multi-protocol probe complete.")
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
        onLog: (String) -> Unit,
        quietIfEmpty: Boolean = false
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
                Thread.sleep(30)
            }
        }
        if (!gotAny && !quietIfEmpty) {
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
