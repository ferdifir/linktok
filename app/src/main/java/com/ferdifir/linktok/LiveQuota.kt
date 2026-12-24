package com.ferdifir.linktok

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import android.provider.Settings
import android.util.Log
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Identitas perangkat untuk akses berbayar LinkTok.
 *
 * ID perangkat = SHA-256(ANDROID_ID + packageName + hash sertifikat signing).
 * ANDROID_ID bertahan setelah uninstall/reinstall selama signing key sama,
 * sehingga akses premium di Supabase tetap terhubung tanpa login.
 *
 * Live TikTok hanya boleh dimulai jika server menyatakan akses 30 hari aktif
 * (premium_until > sekarang). Tidak ada kuota gratis.
 */
object LiveQuota {
    private const val TAG = "LinkTokQuota"
    private const val PREFS = "linktok_quota"
    private const val KEY_DEVICE_ID = "device_id"

    private const val SUPABASE_URL = "https://svlrqfrhpqjonyahduip.supabase.co"
    private const val SUPABASE_KEY = "sb_publishable_DQ-97gGmWc0OZ1EUUJL1jQ_pRe7BW0p"

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "linktok-quota").apply { isDaemon = true }
    }

    sealed class CheckResult {
        data class Allowed(val premiumUntil: String?) : CheckResult()
        data class Blocked(val price: Long) : CheckResult()
        data class Error(val message: String) : CheckResult()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Build debug tidak dihitung dan tidak diblokir supaya pengujian bebas. */
    fun isDebugBuild(context: Context): Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    /** ID pseudonim yang stabil lintas uninstall untuk signing key yang sama. */
    fun deviceId(context: Context): String {
        val p = prefs(context)
        p.getString(KEY_DEVICE_ID, null)?.let { return it }
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "unknown" }
        val raw = "$androidId:${context.packageName}:${signingCertHash(context)}"
        val id = sha256Hex(raw.toByteArray(Charsets.UTF_8))
        p.edit().putString(KEY_DEVICE_ID, id).apply()
        return id
    }

    private fun signingCertHash(context: Context): String = try {
        val pm = context.packageManager
        val certs: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES,
            )
            info.signingInfo?.apkContentsSigners ?: emptyArray()
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                .signatures ?: emptyArray()
        }
        val first = certs.firstOrNull() ?: return "none"
        sha256Hex(first.toByteArray())
    } catch (_: Exception) {
        "none"
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    }

    /** Cek apakah live TikTok baru boleh dimulai (memakai data server terbaru). */
    fun checkCanStart(context: Context, onResult: (CheckResult) -> Unit) {
        if (isDebugBuild(context)) {
            onResult(CheckResult.Allowed(null))
            return
        }
        val app = context.applicationContext
        executor.execute {
            val result = try {
                val state = PaymentClient.fetchStateBlocking(app)
                if (state.allowed) {
                    CheckResult.Allowed(state.premiumUntil)
                } else {
                    CheckResult.Blocked(state.price)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal cek akses: ${e.message}")
                CheckResult.Error(e.message ?: "gagal memeriksa akses")
            }
            android.os.Handler(android.os.Looper.getMainLooper()).post { onResult(result) }
        }
    }
}
