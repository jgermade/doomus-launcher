package com.doomus.launcher.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.doomus.launcher.R
import com.doomus.launcher.model.AppearanceSettings

data class DoomusWidgetStyleConfig(
    val bgColor: Long = AppearanceSettings.DEFAULT_WIDGET_BG_COLOR,
    val textColor: Long = AppearanceSettings.DEFAULT_WIDGET_TEXT_COLOR,
    val accentColor: Long = AppearanceSettings.DEFAULT_ACCENT_COLOR,
)

object DoomusWidgetStyle {

    private const val PREFS_NAME = "doomus_widget_style"
    private const val KEY_BG_COLOR = "bg_color"
    private const val KEY_TEXT_COLOR = "text_color"
    private const val KEY_ACCENT_COLOR = "accent_color"

    fun read(context: Context): DoomusWidgetStyleConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return DoomusWidgetStyleConfig(
            bgColor = prefs.getLong(KEY_BG_COLOR, AppearanceSettings.DEFAULT_WIDGET_BG_COLOR),
            textColor = prefs.getLong(KEY_TEXT_COLOR, AppearanceSettings.DEFAULT_WIDGET_TEXT_COLOR),
            accentColor = prefs.getLong(KEY_ACCENT_COLOR, AppearanceSettings.DEFAULT_ACCENT_COLOR),
        )
    }

    fun writeAndRefresh(context: Context, style: DoomusWidgetStyleConfig) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_BG_COLOR, style.bgColor)
            .putLong(KEY_TEXT_COLOR, style.textColor)
            .putLong(KEY_ACCENT_COLOR, style.accentColor)
            .apply()
        refreshAllBuiltinWidgets(context)
    }

    fun applyCardBackground(views: RemoteViews, bgColor: Long) {
        val alpha = ((bgColor ushr 24) and 0xFFL).toInt()
        if (alpha <= 0) {
            views.setViewVisibility(R.id.widget_bg_image, View.GONE)
            return
        }
        val opaqueRgb = (0xFF000000L or (bgColor and 0x00FFFFFFL)).toInt()
        views.setViewVisibility(R.id.widget_bg_image, View.VISIBLE)
        views.setInt(R.id.widget_bg_image, "setColorFilter", opaqueRgb)
        views.setInt(R.id.widget_bg_image, "setImageAlpha", alpha)
    }

    fun applyCalendarHeader(views: RemoteViews, accentColor: Long) {
        val opaqueAccent = (0xFF000000L or (accentColor and 0x00FFFFFFL)).toInt()
        views.setInt(R.id.calendar_header_image, "setColorFilter", opaqueAccent)
        views.setInt(R.id.calendar_header_image, "setImageAlpha", 255)
        val headerTextColor = if (AppearanceSettings.isLightColor(accentColor)) {
            Color.parseColor("#0D1117")
        } else {
            Color.WHITE
        }
        views.setTextColor(R.id.calendar_month, headerTextColor)
    }

    fun primaryTextArgb(textColor: Long): Int =
        (0xFF000000L or (textColor and 0x00FFFFFFL)).toInt()

    fun secondaryTextArgb(textColor: Long): Int =
        (0xB8000000L or (textColor and 0x00FFFFFFL)).toInt()

    fun refreshAllBuiltinWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val clockIds = manager.getAppWidgetIds(
            ComponentName(context, DoomusClockWidgetProvider::class.java),
        )
        if (clockIds.isNotEmpty()) {
            DoomusClockWidgetProvider().onUpdate(context, manager, clockIds)
        }
        val minimalIds = manager.getAppWidgetIds(
            ComponentName(context, DoomusMinimalClockWidgetProvider::class.java),
        )
        if (minimalIds.isNotEmpty()) {
            DoomusMinimalClockWidgetProvider().onUpdate(context, manager, minimalIds)
        }
        val calendarIds = manager.getAppWidgetIds(
            ComponentName(context, DoomusCalendarWidgetProvider::class.java),
        )
        if (calendarIds.isNotEmpty()) {
            DoomusCalendarWidgetProvider().onUpdate(context, manager, calendarIds)
        }
    }
}
