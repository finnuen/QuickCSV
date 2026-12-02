package com.finnuen.quickcsv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewmodel.compose.viewModel
import com.finnuen.quickcsv.ui.QuickCsvScreen
import com.finnuen.quickcsv.ui.QuickCsvTheme

/**
 * A file another app asked QuickCSV to open. The token makes two requests for the same
 * URI two different events, so opening the same file twice still imports it twice.
 */
data class IncomingFile(val uri: Uri, val token: Long)

class MainActivity : ComponentActivity() {

  /** A file handed to the app by another app, waiting to be imported. */
  private val incoming = mutableStateOf<IncomingFile?>(null)
  private var incomingToken = 0L

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    // A recreation keeps the intent; offering it again would import a second copy of a
    // file that was already imported before the rotation.
    if (savedInstanceState == null) offer(intent)
    setContent {
      val vm: EditorViewModel = viewModel()
      QuickCsvTheme(mode = vm.themeMode) {
        QuickCsvScreen(
          vm = vm,
          incomingFile = incoming,
          onIncomingConsumed = { incoming.value = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    offer(intent)
  }

  private fun offer(intent: Intent?) {
    val uri = intent?.data ?: return
    incoming.value = IncomingFile(uri, ++incomingToken)
  }
}
