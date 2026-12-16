package com.finnuen.quickcsv.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.finnuen.quickcsv.UpdateInfo

/**
 * The shared dialog frame. Every modal keeps its cancel/close/later button on the right,
 * with the main action to its left. Material 3's [AlertDialog] lays out `dismissButton`
 * before `confirmButton`, so [actions] goes in the first slot and [dismiss] in the second.
 */
@Composable
private fun QuickCsvDialog(
  onDismissRequest: () -> Unit,
  title: String,
  text: @Composable () -> Unit,
  actions: @Composable () -> Unit = {},
  dismiss: @Composable () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismissRequest,
    title = { Text(title) },
    text = text,
    dismissButton = actions,
    confirmButton = dismiss,
  )
}

/** Asks for a file name. Used by both Create new and Rename. */
@Composable
fun NameDialog(
  title: String,
  label: String,
  initial: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var value by remember {
    mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
  }
  val focus = remember { FocusRequester() }
  LaunchedEffect(Unit) { focus.requestFocus() }

  QuickCsvDialog(
    onDismissRequest = onDismiss,
    title = title,
    text = {
      OutlinedTextField(
        value = value,
        onValueChange = { value = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(
          onDone = { if (value.text.isNotBlank()) onConfirm(value.text) },
        ),
      )
    },
    actions = {
      TextButton(
        onClick = { onConfirm(value.text) },
        enabled = value.text.isNotBlank(),
      ) { Text(confirmLabel) }
    },
    dismiss = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun ConfirmDialog(
  title: String,
  text: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  QuickCsvDialog(
    onDismissRequest = onDismiss,
    title = title,
    text = { Text(text) },
    actions = {
      TextButton(onClick = onConfirm) {
        Text(confirmLabel, color = MaterialTheme.colorScheme.error)
      }
    },
    dismiss = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

/**
 * Confirms removing files from the sidebar list. Lists the files with unsaved edits,
 * if any; removing from the list never deletes anything on disk.
 */
@Composable
fun RemoveListWarningDialog(
  title: String,
  message: String,
  files: List<String>,
  confirmLabel: String = "Remove anyway",
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  QuickCsvDialog(
    onDismissRequest = onDismiss,
    title = title,
    text = {
      Column {
        Text(message)
        if (files.isNotEmpty()) {
          Column(Modifier.padding(top = 10.dp)) {
            files.forEach { name ->
              Text(
                "• $name",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 2.dp),
              )
            }
          }
        }
      }
    },
    actions = {
      TextButton(onClick = onConfirm) {
        Text(confirmLabel, color = MaterialTheme.colorScheme.error)
      }
    },
    dismiss = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun ThemeDialog(current: ThemeMode, onPick: (ThemeMode) -> Unit, onDismiss: () -> Unit) {
  QuickCsvDialog(
    onDismissRequest = onDismiss,
    title = "Appearance",
    text = {
      Column {
        ThemeOption("Follow system", current == ThemeMode.SYSTEM) { onPick(ThemeMode.SYSTEM) }
        ThemeOption("Light", current == ThemeMode.LIGHT) { onPick(ThemeMode.LIGHT) }
        ThemeOption("Dark", current == ThemeMode.DARK) { onPick(ThemeMode.DARK) }
      }
    },
    dismiss = { TextButton(onClick = onDismiss) { Text("Done") } },
  )
}

@Composable
private fun ThemeOption(label: String, selected: Boolean, onPick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clickable(onClick = onPick).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = onPick)
    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 4.dp))
  }
}

@Composable
fun LeaveDialog(
  onSave: () -> Unit,
  onDiscard: () -> Unit,
  onCancel: () -> Unit,
) {
  QuickCsvDialog(
    onDismissRequest = onCancel,
    title = "Unsaved changes",
    text = { Text("Save this file before moving on?") },
    actions = {
      Row {
        TextButton(onClick = onSave) { Text("Save") }
        TextButton(onClick = onDiscard) { Text("Discard") }
      }
    },
    dismiss = { TextButton(onClick = onCancel) { Text("Cancel") } },
  )
}

@Composable
fun AboutDialog(
  version: String,
  onCheck: () -> Unit,
  onOpenRepository: () -> Unit,
  onDismiss: () -> Unit,
) {
  QuickCsvDialog(
    onDismissRequest = onDismiss,
    title = "QuickCSV",
    text = {
      Column {
        Text("Version $version", style = MaterialTheme.typography.bodyMedium)
        Text(
          "A plain CSV editor: open, edit and save comma-separated files without a spreadsheet app.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 8.dp),
        )
        TextButton(
          onClick = onOpenRepository,
          contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
          modifier = Modifier.padding(top = 4.dp),
        ) { Text("github.com/finnuen/QuickCSV") }
      }
    },
    actions = { TextButton(onClick = onCheck) { Text("Check for updates") } },
    dismiss = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}

@Composable
fun UpdateDialog(info: UpdateInfo, onOpen: () -> Unit, onDismiss: () -> Unit) {
  QuickCsvDialog(
    onDismissRequest = onDismiss,
    title = "Update available",
    text = {
      Text("Version ${info.latest} is available — this is ${info.current}.")
    },
    actions = { TextButton(onClick = onOpen) { Text("Open download page") } },
    dismiss = { TextButton(onClick = onDismiss) { Text("Later") } },
  )
}
