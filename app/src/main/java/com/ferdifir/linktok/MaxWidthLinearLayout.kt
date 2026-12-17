package com.ferdifir.linktok

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout

/**
 * LinearLayout yang lebar `wrap_content`-nya dibatasi [maxWidthPx].
 *
 * Kenapa tidak langsung `lp.width = maxWidth`? Karena itu memaksa lebar tetap
 * selebar layar (popup jadi bar raksasa). Yang diinginkan: popup mengikuti isi
 * teksnya, tapi tidak melebihi batas — lalu dibungkus (`wrap_content`).
 */
class MaxWidthLinearLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr) {

    var maxWidthPx: Int = Int.MAX_VALUE
        set(value) {
            field = value
            if (value > 0) requestLayout()
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val mode = MeasureSpec.getMode(widthMeasureSpec)
        val size = MeasureSpec.getSize(widthMeasureSpec)
        val limit = if (mode == MeasureSpec.UNSPECIFIED) maxWidthPx else minOf(maxWidthPx, size)
        val spec = MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST)
        super.onMeasure(spec, heightMeasureSpec)
    }
}
