package com.hossamalshazly.smartkeyboard

import android.content.Context
import org.json.JSONArray
import java.io.File

/** Saved snippets, encrypted at rest the same way as the clipboard history. */
object SnippetStore {
    private const val FILE_NAME = "snippets.enc"

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    fun load(context: Context): MutableList<String> {
        val raw = file(context).takeIf { it.exists() }?.readText().orEmpty()
        if (raw.isEmpty()) return ArrayList()
        val json = Crypto.decrypt(raw) ?: return ArrayList()
        val out = ArrayList<String>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val text = array.optString(i)
                if (text.isNotEmpty()) out.add(text)
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun save(context: Context, snippets: List<String>) {
        val array = JSONArray()
        for (snippet in snippets) array.put(snippet)
        val encrypted = Crypto.encrypt(array.toString()) ?: return
        file(context).writeText(encrypted)
    }

    fun add(context: Context, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val list = load(context)
        list.remove(clean)
        list.add(0, clean)
        save(context, list)
    }

    fun remove(context: Context, text: String) {
        val list = load(context)
        list.remove(text)
        save(context, list)
    }
}
