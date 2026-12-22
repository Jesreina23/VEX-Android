package com.jesreina.tasasbcv.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.jesreina.tasasbcv.R
import com.jesreina.tasasbcv.data.TasasRepository
import com.jesreina.tasasbcv.data.TasasSnapshot
import com.jesreina.tasasbcv.data.Tendencia

class TasasFlipperService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return TasasFlipperFactory(applicationContext)
    }
}

private data class FlipCardItem(
    val label: String,
    val labelColor: Int,
    val value: String,
    val sub: String,
    val subColor: Int,
    val dots: String,
    val time: String
)

private class TasasFlipperFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var cards: List<FlipCardItem> = emptyList()

    private val colorEmerald = 0xFF6EE7B7.toInt()
    private val colorDown = 0xFFF87171.toInt()
    private val colorMuted = 0xFFCBD5E1.toInt()

    override fun onCreate() {
        rebuild()
    }

    override fun onDataSetChanged() {
        rebuild()
    }

    override fun onDestroy() {
        cards = emptyList()
    }

    private fun trendColor(t: Tendencia): Int = when {
        t.diff > 0.004 -> colorEmerald
        t.diff < -0.004 -> colorDown
        else -> colorMuted
    }

    private fun rebuild() {
        val s: TasasSnapshot? = TasasRepository.loadCached(context)
        val rawTime = TasasRepository.formatUpdatedCompact(s?.updatedAt)
        val shortTime = rawTime.substringAfter("· ", rawTime)

        if (s == null || !s.hasAnyRate()) {
            cards = listOf(
                FlipCardItem("USD BCV", colorEmerald, "--", "Toca ⟳ para sincronizar", colorMuted, "●○○○", ""),
                FlipCardItem("EUR BCV", colorMuted, "--", "Toca ⟳ para sincronizar", colorMuted, "○●○○", ""),
                FlipCardItem("USDT P2P", colorEmerald, "--", "Toca ⟳ para sincronizar", colorMuted, "○○●○", ""),
                FlipCardItem("BRECHA", colorEmerald, "--", "USDT vs USD BCV", colorMuted, "○○○●", "")
            )
            return
        }

        val brechaVal = TasasRepository.formatPct(s.brechaUsdPct, 2)
        val diffBs = if (s.dolarBcv != null && s.usdtBinance != null) {
            "Bs. ${TasasRepository.formatBs(s.usdtBinance - s.dolarBcv)}"
        } else {
            "USDT vs BCV"
        }

        cards = listOf(
            FlipCardItem(
                label = "USD BCV",
                labelColor = colorEmerald,
                value = TasasRepository.formatBs(s.dolarBcv),
                sub = "Bs. · ${TasasRepository.formatTrendPill(s.trendUsd)}",
                subColor = trendColor(s.trendUsd),
                dots = "●○○○",
                time = shortTime
            ),
            FlipCardItem(
                label = "EUR BCV",
                labelColor = colorMuted,
                value = TasasRepository.formatBs(s.euroBcv),
                sub = "Bs. · ${TasasRepository.formatTrendPill(s.trendEur)}",
                subColor = trendColor(s.trendEur),
                dots = "○●○○",
                time = shortTime
            ),
            FlipCardItem(
                label = "USDT P2P",
                labelColor = colorEmerald,
                value = TasasRepository.formatBs(s.usdtBinance),
                sub = "Bs. · ${TasasRepository.formatTrendPill(s.trendUsdt)}",
                subColor = trendColor(s.trendUsdt),
                dots = "○○●○",
                time = shortTime
            ),
            FlipCardItem(
                label = "BRECHA",
                labelColor = colorEmerald,
                value = brechaVal,
                sub = diffBs,
                subColor = colorMuted,
                dots = "○○○●",
                time = shortTime
            )
        )
    }

    override fun getCount(): Int = cards.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = cards.getOrNull(position) ?: return getLoadingView()
        val rv = RemoteViews(context.packageName, R.layout.widget_compact_card_item)
        rv.setTextViewText(R.id.tv_flip_label, item.label)
        rv.setTextColor(R.id.tv_flip_label, item.labelColor)
        rv.setTextViewText(R.id.tv_flip_value, item.value)
        rv.setTextViewText(R.id.tv_flip_sub, item.sub)
        rv.setTextColor(R.id.tv_flip_sub, item.subColor)
        rv.setTextViewText(R.id.tv_flip_dots, item.dots)
        rv.setTextViewText(R.id.tv_flip_time, item.time)

        // Acciones por zona dentro de cada tarjeta del StackView 3D
        rv.setOnClickFillInIntent(
            R.id.flip_item_root,
            Intent().putExtra(WidgetUpdater.EXTRA_CARD_ACTION, WidgetUpdater.CARD_ACTION_OPEN)
        )
        rv.setOnClickFillInIntent(
            R.id.btn_card_next,
            Intent().putExtra(WidgetUpdater.EXTRA_CARD_ACTION, WidgetUpdater.CARD_ACTION_NEXT)
        )
        rv.setOnClickFillInIntent(
            R.id.btn_card_refresh,
            Intent().putExtra(WidgetUpdater.EXTRA_CARD_ACTION, WidgetUpdater.CARD_ACTION_REFRESH)
        )
        return rv
    }

    override fun getLoadingView(): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_compact_card_item)

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = true
}
