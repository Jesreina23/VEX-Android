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
            mgr.updateAppWidget(id, buildFullViews(context, snapshot))
        }

        val compactIds = mgr.getAppWidgetIds(ComponentName(context, TasasCompactWidgetProvider::class.java))
        for (id in compactIds) {
            val opts = mgr.getAppWidgetOptions(id)
            mgr.updateAppWidget(id, buildCompactViews(context, id, snapshot, opts))
        }
    }

    fun updateSingleFull(context: Context, appWidgetId: Int) {
        val mgr = AppWidgetManager.getInstance(context)
        val snapshot = TasasRepository.loadCached(context)
        mgr.updateAppWidget(appWidgetId, buildFullViews(context, snapshot))
    }

    fun updateSingleCompact(context: Context, appWidgetId: Int, options: Bundle? = null) {
        val mgr = AppWidgetManager.getInstance(context)
        val snapshot = TasasRepository.loadCached(context)
        val opts = options ?: mgr.getAppWidgetOptions(appWidgetId)
        mgr.updateAppWidget(appWidgetId, buildCompactViews(context, appWidgetId, snapshot, opts))
    }

    /**
     * Cambia la tarjeta del mazo 2x2 usando partiallyUpdateAppWidget para que
     * ViewFlipper reproduzca la animacion de cambio de tarjeta sin recrear el widget.
     */
    fun flipCompactCard(context: Context, appWidgetId: Int, delta: Int) {
        val nextIdx = stepCardIndex(context, appWidgetId, delta)
        val mgr = AppWidgetManager.getInstance(context)
        val partialRv = RemoteViews(context.packageName, R.layout.widget_tasas_compact)
        partialRv.setInt(R.id.deck_flipper, "setDisplayedChild", nextIdx)
        mgr.partiallyUpdateAppWidget(appWidgetId, partialRv)
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, 0)
            data = Uri.parse("vex://open/home")
        }
        return PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openCalcIntent(context: Context, currencyCode: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, 2)
            putExtra(MainActivity.EXTRA_CALC_CURRENCY, currencyCode)
            data = Uri.parse("vex://open/calc/$currencyCode/$reqCode")
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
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

    fun buildFullViews(context: Context, s: TasasSnapshot?): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_tasas_full)
        rv.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
        rv.setOnClickPendingIntent(R.id.tile_bcv, openCalcIntent(context, "USD", 2001))
        rv.setOnClickPendingIntent(R.id.tile_eur, openCalcIntent(context, "EUR", 2002))
        rv.setOnClickPendingIntent(R.id.tile_usdt, openCalcIntent(context, "USDT", 2003))
        rv.setOnClickPendingIntent(
            R.id.btn_widget_refresh,
            refreshIntent(context, TasasFullWidgetProvider::class.java)
        )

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

    /**
     * Mazo 2x2 animado con ViewFlipper (3 tarjetas independientes: BCV, EUR BCV, USDT P2P).
     * Cada tarjeta abre la Calculadora de VEX directamente en su divisa correspondiente.
     */
    fun buildCompactViews(
        context: Context,
        appWidgetId: Int,
        s: TasasSnapshot?,
        options: Bundle? = null
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_tasas_compact)
        val idx = getCardIndex(context, appWidgetId)

        val rawMinW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val rawMaxH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0
        val rawMinH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        val w = if (rawMinW > 0) rawMinW else 145
        val h = when {
            rawMaxH > 0 -> rawMaxH
            rawMinH > 0 -> rawMinH
            else -> 145
        }

        val (labelSp, valueSp, subSp) = when {
            h < 105 -> Triple(10f, 18f, 8.5f)
            w >= 285 && h >= 195 -> Triple(15f, 38f, 13f)
            w >= 285 -> Triple(13.5f, 32f, 11.5f)
            w >= 205 -> Triple(12.5f, 27f, 10.5f)
            else -> Triple(11f, 21f, 9.5f)
        }

        val nextPi = deckNavIntent(context, appWidgetId, ACTION_DECK_NEXT, 4000)
        val prevPi = deckNavIntent(context, appWidgetId, ACTION_DECK_PREV, 6000)
        val refreshPi = refreshIntent(context, TasasCompactWidgetProvider::class.java)

        val labelIds = intArrayOf(R.id.tv_deck_label_0, R.id.tv_deck_label_1, R.id.tv_deck_label_2)
        val valueIds = intArrayOf(R.id.tv_deck_value_0, R.id.tv_deck_value_1, R.id.tv_deck_value_2)
        val subIds = intArrayOf(R.id.tv_deck_sub_0, R.id.tv_deck_sub_1, R.id.tv_deck_sub_2)
        val openIds = intArrayOf(R.id.btn_deck_open_0, R.id.btn_deck_open_1, R.id.btn_deck_open_2)
        val prevIds = intArrayOf(R.id.btn_deck_prev_0, R.id.btn_deck_prev_1, R.id.btn_deck_prev_2)
        val nextIds = intArrayOf(R.id.btn_deck_next_0, R.id.btn_deck_next_1, R.id.btn_deck_next_2)
        val dotIds = intArrayOf(R.id.tv_deck_dots_0, R.id.tv_deck_dots_1, R.id.tv_deck_dots_2)
        val refreshIds = intArrayOf(R.id.btn_deck_refresh_0, R.id.btn_deck_refresh_1, R.id.btn_deck_refresh_2)
        val currencies = arrayOf("USD", "EUR", "USDT")

        for (i in 0 until TOTAL_CARDS) {
            rv.setTextViewTextSize(labelIds[i], TypedValue.COMPLEX_UNIT_SP, labelSp)
            rv.setTextViewTextSize(valueIds[i], TypedValue.COMPLEX_UNIT_SP, valueSp)
            rv.setTextViewTextSize(subIds[i], TypedValue.COMPLEX_UNIT_SP, subSp)

            val openPi = openCalcIntent(context, currencies[i], 3000 + (appWidgetId * 10) + i)
            rv.setOnClickPendingIntent(openIds[i], openPi)
            rv.setOnClickPendingIntent(labelIds[i], openPi)
            rv.setOnClickPendingIntent(prevIds[i], prevPi)
            rv.setOnClickPendingIntent(nextIds[i], nextPi)
            rv.setOnClickPendingIntent(dotIds[i], nextPi)
            rv.setOnClickPendingIntent(refreshIds[i], refreshPi)
        }

        if (s == null || !s.hasAnyRate()) {
            val labels = arrayOf("BCV", "EUR BCV", "USDT P2P")
            val labelColors = intArrayOf(COLOR_UP, COLOR_FLAT, COLOR_UP)
            for (i in 0 until TOTAL_CARDS) {
                rv.setTextViewText(labelIds[i], labels[i])
                rv.setTextColor(labelIds[i], labelColors[i])
                rv.setTextViewText(valueIds[i], "--")
                rv.setTextViewText(subIds[i], "Toca ⟳")
                rv.setTextColor(subIds[i], COLOR_FLAT)
            }
            rv.setInt(R.id.deck_flipper, "setDisplayedChild", idx)
            return rv
        }

        val rawTime = TasasRepository.formatUpdatedCompact(s.updatedAt)
        val shortTime = rawTime.substringAfter("· ", rawTime)
            .replace(" p. m.", "pm")
            .replace(" a. m.", "am")
            .replace(" p.m.", "pm")
            .replace(" a.m.", "am")

        // Card 0: BCV
        rv.setTextViewText(R.id.tv_deck_label_0, "BCV")
        rv.setTextColor(R.id.tv_deck_label_0, COLOR_UP)
        rv.setTextViewText(R.id.tv_deck_value_0, TasasRepository.formatBs(s.dolarBcv))
        rv.setTextViewText(R.id.tv_deck_sub_0, "${TasasRepository.formatTrendPill(s.trendUsd)} · $shortTime")
        rv.setTextColor(R.id.tv_deck_sub_0, trendColor(s.trendUsd))

        // Card 1: EUR BCV
        rv.setTextViewText(R.id.tv_deck_label_1, "EUR BCV")
        rv.setTextColor(R.id.tv_deck_label_1, COLOR_FLAT)
        rv.setTextViewText(R.id.tv_deck_value_1, TasasRepository.formatBs(s.euroBcv))
        rv.setTextViewText(R.id.tv_deck_sub_1, "${TasasRepository.formatTrendPill(s.trendEur)} · $shortTime")
        rv.setTextColor(R.id.tv_deck_sub_1, trendColor(s.trendEur))

        // Card 2: USDT P2P
        rv.setTextViewText(R.id.tv_deck_label_2, "USDT P2P")
        rv.setTextColor(R.id.tv_deck_label_2, COLOR_UP)
        rv.setTextViewText(R.id.tv_deck_value_2, TasasRepository.formatBs(s.usdtBinance))
        rv.setTextViewText(R.id.tv_deck_sub_2, "${TasasRepository.formatTrendPill(s.trendUsdt)} · $shortTime")
        rv.setTextColor(R.id.tv_deck_sub_2, trendColor(s.trendUsdt))

        rv.setInt(R.id.deck_flipper, "setDisplayedChild", idx)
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
        WidgetUpdater.updateSingleFull(context, appWidgetId)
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
                    WidgetUpdater.flipCompactCard(context, id, +1)
                }
            }
            WidgetUpdater.ACTION_DECK_PREV -> {
                val id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    WidgetUpdater.flipCompactCard(context, id, -1)
                }
            }
        }
    }
}
