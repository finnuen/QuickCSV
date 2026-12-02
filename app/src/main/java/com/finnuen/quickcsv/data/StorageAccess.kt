package com.finnuen.quickcsv.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri

/**
 * All-files access, which is what lets the app keep its CSV files in a folder the user
 * can browse. Android 11 and later need the "all files" grant; older versions need the
 * storage runtime permission.
 */
object StorageAccess {

  /** True when the grant has to come from a runtime permission dialog rather than Settings. */
  fun usesRuntimePermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.R

  /**
   * Opens the screen where the user grants all-files access. Returns false only when no
   * settings screen accepted the request, so the caller can tell the user instead of
   * leaving them staring at an unchanged screen.
   */
  fun openSettings(context: Context): Boolean {
    val packageUri = "package:${context.packageName}".toUri()
    val screens = buildList {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        add(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri))
        add(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
      }
      add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
    }
    for (screen in screens) {
      screen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      val opened = runCatching { context.startActivity(screen) }.isSuccess
      if (opened) return true
    }
    return false
  }
}
