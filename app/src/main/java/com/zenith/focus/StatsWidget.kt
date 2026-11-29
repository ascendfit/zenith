package com.zenith.focus

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widget: today's focus time, daily goal and streak. Data is pushed by the web UI. */
class StatsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) manager.updateAppWidget(id, build(context))
    }

    companion object {
        private fun fmt(m: Int): String {
            if (m < 60) return "${m}m"
            val h = m / 60
            val r = m % 60
            return if (r == 0) "${h}h" else "${h}h ${r}m"
        }

        fun build(c: Context): RemoteViews {
            val sp = c.getSharedPreferences("zenith_stats", Context.MODE_PRIVATE)
            val v = RemoteViews(c.packageName, R.layout.stats_widget)
            v.setTextViewText(R.id.w_main, fmt(sp.getInt("today", 0)) + " / " + fmt(sp.getInt("goal", 120)))
            v.setTextViewText(R.id.w_sub, sp.getInt("streak", 0).toString() + " day streak · " + (sp.getString("level", "Lv 1") ?: "Lv 1"))
            val open = PendingIntent.getActivity(
                c, 0, Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            v.setOnClickPendingIntent(R.id.widget_root, open)
            return v
        }

        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, StatsWidget::class.java))
            for (id in ids) m.updateAppWidget(id, build(c))
        }
    }
}
