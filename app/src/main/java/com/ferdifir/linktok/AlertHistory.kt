package com.ferdifir.linktok

import android.content.Context
import org.json.JSONArray
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Only store the alert category and time. Never persist viewer messages. */
object AlertHistory {
    private val format = DateTimeFormatter.ofPattern("dd/MM HH.mm")

    fun read(context: Context): List<String> {
        val raw = context.getSharedPreferences("alerts_recent", 0).getString("items", "[]")
        val items = JSONArray(raw ?: "[]")
        return List(items.length()) { items.getString(it) }
    }

    fun add(context: Context, category: String) {
        val entry = LocalDateTime.now().format(format) + "   ·   " + category
        val items = listOf(entry) + read(context).take(19)
        context.getSharedPreferences("alerts_recent", 0).edit()
            .putString("items", JSONArray(items).toString()).apply()
    }
}
