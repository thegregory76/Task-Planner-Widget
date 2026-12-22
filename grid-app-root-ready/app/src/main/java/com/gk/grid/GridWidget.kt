package com.gk.grid

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class GridWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        for (id in ids) m.updateAppWidget(id, build(c))
    }

    companion object {
        private val CELLS = intArrayOf(R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5, R.id.c6)

        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, GridWidget::class.java))
            for (id in ids) m.updateAppWidget(id, build(c))
        }

        fun build(c: Context): RemoteViews {
            Store.load(c)
            val rv = RemoteViews(c.packageName, R.layout.widget)
            rv.removeAllViews(R.id.grid)
            val days = (0..6).map { n -> Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, n) } }
            val hdr = RemoteViews(c.packageName, R.layout.w_row)
            hdr.setTextViewText(R.id.lbl, "")
            for (i in 0..6) {
                hdr.setTextViewText(CELLS[i], SimpleDateFormat("EEE\nd", Locale.UK).format(days[i].time))
                hdr.setInt(CELLS[i], "setBackgroundColor", 0)
            }
            rv.addView(R.id.grid, hdr)
            for (s in 0..3) {
                val row = RemoteViews(c.packageName, R.layout.w_row)
                row.setTextViewText(R.id.lbl, "${Store.BLOCKS[s].first}-${Store.BLOCKS[s].second}")
                for (i in 0..6) {
                    val info = Store.info(Store.ymd(days[i]) + "|" + s)
                    row.setTextViewText(CELLS[i], info?.first ?: "")
                    row.setInt(CELLS[i], "setBackgroundColor", info?.second ?: 0x22FFFFFF)
                }
                rv.addView(R.id.grid, row)
            }
            val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            rv.setOnClickPendingIntent(R.id.root, open)
            return rv
        }
    }
}
