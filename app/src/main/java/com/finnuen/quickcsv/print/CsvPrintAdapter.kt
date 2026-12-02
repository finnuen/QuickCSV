package com.finnuen.quickcsv.print

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.pdf.PrintedPdfDocument
import android.text.TextPaint
import android.text.TextUtils
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/** Prints the open table as a ruled PDF through the system print dialog. */
class CsvPrintAdapter(
  private val context: Context,
  private val title: String,
  rawData: List<List<String>>,
) : PrintDocumentAdapter() {

  /**
   * A newline cannot be drawn by Canvas.drawText, and a printed cell has one line, so the
   * cell is flattened once here rather than at every page.
   */
  private val data: List<List<String>> =
    rawData.map { row -> row.map { cell -> cell.replace('\n', ' ').replace('\r', ' ') } }

  private var document: PrintedPdfDocument? = null
  private var layout: TableLayout? = null

  override fun onLayout(
    oldAttributes: PrintAttributes?,
    newAttributes: PrintAttributes?,
    cancellationSignal: CancellationSignal?,
    callback: LayoutResultCallback?,
    extras: Bundle?,
  ) {
    if (cancellationSignal?.isCanceled == true) {
      callback?.onLayoutCancelled()
      return
    }
    val attributes = newAttributes ?: PrintAttributes.Builder().build()
    document?.close()
    val pdf = PrintedPdfDocument(context, attributes)
    document = pdf
    val spec = TableLayout(pdf.pageWidth, pdf.pageHeight, title, data)
    layout = spec
    val info = PrintDocumentInfo.Builder(title)
      .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
      .setPageCount(spec.pageCount)
      .build()
    callback?.onLayoutFinished(info, true)
  }

  override fun onWrite(
    pages: Array<out PageRange>?,
    destination: ParcelFileDescriptor?,
    cancellationSignal: CancellationSignal?,
    callback: WriteResultCallback?,
  ) {
    val pdf = document
    val spec = layout
    if (pdf == null || spec == null || destination == null) {
      callback?.onWriteFailed(null)
      return
    }
    try {
      val wanted = if (pages == null || pages.any { it == PageRange.ALL_PAGES }) {
        (0 until spec.pageCount).toList()
      } else {
        pages.flatMap { range -> (range.start..range.end).toList() }
          .filter { it in 0 until spec.pageCount }
          .distinct()
      }
      for (page in wanted) {
        if (cancellationSignal?.isCanceled == true) {
          callback?.onWriteCancelled()
          return
        }
        val pdfPage = pdf.startPage(page)
        spec.draw(pdfPage.canvas, page)
        pdf.finishPage(pdfPage)
      }
      FileOutputStream(destination.fileDescriptor).use { pdf.writeTo(it) }
      callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
      // The document is closed in onFinish, not here: the framework may ask for another
      // write and will call onFinish when the job is done.
    } catch (e: Exception) {
      callback?.onWriteFailed(e.message)
    }
  }

  override fun onFinish() {
    document?.close()
    document = null
    layout = null
  }

  private class TableLayout(
    private val pageWidth: Int,
    private val pageHeight: Int,
    private val title: String,
    private val data: List<List<String>>,
  ) {
    // The PrintedPdfDocument canvas is measured in points (1/72 inch), whatever DPI the
    // print attributes carry, so every size below is in points and is not scaled again.
    private val margin = 28f
    private val rowHeight = 16f
    private val padding = 4f

    private val titlePaint = TextPaint().apply {
      textSize = 11f
      isAntiAlias = true
      color = Color.BLACK
      isFakeBoldText = true
    }
    private val cellPaint = TextPaint().apply {
      textSize = 8.5f
      isAntiAlias = true
      color = Color.BLACK
    }
    private val footerPaint = TextPaint().apply {
      textSize = 7.5f
      isAntiAlias = true
      color = Color.GRAY
    }
    private val linePaint = Paint().apply {
      color = Color.rgb(190, 190, 190)
      strokeWidth = 0.6f
      style = Paint.Style.STROKE
      isAntiAlias = true
    }

    private val columnCount = data.maxOfOrNull { it.size } ?: 0

    private val columnWidths: FloatArray = run {
      if (columnCount == 0) return@run FloatArray(0)
      val available = pageWidth - margin * 2
      val natural = FloatArray(columnCount) { c ->
        var widest = 22f
        for (r in 0 until min(data.size, 60)) {
          val text = data[r].getOrElse(c) { "" }
          widest = max(widest, cellPaint.measureText(text.take(40)) + padding * 2)
        }
        min(widest, 110f)
      }
      val total = natural.sum()
      if (total <= 0f) FloatArray(columnCount) { available / columnCount }
      else FloatArray(columnCount) { natural[it] * available / total }
    }

    private val titleBaseline = margin + 10f
    private val tableTop = titleBaseline + 12f
    private val footerBaseline = pageHeight - margin
    private val rowsPerPage = max(1, ((footerBaseline - 10f - tableTop) / rowHeight).toInt())

    val pageCount: Int = max(1, (data.size + rowsPerPage - 1) / rowsPerPage)

    fun draw(canvas: Canvas, pageIndex: Int) {
      canvas.drawText(title, margin, titleBaseline, titlePaint)
      val counter = "Page ${pageIndex + 1} of $pageCount"
      canvas.drawText(
        counter,
        pageWidth - margin - titlePaint.measureText(counter),
        titleBaseline,
        footerPaint,
      )

      if (columnCount == 0 || data.isEmpty()) return

      val firstRow = pageIndex * rowsPerPage
      val lastRow = min(firstRow + rowsPerPage, data.size)
      val tableWidth = columnWidths.sum()
      val tableBottom = tableTop + (lastRow - firstRow) * rowHeight

      for (r in firstRow until lastRow) {
        val y = tableTop + (r - firstRow) * rowHeight
        var x = margin
        for (c in 0 until columnCount) {
          val text = data[r].getOrElse(c) { "" }
          val room = columnWidths[c] - padding * 2
          if (room > 0f && text.isNotEmpty()) {
            val line = TextUtils.ellipsize(text, cellPaint, room, TextUtils.TruncateAt.END)
            canvas.drawText(line, 0, line.length, x + padding, y + rowHeight * 0.68f, cellPaint)
          }
          x += columnWidths[c]
        }
      }

      canvas.drawRect(margin, tableTop, margin + tableWidth, tableBottom, linePaint)
      for (r in 1 until (lastRow - firstRow)) {
        val y = tableTop + r * rowHeight
        canvas.drawLine(margin, y, margin + tableWidth, y, linePaint)
      }
      var x = margin
      for (c in 0 until columnCount - 1) {
        x += columnWidths[c]
        canvas.drawLine(x, tableTop, x, tableBottom, linePaint)
      }

      canvas.drawText("QuickCSV", margin, footerBaseline, footerPaint)
    }
  }
}
