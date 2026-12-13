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

data class AppGroupLimit(
  val name: String,
  val packages: Set<String>,
  val limitMinutes: Int
)

data class CustomProfile(
  val name: String,
  val targetMinutes: Int,
  val saverMode: Int,
  val pauseCharging: Boolean,
  val pauseCallNav: Boolean,
  val pauseBt: Boolean,
  val dndOnSaver: Boolean
)

data class WifiProfileRule(
  val ssid: String,
  val profileIndex: Int, // 0=Normal, 1=Focus, 2=Travel, 3=Custom
  val customProfileName: String = ""
)

data class TrackerUiState(
  val isAutoMonitorEnabled: Boolean = true,
  val saverMode: Int = 0, // 0: Ultra, 1: Normal Battery Saver, 2: Staged (Normal -> Ultra)
  val focusLockMode: Int = 0, // 0: Off, 1: Math, 2: PIN, 3: Strict Lock, 4: Biometric
  val focusLockPin: String = "1234",
  val pendingRankCelebrationLevel: Int? = null,
  val widgetTheme: Int = 0, // 0: Emerald, 1: AMOLED, 2: Glass
  val weeklySummaryEnabled: Boolean = true,
  val appLimits: Map<String, Int> = emptyMap(),
  val dndOnSaverEnabled: Boolean = false,
  val rolloverEnabled: Boolean = false,
  val rolloverBonusMinutes: Int = 0,
  val btAllowedDevices: Set<String> = emptySet(),
  val monthlyStats: MonthlyStats? = null,
  val appGroupLimits: List<AppGroupLimit> = emptyList(),
  val nightIdleEnabled: Boolean = false,
  val nightIdleStartHour: Int = 23,
  val nightIdleDelayMinutes: Int = 20,
  val customProfiles: List<CustomProfile> = emptyList(),
  val wifiRuleEnabled: Boolean = false,
  val wifiRules: List<WifiProfileRule> = emptyList(),
  val autoBackupEnabled: Boolean = false,
  val autoBackupTreeUri: String? = null,
  val eveningSummaryEnabled: Boolean = false,
  val eveningSummaryHour: Int = 21,
  val morningSummaryEnabled: Boolean = false,
  val chargingScreenSecondsToday: Long = 0L,
  val paceDeltaPct: Int? = null,
  val customCountdownMessage: String = "",
  val breakWindowEnabled: Boolean = false,
  val breakStartHour: Int = 12,
  val breakEndHour: Int = 13,
  val pomodoroEndMs: Long = 0L,
  val pomodoroAutoSaverEnabled: Boolean = false,
  val miniWidgetShowEta: Boolean = false,
  val chargeGuardEnabled: Boolean = false,
  val chargeGuardPercent: Int = 85,
  val todayBonusMinutes: Int = 0,
  val lowBatteryNormalEnabled: Boolean = false,
  val lowBatteryNormalPercent: Int = 25,
  val lowBatteryUltraEnabled: Boolean = false,
  val lowBatteryUltraPercent: Int = 15,
  val autoDisableNormalOnCharge: Boolean = true,
  val isVacationMode: Boolean = false,
  val vacationUntilMs: Long = 0L,
  val catName: String = "",
  val isAutoDisableAtMidnight: Boolean = true,
  val resetHour: Int = 0,
  val maxDailySnoozes: Int = 0, // 0 = unlimited
  val snoozesUsedToday: Int = 0,
  val milestoneAlertsEnabled: Boolean = true,
  val pauseWhileCharging: Boolean = true,
  val pauseInCallOrNav: Boolean = true,
  val pauseOnBluetoothAudio: Boolean = false,
  val pauseOnMediaPlayback: Boolean = false,
  val streakFreezeEnabled: Boolean = true,
  val streakFreezesLeft: Int = StreakRankHelper.MAX_FREEZES_PER_MONTH,
  val showHomeStatsCard: Boolean = true,
  val showHomePomodoroCard: Boolean = true,
  val batteryThresholdEnabled: Boolean = false,
  val batteryThresholdPercent: Int = 30,
  val tempThresholdEnabled: Boolean = false,
  val tempThresholdCelsius: Int = 42,
  val scheduleEnabled: Boolean = false,
  val scheduleStartHour: Int = 8,
  val scheduleEndHour: Int = 23,
  val weekendModeEnabled: Boolean = false,
  val weekendTargetMinutes: Int = 120,
  val countdownSeconds: Int = 10,
  val snoozeStepMinutes: Int = 15,
  val countdownSoundEnabled: Boolean = false,
  val countdownVibrateEnabled: Boolean = true,
  val holdToSnooze: Boolean = false,
  val useCircularGauge: Boolean = false,
  val heroStyle: Int = 0, // 0: Classic Bar, 1: Radial Ring, 2: Segmented Horizon
  val cardStyle: Int = 0, // 0: Outlined, 1: Soft Tinted, 2: Glass
  val sessionLimitEnabled: Boolean = false,
  val sessionLimitMinutes: Int = 30,
  val themeMode: Int = 0, // 0: System, 1: Light, 2: Dark
  val appLanguage: Int = 0, // 0: System, 1: TR, 2: EN, 3: ES, 4: ZH, 5: HI, 6: AR, 7: PT, 8: FR, 9: DE, 10: RU, 11: JA, 12: KO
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
  val calendarReminderEnabled: Boolean = false,
  val calendarReminderLeadMinutes: Int = -1, // -1: Calendar Reminders, 0: At start, 5, 10, 15
  val calendarSelectedIds: Set<String> = emptySet(),
  val calendarReminderSoundEnabled: Boolean = true,
  val calendarReminderVibrateEnabled: Boolean = true,
  val isAccessibilityEnabled: Boolean = false,
  val triggeredToday: Boolean = false,
  val blockReason: String? = null,
  val weeklyHistory: List<DailyUsageEntry> = emptyList(),
  val topAppsToday: List<AppUsageItem> = emptyList(),
  val hourlyBlocksToday: List<Int> = emptyList(),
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
  private const val KEY_VACATION_UNTIL_MS = "vacation_until_ms"
  private const val KEY_CAT_NAME = "cat_name"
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
  private const val KEY_PAUSE_MEDIA = "pause_media_playback"
  private const val KEY_STREAK_FREEZE_ENABLED = "streak_freeze_enabled"
  private const val KEY_STREAK_FREEZE_MONTH = "streak_freeze_month"
  private const val KEY_STREAK_FREEZE_USED = "streak_freeze_used"
  private const val KEY_STREAK_FREEZE_LAST_DATE = "streak_freeze_last_date"
  private const val KEY_APP_PREWARN_DATE = "app_prewarn_date"
  private const val KEY_APP_PREWARN_PKGS = "app_prewarn_pkgs"
  private const val KEY_DISCLOSURE_ACCEPTED = "disclosure_accepted"
  private const val KEY_SHOW_HOME_STATS = "show_home_stats"
  private const val KEY_SHOW_HOME_POMODORO = "show_home_pomodoro"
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
  private const val KEY_STAGED_NORMAL_DATE = "staged_normal_date"
  private const val KEY_FOCUS_LOCK_MODE = "focus_lock_mode"
  private const val KEY_FOCUS_LOCK_PIN = "focus_lock_pin"
  private const val KEY_WIDGET_THEME = "widget_theme"
  private const val KEY_WEEKLY_SUMMARY = "weekly_summary_enabled"
  private const val KEY_LAST_WEEKLY_SUMMARY_KEY = "last_weekly_summary_key"
  private const val KEY_APP_LIMITS = "app_limits"
  private const val KEY_DND_ON_SAVER = "dnd_on_saver_enabled"
  private const val KEY_ROLLOVER_ENABLED = "rollover_enabled"
  private const val KEY_ROLLOVER_BONUS_MIN = "rollover_bonus_minutes"
  private const val KEY_ROLLOVER_BONUS_DATE = "rollover_bonus_date"
  private const val KEY_CUSTOM_PROFILE_NAME = "custom_profile_name"
  private const val KEY_CUSTOM_PROFILE_SPEC = "custom_profile_spec"
  private const val KEY_BT_ALLOWLIST = "bt_allowed_devices"
  private const val KEY_APP_GROUP_LIMITS = "app_group_limits_json"
  private const val KEY_NIGHT_IDLE_ENABLED = "night_idle_enabled"
  private const val KEY_NIGHT_IDLE_START_HOUR = "night_idle_start_hour"
  private const val KEY_NIGHT_IDLE_DELAY_MIN = "night_idle_delay_min"
  private const val KEY_CUSTOM_PROFILES_JSON = "custom_profiles_json"
  private const val KEY_WIFI_RULE_ENABLED = "wifi_rule_enabled"
  private const val KEY_WIFI_RULES_JSON = "wifi_rules_json"
  private const val KEY_LAST_WIFI_SSID = "last_applied_wifi_ssid"
  private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
  private const val KEY_AUTO_BACKUP_TREE_URI = "auto_backup_tree_uri"
  private const val KEY_LAST_AUTO_BACKUP_MS = "last_auto_backup_ms"
  private const val KEY_EVENING_SUMMARY_ENABLED = "evening_summary_enabled"
  private const val KEY_EVENING_SUMMARY_HOUR = "evening_summary_hour"
  private const val KEY_EVENING_SUMMARY_DATE = "evening_summary_date"
  private const val KEY_MORNING_SUMMARY_ENABLED = "morning_summary_enabled"
  private const val KEY_MORNING_SUMMARY_DATE = "morning_summary_date"
  private const val KEY_CHARGING_SCREEN_DATE = "charging_screen_date"
  private const val KEY_CHARGING_SCREEN_SEC = "charging_screen_sec"
  private const val KEY_CHARGING_LAST_TICK_MS = "charging_last_tick_ms"
  private const val KEY_CUSTOM_COUNTDOWN_MSG = "custom_countdown_msg"
  private const val KEY_BREAK_WINDOW_ENABLED = "break_window_enabled"
  private const val KEY_BREAK_START_HOUR = "break_start_hour"
  private const val KEY_BREAK_END_HOUR = "break_end_hour"
  private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
  private const val KEY_POMODORO_END_MS = "pomodoro_end_ms"
  private const val KEY_POMODORO_AUTO_SAVER = "pomodoro_auto_saver"
  private const val KEY_MINI_WIDGET_SHOW_ETA = "mini_widget_show_eta"
  private const val KEY_CHARGE_GUARD_ENABLED = "charge_guard_enabled"
  private const val KEY_CHARGE_GUARD_PCT = "charge_guard_pct"
  private const val KEY_CHARGE_GUARD_SENT = "charge_guard_sent"
  private const val KEY_LOW_BATT_NORMAL_SENT = "low_batt_normal_sent"
  private const val KEY_LOW_BATT_ULTRA_SENT = "low_batt_ultra_sent"
  private const val KEY_TODAY_BONUS_DATE = "today_bonus_date"
  private const val KEY_TODAY_BONUS_MIN = "today_bonus_minutes"
  private const val KEY_STREAK_DAYS = "streak_days"
  private const val KEY_STREAK_DATE = "streak_date"
  private const val KEY_LAST_CELEBRATED_RANK_LEVEL = "last_celebrated_rank_level"
  private const val KEY_PENDING_MIDNIGHT_DISABLE = "pending_midnight_ultra_disable"
  private const val KEY_HERO_STYLE = "hero_style"
  private const val KEY_CARD_STYLE = "card_style"
  private const val KEY_SESSION_LIMIT_ENABLED = "session_limit_enabled"
  private const val KEY_SESSION_LIMIT_MINUTES = "session_limit_minutes"
  private const val KEY_CONTINUOUS_SESSION_SEC = "continuous_session_sec"
  private const val KEY_CONTINUOUS_SESSION_LAST_MS = "continuous_session_last_ms"
  private const val KEY_CALENDAR_REMINDER_ENABLED = "calendar_reminder_enabled"
  private const val KEY_CALENDAR_REMINDER_LEAD_MIN = "calendar_reminder_lead_min"
  private const val KEY_CALENDAR_SELECTED_IDS = "calendar_selected_ids"
  private const val KEY_CALENDAR_SOUND_ENABLED = "calendar_sound_enabled"
  private const val KEY_CALENDAR_VIBRATE_ENABLED = "calendar_vibrate_enabled"
  private const val KEY_CALENDAR_DISMISSED_KEYS = "calendar_dismissed_keys"
  private const val KEY_CALENDAR_FIRED_TRIGGERS = "calendar_fired_triggers"
  private const val KEY_CALENDAR_SNOOZE_DATA = "calendar_snooze_data"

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

  fun setWeekendModeEnabled(context: Context, enabled: Boolean, knownTodaySeconds: Long? = null) {
    prefs(context).edit().putBoolean(KEY_WEEKEND_MODE, enabled).apply()
    autoRearmIfTargetRaised(context, knownTodaySeconds)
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
    val base = if (isWeekendModeEnabled(context) && isWeekendToday()) {
      getWeekendTargetMinutes(context)
    } else {
      getTargetMinutes(context)
    }
    return (base + getRolloverBonusMinutes(context) + getTodayBonusMinutes(context)).coerceIn(1, 480)
  }

  fun isRolloverEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_ROLLOVER_ENABLED, false)

  fun setRolloverEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_ROLLOVER_ENABLED, enabled).apply()
    TrackerStateHolder.update {
      it.copy(rolloverEnabled = enabled, effectiveTargetMinutes = getEffectiveTargetMinutes(context))
    }
  }

  fun getRolloverBonusMinutes(context: Context): Int {
    if (!isRolloverEnabled(context)) return 0
    val p = prefs(context)
    return if (p.getString(KEY_ROLLOVER_BONUS_DATE, "") == todayKey(context)) {
      p.getInt(KEY_ROLLOVER_BONUS_MIN, 0).coerceIn(0, 60)
    } else 0
  }

  fun setRolloverBonusForToday(context: Context, bonusMinutes: Int) {
    val clamped = bonusMinutes.coerceIn(0, 60)
    prefs(context).edit()
      .putString(KEY_ROLLOVER_BONUS_DATE, todayKey(context))
      .putInt(KEY_ROLLOVER_BONUS_MIN, clamped)
      .apply()
    TrackerStateHolder.update {
      it.copy(rolloverBonusMinutes = clamped, effectiveTargetMinutes = getEffectiveTargetMinutes(context))
    }
  }

  fun isDndOnSaverEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_DND_ON_SAVER, false)

  fun setDndOnSaverEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_DND_ON_SAVER, enabled).apply()
    TrackerStateHolder.update { it.copy(dndOnSaverEnabled = enabled) }
  }

  fun getBtAllowedDevices(context: Context): Set<String> =
    prefs(context).getStringSet(KEY_BT_ALLOWLIST, emptySet())?.toSet() ?: emptySet()

  fun setBtAllowedDevices(context: Context, devices: Set<String>) {
    val copy = devices.toSet()
    prefs(context).edit().putStringSet(KEY_BT_ALLOWLIST, copy).apply()
    TrackerStateHolder.update { it.copy(btAllowedDevices = copy) }
  }

  private fun autoRearmIfTargetRaised(context: Context, knownTodaySeconds: Long? = null) {
    if (!wasTriggeredToday(context)) return
    val effectiveSec = getEffectiveTargetMinutes(context) * 60L
    val todaySec = knownTodaySeconds ?: UsageStatsHelper.getTodayScreenTimeSeconds(context)
    if (effectiveSec > todaySec) {
      clearTriggeredToday(context, clearBonus = false)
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
    prefs(context).getInt(KEY_SAVER_MODE, 0).coerceIn(0, 2)

  fun setSaverMode(context: Context, mode: Int) {
    val clamped = mode.coerceIn(0, 2)
    prefs(context).edit().putInt(KEY_SAVER_MODE, clamped).apply()
    TrackerStateHolder.update { it.copy(saverMode = clamped) }
  }

  fun wasStagedNormalTriggeredToday(context: Context): Boolean =
    prefs(context).getString(KEY_STAGED_NORMAL_DATE, "") == todayKey(context)

  fun markStagedNormalTriggeredToday(context: Context) {
    prefs(context).edit().putString(KEY_STAGED_NORMAL_DATE, todayKey(context)).apply()
  }

  fun getFocusLockMode(context: Context): Int =
    prefs(context).getInt(KEY_FOCUS_LOCK_MODE, 0).coerceIn(0, 4)

  fun setFocusLockMode(context: Context, mode: Int) {
    val clamped = mode.coerceIn(0, 4)
    prefs(context).edit().putInt(KEY_FOCUS_LOCK_MODE, clamped).apply()
    TrackerStateHolder.update { it.copy(focusLockMode = clamped) }
  }

  fun getFocusLockPin(context: Context): String =
    prefs(context).getString(KEY_FOCUS_LOCK_PIN, "1234") ?: "1234"

  fun setFocusLockPin(context: Context, pin: String) {
    val clean = pin.filter { it.isDigit() }.take(4).ifBlank { "1234" }
    prefs(context).edit().putString(KEY_FOCUS_LOCK_PIN, clean).apply()
    TrackerStateHolder.update { it.copy(focusLockPin = clean) }
  }

  fun getWidgetTheme(context: Context): Int =
    prefs(context).getInt(KEY_WIDGET_THEME, 0).coerceIn(0, 2)

  fun setWidgetTheme(context: Context, theme: Int) {
    val clamped = theme.coerceIn(0, 2)
    prefs(context).edit().putInt(KEY_WIDGET_THEME, clamped).apply()
    TrackerStateHolder.update { it.copy(widgetTheme = clamped) }
  }

  fun isWeeklySummaryEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_WEEKLY_SUMMARY, true)

  fun setWeeklySummaryEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_WEEKLY_SUMMARY, enabled).apply()
    TrackerStateHolder.update { it.copy(weeklySummaryEnabled = enabled) }
  }

  fun currentWeekKey(): String {
    val cal = Calendar.getInstance()
    return "${cal.get(Calendar.YEAR)}-W${cal.get(Calendar.WEEK_OF_YEAR)}"
  }

  fun wasWeeklySummarySentThisWeek(context: Context): Boolean =
    prefs(context).getString(KEY_LAST_WEEKLY_SUMMARY_KEY, "") == currentWeekKey()

  fun markWeeklySummarySentThisWeek(context: Context) {
    prefs(context).edit().putString(KEY_LAST_WEEKLY_SUMMARY_KEY, currentWeekKey()).apply()
  }

  fun getAppLimits(context: Context): Map<String, Int> {
    val raw = prefs(context).getStringSet(KEY_APP_LIMITS, emptySet()) ?: emptySet()
    val map = LinkedHashMap<String, Int>()
    for (entry in raw) {
      val idx = entry.lastIndexOf(':')
      if (idx > 0) {
        val pkg = entry.substring(0, idx)
        val min = entry.substring(idx + 1).toIntOrNull()
        if (pkg.isNotBlank() && min != null && min in 5..360) {
          map[pkg] = min
        }
      }
    }
    return map
  }

  fun setAppLimits(context: Context, limits: Map<String, Int>) {
    val clamped = limits.mapValues { (_, v) -> v.coerceIn(5, 360) }
    val encoded = clamped.entries.map { "${it.key}:${it.value}" }.toSet()
    prefs(context).edit().putStringSet(KEY_APP_LIMITS, encoded).apply()
    TrackerStateHolder.update { it.copy(appLimits = clamped) }
  }

  fun setAppLimit(context: Context, packageName: String, minutes: Int?) {
    val updated = getAppLimits(context).toMutableMap()
    if (minutes == null || minutes <= 0) updated.remove(packageName)
    else updated[packageName] = minutes.coerceIn(5, 360)
    setAppLimits(context, updated)
  }

  fun applyQuickProfile(context: Context, profileId: Int, knownTodaySeconds: Long? = null) {
    when (profileId) {
      1 -> { // Focus / Odak
        setTargetMinutes(context, 30, knownTodaySeconds)
        setSaverMode(context, 0)
        setMaxDailySnoozes(context, 1)
        setCountdownSeconds(context, 5)
        setHoldToSnooze(context, true)
        setVacationMode(context, false)
      }
      2 -> { // Travel / Seyahat
        setTargetMinutes(context, 120, knownTodaySeconds)
        setSaverMode(context, 2)
        setLowBatteryNormalEnabled(context, true)
        setLowBatteryNormalPercent(context, 30)
        setLowBatteryUltraEnabled(context, true)
        setLowBatteryUltraPercent(context, 15)
        setVacationMode(context, false)
      }
      else -> { // Normal
        setTargetMinutes(context, 60, knownTodaySeconds)
        setSaverMode(context, 0)
        setMaxDailySnoozes(context, 0)
        setCountdownSeconds(context, 10)
        setHoldToSnooze(context, false)
        setPauseWhileCharging(context, true)
        setVacationMode(context, false)
      }
    }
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

  fun isVacationMode(context: Context): Boolean {
    val p = prefs(context)
    val enabled = p.getBoolean(KEY_VACATION_MODE, false)
    if (!enabled) return false
    val until = p.getLong(KEY_VACATION_UNTIL_MS, 0L)
    if (until > 0L && System.currentTimeMillis() >= until) {
      p.edit().putBoolean(KEY_VACATION_MODE, false).putLong(KEY_VACATION_UNTIL_MS, 0L).apply()
      TrackerStateHolder.update { it.copy(isVacationMode = false, vacationUntilMs = 0L) }
      return false
    }
    return true
  }

  fun setVacationMode(context: Context, enabled: Boolean) {
    val editor = prefs(context).edit().putBoolean(KEY_VACATION_MODE, enabled)
    if (!enabled) editor.putLong(KEY_VACATION_UNTIL_MS, 0L)
    editor.apply()
    TrackerStateHolder.update {
      it.copy(
        isVacationMode = enabled,
        vacationUntilMs = if (enabled) it.vacationUntilMs else 0L
      )
    }
  }

  fun getVacationUntilMs(context: Context): Long =
    prefs(context).getLong(KEY_VACATION_UNTIL_MS, 0L)

  fun setVacationUntilMs(context: Context, untilMs: Long) {
    val clean = untilMs.coerceAtLeast(0L)
    prefs(context).edit()
      .putBoolean(KEY_VACATION_MODE, true)
      .putLong(KEY_VACATION_UNTIL_MS, clean)
      .apply()
    TrackerStateHolder.update { it.copy(isVacationMode = true, vacationUntilMs = clean) }
  }

  fun getCatName(context: Context): String =
    prefs(context).getString(KEY_CAT_NAME, "") ?: ""

  fun setCatName(context: Context, rawName: String) {
    val clean = rawName.trim().take(18)
    prefs(context).edit().putString(KEY_CAT_NAME, clean).apply()
    TrackerStateHolder.update { it.copy(catName = clean) }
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
    if (getFocusLockMode(context) == 3) return false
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

  fun isPauseOnMediaPlayback(context: Context): Boolean =
    prefs(context).getBoolean(KEY_PAUSE_MEDIA, false)

  fun setPauseOnMediaPlayback(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_PAUSE_MEDIA, enabled).apply()
    TrackerStateHolder.update { it.copy(pauseOnMediaPlayback = enabled) }
  }

  fun isStreakFreezeEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_STREAK_FREEZE_ENABLED, true)

  fun setStreakFreezeEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_STREAK_FREEZE_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(streakFreezeEnabled = enabled) }
  }

  private fun currentMonthKey(): String =
    SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

  fun getStreakFreezesLeftThisMonth(context: Context): Int {
    val p = prefs(context)
    val used = if (p.getString(KEY_STREAK_FREEZE_MONTH, "") == currentMonthKey()) {
      p.getInt(KEY_STREAK_FREEZE_USED, 0).coerceAtLeast(0)
    } else 0
    return (StreakRankHelper.MAX_FREEZES_PER_MONTH - used).coerceAtLeast(0)
  }

  fun isDisclosureAccepted(context: Context): Boolean =
    prefs(context).getBoolean(KEY_DISCLOSURE_ACCEPTED, false)

  fun setDisclosureAccepted(context: Context, accepted: Boolean) {
    prefs(context).edit().putBoolean(KEY_DISCLOSURE_ACCEPTED, accepted).apply()
  }

  fun isShowHomeStatsCard(context: Context): Boolean =
    prefs(context).getBoolean(KEY_SHOW_HOME_STATS, true)

  fun setShowHomeStatsCard(context: Context, show: Boolean) {
    prefs(context).edit().putBoolean(KEY_SHOW_HOME_STATS, show).apply()
    TrackerStateHolder.update { it.copy(showHomeStatsCard = show) }
  }

  fun isShowHomePomodoroCard(context: Context): Boolean =
    prefs(context).getBoolean(KEY_SHOW_HOME_POMODORO, true)

  fun setShowHomePomodoroCard(context: Context, show: Boolean) {
    prefs(context).edit().putBoolean(KEY_SHOW_HOME_POMODORO, show).apply()
    TrackerStateHolder.update { it.copy(showHomePomodoroCard = show) }
  }

  fun wasAppPreWarningSentToday(context: Context, pkg: String): Boolean {
    val p = prefs(context)
    if (p.getString(KEY_APP_PREWARN_DATE, "") != todayKey(context)) return false
    return p.getStringSet(KEY_APP_PREWARN_PKGS, emptySet())?.contains(pkg) == true
  }

  fun markAppPreWarningSentToday(context: Context, pkg: String) {
    val p = prefs(context)
    val today = todayKey(context)
    val existing = if (p.getString(KEY_APP_PREWARN_DATE, "") == today) {
      p.getStringSet(KEY_APP_PREWARN_PKGS, emptySet())?.toMutableSet() ?: mutableSetOf()
    } else mutableSetOf()
    existing.add(pkg)
    p.edit()
      .putString(KEY_APP_PREWARN_DATE, today)
      .putStringSet(KEY_APP_PREWARN_PKGS, existing)
      .apply()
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
    getHeroStyle(context) == 1

  fun setCircularGauge(context: Context, enabled: Boolean) {
    setHeroStyle(context, if (enabled) 1 else 0)
  }

  fun getHeroStyle(context: Context): Int {
    val p = prefs(context)
    return if (p.contains(KEY_HERO_STYLE)) {
      p.getInt(KEY_HERO_STYLE, 0).coerceIn(0, 2)
    } else if (p.getBoolean(KEY_CIRCULAR_GAUGE, false)) {
      1
    } else {
      0
    }
  }

  fun setHeroStyle(context: Context, style: Int) {
    val clamped = style.coerceIn(0, 2)
    prefs(context).edit()
      .putInt(KEY_HERO_STYLE, clamped)
      .putBoolean(KEY_CIRCULAR_GAUGE, clamped == 1)
      .apply()
    TrackerStateHolder.update { it.copy(heroStyle = clamped, useCircularGauge = clamped == 1) }
  }

  fun getCardStyle(context: Context): Int =
    prefs(context).getInt(KEY_CARD_STYLE, 0).coerceIn(0, 2)

  fun setCardStyle(context: Context, style: Int) {
    val clamped = style.coerceIn(0, 2)
    prefs(context).edit().putInt(KEY_CARD_STYLE, clamped).apply()
    TrackerStateHolder.update { it.copy(cardStyle = clamped) }
  }

  fun isSessionLimitEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_SESSION_LIMIT_ENABLED, false)

  fun setSessionLimitEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_SESSION_LIMIT_ENABLED, enabled).apply()
    if (!enabled) {
      resetContinuousSession(context)
    }
    TrackerStateHolder.update { it.copy(sessionLimitEnabled = enabled) }
  }

  fun getSessionLimitMinutes(context: Context): Int =
    prefs(context).getInt(KEY_SESSION_LIMIT_MINUTES, 30).coerceIn(10, 90)

  fun setSessionLimitMinutes(context: Context, minutes: Int) {
    val clamped = minutes.coerceIn(10, 90)
    prefs(context).edit().putInt(KEY_SESSION_LIMIT_MINUTES, clamped).apply()
    TrackerStateHolder.update { it.copy(sessionLimitMinutes = clamped) }
  }

  fun getContinuousSessionSeconds(context: Context): Long =
    prefs(context).getLong(KEY_CONTINUOUS_SESSION_SEC, 0L).coerceAtLeast(0L)

  fun getContinuousSessionLastCheckMs(context: Context): Long =
    prefs(context).getLong(KEY_CONTINUOUS_SESSION_LAST_MS, 0L).coerceAtLeast(0L)

  fun setContinuousSessionState(context: Context, seconds: Long, lastCheckMs: Long) {
    prefs(context).edit()
      .putLong(KEY_CONTINUOUS_SESSION_SEC, seconds.coerceAtLeast(0L))
      .putLong(KEY_CONTINUOUS_SESSION_LAST_MS, lastCheckMs.coerceAtLeast(0L))
      .apply()
  }

  fun resetContinuousSession(context: Context) {
    prefs(context).edit()
      .putLong(KEY_CONTINUOUS_SESSION_SEC, 0L)
      .putLong(KEY_CONTINUOUS_SESSION_LAST_MS, 0L)
      .apply()
  }

  fun getThemeMode(context: Context): Int =
    prefs(context).getInt(KEY_THEME_MODE, 0).coerceIn(0, 2)

  fun setThemeMode(context: Context, mode: Int) {
    val clamped = mode.coerceIn(0, 2)
    prefs(context).edit().putInt(KEY_THEME_MODE, clamped).apply()
    TrackerStateHolder.update { it.copy(themeMode = clamped) }
  }

  fun getAppLanguage(context: Context): Int =
    prefs(context).getInt(KEY_APP_LANGUAGE, 0).coerceIn(0, 12)

  fun setAppLanguage(context: Context, language: Int) {
    val clamped = language.coerceIn(0, 12)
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
    prefs(context).getInt(KEY_ACCENT_INDEX, 0).coerceIn(0, 4)

  fun setAccentColorIndex(context: Context, index: Int) {
    val clamped = index.coerceIn(0, 4)
    prefs(context).edit().putInt(KEY_ACCENT_INDEX, clamped).apply()
    TrackerStateHolder.update { it.copy(accentColorIndex = clamped) }
  }

  fun getExemptApps(context: Context): Set<String> =
    prefs(context).getStringSet(KEY_EXEMPT_APPS, emptySet())?.toSet() ?: emptySet()

  fun setExemptApps(context: Context, apps: Set<String>) {
    val copy = apps.toSet()
    prefs(context).edit().putStringSet(KEY_EXEMPT_APPS, copy).apply()
    UsageStatsHelper.invalidateCaches()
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

  fun clearTriggeredToday(
    context: Context,
    clearBonus: Boolean = false,
    resetSnoozeCount: Boolean = false
  ) {
    val editor = prefs(context).edit()
      .remove(KEY_TRIGGERED_DATE)
      .remove(KEY_PRE_WARNING_DATE)
      .remove(KEY_MILESTONE_75_DATE)
      .remove(KEY_STAGED_NORMAL_DATE)
      .remove(KEY_APP_PREWARN_DATE)
      .remove(KEY_APP_PREWARN_PKGS)
      .remove(KEY_SNOOZE_UNTIL)
    if (resetSnoozeCount) {
      editor
        .remove(KEY_SNOOZE_COUNT_DATE)
        .remove(KEY_SNOOZE_COUNT)
    }
    if (clearBonus) {
      editor
        .remove(KEY_TODAY_BONUS_DATE)
        .remove(KEY_TODAY_BONUS_MIN)
    }
    editor.apply()
    TrackerStateHolder.update {
      it.copy(
        triggeredToday = false,
        snoozedUntilMs = 0L,
        snoozesUsedToday = if (resetSnoozeCount) 0 else it.snoozesUsedToday,
        todayBonusMinutes = if (clearBonus) 0 else it.todayBonusMinutes,
        effectiveTargetMinutes = getEffectiveTargetMinutes(context)
      )
    }
  }

  fun getTriggerTimeForDate(context: Context, dateKey: String): String? =
    prefs(context).getString("$KEY_TRIGGER_LOG_PREFIX$dateKey", null)

  fun resetAll(context: Context) {
    MonitorScheduler.cancelChecks(context)
    MonitorScheduler.cancelDelayedTrigger(context)
    MonitorScheduler.cancelNightIdleCheck(context)
    MonitorScheduler.cancelPomodoro(context)
    NotificationHelper.cancelCountdown(context)
    prefs(context).edit().clear().apply()
    UsageStatsHelper.invalidateCaches()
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

  fun isPendingMidnightDisable(context: Context): Boolean =
    prefs(context).getBoolean(KEY_PENDING_MIDNIGHT_DISABLE, false)

  fun setPendingMidnightDisable(context: Context, pending: Boolean) {
    prefs(context).edit().putBoolean(KEY_PENDING_MIDNIGHT_DISABLE, pending).apply()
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

  // --- App Group Limits ---
  fun getAppGroupLimits(context: Context): List<AppGroupLimit> {
    val raw = prefs(context).getString(KEY_APP_GROUP_LIMITS, null) ?: return emptyList()
    return try {
      val arr = org.json.JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val name = obj.optString("name", "").trim()
        val limit = obj.optInt("limitMinutes", 60).coerceIn(5, 360)
        val pkgArr = obj.optJSONArray("packages") ?: return@mapNotNull null
        val pkgs = (0 until pkgArr.length()).mapNotNull { j ->
          pkgArr.optString(j, "").takeIf { it.isNotBlank() }
        }.toSet()
        if (name.isEmpty() || pkgs.isEmpty()) null else AppGroupLimit(name, pkgs, limit)
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun setAppGroupLimits(context: Context, groups: List<AppGroupLimit>) {
    val arr = org.json.JSONArray()
    groups.forEach { g ->
      val obj = org.json.JSONObject().apply {
        put("name", g.name)
        put("limitMinutes", g.limitMinutes.coerceIn(5, 360))
        put("packages", org.json.JSONArray().apply { g.packages.forEach { put(it) } })
      }
      arr.put(obj)
    }
    prefs(context).edit().putString(KEY_APP_GROUP_LIMITS, arr.toString()).apply()
    TrackerStateHolder.update { it.copy(appGroupLimits = groups) }
  }

  // --- Night Idle Saver ---
  fun isNightIdleEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_NIGHT_IDLE_ENABLED, false)

  fun setNightIdleEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_NIGHT_IDLE_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(nightIdleEnabled = enabled) }
  }

  fun getNightIdleStartHour(context: Context): Int =
    prefs(context).getInt(KEY_NIGHT_IDLE_START_HOUR, 23).coerceIn(20, 23)

  fun setNightIdleStartHour(context: Context, hour: Int) {
    val clamped = hour.coerceIn(20, 23)
    prefs(context).edit().putInt(KEY_NIGHT_IDLE_START_HOUR, clamped).apply()
    TrackerStateHolder.update { it.copy(nightIdleStartHour = clamped) }
  }

  fun getNightIdleDelayMinutes(context: Context): Int =
    prefs(context).getInt(KEY_NIGHT_IDLE_DELAY_MIN, 20).coerceIn(10, 60)

  fun setNightIdleDelayMinutes(context: Context, minutes: Int) {
    val clamped = minutes.coerceIn(10, 60)
    prefs(context).edit().putInt(KEY_NIGHT_IDLE_DELAY_MIN, clamped).apply()
    TrackerStateHolder.update { it.copy(nightIdleDelayMinutes = clamped) }
  }

  // --- Multiple Custom Profiles ---
  fun getCustomProfiles(context: Context): List<CustomProfile> {
    val raw = prefs(context).getString(KEY_CUSTOM_PROFILES_JSON, null)
    if (!raw.isNullOrBlank()) {
      return try {
        val arr = org.json.JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
          val o = arr.optJSONObject(i) ?: return@mapNotNull null
          val name = o.optString("name", "").trim()
          if (name.isEmpty()) return@mapNotNull null
          CustomProfile(
            name = name,
            targetMinutes = o.optInt("targetMinutes", 60).coerceIn(1, 360),
            saverMode = o.optInt("saverMode", 0).coerceIn(0, 2),
            pauseCharging = o.optBoolean("pauseCharging", true),
            pauseCallNav = o.optBoolean("pauseCallNav", true),
            pauseBt = o.optBoolean("pauseBt", false),
            dndOnSaver = o.optBoolean("dndOnSaver", false)
          )
        }
      } catch (_: Exception) {
        emptyList()
      }
    }
    // Migrate legacy single custom profile if present
    val legacyName = prefs(context).getString(KEY_CUSTOM_PROFILE_NAME, "") ?: ""
    val legacySpec = prefs(context).getString(KEY_CUSTOM_PROFILE_SPEC, null)
    if (legacyName.isNotBlank() && !legacySpec.isNullOrBlank()) {
      val sep = if (legacySpec.contains("|")) "|" else ","
      val parts = legacySpec.split(sep)
      if (parts.size >= 6) {
        val migrated = listOf(
          CustomProfile(
            name = legacyName,
            targetMinutes = (parts[0].toIntOrNull() ?: 60).coerceIn(1, 360),
            saverMode = (parts[1].toIntOrNull() ?: 0).coerceIn(0, 2),
            pauseCharging = parts[2].toBooleanStrictOrNull() ?: (parts[5] == "1"),
            pauseCallNav = parts[3].toBooleanStrictOrNull() ?: true,
            pauseBt = parts[4].toBooleanStrictOrNull() ?: false,
            dndOnSaver = parts[5].toBooleanStrictOrNull() ?: false
          )
        )
        setCustomProfiles(context, migrated)
        prefs(context).edit()
          .remove(KEY_CUSTOM_PROFILE_NAME)
          .remove(KEY_CUSTOM_PROFILE_SPEC)
          .apply()
        return migrated
      }
    }
    return emptyList()
  }

  fun setCustomProfiles(context: Context, profiles: List<CustomProfile>) {
    val arr = org.json.JSONArray()
    profiles.forEach { p ->
      arr.put(org.json.JSONObject().apply {
        put("name", p.name)
        put("targetMinutes", p.targetMinutes)
        put("saverMode", p.saverMode)
        put("pauseCharging", p.pauseCharging)
        put("pauseCallNav", p.pauseCallNav)
        put("pauseBt", p.pauseBt)
        put("dndOnSaver", p.dndOnSaver)
      })
    }
    prefs(context).edit().putString(KEY_CUSTOM_PROFILES_JSON, arr.toString()).apply()
    TrackerStateHolder.update { it.copy(customProfiles = profiles) }
  }

  fun saveNamedCustomProfile(context: Context, rawName: String) {
    val name = rawName.trim().ifEmpty { "Özel" }.take(24)
    val profile = CustomProfile(
      name = name,
      targetMinutes = getTargetMinutes(context),
      saverMode = getSaverMode(context),
      pauseCharging = isPauseWhileCharging(context),
      pauseCallNav = isPauseInCallOrNav(context),
      pauseBt = isPauseOnBluetoothAudio(context),
      dndOnSaver = isDndOnSaverEnabled(context)
    )
    val updated = getCustomProfiles(context).filterNot { it.name.equals(name, ignoreCase = true) } + profile
    setCustomProfiles(context, updated)
  }

  fun deleteCustomProfile(context: Context, name: String) {
    val updated = getCustomProfiles(context).filterNot { it.name.equals(name, ignoreCase = true) }
    setCustomProfiles(context, updated)
  }

  fun applyNamedCustomProfile(context: Context, profile: CustomProfile, knownTodaySeconds: Long? = null) {
    setTargetMinutes(context, profile.targetMinutes, knownTodaySeconds)
    setSaverMode(context, profile.saverMode)
    setPauseWhileCharging(context, profile.pauseCharging)
    setPauseInCallOrNav(context, profile.pauseCallNav)
    setPauseOnBluetoothAudio(context, profile.pauseBt)
    setDndOnSaverEnabled(context, profile.dndOnSaver)
  }

  // --- Wi-Fi Profile Rules ---
  fun isWifiRuleEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_WIFI_RULE_ENABLED, false)

  fun setWifiRuleEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_WIFI_RULE_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(wifiRuleEnabled = enabled) }
  }

  fun getWifiRules(context: Context): List<WifiProfileRule> {
    val raw = prefs(context).getString(KEY_WIFI_RULES_JSON, null) ?: return emptyList()
    return try {
      val arr = org.json.JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val ssid = o.optString("ssid", "").trim()
        if (ssid.isEmpty()) return@mapNotNull null
        WifiProfileRule(
          ssid = ssid,
          profileIndex = o.optInt("profileIndex", 0).coerceIn(0, 3),
          customProfileName = o.optString("customProfileName", "")
        )
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun setWifiRules(context: Context, rules: List<WifiProfileRule>) {
    val arr = org.json.JSONArray()
    rules.forEach { r ->
      arr.put(org.json.JSONObject().apply {
        put("ssid", r.ssid)
        put("profileIndex", r.profileIndex)
        put("customProfileName", r.customProfileName)
      })
    }
    prefs(context).edit().putString(KEY_WIFI_RULES_JSON, arr.toString()).apply()
    TrackerStateHolder.update { it.copy(wifiRules = rules) }
  }

  fun getLastAppliedWifiSsid(context: Context): String =
    prefs(context).getString(KEY_LAST_WIFI_SSID, "") ?: ""

  fun setLastAppliedWifiSsid(context: Context, ssid: String) {
    prefs(context).edit().putString(KEY_LAST_WIFI_SSID, ssid).apply()
  }

  // --- Scheduled Auto Backup ---
  fun isAutoBackupEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_AUTO_BACKUP_ENABLED, false)

  fun setAutoBackupEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_AUTO_BACKUP_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(autoBackupEnabled = enabled) }
  }

  fun getAutoBackupTreeUri(context: Context): String? =
    prefs(context).getString(KEY_AUTO_BACKUP_TREE_URI, null)

  fun setAutoBackupTreeUri(context: Context, uri: String?) {
    prefs(context).edit().putString(KEY_AUTO_BACKUP_TREE_URI, uri).apply()
    TrackerStateHolder.update { it.copy(autoBackupTreeUri = uri) }
  }

  fun getLastAutoBackupMs(context: Context): Long =
    prefs(context).getLong(KEY_LAST_AUTO_BACKUP_MS, 0L)

  fun markAutoBackupNow(context: Context) {
    val now = System.currentTimeMillis()
    prefs(context).edit().putLong(KEY_LAST_AUTO_BACKUP_MS, now).apply()
  }

  // --- Evening Summary ---
  fun isEveningSummaryEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_EVENING_SUMMARY_ENABLED, false)

  fun setEveningSummaryEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_EVENING_SUMMARY_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(eveningSummaryEnabled = enabled) }
  }

  fun getEveningSummaryHour(context: Context): Int =
    prefs(context).getInt(KEY_EVENING_SUMMARY_HOUR, 21).coerceIn(19, 23)

  fun setEveningSummaryHour(context: Context, hour: Int) {
    val clamped = hour.coerceIn(19, 23)
    prefs(context).edit().putInt(KEY_EVENING_SUMMARY_HOUR, clamped).apply()
    TrackerStateHolder.update { it.copy(eveningSummaryHour = clamped) }
  }

  fun wasEveningSummarySentToday(context: Context): Boolean =
    prefs(context).getString(KEY_EVENING_SUMMARY_DATE, "") == todayKey(context)

  fun markEveningSummarySentToday(context: Context) {
    prefs(context).edit().putString(KEY_EVENING_SUMMARY_DATE, todayKey(context)).apply()
  }

  // --- Morning Summary ---
  fun isMorningSummaryEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_MORNING_SUMMARY_ENABLED, false)

  fun setMorningSummaryEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_MORNING_SUMMARY_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(morningSummaryEnabled = enabled) }
  }

  fun wasMorningSummarySentToday(context: Context): Boolean =
    prefs(context).getString(KEY_MORNING_SUMMARY_DATE, "") == todayKey(context)

  fun markMorningSummarySentToday(context: Context) {
    prefs(context).edit().putString(KEY_MORNING_SUMMARY_DATE, todayKey(context)).apply()
  }

  // --- Charging Screen-On Tracking ---
  fun getChargingScreenSecondsToday(context: Context): Long {
    val p = prefs(context)
    return if (p.getString(KEY_CHARGING_SCREEN_DATE, "") == todayKey(context)) {
      p.getLong(KEY_CHARGING_SCREEN_SEC, 0L).coerceAtLeast(0L)
    } else 0L
  }

  fun recordChargingScreenTick(context: Context, isChargingAndInteractive: Boolean): Long {
    val p = prefs(context)
    val today = todayKey(context)
    val now = System.currentTimeMillis()
    val prevDate = p.getString(KEY_CHARGING_SCREEN_DATE, "")
    var currentSec = if (prevDate == today) p.getLong(KEY_CHARGING_SCREEN_SEC, 0L) else 0L
    val lastTick = p.getLong(KEY_CHARGING_LAST_TICK_MS, 0L)
    if (isChargingAndInteractive) {
      if (prevDate == today && lastTick > 0L) {
        val deltaSec = ((now - lastTick) / 1000L).coerceIn(0L, 300L)
        currentSec += deltaSec
      }
      p.edit()
        .putString(KEY_CHARGING_SCREEN_DATE, today)
        .putLong(KEY_CHARGING_SCREEN_SEC, currentSec)
        .putLong(KEY_CHARGING_LAST_TICK_MS, now)
        .apply()
    } else if (lastTick != 0L || prevDate != today) {
      p.edit()
        .putString(KEY_CHARGING_SCREEN_DATE, today)
        .putLong(KEY_CHARGING_SCREEN_SEC, currentSec)
        .putLong(KEY_CHARGING_LAST_TICK_MS, 0L)
        .apply()
    }
    return currentSec
  }

  // --- Custom Countdown Message ---
  fun getCustomCountdownMessage(context: Context): String =
    prefs(context).getString(KEY_CUSTOM_COUNTDOWN_MSG, "") ?: ""

  fun setCustomCountdownMessage(context: Context, msg: String) {
    val clean = msg.trim().take(80)
    prefs(context).edit().putString(KEY_CUSTOM_COUNTDOWN_MSG, clean).apply()
    TrackerStateHolder.update { it.copy(customCountdownMessage = clean) }
  }

  // --- Break / Lunch Pause Window ---
  fun isBreakWindowEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_BREAK_WINDOW_ENABLED, false)

  fun setBreakWindowEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_BREAK_WINDOW_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(breakWindowEnabled = enabled) }
  }

  fun getBreakStartHour(context: Context): Int =
    prefs(context).getInt(KEY_BREAK_START_HOUR, 12).coerceIn(0, 23)

  fun setBreakStartHour(context: Context, hour: Int) {
    val clamped = ((hour % 24) + 24) % 24
    prefs(context).edit().putInt(KEY_BREAK_START_HOUR, clamped).apply()
    TrackerStateHolder.update { it.copy(breakStartHour = clamped) }
  }

  fun getBreakEndHour(context: Context): Int =
    prefs(context).getInt(KEY_BREAK_END_HOUR, 13).coerceIn(0, 23)

  fun setBreakEndHour(context: Context, hour: Int) {
    val clamped = ((hour % 24) + 24) % 24
    prefs(context).edit().putInt(KEY_BREAK_END_HOUR, clamped).apply()
    TrackerStateHolder.update { it.copy(breakEndHour = clamped) }
  }

  // --- What's New ---
  fun getLastSeenVersionCode(context: Context): Int =
    prefs(context).getInt(KEY_LAST_SEEN_VERSION_CODE, 0)

  fun setLastSeenVersionCode(context: Context, versionCode: Int) {
    prefs(context).edit().putInt(KEY_LAST_SEEN_VERSION_CODE, versionCode).apply()
  }

  // --- Focus / Pomodoro Timer ---
  fun getPomodoroEndMs(context: Context): Long =
    prefs(context).getLong(KEY_POMODORO_END_MS, 0L)

  fun setPomodoroEndMs(context: Context, endMs: Long) {
    prefs(context).edit().putLong(KEY_POMODORO_END_MS, endMs).apply()
    TrackerStateHolder.update { it.copy(pomodoroEndMs = endMs) }
  }

  fun isPomodoroAutoSaverEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_POMODORO_AUTO_SAVER, false)

  fun setPomodoroAutoSaverEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_POMODORO_AUTO_SAVER, enabled).apply()
    TrackerStateHolder.update { it.copy(pomodoroAutoSaverEnabled = enabled) }
  }

  // --- Mini Widget ETA ---
  fun isMiniWidgetShowEta(context: Context): Boolean =
    prefs(context).getBoolean(KEY_MINI_WIDGET_SHOW_ETA, false)

  fun setMiniWidgetShowEta(context: Context, showEta: Boolean) {
    prefs(context).edit().putBoolean(KEY_MINI_WIDGET_SHOW_ETA, showEta).apply()
    TrackerStateHolder.update { it.copy(miniWidgetShowEta = showEta) }
  }

  // --- Battery Charge Guard ---
  fun isChargeGuardEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_CHARGE_GUARD_ENABLED, false)

  fun setChargeGuardEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_CHARGE_GUARD_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(chargeGuardEnabled = enabled) }
  }

  fun getChargeGuardPercent(context: Context): Int =
    prefs(context).getInt(KEY_CHARGE_GUARD_PCT, 85).coerceIn(75, 95)

  fun setChargeGuardPercent(context: Context, percent: Int) {
    val clamped = percent.coerceIn(75, 95)
    prefs(context).edit().putInt(KEY_CHARGE_GUARD_PCT, clamped).apply()
    TrackerStateHolder.update { it.copy(chargeGuardPercent = clamped) }
  }

  fun wasChargeGuardSent(context: Context): Boolean =
    prefs(context).getBoolean(KEY_CHARGE_GUARD_SENT, false)

  fun markChargeGuardSent(context: Context) {
    prefs(context).edit().putBoolean(KEY_CHARGE_GUARD_SENT, true).apply()
  }

  fun clearChargeGuardSent(context: Context) {
    if (wasChargeGuardSent(context)) {
      prefs(context).edit().putBoolean(KEY_CHARGE_GUARD_SENT, false).apply()
    }
  }

  fun wasLowBatteryNormalSent(context: Context): Boolean =
    prefs(context).getBoolean(KEY_LOW_BATT_NORMAL_SENT, false)

  fun markLowBatteryNormalSent(context: Context) {
    prefs(context).edit().putBoolean(KEY_LOW_BATT_NORMAL_SENT, true).apply()
  }

  fun wasLowBatteryUltraSent(context: Context): Boolean =
    prefs(context).getBoolean(KEY_LOW_BATT_ULTRA_SENT, false)

  fun markLowBatteryUltraSent(context: Context) {
    prefs(context).edit().putBoolean(KEY_LOW_BATT_ULTRA_SENT, true).apply()
  }

  fun clearLowBatteryTriggerSent(context: Context) {
    if (wasLowBatteryNormalSent(context) || wasLowBatteryUltraSent(context)) {
      prefs(context).edit()
        .putBoolean(KEY_LOW_BATT_NORMAL_SENT, false)
        .putBoolean(KEY_LOW_BATT_ULTRA_SENT, false)
        .apply()
    }
  }

  // --- Today-Only Bonus Extension ---
  fun getTodayBonusMinutes(context: Context): Int {
    val p = prefs(context)
    return if (p.getString(KEY_TODAY_BONUS_DATE, "") == todayKey(context)) {
      p.getInt(KEY_TODAY_BONUS_MIN, 0).coerceIn(0, 120)
    } else 0
  }

  fun addTodayBonusMinutes(context: Context, addMinutes: Int, knownTodaySeconds: Long? = null): Int {
    val next = (getTodayBonusMinutes(context) + addMinutes).coerceIn(0, 120)
    prefs(context).edit()
      .putString(KEY_TODAY_BONUS_DATE, todayKey(context))
      .putInt(KEY_TODAY_BONUS_MIN, next)
      .apply()
    autoRearmIfTargetRaised(context, knownTodaySeconds)
    TrackerStateHolder.update {
      it.copy(
        todayBonusMinutes = next,
        effectiveTargetMinutes = getEffectiveTargetMinutes(context)
      )
    }
    return next
  }

  fun getStoredStreakDays(context: Context): Int =
    prefs(context).getInt(KEY_STREAK_DAYS, 0).coerceAtLeast(0)

  fun reconcileStreakDays(context: Context, recentHistoryStreak: Int): Int {
    val p = prefs(context)
    val today = todayKey(context)
    val storedDate = p.getString(KEY_STREAK_DATE, "") ?: ""
    val storedDays = p.getInt(KEY_STREAK_DAYS, 0).coerceAtLeast(0)
    val monthKey = currentMonthKey()
    val usedFreezes = if (p.getString(KEY_STREAK_FREEZE_MONTH, "") == monthKey) {
      p.getInt(KEY_STREAK_FREEZE_USED, 0).coerceAtLeast(0)
    } else 0
    val remainingFreezes = (StreakRankHelper.MAX_FREEZES_PER_MONTH - usedFreezes).coerceAtLeast(0)
    val lastFreezeDate = p.getString(KEY_STREAK_FREEZE_LAST_DATE, "") ?: ""
    val result = StreakRankHelper.reconcileStreakWithFreeze(
      storedDate = storedDate,
      storedDays = storedDays,
      today = today,
      recentHistoryStreak = recentHistoryStreak,
      freezeEnabled = isStreakFreezeEnabled(context),
      freezesRemaining = remainingFreezes,
      lastFreezeDate = lastFreezeDate
    )
    val resolved = result.streakDays
    if (storedDate != today || storedDays != resolved || result.consumedFreeze) {
      val editor = p.edit()
        .putString(KEY_STREAK_DATE, today)
        .putInt(KEY_STREAK_DAYS, resolved)
      if (result.consumedFreeze) {
        editor
          .putString(KEY_STREAK_FREEZE_MONTH, monthKey)
          .putInt(KEY_STREAK_FREEZE_USED, usedFreezes + 1)
          .putString(KEY_STREAK_FREEZE_LAST_DATE, today)
        AppLogger.log(context, AppStrings.fromContext(context).streakFreezeSavedLog)
      }
      editor.apply()
      if (result.consumedFreeze) {
        TrackerStateHolder.update {
          it.copy(streakFreezesLeft = (remainingFreezes - 1).coerceAtLeast(0))
        }
      }
    }
    return resolved
  }

  /**
   * Returns newly reached rank level (>0) once when user crosses into a higher StreakRankTier.
   * Initializes baseline silently on first run for existing streaks or level 0 without spamming.
   */
  fun consumeNewRankCelebrationLevel(context: Context, streakDays: Int): Int? {
    val currentLevel = StreakRankHelper.currentTier(streakDays)?.level ?: 0
    val p = prefs(context)
    if (!p.contains(KEY_LAST_CELEBRATED_RANK_LEVEL)) {
      p.edit().putInt(KEY_LAST_CELEBRATED_RANK_LEVEL, currentLevel).apply()
      return null
    }
    val lastLevel = p.getInt(KEY_LAST_CELEBRATED_RANK_LEVEL, 0)
    return if (currentLevel > lastLevel && currentLevel > 0) {
      p.edit().putInt(KEY_LAST_CELEBRATED_RANK_LEVEL, currentLevel).apply()
      currentLevel
    } else null
  }

  fun dismissRankCelebration() {
    TrackerStateHolder.update { it.copy(pendingRankCelebrationLevel = null) }
  }

  fun isCalendarReminderEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_CALENDAR_REMINDER_ENABLED, false)

  fun setCalendarReminderEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_CALENDAR_REMINDER_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(calendarReminderEnabled = enabled) }
  }

  fun getCalendarReminderLeadMinutes(context: Context): Int =
    prefs(context).getInt(KEY_CALENDAR_REMINDER_LEAD_MIN, -1)

  fun setCalendarReminderLeadMinutes(context: Context, minutes: Int) {
    val valid = if (minutes in listOf(-1, 0, 5, 10, 15)) minutes else -1
    prefs(context).edit().putInt(KEY_CALENDAR_REMINDER_LEAD_MIN, valid).apply()
    TrackerStateHolder.update { it.copy(calendarReminderLeadMinutes = valid) }
  }

  fun getCalendarSelectedIds(context: Context): Set<String> =
    prefs(context).getStringSet(KEY_CALENDAR_SELECTED_IDS, emptySet())?.toSet() ?: emptySet()

  fun setCalendarSelectedIds(context: Context, ids: Set<String>) {
    prefs(context).edit().putStringSet(KEY_CALENDAR_SELECTED_IDS, ids.toSet()).apply()
    TrackerStateHolder.update { it.copy(calendarSelectedIds = ids.toSet()) }
  }

  fun isCalendarReminderSoundEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_CALENDAR_SOUND_ENABLED, true)

  fun setCalendarReminderSoundEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_CALENDAR_SOUND_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(calendarReminderSoundEnabled = enabled) }
  }

  fun isCalendarReminderVibrateEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_CALENDAR_VIBRATE_ENABLED, true)

  fun setCalendarReminderVibrateEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_CALENDAR_VIBRATE_ENABLED, enabled).apply()
    TrackerStateHolder.update { it.copy(calendarReminderVibrateEnabled = enabled) }
  }

  fun getDismissedCalendarKeys(context: Context, nowMs: Long = System.currentTimeMillis()): Set<String> {
    val raw = prefs(context).getStringSet(KEY_CALENDAR_DISMISSED_KEYS, emptySet()) ?: emptySet()
    val cutoff = nowMs - 48L * 3600_000L
    val valid = mutableSetOf<String>()
    val kept = mutableSetOf<String>()
    for (entry in raw) {
      val sep = entry.lastIndexOf('|')
      if (sep > 0) {
        val ts = entry.substring(sep + 1).toLongOrNull() ?: 0L
        if (ts >= cutoff) {
          valid.add(entry.substring(0, sep))
          kept.add(entry)
        }
      }
    }
    if (kept.size != raw.size) {
      prefs(context).edit().putStringSet(KEY_CALENDAR_DISMISSED_KEYS, kept).apply()
    }
    return valid
  }

  fun markCalendarReminderDismissed(context: Context, instanceKey: String, nowMs: Long = System.currentTimeMillis()) {
    if (instanceKey.isBlank()) return
    val raw = prefs(context).getStringSet(KEY_CALENDAR_DISMISSED_KEYS, emptySet()) ?: emptySet()
    val cutoff = nowMs - 48L * 3600_000L
    val updated = raw.filterTo(mutableSetOf()) { entry ->
      val sep = entry.lastIndexOf('|')
      val ts = if (sep > 0) entry.substring(sep + 1).toLongOrNull() ?: 0L else 0L
      ts >= cutoff && !entry.startsWith("$instanceKey|")
    }
    updated.add("$instanceKey|$nowMs")
    prefs(context).edit().putStringSet(KEY_CALENDAR_DISMISSED_KEYS, updated).apply()
  }

  fun getFiredCalendarTriggerKeys(context: Context, nowMs: Long = System.currentTimeMillis()): Set<String> {
    val raw = prefs(context).getStringSet(KEY_CALENDAR_FIRED_TRIGGERS, emptySet()) ?: emptySet()
    val cutoff = nowMs - 15L * 60_000L
    val valid = mutableSetOf<String>()
    val kept = mutableSetOf<String>()
    for (entry in raw) {
      val sep = entry.lastIndexOf('|')
      if (sep > 0) {
        val ts = entry.substring(sep + 1).toLongOrNull() ?: 0L
        if (ts >= cutoff) {
          valid.add(entry.substring(0, sep))
          kept.add(entry)
        }
      }
    }
    if (kept.size != raw.size) {
      prefs(context).edit().putStringSet(KEY_CALENDAR_FIRED_TRIGGERS, kept).apply()
    }
    return valid
  }

  fun markCalendarReminderFired(
    context: Context,
    instanceKey: String,
    triggerAtMs: Long,
    nowMs: Long = System.currentTimeMillis()
  ) {
    if (instanceKey.isBlank()) return
    val triggerKey = "$instanceKey|$triggerAtMs"
    val raw = prefs(context).getStringSet(KEY_CALENDAR_FIRED_TRIGGERS, emptySet()) ?: emptySet()
    val cutoff = nowMs - 15L * 60_000L
    val updated = raw.filterTo(mutableSetOf()) { entry ->
      val sep = entry.lastIndexOf('|')
      val ts = if (sep > 0) entry.substring(sep + 1).toLongOrNull() ?: 0L else 0L
      ts >= cutoff && !entry.startsWith("$triggerKey|")
    }
    updated.add("$triggerKey|$nowMs")
    prefs(context).edit().putStringSet(KEY_CALENDAR_FIRED_TRIGGERS, updated).apply()
  }

  fun saveSnoozedCalendarReminder(context: Context, reminder: ScheduledCalendarReminder) {
    val encoded = listOf(
      reminder.eventId.toString(),
      reminder.instanceKey.replace("\n", " ").replace("\t", " "),
      reminder.title.replace("\n", " ").replace("\t", " "),
      reminder.location.replace("\n", " ").replace("\t", " "),
      reminder.calendarName.replace("\n", " ").replace("\t", " "),
      reminder.calendarColor.toString(),
      reminder.eventStartMs.toString(),
      reminder.triggerAtMs.toString()
    ).joinToString("\t")
    prefs(context).edit().putString(KEY_CALENDAR_SNOOZE_DATA, encoded).apply()
  }

  fun getSnoozedCalendarReminder(context: Context): ScheduledCalendarReminder? {
    val raw = prefs(context).getString(KEY_CALENDAR_SNOOZE_DATA, null) ?: return null
    val parts = raw.split("\t")
    if (parts.size < 8) return null
    val eventId = parts[0].toLongOrNull() ?: return null
    val instanceKey = parts[1]
    val title = parts[2]
    val location = parts[3]
    val calendarName = parts[4]
    val calendarColor = parts[5].toIntOrNull() ?: 0xFF3B82F6.toInt()
    val eventStartMs = parts[6].toLongOrNull() ?: return null
    val triggerAtMs = parts[7].toLongOrNull() ?: return null
    return ScheduledCalendarReminder(
      eventId = eventId,
      instanceKey = instanceKey,
      title = title,
      location = location,
      calendarName = calendarName,
      calendarColor = calendarColor,
      eventStartMs = eventStartMs,
      triggerAtMs = triggerAtMs,
      isSnoozed = true
    )
  }

  fun clearSnoozedCalendarReminder(context: Context) {
    prefs(context).edit().remove(KEY_CALENDAR_SNOOZE_DATA).apply()
  }
}
