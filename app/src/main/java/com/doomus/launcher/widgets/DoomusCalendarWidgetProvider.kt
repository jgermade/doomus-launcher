package com.doomus.launcher.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.doomus.launcher.R

class DoomusCalendarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val style = DoomusWidgetStyle.read(context)
        val openCalendarIntent = Intent.makeMainSelectorActivity(
            Intent.ACTION_MAIN,
            Intent.CATEGORY_APP_CALENDAR,
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN_CALENDAR,
            openCalendarIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_doomus_calendar).apply {
                DoomusWidgetStyle.applyCardBackground(this, style.bgColor)
                DoomusWidgetStyle.applyCalendarHeader(this, style.accentColor)
                setTextColor(
                    R.id.calendar_day_number,
                    DoomusWidgetStyle.primaryTextArgb(style.textColor),
                )
                setTextColor(
                    R.id.calendar_weekday,
                    DoomusWidgetStyle.secondaryTextArgb(style.textColor),
                )
                setOnClickPendingIntent(R.id.calendar_widget_root, pendingIntent)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        private const val REQUEST_OPEN_CALENDAR = 4002
    }
}
