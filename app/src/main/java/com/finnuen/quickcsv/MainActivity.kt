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

class MainActivity : ComponentActivity() {

  /** A file handed to the app by another app, waiting to be imported. */
  private val pendingUri = mutableStateOf<Uri?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    pendingUri.value = intent?.data
    setContent {
      val vm: EditorViewModel = viewModel()
      QuickCsvTheme(mode = vm.themeMode) {
        QuickCsvScreen(
          vm = vm,
          pendingUri = pendingUri,
          onUriConsumed = { pendingUri.value = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    pendingUri.value = intent.data
  }
}
