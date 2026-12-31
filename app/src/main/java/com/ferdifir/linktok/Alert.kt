package com.ferdifir.linktok

/**
 * Satu popup yang muncul di atas game.
 *
 * @param tone 0=tidak ada, 1=follow, 2=gift, 3=like — untuk memilih bunyi.
 * @param speak teks TTS bawaan LinkTok (Android TextToSpeech).
 * @param sociabuzz bila tidak null, popup ini dirender dengan gaya overlay
 *   Sociabuzz (Style 1/2) dan suaranya memakai daftar URL di dalamnya.
 */
data class Alert(
    val icon: String,
    val title: String,
    val subtitle: String = "",
    val durationMs: Long = 3500L,
    val tone: Int = 0,
    val speak: String = "",
    val sociabuzz: SociabuzzAlert? = null,
    val historyCategory: String? = null,
)

/**
 * Isi alert Sociabuzz setelah diterjemahkan dari [LiveEvent] + konfigurasi
 * dashboard. Dipakai [SociabuzzAlertView] untuk menggambar dan
 * [OverlayService] untuk memutar suara.
 *
 * @param sounds urutan URL audio yang diputar berurutan (sound → tts →
 *   voice note), sama seperti `sound_new()` di halaman web.
 * @param hideAfterMs batas waktu alert ditutup (web: 12000 ms, atau setelah
 *   voice note selesai).
 */
data class SociabuzzAlert(
    val content: SociabuzzAlertView.Content,
    val sounds: List<String> = emptyList(),
    val ttsFallback: String = "",
    val hideAfterMs: Long = 12000L,
)
