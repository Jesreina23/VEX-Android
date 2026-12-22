package com.jesreina.tasasbcv.data

import android.content.Context
import com.jesreina.tasasbcv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TasasRepository {
    private const val PREFS = "tasas_vex_prefs"
    private const val KEY_JSON = "latest_json"
    private const val KEY_SYNC_MS = "last_sync_ms"
    private const val KEY_LIGHT_THEME = "light_editorial_theme"

    private val localeVe = Locale("es", "VE")
    private val symbolsEs = DecimalFormatSymbols(localeVe).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    private val fmtBs = DecimalFormat("#,##0.00", symbolsEs)
    private val fmtDiff = DecimalFormat("0.00", symbolsEs)
    private val fmtPct2 = DecimalFormat("0.00", symbolsEs)
    private val fmtPct1 = DecimalFormat("0.0", symbolsEs)

    fun formatBs(value: Double?): String = if (value == null) "--" else fmtBs.format(value)

    fun formatPct(value: Double?, decimals: Int = 2): String {
        if (value == null) return "--"
        val sign = if (value > 0) "+" else ""
        val f = if (decimals == 1) fmtPct1 else fmtPct2
        return "$sign${f.format(value)}%"
    }

    /** Convierte "Martes, 22 Diciembre  2026" -> "Martes, 22 de diciembre · 2026" */
    fun formatFechaBcvEditorial(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        val regex = Regex("""^([A-Za-zÁÉÍÓÚáéíóúñÑ]+),\s*(\d{1,2})\s+([A-Za-zÁÉÍÓÚáéíóúñÑ]+)\s+(\d{4})$""")
        val m = regex.matchEntire(cleaned) ?: return cleaned
        val diaSem = m.groupValues[1].replaceFirstChar { it.uppercase(localeVe) }
        val dia = m.groupValues[2]
        val mes = m.groupValues[3].lowercase(localeVe)
        val anio = m.groupValues[4]
        return "$diaSem, $dia de $mes · $anio"
    }

    /** Divide un monto en (parte entera con coma, decimales) ej: ("948,", "46") */
    fun splitAmountParts(value: Double?): Pair<String, String> {
        if (value == null) return "--" to ""
        val formatted = fmtBs.format(value)
        val idx = formatted.lastIndexOf(',')
        return if (idx >= 0) {
            formatted.substring(0, idx + 1) to formatted.substring(idx + 1)
        } else {
            formatted to ""
        }
    }

    fun formatCurrency(value: Double?, symbol: String): String =
        if (value == null) "--" else "$symbol ${fmtBs.format(value)}"

    fun formatTrendPill(t: Tendencia): String = when {
        t.diff > 0.004 -> "+${fmtDiff.format(t.diff)}"
        t.diff < -0.004 -> fmtDiff.format(t.diff)
        else -> "0,00"
    }

    fun formatUpdatedCompact(iso: String?): String {
        if (iso.isNullOrBlank()) return "Sin actualizar"
        return runCatching {
            val odt = OffsetDateTime.parse(iso)
            val local = odt.atZoneSameInstant(ZoneId.systemDefault())
            val today = LocalDate.now(ZoneId.systemDefault())
            val timeStr = local.format(DateTimeFormatter.ofPattern("h:mm a", localeVe))
                .lowercase(localeVe)
            when (local.toLocalDate()) {
                today -> "Hoy · $timeStr"
                today.minusDays(1) -> "Ayer · $timeStr"
                else -> "${local.format(DateTimeFormatter.ofPattern("d MMM", localeVe))} · $timeStr"
            }
        }.getOrElse {
            iso.takeLast(8)
        }
    }

    fun isLightEditorial(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_LIGHT_THEME, false)

    fun setLightEditorial(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LIGHT_THEME, enabled)
            .apply()
    }

    fun loadCached(context: Context): TasasSnapshot? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null) ?: return null
        return TasasSnapshot.fromJsonString(raw)
    }

    suspend fun fetchLatest(context: Context): Result<TasasSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = "${BuildConfig.API_BASE_URL.trimEnd('/')}/api/tasas?historial=1"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "TasasVEX-Android/${BuildConfig.VERSION_NAME}")
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    error("HTTP $code")
                }
                val parsed = TasasSnapshot.fromJsonString(body)
                    ?: error("Respuesta inválida del servidor")
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_JSON, body)
                    .putLong(KEY_SYNC_MS, System.currentTimeMillis())
                    .apply()
                parsed
            } finally {
                conn.disconnect()
            }
        }
    }
}
