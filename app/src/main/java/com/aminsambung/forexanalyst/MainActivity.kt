@file:OptIn(ExperimentalMaterial3Api::class)

package com.aminsambung.forexanalyst

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private val BgC = Color(0xFF0B0F14)
private val CardBg = Color(0xFF141A22)
private val GreenC = Color(0xFF22C55E)
private val RedC = Color(0xFFEF4444)
private val AmberC = Color(0xFFF59E0B)
private val BlueC = Color(0xFF38BDF8)
private val GrayC = Color(0xFF94A3B8)

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ForexTheme { App(vm) } }
    }
}

@Composable
fun ForexTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = BlueC,
            onPrimary = Color(0xFF00131C),
            background = BgC,
            surface = CardBg,
            onBackground = Color(0xFFE2E8F0),
            onSurface = Color(0xFFE2E8F0),
            surfaceVariant = Color(0xFF1E2733),
            onSurfaceVariant = GrayC
        ),
        content = content
    )
}

@Composable
fun App(vm: MainViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.ShowChart, contentDescription = null) },
                    label = { Text("Analisa") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text("Riwayat") }
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = { tab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Pengaturan") }
                )
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> AnalyzeScreen(vm)
                1 -> HistoryScreen(vm)
                else -> SettingsScreen(vm)
            }
        }
    }
}

@Composable
fun KV(k: String, v: String, vColor: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(k, color = GrayC, fontSize = 13.sp, modifier = Modifier.weight(0.42f))
        Text(
            v, color = vColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
fun InfoCard(text: String, color: Color) {
    Card(colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.15f))) {
        Text(text, color = color, modifier = Modifier.padding(12.dp), fontSize = 13.sp)
    }
}

@Composable
fun AnalyzeScreen(vm: MainViewModel) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Text("Forex AI Analyst", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Gemini + Twelve Data  |  M5 · M30 · H1 · H4", color = GrayC, fontSize = 12.sp)
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PAIRS) { p ->
                    FilterChip(
                        selected = vm.symbol == p,
                        onClick = { vm.symbol = p },
                        label = { Text(p) }
                    )
                }
            }
        }
        item {
            Button(
                onClick = { vm.analyze() },
                enabled = !vm.loading,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (vm.loading) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(vm.status.ifBlank { "Memproses..." })
                } else {
                    Text("Analisa ${vm.symbol} sekarang", fontWeight = FontWeight.Bold)
                }
            }
        }
        vm.error?.let { e -> item { InfoCard(e, RedC) } }
        val d = vm.decision
        if (d != null) {
            item { DecisionCard(vm, d) }
            item { ChartCard(vm, d) }
            items(vm.snaps) { s -> TfCard(s, vm.symbol) }
            item { ReasoningCard(d) }
            item {
                Text(
                    "Bukan nasihat keuangan. Harga Twelve Data bisa berbeda dari harga broker Anda. Uji dulu di akun demo dan pantau hasilnya di tab Riwayat sebelum memakai uang asli.",
                    color = GrayC, fontSize = 11.sp
                )
            }
        } else if (!vm.loading && vm.error == null) {
            item {
                Text(
                    "Pilih pair lalu tekan Analisa. Aplikasi mengambil 4 time frame, menghitung indikator, lalu Gemini memutuskan BUY / SELL / WAIT.",
                    color = GrayC, fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun DecisionCard(vm: MainViewModel, d: Decision) {
    val color = when (d.decision) {
        "BUY" -> GreenC
        "SELL" -> RedC
        else -> AmberC
    }
    val sym = vm.symbol
    Card(colors = CardDefaults.cardColors(containerColor = CardBg)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(d.decision, color = color, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(sym, fontWeight = FontWeight.Bold)
                    Text("Harga ${fmt(vm.price, sym)}", color = GrayC, fontSize = 12.sp)
                }
            }
            if (d.originalDecision != d.decision) {
                Text(
                    "AI menyarankan ${d.originalDecision}, tetapi dibatalkan oleh filter risiko aplikasi.",
                    color = AmberC, fontSize = 12.sp
                )
            }
            LinearProgressIndicator(progress = { d.confidence / 100f }, modifier = Modifier.fillMaxWidth(), color = color)
            Text("Keyakinan AI ${d.confidence}%", color = GrayC, fontSize = 12.sp)
            if (d.summary.isNotBlank()) Text(d.summary, fontSize = 14.sp)
            if (d.decision != "WAIT") {
                KV("Entry", fmtN(d.entry, sym))
                KV("Stop loss", fmtN(d.sl, sym), RedC)
                KV("Take profit 1", fmtN(d.tp1, sym), GreenC)
                KV("Take profit 2", fmtN(d.tp2, sym), GreenC)
                KV("Risk:Reward (TP1)", d.rr?.let { String.format(Locale.US, "1 : %.2f", it) } ?: "-")
                KV("Berlaku", "${d.validMinutes} menit")
                val e = d.entry
                val sl = d.sl
                if (e != null && sl != null) {
                    val lot = Risk.lot(sym, vm.balance.toDoubleOrNull() ?: 0.0, vm.riskPct.toDoubleOrNull() ?: 0.0, e, sl)
                    KV(
                        "Lot (risiko ${vm.riskPct}%)",
                        lot?.let { String.format(Locale.US, "%.2f lot", it) } ?: "tidak bisa dihitung otomatis untuk pair ini"
                    )
                }
            }
            for (w in d.warnings) InfoCard(w, AmberC)
        }
    }
}

@Composable
fun ChartCard(vm: MainViewModel, d: Decision) {
    val snap = vm.snaps.firstOrNull { it.tf == vm.chartTf } ?: return
    val levels = ArrayList<Triple<String, Double, Color>>()
    levels.add(Triple("NOW", vm.price, Color.White))
    if (d.decision != "WAIT") {
        d.entry?.let { levels.add(Triple("ENT", it, BlueC)) }
        d.sl?.let { levels.add(Triple("SL", it, RedC)) }
        d.tp1?.let { levels.add(Triple("TP1", it, GreenC)) }
    }
    Card(colors = CardDefaults.cardColors(containerColor = CardBg)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Tf.values().toList()) { tf ->
                    FilterChip(selected = vm.chartTf == tf, onClick = { vm.chartTf = tf }, label = { Text(tf.label) })
                }
            }
            CandleChart(snap.closed, levels, Modifier.fillMaxWidth().height(230.dp))
            Text("Garis biru = EMA 20. 70 candle terakhir ${snap.tf.label}.", color = GrayC, fontSize = 11.sp)
        }
    }
}

@Composable
fun CandleChart(candles: List<Candle>, levels: List<Triple<String, Double, Color>>, modifier: Modifier = Modifier) {
    val shown = candles.takeLast(70)
    val ema = remember(candles) { Indicators.ema(candles.map { it.close }, 20).takeLast(70) }
    Canvas(modifier) {
        if (shown.isEmpty()) return@Canvas
        var hi = shown.maxOf { it.high }
        var lo = shown.minOf { it.low }
        for (l in levels) {
            hi = max(hi, l.second)
            lo = min(lo, l.second)
        }
        val pad = (hi - lo) * 0.05
        hi += pad
        lo -= pad
        val rightPad = 44.dp.toPx()
        val w = size.width - rightPad
        val h = size.height
        val range = if (hi - lo == 0.0) 1.0 else hi - lo
        fun y(v: Double): Float = ((hi - v) / range * h).toFloat()
        val cw = w / shown.size
        shown.forEachIndexed { i, c ->
            val x = i * cw + cw / 2f
            val col = if (c.close >= c.open) GreenC else RedC
            drawLine(col, Offset(x, y(c.high)), Offset(x, y(c.low)), strokeWidth = 1.5f)
            val top = y(max(c.open, c.close))
            val bot = y(min(c.open, c.close))
            drawRect(col, Offset(x - cw * 0.35f, top), Size(cw * 0.7f, max(bot - top, 1.5f)))
        }
        val path = Path()
        ema.forEachIndexed { i, v ->
            val x = i * cw + cw / 2f
            if (i == 0) path.moveTo(x, y(v)) else path.lineTo(x, y(v))
        }
        drawPath(path, BlueC, style = Stroke(width = 2f))
        val paint = android.graphics.Paint()
        paint.textSize = 10.sp.toPx()
        paint.isAntiAlias = true
        for ((label, v, col) in levels) {
            val yy = y(v)
            drawLine(
                col, Offset(0f, yy), Offset(w, yy), strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
            )
            paint.color = col.toArgb()
            drawContext.canvas.nativeCanvas.drawText(label, w + 4.dp.toPx(), yy + 4.dp.toPx(), paint)
        }
    }
}

@Composable
fun TfCard(s: TfSnapshot, symbol: String) {
    val i = s.ind
    fun f(v: Double) = fmt(v, symbol)
    val tColor = when (i.trend) {
        "BULLISH" -> GreenC
        "BEARISH" -> RedC
        else -> AmberC
    }
    Card(colors = CardDefaults.cardColors(containerColor = CardBg)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.tf.label, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.weight(1f))
                Text(i.trend, color = tColor, fontWeight = FontWeight.Bold)
            }
            KV("EMA 20 / 50 / 200", "${f(i.ema20)} / ${f(i.ema50)} / ${i.ema200?.let { f(it) } ?: "-"}")
            KV("RSI 14", f1(i.rsi14), if (i.rsi14 > 70) RedC else if (i.rsi14 < 30) GreenC else Color.Unspecified)
            KV("MACD hist", String.format(Locale.US, "%.5f", i.macdHist), if (i.macdHist >= 0) GreenC else RedC)
            KV("Stochastic %K", f1(i.stochK))
            KV("ATR 14", f(i.atr14))
            KV("Bollinger", "${f(i.bbLower)} / ${f(i.bbMid)} / ${f(i.bbUpper)}")
            KV("Support", i.support.joinToString { f(it) }.ifBlank { "-" })
            KV("Resistance", i.resistance.joinToString { f(it) }.ifBlank { "-" })
            KV("Pola candle", i.pattern)
        }
    }
}

@Composable
private fun Section(title: String, body: String) {
    if (body.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = BlueC, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(body, fontSize = 13.sp)
    }
}

@Composable
fun ReasoningCard(d: Decision) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBg)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Analisa Gemini", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (d.bias.isNotEmpty()) {
                Section("Bias per time frame", d.bias.entries.joinToString("\n") { "${it.key}: ${it.value}" })
            }
            Section("Level kunci", d.keyLevels)
            Section("Alasan", d.reasoning)
            Section("Skenario batal bila", d.invalidation)
            Section("Risiko", d.risks)
            Section("Berita", d.news)
        }
    }
}

@Composable
fun HistoryScreen(vm: MainViewModel) {
    val done = vm.history.filter { it.status == "WIN" || it.status == "LOSS" }
    val wins = done.count { it.status == "WIN" }
    val rate = if (done.isEmpty()) "-" else "${wins * 100 / done.size}%"
    val df = remember { SimpleDateFormat("dd MMM HH:mm", Locale("id")) }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Text("Riwayat & Akurasi", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Hasil dinilai otomatis dari candle M5 setelah sinyal: TP1 tercapai = WIN, SL tersentuh = LOSS (jika keduanya di candle yang sama dihitung LOSS).",
                color = GrayC, fontSize = 12.sp
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardBg)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    KV("Sinyal selesai", "${done.size} (WIN $wins, LOSS ${done.size - wins})")
                    KV("Win rate", rate, if (done.size >= 20) Color.Unspecified else AmberC)
                    if (done.size < 20) {
                        Text("Data masih sedikit (kurang dari 20 sinyal), win rate belum bisa dipercaya.", color = AmberC, fontSize = 11.sp)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.evaluate() }, enabled = !vm.evalBusy) {
                    Text(if (vm.evalBusy) "Memeriksa..." else "Perbarui hasil")
                }
                OutlinedButton(onClick = { vm.clearHistory() }) { Text("Hapus semua") }
            }
            if (vm.evalMsg.isNotBlank()) Text(vm.evalMsg, color = GrayC, fontSize = 12.sp)
        }
        items(vm.history) { h ->
            val dc = when (h.decision) {
                "BUY" -> GreenC
                "SELL" -> RedC
                else -> AmberC
            }
            val sc = when (h.status) {
                "WIN" -> GreenC
                "LOSS" -> RedC
                "OPEN", "PENDING" -> BlueC
                else -> GrayC
            }
            Card(colors = CardDefaults.cardColors(containerColor = CardBg)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(h.decision, color = dc, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(h.symbol, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text(if (h.status == "-") "" else h.status, color = sc, fontWeight = FontWeight.Bold)
                    }
                    Text(df.format(Date(h.time)) + "  |  keyakinan ${h.confidence}%", color = GrayC, fontSize = 11.sp)
                    if (h.decision != "WAIT") {
                        Text(
                            "Entry ${fmtN(h.entry, h.symbol)}  SL ${fmtN(h.sl, h.symbol)}  TP1 ${fmtN(h.tp1, h.symbol)}",
                            fontSize = 12.sp
                        )
                    }
                    if (h.summary.isNotBlank()) Text(h.summary, color = GrayC, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel) {
    var saved by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item { Text("Pengaturan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item {
            OutlinedTextField(
                value = vm.twelveKey, onValueChange = { vm.twelveKey = it; saved = false },
                label = { Text("API key Twelve Data") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = vm.geminiKey, onValueChange = { vm.geminiKey = it; saved = false },
                label = { Text("API key Gemini") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = vm.model, onValueChange = { vm.model = it; saved = false },
                label = { Text("Model Gemini") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { vm.loadModels() }) { Text("Ambil daftar model dari akun saya") }
            if (vm.modelsMsg.isNotBlank()) Text(vm.modelsMsg, color = GrayC, fontSize = 12.sp)
        }
        if (vm.models.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vm.models) { m ->
                        FilterChip(selected = vm.model == m, onClick = { vm.model = m; saved = false }, label = { Text(m) })
                    }
                }
            }
        }
        item {
            Text("Gaya trading", fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Scalping", "Intraday", "Swing")) { s ->
                    FilterChip(selected = vm.style == s, onClick = { vm.style = s; saved = false }, label = { Text(s) })
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Cek berita via Google Search", fontWeight = FontWeight.SemiBold)
                    Text("Gemini mencari berita/rilis data high-impact sebelum memutuskan.", color = GrayC, fontSize = 12.sp)
                }
                Switch(checked = vm.useSearch, onCheckedChange = { vm.useSearch = it; saved = false })
            }
        }
        item {
            Text("Keyakinan minimum: ${vm.minConf.toInt()}%", fontWeight = FontWeight.SemiBold)
            Slider(value = vm.minConf, onValueChange = { vm.minConf = it; saved = false }, valueRange = 40f..90f, steps = 9)
            Text(
                "Minimum Risk:Reward: ${String.format(Locale.US, "%.1f", vm.minRR)}",
                fontWeight = FontWeight.SemiBold
            )
            Slider(value = vm.minRR, onValueChange = { vm.minRR = it; saved = false }, valueRange = 1f..3f, steps = 3)
            Text("Sinyal di bawah batas ini otomatis diubah menjadi WAIT.", color = GrayC, fontSize = 12.sp)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = vm.balance, onValueChange = { vm.balance = it; saved = false },
                    label = { Text("Saldo (USD)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = vm.riskPct, onValueChange = { vm.riskPct = it; saved = false },
                    label = { Text("Risiko per trade (%)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Button(onClick = { vm.saveSettings(); saved = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (saved) "Tersimpan" else "Simpan pengaturan")
            }
        }
        item {
            Text(
                "API key disimpan lokal di HP ini saja dan hanya dikirim ke Twelve Data dan Google. Twelve Data paket gratis: 8 permintaan/menit dan 800/hari. Satu analisa memakai 4 permintaan.",
                color = GrayC, fontSize = 11.sp
            )
        }
    }
}
