package com.ferdifir.linktok

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.format.Formatter
import android.util.AtomicFile
import android.widget.ImageView
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors

object SceneCover {
    private val worker = Executors.newSingleThreadExecutor()
    private fun file(context: Context, id: String) = File(context.noBackupFilesDir, "cover-$id.jpg")

    private fun sampled(open: () -> java.io.InputStream?): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > 512) opts.inSampleSize *= 2
        opts.inJustDecodeBounds = false
        return open()?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    fun save(context: Context, id: String, uri: Uri, done: (Boolean) -> Unit) {
        val app = context.applicationContext
        worker.execute {
            val result = runCatching {
                val bitmap = requireNotNull(sampled { app.contentResolver.openInputStream(uri) })
                val target = AtomicFile(file(app, id))
                val out = target.startWrite()
                try {
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out))
                    target.finishWrite(out)
                } catch (e: Exception) {
                    target.failWrite(out)
                    throw e
                }
            }
            android.os.Handler(app.mainLooper).post { done(result.isSuccess) }
        }
    }

    fun bind(view: ImageView, id: String, metadata: (String) -> Unit = {}) {
        val app = view.context.applicationContext
        val token = Any()
        view.tag = token
        view.setImageResource(R.drawable.art_scene)
        worker.execute {
            val root = File(app.filesDir, id)
            val image = runCatching {
                val cover = listOf(file(app, id), File(root, "thumbnail.webp"), File(root, "thumbnail.jpg"),
                    File(root, "thumbnail.png")).firstOrNull { it.isFile }
                cover?.let { sampled { it.inputStream() } }
            }.getOrNull()
            val details = runCatching {
                val main = File(root, SceneStore.MAIN_FILE)
                if (!main.isFile) "Belum ada HTML" else {
                    val date = Instant.ofEpochMilli(main.lastModified()).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID")))
                    val bytes = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                    Formatter.formatShortFileSize(app, bytes) + ", diubah " + date
                }
            }.getOrDefault("")
            view.post {
                if (view.tag === token) {
                    if (image != null) view.setImageBitmap(image)
                    metadata(details)
                }
            }
        }
    }
}
