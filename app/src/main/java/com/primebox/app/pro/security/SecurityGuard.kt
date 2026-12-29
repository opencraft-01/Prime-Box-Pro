package com.primebox.app.pro.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.util.Log
import java.security.MessageDigest
import kotlin.system.exitProcess

/**
 * Runtime application self-protection entry point.
 *
 * Release builds (non-debuggable):
 *  - signature mismatch  -> terminate (blocks re-signed mod APKs)
 *  - Frida / hook library -> terminate
 *  - attached debugger    -> terminate
 *  - emulator             -> terminate
 *  - root / Magisk        -> logged only (custom ROMs can trigger it; never kill)
 *
 * Installer source is not enforced: the app is distributed as a sideloaded APK and
 * updates itself in-app, so any installer is accepted.
 */
object SecurityGuard {

    private const val TAG = "SecurityGuard"

    @Volatile
    private var checked = false

    fun enforce(context: Context) {
        if (checked) return
        checked = true

        val debuggable = try {
            (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        } catch (_: Throwable) {
            true
        }
        // Debug builds are never blocked, so development stays possible.
        if (debuggable) return

        // Fail-open: if the native library could not load on this device (e.g. an ABI we
        // do not ship), skip the native checks instead of killing a healthy install.
        if (!SecurityNative.isAvailable()) {
            Log.w(TAG, "native security library unavailable; skipping native checks")
            return
        }

        try {
            if (!verifySignature(context)) {
                terminate("signature mismatch")
            }
            if (SecurityNative.detectFrida()) {
                terminate("hook framework detected")
            }
            if (SecurityNative.detectDebugger()) {
                terminate("debugger attached")
            }
            if (SecurityNative.detectEmulator()) {
                terminate("emulator detected")
            }
            if (SecurityNative.detectRoot()) {
                Log.w(TAG, "root environment detected (not blocking)")
            }
            startRuntimeWatch()
        } catch (t: Throwable) {
            Log.w(TAG, "security check skipped: ${t.message}")
        }
    }

    @Volatile
    private var watchStarted = false

    /**
     * Re-runs the cheap native checks every few seconds while the app is alive, so a
     * hook framework or debugger attached after launch is still caught.
     */
    fun startRuntimeWatch() {
        if (watchStarted) return
        watchStarted = true
        try {
            val thread = Thread({
                while (true) {
                    try {
                        Thread.sleep(20_000L)
                        if (!SecurityNative.isAvailable()) continue
                        if (SecurityNative.detectFrida()) terminate("hook framework detected (runtime)")
                        if (SecurityNative.detectDebugger()) terminate("debugger attached (runtime)")
                    } catch (_: Throwable) {
                    }
                }
            }, "security-watch")
            thread.isDaemon = true
            thread.start()
        } catch (_: Throwable) {
        }
    }

    private fun verifySignature(context: Context): Boolean {
        val pm = context.packageManager
        val signatures = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                info.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
            }
        } catch (_: Throwable) {
            null
        } ?: return false

        val cert = signatures.firstOrNull()?.toByteArray() ?: return false
        val digest = MessageDigest.getInstance("SHA-256").digest(cert)
        val hex = digest.joinToString("") { "%02x".format(it) }
        return SecurityNative.verifySignatureHex(hex)
    }

    private fun terminate(reason: String) {
        Log.e(TAG, "integrity check failed: $reason")
        try {
            Process.killProcess(Process.myPid())
        } catch (_: Throwable) {
        }
        exitProcess(0)
    }
}
