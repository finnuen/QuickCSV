package com.finnuen.quickcsv.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.finnuen.quickcsv.print.CsvPrintAdapter
import java.io.File

/** The actions that leave the app: sharing, printing and handing a folder to a file manager. */
object DocumentActions {

  fun authority(context: Context): String = "${context.packageName}.files"

  fun displayName(context: Context, uri: Uri): String? {
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0)
        }
    }
    return uri.lastPathSegment
  }

  /**
   * Shares what is on screen, not what is on disk, so an unsaved edit goes out with it.
   * The copy lives in the cache and is replaced on every share.
   */
  fun share(context: Context, name: String, text: String): Boolean = runCatching {
    val folder = File(context.cacheDir, "share")
    folder.mkdirs()
    folder.listFiles()?.forEach { it.delete() }
    val file = File(folder, if (name.endsWith(".csv")) name else "$name.csv")
    file.writeText(text, Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, authority(context), file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/csv"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, file.name)
      clipData = ClipData.newRawUri(file.name, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (context.hasTarget(intent)) {
      context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
      true
    } else {
      false
    }
  }.getOrDefault(false)

  fun print(context: Context, name: String, rows: List<List<String>>): Boolean = runCatching {
    val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    // The print framework keeps the adapter past this activity's lifetime, and the PDF
    // only needs resources, so hold the application context rather than the window.
    manager.print(
      name,
      CsvPrintAdapter(context.applicationContext, name, rows),
      PrintAttributes.Builder().build(),
    )
    true
  }.getOrDefault(false)

  /**
   * Asks a file manager to show the folder holding [file]. Returns false when nothing on
   * the device accepts a folder, which is common enough to need a fallback. The chooser
   * cannot answer that question itself: it opens happily and then says "no apps".
   */
  fun reveal(context: Context, file: File): Boolean {
    val folder = if (file.isDirectory) file else file.parentFile ?: return false
    return runCatching {
      val uri = FileProvider.getUriForFile(context, authority(context), folder)
      val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "resource/folder")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      if (!context.hasTarget(intent)) return false
      context.startActivity(Intent.createChooser(intent, "Open in"))
      true
    }.getOrDefault(false)
  }

  fun copyPath(context: Context, path: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("QuickCSV path", path))
  }

  fun openUrl(context: Context, url: String): Boolean = runCatching {
    context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    true
  }.getOrDefault(false)

  /**
   * Whether an app is installed that can take this intent. Android 11 hides other apps
   * unless the manifest declares the kinds of intent it asks about, which it does for the
   * two below in `<queries>`.
   */
  private fun Context.hasTarget(intent: Intent): Boolean {
    val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    } else {
      @Suppress("DEPRECATION")
      packageManager.queryIntentActivities(intent, 0)
    }
    return matches.isNotEmpty()
  }
}
