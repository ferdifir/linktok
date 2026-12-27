package com.ferdifir.linktok

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Alert Sociabuzz native (port Style 1 & Style 2 dari overlay TRIBE).
 *
 * Susunan mengikuti HTML halaman overlay Sociabuzz:
 *
 *  - **Style 1** (`alert1`): transparan. GIF/gambar di atas → baris judul
 *    `<amount> <from-label> <fullname>` → kalimat `#note`. Nominal & nama
 *    memakai warna `colorAmount`; `from-label` memakai `colorFrom`; pesan
 *    memakai `colorNote`. Semua teks memakai bayangan hitam (text-shadow
 *    di web, 5 lapis 0.034em–0.172em) supaya terbaca di atas game terang.
 *  - **Style 2** (`alert2`): kartu berwarna [SociabuzzAlertConfig.colorBg]
 *    dengan sudut 10dp, semua teks [SociabuzzAlertConfig.colorText]
 *    (`.color1` di CSS), GIF di atas.
 *
 * Judul adalah SATU TextView ber-span warna (bukan 3 TextView dalam baris)
 * supaya bisa wrap alami seperti span inline di `<p class="title">`; wiggle
 * (`@keyframes wiggle`, rotasi 0/0/+5/−5/0° tiap 0.5 dtk) berlaku untuk seluruh
 * judul. Ukuran teks mengikuti rasio CSS web (judul 2em, pesan 1.6em untuk
 * Style 1; judul 2.5em, pesan 1.875em untuk Style 2) — nilai sp-nya disetel
 * agar pas di layar ponsel lalu dikali `scale` dari setelan LinkTok.
 */
class SociabuzzAlertView @JvmOverloads constructor(
    context: Context,
    private val cfg: SociabuzzAlertConfig,
    private val content: Content,
    private val scale: Float = 1.0f,
    /** Preview di layar pengaturan: tanpa animasi & tanpa unduh GIF. */
    private val preview: Boolean = false,
) : LinearLayout(context) {

    data class Content(
        val amount: String,
        val fromText: String,
        val supporter: String,
        val message: String,
        val gifUrl: String = "",
        val songTitle: String = "",
        val songArtist: String = "",
        val songThumb: String = "",
    )

    private var wiggleTargets: List<View> = emptyList()
    private var wiggleAnim: ValueAnimator? = null

    /** Batas lebar popup (px), dari setelan LinkTok. */
    var maxWidthPx: Int = Int.MAX_VALUE
        set(value) {
            field = value
            if (value > 0) {
                applyMaxWidth()
                requestLayout()
            }
        }

    /**
     * TextView di LinearLayout VERTICAL dengan WRAP_CONTENT: batasi lewat
     * `TextView.maxWidth` (bukan hanya spec AT_MOST di onMeasure) supaya
     * TextView sendiri yang menghitung wrap & tingginya — tanpa ini tinggi
     * baris kedua bisa terpotong (hanya baris pertama yang tampak).
     */
    private fun applyMaxWidth() {
        if (maxWidthPx == Int.MAX_VALUE) return
        val content = (maxWidthPx - paddingLeft - paddingRight).coerceAtLeast(0)
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c is TextView) {
                val inner = (content - c.paddingLeft - c.paddingRight).coerceAtLeast(0)
                c.maxWidth = inner
            }
        }
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        clipChildren = false
        clipToPadding = false
        val pad = dp(10f * scale)
        setPadding(pad, pad, pad, pad)
        if (cfg.style == 2) buildStyle2() else buildStyle1()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val mode = MeasureSpec.getMode(widthMeasureSpec)
        val size = MeasureSpec.getSize(widthMeasureSpec)
        val cap = if (mode == MeasureSpec.UNSPECIFIED) maxWidthPx else minOf(maxWidthPx, size)
        val spec = if (cap == Int.MAX_VALUE) widthMeasureSpec
        else MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST)
        super.onMeasure(spec, heightMeasureSpec)
    }

    // -- Style 1: teks langsung di layar dengan outline --------------------

    private fun buildStyle1() {
        addGifIfAny()

        val titleTv = makeText(cfg.colorAmount, isTitle = true, style2 = false).apply {
            text = titleSpan()
            setOutline()
        }
        addView(titleTv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        val msgTv = makeText(cfg.colorNote, isTitle = false, style2 = false).apply {
            text = content.message
            setOutline()
            if (content.message.isBlank()) visibility = GONE
        }
        addView(msgTv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        wiggleTargets = listOf(titleTv)
        applyMaxWidth()
    }

    // -- Style 2: kartu berwarna dengan teks -------------------------------

    private fun buildStyle2() {
        addGifIfAny()

        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                dp(26f * scale),
                dp(16f * scale),
                dp(26f * scale),
                dp(24f * scale),
            )
            background = GradientDrawable().apply {
                setColor(cfg.colorBg)
                cornerRadius = dp(10f).toFloat()
            }
        }
        val titleTv = makeText(cfg.colorText, isTitle = true, style2 = true).apply {
            text = titleSpan()
        }
        card.addView(titleTv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ))

        val msgTv = makeText(cfg.colorText, isTitle = false, style2 = true).apply {
            text = content.message
            if (content.message.isBlank()) visibility = GONE
        }
        card.addView(msgTv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ))
        addView(card, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        wiggleTargets = listOf(titleTv)
        applyMaxWidth()
    }

    /**
     * Baris judul web: `<span id=amount> <span id=from-label> dari
     * </span> <span id=fullname>nama</span>` — inline sehingga bisa wrap
     * alami di lebar sempit. Di Android satu TextView + span warna.
     */
    private fun titleSpan(): CharSequence {
        // Style 2: semua span mewarisi `.color1` (colorText) — tanpa warna
        // inline, jadi cukup teks biasa. Style 1: amount & fullname memakai
        // colorAmount, from-label memakai colorFrom (lihat style inline HTML).
        val style1 = cfg.style != 2
        val sb = android.text.SpannableStringBuilder()
        if (content.amount.isNotBlank()) {
            sb.append(content.amount)
            if (style1) sb.colorSpan(cfg.colorAmount, 0, sb.length)
        }
        if (content.fromText.isNotBlank()) {
            val start = sb.length
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(content.fromText)
            if (sb.length > start) sb.append(' ')
            if (style1) sb.colorSpan(cfg.colorFrom, start, sb.length)
        }
        if (content.supporter.isNotBlank()) {
            val start = sb.length
            sb.append(content.supporter)
            if (style1) sb.colorSpan(cfg.colorAmount, start, sb.length)
        }
        return sb
    }

    private fun android.text.SpannableStringBuilder.colorSpan(color: Int, start: Int, end: Int) {
        setSpan(
            android.text.style.ForegroundColorSpan(color),
            start, end,
            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
    }

    // -- GIF ---------------------------------------------------------------

    private fun addGifIfAny() {
        if (!cfg.gifActive || preview) return
        val url = content.gifUrl.ifBlank { cfg.gifUrl }
        if (url.isBlank()) return
        val iv = ImageView(context).apply {
            layoutParams = LayoutParams(dp(160f * scale), dp(160f * scale)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(10f * scale)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.GONE
        }
        addView(iv, 0)
        RemoteImageLoader.loadInto(iv, url)
    }

    // -- teks ---------------------------------------------------------------

    /**
     * CSS web: Style 1 judul 2em/34px, pesan 1.6em/27px; Style 2 judul
     * 2.5em/37px, pesan 1.875em/28px. font-weight 800.
     */
    private fun makeText(color: Int, isTitle: Boolean, style2: Boolean): TextView = TextView(context).apply {
        setTextColor(color)
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        gravity = Gravity.CENTER
        includeFontPadding = false
        setLineSpacing(0f, 1.4f)
        // CSS web: judul 2em, pesan 1.6em (style 1); judul 2.5em, pesan 1.875em
        // (style 2). Nilai di sini disetel agar pas di layar ponsel (px CSS
        // tidak bisa langsung dipakai — dasar 16px/13px web jauh lebih kecil
        // dari layar 720px), lalu dikali `scale` dari setelan LinkTok.
        textSize = when {
            isTitle && style2 -> 30f * scale
            isTitle -> 24f * scale
            style2 -> 21f * scale
            else -> 19f * scale
        }
    }

    /** Text-shadow web lima lapis → satu bayangan hitam lembut di Android. */
    private fun TextView.setOutline() {
        // CSS: 5 lapis 0.034em–0.172em #000. Ambil lapis terluar (0.172em)
        // sebagai radius; cukup tebal supaya teks tetap terbaca di atas
        // latar terang (game / kartu putih) walaupun tanpa kotak latar.
        val radius = textSize * 0.172f
        setShadowLayer(radius, 0f, 0f, Color.BLACK)
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    ).toInt()

    // -- animasi ------------------------------------------------------------

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!preview && wiggleTargets.isNotEmpty()) startWiggle()
    }

    override fun onDetachedFromWindow() {
        stopWiggle()
        super.onDetachedFromWindow()
    }

    /** `@keyframes wiggle`: 0°, 80% 0°, 85% +5°, 95% -5°, 100% 0° tiap 0.5s. */
    private fun startWiggle() {
        wiggleAnim?.cancel()
        wiggleAnim = ValueAnimator.ofFloat(0f, 0f, 5f, -5f, 0f).apply {
            duration = 500L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { anim ->
                val angle = anim.animatedValue as Float
                for (v in wiggleTargets) v.rotation = angle
            }
            start()
        }
    }

    private fun stopWiggle() {
        wiggleAnim?.cancel()
        wiggleAnim = null
        for (v in wiggleTargets) v.rotation = 0f
    }

    // -- isi alert dari event ----------------------------------------------

    companion object {
        /**
         * Bentuk teks yang ditampilkan web (`showMessage2`):
         *
         *   amount  = traktir_item → "qty item" | else real_currency+real_amount
         *             (ketika `show_currency != 'show'` → real_amount saja)
         *   from    = data.from_label (dari server) atau setelan "dari"
         *   title   = "{amount} {from_label} {fullname}"
         *   message = note
         *
         * `displayAmount` sudah dirakit SociabuzzClient dari field asli
         * (real_currency+real_amount / "qty item") — jadi kalau ada, pakai.
         */
        fun contentOf(event: LiveEvent, cfg: SociabuzzAlertConfig): Content {
            val amount = event.displayAmount.ifBlank {
                if (event.amount > 0L) {
                    val grouped = java.text.NumberFormat
                        .getIntegerInstance(java.util.Locale("id", "ID"))
                        .format(event.amount)
                    if (cfg.showCurrency) {
                        val cur = event.currency.ifBlank { "IDR" }
                        "$cur $grouped"
                    } else grouped
                } else ""
            }
            val from = event.fromLabel.ifBlank { cfg.fromText }
            return Content(
                amount = amount,
                fromText = from,
                supporter = event.username,
                message = event.message,
                gifUrl = event.gifUrl,
                songTitle = event.songTitle,
                songArtist = event.songArtist,
                songThumb = event.songThumb,
            )
        }
    }
}

/**
 * Pemuat gambar ringan untuk alert Sociabuzz (GIF & thumbnail lagu).
 *
 * Android 28+ punya [AnimatedImageDrawable] yang memutar GIF lewat
 * [android.graphics.ImageDecoder] — animasi tetap jalan. Di bawah itu
 * (minSdk 26) cukup frame pertama lewat [BitmapFactory].
 *
 * Cache di memori mencegah unduhan ulang untuk GIF yang sama di alert
 * berikutnya.
 */
object RemoteImageLoader {
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "linktok-image").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())
    private val cache = HashMap<String, Drawable?>()

    fun loadInto(view: ImageView, url: String) {
        if (cache.containsKey(url)) {
            cache[url]?.let { apply(view, it) }
            return
        }
        executor.execute {
            val drawable = runCatching { download(url) }.getOrNull()
            synchronized(cache) {
                if (cache.size > 16) cache.clear()
                cache[url] = drawable
            }
            main.post {
                if (drawable != null) apply(view, drawable)
            }
        }
    }

    private fun apply(view: ImageView, drawable: Drawable) {
        view.setImageDrawable(drawable)
        view.visibility = View.VISIBLE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
            runCatching { if (!drawable.isRunning) drawable.start() }
        }
    }

    private fun download(url: String): Drawable? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LinkTok")
        }
        try {
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val decoded = runCatching {
                    val src = android.graphics.ImageDecoder.createSource(
                        java.nio.ByteBuffer.wrap(bytes)
                    )
                    android.graphics.ImageDecoder.decodeDrawable(src)
                }.getOrNull()
                if (decoded != null) return decoded
            }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            return android.graphics.drawable.BitmapDrawable(
                android.content.res.Resources.getSystem(), bmp
            )
        } finally {
            runCatching { conn.disconnect() }
        }
    }
}
