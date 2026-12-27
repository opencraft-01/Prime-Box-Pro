package com.primebox.app.pro.ui.player

import com.primebox.app.pro.core.model.StreamSource

/**
 * The source picked in the details "Play" sheet, waiting for the player to open.
 * The player route only carries ids, so the source is handed over here and read once.
 */
object PreferredPlayback {

    @Volatile private var source: StreamSource? = null

    fun set(picked: StreamSource) {
        source = picked
    }

    fun take(): StreamSource? = source.also { source = null }
}
