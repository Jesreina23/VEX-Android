package com.jesreina.tasasbcv.data

import com.jesreina.tasasbcv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class MercadoPunto(
    val label: String, // "YYYY-MM-DD" o ISO timestamp "2026-12-22T14:00:00-04:00"
    val usd: Double?,
    val eur: Double?,
    val usdt: Double?,
    val open: Double? = null,
    val high: Double? = null,
    val low: Double? = null,
    val close: Double? = null
) {
    val brechaUsdPct: Double?
        get() = if (usd != null && usdt != null && usd > 0.0) ((usdt - usd) / usd) * 100.0 else null
}

data class MercadoSeries(
    val rango: String,
    val modo: String, // "intradia" | "diario"
    val totalDiario: Int,
    val totalIntradia: Int,
    val primeraFecha: String?,
    val ultimaFecha: String?,
    val puntos: List<MercadoPunto>
)

data class FechaHistoricaResult(
    val fechaConsultada: String,
    val fechaReal: String,
    val exacta: Boolean,
    val dolarBcv: Double?,
    val euroBcv: Double?,
    val usdtBinance: Double?,
    val brechaUsdPct: Double?
)

object MercadoRepository {
    private val cacheSeries = mutableMapOf<String, Pair<Long, MercadoSeries>>()
    private const val CACHE_MS = 60_000L

    private fun optDoubleOrNull(obj: JSONObject, key: String): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optDouble(key).takeIf { !it.isNaN() }
    }

    private fun httpGet(pathAndQuery: String): String {
        val endpoint = "${BuildConfig.API_BASE_URL.trimEnd('/')}$pathAndQuery"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "TasasVEX-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                error(msg.ifBlank { "HTTP $code" })
            }
            body
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchMercado(rango: String, force: Boolean = false): Result<MercadoSeries> =
        withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                if (!force) {
                    val cached = cacheSeries[rango]
                    if (cached != null && (now - cached.first) < CACHE_MS) {
                        return@runCatching cached.second
                    }
                }
                val raw = httpGet("/api/mercado?rango=$rango")
                val root = JSONObject(raw)
                val arr = root.optJSONArray("puntos") ?: JSONArray()
                val pts = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val lbl = o.optString("ts", "").ifBlank { o.optString("f", "") }
                        if (lbl.isBlank()) continue
                        add(
                            MercadoPunto(
                                label = lbl,
                                usd = optDoubleOrNull(o, "u"),
                                eur = optDoubleOrNull(o, "e"),
                                usdt = optDoubleOrNull(o, "t"),
                                open = optDoubleOrNull(o, "o"),
                                high = optDoubleOrNull(o, "h"),
                                low = optDoubleOrNull(o, "l"),
                                close = optDoubleOrNull(o, "c")
                            )
                        )
                    }
                }
                val series = MercadoSeries(
                    rango = root.optString("rango", rango),
                    modo = root.optString("modo", "diario"),
                    totalDiario = root.optInt("total_diario", pts.size),
                    totalIntradia = root.optInt("total_intradia", 0),
                    primeraFecha = root.optString("primera_fecha", "").ifBlank { null },
                    ultimaFecha = root.optString("ultima_fecha", "").ifBlank { null },
                    puntos = pts
                )
                cacheSeries[rango] = now to series
                series
            }
        }

    suspend fun fetchFecha(fechaIso: String): Result<FechaHistoricaResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = httpGet("/api/fecha?d=$fechaIso")
                val root = JSONObject(raw)
                val data = root.optJSONObject("data") ?: error("Sin datos para esa fecha")
                FechaHistoricaResult(
                    fechaConsultada = root.optString("fecha_consultada", fechaIso),
                    fechaReal = root.optString("fecha_real", fechaIso),
                    exacta = root.optBoolean("exacta", true),
                    dolarBcv = optDoubleOrNull(data, "dolar_bcv"),
                    euroBcv = optDoubleOrNull(data, "euro_bcv"),
                    usdtBinance = optDoubleOrNull(data, "usdt_binance"),
                    brechaUsdPct = optDoubleOrNull(root, "brecha_usd_pct")
                )
            }
        }
}
