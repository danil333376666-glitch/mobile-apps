package com.cnc.calculator.data

import android.content.Context
import com.cnc.calculator.model.HistoryItem
import org.json.JSONArray
import org.json.JSONObject

class HistoryStorage(context: Context) {
    private val appContext = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun loadHistory(): List<HistoryItem> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val usedIds = HashSet<Long>(array.length())
            buildList {
                for (i in (array.length() - MAX_ITEMS).coerceAtLeast(0) until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    var id = obj.optLong("id", i.toLong() + 1L)
                    while (!usedIds.add(id)) {
                        id++
                    }
                    val ts = obj.optLong("timestamp", id)
                    add(
                        HistoryItem(
                            id = id,
                            expression = obj.optString("expression", ""),
                            result = obj.optString("result", ""),
                            timestamp = ts
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveHistory(items: List<HistoryItem>) {
        val trimmed = items.takeLast(MAX_ITEMS)
        val array = JSONArray()
        for (item in trimmed) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("expression", item.expression)
            obj.put("result", item.result)
            obj.put("timestamp", item.timestamp)
            array.put(obj)
        }
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    companion object {
        private const val PREFS_NAME = "cnc_calculator_prefs"
        private const val KEY_HISTORY = "calc_history_json"
        private const val MAX_ITEMS = 100
    }
}
