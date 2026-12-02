package com.finnuen.quickcsv.data

/**
 * Reading and writing CSV text. RFC 4180 in the parts that matter here: fields may be
 * quoted, a quote inside a quoted field is doubled, and a newline may live inside a
 * quoted field. Rows are padded to a rectangle so the grid always has a cell for every
 * position.
 */
object CsvCodec {

  fun parse(text: String): MutableList<MutableList<String>> {
    val src = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    val rows = mutableListOf<MutableList<String>>()
    var row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var i = 0

    while (i < src.length) {
      val c = src[i]
      if (quoted) {
        when {
          c == '"' && i + 1 < src.length && src[i + 1] == '"' -> {
            field.append('"')
            i++
          }
          c == '"' -> quoted = false
          else -> field.append(c)
        }
      } else {
        when (c) {
          '"' -> if (field.isEmpty()) quoted = true else field.append(c)
          ',' -> {
            row.add(field.toString())
            field.setLength(0)
          }
          '\n' -> {
            row.add(field.toString())
            field.setLength(0)
            rows.add(row)
            row = mutableListOf()
          }
          else -> field.append(c)
        }
      }
      i++
    }

    if (field.isNotEmpty() || row.isNotEmpty()) {
      row.add(field.toString())
      rows.add(row)
    }

    if (rows.isEmpty()) rows.add(mutableListOf(""))
    normalise(rows)
    return rows
  }

  fun write(rows: List<List<String>>): String = buildString {
    rows.forEachIndexed { r, row ->
      if (r > 0) append('\n')
      row.forEachIndexed { c, cell ->
        if (c > 0) append(',')
        append(escape(cell))
      }
    }
  }

  fun escape(cell: String): String {
    val needsQuotes = cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
    return if (needsQuotes) "\"" + cell.replace("\"", "\"\"") + "\"" else cell
  }

  /** Makes every row the same width, so the grid has a rectangle to draw. */
  fun normalise(rows: MutableList<MutableList<String>>) {
    if (rows.isEmpty()) {
      rows.add(mutableListOf(""))
      return
    }
    val width = rows.maxOfOrNull { it.size } ?: 0
    rows.forEach { row ->
      while (row.size < width) row.add("")
    }
    if (width == 0) rows[0].add("")
  }
}
