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

        private fun JSONObject.date(): String {
            val raw = getString("created_at").take(10)
            return LocalDate.parse(raw).format(format)
        }
        private fun JSONObject.money(key: String): Long {
            val text = get(key).toString()
            val value = text.toLongOrNull() ?: throw IllegalArgumentException("angka tidak valid")
            require(value >= 0) { "saldo negatif" }
            return value
        }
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

        /**
         * Menerima objek JSON dari RPC `linktok_my_profile`. Melempar
         * IllegalArgumentException bila kontrak tidak terpenuhi, sehingga
         * pemanggil dapat memperlakukan respons sebagai data yang belum tersedia.
         */
        fun parse(json: JSONObject, owner: String): LinkGoProfile {
            require(json.getString("user_id") == owner) { "pemilik tidak cocok" }
            val apps = json.rows("apps") {
                App(it.getString("title"), it.optString("description"), it.optString("category"),
                    it.date(), it.getBoolean("hidden"), it.link("url"), it.link("download_url"), it.link("thumbnail_url"))
            }
            val affiliate = json.optJSONObject("affiliate")?.let {
                val code = it.getString("referral_code")
                require(code.isNotBlank() && code != "null") { "kode referral kosong" }
                val total = it.getInt("total_sales")
                require(total >= 0) { "total penjualan negatif" }
                Affiliate(it.money("balance"), total, code, it.entries("sales"), it.entries("payouts"))
            }
            return LinkGoProfile(owner, apps, affiliate)
        }
    }
}
