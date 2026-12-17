package com.primebox.app.pro.data.gifts

import android.content.Context

/**
 * Reflection loader that attaches the official [com.primebox.app.pro.core.gifts.SupporterVaultBridge]
 * when compiled into official release builds, while allowing open-source source trees
 * to omit the `com.primebox.app.pro.official` package without compile errors.
 */
object OfficialVaultBootstrap {
    private const val OFFICIAL_BRIDGE_CLASS = "com.primebox.app.pro.official.OfficialSupporterVaultBridge"

    fun registerIfPresent(context: Context) {
        runCatching {
            val bridgeClass = Class.forName(OFFICIAL_BRIDGE_CLASS)
            val registerMethod = bridgeClass.getMethod("register", Context::class.java)
            registerMethod.invoke(null, context.applicationContext)
        }
    }
}
