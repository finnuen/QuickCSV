# AGENTS.md

QuickCSV is an Android CSV editor: it opens, creates, edits and saves `.csv` files as
plain text. One activity, Compose, no backend. Files are real files in
`/storage/emulated/0/QuickCSV`, or in the app's own external folder when storage
access is missing.

## Build and run

```
build.bat                          bump the version, test, build the APK
build.bat --keep-version           rebuild the version in version.txt
build.bat --version 1.4            set the version
```

With `keystore.properties` the APK lands in `build\QuickCSV_v<version>.apk` and is signed
with the release key. Without it (a clean clone), the same command builds
`build\QuickCSV_v<version>-debug.apk`, debug-signed and named so it cannot be mistaken for
a release; a release still needs the key. The script defaults `JAVA_HOME` to
`%LOCALAPPDATA%\Programs\jdk21` and `ANDROID_HOME` to `%LOCALAPPDATA%\Android\Sdk`. Gradle can be run
directly:

```
gradlew.bat assembleDebug          debug build, app\build\outputs\apk\debug
gradlew.bat test                   unit tests (no device needed)
gradlew.bat connectedDebugAndroidTest   UI tests, needs a device or emulator
```

`connectedDebugAndroidTest` installs the debug APK on **every** attached device, and a
phone carrying the release build rejects it because the signatures differ. Run it with a
single device attached, or install both APKs on the test device and run the tests there:

```
adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk
adb -s emulator-5554 install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb -s emulator-5554 shell am instrument -w com.finnuen.quickcsv.test/androidx.test.runner.AndroidJUnitRunner
```

Install and launch on a connected device:

```
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.finnuen.quickcsv/.MainActivity
```

**Install the build on the phone.** After `build.bat` produces
`build\QuickCSV_v<version>.apk`, install it on the user's phone whenever it is attached:

```
adb -s 10DF8B00PF000R3 install -r build\QuickCSV_v<version>.apk
```

Use the release-signed APK from `build.bat`, not the debug APK: the phone carries the
release build, so a debug APK is refused. `-r` keeps the user's files and settings; never
uninstall to force an install. If the phone is not listed by `adb devices`, skip it and
say so.

## Where things live

| Path | What is in it |
| --- | --- |
| `app/src/main/java/com/finnuen/quickcsv/EditorViewModel.kt` | All state: open document, undo/redo, file list, save, theme, update check |
| `app/src/main/java/com/finnuen/quickcsv/MainActivity.kt` | The one activity; `IncomingFile` carries a VIEW intent to the screen |
| `data/CsvCodec.kt` | RFC 4180 parse and write. The only place CSV quoting is decided |
| `data/CsvStore.kt` | The QuickCSV folder, name sanitising, unique names, read/write |
| `data/Prefs.kt` | One SharedPreferences file: theme, plain mode, plain no-wrap, open files JSON, last file, table zoom, column widths per file, last update check |
| `data/StorageAccess.kt` | All-files / legacy storage checks and the settings intent |
| `ui/QuickCsvScreen.kt` | The screen: top bar, overflow menu, bottom bar, dialogs wiring |
| `ui/CsvTable.kt` | The grid: header, row gutter, scrolling, pinch zoom, per-column widths, cell text fields |
| `ui/PlainEditor.kt` | The raw-text editor for plain mode: line-number gutter, wrap switch, monospace, autocorrect off |
| `ui/Sidebar.kt` | The drawer: Open file, Create new, the file list and its per-file menu |
| `ui/Dialogs.kt` | Name, confirm, remove-list warning, theme, unsaved-changes, about and update dialogs |
| `ui/Theme.kt` | `ThemeMode` and the light/dark emerald Material 3 colour schemes |
| `print/CsvPrintAdapter.kt` | PDF layout for the system print dialog |
| `util/DocumentActions.kt` | Share, print, open-in-file-manager, open URL |
| `util/AppLog.kt` | The failure log: logcat tag `QuickCSV` and the `quickcsv.log` file |
| `update/UpdateCheck.kt` | GitHub newest release; compares versions numerically |
| `res/xml/file_paths.xml` | What `FileProvider` may hand out: the QuickCSV folders and the share cache only |
| `version.txt` | The version, written by `build.bat`. Never edit by hand |
| `tools/make_icon.ps1` | Regenerates the adaptive launcher foreground from a source image |

## What must keep working

- A file written by the app is a normal CSV. `CsvCodec.write` quotes only when needed,
  and `parse` pads ragged rows into a rectangle, because the grid assumes a rectangle.
- `CsvStore.write` writes a hidden `<name>.tmp` next to the target and renames it over the
  file. Do not replace that with a plain `writeText`: a crash or a full disk mid-save
  would then leave half a table where the old one was.
- Every file the app manages is a real path. The sidebar list is only paths, stored in
  `Prefs`; a path that no longer exists is dropped on the next load.
- `Remove from list` and `Clear list` only forget paths (`removeFromList`/`clearList`);
  they never delete files or stored column widths. Removing the open document closes it
  and opens the next listed file. The UI warns first (`RemoveListWarningDialog`) when the
  open document has unsaved edits, which are then discarded; `Clear list` always confirms
  to guard against a stray tap, and names the unsaved files when there are any.
- Modal dialogs keep their cancel/close/later button on the right, with the main action
  to its left. Every dialog in `Dialogs.kt` goes through `QuickCsvDialog`, which passes
  the actions in Material's `dismissButton` slot and the cancel/dismiss button in its
  `confirmButton` slot so that order comes out right; do not call `AlertDialog` directly.
- Editing a cell marks the document unsaved; saving clears it. Leaving the app, opening
  another file, creating one or importing one with unsaved changes asks first
  (`LeaveDialog` in `QuickCsvScreen`), and the action runs only after the save succeeded.
- `FileProvider` hands out the QuickCSV folders and the share cache only, and the
  manifest's `<queries>` is what lets `DocumentActions` see a share or folder target on
  Android 11+. Neither list may be widened without a reason.
- A VIEW intent from another app arrives as `IncomingFile` with a token. A rotation must
  not import the file a second time, which is what the `savedInstanceState` guard in
  `MainActivity` is for.
- The version shown in the title/drawer string comes from `BuildConfig.VERSION_NAME`,
  which Gradle reads from `version.txt`. Do not hardcode a version anywhere else.
- `UpdateCheck` runs off the main thread and never reports a failure. A check must not
  delay or block startup. It is the update mechanism: launch check at most daily, manual
  check in About, numeric compare, open `releases/latest`. No self-download.
- Pinch zoom is two fingers only. The detector sits on the table's Initial pass and
  consumes only multi-touch changes, so a single finger still taps, types and scrolls; do
  not start consuming one-finger events there.
- The zoom is `Prefs.zoom`, clamped in `EditorViewModel.applyZoom` (0.75–2.0) and written
  by `commitZoom` when the fingers leave, not on every move.
- File failures go through `AppLog.record` (logcat tag `QuickCSV` plus `quickcsv.log`).
  A new failure path needs that call, not a silent catch.
- Column widths are visual only. They are stored in `Prefs` keyed by the absolute file
  path, migrated on rename and removed on delete, and never written into the CSV: Save,
  Save as and Share export cells only. Auto-fit measures at the 1x font size, because the
  zoom scales the font and the width together. Undoing or redoing a column add or remove
  restores the widths it replaced (those history entries carry `widths`); cell and row
  edits carry none, so a resize made after an edit survives undoing the edit.
- The header divider's handle consumes only its own horizontal drag, so a drag elsewhere
  on the header still scrolls the table. Double-tapping the handle fits the column to its
  widest value (first 5000 rows, capped at `MAX_COLUMN_WIDTH`).
- Plain mode is not a second document. While it is on, `plainText` is what Save, Save as
  and Share write, byte for byte; rows are rebuilt from it only for the table and for
  Print. Never serialize `rows` over `plainText` in plain mode.
- Undo and redo are one history across both views and must survive switching modes.
  Table edits push row snapshots; plain edits push text snapshots (one per 900 ms typing
  burst, 2M chars cap). `applyEntry` restores both representations — a table snapshot
  becomes text via `CsvCodec.write`, a plain snapshot becomes rows via `CsvCodec.parse` —
  so an undo made in either view shows the earlier state and a redo brings back the exact
  text or rows. Switching modes only fixes up the view being opened: `applyPlainMode`
  regenerates `plainText` when a table edit invalidated it (`plainValid`) and re-parses
  `rows` when plain edits left them stale (`rowsStale`). `plainMode` and `plainNoWrap` are
  remembered in Prefs.
- The legacy `BasicTextField` has no soft-wrap switch. Plain mode disables wrapping by
  laying the field out in a `horizontalScroll` with unbounded width (one line per hard
  line) and enables it by constraining it to the viewport width; the gutter measures with
  the same width and style through `TextMeasurer` so numbers stay on their lines. Keep
  those two widths identical if you change the paddings or the gutter.
- `PlainEditor` owns a `TextFieldValue` for the caret; typing updates it first and the
  ViewModel's text after. The LaunchedEffect that syncs external changes (undo, new file)
  must not fire while the field is already in step, or the cursor jumps to the end. The
  field sits in external scroll containers (the field no longer scrolls itself), so the
  caret-visibility LaunchedEffect after each selection or viewport change is what keeps
  the cursor above the keyboard and inside a long unwrapped line. The screen keys the
  editor on `currentPath`, so each file gets a fresh cursor and scroll position.

## Startup order

1. `MainActivity.onCreate` offers a VIEW intent as `IncomingFile` once per fresh creation.
2. `EditorViewModel.init` probes the storage folder, loads the remembered file paths,
   starts opening the last file on IO and fires the daily update check on IO.
3. The theme comes from `Prefs`; the screen composes drawer, top bar and grid.
4. The screen consumes the incoming file (behind the unsaved-changes guard) and draws it.

## Diagnostics

`AppLog.record` writes to logcat under the tag `QuickCSV` and appends to
`quickcsv.log` in the app's external files folder:

```
adb shell cat /sdcard/Android/data/com.finnuen.quickcsv/files/quickcsv.log
```

It holds failures only and rotates at 64 KB. When external storage is absent it lands in
`files/quickcsv.log` beside the app's private data.

## Recipes

**Add a setting.** A field in `Prefs.kt` with a default, a `mutableStateOf` in
`EditorViewModel` and a setter that writes the pref, then the control in
`ui/Dialogs.kt` or a menu item in `QuickCsvScreen.kt`.

**Add a menu item.** One `MenuItem("Label", Icon, enabled) { … }` inside the overflow
`DropdownMenu` in `QuickCsvScreen.kt`; the action itself belongs in `EditorViewModel`
if it changes the document.

**Add a file action** (like rename). A function in `EditorViewModel` that touches the
file and the `documents` list, then persist with `persistDocuments()`; the UI calls it
from the per-file menu in `Sidebar.kt`.

**Change the icon.** Edit `tools/make_icon.ps1`'s source, run it from the repository
root, and keep `mipmap-anydpi/ic_launcher*.xml` pointing at
`@drawable/ic_launcher_foreground` and `@color/ic_launcher_background`. The adaptive icon
is the only icon: minSdk is 26, so the density-specific bitmap icons were removed and
should not be added back.

## Marked ground

- `app/build/` and `build/` are generated. Do not edit.
- `drawable-nodpi/ic_launcher_foreground.png` is generated by `tools/make_icon.ps1`.
- `keystore.properties`, `keystore/` and `*.jks` never enter the repository.
- `RELEASENOTE.md` is the local draft of the next release's notes. It is gitignored, not
  part of the repository, and cleared once that release is published.
- `version.txt` is owned by `build.bat`; editing it by hand makes the APK disagree with
  the tag.

## Storage and permissions

`CsvStore.activeDir` probes `/storage/emulated/0/QuickCSV` on every refresh and falls
back to `getExternalFilesDir(null)/QuickCSV`. The probe writes a hidden file, so it must
stay cheap; it runs on the main thread at startup, on resume and when the drawer opens.
