Direct download latest

Android        :  https://github.com/finnuen/QuickCSV/releases/latest/download/QuickCSV.apk

# QuickCSV

![The QuickCSV sidebar and the table editor](docs/screenshot.png)

A plain CSV editor for Android: open a `.csv` file, type into the cells, and save it
back. No account, no spreadsheet formulas, no import wizard — a table, four big buttons
for rows and columns, and the file stays a normal CSV in phone storage.

## What it does

- Open an existing `.csv` from storage, or create one.
- Edit cells in a scrolling table with a frozen row-number gutter and column letters.
- **Save** and **Save as**, **Print** to a PDF through the system print dialog, **Share**
  the current table as a `.csv`.
- **Undo** and **Redo** for up to the last 100 changes.
- **Pinch to zoom** the table — cells, row heights and text scale together, and the
  chosen size is remembered.
- **Resize columns** — drag the divider on a column header to widen or narrow it, or
  double-tap the divider to fit the column to its widest value. Widths are a view
  setting, remembered per file, and are never written into the CSV.
- **Plain mode** — switch the overflow menu to *Plain mode* to edit the raw CSV text in a
  monospace editor with line numbers, then back to *Table mode*. Save, Save as and Share
  write the text exactly as typed; *Disable line wrapping* in the same menu keeps long
  lines on one line with sideways scrolling. Undo and redo work across both views, and
  the mode and wrapping choice are remembered.
- Add and remove rows and columns with four deliberately large buttons at the bottom:
  `+ Row`, `− Row`, `+ Column`, `− Column`. They act on the cell you last touched.
- **Light**, **Dark** or **Follow system** appearance.
- The sidebar lists every CSV the app has open. Each file has its own menu with
  **Rename**, **Open in explorer**, **Remove from list** and **Delete**; **Clear list**
  above the list empties it without deleting any file. Removing an unsaved file asks
  first, and **Clear list** always confirms, naming any file with unsaved changes.
- Files are real files in `QuickCSV` in phone storage, so a file manager can see them
  and a backup picks them up. Without storage access the app falls back to its own
  folder and says so.
- Checks GitHub for a newer release once a day, and from About on demand.

## Storage

`/storage/emulated/0/QuickCSV/` — Android 11 and newer asks for *All files access*;
Android 10 and older uses the normal storage permission. Denying it is not fatal: files
then live under `Android/data/com.finnuen.quickcsv/files/QuickCSV/`, which other apps
cannot easily browse, and the app offers a button to grant access later.

Files are read as UTF-8; a UTF-16 file that starts with a byte-order mark is read too.
Saving always writes UTF-8 without a BOM and with `\n` line endings, and a save replaces
the file through a temporary neighbour so a crash cannot leave half a table behind.

## Build

```
build.bat
```

Ends with the path to `build\QuickCSV_v<version>.apk`. Requires JDK 21 (or `JAVA_HOME`
pointing at one), the Android SDK (`ANDROID_HOME`, default `%LOCALAPPDATA%\Android\Sdk`) and, for a
release, the keystore described in `keystore.properties` — a release must be signed with
the same key as the one on GitHub. A clone without the key still builds in one command:
the script produces `build\QuickCSV_v<version>-debug.apk`, signed with the debug key for
testing and named so it cannot be mistaken for the release. The version lives in
`version.txt`; the script bumps it, runs the unit tests and builds the APK.
`build.bat --keep-version` rebuilds the current version, `build.bat --version 1.4` sets it.

## Requirements

Android 8.0 (API 26) or newer. No Google services and no account.

## License

Apache License 2.0 — see [LICENSE](LICENSE).
