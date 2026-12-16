package com.finnuen.quickcsv.data

import android.content.Context
import androidx.core.content.edit
import com.finnuen.quickcsv.ui.ThemeMode
import org.json.JSONArray
import org.json.JSONObject

/** Everything the app remembers between launches: the theme and the files it has open. */
class Prefs(context: Context) {

  private val sp = context.getSharedPreferences("quickcsv", Context.MODE_PRIVATE)

  var themeMode: ThemeMode
    get() = runCatching { ThemeMode.valueOf(sp.getString(KEY_THEME, null) ?: "") }
      .getOrDefault(ThemeMode.SYSTEM)
    set(value) = sp.edit { putString(KEY_THEME, value.name) }

  /** Whether the last open document was viewed as raw text rather than as a table. */
  var plainMode: Boolean
    get() = sp.getBoolean(KEY_PLAIN, false)
    set(value) = sp.edit { putBoolean(KEY_PLAIN, value) }

  /** Plain mode's "disable line wrapping" switch; false wraps long lines. */
  var plainNoWrap: Boolean
    get() = sp.getBoolean(KEY_PLAIN_NOWRAP, false)
    set(value) = sp.edit { putBoolean(KEY_PLAIN_NOWRAP, value) }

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

  /** Column widths in dp at 1x, stored per file path; CSV itself has no layout. */
  fun readColumnWidths(path: String): List<Float> {
    val raw = sp.getString(KEY_WIDTHS, null) ?: return emptyList()
    return runCatching {
      val array = JSONObject(raw).optJSONArray(path) ?: return emptyList()
      (0 until array.length()).map { array.getDouble(it).toFloat() }
    }.getOrDefault(emptyList())
  }

  fun writeColumnWidths(path: String, widths: List<Float>) {
    val map = widthMap()
    val array = JSONArray()
    widths.forEach { array.put(it.toDouble()) }
    map.put(path, array)
    sp.edit { putString(KEY_WIDTHS, map.toString()) }
  }

  /** A renamed file keeps the widths its old path was given. */
  fun renameColumnWidths(oldPath: String, newPath: String) {
    val map = widthMap()
    val widths = map.optJSONArray(oldPath) ?: return
    map.remove(oldPath)
    map.put(newPath, widths)
    sp.edit { putString(KEY_WIDTHS, map.toString()) }
  }

  fun removeColumnWidths(path: String) {
    val map = widthMap()
    if (!map.has(path)) return
    map.remove(path)
    sp.edit { putString(KEY_WIDTHS, map.toString()) }
  }

  private fun widthMap(): JSONObject = runCatching {
    JSONObject(sp.getString(KEY_WIDTHS, "{}") ?: "{}")
  }.getOrDefault(JSONObject())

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
    const val KEY_PLAIN = "plain_mode"
    const val KEY_PLAIN_NOWRAP = "plain_no_wrap"
    const val KEY_FILES = "open_files"
    const val KEY_LAST = "last_path"
    const val KEY_UPDATE = "last_update_check"
    const val KEY_ZOOM = "zoom"
    const val KEY_WIDTHS = "column_widths"
  }
}
