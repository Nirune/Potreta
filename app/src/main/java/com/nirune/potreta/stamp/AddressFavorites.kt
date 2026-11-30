package com.nirune.potreta.stamp

import android.content.Context
import org.json.JSONArray

/**
 * Bookmarked address texts, newest first, capped at twenty entries. Only the
 * display text is stored, never coordinates.
 */
object AddressFavorites {

    private const val PREFS = "address_favorites"
    private const val KEY = "items"
    private const val MAX_ITEMS = 20

    fun load(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optString(index).trim().ifBlank { null }
            }
        }.getOrDefault(emptyList())
    }

    /** Adds the text or removes it when already present. Returns the new list. */
    fun toggle(context: Context, text: String): List<String> {
        val current = load(context).toMutableList()
        if (!current.remove(text)) {
            current.add(0, text)
            while (current.size > MAX_ITEMS) current.removeAt(current.size - 1)
        }
        val array = JSONArray()
        current.forEach { array.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
        return current
    }
}
