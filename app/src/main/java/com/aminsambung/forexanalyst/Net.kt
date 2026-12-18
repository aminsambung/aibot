package com.aminsambung.forexanalyst

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object Http {
    fun request(
        url: String,
        method: String = "GET",
        body: String? = null,
        headers: Map<String, String> = emptyMap(),
        readTimeout: Int = 60000
    ): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 20000
            conn.readTimeout = readTimeout
            for ((k, v) in headers) conn.setRequestProperty(k, v)
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return code to text
        } finally {
            conn.disconnect()
        }
    }
}

object TwelveData {
    fun fetch(symbol: String, tf: Tf, apiKey: String, size: Int = 300): List<Candle> {
        val url = "https://api.twelvedata.com/time_series" +
            "?symbol=" + URLEncoder.encode(symbol, "UTF-8") +
            "&interval=" + tf.api +
            "&outputsize=" + size +
            "&order=ASC&timezone=UTC" +
            "&apikey=" + URLEncoder.encode(apiKey.trim(), "UTF-8")
        val (code, text) = Http.request(url)
        val j = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IOException("Respons Twelve Data tidak valid (HTTP $code)")
        }
        if (j.optString("status") == "error") {
            val msg = j.optString("message", "error")
            throw IOException("Twelve Data: $msg")
        }
        val arr = j.optJSONArray("values")
            ?: throw IOException("Twelve Data: data kosong untuk $symbol ${tf.label}")
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        val out = ArrayList<Candle>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val dt = o.getString("datetime")
            val t = fmt.parse(if (dt.length <= 10) "$dt 00:00:00" else dt)?.time ?: continue
            out.add(
                Candle(
                    t,
                    o.getString("open").toDouble(),
                    o.getString("high").toDouble(),
                    o.getString("low").toDouble(),
                    o.getString("close").toDouble()
                )
            )
        }
        out.sortBy { it.time }
        return out
    }
}

class GeminiException(val code: Int, message: String) : IOException(message)

object Gemini {
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta/models"

    private fun explain(code: Int, body: String): GeminiException {
        val msg = try {
            JSONObject(body).optJSONObject("error")?.optString("message") ?: ""
        } catch (e: Exception) {
            ""
        }
        val friendly = when (code) {
            400 -> "Permintaan ditolak Gemini (400). $msg"
            401, 403 -> "API key Gemini tidak valid / tidak punya akses ($code). $msg"
            404 -> "Model Gemini tidak ditemukan (404). Cek nama model di Pengaturan. $msg"
            429 -> "Kuota / batas kecepatan Gemini terlampaui (429). Tunggu sebentar. $msg"
            else -> "Gemini error $code. $msg"
        }
        return GeminiException(code, friendly.trim())
    }

    fun generate(apiKey: String, model: String, system: String, prompt: String, useSearch: Boolean): String {
        val body = JSONObject()
        body.put(
            "systemInstruction",
            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))
        )
        body.put(
            "contents",
            JSONArray().put(
                JSONObject().put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            )
        )
        val gc = JSONObject().put("temperature", 0.2)
        if (!useSearch) gc.put("responseMimeType", "application/json")
        body.put("generationConfig", gc)
        if (useSearch) {
            body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        }
        val (code, text) = Http.request(
            "$BASE/${model.trim()}:generateContent",
            method = "POST",
            body = body.toString(),
            headers = mapOf("x-goog-api-key" to apiKey.trim()),
            readTimeout = 120000
        )
        if (code !in 200..299) throw explain(code, text)
        val j = JSONObject(text)
        val cands = j.optJSONArray("candidates")
        if (cands == null || cands.length() == 0) {
            val fb = j.optJSONObject("promptFeedback")?.optString("blockReason") ?: ""
            throw IOException("Gemini tidak memberi jawaban" + if (fb.isNotBlank()) " (diblokir: $fb)" else "")
        }
        val parts = cands.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
        val sb = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text", ""))
        }
        if (sb.isBlank()) throw IOException("Jawaban Gemini kosong")
        return sb.toString()
    }

    fun listModels(apiKey: String): List<String> {
        val (code, text) = Http.request(
            "$BASE?pageSize=200",
            headers = mapOf("x-goog-api-key" to apiKey.trim())
        )
        if (code !in 200..299) throw explain(code, text)
        val arr = JSONObject(text).optJSONArray("models") ?: return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i)
            val name = m.optString("name").removePrefix("models/")
            val methods = m.optJSONArray("supportedGenerationMethods")
            var ok = false
            if (methods != null) {
                for (k in 0 until methods.length()) if (methods.getString(k) == "generateContent") ok = true
            }
            if (ok && name.startsWith("gemini")) out.add(name)
        }
        return out.sortedDescending()
    }

    fun parse(text: String): Decision {
        val s = text.indexOf('{')
        val e = text.lastIndexOf('}')
        if (s < 0 || e <= s) throw IOException("Jawaban Gemini bukan JSON:\n" + text.take(300))
        val j = JSONObject(text.substring(s, e + 1))

        fun num(k: String): Double? {
            if (!j.has(k) || j.isNull(k)) return null
            return when (val v = j.opt(k)) {
                is Number -> v.toDouble()
                is String -> v.replace(",", "").trim().toDoubleOrNull()
                else -> null
            }
        }

        val raw = j.optString("decision", "WAIT").trim().uppercase()
        val d = when {
            raw.startsWith("BUY") -> "BUY"
            raw.startsWith("SELL") -> "SELL"
            else -> "WAIT"
        }
        val bias = LinkedHashMap<String, String>()
        val biasObj = j.optJSONObject("bias")
        if (biasObj != null) {
            val keys = biasObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                bias[k] = biasObj.optString(k)
            }
        }
        return Decision(
            decision = d,
            originalDecision = d,
            confidence = (num("confidence") ?: 0.0).toInt().coerceIn(0, 100),
            entry = num("entry"),
            sl = num("stop_loss"),
            tp1 = num("take_profit_1"),
            tp2 = num("take_profit_2"),
            validMinutes = (num("valid_minutes") ?: 60.0).toInt().coerceIn(5, 1440),
            bias = bias,
            keyLevels = j.optString("key_levels", ""),
            summary = j.optString("summary", ""),
            reasoning = j.optString("reasoning", ""),
            invalidation = j.optString("invalidation", ""),
            risks = j.optString("risks", ""),
            news = j.optString("news", ""),
            warnings = emptyList()
        )
    }
}
