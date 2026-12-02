package com.finnuen.quickcsv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finnuen.quickcsv.Cell
import com.finnuen.quickcsv.EditorViewModel

private val BaseRowHeight = 48.dp
private val BaseGutterWidth = 40.dp
private val BaseHeaderHeight = 34.dp
private val ResizeHandleWidth = 18.dp

/**
 * The grid. The header and every row share one horizontal scroll state, so the columns
 * stay lined up and a sideways drag on any row moves the whole table.
 *
 * Two fingers scale the whole grid — cells, row height, gutter and text — and the scale
 * is persisted by the caller. One finger is left entirely to the rows: taps, typing and
 * scrolling behave as before. Dragging the divider at a column header's right edge widens
 * or narrows that column; double-tapping it fits the column to its widest visible value.
 * Widths are visual only: the CSV bytes never carry them.
 */
@Composable
fun CsvTable(
  rows: List<List<String>>,
  focusedCell: Cell?,
  zoom: Float,
  columnWidths: List<Float>,
  onZoom: (Float) -> Unit,
  onZoomFinished: () -> Unit,
  onColumnWidth: (Int, Float) -> Unit,
  onColumnWidthFinished: () -> Unit,
  onCellChange: (Int, Int, String) -> Unit,
  onCellFocus: (Cell, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val horizontal = rememberScrollState()
  val columns = rows.maxOfOrNull { it.size } ?: 0
  val colors = MaterialTheme.colorScheme
  val rowHeight = BaseRowHeight * zoom
  val gutterWidth = BaseGutterWidth * zoom
  val headerHeight = BaseHeaderHeight * zoom
  val labelSize = (11f * zoom).sp
  val density = LocalDensity.current
  val measurer = rememberTextMeasurer()
  val cellStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)

  val currentZoom = rememberUpdatedState(zoom)
  val currentOnZoom = rememberUpdatedState(onZoom)
  val currentOnZoomFinished = rememberUpdatedState(onZoomFinished)
  val latestRows = rememberUpdatedState(rows)
  val latestCellStyle = rememberUpdatedState(cellStyle)
  val latestOnColumnWidth = rememberUpdatedState(onColumnWidth)
  val latestOnColumnWidthFinished = rememberUpdatedState(onColumnWidthFinished)

  Column(
    modifier
      .fillMaxSize()
      .background(colors.surface)
      .pointerInput(Unit) {
        // The Initial pass runs before the row's horizontal scroll, so a pinch is not
        // stolen by the scroll. Only multi-finger changes are consumed.
        awaitEachGesture {
          awaitFirstDown(requireUnconsumed = false)
          var zoomed = false
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.none { it.pressed }) break
            if (event.changes.count { it.pressed } < 2) continue
            val factor = event.calculateZoom()
            if (factor == 1f) continue
            currentOnZoom.value(currentZoom.value * factor)
            event.changes.forEach { it.consume() }
            zoomed = true
          }
          if (zoomed) currentOnZoomFinished.value()
        }
      },
  ) {
    Row(Modifier.fillMaxWidth().height(headerHeight)) {
      Box(
        Modifier
          .width(gutterWidth)
          .fillMaxHeight()
          .background(colors.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          "#",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSize),
          color = colors.onSurfaceVariant,
        )
      }
      Row(Modifier.horizontalScroll(horizontal)) {
        for (c in 0 until columns) {
          HeaderCell(
            index = c,
            width = (widthOf(columnWidths, c) * zoom).dp,
            labelSize = (12f * zoom).sp,
            currentWidth = { widthOf(columnWidths, c) },
            zoom = zoom,
            onWidth = { width -> onColumnWidth(c, width) },
            onFinished = onColumnWidthFinished,
            onAutoFit = {
              val fitted = fitColumnWidth(
                index = c,
                rows = latestRows.value,
                measurer = measurer,
                style = latestCellStyle.value,
                density = density.density,
              )
              latestOnColumnWidth.value(c, fitted)
              latestOnColumnWidthFinished.value()
            },
          )
        }
      }
    }
    HorizontalDivider(color = colors.outlineVariant)

    LazyColumn(Modifier.weight(1f)) {
      itemsIndexed(rows) { r, row ->
        Row(Modifier.height(rowHeight)) {
          Box(
            Modifier
              .width(gutterWidth)
              .fillMaxHeight()
              .background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              "${r + 1}",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = labelSize),
              color = colors.onSurfaceVariant,
            )
          }
          Row(Modifier.horizontalScroll(horizontal)) {
            for (c in 0 until columns) {
              CsvCell(
                text = row.getOrElse(c) { "" },
                focused = focusedCell == Cell(r, c),
                cellWidth = (widthOf(columnWidths, c) * zoom).dp,
                fontSize = (14f * zoom).sp,
                padding = 8.dp * zoom,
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

private fun widthOf(widths: List<Float>, index: Int): Float =
  widths.getOrElse(index) { EditorViewModel.DEFAULT_COLUMN_WIDTH }
    .coerceIn(EditorViewModel.MIN_COLUMN_WIDTH, EditorViewModel.MAX_COLUMN_WIDTH)

/**
 * The widest value in the column at the 1x font size, plus the cell padding. The zoom
 * scales the font and the width together, so one base width fits at every zoom. Very
 * large sheets are sampled up to 5000 rows; a single double-tap should not block.
 */
private fun fitColumnWidth(
  index: Int,
  rows: List<List<String>>,
  measurer: TextMeasurer,
  style: TextStyle,
  density: Float,
): Float {
  var widestPx = 0
  var considered = 0
  for (row in rows) {
    if (considered++ >= 5000) break
    val text = row.getOrElse(index) { "" }
    if (text.isEmpty()) continue
    val width = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
    if (width > widestPx) widestPx = width
    if (widestPx / density >= EditorViewModel.MAX_COLUMN_WIDTH) break
  }
  return (widestPx / density + 20f)
    .coerceIn(EditorViewModel.MIN_COLUMN_WIDTH, EditorViewModel.MAX_COLUMN_WIDTH)
}

@Composable
private fun HeaderCell(
  index: Int,
  width: Dp,
  labelSize: TextUnit,
  currentWidth: () -> Float,
  zoom: Float,
  onWidth: (Float) -> Unit,
  onFinished: () -> Unit,
  onAutoFit: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val localDensity = LocalDensity.current
  val latestWidth = rememberUpdatedState(currentWidth)
  val latestZoom = rememberUpdatedState(zoom)
  val latestOnWidth = rememberUpdatedState(onWidth)
  val latestOnFinished = rememberUpdatedState(onFinished)
  val latestOnAutoFit = rememberUpdatedState(onAutoFit)

  Box(
    Modifier
      .width(width)
      .fillMaxHeight()
      .background(colors.surfaceContainerHigh)
      .border(0.5.dp, colors.outlineVariant),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      EditorViewModel.columnName(index),
      style = MaterialTheme.typography.labelMedium.copy(fontSize = labelSize),
      fontWeight = FontWeight.SemiBold,
      color = colors.onSurfaceVariant,
      maxLines = 1,
    )
    Box(
      Modifier
        .align(Alignment.CenterEnd)
        .fillMaxHeight()
        .width(ResizeHandleWidth)
        .semantics { contentDescription = "Resize column ${EditorViewModel.columnName(index)}" }
        .pointerInput(index) {
          var start = 0f
          detectHorizontalDragGestures(
            onDragStart = { start = latestWidth.value() },
            onHorizontalDrag = { change, dragAmount ->
              change.consume()
              start += dragAmount / localDensity.density / latestZoom.value
              latestOnWidth.value(start)
            },
            onDragEnd = { latestOnFinished.value() },
            onDragCancel = { latestOnFinished.value() },
          )
        }
        .pointerInput(index) {
          detectTapGestures(onDoubleTap = { latestOnAutoFit.value() })
        },
    )
  }
}

@Composable
private fun CsvCell(
  text: String,
  focused: Boolean,
  cellWidth: Dp,
  fontSize: TextUnit,
  padding: Dp,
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
      .width(cellWidth)
      .fillMaxHeight()
      .background(if (highlight) colors.primaryContainer else colors.surface)
      .border(0.5.dp, colors.outlineVariant)
      .onFocusChanged { onFocusChanged(it.isFocused) },
    textStyle = MaterialTheme.typography.bodyMedium.copy(
      fontSize = fontSize,
      color = if (highlight) colors.onPrimaryContainer else colors.onSurface,
    ),
    singleLine = true,
    cursorBrush = SolidColor(colors.primary),
    interactionSource = interaction,
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
    decorationBox = { inner ->
      Box(
        Modifier.fillMaxSize().padding(horizontal = padding),
        contentAlignment = Alignment.CenterStart,
      ) {
        inner()
      }
    },
  )
}
