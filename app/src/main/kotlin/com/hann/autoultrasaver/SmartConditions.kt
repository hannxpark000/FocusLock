package com.hann.autoultrasaver

import android.Manifest
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.util.Calendar

data class BatterySnapshot(
  val percent: Int,
  val isCharging: Boolean,
  val tempCelsius: Float
)

object SmartConditions {

  private val protectedForegroundPackages = setOf(
    "com.google.android.apps.maps",
    "com.waze",
    "ru.yandex.yandexmaps",
    "com.google.android.dialer",
    "com.android.incallui",
    "com.android.phone",
    "com.samsung.android.dialer",
    "com.samsung.android.incallui",
    "com.android.camera",
    "com.google.android.GoogleCamera",
    "com.sec.android.app.camera",
    "com.xiaomi.camera",
    "com.oplus.camera",
    "com.oneplus.camera",
    "com.huawei.camera"
  )

  fun isWithinScheduleWindow(hour: Int, startHour: Int, endHour: Int): Boolean {
    if (startHour == endHour) return true
    return if (startHour < endHour) {
      hour in startHour until endHour
    } else {
      hour >= startHour || hour < endHour
    }
  }

  fun resolveIsCharging(status: Int, plugged: Int): Boolean {
    if (plugged == 0) return false
    return status == BatteryManager.BATTERY_STATUS_CHARGING ||
      status == BatteryManager.BATTERY_STATUS_FULL
  }

  fun readBatterySnapshot(context: Context): BatterySnapshot {
    val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val plugged = batteryStatus?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
    val isCharging = resolveIsCharging(status, plugged)
    val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
    val tempTenths = batteryStatus?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    return BatterySnapshot(percent = pct, isCharging = isCharging, tempCelsius = tempTenths / 10f)
  }

  fun getBlockingReason(
    context: Context,
    knownForegroundPkg: String? = null,
    batterySnapshot: BatterySnapshot? = null
  ): String? {
    val s = AppStrings.fromContext(context)
    if (SaverPrefs.isVacationMode(context)) {
      return s.vacationActive
    }

    val scheduleEnabled = SaverPrefs.isScheduleEnabled(context)
    val breakEnabled = SaverPrefs.isBreakWindowEnabled(context)
    val currentHour = if (scheduleEnabled || breakEnabled) Calendar.getInstance().get(Calendar.HOUR_OF_DAY) else -1

    if (scheduleEnabled) {
      val start = SaverPrefs.getScheduleStartHour(context)
      val end = SaverPrefs.getScheduleEndHour(context)
      if (!isWithinScheduleWindow(currentHour, start, end)) {
        return s.blockScheduleFmt(start, end)
      }
    }

    if (breakEnabled) {
      val bStart = SaverPrefs.getBreakStartHour(context)
      val bEnd = SaverPrefs.getBreakEndHour(context)
      if (isWithinScheduleWindow(currentHour, bStart, bEnd)) {
        return s.blockBreakFmt(bStart, bEnd)
      }
    }

    val battery = batterySnapshot ?: readBatterySnapshot(context)

    if (SaverPrefs.isPauseWhileCharging(context) && battery.isCharging) {
      return s.blockCharging
    }

    if (SaverPrefs.isBatteryThresholdEnabled(context)) {
      val limit = SaverPrefs.getBatteryThresholdPercent(context)
      if (battery.percent > limit) {
        return s.blockBatteryFmt(battery.percent, limit)
      }
    }

    if (SaverPrefs.isPauseOnBluetoothAudio(context) && isBluetoothAudioConnected(context)) {
      return s.blockBluetooth
    }

    val fg = knownForegroundPkg ?: UsageStatsHelper.getCurrentForegroundPackage(context)
    val exemptApps = SaverPrefs.getExemptApps(context)
    if (fg != null && exemptApps.contains(fg)) {
      return s.blockExempt
    }
    val lowBattActive = SaverPrefs.wasLowBatteryNormalSent(context) ||
      SaverPrefs.wasLowBatteryUltraSent(context) ||
      (SaverPrefs.isLowBatteryNormalEnabled(context) && battery.percent <= SaverPrefs.getLowBatteryNormalPercent(context)) ||
      (SaverPrefs.isLowBatteryUltraEnabled(context) && battery.percent <= SaverPrefs.getLowBatteryUltraPercent(context))
    if (fg != null && isSurvivalPackExempt(
        fgPkg = fg,
        isLowBatteryTriggered = lowBattActive,
        survivalPackEnabled = SaverPrefs.isSurvivalPackEnabled(context),
        survivalApps = SaverPrefs.getSurvivalPackApps(context)
      )
    ) {
      return s.blockExempt
    }

    if (SaverPrefs.isPauseInCallOrNav(context)) {
      val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
      val inCall = am.mode == AudioManager.MODE_IN_CALL ||
        am.mode == AudioManager.MODE_IN_COMMUNICATION
      if (inCall) {
        return s.blockCall
      }
      val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
      if (uiMode?.currentModeType == Configuration.UI_MODE_TYPE_CAR) {
        return s.blockCarMode
      }
      if (fg != null && protectedForegroundPackages.contains(fg)) {
        return s.blockProtectedApp
      }
    }

    return null
  }

  fun isHighTemperatureTrigger(context: Context, batterySnapshot: BatterySnapshot? = null): Boolean {
    if (!SaverPrefs.isTempThresholdEnabled(context)) return false
    val battery = batterySnapshot ?: readBatterySnapshot(context)
    return battery.tempCelsius >= SaverPrefs.getTempThresholdCelsius(context).toFloat()
  }

  private fun isBluetoothAudioDevice(dev: AudioDeviceInfo): Boolean =
    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
      dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
      (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
          dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
          dev.type == AudioDeviceInfo.TYPE_HEARING_AID
        ))

  fun getConnectedBluetoothAudioNames(context: Context): List<String> {
    return try {
      val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
      am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .filter { isBluetoothAudioDevice(it) }
        .mapNotNull { it.productName?.toString()?.trim()?.takeIf { n -> n.isNotEmpty() } }
        .distinct()
    } catch (_: Exception) {
      emptyList()
    }
  }

  internal fun matchesBluetoothAllowlist(connectedNames: List<String>, allowed: Set<String>): Boolean {
    if (allowed.isEmpty()) return true
    return connectedNames.any { name -> allowed.any { it.equals(name, ignoreCase = true) } }
  }

  fun isWithinNightIdleWindow(hour: Int, startHour: Int): Boolean {
    return hour >= startHour || hour < 6
  }

  fun hasWifiLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
  }

  @Suppress("DEPRECATION")
  fun getCurrentWifiSsid(context: Context): String? {
    if (!hasWifiLocationPermission(context)) return null
    return try {
      val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
      val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return null
      if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
      val transportSsid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        (caps.transportInfo as? WifiInfo)?.ssid
      } else null
      val rawSsid = transportSsid ?: run {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wm.connectionInfo?.ssid
      }
      val raw = rawSsid?.trim()?.removePrefix("\"")?.removeSuffix("\"")
      if (raw.isNullOrBlank() || raw.equals("<unknown ssid>", ignoreCase = true)) null else raw
    } catch (_: Exception) {
      null
    }
  }

  fun applyWifiProfileRuleIfNeeded(context: Context): Boolean {
    if (!SaverPrefs.isWifiRuleEnabled(context) || SaverPrefs.isVacationMode(context)) return false
    val rules = SaverPrefs.getWifiRules(context)
    if (rules.isEmpty()) return false
    val ssid = getCurrentWifiSsid(context)
    if (ssid == null) {
      if (SaverPrefs.getLastAppliedWifiSsid(context).isNotEmpty()) {
        SaverPrefs.setLastAppliedWifiSsid(context, "")
      }
      return false
    }
    if (ssid.equals(SaverPrefs.getLastAppliedWifiSsid(context), ignoreCase = true)) return false
    val match = rules.firstOrNull { it.ssid.equals(ssid, ignoreCase = true) }
    if (match == null) {
      if (SaverPrefs.getLastAppliedWifiSsid(context).isNotEmpty()) {
        SaverPrefs.setLastAppliedWifiSsid(context, "")
      }
      return false
    }
    if (match.profileIndex in 0..2) {
      val targetMin = quickProfileTargetMinutes(match.profileIndex)
      if (!FocusLockGuard.isAutoProfileRuleAllowed(
          focusLockMode = SaverPrefs.getFocusLockMode(context),
          currentTargetMinutes = SaverPrefs.getTargetMinutes(context),
          newTargetMinutes = targetMin
        )
      ) {
        return false
      }
      SaverPrefs.applyQuickProfile(context, match.profileIndex)
    } else {
      val custom = SaverPrefs.getCustomProfiles(context)
        .firstOrNull { it.name.equals(match.customProfileName, ignoreCase = true) }
        ?: return false
      if (!FocusLockGuard.isAutoProfileRuleAllowed(
          focusLockMode = SaverPrefs.getFocusLockMode(context),
          currentTargetMinutes = SaverPrefs.getTargetMinutes(context),
          newTargetMinutes = custom.targetMinutes
        )
      ) {
        return false
      }
      SaverPrefs.applyNamedCustomProfile(context, custom)
    }
    SaverPrefs.setLastAppliedWifiSsid(context, ssid)
    AppLogger.log(context, "Wi-Fi kuralı uygulandı: $ssid")
    return true
  }

  private fun isBluetoothAudioConnected(context: Context): Boolean {
    return try {
      val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
      val btDevices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { isBluetoothAudioDevice(it) }
      if (btDevices.isEmpty()) return false
      val allowed = SaverPrefs.getBtAllowedDevices(context)
      if (allowed.isEmpty()) return true
      val names = btDevices.mapNotNull { it.productName?.toString()?.trim()?.takeIf { n -> n.isNotEmpty() } }
      matchesBluetoothAllowlist(names, allowed)
    } catch (_: Exception) {
      false
    }
  }

  /**
   * Accumulates continuous interactive screen-on session duration across periodic checks.
   * Resets to 0 when the screen is non-interactive, a blocking condition is active, or
   * the gap since the last check exceeds [maxGapMs] (e.g. screen was off / Doze).
   */
  fun computeContinuousSessionSeconds(
    prevSec: Long,
    lastCheckMs: Long,
    nowMs: Long,
    isInteractive: Boolean,
    isBlocked: Boolean,
    maxGapMs: Long = 600_000L
  ): Long {
    if (!isInteractive || isBlocked) return 0L
    val safePrev = prevSec.coerceAtLeast(0L)
    if (lastCheckMs <= 0L || nowMs <= lastCheckMs) return safePrev
    val gapMs = nowMs - lastCheckMs
    if (gapMs > maxGapMs) return 0L
    return safePrev + (gapMs / 1000L)
  }

  // 1.1 Charging Overheat Guard
  fun shouldTriggerChargingOverheat(
    isCharging: Boolean,
    isTempEnabled: Boolean,
    tempCelsius: Float,
    thresholdCelsius: Int,
    overheatGuardEnabled: Boolean
  ): Boolean {
    return isCharging && isTempEnabled && overheatGuardEnabled && tempCelsius >= thresholdCelsius.toFloat()
  }

  // 1.2 Low Battery Survival Pack
  fun isSurvivalPackExempt(
    fgPkg: String?,
    isLowBatteryTriggered: Boolean,
    survivalPackEnabled: Boolean,
    survivalApps: Set<String>
  ): Boolean {
    if (!isLowBatteryTriggered || !survivalPackEnabled || fgPkg.isNullOrBlank()) return false
    return survivalApps.contains(fgPkg)
  }

  // 1.3 Mobile Data / Roaming Profile Trigger
  fun resolveNetworkRuleProfile(
    isWifi: Boolean,
    isCellular: Boolean,
    isRoaming: Boolean,
    mobileRuleEnabled: Boolean,
    mobileProfile: Int,
    roamingRuleEnabled: Boolean,
    roamingProfile: Int
  ): Pair<String, Int>? {
    if (isWifi || !isCellular) return null
    if (isRoaming && roamingRuleEnabled) {
      return "roaming" to roamingProfile.coerceIn(0, 2)
    }
    if (mobileRuleEnabled) {
      return "mobile" to mobileProfile.coerceIn(0, 2)
    }
    return null
  }

  fun applyNetworkProfileRuleIfNeeded(context: Context): Boolean {
    if (SaverPrefs.isVacationMode(context)) return false
    val mobileEnabled = SaverPrefs.isMobileDataRuleEnabled(context)
    val roamingEnabled = SaverPrefs.isRoamingRuleEnabled(context)
    if (!mobileEnabled && !roamingEnabled) return false

    return try {
      val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
      val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
      val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
      val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
      val isRoaming = isCellular && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING)
      val resolved = resolveNetworkRuleProfile(
        isWifi = isWifi,
        isCellular = isCellular,
        isRoaming = isRoaming,
        mobileRuleEnabled = mobileEnabled,
        mobileProfile = SaverPrefs.getMobileDataProfileIndex(context),
        roamingRuleEnabled = roamingEnabled,
        roamingProfile = SaverPrefs.getRoamingProfileIndex(context)
      )
      if (resolved == null) {
        if (SaverPrefs.getLastNetworkRuleApplied(context).isNotEmpty()) {
          SaverPrefs.setLastNetworkRuleApplied(context, "")
        }
        return false
      }
      val (tag, profileIdx) = resolved
      if (SaverPrefs.getLastNetworkRuleApplied(context) == tag) return false
      val newTargetMin = quickProfileTargetMinutes(profileIdx)
      if (!FocusLockGuard.isAutoProfileRuleAllowed(
          focusLockMode = SaverPrefs.getFocusLockMode(context),
          currentTargetMinutes = SaverPrefs.getTargetMinutes(context),
          newTargetMinutes = newTargetMin
        )
      ) {
        return false
      }
      SaverPrefs.applyQuickProfile(context, profileIdx)
      SaverPrefs.setLastNetworkRuleApplied(context, tag)
      AppLogger.log(context, "Ağ profili kuralı uygulandı: $tag -> profil #$profileIdx")
      true
    } catch (_: Exception) {
      false
    }
  }

  // 1.5 Dynamic Battery Budget on Unplug
  fun shouldSuggestUnplugBudget(
    wasCharging: Boolean,
    isCharging: Boolean,
    batteryPercent: Int,
    threshold: Int = 70
  ): Boolean {
    return wasCharging && !isCharging && batteryPercent in 1 until threshold
  }

  // 2.3 Unlock Budget Status
  data class UnlockBudgetStatus(
    val unlockCount: Int,
    val limit: Int,
    val remaining: Int,
    val ratio: Float,
    val is80Reached: Boolean,
    val is100Reached: Boolean
  )

  fun quickProfileTargetMinutes(profileIndex: Int): Int = when (profileIndex) {
    1 -> 30
    2 -> 120
    else -> 60
  }

  fun evaluateUnlockBudget(unlockCount: Int, budgetLimit: Int): UnlockBudgetStatus {
    val safeCount = unlockCount.coerceAtLeast(0)
    val safeLimit = budgetLimit.coerceIn(10, 200)
    val ratio = (safeCount.toFloat() / safeLimit.toFloat()).coerceAtLeast(0f)
    return UnlockBudgetStatus(
      unlockCount = safeCount,
      limit = safeLimit,
      remaining = (safeLimit - safeCount).coerceAtLeast(0),
      ratio = ratio,
      is80Reached = ratio >= 0.8f,
      is100Reached = safeCount >= safeLimit
    )
  }

  /**
   * Resolves which unlock-budget enforcement action (0..3) should fire when the daily unlock
   * budget reaches 100%, or -1 if no action should be triggered.
   */
  fun resolveUnlockBudgetAction(
    enabled: Boolean,
    status: UnlockBudgetStatus,
    actionMode: Int,
    alreadyTriggeredToday: Boolean,
    isVacation: Boolean
  ): Int {
    if (!enabled || isVacation || alreadyTriggeredToday || !status.is100Reached) return -1
    return actionMode.coerceIn(0, 3)
  }
}

object FocusLockGuard {
  /**
   * Determines whether a widget or notification quick-action must be blocked while Focus Lock
   * (mode 1..4, including Strict Lock = 3) is active.
   *
   * Note: Starting or stopping a Pomodoro focus timer never relaxes daily screen-time limits,
   * so ACTION_TOGGLE_POMODORO is always permitted even under Strict Lock (mode 3).
   */
  fun isWidgetActionBlocked(
    focusLockMode: Int,
    action: String,
    isVacationCurrently: Boolean = false,
    isPomodoroRunning: Boolean = false,
    currentTargetMinutes: Int = 60,
    newTargetMinutes: Int? = null
  ): Boolean {
    if (focusLockMode == 0) return false
    return when (action) {
      NotificationHelper.ACTION_CYCLE_WIDGET_PROFILE -> true
      NotificationHelper.ACTION_SNOOZE_15 -> true
      NotificationHelper.ACTION_TOGGLE_VACATION -> !isVacationCurrently
      NotificationHelper.ACTION_APPLY_UNPLUG_FOCUS -> {
        focusLockMode == 3 || (newTargetMinutes != null && newTargetMinutes > currentTargetMinutes)
      }
      NotificationHelper.ACTION_TOGGLE_POMODORO -> false
      else -> action.contains("EXTEND", ignoreCase = true) || action.contains("BONUS", ignoreCase = true)
    }
  }

  /**
   * Strictness rank for saver mode: Ultra (0) > Staged (2) > Normal (1).
   */
  fun saverModeStrictnessRank(saverMode: Int): Int = when (saverMode) {
    0 -> 2
    2 -> 1
    else -> 0
  }

  fun isSaverModeRelaxation(currentSaverMode: Int, newSaverMode: Int): Boolean =
    saverModeStrictnessRank(newSaverMode) < saverModeStrictnessRank(currentSaverMode)

  /**
   * Changing the saver mode on limit must be locked while Strict Lock (3) is active,
   * and any downgrade (e.g. Ultra -> Normal/Staged) requires unlock under all Focus Lock modes.
   */
  fun requiresUnlockForSaverModeChange(
    focusLockMode: Int,
    currentSaverMode: Int,
    newSaverMode: Int
  ): Boolean {
    if (focusLockMode == 0 || currentSaverMode == newSaverMode) return false
    if (focusLockMode == 3) return true
    return isSaverModeRelaxation(currentSaverMode, newSaverMode)
  }

  /**
   * Quick Profiles (Normal / Focus / Travel) modify multiple protection settings (target limit,
   * saver mode, snooze count, countdown, charging pause). While Focus Lock (especially Strict Lock = 3)
   * is active, all quick profile switches must go through Focus Lock verification/blocking.
   */
  fun requiresUnlockForQuickProfile(
    focusLockMode: Int,
    currentTargetMinutes: Int,
    currentSaverMode: Int,
    profileId: Int
  ): Boolean {
    if (focusLockMode == 0) return false
    if (focusLockMode == 3) return true
    val targetMin = SmartConditions.quickProfileTargetMinutes(profileId)
    val profileSaverMode = if (profileId == 2) 2 else 0
    // Every built-in quick profile also mutates snooze/countdown/charging-pause flags,
    // so require Focus Unlock whenever any Focus Lock mode is active.
    return targetMin > currentTargetMinutes ||
      isSaverModeRelaxation(currentSaverMode, profileSaverMode) ||
      focusLockMode != 0
  }

  /**
   * Custom Profiles can raise target limits, downgrade saver mode, or re-enable pause exemptions.
   * Under Strict Lock (3), all custom profile applications are blocked; under other Focus Lock
   * modes, any relaxation (or mode change) requires unlock.
   */
  fun requiresUnlockForCustomProfile(
    focusLockMode: Int,
    currentTargetMinutes: Int,
    currentSaverMode: Int,
    newTargetMinutes: Int,
    newSaverMode: Int,
    pauseCharging: Boolean = false,
    pauseCallNav: Boolean = false,
    pauseBt: Boolean = false
  ): Boolean {
    if (focusLockMode == 0) return false
    if (focusLockMode == 3) return true
    return newTargetMinutes > currentTargetMinutes ||
      isSaverModeRelaxation(currentSaverMode, newSaverMode) ||
      pauseCharging ||
      pauseCallNav ||
      pauseBt
  }

  /**
   * Creating or deleting custom profiles is protected while Focus Lock is active.
   */
  fun requiresUnlockForCustomProfileManage(focusLockMode: Int): Boolean = focusLockMode != 0

  /**
   * Automatic Wi-Fi/Network profile rules must never run under Strict Lock (3) and must never
   * raise the daily limit while any Focus Lock is active.
   */
  fun isAutoProfileRuleAllowed(
    focusLockMode: Int,
    currentTargetMinutes: Int,
    newTargetMinutes: Int
  ): Boolean {
    if (focusLockMode == 0) return true
    if (focusLockMode == 3) return false
    return newTargetMinutes <= currentTargetMinutes
  }

  /**
   * Automatic focus restorations (e.g. Calendar Focus ending) must never downgrade an active
   * Strict Lock (3) to a weaker mode.
   */
  fun canRestoreFocusLock(currentLockMode: Int, previousLockMode: Int): Boolean {
    if (previousLockMode < 0) return false
    if (currentLockMode == 3 && previousLockMode != 3) return false
    return true
  }
}
