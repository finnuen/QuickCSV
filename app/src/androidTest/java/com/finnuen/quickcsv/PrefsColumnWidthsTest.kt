package com.finnuen.quickcsv

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finnuen.quickcsv.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrefsColumnWidthsTest {

  private val app: Application = ApplicationProvider.getApplicationContext()

  @Test
  fun widthsFollowTheFileAndAreRemovedWithIt() {
    val prefs = Prefs(app)
    val path = "/storage/emulated/0/QuickCSV/a.csv"
    val renamed = "/storage/emulated/0/QuickCSV/b.csv"
    val widths = listOf(118f, 200.5f, 56f)

    prefs.writeColumnWidths(path, widths)
    assertEquals(widths, prefs.readColumnWidths(path))

    prefs.renameColumnWidths(path, renamed)
    assertTrue(prefs.readColumnWidths(path).isEmpty())
    assertEquals(widths, prefs.readColumnWidths(renamed))

    prefs.removeColumnWidths(renamed)
    assertTrue(prefs.readColumnWidths(renamed).isEmpty())
  }

  @Test
  fun aMissingEntryIsAnEmptyList() {
    assertTrue(Prefs(app).readColumnWidths("/storage/emulated/0/QuickCSV/none.csv").isEmpty())
  }
}
