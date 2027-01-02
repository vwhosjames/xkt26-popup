package dev.xkt26.popup.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    NEEDS_PERMISSION,
    READY
}

/**
 * Integrates with Shizuku (no root) to execute `svc bluetooth disable` on Android 13-15,
 * where normal third-party apps are blocked from disabling Bluetooth.
 */
object ShizukuBluetoothController {

    const val PERMISSION_REQUEST_CODE = 2601
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    fun getStatus(context: Context): ShizukuStatus {
        val installed = runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
        if (!installed) return ShizukuStatus.NOT_INSTALLED

        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!running) return ShizukuStatus.NOT_RUNNING

        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        return if (granted) ShizukuStatus.READY else ShizukuStatus.NEEDS_PERMISSION
    }

    fun requestPermission() {
        runCatching {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            }
        }
    }

    fun openShizukuOrStoreIntent(context: Context): Intent {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (launch != null) return launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://shizuku.rikka.app/")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /**
     * Turns off Bluetooth via Shizuku shell UID (2000).
     * Returns true if the shell command exited with code 0.
     */
    fun disableBluetooth(): Boolean {
        return runCatching {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return false
            }
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(
                null,
                arrayOf("sh", "-c", "svc bluetooth disable"),
                null,
                null
            ) as? ShizukuRemoteProcess ?: return false
            val exitCode = process.waitFor()
            runCatching { process.destroy() }
            exitCode == 0
        }.getOrDefault(false)
    }
}
