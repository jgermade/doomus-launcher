package com.doomus.launcher.model

import kotlinx.serialization.Serializable

@Serializable
data class ComponentKey(
    val packageName: String,
    val className: String,
    val userSerial: Long,
)

@Serializable
sealed interface Item {
    @Serializable
    data class App(val key: ComponentKey) : Item

    @Serializable
    data class Group(
        val id: String,
        val name: String,
        val apps: List<ComponentKey>,
        val anchorKey: ComponentKey? = null,
    ) : Item
}

@Serializable
data class Placement(
    val page: Int,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

@Serializable
sealed interface DesktopItem {
    val placement: Placement

    @Serializable
    data class Shortcut(
        val item: Item,
        override val placement: Placement,
    ) : DesktopItem

    @Serializable
    data class Widget(
        val appWidgetId: Int,
        override val placement: Placement,
    ) : DesktopItem
}

@Serializable
data class LauncherLayout(
    val pinnedRows: Int = DEFAULT_PINNED_ROWS,
    val pinnedSlots: List<Item?> = emptyList(),
    val drawerGroups: List<Item.Group> = emptyList(),
    val panelItems: List<Item> = emptyList(),
    val desktopItems: List<DesktopItem> = emptyList(),
) {
    companion object {
        const val DEFAULT_PINNED_ROWS = 1
        const val MIN_PINNED_ROWS = 1
        const val MAX_PINNED_ROWS = 4
    }
}

data class AppInfo(
    val key: ComponentKey,
    val label: String,
)
