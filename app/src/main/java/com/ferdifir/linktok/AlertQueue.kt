package com.ferdifir.linktok

import android.os.Handler
import android.os.Looper

/**
 * Memainkan alert satu per satu supaya tidak tabrakan — pola yang sama dengan
 * antrean alert gaya OBS/StreamElements.
 */
class AlertQueue(
    private val show: (Alert) -> Unit,
    private val hide: () -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<Alert>()
    private var busy = false

    fun enqueue(alert: Alert) {
        queue.addLast(alert)
        pump()
    }

    private fun pump() {
        if (busy || queue.isEmpty()) return
        busy = true
        val alert = queue.removeFirst()
        show(alert)
        handler.postDelayed({
            hide()
            busy = false
            pump()
        }, alert.durationMs)
    }

    fun clear() {
        queue.clear()
        handler.removeCallbacksAndMessages(null)
        busy = false
    }
}
