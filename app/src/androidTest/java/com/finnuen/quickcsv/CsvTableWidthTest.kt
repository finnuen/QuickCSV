package com.finnuen.quickcsv

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.finnuen.quickcsv.ui.CsvTable
import com.finnuen.quickcsv.ui.QuickCsvTheme
import com.finnuen.quickcsv.ui.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CsvTableWidthTest {

  @get:Rule
  val rule = createComposeRule()

  private fun showTable(rows: List<List<String>>, widths: MutableList<Float>) {
    var zoom by mutableStateOf(1f)
    rule.setContent {
      QuickCsvTheme(ThemeMode.LIGHT) {
        CsvTable(
          rows = rows,
          focusedCell = null,
          zoom = zoom,
          columnWidths = widths,
          onZoom = { zoom = it },
          onZoomFinished = {},
          onColumnWidth = { index, width -> widths[index] = width },
          onColumnWidthFinished = {},
          onCellChange = { _, _, _ -> },
          onCellFocus = { _, _ -> },
        )
      }
    }
  }

  private fun firstCellWidth(): Int =
    rule.onAllNodes(hasSetTextAction())[0].fetchSemanticsNode().size.width

  @Test
  fun draggingTheDividerWidensTheColumn() {
    val widths = mutableStateListOf(118f, 118f)
    showTable(listOf(listOf("one", "two")), widths)

    val before = firstCellWidth()
    rule.onNodeWithContentDescription("Resize column A").performTouchInput {
      swipe(
        start = center,
        end = center + Offset(120f, 0f),
        durationMillis = 250,
      )
    }
    rule.waitForIdle()

    assertTrue("column did not grow: $before -> ${firstCellWidth()}", firstCellWidth() > before)
    assertTrue("width callback was not called: ${widths[0]}", widths[0] > 118f)
  }

  @Test
  fun doubleTapShrinksAnOverwideColumn() {
    val widths = mutableStateListOf(300f, 118f)
    showTable(listOf(listOf("a", "two")), widths)

    rule.onNodeWithContentDescription("Resize column A").performTouchInput { doubleClick() }
    rule.waitForIdle()

    assertEquals(EditorViewModel.MIN_COLUMN_WIDTH, widths[0], 0.5f)
  }

  @Test
  fun doubleTapWidensANarrowColumnForLongText() {
    val widths = mutableStateListOf(EditorViewModel.MIN_COLUMN_WIDTH, 118f)
    showTable(listOf(listOf("a fairly long value that needs room", "two")), widths)

    rule.onNodeWithContentDescription("Resize column A").performTouchInput { doubleClick() }
    rule.waitForIdle()

    assertTrue("narrow column was not fitted: ${widths[0]}", widths[0] > EditorViewModel.MIN_COLUMN_WIDTH + 20f)
  }
}
