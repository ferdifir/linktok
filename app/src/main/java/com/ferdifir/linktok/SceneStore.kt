package com.ferdifir.linktok

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * Halaman scene milik user: satu file HTML utama + berkas pendamping (CSS, JS,
 * gambar, suara, …) di folder yang sama. Semua disalin ke penyimpanan internal
 * app supaya bisa disajikan [EventServer] di /scene tanpa izin storage dan
 * tanpa Termux.
 *
 * File HTML utama selalu disimpan sebagai `index.html`; file lain memakai nama
 * aslinya (dibersihkan) supaya `<img src="bg.png">` / `fetch('data.json')`
 * bekerja tanpa diubah. Berkas pendamping bisa berupa file tunggal maupun
 * seluruh isi folder (subfolder dipertahankan).
 */
object SceneStore {
    private const val KEY_NAME = "scene_name"
    private const val DIR = "scene"
    const val MAIN_FILE = "index.html"
    private const val FILE = MAIN_FILE
    private const val MAX_BYTES = 5L * 1024 * 1024
    const val MAX_TEXT_BYTES = MAX_BYTES

    private fun library(context: Context) = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    fun active(context: Context) = library(context).getString("active", DIR) ?: DIR
    fun projects(context: Context) = (library(context).getStringSet("ids", emptySet()).orEmpty() + DIR)
        .sorted().associateWith { id ->
            context.getSharedPreferences(id + "_store", Context.MODE_PRIVATE)
                .getString("project_title", null) ?: context.getSharedPreferences(id + "_store", Context.MODE_PRIVATE)
                .getString(KEY_NAME, null) ?: if (id == DIR) "Scene utama" else "Scene baru"
        }

    fun select(context: Context, id: String) {
        require(id in projects(context))
        library(context).edit().putString("active", id).apply()
    }

    fun create(context: Context, name: String) {
        val id = "scene_" + java.util.UUID.randomUUID()
        context.getSharedPreferences(id + "_store", Context.MODE_PRIVATE).edit()
            .putString("project_title", name).apply()
        library(context).edit().putStringSet("ids", projects(context).keys + id)
            .putString("active", id).apply()
    }

    /** File HTML utama. */
    fun file(context: Context): File = File(dir(context), FILE)

    /** Folder akar yang disajikan di /scene (index.html + aset pendamping). */
    fun dir(context: Context): File = File(context.filesDir, active(context))

    fun exists(context: Context): Boolean = file(context).let { it.isFile && it.length() > 0 }

    fun displayName(context: Context): String =
        context.getSharedPreferences(active(context) + "_store", Context.MODE_PRIVATE)
            .getString(KEY_NAME, "")
            .orEmpty()
            .ifBlank { "index.html" }

    /** Jumlah berkas pendamping (tidak termasuk index.html). */
    fun assetCount(context: Context): Int {
        val root = dir(context)
        if (!root.isDirectory) return 0
        return root.walkTopDown().count { it.isFile && it.name != FILE }
    }

    /**
     * Simpan file HTML utama. Bila nama aslinya `index.html`, semua aset
     * pendamping ikut dihapus karena dianggap satu set baru.
     */
    fun saveHtml(context: Context, uri: Uri): Result<String> = runCatching {
        val name = queryDisplayName(context, uri) ?: "index.html"
        val root = dir(context).apply { mkdirs() }
        val dest = File(root, FILE)
        val tmp = File(root, "$FILE.tmp")
        copyTo(context, uri, tmp)
        if (tmp.length() == 0L) {
            tmp.delete()
            error("File kosong")
        }
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        if (name.equals(FILE, ignoreCase = true)) clearAssets(context)
        context.getSharedPreferences(active(context) + "_store", Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NAME, name)
            .apply()
        name
    }

    /**
     * Simpan satu berkas pendamping apa adanya (nama dari DISPLAY_NAME).
     * Mengembalikan nama relatif yang tersimpan, mis. `assets/bg.png`.
     */
    fun saveAsset(context: Context, uri: Uri): Result<String> = runCatching {
        val raw = queryDisplayName(context, uri) ?: error("Nama file tidak terbaca")
        val rel = safeRelative(raw) ?: error("Nama file tidak didukung")
        if (rel.equals(FILE, ignoreCase = true)) {
            // Berkas bernama index.html = HTML utama.
            return@runCatching saveHtml(context, uri).getOrThrow()
        }
        val root = dir(context).apply { mkdirs() }
        val dest = File(root, rel)
        val tmp = File(dest.parentFile, ".${dest.name}.tmp")
        copyTo(context, uri, tmp)
        if (tmp.length() == 0L) {
            tmp.delete()
            error("File kosong")
        }
        dest.parentFile?.mkdirs()
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        rel
    }

    /**
     * Simpan seluruh isi sebuah folder dokumen (dipilih lewat SAF) sebagai
     * aset pendamping. Struktur subfolder dipertahankan; `index.html` di akar
     * folder diabaikan supaya tidak menimpa HTML utama.
     */
    fun importTree(context: Context, treeUri: Uri): Result<Int> = runCatching {
        val root = dir(context).apply { mkdirs() }
        var count = 0
        forEachTreeFile(context, treeUri) { rel, uri ->
            if (!rel.equals(FILE, ignoreCase = true)) {
                val clean = safeRelative(rel) ?: return@forEachTreeFile
                val dest = File(root, clean)
                dest.parentFile?.mkdirs()
                copyTo(context, uri, dest)
                count++
            }
        }
        count
    }

    fun clear(context: Context) {
        dir(context).deleteRecursively()
        context.getSharedPreferences(active(context) + "_store", Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_NAME)
            .apply()
    }

    // -- berkas untuk editor kode -------------------------------------------

    /** Daftar semua berkas relatif di folder scene (termasuk `index.html`). */
    fun listFiles(context: Context): List<String> {
        val root = dir(context)
        if (!root.isDirectory) return emptyList()
        return root.walkTopDown()
            .filter { f ->
                f.isFile && f.name != "$FILE.tmp" &&
                    !(f.name.startsWith(".") && f.name.endsWith(".tmp"))
            }
            .map { it.relativeTo(root).path.replace(File.separatorChar, '/') }
            .sortedWith(compareBy<String> { if (it == FILE) 0 else 1 }.thenBy { it.lowercase() })
            .toList()
    }

    /** Nama relatif yang aman untuk berkas scene; null bila tidak valid. */
    fun normalizeRelative(raw: String): String? {
        val path = raw.trim().replace('\\', '/')
        if (path.isEmpty() || path.startsWith("/") || path.contains('\u0000')) return null
        val parts = path.split('/')
        if (parts.any { part ->
                part.isEmpty() || part == "." || part == ".." || part.length > 255 ||
                    part.any { it.code < 0x20 }
            }
        ) return null
        return parts.joinToString("/")
    }

    fun isHtmlFile(rel: String): Boolean {
        val lower = rel.substringAfterLast('/').lowercase()
        return lower.endsWith(".html") || lower.endsWith(".htm")
    }

    /** Baca berkas teks UTF-8 (maks 5 MB); berkas biner ditolak. */
    fun readText(context: Context, rel: String): Result<String> = runCatching {
        val file = resolveFile(context, rel)
        if (!file.isFile) error("File tidak ditemukan")
        if (file.length() > MAX_BYTES) error("File terlalu besar (maks 5 MB)")
        val bytes = file.readBytes()
        if (bytes.size > MAX_BYTES) error("File terlalu besar (maks 5 MB)")
        decodeUtf8(bytes) ?: error("File bukan teks UTF-8")
    }

    /** Tulis berkas teks secara atomik (maks 5 MB, UTF-8). */
    fun writeText(context: Context, rel: String, text: String): Result<Unit> = runCatching {
        val clean = normalizeRelative(rel) ?: error("Nama file tidak valid")
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_BYTES) error("File terlalu besar (maks 5 MB)")
        val file = resolveFile(context, clean)
        writeAtomic(file, bytes)
        if (clean == FILE) ensureMainName(context)
    }

    /** Buat berkas kosong baru; gagal bila nama sudah dipakai. */
    fun createFile(context: Context, rel: String): Result<String> = runCatching {
        val clean = normalizeRelative(rel) ?: error("Nama file tidak valid")
        val file = resolveFile(context, clean)
        if (file.exists()) error("File sudah ada")
        writeAtomic(file, ByteArray(0))
        if (clean == FILE) ensureMainName(context)
        clean
    }

    /**
     * Ganti nama berkas. Untuk halaman utama (`index.html`), hanya nama
     * tampilannya yang berubah; berkas fisiknya tetap `index.html`.
     */
    fun renameFile(context: Context, rel: String, newRel: String): Result<String> = runCatching {
        val fromClean = normalizeRelative(rel) ?: error("Nama file tidak valid")
        val toClean = normalizeRelative(newRel) ?: error("Nama baru tidak valid")
        if (fromClean == FILE) {
            val name = toClean.substringAfterLast('/')
            context.getSharedPreferences(active(context) + "_store", Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_NAME, name)
                .apply()
            return@runCatching FILE
        }
        if (fromClean == toClean) return@runCatching fromClean
        if (toClean == FILE) error("Nama index.html khusus untuk halaman utama")
        val from = resolveFile(context, fromClean)
        if (!from.isFile) error("File tidak ditemukan")
        val to = resolveFile(context, toClean)
        if (to.exists()) error("Nama sudah dipakai")
        to.parentFile?.mkdirs()
        if (!from.renameTo(to)) {
            from.copyTo(to, overwrite = false)
            from.delete()
        }
        toClean
    }

    /** Hapus satu berkas pendamping (halaman utama tidak bisa dihapus di sini). */
    fun deleteFile(context: Context, rel: String): Result<Unit> = runCatching {
        val clean = normalizeRelative(rel) ?: error("Nama file tidak valid")
        if (clean == FILE) error("Halaman utama tidak bisa dihapus dari editor")
        val file = resolveFile(context, clean)
        if (!file.exists()) return@runCatching
        if (!file.deleteRecursively()) error("Gagal menghapus file")
        pruneEmptyParents(context, file.parentFile)
    }

    /**
     * Jadikan berkas `.html`/`.htm` sebagai halaman utama: isinya dipindah ke
     * `index.html`, nama aslinya disimpan untuk tampilan, berkas asal dihapus.
     */
    fun setMain(context: Context, rel: String): Result<String> = runCatching {
        val clean = normalizeRelative(rel) ?: error("Nama file tidak valid")
        if (clean == FILE) return@runCatching displayName(context)
        if (!isHtmlFile(clean)) error("Hanya file .html atau .htm yang bisa dijadikan halaman utama")
        val src = resolveFile(context, clean)
        if (!src.isFile) error("File tidak ditemukan")
        if (src.length() == 0L) error("File kosong")
        if (src.length() > MAX_BYTES) error("File terlalu besar (maks 5 MB)")
        val bytes = src.readBytes()
        writeAtomic(File(dir(context).apply { mkdirs() }, FILE), bytes)
        val name = clean.substringAfterLast('/')
        context.getSharedPreferences(active(context) + "_store", Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NAME, name)
            .apply()
        val parent = src.parentFile
        src.delete()
        pruneEmptyParents(context, parent)
        name
    }

    /** Hapus semua aset pendamping, HTML utama tetap. */
    fun clearAssets(context: Context) {
        val root = dir(context)
        if (!root.isDirectory) return
        for (f in root.listFiles().orEmpty()) {
            if (f.name == FILE) continue
            f.deleteRecursively()
        }
    }

    // -- internal ----------------------------------------------------------

    private fun resolveFile(context: Context, rel: String): File {
        val clean = normalizeRelative(rel) ?: error("Nama file tidak valid")
        val root = dir(context).canonicalFile
        val target = File(root, clean).canonicalFile
        if (target.path != root.path &&
            !target.path.startsWith(root.path + File.separator)
        ) error("Nama file tidak valid")
        return target
    }

    private fun ensureMainName(context: Context) {
        val prefs = context.getSharedPreferences(active(context) + "_store", Context.MODE_PRIVATE)
        if (prefs.getString(KEY_NAME, "").isNullOrBlank()) {
            prefs.edit().putString(KEY_NAME, FILE).apply()
        }
    }

    private fun writeAtomic(file: File, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, ".${file.name}.tmp")
        FileOutputStream(tmp).use { it.write(bytes) }
        if (file.exists()) file.delete()
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    private fun decodeUtf8(bytes: ByteArray): String? {
        val probe = minOf(bytes.size, 8192)
        var control = 0
        for (i in 0 until probe) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return null
            if (b < 0x09 || (b in 0x0E..0x1F)) control++
        }
        if (probe > 0 && control * 10 > probe) return null
        return runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
    }

    private fun pruneEmptyParents(context: Context, parent: File?) {
        val root = runCatching { dir(context).canonicalFile }.getOrNull() ?: return
        var current = runCatching { parent?.canonicalFile }.getOrNull()
        while (current != null && current.path.startsWith(root.path + File.separator)) {
            val children = current.list()
            if (children != null && children.isEmpty() && current.delete()) {
                current = current.parentFile?.let { runCatching { it.canonicalFile }.getOrNull() }
            } else {
                break
            }
        }
    }

    private fun copyTo(context: Context, uri: Uri, dest: File) {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("File tidak bisa dibaca")
        input.use { ins ->
            FileOutputStream(dest).use { out ->
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_BYTES) error("File terlalu besar (maks 5 MB)")
                    out.write(buf, 0, n)
                }
            }
        }
    }

    /**
     * Bersihkan nama berkas dari URI supaya aman jadi path relatif:
     * buang akar path, tolak `..`, samakan pemisah jadi `/`.
     */
    private fun safeRelative(name: String): String? {
        val parts = name.replace('\\', '/').split('/')
            .filter { it.isNotBlank() && it != "." && it != ".." }
        if (parts.isEmpty()) return null
        // Kalau URI membawa path absolut (mis. "Download/scene/bg.png"),
        // simpan bagian setelah komponen terakhir yang dikenal.
        val tail = parts.dropWhile { it.contains(':') || it.length > 64 }
        val clean = (if (tail.isEmpty()) parts else tail).joinToString("/")
        if (clean.isBlank() || clean.contains('\u0000')) return null
        return clean
    }

    /** Telusuri DocumentTree (DocumentsContract) dan panggil [onFile] per berkas. */
    private fun forEachTreeFile(context: Context, treeUri: Uri, onFile: (String, Uri) -> Unit) {
        val resolver = context.contentResolver
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDoc = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        walk(resolver, treeUri, rootDoc, "", onFile)
    }

    private fun walk(
        resolver: android.content.ContentResolver,
        treeUri: Uri,
        docUri: Uri,
        prefix: String,
        onFile: (String, Uri) -> Unit,
    ) {
        val children = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                DocumentsContract.getDocumentId(docUri),
            )
        }.getOrNull() ?: return
        val cursor = runCatching {
            resolver.query(
                children,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                ),
                null, null, null,
            )
        }.getOrNull() ?: return
        cursor.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val mime = c.getString(2).orEmpty()
                val rel = if (prefix.isEmpty()) name else "$prefix/$name"
                val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    walk(resolver, treeUri, childUri, rel, onFile)
                } else {
                    onFile(rel, childUri)
                }
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
}
