# doomus-launcher Roadmap (2027-01-01)

## Goal

Build a custom Android launcher from scratch that addresses the main pain points of existing launchers like Lawnchair:

- Dock and app drawer unified as **one single component**.
- Create, edit, and dissolve app groups **purely by dragging**, without leaving the drawer.
- A dedicated drag zone to transition smoothly to the desktop without releasing the item.
- Full home screen widget support.

## Tech stack

- Kotlin & Jetpack Compose (`minSdk = 29`, `targetSdk = 35`, `compileSdk = 35`)
- `LauncherApps` for listing, launching, and observing installed apps
- `AppWidgetHost` / `AppWidgetManager` for widgets
- Jetpack DataStore + `kotlinx.serialization` for persistence

## Design

### Panel (dock + app drawer)

| State | Content |
|---|---|
| Closed | First row (dock) |
| Half (optional) | 2 or 3 rows |
| Open | All apps + search bar; widgets tab |

### Drag gestures

| Action | Result |
|---|---|
| Drop on the center of an app (after ~300 ms hover) | Creates a group |
| Drop between apps | Reorders items |
| Hover over a group | Opens the group to place the item inside |
| Drag an app out of a group | Removes it; if only one app remains, the group dissolves |
| Drag to the "Desktop" zone | Collapses the panel without releasing the dragged item |

### Data model

```kotlin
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

// Panel: ordered List<Item>; the dock consists of the first N items.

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
```

## Phases

### Phase 0: Foundation
- [x] Project with `HOME` + `DEFAULT` intent filter (`com.doomus.launcher`)
- [x] List, launch, and detect app installs, updates, and uninstalls via `LauncherApps`
- [x] Bounded memory icon cache with background loading and invalidation

### Phase 1: Unified panel
- [x] Panel driven by `anchoredDraggable`
- [x] Drag-to-reorder items
- [x] Create, edit, and dissolve groups by dragging
- [x] Search bar
- [x] Persist panel order with DataStore + `kotlinx.serialization`

**Exit criterion:** grouping and reordering feel reliable, with no accidental groups.

### Phase 2: Desktop
- [x] Cell-based grid supporting variable item sizes
- [x] Multi-page pager
- [x] Transition drop zone from panel to desktop (root drag overlay)
- [x] Move and remove desktop items

### Phase 3: Widgets
- [x] Widget picker tab inside the panel
- [x] Allocate ID, request bind permission, and run configuration activity
- [x] Place and remove widgets (freeing IDs via `deleteAppWidgetId`)
- [x] Resize widgets
- [x] Resolve touch conflicts between long-press, scroll, paging, and panel drag

### Phase 4: Polish
- [x] Settings (rows, columns, icon size, colors, transparency)
- [x] Icon packs
- [ ] Notification dots (deferred: Play Protect blocks sideloaded `NotificationListenerService`)
- [x] Layout backup and restore

## Schedule

```mermaid
gantt
    title doomus-launcher Project Plan
    dateFormat YYYY-MM-DD
    section Phase 0: Foundation
    Project setup & HOME intent filter   :p0a, 2027-01-01, 2d
    LauncherApps & icon cache            :p0b, after p0a, 3d
    section Phase 1: Unified Panel
    Anchored draggable panel             :p1a, after p0b, 4d
    Drag reorder & grouping gestures     :p1b, after p1a, 7d
    Search & DataStore persistence       :p1c, after p1b, 3d
    section Phase 2: Desktop
    Variable-size grid & pages           :p2a, after p1c, 5d
    Panel-to-desktop drag transition     :p2b, after p2a, 5d
    section Phase 3: Widgets
    Widget picker & AppWidgetHost setup  :p3a, after p2b, 5d
    Resize & touch conflict resolution   :p3b, after p3a, 5d
    section Phase 4: Polish
    Settings, icon packs & badges        :p4a, after p3b, 7d
    Layout backup & restore              :p4b, after p4a, 3d
```

## Limitations and risks

- System recents screen and system gesture animations belong to Android; a regular launcher app cannot replace them.
- Distinguishing "group" from "reorder" requires tuning hit zones and hover thresholds on a real device.
- Opening the panel from the bottom edge can conflict with Android gesture navigation; edge-to-edge `WindowInsets` and gesture exclusion/margins must be tuned carefully.
- Widgets embedded via `AndroidView` (`AppWidgetHostView`) often intercept scroll and long-press events; a custom `AppWidgetHostView` subclass will be needed in Phase 3 to intercept long-press cleanly.
