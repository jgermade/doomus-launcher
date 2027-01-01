package com.doomus.launcher.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class LayoutBackupPayload(
    val version: Int = CURRENT_VERSION,
    val layout: LauncherLayout,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

object LayoutBackup {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    /**
     * Serializes [layout] into a portable JSON backup string.
     * App widget IDs are omitted because Android widget bindings are host- and install-specific.
     */
    fun encode(layout: LauncherLayout): String {
        val portable = layout.copy(
            pinnedRows = layout.pinnedRows.coerceIn(
                LauncherLayout.MIN_PINNED_ROWS,
                LauncherLayout.MAX_PINNED_ROWS,
            ),
            desktopItems = layout.desktopItems.filterIsInstance<DesktopItem.Shortcut>(),
            appearance = layout.appearance.clamped(),
        )
        return json.encodeToString(LayoutBackupPayload(layout = portable))
    }

    /**
     * Decodes and sanitizes a JSON backup string (accepting either [LayoutBackupPayload] or a raw
     * [LauncherLayout] payload). Strips non-portable widget entries and clamps settings bounds.
     */
    fun decodeForRestore(jsonText: String): Result<LauncherLayout> = runCatching {
        require(jsonText.isNotBlank()) { "Backup file is empty" }
        val rawLayout = try {
            val payload = json.decodeFromString<LayoutBackupPayload>(jsonText)
            require(payload.version >= 1) { "Unsupported backup version ${payload.version}" }
            payload.layout
        } catch (_: Exception) {
            json.decodeFromString<LauncherLayout>(jsonText)
        }
        rawLayout.copy(
            pinnedRows = rawLayout.pinnedRows.coerceIn(
                LauncherLayout.MIN_PINNED_ROWS,
                LauncherLayout.MAX_PINNED_ROWS,
            ),
            desktopItems = rawLayout.desktopItems.filterIsInstance<DesktopItem.Shortcut>(),
            appearance = rawLayout.appearance.clamped(),
        )
    }
}
