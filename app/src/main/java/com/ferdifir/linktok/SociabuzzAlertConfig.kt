package com.ferdifir.linktok

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/**
 * Konfigurasi alert Sociabuzz yang dibaca dari dashboard TRIBE.
 *
 * Sumbernya adalah halaman overlay publik yang dipakai browser source OBS:
 *   https://sociabuzz.com/pro/tribe/alert1/v3/<channelId>   (Style 1)
 *   https://sociabuzz.com/pro/tribe/alert2/v3/<channelId>   (Style 2)
 *
 * Halaman itu membawa setelan yang terlihat di dashboard: warna, label
 * "dari", GIF, suara default, batas minimal tampil, dan daftar custom alert
 * per nominal. Semua dibaca lokal lalu dirender native — tanpa WebView dan
 * tanpa login.
 *
 * Link overlay bersifat rahasia (siapa pun yang tahu id-nya bisa melihat
 * nama & pesan pendukung), jadi id tidak pernah ditampilkan di UI.
 */
data class SociabuzzAlertConfig(
    /** 1 = teks langsung dengan outline, 2 = kartu berwarna di belakang teks. */
    val style: Int = 1,

    /** Warna Style 1 (teks langsung di atas layar). */
    val colorAmount: Int = Color.parseColor("#00FF00"),
    val colorNote: Int = Color.parseColor("#FFFF00"),
    val colorFrom: Int = Color.parseColor("#EEEEEE"),

    /** Warna Style 2 (kartu + teks di dalamnya). */
    val colorBg: Int = Color.parseColor("#007600"),
    val colorText: Int = Color.parseColor("#FFFFFF"),

    /** Teks di antara nominal dan nama pendukung, mis. "dari". */
    val fromText: String = "dari",

    /** Status tampil "Rp" + nominal ("show") atau nominal saja. */
    val showCurrency: Boolean = true,

    /** Durasi alert tampil (ms). Overlay Sociabuzz selalu 12000 ms. */
    val durationMs: Long = 12000L,

    /** GIF alert. */
    val gifActive: Boolean = true,
    val gifUrl: String = DEFAULT_GIF,

    /** Batas minimal dukungan yang masih ditampilkan (0 = semua tampil). */
    val minAmountToShow: Long = 0L,

    /** Suara alert default dari dashboard (URL mp3). */
    val soundUrl: String = DEFAULT_SOUND,

    /** Daftar custom alert per nominal (maksimal 5 di dashboard). */
    val customAlerts: List<CustomAlert> = emptyList(),

    /** Apakah konfigurasi ini pernah diambil dari dashboard (bukan default). */
    val fromRemote: Boolean = false,

    /** Waktu (ms) konfigurasi diambil dari dashboard; 0 = belum pernah. */
    val fetchedAt: Long = 0L,
) {
    /**
     * Satu custom alert per jumlah dukungan. `type` 1 = "sama / lebih dari",
     * 2 = "tepat di angka" — sama seperti `get_custom_alert` di halaman web.
     */
    data class CustomAlert(
        val id: String,
        val nominal: Long,
        val type: Int = 1,
        val soundUrl: String = "",
        val gifUrl: String = "",
        val ttsText: String = "",
    ) {
        fun matches(amount: Long): Boolean =
            if (type == 2) amount == nominal else amount >= nominal
    }

    /** Custom alert yang cocok untuk nominal dukungan ini, bila ada. */
    fun customFor(amount: Long): CustomAlert? = customAlerts.firstOrNull { it.matches(amount) }

    /**
     * Apakah dukungan ini ditampilkan. Aturan web: `min_amount_to_show` hanya
     * menyaring `notif`/`replay`, bukan `test` (di dashboard user tetap ingin
     * melihat test alert walau nominalnya di bawah batas minimal).
     */
    fun allows(amount: Long, kind: String): Boolean {
        if (minAmountToShow <= 0L) return true
        if (kind == "test") return true
        return amount >= minAmountToShow
    }

    companion object {
        const val DEFAULT_GIF = "https://storage.sociabuzz.com/storage/img/gif/thanks.gif"
        const val DEFAULT_SOUND = "https://storage.sociabuzz.com/storage/img/alert-sound-default-1.mp3"

        fun default(): SociabuzzAlertConfig = SociabuzzAlertConfig()
    }
}

/**
 * Penyimpanan [SociabuzzAlertConfig].
 *
 * Konfigurasi disimpan sebagai JSON kecil di SharedPreferences supaya
 * binding-nya cukup satu blok dan daftar custom alert bisa ikut tersimpan.
 * Alur pakai:
 *   1. [SociabuzzAlertConfigFetcher.fetch] mengambil halaman overlay alert1 &
 *      alert2 (tanpa login) lalu mengubahnya jadi [SociabuzzAlertConfig].
 *   2. [save] menyimpan hasil terakhir. Kalau fetch gagal, [load] memakai
 *      nilai tersimpan — jadi alert tetap jalan di jaringan buruk.
 */
object SociabuzzAlertConfigStore {
    private const val PREFS = "sociabuzz_alert_config"
    private const val KEY_JSON = "config_json"
    private const val KEY_STYLE_CHOICE = "style_choice"

    /** Style pilihan user (1 atau 2). 0 = belum dipilih → ikut hasil fetch. */
    fun styleChoice(context: Context): Int =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_STYLE_CHOICE, 0)
            .coerceIn(0, 2)

    fun setStyleChoice(context: Context, style: Int) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_STYLE_CHOICE, style.coerceIn(0, 2))
            .apply()
    }

    /**
     * Konfigurasi efektif: konfigurasi tersimpan dengan `style` mengikuti
     * pilihan user (bila sudah memilih).
     */
    fun loadEffective(context: Context): SociabuzzAlertConfig {
        val cfg = load(context)
        val choice = styleChoice(context)
        return if (choice in 1..2) cfg.copy(style = choice) else cfg
    }

    /** Baca konfigurasi tersimpan; [SociabuzzAlertConfig.default] kalau kosong. */
    fun load(context: Context): SociabuzzAlertConfig {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null)
        if (raw.isNullOrBlank()) return SociabuzzAlertConfig.default()
        return runCatching { parse(raw) }.getOrDefault(SociabuzzAlertConfig.default())
    }

    fun save(context: Context, cfg: SociabuzzAlertConfig) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, serialize(cfg))
            .apply()
    }

    fun clear(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_JSON)
            .apply()
    }

    /** Apakah konfigurasi pernah diambil dari dashboard (ada datanya). */
    fun hasRemote(context: Context): Boolean =
        load(context).let { it.fromRemote && it.fetchedAt > 0L }

    // -- JSON kecil, tanpa library tambahan --------------------------------

    private fun serialize(cfg: SociabuzzAlertConfig): String {
        val custom = JSONArray()
        for (c in cfg.customAlerts) {
            custom.put(
                JSONObject()
                    .put("id", c.id)
                    .put("nominal", c.nominal)
                    .put("type", c.type)
                    .put("soundUrl", c.soundUrl)
                    .put("gifUrl", c.gifUrl)
                    .put("ttsText", c.ttsText)
            )
        }
        return JSONObject()
            .put("style", cfg.style)
            .put("colorAmount", cfg.colorAmount)
            .put("colorNote", cfg.colorNote)
            .put("colorFrom", cfg.colorFrom)
            .put("colorBg", cfg.colorBg)
            .put("colorText", cfg.colorText)
            .put("fromText", cfg.fromText)
            .put("showCurrency", cfg.showCurrency)
            .put("durationMs", cfg.durationMs)
            .put("gifActive", cfg.gifActive)
            .put("gifUrl", cfg.gifUrl)
            .put("minAmountToShow", cfg.minAmountToShow)
            .put("soundUrl", cfg.soundUrl)
            .put("fromRemote", cfg.fromRemote)
            .put("fetchedAt", cfg.fetchedAt)
            .put("customAlerts", custom)
            .toString()
    }

    private fun parse(raw: String): SociabuzzAlertConfig {
        val o = JSONObject(raw)
        val custom = ArrayList<SociabuzzAlertConfig.CustomAlert>()
        o.optJSONArray("customAlerts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val c = arr.optJSONObject(i) ?: continue
                custom.add(
                    SociabuzzAlertConfig.CustomAlert(
                        id = c.optString("id"),
                        nominal = c.optLong("nominal"),
                        type = c.optInt("type", 1),
                        soundUrl = c.optString("soundUrl"),
                        gifUrl = c.optString("gifUrl"),
                        ttsText = c.optString("ttsText"),
                    )
                )
            }
        }
        val d = SociabuzzAlertConfig.default()
        return SociabuzzAlertConfig(
            style = o.optInt("style", d.style).coerceIn(1, 2),
            colorAmount = o.optInt("colorAmount", d.colorAmount),
            colorNote = o.optInt("colorNote", d.colorNote),
            colorFrom = o.optInt("colorFrom", d.colorFrom),
            colorBg = o.optInt("colorBg", d.colorBg),
            colorText = o.optInt("colorText", d.colorText),
            fromText = o.optString("fromText", d.fromText),
            showCurrency = o.optBoolean("showCurrency", d.showCurrency),
            durationMs = o.optLong("durationMs", d.durationMs).coerceIn(1000L, 60000L),
            gifActive = o.optBoolean("gifActive", d.gifActive),
            gifUrl = o.optString("gifUrl", d.gifUrl).ifBlank { d.gifUrl },
            minAmountToShow = o.optLong("minAmountToShow", d.minAmountToShow),
            soundUrl = o.optString("soundUrl", d.soundUrl).ifBlank { d.soundUrl },
            customAlerts = custom,
            fromRemote = o.optBoolean("fromRemote", false),
            fetchedAt = o.optLong("fetchedAt", 0L),
        )
    }
}
