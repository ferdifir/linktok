package com.ferdifir.linktok

import org.json.JSONObject

/**
 * Satu kejadian dari "otak" Go (lihat engine/event.go). Bentuk JSON-nya:
 * {"type":"follow","username":"@budi"} dan sejenisnya.
 */
data class LiveEvent(
    val type: String,
    val username: String = "",
    val message: String = "",
    val giftName: String = "",
    val count: Int = 0,
    val state: String = "",
    val coins: Int = 0,
    val ts: Long = 0L,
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
                ts = o.optLong("ts"),
            )
        } catch (_: Exception) {
            null
        }
    }
}
