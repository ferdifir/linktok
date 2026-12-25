package com.ferdifir.linktok

import android.content.Context

/**
 * "Alert pack": kumpulan template untuk tiap jenis event (follow, gift, like,
 * komentar, share, join, room).
 *
 * Kata "pack" di sini berarti setelan template — bukan paket/store yang diunduh
 * dari internet. Jenis event, ikon default, dan bunyinya ada di [OverlayConfig].
 *
 * Komentar hanya menjadi popup kalau lolos [CommentMatcher]; semua event
 * `comment` tetap dikirim ke WebSocket.
 */
class AlertPack(val cfg: OverlayConfig) {

    // Akumulasi like. TikTok mengirim like per gelombang kecil (1-5 like),
    // jadi tanpa ambang popup like bisa muncul tiap detik. Nilai ini berjalan
    // satu instance (dipakai service di main thread).
    private var likeAcc = 0

    /**
     * Mengubah event mentah dari Go menjadi [Alert] sesuai setelan.
     * Mengembalikan null kalau jenis event itu dimatikan di pengaturan atau
     * belum mencapai ambang.
     */
    fun alertFor(event: LiveEvent): Alert? {
        val kind = kindOf(event) ?: return null
        if (cfg.enabled[kind] == false) return null

        val icon = cfg.icons[kind]?.takeIf { it.isNotBlank() } ?: OverlayConfig.defaultIcons()[kind].orEmpty()
        val titleBase = cfg.titles[kind].orEmpty()
        val dur = cfg.durationMs

        return when (kind) {
            "follow" -> Alert(
                icon = icon,
                title = titleBase.ifBlank { "Follow baru!" },
                subtitle = event.username,
                durationMs = dur,
                tone = cfg.tone,
                speak = if (cfg.speak) "Terima kasih ${event.username} sudah follow" else "",
            )

            "gift" -> Alert(
                icon = icon,
                title = if (event.giftName.isBlank()) {
                    titleBase.ifBlank { "Gift" }
                } else {
                    // Judul gift = nama gift, jumlah di subtitle. Nama gift dari
                    // TikTok kadang sudah berisi emoji (mis. "🐋 Paus Terbang");
                    // emoji di depan nama dibuang supaya tidak dobel dengan ikon
                    // pack di kiri popup.
                    stripLeadingEmoji(event.giftName)
                },
                subtitle = buildString {
                    append(event.username)
                    append(" mengirim gift")
                    if (event.count > 1) append(" ×${event.count}")
                },
                durationMs = dur,
                tone = maxOf(cfg.tone, 2),
                speak = if (cfg.speak) "Terima kasih ${event.username}" else "",
            )

            "donation" -> {
                val who = event.username.ifBlank { "Pendukung" }
                val amount = formatAmount(event.amount, event.currency)
                val note = event.message.trim()
                Alert(
                    icon = icon,
                    title = titleBase.ifBlank { "Donasi" },
                    subtitle = buildString {
                        append(who)
                        if (amount.isNotBlank()) append(" · ").append(amount)
                        if (note.isNotBlank()) append(": ").append(note)
                    },
                    durationMs = maxOf(dur, 4500L),
                    tone = maxOf(cfg.tone, 2),
                    speak = if (cfg.speak) buildString {
                        append("Terima kasih $who sudah donasi")
                        if (amount.isNotBlank()) append(" $amount")
                    } else "",
                )
            }

            "like" -> {
                // Ambang like: popup baru setelah terkumpul `likeThreshold`                // like. 1 = tiap gelombang. Kalau belum capai, null.
                val threshold = cfg.likeThreshold.coerceAtLeast(1)
                likeAcc += if (event.count > 0) event.count else 1
                if (likeAcc < threshold) return null
                val shown = likeAcc
                likeAcc = 0
                // Judul = "<jumlah> like" — angka & kata harus dipisah spasi
                // ("3 like", bukan "3like"). Template user boleh berisi " like"
                // atau "like"; spasi dirapikan di sini.
                val word = titleBase.trim().ifBlank { "like" }
                Alert(
                    icon = icon,
                    title = "$shown $word",
                    subtitle = event.username,
                    durationMs = minOf(dur, 2500L),
                    tone = cfg.tone,
                )
            }

            "comment" -> {
                if (!CommentMatcher.matches(cfg.commentMode, cfg.commentPatterns, event.message)) {
                    return null
                }
                Alert(
                    icon = icon,
                    title = titleBase.ifBlank { "Komentar" },
                    subtitle = if (event.username.isBlank()) {
                        event.message
                    } else {
                        "${event.username}: ${event.message}"
                    },
                    durationMs = minOf(dur, 3000L),
                    tone = cfg.tone,
                )
            }

            "share" -> Alert(
                icon = icon,
                title = titleBase.ifBlank { "Dibagikan" },
                subtitle = "${event.username} membagikan live ini",
                durationMs = minOf(dur, 2500L),
                tone = cfg.tone,
            )

            "join" -> Alert(
                icon = icon,
                title = titleBase.ifBlank { "Join" },
                subtitle = event.username,
                durationMs = minOf(dur, 2000L),
                tone = 0,
            )

            "room" -> Alert(
                icon = icon,
                title = "${event.count}${titleBase.ifBlank { " penonton" }}",
                subtitle = "sedang menonton",
                durationMs = minOf(dur, 2500L),
                tone = 0,
            )

            else -> null
        }
    }

    /** Event "room" tidak punya username; kalau room dimatikan, jangan popup. */
    fun allows(event: LiveEvent): Boolean {
        val kind = kindOf(event) ?: return false
        return cfg.enabled[kind] == true
    }

    private fun kindOf(event: LiveEvent): String? = when (event.type) {
        LiveEvent.TYPE_FOLLOW -> "follow"
        LiveEvent.TYPE_GIFT -> "gift"
        LiveEvent.TYPE_DONATION -> "donation"
        LiveEvent.TYPE_LIKE -> "like"
        LiveEvent.TYPE_COMMENT -> "comment"
        LiveEvent.TYPE_SHARE -> "share"
        LiveEvent.TYPE_JOIN -> "join"
        LiveEvent.TYPE_ROOM -> "room"
        else -> null
    }

    private fun formatAmount(amount: Long, currency: String): String {
        if (amount <= 0L) return ""
        val grouped = java.text.NumberFormat.getIntegerInstance(java.util.Locale("id", "ID")).format(amount)
        val cur = currency.ifBlank { "IDR" }
        return if (cur.equals("IDR", ignoreCase = true)) "Rp$grouped" else "$cur $grouped"
    }

    companion object {
        fun from(context: Context): AlertPack = AlertPack(OverlayConfig.load(context))

        /**
         * Buang emoji di awal teks ("🐋 Paus Terbang" -> "Paus Terbang").
         * Dipakai untuk nama gift TikTok yang kadang sudah membawa emoji.
         */
        fun stripLeadingEmoji(s: String): String {
            var i = 0
            val cps = s.codePoints().toArray()
            while (i < cps.size) {
                val cp = cps[i]
                if (cp.toChar().isWhitespace()) { i++; continue }
                // Emoji ada di luar BMP (surrogate pair) atau di rentang simbol.
                val isEmoji = cp > 0xFFFF || cp in 0x2190..0x2BFF || cp in 0x2600..0x27BF
                if (isEmoji) {
                    i++
                    // Variasi selector & ZWJ (emoji gabungan, mis. 👨‍👩‍👧).
                    while (i < cps.size && (cps[i] == 0xFE0F || cps[i] == 0x200D)) i++
                    while (i < cps.size && (cps[i] in 0x1F000..0x1FFFF || cps[i] in 0x2600..0x27BF)) i++
                    continue
                }
                break
            }
            return String(cps, i, cps.size - i).trim()
        }
    }
}
