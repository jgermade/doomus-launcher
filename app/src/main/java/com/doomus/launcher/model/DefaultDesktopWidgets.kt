package com.doomus.launcher.model

/**
 * Pure domain definition of the default built-in widgets placed on a fresh installation:
 * - Date (Calendar 1x1) at the top-left of page 0.
 * - Time (Minimal Clock 2x1, time only without date) at the top-right of page 0.
 */
object DefaultDesktopWidgets {

    const val CALENDAR_PROVIDER_CLASS = "com.doomus.launcher.widgets.DoomusCalendarWidgetProvider"
    const val MINIMAL_CLOCK_PROVIDER_CLASS = "com.doomus.launcher.widgets.DoomusMinimalClockWidgetProvider"

    fun shouldSeedInitialWidgets(
        alreadySeeded: Boolean,
        layout: LauncherLayout,
    ): Boolean {
        if (alreadySeeded) return false
        return layout.desktopItems.isEmpty() &&
            layout.pinnedSlots.all { it == null } &&
            layout.drawerGroups.isEmpty() &&
            layout.panelItems.isEmpty()
    }

    fun initialEntries(
        packageName: String,
        columns: Int = AppearanceSettings.DEFAULT_GRID_COLUMNS,
        userSerial: Long = 0L,
    ): List<WidgetBackupEntry> {
        val safeColumns = columns.coerceAtLeast(3)
        val clockWidth = 2
        val clockX = (safeColumns - clockWidth).coerceAtLeast(1)
        return listOf(
            WidgetBackupEntry(
                providerPackage = packageName,
                providerClass = CALENDAR_PROVIDER_CLASS,
                userSerial = userSerial,
                placement = Placement(
                    page = 0,
                    x = 0,
                    y = 0,
                    width = 1,
                    height = 1,
                ),
            ),
            WidgetBackupEntry(
                providerPackage = packageName,
                providerClass = MINIMAL_CLOCK_PROVIDER_CLASS,
                userSerial = userSerial,
                placement = Placement(
                    page = 0,
                    x = clockX,
                    y = 0,
                    width = clockWidth,
                    height = 1,
                ),
            ),
        )
    }
}
