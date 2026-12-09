package com.hann.autoultrasaver

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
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
    "com.android.camera",
    "com.google.android.GoogleCamera"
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

    if (SaverPrefs.isScheduleEnabled(context)) {
      val start = SaverPrefs.getScheduleStartHour(context)
      val end = SaverPrefs.getScheduleEndHour(context)
      val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
      if (!isWithinScheduleWindow(hour, start, end)) {
        return s.blockScheduleFmt(start, end)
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

    if (SaverPrefs.isPauseInCallOrNav(context)) {
      val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
      val inCall = am.mode == AudioManager.MODE_IN_CALL ||
        am.mode == AudioManager.MODE_IN_COMMUNICATION
      if (inCall) {
        return s.blockCall
      }
      if (fg != null && protectedForegroundPackages.contains(fg)) {
        return s.blockProtectedApp
      }
    }

    return null
  }

  fun getBatteryPercent(context: Context): Int = readBatterySnapshot(context).percent

  fun isCharging(context: Context): Boolean = readBatterySnapshot(context).isCharging

  fun isHighTemperatureTrigger(context: Context, batterySnapshot: BatterySnapshot? = null): Boolean {
    if (!SaverPrefs.isTempThresholdEnabled(context)) return false
    val battery = batterySnapshot ?: readBatterySnapshot(context)
    return battery.tempCelsius >= SaverPrefs.getTempThresholdCelsius(context).toFloat()
  }

  private fun isBluetoothAudioConnected(context: Context): Boolean {
    return try {
      val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
      am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
        dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
          dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
          (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
            dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
              dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
              dev.type == AudioDeviceInfo.TYPE_HEARING_AID
            ))
      }
    } catch (_: Exception) {
      false
    }
  }
}
