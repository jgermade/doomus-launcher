package com.doomus.launcher.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.doomus.launcher.model.AppearanceSettings
import com.doomus.launcher.model.CustomIconSpec
import com.doomus.launcher.model.DesktopGridConfig
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.DesktopOperations
import com.doomus.launcher.model.GeneralSettings
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.LauncherLayout
import com.doomus.launcher.model.Placement
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object LauncherLayoutSerializer : Serializer<LauncherLayout> {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val defaultValue: LauncherLayout = LauncherLayout()

    override suspend fun readFrom(input: InputStream): LauncherLayout {
        val text = input.readBytes().decodeToString()
        if (text.isBlank()) return defaultValue
        return try {
            json.decodeFromString<LauncherLayout>(text)
        } catch (e: SerializationException) {
            throw CorruptionException("Unable to deserialize LauncherLayout", e)
        }
    }

    override suspend fun writeTo(t: LauncherLayout, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}

class LayoutRepository(
    private val dataStore: DataStore<LauncherLayout>,
) {
    val layout: Flow<LauncherLayout> = dataStore.data

    suspend fun setPanelItems(items: List<Item>) {
        dataStore.updateData { current ->
            current.copy(panelItems = items)
        }
    }

    suspend fun updatePanelItems(transform: (List<Item>) -> List<Item>) {
        dataStore.updateData { current ->
            current.copy(panelItems = transform(current.panelItems))
        }
    }

    suspend fun setPinnedLayout(
        pinnedRows: Int,
        pinnedSlots: List<Item?>,
        drawerGroups: List<Item.Group>,
    ) {
        dataStore.updateData { current ->
            current.copy(
                pinnedRows = pinnedRows,
                pinnedSlots = pinnedSlots,
                drawerGroups = drawerGroups,
            )
        }
    }

    suspend fun setDesktopItems(items: List<DesktopItem>) {
        dataStore.updateData { current ->
            current.copy(desktopItems = items)
        }
    }

    suspend fun updateDesktopItems(transform: (List<DesktopItem>) -> List<DesktopItem>) {
        dataStore.updateData { current ->
            current.copy(desktopItems = transform(current.desktopItems))
        }
    }

    suspend fun appendDesktopWidget(
        appWidgetId: Int,
        desiredPlacement: Placement,
        desktopRows: Int,
    ) {
        dataStore.updateData { current ->
            val grid = DesktopGridConfig(
                columns = current.appearance.gridColumns,
                rows = desktopRows.coerceAtLeast(4),
            )
            val updated = DesktopOperations.addWidget(
                items = current.desktopItems,
                appWidgetId = appWidgetId,
                desiredPlacement = desiredPlacement,
                grid = grid,
            )
            current.copy(desktopItems = updated)
        }
    }

    suspend fun setGeneralSettings(general: GeneralSettings) {
        dataStore.updateData { current ->
            current.copy(general = general)
        }
    }

    suspend fun setAppearance(appearance: AppearanceSettings) {
        val clamped = appearance.clamped()
        dataStore.updateData { current ->
            current.copy(appearance = clamped)
        }
    }

    suspend fun setCustomIcon(storageKey: String, spec: CustomIconSpec?) {
        dataStore.updateData { current ->
            val updated = current.customIcons.toMutableMap()
            if (spec == null) {
                updated.remove(storageKey)
            } else {
                updated[storageKey] = spec
            }
            current.copy(customIcons = updated)
        }
    }

    suspend fun replaceLayout(layout: LauncherLayout) {
        val sanitized = layout.copy(
            pinnedRows = layout.pinnedRows.coerceIn(
                LauncherLayout.MIN_PINNED_ROWS,
                LauncherLayout.MAX_PINNED_ROWS,
            ),
            appearance = layout.appearance.clamped(),
        )
        dataStore.updateData { sanitized }
    }

    companion object {
        private const val DATA_STORE_FILE_NAME = "doomus_layout.json"

        fun create(context: Context, scope: CoroutineScope): LayoutRepository {
            val dataStore = DataStoreFactory.create(
                serializer = LauncherLayoutSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
                scope = scope,
                produceFile = { context.dataStoreFile(DATA_STORE_FILE_NAME) },
            )
            return LayoutRepository(dataStore)
        }
    }
}
