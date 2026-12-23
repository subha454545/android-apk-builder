package com.example.sampleapp

import android.content.Context
import android.net.Uri

object NumberStore {
    private const val PREFS = "number_prefs"
    private const val KEY_LIST = "all_numbers"
    private const val KEY_BATCH = "batch_index"

    fun saveAll(context: Context, numbers: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, numbers.joinToString("\n"))
            .putInt(KEY_BATCH, 0)
            .apply()
    }

    fun loadAll(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LIST, "") ?: ""
        return raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun getBatchIndex(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_BATCH, 0)

    fun setBatchIndex(context: Context, index: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_BATCH, index).apply()
    }

    fun currentBatch(context: Context, advance: Boolean = false): List<String> {
        val all = loadAll(context)
        if (all.isEmpty()) return emptyList()
        val batchCount = (all.size + 3) / 4
        var idx = getBatchIndex(context)
        if (advance) {
            idx = (idx + 1) % batchCount
            setBatchIndex(context, idx)
        }
        val start = idx * 4
        return all.subList(start, minOf(start + 4, all.size))
    }

    fun readFromUri(context: Context, uri: Uri): List<String> {
        return try {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
            } ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
