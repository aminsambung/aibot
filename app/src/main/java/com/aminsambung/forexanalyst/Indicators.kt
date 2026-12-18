package com.aminsambung.forexanalyst

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object Indicators {

    fun ema(v: List<Double>, p: Int): List<Double> {
        if (v.isEmpty()) return emptyList()
        val k = 2.0 / (p + 1)
        val out = ArrayList<Double>(v.size)
        var prev = v[0]
        out.add(prev)
        for (i in 1 until v.size) {
            prev = v[i] * k + prev * (1 - k)
            out.add(prev)
        }
        return out
    }

    fun rsi(closes: List<Double>, period: Int = 14): Double {
        if (closes.size <= period) return 50.0
        var gain = 0.0
        var loss = 0.0
        for (i in 1..period) {
            val d = closes[i] - closes[i - 1]
            if (d >= 0) gain += d else loss -= d
        }
        var avgG = gain / period
        var avgL = loss / period
        for (i in period + 1 until closes.size) {
            val d = closes[i] - closes[i - 1]
            val g = if (d > 0) d else 0.0
            val l = if (d < 0) -d else 0.0
            avgG = (avgG * (period - 1) + g) / period
            avgL = (avgL * (period - 1) + l) / period
        }
        return if (avgL == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + avgG / avgL)
    }

    fun atr(c: List<Candle>, period: Int = 14): Double {
        if (c.size < 2) return 0.0
        val tr = ArrayList<Double>()
        for (i in 1 until c.size) {
            val p = c[i - 1].close
            tr.add(max(c[i].high - c[i].low, max(abs(c[i].high - p), abs(c[i].low - p))))
        }
        if (tr.size < period) return tr.average()
        var a = tr.take(period).average()
        for (i in period until tr.size) a = (a * (period - 1) + tr[i]) / period
        return a
    }

    private fun swings(c: List<Candle>, look: Int = 3): Pair<List<Double>, List<Double>> {
        val highs = ArrayList<Double>()
        val lows = ArrayList<Double>()
        val start = max(look, c.size - 150)
        for (i in start until c.size - look) {
            var isH = true
            var isL = true
            for (j in 1..look) {
                if (c[i].high <= c[i - j].high || c[i].high <= c[i + j].high) isH = false
                if (c[i].low >= c[i - j].low || c[i].low >= c[i + j].low) isL = false
            }
            if (isH) highs.add(c[i].high)
            if (isL) lows.add(c[i].low)
        }
        return highs to lows
    }

    private fun pattern(c: List<Candle>): String {
        if (c.size < 2) return "tidak ada"
        val a = c[c.size - 2]
        val b = c.last()
        val body = abs(b.close - b.open)
        val range = b.high - b.low
        if (range == 0.0) return "tidak ada"
        val upper = b.high - max(b.open, b.close)
        val lower = min(b.open, b.close) - b.low
        return when {
            b.close > b.open && a.close < a.open && b.close >= a.open && b.open <= a.close -> "Bullish engulfing"
            b.close < b.open && a.close > a.open && b.close <= a.open && b.open >= a.close -> "Bearish engulfing"
            body <= range * 0.1 -> "Doji (ragu-ragu)"
            lower >= body * 2 && upper <= body -> "Hammer / pin bar bullish"
            upper >= body * 2 && lower <= body -> "Shooting star / pin bar bearish"
            else -> "tidak ada"
        }
    }

    fun compute(c: List<Candle>): IndicatorSet {
        val closes = c.map { it.close }
        val last = closes.last()
        val e20 = ema(closes, 20).last()
        val e50 = ema(closes, 50).last()
        val e200 = if (closes.size >= 200) ema(closes, 200).last() else null
        val macdLine = ema(closes, 12).zip(ema(closes, 26)) { a, b -> a - b }
        val sig = ema(macdLine, 9)
        val m = macdLine.last()
        val s = sig.last()
        val win = closes.takeLast(20)
        val mean = win.average()
        val sd = sqrt(win.sumOf { (it - mean) * (it - mean) } / win.size)
        val last14 = c.takeLast(14)
        val hh = last14.maxOf { it.high }
        val ll = last14.minOf { it.low }
        val stoch = if (hh == ll) 50.0 else (last - ll) / (hh - ll) * 100.0
        val (highs, lows) = swings(c)
        val res = highs.filter { it > last }.sorted().take(2)
        val sup = lows.filter { it < last }.sortedDescending().take(2)
        val trend = when {
            last > e20 && e20 > e50 && (e200 == null || e50 > e200) -> "BULLISH"
            last < e20 && e20 < e50 && (e200 == null || e50 < e200) -> "BEARISH"
            else -> "RANGE/NETRAL"
        }
        return IndicatorSet(
            lastClose = last,
            ema20 = e20, ema50 = e50, ema200 = e200,
            rsi14 = rsi(closes),
            macd = m, macdSignal = s, macdHist = m - s,
            atr14 = atr(c),
            bbUpper = mean + 2 * sd, bbMid = mean, bbLower = mean - 2 * sd,
            stochK = stoch,
            support = sup, resistance = res,
            trend = trend,
            pattern = pattern(c)
        )
    }
}
