package com.finnuen.quickcsv.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CsvStoreTest {

  @get:Rule
  val folder = TemporaryFolder()

  @Test
  fun writesUtf8AndReadsItBack() {
    val file = File(folder.root, "notes.csv")
    CsvStore.write(file, "name,note\nAna,\"likes, commas\"")
    assertEquals("name,note\nAna,\"likes, commas\"", CsvStore.read(file))
  }

  @Test
  fun replacingAFileLeavesNoTemporaryBehind() {
    val file = File(folder.root, "notes.csv")
    CsvStore.write(file, "a,b")
    CsvStore.write(file, "c,d")
    assertEquals("c,d", file.readText(Charsets.UTF_8))
    val leftovers = folder.root.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
    assertTrue("unexpected temp files: $leftovers", leftovers.isEmpty())
  }

  @Test
  fun readsUtf16LittleEndianWithAByteOrderMark() {
    val file = File(folder.root, "wide.csv")
    val body = "name,note".toByteArray(Charsets.UTF_16LE)
    file.writeBytes(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + body)
    assertEquals("name,note", CsvStore.read(file))
  }

  @Test
  fun readsUtf16BigEndianWithAByteOrderMark() {
    val file = File(folder.root, "wide.csv")
    val body = "name,note".toByteArray(Charsets.UTF_16BE)
    file.writeBytes(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + body)
    assertEquals("name,note", CsvStore.read(file))
  }

  @Test
  fun aUtf8BomReachesTheParserWhichDropsIt() {
    val file = File(folder.root, "bom.csv")
    file.writeBytes(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "a,b".toByteArray())
    assertEquals("\uFEFFa,b", CsvStore.read(file))
    assertEquals(listOf(listOf("a", "b")), CsvCodec.parse(CsvStore.read(file)))
  }

  @Test
  fun sanitizeKeepsANormalNameAndRemovesTheRest() {
    assertEquals("notes", CsvStore.sanitize("notes"))
    assertEquals("Notes", CsvStore.sanitize(" Notes.CSV "))
    assertEquals("untitled", CsvStore.sanitize("   "))
    assertEquals("myfilename", CsvStore.sanitize("my/file:name?"))
  }

  @Test
  fun uniqueFileCountsUp() {
    val first = CsvStore.uniqueFile(folder.root, "notes")
    assertEquals("notes.csv", first.name)
    assertTrue(first.createNewFile())
    assertEquals("notes-2.csv", CsvStore.uniqueFile(folder.root, "notes").name)
  }
}
