# Volt Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace Nook's four themes with one designed look, "Volt", on every screen, with six accent colours.

**Architecture:** Foundation first (theme, type, shared pieces, app frame), then the grid model, then one screen group per task, all on `main`. The three photo grids move from Paging to plain lists, so a day's size is known and tiles can be shaped.

**Tech Stack:** Kotlin, Jetpack Compose, Material3, Hilt, Room, DataStore, Coil, Media3. Modules `:app`, `:data`, `:media`.

**Spec:** `design/2026-12-09-volt-redesign-design.md`. Read it first. Mockups (local): `.superpowers/brainstorm/72333-1796768214/content/volt-final-tabs.html`. Where they differ, the spec wins.

## Global Constraints

- **Never commit or push.** Each task ends by leaving its changes in the working tree. This overrides any skill that says to commit.
- Android 11+ (minSdk unchanged), no new libraries.
- Background `#050505`; surface `#171715`; dividers `#1E1E1B`, outlines `#33332F`; text `#F4F4EE`, secondary `#8A8A82`; text on accent `#000000`; destructive `#FF5C4D`; warning stays `WarningAmber`.
- Accents: Lime `#D4FF3F` (default), Cyan `#3FE8FF`, Orange `#FF9F2E`, Pink `#FF6FD0`, Violet `#B99CFF`, White `#F4F4EE`. "Lime" in mockups means the chosen accent.
- Headings: Barlow Condensed ExtraBold, uppercase; titles about 36sp, hero numbers up to 64sp. Labels and metadata: JetBrains Mono, uppercase, letter-spaced, never below 11sp. Body: system font, sentence case.
- Uppercase is applied when drawing only; `strings.xml` stays sentence case.
- Pill buttons, 8dp photo corners, 12–22dp panels. No glass, blur, glow or gradients (the viewer scrim is the one exception).
- Motion 180–260ms; the system "Remove animations" setting turns it off.
- Text stays readable and unclipped at the largest system font size.
- No current action disappears or gets harder to find.
- Every new string goes in `app/src/main/res/values/strings.xml`.

## Review Focus

1. **Censor mode on:** every new place that draws a user's photo (selection tray, album blocks, viewer strip, backup previews, share previews) is blurred. Pinned by Task 2's `VaultThumbnail`, the only new way to draw one, and checked in Tasks 5, 6, 8, 10 and 12.
2. **Photo in a locked album:** never appears in the backup previews or an album block (Task 10 test).
3. **A day shrinks after a delete or filter** (5 → 4 → 3 → 2 → 1): the shape follows and list keys stay unique (Task 4 test).
4. **Long press or drag on the stacked pair in a 3-item day:** a press picks only the pressed photo; a drag across takes both (Task 4 test).
5. **Updating from 0.2.0:** a saved accent such as White is not carried over; the user starts on Lime (Task 1 test).

## Paths used below

- `APP` = `app/src/main/kotlin/io/github/kibyte_crew/nook`
- `APPTEST` = `app/src/test/kotlin/io/github/kibyte_crew/nook` (new)
- `DATA` = `data/src/main/kotlin/io/github/kibyte_crew/nook/data`
- `DATATEST` = `data/src/test/kotlin/io/github/kibyte_crew/nook/data`
- **CHECK** = `./gradlew ktlintCheck detekt lint testDebugUnitTest assembleDebug` → `BUILD SUCCESSFUL`
- **LOOK** = `./gradlew installDebug` on an emulator or phone, open the screens named, compare with the mockup. If no device is available, say so in the report; do not mark it done.

---

### Task 1: Volt colours and accent setting; themes removed

**Files:**
- Modify: `DATA/datastore/SettingsRepository.kt`, `APP/ui/designsystem/Theme.kt`, `APP/MainActivity.kt`, `APP/ui/share/ShareReceiverActivity.kt`, `APP/ui/settings/{SettingsScreen,SettingsViewModel}.kt`, `APP/ui/onboarding/{OnboardingScreen,OnboardingViewModel}.kt`, and every file the compiler then flags
- Delete: `APP/ui/designsystem/{Glass,ThemeTransition,Fonts}.kt`, the five files in `app/src/main/res/font/`, the five `*-OFL.txt` in `app/src/main/assets/licenses/`
- Test: `DATATEST/datastore/AccentSettingTest.kt`

**Interfaces — Produces:**
- `enum class AccentColor { LIME, CYAN, ORANGE, PINK, VIOLET, WHITE }`
- `NookSettings.accent: AccentColor = AccentColor.LIME`; `SettingsRepository.setAccent(value: AccentColor)`
- `@Composable fun NookTheme(accent: AccentColor = AccentColor.LIME, content: @Composable () -> Unit)`
- `val AccentColor.color: Color`
- `object Volt { val Background; val Surface; val Divider; val Outline; val Text; val TextDim; val Destructive }` (all `Color`). The accent is `MaterialTheme.colorScheme.primary`.

- [ ] **Step 1: Baseline.** Run CHECK before changing anything. Report any failure that is already there.
- [ ] **Step 2: Write the failing test.** Build `PreferencesSettingsRepository` over `PreferenceDataStoreFactory.create` on a `TemporaryFolder` file:
  - `a new install is lime`: `settings.first().accent == LIME`
  - `the old accent is not carried over`: write `stringPreferencesKey("accent") = "WHITE"` and `stringPreferencesKey("theme") = "AURORA"` → accent is `LIME`
  - `a chosen accent is kept`: `setAccent(PINK)` → `PINK`
  - `an unknown stored value is lime`: `stringPreferencesKey("volt_accent") = "TEAL"` → `LIME`
- [ ] **Step 3:** Run `./gradlew :data:testDebugUnitTest --tests '*AccentSettingTest'` → fails to compile (`LIME` default / key missing).
- [ ] **Step 4: Data.** New enum, stored under the new key `volt_accent`. Remove `AppTheme`, `AppFont`, `theme`, `glassTint`, `font`, their setters, keys and defaults. Old keys are simply never read. Run the test → passes.
- [ ] **Step 5: Theme.** `Theme.kt` becomes one `darkColorScheme` from `Volt` with `primary = accent.color`, `onPrimary = Black`, `error = Destructive`. Keep `WarningAmber`, `SuccessGreen`, `enableDarkEdgeToEdge`. Remove `Look`, `LocalAppTheme`, `LocalLightLook`, `LocalAccentBrush`, `backdrop()`, `OnPhotos`, orbs.
- [ ] **Step 6: Callers.** Both activities collect `settings.map { it.accent }`. Replace `backdrop()` with `background(Volt.Background)`, accent brush with `colorScheme.primary`, glass modifiers with a flat `Volt.Surface` fill. Delete the theme, glass slider, font and old accent pickers; leave a plain row of six accent swatches in Settings (Task 9 restyles it). Onboarding preferences keeps only default quality. Remove the five deleted fonts from `FontLicences.kt`.
- [ ] **Step 7:** Run CHECK → passes. `grep -rnE 'AppTheme|AppFont|glass|LocalAccentBrush|backdrop\(' APP DATA` → nothing.

### Task 2: Fonts, type and shared pieces

**Files:**
- Create: `app/src/main/res/font/barlow_condensed_extrabold.ttf`, `jetbrains_mono.ttf`; `app/src/main/assets/licenses/{barlow_condensed,jetbrains_mono}-OFL.txt`; `APP/ui/designsystem/{VoltType,VoltPieces}.kt`
- Modify: `APP/ui/settings/FontLicences.kt`, `APP/ui/designsystem/{Theme,Components,Sheets,Menu,Motion,ItemTransition,Depth,Compression,SelectionState}.kt`

**Interfaces — Consumes:** `Volt`, `NookTheme` (Task 1).
**Produces:**
- `VoltHeading(text: String, modifier: Modifier = Modifier, size: TextUnit = 36.sp, color: Color = Volt.Text)`
- `VoltLabel(text: String, modifier: Modifier = Modifier, color: Color = Volt.TextDim, size: TextUnit = 11.sp)`
- `VoltButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, destructive: Boolean = false)`
- `<T> VoltSegments(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier)`
- `BigNumberHeader(number: String, title: String, detail: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary)`
- `VaultThumbnail(id: ItemId, file: File, modifier: Modifier = Modifier)` — 8dp corners, crops, honours `LocalCensored` with the same cache keys as `ThumbnailCell`
- `AccentSwatches(selected: AccentColor, onSelect: (AccentColor) -> Unit, modifier: Modifier = Modifier)`
- `Modifier.rise(order: Int = 0)`; `val VoltEasing: Easing`

- [ ] **Step 1: Fonts.** Download from `https://github.com/google/fonts` (`ofl/barlowcondensed/BarlowCondensed-ExtraBold.ttf`, `ofl/jetbrainsmono/JetBrainsMono[wght].ttf`, each folder's `OFL.txt`). Verify each `.ttf` with `file` → `TrueType Font data`. List both licences in `FontLicences.kt`.
- [ ] **Step 2: Type.** Material `Typography`: display, headline and titleLarge in Barlow; `labelLarge` in JetBrains Mono bold 12sp; the rest system. `VoltHeading` and `VoltLabel` draw `text.uppercase()` and set semantics to the original text with `clearAndSetSemantics { text = AnnotatedString(original) }`.
- [ ] **Step 3: Pieces** with the signatures above. `AccentSwatches` rings the chosen one and gives each a spoken colour name and selected state.
- [ ] **Step 4: Restyle shared parts** in place, keeping signatures: dialogs, menus, bottom sheets, snackbars, empty states, switches, text fields, progress, compression cards. `MOTION_MS = 220`; `VoltEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.15f)`; buttons use `pressDown`.
- [ ] **Step 5:** Point Task 1's swatch row at `AccentSwatches`. Run CHECK.
- [ ] **Step 6:** LOOK: any dialog, sheet and menu, with TalkBack reading a heading as a word, and at the largest font size.

### Task 3: App frame: bottom bar, title bars, window

**Files:**
- Modify: `APP/ui/designsystem/{FloatingTabBar,Chrome,Sliding}.kt`, `APP/navigation/{NookRoot,Transitions}.kt`, `app/src/main/res/values/colors.xml`

**Interfaces — Consumes:** Task 2 pieces.
**Produces:** `data class Tab(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)`; `FloatingTabBar(tabs: List<Tab>, modifier: Modifier = Modifier, action: TabBarAction? = null)`. `LargeTitleBar` and `HidingTitleBar` keep their signatures.

- [ ] **Step 1:** Bar: Library, Albums, Settings as icons (labels become content descriptions) plus the accent Add button, shown wherever Add shows today.
- [ ] **Step 2:** Title bars draw `VoltHeading` titles; their buttons are 40dp `Volt.Surface` rounded squares.
- [ ] **Step 3:** `window_background` = `#050505` (covers the splash). Screen titles and first-shown rows use `Modifier.rise`.
- [ ] **Step 4:** Run CHECK; LOOK: switch tabs, scroll to hide and show the header, cold start.

### Task 4: Day-by-day grid

**Files:**
- Modify: `APP/ui/designsystem/{GridEntry,MediaGrid,DragSelect}.kt`, `DATA/database/Daos.kt`, `DATA/repository/{ItemRepository,AlbumRepository,TrashRepository}.kt`, `DATA/datastore/SettingsRepository.kt`, `APP/ui/{gallery/GalleryViewModel,gallery/GalleryScreen,albums/AlbumDetailViewModel,albums/AlbumDetailScreen,trash/TrashViewModel,trash/TrashScreen}.kt`
- Test: `APPTEST/ui/designsystem/GridEntryTest.kt`

**Interfaces — Produces:**
```kotlin
enum class TileShape { WIDE, HALF, LARGE, SQUARE }   // spans of 6: 6, 3, 4, 2
sealed interface GridEntry {
    val key: String
    data class Day(val epochDay: Long, val ids: List<ItemId>) : GridEntry
    data class Cell(val item: GridItem, val shape: TileShape = TileShape.SQUARE) : GridEntry
    data class Stack(val top: GridItem, val bottom: GridItem) : GridEntry   // span 2
}
fun dayEntries(items: List<GridItem>, shaped: Boolean, zone: ZoneId = ZoneId.systemDefault()): List<GridEntry>
fun evenEntries(items: List<GridItem>): List<GridEntry>
/** [within] is the press height inside the entry, 0..1; null means the whole entry. */
fun GridEntry.idsAt(within: Float?): List<ItemId>
```
- `MediaGrid(entries: List<GridEntry>, columns: Int, shaped: Boolean, selection, thumbnailFor, onClick: (GridItem) -> Unit, onLongClick, …)` — other parameters as today
- `ItemRepository.observeActive(view: GalleryView): Flow<List<GridItem>>`, `AlbumRepository.observeItems(id: AlbumId): Flow<List<GridItem>>`, `TrashRepository.observeTrashed(): Flow<List<GridItem>>`, replacing the `paged…` functions and their DAO queries (same SQL, returning `Flow<List<GridItemRow>>`)
- ViewModels expose `StateFlow<List<GridEntry>?>` (`null` while loading, so the empty state doesn't flash), built on `Dispatchers.Default`
- `NookSettings.DEFAULT_GRID_COLUMNS = 3` (users who have pinched keep their count)

- [ ] **Step 1: Write the failing test** (UTC zone; `day(n)` makes n items on one date):

```kotlin
@Test fun `one item is wide`()        // [Day, Cell(WIDE)]
@Test fun `two are halves`()          // [Day, Cell(HALF), Cell(HALF)]
@Test fun `three are large and a stack`() // [Day, Cell(LARGE), Stack(i2, i3)]
@Test fun `four are one wide and three squares`() // [Day, WIDE, SQUARE, SQUARE, SQUARE]
@Test fun `five or more are even`()   // all SQUARE, n = 5 and 6
@Test fun `unshaped days keep headings and squares`() // shaped=false, n = 3: no Stack
@Test fun `evenEntries has no headings`()
@Test fun `a day heading lists its ids`()
@Test fun `midnight splits days in the given zone`()
@Test fun `shrinking a day changes its shape and keys stay unique`() // n = 5 down to 1
@Test fun `a press on a stack picks the half under it`() // idsAt(0.2f) == top, idsAt(0.8f) == bottom
@Test fun `a whole stack gives both`() // idsAt(null) == [top, bottom]
@Test fun `a heading gives nothing to drag`() // Day.idsAt(null).isEmpty()
```

- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*GridEntryTest'` → fails to compile.
- [ ] **Step 3:** Implement the functions; run → passes.
- [ ] **Step 4: Data and ViewModels** as listed. Gallery: size sort → `evenEntries`, else `dayEntries(items, shaped = columns == 3)`. Album and Trash use `evenEntries` until Tasks 6 and 7.
- [ ] **Step 5: Grid.** `GridCells.Fixed(if (shaped) 6 else columns)`; `shaped` is true only for date order at 3 columns, following the pinch live. `LARGE` and each stacked tile are square, so a stack matches the large tile's height; `WIDE` is 16:10. 4dp gaps, 8dp corners; chosen tile gets a 2.5dp accent ring and tick. Cells use `rise` only on the first frame a screen shows them, never while scrolling.
- [ ] **Step 6: Drag select.** Replace `idAt` with `idsAt: (index: Int, within: Float?) -> List<ItemId>`. While start and end are the same entry pass the press height; across entries pass `null`.
- [ ] **Step 7:** Run CHECK. LOOK with a library of 2,000+ items: fling, fast scroller, pinch 3↔8, drag-select across days and a stack, open a photo (the grid-to-viewer animation still works), delete one from a 3-item day. Report any scroll jank, and whether `WIDE` tiles (512px thumbnails) look soft.

### Task 5: Library, selecting, sort and filter

**Files:**
- Create: `APP/ui/designsystem/{DayHeader,SelectionTray}.kt`, `APP/ui/gallery/SortScreen.kt`
- Modify: `APP/ui/gallery/{GalleryScreen,ActivityStatus}.kt`, `APP/ui/designsystem/{MediaGrid,Chrome,ScrollTools,Format}.kt`
- Delete: `APP/ui/gallery/SortSheet.kt` (move `ViewControls`, `CensorButton`, labels)
- Test: `APPTEST/ui/designsystem/DayHeaderTest.kt`

**Interfaces — Consumes:** `GridEntry.Day`, `BigNumberHeader`, `VoltSegments`, `VaultThumbnail`.
**Produces:** `data class DayText(val number: String, val title: String)`; `fun dayText(epochDay: Long, today: LocalDate, locale: Locale): DayText`; `SelectionTray(ids: List<ItemId>, thumbnailFor: (ItemId) -> File, actions: List<BarAction>, modifier: Modifier = Modifier)`; `SortScreen(view: GalleryView, onChange: (GalleryView) -> Unit, onDismiss: () -> Unit)`.

- [ ] **Step 1: Test** with `Locale.UK`, today 2026-12-09: 2026-12-07 → `DayText("07", "Dec · Monday")`; 2025-03-02 → `DayText("02", "Mar 2025 · Sunday")`. Run → fails; implement `dayText` → passes.
- [ ] **Step 2: Headings.** `BigNumberHeader`; detail is the item count, or `"%1$d of %2$d selected"` while selecting (new plural). Today and yesterday use the same number-and-weekday form.
- [ ] **Step 3: Header.** "Library" with censor and sort buttons, `VoltSegments` filter chips below; hides on scroll; activity button and Drive-full banner unchanged. No item count or sync line.
- [ ] **Step 4: Selecting.** "Select" title with back and select-all; `SelectionTray` with a scrolling thumbnail row, the total, and today's five actions. It replaces `ActionBar` here, in albums and in Trash. Keep the pick-for-album mode working in the same style.
- [ ] **Step 5: Sort screen.** Full-screen, huge words: all / photos / videos / favourites and date taken / date added / size, chosen in accent, applied on tap; Done and back close.
- [ ] **Step 6:** Run CHECK. LOOK: all filters and sorts, select with censor **on** (tray blurred), pick-for-album, largest font.

### Task 6: Albums and inside an album

**Files:**
- Modify: `APP/ui/albums/{AlbumsScreen,AlbumsViewModel,AlbumCover,AlbumDetailScreen,AlbumDetailViewModel,AlbumDialogs,AlbumPrompt}.kt`, `DATA/database/Daos.kt`
- Test: `DATATEST/repository/AlbumOrderTest.kt` (Robolectric, in-memory db, as in `ImportRepositoryTest`)

**Interfaces — Consumes:** `dayEntries`, `SelectionTray`, `VaultThumbnail`, `VoltButton`, `AlbumSummary` (`previewIds`, `chosenCover`, `itemCount`).

- [ ] **Step 1: Test** `album items come newest taken first`: three items whose added order differs from capture order, one with `capturedAt = null` (falls back to `importedAt`). Both `observeAlbumItems` and `observeAlbumItemIds` return the same taken-date order.
- [ ] **Step 2:** Run → fails (added order). Change both queries to `ORDER BY COALESCE(i.capturedAt, i.importedAt) DESC, i.importedAt DESC` → passes. Viewer and slideshow follow, since they use the ids.
- [ ] **Step 3: Albums page.** One block per album: large accent count, name, up to four previews; a chosen cover as one wide image; locked shows a lock and no pictures; Trash is the last block with its count and no pictures. New-album and long-press actions as today.
- [ ] **Step 4: Inside.** Title with back and ⋯, Slideshow and Add buttons, `dayEntries` grid with headings, `SelectionTray` with today's album actions.
- [ ] **Step 5:** Run CHECK. LOOK: empty, locked, covered and long-named albums; censor on.

### Task 7: Trash

**Files:**
- Create: `APP/ui/trash/TrashGroups.kt`
- Modify: `APP/ui/trash/{TrashScreen,TrashViewModel}.kt`, `APP/ui/viewer/ViewerViewModel.kt`, `DATA/database/Daos.kt`, `DATA/repository/TrashRepository.kt`
- Test: `APPTEST/ui/trash/TrashGroupsTest.kt`

**Interfaces — Produces:**
- `fun daysLeft(trashedAt: Long, trashDays: Int, now: Long): Int`
- `fun trashEntries(items: List<GridItem>, trashDays: Int, now: Long, zone: ZoneId): List<GridEntry>`; new `GridEntry.Left(val days: Int, val ids: List<ItemId>)` for countdown headings (full width, `idsAt` gives nothing, like `Day`)
- `TrashRepository.observeTrashed(oldestFirst: Boolean)` and `observeTrashedIds(oldestFirst: Boolean)`; both DAO queries gain `ORDER BY CASE WHEN :oldestFirst THEN trashedAt END ASC, trashedAt DESC`

- [ ] **Step 1: Tests** (`DAY = 86_400_000`):
  - `daysLeft(now, 30, now) == 30`; `daysLeft(now - 29 * DAY - 1, 30, now) == 1`; `daysLeft(now - 40 * DAY, 30, now) == 0`
  - `trashDays = 30`: groups are `Left` headings, fewest days first, shaped by group size
  - `trashDays = 0`: groups are `Day` headings by deletion date, newest first
- [ ] **Step 2:** Run → fails; implement (days left is the ceiling of the remaining time) → passes.
- [ ] **Step 3: Screen.** The first countdown heading is in `Volt.Destructive`. Tap previews, long-press selects, tray has Restore and Delete permanently. ViewModel and viewer both pass `oldestFirst = trashDays > 0`, so swiping matches the grid.
- [ ] **Step 4:** Run CHECK. LOOK: 30 days and never; preview from Trash and swipe.

### Task 8: Viewer, details, slideshow

**Files:**
- Create: `APP/ui/viewer/ThumbnailStrip.kt`
- Modify: `APP/ui/viewer/{ViewerScreen,ViewerChrome,VideoControls,ItemInfoSheet,SlideshowScreen,UploadFailedBanner}.kt`
- Test: `APPTEST/ui/viewer/ThumbnailStripTest.kt`

**Interfaces — Produces:** `fun stripShown(video: Boolean, landscape: Boolean, count: Int): Boolean`; `ThumbnailStrip(ids: List<ItemId>, current: Int, thumbnailFor: (ItemId) -> File, onJump: (Int) -> Unit, modifier: Modifier = Modifier)`.

- [ ] **Step 1: Test:** shown only for `video = false, landscape = false, count > 1`. Run → fails; implement → passes.
- [ ] **Step 2: Strip.** `LazyRow` keyed by id, current one centred and ringed in accent. Tap jumps; after a user scroll settles, jump to the centred item. Paging the photo moves the strip, without the two feeding back.
- [ ] **Step 3: Chrome.** Top: back, large date with time beneath, details, ⋯. Bottom: strip, then album, favourite, delete. Share, Save, rotate, loop stay in ⋯. Video: thick accent scrub bar with times, then rotate, −10s, play/pause, +10s, mute. Tap hides all; swipe down, zoom, landscape and the Trash variant unchanged.
- [ ] **Step 4: Details.** `BigNumberHeader` (day; month, year, weekday; time), then a label/value row for every field the sheet shows today (including duration, location, name when present, and storage savings), then Compress.
- [ ] **Step 5: Slideshow** gets the new close button and type only.
- [ ] **Step 6:** Run CHECK. LOOK: photo, video, landscape, a single-item list, delete the last item, Trash preview, censor on.

### Task 9: Settings

**Files:**
- Create: `APP/ui/settings/{SettingsTabs,VaultCard,LockTab,StorageTab,MediaTab,AboutTab}.kt`
- Modify: `APP/ui/settings/SettingsScreen.kt` (the 1,000-line screen is split into the files above)
- Test: `APPTEST/ui/settings/SettingsTabsTest.kt`

**Interfaces — Produces:** `enum class SettingsTab { LOCK, STORAGE, MEDIA, ABOUT }`; `fun settingsTabs(decoy: Boolean): List<SettingsTab>`; `fun chosenTab(saved: SettingsTab, available: List<SettingsTab>): SettingsTab`.

- [ ] **Step 1: Test:** `settingsTabs(false)` is all four; `settingsTabs(true) == [LOCK, MEDIA, ABOUT]`; `chosenTab(STORAGE, settingsTabs(true)) == LOCK`. Run → fails; implement → passes.
- [ ] **Step 2: Before moving rows,** list every row in today's screen with its show/enable condition. The new files must carry each one over unchanged.
- [ ] **Step 3: Page.** Title, accent-filled vault card (size, photos, videos, savings bar and summary when any), `AccentSwatches`, `VoltSegments` tabs, rounded row cards, all in one scroll. The chosen tab is held in memory for the life of the process.
- [ ] **Step 4: Tabs** exactly as the spec's table (Disguise under Media → "Look"; the app-icon picker was removed, the icon follows the accent). Decoy: Lock holds only Change PIN; no Disguise, screenshots or update notifications. No Google services: no Free up space.
- [ ] **Step 5:** Run CHECK. LOOK: every row opens what it opens today; repeat in the decoy vault; tick off Step 2's list; largest font (tab labels must not clip).

### Task 10: Backup and Export

**Files:**
- Modify: `APP/ui/backup/{BackupScreen,BackupViewModel,DriveFullBanner}.kt`, `APP/ui/export/ExportScreen.kt`, `DATA/database/Daos.kt`, `DATA/sync/BackupRepository.kt`
- Test: `DATATEST/database/NewestBackedUpTest.kt`

**Interfaces — Produces:** `BackupDao.observeNewestBackedUp(): Flow<List<String>>` (limit 3); `BackupRepository.observeNewestBackedUp(): Flow<List<ItemId>>`.

- [ ] **Step 1: Test:** insert backed-up items with rising capture dates, plus newer ones that are (a) in a locked album, (b) decoy, (c) trashed, (d) not backed up. Result is the three newest of the plain ones, newest first.
- [ ] **Step 2:** Run → fails. Implement with `decoy = 0 AND lifecycle = 'ACTIVE' AND backupState = 'BACKED_UP'`, the locked-album exclusion (`UNLOCKED_ONLY`), `ORDER BY COALESCE(capturedAt, importedAt) DESC LIMIT 3` → passes.
- [ ] **Step 3: Backup.** Hero count of items safe ("n of m" while uploading), last check time, three `VaultThumbnail`s, then every current row. Not connected, no Google services, other-install and error states use the same rows and buttons.
- [ ] **Step 4: Export.** The same form under three numbered headings: what, where, password. Progress and result screens restyled.
- [ ] **Step 5:** Run CHECK. LOOK: connected and not, censor on, export a small album to the end.

### Task 11: Onboarding, unlock, PIN, restore, replaced

**Files:**
- Modify: `APP/ui/onboarding/OnboardingScreen.kt`, `APP/ui/lock/{UnlockScreen,PinScreen}.kt`, `APP/ui/designsystem/{LockLayout,Components}.kt`, `APP/ui/restore/RestoreScreen.kt`, `APP/ui/replaced/ReplacedScreen.kt`
- Create: `app/src/main/res/drawable-nodpi/welcome_1..5.webp`

- [ ] **Step 1: Art.** Five WebP tiles, 600px long edge, under 60 KB each, taken only from sources that allow redistribution in an app (public domain / CC0). Record each source URL in `app/src/main/assets/licenses/welcome-art.txt`. If none can be verified, use flat accent-and-surface tiles with icons and say so.
- [ ] **Step 2: Onboarding.** Same four pages and Skip/Next; page one has the collage and keeps the restore card.
- [ ] **Step 3: Unlock.** Huge "Locked." and a large accent slab button; failed-attempt message under the heading; the four protection tiles removed. No user photos.
- [ ] **Step 4: PIN.** Centred title, six bar segments, round keys, no fingerprint key. Wrong PIN, lockout countdown and key-unavailable text replace the title in `Volt.Destructive`. Keys shrink to fit a short or large-font screen.
- [ ] **Step 5:** Restore and Replaced: same content, Volt pieces.
- [ ] **Step 6:** Run CHECK. LOOK: fresh install through onboarding, set PIN, wrong PIN until lockout.

### Task 12: Add from share

**Files:**
- Modify: `APP/ui/share/{ShareScreen,SendOut,ShareReceiverActivity}.kt`, `APP/ui/importer/ImportUi.kt`

- [ ] **Step 1:** Sheet: count and size, previews (censor honoured), two quality cards (Original, Compressed) and the add button, which still asks for fingerprint or screen lock. Preparing, adding, compressing, done and error states in the same style.
- [ ] **Step 2:** Run CHECK. LOOK: share one photo and several videos from another app, with censor on.

### Task 13: Full pass

- [ ] **Step 1:** `grep -rnE 'Brush\.|blur\(|FontFamily\.Default' APP/ui` → only the viewer scrim and censor blur remain.
- [ ] **Step 2:** Run CHECK.
- [ ] **Step 3:** LOOK at every screen in the spec: once at the largest font size, once with "Remove animations", once in each of two accents, a large library, landscape viewer.
- [ ] **Step 4:** `git status` and report what changed. Leave everything uncommitted.
