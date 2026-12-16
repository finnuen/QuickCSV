package com.finnuen.quickcsv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.roundToInt

private val GutterPaddingLeft = 12.dp
private val GutterPaddingRight = 8.dp
private val TextPaddingHorizontal = 12.dp
private val TextPaddingVertical = 10.dp

/**
 * The document as raw CSV text, the way a plain text editor shows it: a line-number gutter
 * on the left, a monospace font, and wrapping that can be turned off. What the user types
 * here is what Save and Share write; nothing parses it until the table view or the print
 * dialog asks for rows. Autocorrect and auto-capitalization are off so the keyboard
 * cannot rewrite commas, quotes or values.
 *
 * The text field does not scroll itself: the gutter and the text sit in one vertical
 * scroll, so the numbers travel with their lines. With wrapping off the text sits in its
 * own horizontal scroll, so the gutter stays put while long lines move sideways. The
 * gutter's numbers come from the same TextMeasurer layout as the field (same style, same
 * width), which is what keeps them on the right lines when a long line wraps.
 */
@Composable
fun PlainEditor(
  text: String,
  onTextChange: (String) -> Unit,
  noWrap: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val density = LocalDensity.current
  val measurer = rememberTextMeasurer()
  val style = TextStyle(
    color = colors.onSurface,
    fontFamily = FontFamily.Monospace,
    fontSize = 14.sp,
    lineHeight = 21.sp,
  )
  val numberStyle = remember(style, colors.onSurfaceVariant) {
    style.copy(color = colors.onSurfaceVariant)
  }
  val vertical = rememberScrollState()
  val horizontal = rememberScrollState()
  var fieldValue by remember { mutableStateOf(TextFieldValue(text, TextRange(0))) }

  // Typing updates fieldValue first and the caller's text after it; an external change
  // (undo, redo, a new file) arrives here and keeps the cursor in range.
  LaunchedEffect(text) {
    if (fieldValue.text != text) {
      val start = fieldValue.selection.start.coerceIn(0, text.length)
      val end = fieldValue.selection.end.coerceIn(0, text.length)
      fieldValue = fieldValue.copy(text = text, selection = TextRange(start, end), composition = null)
    }
  }

  BoxWithConstraints(modifier.fillMaxSize().background(colors.surface)) {
    val totalWidthPx = constraints.maxWidth
    val viewportHeightPx = constraints.maxHeight

    val logicalLines = remember(text) { text.count { it == '\n' } + 1 }
    val digits = logicalLines.toString().length
    val widestNumberPx = remember(digits, numberStyle) {
      measurer.measure("0".repeat(digits), numberStyle).size.width
    }
    val gutterPadPx = with(density) {
      GutterPaddingLeft.roundToPx() + GutterPaddingRight.roundToPx()
    }
    val gutterWidth = with(density) { (widestNumberPx + gutterPadPx).toDp() }
    val gutterWidthPx = with(density) { gutterWidth.roundToPx() }
    val textViewportPx = (totalWidthPx - gutterWidthPx).coerceAtLeast(1)
    val textPadPx = with(density) { TextPaddingHorizontal.roundToPx() * 2 }
    val innerWidthPx = (textViewportPx - textPadPx).coerceAtLeast(1)

    val layout = remember(text, innerWidthPx, noWrap, style) {
      measurer.measure(
        text = text,
        style = style,
        softWrap = !noWrap,
        constraints = if (noWrap) Constraints() else Constraints(maxWidth = innerWidthPx),
      )
    }
    val lineHeightPx = remember(style) {
      val sample = measurer.measure("A", style)
      sample.getLineBottom(0) - sample.getLineTop(0)
    }
    // The first visual line of every logical line: the y where its number is drawn.
    val lineTops = remember(layout, text) {
      val starts = ArrayList<Int>()
      starts.add(0)
      for (i in text.indices) if (text[i] == '\n') starts.add(i + 1)
      val lastLine = layout.lineCount - 1
      starts.map { offset ->
        when {
          layout.lineCount == 0 -> 0f
          // A trailing newline may leave the layout without a visual line for the empty
          // last line; its number still belongs one line down.
          offset == text.length && layout.getLineStart(lastLine) < text.length ->
            layout.getLineBottom(lastLine)
          else -> layout.getLineTop(layout.getLineForOffset(offset.coerceIn(0, text.length)))
        }
      }
    }
    val contentHeightPx = max(layout.size.height.toFloat(), lineHeightPx)
    val verticalPadPx = with(density) { TextPaddingVertical.roundToPx() }.toFloat()
    val editorHeightPx = max(contentHeightPx + verticalPadPx * 2, viewportHeightPx.toFloat())
    val viewportHeightDp = with(density) { viewportHeightPx.toDp() }
    val textViewportDp = with(density) { textViewportPx.toDp() }
    val scrollMarginPx = with(density) { 8.dp.roundToPx() }

    // The field does not scroll itself inside these scroll containers, so it cannot bring
    // its cursor into view on its own: after every cursor move or shrink of the viewport
    // (the keyboard opening), nudge the two scroll states just enough to show the caret.
    LaunchedEffect(text, fieldValue.selection, layout, viewportHeightPx, textViewportPx, noWrap) {
      val offset = fieldValue.selection.end.coerceIn(0, text.length)
      val cursor = layout.getCursorRect(offset)
      val top = verticalPadPx + cursor.top
      val bottom = verticalPadPx + cursor.bottom
      val viewTop = vertical.value.toFloat()
      val vTarget: Float? = when {
        bottom + scrollMarginPx > viewTop + viewportHeightPx ->
          bottom + scrollMarginPx - viewportHeightPx
        top - scrollMarginPx < viewTop -> top - scrollMarginPx
        else -> null
      }
      val hTarget: Float? = if (noWrap) {
        val x = textPadPx / 2f + cursor.left
        val viewLeft = horizontal.value.toFloat()
        when {
          x + scrollMarginPx > viewLeft + textViewportPx ->
            x + scrollMarginPx - textViewportPx
          x - scrollMarginPx < viewLeft -> x - scrollMarginPx
          else -> null
        }
      } else {
        null
      }
      if (vTarget != null || hTarget != null) {
        // Let the frame lay the new text out before scrolling: the scroll ranges follow it.
        withFrameNanos { }
        if (vTarget != null) vertical.scrollTo(vTarget.roundToInt())
        if (hTarget != null) horizontal.scrollTo(hTarget.roundToInt())
      }
    }

    Row(
      Modifier
        .fillMaxSize()
        .verticalScroll(vertical)
    ) {
      Canvas(
        Modifier
          .width(gutterWidth)
          .height(with(density) { editorHeightPx.toDp() })
      ) {
        drawRect(colors.surfaceContainerLow)
        val dividerX = size.width - 0.5.dp.toPx()
        drawLine(
          color = colors.outlineVariant,
          start = Offset(dividerX, 0f),
          end = Offset(dividerX, size.height),
          strokeWidth = 1.dp.toPx(),
        )
        val scrollTop = vertical.value.toFloat()
        val scrollBottom = scrollTop + viewportHeightPx.toFloat()
        lineTops.forEachIndexed { index, top ->
          val y = verticalPadPx + top
          if (y + lineHeightPx < scrollTop || y > scrollBottom) return@forEachIndexed
          val label = (index + 1).toString()
          val labelWidth = measurer.measure(label, numberStyle).size.width
          drawText(
            textMeasurer = measurer,
            text = label,
            topLeft = Offset(
              x = size.width - GutterPaddingRight.toPx() - labelWidth,
              y = y,
            ),
            style = numberStyle,
            maxLines = 1,
          )
        }
      }
      Box(
        Modifier
          .weight(1f)
          .then(if (noWrap) Modifier.horizontalScroll(horizontal) else Modifier)
      ) {
        BasicTextField(
          value = fieldValue,
          onValueChange = { value ->
            fieldValue = value
            if (value.text != text) onTextChange(value.text)
          },
          modifier = Modifier
            .then(
              if (noWrap) Modifier.widthIn(min = textViewportDp)
              else Modifier.fillMaxWidth()
            )
            .heightIn(min = viewportHeightDp)
            .padding(
              start = TextPaddingHorizontal,
              end = TextPaddingHorizontal,
              top = TextPaddingVertical,
              bottom = TextPaddingVertical,
            ),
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
  }
}
