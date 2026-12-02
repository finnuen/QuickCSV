# AGENTS.md

QuickCSV is an Android CSV editor: it opens, creates, edits and saves `.csv` files as
plain text. One activity, Compose, no backend. Files are real files in
`/storage/emulated/0/QuickCSV`, or in the app's own external folder when storage
access is missing.

## Build and run

```
build.bat                          bump the version, test, build the release APK
build.bat --keep-version           rebuild the version in version.txt
build.bat --version 1.4            set the version
```

The APK lands in `build\QuickCSV_v<version>.apk`. Requires JDK 21, the Android SDK, and
`keystore.properties` pointing at the release key; `build.bat` stops without it because a
debug-signed release could never be updated over. The script defaults `JAVA_HOME` to
`%LOCALAPPDATA%\Programs\jdk21` and `ANDROID_HOME` to `E:\Android\Sdk`. Gradle can be run
directly:

```
gradlew.bat assembleDebug          debug build, app\build\outputs\apk\debug
gradlew.bat test                   unit tests (no device needed)
```

Install and launch on a connected device:

```
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.finnuen.quickcsv/.MainActivity
```

## Where things live

| Path | What is in it |
| --- | --- |
| `app/src/main/java/com/finnuen/quickcsv/EditorViewModel.kt` | All state: open document, undo/redo, file list, save, theme, update check |
| `app/src/main/java/com/finnuen/quickcsv/MainActivity.kt` | The one activity; `IncomingFile` carries a VIEW intent to the screen |
| `data/CsvCodec.kt` | RFC 4180 parse and write. The only place CSV quoting is decided |
| `data/CsvStore.kt` | The QuickCSV folder, name sanitising, unique names, read/write |
| `data/Prefs.kt` | One SharedPreferences file: theme, open files JSON, last file, last update check |
| `data/StorageAccess.kt` | All-files / legacy storage checks and the settings intent |
| `ui/QuickCsvScreen.kt` | The screen: top bar, overflow menu, bottom bar, dialogs wiring |
| `ui/CsvTable.kt` | The grid: header, row gutter, scrolling, cell text fields |
| `ui/Sidebar.kt` | The drawer: Open file, Create new, the file list and its per-file menu |
| `ui/Dialogs.kt` | Name, confirm, theme, unsaved-changes, about and update dialogs |
| `ui/Theme.kt` | `ThemeMode` and the green light/dark Material 3 schemes |
| `print/CsvPrintAdapter.kt` | PDF layout for the system print dialog |
| `util/DocumentActions.kt` | Share, print, open-in-file-manager, open URL |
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
  delay or block startup.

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
- `version.txt` is owned by `build.bat`; editing it by hand makes the APK disagree with
  the tag.

## Storage and permissions

`CsvStore.activeDir` probes `/storage/emulated/0/QuickCSV` on every refresh and falls
back to `getExternalFilesDir(null)/QuickCSV`. The probe writes a hidden file, so it must
stay cheap; it runs on the main thread at startup, on resume and when the drawer opens.
