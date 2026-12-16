package com.finnuen.quickcsv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PlaylistRemove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.finnuen.quickcsv.CsvFileItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The sidebar: the way into a file, and the list of files this app has open. */
@Composable
fun QuickCsvDrawer(
  documents: List<CsvFileItem>,
  currentPath: String?,
  storageLabel: String,
  usingPublicStorage: Boolean,
  version: String,
  onOpen: () -> Unit,
  onCreate: () -> Unit,
  onSelect: (String) -> Unit,
  onRename: (CsvFileItem) -> Unit,
  onDelete: (CsvFileItem) -> Unit,
  onRemoveFromList: (CsvFileItem) -> Unit,
  onClearList: () -> Unit,
  onReveal: (CsvFileItem) -> Unit,
  onGrantStorage: () -> Unit,
) {
  ModalDrawerSheet(modifier = Modifier.width(312.dp)) {
    Column(Modifier.fillMaxSize()) {
      Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primary),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            "C",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }
        Spacer(Modifier.width(12.dp))
        Column {
          Text("QuickCSV", style = MaterialTheme.typography.titleMedium)
          Text(
            "v$version",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      NavigationDrawerItem(
        label = { Text("Open file") },
        icon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
        selected = false,
        onClick = onOpen,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
      )
      NavigationDrawerItem(
        label = { Text("Create new") },
        icon = { Icon(Icons.AutoMirrored.Outlined.NoteAdd, contentDescription = null) },
        selected = false,
        onClick = onCreate,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
      )

      HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 12.dp))

      Row(
        Modifier.fillMaxWidth().padding(start = 28.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          "OPENED FILES",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
          onClick = onClearList,
          enabled = documents.isNotEmpty(),
          contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
          Text("Clear list", style = MaterialTheme.typography.labelSmall)
        }
      }

      LazyColumn(Modifier.weight(1f)) {
        if (documents.isEmpty()) {
          item {
            Text(
              "No files yet. Create one, or open a CSV from your storage.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
            )
          }
        }
        items(documents, key = { it.path }) { document ->
          FileRow(
            document = document,
            isCurrent = document.path == currentPath,
            onSelect = { onSelect(document.path) },
            onRename = { onRename(document) },
            onDelete = { onDelete(document) },
            onRemoveFromList = { onRemoveFromList(document) },
            onReveal = { onReveal(document) },
          )
        }
      }

      HorizontalDivider()
      Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp)) {
        Text(
          if (usingPublicStorage) "Files are saved in" else "Files are private to QuickCSV",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          storageLabel,
          style = MaterialTheme.typography.bodySmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (!usingPublicStorage) {
          TextButton(onClick = onGrantStorage, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("Allow storage access")
          }
        }
      }
    }
  }
}

@Composable
private fun FileRow(
  document: CsvFileItem,
  isCurrent: Boolean,
  onSelect: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit,
  onRemoveFromList: () -> Unit,
  onReveal: () -> Unit,
) {
  var menuOpen by remember { mutableStateOf(false) }
  val colors = MaterialTheme.colorScheme
  val stamp = remember(document.modified) {
    SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(document.modified))
  }

  Row(
    Modifier
      .fillMaxWidth()
      .padding(horizontal = 8.dp, vertical = 2.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(if (isCurrent) colors.secondaryContainer else colors.surface)
      .clickable(onClick = onSelect)
      .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      Icons.Outlined.Description,
      contentDescription = null,
      tint = if (isCurrent) colors.onSecondaryContainer else colors.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
      Text(
        document.name,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = if (isCurrent) colors.onSecondaryContainer else colors.onSurface,
      )
      Text(
        if (isCurrent) "Open now" else stamp,
        style = MaterialTheme.typography.labelSmall,
        color = if (isCurrent) colors.onSecondaryContainer else colors.onSurfaceVariant,
      )
    }
    Box {
      IconButton(onClick = { menuOpen = true }) {
        Icon(
          Icons.Filled.MoreVert,
          contentDescription = "More actions for ${document.name}",
          tint = if (isCurrent) colors.onSecondaryContainer else colors.onSurfaceVariant,
        )
      }
      DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
        DropdownMenuItem(
          text = { Text("Rename") },
          leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
          onClick = { menuOpen = false; onRename() },
        )
        DropdownMenuItem(
          text = { Text("Open in explorer") },
          leadingIcon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
          onClick = { menuOpen = false; onReveal() },
        )
        DropdownMenuItem(
          text = { Text("Remove from list") },
          leadingIcon = { Icon(Icons.Outlined.PlaylistRemove, contentDescription = null) },
          onClick = { menuOpen = false; onRemoveFromList() },
        )
        HorizontalDivider()
        DropdownMenuItem(
          text = { Text("Delete") },
          leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
          onClick = { menuOpen = false; onDelete() },
        )
      }
    }
  }
}

/** Small rounded chip used above the grid when storage access is missing. */
@Composable
fun StorageBanner(onGrant: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier
      .fillMaxWidth()
      .background(MaterialTheme.colorScheme.secondaryContainer)
      .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      "Files are private to QuickCSV",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
    TextButton(onClick = onGrant) { Text("Allow") }
  }
}
