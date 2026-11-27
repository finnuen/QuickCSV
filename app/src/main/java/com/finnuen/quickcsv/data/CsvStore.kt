package com.finnuen.quickcsv.data

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * Where the app's CSV files live.
 *
 * The intended home is /storage/emulated/0/QuickCSV, which a file manager can browse.
 * Reaching it needs All-files access; without it the app still works, falling back to
 * its own external folder so nothing is ever blocked by a permission dialog.
 */
object CsvStore {
  const val FOLDER = "QuickCSV"
  const val EXTENSION = "csv"

  fun publicDir(): File = File(Environment.getExternalStorageDirectory(), FOLDER)

  fun privateDir(context: Context): File {
    val base = context.getExternalFilesDir(null) ?: context.filesDir
    return File(base, FOLDER)
  }

  fun activeDir(context: Context): File {
    val pub = publicDir()
    if (usable(pub)) {
      pub.mkdirs()
      return pub
    }
    val priv = privateDir(context)
    priv.mkdirs()
    return priv
  }

  /** True when [dir] can be created and written to right now. */
  fun usable(dir: File): Boolean = try {
    if (!dir.exists() && !dir.mkdirs()) {
      false
    } else {
      val probe = File(dir, ".quickcsv-probe")
      probe.writeText("")
      probe.delete()
      true
    }
  } catch (e: Exception) {
    false
  }

  /** Turns whatever the user typed into a safe file name without the extension. */
  fun sanitize(raw: String): String {
    var name = raw.trim()
    if (name.lowercase().endsWith(".csv")) name = name.dropLast(4)
    name = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "").trim().trimEnd('.')
    if (name.isEmpty()) name = "untitled"
    if (name.length > 64) name = name.take(64)
    return name
  }

  /** A file in [dir] called <name>.csv, or <name>-2.csv when that already exists. */
  fun uniqueFile(dir: File, name: String): File {
    val base = sanitize(name)
    var candidate = File(dir, "$base.$EXTENSION")
    var n = 2
    while (candidate.exists()) {
      candidate = File(dir, "$base-$n.$EXTENSION")
      n++
    }
    return candidate
  }

  fun read(file: File): String = file.readText(Charsets.UTF_8)

  fun write(file: File, text: String) {
    file.parentFile?.mkdirs()
    file.writeText(text, Charsets.UTF_8)
  }

  fun isCsv(file: File): Boolean = file.isFile && file.name.lowercase().endsWith(".$EXTENSION")
}
