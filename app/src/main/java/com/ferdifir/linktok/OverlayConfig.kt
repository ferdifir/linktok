package com.ferdifir.linktok

import android.content.Context

/**
 * Pengaturan overlay + alert pack.
 *
 * "Alert pack" = kumpulan template untuk tiap jenis event (follow, gift, like,
 * komentar, share, join, room). Komentar punya aturan cocok tambahan supaya
 * hanya komentar pilihan yang menjadi popup. Semua template bisa diubah user
 * di app lalu disimpan; tidak perlu rekompilasi.
 *
 * Disimpan sebagai key=value sederhana di SharedPreferences (bukan JSON) supaya
 * editornya sederhana dan tidak butuh parser tambahan.
 */
data class OverlayConfig(
    // -- posisi & ukuran window popup --
    // Titik tengah popup relatif layar: 0..1 (0.5 = tengah). Dipisah untuk
    // portrait dan landscape supaya pratinjau di layar pengaturan sama
    // persis dengan yang tampil saat game portrait/landscape.
    val posX: Float = 0.5f,
    val posY: Float = 0.14f,
    val posXLandscape: Float = 0.5f,
    val posYLandscape: Float = 0.14f,
    // 0.5 .. 2.0 — mengalikan semua ukuran teks/padding popup
    val scale: Float = 1.0f,
    // maksimum lebar popup (px layar; 0 = 360dp)
    val maxWidthDp: Int = 280,
    // berapa lama popup tampil (ms)
    val durationMs: Long = 3500L,
    // isi alert pack per jenis event
    val enabled: Map<String, Boolean> = defaultEnabled(),
    val icons: Map<String, String> = defaultIcons(),
    val titles: Map<String, String> = defaultTitles(),
    // bunyi: 0 mati, 1 beep, 2 alert, 3 like
    val tone: Int = 1,
    val glow: Boolean = false,
    // suara TTS untuk follow/gift
    val speak: Boolean = true,
    // Like di TikTok datang per gelombang kecil (1-5 like). Supaya chat tidak
    // dibanjiri popup, popup baru muncul setelah tiap N like — dihitung per
    // gelombang. 1 = setiap gelombang.
    val likeThreshold: Int = 10,
    // Komentar di-notice hanya kalau cocok dengan mode + daftar pola. Pola
    // kosong berarti semua komentar lolos (selama saklar comment aktif).
    val commentMode: String = CommentMatcher.MODE_CONTAINS,
    val commentPatterns: String = "",
) {
    companion object {
        /** Urutan tampil di UI pengaturan -> juga urutan key di prefs. */
        val KINDS = listOf(
            "follow" to "Follow",
            "gift" to "Gift",
            "donation" to "Donasi",
            "like" to "Like",
            "comment" to "Komentar",
            "share" to "Share",
            "join" to "Join",
            "room" to "Jumlah penonton",
        )

        fun defaultEnabled(): Map<String, Boolean> = mapOf(
            "follow" to true,
            // Gift sengaja mati bawaan: di live ramai popup gift membanjiri layar
            // (dan TTS). User bisa menyalakannya di layar Alert pack.
            "gift" to false,
            "donation" to true,
            "like" to true,
            // Komentar ramai; user menyalakannya sendiri kalau mau ada popup.
            "comment" to false,
            "share" to true,
            "join" to false,
            "room" to false,
        )

        fun defaultIcons(): Map<String, String> = mapOf(
            "follow" to "🎉",
            "gift" to "🎁",
            "donation" to "💝",
            "like" to "❤️",
            "comment" to "💬",
            "share" to "📣",
            "join" to "👋",
            "room" to "👀",
        )

        fun defaultTitles(): Map<String, String> = mapOf(
            "follow" to "Follow baru!",
            "gift" to "Gift",
            "donation" to "Donasi",
            "like" to "like",
            "comment" to "Komentar",
            "share" to "Dibagikan",
            "join" to "Join",
            "room" to "Penonton",
        )

        fun default(): OverlayConfig = OverlayConfig()

        fun load(context: Context): OverlayConfig {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

            fun mapStr(prefix: String, fallback: Map<String, String>): Map<String, String> {
                val out = LinkedHashMap<String, String>()
                for ((k, v) in fallback) {
                    out[k] = p.getString(prefix + k, v) ?: v
                }
                return out
            }

            fun mapBool(prefix: String, fallback: Map<String, Boolean>): Map<String, Boolean> {
                val out = LinkedHashMap<String, Boolean>()
                for ((k, v) in fallback) {
                    out[k] = p.getBoolean(prefix + k, v)
                }
                return out
            }

            // Setelan lama (anchor + margin px) dimigrasikan sekali ke posisi
            // persen. pos_x/pos_y yang sudah ada selalu dipakai lebih dulu.
            val legacyH = context.resources.displayMetrics.heightPixels.coerceAtLeast(1)
            val legacyPosY = when (p.getString("anchor", "top")) {
                "bottom" -> 1f - p.getInt("margin_y", 160) / legacyH.toFloat()
                "center" -> 0.5f
                else -> p.getInt("margin_y", 160) / legacyH.toFloat()
            }.coerceIn(0.05f, 0.95f)

            val posX = p.getFloat("pos_x", 0.5f).coerceIn(0f, 1f)
            val posY = p.getFloat("pos_y", legacyPosY).coerceIn(0f, 1f)
            return OverlayConfig(
                posX = posX,
                posY = posY,
                // Belum pernah diatur di landscape -> ikuti posisi portrait
                // (perilaku lama) sampai user menggesernya sendiri.
                posXLandscape = p.getFloat("pos_x_landscape", posX).coerceIn(0f, 1f),
                posYLandscape = p.getFloat("pos_y_landscape", posY).coerceIn(0f, 1f),
                scale = p.getFloat("scale", 1.0f),
                maxWidthDp = p.getInt("max_width_dp", 280),
                durationMs = p.getLong("duration_ms", 3500L),
                enabled = mapBool("on_", defaultEnabled()),
                icons = mapStr("icon_", defaultIcons()),
                titles = mapStr("title_", defaultTitles()),
                tone = p.getInt("tone", 1),
                glow = p.getBoolean("glow", false),
                speak = p.getBoolean("speak", true),
                likeThreshold = p.getInt("like_threshold", 10),
                commentMode = p.getString("comment_mode", CommentMatcher.MODE_CONTAINS)
                    ?: CommentMatcher.MODE_CONTAINS,
                commentPatterns = p.getString("comment_patterns", "") ?: "",
            )
        }

        fun save(context: Context, cfg: OverlayConfig) {
            val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            e.putFloat("pos_x", cfg.posX.coerceIn(0f, 1f))
            e.putFloat("pos_y", cfg.posY.coerceIn(0f, 1f))
            e.putFloat("pos_x_landscape", cfg.posXLandscape.coerceIn(0f, 1f))
            e.putFloat("pos_y_landscape", cfg.posYLandscape.coerceIn(0f, 1f))
            e.remove("anchor")
            e.remove("margin_x")
            e.remove("margin_y")
            e.putFloat("scale", cfg.scale)
            e.putInt("max_width_dp", cfg.maxWidthDp)
            e.putLong("duration_ms", cfg.durationMs)
            e.putInt("tone", cfg.tone)
            e.putBoolean("glow", cfg.glow)
            e.putBoolean("speak", cfg.speak)
            e.putInt("like_threshold", cfg.likeThreshold)
            e.putString("comment_mode", cfg.commentMode)
            e.putString("comment_patterns", cfg.commentPatterns)
            for ((k, v) in cfg.enabled) e.putBoolean("on_$k", v)
            for ((k, v) in cfg.icons) e.putString("icon_$k", v)
            for ((k, v) in cfg.titles) e.putString("title_$k", v)
            e.apply()
        }

        private const val PREFS = "overlay_config"
    }
}
