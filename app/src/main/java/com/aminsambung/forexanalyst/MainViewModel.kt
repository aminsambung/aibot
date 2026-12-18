package com.aminsambung.forexanalyst

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)

    // Pengaturan
    var twelveKey by mutableStateOf(prefs.twelveKey)
    var geminiKey by mutableStateOf(prefs.geminiKey)
    var model by mutableStateOf(prefs.model)
    var style by mutableStateOf(prefs.style)
    var useSearch by mutableStateOf(prefs.useSearch)
    var minConf by mutableFloatStateOf(prefs.minConf.toFloat())
    var minRR by mutableFloatStateOf(prefs.minRR)
    var balance by mutableStateOf(prefs.balance)
    var riskPct by mutableStateOf(prefs.riskPct)
    var models by mutableStateOf<List<String>>(emptyList())
    var modelsMsg by mutableStateOf("")

    // Analisa
    var symbol by mutableStateOf(prefs.symbol)
    var loading by mutableStateOf(false)
    var status by mutableStateOf("")
    var error by mutableStateOf<String?>(null)
    var snaps by mutableStateOf<List<TfSnapshot>>(emptyList())
    var price by mutableDoubleStateOf(0.0)
    var decision by mutableStateOf<Decision?>(null)
    var chartTf by mutableStateOf(Tf.H1)

    // Riwayat
    var history by mutableStateOf(prefs.loadHistory())
    var evalBusy by mutableStateOf(false)
    var evalMsg by mutableStateOf("")

    fun saveSettings() {
        prefs.twelveKey = twelveKey.trim()
        prefs.geminiKey = geminiKey.trim()
        prefs.model = model.trim()
        prefs.style = style
        prefs.useSearch = useSearch
        prefs.minConf = minConf.toInt()
        prefs.minRR = minRR
        prefs.balance = balance
        prefs.riskPct = riskPct
        prefs.symbol = symbol
    }

    fun loadModels() {
        if (geminiKey.isBlank()) {
            modelsMsg = "Isi API key Gemini dulu."
            return
        }
        viewModelScope.launch {
            modelsMsg = "Mengambil daftar model..."
            try {
                val key = geminiKey
                models = withContext(Dispatchers.IO) { Gemini.listModels(key) }
                modelsMsg = "${models.size} model tersedia. Ketuk untuk memilih."
            } catch (e: Exception) {
                modelsMsg = e.message ?: "Gagal mengambil daftar model"
            }
        }
    }

    fun analyze() {
        if (loading) return
        if (twelveKey.isBlank() || geminiKey.isBlank()) {
            error = "Isi API key Twelve Data dan Gemini di tab Pengaturan dulu."
            return
        }
        saveSettings()
        val sym = symbol
        val tKey = twelveKey.trim()
        val gKey = geminiKey.trim()
        val mdl = model.trim()
        val stl = style
        val search = useSearch
        val minC = minConf.toInt()
        val minR = minRR.toDouble()
        loading = true
        error = null
        decision = null
        viewModelScope.launch {
            try {
                status = "Mengambil harga $sym (M5, M30, H1, H4)..."
                val now = System.currentTimeMillis()
                val raws = withContext(Dispatchers.IO) {
                    Tf.values().map { tf -> async { tf to TwelveData.fetch(sym, tf, tKey) } }.awaitAll()
                }
                val list = ArrayList<TfSnapshot>()
                val warns = ArrayList<String>()
                var px = 0.0
                for ((tf, raw) in raws) {
                    val closed = raw.filter { it.time + tf.minutes * 60_000L <= now }
                    if (closed.size < 60) throw IOException("Data ${tf.label} kurang (${closed.size} candle).")
                    if (tf == Tf.M5) {
                        px = raw.last().close
                        val age = (now - raw.last().time) / 60_000L
                        if (age > 15) {
                            warns.add("Candle M5 terakhir sudah $age menit lalu. Market mungkin tutup atau data tertunda, jangan eksekusi sebelum cek harga di broker.")
                        }
                    }
                    list.add(TfSnapshot(tf, closed, Indicators.compute(closed)))
                }

                status = "Gemini sedang menganalisa..."
                var searchFailed = false
                val text = withContext(Dispatchers.IO) {
                    val usr = PromptBuilder.user(sym, px, list, now)
                    try {
                        Gemini.generate(gKey, mdl, PromptBuilder.system(stl, minR, search), usr, search)
                    } catch (e: Exception) {
                        if (search) {
                            searchFailed = true
                            Gemini.generate(gKey, mdl, PromptBuilder.system(stl, minR, false), usr, false)
                        } else {
                            throw e
                        }
                    }
                }
                var d = Gemini.parse(text)
                val atrH1 = list.first { it.tf == Tf.H1 }.ind.atr14
                val atrM30 = list.first { it.tf == Tf.M30 }.ind.atr14
                d = Validator.apply(d, px, atrH1, atrM30, minC, minR)
                val extra = ArrayList<String>(warns)
                if (searchFailed) extra.add("Pencarian berita gagal (model/kuota tidak mendukung), analisa dijalankan tanpa cek berita.")
                d = d.copy(warnings = extra + d.warnings)

                val item = HistoryItem(
                    id = System.currentTimeMillis(),
                    time = now,
                    symbol = sym,
                    decision = d.decision,
                    confidence = d.confidence,
                    entry = d.entry,
                    sl = d.sl,
                    tp1 = d.tp1,
                    price = px,
                    validMinutes = d.validMinutes,
                    status = if (d.decision == "WAIT") "-" else "PENDING",
                    summary = d.summary
                )
                history = listOf(item) + history
                prefs.saveHistory(history)

                snaps = list.sortedBy { it.tf.minutes }
                price = px
                decision = d
            } catch (e: Exception) {
                error = e.message ?: e.toString()
            } finally {
                loading = false
                status = ""
            }
        }
    }

    fun evaluate() {
        if (evalBusy) return
        if (twelveKey.isBlank()) {
            evalMsg = "Isi API key Twelve Data dulu."
            return
        }
        val pending = history.filter { it.status == "PENDING" || it.status == "OPEN" }
        if (pending.isEmpty()) {
            evalMsg = "Tidak ada sinyal yang perlu dicek."
            return
        }
        evalBusy = true
        evalMsg = "Mengecek hasil ${pending.size} sinyal..."
        val key = twelveKey.trim()
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val result = HashMap<Long, String>()
                withContext(Dispatchers.IO) {
                    for ((sym, items) in pending.groupBy { it.symbol }) {
                        val candles = TwelveData.fetch(sym, Tf.M5, key, 1500)
                        for (item in items) result[item.id] = Tracker.evaluate(item, candles, now)
                    }
                }
                history = history.map { h -> result[h.id]?.let { h.copy(status = it) } ?: h }
                prefs.saveHistory(history)
                evalMsg = "Selesai diperbarui."
            } catch (e: Exception) {
                evalMsg = e.message ?: "Gagal memperbarui hasil"
            } finally {
                evalBusy = false
            }
        }
    }

    fun clearHistory() {
        history = emptyList()
        prefs.saveHistory(history)
        evalMsg = ""
    }
}
