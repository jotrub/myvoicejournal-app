package com.myvoicejournal.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class JournalEntry(
    val id: Long,
    val timestampMs: Long,
    val text: String,
    val language: String?
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("timestamp", timestampMs)
        .put("text", text)
        .put("language", language ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject): JournalEntry = JournalEntry(
            id = o.getLong("id"),
            timestampMs = o.getLong("timestamp"),
            text = o.optString("text", ""),
            language = if (o.isNull("language")) null else o.optString("language")
        )

        fun formatTimestamp(ms: Long): String =
            SimpleDateFormat("EEE, d MMM yyyy HH:mm", Locale.getDefault()).format(Date(ms))
    }
}

class JournalStore(private val file: File) {

    @Volatile
    private var entries: MutableList<JournalEntry> = load()

    @Synchronized
    private fun load(): MutableList<JournalEntry> {
        if (!file.exists()) return mutableListOf()
        return try {
            val array = JSONArray(file.readText())
            (0 until array.length())
                .map { JournalEntry.fromJson(array.getJSONObject(it)) }
                .sortedByDescending { it.timestampMs }
                .toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    fun all(): List<JournalEntry> = entries.toList()

    @Synchronized
    fun add(text: String, language: String?): JournalEntry {
        val entry = JournalEntry(
            id = System.currentTimeMillis(),
            timestampMs = System.currentTimeMillis(),
            text = text,
            language = language
        )
        entries.add(0, entry)
        persist()
        return entry
    }

    @Synchronized
    fun remove(id: Long) {
        entries.removeAll { it.id == id }
        persist()
    }

    @Synchronized
    fun exportText(): String {
        val newestFirst = entries.sortedByDescending { it.timestampMs }
        return newestFirst.joinToString("\n\n") { e ->
            "${JournalEntry.formatTimestamp(e.timestampMs)}\n${e.text}"
        } + "\n"
    }

    @Synchronized
    private fun persist() {
        val array = JSONArray()
        entries.forEach { array.put(it.toJson()) }
        file.writeText(array.toString())
    }
}
