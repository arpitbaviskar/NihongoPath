package com.example.japancompanion

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.LocalDate

class DailyWordWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_FLIP) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(android.content.ComponentName(context, DailyWordWidget::class.java))
            ids.forEach { render(context, manager, it, toggle = true) }
        }
    }

    companion object {
        const val ACTION_FLIP = "com.example.japancompanion.FLIP_CARD"

        fun render(context: Context, manager: AppWidgetManager, widgetId: Int, toggle: Boolean = false) {
            val prefs = context.getSharedPreferences("japan_companion", Context.MODE_PRIVATE)
            val word = WordOfDay.forToday()
            val today = LocalDate.now().toString()
            val revealed = if (prefs.getString("widget_day", null) == today) prefs.getBoolean("widget_revealed", false) else false
            if (toggle) {
                prefs.edit().putString("widget_day", today).putBoolean("widget_revealed", !revealed).apply()
            }
            val shown = if (toggle) !revealed else revealed
            val views = RemoteViews(context.packageName, R.layout.daily_word_widget)
            views.setTextViewText(R.id.widget_word, word.kanji)
            views.setTextViewText(R.id.widget_reading, "${word.kana} · ${word.romaji}")
            views.setTextViewText(R.id.widget_meaning, if (shown) word.meaning else "Tap Reveal to see the meaning")
            views.setTextViewText(R.id.widget_flip, if (shown) "Hide" else "Reveal")
            val flip = PendingIntent.getBroadcast(
                context, widgetId, Intent(context, DailyWordWidget::class.java).setAction(ACTION_FLIP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_flip, flip)
            val open = PendingIntent.getActivity(context, widgetId, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, open)
            manager.updateAppWidget(widgetId, views)
            if (prefs.getString("widget_day", null) != today) prefs.edit().putString("widget_day", today).putBoolean("widget_revealed", false).apply()
        }
    }
}
