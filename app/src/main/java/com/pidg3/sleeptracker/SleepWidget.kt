package com.pidg3.sleeptracker

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.TypefaceSpan
import android.widget.RemoteViews
import java.time.Duration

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
                setTextViewText(R.id.year_average, styled(context, stats.yearAverage))
                setTextViewText(R.id.week_average, styled(context, stats.weekAverage))
                setOnClickPendingIntent(android.R.id.background, openApp)
            }
        }

        /** "7h 42m" with small, quiet units, so the digits stand out. */
        private fun styled(context: Context, average: Duration?): CharSequence {
            // The non-breaking space makes a tight fit shrink the text, not wrap the minutes away.
            val text = SpannableString(average?.pretty()?.replace(' ', '\u00A0') ?: "–")
            text.forEachIndexed { i, char ->
                if (char == 'h' || char == 'm') {
                    listOf(
                        RelativeSizeSpan(0.6f),
                        TypefaceSpan("sans-serif"),
                        ForegroundColorSpan(context.getColor(R.color.ink_muted)),
                    ).forEach { text.setSpan(it, i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
                }
            }
            return text
        }
    }
}
