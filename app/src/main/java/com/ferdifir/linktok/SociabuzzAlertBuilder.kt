package com.ferdifir.linktok

/**
 * Menerjemahkan satu event donasi Sociabuzz menjadi [Alert] bergaya overlay
 * TRIBE — pelengkap [AlertPack] yang memakai template popup LinkTok biasa.
 *
 * Aturan urutan suara diambil persis dari `sound_new()` di halaman overlay:
 *
 *   sound_yes  = soundboard (bila ada) → custom_alert.sound_file (bila aktif)
 *                → def_sound (suara default dashboard)
 *   voicy_link meng-override sound_yes (suara pilihan pendukung)
 *   urutan     = [sound_yes] → [tts] → [voice_note]
 *   custom alert + soundboard → soundboard diputar paling depan
 *
 * Alert ditutup setelah 12000 ms (`overlay_timeout` di web); voice note yang
 * masih jalan tetap ditutup saat itu juga — sama seperti web.
 */
object SociabuzzAlertBuilder {

    /** 12000 ms — nilai tetap `overlay_timeout` di halaman overlay. */
    const val DEFAULT_HIDE_MS = 12000L

    /**
     * Bangun alert untuk [event]. Mengembalikan null kalau dukungan ini
     * tersaring oleh `min_amount_to_show` (aturan web: hanya `notif`/`replay`).
     */
    fun build(event: LiveEvent, cfg: SociabuzzAlertConfig): Alert? {
        val kind = event.kind.ifBlank { "notif" }
        if (!cfg.allows(event.amount, kind)) return null

        val custom = cfg.customFor(event.amount)
        val content = SociabuzzAlertView.contentOf(event, cfg)
            .let { c ->
                // Custom alert boleh mengganti GIF (gif_file) untuk nominal ini.
                if (custom != null && custom.gifUrl.isNotBlank()) c.copy(gifUrl = custom.gifUrl) else c
            }

        val sounds = soundSequence(event, cfg, custom)

        return Alert(
            icon = "💝",
            title = content.amount.ifBlank { "Donasi" },
            subtitle = content.supporter,
            durationMs = cfg.durationMs.coerceAtLeast(1000L),
            tone = 0,
            speak = "",
            sociabuzz = SociabuzzAlert(
                content = content,
                sounds = sounds,
                ttsFallback = custom?.ttsText.orEmpty(),
                hideAfterMs = DEFAULT_HIDE_MS,
            ),
        )
    }

    /** Susun urutan URL audio seperti `sound_new()` di web. */
    private fun soundSequence(
        event: LiveEvent,
        cfg: SociabuzzAlertConfig,
        custom: SociabuzzAlertConfig.CustomAlert?,
    ): List<String> {
        val out = ArrayList<String>(4)

        // sound_yes: soundboard → custom sound → suara default.
        var soundYes = if (event.soundUrl.isNotBlank()) event.soundUrl else cfg.soundUrl
        if (custom != null) {
            soundYes = if (custom.soundUrl.isNotBlank()) custom.soundUrl else ""
        }
        // voicy_link menimpa sound_yes.
        if (event.voicyUrl.isNotBlank()) soundYes = event.voicyUrl

        // soundboard milik custom alert diputar paling depan (unshift).
        if (custom != null && event.soundUrl.isNotBlank()) out.add(event.soundUrl)

        if (soundYes.isNotBlank()) out.add(soundYes)
        if (event.ttsUrl.isNotBlank()) out.add(event.ttsUrl)
        if (event.voiceNote.isNotBlank()) out.add(event.voiceNote)

        return out.distinct()
    }
}
