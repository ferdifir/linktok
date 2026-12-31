package com.ferdifir.linktok

import android.graphics.BitmapFactory
import android.widget.ImageView
import java.net.URL
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

/** Public LinkGo artwork only. Do not forward account credentials or follow redirects. */
object ProfileThumbnail {
    private val pool = Executors.newFixedThreadPool(2)
    private const val LIMIT = 3 * 1024 * 1024

    fun bind(view: ImageView, path: String?) {
        if (path == null || !path.startsWith("https://linkgo.my.id/")) return
        pool.execute {
            val bitmap = runCatching {
                val conn = URL(path).openConnection() as HttpsURLConnection
                try {
                    conn.instanceFollowRedirects = false
                    conn.connectTimeout = 6000
                    conn.readTimeout = 6000
                    if (conn.responseCode != 200 || conn.contentLength > LIMIT) return@execute
                    val bytes = conn.inputStream.use { stream ->
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        while (true) {
                            val n = stream.read(chunk)
                            if (n < 0) break
                            if (buffer.size() + n > LIMIT) return@execute
                            buffer.write(chunk, 0, n)
                        }
                        buffer.toByteArray()
                    }
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    opts.inJustDecodeBounds = false
                    while (maxOf(opts.outHeight, opts.outWidth) / opts.inSampleSize > 384) opts.inSampleSize *= 2
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                } finally {
                    conn.disconnect()
                }
            }.getOrNull() ?: return@execute
            view.post {
                view.clipToOutline = true
                view.scaleType = ImageView.ScaleType.CENTER_CROP
                view.setPadding(0, 0, 0, 0)
                view.setImageBitmap(bitmap)
            }
        }
    }
}
