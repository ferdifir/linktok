package com.ferdifir.linktok

import org.json.JSONObject

/**
 * Satu kejadian dari engine internal. Bentuk JSON-nya:
 * {"type":"follow","username":"@budi","avatar":"https://..."} dan sejenisnya.
 * Field `avatar` berisi URL foto profil pengirim (kalau ada).
 *
 * Untuk donasi Sociabuzz, field tambahan diisi dari payload Ably supaya
 * renderer native bisa meniru alert dashboard (nominal berformat, label
 * "dari", GIF, suara, voice note, kartu lagu):
 *
 *   {"type":"donation","username":"Budi","message":"...","amount":10000,
 *    "currency":"IDR","displayAmount":"IDR 10,000","fromLabel":"dari",
 *    "gifUrl":"https://...","soundUrl":"https://...","ttsUrl":"https://...",
 *    "voiceNote":"https://...","songTitle":"...","songArtist":"...",
 *    "songThumb":"https://...","source":"sociabuzz","kind":"notif"}
 */
data class LiveEvent(
    val type: String,
    val username: String = "",
    val message: String = "",
    val giftName: String = "",
    val count: Int = 0,
    val state: String = "",
    val coins: Int = 0,
    val amount: Long = 0L,
    val currency: String = "",
    val ts: Long = 0L,
    // URL foto profil pengirim event (TikTok). Kosong kalau user tidak punya
    // foto atau event tidak berasal dari user (mis. jumlah penonton). Bisa
    // kedaluwarsa, jadi dipakai sekali pakai + cache gambar.
    val avatar: String = "",
    // -- tambahan donasi Sociabuzz (opsional, kosong untuk TikTok) --
    val displayAmount: String = "",
    val fromLabel: String = "",
    val gifUrl: String = "",
    val soundUrl: String = "",
    val voicyUrl: String = "",
    val ttsUrl: String = "",
    val voiceNote: String = "",
    val songTitle: String = "",
    val songArtist: String = "",
    val songThumb: String = "",
    val source: String = "",
    val kind: String = "",
) {
    companion object {
        const val TYPE_FOLLOW = "follow"
        const val TYPE_GIFT = "gift"
        const val TYPE_LIKE = "like"
        const val TYPE_COMMENT = "comment"
        const val TYPE_JOIN = "join"
        const val TYPE_SHARE = "share"
        const val TYPE_ROOM = "room"
        const val TYPE_STATUS = "status"
        const val TYPE_DONATION = "donation"

        const val SOURCE_SOCIABUZZ = "sociabuzz"

        fun parse(json: String): LiveEvent? = try {
            val o = JSONObject(json)
            LiveEvent(
                type = o.optString("type"),
                username = o.optString("username"),
                message = o.optString("message"),
                giftName = o.optString("giftName"),
                count = o.optInt("count"),
                state = o.optString("state"),
                coins = o.optInt("coins"),
                amount = o.optLong("amount"),
                currency = o.optString("currency"),
                ts = o.optLong("ts"),
                avatar = o.optString("avatar"),
                displayAmount = o.optString("displayAmount"),
                fromLabel = o.optString("fromLabel"),
                gifUrl = o.optString("gifUrl"),
                soundUrl = o.optString("soundUrl"),
                voicyUrl = o.optString("voicyUrl"),
                ttsUrl = o.optString("ttsUrl"),
                voiceNote = o.optString("voiceNote"),
                songTitle = o.optString("songTitle"),
                songArtist = o.optString("songArtist"),
                songThumb = o.optString("songThumb"),
                source = o.optString("source"),
                kind = o.optString("kind"),
            )
        } catch (_: Exception) {
            null
        }
    }
}
