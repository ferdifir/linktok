package com.ferdifir.linktok

/**
 * Aturan komentar yang boleh menjadi popup. Bekerja pada teks mentah supaya
 * komentar biasa maupun komentar berformat bisa diatur dengan cara yang sama.
 */
object CommentMatcher {
    const val MODE_CONTAINS = "contains"
    const val MODE_EXACT = "exact"
    const val MODE_STARTS = "starts"
    const val MODE_REGEX = "regex"

    val MODES = listOf(MODE_CONTAINS, MODE_EXACT, MODE_STARTS, MODE_REGEX)

    /** Satu pola per baris; baris kosong diabaikan. */
    fun patterns(raw: String): List<String> =
        raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

    /**
     * Daftar pola kosong berarti semua komentar lolos. Mode tak dikenal
     * diperlakukan seperti "mengandung".
     */
    fun matches(mode: String, rawPatterns: String, message: String): Boolean {
        val list = patterns(rawPatterns)
        if (list.isEmpty()) return true
        return when (mode) {
            MODE_EXACT -> {
                val text = message.trim()
                list.any { text.equals(it, ignoreCase = true) }
            }
            MODE_STARTS -> {
                val text = message.trimStart()
                list.any { text.startsWith(it, ignoreCase = true) }
            }
            MODE_REGEX -> list.any { p ->
                runCatching { Regex(p, RegexOption.IGNORE_CASE).containsMatchIn(message) }
                    .getOrDefault(false)
            }
            else -> list.any { message.contains(it, ignoreCase = true) }
        }
    }

    /** Pola regex pertama yang tidak valid, atau null kalau semuanya aman. */
    fun firstInvalidRegex(rawPatterns: String): String? =
        patterns(rawPatterns).firstOrNull { p ->
            runCatching { Regex(p) }.isFailure
        }
}
