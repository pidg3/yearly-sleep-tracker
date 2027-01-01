package com.pidg3.sleeptracker

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class SleepWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, render(context))
    }

    companion object {
        fun updateAll(context: Context) {
            AppWidgetManager.getInstance(context)
                .updateAppWidget(ComponentName(context, SleepWidget::class.java), render(context))
        }

        private fun render(context: Context): RemoteViews {
            val stats = SleepStore(context).stats()
            val openApp = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
            return RemoteViews(context.packageName, R.layout.sleep_widget).apply {
                setTextViewText(R.id.year_average, stats.yearAverage?.pretty() ?: "–")
                setTextViewText(R.id.week_average, stats.weekAverage?.pretty() ?: "–")
                setOnClickPendingIntent(android.R.id.background, openApp)
            }
        }
    }
}
