package com.finnuen.quickcsv

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.finnuen.quickcsv.data.CsvCodec
import com.finnuen.quickcsv.data.CsvStore
import com.finnuen.quickcsv.data.Prefs
import com.finnuen.quickcsv.ui.ThemeMode
import com.finnuen.quickcsv.update.UpdateCheck
import com.finnuen.quickcsv.util.AppLog
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One CSV the app has open, as the sidebar lists it. */
data class CsvFileItem(val path: String, val name: String, val modified: Long)

/** A position in the grid. */
data class Cell(val row: Int, val col: Int)

sealed interface UiEvent {
  data class Message(val text: String) : UiEvent
  data class Undoable(val text: String) : UiEvent
}

data class UpdateInfo(val current: String, val latest: String)

/**
 * Holds the open document, its undo history and the list of files. Every mutation goes
 * through here so the screen only has to draw state and call methods.
 */
class EditorViewModel(app: Application) : AndroidViewModel(app) {

  private val prefs = Prefs(app)

  var themeMode by mutableStateOf(prefs.themeMode)
    private set

  /** Plain mode edits the CSV as raw text instead of showing the grid. */
  var plainMode by mutableStateOf(prefs.plainMode)
    private set

  /** Plain mode's "disable line wrapping" switch. */
  var plainNoWrap by mutableStateOf(prefs.plainNoWrap)
    private set

  /** The raw text while plain mode is open; the CSV bytes the user is editing. */
  var plainText by mutableStateOf("")
    private set
  var documents by mutableStateOf<List<CsvFileItem>>(emptyList())
    private set
  var currentPath by mutableStateOf<String?>(null)
    private set
  var rows = mutableStateListOf<SnapshotStateList<String>>()
    private set

  /** Column widths in dp at 1x, one per visible column; the table applies the zoom. */
  val columnWidths = mutableStateListOf<Float>()
  var dirty by mutableStateOf(false)
    private set
  var undoCount by mutableIntStateOf(0)
    private set
  var redoCount by mutableIntStateOf(0)
    private set
  var storageDir by mutableStateOf(CsvStore.publicDir())
    private set
  var usingPublicStorage by mutableStateOf(false)
    private set
  var updateInfo by mutableStateOf<UpdateInfo?>(null)
    private set
  var zoom by mutableFloatStateOf(prefs.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM))
    private set

  val events = Channel<UiEvent>(Channel.BUFFERED)

  private sealed interface HistoryEntry {
    /** Column widths at that point, carried only by entries that change the column count. */
    val widths: List<Float>?

    data class Table(
      val rows: List<List<String>>,
      override val widths: List<Float>? = null,
    ) : HistoryEntry

    data class Plain(
      val text: String,
      override val widths: List<Float>? = null,
    ) : HistoryEntry
  }

  private val undoStack = ArrayDeque<HistoryEntry>()
  private val redoStack = ArrayDeque<HistoryEntry>()
  private var undoCells = 0
  private var undoChars = 0
  private var lastEdited: Cell? = null
  private var lastPlainEditAt = 0L
  private var openJob: Job? = null

  /** The path [openJob] is reading, so removing that entry can cancel the pending open. */
  private var openingPath: String? = null

  /** True when [plainText] is the document's exact raw text; false after a table edit. */
  private var plainValid = false

  /** True while plain edits have not been parsed back into [rows] yet. */
  private var rowsStale = false

  /** What is on disk. Undoing back to it clears the unsaved marker. */
  private var savedSnapshot: List<List<String>> = listOf(listOf(""))

  val currentName: String
    get() = currentPath?.let { File(it).name } ?: "No file"

  val columnCount: Int
    get() = rows.maxOfOrNull { it.size } ?: 0

  init {
    refreshStorage()
    refreshDocuments()
    val last = prefs.lastPath
    val start = when {
      last != null && File(last).isFile -> last
      else -> documents.firstOrNull()?.path
    }
    if (start != null) openFile(start)
    maybeCheckForUpdates()
  }

  // ---------------------------------------------------------------- documents

  fun refreshStorage() {
    val dir = CsvStore.activeDir(getApplication())
    storageDir = dir
    usingPublicStorage = dir.absolutePath == CsvStore.publicDir().absolutePath
  }

  private fun refreshDocuments() {
    val items = prefs.readOpenFiles().distinct().mapNotNull { path ->
      val file = File(path)
      if (file.isFile) CsvFileItem(path, file.name, file.lastModified()) else null
    }
    documents = items
    persistDocuments()
  }

  private fun persistDocuments() {
    prefs.writeOpenFiles(documents.map { it.path })
  }

  private fun remember(file: File) {
    val item = CsvFileItem(file.absolutePath, file.name, file.lastModified())
    documents = (listOf(item) + documents.filterNot { it.path == file.absolutePath })
    persistDocuments()
  }

  private fun forget(path: String) {
    documents = documents.filterNot { it.path == path }
    persistDocuments()
  }

  fun openFile(path: String) {
    if (path == currentPath && rows.isNotEmpty()) return
    // The last tap wins: a slow read must not replace a file the user picked after it.
    openJob?.cancel()
    openingPath = path
    openJob = viewModelScope.launch {
      val outcome = withContext(Dispatchers.IO) {
        runCatching { CsvCodec.parse(CsvStore.read(File(path))) }
      }
      if (openingPath != path) return@launch
      val parsed = outcome.getOrNull()
      if (parsed == null) {
        openingPath = null
        AppLog.record(getApplication(), "Open failed: $path", outcome.exceptionOrNull())
        forget(path)
        send(UiEvent.Message("Could not open ${File(path).name}"))
        return@launch
      }
      loadDocument(parsed, path)
      openingPath = null
    }
  }

  private fun loadDocument(parsed: List<MutableList<String>>, path: String) {
    replaceRows(parsed)
    resetColumnWidths(parsed.maxOfOrNull { it.size } ?: 0, prefs.readColumnWidths(path))
    currentPath = path
    prefs.lastPath = path
    savedSnapshot = snapshot()
    dirty = false
    rowsStale = false
    plainValid = plainMode
    plainText = if (plainMode) CsvCodec.write(rows) else ""
    clearHistory()
    remember(File(path))
  }

  private fun replaceRows(parsed: List<List<String>>) {
    rows.clear()
    parsed.forEach { rows.add(it.toMutableStateList()) }
  }

  private fun resetColumnWidths(count: Int, saved: List<Float>) {
    columnWidths.clear()
    repeat(count) { index ->
      val width = saved.getOrNull(index) ?: DEFAULT_COLUMN_WIDTH
      columnWidths.add(width.coerceIn(MIN_COLUMN_WIDTH, MAX_COLUMN_WIDTH))
    }
  }

  fun createFile(rawName: String) {
    viewModelScope.launch {
      val file = withContext(Dispatchers.IO) {
        val target = CsvStore.uniqueFile(storageDir, rawName)
        try {
          CsvStore.write(target, NEW_FILE_CONTENT)
          target
        } catch (e: Exception) {
          // Do not leave a half-made file behind when the folder is not writable.
          AppLog.record(getApplication(), "Create failed: ${target.absolutePath}", e)
          target.delete()
          null
        }
      }
      if (file == null) {
        send(UiEvent.Message("Could not create that file"))
        return@launch
      }
      loadDocument(CsvCodec.parse(NEW_FILE_CONTENT), file.absolutePath)
      send(UiEvent.Message("Created ${file.name}"))
    }
  }

  fun importFile(uri: Uri, displayName: String?) {
    viewModelScope.launch {
      val target = withContext(Dispatchers.IO) {
        val file = CsvStore.uniqueFile(storageDir, displayName ?: "imported")
        try {
          val input = getApplication<Application>().contentResolver.openInputStream(uri)
            ?: error("no input stream")
          input.use { source -> file.outputStream().use { source.copyTo(it) } }
          file
        } catch (e: Exception) {
          AppLog.record(getApplication(), "Import failed: $uri -> ${file.absolutePath}", e)
          file.delete()
          null
        }
      }
      if (target == null) {
        send(UiEvent.Message("Could not read that file"))
      } else {
        // List the copy before opening it: whichever open finishes last wins, and the
        // earlier copy must not become an orphan the sidebar never shows.
        remember(target)
        openFile(target.absolutePath)
      }
    }
  }

  fun deleteFile(path: String) {
    viewModelScope.launch {
      val file = File(path)
      val deleted = withContext(Dispatchers.IO) {
        runCatching { !file.exists() || file.delete() }.getOrDefault(false)
      }
      if (!deleted) {
        AppLog.record(getApplication(), "Delete failed: $path")
        send(UiEvent.Message("Could not delete ${file.name}"))
        return@launch
      }
      forget(path)
      prefs.removeColumnWidths(path)
      if (path == currentPath) {
        closeCurrent()
        documents.firstOrNull()?.let { openFile(it.path) }
      } else if (openingPath == path) {
        cancelOpening()
      }
      send(UiEvent.Message("Deleted ${file.name}"))
    }
  }

  /**
   * Drops [path] from the sidebar list without touching the file on disk. If it is the
   * open document, the document is closed (any unsaved edits are lost; the UI warns
   * first) and the next listed file opens in its place.
   */
  fun removeFromList(path: String) {
    val name = File(path).name
    forget(path)
    if (path == currentPath) {
      closeCurrent()
      documents.firstOrNull()?.let { openFile(it.path) }
    } else if (openingPath == path) {
      // Do not let a read still in flight put the removed entry back in the list.
      cancelOpening()
    }
    send(UiEvent.Message("Removed $name from the list"))
  }

  /** Empties the sidebar list without deleting any file from storage. */
  fun clearList() {
    val hadFiles = documents.isNotEmpty()
    documents = emptyList()
    persistDocuments()
    closeCurrent()
    if (hadFiles) send(UiEvent.Message("List cleared"))
  }

  /** Drops the open document's state; the file on disk and its column widths are kept. */
  private fun closeCurrent() {
    cancelOpening()
    currentPath = null
    rows.clear()
    columnWidths.clear()
    plainText = ""
    plainValid = false
    rowsStale = false
    dirty = false
    clearHistory()
    prefs.lastPath = null
  }

  private fun cancelOpening() {
    openJob?.cancel()
    openJob = null
    openingPath = null
  }

  fun renameFile(path: String, rawName: String) {
    val file = File(path)
    val dir = file.parentFile ?: storageDir
    val target = File(dir, "${CsvStore.sanitize(rawName)}.${CsvStore.EXTENSION}")
    if (target.absolutePath == file.absolutePath) return
    if (target.exists()) {
      send(UiEvent.Message("A file with that name already exists"))
      return
    }
    viewModelScope.launch {
      val moved = withContext(Dispatchers.IO) { file.renameTo(target) }
      if (!moved) {
        AppLog.record(getApplication(), "Rename failed: $path -> ${target.absolutePath}")
        send(UiEvent.Message("Could not rename that file"))
        return@launch
      }
      val index = documents.indexOfFirst { it.path == path }
      if (index >= 0) {
        documents = documents.toMutableList().also {
          it[index] = it[index].copy(
            path = target.absolutePath,
            name = target.name,
            modified = target.lastModified(),
          )
        }
        persistDocuments()
      }
      prefs.renameColumnWidths(path, target.absolutePath)
      if (path == currentPath) {
        currentPath = target.absolutePath
        prefs.lastPath = target.absolutePath
      }
      send(UiEvent.Message("Renamed to ${target.name}"))
    }
  }

  // ---------------------------------------------------------------- saving

  fun save() {
    writeCurrent(null)
  }

  /**
   * Saves, then runs [after] only when the write succeeded. Leaving the app uses this: the
   * activity must not finish before the file is on disk, and a failed save must keep the
   * document open rather than discard it.
   */
  fun saveAndThen(after: () -> Unit) {
    writeCurrent(after)
  }

  private fun writeCurrent(after: (() -> Unit)?) {
    val path = currentPath ?: run { after?.invoke(); return }
    val writingPlain = plainMode
    val captured = if (writingPlain) null else snapshot()
    val text = if (writingPlain) plainText else CsvCodec.write(captured!!)
    viewModelScope.launch {
      val outcome = withContext(Dispatchers.IO) {
        runCatching { CsvStore.write(File(path), text) }
      }
      if (outcome.isSuccess) {
        if (writingPlain) {
          // Plain mode saves the text as typed; rows are rebuilt from it for the table.
          val parsed = CsvCodec.parse(text)
          replaceRows(parsed)
          savedSnapshot = parsed.map { it.toList() }
          // If the user kept typing while the save ran, rows are stale again until shown.
          rowsStale = plainText != text
          plainValid = true
          dirty = !sameAsSaved(CsvCodec.parse(plainText))
          lastPlainEditAt = 0L
        } else {
          savedSnapshot = captured!!
          dirty = !sameAsSaved(snapshot())
        }
        val index = documents.indexOfFirst { it.path == path }
        if (index >= 0) {
          documents = documents.toMutableList().also {
            it[index] = it[index].copy(modified = File(path).lastModified())
          }
        }
        send(UiEvent.Message("Saved ${File(path).name}"))
        after?.invoke()
      } else {
        AppLog.record(getApplication(), "Save failed: $path", outcome.exceptionOrNull())
        send(UiEvent.Message("Could not save ${File(path).name}"))
      }
    }
  }

  fun saveAs(uri: Uri) {
    val text = csvText()
    viewModelScope.launch {
      val outcome = withContext(Dispatchers.IO) {
        runCatching {
          getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
            it.write(text.toByteArray(Charsets.UTF_8))
          } ?: error("no output stream")
        }
      }
      if (outcome.isFailure) {
        AppLog.record(getApplication(), "Save as failed: $uri", outcome.exceptionOrNull())
      }
      send(UiEvent.Message(if (outcome.isSuccess) "Saved a copy" else "Could not save a copy"))
    }
  }

  /** The CSV as the current mode sees it: raw text in plain mode, serialized rows otherwise. */
  fun csvText(): String =
    if (plainMode) plainText else CsvCodec.write(rows.map { it.toList() })

  /** Rows for the print dialog, parsed from the plain text when that is what is on screen. */
  fun printRows(): List<List<String>> =
    if (plainMode) CsvCodec.parse(plainText) else rows.map { it.toList() }

  // ---------------------------------------------------------------- editing

  fun setCell(row: Int, col: Int, value: String) {
    if (row !in rows.indices) return
    val line = rows[row]
    if (col !in line.indices) return
    if (line[col] == value) return
    val cell = Cell(row, col)
    if (lastEdited != cell) {
      pushUndo(HistoryEntry.Table(snapshot()))
      lastEdited = cell
    }
    line[col] = value
    dirty = true
    plainValid = false
  }

  fun endCellEdit() {
    lastEdited = null
  }

  fun addRow(after: Int?) {
    pushUndo(HistoryEntry.Table(snapshot()))
    val index = ((after ?: rows.lastIndex) + 1).coerceIn(0, rows.size)
    rows.add(index, MutableList(columnCount.coerceAtLeast(1)) { "" }.toMutableStateList())
    dirty = true
    plainValid = false
  }

  fun removeRow(index: Int) {
    if (rows.isEmpty()) return
    val target = index.coerceIn(0, rows.lastIndex)
    pushUndo(HistoryEntry.Table(snapshot()))
    if (rows.size == 1) {
      for (c in rows[0].indices) rows[0][c] = ""
    } else {
      rows.removeAt(target)
    }
    dirty = true
    plainValid = false
    send(UiEvent.Undoable(if (rows.size == 1) "Row cleared" else "Row ${target + 1} removed"))
  }

  fun addColumn(after: Int?) {
    pushUndo(HistoryEntry.Table(snapshot(), columnWidths.toList()))
    val cols = columnCount
    val index = ((after ?: (cols - 1)) + 1).coerceIn(0, cols)
    rows.forEach { it.add(index, "") }
    columnWidths.add(index.coerceIn(0, columnWidths.size), DEFAULT_COLUMN_WIDTH)
    dirty = true
    plainValid = false
    commitColumnWidths()
  }

  fun removeColumn(index: Int) {
    val cols = columnCount
    if (cols == 0) return
    val target = index.coerceIn(0, cols - 1)
    pushUndo(HistoryEntry.Table(snapshot(), columnWidths.toList()))
    if (cols == 1) {
      rows.forEach { it[0] = "" }
    } else {
      rows.forEach { it.removeAt(target) }
      if (target in columnWidths.indices) columnWidths.removeAt(target)
    }
    dirty = true
    plainValid = false
    commitColumnWidths()
    send(UiEvent.Undoable(if (cols == 1) "Column cleared" else "Column ${columnName(target)} removed"))
  }

  // ---------------------------------------------------------------- column widths

  fun setColumnWidth(index: Int, widthDp: Float) {
    if (index !in columnWidths.indices) return
    columnWidths[index] = widthDp.coerceIn(MIN_COLUMN_WIDTH, MAX_COLUMN_WIDTH)
  }

  /** Called when a drag or double tap finishes, not on every move. */
  fun commitColumnWidths() {
    val path = currentPath ?: return
    prefs.writeColumnWidths(path, columnWidths.toList())
  }

  // ---------------------------------------------------------------- history

  private fun snapshot(): List<List<String>> = rows.map { it.toList() }

  private fun currentEntry(keepWidths: Boolean = false): HistoryEntry {
    val widths = if (keepWidths) columnWidths.toList() else null
    return if (plainMode) HistoryEntry.Plain(plainText, widths) else HistoryEntry.Table(snapshot(), widths)
  }

  private fun addCost(entry: HistoryEntry, sign: Int) {
    when (entry) {
      is HistoryEntry.Table -> undoCells += sign * entry.rows.sumOf { it.size }
      is HistoryEntry.Plain -> undoChars += sign * entry.text.length
    }
  }

  private fun pushUndo(entry: HistoryEntry) {
    undoStack.addLast(entry)
    addCost(entry, 1)
    trimUndo()
    redoStack.clear()
    publishHistory()
  }

  /**
   * Bounds the history by changes, by cells for table snapshots and by characters for
   * plain-text snapshots. The newest entry is always kept, because without it the last
   * edit could not be undone at all.
   */
  private fun trimUndo() {
    while (undoStack.size > 1 &&
      (undoStack.size > HISTORY_LIMIT || undoCells > HISTORY_CELLS || undoChars > HISTORY_CHARS)
    ) {
      addCost(undoStack.removeFirst(), -1)
    }
  }

  fun undo() {
    val previous = undoStack.removeLastOrNull() ?: return
    addCost(previous, -1)
    redoStack.addLast(currentEntry(keepWidths = previous.widths != null))
    applyEntry(previous)
    publishHistory()
  }

  fun redo() {
    val next = redoStack.removeLastOrNull() ?: return
    val current = currentEntry(keepWidths = next.widths != null)
    undoStack.addLast(current)
    addCost(current, 1)
    trimUndo()
    applyEntry(next)
    publishHistory()
  }

  /**
   * Restores a history entry into both representations of the document, so the view on
   * screen and the view the user switches to next agree. A table snapshot becomes text
   * through [CsvCodec.write]; a plain snapshot becomes rows through [CsvCodec.parse].
   *
   * A column add or remove also carries the column widths it replaced, so undoing it puts
   * the widths back on the right columns; other edits carry none and leave the widths
   * alone, so a resize made after an edit survives undoing the edit.
   */
  private fun applyEntry(entry: HistoryEntry) {
    when (entry) {
      is HistoryEntry.Table -> {
        replaceRows(entry.rows)
        plainText = CsvCodec.write(entry.rows)
        dirty = !sameAsSaved(entry.rows)
      }
      is HistoryEntry.Plain -> {
        val parsed = CsvCodec.parse(entry.text)
        replaceRows(parsed)
        plainText = entry.text
        dirty = !sameAsSaved(parsed)
      }
    }
    plainValid = true
    rowsStale = false
    lastEdited = null
    lastPlainEditAt = 0L
    val widths = entry.widths
    if (widths != null) {
      columnWidths.clear()
      widths.forEach { columnWidths.add(it.coerceIn(MIN_COLUMN_WIDTH, MAX_COLUMN_WIDTH)) }
      commitColumnWidths()
    } else {
      normalizeColumnWidths()
    }
  }

  /** Keeps one width per visible column if an undo brought the widths out of step. */
  private fun normalizeColumnWidths() {
    val count = rows.maxOfOrNull { it.size } ?: 0
    var changed = false
    while (columnWidths.size < count) {
      columnWidths.add(DEFAULT_COLUMN_WIDTH)
      changed = true
    }
    while (columnWidths.size > count) {
      columnWidths.removeAt(columnWidths.lastIndex)
      changed = true
    }
    if (changed) commitColumnWidths()
  }

  /** Compares cell by cell; the two lists always have the same rectangle shape. */
  private fun sameAsSaved(current: List<List<String>>): Boolean {
    if (current.size != savedSnapshot.size) return false
    for (r in current.indices) {
      if (current[r] != savedSnapshot[r]) return false
    }
    return true
  }

  private fun clearHistory() {
    undoStack.clear()
    redoStack.clear()
    undoCells = 0
    undoChars = 0
    lastEdited = null
    lastPlainEditAt = 0L
    publishHistory()
  }

  private fun publishHistory() {
    undoCount = undoStack.size
    redoCount = redoStack.size
  }

  // ---------------------------------------------------------------- plain mode

  /**
   * Switches between the grid and the raw text editor for the same document. Undo and redo
   * are shared by both views and survive the switch: table edits push row snapshots, plain
   * edits push text snapshots, and [applyEntry] replays either in either view. Switching
   * only fixes up the view being opened: the raw text is regenerated from rows after a
   * table edit, and rows are re-parsed from the text before the table shows them.
   */
  fun applyPlainMode(enabled: Boolean) {
    if (enabled == plainMode) return
    plainMode = enabled
    prefs.plainMode = enabled
    if (currentPath == null) return
    lastEdited = null
    lastPlainEditAt = 0L
    if (enabled) {
      if (!plainValid) {
        plainText = CsvCodec.write(rows)
        plainValid = true
      }
    } else {
      if (rowsStale) {
        replaceRows(CsvCodec.parse(plainText))
        rowsStale = false
      }
    }
  }

  /** A keystroke in plain mode. Bursts within [PLAIN_UNDO_WINDOW_MS] form one undo step. */
  fun updatePlainText(text: String) {
    if (text == plainText) return
    val now = SystemClock.elapsedRealtime()
    if (now - lastPlainEditAt > PLAIN_UNDO_WINDOW_MS) {
      pushUndo(HistoryEntry.Plain(plainText))
    }
    plainText = text
    plainValid = true
    rowsStale = true
    lastPlainEditAt = now
    dirty = true
  }

  /** The plain editor's "disable line wrapping" switch; a view setting, not a document change. */
  fun applyPlainNoWrap(enabled: Boolean) {
    plainNoWrap = enabled
    prefs.plainNoWrap = enabled
  }

  // ---------------------------------------------------------------- zoom

  fun applyZoom(value: Float) {
    zoom = value.coerceIn(MIN_ZOOM, MAX_ZOOM)
  }

  /** Persist the pinch result once, when the fingers leave the screen. */
  fun commitZoom() {
    prefs.zoom = zoom
  }

  // ---------------------------------------------------------------- theme

  fun setTheme(mode: ThemeMode) {
    themeMode = mode
    prefs.themeMode = mode
  }

  // ---------------------------------------------------------------- updates

  fun checkForUpdates(manual: Boolean) {
    viewModelScope.launch {
      val latest = withContext(Dispatchers.IO) { UpdateCheck.latestVersion() }
      prefs.lastUpdateCheck = System.currentTimeMillis()
      when {
        latest == null -> if (manual) send(UiEvent.Message("Could not check for updates"))
        UpdateCheck.isNewer(latest, BuildConfig.VERSION_NAME) ->
          updateInfo = UpdateInfo(BuildConfig.VERSION_NAME, latest)
        manual -> send(UiEvent.Message("QuickCSV ${BuildConfig.VERSION_NAME} is the newest version"))
      }
    }
  }

  fun dismissUpdate() {
    updateInfo = null
  }

  private fun maybeCheckForUpdates() {
    val day = 24L * 60L * 60L * 1000L
    if (System.currentTimeMillis() - prefs.lastUpdateCheck > day) checkForUpdates(manual = false)
  }

  // ---------------------------------------------------------------- helpers

  private fun send(event: UiEvent) {
    events.trySend(event)
  }

  companion object {
    private const val HISTORY_LIMIT = 100
    private const val HISTORY_CELLS = 250_000
    private const val HISTORY_CHARS = 2_000_000
    private const val PLAIN_UNDO_WINDOW_MS = 900L
    private const val NEW_FILE_CONTENT = ",,"
    private const val MIN_ZOOM = 0.75f
    private const val MAX_ZOOM = 2f

    /** Column widths are visual only: the CSV never stores them. */
    const val DEFAULT_COLUMN_WIDTH = 118f
    const val MIN_COLUMN_WIDTH = 56f
    const val MAX_COLUMN_WIDTH = 600f

    /** Column letters: A, B, … Z, AA, AB, … */
    fun columnName(index: Int): String {
      if (index < 0) return "?"
      var n = index
      val builder = StringBuilder()
      while (true) {
        builder.insert(0, ('A' + (n % 26)))
        n = n / 26 - 1
        if (n < 0) break
      }
      return builder.toString()
    }
  }
}
