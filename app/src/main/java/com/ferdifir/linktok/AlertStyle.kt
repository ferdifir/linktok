package com.ferdifir.linktok

import android.view.View
import android.widget.TextView

/**
 * Ukuran teks & padding popup alert. Dipakai bersama oleh overlay asli
 * ([OverlayService]) dan pratinjau di layar pengaturan supaya hasil pratinjau
 * sama dengan yang muncul di layar.
 */
fun styleAlertView(view: View, scale: Float, density: Float, glow: Boolean) {
    if (glow) {
        view.setBackgroundResource(R.drawable.bg_modern_glow)
    } else {
        view.setBackgroundResource(R.drawable.bg_alert)
    }
    val s = scale.coerceIn(0.5f, 2.0f)
    val icon = view.findViewById<TextView>(R.id.alert_icon)
    val title = view.findViewById<TextView>(R.id.alert_title)
    val subtitle = view.findViewById<TextView>(R.id.alert_subtitle)
    icon.textSize = 26f * s
    title.textSize = 16f * s
    subtitle.textSize = 13f * s
    val pad = (14f * s * density).toInt()
    view.setPadding(pad, pad, pad, pad)
}
