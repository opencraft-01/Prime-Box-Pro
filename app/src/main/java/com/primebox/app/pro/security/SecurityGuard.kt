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
        } catch (t: Throwable) {
            Log.w(TAG, "security check skipped: ${t.message}")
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
