package com.finnuen.quickcsv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The document as raw CSV text, the way a plain text editor shows it. What the user types
 * here is what Save and Share write; nothing parses it until the table view or the print
 * dialog asks for rows. Autocorrect and auto-capitalization are off so the keyboard
 * cannot rewrite commas, quotes or values.
 */
@Composable
fun PlainEditor(
  text: String,
  onTextChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val style = TextStyle(
    color = colors.onSurface,
    fontFamily = FontFamily.Monospace,
    fontSize = 14.sp,
    lineHeight = 21.sp,
  )
  Box(modifier.fillMaxSize().background(colors.surface)) {
    BasicTextField(
      value = text,
      onValueChange = onTextChange,
      modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
      textStyle = style,
      cursorBrush = SolidColor(colors.primary),
      singleLine = false,
      keyboardOptions = KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
      ),
    )
  }
}
