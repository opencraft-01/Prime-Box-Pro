package com.primebox.app.pro.security

/**
 * JNI bridge to the native C++ RASP library (native-security.so).
 * All checks live in C++ so a patched DEX cannot simply return "safe".
 */
object SecurityNative {

    @Volatile
    private var loaded = false

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(this) {
            if (!loaded) {
                try {
                    System.loadLibrary("native-security")
                    loaded = true
                } catch (_: Throwable) {
                    loaded = false
                }
            }
        }
    }

    /** True when the native RASP library is actually loaded on this device. */
    fun isAvailable(): Boolean {
        ensureLoaded()
        return loaded
    }

    /** Compares the app signing certificate SHA-256 (hex, lowercase) with the pinned production hash. */
    fun verifySignatureHex(hex: String): Boolean {
        ensureLoaded()
        if (!loaded) return false
        return try {
            nativeVerifySignatureHex(hex)
        } catch (_: Throwable) {
            false
        }
    }

    fun detectFrida(): Boolean {
        ensureLoaded()
        if (!loaded) return false
        return try {
            nativeDetectFrida()
        } catch (_: Throwable) {
            false
        }
    }

    fun detectDebugger(): Boolean {
        ensureLoaded()
        if (!loaded) return false
        return try {
            nativeDetectDebugger()
        } catch (_: Throwable) {
            false
        }
    }

    fun detectRoot(): Boolean {
        ensureLoaded()
        if (!loaded) return false
        return try {
            nativeDetectRoot()
        } catch (_: Throwable) {
            false
        }
    }

    fun detectEmulator(): Boolean {
        ensureLoaded()
        if (!loaded) return false
        return try {
            nativeDetectEmulator()
        } catch (_: Throwable) {
            false
        }
    }

    fun getSecret(id: Int): String {
        ensureLoaded()
        if (!loaded) return ""
        return try {
            nativeGetSecret(id) ?: ""
        } catch (_: Throwable) {
            ""
        }
    }

    private external fun nativeVerifySignatureHex(hex: String): Boolean
    private external fun nativeDetectFrida(): Boolean
    private external fun nativeDetectDebugger(): Boolean
    private external fun nativeDetectRoot(): Boolean
    private external fun nativeDetectEmulator(): Boolean
    private external fun nativeGetSecret(id: Int): String
}
