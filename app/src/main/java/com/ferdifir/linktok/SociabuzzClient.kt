package com.ferdifir.linktok

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Pembaca alert Sociabuzz TRIBE tanpa backend.
 *
 * Alur (hasil riset overlay browser source Sociabuzz):
 *   1. Ambil channel id dari URL overlay `.../alert1/v3/<id>` (atau id saja).
 *   2. GET sociabuzz.com/pro/ably/auth?clientId=<id>_overlay -> TokenRequest.
 *   3. POST TokenRequest ke rest.ably.io/keys/<keyName>/requestToken -> token.
 *   4. Buka SSE realtime.ably.io/sse?channels=<id> dengan token itu.
 *   5. Event `message` berisi JSON dukungan -> diteruskan sebagai event `donation`.
 *      Event `alert.hide` (tombol sembunyikan dari dashboard) -> [onHide].
 *
 * Endpoint ini internal (tidak didokumentasikan Sociabuzz) dan bisa berubah.
 * Link overlay bersifat rahasia: siapa pun yang tahu id-nya bisa berlangganan
 * nama dan pesan pendukung, jadi jangan tampilkan link lengkap di layar.
 */
class SociabuzzClient(
    overlayUrl: String,
    private val onEvent: (String) -> Unit,
    private val onStatus: (state: String, message: String) -> Unit,
    private val onHide: () -> Unit = {},
) {
    private val channelId: String = parseChannelId(overlayUrl)
        ?: throw IllegalArgumentException("Link overlay Sociabuzz tidak valid")

    @Volatile private var stopped = false
    @Volatile private var activeConn: HttpURLConnection? = null
    private var thread: Thread? = null

    fun start() {
        if (thread != null) return
        stopped = false
        thread = Thread({ runLoop() }, "linktok-sociabuzz").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        stopped = true
        runCatching { activeConn?.disconnect() }
        activeConn = null
        thread = null
    }

    private fun runLoop() {
        var first = true
        while (!stopped) {
            try {
                if (first) {
                    onStatus("connecting", "Menghubungkan Sociabuzz…")
                    first = false
                }
                val token = fetchToken(channelId)
                if (stopped) break
                readSse(channelId, token.first, token.second)
                if (stopped) break
                // Koneksi SSE ditutup server / token mau habis: sambung ulang.
                onStatus("waiting", "Menyambung ulang Sociabuzz…")
            } catch (e: Exception) {
                if (stopped) break
                onStatus("error", "Sociabuzz: ${e.message ?: "gagal tersambung"}")
                sleepQuietly(3000L)
            }
        }
    }

    private fun readSse(id: String, accessToken: String, expiresAt: Long) {
        val url = URL(
            "https://realtime.ably.io/sse?channels=" + URLEncoder.encode(id, "UTF-8") +
                "&v=1.2&accessToken=" + URLEncoder.encode(accessToken, "UTF-8")
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 60000
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("User-Agent", "LinkTok")
        }
        activeConn = conn
        try {
            val code = conn.responseCode
            if (code != 200) throw IllegalStateException("HTTP $code")
            onStatus("connected", "Sociabuzz tersambung")
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                var eventName = ""
                val dataLines = ArrayList<String>()
                while (!stopped) {
                    val line = reader.readLine() ?: break
                    when {
                        line.isEmpty() -> {
                            if (eventName == "message" && dataLines.isNotEmpty()) {
                                handleSseData(dataLines.joinToString("\n"), id)
                            }
                            eventName = ""
                            dataLines.clear()
                        }
                        line.startsWith("event:") -> eventName = line.substringAfter(':').trim()
                        line.startsWith("data:") -> dataLines.add(line.substringAfter(':').trimStart())
                    }
                    // Token Ably berlaku ~1 jam; sambung ulang lebih awal.
                    if (System.currentTimeMillis() >= expiresAt - 5 * 60_000L) break
                }
            }
        } finally {
            if (activeConn === conn) activeConn = null
            runCatching { conn.disconnect() }
        }
    }

    private fun handleSseData(raw: String, id: String) {
        val outer = runCatching { JSONObject(raw) }.getOrNull() ?: return
        if (outer.optString("name") == "alert.hide") {
            onHide()
            return
        }
        val innerRaw = outer.optString("data")
        val inner = runCatching { JSONObject(innerRaw) }.getOrNull() ?: return
        val kind = inner.str("message")
        if (kind !in ACCEPTED_KINDS) return
        val recipient = inner.str("recipient_id")
        if (recipient.isNotBlank() && recipient != id) return
        val amount = inner.str("amount").toLongOrNull() ?: inner.optLong("amount", 0L)
        val currency = inner.str("real_currency").ifBlank { inner.str("currency") }
        val realAmount = inner.str("real_amount")
        val displayAmount = when {
            inner.str("traktir_item").isNotBlank() ->
                "${inner.str("qty")} ${inner.str("traktir_item")}".trim()
            realAmount.isNotBlank() -> "$currency$realAmount".trim()
            amount > 0L -> "$currency ${formatAmount(amount)}".trim()
            else -> ""
        }
        val out = JSONObject()
            .put("type", LiveEvent.TYPE_DONATION)
            .put("username", inner.str("fullname"))
            .put("message", inner.str("note"))
            .put("amount", amount)
            .put("currency", currency)
            .put("giftName", "Sociabuzz")
            .put("ts", System.currentTimeMillis())
            .put("displayAmount", displayAmount)
            .put("fromLabel", inner.str("from_label"))
            .put("gifUrl", inner.str("gif_link"))
            .put("soundUrl", inner.str("soundboard"))
            .put("voicyUrl", inner.str("voicy_link"))
            .put("ttsUrl", inner.str("tts"))
            // voice_note bisa terkirim sebagai string kosong; web membedakan
            // "ada" (null-check) — string kosong berarti tidak ada.
            .put("voiceNote", inner.str("voice_note"))
            .put("source", LiveEvent.SOURCE_SOCIABUZZ)
            .put("kind", kind)
        val song = inner.optJSONObject("songshare")
        if (song != null) {
            val title = song.str("title")
            val artist = song.str("artist")
            var thumb = song.str("cover_url")
            if (thumb.isBlank() && song.str("media_id").isNotBlank()) {
                thumb = "https://i.ytimg.com/vi/${song.str("media_id")}/default.jpg"
            }
            out.put("songTitle", title)
                .put("songArtist", artist)
                .put("songThumb", thumb)
        } else {
            val songShare = inner.str("song_share")
            if (songShare.isNotBlank()) {
                val parts = songShare.split(" - ")
                out.put("songTitle", parts.firstOrNull().orEmpty().trim())
                out.put("songArtist", parts.drop(1).joinToString(" - ").trim())
            }
        }
        onEvent(out.toString())
    }

    /**
     * Seperti [JSONObject.optString] tapi memperlakukan JSON `null` sebagai
     * string kosong. Implementasi `org.json` bawaan Android mengembalikan
     * teks "null" untuk nilai null — itu yang muncul sebagai "null" di layar.
     */
    private fun JSONObject.str(key: String): String {
        if (isNull(key)) return ""
        return optString(key).trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
    }

    /** Nominal gaya Indonesia, dipakai bila payload tidak membawa real_amount. */
    private fun formatAmount(amount: Long): String {
        if (amount <= 0L) return ""
        return java.text.NumberFormat
            .getIntegerInstance(java.util.Locale("id", "ID"))
            .format(amount)
    }

    private fun sleepQuietly(ms: Long) {
        try {
            Thread.sleep(ms)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    companion object {
        private val ACCEPTED_KINDS = setOf("notif", "test", "replay")
        private const val AUTH_URL = "https://sociabuzz.com/pro/ably/auth"
        private const val TOKEN_URL = "https://rest.ably.io/keys/%s/requestToken"

        /**
         * Ambil channel id dari link overlay Sociabuzz atau angka id saja.
         * Contoh link: https://sociabuzz.com/pro/tribe/alert1/v3/5505568452?...
         */
        fun parseChannelId(input: String): String? {
            val s = input.trim()
            if (s.isEmpty()) return null
            if (Regex("^\\d{5,20}$").matches(s)) return s
            if (!s.contains("sociabuzz.com", ignoreCase = true)) return null
            val matches = Regex("""/(\d{5,20})(?:[/?#]|$)""").findAll(s).toList()
            return matches.lastOrNull()?.groupValues?.get(1)
        }

        /** Uji cepat: auth Ably + token + buka SSE sebentar. Dipanggil dari thread lain. */
        fun probe(overlayUrl: String): String {
            val id = parseChannelId(overlayUrl)
                ?: throw IllegalArgumentException("Link overlay Sociabuzz tidak valid")
            val (token, _) = fetchToken(id)
            val url = URL(
                "https://realtime.ably.io/sse?channels=" + URLEncoder.encode(id, "UTF-8") +
                    "&v=1.2&accessToken=" + URLEncoder.encode(token, "UTF-8")
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("Accept", "text/event-stream")
                setRequestProperty("User-Agent", "LinkTok")
            }
            try {
                val code = conn.responseCode
                if (code != 200) throw IllegalStateException("HTTP $code")
                return "Terhubung ke kanal $id"
            } finally {
                runCatching { conn.disconnect() }
            }
        }

        private fun fetchToken(channelId: String): Pair<String, Long> {
            val auth = URL(
                AUTH_URL + "?clientId=" + URLEncoder.encode(channelId + "_overlay", "UTF-8")
            )
            val authConn = (auth.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "LinkTok")
            }
            val tokenRequest = try {
                val code = authConn.responseCode
                if (code != 200) throw IllegalStateException("Auth HTTP $code")
                authConn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                runCatching { authConn.disconnect() }
            }
            val keyName = JSONObject(tokenRequest).optString("keyName")
            if (keyName.isBlank()) throw IllegalStateException("Auth tidak berisi keyName")

            val tokenConn = (URL(String.format(TOKEN_URL, keyName)).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", "LinkTok")
            }
            return try {
                tokenConn.outputStream.use { it.write(tokenRequest.toByteArray(Charsets.UTF_8)) }
                val code = tokenConn.responseCode
                if (code !in 200..299) throw IllegalStateException("Token HTTP $code")
                val body = tokenConn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val token = json.optString("token")
                if (token.isBlank()) throw IllegalStateException("Token kosong")
                val expires = json.optLong("expires", System.currentTimeMillis() + 3_600_000L)
                token to expires
            } finally {
                runCatching { tokenConn.disconnect() }
            }
        }
    }
}
