package com.primebox.app.pro.core.security

import java.util.Base64

/**
 * String obfuscation for links / endpoints baked into the app.
 *
 * The literal in DEX is a XOR+Base64 blob, so a decompiled APK shows no readable URL;
 * the value is only rebuilt in memory when the app asks for it.
 */
object ObfStr {

    private const val KEY = 0x5B

    fun d(encoded: String): String {
        return try {
            val bytes = Base64.getDecoder().decode(encoded)
            val out = ByteArray(bytes.size)
            for (i in bytes.indices) {
                out[i] = (bytes[i].toInt() xor (KEY + (i % 7))).toByte()
            }
            String(out, Charsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }

    /** Build-time helper: produces the encoded form used by [d]. */
    fun e(plain: String): String {
        val bytes = plain.toByteArray(Charsets.UTF_8)
        val out = ByteArray(bytes.size)
        for (i in bytes.indices) {
            out[i] = (bytes[i].toInt() xor (KEY + (i % 7))).toByte()
        }
        return Base64.getEncoder().encodeToString(out)
    }
}
