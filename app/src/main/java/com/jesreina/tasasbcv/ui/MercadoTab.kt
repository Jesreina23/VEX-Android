package com.jesreina.tasasbcv.ui

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jesreina.tasasbcv.data.FechaHistoricaResult
import com.jesreina.tasasbcv.data.MercadoPunto
import com.jesreina.tasasbcv.data.MercadoRepository
import com.jesreina.tasasbcv.data.MercadoSeries
import com.jesreina.tasasbcv.data.TasasRepository
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

enum class MercadoAsset(val label: String, val unitPrefix: String, val isPct: Boolean = false) {
    USD("USD BCV", "Bs."),
    USDT("USDT", "Bs."),
    BRECHA("Brecha %", "", isPct = true)
}

enum class MercadoRango(val apiKey: String, val label: String) {
    H24("24h", "24H"),
    D7("7d", "7D"),
    M1("1m", "1M"),
    M3("3m", "3M"),
    Y1("1y", "1A"),
    ALL("all", "TODO")
}

data class MercadoThemeTokens(
    val isLight: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val divider: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
    val brand: Color,
    val brandSoft: Color,
    val negative: Color,
    val negativeSoft: Color,
    val jakartaFont: FontFamily,
    val monoFont: FontFamily
)

@Composable
fun MercadoTab(
    tokens: MercadoThemeTokens,
    context: Context,
    haptic: HapticFeedback,
    refreshSignal: Int,
    onUseHistoricalInCalc: (FechaHistoricaResult) -> Unit
) {
    val scope = rememberCoroutineScope()
    var asset by remember { mutableStateOf(MercadoAsset.USD) }
    var rango by remember { mutableStateOf(MercadoRango.M1) }
    var candleMode by remember { mutableStateOf(false) }

    var series by remember { mutableStateOf<MercadoSeries?>(null) }
    var loadingChart by remember { mutableStateOf(true) }
    var chartError by remember { mutableStateOf<String?>(null) }

    var selectedIdx by remember { mutableIntStateOf(-1) }

    // Consulta de fecha historica
    var fechaResult by remember { mutableStateOf<FechaHistoricaResult?>(null) }
    var loadingFecha by remember { mutableStateOf(false) }
    var fechaError by remember { mutableStateOf<String?>(null) }

    fun loadRange(targetRango: MercadoRango, force: Boolean = false) {
        scope.launch {
            loadingChart = true
            chartError = null
            selectedIdx = -1
            val res = MercadoRepository.fetchMercado(targetRango.apiKey, force = force)
            res.onSuccess { series = it }
                .onFailure { chartError = it.message ?: "Error cargando histórico" }
            loadingChart = false
        }
    }

    fun consultarFecha(isoDate: String) {
        scope.launch {
            loadingFecha = true
            fechaError = null
            val res = MercadoRepository.fetchFecha(isoDate)
            res.onSuccess { fechaResult = it }
                .onFailure {
                    fechaResult = null
                    fechaError = it.message ?: "Sin datos para esa fecha"
                }
            loadingFecha = false
        }
    }

    LaunchedEffect(rango, refreshSignal) {
        loadRange(rango, force = refreshSignal > 0)
    }

    // Filtra puntos validos para el activo elegido
    val validPoints = remember(series, asset) {
        (series?.puntos ?: emptyList()).mapNotNull { pt ->
            val v = when (asset) {
                MercadoAsset.USD -> pt.usd
                MercadoAsset.USDT -> pt.usdt
                MercadoAsset.BRECHA -> pt.brechaUsdPct
            }
            if (v != null) pt to v else null
        }
    }

    val hasOhlcCandles = remember(validPoints, asset) {
        asset == MercadoAsset.USDT && validPoints.any { (p, _) ->
            p.open != null && p.high != null && p.low != null && p.close != null
        }
    }

    val activePoint = if (selectedIdx in validPoints.indices) validPoints[selectedIdx] else validPoints.lastOrNull()
    val firstVal = validPoints.firstOrNull()?.second
    val activeVal = activePoint?.second
    val deltaVal = if (firstVal != null && activeVal != null) activeVal - firstVal else null
    val deltaPct = if (firstVal != null && activeVal != null && firstVal != 0.0) {
        ((activeVal - firstVal) / firstVal) * 100.0
    } else null

    val isPositive = (deltaVal ?: 0.0) >= 0.0
    val lineColor = if (isPositive) tokens.brand else tokens.negative

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // 1. Selector de activo + switch Linea/Velas (si aplica)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tokens.surfaceSubtle)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    MercadoAsset.entries.forEach { itemAsset ->
                        val sel = asset == itemAsset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) tokens.brand else Color.Transparent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    asset = itemAsset
                                    selectedIdx = -1
                                    if (itemAsset != MercadoAsset.USDT) candleMode = false
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = itemAsset.label,
                                color = if (sel) Color.White else tokens.muted,
                                fontFamily = tokens.jakartaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (hasOhlcCandles) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (candleMode) tokens.brandSoft else tokens.surfaceSubtle)
                            .border(
                                1.dp,
                                if (candleMode) tokens.brand.copy(alpha = 0.5f) else tokens.divider,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                candleMode = !candleMode
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (candleMode) "Velas" else "Línea",
                            color = if (candleMode) tokens.brand else tokens.muted,
                            fontFamily = tokens.monoFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // 2. Cabecera tipo Binance (precio grande + variacion del periodo + fecha al arrastrar)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activePoint?.first?.let { formatPointLabel(it.label) } ?: "Cargando...",
                        color = if (selectedIdx >= 0) tokens.brand else tokens.muted,
                        fontFamily = tokens.monoFont,
                        fontWeight = if (selectedIdx >= 0) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 12.sp
                    )
                    if (series?.modo == "intradia") {
                        Text(
                            text = "INTRADÍA · 30M",
                            color = tokens.brand,
                            fontFamily = tokens.monoFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp
                        )
                    } else if (series != null) {
                        Text(
                            text = "${validPoints.size} REGISTROS",
                            color = tokens.faint,
                            fontFamily = tokens.monoFont,
                            fontSize = 10.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Precio principal
                if (asset.isPct) {
                    Text(
                        text = TasasRepository.formatPct(activeVal, 2),
                        color = tokens.ink,
                        fontFamily = tokens.monoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                } else {
                    val (whole, dec) = TasasRepository.splitAmountParts(activeVal)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "Bs. ",
                            color = tokens.muted,
                            fontFamily = tokens.monoFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 18.sp,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Text(
                            text = whole,
                            color = tokens.ink,
                            fontFamily = tokens.monoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = dec,
                            color = tokens.muted,
                            fontFamily = tokens.monoFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 22.sp,
                            modifier = Modifier.padding(bottom = 3.dp),
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Variacion en el rango seleccionado
                if (deltaVal != null) {
                    val badgeText = if (asset.isPct) {
                        val s = if (deltaVal >= 0) "+" else ""
                        "$s${TasasRepository.formatBs(deltaVal)} pp (${rango.label})"
                    } else {
                        val s = if (deltaVal >= 0) "+" else "-"
                        "${s}Bs. ${TasasRepository.formatBs(kotlin.math.abs(deltaVal))} · ${TasasRepository.formatPct(deltaPct, 2)} (${rango.label})"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isPositive) tokens.brandSoft else tokens.negativeSoft)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = lineColor,
                            fontFamily = tokens.monoFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }

        // 3. GRAFICO INTERACTIVO TIPO BINANCE (Canvas + drag/tap scrubbing)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    loadingChart && validPoints.isEmpty() -> {
                        CircularProgressIndicator(
                            color = tokens.brand,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    chartError != null && validPoints.isEmpty() -> {
                        Text(
                            text = chartError ?: "Sin datos",
                            color = tokens.negative,
                            fontFamily = tokens.jakartaFont,
                            fontSize = 13.sp
                        )
                    }
                    validPoints.size < 2 -> {
                        Text(
                            text = "Aún hay pocos registros para ${asset.label} en ${rango.label}.",
                            color = tokens.muted,
                            fontFamily = tokens.jakartaFont,
                            fontSize = 13.sp
                        )
                    }
                    else -> {
                        BinanceStyleChart(
                            points = validPoints,
                            lineColor = lineColor,
                            tokens = tokens,
                            candleMode = candleMode && hasOhlcCandles,
                            isPct = asset.isPct,
                            selectedIndex = selectedIdx,
                            onSelectIndex = { idx ->
                                if (idx != selectedIdx) {
                                    if (idx >= 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIdx = idx
                                }
                            }
                        )
                    }
                }
            }
        }

        // 4. Selector de temporalidades estilo Binance (24H 7D 1M 3M 1A TODO)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MercadoRango.entries.forEach { itemRango ->
                    val sel = rango == itemRango
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) tokens.brandSoft else Color.Transparent)
                            .border(
                                1.dp,
                                if (sel) tokens.brand.copy(alpha = 0.55f) else tokens.divider,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                rango = itemRango
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = itemRango.label,
                            color = if (sel) tokens.brand else tokens.muted,
                            fontFamily = tokens.monoFont,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // 5. Resumen estadistico (Min / Max / Promedio)
        if (validPoints.size >= 2) {
            val values = validPoints.map { it.second }
            val minV = values.minOrNull() ?: 0.0
            val maxV = values.maxOrNull() ?: 0.0
            val avgV = values.average()
            item {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(thickness = 1.dp, color = tokens.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatCell("MÍNIMO", formatStatVal(minV, asset.isPct), tokens)
                    StatCell("MÁXIMO", formatStatVal(maxV, asset.isPct), tokens)
                    StatCell("PROMEDIO", formatStatVal(avgV, asset.isPct), tokens)
                }
                HorizontalDivider(thickness = 1.dp, color = tokens.divider)
            }
        }

        // 6. CONSULTA DE TASA VIEJA POR FECHA
        item {
            HistoricalDateLookupSection(
                tokens = tokens,
                context = context,
                haptic = haptic,
                minDateIso = series?.primeraFecha ?: "2023-01-03",
                loading = loadingFecha,
                error = fechaError,
                result = fechaResult,
                onPickDate = { consultarFecha(it) },
                onUseInCalc = onUseHistoricalInCalc
            )
        }
    }
}

@Composable
private fun BinanceStyleChart(
    points: List<Pair<MercadoPunto, Double>>,
    lineColor: Color,
    tokens: MercadoThemeTokens,
    candleMode: Boolean,
    isPct: Boolean,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val minV = remember(points, candleMode) {
        if (candleMode) {
            points.minOf { (p, v) -> p.low ?: v }
        } else {
            points.minOf { it.second }
        }
    }
    val maxV = remember(points, candleMode) {
        if (candleMode) {
            points.maxOf { (p, v) -> p.high ?: v }
        } else {
            points.maxOf { it.second }
        }
    }
    val span = (maxV - minV).takeIf { it > 0.0001 } ?: 1.0
    val padV = span * 0.08
    val lo = minV - padV
    val hi = maxV + padV
    val totalSpan = (hi - lo).takeIf { it > 0.0001 } ?: 1.0

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 56.dp, top = 8.dp, bottom = 10.dp)
                .pointerInput(points) {
                    detectTapGestures(
                        onTap = { offset ->
                            val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val idx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.size - 1)
                            onSelectIndex(idx)
                        }
                    )
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val idx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.size - 1)
                            onSelectIndex(idx)
                        },
                        onHorizontalDrag = { change, _ ->
                            val ratio = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val idx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.size - 1)
                            onSelectIndex(idx)
                        },
                        onDragEnd = { onSelectIndex(-1) },
                        onDragCancel = { onSelectIndex(-1) }
                    )
                }
        ) {
            val w = size.width
            val h = size.height
            val stepX = w / (points.size - 1).coerceAtLeast(1)

            fun yOf(v: Double): Float = h - (((v - lo) / totalSpan).toFloat() * h)

            // 3 lineas guia horizontales muy finas estilo Binance
            for (g in 0..2) {
                val gy = h * (g / 2f)
                drawLine(
                    color = tokens.divider,
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1.2f
                )
            }

            // Linea base punteada del primer valor del rango
            val baseY = yOf(points.first().second)
            drawLine(
                color = tokens.faint.copy(alpha = 0.45f),
                start = Offset(0f, baseY),
                end = Offset(w, baseY),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )

            if (candleMode) {
                val candleW = (stepX * 0.58f).coerceIn(3f, 18f)
                points.forEachIndexed { idx, (pt, v) ->
                    val x = idx * stepX
                    val o = pt.open ?: v
                    val c = pt.close ?: v
                    val hiV = pt.high ?: maxOf(o, c)
                    val loV = pt.low ?: minOf(o, c)
                    val up = c >= o
                    val col = if (up) tokens.brand else tokens.negative
                    // Mecha
                    drawLine(
                        color = col,
                        start = Offset(x, yOf(hiV)),
                        end = Offset(x, yOf(loV)),
                        strokeWidth = 2f
                    )
                    // Cuerpo
                    val topY = yOf(maxOf(o, c))
                    val botY = yOf(minOf(o, c))
                    val bodyH = (botY - topY).coerceAtLeast(2.5f)
                    drawRect(
                        color = col,
                        topLeft = Offset(x - candleW / 2f, topY),
                        size = Size(candleW, bodyH)
                    )
                }
            } else {
                val linePath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, (_, v) ->
                    val x = idx * stepX
                    val y = yOf(v)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = if (tokens.isLight) 0.18f else 0.24f),
                            lineColor.copy(alpha = 0.0f)
                        )
                    )
                )

                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Crosshair tactil al tocar/arrastrar
            if (selectedIndex in points.indices) {
                val sx = selectedIndex * stepX
                val sy = yOf(points[selectedIndex].second)
                drawLine(
                    color = tokens.ink.copy(alpha = 0.45f),
                    start = Offset(sx, 0f),
                    end = Offset(sx, h),
                    strokeWidth = 1.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                drawLine(
                    color = tokens.ink.copy(alpha = 0.22f),
                    start = Offset(0f, sy),
                    end = Offset(w, sy),
                    strokeWidth = 1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                drawCircle(color = lineColor.copy(alpha = 0.28f), radius = 14f, center = Offset(sx, sy))
                drawCircle(color = lineColor, radius = 6.5f, center = Offset(sx, sy))
            }
        }

        // Eje de precios a la derecha (estilo Binance)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(54.dp)
                .height(215.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            val midV = (hi + lo) / 2.0
            Text(formatAxisVal(hi, isPct), color = tokens.faint, fontFamily = tokens.monoFont, fontSize = 10.sp)
            Text(formatAxisVal(midV, isPct), color = tokens.faint, fontFamily = tokens.monoFont, fontSize = 10.sp)
            Text(formatAxisVal(lo, isPct), color = tokens.faint, fontFamily = tokens.monoFont, fontSize = 10.sp)
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, tokens: MercadoThemeTokens) {
    Column {
        Text(
            text = label,
            color = tokens.faint,
            fontFamily = tokens.jakartaFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = tokens.ink,
            fontFamily = tokens.monoFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun HistoricalDateLookupSection(
    tokens: MercadoThemeTokens,
    context: Context,
    haptic: HapticFeedback,
    minDateIso: String,
    loading: Boolean,
    error: String?,
    result: FechaHistoricaResult?,
    onPickDate: (String) -> Unit,
    onUseInCalc: (FechaHistoricaResult) -> Unit
) {
    val today = remember { LocalDate.now() }
    val minLocal = remember(minDateIso) {
        runCatching { LocalDate.parse(minDateIso) }.getOrElse { LocalDate.of(2023, 1, 3) }
    }

    fun openCalendar() {
        val initial = result?.fechaConsultada?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: today.minusDays(7)
        val dlg = DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val chosen = LocalDate.of(year, month + 1, dayOfMonth)
                onPickDate(chosen.toString())
            },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth
        )
        val zone = ZoneId.systemDefault()
        dlg.datePicker.minDate = minLocal.atStartOfDay(zone).toInstant().toEpochMilli()
        dlg.datePicker.maxDate = today.atStartOfDay(zone).toInstant().toEpochMilli()
        dlg.show()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CONSULTAR TASA VIEJA",
                    color = tokens.muted,
                    fontFamily = tokens.jakartaFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.1.sp
                )
                Text(
                    text = "Histórico desde $minDateIso",
                    color = tokens.faint,
                    fontFamily = tokens.jakartaFont,
                    fontSize = 11.sp
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(tokens.brandSoft)
                    .border(1.dp, tokens.brand.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        openCalendar()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = "Elegir fecha",
                    tint = tokens.brand,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Elegir fecha",
                    color = tokens.brand,
                    fontFamily = tokens.jakartaFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
        }

        // Atajos rapidos de fechas pasadas
        val shortcuts = listOf(
            "Hace 7d" to today.minusDays(7),
            "Hace 1m" to today.minusMonths(1),
            "Hace 3m" to today.minusMonths(3),
            "Hace 1a" to today.minusYears(1)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            shortcuts.forEach { (lbl, dt) ->
                val active = result?.fechaConsultada == dt.toString()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) tokens.brandSoft else tokens.surfaceSubtle)
                        .border(
                            1.dp,
                            if (active) tokens.brand.copy(alpha = 0.5f) else tokens.divider,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPickDate(dt.toString())
                        }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        color = if (active) tokens.brand else tokens.muted,
                        fontFamily = tokens.monoFont,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = tokens.brand,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Consultando fecha...",
                    color = tokens.muted,
                    fontFamily = tokens.jakartaFont,
                    fontSize = 12.sp
                )
            }
        } else if (error != null) {
            Text(
                text = error,
                color = tokens.negative,
                fontFamily = tokens.jakartaFont,
                fontSize = 12.sp
            )
        } else if (result != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.surface)
                    .border(1.dp, tokens.divider, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatPointLabel(result.fechaReal),
                        color = tokens.ink,
                        fontFamily = tokens.jakartaFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    if (!result.exacta) {
                        Text(
                            text = "Día hábil previo",
                            color = tokens.muted,
                            fontFamily = tokens.monoFont,
                            fontSize = 10.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatCell("USD BCV", "Bs. ${TasasRepository.formatBs(result.dolarBcv)}", tokens)
                    StatCell(
                        "USDT / REF",
                        result.usdtBinance?.let { "Bs. ${TasasRepository.formatBs(it)}" } ?: "Sin reg.",
                        tokens
                    )
                    StatCell("BRECHA", TasasRepository.formatPct(result.brechaUsdPct, 2), tokens)
                }

                HorizontalDivider(thickness = 1.dp, color = tokens.divider)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onUseInCalc(result)
                        }
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = null,
                        tint = tokens.brand,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Usar esta fecha en Calculadora",
                        color = tokens.brand,
                        fontFamily = tokens.jakartaFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

private fun formatPointLabel(raw: String): String {
    val locale = Locale("es", "VE")
    return runCatching {
        if (raw.length > 10 && raw.contains("T")) {
            val odt = OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.systemDefault())
            odt.format(DateTimeFormatter.ofPattern("d MMM · h:mm a", locale)).lowercase(locale)
        } else {
            val d = LocalDate.parse(raw.take(10))
            d.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
        }
    }.getOrElse { raw }
}

private fun formatAxisVal(v: Double, isPct: Boolean): String =
    if (isPct) "${String.format(Locale("es", "VE"), "%.1f", v)}%"
    else String.format(Locale("es", "VE"), "%.0f", v)

private fun formatStatVal(v: Double, isPct: Boolean): String =
    if (isPct) TasasRepository.formatPct(v, 2)
    else "Bs. ${TasasRepository.formatBs(v)}"
