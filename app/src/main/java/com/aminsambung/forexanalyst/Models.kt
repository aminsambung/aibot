package com.aminsambung.forexanalyst

import java.util.Locale
import kotlin.math.abs

val PAIRS = listOf(
    "EUR/USD", "GBP/USD", "USD/JPY", "AUD/USD", "NZD/USD",
    "USD/CAD", "USD/CHF", "XAU/USD", "EUR/JPY", "GBP/JPY"
)

enum class Tf(val api: String, val label: String, val minutes: Int) {
    M5("5min", "M5", 5),
    M30("30min", "M30", 30),
    H1("1h", "H1", 60),
    H4("4h", "H4", 240)
}

data class Candle(
    val time: Long, // epoch ms (UTC), waktu buka candle
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double
)

data class IndicatorSet(
    val lastClose: Double,
    val ema20: Double,
    val ema50: Double,
    val ema200: Double?,
    val rsi14: Double,
    val macd: Double,
    val macdSignal: Double,
    val macdHist: Double,
    val atr14: Double,
    val bbUpper: Double,
    val bbMid: Double,
    val bbLower: Double,
    val stochK: Double,
    val support: List<Double>,
    val resistance: List<Double>,
    val trend: String,
    val pattern: String
)

data class TfSnapshot(val tf: Tf, val closed: List<Candle>, val ind: IndicatorSet)

data class Decision(
    val decision: String,          // BUY / SELL / WAIT (setelah filter risiko)
    val originalDecision: String,  // keputusan asli dari Gemini
    val confidence: Int,
    val entry: Double?,
    val sl: Double?,
    val tp1: Double?,
    val tp2: Double?,
    val validMinutes: Int,
    val bias: Map<String, String>,
    val keyLevels: String,
    val summary: String,
    val reasoning: String,
    val invalidation: String,
    val risks: String,
    val news: String,
    val warnings: List<String>
) {
    val rr: Double?
        get() {
            if (entry == null || sl == null || tp1 == null) return null
            val risk = abs(entry - sl)
            return if (risk == 0.0) null else abs(tp1 - entry) / risk
        }
}

data class HistoryItem(
    val id: Long,
    val time: Long,
    val symbol: String,
    val decision: String,
    val confidence: Int,
    val entry: Double?,
    val sl: Double?,
    val tp1: Double?,
    val price: Double,
    val validMinutes: Int,
    val status: String, // "-", PENDING, OPEN, WIN, LOSS, EXPIRED, MISSED
    val summary: String
)

fun digitsFor(symbol: String): Int = when {
    symbol.contains("JPY") -> 3
    symbol.startsWith("XAU") -> 2
    else -> 5
}

fun fmt(v: Double, symbol: String): String =
    String.format(Locale.US, "%." + digitsFor(symbol) + "f", v)

fun fmtN(v: Double?, symbol: String): String = if (v == null) "-" else fmt(v, symbol)

fun f1(v: Double): String = String.format(Locale.US, "%.1f", v)
