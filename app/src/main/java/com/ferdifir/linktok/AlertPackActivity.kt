package com.ferdifir.linktok

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlin.math.roundToInt

/**
 * Layar "alert pack": posisi & ukuran overlay (lewat pratinjau yang bisa
 * diseret/dicubit), durasi, suara, plus template (ikon + judul + on/off)
 * untuk tiap jenis event.
 *
 * Semua setelan disimpan di [OverlayConfig]; kalau overlay sedang jalan,
 * service diminta membacanya ulang lewat [OverlayService.reload].
 */
class AlertPackActivity : AppCompatActivity() {

    private var cfg = OverlayConfig.default()

    private lateinit var preview: OverlayPreviewView
    private lateinit var previewHolder: android.widget.FrameLayout
    private lateinit var groupPreviewOrientation: MaterialButtonToggleGroup
    private lateinit var groupTone: MaterialButtonToggleGroup
    private lateinit var seekMaxWidth: Slider
    private lateinit var seekDuration: Slider
    private lateinit var seekLikeThreshold: Slider
    private lateinit var valueMaxWidth: TextView
    private lateinit var valueDuration: TextView
    private lateinit var valueLikeThreshold: TextView
    private lateinit var checkSpeak: MaterialSwitch
    private lateinit var packList: LinearLayout
    private lateinit var spinnerCommentMode: Spinner
    private lateinit var layoutCommentPatterns: TextInputLayout
    private lateinit var editCommentPatterns: TextInputEditText

    // Nilai yang dipilih user (disimpan ke cfg saat Simpan).
    private var maxWidthDp = 280
    private var durationMs = 3500L
    private var tone = 1
    private var speak = true
    private var likeThreshold = 10
    private var commentMode = CommentMatcher.MODE_CONTAINS
    private var commentPatterns = ""
    private val enabled = LinkedHashMap<String, Boolean>()
    private val icons = LinkedHashMap<String, String>()
    private val titles = LinkedHashMap<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pack)

        cfg = OverlayConfig.load(this)
        maxWidthDp = cfg.maxWidthDp
        durationMs = cfg.durationMs
        tone = cfg.tone
        speak = cfg.speak
        likeThreshold = cfg.likeThreshold
        commentMode = cfg.commentMode
        commentPatterns = cfg.commentPatterns
        enabled.putAll(cfg.enabled)
        icons.putAll(cfg.icons)
        titles.putAll(cfg.titles)

        preview = findViewById(R.id.preview)
        previewHolder = findViewById(R.id.preview_holder)
        groupPreviewOrientation = findViewById(R.id.group_preview_orientation)
        groupTone = findViewById(R.id.group_tone)
        seekMaxWidth = findViewById(R.id.seek_max_width)
        seekDuration = findViewById(R.id.seek_duration)
        seekLikeThreshold = findViewById(R.id.seek_like_threshold)
        valueMaxWidth = findViewById(R.id.value_max_width)
        valueDuration = findViewById(R.id.value_duration)
        valueLikeThreshold = findViewById(R.id.value_like_threshold)
        checkSpeak = findViewById(R.id.check_speak)
        packList = findViewById(R.id.pack_list)
        spinnerCommentMode = findViewById(R.id.spinner_comment_mode)
        layoutCommentPatterns = findViewById(R.id.layout_comment_patterns)
        editCommentPatterns = findViewById(R.id.edit_comment_patterns)

        setupPreview()
        setupTone()
        setupSliders()
        setupCommentFilter()
        setupPackRows()
        if (intent.getBooleanExtra("events", false)) {
            val list = findViewById<View>(R.id.pack_list)
            list.post { list.requestRectangleOnScreen(android.graphics.Rect(0, 0, list.width, 100), true) }
        }

        findViewById<Button>(R.id.btn_save).setOnClickListener { save() }
        findViewById<Button>(R.id.btn_preview).setOnClickListener { preview() }
        findViewById<Button>(R.id.btn_reset).setOnClickListener { reset() }
        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
    }

    // -- posisi & ukuran ----------------------------------------------------

    private fun setupPreview() {
        preview.setContent(
            icons["follow"] ?: "🎉",
            titles["follow"] ?: "Follow baru!",
            "@budi",
        )
        // Sumber Sociabuzz memakai renderer Alert Style 1/2 sendiri, jadi
        // pratinjaunya ikut memakai gaya Sociabuzz yang tersimpan (bukan
        // popup AlertPack bawaan LinkTok).
        val source = getSharedPreferences("live_overlay", MODE_PRIVATE)
            .getString("source", OverlayService.SOURCE_TIKTOK)
        val sbCfg = if (source == OverlayService.SOURCE_SOCIABUZZ &&
            SociabuzzAlertConfigStore.hasRemote(this)
        ) {
            SociabuzzAlertConfigStore.loadEffective(this)
        } else {
            null
        }
        preview.setSociabuzzConfig(sbCfg)
        findViewById<android.widget.CheckBox>(R.id.modern_glow).apply {
            visibility = if (sbCfg == null) View.VISIBLE else View.GONE
            isChecked = cfg.glow
            preview.glow = cfg.glow
            setOnCheckedChangeListener { _, checked -> preview.glow = checked }
        }
        findViewById<View>(R.id.position_preset).setOnClickListener {
            val positions = arrayOf("Kiri atas", "Tengah atas", "Kanan atas",
                "Kiri tengah", "Tengah", "Kanan tengah", "Kiri bawah", "Tengah bawah", "Kanan bawah")
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Posisi alert")
                .setItems(positions) { _, i -> preview.preset((i % 3) / 2f, (i / 3) / 2f) }
                .show()
        }
        // Pratinjau mengikuti orientasi HP saat ini (potret/lanskap) dan bisa
        // diganti manual lewat toggle Potret / Lanskap.
        val startLandscape = resources.displayMetrics.widthPixels >
            resources.displayMetrics.heightPixels
        groupPreviewOrientation.check(
            if (startLandscape) R.id.btn_preview_landscape else R.id.btn_preview_portrait
        )
        applyPreviewOrientation(startLandscape)
        groupPreviewOrientation.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            applyPreviewOrientation(checkedId == R.id.btn_preview_landscape)
        }
        preview.configure(
            cfg.posX,
            cfg.posY,
            cfg.posXLandscape,
            cfg.posYLandscape,
            cfg.scale,
            maxWidthDp,
        )
        preview.onChanged = { _, _, _ -> refreshLabels() }
    }

    /** Pratinjau lanskap dibuat lebar-pendek supaya tidak ada ruang kosong. */
    private fun applyPreviewOrientation(landscape: Boolean) {
        preview.setLandscapePreview(landscape)
        val h = ((if (landscape) 220 else 440) * resources.displayMetrics.density).toInt()
        val lp = previewHolder.layoutParams
        if (lp != null && lp.height != h) {
            lp.height = h
            previewHolder.layoutParams = lp
        }
    }

    private fun setupTone() {
        groupTone.check(toneButtonId(tone))
        groupTone.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            tone = when (checkedId) {
                R.id.btn_tone_0 -> 0
                R.id.btn_tone_2 -> 2
                R.id.btn_tone_3 -> 3
                else -> 1
            }
        }
        checkSpeak.isChecked = speak
    }

    private fun toneButtonId(t: Int): Int = when (t) {
        0 -> R.id.btn_tone_0
        2 -> R.id.btn_tone_2
        3 -> R.id.btn_tone_3
        else -> R.id.btn_tone_1
    }

    private fun setupSliders() {
        seekMaxWidth.bind { v ->
            maxWidthDp = v.toInt()
            preview.setMaxWidthDp(maxWidthDp)
            refreshLabels()
        }
        seekDuration.bind { v -> durationMs = v.toLong(); refreshLabels() }
        seekLikeThreshold.bind { v -> likeThreshold = v.toInt(); refreshLabels() }

        seekMaxWidth.snapTo(maxWidthDp.toFloat())
        seekDuration.snapTo(durationMs.toFloat())
        seekLikeThreshold.snapTo(likeThreshold.toFloat())

        refreshLabels()
    }

    /** Pasang listener perubahan; nilai awal dipasang terpisah lewat [snapTo]. */
    private fun Slider.bind(onChange: (Float) -> Unit) {
        addOnChangeListener { _, v, _ -> onChange(v) }
    }

    /**
     * Material Slider menolak nilai yang tidak kelipatan `stepSize`, sedangkan
     * setelan lama di SharedPreferences bisa berisi angka bebas (mis. skala
     * 1.67). Jadi nilai selalu dibulatkan ke step terdekat dulu.
     */
    private fun Slider.snapTo(raw: Float) {
        val step = stepSize.takeIf { it > 0f } ?: 1f
        val snapped = valueFrom + ((raw - valueFrom) / step).roundToInt() * step
        value = snapped.coerceIn(valueFrom, valueTo)
    }

    private fun setupCommentFilter() {
        spinnerCommentMode.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            COMMENT_MODE_LABELS,
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        val index = COMMENT_MODES.indexOf(commentMode).takeIf { it >= 0 } ?: 0
        spinnerCommentMode.setSelection(index, false)
        spinnerCommentMode.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                commentMode = COMMENT_MODES[pos]
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        editCommentPatterns.setText(commentPatterns)
    }

    private fun refreshLabels() {
        valueMaxWidth.text = "${maxWidthDp}dp"
        valueDuration.text = "${durationMs}ms"
        valueLikeThreshold.text = "$likeThreshold like"
    }

    // -- alert pack per event -----------------------------------------------

    private fun setupPackRows() {
        packList.removeAllViews()
        val inflater = LayoutInflater.from(this)
        for ((kind, label) in OverlayConfig.KINDS) {
            val row = inflater.inflate(R.layout.item_pack, packList, false)
            val check = row.findViewById<MaterialSwitch>(R.id.pack_check)
            val icon = row.findViewById<EditText>(R.id.pack_icon)
            val title = row.findViewById<EditText>(R.id.pack_title)
            val kindLabel = row.findViewById<TextView>(R.id.pack_kind)

            kindLabel.text = label
            check.isChecked = enabled[kind] ?: false
            check.setOnCheckedChangeListener { _, v -> enabled[kind] = v }

            icon.setText(icons[kind].orEmpty())
            icon.setOnFocusChangeListener { _, hasFocus ->
                // Ikon hanya diambil saat fokus lepas supaya emoji yang belum
                // lengkap (grapheme gabungan) tidak langsung terpotong.
                if (!hasFocus) icons[kind] = icon.text.toString().trim()
            }

            title.setText(titles[kind].orEmpty())

            packList.addView(row)
        }
    }

    /** Ambil nilai EditText sebelum simpan — perubahan terakhir mungkin belum blur. */
    private fun harvestEdits() {
        for (i in 0 until packList.childCount) {
            val row = packList.getChildAt(i)
            val (kind, _) = OverlayConfig.KINDS[i]
            row.findViewById<EditText>(R.id.pack_icon).let { icons[kind] = it.text.toString().trim() }
            row.findViewById<EditText>(R.id.pack_title).let { titles[kind] = it.text.toString().trim() }
        }
    }

    // -- aksi ---------------------------------------------------------------

    private fun current(): OverlayConfig {
        harvestEdits()
        commentPatterns = editCommentPatterns.text?.toString().orEmpty()
        return OverlayConfig(
            posX = preview.posXPortrait,
            posY = preview.posYPortrait,
            posXLandscape = preview.posXLandscape,
            posYLandscape = preview.posYLandscape,
            scale = preview.popupScale,
            maxWidthDp = maxWidthDp,
            durationMs = durationMs,
            enabled = LinkedHashMap(enabled),
            icons = LinkedHashMap(icons),
            titles = LinkedHashMap(titles),
            tone = tone,
            glow = preview.glow,
            speak = checkSpeak.isChecked,
            likeThreshold = likeThreshold,
            commentMode = commentMode,
            commentPatterns = commentPatterns,
        )
    }

    private fun save() {
        val c = current()
        if (c.commentMode == CommentMatcher.MODE_REGEX) {
            val invalid = CommentMatcher.firstInvalidRegex(c.commentPatterns)
            if (invalid != null) {
                layoutCommentPatterns.error = "Pola regex tidak valid: $invalid"
                editCommentPatterns.requestFocus()
                return
            }
        }
        layoutCommentPatterns.error = null
        OverlayConfig.save(this, c)
        cfg = c
        toast("Setelan disimpan")
        // Service mungkin sedang jalan — minta gambar ulang window.
        runCatching { OverlayService.reload(this) }
    }

    private fun preview() {
        // Simpan dulu, lalu minta service menampilkan 1 alert contoh memakai
        // overlay yang sama dengan saat live.
        save()
        runCatching { OverlayService.test(this) }
    }

    private fun reset() {
        val d = OverlayConfig.default()
        maxWidthDp = d.maxWidthDp
        durationMs = d.durationMs
        tone = d.tone
        findViewById<android.widget.CheckBox>(R.id.modern_glow).isChecked = d.glow
        speak = d.speak
        likeThreshold = d.likeThreshold
        commentMode = d.commentMode
        commentPatterns = d.commentPatterns
        enabled.clear(); enabled.putAll(d.enabled)
        icons.clear(); icons.putAll(d.icons)
        titles.clear(); titles.putAll(d.titles)

        preview.configure(
            d.posX,
            d.posY,
            d.posXLandscape,
            d.posYLandscape,
            d.scale,
            d.maxWidthDp,
        )
        groupTone.check(toneButtonId(tone))
        seekMaxWidth.snapTo(maxWidthDp.toFloat())
        seekDuration.snapTo(durationMs.toFloat())
        seekLikeThreshold.snapTo(likeThreshold.toFloat())
        checkSpeak.isChecked = speak
        val index = COMMENT_MODES.indexOf(commentMode).takeIf { it >= 0 } ?: 0
        spinnerCommentMode.setSelection(index, false)
        editCommentPatterns.setText(commentPatterns)
        layoutCommentPatterns.error = null
        setupPackRows()
        refreshLabels()
        toast("Dikembalikan ke default (belum disimpan)")
    }

    private fun toast(msg: String) =
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()

    companion object {
        private val COMMENT_MODES = listOf(
            CommentMatcher.MODE_CONTAINS,
            CommentMatcher.MODE_EXACT,
            CommentMatcher.MODE_STARTS,
            CommentMatcher.MODE_REGEX,
        )
        private val COMMENT_MODE_LABELS = listOf("Mengandung", "Persis", "Diawali", "Regex")
    }
}
