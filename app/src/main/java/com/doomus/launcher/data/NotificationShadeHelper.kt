package com.doomus.launcher.data

import android.annotation.SuppressLint
import android.content.Context
import kotlin.math.abs

object NotificationShadeHelper {

    /**
     * Expands the Android system notification shade using StatusBarManager.
     * Requires android.permission.EXPAND_STATUS_BAR in AndroidManifest.xml.
     */
    @SuppressLint("WrongConstant", "PrivateApi")
    fun expand(context: Context): Boolean {
        return try {
            val statusBarService = context.getSystemService("statusbar") ?: return false
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expandMethod = statusBarManager.getMethod("expandNotificationsPanel")
            expandMethod.invoke(statusBarService)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Returns true when a pointer displacement ([dx], [dy]) represents an intentional downward
     * swipe that should open the notification shade rather than a horizontal page swipe.
     */
    fun isPullDownGesture(
        dx: Float,
        dy: Float,
        thresholdPx: Float,
    ): Boolean = dy >= thresholdPx && dy > abs(dx) * 1.5f
}
