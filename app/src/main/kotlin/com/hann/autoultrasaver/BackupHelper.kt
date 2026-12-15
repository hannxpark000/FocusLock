package com.hann.autoultrasaver

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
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
      put("streakFreezeEnabled", SaverPrefs.isStreakFreezeEnabled(context))
      put("showHomeStatsCard", SaverPrefs.isShowHomeStatsCard(context))
      put("showHomePomodoroCard", SaverPrefs.isShowHomePomodoroCard(context))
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
      put("heroStyle", SaverPrefs.getHeroStyle(context))
      put("cardStyle", SaverPrefs.getCardStyle(context))
      put("sessionLimitEnabled", SaverPrefs.isSessionLimitEnabled(context))
      put("sessionLimitMinutes", SaverPrefs.getSessionLimitMinutes(context))
      put("amoledDarkMode", SaverPrefs.isAmoledDarkMode(context))
      put("accentColorIndex", SaverPrefs.getAccentColorIndex(context))
      put("appLanguage", SaverPrefs.getAppLanguage(context))
      put("autoUpdateCheckEnabled", SaverPrefs.isAutoUpdateCheckEnabled(context))
      put("focusLockMode", SaverPrefs.getFocusLockMode(context))
      put("focusLockPin", SaverPrefs.getFocusLockPin(context))
      put("widgetTheme", SaverPrefs.getWidgetTheme(context))
      put("weeklySummaryEnabled", SaverPrefs.isWeeklySummaryEnabled(context))
      val limitsObj = JSONObject()
      SaverPrefs.getAppLimits(context).forEach { (k, v) -> limitsObj.put(k, v) }
      put("appLimits", limitsObj)
      put("dndOnSaverEnabled", SaverPrefs.isDndOnSaverEnabled(context))
      put("rolloverEnabled", SaverPrefs.isRolloverEnabled(context))
      val btArr = JSONArray()
      SaverPrefs.getBtAllowedDevices(context).forEach { btArr.put(it) }
      put("btAllowedDevices", btArr)
      put("nightIdleEnabled", SaverPrefs.isNightIdleEnabled(context))
      put("nightIdleStartHour", SaverPrefs.getNightIdleStartHour(context))
      put("nightIdleDelayMinutes", SaverPrefs.getNightIdleDelayMinutes(context))
      put("wifiRuleEnabled", SaverPrefs.isWifiRuleEnabled(context))
      put("autoBackupEnabled", SaverPrefs.isAutoBackupEnabled(context))
      put("eveningSummaryEnabled", SaverPrefs.isEveningSummaryEnabled(context))
      put("eveningSummaryHour", SaverPrefs.getEveningSummaryHour(context))
      put("morningSummaryEnabled", SaverPrefs.isMorningSummaryEnabled(context))
      put("catName", SaverPrefs.getCatName(context))
      put("calendarReminderEnabled", SaverPrefs.isCalendarReminderEnabled(context))
      put("calendarReminderLeadMinutes", SaverPrefs.getCalendarReminderLeadMinutes(context))
      put("calendarSelectedIds", JSONArray().apply { SaverPrefs.getCalendarSelectedIds(context).forEach { put(it) } })
      put("calendarReminderSoundEnabled", SaverPrefs.isCalendarReminderSoundEnabled(context))
      put("calendarReminderVibrateEnabled", SaverPrefs.isCalendarReminderVibrateEnabled(context))
      put("calendarReminderGeminiTtsEnabled", SaverPrefs.isCalendarReminderGeminiTtsEnabled(context))
      put("calendarFocusAiClassifyEnabled", SaverPrefs.isCalendarFocusAiClassifyEnabled(context))
      put("customCountdownMessage", SaverPrefs.getCustomCountdownMessage(context))
      put("breakWindowEnabled", SaverPrefs.isBreakWindowEnabled(context))
      put("breakStartHour", SaverPrefs.getBreakStartHour(context))
      put("breakEndHour", SaverPrefs.getBreakEndHour(context))
      put("miniWidgetShowEta", SaverPrefs.isMiniWidgetShowEta(context))
      put("pomodoroAutoSaverEnabled", SaverPrefs.isPomodoroAutoSaverEnabled(context))
      put("chargeGuardEnabled", SaverPrefs.isChargeGuardEnabled(context))
      put("chargeGuardPercent", SaverPrefs.getChargeGuardPercent(context))
      val groupArr = JSONArray()
      SaverPrefs.getAppGroupLimits(context).forEach { g ->
        groupArr.put(JSONObject().apply {
          put("name", g.name)
          put("limitMinutes", g.limitMinutes)
          put("packages", JSONArray().apply { g.packages.forEach { put(it) } })
        })
      }
      put("appGroupLimits", groupArr)
      val profArr = JSONArray()
      SaverPrefs.getCustomProfiles(context).forEach { p ->
        profArr.put(JSONObject().apply {
          put("name", p.name)
          put("targetMinutes", p.targetMinutes)
          put("saverMode", p.saverMode)
          put("pauseCharging", p.pauseCharging)
          put("pauseCallNav", p.pauseCallNav)
          put("pauseBt", p.pauseBt)
          put("dndOnSaver", p.dndOnSaver)
        })
      }
      put("customProfiles", profArr)
      val wifiArr = JSONArray()
      SaverPrefs.getWifiRules(context).forEach { r ->
        wifiArr.put(JSONObject().apply {
          put("ssid", r.ssid)
          put("profileIndex", r.profileIndex)
          put("customProfileName", r.customProfileName)
        })
      }
      put("wifiRules", wifiArr)
      val arr = JSONArray()
      SaverPrefs.getExemptApps(context).forEach { arr.put(it) }
      put("exemptApps", arr)
      put("mindfulPauseEnabled", SaverPrefs.isMindfulPauseEnabled(context))
      put("mindfulPauseSeconds", SaverPrefs.getMindfulPauseSeconds(context))
      put("mindfulPauseApps", JSONArray().apply { SaverPrefs.getMindfulPauseApps(context).forEach { put(it) } })
      put("calendarFocusAutoEnabled", SaverPrefs.isCalendarFocusAutoEnabled(context))
      put("calendarFocusMatchBusy", SaverPrefs.isCalendarFocusMatchBusy(context))
      put("calendarFocusAutoDnd", SaverPrefs.isCalendarFocusAutoDnd(context))
      put("calendarFocusAutoLock", SaverPrefs.isCalendarFocusAutoLock(context))
      put("calendarReminderTtsEnabled", SaverPrefs.isCalendarReminderTtsEnabled(context))
      put("samiraEquippedAccessories", JSONArray().apply { SaverPrefs.getSamiraEquippedAccessories(context).forEach { put(it) } })
      put("pomodoroAutoDndEnabled", SaverPrefs.isPomodoroAutoDndEnabled(context))
      put("widgetShowNextCalendar", SaverPrefs.isWidgetShowNextCalendar(context))
      put("widgetShowSamiraBadge", SaverPrefs.isWidgetShowSamiraBadge(context))
      put("uiDensity", SaverPrefs.getUiDensity(context))
      put("customAccentColor", SaverPrefs.getCustomAccentColor(context))
      put("chargingOverheatGuardEnabled", SaverPrefs.isChargingOverheatGuardEnabled(context))
      put("survivalPackEnabled", SaverPrefs.isSurvivalPackEnabled(context))
      put("survivalPackApps", JSONArray().apply { SaverPrefs.getSurvivalPackApps(context).forEach { put(it) } })
      put("mobileDataRuleEnabled", SaverPrefs.isMobileDataRuleEnabled(context))
      put("mobileDataProfileIndex", SaverPrefs.getMobileDataProfileIndex(context))
      put("roamingRuleEnabled", SaverPrefs.isRoamingRuleEnabled(context))
      put("roamingProfileIndex", SaverPrefs.getRoamingProfileIndex(context))
      put("unplugBudgetPromptEnabled", SaverPrefs.isUnplugBudgetPromptEnabled(context))
      put("sleepGateEnabled", SaverPrefs.isSleepGateEnabled(context))
      put("sleepGateHour", SaverPrefs.getSleepGateHour(context))
      put("sleepGateMinute", SaverPrefs.getSleepGateMinute(context))
      put("unlockBudgetEnabled", SaverPrefs.isUnlockBudgetEnabled(context))
      put("unlockBudgetLimit", SaverPrefs.getUnlockBudgetLimit(context))
      put("unlockBudgetAction", SaverPrefs.getUnlockBudgetAction(context))
      put("reclaimedMinutesTotal", SaverPrefs.getReclaimedMinutesTotal(context))
      put("calendarFocusBufferMinutes", SaverPrefs.getCalendarFocusBufferMinutes(context))
      put("calendarFocusCustomKeywords", JSONArray().apply { SaverPrefs.getCalendarFocusCustomKeywords(context).forEach { put(it) } })
      put("calendarFocusExcludeKeywords", JSONArray().apply { SaverPrefs.getCalendarFocusExcludeKeywords(context).forEach { put(it) } })
      put("calendarFocusSoftExitEnabled", SaverPrefs.isCalendarFocusSoftExitEnabled(context))
      put("perDayTargetsEnabled", SaverPrefs.isPerDayTargetsEnabled(context))
      val perDayObj = JSONObject()
      SaverPrefs.getPerDayTargetMinutes(context).forEach { (d, m) -> perDayObj.put(d.toString(), m) }
      put("perDayTargetMinutes", perDayObj)
      put("pawPoints", SaverPrefs.getPawPoints(context))
      put("purchasedSamiraItems", JSONArray().apply { SaverPrefs.getPurchasedSamiraItems(context).forEach { put(it) } })
      put("bonusStreakFreezes", SaverPrefs.getBonusStreakFreezes(context))
      put("minimalistFocusView", SaverPrefs.isMinimalistFocusView(context))
      put("homeCardOrder", JSONArray().apply { SaverPrefs.getHomeCardOrder(context).forEach { put(it) } })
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
      val isEn = AppStrings.fromContext(context).isEnglish
      val header = if (isEn) {
        "\uFEFFDate,Day,Screen Time (min),Saver Triggered At\n"
      } else {
        "\uFEFFTarih,Gün,Ekran Süresi (dk),Tasarruf Modu Saati\n"
      }
      val sb = StringBuilder(header)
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
    optBooleanSafe(json, "weekendModeEnabled")?.let { SaverPrefs.setWeekendModeEnabled(context, it, knownTodaySec) }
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
    optBooleanSafe(json, "streakFreezeEnabled")?.let { SaverPrefs.setStreakFreezeEnabled(context, it) }
    optBooleanSafe(json, "showHomeStatsCard")?.let { SaverPrefs.setShowHomeStatsCard(context, it) }
    optBooleanSafe(json, "showHomePomodoroCard")?.let { SaverPrefs.setShowHomePomodoroCard(context, it) }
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
    optIntSafe(json, "heroStyle")?.let { SaverPrefs.setHeroStyle(context, it) }
    optIntSafe(json, "cardStyle")?.let { SaverPrefs.setCardStyle(context, it) }
    optBooleanSafe(json, "sessionLimitEnabled")?.let { SaverPrefs.setSessionLimitEnabled(context, it) }
    optIntSafe(json, "sessionLimitMinutes")?.let { SaverPrefs.setSessionLimitMinutes(context, it) }
    optBooleanSafe(json, "amoledDarkMode")?.let { SaverPrefs.setAmoledDarkMode(context, it) }
    optIntSafe(json, "accentColorIndex")?.let { SaverPrefs.setAccentColorIndex(context, it) }
    optIntSafe(json, "appLanguage")?.let { SaverPrefs.setAppLanguage(context, it) }
    optBooleanSafe(json, "autoUpdateCheckEnabled")?.let { SaverPrefs.setAutoUpdateCheckEnabled(context, it) }
    optIntSafe(json, "focusLockMode")?.let { SaverPrefs.setFocusLockMode(context, it) }
    json.optString("focusLockPin", "")
      .takeIf { it.length == 4 && it.all { ch -> ch.isDigit() } }
      ?.let { SaverPrefs.setFocusLockPin(context, it) }
    optIntSafe(json, "widgetTheme")?.let { SaverPrefs.setWidgetTheme(context, it) }
    optBooleanSafe(json, "weeklySummaryEnabled")?.let { SaverPrefs.setWeeklySummaryEnabled(context, it) }
    val limitsObj = json.optJSONObject("appLimits")
    if (limitsObj != null) {
      val map = LinkedHashMap<String, Int>()
      val keys = limitsObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        optIntSafe(limitsObj, k)?.let { v -> if (v in 5..360) map[k] = v }
      }
      SaverPrefs.setAppLimits(context, map)
    }
    optBooleanSafe(json, "dndOnSaverEnabled")?.let { SaverPrefs.setDndOnSaverEnabled(context, it) }
    optBooleanSafe(json, "rolloverEnabled")?.let { SaverPrefs.setRolloverEnabled(context, it) }
    val btArr = json.optJSONArray("btAllowedDevices")
    if (btArr != null) {
      val btSet = mutableSetOf<String>()
      for (i in 0 until btArr.length()) {
        val d = btArr.optString(i, "")
        if (d.isNotBlank()) btSet.add(d)
      }
      SaverPrefs.setBtAllowedDevices(context, btSet)
    }
    val arr = json.optJSONArray("exemptApps")
    if (arr != null) {
      val set = mutableSetOf<String>()
      for (i in 0 until arr.length()) {
        val pkg = arr.optString(i, "")
        if (pkg.isNotBlank()) set.add(pkg)
      }
      SaverPrefs.setExemptApps(context, set)
    }
    optBooleanSafe(json, "nightIdleEnabled")?.let { SaverPrefs.setNightIdleEnabled(context, it) }
    optIntSafe(json, "nightIdleStartHour")?.let { SaverPrefs.setNightIdleStartHour(context, it) }
    optIntSafe(json, "nightIdleDelayMinutes")?.let { SaverPrefs.setNightIdleDelayMinutes(context, it) }
    optBooleanSafe(json, "wifiRuleEnabled")?.let { SaverPrefs.setWifiRuleEnabled(context, it) }
    optBooleanSafe(json, "autoBackupEnabled")?.let { SaverPrefs.setAutoBackupEnabled(context, it) }
    optBooleanSafe(json, "eveningSummaryEnabled")?.let { SaverPrefs.setEveningSummaryEnabled(context, it) }
    optIntSafe(json, "eveningSummaryHour")?.let { SaverPrefs.setEveningSummaryHour(context, it) }
    optBooleanSafe(json, "morningSummaryEnabled")?.let { SaverPrefs.setMorningSummaryEnabled(context, it) }
    if (json.has("catName") && !json.isNull("catName")) {
      SaverPrefs.setCatName(context, json.optString("catName", ""))
    }
    optBooleanSafe(json, "calendarReminderEnabled")?.let { SaverPrefs.setCalendarReminderEnabled(context, it) }
    optIntSafe(json, "calendarReminderLeadMinutes")?.let { SaverPrefs.setCalendarReminderLeadMinutes(context, it) }
    json.optJSONArray("calendarSelectedIds")?.let { calArr ->
      val calSet = mutableSetOf<String>()
      for (i in 0 until calArr.length()) {
        val id = calArr.optString(i, "")
        if (id.isNotBlank()) calSet.add(id)
      }
      SaverPrefs.setCalendarSelectedIds(context, calSet)
    }
    optBooleanSafe(json, "calendarReminderSoundEnabled")?.let { SaverPrefs.setCalendarReminderSoundEnabled(context, it) }
    optBooleanSafe(json, "calendarReminderVibrateEnabled")?.let { SaverPrefs.setCalendarReminderVibrateEnabled(context, it) }
    optBooleanSafe(json, "calendarReminderGeminiTtsEnabled")?.let { SaverPrefs.setCalendarReminderGeminiTtsEnabled(context, it) }
    optBooleanSafe(json, "calendarFocusAiClassifyEnabled")?.let { SaverPrefs.setCalendarFocusAiClassifyEnabled(context, it) }
    if (json.has("customCountdownMessage") && !json.isNull("customCountdownMessage")) {
      SaverPrefs.setCustomCountdownMessage(context, json.optString("customCountdownMessage", ""))
    }
    optBooleanSafe(json, "breakWindowEnabled")?.let { SaverPrefs.setBreakWindowEnabled(context, it) }
    optIntSafe(json, "breakStartHour")?.let { SaverPrefs.setBreakStartHour(context, it) }
    optIntSafe(json, "breakEndHour")?.let { SaverPrefs.setBreakEndHour(context, it) }
    optBooleanSafe(json, "miniWidgetShowEta")?.let { SaverPrefs.setMiniWidgetShowEta(context, it) }
    optBooleanSafe(json, "pomodoroAutoSaverEnabled")?.let { SaverPrefs.setPomodoroAutoSaverEnabled(context, it) }
    optBooleanSafe(json, "chargeGuardEnabled")?.let { SaverPrefs.setChargeGuardEnabled(context, it) }
    optIntSafe(json, "chargeGuardPercent")?.let { SaverPrefs.setChargeGuardPercent(context, it) }
    json.optJSONArray("appGroupLimits")?.let { gArr ->
      val groups = (0 until gArr.length()).mapNotNull { i ->
        val o = gArr.optJSONObject(i) ?: return@mapNotNull null
        val name = o.optString("name", "").trim()
        val limit = (optIntSafe(o, "limitMinutes") ?: 60).coerceIn(5, 360)
        val pArr = o.optJSONArray("packages") ?: return@mapNotNull null
        val pkgs = (0 until pArr.length()).mapNotNull { j -> pArr.optString(j, "").takeIf { it.isNotBlank() } }.toSet()
        if (name.isEmpty() || pkgs.isEmpty()) null else AppGroupLimit(name, pkgs, limit)
      }
      SaverPrefs.setAppGroupLimits(context, groups)
    }
    json.optJSONArray("customProfiles")?.let { pArr ->
      val profiles = (0 until pArr.length()).mapNotNull { i ->
        val o = pArr.optJSONObject(i) ?: return@mapNotNull null
        val name = o.optString("name", "").trim()
        if (name.isEmpty()) return@mapNotNull null
        CustomProfile(
          name = name,
          targetMinutes = (optIntSafe(o, "targetMinutes") ?: 60).coerceIn(1, 360),
          saverMode = (optIntSafe(o, "saverMode") ?: 0).coerceIn(0, 2),
          pauseCharging = optBooleanSafe(o, "pauseCharging") ?: true,
          pauseCallNav = optBooleanSafe(o, "pauseCallNav") ?: true,
          pauseBt = optBooleanSafe(o, "pauseBt") ?: false,
          dndOnSaver = optBooleanSafe(o, "dndOnSaver") ?: false
        )
      }
      SaverPrefs.setCustomProfiles(context, profiles)
    }
    json.optJSONArray("wifiRules")?.let { wArr ->
      val rules = (0 until wArr.length()).mapNotNull { i ->
        val o = wArr.optJSONObject(i) ?: return@mapNotNull null
        val ssid = o.optString("ssid", "").trim()
        if (ssid.isEmpty()) return@mapNotNull null
        WifiProfileRule(
          ssid = ssid,
          profileIndex = (optIntSafe(o, "profileIndex") ?: 0).coerceIn(0, 3),
          customProfileName = o.optString("customProfileName", "")
        )
      }
      SaverPrefs.setWifiRules(context, rules)
    }
    optBooleanSafe(json, "mindfulPauseEnabled")?.let { SaverPrefs.setMindfulPauseEnabled(context, it) }
    optIntSafe(json, "mindfulPauseSeconds")?.let { SaverPrefs.setMindfulPauseSeconds(context, it) }
    json.optJSONArray("mindfulPauseApps")?.let { mpArr ->
      val mpSet = mutableSetOf<String>()
      for (i in 0 until mpArr.length()) {
        val pkg = mpArr.optString(i, "")
        if (pkg.isNotBlank()) mpSet.add(pkg)
      }
      SaverPrefs.setMindfulPauseApps(context, mpSet)
    }
    optBooleanSafe(json, "calendarFocusAutoEnabled")?.let { SaverPrefs.setCalendarFocusAutoEnabled(context, it) }
    optBooleanSafe(json, "calendarFocusMatchBusy")?.let { SaverPrefs.setCalendarFocusMatchBusy(context, it) }
    optBooleanSafe(json, "calendarFocusAutoDnd")?.let { SaverPrefs.setCalendarFocusAutoDnd(context, it) }
    optBooleanSafe(json, "calendarFocusAutoLock")?.let { SaverPrefs.setCalendarFocusAutoLock(context, it) }
    optBooleanSafe(json, "calendarReminderTtsEnabled")?.let { SaverPrefs.setCalendarReminderTtsEnabled(context, it) }
    json.optJSONArray("samiraEquippedAccessories")?.let { accArr ->
      val accSet = mutableSetOf<String>()
      for (i in 0 until accArr.length()) {
        val id = accArr.optString(i, "")
        if (id.isNotBlank()) accSet.add(id)
      }
      SaverPrefs.setSamiraEquippedAccessories(context, accSet)
    }
    optBooleanSafe(json, "pomodoroAutoDndEnabled")?.let { SaverPrefs.setPomodoroAutoDndEnabled(context, it) }
    optBooleanSafe(json, "widgetShowNextCalendar")?.let { SaverPrefs.setWidgetShowNextCalendar(context, it) }
    optBooleanSafe(json, "widgetShowSamiraBadge")?.let { SaverPrefs.setWidgetShowSamiraBadge(context, it) }
    optIntSafe(json, "uiDensity")?.let { SaverPrefs.setUiDensity(context, it) }
    optIntSafe(json, "customAccentColor")?.let { SaverPrefs.setCustomAccentColor(context, it) }
    optBooleanSafe(json, "chargingOverheatGuardEnabled")?.let { SaverPrefs.setChargingOverheatGuardEnabled(context, it) }
    optBooleanSafe(json, "survivalPackEnabled")?.let { SaverPrefs.setSurvivalPackEnabled(context, it) }
    json.optJSONArray("survivalPackApps")?.let { arr ->
      val set = mutableSetOf<String>()
      for (i in 0 until arr.length()) {
        val pkg = arr.optString(i, "")
        if (pkg.isNotBlank()) set.add(pkg)
      }
      SaverPrefs.setSurvivalPackApps(context, set)
    }
    optBooleanSafe(json, "mobileDataRuleEnabled")?.let { SaverPrefs.setMobileDataRuleEnabled(context, it) }
    optIntSafe(json, "mobileDataProfileIndex")?.let { SaverPrefs.setMobileDataProfileIndex(context, it) }
    optBooleanSafe(json, "roamingRuleEnabled")?.let { SaverPrefs.setRoamingRuleEnabled(context, it) }
    optIntSafe(json, "roamingProfileIndex")?.let { SaverPrefs.setRoamingProfileIndex(context, it) }
    optBooleanSafe(json, "unplugBudgetPromptEnabled")?.let { SaverPrefs.setUnplugBudgetPromptEnabled(context, it) }
    optBooleanSafe(json, "sleepGateEnabled")?.let { SaverPrefs.setSleepGateEnabled(context, it) }
    val sgHour = optIntSafe(json, "sleepGateHour")
    val sgMin = optIntSafe(json, "sleepGateMinute")
    if (sgHour != null || sgMin != null) {
      SaverPrefs.setSleepGateTime(
        context,
        sgHour ?: SaverPrefs.getSleepGateHour(context),
        sgMin ?: SaverPrefs.getSleepGateMinute(context)
      )
    }
    optBooleanSafe(json, "unlockBudgetEnabled")?.let { SaverPrefs.setUnlockBudgetEnabled(context, it) }
    optIntSafe(json, "unlockBudgetLimit")?.let { SaverPrefs.setUnlockBudgetLimit(context, it) }
    optIntSafe(json, "unlockBudgetAction")?.let { SaverPrefs.setUnlockBudgetAction(context, it) }
    optIntSafe(json, "reclaimedMinutesTotal")?.let { targetRec ->
      val diff = targetRec - SaverPrefs.getReclaimedMinutesTotal(context)
      if (diff > 0) SaverPrefs.addReclaimedMinutes(context, diff)
    }
    optIntSafe(json, "calendarFocusBufferMinutes")?.let { SaverPrefs.setCalendarFocusBufferMinutes(context, it) }
    json.optJSONArray("calendarFocusCustomKeywords")?.let { arr ->
      val list = (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf { s -> s.isNotBlank() } }
      SaverPrefs.setCalendarFocusCustomKeywords(context, list)
    }
    json.optJSONArray("calendarFocusExcludeKeywords")?.let { arr ->
      val list = (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf { s -> s.isNotBlank() } }
      SaverPrefs.setCalendarFocusExcludeKeywords(context, list)
    }
    optBooleanSafe(json, "calendarFocusSoftExitEnabled")?.let { SaverPrefs.setCalendarFocusSoftExitEnabled(context, it) }
    optBooleanSafe(json, "perDayTargetsEnabled")?.let { SaverPrefs.setPerDayTargetsEnabled(context, it, knownTodaySec) }
    json.optJSONObject("perDayTargetMinutes")?.let { obj ->
      val map = mutableMapOf<Int, Int>()
      obj.keys().forEach { k ->
        val day = k.toIntOrNull()
        val min = obj.optInt(k, 0)
        if (day != null && min in 1..360) map[day] = min
      }
      SaverPrefs.setPerDayTargetMinutes(context, map, knownTodaySec)
    }
    optIntSafe(json, "pawPoints")?.let { pts ->
      val diff = pts - SaverPrefs.getPawPoints(context)
      if (diff > 0) SaverPrefs.addPawPoints(context, diff)
    }
    json.optJSONArray("purchasedSamiraItems")?.let { arr ->
      for (i in 0 until arr.length()) {
        val id = arr.optString(i, "")
        if (id.isNotBlank()) SaverPrefs.addPurchasedSamiraItem(context, id)
      }
    }
    optIntSafe(json, "bonusStreakFreezes")?.let { targetFreezes ->
      val diff = targetFreezes - SaverPrefs.getBonusStreakFreezes(context)
      if (diff > 0) SaverPrefs.addBonusStreakFreeze(context, diff)
    }
    optBooleanSafe(json, "minimalistFocusView")?.let { SaverPrefs.setMinimalistFocusView(context, it) }
    json.optJSONArray("homeCardOrder")?.let { arr ->
      val list = (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf { s -> s.isNotBlank() } }
      if (list.isNotEmpty()) SaverPrefs.setHomeCardOrder(context, list)
    }
    return true
  }

  fun runAutoBackupToTree(context: Context, treeUriStr: String): Boolean {
    return try {
      val treeUri = Uri.parse(treeUriStr)
      val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
      val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
      val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
      val targetName = "autoultrasaver_autobackup.json"
      var existingDocUri: Uri? = null
      context.contentResolver.query(
        childrenUri,
        arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
        null,
        null,
        null
      )?.use { cursor ->
        val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        while (cursor.moveToNext()) {
          if (nameCol >= 0 && idCol >= 0 && cursor.getString(nameCol) == targetName) {
            existingDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idCol))
            break
          }
        }
      }
      val docUri = existingDocUri ?: DocumentsContract.createDocument(
        context.contentResolver,
        parentUri,
        "application/json",
        targetName
      ) ?: return false
      val ok = writeToUri(context, docUri)
      if (ok) SaverPrefs.markAutoBackupNow(context)
      ok
    } catch (_: Exception) {
      false
    }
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
      is String -> raw.lowercase(java.util.Locale.ROOT).let { if (it == "true") true else if (it == "false") false else null }
      else -> null
    }
  }
}
