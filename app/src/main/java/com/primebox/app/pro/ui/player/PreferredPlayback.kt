package com.primebox.app.pro.ui.player

/**
 * Carries the source the user picked in the details screen's play sheet through to the
 * player. The player route only takes ids, so without this the choice was dropped and the
 * player fell back to its own default source.
 *
 * One-shot: [take] clears it, so a later normal play is not hijacked.
 */
object PreferredPlayback {

    @Volatile private var url: String? = null
    @Volatile private var headers: Map<String, String> = emptyMap()
    @Volatile private var label: String? = null

    fun set(url: String, headers: Map<String, String> = emptyMap(), label: String? = null) {
        this.url = url.takeIf { it.isNotBlank() }
        this.headers = headers
        this.label = label
    }

    fun take(): Pending? {
        val u = url ?: return null
        val h = headers
        val l = label
        url = null
        headers = emptyMap()
        label = null
        return Pending(u, h, l)
    }

    data class Pending(
        val url: String,
        val headers: Map<String, String>,
        val label: String?
    )
}
