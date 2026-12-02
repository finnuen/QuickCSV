package com.finnuen.quickcsv

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finnuen.quickcsv.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditorViewModelZoomTest {

  private val app: Application = ApplicationProvider.getApplicationContext()

  @Test
  fun zoomIsClampedAndRemembered() {
    Prefs(app).zoom = 1f
    val vm = EditorViewModel(app)

    vm.applyZoom(5f)
    assertEquals(2f, vm.zoom, 0.001f)

    vm.applyZoom(0.1f)
    assertEquals(0.75f, vm.zoom, 0.001f)

    vm.applyZoom(1.4f)
    vm.commitZoom()
    assertEquals(1.4f, Prefs(app).zoom, 0.001f)
  }
}
