package com.ferdifir.linktok

import android.graphics.Color
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Pattern

/**
 * Mengambil konfigurasi alert dari halaman overlay Sociabuzz (tanpa login).
 *
 * Halaman overlay yang dipakai browser source OBS adalah sumber kebenaran:
 * semua setelan dashboard (warna, label "dari", durasi, GIF, suara, batas
 * nominal) ditulis langsung ke HTML-nya sebagai CSS inline / variabel JS.
 *
 *   Style 1 (teks di layar, outline):  .../pro/tribe/alert1/v3/<id>
 *   Style 2 (kartu berwarna):          .../pro/tribe/alert2/v3/<id>
 *
 * Yang dibaca:
 *   - warna `#amount` / `#fullname` (style1) atau `.color1` (style2),
 *     `#from-label`, `#note`, `.color2` (latar kartu)
 *   - `var show_currency = 'show'|'hide'`
 *   - `const min_amount_to_show = parseFloat(...)`
 *   - `const src = '...'` (GIF default), `const def_sound = "..."` (suara default)
 *   - `const customAlert = [...]` (custom alert per nominal, bila ada)
 *   - elemen `#gif_data` yang disembunyikan kalau GIF dimatikan
 */
object SociabuzzAlertConfigFetcher {

    /** Hasil satu kali sinkronisasi. */
    data class Result(
        val config: SociabuzzAlertConfig,
        val style1Found: Boolean,
        val style2Found: Boolean,
        val notes: List<String> = emptyList(),
    )

    private const val URL_STYLE1 = "https://sociabuzz.com/pro/tribe/alert1/v3/%s"
    private const val URL_STYLE2 = "https://sociabuzz.com/pro/tribe/alert2/v3/%s"

    /**
     * Ambil dan gabungkan konfigurasi Style 1 + Style 2 untuk [channelId].
     * Melempar exception kalau Style 1 tidak bisa dibaca (Style 2 hanya
     * pelengkap warna kartu).
     */
    fun fetch(channelId: String): Result {
        val notes = ArrayList<String>()
        var cfg: SociabuzzAlertConfig? = null

        val html1 = runCatching { getHtml(String.format(URL_STYLE1, channelId)) }
            .onFailure { notes.add("Style 1: ${it.message ?: "gagal dimuat"}") }
            .getOrNull()
        if (!html1.isNullOrBlank()) {
            val parsed = parseStyle1(html1)
            if (parsed != null) cfg = parsed
            else notes.add("Style 1: halaman tidak berisi konfigurasi alert")
        }

        val html2 = runCatching { getHtml(String.format(URL_STYLE2, channelId)) }
            .onFailure { notes.add("Style 2: ${it.message ?: "gagal dimuat"}") }
            .getOrNull()
        var found2 = false
        if (!html2.isNullOrBlank() && cfg != null) {
            val s2 = parseStyle2(html2)
            if (s2 != null) {
                // Style 2 hanya menyumbang warna kartu & teks; setelan lain
                // (durasi, from_text, suara, custom alert) ikut Style 1.
                cfg = cfg.copy(colorBg = s2.colorBg, colorText = s2.colorText)
                found2 = true
            } else {
                notes.add("Style 2: halaman tidak berisi konfigurasi alert")
            }
        }

        val base = cfg ?: throw IllegalStateException(
            notes.joinToString("; ").ifBlank { "Konfigurasi Sociabuzz tidak ditemukan" }
        )
        return Result(
            config = base.copy(fromRemote = true, fetchedAt = System.currentTimeMillis()),
            style1Found = true,
            style2Found = found2,
            notes = notes,
        )
    }

    /** Sinkronkan lalu simpan lewat callback pemanggil. */
    fun sync(channelId: String): Result = fetch(channelId)

    // -- fetch --------------------------------------------------------------

    private fun getHtml(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) LinkTok")
            setRequestProperty("Accept", "text/html")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    // -- Style 1 ------------------------------------------------------------

    /**
     * Baca konfigurasi dari halaman alert1.
     *
     * Halaman valid memuat elemen `#animate1` (pembungkus alert) dan
     * `#alert-text-wrap`. Id salah → balasan ~15 byte tanpa keduanya.
     */
    fun parseStyle1(html: String): SociabuzzAlertConfig? {
        if (!html.contains("animate1") || !html.contains("alert-text-wrap")) return null

        val d = SociabuzzAlertConfig.default()

        // Span #amount punya style inline `color:#00ff00 ; opacity:1;` diikuti
        // teks contoh. Ambil warnanya saja — teks contoh tidak dipakai.
        val amountColor = colorAfter(html, "id=\"amount\"") ?: d.colorAmount
        // #fullname memakai warna yang sama dengan nominal (lihat HTML).
        val fullnameColor = colorAfter(html, "id=\"fullname\"") ?: amountColor
        val fromColor = colorAfter(html, "id=\"from-label\"") ?: d.colorFrom
        val noteColor = colorAfter(html, "id=\"note\"") ?: d.colorNote

        val showCurrency = firstGroup(html, """var\s+show_currency\s*=\s*['"](\w+)['"]""")
            ?.equals("show", ignoreCase = true) ?: true

        val minAmount = firstGroup(html, """min_amount_to_show\s*=\s*parseFloat\(\s*([0-9.]+)\s*\)""")
            ?.toDoubleOrNull()?.toLong() ?: 0L

        val gifUrl = firstGroup(html, """const\s+src\s*=\s*['"]([^'"]+)['"]""")
            ?.takeIf { it.startsWith("http") }
            ?: d.gifUrl

        // GIF dimatikan di dashboard: #gif_data diberi style display:none
        // atau elemen gambarnya dihilangkan sama sekali.
        val gifTag = firstGroup(html, """(<img[^>]*id=['"]gif_data['"][^>]*>)""")
        val gifActive = gifTag != null &&
            !Regex("""display\s*:\s*none""", RegexOption.IGNORE_CASE).containsMatchIn(gifTag)

        val soundUrl = firstGroup(html, """const\s+def_sound\s*=\s*["']([^"']+)["']""")
            ?.takeIf { it.startsWith("http") }
            ?: d.soundUrl

        val fromText = firstGroup(html, """id=["']from-label["'][^>]*>([^<]*)<""")
            ?.trim()?.takeIf { it.isNotBlank() } ?: "dari"

        val custom = parseCustomAlerts(html)

        return SociabuzzAlertConfig(
            style = 1,
            colorAmount = amountColor,
            colorNote = noteColor,
            colorFrom = fromColor,
            fromText = fromText,
            showCurrency = showCurrency,
            durationMs = 12000L, // overlay_timeout di JS selalu 12000 ms
            gifActive = gifActive,
            gifUrl = gifUrl,
            minAmountToShow = minAmount,
            soundUrl = soundUrl,
            customAlerts = custom,
            fromRemote = true,
            fetchedAt = 0L,
        )
    }

    // -- Style 2 ------------------------------------------------------------

    /**
     * Baca konfigurasi dari halaman alert2 (kartu berwarna).
     * Warna diambil dari kelas `.color1` (teks) dan `.color2` (latar kartu).
     */
    fun parseStyle2(html: String): SociabuzzAlertConfig? {
        if (!html.contains("style-2 text-container")) return null

        val d = SociabuzzAlertConfig.default()
        val colorText = colorInRule(html, ".color1") ?: d.colorText
        val colorBg = colorInRule(html, ".color2") ?: d.colorBg
        return SociabuzzAlertConfig(
            style = 2,
            colorBg = colorBg,
            colorText = colorText,
            fromRemote = true,
            fetchedAt = 0L,
        )
    }

    // -- custom alert per nominal -------------------------------------------

    /**
     * `const customAlert = []` (kosong) atau array objek berisi
     * `custom_alert_id`, `nominal`, `custom_type` (1 = >=, 2 = tepat),
     * `sound_active`/`sound_file`, `gif_active`/`gif_file`,
     * `tts_active`/`tts_text`.
     */
    private fun parseCustomAlerts(html: String): List<SociabuzzAlertConfig.CustomAlert> {
        val raw = firstGroup(html, """const\s+customAlert\s*=\s*(\[[\s\S]*?\])\s*;""") ?: return emptyList()
        val out = ArrayList<SociabuzzAlertConfig.CustomAlert>()
        val re = Regex("""\{[^{}]*custom_alert_id[^{}]*\}""")
        for (m in re.findAll(raw)) {
            val obj = m.value
            fun s(key: String): String = firstGroup(obj, """"$key"\s*:\s*"([^"]*)"""")
                ?: firstGroup(obj, """'$key'\s*:\s*'([^']*)'""")
                ?: firstGroup(obj, """$key\s*:\s*([0-9]+)""")
                ?: ""
            val id = s("custom_alert_id")
            val nominal = s("nominal").toLongOrNull() ?: 0L
            val type = s("custom_type").toIntOrNull()?.coerceIn(1, 2) ?: 1
            val soundActive = s("sound_active") == "1"
            val gifActive = s("gif_active") == "1"
            val ttsActive = s("tts_active") == "1"
            out.add(
                SociabuzzAlertConfig.CustomAlert(
                    id = id,
                    nominal = nominal,
                    type = type,
                    soundUrl = if (soundActive) s("sound_file") else "",
                    gifUrl = if (gifActive) s("gif_file") else "",
                    ttsText = if (ttsActive) s("tts_text") else "",
                )
            )
        }
        return out
    }

    // -- util ---------------------------------------------------------------

    /**
     * Cari `color:#xxxxxx` milik elemen yang ditandai [marker], mis.
     * `id="amount"`. Di HTML Sociabuzz atribut `style` ditulis SEBELUM `id`
     * (`<span style="color:#eeeeee; ..." id="from-label">`), jadi jendela
     * pencarian mengambil ~300 karakter sebelum marker — tapi tidak melewati
     * tag `<` sebelumnya (supaya tidak mengambil warna elemen lain).
     */
    private fun colorAfter(html: String, marker: String): Int? {
        val idx = html.indexOf(marker, ignoreCase = true)
        if (idx < 0) return null
        val start = maxOf(0, idx - 300)
        var window = html.substring(start, idx)
        // Potong di awal elemen (tag pembuka `<span ...`) terakhir.
        val tagStart = window.lastIndexOf('<')
        if (tagStart >= 0) window = window.substring(tagStart)
        val hex = firstGroup(window, """color\s*:\s*(#[0-9a-fA-F]{3,8})""")
            ?: firstGroup(html.substring(idx, minOf(html.length, idx + 300)), """color\s*:\s*(#[0-9a-fA-F]{3,8})""")
            ?: return null
        return parseColor(hex)
    }

    /** Warna di dalam blok CSS rule `.color1 { color: #fff; }`. */
    private fun colorInRule(html: String, selector: String): Int? {
        val block = firstGroup(html, """${Regex.escape(selector)}\s*\{([^}]*)\}""") ?: return null
        // Hanya ambil deklarasi `color:` / `background-color:` (bukan
        // `border-color:` dsb).
        val hex = firstGroup(block, """(?:^|[\s;{])(?:color|background-color)\s*:\s*(#[0-9a-fA-F]{3,8})""")
            ?: firstGroup(block, """(?:color|background-color)\s*:\s*(#[0-9a-fA-F]{3,8})""")
            ?: return null
        return parseColor(hex)
    }

    private fun parseColor(hex: String): Int? = runCatching {
        var v = hex.trim()
        if (v.length == 4) {
            // #rgb -> #rrggbb
            v = "#" + v.drop(1).map { "$it$it" }.joinToString("")
        }
        if (v.length == 9) v = v.substring(0, 7) // abaikan alpha
        Color.parseColor(v)
    }.getOrNull()

    private fun firstGroup(html: String, regex: String): String? {
        val m = Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(html)
        return if (m.find()) m.group(1) else null
    }
}
