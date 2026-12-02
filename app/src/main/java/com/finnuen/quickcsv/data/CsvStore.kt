package com.finnuen.quickcsv.data

import android.content.Context
import android.os.Environment
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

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
    if (usable(pub)) return pub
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

  /**
   * Reads a file as text: UTF-8, or UTF-16 when the file starts with a byte-order mark
   * (some desktop tools still write that). The mark itself is dropped; a UTF-8 BOM is
   * left for [CsvCodec.parse] to strip, which it already does.
   */
  fun read(file: File): String {
    val bytes = file.readBytes()
    if (bytes.size >= 2) {
      if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
      }
      if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
      }
    }
    return String(bytes, Charsets.UTF_8)
  }

  /**
   * Writes the file through a temporary neighbour and a rename, so a crash or a full
   * disk cannot leave half a CSV where the old one was. The temporary file is hidden and
   * always removed; a provider that refuses the replacement still gets an in-place write
   * rather than a failed save.
   */
  fun write(file: File, text: String) {
    val dir = file.absoluteFile.parentFile ?: throw IOException("No folder for ${file.name}")
    if (!dir.exists() && !dir.mkdirs()) throw IOException("Could not create ${dir.absolutePath}")
    val temp = File(dir, ".${file.name}.tmp")
    try {
      temp.writeText(text, Charsets.UTF_8)
      try {
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
      } catch (e: Exception) {
        file.writeText(text, Charsets.UTF_8)
      }
    } finally {
      if (temp.exists()) temp.delete()
    }
  }
}
