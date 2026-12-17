package com.ferdifir.linktok

/**
 * Satu popup yang muncul di atas game.
 *
 * @param tone 0=tidak ada, 1=follow, 2=gift, 3=like — untuk memilih bunyi.
 */
data class Alert(
    val icon: String,
    val title: String,
    val subtitle: String = "",
    val durationMs: Long = 3500L,
    val tone: Int = 0,
    val speak: String = "",
)
