package com.hann.autoultrasaver

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyUsageEntry(
  val dateKey: String,
  val dayLabel: String,
  val seconds: Long,
  val triggeredAtTime: String?
)

data class AppUsageItem(
  val packageName: String,
  val appName: String,
  val seconds: Long
)

data class InstalledAppInfo(
  val packageName: String,
  val appName: String
)

data class TrackerUiState(
  val isAutoMonitorEnabled: Boolean = true,
  val saverMode: Int = 0, // 0: Ultra, 1: Normal Battery Saver
  val lowBatteryNormalEnabled: Boolean = false,
  val lowBatteryNormalPercent: Int = 25,
  val lowBatteryUltraEnabled: Boolean = false,
  val lowBatteryUltraPercent: Int = 15,
  val autoDisableNormalOnCharge: Boolean = true,
  val isVacationMode: Boolean = false,
  val isAutoDisableAtMidnight: Boolean = true,
  val resetHour: Int = 0,
  val maxDailySnoozes: Int = 0, // 0 = unlimited
  val snoozesUsedToday: Int = 0,
  val milestoneAlertsEnabled: Boolean = true,
  val pauseWhileCharging: Boolean = true,
  val pauseInCallOrNav: Boolean = true,
  val pauseOnBluetoothAudio: Boolean = false,
  val batteryThresholdEnabled: Boolean = false,
  val batteryThresholdPercent: Int = 30,
  val tempThresholdEnabled: Boolean = false,
  val tempThresholdCelsius: Int = 42,
  val scheduleEnabled: Boolean = false,
  val scheduleStartHour: Int = 8,
  val scheduleEndHour: Int = 23,
  val weekendModeEnabled: Boolean = false,
  val weekendTargetMinutes: Int = 120,
  val isWeekendToday: Boolean = false,
  val countdownSeconds: Int = 10,
  val snoozeStepMinutes: Int = 15,
  val countdownSoundEnabled: Boolean = false,
  val countdownVibrateEnabled: Boolean = true,
  val holdToSnooze: Boolean = false,
  val useCircularGauge: Boolean = false,
  val themeMode: Int = 0, // 0: System, 1: Light, 2: Dark
  val appLanguage: Int = 0, // 0: System, 1: Turkish, 2: English
  val amoledDarkMode: Boolean = false,
  val accentColorIndex: Int = 0,
  val exemptApps: Set<String> = emptySet(),
  val elapsedSeconds: Long = 0L,
  val unlockCountToday: Int = 0,
  val avgSessionMinutes: Int = 0,
  val streakDays: Int = 0,
  val weekOverWeekDeltaPct: Int? = null,
  val targetMinutes: Int = 60,
  val effectiveTargetMinutes: Int = 60,
  val snoozedUntilMs: Long = 0L,
  val hasUsageAccess: Boolean = false,
  val hasSecureSettings: Boolean = false,
  val isAccessibilityEnabled: Boolean = false,
  val triggeredToday: Boolean = false,
  val blockReason: String? = null,
  val weeklyHistory: List<DailyUsageEntry> = emptyList(),
  val topAppsToday: List<AppUsageItem> = emptyList(),
  val statusMessage: String = "Hazır",
  val autoUpdateCheckEnabled: Boolean = true,
  val hasInitialSync: Boolean = false
)

object TrackerStateHolder {
  private val _state = MutableStateFlow(TrackerUiState())
  val state: StateFlow<TrackerUiState> = _state.asStateFlow()

  fun update(transform: (TrackerUiState) -> TrackerUiState) {
    _state.update(transform)
  }
}

object SaverPrefs {
  private const val PREFS_NAME = "auto_ultra_saver_prefs"
  private const val KEY_TARGET_MINUTES = "target_minutes"
  private const val KEY_WEEKEND_MODE = "weekend_mode_enabled"
  private const val KEY_WEEKEND_TARGET = "weekend_target_minutes"
  private const val KEY_AUTO_MONITOR = "auto_monitor_enabled"
  private const val KEY_ONBOARDING_DONE = "onboarding_done"
  private const val KEY_SAVER_MODE = "saver_mode"
  private const val KEY_LOW_BATT_NORMAL_ENABLED = "low_batt_normal_enabled"
  private const val KEY_LOW_BATT_NORMAL_PCT = "low_batt_normal_pct"
  private const val KEY_LOW_BATT_ULTRA_ENABLED = "low_batt_ultra_enabled"
  private const val KEY_LOW_BATT_ULTRA_PCT = "low_batt_ultra_pct"
  private const val KEY_DISABLE_NORMAL_ON_CHARGE = "disable_normal_on_charge"
  private const val KEY_VACATION_MODE = "vacation_mode"
  private const val KEY_AUTO_DISABLE_MIDNIGHT = "auto_disable_midnight"
  private const val KEY_RESET_HOUR = "reset_hour"
  private const val KEY_MAX_DAILY_SNOOZES = "max_daily_snoozes"
  private const val KEY_SNOOZE_COUNT_DATE = "snooze_count_date"
  private const val KEY_SNOOZE_COUNT = "snooze_count"
  private const val KEY_MILESTONE_ALERTS = "milestone_alerts"
  private const val KEY_MILESTONE_75_DATE = "milestone_75_date"
  private const val KEY_PAUSE_CHARGING = "pause_while_charging"
  private const val KEY_PAUSE_CALL_NAV = "pause_in_call_nav"
  private const val KEY_PAUSE_BT_AUDIO = "pause_bt_audio"
  private const val KEY_BATTERY_THRESH_ENABLED = "battery_thresh_enabled"
  private const val KEY_BATTERY_THRESH_PERCENT = "battery_thresh_percent"
  private const val KEY_TEMP_THRESH_ENABLED = "temp_thresh_enabled"
  private const val KEY_TEMP_THRESH_CELSIUS = "temp_thresh_celsius"
  private const val KEY_SCHEDULE_ENABLED = "schedule_enabled"
  private const val KEY_SCHEDULE_START_HOUR = "schedule_start_hour"
  private const val KEY_SCHEDULE_END_HOUR = "schedule_end_hour"
  private const val KEY_COUNTDOWN_SECONDS = "countdown_seconds"
  private const val KEY_SNOOZE_STEP_MIN = "snooze_step_minutes"
  private const val KEY_COUNTDOWN_SOUND = "countdown_sound"
  private const val KEY_COUNTDOWN_VIBRATE = "countdown_vibrate"
  private const val KEY_HOLD_TO_SNOOZE = "hold_to_snooze"
  private const val KEY_CIRCULAR_GAUGE = "circular_gauge"
  private const val KEY_THEME_MODE = "theme_mode"
  private const val KEY_APP_LANGUAGE = "app_language"
  private const val KEY_AMOLED_DARK = "amoled_dark"
  private const val KEY_ACCENT_INDEX = "accent_index"
  private const val KEY_EXEMPT_APPS = "exempt_apps"
  private const val KEY_SNOOZE_UNTIL = "snooze_until_ms"
  private const val KEY_PRE_WARNING_DATE = "pre_warning_date"
  private const val KEY_PENDING_ACTION = "pending_action"
  private const val KEY_TRIGGER_AT = "trigger_at"
  private const val KEY_TRIGGERED_DATE = "triggered_date"
  private const val KEY_TRIGGER_LOG_PREFIX = "trigger_log_"
  private const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
  private const val KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"

  const val ACTION_NONE = "NONE"
  const val ACTION_ENABLE = "ENABLE"
  const val ACTION_DISABLE = "DISABLE"

  private fun prefs(context: Context) =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun todayKey(context: Context? = null): String {
    val cal = Calendar.getInstance()
    if (context != null) {
      cal.add(Calendar.HOUR_OF_DAY, -getResetHour(context))
    }
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
  }

  fun nowTimeLabel(): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date())

  fun isWeekendToday(): Boolean {
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    return dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
  }

  fun getTargetMinutes(context: Context): Int =
    prefs(context).getInt(KEY_TARGET_MINUTES, 60).coerceIn(1, 360)

  fun setTargetMinutes(context: Context, minutes: Int, knownTodaySeconds: Long? = null) {
    val clamped = minutes.coerceIn(1, 360)
    prefs(context).edit().putInt(KEY_TARGET_MINUTES, clamped).apply()
    autoRearmIfTargetRaised(context, knownTodaySeconds)
    TrackerStateHolder.update {
      it.copy(targetMinutes = clamped, effectiveTargetMinutes = getEffectiveTargetMinutes(context))
    }
  }

  fun isWeekendModeEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_WEEKEND_MODE, false)

  fun setWeekendModeEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_WEEKEND_MODE, enabled).apply()
    autoRearmIfTargetRaised(context)
    TrackerStateHolder.update {
      it.copy(weekendModeEnabled = enabled, effectiveTargetMinutes = getEffectiveTargetMinutes(context))
    }
  }

  fun getWeekendTargetMinutes(context: Context): Int =
    prefs(context).getInt(KEY_WEEKEND_TARGET, 120).coerceIn(1, 360)

  fun setWeekendTargetMinutes(context: Context, minutes: Int, knownTodaySeconds: Long? = null) {
    val clamped = minutes.coerceIn(1, 360)
    prefs(context).edit().putInt(KEY_WEEKEND_TARGET, clamped).apply()
    autoRearmIfTargetRaised(context, knownTodaySeconds)
    TrackerStateHolder.update {
      it.copy(weekendTargetMinutes = clamped, effectiveTargetMinutes = getEffectiveTargetMinutes(context))
    }
  }

  fun getEffectiveTargetMinutes(context: Context): Int {
    return if (isWeekendModeEnabled(context) && isWeekendToday()) {
      getWeekendTargetMinutes(context)
    } else {
      getTargetMinutes(context)
    }
  }

  private fun autoRearmIfTargetRaised(context: Context, knownTodaySeconds: Long? = null) {
    if (!wasTriggeredToday(context)) return
    val effectiveSec = getEffectiveTargetMinutes(context) * 60L
    val todaySec = knownTodaySeconds ?: UsageStatsHelper.getTodayScreenTimeSeconds(context)
    if (effectiveSec > todaySec) {
      clearTriggeredToday(context)
    }
  }

  fun isAutoMonitorEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_AUTO_MONITOR, true)

  fun isOnboardingDone(context: Context): Boolean =
    prefs(context).getBoolean(KEY_ONBOARDING_DONE, false)

  fun setOnboardingDone(context: Context, done: Boolean) {
    prefs(context).edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
  }

  fun setAutoMonitorEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_AUTO_MONITOR, enabled).apply()
    TrackerStateHolder.update { it.copy(isAutoMonitorEnabled = enabled) }
  }

  fun getSaverMode(context: Context): Int =
    prefs(context).getInt(KEY_SAVER_MODE, 0).coerceIn(0, 1)

  fun setSaverMode(context: Context, mode: Int) {
    val clamped = mode.coerceIn(0, 1)
    prefs(context).edit().putInt(KEY_SAVER_MODE, clamped).apply()
    TrackerStateHolder.update { it.copy(saverMode = clamped) }
  }

  fun isLowBatteryNormalEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_LOW_BATT_NORMAL_ENABLED, false)

  fun setLowBatteryNormalEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_LOW_BATT_NORMAL_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(lowBatteryNormalEnabled = enabled) }
  }

  fun getLowBatteryNormalPercent(context: Context): Int =
    prefs(context).getInt(KEY_LOW_BATT_NORMAL_PCT, 25).coerceIn(10, 60)

  fun setLowBatteryNormalPercent(context: Context, percent: Int) {
    val clamped = percent.coerceIn(10, 60)
    prefs(context).edit().putInt(KEY_LOW_BATT_NORMAL_PCT, clamped).apply()
    TrackerStateHolder.update { it.copy(lowBatteryNormalPercent = clamped) }
  }

  fun isLowBatteryUltraEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_LOW_BATT_ULTRA_ENABLED, false)

  fun setLowBatteryUltraEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_LOW_BATT_ULTRA_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(lowBatteryUltraEnabled = enabled) }
  }

  fun getLowBatteryUltraPercent(context: Context): Int =
    prefs(context).getInt(KEY_LOW_BATT_ULTRA_PCT, 15).coerceIn(5, 40)

  fun setLowBatteryUltraPercent(context: Context, percent: Int) {
    val clamped = percent.coerceIn(5, 40)
    prefs(context).edit().putInt(KEY_LOW_BATT_ULTRA_PCT, clamped).apply()
    TrackerStateHolder.update { it.copy(lowBatteryUltraPercent = clamped) }
  }

  fun isAutoDisableNormalOnCharge(context: Context): Boolean =
    prefs(context).getBoolean(KEY_DISABLE_NORMAL_ON_CHARGE, true)

  fun setAutoDisableNormalOnCharge(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_DISABLE_NORMAL_ON_CHARGE, enabled).apply()
    TrackerStateHolder.update { it.copy(autoDisableNormalOnCharge = enabled) }
  }

  fun isVacationMode(context: Context): Boolean =
    prefs(context).getBoolean(KEY_VACATION_MODE, false)

  fun setVacationMode(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_VACATION_MODE, enabled).apply()
    TrackerStateHolder.update { it.copy(isVacationMode = enabled) }
  }

  fun isAutoDisableAtMidnight(context: Context): Boolean =
    prefs(context).getBoolean(KEY_AUTO_DISABLE_MIDNIGHT, true)

  fun setAutoDisableAtMidnight(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_AUTO_DISABLE_MIDNIGHT, enabled).apply()
    TrackerStateHolder.update { it.copy(isAutoDisableAtMidnight = enabled) }
  }

  fun getResetHour(context: Context): Int =
    prefs(context).getInt(KEY_RESET_HOUR, 0).coerceIn(0, 6)

  fun setResetHour(context: Context, hour: Int) {
    val clamped = hour.coerceIn(0, 6)
    prefs(context).edit().putInt(KEY_RESET_HOUR, clamped).apply()
    TrackerStateHolder.update { it.copy(resetHour = clamped) }
  }

  fun getMaxDailySnoozes(context: Context): Int =
    prefs(context).getInt(KEY_MAX_DAILY_SNOOZES, 0).coerceIn(0, 5)

  fun setMaxDailySnoozes(context: Context, max: Int) {
    val clamped = max.coerceIn(0, 5)
    prefs(context).edit().putInt(KEY_MAX_DAILY_SNOOZES, clamped).apply()
    TrackerStateHolder.update { it.copy(maxDailySnoozes = clamped) }
  }

  fun getSnoozesUsedToday(context: Context): Int {
    val p = prefs(context)
    return if (p.getString(KEY_SNOOZE_COUNT_DATE, "") == todayKey(context)) {
      p.getInt(KEY_SNOOZE_COUNT, 0)
    } else 0
  }

  fun canSnoozeToday(context: Context): Boolean {
    val max = getMaxDailySnoozes(context)
    if (max == 0) return true
    return getSnoozesUsedToday(context) < max
  }

  fun isMilestoneAlertsEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_MILESTONE_ALERTS, true)

  fun setMilestoneAlertsEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_MILESTONE_ALERTS, enabled).apply()
    TrackerStateHolder.update { it.copy(milestoneAlertsEnabled = enabled) }
  }

  fun was75MilestoneSentToday(context: Context): Boolean =
    prefs(context).getString(KEY_MILESTONE_75_DATE, "") == todayKey(context)

  fun mark75MilestoneSentToday(context: Context) {
    prefs(context).edit().putString(KEY_MILESTONE_75_DATE, todayKey(context)).apply()
  }

  fun isPauseWhileCharging(context: Context): Boolean =
    prefs(context).getBoolean(KEY_PAUSE_CHARGING, true)

  fun setPauseWhileCharging(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_PAUSE_CHARGING, enabled).apply()
    TrackerStateHolder.update { it.copy(pauseWhileCharging = enabled) }
  }

  fun isPauseInCallOrNav(context: Context): Boolean =
    prefs(context).getBoolean(KEY_PAUSE_CALL_NAV, true)

  fun setPauseInCallOrNav(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_PAUSE_CALL_NAV, enabled).apply()
    TrackerStateHolder.update { it.copy(pauseInCallOrNav = enabled) }
  }

  fun isPauseOnBluetoothAudio(context: Context): Boolean =
    prefs(context).getBoolean(KEY_PAUSE_BT_AUDIO, false)

  fun setPauseOnBluetoothAudio(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_PAUSE_BT_AUDIO, enabled).apply()
    TrackerStateHolder.update { it.copy(pauseOnBluetoothAudio = enabled) }
  }

  fun isBatteryThresholdEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_BATTERY_THRESH_ENABLED, false)

  fun setBatteryThresholdEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_BATTERY_THRESH_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(batteryThresholdEnabled = enabled) }
  }

  fun getBatteryThresholdPercent(context: Context): Int =
    prefs(context).getInt(KEY_BATTERY_THRESH_PERCENT, 30).coerceIn(5, 90)

  fun setBatteryThresholdPercent(context: Context, percent: Int) {
    val clamped = percent.coerceIn(5, 90)
    prefs(context).edit().putInt(KEY_BATTERY_THRESH_PERCENT, clamped).apply()
    TrackerStateHolder.update { it.copy(batteryThresholdPercent = clamped) }
  }

  fun isTempThresholdEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_TEMP_THRESH_ENABLED, false)

  fun setTempThresholdEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_TEMP_THRESH_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(tempThresholdEnabled = enabled) }
  }

  fun getTempThresholdCelsius(context: Context): Int =
    prefs(context).getInt(KEY_TEMP_THRESH_CELSIUS, 42).coerceIn(35, 50)

  fun setTempThresholdCelsius(context: Context, celsius: Int) {
    val clamped = celsius.coerceIn(35, 50)
    prefs(context).edit().putInt(KEY_TEMP_THRESH_CELSIUS, clamped).apply()
    TrackerStateHolder.update { it.copy(tempThresholdCelsius = clamped) }
  }

  fun isScheduleEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_SCHEDULE_ENABLED, false)

  fun setScheduleEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_SCHEDULE_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(scheduleEnabled = enabled) }
  }

  fun getScheduleStartHour(context: Context): Int =
    prefs(context).getInt(KEY_SCHEDULE_START_HOUR, 8).coerceIn(0, 23)

  fun setScheduleStartHour(context: Context, hour: Int) {
    val h = ((hour % 24) + 24) % 24
    prefs(context).edit().putInt(KEY_SCHEDULE_START_HOUR, h).apply()
    TrackerStateHolder.update { it.copy(scheduleStartHour = h) }
  }

  fun getScheduleEndHour(context: Context): Int =
    prefs(context).getInt(KEY_SCHEDULE_END_HOUR, 23).coerceIn(0, 23)

  fun setScheduleEndHour(context: Context, hour: Int) {
    val h = ((hour % 24) + 24) % 24
    prefs(context).edit().putInt(KEY_SCHEDULE_END_HOUR, h).apply()
    TrackerStateHolder.update { it.copy(scheduleEndHour = h) }
  }

  fun getCountdownSeconds(context: Context): Int =
    prefs(context).getInt(KEY_COUNTDOWN_SECONDS, 10).coerceIn(5, 30)

  fun setCountdownSeconds(context: Context, seconds: Int) {
    val clamped = seconds.coerceIn(5, 30)
    prefs(context).edit().putInt(KEY_COUNTDOWN_SECONDS, clamped).apply()
    TrackerStateHolder.update { it.copy(countdownSeconds = clamped) }
  }

  fun getSnoozeStepMinutes(context: Context): Int =
    prefs(context).getInt(KEY_SNOOZE_STEP_MIN, 15).coerceIn(5, 60)

  fun setSnoozeStepMinutes(context: Context, minutes: Int) {
    val clamped = minutes.coerceIn(5, 60)
    prefs(context).edit().putInt(KEY_SNOOZE_STEP_MIN, clamped).apply()
    TrackerStateHolder.update { it.copy(snoozeStepMinutes = clamped) }
  }

  fun isCountdownSoundEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_COUNTDOWN_SOUND, false)

  fun setCountdownSoundEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_COUNTDOWN_SOUND, enabled).apply()
    TrackerStateHolder.update { it.copy(countdownSoundEnabled = enabled) }
  }

  fun isCountdownVibrateEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_COUNTDOWN_VIBRATE, true)

  fun setCountdownVibrateEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_COUNTDOWN_VIBRATE, enabled).apply()
    TrackerStateHolder.update { it.copy(countdownVibrateEnabled = enabled) }
  }

  fun isHoldToSnooze(context: Context): Boolean =
    prefs(context).getBoolean(KEY_HOLD_TO_SNOOZE, false)

  fun setHoldToSnooze(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_HOLD_TO_SNOOZE, enabled).apply()
    TrackerStateHolder.update { it.copy(holdToSnooze = enabled) }
  }

  fun isCircularGauge(context: Context): Boolean =
    prefs(context).getBoolean(KEY_CIRCULAR_GAUGE, false)

  fun setCircularGauge(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_CIRCULAR_GAUGE, enabled).apply()
    TrackerStateHolder.update { it.copy(useCircularGauge = enabled) }
  }

  fun getThemeMode(context: Context): Int =
    prefs(context).getInt(KEY_THEME_MODE, 0).coerceIn(0, 2)

  fun setThemeMode(context: Context, mode: Int) {
    val clamped = mode.coerceIn(0, 2)
    prefs(context).edit().putInt(KEY_THEME_MODE, clamped).apply()
    TrackerStateHolder.update { it.copy(themeMode = clamped) }
  }

  fun getAppLanguage(context: Context): Int =
    prefs(context).getInt(KEY_APP_LANGUAGE, 0).coerceIn(0, 2)

  fun setAppLanguage(context: Context, language: Int) {
    val clamped = language.coerceIn(0, 2)
    prefs(context).edit().putInt(KEY_APP_LANGUAGE, clamped).apply()
    TrackerStateHolder.update { it.copy(appLanguage = clamped) }
  }

  fun isAmoledDarkMode(context: Context): Boolean =
    prefs(context).getBoolean(KEY_AMOLED_DARK, false)

  fun setAmoledDarkMode(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_AMOLED_DARK, enabled).apply()
    TrackerStateHolder.update { it.copy(amoledDarkMode = enabled) }
  }

  fun getAccentColorIndex(context: Context): Int =
    prefs(context).getInt(KEY_ACCENT_INDEX, 0).coerceIn(0, 3)

  fun setAccentColorIndex(context: Context, index: Int) {
    val clamped = index.coerceIn(0, 3)
    prefs(context).edit().putInt(KEY_ACCENT_INDEX, clamped).apply()
    TrackerStateHolder.update { it.copy(accentColorIndex = clamped) }
  }

  fun getExemptApps(context: Context): Set<String> =
    prefs(context).getStringSet(KEY_EXEMPT_APPS, emptySet())?.toSet() ?: emptySet()

  fun setExemptApps(context: Context, apps: Set<String>) {
    val copy = apps.toSet()
    prefs(context).edit().putStringSet(KEY_EXEMPT_APPS, copy).apply()
    TrackerStateHolder.update { it.copy(exemptApps = copy) }
  }

  fun toggleExemptApp(context: Context, packageName: String) {
    val updated = getExemptApps(context).toMutableSet()
    if (!updated.add(packageName)) updated.remove(packageName)
    setExemptApps(context, updated)
  }

  fun getSnoozedUntilMs(context: Context): Long =
    prefs(context).getLong(KEY_SNOOZE_UNTIL, 0L)

  fun snoozeMinutes(context: Context, minutes: Int): Boolean {
    if (!canSnoozeToday(context)) return false
    val until = System.currentTimeMillis() + minutes * 60_000L
    val used = getSnoozesUsedToday(context) + 1
    prefs(context).edit()
      .putLong(KEY_SNOOZE_UNTIL, until)
      .putString(KEY_SNOOZE_COUNT_DATE, todayKey(context))
      .putInt(KEY_SNOOZE_COUNT, used)
      .apply()
    AppLogger.log(context, "$minutes dk ertelendi ($used. erteleme)")
    TrackerStateHolder.update { it.copy(snoozedUntilMs = until, snoozesUsedToday = used) }
    return true
  }

  fun clearSnooze(context: Context) {
    prefs(context).edit().remove(KEY_SNOOZE_UNTIL).apply()
    TrackerStateHolder.update { it.copy(snoozedUntilMs = 0L) }
  }

  fun wasPreWarningSentToday(context: Context): Boolean =
    prefs(context).getString(KEY_PRE_WARNING_DATE, "") == todayKey(context)

  fun markPreWarningSentToday(context: Context) {
    prefs(context).edit().putString(KEY_PRE_WARNING_DATE, todayKey(context)).apply()
  }

  fun wasTriggeredToday(context: Context): Boolean =
    prefs(context).getString(KEY_TRIGGERED_DATE, "") == todayKey(context)

  fun markTriggeredToday(context: Context) {
    val today = todayKey(context)
    prefs(context).edit()
      .putString(KEY_TRIGGERED_DATE, today)
      .putString("$KEY_TRIGGER_LOG_PREFIX$today", nowTimeLabel())
      .apply()
    AppLogger.log(context, if (getSaverMode(context) == 1) "Normal Tasarruf açıldı" else "Ultra Mod tetiklendi")
    TrackerStateHolder.update { it.copy(triggeredToday = true) }
  }

  fun clearTriggeredToday(context: Context) {
    prefs(context).edit()
      .remove(KEY_TRIGGERED_DATE)
      .remove(KEY_PRE_WARNING_DATE)
      .remove(KEY_MILESTONE_75_DATE)
      .remove(KEY_SNOOZE_UNTIL)
      .remove(KEY_SNOOZE_COUNT_DATE)
      .remove(KEY_SNOOZE_COUNT)
      .apply()
    TrackerStateHolder.update {
      it.copy(triggeredToday = false, snoozedUntilMs = 0L, snoozesUsedToday = 0)
    }
  }

  fun getTriggerTimeForDate(context: Context, dateKey: String): String? =
    prefs(context).getString("$KEY_TRIGGER_LOG_PREFIX$dateKey", null)

  fun resetAll(context: Context) {
    prefs(context).edit().clear().apply()
  }

  fun getPendingAction(context: Context): String {
    val p = prefs(context)
    val action = p.getString(KEY_PENDING_ACTION, ACTION_NONE) ?: ACTION_NONE
    if (action == ACTION_NONE) return ACTION_NONE
    val elapsed = System.currentTimeMillis() - p.getLong(KEY_TRIGGER_AT, 0L)
    if (elapsed > 20_000L) {
      setPendingAction(context, ACTION_NONE)
      return ACTION_NONE
    }
    return action
  }

  fun setPendingAction(context: Context, action: String) {
    prefs(context).edit()
      .putString(KEY_PENDING_ACTION, action)
      .putLong(KEY_TRIGGER_AT, if (action != ACTION_NONE) System.currentTimeMillis() else 0L)
      .apply()
  }

  fun isAutoUpdateCheckEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_AUTO_UPDATE_CHECK, true)

  fun setAutoUpdateCheckEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_AUTO_UPDATE_CHECK, enabled).apply()
    TrackerStateHolder.update { it.copy(autoUpdateCheckEnabled = enabled) }
  }

  fun shouldRunAutoUpdateCheck(context: Context, minIntervalMs: Long = 12 * 3600_000L): Boolean {
    if (!isAutoUpdateCheckEnabled(context)) return false
    val last = prefs(context).getLong(KEY_LAST_UPDATE_CHECK_MS, 0L)
    return System.currentTimeMillis() - last >= minIntervalMs
  }

  fun markUpdateCheckedNow(context: Context) {
    prefs(context).edit().putLong(KEY_LAST_UPDATE_CHECK_MS, System.currentTimeMillis()).apply()
  }
}
