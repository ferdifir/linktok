package com.ferdifir.linktok

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.FrameLayout
import kotlin.math.roundToInt

/**
 * Pratinjau layar mini untuk mengatur posisi & ukuran popup langsung dengan
 * jari: seret untuk memindahkan, cubit dua jari untuk skala.
 *
 * Bentuk layar mengikuti orientasi perangkat saat ini (portrait/landscape),
 * dan posisi disimpan sebagai persen lebar/tinggi layar, jadi hasilnya sama
 * di kedua orientasi.
 */
class OverlayPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val builtInPopup: View =
        LayoutInflater.from(context).inflate(R.layout.overlay_alert, this, false)
    private var popup: View = builtInPopup

    /** Konfigurasi Sociabuzz; bila diisi, pratinjau memakai gaya Style 1/2. */
    private var sociabuzzCfg: SociabuzzAlertConfig? = null
    private var sbPopup: SociabuzzAlertView? = null
    private var sbScale = -1f

    private var portraitX = 0.5f
    private var portraitY = 0.14f
    private var landscapeX = 0.5f
    private var landscapeY = 0.14f

    /** Pratinjau sedang menampilkan orientasi lanskap (walau HP tegak). */
    var landscapePreview: Boolean = false
        private set

    val posX: Float get() = if (landscapePreview) landscapeX else portraitX
    val posY: Float get() = if (landscapePreview) landscapeY else portraitY
    val posXPortrait: Float get() = portraitX
    val posYPortrait: Float get() = portraitY
    val posXLandscape: Float get() = landscapeX
    val posYLandscape: Float get() = landscapeY

    var popupScale: Float = 1f
        private set
    private var maxWidthDp: Int = 280

    private var previewScale = 1f
    private var dragging = false
    private var lastX = 0f
    private var lastY = 0f

    /** Dipanggil saat user menggeser atau mencubit pratinjau. */
    var onChanged: ((posX: Float, posY: Float, scale: Float) -> Unit)? = null

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val raw = (popupScale * detector.scaleFactor).coerceIn(0.5f, 2.0f)
                val snapped = ((raw / 0.05f).roundToInt() * 0.05f).coerceIn(0.5f, 2.0f)
                if (snapped != popupScale) {
                    popupScale = snapped
                    refreshPopup()
                    onChanged?.invoke(posX, posY, popupScale)
                }
                return true
            }
        },
    )

    init {
        isClickable = true
        popup.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        addView(popup)
    }

    fun setContent(icon: String, title: String, subtitle: String) {
        builtInPopup.findViewById<android.widget.TextView>(R.id.alert_icon).text = icon
        builtInPopup.findViewById<android.widget.TextView>(R.id.alert_title).text = title
        val sub = builtInPopup.findViewById<android.widget.TextView>(R.id.alert_subtitle)
        sub.text = subtitle
        sub.visibility = if (subtitle.isBlank()) GONE else VISIBLE
    }

    /**
     * Pakai pratinjau bergaya Alert Sociabuzz (Style 1/2) dengan [cfg], atau
     * null untuk kembali ke popup AlertPack bawaan LinkTok.
     */
    fun setSociabuzzConfig(cfg: SociabuzzAlertConfig?) {
        val wasSociabuzz = sociabuzzCfg != null
        sociabuzzCfg = cfg
        sbPopup = null
        sbScale = -1f
        if (cfg == null && wasSociabuzz) {
            if (popup.parent === this) removeView(popup)
            popup = builtInPopup
            if (builtInPopup.parent == null) addView(builtInPopup)
        }
        refreshPopup()
    }

    /** Isi contoh untuk pratinjau Sociabuzz, sejalan dengan demo di service. */
    private fun sbPreviewContent(cfg: SociabuzzAlertConfig): SociabuzzAlertView.Content =
        SociabuzzAlertView.Content(
            amount = if (cfg.showCurrency) "IDR10.000" else "10.000",
            fromText = cfg.fromText.ifBlank { "dari" },
            supporter = "Budi Santoso",
            message = "Sukses selalu ya!",
            gifUrl = cfg.gifUrl,
        )

    /** Pasang setelan tanpa memicu [onChanged]. */
    fun configure(
        posX: Float,
        posY: Float,
        posXLandscape: Float,
        posYLandscape: Float,
        scale: Float,
        maxWidthDp: Int,
    ) {
        portraitX = posX.coerceIn(0f, 1f)
        portraitY = posY.coerceIn(0f, 1f)
        landscapeX = posXLandscape.coerceIn(0f, 1f)
        landscapeY = posYLandscape.coerceIn(0f, 1f)
        popupScale = scale.coerceIn(0.5f, 2.0f)
        this.maxWidthDp = maxWidthDp.coerceIn(120, 360)
        refreshPopup()
    }

    /** Ganti orientasi pratinjau: potret atau lanskap. */
    fun setLandscapePreview(landscape: Boolean) {
        if (landscapePreview == landscape) return
        landscapePreview = landscape
        refreshPopup()
    }

    /** Ukuran layar "nyata" yang ditiru pratinjau (px), sesuai orientasi. */
    private fun virtualScreen(): Pair<Int, Int> {
        val dm = resources.displayMetrics
        val shortSide = minOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1)
        val longSide = maxOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1)
        return if (landscapePreview) longSide to shortSide else shortSide to longSide
    }

    fun setMaxWidthDp(dp: Int) {
        maxWidthDp = dp.coerceIn(120, 360)
        refreshPopup()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val (realW, realH) = virtualScreen()
        val aspect = realW.toFloat() / realH.toFloat()
        val availW = MeasureSpec.getSize(widthMeasureSpec)
        val availH = MeasureSpec.getSize(heightMeasureSpec)
        var h = availH.toFloat()
        var w = h * aspect
        if (w > availW) {
            w = availW.toFloat()
            h = w / aspect
        }
        setMeasuredDimension(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        refreshPopup()
        // Sinkronkan label setelah ukuran layar mini berubah (mis. saat diputar).
        post { onChanged?.invoke(posX, posY, popupScale) }
    }

    private fun refreshPopup() {
        if (width <= 0) return
        val dm = resources.displayMetrics
        val (realW, _) = virtualScreen()
        previewScale = width.toFloat() / realW.toFloat()
        val maxW = minOf(maxWidthDp * dm.density, 0.85f * realW).toInt().coerceAtLeast(1)
        val sbCfg = sociabuzzCfg
        if (sbCfg != null) {
            // Gaya Sociabuzz: skala adalah parameter konstruktor (mengalikan
            // ukuran teks/padding), jadi buat ulang saat skala berubah.
            var sb = sbPopup
            if (sb == null || sbScale != popupScale) {
                if (popup.parent === this) removeView(popup)
                sb = SociabuzzAlertView(
                    context,
                    sbCfg,
                    sbPreviewContent(sbCfg),
                    popupScale,
                    preview = true,
                )
                sb.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
                addView(sb)
                popup = sb
                sbPopup = sb
                sbScale = popupScale
            }
            sb.maxWidthPx = maxW
            sb.measure(
                MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            )
        } else {
            styleAlertView(builtInPopup, popupScale, dm.density, glow)
            (builtInPopup as? MaxWidthLinearLayout)?.maxWidthPx = maxW
            builtInPopup.measure(
                MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            )
        }
        val lp = popup.layoutParams as LayoutParams
        lp.width = popup.measuredWidth
        lp.height = popup.measuredHeight
        lp.gravity = Gravity.TOP or Gravity.START
        popup.layoutParams = lp
        popup.pivotX = 0f
        popup.pivotY = 0f
        popup.scaleX = previewScale
        popup.scaleY = previewScale
        positionPopup()
    }

    /** Letakkan popup sesuai titik tengah persen, dijepit agar tetap di dalam layar. */
    private fun positionPopup() {
        if (width <= 0 || height <= 0 || popup.measuredWidth <= 0) return
        val dispW = popup.measuredWidth * previewScale
        val dispH = popup.measuredHeight * previewScale
        val left = (posX * width - dispW / 2f)
            .coerceIn(0f, (width - dispW).coerceAtLeast(0f))
        val top = (posY * height - dispH / 2f)
            .coerceIn(0f, (height - dispH).coerceAtLeast(0f))
        popup.translationX = left
        popup.translationY = top
        setActivePos(
            ((left + dispW / 2f) / width).coerceIn(0f, 1f),
            ((top + dispH / 2f) / height).coerceIn(0f, 1f),
        )
    }

    var glow = false
        set(value) {
            field = value
            refreshPopup()
        }

    fun preset(x: Float, y: Float) {
        setActivePos(x, y)
        positionPopup()
    }

    private fun setActivePos(x: Float, y: Float) {
        if (landscapePreview) {
            landscapeX = x
            landscapeY = y
        } else {
            portraitX = x
            portraitY = y
        }
    }

    private fun moveBy(dx: Float, dy: Float) {
        if (width <= 0 || height <= 0 || popup.measuredWidth <= 0) return
        val dispW = popup.measuredWidth * previewScale
        val dispH = popup.measuredHeight * previewScale
        val left = (popup.translationX + dx)
            .coerceIn(0f, (width - dispW).coerceAtLeast(0f))
        val top = (popup.translationY + dy)
            .coerceIn(0f, (height - dispH).coerceAtLeast(0f))
        popup.translationX = left
        popup.translationY = top
        setActivePos(
            ((left + dispW / 2f) / width).coerceIn(0f, 1f),
            ((top + dispH / 2f) / height).coerceIn(0f, 1f),
        )
        onChanged?.invoke(posX, posY, popupScale)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = event.x
                lastY = event.y
                dragging = true
            }
            MotionEvent.ACTION_POINTER_DOWN -> dragging = false
            MotionEvent.ACTION_MOVE -> {
                if (dragging && !scaleDetector.isInProgress && event.pointerCount == 1) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    lastX = event.x
                    lastY = event.y
                    moveBy(dx, dy)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }
}
