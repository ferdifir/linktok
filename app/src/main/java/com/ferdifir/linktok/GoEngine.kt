package com.ferdifir.linktok

import com.ferdifir.linktokbridge.engine.Engine
import com.ferdifir.linktokbridge.engine.Engine_
import com.ferdifir.linktokbridge.engine.Listener

/**
 * Pembungkus tipis untuk library inti internal. Semua logika event ada di
 * library native; kelas ini cuma menyambungkan OnEvent(JSON) ke pemanggil.
 *
 * Catatan: listener native dipanggil dari thread JNI, jadi pemanggil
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
