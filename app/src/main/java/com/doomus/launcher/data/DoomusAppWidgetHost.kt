package com.doomus.launcher.data

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context

class DoomusAppWidgetHost(
    context: Context,
    hostId: Int = HOST_ID,
) : AppWidgetHost(context, hostId) {

    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?,
    ): AppWidgetHostView = DoomusAppWidgetHostView(context)

    companion object {
        const val HOST_ID = 0x444F4F4D // "DOOM"
    }
}
