package com.ferdifir.linktok

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Pemutar urutan suara alert Sociabuzz (URL mp3 dari server Sociabuzz).
 *
 * Meniru `sound_new()` di halaman overlay: audio diputar satu per satu
 * sampai habis (`setOnCompletionListener`), lalu lanjut ke URL berikutnya.
 * Kalau URL tidak bisa diputar (404 / offline), lanjut ke berikutnya —
 * alert tetap tampil.
 *
 * Kalau tidak ada URL sama sekali tapi ada teks TTS (custom alert dengan
 * `tts_text` dan tanpa URL), panggil [onFallbackTts] supaya [TextToSpeech]
 * Android yang membacakan.
 */
class AlertAudioPlayer(private val context: Context) {

    private val main = Handler(Looper.getMainLooper())
    private var current: MediaPlayer? = null
    private var session = 0

    /**
     * Putar [urls] berurutan. Menghentikan suara sebelumnya (sama seperti
     * `resetOverlay()` di web yang memanggil `stopAllSounds()`).
     *
     * @param fallbackTts teks TTS bila daftar URL kosong.
     */
    fun play(urls: List<String>, fallbackTts: String = "", onFallbackTts: (String) -> Unit = {}) {
        stop()
        val mySession = ++session
        if (urls.isEmpty()) {
            if (fallbackTts.isNotBlank()) onFallbackTts(fallbackTts)
            return
        }
        playAt(urls, 0, mySession)
    }

    private fun playAt(urls: List<String>, index: Int, mySession: Int) {
        if (mySession != session) return
        if (index >= urls.size) {
            current = null
            return
        }
        val url = urls[index]
        val mp = MediaPlayer()
        current = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(url)
            mp.setOnPreparedListener { player ->
                if (mySession != session) {
                    runCatching { player.release() }
                    return@setOnPreparedListener
                }
                player.start()
            }
            mp.setOnCompletionListener { player ->
                if (current === player) current = null
                runCatching { player.release() }
                main.post { playAt(urls, index + 1, mySession) }
            }
            mp.setOnErrorListener { player, what, extra ->
                Log.w(TAG, "Gagal memutar $url (what=$what extra=$extra) — lanjut")
                if (current === player) current = null
                runCatching { player.release() }
                main.post { playAt(urls, index + 1, mySession) }
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyiapkan $url: ${e.message}")
            runCatching { mp.release() }
            if (current === mp) current = null
            main.post { playAt(urls, index + 1, mySession) }
        }
    }

    /** Hentikan suara yang sedang diputar (alert baru / overlay ditutup). */
    fun stop() {
        session++
        val mp = current
        current = null
        if (mp != null) {
            runCatching {
                mp.setOnCompletionListener(null)
                mp.setOnErrorListener(null)
                mp.setOnPreparedListener(null)
                mp.stop()
            }
            runCatching { mp.release() }
        }
    }

    private companion object {
        const val TAG = "LinkTokAudio"
    }
}
