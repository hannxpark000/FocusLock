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

  fun readBatterySnapshot(context: Context): BatterySnapshot {
    val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
      status == BatteryManager.BATTERY_STATUS_FULL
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
      SaverPrefs.applyQuickProfile(context, match.profileIndex)
    } else {
      val custom = SaverPrefs.getCustomProfiles(context)
        .firstOrNull { it.name.equals(match.customProfileName, ignoreCase = true) }
        ?: return false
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
}
