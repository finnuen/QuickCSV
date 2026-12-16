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
class PlainModeTest {

  private val app: Application = ApplicationProvider.getApplicationContext()
  private val prefs = Prefs(app)
  private val file = File(app.cacheDir, "plain-mode-test.csv")
  private lateinit var vm: EditorViewModel

  @Before
  fun setUp() {
    prefs.plainMode = false
    file.writeText("name,note\nAna,hello", Charsets.UTF_8)
    vm = EditorViewModel(app)
    vm.openFile(file.absolutePath)
    waitUntil { vm.currentPath == file.absolutePath && vm.rows.size == 2 }
  }

  @After
  fun tearDown() {
    prefs.plainMode = false
    prefs.plainNoWrap = false
    vm.deleteFile(file.absolutePath)
    waitUntil { vm.currentPath != file.absolutePath }
    file.delete()
  }

  private fun waitUntil(timeoutMs: Long = 4000, condition: () -> Boolean) {
    val deadline = SystemClock.uptimeMillis() + timeoutMs
    while (!condition() && SystemClock.uptimeMillis() < deadline) Thread.sleep(20)
    assertTrue("condition not met within $timeoutMs ms", condition())
  }

  @Test
  fun enteringPlainModeSerializesTheRowsAndBackParsesTheText() {
    vm.applyPlainMode(true)
    assertTrue(vm.plainMode)
    assertEquals("name,note\nAna,hello", vm.plainText)

    vm.updatePlainText("name,note\nAna,bye")
    assertTrue(vm.dirty)
    vm.applyPlainMode(false)
    assertFalse(vm.plainMode)
    assertEquals("bye", vm.rows[1][1])
    assertTrue(vm.dirty)
  }

  @Test
  fun plainEditsUndoRedoAndClearTheDirtyMarkerOnReturnToSaved() {
    vm.applyPlainMode(true)
    vm.updatePlainText("name,note\nAna,hello!")
    assertEquals(1, vm.undoCount)
    vm.undo()
    assertEquals("name,note\nAna,hello", vm.plainText)
    assertFalse(vm.dirty)
    assertEquals(1, vm.redoCount)
    vm.redo()
    assertEquals("name,note\nAna,hello!", vm.plainText)
    assertTrue(vm.dirty)
  }

  @Test
  fun saveWritesThePlainTextExactlyAsTyped() {
    vm.applyPlainMode(true)
    // Spaces after commas and a trailing newline would be normalized by the table writer;
    // plain mode must save them byte for byte.
    val typed = "a, b\nc,d\n"
    vm.updatePlainText(typed)
    vm.save()
    waitUntil { !vm.dirty && file.readText(Charsets.UTF_8) == typed }
    assertEquals(typed, file.readText(Charsets.UTF_8))
  }

  @Test
  fun anUneditedVisitToPlainModeKeepsTheTableHistory() {
    vm.setCell(0, 0, "changed")
    assertEquals(1, vm.undoCount)

    vm.applyPlainMode(true)
    assertEquals(1, vm.undoCount)
    assertEquals("changed,note\nAna,hello", vm.plainText)
    vm.applyPlainMode(false)
    assertEquals(1, vm.undoCount)

    vm.undo()
    assertEquals("name", vm.rows[0][0])
  }

  @Test
  fun undoAndRedoCrossTheModeSwitch() {
    vm.setCell(0, 0, "changed")
    vm.applyPlainMode(true)
    vm.updatePlainText("changed,note\nAna,bye")
    assertEquals(2, vm.undoCount)

    // Undo the plain edit: the table edit comes back, in the plain view.
    vm.undo()
    assertEquals("changed,note\nAna,hello", vm.plainText)
    assertTrue(vm.dirty)
    // Undo the table edit: back to what is on disk.
    vm.undo()
    assertEquals("name,note\nAna,hello", vm.plainText)
    assertFalse(vm.dirty)
    assertEquals(0, vm.undoCount)

    // Redo both, still in the plain view.
    vm.redo()
    assertEquals("changed,note\nAna,hello", vm.plainText)
    vm.redo()
    assertEquals("changed,note\nAna,bye", vm.plainText)
    assertEquals(2, vm.undoCount)

    // Back to the table: the history is still there and undoes the plain edit first.
    vm.applyPlainMode(false)
    assertEquals("bye", vm.rows[1][1])
    vm.undo()
    assertEquals("hello", vm.rows[1][1])
    assertEquals("changed", vm.rows[0][0])
    vm.undo()
    assertEquals("name", vm.rows[0][0])
    assertFalse(vm.dirty)
  }

  @Test
  fun theLineWrappingSwitchIsRemembered() {
    assertFalse(vm.plainNoWrap)
    vm.applyPlainNoWrap(true)
    assertTrue(vm.plainNoWrap)
    assertTrue(prefs.plainNoWrap)

    val next = EditorViewModel(app)
    assertTrue("a new view model should read the saved switch", next.plainNoWrap)
    next.applyPlainNoWrap(false)
    assertFalse(prefs.plainNoWrap)
  }
}
