package com.finnuen.quickcsv.ui

import android.Manifest
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.finnuen.quickcsv.BuildConfig
import com.finnuen.quickcsv.Cell
import com.finnuen.quickcsv.CsvFileItem
import com.finnuen.quickcsv.EditorViewModel
import com.finnuen.quickcsv.IncomingFile
import com.finnuen.quickcsv.UiEvent
import com.finnuen.quickcsv.data.StorageAccess
import com.finnuen.quickcsv.util.DocumentActions
import java.io.File
import kotlinx.coroutines.launch

private const val REPO_URL = "https://github.com/finnuen/QuickCSV"
private const val DOWNLOAD_URL = "$REPO_URL/releases/latest"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickCsvScreen(
  vm: EditorViewModel,
  incomingFile: State<IncomingFile?>,
  onIncomingConsumed: () -> Unit,
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val scope = rememberCoroutineScope()
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val snackbarHost = remember { SnackbarHostState() }
  val focusManager = LocalFocusManager.current

  var focusedCell by remember { mutableStateOf<Cell?>(null) }
  var menuOpen by remember { mutableStateOf(false) }
  var showCreate by remember { mutableStateOf(false) }
  var showTheme by remember { mutableStateOf(false) }
  var showAbout by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<CsvFileItem?>(null) }
  var deleteTarget by remember { mutableStateOf<CsvFileItem?>(null) }
  var removeListTarget by remember { mutableStateOf<CsvFileItem?>(null) }
  var clearListUnsaved by remember { mutableStateOf<List<String>?>(null) }
  var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

  val storagePermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      vm.refreshStorage()
    }

  fun requestStorage() {
    if (StorageAccess.usesRuntimePermission()) {
      storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    } else if (!StorageAccess.openSettings(context)) {
      scope.launch {
        snackbarHost.showSnackbar("Open Settings > Apps > QuickCSV to allow storage access")
      }
    }
  }

  /** Runs [action] straight away unless there are unsaved changes, which come first. */
  fun guard(action: () -> Unit) {
    if (vm.dirty) pendingAction = action else action()
  }

  val openPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      val name = DocumentActions.displayName(context, uri)
      guard { vm.importFile(uri, name) }
    }
  }
  val saveAsPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) vm.saveAs(uri)
    }

  fun share() {
    if (!DocumentActions.share(context, vm.currentName, vm.csvText())) {
      scope.launch { snackbarHost.showSnackbar("No app can share this file") }
    }
  }

  fun print() {
    if (!DocumentActions.print(context, vm.currentName, vm.printRows())) {
      scope.launch { snackbarHost.showSnackbar("No print service is available") }
    }
  }

  fun openLink(url: String) {
    if (!DocumentActions.openUrl(context, url)) {
      scope.launch { snackbarHost.showSnackbar("No app can open that link") }
    }
  }

  /** Applies a row or column change to the focused cell, then lets go of the keyboard. */
  fun editAtFocusedCell(change: (Cell?) -> Unit) {
    val target = focusedCell
    focusedCell = null
    focusManager.clearFocus()
    change(target)
  }

  LaunchedEffect(Unit) {
    for (event in vm.events) {
      when (event) {
        is UiEvent.Message -> snackbarHost.showSnackbar(event.text)
        is UiEvent.Undoable -> {
          val result = snackbarHost.showSnackbar(
            message = event.text,
            actionLabel = "UNDO",
            duration = SnackbarDuration.Short,
          )
          if (result == SnackbarResult.ActionPerformed) vm.undo()
        }
      }
    }
  }

  LaunchedEffect(drawerState.isOpen) {
    if (drawerState.isOpen) vm.refreshStorage()
  }

  // A highlight belongs to the document it was put on, not to the same cell number in
  // the document that replaces it.
  LaunchedEffect(vm.currentPath) {
    focusedCell = null
    focusManager.clearFocus()
  }

  // Switching between the table and the plain text editor lets go of the keyboard and
  // the cell highlight, so neither belongs to a view that is no longer on screen.
  LaunchedEffect(vm.plainMode) {
    focusedCell = null
    focusManager.clearFocus()
  }

  // Coming back from the storage settings or a picker can change what is reachable.
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    vm.refreshStorage()
  }

  val incoming = incomingFile.value
  LaunchedEffect(incoming) {
    val file = incoming ?: return@LaunchedEffect
    val name = DocumentActions.displayName(context, file.uri)
    onIncomingConsumed()
    guard { vm.importFile(file.uri, name) }
  }

  BackHandler {
    when {
      drawerState.isOpen -> scope.launch { drawerState.close() }
      vm.dirty -> pendingAction = { activity?.finish() }
      else -> activity?.finish()
    }
  }

  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      QuickCsvDrawer(
        documents = vm.documents,
        currentPath = vm.currentPath,
        storageLabel = vm.storageDir.absolutePath,
        usingPublicStorage = vm.usingPublicStorage,
        version = BuildConfig.VERSION_NAME,
        onOpen = { scope.launch { drawerState.close() }; openPicker.launch(arrayOf("*/*")) },
        onCreate = { scope.launch { drawerState.close() }; showCreate = true },
        onSelect = { path ->
          focusManager.clearFocus()
          scope.launch { drawerState.close() }
          if (path != vm.currentPath) guard { vm.openFile(path) }
        },
        onRename = { renameTarget = it },
        onDelete = { deleteTarget = it },
        onRemoveFromList = { item ->
          // Only the open document can hold unsaved edits; the others are files on disk.
          if (item.path == vm.currentPath && vm.dirty) {
            removeListTarget = item
          } else {
            vm.removeFromList(item.path)
          }
        },
        onClearList = {
          // Always confirm: the list is the only way back to a file, and a stray tap
          // should not empty it.
          clearListUnsaved =
            if (vm.dirty && vm.currentPath != null) listOf(vm.currentName) else emptyList()
        },
        onReveal = { item ->
          scope.launch { drawerState.close() }
          if (!DocumentActions.reveal(context, File(item.path))) {
            DocumentActions.copyPath(context, item.path)
            scope.launch { snackbarHost.showSnackbar("No file manager found — path copied") }
          }
        },
        onGrantStorage = { requestStorage() },
      )
    },
  ) {
    Scaffold(
      topBar = {
        TopAppBar(
          navigationIcon = {
            IconButton(onClick = {
              focusManager.clearFocus()
              scope.launch { drawerState.open() }
            }) {
              Icon(Icons.Filled.Menu, contentDescription = "Files")
            }
          },
          title = {
            Column {
              Text(
                vm.currentName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
              )
              if (vm.currentPath != null) {
                Text(
                  buildString {
                    if (vm.plainMode) {
                      append("Plain text")
                    } else {
                      append("${vm.rows.size} ${if (vm.rows.size == 1) "row" else "rows"}")
                      append(" · ")
                      append("${vm.columnCount} ${if (vm.columnCount == 1) "column" else "columns"}")
                    }
                    if (vm.dirty) append(" · unsaved")
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }
            }
          },
          actions = {
            IconButton(onClick = vm::undo, enabled = vm.undoCount > 0) {
              Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = vm::redo, enabled = vm.redoCount > 0) {
              Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
            }
            Box {
              IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "More")
              }
              DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                MenuItem("Save", Icons.Outlined.Save, vm.currentPath != null) {
                  menuOpen = false
                  vm.save()
                }
                MenuItem("Save as", Icons.Outlined.SaveAs, vm.currentPath != null) {
                  menuOpen = false
                  saveAsPicker.launch(vm.currentName)
                }
                MenuItem("Print", Icons.Outlined.Print, vm.currentPath != null) {
                  menuOpen = false
                  print()
                }
                MenuItem("Share", Icons.Outlined.Share, vm.currentPath != null) {
                  menuOpen = false
                  share()
                }
                HorizontalDivider()
                MenuItem(
                  label = if (vm.plainMode) "Table mode" else "Plain mode",
                  icon = if (vm.plainMode) Icons.Outlined.TableChart else Icons.Outlined.TextFields,
                  enabled = vm.currentPath != null,
                ) {
                  menuOpen = false
                  vm.applyPlainMode(!vm.plainMode)
                }
                if (vm.plainMode) {
                  DropdownMenuItem(
                    text = { Text("Disable line wrapping") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.WrapText, contentDescription = null) },
                    trailingIcon = {
                      if (vm.plainNoWrap) Icon(Icons.Filled.Check, contentDescription = "On")
                    },
                    enabled = vm.currentPath != null,
                    onClick = {
                      menuOpen = false
                      vm.applyPlainNoWrap(!vm.plainNoWrap)
                    },
                  )
                }
                MenuItem(themeLabel(vm.themeMode), themeIcon(vm.themeMode), true) {
                  menuOpen = false
                  showTheme = true
                }
                MenuItem("About", Icons.Outlined.Info, true) {
                  menuOpen = false
                  showAbout = true
                }
              }
            }
          },
        )
      },
      bottomBar = {
        if (vm.currentPath != null && !vm.plainMode) {
          EditorBar(
            onAddRow = { editAtFocusedCell { vm.addRow(it?.row) } },
            onRemoveRow = {
              editAtFocusedCell { vm.removeRow(it?.row ?: vm.rows.lastIndex) }
            },
            onAddColumn = { editAtFocusedCell { vm.addColumn(it?.col) } },
            onRemoveColumn = {
              editAtFocusedCell { vm.removeColumn(it?.col ?: (vm.columnCount - 1)) }
            },
          )
        }
      },
      snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
      Column(Modifier.padding(padding).fillMaxSize()) {
        if (!vm.usingPublicStorage) {
          StorageBanner(onGrant = { requestStorage() })
        }
        if (vm.currentPath == null) {
          EmptyState(
            onCreate = { showCreate = true },
            onOpen = { openPicker.launch(arrayOf("*/*")) },
            modifier = Modifier.weight(1f),
          )
        } else if (vm.plainMode) {
          key(vm.currentPath) {
            PlainEditor(
              text = vm.plainText,
              onTextChange = vm::updatePlainText,
              noWrap = vm.plainNoWrap,
              modifier = Modifier.weight(1f).imePadding(),
            )
          }
        } else {
          CsvTable(
            rows = vm.rows,
            focusedCell = focusedCell,
            zoom = vm.zoom,
            columnWidths = vm.columnWidths,
            onZoom = vm::applyZoom,
            onZoomFinished = vm::commitZoom,
            onColumnWidth = vm::setColumnWidth,
            onColumnWidthFinished = vm::commitColumnWidths,
            onCellChange = vm::setCell,
            onCellFocus = { cell, focused ->
              focusedCell = when {
                focused -> cell
                focusedCell == cell -> null
                else -> focusedCell
              }
              if (!focused) vm.endCellEdit()
            },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }

  if (showCreate) {
    NameDialog(
      title = "Create new CSV",
      label = "File name",
      initial = "untitled",
      confirmLabel = "Create",
      onDismiss = { showCreate = false },
      onConfirm = { name ->
        showCreate = false
        guard { vm.createFile(name) }
      },
    )
  }

  renameTarget?.let { document ->
    NameDialog(
      title = "Rename file",
      label = "File name",
      initial = document.name.removeSuffix(".csv"),
      confirmLabel = "Rename",
      onDismiss = { renameTarget = null },
      onConfirm = { name ->
        renameTarget = null
        vm.renameFile(document.path, name)
      },
    )
  }

  deleteTarget?.let { document ->
    ConfirmDialog(
      title = "Delete ${document.name}?",
      text = "The file is removed from storage. This cannot be undone.",
      confirmLabel = "Delete",
      onDismiss = { deleteTarget = null },
      onConfirm = {
        deleteTarget = null
        vm.deleteFile(document.path)
      },
    )
  }

  removeListTarget?.let { document ->
    RemoveListWarningDialog(
      title = "Remove from list?",
      message = "This file has unsaved changes. Removing it from the list discards them; the file on disk is not deleted.",
      files = listOf(document.name),
      onDismiss = { removeListTarget = null },
      onConfirm = {
        removeListTarget = null
        vm.removeFromList(document.path)
      },
    )
  }

  clearListUnsaved?.let { unsaved ->
    val count = vm.documents.size
    RemoveListWarningDialog(
      title = "Clear list?",
      message = if (unsaved.isEmpty()) {
        "This removes all $count ${if (count == 1) "file" else "files"} from the sidebar list. Files on disk are not deleted."
      } else {
        "These files have unsaved changes. Clearing the list discards them; the files on disk are not deleted."
      },
      files = unsaved,
      confirmLabel = if (unsaved.isEmpty()) "Clear list" else "Remove anyway",
      onDismiss = { clearListUnsaved = null },
      onConfirm = {
        clearListUnsaved = null
        vm.clearList()
        scope.launch { drawerState.close() }
      },
    )
  }

  if (showTheme) {
    ThemeDialog(
      current = vm.themeMode,
      onPick = { mode -> vm.setTheme(mode) },
      onDismiss = { showTheme = false },
    )
  }

  if (showAbout) {
    AboutDialog(
      version = BuildConfig.VERSION_NAME,
      onCheck = {
        showAbout = false
        vm.checkForUpdates(manual = true)
      },
      onOpenRepository = { openLink(REPO_URL) },
      onDismiss = { showAbout = false },
    )
  }

  vm.updateInfo?.let { info ->
    UpdateDialog(
      info = info,
      onOpen = {
        vm.dismissUpdate()
        openLink(DOWNLOAD_URL)
      },
      onDismiss = { vm.dismissUpdate() },
    )
  }

  pendingAction?.let { action ->
    LeaveDialog(
      onSave = {
        vm.saveAndThen {
          pendingAction = null
          action()
        }
      },
      onDiscard = {
        pendingAction = null
        action()
      },
      onCancel = { pendingAction = null },
    )
  }
}

@Composable
private fun MenuItem(
  label: String,
  icon: ImageVector,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  DropdownMenuItem(
    text = { Text(label) },
    leadingIcon = { Icon(icon, contentDescription = null) },
    enabled = enabled,
    onClick = onClick,
  )
}

private fun themeLabel(mode: ThemeMode): String = when (mode) {
  ThemeMode.SYSTEM -> "Theme: follow system"
  ThemeMode.LIGHT -> "Theme: light"
  ThemeMode.DARK -> "Theme: dark"
}

private fun themeIcon(mode: ThemeMode): ImageVector = when (mode) {
  ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
  ThemeMode.LIGHT -> Icons.Outlined.LightMode
  ThemeMode.DARK -> Icons.Outlined.DarkMode
}

/**
 * The add and remove controls. Deliberately large and split into rows on the left and
 * columns on the right, so the two are never confused for each other.
 */
@Composable
private fun EditorBar(
  onAddRow: () -> Unit,
  onRemoveRow: () -> Unit,
  onAddColumn: () -> Unit,
  onRemoveColumn: () -> Unit,
) {
  Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 2.dp) {
    Row(
      Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
      Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EditButton("Row", Icons.Filled.Add, "Add row", Modifier.weight(1f), onAddRow)
        EditButton("Row", Icons.Filled.Remove, "Remove row", Modifier.weight(1f), onRemoveRow)
      }
      Spacer(Modifier.width(18.dp))
      Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EditButton("Column", Icons.Filled.Add, "Add column", Modifier.weight(1f), onAddColumn)
        EditButton(
          "Column",
          Icons.Filled.Remove,
          "Remove column",
          Modifier.weight(1f),
          onRemoveColumn,
        )
      }
    }
  }
}

@Composable
private fun EditButton(
  label: String,
  icon: ImageVector,
  description: String,
  modifier: Modifier,
  onClick: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  Column(
    modifier
      .height(58.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(colors.surfaceContainerHighest)
      .clickable(onClickLabel = description, onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      icon,
      contentDescription = description,
      tint = colors.onSurface,
      modifier = Modifier.size(24.dp),
    )
    Spacer(Modifier.height(2.dp))
    Text(
      label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
      color = colors.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun EmptyState(onCreate: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
  Column(
    modifier.fillMaxSize().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      Icons.Outlined.Description,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.outline,
      modifier = Modifier.size(56.dp),
    )
    Spacer(Modifier.height(12.dp))
    Text("No file open", style = MaterialTheme.typography.titleMedium)
    Text(
      "Create a new CSV, or open one from your storage.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Button(onClick = onCreate) {
        Icon(Icons.AutoMirrored.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Create new")
      }
      OutlinedButton(onClick = onOpen) {
        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Open file")
      }
    }
  }
}
