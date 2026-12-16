package com.finnuen.quickcsv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTextReplacement
import com.finnuen.quickcsv.ui.PlainEditor
import com.finnuen.quickcsv.ui.QuickCsvTheme
import com.finnuen.quickcsv.ui.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PlainEditorTest {

  @get:Rule
  val rule = createComposeRule()

  @Test
  fun rawTextIncludingNewlinesReachesTheCallback() {
    var text by mutableStateOf("a,b\n")
    rule.setContent {
      QuickCsvTheme(ThemeMode.LIGHT) {
        PlainEditor(text = text, onTextChange = { text = it }, noWrap = false)
      }
    }

    rule.onNode(hasSetTextAction()).performTextReplacement("x,y\nz,w")
    rule.waitForIdle()

    assertEquals("x,y\nz,w", text)
  }

  @Test
  fun theNoWrapEditorIsStillEditable() {
    var text by mutableStateOf("a long line, with commas\nsecond")
    rule.setContent {
      QuickCsvTheme(ThemeMode.LIGHT) {
        PlainEditor(text = text, onTextChange = { text = it }, noWrap = true)
      }
    }

    rule.onNode(hasSetTextAction()).performTextReplacement("x\n y")
    rule.waitForIdle()

    assertEquals("x\n y", text)
  }
}
