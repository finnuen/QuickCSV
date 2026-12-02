package com.finnuen.quickcsv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import com.finnuen.quickcsv.ui.CsvTable
import com.finnuen.quickcsv.ui.QuickCsvTheme
import com.finnuen.quickcsv.ui.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CsvTableZoomTest {

  @get:Rule
  val rule = createComposeRule()

  @Test
  fun pinchingOutMakesTheCellsWider() {
    var zoom by mutableStateOf(1f)
    rule.setContent {
      QuickCsvTheme(ThemeMode.LIGHT) {
        CsvTable(
          rows = listOf(listOf("one", "two"), listOf("three", "four")),
          focusedCell = null,
          zoom = zoom,
          columnWidths = listOf(118f, 118f),
          onZoom = { zoom = it },
          onZoomFinished = {},
          onColumnWidth = { _, _ -> },
          onColumnWidthFinished = {},
          onCellChange = { _, _, _ -> },
          onCellFocus = { _, _ -> },
        )
      }
    }

    val before = rule.onAllNodes(hasSetTextAction())[0].fetchSemanticsNode().size.width
    // Pinch on the first cell, not on the empty space below the rows: this is where a
    // finger lands in practice, and the text field must not swallow the gesture.
    rule.onAllNodes(hasSetTextAction())[0].performTouchInput {
      pinch(
        start0 = center - Offset(30f, 0f),
        end0 = center - Offset(110f, 0f),
        start1 = center + Offset(30f, 0f),
        end1 = center + Offset(110f, 0f),
        durationMillis = 300,
      )
    }
    rule.waitForIdle()
    val after = rule.onAllNodes(hasSetTextAction())[0].fetchSemanticsNode().size.width

    assertTrue("cell width $before did not grow (now $after)", after > before)
  }
}
