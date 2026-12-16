package com.finnuen.quickcsv

import android.app.Application
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finnuen.quickcsv.data.Prefs
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FileListTest {

  private val app: Application = ApplicationProvider.getApplicationContext()
  private val prefs = Prefs(app)
  private val fileA = File(app.cacheDir, "list-a.csv")
  private val fileB = File(app.cacheDir, "list-b.csv")
  private lateinit var vm: EditorViewModel

  @Before
  fun setUp() {
    prefs.plainMode = false
    fileA.writeText("a,b\n1,2", Charsets.UTF_8)
    fileB.writeText("c,d\n3,4", Charsets.UTF_8)
    prefs.writeOpenFiles(listOf(fileA.absolutePath, fileB.absolutePath))
    prefs.lastPath = fileA.absolutePath
    vm = EditorViewModel(app)
    waitUntil {
      vm.currentPath == fileA.absolutePath && vm.rows.size == 2 && vm.documents.size == 2
    }
  }

  @After
  fun tearDown() {
    prefs.plainMode = false
    vm.clearList()
    waitUntil { vm.currentPath == null }
    prefs.writeOpenFiles(emptyList())
    prefs.lastPath = null
    fileA.delete()
    fileB.delete()
  }

  private fun waitUntil(timeoutMs: Long = 4000, condition: () -> Boolean) {
    val deadline = SystemClock.uptimeMillis() + timeoutMs
    while (!condition() && SystemClock.uptimeMillis() < deadline) Thread.sleep(20)
    assertTrue("condition not met within $timeoutMs ms", condition())
  }

  @Test
  fun removingAnotherFileFromTheListKeepsItOnDiskAndTheOpenFile() {
    vm.removeFromList(fileB.absolutePath)

    assertTrue(fileB.isFile)
    assertEquals(listOf(fileA.absolutePath), vm.documents.map { it.path })
    assertEquals(listOf(fileA.absolutePath), prefs.readOpenFiles())
    assertEquals(fileA.absolutePath, vm.currentPath)
  }

  @Test
  fun removingTheOpenFileClosesItAndOpensTheNextListedOne() {
    vm.setCell(0, 0, "changed")
    assertTrue(vm.dirty)

    vm.removeFromList(fileA.absolutePath)

    assertTrue("the file must stay on disk", fileA.isFile)
    assertEquals("a,b\n1,2", fileA.readText(Charsets.UTF_8))
    waitUntil { vm.currentPath == fileB.absolutePath && vm.rows.size == 2 }
    assertFalse(vm.dirty)
    assertEquals(0, vm.undoCount)
    assertEquals(listOf(fileB.absolutePath), vm.documents.map { it.path })
    assertEquals(listOf(fileB.absolutePath), prefs.readOpenFiles())
  }

  @Test
  fun clearingTheListClosesTheDocumentAndKeepsEveryFileOnDisk() {
    vm.setCell(0, 0, "changed")
    assertTrue(vm.dirty)

    vm.clearList()

    assertTrue(vm.documents.isEmpty())
    assertTrue(prefs.readOpenFiles().isEmpty())
    assertTrue(vm.currentPath == null)
    assertFalse(vm.dirty)
    assertEquals(0, vm.undoCount)
    assertEquals(0, vm.rows.size)
    assertTrue(fileA.isFile)
    assertTrue(fileB.isFile)
    assertEquals("a,b\n1,2", fileA.readText(Charsets.UTF_8))
  }
}
