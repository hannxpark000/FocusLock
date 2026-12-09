package com.hann.autoultrasaver

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

object BackupHelper {

  fun exportSettingsJson(context: Context): String {
    val json = JSONObject().apply {
      put("version", 2)
      put("targetMinutes", SaverPrefs.getTargetMinutes(context))
      put("weekendModeEnabled", SaverPrefs.isWeekendModeEnabled(context))
      put("weekendTargetMinutes", SaverPrefs.getWeekendTargetMinutes(context))
      put("autoMonitorEnabled", SaverPrefs.isAutoMonitorEnabled(context))
      put("saverMode", SaverPrefs.getSaverMode(context))
      put("lowBatteryNormalEnabled", SaverPrefs.isLowBatteryNormalEnabled(context))
      put("lowBatteryNormalPercent", SaverPrefs.getLowBatteryNormalPercent(context))
      put("lowBatteryUltraEnabled", SaverPrefs.isLowBatteryUltraEnabled(context))
      put("lowBatteryUltraPercent", SaverPrefs.getLowBatteryUltraPercent(context))
      put("autoDisableNormalOnCharge", SaverPrefs.isAutoDisableNormalOnCharge(context))
      put("resetHour", SaverPrefs.getResetHour(context))
      put("maxDailySnoozes", SaverPrefs.getMaxDailySnoozes(context))
      put("milestoneAlertsEnabled", SaverPrefs.isMilestoneAlertsEnabled(context))
      put("themeMode", SaverPrefs.getThemeMode(context))
      put("vacationMode", SaverPrefs.isVacationMode(context))
      put("autoDisableAtMidnight", SaverPrefs.isAutoDisableAtMidnight(context))
      put("pauseWhileCharging", SaverPrefs.isPauseWhileCharging(context))
      put("pauseInCallOrNav", SaverPrefs.isPauseInCallOrNav(context))
      put("pauseOnBluetoothAudio", SaverPrefs.isPauseOnBluetoothAudio(context))
      put("batteryThresholdEnabled", SaverPrefs.isBatteryThresholdEnabled(context))
      put("batteryThresholdPercent", SaverPrefs.getBatteryThresholdPercent(context))
      put("tempThresholdEnabled", SaverPrefs.isTempThresholdEnabled(context))
      put("tempThresholdCelsius", SaverPrefs.getTempThresholdCelsius(context))
      put("scheduleEnabled", SaverPrefs.isScheduleEnabled(context))
      put("scheduleStartHour", SaverPrefs.getScheduleStartHour(context))
      put("scheduleEndHour", SaverPrefs.getScheduleEndHour(context))
      put("countdownSeconds", SaverPrefs.getCountdownSeconds(context))
      put("snoozeStepMinutes", SaverPrefs.getSnoozeStepMinutes(context))
      put("countdownSoundEnabled", SaverPrefs.isCountdownSoundEnabled(context))
      put("countdownVibrateEnabled", SaverPrefs.isCountdownVibrateEnabled(context))
      put("holdToSnooze", SaverPrefs.isHoldToSnooze(context))
      put("useCircularGauge", SaverPrefs.isCircularGauge(context))
      put("amoledDarkMode", SaverPrefs.isAmoledDarkMode(context))
      put("accentColorIndex", SaverPrefs.getAccentColorIndex(context))
      put("appLanguage", SaverPrefs.getAppLanguage(context))
      put("autoUpdateCheckEnabled", SaverPrefs.isAutoUpdateCheckEnabled(context))
      val arr = JSONArray()
      SaverPrefs.getExemptApps(context).forEach { arr.put(it) }
      put("exemptApps", arr)
    }
    return json.toString(2)
  }

  fun writeToUri(context: Context, uri: Uri): Boolean {
    return try {
      val stream = context.contentResolver.openOutputStream(uri) ?: return false
      stream.use { out ->
        out.write(exportSettingsJson(context).toByteArray(Charsets.UTF_8))
      }
      true
    } catch (_: Exception) {
      false
    }
  }

  fun writeCsvToUri(context: Context, uri: Uri): Boolean {
    return try {
      val history = UsageStatsHelper.getLast7DaysScreenTime(context)
      val sb = StringBuilder("\uFEFFTarih,Gün,Ekran Süresi (dk),Tasarruf Modu Saati\n")
      history.forEach { e ->
        val safeDay = e.dayLabel.replace(",", " ")
        val safeTrigger = (e.triggeredAtTime ?: "-").replace(",", " ")
        sb.append("${e.dateKey},$safeDay,${e.seconds / 60},$safeTrigger\n")
      }
      val stream = context.contentResolver.openOutputStream(uri) ?: return false
      stream.use { out ->
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
      }
      true
    } catch (_: Exception) {
      false
    }
  }

  fun importFromUri(context: Context, uri: Uri): Boolean {
    return try {
      val text = context.contentResolver.openInputStream(uri)?.use { inp ->
        inp.bufferedReader(Charsets.UTF_8).readText()
      } ?: return false
      importFromJsonString(context, text)
    } catch (_: Exception) {
      false
    }
  }

  fun importFromJsonString(context: Context, rawJson: String): Boolean {
    val json = try {
      JSONObject(rawJson)
    } catch (_: Exception) {
      return false
    }
    if (json.length() == 0) return false
    val knownTodaySec = UsageStatsHelper.getTodayScreenTimeSeconds(context)

    optIntSafe(json, "targetMinutes")?.let { SaverPrefs.setTargetMinutes(context, it, knownTodaySec) }
    optBooleanSafe(json, "weekendModeEnabled")?.let { SaverPrefs.setWeekendModeEnabled(context, it) }
    optIntSafe(json, "weekendTargetMinutes")?.let { SaverPrefs.setWeekendTargetMinutes(context, it, knownTodaySec) }
    optBooleanSafe(json, "autoMonitorEnabled")?.let { SaverPrefs.setAutoMonitorEnabled(context, it) }
    optIntSafe(json, "saverMode")?.let { SaverPrefs.setSaverMode(context, it) }
    optBooleanSafe(json, "lowBatteryNormalEnabled")?.let { SaverPrefs.setLowBatteryNormalEnabled(context, it) }
    optIntSafe(json, "lowBatteryNormalPercent")?.let { SaverPrefs.setLowBatteryNormalPercent(context, it) }
    optBooleanSafe(json, "lowBatteryUltraEnabled")?.let { SaverPrefs.setLowBatteryUltraEnabled(context, it) }
    optIntSafe(json, "lowBatteryUltraPercent")?.let { SaverPrefs.setLowBatteryUltraPercent(context, it) }
    optBooleanSafe(json, "autoDisableNormalOnCharge")?.let { SaverPrefs.setAutoDisableNormalOnCharge(context, it) }
    optIntSafe(json, "resetHour")?.let { SaverPrefs.setResetHour(context, it) }
    optIntSafe(json, "maxDailySnoozes")?.let { SaverPrefs.setMaxDailySnoozes(context, it) }
    optBooleanSafe(json, "milestoneAlertsEnabled")?.let { SaverPrefs.setMilestoneAlertsEnabled(context, it) }
    optIntSafe(json, "themeMode")?.let { SaverPrefs.setThemeMode(context, it) }
    optBooleanSafe(json, "vacationMode")?.let { SaverPrefs.setVacationMode(context, it) }
    optBooleanSafe(json, "autoDisableAtMidnight")?.let { SaverPrefs.setAutoDisableAtMidnight(context, it) }
    optBooleanSafe(json, "pauseWhileCharging")?.let { SaverPrefs.setPauseWhileCharging(context, it) }
    optBooleanSafe(json, "pauseInCallOrNav")?.let { SaverPrefs.setPauseInCallOrNav(context, it) }
    optBooleanSafe(json, "pauseOnBluetoothAudio")?.let { SaverPrefs.setPauseOnBluetoothAudio(context, it) }
    optBooleanSafe(json, "batteryThresholdEnabled")?.let { SaverPrefs.setBatteryThresholdEnabled(context, it) }
    optIntSafe(json, "batteryThresholdPercent")?.let { SaverPrefs.setBatteryThresholdPercent(context, it) }
    optBooleanSafe(json, "tempThresholdEnabled")?.let { SaverPrefs.setTempThresholdEnabled(context, it) }
    optIntSafe(json, "tempThresholdCelsius")?.let { SaverPrefs.setTempThresholdCelsius(context, it) }
    optBooleanSafe(json, "scheduleEnabled")?.let { SaverPrefs.setScheduleEnabled(context, it) }
    optIntSafe(json, "scheduleStartHour")?.let { SaverPrefs.setScheduleStartHour(context, it) }
    optIntSafe(json, "scheduleEndHour")?.let { SaverPrefs.setScheduleEndHour(context, it) }
    optIntSafe(json, "countdownSeconds")?.let { SaverPrefs.setCountdownSeconds(context, it) }
    optIntSafe(json, "snoozeStepMinutes")?.let { SaverPrefs.setSnoozeStepMinutes(context, it) }
    optBooleanSafe(json, "countdownSoundEnabled")?.let { SaverPrefs.setCountdownSoundEnabled(context, it) }
    optBooleanSafe(json, "countdownVibrateEnabled")?.let { SaverPrefs.setCountdownVibrateEnabled(context, it) }
    optBooleanSafe(json, "holdToSnooze")?.let { SaverPrefs.setHoldToSnooze(context, it) }
    optBooleanSafe(json, "useCircularGauge")?.let { SaverPrefs.setCircularGauge(context, it) }
    optBooleanSafe(json, "amoledDarkMode")?.let { SaverPrefs.setAmoledDarkMode(context, it) }
    optIntSafe(json, "accentColorIndex")?.let { SaverPrefs.setAccentColorIndex(context, it) }
    optIntSafe(json, "appLanguage")?.let { SaverPrefs.setAppLanguage(context, it) }
    optBooleanSafe(json, "autoUpdateCheckEnabled")?.let { SaverPrefs.setAutoUpdateCheckEnabled(context, it) }
    val arr = json.optJSONArray("exemptApps")
    if (arr != null) {
      val set = mutableSetOf<String>()
      for (i in 0 until arr.length()) {
        val pkg = arr.optString(i, "")
        if (pkg.isNotBlank()) set.add(pkg)
      }
      SaverPrefs.setExemptApps(context, set)
    }
    return true
  }

  internal fun optIntSafe(json: JSONObject, key: String): Int? {
    if (!json.has(key) || json.isNull(key)) return null
    val raw = json.opt(key)
    return when (raw) {
      is Number -> raw.toInt()
      is String -> raw.toIntOrNull()
      else -> null
    }
  }

  internal fun optBooleanSafe(json: JSONObject, key: String): Boolean? {
    if (!json.has(key) || json.isNull(key)) return null
    return when (val raw = json.opt(key)) {
      is Boolean -> raw
      is String -> raw.lowercase().let { if (it == "true") true else if (it == "false") false else null }
      else -> null
    }
  }
}
