package com.finnuen.quickcsv.data

import android.content.Context
import androidx.core.content.edit
import com.finnuen.quickcsv.ui.ThemeMode
import org.json.JSONArray

/** Everything the app remembers between launches: the theme and the files it has open. */
class Prefs(context: Context) {

  private val sp = context.getSharedPreferences("quickcsv", Context.MODE_PRIVATE)

  var themeMode: ThemeMode
    get() = runCatching { ThemeMode.valueOf(sp.getString(KEY_THEME, null) ?: "") }
      .getOrDefault(ThemeMode.SYSTEM)
    set(value) = sp.edit { putString(KEY_THEME, value.name) }

  var lastPath: String?
    get() = sp.getString(KEY_LAST, null)
    set(value) = sp.edit { putString(KEY_LAST, value) }

  var lastUpdateCheck: Long
    get() = sp.getLong(KEY_UPDATE, 0L)
    set(value) = sp.edit { putLong(KEY_UPDATE, value) }

  /** Table scale from a pinch. 1 is the designed size. */
  var zoom: Float
    get() = sp.getFloat(KEY_ZOOM, 1f)
    set(value) = sp.edit { putFloat(KEY_ZOOM, value) }

  fun readOpenFiles(): List<String> {
    val raw = sp.getString(KEY_FILES, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      (0 until array.length()).map { array.getString(it) }
    }.getOrDefault(emptyList())
  }

  fun writeOpenFiles(paths: List<String>) {
    val array = JSONArray()
    paths.forEach { array.put(it) }
    sp.edit { putString(KEY_FILES, array.toString()) }
  }

  private companion object {
    const val KEY_THEME = "theme"
    const val KEY_FILES = "open_files"
    const val KEY_LAST = "last_path"
    const val KEY_UPDATE = "last_update_check"
    const val KEY_ZOOM = "zoom"
  }
}
