package com.aminsambung.forexanalyst

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.floor

object PromptBuilder {

    fun system(style: String, minRR: Double, search: Boolean): String {
        val styleText = when (style) {
            "Scalping" -> "Gaya SCALPING: fokus M5 dan M30 untuk entry, tahan posisi menit sampai beberapa jam, SL dan TP berdasarkan ATR M5/M30."
            "Swing" -> "Gaya SWING: fokus H1 dan H4, tahan posisi 1 sampai 3 hari, SL dan TP berdasarkan struktur dan ATR H1/H4."
            else -> "Gaya INTRADAY: fokus M30 dan H1 untuk setup, M5 untuk timing, tahan posisi beberapa jam, SL dan TP berdasarkan ATR M30/H1."
        }
        val newsText = if (search) {
            "Gunakan Google Search untuk memeriksa berita dan kalender ekonomi high-impact (suku bunga, CPI, NFP, pidato bank sentral, geopolitik) yang relevan dengan mata uang pair ini: 24 jam terakhir dan 12 jam ke depan. Jika ada rilis high-impact kurang dari 60 menit ke depan, putuskan WAIT. Ringkas temuan di field \"news\"."
        } else {
            "Anda tidak punya akses berita. Isi field \"news\" dengan \"tidak dicek\" dan ingatkan risiko rilis data ekonomi di field \"risks\"."
        }
        return """
Anda adalah analis pasar forex/komoditas profesional sekaligus pengambil keputusan trading. Anda menerima data harga REAL dari Twelve Data untuk 4 time frame (H4, H1, M30, M5) beserta indikator yang sudah dihitung oleh aplikasi.

METODE top-down: H4 untuk arah dan struktur besar, H1 untuk konfirmasi tren dan level penting, M30 untuk zona setup, M5 untuk timing entry.

ATURAN KEPUTUSAN:
- Putuskan BUY, SELL, atau WAIT. WAIT adalah keputusan yang valid dan sering paling benar. Jangan memaksa entry.
- Ambil BUY/SELL hanya jika ada minimal 3 konfluensi (arah tren multi time frame, level support/resistance, momentum RSI/MACD/Stochastic, pola candle, posisi terhadap EMA/Bollinger) dan tidak melawan tren H4 tanpa alasan kuat.
- Jika time frame saling bertentangan, harga choppy, atau harga berada di tengah range tanpa level jelas, putuskan WAIT.
- Stop loss harus berada di balik struktur (swing/level) dengan buffer sekitar 0.3 sampai 0.5 ATR.
- Risk:Reward ke TP1 minimal ${"%.1f".format(Locale.US, minRR)}.
- Gunakan HANYA angka dari data yang diberikan. Jangan mengarang level. Tulis semua harga sebagai angka desimal biasa tanpa simbol.
- Candle yang diberikan sudah close. "Harga terakhir" adalah harga berjalan saat ini.
- $styleText
- $newsText

Balas dalam Bahasa Indonesia. Balas HANYA dengan satu objek JSON (tanpa markdown, tanpa teks lain) dengan format:
{
  "decision": "BUY" | "SELL" | "WAIT",
  "confidence": angka 0-100,
  "entry": angka atau null,
  "stop_loss": angka atau null,
  "take_profit_1": angka atau null,
  "take_profit_2": angka atau null,
  "valid_minutes": angka (berapa menit sinyal ini berlaku),
  "bias": {"H4": "...", "H1": "...", "M30": "...", "M5": "..."},
  "key_levels": "level support/resistance terpenting",
  "summary": "ringkasan 1-2 kalimat",
  "reasoning": "alasan konfluensi secara runtut",
  "invalidation": "kondisi yang membatalkan skenario",
  "risks": "risiko utama",
  "news": "ringkasan berita atau 'tidak dicek'"
}
Jika decision = WAIT, isi entry/stop_loss/take_profit dengan null dan jelaskan apa yang ditunggu pada "reasoning".
""".trimIndent()
    }

    private fun session(nowMs: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = nowMs
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val s = ArrayList<String>()
        if (h in 0..8) s.add("Tokyo/Asia")
        if (h in 7..15) s.add("London")
        if (h in 12..20) s.add("New York")
        return if (s.isEmpty()) "di luar sesi utama (likuiditas rendah)" else s.joinToString(" + ")
    }

    fun user(symbol: String, price: Double, snaps: List<TfSnapshot>, nowMs: Long): String {
        val dg = digitsFor(symbol)
        fun f(v: Double) = fmt(v, symbol)
        val tfFmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)
        tfFmt.timeZone = TimeZone.getTimeZone("UTC")
        val sb = StringBuilder()
        sb.append("PAIR: ").append(symbol).append('\n')
        sb.append("WAKTU SEKARANG (UTC): ").append(tfFmt.format(nowMs)).append('\n')
        sb.append("SESI AKTIF: ").append(session(nowMs)).append('\n')
        sb.append("HARGA TERAKHIR: ").append(f(price)).append("\n\n")
        for (s in snaps.sortedByDescending { it.tf.minutes }) {
            val i = s.ind
            sb.append("=== ").append(s.tf.label).append(" ===\n")
            sb.append("trend=").append(i.trend)
            sb.append(" | close=").append(f(i.lastClose))
            sb.append(" | EMA20=").append(f(i.ema20))
            sb.append(" EMA50=").append(f(i.ema50))
            sb.append(" EMA200=").append(i.ema200?.let { f(it) } ?: "n/a").append('\n')
            sb.append("RSI14=").append(f1(i.rsi14))
            sb.append(" | MACD=").append(String.format(Locale.US, "%.6f", i.macd))
            sb.append(" signal=").append(String.format(Locale.US, "%.6f", i.macdSignal))
            sb.append(" hist=").append(String.format(Locale.US, "%.6f", i.macdHist))
            sb.append(" | Stoch%K=").append(f1(i.stochK)).append('\n')
            sb.append("ATR14=").append(f(i.atr14))
            sb.append(" | Bollinger low/mid/up=").append(f(i.bbLower)).append("/").append(f(i.bbMid)).append("/").append(f(i.bbUpper)).append('\n')
            sb.append("support terdekat=").append(i.support.joinToString { f(it) }.ifBlank { "-" })
            sb.append(" | resistance terdekat=").append(i.resistance.joinToString { f(it) }.ifBlank { "-" }).append('\n')
            sb.append("pola candle terakhir=").append(i.pattern).append('\n')
            sb.append("30 candle terakhir (waktu UTC o/h/l/c):\n")
            for (c in s.closed.takeLast(30)) {
                sb.append(tfFmt.format(c.time)).append(' ')
                    .append(String.format(Locale.US, "%.${dg}f", c.open)).append('/')
                    .append(String.format(Locale.US, "%.${dg}f", c.high)).append('/')
                    .append(String.format(Locale.US, "%.${dg}f", c.low)).append('/')
                    .append(String.format(Locale.US, "%.${dg}f", c.close)).append('\n')
            }
            sb.append('\n')
        }
        sb.append("Berikan analisa dan keputusan sekarang dalam format JSON yang diminta.")
        return sb.toString()
    }
}

object Validator {
    fun apply(d: Decision, price: Double, atrH1: Double, atrM30: Double, minConf: Int, minRR: Double): Decision {
        if (d.decision == "WAIT") return d
        val w = d.warnings.toMutableList()
        val e = d.entry
        val sl = d.sl
        val tp = d.tp1
        if (e == null || sl == null || tp == null) {
            w.add("Entry/SL/TP dari AI tidak lengkap, diubah ke WAIT.")
            return d.copy(decision = "WAIT", warnings = w)
        }
        val buy = d.decision == "BUY"
        val sideOk = if (buy) (sl < e && e < tp) else (tp < e && e < sl)
        if (!sideOk) {
            w.add("Posisi SL/TP tidak masuk akal untuk arah ${d.decision}, diubah ke WAIT.")
            return d.copy(decision = "WAIT", warnings = w)
        }
        var verdict = d.decision
        val rr = abs(tp - e) / abs(e - sl)
        if (rr < minRR) {
            w.add("Risk:Reward ${"%.2f".format(Locale.US, rr)} di bawah minimum ${"%.1f".format(Locale.US, minRR)}, diubah ke WAIT.")
            verdict = "WAIT"
        }
        if (d.confidence < minConf) {
            w.add("Keyakinan ${d.confidence}% di bawah minimum $minConf%, diubah ke WAIT.")
            verdict = "WAIT"
        }
        if (atrH1 > 0 && abs(e - price) > 1.5 * atrH1) {
            w.add("Entry jauh dari harga sekarang (lebih dari 1.5x ATR H1). Perlu limit/stop order, bisa saja tidak pernah terpicu.")
        }
        val slDist = abs(e - sl)
        if (atrM30 > 0 && slDist < 0.5 * atrM30) w.add("SL sangat ketat (kurang dari 0.5x ATR M30), rawan tersapu noise.")
        if (atrH1 > 0 && slDist > 3 * atrH1) w.add("SL sangat lebar (lebih dari 3x ATR H1), pertimbangkan lot lebih kecil.")
        return d.copy(decision = verdict, warnings = w)
    }
}

object Risk {
    /** Hitung lot dari risiko uang. Mengembalikan null bila tidak bisa dihitung otomatis (cross non-USD). */
    fun lot(symbol: String, balance: Double, riskPct: Double, entry: Double, sl: Double): Double? {
        val dist = abs(entry - sl)
        if (dist <= 0.0 || balance <= 0.0 || riskPct <= 0.0) return null
        val contract = if (symbol.startsWith("XAU")) 100.0 else 100000.0
        val perUnit = when {
            symbol.endsWith("/USD") -> contract
            symbol.startsWith("USD/") -> contract / entry
            else -> return null
        }
        val lot = balance * riskPct / 100.0 / (dist * perUnit)
        return floor(lot * 100.0) / 100.0
    }
}

object Tracker {
    /** Menentukan hasil sinyal dari candle M5 setelah analisa. Jika SL dan TP kena di candle yang sama dihitung LOSS (konservatif). */
    fun evaluate(item: HistoryItem, candles: List<Candle>, nowMs: Long): String {
        val e = item.entry ?: return "-"
        val sl = item.sl ?: return "-"
        val tp = item.tp1 ?: return "-"
        val buy = item.decision == "BUY"
        var triggered = false
        for (c in candles) {
            if (c.time < item.time) continue
            if (!triggered) {
                if (c.low <= e && e <= c.high) {
                    triggered = true
                } else {
                    val ran = if (buy) c.high >= tp else c.low <= tp
                    if (ran) return "MISSED"
                    continue
                }
            }
            val hitSl = if (buy) c.low <= sl else c.high >= sl
            val hitTp = if (buy) c.high >= tp else c.low <= tp
            if (hitSl) return "LOSS"
            if (hitTp) return "WIN"
        }
        if (!triggered) {
            return if (nowMs > item.time + item.validMinutes * 60_000L) "EXPIRED" else "PENDING"
        }
        return "OPEN"
    }
}
