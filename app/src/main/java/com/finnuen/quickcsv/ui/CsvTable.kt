package com.finnuen.quickcsv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finnuen.quickcsv.Cell
import com.finnuen.quickcsv.EditorViewModel

private val CellWidth = 118.dp
private val RowHeight = 48.dp
private val GutterWidth = 40.dp
private val HeaderHeight = 34.dp

/**
 * The grid. The header and every row share one horizontal scroll state, so the columns
 * stay lined up and a sideways drag on any row moves the whole table.
 */
@Composable
fun CsvTable(
  rows: List<List<String>>,
  focusedCell: Cell?,
  onCellChange: (Int, Int, String) -> Unit,
  onCellFocus: (Cell, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val horizontal = rememberScrollState()
  val columns = rows.maxOfOrNull { it.size } ?: 0
  val colors = MaterialTheme.colorScheme

  Column(modifier.fillMaxSize().background(colors.surface)) {
    Row(Modifier.fillMaxWidth().height(HeaderHeight)) {
      Box(
        Modifier
          .width(GutterWidth)
          .fillMaxHeight()
          .background(colors.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
      ) {
        Text("#", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
      }
      Row(Modifier.horizontalScroll(horizontal)) {
        for (c in 0 until columns) {
          Box(
            Modifier
              .width(CellWidth)
              .fillMaxHeight()
              .background(colors.surfaceContainerHigh)
              .border(0.5.dp, colors.outlineVariant),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              EditorViewModel.columnName(c),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = colors.onSurfaceVariant,
            )
          }
        }
      }
    }
    HorizontalDivider(color = colors.outlineVariant)

    LazyColumn(Modifier.weight(1f)) {
      itemsIndexed(rows) { r, row ->
        Row(Modifier.height(RowHeight)) {
          Box(
            Modifier
              .width(GutterWidth)
              .fillMaxHeight()
              .background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              "${r + 1}",
              style = MaterialTheme.typography.labelSmall,
              color = colors.onSurfaceVariant,
            )
          }
          Row(Modifier.horizontalScroll(horizontal)) {
            for (c in 0 until columns) {
              CsvCell(
                text = row.getOrElse(c) { "" },
                focused = focusedCell == Cell(r, c),
                onValueChange = { onCellChange(r, c, it) },
                onFocusChanged = { onCellFocus(Cell(r, c), it) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CsvCell(
  text: String,
  focused: Boolean,
  onValueChange: (String) -> Unit,
  onFocusChanged: (Boolean) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val interaction = remember { MutableInteractionSource() }
  val isFocused by interaction.collectIsFocusedAsState()
  val highlight = focused || isFocused
  val focusManager = LocalFocusManager.current

  BasicTextField(
    value = text,
    onValueChange = onValueChange,
    modifier = Modifier
      .width(CellWidth)
      .fillMaxHeight()
      .background(if (highlight) colors.primaryContainer else colors.surface)
      .border(0.5.dp, colors.outlineVariant)
      .onFocusChanged { onFocusChanged(it.isFocused) },
    textStyle = MaterialTheme.typography.bodyMedium.copy(
      fontSize = 14.sp,
      color = if (highlight) colors.onPrimaryContainer else colors.onSurface,
    ),
    singleLine = true,
    cursorBrush = SolidColor(colors.primary),
    interactionSource = interaction,
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
    decorationBox = { inner ->
      Box(
        Modifier.fillMaxSize().padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        inner()
      }
    },
  )
}
