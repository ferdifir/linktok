package com.ferdifir.linktok

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color

/**
 * Setelan kamera overlay lokal. Semua nilai disimpan di SharedPreferences
 * terpisah dan tidak pernah dikirim ke server.
 */
object CameraOverlaySettings {
    const val PREFS = "camera_overlay"

    const val KEY_MIRROR = "mirror"
    const val KEY_PASS = "pass"
    const val KEY_BACK = "back"
    const val KEY_ECO = "eco"
    const val KEY_TORCH = "torch"
    const val KEY_LOCK = "lock"
    const val KEY_ROTATION = "rotation"
    const val KEY_ZOOM = "zoom"
    const val KEY_SHAPE = "shape"
    const val KEY_RATIO = "ratio"
    const val KEY_COLOR = "color"
    const val KEY_SIZE = "size"
    const val KEY_ALPHA = "alpha"
    const val KEY_BORDER = "border"
    const val KEY_X = "x"
    const val KEY_Y = "y"

    const val DEFAULT_SIZE = 168
    const val DEFAULT_ALPHA = 100
    const val DEFAULT_BORDER = 3
    const val MIN_SIZE = 104
    const val MAX_SIZE = 420
    const val DEFAULT_X = 0.9f
    const val DEFAULT_Y = 0.15f

    val BORDER_COLORS = intArrayOf(
        0xFF56EDC1.toInt(),
        Color.WHITE,
        Color.BLACK,
        0xFF478BFF.toInt(),
        0xFFFF5252.toInt(),
        0xFFFFCA42.toInt(),
        0xFFBB82FF.toInt(),
    )
    const val BACKGROUND_COLOR = 0xFF073737.toInt()

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
