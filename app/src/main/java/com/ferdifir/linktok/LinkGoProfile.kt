package com.ferdifir.linktok

import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Read-only contract. Missing financial fields must never be presented as a zero balance. */
data class LinkGoProfile(
    val owner: String,
    val apps: List<App>,
    val affiliate: Affiliate?
) {
    data class App(val title: String, val description: String, val category: String,
                   val date: String, val hidden: Boolean, val url: String?, val download: String?,
                   val thumbnail: String? = null)
    data class Entry(val date: String, val status: String, val amount: Long)
    data class Affiliate(val balance: Long, val total: Int, val code: String,
                         val sales: List<Entry>, val payouts: List<Entry>)

    companion object {
        private val format = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID"))

        private fun JSONObject.date() = LocalDate.parse(getString("created_at").take(10)).format(format)
        private fun JSONObject.money(key: String) = get(key).toString().toLong().also { require(it >= 0) }
        private fun <T> JSONObject.rows(key: String, parse: (JSONObject) -> T): List<T> {
            val array = getJSONArray(key)
            return List(array.length()) { parse(array.getJSONObject(it)) }
        }
        private fun JSONObject.entries(key: String) = rows(key) {
            Entry(it.date(), it.getString("status"), it.money("amount"))
        }
        private fun JSONObject.link(key: String) = optString(key).takeIf {
            it.startsWith("https://linkgo.my.id/") && it.none(Char::isWhitespace)
        }

        fun parse(json: JSONObject, owner: String): LinkGoProfile {
            require(json.getString("user_id") == owner)
            val apps = json.rows("apps") {
                App(it.getString("title"), it.optString("description"), it.optString("category"),
                    it.date(), it.getBoolean("hidden"), it.link("url"), it.link("download_url"), it.link("thumbnail_url"))
            }
            val affiliate = json.optJSONObject("affiliate")?.let {
                val code = it.getString("referral_code")
                require(code.isNotBlank() && code != "null")
                Affiliate(it.money("balance"), code = code, total = it.getInt("total_sales").also { n -> require(n >= 0) },
                    sales = it.entries("sales"), payouts = it.entries("payouts"))
            }
            return LinkGoProfile(owner, apps, affiliate)
        }
    }
}
