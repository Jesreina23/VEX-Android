package com.jesreina.tasasbcv.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.jesreina.tasasbcv.MainActivity
import com.jesreina.tasasbcv.R
import com.jesreina.tasasbcv.data.TasasRepository
import com.jesreina.tasasbcv.data.TasasSnapshot
import com.jesreina.tasasbcv.data.Tendencia
import com.jesreina.tasasbcv.sync.SyncScheduler

object WidgetUpdater {
    const val ACTION_REFRESH_WIDGET = "com.jesreina.tasasbcv.ACTION_REFRESH_WIDGET"
    const val ACTION_STACK_CLICK = "com.jesreina.tasasbcv.ACTION_STACK_CLICK"

    const val EXTRA_CARD_ACTION = "card_action"
    const val CARD_ACTION_OPEN = "open"
    const val CARD_ACTION_NEXT = "next"
    const val CARD_ACTION_REFRESH = "refresh"

    private const val COLOR_UP = 0xFF6EE7B7.toInt()
    private const val COLOR_DOWN = 0xFFF87171.toInt()
    private const val COLOR_FLAT = 0xFFCBD5E1.toInt()

    @Suppress("DEPRECATION")
    fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val snapshot = TasasRepository.loadCached(context)

        val fullIds = mgr.getAppWidgetIds(ComponentName(context, TasasFullWidgetProvider::class.java))
        for (id in fullIds) {
            mgr.updateAppWidget(id, buildFullViews(context, snapshot))
        }

        val compactIds = mgr.getAppWidgetIds(ComponentName(context, TasasCompactWidgetProvider::class.java))
        for (id in compactIds) {
            mgr.updateAppWidget(id, buildCompactViews(context, id))
        }
        if (compactIds.isNotEmpty()) {
            mgr.notifyAppWidgetViewDataChanged(compactIds, R.id.widget_flipper)
        }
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

    private fun stackClickTemplateIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, TasasCompactWidgetProvider::class.java).apply {
            action = ACTION_STACK_CLICK
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse("vex://stackclick/$appWidgetId")
        }
        return PendingIntent.getBroadcast(
            context,
            3000 + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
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

    private fun trendColor(t: Tendencia): Int = when {
        t.diff > 0.004 -> COLOR_UP
        t.diff < -0.004 -> COLOR_DOWN
        else -> COLOR_FLAT
    }

    fun buildFullViews(context: Context, s: TasasSnapshot?): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_tasas_full)
        rv.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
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

    @Suppress("DEPRECATION")
    fun buildCompactViews(context: Context, appWidgetId: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_tasas_compact)
        val svcIntent = Intent(context, TasasFlipperService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse("vex://stack/$appWidgetId")
        }
        rv.setRemoteAdapter(R.id.widget_flipper, svcIntent)
        rv.setPendingIntentTemplate(R.id.widget_flipper, stackClickTemplateIntent(context, appWidgetId))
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

    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            WidgetUpdater.ACTION_REFRESH_WIDGET -> {
                SyncScheduler.triggerImmediateRefresh(context)
            }
            WidgetUpdater.ACTION_STACK_CLICK -> {
                val id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                when (intent.getStringExtra(WidgetUpdater.EXTRA_CARD_ACTION)) {
                    WidgetUpdater.CARD_ACTION_REFRESH -> {
                        SyncScheduler.triggerImmediateRefresh(context)
                    }
                    WidgetUpdater.CARD_ACTION_NEXT -> {
                        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            val rv = RemoteViews(context.packageName, R.layout.widget_tasas_compact)
                            rv.showNext(R.id.widget_flipper)
                            AppWidgetManager.getInstance(context).partiallyUpdateAppWidget(id, rv)
                        }
                    }
                    else -> {
                        val open = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        context.startActivity(open)
                    }
                }
            }
        }
    }
}
