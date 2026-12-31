package com.ferdifir.linktok

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Klien Edge Function `linktok-payment`: cek status akses 30 hari dan tukar
 * kode redeem. API key Fintar tetap di server (tidak ada di APK).
 */
object PaymentClient {
    internal const val SUPABASE_URL = "https://svlrqfrhpqjonyahduip.supabase.co"
    internal const val SUPABASE_KEY = "sb_publishable_DQ-97gGmWc0OZ1EUUJL1jQ_pRe7BW0p"
    private const val ENDPOINT = "$SUPABASE_URL/functions/v1/linktok-payment"

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "linktok-payment").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    sealed class Result<out T> {
        data class Success<T>(val value: T) : Result<T>()
        data class Failure(val message: String) : Result<Nothing>()
    }

    data class AccessState(
        val premiumActive: Boolean,
        val premiumUntil: String?,
        val allowed: Boolean,
        val price: Long,
    )

    data class RedeemOutcome(
        val premiumUntil: String?,
    )

    fun fetchState(context: Context, callback: (Result<AccessState>) -> Unit) {
        val app = context.applicationContext
        runAsync(callback) { fetchStateBlocking(app) }
    }

    fun redeem(context: Context, code: String, callback: (Result<RedeemOutcome>) -> Unit) {
        val app = context.applicationContext
        runAsync(callback) { redeemBlocking(app, code) }
    }

    internal fun fetchStateBlocking(context: Context): AccessState {
        val json = post(context, JSONObject().put("action", "state"))
        return AccessState(
            premiumActive = json.optBoolean("premium_active", false),
            premiumUntil = json.optStringOrNull("premium_until"),
            allowed = json.optBoolean("allowed", false),
            price = json.optLong("price", 0L),
        )
    }

    internal fun redeemBlocking(context: Context, code: String): RedeemOutcome {
        val json = post(
            context,
            JSONObject()
                .put("action", "redeem")
                .put("code", code),
        )
        return RedeemOutcome(
            premiumUntil = json.optStringOrNull("premium_until"),
        )
    }

    private fun <T> runAsync(callback: (Result<T>) -> Unit, block: () -> T) {
        executor.execute {
            val result = try {
                Result.Success(block())
            } catch (e: Exception) {
                Result.Failure(e.message ?: "Akses tidak tersedia.")
            }
            mainHandler.post { callback(result) }
        }
    }

    private fun post(context: Context, body: JSONObject): JSONObject {
        val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = 10000
            doOutput = true
            setRequestProperty("apikey", SUPABASE_KEY)
            setRequestProperty("Authorization", "Bearer $SUPABASE_KEY")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val payload = body.put("device_id", LiveQuota.deviceId(context)).toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (code !in 200..299) {
                val message = json?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: "Akses tidak tersedia (HTTP $code)."
                throw IOException(message)
            }
            return json ?: throw IOException("Respons tidak valid.")
        } finally {
            conn.disconnect()
        }
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }
}
