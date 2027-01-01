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
    val panelItems: List<Item> = emptyList(),
    val desktopItems: List<DesktopItem> = emptyList(),
)

data class AppInfo(
    val key: ComponentKey,
    val label: String,
)
