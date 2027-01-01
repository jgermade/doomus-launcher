package com.doomus.launcher.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.RemoteViews
import com.doomus.launcher.R

class DoomusClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val style = DoomusWidgetStyle.read(context)
        val openClockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN_CLOCK,
            openClockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_doomus_clock).apply {
                DoomusWidgetStyle.applyCardBackground(this, style.bgColor)
                setTextColor(R.id.clock_time, DoomusWidgetStyle.primaryTextArgb(style.textColor))
                setTextColor(R.id.clock_date, DoomusWidgetStyle.secondaryTextArgb(style.textColor))
                setOnClickPendingIntent(R.id.clock_widget_root, pendingIntent)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        private const val REQUEST_OPEN_CLOCK = 4001
    }
}
