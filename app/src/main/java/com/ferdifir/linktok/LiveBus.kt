package com.ferdifir.linktok

import java.util.concurrent.CopyOnWriteArrayList

/**
 * Bus kecil di dalam proses: OverlayService mem-posting event, MainActivity
 * mendengarkan status. Tidak perlu broadcast/Service binding karena keduanya
 * hidup di proses yang sama.
 */
object LiveBus {
    fun interface Listener {
        fun onEvent(event: LiveEvent)
    }

    private val listeners = CopyOnWriteArrayList<Listener>()

    fun register(l: Listener) = listeners.add(l)
    fun unregister(l: Listener) = listeners.remove(l)

    fun post(event: LiveEvent) {
        for (l in listeners) l.onEvent(event)
    }
}
