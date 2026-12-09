package com.hann.autoultrasaver

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppLogger {
  private const val PREFS = "auto_ultra_logs"
  private const val KEY_LOGS = "entries"
  private const val MAX_ENTRIES = 30

  @Synchronized
  fun log(context: Context, message: String) {
    try {
      val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      val ts = SimpleDateFormat("dd.MM HH:mm", Locale.US).format(Date())
      val existing = prefs.getString(KEY_LOGS, "") ?: ""
      val lines = existing.split("\n").filter { it.isNotBlank() }.toMutableList()
      lines.add(0, "[$ts] $message")
      if (lines.size > MAX_ENTRIES) {
        lines.subList(MAX_ENTRIES, lines.size).clear()
      }
      prefs.edit().putString(KEY_LOGS, lines.joinToString("\n")).apply()
    } catch (_: Exception) {
    }
  }

  @Synchronized
  fun getLogs(context: Context): List<String> {
    val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LOGS, "") ?: ""
    return raw.split("\n").filter { it.isNotBlank() }
  }

  @Synchronized
  fun clear(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_LOGS).apply()
  }
}
