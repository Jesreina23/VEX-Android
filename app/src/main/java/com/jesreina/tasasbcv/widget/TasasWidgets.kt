package com.jesreina.tasasbcv.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import com.jesreina.tasasbcv.MainActivity
import com.jesreina.tasasbcv.R
import com.jesreina.tasasbcv.data.TasasRepository
import com.jesreina.tasasbcv.data.TasasSnapshot
import com.jesreina.tasasbcv.data.Tendencia
import com.jesreina.tasasbcv.sync.SyncScheduler

object WidgetUpdater {
    const val ACTION_REFRESH_WIDGET = "com.jesreina.tasasbcv.ACTION_REFRESH_WIDGET"
    const val ACTION_DECK_NEXT = "com.jesreina.tasasbcv.ACTION_DECK_NEXT"
    const val ACTION_DECK_PREV = "com.jesreina.tasasbcv.ACTION_DECK_PREV"

    private const val PREFS_WIDGET = "vex_widget_deck_prefs"
    private const val TOTAL_CARDS = 3 // 0 = BCV, 1 = EUR BCV, 2 = USDT P2P

    private const val COLOR_UP = 0xFF6EE7B7.toInt()
    private const val COLOR_DOWN = 0xFFF87171.toInt()
    private const val COLOR_FLAT = 0xFFCBD5E1.toInt()

    fun getCardIndex(context: Context, appWidgetId: Int): Int {
        val raw = context.getSharedPreferences(PREFS_WIDGET, Context.MODE_PRIVATE)
            .getInt("card_$appWidgetId", 0)
        return ((raw % TOTAL_CARDS) + TOTAL_CARDS) % TOTAL_CARDS
    }

    fun stepCardIndex(context: Context, appWidgetId: Int, delta: Int): Int {
        val cur = getCardIndex(context, appWidgetId)
        val next = (cur + delta + TOTAL_CARDS) % TOTAL_CARDS
        context.getSharedPreferences(PREFS_WIDGET, Context.MODE_PRIVATE)
            .edit()
            .putInt("card_$appWidgetId", next)
            .apply()
        return next
    }

    fun clearCardIndex(context: Context, appWidgetId: Int) {
        context.getSharedPreferences(PREFS_WIDGET, Context.MODE_PRIVATE)
            .edit()
            .remove("card_$appWidgetId")
            .apply()
    }

    fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val snapshot = TasasRepository.loadCached(context)

        val fullIds = mgr.getAppWidgetIds(ComponentName(context, TasasFullWidgetProvider::class.java))
        for (id in fullIds) {
            val opts = mgr.getAppWidgetOptions(id)
            mgr.updateAppWidget(id, buildFullViews(context, snapshot, opts))
        }

        val compactIds = mgr.getAppWidgetIds(ComponentName(context, TasasCompactWidgetProvider::class.java))
        for (id in compactIds) {
            val opts = mgr.getAppWidgetOptions(id)
            mgr.updateAppWidget(id, buildCompactViews(context, id, snapshot, opts))
        }
    }

    fun updateSingleFull(context: Context, appWidgetId: Int, options: Bundle? = null) {
        val mgr = AppWidgetManager.getInstance(context)
        val snapshot = TasasRepository.loadCached(context)
        val opts = options ?: mgr.getAppWidgetOptions(appWidgetId)
        mgr.updateAppWidget(appWidgetId, buildFullViews(context, snapshot, opts))
    }

    fun updateSingleCompact(context: Context, appWidgetId: Int, options: Bundle? = null) {
        val mgr = AppWidgetManager.getInstance(context)
        val snapshot = TasasRepository.loadCached(context)
        val opts = options ?: mgr.getAppWidgetOptions(appWidgetId)
        mgr.updateAppWidget(appWidgetId, buildCompactViews(context, appWidgetId, snapshot, opts))
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun refreshIntent(context: Context, cls: Class<*>): PendingIntent {
        val intent = Intent(context, cls).apply {
            action = ACTION_REFRESH_WIDGET
        }
        return PendingIntent.getBroadcast(
            context,
            cls.name.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun deckNavIntent(context: Context, appWidgetId: Int, action: String, reqOffset: Int): PendingIntent {
        val intent = Intent(context, TasasCompactWidgetProvider::class.java).apply {
            this.action = action
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse("vex://deck/$action/$appWidgetId")
        }
        return PendingIntent.getBroadcast(
            context,
            reqOffset + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun trendColor(t: Tendencia): Int = when {
        t.diff > 0.004 -> COLOR_UP
        t.diff < -0.004 -> COLOR_DOWN
        else -> COLOR_FLAT
    }

    fun buildFullViews(context: Context, s: TasasSnapshot?, options: Bundle? = null): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_tasas_full)
        rv.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
        rv.setOnClickPendingIntent(
            R.id.btn_widget_refresh,
            refreshIntent(context, TasasFullWidgetProvider::class.java)
        )

        // Escala tipografica responsiva si el usuario agranda el widget 4x2 -> 4x3+
        val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120) ?: 120
        val valSp = when {
            minH >= 190 -> 19f
            minH >= 150 -> 17f
            else -> 15f
        }
        rv.setTextViewTextSize(R.id.tv_usd_val, TypedValue.COMPLEX_UNIT_SP, valSp)
        rv.setTextViewTextSize(R.id.tv_eur_val, TypedValue.COMPLEX_UNIT_SP, valSp)
        rv.setTextViewTextSize(R.id.tv_usdt_val, TypedValue.COMPLEX_UNIT_SP, valSp)

        if (s == null || !s.hasAnyRate()) {
            rv.setTextViewText(R.id.tv_usd_val, "--")
            rv.setTextViewText(R.id.tv_eur_val, "--")
            rv.setTextViewText(R.id.tv_usdt_val, "--")
            rv.setTextViewText(R.id.tv_usd_trend, "0,00")
            rv.setTextViewText(R.id.tv_eur_trend, "0,00")
            rv.setTextViewText(R.id.tv_usdt_trend, "0,00")
            rv.setTextViewText(R.id.tv_brecha, "BRECHA --")
            rv.setTextViewText(R.id.tv_updated, "Toca ⟳ para sincronizar")
            return rv
        }

        rv.setTextViewText(R.id.tv_usd_val, TasasRepository.formatBs(s.dolarBcv))
        rv.setTextViewText(R.id.tv_eur_val, TasasRepository.formatBs(s.euroBcv))
        rv.setTextViewText(R.id.tv_usdt_val, TasasRepository.formatBs(s.usdtBinance))

        rv.setTextViewText(R.id.tv_usd_trend, TasasRepository.formatTrendPill(s.trendUsd))
        rv.setTextColor(R.id.tv_usd_trend, trendColor(s.trendUsd))

        rv.setTextViewText(R.id.tv_eur_trend, TasasRepository.formatTrendPill(s.trendEur))
        rv.setTextColor(R.id.tv_eur_trend, trendColor(s.trendEur))

        rv.setTextViewText(R.id.tv_usdt_trend, TasasRepository.formatTrendPill(s.trendUsdt))
        rv.setTextColor(R.id.tv_usdt_trend, trendColor(s.trendUsdt))

        rv.setTextViewText(R.id.tv_brecha, "BRECHA ${TasasRepository.formatPct(s.brechaUsdPct, 1)}")
        rv.setTextColor(R.id.tv_brecha, COLOR_UP)

        rv.setTextViewText(R.id.tv_updated, TasasRepository.formatUpdatedCompact(s.updatedAt))
        return rv
    }

    fun buildCompactViews(
        context: Context,
        appWidgetId: Int,
        s: TasasSnapshot?,
        options: Bundle? = null
    ): RemoteViews {
        val minW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 150) ?: 150
        val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120) ?: 120

        // Si el usuario lo aplana a una barra horizontal (ej. 4x1 o 3x1), usamos el layout en fila
        val useRowLayout = minH in 1..95 && minW >= 180
        val layoutRes = if (useRowLayout) R.layout.widget_tasas_compact_row else R.layout.widget_tasas_compact
        val rv = RemoteViews(context.packageName, layoutRes)

        // Ajuste dinamico de tipografia segun el tamaño al que lo redimensione el usuario
        val (labelSp, valueSp, subSp, dotsSp) = when {
            useRowLayout -> arrayOf(10f, 22f, 10f, 9f)
            minW >= 250 && minH >= 175 -> arrayOf(13f, 38f, 14f, 11f)
            minW >= 220 && minH >= 110 -> arrayOf(12f, 32f, 12f, 10f)
            minH >= 175 -> arrayOf(11f, 28f, 12f, 10f)
            minW < 135 -> arrayOf(9f, 19f, 9f, 8f)
            else -> arrayOf(10f, 23f, 10f, 9f)
        }
        rv.setTextViewTextSize(R.id.tv_deck_label, TypedValue.COMPLEX_UNIT_SP, labelSp)
        rv.setTextViewTextSize(R.id.tv_deck_value, TypedValue.COMPLEX_UNIT_SP, valueSp)
        rv.setTextViewTextSize(R.id.tv_deck_sub, TypedValue.COMPLEX_UNIT_SP, subSp)
        rv.setTextViewTextSize(R.id.tv_deck_dots, TypedValue.COMPLEX_UNIT_SP, dotsSp)

        val idx = getCardIndex(context, appWidgetId)

        val nextPi = deckNavIntent(context, appWidgetId, ACTION_DECK_NEXT, 4000)
        val prevPi = deckNavIntent(context, appWidgetId, ACTION_DECK_PREV, 6000)

        rv.setOnClickPendingIntent(R.id.btn_deck_open, openAppIntent(context))
        rv.setOnClickPendingIntent(R.id.btn_deck_next, nextPi)
        rv.setOnClickPendingIntent(R.id.tv_deck_dots, nextPi)
        rv.setOnClickPendingIntent(R.id.btn_deck_prev, prevPi)
        rv.setOnClickPendingIntent(
            R.id.btn_deck_refresh,
            refreshIntent(context, TasasCompactWidgetProvider::class.java)
        )

        val dots = buildString {
            for (i in 0 until TOTAL_CARDS) append(if (i == idx) '●' else '○')
        }
        rv.setTextViewText(R.id.tv_deck_dots, dots)

        if (s == null || !s.hasAnyRate()) {
            rv.setTextViewText(R.id.tv_deck_label, "VEX")
            rv.setTextColor(R.id.tv_deck_label, COLOR_UP)
            rv.setTextViewText(R.id.tv_deck_value, "--")
            rv.setTextViewText(R.id.tv_deck_sub, "Toca ⟳ para actualizar")
            rv.setTextColor(R.id.tv_deck_sub, COLOR_FLAT)
            return rv
        }

        val rawTime = TasasRepository.formatUpdatedCompact(s.updatedAt)
        val shortTime = rawTime.substringAfter("· ", rawTime)
        val showFullTime = minW >= 220

        when (idx) {
            0 -> {
                rv.setTextViewText(R.id.tv_deck_label, if (showFullTime) "BCV · $rawTime" else "BCV · $shortTime")
                rv.setTextColor(R.id.tv_deck_label, COLOR_UP)
                rv.setTextViewText(R.id.tv_deck_value, TasasRepository.formatBs(s.dolarBcv))
                rv.setTextViewText(R.id.tv_deck_sub, "Bs. · ${TasasRepository.formatTrendPill(s.trendUsd)}")
                rv.setTextColor(R.id.tv_deck_sub, trendColor(s.trendUsd))
            }
            1 -> {
                rv.setTextViewText(R.id.tv_deck_label, if (showFullTime) "EUR BCV · $rawTime" else "EUR BCV · $shortTime")
                rv.setTextColor(R.id.tv_deck_label, COLOR_FLAT)
                rv.setTextViewText(R.id.tv_deck_value, TasasRepository.formatBs(s.euroBcv))
                rv.setTextViewText(R.id.tv_deck_sub, "Bs. · ${TasasRepository.formatTrendPill(s.trendEur)}")
                rv.setTextColor(R.id.tv_deck_sub, trendColor(s.trendEur))
            }
            else -> {
                rv.setTextViewText(R.id.tv_deck_label, if (showFullTime) "USDT P2P · $rawTime" else "USDT P2P · $shortTime")
                rv.setTextColor(R.id.tv_deck_label, COLOR_UP)
                rv.setTextViewText(R.id.tv_deck_value, TasasRepository.formatBs(s.usdtBinance))
                rv.setTextViewText(R.id.tv_deck_sub, "Bs. · ${TasasRepository.formatTrendPill(s.trendUsdt)}")
                rv.setTextColor(R.id.tv_deck_sub, trendColor(s.trendUsdt))
            }
        }
        return rv
    }
}

class TasasFullWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAll(context)
        SyncScheduler.scheduleHalfHourAligned(context)
        if (TasasRepository.loadCached(context) == null) {
            SyncScheduler.triggerImmediateRefresh(context)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        WidgetUpdater.updateSingleFull(context, appWidgetId, newOptions)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WidgetUpdater.ACTION_REFRESH_WIDGET) {
            SyncScheduler.triggerImmediateRefresh(context)
        }
    }
}

class TasasCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAll(context)
        SyncScheduler.scheduleHalfHourAligned(context)
        if (TasasRepository.loadCached(context) == null) {
            SyncScheduler.triggerImmediateRefresh(context)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        WidgetUpdater.updateSingleCompact(context, appWidgetId, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (id in appWidgetIds) {
            WidgetUpdater.clearCardIndex(context, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            WidgetUpdater.ACTION_REFRESH_WIDGET -> {
                SyncScheduler.triggerImmediateRefresh(context)
            }
            WidgetUpdater.ACTION_DECK_NEXT -> {
                val id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    WidgetUpdater.stepCardIndex(context, id, +1)
                    WidgetUpdater.updateSingleCompact(context, id)
                }
            }
            WidgetUpdater.ACTION_DECK_PREV -> {
                val id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    WidgetUpdater.stepCardIndex(context, id, -1)
                    WidgetUpdater.updateSingleCompact(context, id)
                }
            }
        }
    }
}
