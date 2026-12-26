package com.ferdifir.linktok

import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pengaturan kamera overlay lokal (port dari layar LinkCam).
 * Perubahan langsung disimpan ke SharedPreferences; service yang sedang
 * berjalan membaca ulang lewat listener preferensi.
 */
class CameraSettingsActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var column: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_camera_settings)
        prefs = CameraOverlaySettings.prefs(this)
        column = findViewById(R.id.camera_settings_col)
        findViewById<View>(R.id.btn_camera_settings_back).setOnClickListener { finish() }
        buildSections()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun section(titleRes: Int, block: (LinearLayout) -> Unit) {
        val heading = TextView(this).apply {
            setText(titleRes)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(this@CameraSettingsActivity, R.color.text_dim))
        }
        column.addView(
            heading,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(24)
                bottomMargin = dp(5)
            },
        )

        val card = MaterialCardView(this).apply {
            setCardBackgroundColor(ContextCompat.getColor(this@CameraSettingsActivity, R.color.surface))
            setRadius(dp(20).toFloat())
            setStrokeColor(ContextCompat.getColor(this@CameraSettingsActivity, R.color.outline))
            setStrokeWidth(dp(1))
            cardElevation = 0f
        }
        val rows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(4))
        }
        block(rows)
        card.addView(rows)
        column.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) },
        )
    }

    private fun addRow(rows: LinearLayout, row: View) {
        if (rows.childCount > 0) {
            rows.addView(
                View(this).apply {
                    setBackgroundColor(ContextCompat.getColor(this@CameraSettingsActivity, R.color.outline))
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(1),
                ),
            )
        }
        rows.addView(
            row,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
    }

    private fun inflateRow(rows: LinearLayout, titleRes: Int, supporting: String? = null): View =
        LayoutInflater.from(this).inflate(R.layout.item_camera_setting_row, rows, false).apply {
            findViewById<TextView>(R.id.camera_row_title).setText(titleRes)
            if (supporting != null) {
                findViewById<TextView>(R.id.camera_row_supporting).apply {
                    text = supporting
                    visibility = View.VISIBLE
                }
            }
        }

    private fun makeClickable(row: View) {
        val out = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, out, true)
        row.setBackgroundResource(out.resourceId)
        row.isClickable = true
        row.isFocusable = true
    }

    private fun toggle(rows: LinearLayout, titleRes: Int, key: String, default: Boolean, supporting: String? = null) {
        val row = inflateRow(rows, titleRes, supporting)
        val sw = MaterialSwitch(this).apply {
            isChecked = prefs.getBoolean(key, default)
            contentDescription = getString(titleRes)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(key, checked).apply()
            }
        }
        row.findViewById<FrameLayout>(R.id.camera_row_trailing).addView(sw)
        row.setOnClickListener { sw.toggle() }
        addRow(rows, row)
    }

    private fun choice(rows: LinearLayout, titleRes: Int, key: String, optionsRes: Int) {
        val options = resources.getStringArray(optionsRes)
        var current = prefs.getInt(key, 0).coerceIn(0, options.lastIndex)
        val row = inflateRow(rows, titleRes)
        makeClickable(row)

        val trailing = row.findViewById<FrameLayout>(R.id.camera_row_trailing)
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val value = TextView(this).apply {
            text = options[current]
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(ContextCompat.getColor(this@CameraSettingsActivity, R.color.text_dim))
        }
        val chevron = ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron)
            imageTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this@CameraSettingsActivity, R.color.text_faint)
            )
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
        }
        group.addView(value)
        group.addView(chevron)
        trailing.addView(group)

        row.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(titleRes)
                .setSingleChoiceItems(options, current) { dialog, which ->
                    current = which
                    prefs.edit().putInt(key, which).apply()
                    value.text = options[which]
                    dialog.dismiss()
                }
                .show()
        }
        addRow(rows, row)
    }

    private fun slider(
        rows: LinearLayout,
        titleRes: Int,
        key: String,
        from: Int,
        to: Int,
        default: Int,
        format: String,
    ) {
        val row = LayoutInflater.from(this)
            .inflate(R.layout.item_camera_slider_row, rows, false)
        row.findViewById<TextView>(R.id.camera_slider_title).setText(titleRes)
        val valueText = row.findViewById<TextView>(R.id.camera_slider_value)
        val slider = row.findViewById<Slider>(R.id.camera_slider)
        var current = prefs.getInt(key, default).coerceIn(from, to)
        slider.valueFrom = from.toFloat()
        slider.valueTo = to.toFloat()
        slider.stepSize = 1f
        slider.value = current.toFloat()
        valueText.text = String.format(Locale.getDefault(), format, current)
        slider.addOnChangeListener { _, value, fromUser ->
            current = value.roundToInt()
            valueText.text = String.format(Locale.getDefault(), format, current)
            if (fromUser) {
                prefs.edit().putInt(key, current).apply()
            }
        }
        addRow(rows, row)
    }

    private fun action(
        rows: LinearLayout,
        titleRes: Int,
        supporting: String? = null,
        onClick: () -> Unit,
    ) {
        val row = inflateRow(rows, titleRes, supporting)
        makeClickable(row)
        row.setOnClickListener { onClick() }
        addRow(rows, row)
    }

    private fun buildSections() {
        section(R.string.camera_section_tampilan) { rows ->
            choice(rows, R.string.camera_item_shape, CameraOverlaySettings.KEY_SHAPE, R.array.camera_shape_options)
            choice(rows, R.string.camera_item_ratio, CameraOverlaySettings.KEY_RATIO, R.array.camera_ratio_options)
            slider(
                rows,
                R.string.camera_item_size,
                CameraOverlaySettings.KEY_SIZE,
                CameraOverlaySettings.MIN_SIZE,
                CameraOverlaySettings.MAX_SIZE,
                CameraOverlaySettings.DEFAULT_SIZE,
                "%d dp",
            )
            slider(
                rows,
                R.string.camera_item_opacity,
                CameraOverlaySettings.KEY_ALPHA,
                20,
                100,
                CameraOverlaySettings.DEFAULT_ALPHA,
                "%d%%",
            )
            choice(
                rows,
                R.string.camera_item_border_color,
                CameraOverlaySettings.KEY_COLOR,
                R.array.camera_border_color_options,
            )
            slider(
                rows,
                R.string.camera_item_border_width,
                CameraOverlaySettings.KEY_BORDER,
                0,
                12,
                CameraOverlaySettings.DEFAULT_BORDER,
                "%d dp",
            )
        }

        section(R.string.camera_section_interaksi) { rows ->
            toggle(
                rows,
                R.string.camera_item_lock,
                CameraOverlaySettings.KEY_LOCK,
                false,
            )
            toggle(
                rows,
                R.string.camera_item_passthrough,
                CameraOverlaySettings.KEY_PASS,
                false,
                getString(R.string.camera_item_passthrough_desc),
            )
            action(rows, R.string.camera_item_center) {
                prefs.edit()
                    .putFloat(CameraOverlaySettings.KEY_X, 0.5f)
                    .putFloat(CameraOverlaySettings.KEY_Y, 0.5f)
                    .apply()
                Toast.makeText(this, R.string.camera_item_center_done, Toast.LENGTH_SHORT).show()
            }
        }

        section(R.string.camera_section_kamera) { rows ->
            toggle(
                rows,
                R.string.camera_item_back_camera,
                CameraOverlaySettings.KEY_BACK,
                false,
            )
            toggle(
                rows,
                R.string.camera_item_mirror,
                CameraOverlaySettings.KEY_MIRROR,
                true,
            )
            choice(
                rows,
                R.string.camera_item_rotation,
                CameraOverlaySettings.KEY_ROTATION,
                R.array.camera_rotation_options,
            )
            slider(
                rows,
                R.string.camera_item_zoom,
                CameraOverlaySettings.KEY_ZOOM,
                0,
                100,
                0,
                "%d%%",
            )
            toggle(
                rows,
                R.string.camera_item_torch,
                CameraOverlaySettings.KEY_TORCH,
                false,
            )
            toggle(
                rows,
                R.string.camera_item_eco,
                CameraOverlaySettings.KEY_ECO,
                false,
                getString(R.string.camera_item_eco_desc),
            )
        }
    }
}
