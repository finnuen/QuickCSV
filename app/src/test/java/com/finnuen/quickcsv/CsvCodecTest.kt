package com.finnuen.quickcsv

import com.finnuen.quickcsv.data.CsvCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvCodecTest {

  @Test
  fun readsPlainRows() {
    val rows = CsvCodec.parse("a,b\nc,d")
    assertEquals(2, rows.size)
    assertEquals(listOf("a", "b"), rows[0])
    assertEquals(listOf("c", "d"), rows[1])
  }

  @Test
  fun keepsCommasInsideQuotes() {
    val rows = CsvCodec.parse("\"one, two\",three")
    assertEquals(listOf("one, two", "three"), rows[0])
  }

  @Test
  fun unescapesDoubledQuotes() {
    val rows = CsvCodec.parse("\"say \"\"hi\"\"\",x")
    assertEquals(listOf("say \"hi\"", "x"), rows[0])
  }

  @Test
  fun keepsNewlinesInsideQuotes() {
    val rows = CsvCodec.parse("\"line one\nline two\",b")
    assertEquals(1, rows.size)
    assertEquals("line one\nline two", rows[0][0])
  }

  @Test
  fun handlesCarriageReturnsAndBom() {
    val rows = CsvCodec.parse("\uFEFFa,b\r\nc,d\r\n")
    assertEquals(2, rows.size)
    assertEquals(listOf("a", "b"), rows[0])
  }

  @Test
  fun padsRaggedRowsToARectangle() {
    val rows = CsvCodec.parse("a,b,c\nd")
    assertEquals(2, rows.size)
    assertEquals(3, rows[1].size)
    assertEquals("", rows[1][2])
  }

  @Test
  fun emptyTextStillGivesOneCell() {
    val rows = CsvCodec.parse("")
    assertEquals(1, rows.size)
    assertEquals(1, rows[0].size)
  }

  @Test
  fun aTrailingNewlineDoesNotAddARow() {
    val rows = CsvCodec.parse("a,b\n")
    assertEquals(1, rows.size)
    assertEquals(listOf("a", "b"), rows[0])
  }

  @Test
  fun blankLinesAreRows() {
    val rows = CsvCodec.parse("a\n\nb")
    assertEquals(3, rows.size)
    assertEquals(listOf(""), rows[1])
  }

  @Test
  fun normaliseTurnsAnEmptyListIntoOneCell() {
    val rows = mutableListOf<MutableList<String>>()
    CsvCodec.normalise(rows)
    assertEquals(listOf(listOf("")), rows)
  }

  @Test
  fun aCarriageReturnInAValueIsQuoted() {
    assertEquals("\"two\rlines\"", CsvCodec.escape("two\rlines"))
  }

  @Test
  fun anEmptyCellSurvivesARoundTrip() {
    val original = listOf(listOf(""))
    assertEquals(original, CsvCodec.parse(CsvCodec.write(original)))
  }

  @Test
  fun writesQuotesOnlyWhenNeeded() {
    assertEquals("plain,text", CsvCodec.write(listOf(listOf("plain", "text"))))
    assertEquals("\"a,b\",c", CsvCodec.write(listOf(listOf("a,b", "c"))))
    assertEquals("\"say \"\"hi\"\"\"", CsvCodec.write(listOf(listOf("say \"hi\""))))
  }

  @Test
  fun roundTripsAwkwardValues() {
    val original = listOf(
      listOf("name", "note", "value"),
      listOf("Ana", "likes, commas", "3"),
      listOf("Bo", "a \"quote\"", "4.5"),
      listOf("Cy", "two\nlines", ""),
    )
    val parsed = CsvCodec.parse(CsvCodec.write(original))
    assertEquals(original, parsed)
  }

  @Test
  fun columnNamesGoPastZ() {
    assertEquals("A", EditorViewModel.columnName(0))
    assertEquals("Z", EditorViewModel.columnName(25))
    assertEquals("AA", EditorViewModel.columnName(26))
    assertEquals("AB", EditorViewModel.columnName(27))
    assertEquals("BA", EditorViewModel.columnName(52))
    assertEquals("ZZ", EditorViewModel.columnName(701))
    assertEquals("AAA", EditorViewModel.columnName(702))
    assertEquals("?", EditorViewModel.columnName(-1))
  }

  @Test
  fun newerVersionsCompareByNumber() {
    assertTrue(com.finnuen.quickcsv.update.UpdateCheck.isNewer("1.10", "1.9"))
    assertTrue(com.finnuen.quickcsv.update.UpdateCheck.isNewer("2.0", "1.99"))
    assertTrue(!com.finnuen.quickcsv.update.UpdateCheck.isNewer("1.9", "1.10"))
    assertTrue(!com.finnuen.quickcsv.update.UpdateCheck.isNewer("1.0", "1.0"))
  }
}
