package com.ferdifir.linktok

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/**
 * Supabase Auth only. Application ownership and balances must come from LinkGo.
 *
 * Sesi (access/refresh token) hanya disimpan di memori proses. Semua operasi
 * dipanggil dari satu thread pekerja (HomeActivity.accountWorker) sehingga
 * field sesi tidak perlu dikunci.
 */
object ProfileAuth {
    data class User(val id: String, val email: String, val name: String, val joined: String) {
        val initials get() = name.split(Regex("\\s+")).take(2).joinToString("") { it.take(1) }.uppercase()
    }

    internal fun parseUser(data: JSONObject): User {
        val email = data.getString("email")
        val meta = data.optJSONObject("user_metadata")
        val name = listOf("full_name", "display_name", "name").firstNotNullOfOrNull {
            meta?.optString(it)?.trim()?.takeIf { value -> value.isNotEmpty() && value != "null" }
        } ?: email.substringBefore('@')
        val date = OffsetDateTime.parse(data.getString("created_at"))
            .format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("id-ID")))
        return User(data.getString("id"), email, name, date)
    }

    class Failure(message: String) : Exception(message)

    @Volatile var user: User? = null
        private set
    private var access = ""
    private var refresh = ""
    private var expiresAt = 0L

    private fun request(path: String, method: String, body: JSONObject? = null, token: String = ""): JSONObject =
        exchange("/auth/v1/" + path, method, body, token)

    /** Ringkasan akun LinkGo (aplikasi + affiliate) untuk pengguna yang sedang masuk. */
    fun dashboard(owner: String): LinkGoProfile {
        require(user?.id == owner)
        val json = exchange("/rest/v1/rpc/linktok_my_profile", "GET", null, token())
        return LinkGoProfile.parse(json, owner)
    }

    private fun exchange(path: String, method: String, body: JSONObject?, token: String): JSONObject {
        val connection = URL(PaymentClient.SUPABASE_URL + path).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.requestMethod = method
            connection.setRequestProperty("apikey", PaymentClient.SUPABASE_KEY)
            connection.setRequestProperty("Content-Type", "application/json")
            if (token.isNotEmpty()) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = connection.responseCode
            when (status) {
                204 -> return JSONObject()
                in 200..299 -> return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                429 -> throw Failure("Terlalu banyak percobaan. Coba lagi nanti.")
                400, 401, 403, 422 -> throw Failure("Permintaan ditolak. Periksa akun, kata sandi, atau masuk kembali.")
                404 -> throw Failure("Layanan akun belum tersedia.")
                else -> throw Failure("Layanan akun belum tersedia.")
            }
        } catch (failure: Failure) {
            throw failure
        } catch (_: java.net.SocketTimeoutException) {
            throw Failure("Koneksi ke layanan akun terlalu lama. Coba lagi.")
        } catch (_: IOException) {
            throw Failure("Tidak dapat menghubungi layanan akun. Periksa koneksi lalu coba lagi.")
        } catch (_: JSONException) {
            throw Failure("Respons layanan akun tidak valid.")
        } finally {
            connection.disconnect()
        }
    }

    private fun authenticate(grant: String, payload: JSONObject, expectedId: String? = null) {
        val result = request("token?grant_type=$grant", "POST", payload)
        val account = parseUser(result.getJSONObject("user"))
        if (expectedId != null && account.id != expectedId) throw Failure("Akun berubah. Masuk kembali.")
        access = result.getString("access_token")
        refresh = result.getString("refresh_token")
        expiresAt = System.currentTimeMillis() + result.optLong("expires_in", 3600) * 1000L
        user = account
    }

    fun login(email: String, password: String) {
        authenticate("password", JSONObject().put("email", email).put("password", password))
    }

    /** Access token yang valid; memperbarui lewat refresh token bila hampir kedaluwarsa. */
    private fun token(): String {
        val account = requireNotNull(user)
        if (System.currentTimeMillis() + 60000 >= expiresAt) {
            try {
                authenticate("refresh_token", JSONObject().put("refresh_token", refresh), account.id)
            } catch (failure: Failure) {
                // Refresh ditolak (mis. sesi dicabut) — bersihkan agar UI menampilkan login lagi.
                clearSession()
                throw failure
            }
        }
        return access
    }

    private fun clearSession() {
        user = null
        access = ""
        refresh = ""
        expiresAt = 0L
    }

    fun reload() {
        user = parseUser(request("user", "GET", token = token()))
    }

    fun rename(name: String) {
        val data = JSONObject().put("full_name", name).put("display_name", name)
        user = parseUser(request("user", "PUT", JSONObject().put("data", data), token()))
    }

    fun changePassword(old: String, new: String) {
        val account = requireNotNull(user)
        authenticate("password", JSONObject().put("email", account.email).put("password", old), account.id)
        user = parseUser(request("user", "PUT", JSONObject().put("password", new), token()))
    }

    fun logout() {
        val previous = access
        clearSession()
        runCatching { request("logout?scope=local", "POST", token = previous) }
            .onFailure { throw Failure("Keluar dari perangkat. Pencabutan sesi server belum terkonfirmasi.") }
    }
}
