package com.primebox.app.pro.ui.splash

import android.os.Handler
import android.os.Looper

/** Je kaj app khulte lagena, seta splash sesh howar por ekta ekta kore chalay */
object AfterSplash {
    private val main = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<() -> Unit>()
    private var released = false

    // kono karone splash na chole o (deep link, service) kaj gulo atke thakbe na
    private val fallback = Runnable { release() }

    fun run(task: () -> Unit) {
        main.post {
            queue.addLast(task)
            if (released) drain() else {
                main.removeCallbacks(fallback)
                main.postDelayed(fallback, 6000)
            }
        }
    }

    fun release() {
        main.post {
            if (released) return@post
            released = true
            main.removeCallbacks(fallback)
            drain()
        }
    }

    private fun drain() {
        val task = queue.removeFirstOrNull() ?: return
        runCatching { task() }
        main.postDelayed({ drain() }, 120)
    }
}
