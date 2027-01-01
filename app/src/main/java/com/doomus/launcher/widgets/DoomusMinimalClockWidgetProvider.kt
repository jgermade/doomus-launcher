package com.doomus.launcher.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.RemoteViews
import com.doomus.launcher.R

class DoomusMinimalClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val style = DoomusWidgetStyle.read(context)
        val primaryColor = DoomusWidgetStyle.primaryTextArgb(style.textColor)
        val secondaryColor = DoomusWidgetStyle.secondaryTextArgb(style.textColor)
        val openClockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN_MINIMAL_CLOCK,
            openClockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(
                context.packageName,
                R.layout.widget_doomus_clock_minimal,
            ).apply {
                DoomusWidgetStyle.applyCardBackground(this, style.bgColor)
                setTextColor(R.id.clock_minimal_hours, primaryColor)
                setTextColor(R.id.clock_minimal_colon, secondaryColor)
                setTextColor(R.id.clock_minimal_minutes, primaryColor)
                setOnClickPendingIntent(R.id.clock_minimal_widget_root, pendingIntent)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        private const val REQUEST_OPEN_MINIMAL_CLOCK = 4003
    }
}
