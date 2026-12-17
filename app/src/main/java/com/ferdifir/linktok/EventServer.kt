package com.ferdifir.linktok

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * Server event lokal untuk aplikasi web/game lain di HP yang sama:
 * WebSocket di /live, halaman tes di / (disajikan dari assets/test.html),
 * dan halaman scene milik user di /scene (disajikan dari [SceneStore]).
 *
 * Sengaja hanya mendengarkan di 127.0.0.1 — satu perangkat dulu, tanpa IP
 * LAN/Wi-Fi/tethering. Ditulis tangan tanpa library (cukup HTTP GET +
 * WebSocket teks) supaya tidak menambah ukuran APK atau dependensi.
 *
 * Port: coba 8080..8089; kalau terpakai pindah ke nomor berikutnya. Alamat
 * yang benar-benar dipakai ditampilkan di layar utama.
 */
class EventServer(
    private val context: Context,
    /** Dipanggil saat halaman tes meminta event palsu (main thread). */
    private val onFake: (String, String) -> Unit,
    /** Dipanggil saat status server/klien berubah. */
    private val onState: () -> Unit,
) {
    companion object {
        const val PORT_START = 8080
        const val PORT_COUNT = 10
        const val PATH_LIVE = "/live"
        private const val WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

        /** Status untuk layar utama (satu proses, jadi cukup companion). */
        @Volatile var running: Boolean = false
            private set
        @Volatile var wsUrl: String = ""
            private set
        @Volatile var clients: Int = 0
            private set
        @Volatile var lastError: String = ""
            private set

        private fun publish(run: Boolean, url: String, count: Int, error: String = "") {
            running = run
            wsUrl = url
            clients = count
            lastError = error
        }
    }

    private var serverSocket: ServerSocket? = null
    private val conns = CopyOnWriteArrayList<Conn>()
    @Volatile private var stopped = false
    private var port = 0

    // Tulis ke socket tidak boleh di main thread (StrictMode melempar
    // NetworkOnMainThreadException). Satu antrean supaya urutan event terjaga.
    private val sender = Executors.newSingleThreadExecutor { r ->
        Thread(r, "linktok-send").apply { isDaemon = true }
    }

    fun start() {
        stopped = false
        bind()
    }

    fun stop() {
        stopped = true
        closeListener()
        closeClients()
        sender.shutdownNow()
        publish(false, "", 0)
        onState()
    }

    private fun bind() {
        closeListener()
        closeClients()
        // Paksa IPv4 127.0.0.1: getLoopbackAddress() bisa mengembalikan ::1
        // di Android, sehingga browser yang membuka 127.0.0.1 ditolak.
        val addr = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
        var bound: ServerSocket? = null
        for (p in PORT_START until PORT_START + PORT_COUNT) {
            try {
                val s = ServerSocket()
                s.bind(InetSocketAddress(addr, p))
                bound = s
                port = p
                break
            } catch (_: Exception) {
                // terpakai — coba port berikutnya
            }
        }
        if (bound == null) {
            publish(false, "", 0, "Port ${PORT_START}–${PORT_START + PORT_COUNT - 1} terpakai semua")
            onState()
            return
        }
        serverSocket = bound
        publish(true, "ws://127.0.0.1:$port$PATH_LIVE", 0)
        onState()
        thread(isDaemon = true, name = "linktok-accept") {
            val ss = bound
            while (!stopped) {
                val socket = try {
                    ss.accept()
                } catch (_: Exception) {
                    break
                }
                thread(isDaemon = true, name = "linktok-conn") { handleSocket(socket) }
            }
        }
    }

    private fun closeListener() {
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun closeClients() {
        for (c in conns) c.close()
        conns.clear()
    }

    // -- broadcast ---------------------------------------------------------

    fun broadcast(json: String) {
        if (conns.isEmpty() || stopped) return
        runCatching {
            sender.execute {
                val dead = ArrayList<Conn>()
                for (c in conns) {
                    if (!c.sendText(json)) dead.add(c)
                }
                if (dead.isNotEmpty()) {
                    conns.removeAll(dead.toSet())
                    updateClients()
                }
            }
        }
    }

    private fun updateClients() {
        publish(serverSocket != null, wsUrl, conns.size)
        onState()
    }

    // -- satu koneksi (HTTP atau WebSocket) --------------------------------

    private fun handleSocket(socket: Socket) {
        try {
            socket.soTimeout = 10_000
            val input = BufferedInputStream(socket.getInputStream())
            val out = socket.getOutputStream()
            val head = readHead(input) ?: return
            val lines = head.split("\r\n")
            if (lines.isEmpty()) return
            val parts = lines[0].split(" ")
            if (parts.size < 2) return
            val rawTarget = parts[1]
            val path = rawTarget.substringBefore("?").ifBlank { "/" }
            val headers = HashMap<String, String>()
            for (i in 1 until lines.size) {
                val idx = lines[i].indexOf(':')
                if (idx > 0) headers[lines[i].substring(0, idx).trim().lowercase()] = lines[i].substring(idx + 1).trim()
            }
            val upgrade = headers["upgrade"]?.lowercase().orEmpty()
            if (upgrade.contains("websocket") && path == PATH_LIVE) {
                val key = headers["sec-websocket-key"]
                if (key.isNullOrBlank()) {
                    writeHttp(out, 400, "Bad Request", "text/plain", "Bad Request")
                    return
                }
                val accept = Base64.encodeToString(
                    MessageDigest.getInstance("SHA-1").digest((key + WS_GUID).toByteArray()),
                    Base64.NO_WRAP,
                )
                out.write(
                    ("HTTP/1.1 101 Switching Protocols\r\n" +
                        "Upgrade: websocket\r\n" +
                        "Connection: Upgrade\r\n" +
                        "Sec-WebSocket-Accept: $accept\r\n\r\n").toByteArray()
                )
                out.flush()
                socket.soTimeout = 0
                val conn = Conn(socket, out)
                conns.add(conn)
                updateClients()
                readWsLoop(conn, input)
                conns.remove(conn)
                conn.close()
                updateClients()
                return
            }

            socket.soTimeout = 5_000
            if (path == "/" || path == "/index.html") {
                val html = runCatching { context.assets.open("test.html").use { it.readBytes() } }
                    .getOrNull()
                if (html != null) {
                    writeHttp(out, 200, "OK", "text/html; charset=utf-8", html)
                } else {
                    writeHttp(out, 500, "Internal Server Error", "text/plain", "test.html tidak ada")
                }
            } else if (path == "/scene") {
                // URL tanpa slash penutup: browser menganggap "scene" sebagai
                // berkas, sehingga href relatif (style.css, app.js) di-resolve
                // ke akar (/style.css). Redirect ke /scene/ supaya relatif
                // di-resolve ke /scene/ (RFC 3986 §5.2).
                val q = rawTarget.substringAfter('?', "").let { if (it.isEmpty()) "" else "?$it" }
                writeRedirect(out, "/scene/$q")
            } else if (path == "/scene/" || path == "/scene/index.html") {
                when {
                    !SceneStore.exists(context) -> writeHttp(
                        out,
                        404,
                        "Not Found",
                        "text/plain; charset=utf-8",
                        "Belum ada halaman scene. Pilih file HTML di aplikasi linktok.",
                    )
                    else -> serveScene(out, SceneStore.file(context))
                }
            } else if (path.startsWith("/scene/")) {
                if (!SceneStore.exists(context)) {
                    writeHttp(
                        out,
                        404,
                        "Not Found",
                        "text/plain; charset=utf-8",
                        "Belum ada halaman scene. Pilih file HTML di aplikasi linktok.",
                    )
                    return
                }
                // Berkas pendamping: /scene/bg.png, /scene/assets/sprite.png, …
                val rel = path.removePrefix("/scene/")
                val target = safeSceneFile(SceneStore.dir(context), rel)
                if (target == null) {
                    writeHttp(out, 403, "Forbidden", "text/plain; charset=utf-8", "Path tidak diizinkan")
                } else if (!target.isFile) {
                    writeHttp(out, 404, "Not Found", "text/plain; charset=utf-8", "Berkas tidak ada: $rel")
                } else {
                    serveScene(out, target)
                }
            } else if (path == "/favicon.ico") {
                writeHttp(out, 204, "No Content", "text/plain", ByteArray(0))
            } else {
                writeHttp(out, 404, "Not Found", "text/plain", "Buka / untuk halaman tes, /scene untuk halaman scene, atau /live untuk WebSocket.")
            }
        } catch (_: Exception) {
            // koneksi putus / data ngawur — abaikan
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun readHead(input: InputStream): String? {
        val buf = ByteArrayOutputStream()
        var last4 = 0
        while (buf.size() < 8192) {
            val b = input.read()
            if (b < 0) break
            buf.write(b)
            last4 = (last4 shl 8) or b
            if (last4 == 0x0D0A0D0A) return buf.toString("ISO-8859-1")
        }
        return if (buf.size() > 0) buf.toString("ISO-8859-1") else null
    }

    private fun writeHttp(out: OutputStream, code: Int, reason: String, type: String, body: ByteArray) {
        val header = "HTTP/1.1 $code $reason\r\n" +
            "Content-Type: $type\r\n" +
            "Content-Length: ${body.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            "Connection: close\r\n\r\n"
        out.write(header.toByteArray())
        out.write(body)
        out.flush()
    }

    private fun writeHttp(out: OutputStream, code: Int, reason: String, type: String, body: String) =
        writeHttp(out, code, reason, type, body.toByteArray())

    private fun writeRedirect(out: OutputStream, location: String) {
        val header = "HTTP/1.1 301 Moved Permanently\r\n" +
            "Location: $location\r\n" +
            "Content-Length: 0\r\n" +
            "Cache-Control: no-store\r\n" +
            "Connection: close\r\n\r\n"
        out.write(header.toByteArray())
        out.flush()
    }

    // -- halaman scene + berkas pendamping ---------------------------------

    /**
     * Baca [target] dan kirim dengan Content-Type sesuai ekstensi. HTML/teks
     * dilayani `no-store` (biar edit di HP langsung terlihat); gambar/aset
     * lain boleh di-cache browser.
     */
    private fun serveScene(out: OutputStream, target: File) {
        val bytes = runCatching { target.readBytes() }.getOrNull()
        if (bytes == null) {
            writeHttp(out, 500, "Internal Server Error", "text/plain; charset=utf-8", "Berkas tidak bisa dibaca")
            return
        }
        val mime = mimeType(target.name)
        val cache = if (mime.startsWith("text/html") || mime.startsWith("text/css") ||
            mime.startsWith("application/javascript") || mime.startsWith("application/json")
        ) "no-store" else "max-age=300"
        val header = "HTTP/1.1 200 OK\r\n" +
            "Content-Type: $mime\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Cache-Control: $cache\r\n" +
            "Connection: close\r\n\r\n"
        out.write(header.toByteArray())
        out.write(bytes)
        out.flush()
    }

    /** Path relatif → file di dalam folder scene, atau null kalau keluar folder. */
    private fun safeSceneFile(root: File, rel: String): File? {
        var decoded = rel
        try {
            decoded = URLDecoder.decode(rel, "UTF-8")
        } catch (_: Exception) {
            // biarkan apa adanya
        }
        if (decoded.isEmpty() || decoded.startsWith("/") || decoded.contains('\u0000')) return null
        val parts = decoded.replace('\\', '/').split('/').filter { it.isNotEmpty() }
        if (parts.any { it == ".." || it == "." }) return null
        val file = File(root, parts.joinToString("/"))
        return try {
            val rootPath = root.canonicalPath + File.separator
            if (file.canonicalPath.startsWith(rootPath)) file else null
        } catch (_: Exception) {
            null
        }
    }

    private fun mimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js", "mjs" -> "application/javascript; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "ico" -> "image/x-icon"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "ogg" -> "audio/ogg"
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        "txt", "md" -> "text/plain; charset=utf-8"
        "wasm" -> "application/wasm"
        else -> "application/octet-stream"
    }

    // -- WebSocket frames --------------------------------------------------

    private inner class Conn(val socket: Socket, private val out: OutputStream) {
        @Volatile private var closed = false

        fun sendText(text: String): Boolean {
            if (closed) return false
            return sendFrame(0x1, text.toByteArray(Charsets.UTF_8))
        }

        fun sendFrame(opcode: Int, payload: ByteArray): Boolean = synchronized(out) {
            if (closed) return false
            try {
                val head = ByteArrayOutputStream()
                head.write(0x80 or (opcode and 0x0f))
                when {
                    payload.size < 126 -> head.write(payload.size)
                    payload.size < 65536 -> {
                        head.write(126)
                        head.write((payload.size shr 8) and 0xff)
                        head.write(payload.size and 0xff)
                    }
                    else -> {
                        head.write(127)
                        for (i in 7 downTo 0) head.write(((payload.size.toLong() shr (8 * i)) and 0xff).toInt())
                    }
                }
                out.write(head.toByteArray())
                out.write(payload)
                out.flush()
                true
            } catch (_: Exception) {
                closed = true
                false
            }
        }

        fun close() {
            if (closed) return
            runCatching { sendFrame(0x8, ByteArray(0)) }
            closed = true
            runCatching { socket.close() }
        }
    }

    private fun readWsLoop(conn: Conn, input: InputStream) {
        while (!stopped) {
            val b0 = input.read()
            if (b0 < 0) break
            val b1 = input.read()
            if (b1 < 0) break
            val opcode = b0 and 0x0f
            val masked = (b1 and 0x80) != 0
            var len = b1 and 0x7f
            if (len == 126) {
                len = (input.read().also { if (it < 0) return } shl 8) or input.read().also { if (it < 0) return }
            } else if (len == 127) {
                var l = 0L
                for (i in 0 until 8) l = (l shl 8) or input.read().also { if (it < 0) return }.toLong()
                if (l < 0 || l > 65536) break
                len = l.toInt()
            }
            if (len < 0 || len > 65536) break
            val mask = if (masked) ByteArray(4) { input.read().toByte() } else null
            val payload = ByteArray(len)
            var off = 0
            while (off < len) {
                val n = input.read(payload, off, len - off)
                if (n < 0) return
                off += n
            }
            if (mask != null) {
                for (i in 0 until len) payload[i] = (payload[i].toInt() xor mask[i and 3].toInt()).toByte()
            }
            when (opcode) {
                0x8 -> break // close
                0x9 -> conn.sendFrame(0xA, payload) // ping -> pong
                0x1 -> handleClientText(String(payload, Charsets.UTF_8))
                else -> { /* ping/pong/binary/fragmen: abaikan */ }
            }
        }
    }

    private fun handleClientText(text: String) {
        val o = try {
            JSONObject(text)
        } catch (_: Exception) {
            return
        }
        if (o.optString("action") == "test") {
            val type = o.optString("type")
            if (type.isNotBlank()) onFake(type, o.optString("message"))
        }
    }
}
