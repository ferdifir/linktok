package com.ferdifir.linktok

import com.ferdifir.linktok.engine.Engine
import com.ferdifir.linktok.engine.Engine_
import com.ferdifir.linktok.engine.Listener

/**
 * Pembungkus tipis untuk "otak" Go (gomobile). Semua logika event ada di Go;
 * kelas ini cuma menyambungkan OnEvent(JSON) ke pemanggil.
 *
 * Catatan: listener Go dipanggil dari thread JNI (goroutine), jadi pemanggil
 * WAJIB pindah ke main thread sebelum menyentuh UI.
 */
class GoEngine {
    private val engine: Engine_ = Engine.new_()

    fun setListener(onEvent: (String) -> Unit) {
        engine.setListener(Listener { json -> onEvent(json) })
    }

    fun connect(username: String, apiKey: String, simulate: Boolean) {
        engine.connect(username, apiKey, simulate)
    }

    fun disconnect() {
        engine.disconnect()
    }
}
