package com.doomus.launcher.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class WidgetBackupEntry(
    val providerPackage: String,
    val providerClass: String,
    val userSerial: Long = 0L,
    val placement: Placement,
)

@Serializable
data class LayoutBackupPayload(
    val version: Int = CURRENT_VERSION,
    val layout: LauncherLayout,
    val widgets: List<WidgetBackupEntry> = emptyList(),
) {
    companion object {
        const val CURRENT_VERSION = 2
    }
}

data class DecodedLayoutBackup(
    val layout: LauncherLayout,
    val widgets: List<WidgetBackupEntry>,
)

object LayoutBackup {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    /**
     * Serializes [layout] into a portable JSON backup string.
     * Raw Android widget IDs are omitted from `layout.desktopItems` and instead exported as
     * portable [WidgetBackupEntry] provider descriptors resolved via [widgetProviderLookup].
     */
    fun encode(
        layout: LauncherLayout,
        widgetProviderLookup: (appWidgetId: Int) -> ComponentKey? = { null },
    ): String {
        val widgetEntries = layout.desktopItems
            .filterIsInstance<DesktopItem.Widget>()
            .mapNotNull { widget ->
                val provider = widgetProviderLookup(widget.appWidgetId) ?: return@mapNotNull null
                if (provider.packageName.isBlank() || provider.className.isBlank()) {
                    return@mapNotNull null
                }
                WidgetBackupEntry(
                    providerPackage = provider.packageName,
                    providerClass = provider.className,
                    userSerial = provider.userSerial,
                    placement = widget.placement,
                )
            }

        val portable = layout.copy(
            pinnedRows = layout.pinnedRows.coerceIn(
                LauncherLayout.MIN_PINNED_ROWS,
                LauncherLayout.MAX_PINNED_ROWS,
            ),
            desktopItems = layout.desktopItems.filterIsInstance<DesktopItem.Shortcut>(),
            appearance = layout.appearance.clamped(),
        )
        return json.encodeToString(
            LayoutBackupPayload(
                layout = portable,
                widgets = widgetEntries,
            ),
        )
    }

    /**
     * Decodes and sanitizes a JSON backup string (accepting v1/v2 [LayoutBackupPayload] or a raw
     * [LauncherLayout] payload), returning the sanitized layout and any portable widget entries.
     */
    fun decodeBackup(jsonText: String): Result<DecodedLayoutBackup> = runCatching {
        require(jsonText.isNotBlank()) { "Backup file is empty" }
        val (rawLayout, rawWidgets) = try {
            val payload = json.decodeFromString<LayoutBackupPayload>(jsonText)
            require(payload.version >= 1) { "Unsupported backup version ${payload.version}" }
            payload.layout to payload.widgets
        } catch (_: Exception) {
            json.decodeFromString<LauncherLayout>(jsonText) to emptyList()
        }
        val sanitizedLayout = rawLayout.copy(
            pinnedRows = rawLayout.pinnedRows.coerceIn(
                LauncherLayout.MIN_PINNED_ROWS,
                LauncherLayout.MAX_PINNED_ROWS,
            ),
            desktopItems = rawLayout.desktopItems.filterIsInstance<DesktopItem.Shortcut>(),
            appearance = rawLayout.appearance.clamped(),
        )
        val sanitizedWidgets = rawWidgets.mapNotNull { entry ->
            if (entry.providerPackage.isBlank() || entry.providerClass.isBlank()) {
                null
            } else {
                entry.copy(
                    placement = Placement(
                        page = entry.placement.page.coerceAtLeast(0),
                        x = entry.placement.x.coerceAtLeast(0),
                        y = entry.placement.y.coerceAtLeast(0),
                        width = entry.placement.width.coerceAtLeast(1),
                        height = entry.placement.height.coerceAtLeast(1),
                    ),
                )
            }
        }
        DecodedLayoutBackup(
            layout = sanitizedLayout,
            widgets = sanitizedWidgets,
        )
    }

    /**
     * Convenience wrapper returning only the sanitized [LauncherLayout].
     */
    fun decodeForRestore(jsonText: String): Result<LauncherLayout> =
        decodeBackup(jsonText).map { it.layout }
}
