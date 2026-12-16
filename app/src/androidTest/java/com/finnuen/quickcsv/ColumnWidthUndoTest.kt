package com.finnuen.quickcsv

import android.app.Application
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finnuen.quickcsv.data.Prefs
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ColumnWidthUndoTest {

  private val app: Application = ApplicationProvider.getApplicationContext()
  private val prefs = Prefs(app)
  private val file = File(app.cacheDir, "width-undo-test.csv")
  private lateinit var vm: EditorViewModel

  @Before
  fun setUp() {
    prefs.plainMode = false
    file.writeText("a,b,c\n1,2,3", Charsets.UTF_8)
    vm = EditorViewModel(app)
    vm.openFile(file.absolutePath)
    waitUntil { vm.currentPath == file.absolutePath && vm.rows.size == 2 }
    vm.setColumnWidth(0, 90f)
    vm.setColumnWidth(1, 240f)
    vm.setColumnWidth(2, 300f)
    vm.commitColumnWidths()
  }

  @After
  fun tearDown() {
    prefs.plainMode = false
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
  fun undoingAColumnRemovalRestoresItsWidth() {
    vm.removeColumn(1) // removes B
    assertEquals(listOf(90f, 300f), vm.columnWidths.toList())

    vm.undo()
    assertEquals(3, vm.rows[0].size)
    assertEquals(listOf(90f, 240f, 300f), vm.columnWidths.toList())
    assertEquals(listOf(90f, 240f, 300f), prefs.readColumnWidths(file.absolutePath))

    vm.redo()
    assertEquals(2, vm.rows[0].size)
    assertEquals(listOf(90f, 300f), vm.columnWidths.toList())
  }

  @Test
  fun undoingAnAddedColumnRestoresTheWidths() {
    vm.addColumn(0) // new column between A and B
    assertEquals(4, vm.rows[0].size)
    assertEquals(
      listOf(90f, EditorViewModel.DEFAULT_COLUMN_WIDTH, 240f, 300f),
      vm.columnWidths.toList(),
    )

    vm.undo()
    assertEquals(3, vm.rows[0].size)
    assertEquals(listOf(90f, 240f, 300f), vm.columnWidths.toList())
  }

  @Test
  fun resizingAfterAnEditSurvivesUndoingTheEdit() {
    vm.setCell(0, 0, "changed")
    vm.setColumnWidth(0, 150f)
    vm.commitColumnWidths()

    vm.undo()
    assertEquals("a", vm.rows[0][0])
    assertEquals(150f, vm.columnWidths[0], 0.01f)
    assertEquals(240f, vm.columnWidths[1], 0.01f)
    assertEquals(300f, vm.columnWidths[2], 0.01f)
  }
}
