package com.jesreina.tasasbcv.data

import org.json.JSONArray
import org.json.JSONObject

data class Tendencia(
    val diff: Double = 0.0,
    val pct: Double = 0.0,
    val direccion: String = "igual"
)

data class HistorialDia(
    val fecha: String,
    val usd: Double?,
    val eur: Double?,
    val usdt: Double?
)

data class TasasSnapshot(
    val dolarBcv: Double?,
    val euroBcv: Double?,
    val usdtBinance: Double?,
    val trendUsd: Tendencia = Tendencia(),
    val trendEur: Tendencia = Tendencia(),
    val trendUsdt: Tendencia = Tendencia(),
    val brechaUsdPct: Double? = null,
    val brechaEurPct: Double? = null,
    val fechaBcv: String? = null,
    val updatedAt: String? = null,
    val bcvOk: Boolean = true,
    val binanceOk: Boolean = true,
    val historial: List<HistorialDia> = emptyList()
) {
    fun hasAnyRate(): Boolean = dolarBcv != null || euroBcv != null || usdtBinance != null

    companion object {
        fun fromJsonString(raw: String): TasasSnapshot? = runCatching {
            val root = JSONObject(raw)
            val data = root.optJSONObject("data") ?: return null
            val tend = root.optJSONObject("tendencias")
            val brecha = root.optJSONObject("brecha")
            val fuentes = root.optJSONObject("fuentes_ok")
            val histArr = root.optJSONArray("historial") ?: JSONArray()

            fun optDoubleOrNull(obj: JSONObject?, key: String): Double? {
                if (obj == null || !obj.has(key) || obj.isNull(key)) return null
                return obj.optDouble(key).takeIf { !it.isNaN() }
            }

            fun parseTrend(key: String): Tendencia {
                val t = tend?.optJSONObject(key) ?: return Tendencia()
                return Tendencia(
                    diff = t.optDouble("diff", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    pct = t.optDouble("pct", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    direccion = t.optString("direccion", "igual")
                )
            }

            val historialList = buildList {
                for (i in 0 until histArr.length()) {
                    val item = histArr.optJSONObject(i) ?: continue
                    val fecha = item.optString("fecha", "")
                    if (fecha.isNotBlank()) {
                        add(
                            HistorialDia(
                                fecha = fecha,
                                usd = optDoubleOrNull(item, "usd"),
                                eur = optDoubleOrNull(item, "eur"),
                                usdt = optDoubleOrNull(item, "usdt")
                            )
                        )
                    }
                }
            }

            TasasSnapshot(
                dolarBcv = optDoubleOrNull(data, "dolar_bcv"),
                euroBcv = optDoubleOrNull(data, "euro_bcv"),
                usdtBinance = optDoubleOrNull(data, "usdt_binance"),
                trendUsd = parseTrend("dolar_bcv"),
                trendEur = parseTrend("euro_bcv"),
                trendUsdt = parseTrend("usdt_binance"),
                brechaUsdPct = optDoubleOrNull(brecha, "usdt_vs_usd_bcv_pct"),
                brechaEurPct = optDoubleOrNull(brecha, "usdt_vs_eur_bcv_pct"),
                fechaBcv = root.optString("fecha_bcv", "").ifBlank { null },
                updatedAt = root.optString("updated_at", "").ifBlank { null },
                bcvOk = fuentes?.optBoolean("bcv", true) ?: true,
                binanceOk = fuentes?.optBoolean("binance", true) ?: true,
                historial = historialList
            )
        }.getOrNull()
    }
}
