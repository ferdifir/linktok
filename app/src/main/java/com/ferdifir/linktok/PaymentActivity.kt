package com.ferdifir.linktok

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.text.NumberFormat
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Layar aktivasi akses LinkTok Live 30 Hari.
 *
 * Alur berbayar: pembelian dilakukan di website linkgo.my.id (checkout Fintar)
 * lalu kode redeem ditukar di sini. Kode sekali pakai, terikat ke perangkat
 * pertama, dan memperpanjang premium 30 hari di server.
 */
class PaymentActivity : AppCompatActivity() {
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var priceText: TextView
    private lateinit var codeLayout: TextInputLayout
    private lateinit var codeInput: TextInputEditText
    private lateinit var btnBuy: MaterialButton
    private lateinit var btnRedeem: MaterialButton
    private lateinit var btnClose: MaterialButton
    private lateinit var progress: ProgressBar

    private var redeeming = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_payment)

        statusTitle = findViewById(R.id.activation_status_title)
        statusDetail = findViewById(R.id.activation_status_detail)
        priceText = findViewById(R.id.activation_price)
        codeLayout = findViewById(R.id.activation_code_layout)
        codeInput = findViewById(R.id.activation_code_input)
        btnBuy = findViewById(R.id.btn_activation_buy)
        btnRedeem = findViewById(R.id.btn_activation_redeem)
        btnClose = findViewById(R.id.btn_activation_close)
        progress = findViewById(R.id.activation_progress)

        btnBuy.setOnClickListener { openCheckout() }
        btnRedeem.setOnClickListener { submitRedeem() }
        btnClose.setOnClickListener { finish() }

        loadState()
    }

    private fun openCheckout() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.activation_open_url)))
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            statusTitle.setText(R.string.activation_error_title)
            statusDetail.setText(R.string.activation_browser_error)
        }
    }

    private fun loadState() {
        setBusy(true)
        statusTitle.setText(R.string.activation_checking)
        statusDetail.text = ""
        PaymentClient.fetchState(this) { result ->
            if (isFinishing || isDestroyed) return@fetchState
            setBusy(false)
            when (result) {
                is PaymentClient.Result.Success -> renderState(result.value)
                is PaymentClient.Result.Failure -> showError(result.message)
            }
        }
    }

    private fun renderState(state: PaymentClient.AccessState) {
        if (state.price > 0L) {
            priceText.text = formatRupiah(state.price) + " / 30 hari"
        }
        if (state.allowed) {
            statusTitle.setText(R.string.activation_active_title)
            statusDetail.text = formatUntil(state.premiumUntil)
                ?: getString(R.string.activation_active_detail)
        } else {
            statusTitle.setText(R.string.activation_inactive_title)
            statusDetail.setText(R.string.activation_inactive_detail)
        }
    }

    private fun showError(message: String) {
        statusTitle.setText(R.string.activation_error_title)
        statusDetail.text = message.takeIf { it.isNotBlank() }
            ?: getString(R.string.activation_error_detail)
    }

    private fun submitRedeem() {
        if (redeeming) return
        val code = normalizeCode(codeInput.text?.toString().orEmpty())
        if (!isValidCode(code)) {
            codeLayout.error = getString(R.string.activation_code_invalid)
            codeInput.requestFocus()
            return
        }
        codeLayout.error = null
        setBusy(true)
        redeeming = true
        btnRedeem.setText(R.string.activation_redeeming)
        statusTitle.setText(R.string.activation_checking)
        statusDetail.text = ""

        PaymentClient.redeem(this, code) { result ->
            redeeming = false
            if (isFinishing || isDestroyed) return@redeem
            setBusy(false)
            btnRedeem.setText(R.string.activation_redeem_button)
            when (result) {
                is PaymentClient.Result.Success -> {
                    codeInput.setText("")
                    codeLayout.error = null
                    statusTitle.setText(R.string.activation_active_title)
                    statusDetail.text = formatUntil(result.value.premiumUntil)
                        ?: getString(R.string.activation_redeem_success)
                    setResult(RESULT_OK)
                }
                is PaymentClient.Result.Failure -> {
                    codeLayout.error = result.message
                    statusDetail.text = result.message
                }
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        progress.visibility = if (busy) View.VISIBLE else View.GONE
        btnRedeem.isEnabled = !busy
        codeInput.isEnabled = !busy
        btnBuy.isEnabled = !busy
    }

    private fun normalizeCode(raw: String): String =
        raw.uppercase().replace(Regex("[^A-Z0-9]"), "")

    private fun isValidCode(normalized: String): Boolean =
        Regex("^LT[A-Z0-9]{12}$").matches(normalized)

    private fun formatUntil(iso: String?): String? {
        if (iso.isNullOrBlank()) return null
        return runCatching {
            val date = OffsetDateTime.parse(iso)
                .atZoneSameInstant(java.time.ZoneId.systemDefault())
                .toLocalDateTime()
            val formatted = date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("id", "ID")))
            "Aktif sampai $formatted"
        }.getOrNull()
    }

    private fun formatRupiah(amount: Long): String =
        "Rp" + NumberFormat.getIntegerInstance(Locale("id", "ID")).format(amount)
}
