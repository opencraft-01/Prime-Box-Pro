package com.primebox.app.pro.ui.splash

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.primebox.app.pro.R

class SplashArtwork(
    val ring: ImageBitmap,
    val art: ImageBitmap,
    val dot: ImageBitmap,
    val pro: ImageBitmap
)

/** Logo er chobi process shuru hotei background e decode kore rakhe */
object SplashArtworkCache {
    @Volatile
    private var cached: SplashArtwork? = null

    fun peek(): SplashArtwork? = cached

    @Synchronized
    fun load(context: Context): SplashArtwork {
        cached?.let { return it }
        fun decode(id: Int) = BitmapFactory.decodeResource(context.resources, id)
            .asImageBitmap()
            .also { it.prepareToDraw() }
        return SplashArtwork(
            ring = decode(R.drawable.logo_ring),
            art = decode(R.drawable.logo_art),
            dot = decode(R.drawable.logo_dot),
            pro = decode(R.drawable.logo_pro)
        ).also { cached = it }
    }

    fun preload(context: Context) {
        val app = context.applicationContext
        Thread { runCatching { load(app) } }.start()
    }

    /** splash sesh hole memory chhere dao */
    fun release() {
        cached = null
    }
}
