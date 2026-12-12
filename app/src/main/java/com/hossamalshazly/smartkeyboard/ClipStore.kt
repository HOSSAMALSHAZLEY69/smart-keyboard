package com.hossamalshazly.smartkeyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Clipboard history. Everything is encrypted at rest with [Crypto] and pruned
 * after the retention window unless the entry was pinned. There is no size cap
 * on the text of a single entry; only the number of entries is capped so the
 * file stays small.
 */
object ClipStore {
    private const val FILE_NAME = "clipboard_history.enc"
    private const val MAX_ENTRIES = 300

    data class Entry(val id: Long, val text: String, val ts: Long, val pinned: Boolean)

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    @Synchronized
    fun load(context: Context, retentionHours: Int = 24): MutableList<Entry> {
        val raw = file(context).takeIf { it.exists() }?.readText().orEmpty()
        val list = ArrayList<Entry>()
        if (raw.isNotEmpty()) {
            val json = Crypto.decrypt(raw)
            if (!json.isNullOrEmpty()) {
                try {
                    val array = JSONArray(json)
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        list.add(
                            Entry(
                                item.optLong("id"),
                                item.optString("text"),
                                item.optLong("ts"),
                                item.optBoolean("pinned")
                            )
                        )
                    }
                } catch (e: Exception) {
                    // A corrupt store is dropped rather than crashing the keyboard.
                }
            }
        }
        return prune(list, retentionHours).toMutableList()
    }

    @Synchronized
    fun save(context: Context, entries: List<Entry>) {
        val array = JSONArray()
        for (entry in entries) {
            array.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("text", entry.text)
                    .put("ts", entry.ts)
                    .put("pinned", entry.pinned)
            )
        }
        val encrypted = Crypto.encrypt(array.toString()) ?: return
        file(context).writeText(encrypted)
    }

    @Synchronized
    fun add(context: Context, text: String, retentionHours: Int = 24): List<Entry> {
        val clean = text.trim()
        val entries = load(context, retentionHours)
        if (clean.isEmpty()) return entries
        val newest = entries.firstOrNull()
        if (newest != null && newest.text == clean) return entries
        entries.removeAll { it.text == clean && !it.pinned }
        entries.add(0, Entry(System.currentTimeMillis(), clean, System.currentTimeMillis(), false))
        val pruned = prune(entries, retentionHours)
        save(context, pruned)
        return pruned
    }

    @Synchronized
    fun togglePin(context: Context, id: Long, retentionHours: Int = 24): List<Entry> {
        val entries = load(context, retentionHours)
        for (i in entries.indices) {
            if (entries[i].id == id) {
                val entry = entries[i]
                entries[i] = entry.copy(pinned = !entry.pinned)
            }
        }
        save(context, entries)
        return entries
    }

    @Synchronized
    fun delete(context: Context, id: Long, retentionHours: Int = 24): List<Entry> {
        val entries = load(context, retentionHours).filterNot { it.id == id }
        save(context, entries)
        return entries
    }

    @Synchronized
    fun clear(context: Context) {
        file(context).delete()
    }

    private fun prune(entries: List<Entry>, retentionHours: Int): List<Entry> {
        val cutoff = System.currentTimeMillis() - retentionHours * 60L * 60L * 1000L
        val kept = entries.filter { it.pinned || it.ts >= cutoff }
        val pinned = kept.filter { it.pinned }
        val recent = kept.filterNot { it.pinned }.take((MAX_ENTRIES - pinned.size).coerceAtLeast(0))
        return pinned + recent
    }
}
