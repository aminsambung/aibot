package com.aminsambung.forexanalyst

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("forex_prefs", Context.MODE_PRIVATE)

    var twelveKey: String
        get() = sp.getString("twelve", "") ?: ""
        set(v) = sp.edit().putString("twelve", v).apply()
    var geminiKey: String
        get() = sp.getString("gemini", "") ?: ""
        set(v) = sp.edit().putString("gemini", v).apply()
    var model: String
        get() = sp.getString("model", "gemini-2.5-flash") ?: "gemini-2.5-flash"
        set(v) = sp.edit().putString("model", v).apply()
    var style: String
        get() = sp.getString("style", "Intraday") ?: "Intraday"
        set(v) = sp.edit().putString("style", v).apply()
    var symbol: String
        get() = sp.getString("symbol", "XAU/USD") ?: "XAU/USD"
        set(v) = sp.edit().putString("symbol", v).apply()
    var useSearch: Boolean
        get() = sp.getBoolean("search", true)
        set(v) = sp.edit().putBoolean("search", v).apply()
    var minConf: Int
        get() = sp.getInt("minConf", 60)
        set(v) = sp.edit().putInt("minConf", v).apply()
    var minRR: Float
        get() = sp.getFloat("minRR", 1.5f)
        set(v) = sp.edit().putFloat("minRR", v).apply()
    var balance: String
        get() = sp.getString("balance", "1000") ?: "1000"
        set(v) = sp.edit().putString("balance", v).apply()
    var riskPct: String
        get() = sp.getString("riskPct", "1") ?: "1"
        set(v) = sp.edit().putString("riskPct", v).apply()

    fun loadHistory(): List<HistoryItem> {
        val txt = sp.getString("history", "[]") ?: "[]"
        val out = ArrayList<HistoryItem>()
        try {
            val arr = JSONArray(txt)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    HistoryItem(
                        id = o.getLong("id"),
                        time = o.getLong("time"),
                        symbol = o.getString("symbol"),
                        decision = o.getString("decision"),
                        confidence = o.optInt("confidence", 0),
                        entry = if (o.has("entry")) o.getDouble("entry") else null,
                        sl = if (o.has("sl")) o.getDouble("sl") else null,
                        tp1 = if (o.has("tp1")) o.getDouble("tp1") else null,
                        price = o.optDouble("price", 0.0),
                        validMinutes = o.optInt("valid", 60),
                        status = o.optString("status", "-"),
                        summary = o.optString("summary", "")
                    )
                )
            }
        } catch (e: Exception) {
            // abaikan data rusak
        }
        return out
    }

    fun saveHistory(list: List<HistoryItem>) {
        val arr = JSONArray()
        for (h in list.take(80)) {
            val o = JSONObject()
            o.put("id", h.id)
            o.put("time", h.time)
            o.put("symbol", h.symbol)
            o.put("decision", h.decision)
            o.put("confidence", h.confidence)
            if (h.entry != null) o.put("entry", h.entry)
            if (h.sl != null) o.put("sl", h.sl)
            if (h.tp1 != null) o.put("tp1", h.tp1)
            o.put("price", h.price)
            o.put("valid", h.validMinutes)
            o.put("status", h.status)
            o.put("summary", h.summary)
            arr.put(o)
        }
        sp.edit().putString("history", arr.toString()).apply()
    }
}
