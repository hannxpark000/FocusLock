package com.hann.autoultrasaver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.hann.autoultrasaver.BackgroundWork.runAsync
import java.util.Calendar

object MonitorScheduler {
  private const val MONITOR_REQ_CODE = 3001
  private const val DELAYED_TRIGGER_REQ_CODE = 3002
  private const val NIGHT_IDLE_REQ_CODE = 3003
  private const val POMODORO_REQ_CODE = 3004
  private const val VACATION_EXPIRE_REQ_CODE = 3005
  private const val EMERGENCY_BREATHER_REQ_CODE = 3013
  private const val EXTRA_FORCE_ULTRA = "force_ultra"
  const val EXTRA_MARK_DAILY_TRIGGER = "mark_daily_trigger"
  const val OEM_DRIFT_THRESHOLD_MS = 15 * 60_000L
  const val IDLE_HEARTBEAT_DELAY_MS = 15 * 60_000L
  const val EXACT_POLL_THRESHOLD_MS = 120_000L

  fun shouldUseExactMonitorAlarm(delayMs: Long): Boolean = delayMs <= EXACT_POLL_THRESHOLD_MS

  fun shouldKeepIdleHeartbeat(
    isInteractive: Boolean,
    hasAccessibilityScreenReceiver: Boolean,
    autoMonitorEnabled: Boolean,
    isVacation: Boolean
  ): Boolean {
    // Always keep a non-wakeup RTC watchdog while screen is off so OEM LockScreenClean killing
    // a bound AccessibilityService during sleep can never permanently terminate monitoring.
    return !isInteractive && autoMonitorEnabled && !isVacation
  }

  fun shouldContinueMonitoringAfterDailyTrigger(
    needsLowBattNormal: Boolean,
    needsLowBattUltra: Boolean,
    tempThresholdEnabled: Boolean,
    needsChargeGuard: Boolean,
    unlockBudgetPending: Boolean,
    dailyQuestPending: Boolean,
    needsA11yWatchdog: Boolean
  ): Boolean {
    return needsLowBattNormal ||
      needsLowBattUltra ||
      tempThresholdEnabled ||
      needsChargeGuard ||
      unlockBudgetPending ||
      dailyQuestPending ||
      needsA11yWatchdog
  }

  fun computeAlarmDriftMs(scheduledAtMs: Long, actualAtMs: Long): Long {
    if (scheduledAtMs <= 0L || actualAtMs <= scheduledAtMs) return 0L
    return actualAtMs - scheduledAtMs
  }

  /**
   * Adaptive polling interval to minimize background battery drain:
   * - > 15 min remaining: 5 min (or 3 min if temp trigger is enabled)
   * - 5–15 min remaining: 2 min
   * - <= 5 min remaining: 1 min
   */
  fun computeNextCheckDelayMs(remainingSeconds: Long, isTempTriggerEnabled: Boolean): Long {
    return when {
      remainingSeconds > 900L -> if (isTempTriggerEnabled) 180_000L else 300_000L
      remainingSeconds > 300L -> 120_000L
      else -> 60_000L
    }
  }

  fun scheduleNextCheck(context: Context, delayMs: Long = 300_000L) {
    if (!SaverPrefs.isAutoMonitorEnabled(context) || SaverPrefs.isVacationMode(context)) return
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (!pm.isInteractive) {
      scheduleScreenOffWatchdog(context)
      return
    }

    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      MONITOR_REQ_CODE,
      Intent(context, MonitorReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val triggerAt = System.currentTimeMillis() + delayMs
    SaverPrefs.setScheduledCheckAtMs(context, triggerAt)
    // Use exact alarm when close to/at limit so OEM Doze batching does not delay enforcement
    if (shouldUseExactMonitorAlarm(delayMs)) {
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
          am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
          am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
        return
      } catch (_: SecurityException) {
      }
    }
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
  }

  /**
   * Schedules a battery-free non-wakeup [AlarmManager.RTC] watchdog while the screen is off.
   * It never wakes the CPU during sleep; if HyperOS LockScreenClean kills the process overnight,
   * Android delivers this alarm as soon as the device wakes up and revives monitoring + A11y.
   */
  fun scheduleScreenOffWatchdog(context: Context) {
    if (!SaverPrefs.isAutoMonitorEnabled(context) || SaverPrefs.isVacationMode(context)) {
      cancelChecks(context)
      return
    }
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      MONITOR_REQ_CODE,
      Intent(context, MonitorReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val triggerAt = System.currentTimeMillis() + IDLE_HEARTBEAT_DELAY_MS
    SaverPrefs.setScheduledCheckAtMs(context, 0L)
    am.set(AlarmManager.RTC, triggerAt, pi)
  }

  fun cancelChecks(context: Context) {
    SaverPrefs.setScheduledCheckAtMs(context, 0L)
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      MONITOR_REQ_CODE,
      Intent(context, MonitorReceiver::class.java),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) am.cancel(pi)
  }

  fun scheduleDelayedTrigger(
    context: Context,
    delayMs: Long = 10_000L,
    forceUltra: Boolean = false,
    markDailyTrigger: Boolean = true
  ) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, DelayedTriggerReceiver::class.java).apply {
      putExtra(EXTRA_FORCE_ULTRA, forceUltra)
      putExtra(EXTRA_MARK_DAILY_TRIGGER, markDailyTrigger)
    }
    val pi = PendingIntent.getBroadcast(
      context,
      DELAYED_TRIGGER_REQ_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val triggerAt = System.currentTimeMillis() + delayMs
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      } else {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      }
    } catch (_: SecurityException) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
    }
  }

  fun cancelDelayedTrigger(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      DELAYED_TRIGGER_REQ_CODE,
      Intent(context, DelayedTriggerReceiver::class.java),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) am.cancel(pi)
  }

  fun scheduleNightIdleCheck(context: Context) {
    if (!SaverPrefs.isNightIdleEnabled(context) || SaverPrefs.isVacationMode(context)) return
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    if (!SmartConditions.isWithinNightIdleWindow(hour, SaverPrefs.getNightIdleStartHour(context))) return
    val delayMs = SaverPrefs.getNightIdleDelayMinutes(context) * 60_000L
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      NIGHT_IDLE_REQ_CODE,
      Intent(context, NightIdleReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delayMs, pi)
  }

  fun cancelNightIdleCheck(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      NIGHT_IDLE_REQ_CODE,
      Intent(context, NightIdleReceiver::class.java),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) am.cancel(pi)
  }

  fun startPomodoro(context: Context, minutes: Int) {
    val endMs = System.currentTimeMillis() + minutes * 60_000L
    SaverPrefs.setPomodoroDurationMinutes(context, minutes)
    if (SaverPrefs.isPomodoroAutoDndEnabled(context) &&
      UltraSaverAccessibilityService.hasDndAccess(context) &&
      SaverPrefs.getPomodoroPrevDndFilter(context) < 0
    ) {
      val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
      val prev = nm?.currentInterruptionFilter ?: android.app.NotificationManager.INTERRUPTION_FILTER_ALL
      SaverPrefs.setPomodoroPrevDndFilter(context, prev)
      UltraSaverAccessibilityService.setDndEnabled(context, true)
    }
    SaverPrefs.setPomodoroEndMs(context, endMs)
    schedulePomodoroAlarm(context, endMs)
  }

  fun reschedulePomodoroIfActive(context: Context) {
    val endMs = SaverPrefs.getPomodoroEndMs(context)
    if (endMs > System.currentTimeMillis()) {
      schedulePomodoroAlarm(context, endMs)
    } else if (endMs > 0L) {
      SaverPrefs.setPomodoroEndMs(context, 0L)
    }
  }

  private fun schedulePomodoroAlarm(context: Context, endMs: Long) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      POMODORO_REQ_CODE,
      Intent(context, PomodoroReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMs, pi)
      } else {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMs, pi)
      }
    } catch (_: SecurityException) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMs, pi)
    }
  }

  fun restorePomodoroDndIfNeeded(context: Context) {
    val prev = SaverPrefs.getPomodoroPrevDndFilter(context)
    if (prev >= 0 && UltraSaverAccessibilityService.hasDndAccess(context)) {
      try {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
        nm?.setInterruptionFilter(prev)
      } catch (_: Exception) {
      }
    }
    SaverPrefs.setPomodoroPrevDndFilter(context, -1)
  }

  fun cancelPomodoro(context: Context) {
    SaverPrefs.setPomodoroEndMs(context, 0L)
    restorePomodoroDndIfNeeded(context)
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      POMODORO_REQ_CODE,
      Intent(context, PomodoroReceiver::class.java),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) am.cancel(pi)
  }

  fun scheduleVacationExpiry(context: Context, untilMs: Long) {
    SaverPrefs.setVacationUntilMs(context, untilMs)
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      VACATION_EXPIRE_REQ_CODE,
      Intent(context, VacationExpireReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, untilMs, pi)
      } else {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, untilMs, pi)
      }
    } catch (_: SecurityException) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, untilMs, pi)
    }
  }

  fun cancelVacationExpiry(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      VACATION_EXPIRE_REQ_CODE,
      Intent(context, VacationExpireReceiver::class.java),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) am.cancel(pi)
  }

  fun rescheduleVacationExpiryIfActive(context: Context) {
    if (!SaverPrefs.isVacationMode(context)) return
    val untilMs = SaverPrefs.getVacationUntilMs(context)
    if (untilMs <= 0L) return
    if (untilMs > System.currentTimeMillis()) {
      scheduleVacationExpiry(context, untilMs)
    } else {
      SaverPrefs.setVacationMode(context, false)
    }
  }

  // 2.5 Emergency 5-Minute Breather
  fun startEmergencyBreather(context: Context, durationMinutes: Int = 5) {
    val appCtx = context.applicationContext
    val endMs = System.currentTimeMillis() + durationMinutes.coerceIn(1, 15) * 60_000L
    if (SaverPrefs.getEmergencyBreatherEndMs(appCtx) <= System.currentTimeMillis()) {
      val prevLock = SaverPrefs.getFocusLockMode(appCtx)
      // Strict Lock (3) must never be downgraded to 0 via Emergency Breather (only DND pauses)
      if (prevLock != 0 && prevLock != 3) {
        SaverPrefs.setEmergencyBreatherPrevLockMode(appCtx, prevLock)
        SaverPrefs.setFocusLockMode(appCtx, 0)
      } else {
        SaverPrefs.setEmergencyBreatherPrevLockMode(appCtx, -1)
      }
      if (UltraSaverAccessibilityService.hasDndAccess(appCtx)) {
        try {
          val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
          val prevDnd = nm?.currentInterruptionFilter ?: android.app.NotificationManager.INTERRUPTION_FILTER_ALL
          SaverPrefs.setEmergencyBreatherPrevDndFilter(appCtx, prevDnd)
          if (prevDnd != android.app.NotificationManager.INTERRUPTION_FILTER_ALL) {
            UltraSaverAccessibilityService.setDndEnabled(appCtx, false)
          }
        } catch (_: Exception) {
          SaverPrefs.setEmergencyBreatherPrevDndFilter(appCtx, -1)
        }
      } else {
        SaverPrefs.setEmergencyBreatherPrevDndFilter(appCtx, -1)
      }
    }
    SaverPrefs.setEmergencyBreatherEndMs(appCtx, endMs)
    val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    scheduleEmergencyBreatherAlarm(appCtx, am, endMs)
    AppLogger.log(appCtx, "Acil 5 dk nefes molası başlatıldı")
  }

  private fun scheduleEmergencyBreatherAlarm(context: Context, am: AlarmManager, endMs: Long) {
    val pi = PendingIntent.getBroadcast(
      context,
      EMERGENCY_BREATHER_REQ_CODE,
      Intent(context, EmergencyBreatherReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMs, pi)
      } else {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMs, pi)
      }
    } catch (_: SecurityException) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMs, pi)
    }
  }

  fun rescheduleEmergencyBreatherIfActive(context: Context) {
    val appCtx = context.applicationContext
    val endMs = SaverPrefs.getEmergencyBreatherEndMs(appCtx)
    if (endMs <= 0L) return
    if (endMs > System.currentTimeMillis()) {
      val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
      scheduleEmergencyBreatherAlarm(appCtx, am, endMs)
    } else {
      restoreEmergencyBreatherIfNeeded(appCtx, force = true)
    }
  }

  fun restoreEmergencyBreatherIfNeeded(context: Context, force: Boolean = false) {
    val appCtx = context.applicationContext
    val endMs = SaverPrefs.getEmergencyBreatherEndMs(appCtx)
    if (endMs <= 0L) return
    if (!force && System.currentTimeMillis() < endMs) return

    val prevLock = SaverPrefs.getEmergencyBreatherPrevLockMode(appCtx)
    if (prevLock >= 0) {
      SaverPrefs.setFocusLockMode(appCtx, prevLock)
    }
    SaverPrefs.setEmergencyBreatherPrevLockMode(appCtx, -1)

    val prevDnd = SaverPrefs.getEmergencyBreatherPrevDndFilter(appCtx)
    if (prevDnd >= 0 && UltraSaverAccessibilityService.hasDndAccess(appCtx)) {
      try {
        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
        nm?.setInterruptionFilter(prevDnd)
      } catch (_: Exception) {
      }
    }
    SaverPrefs.setEmergencyBreatherPrevDndFilter(appCtx, -1)
    SaverPrefs.setEmergencyBreatherEndMs(appCtx, 0L)
    val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      appCtx,
      EMERGENCY_BREATHER_REQ_CODE,
      Intent(appCtx, EmergencyBreatherReceiver::class.java),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) am.cancel(pi)
    AppLogger.log(appCtx, "Acil nefes molası sona erdi, kilit/DND geri yüklendi")
  }

  fun evaluateAndScheduleNext(context: Context) {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (!pm.isInteractive) {
      if (shouldKeepIdleHeartbeat(
          isInteractive = false,
          hasAccessibilityScreenReceiver = UltraSaverAccessibilityService.instance != null,
          autoMonitorEnabled = SaverPrefs.isAutoMonitorEnabled(context),
          isVacation = SaverPrefs.isVacationMode(context)
        )
      ) {
        scheduleScreenOffWatchdog(context)
      } else {
        cancelChecks(context)
      }
      return
    }
    val remainingSec = evaluateNow(context)
    if (!SaverPrefs.isAutoMonitorEnabled(context) || SaverPrefs.isVacationMode(context)) {
      cancelChecks(context)
      return
    }
    val now = System.currentTimeMillis()
    val snoozedUntil = SaverPrefs.getSnoozedUntilMs(context)
    if (snoozedUntil > now) {
      val wakeDelay = (snoozedUntil - now).coerceIn(5_000L, 1_800_000L)
      scheduleNextCheck(context, wakeDelay)
      return
    }
    if (remainingSec == Long.MAX_VALUE && SaverPrefs.wasTriggeredToday(context)) {
      val needsChargeGuard = SaverPrefs.isChargeGuardEnabled(context) &&
        !SaverPrefs.wasChargeGuardSent(context) &&
        SmartConditions.readBatterySnapshot(context).isCharging
      val needsLowBattNormal = SaverPrefs.isLowBatteryNormalEnabled(context) && !SaverPrefs.wasLowBatteryNormalSent(context)
      val needsLowBattUltra = SaverPrefs.isLowBatteryUltraEnabled(context) && !SaverPrefs.wasLowBatteryUltraSent(context)
      val unlockActionMode = SaverPrefs.getUnlockBudgetAction(context)
      val unlockBudgetPending = SaverPrefs.isUnlockBudgetEnabled(context) && (
        !SaverPrefs.wasUnlock100AlertSentToday(context) ||
          (unlockActionMode != SaverPrefs.UNLOCK_ACTION_NOTIFY_ONLY &&
            !SaverPrefs.wasUnlockStrictActionExecutedToday(context, unlockActionMode))
        )
      val dailyQuestPending = !SaverPrefs.isDailyQuestCompletedToday(context)
      val needsA11yWatchdog = MindfulPauseHelper.isEffectivelyEnabled(
        mindfulPauseEnabled = SaverPrefs.isMindfulPauseEnabled(context),
        strictUnlockOverrideActive = SaverPrefs.isUnlockStrictMindfulActiveToday(context)
      ) || !UltraSaverAccessibilityService.isServiceEnabled(context)
      if (shouldContinueMonitoringAfterDailyTrigger(
          needsLowBattNormal = needsLowBattNormal,
          needsLowBattUltra = needsLowBattUltra,
          tempThresholdEnabled = SaverPrefs.isTempThresholdEnabled(context),
          needsChargeGuard = needsChargeGuard,
          unlockBudgetPending = unlockBudgetPending,
          dailyQuestPending = dailyQuestPending,
          needsA11yWatchdog = needsA11yWatchdog
        )
      ) {
        scheduleNextCheck(context, 300_000L)
      } else {
        cancelChecks(context)
      }
      return
    }
    val nextDelay = computeNextCheckDelayMs(
      remainingSeconds = remainingSec,
      isTempTriggerEnabled = SaverPrefs.isTempThresholdEnabled(context)
    )
    scheduleNextCheck(context, nextDelay)
  }

  /** Returns remaining seconds to target (or Long.MAX_VALUE if inactive/already triggered). */
  fun evaluateNow(context: Context): Long {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (!pm.isInteractive) return Long.MAX_VALUE

    if (SaverPrefs.isPendingMidnightDisable(context)) {
      val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
      if (km?.isKeyguardLocked != true) {
        SaverPrefs.setPendingMidnightDisable(context, false)
        if (OemBatterySaver.isUltraSaverActive(context)) {
          UltraSaverAccessibilityService.disableUltraBatterySaver(context)
        } else if (UltraSaverAccessibilityService.isNormalBatterySaverActive(context)) {
          UltraSaverAccessibilityService.setNormalBatterySaver(context, false)
        }
      }
    }

    SmartConditions.applyWifiProfileRuleIfNeeded(context)
    SmartConditions.applyNetworkProfileRuleIfNeeded(context)
    restoreEmergencyBreatherIfNeeded(context)

    val saverMode = SaverPrefs.getSaverMode(context)
    val lowBattUltraEnabled = SaverPrefs.isLowBatteryUltraEnabled(context)
    val mindfulNeedsA11y = MindfulPauseHelper.isEffectivelyEnabled(
      mindfulPauseEnabled = SaverPrefs.isMindfulPauseEnabled(context),
      strictUnlockOverrideActive = SaverPrefs.isUnlockStrictMindfulActiveToday(context)
    )
    val accessibilityOk = if (saverMode == 0 || saverMode == 2 || lowBattUltraEnabled || mindfulNeedsA11y) {
      UltraSaverAccessibilityService.ensureAccessibilityEnabled(context)
    } else {
      UltraSaverAccessibilityService.isServiceEnabled(context)
    }
    val hasAccess = UsageStatsHelper.hasUsageAccess(context)
    val targetMin = SaverPrefs.getEffectiveTargetMinutes(context)
    val targetSec = targetMin * 60L
    val snapshot = if (hasAccess) UsageStatsHelper.getTodaySnapshot(context) else TodaySnapshot(0L, null)
    val todaySec = snapshot.totalSeconds
    val triggeredToday = SaverPrefs.wasTriggeredToday(context)
    val nowMs = System.currentTimeMillis()
    val snoozedUntil = SaverPrefs.getSnoozedUntilMs(context)
    val isSnoozed = snoozedUntil > nowMs
    val battery = SmartConditions.readBatterySnapshot(context)
    val chargingSec = SaverPrefs.recordChargingScreenTick(context, battery.isCharging && pm.isInteractive)
    val blockReason = SmartConditions.getBlockingReason(
      context = context,
      knownForegroundPkg = snapshot.foregroundPackage,
      batterySnapshot = battery
    )
    val nextContinuousSec = SmartConditions.computeContinuousSessionSeconds(
      prevSec = SaverPrefs.getContinuousSessionSeconds(context),
      lastCheckMs = SaverPrefs.getContinuousSessionLastCheckMs(context),
      nowMs = nowMs,
      isInteractive = pm.isInteractive,
      isBlocked = blockReason != null || SaverPrefs.isVacationMode(context) || isSnoozed || triggeredToday
    )
    SaverPrefs.setContinuousSessionState(context, nextContinuousSec, nowMs)

    TrackerStateHolder.update {
      it.copy(
        hasUsageAccess = hasAccess,
        isAccessibilityEnabled = accessibilityOk,
        hasSecureSettings = UltraSaverAccessibilityService.hasSecureSettingsPermission(context),
        elapsedSeconds = todaySec,
        effectiveTargetMinutes = targetMin,
        triggeredToday = triggeredToday,
        snoozedUntilMs = snoozedUntil,
        blockReason = blockReason,
        chargingScreenSecondsToday = chargingSec,
        unlockCountToday = snapshot.unlockCount,
        isChargingNow = battery.isCharging
      )
    }
    UltraSaverWidgetProvider.updateAll(context, knownTodaySeconds = todaySec)

    if (!SaverPrefs.isAutoMonitorEnabled(context) || !hasAccess) {
      return Long.MAX_VALUE
    }

    val charging = battery.isCharging
    val batteryPct = battery.percent
    val wasCharging = SaverPrefs.wasChargingLastTick(context)
    if (wasCharging != charging) {
      SaverPrefs.setWasChargingLastTick(context, charging)
    }

    // 1.5 Unplug Dynamic Battery Budget
    if (SaverPrefs.isUnplugBudgetPromptEnabled(context) &&
      SmartConditions.shouldSuggestUnplugBudget(wasCharging, charging, batteryPct, 70) &&
      !SaverPrefs.wasUnplugBudgetSentToday(context)
    ) {
      SaverPrefs.markUnplugBudgetSentToday(context)
      SaverPrefs.setUnplugBudgetBannerPct(context, batteryPct)
      NotificationHelper.showUnplugBudgetSuggestion(context, batteryPct)
      AppLogger.log(context, "Şarjdan çekildi (%$batteryPct < %70): Pil bütçesi önerisi gönderildi")
    } else if (charging && SaverPrefs.getUnplugBudgetBannerPct(context) > 0) {
      SaverPrefs.setUnplugBudgetBannerPct(context, 0)
    }

    val chargingOverheatActive = SmartConditions.shouldTriggerChargingOverheat(
      isCharging = charging,
      isTempEnabled = SaverPrefs.isTempThresholdEnabled(context),
      tempCelsius = battery.tempCelsius,
      thresholdCelsius = SaverPrefs.getTempThresholdCelsius(context),
      overheatGuardEnabled = SaverPrefs.isChargingOverheatGuardEnabled(context)
    )
    // 1.1 Charging Overheat Guard (fires even when pauseWhileCharging is active)
    if (chargingOverheatActive) {
      val lastAlert = SaverPrefs.getLastChargingOverheatAlertMs(context)
      if (nowMs - lastAlert >= 15 * 60_000L) {
        SaverPrefs.markChargingOverheatAlertNow(context)
        val tempInt = battery.tempCelsius.toInt()
        NotificationHelper.showChargingOverheatAlert(context, tempInt)
        if (!UltraSaverAccessibilityService.isNormalBatterySaverActive(context) &&
          !OemBatterySaver.isUltraSaverActive(context)
        ) {
          UltraSaverAccessibilityService.setNormalBatterySaver(context, true)
        }
        AppLogger.log(context, "Şarjda aşırı ısınma koruması tetiklendi (${tempInt}°C)")
      }
    }

    // 2.3 Unlock Budget 80% / 100% notification + configurable strict enforcement action
    if (SaverPrefs.isUnlockBudgetEnabled(context) && snapshot.unlockCount > 0) {
      val status = SmartConditions.evaluateUnlockBudget(
        snapshot.unlockCount,
        SaverPrefs.getUnlockBudgetLimit(context)
      )
      val actionMode = SaverPrefs.getUnlockBudgetAction(context)
      if (status.is100Reached) {
        if (!SaverPrefs.wasUnlock100AlertSentToday(context)) {
          SaverPrefs.markUnlock100AlertSentToday(context)
          NotificationHelper.showUnlockBudgetAlert(context, status.unlockCount, status.limit, isOver = true)
        }
        val strictAction = SmartConditions.resolveUnlockBudgetAction(
          enabled = true,
          status = status,
          actionMode = actionMode,
          alreadyTriggeredToday = SaverPrefs.wasUnlockStrictActionExecutedToday(context, actionMode),
          isVacation = SaverPrefs.isVacationMode(context)
        )
        when (strictAction) {
          SaverPrefs.UNLOCK_ACTION_NORMAL_SAVER -> {
            val alreadyOn = UltraSaverAccessibilityService.isNormalBatterySaverActive(context) ||
              OemBatterySaver.isUltraSaverActive(context)
            val ok = alreadyOn || UltraSaverAccessibilityService.setNormalBatterySaver(context, true)
            if (ok) {
              SaverPrefs.markUnlockStrictActionExecutedToday(context, strictAction)
              AppLogger.log(context, "Kilit bütçesi aşıldı (${status.unlockCount}/${status.limit}): Normal Tasarruf açıldı")
            } else {
              AppLogger.log(context, "Kilit bütçesi aşıldı (${status.unlockCount}/${status.limit}): Normal Tasarruf açılamadı (izin eksik)")
            }
          }
          SaverPrefs.UNLOCK_ACTION_ULTRA_SAVER -> {
            if (OemBatterySaver.isUltraSaverActive(context)) {
              SaverPrefs.markUnlockStrictActionExecutedToday(context, strictAction)
            } else if (blockReason == null) {
              SaverPrefs.markUnlockStrictActionExecutedToday(context, strictAction)
              val s = AppStrings.fromContext(context)
              AppLogger.log(context, "Kilit bütçesi aşıldı (${status.unlockCount}/${status.limit}): Ultra Mod tetikleniyor")
              launchCountdownOrFallback(
                context = context,
                forceUltra = true,
                reason = s.countdownReasonUnlockBudgetFmt(status.unlockCount, status.limit),
                markDailyTrigger = false
              )
            }
          }
          SaverPrefs.UNLOCK_ACTION_STRICT_MINDFUL -> {
            SaverPrefs.markUnlockStrictMindfulActiveToday(context)
            SaverPrefs.markUnlockStrictActionExecutedToday(context, strictAction)
            MindfulPauseHelper.clearGracePeriods(context)
            UltraSaverAccessibilityService.ensureAccessibilityEnabled(context, forceRebindIfListed = true)
            UltraSaverAccessibilityService.refreshServiceInfo(context)
            AppLogger.log(context, "Kilit bütçesi aşıldı (${status.unlockCount}/${status.limit}): Sıkı Mindful Pause etkin")
          }
        }
      } else if (status.is80Reached && !SaverPrefs.wasUnlock80AlertSentToday(context)) {
        SaverPrefs.markUnlock80AlertSentToday(context)
        NotificationHelper.showUnlockBudgetAlert(context, status.unlockCount, status.limit, isOver = false)
      }
    }

    // 4.1 Evaluate Daily Micro-Quest in background too so Paw Points are awarded reliably
    evaluateAndRewardDailyQuestIfNeeded(
      context = context,
      unlockCount = snapshot.unlockCount,
      elapsedSeconds = todaySec,
      targetMinutes = targetMin,
      hasUsageAccess = hasAccess
    )

    if (!charging) {
      SaverPrefs.clearChargeGuardSent(context)
    } else {
      SaverPrefs.clearLowBatteryTriggerSent(context)
      if (SaverPrefs.isChargeGuardEnabled(context) &&
        batteryPct >= SaverPrefs.getChargeGuardPercent(context) &&
        !SaverPrefs.wasChargeGuardSent(context)
      ) {
        NotificationHelper.showChargeGuardAlert(context, batteryPct)
        SaverPrefs.markChargeGuardSent(context)
        AppLogger.log(context, "Şarj koruma uyarısı gönderildi (%$batteryPct)")
      }
    }

    if (SaverPrefs.isAutoDisableNormalOnCharge(context) &&
      charging &&
      !chargingOverheatActive &&
      UltraSaverAccessibilityService.isNormalBatterySaverActive(context) &&
      !OemBatterySaver.isUltraSaverActive(context)
    ) {
      UltraSaverAccessibilityService.setNormalBatterySaver(context, false)
    }

    if (!charging && !SaverPrefs.isVacationMode(context) && !isSnoozed) {
      if (lowBattUltraEnabled &&
        batteryPct <= SaverPrefs.getLowBatteryUltraPercent(context) &&
        !SaverPrefs.wasLowBatteryUltraSent(context) &&
        !OemBatterySaver.isUltraSaverActive(context) &&
        accessibilityOk &&
        blockReason == null
      ) {
        SaverPrefs.markLowBatteryUltraSent(context)
        val s = AppStrings.fromContext(context)
        launchCountdownOrFallback(
          context = context,
          forceUltra = true,
          reason = s.countdownReasonBatteryFmt(batteryPct),
          markDailyTrigger = false
        )
        return 60L
      }

      if (SaverPrefs.isLowBatteryNormalEnabled(context) &&
        batteryPct <= SaverPrefs.getLowBatteryNormalPercent(context) &&
        !SaverPrefs.wasLowBatteryNormalSent(context) &&
        !OemBatterySaver.isUltraSaverActive(context) &&
        !UltraSaverAccessibilityService.isNormalBatterySaverActive(context)
      ) {
        SaverPrefs.markLowBatteryNormalSent(context)
        UltraSaverAccessibilityService.setNormalBatterySaver(context, true)
      }
    }

    val needsAccessibility = saverMode == 0 || saverMode == 2
    if (triggeredToday || isSnoozed) {
      return Long.MAX_VALUE
    }
    if (needsAccessibility && !accessibilityOk) {
      // Fallback: if daily target is already reached and we have WRITE_SECURE_SETTINGS,
      // activate Normal Battery Saver rather than leaving the user completely unprotected.
      val highTempFallback = SmartConditions.isHighTemperatureTrigger(context, battery)
      if ((todaySec >= targetSec || highTempFallback) &&
        blockReason == null &&
        UltraSaverAccessibilityService.hasSecureSettingsPermission(context)
      ) {
        if (UltraSaverAccessibilityService.setNormalBatterySaver(context, true)) {
          SaverPrefs.markTriggeredToday(context)
          AppLogger.log(context, "Ultra erişilebilirlik bağlı değil — Normal Tasarruf yedek olarak açıldı")
          UltraSaverWidgetProvider.updateAll(context, knownTodaySeconds = todaySec)
          return 60L
        }
      }
      return (targetSec - todaySec).coerceAtLeast(60L)
    }

    // Check per-app daily quota (with 80% early soft warning) for the active foreground app
    val fgPkg = snapshot.foregroundPackage
    val appLimitMin = if (fgPkg != null) SaverPrefs.getAppLimits(context)[fgPkg] else null
    if (fgPkg != null && appLimitMin != null) {
      val limitSec = appLimitMin * 60L
      if (snapshot.foregroundAppSeconds >= limitSec && blockReason == null) {
        val s = AppStrings.fromContext(context)
        val appName = UsageStatsHelper.resolveAppName(context, fgPkg)
        launchCountdownOrFallback(
          context = context,
          forceUltra = saverMode != 1,
          reason = s.countdownReasonAppLimitFmt(appName, appLimitMin),
          markDailyTrigger = false
        )
        return 60L
      } else if (SaverPrefs.isMilestoneAlertsEnabled(context) &&
        snapshot.foregroundAppSeconds >= (limitSec * 4L) / 5L &&
        snapshot.foregroundAppSeconds < limitSec &&
        !SaverPrefs.wasAppPreWarningSentToday(context, fgPkg)
      ) {
        val remMin = (((limitSec - snapshot.foregroundAppSeconds) + 59L) / 60L).toInt().coerceAtLeast(1)
        val appName = UsageStatsHelper.resolveAppName(context, fgPkg)
        SaverPrefs.markAppPreWarningSentToday(context, fgPkg)
        NotificationHelper.showAppLimitPreWarning(context, appName, remMin)
      }
    }

    // Check app group daily quota for the active foreground app
    if (fgPkg != null && blockReason == null) {
      val matchedGroup = SaverPrefs.getAppGroupLimits(context).firstOrNull { group ->
        group.packages.contains(fgPkg) &&
          group.packages.sumOf { snapshot.appSecondsMap[it] ?: 0L } >= group.limitMinutes * 60L
      }
      if (matchedGroup != null) {
        val s = AppStrings.fromContext(context)
        launchCountdownOrFallback(
          context = context,
          forceUltra = saverMode != 1,
          reason = s.countdownReasonAppLimitFmt(matchedGroup.name, matchedGroup.limitMinutes),
          markDailyTrigger = false
        )
        return 60L
      }
    }

    // Check continuous screen-on session guard (anti-doomscroll)
    val sessionLimitEnabled = SaverPrefs.isSessionLimitEnabled(context)
    val sessionLimitMin = SaverPrefs.getSessionLimitMinutes(context)
    if (sessionLimitEnabled &&
      blockReason == null &&
      !OemBatterySaver.isUltraSaverActive(context) &&
      nextContinuousSec >= sessionLimitMin * 60L
    ) {
      SaverPrefs.resetContinuousSession(context)
      val s = AppStrings.fromContext(context)
      val reason = s.countdownReasonSessionLimitFmt(sessionLimitMin)
      AppLogger.log(context, reason)
      if (saverMode == 1) {
        if (!UltraSaverAccessibilityService.isNormalBatterySaverActive(context)) {
          UltraSaverAccessibilityService.setNormalBatterySaver(context, true)
        }
      } else {
        launchCountdownOrFallback(
          context = context,
          forceUltra = saverMode == 2,
          reason = reason,
          markDailyTrigger = false
        )
      }
      return 60L
    }

    val remainingSec = (targetSec - todaySec).coerceAtLeast(0L)
    if (SaverPrefs.isMilestoneAlertsEnabled(context)) {
      if (todaySec >= (targetSec * 3) / 4 && remainingSec > 300L && !SaverPrefs.was75MilestoneSentToday(context)) {
        SaverPrefs.mark75MilestoneSentToday(context)
        NotificationHelper.showPreWarning(context, ((remainingSec + 59) / 60).toInt())
      } else if (remainingSec in 1..300L && !SaverPrefs.wasPreWarningSentToday(context)) {
        SaverPrefs.markPreWarningSentToday(context)
        NotificationHelper.showPreWarning(context, ((remainingSec + 59) / 60).toInt())
      }
    }

    val highTemp = SmartConditions.isHighTemperatureTrigger(context, battery)
    if ((todaySec >= targetSec || highTemp) && blockReason == null) {
      val s = AppStrings.fromContext(context)
      if (saverMode == 1) {
        if (UltraSaverAccessibilityService.setNormalBatterySaver(context, true)) {
          SaverPrefs.markTriggeredToday(context)
        }
        UltraSaverWidgetProvider.updateAll(context, knownTodaySeconds = todaySec)
      } else if (saverMode == 2 && !highTemp && todaySec < targetSec + 900L) {
        if (!SaverPrefs.wasStagedNormalTriggeredToday(context)) {
          SaverPrefs.markStagedNormalTriggeredToday(context)
          UltraSaverAccessibilityService.setNormalBatterySaver(context, true)
          AppLogger.log(context, s.stagedNormalToast)
          UltraSaverWidgetProvider.updateAll(context, knownTodaySeconds = todaySec)
        }
        return (targetSec + 900L - todaySec).coerceAtLeast(60L)
      } else {
        val reason = if (highTemp && todaySec < targetSec) {
          s.countdownReasonTempFmt(battery.tempCelsius.toInt())
        } else {
          s.countdownReasonLimit
        }
        launchCountdownOrFallback(
          context = context,
          forceUltra = saverMode == 2,
          reason = reason,
          markDailyTrigger = true
        )
      }
      return 60L
    }

    if (sessionLimitEnabled && blockReason == null) {
      val sessionRemainingSec = (sessionLimitMin * 60L - nextContinuousSec).coerceAtLeast(60L)
      return minOf(remainingSec, sessionRemainingSec)
    }
    return remainingSec
  }

  fun evaluateAndRewardDailyQuestIfNeeded(
    context: Context,
    unlockCount: Int? = null,
    elapsedSeconds: Long? = null,
    targetMinutes: Int? = null,
    hasUsageAccess: Boolean = UsageStatsHelper.hasUsageAccess(context)
  ): Boolean {
    if (SaverPrefs.isDailyQuestCompletedToday(context)) return false
    val todayKey = SaverPrefs.todayKey(context)
    val mindfulAvailable = MindfulPauseHelper.isEffectivelyEnabled(
      mindfulPauseEnabled = SaverPrefs.isMindfulPauseEnabled(context),
      strictUnlockOverrideActive = SaverPrefs.isUnlockStrictMindfulActiveToday(context)
    ) && SaverPrefs.getMindfulPauseApps(context).isNotEmpty()
    val questType = SaverPrefs.getOrAssignDailyQuestType(context, mindfulPauseAvailable = mindfulAvailable, dateKey = todayKey)
    val snapshot = if ((unlockCount == null || elapsedSeconds == null) && hasUsageAccess) {
      UsageStatsHelper.getTodaySnapshot(context)
    } else {
      null
    }
    val status = SamiraQuestHelper.evaluateQuest(
      type = questType,
      unlockCountToday = unlockCount ?: snapshot?.unlockCount ?: 0,
      pomodoroCompletedToday = SaverPrefs.getPomodoroCompletedToday(context),
      elapsedSeconds = elapsedSeconds ?: snapshot?.totalSeconds ?: 0L,
      targetMinutes = targetMinutes ?: SaverPrefs.getEffectiveTargetMinutes(context),
      mindfulStepBacksToday = SaverPrefs.getMindfulStepBacksToday(context),
      currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
      hasUsageAccess = hasUsageAccess
    )
    if (status.isCompleted) {
      val rewarded = SaverPrefs.markDailyQuestCompletedToday(context, questType.rewardPaws)
      if (rewarded) {
        AppLogger.log(context, "Günün Küçük Görevi tamamlandı (+${questType.rewardPaws} Pati Puanı)")
      }
      return rewarded
    }
    return false
  }

  private fun launchCountdownOrFallback(
    context: Context,
    forceUltra: Boolean,
    reason: String,
    markDailyTrigger: Boolean = true
  ) {
    if (CountdownActivity.isActive) return
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
    val unlocked = km?.isKeyguardLocked != true
    val a11yService = UltraSaverAccessibilityService.instance
    // Only trust direct background Activity launch from a bound AccessibilityService.
    // On HyperOS/Android 14+, context.startActivity with SYSTEM_ALERT_WINDOW alone is silently
    // dropped when MIUIOP(10008) is ignored — always fall back to notification + delayed alarm.
    if (unlocked && a11yService != null) {
      val warningIntent = Intent(context, CountdownActivity::class.java).apply {
        putExtra(CountdownActivity.EXTRA_FORCE_ULTRA, forceUltra)
        putExtra(CountdownActivity.EXTRA_TRIGGER_REASON, reason)
        putExtra(CountdownActivity.EXTRA_MARK_DAILY_TRIGGER, markDailyTrigger)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
      try {
        a11yService.startActivity(warningIntent)
        return
      } catch (_: Exception) {
      }
    }
    NotificationHelper.showCountdownPrompt(
      context,
      forceUltra = forceUltra,
      markDailyTrigger = markDailyTrigger
    )
    scheduleDelayedTrigger(
      context,
      SaverPrefs.getCountdownSeconds(context) * 1000L,
      forceUltra = forceUltra,
      markDailyTrigger = markDailyTrigger
    )
  }
}

class MonitorReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
      val pm = appCtx.getSystemService(Context.POWER_SERVICE) as PowerManager
      val scheduledAt = SaverPrefs.getScheduledCheckAtMs(appCtx)
      SaverPrefs.setScheduledCheckAtMs(appCtx, 0L)
      if (pm.isInteractive) {
        val driftMs = MonitorScheduler.computeAlarmDriftMs(scheduledAt, System.currentTimeMillis())
        if (driftMs > MonitorScheduler.OEM_DRIFT_THRESHOLD_MS) {
          SaverPrefs.setLastAlarmDriftMs(appCtx, driftMs)
          AppLogger.log(appCtx, "OEM pil kısıtlaması sapması algılandı (${driftMs / 60_000L} dk)")
        }
      }
      if (!SaverPrefs.isAutoMonitorEnabled(appCtx) || SaverPrefs.isVacationMode(appCtx)) {
        MonitorScheduler.cancelChecks(appCtx)
        return@runAsync
      }
      MonitorScheduler.evaluateAndScheduleNext(appCtx)
    }
  }
}

class DelayedTriggerReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    val forceUltra = intent?.getBooleanExtra("force_ultra", false) ?: false
    val markDailyTrigger = intent?.getBooleanExtra(MonitorScheduler.EXTRA_MARK_DAILY_TRIGGER, true) ?: true
    runAsync {
      NotificationHelper.cancelCountdown(appCtx)
      if (!SaverPrefs.isAutoMonitorEnabled(appCtx)) return@runAsync
      if (markDailyTrigger && SaverPrefs.wasTriggeredToday(appCtx)) return@runAsync
      if (SaverPrefs.getSnoozedUntilMs(appCtx) > System.currentTimeMillis()) return@runAsync
      if (SmartConditions.getBlockingReason(appCtx) != null) return@runAsync

      val activated = if (forceUltra) {
        UltraSaverAccessibilityService.triggerUltraBatterySaver(appCtx)
      } else {
        UltraSaverAccessibilityService.triggerConfiguredSaver(appCtx)
      }
      if (activated && markDailyTrigger) {
        SaverPrefs.markTriggeredToday(appCtx)
      } else if (!activated) {
        AppLogger.log(appCtx, "Otomatik pil tasarrufu geçişi başlatılamadı (servis/izin kontrol edin)")
      }
      UltraSaverWidgetProvider.updateAll(appCtx)
    }
  }
}

class NightIdleReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
      val pm = appCtx.getSystemService(Context.POWER_SERVICE) as PowerManager
      if (pm.isInteractive) return@runAsync
      if (!SaverPrefs.isNightIdleEnabled(appCtx) || SaverPrefs.isVacationMode(appCtx)) return@runAsync
      if (UltraSaverAccessibilityService.isNormalBatterySaverActive(appCtx) ||
        OemBatterySaver.isUltraSaverActive(appCtx)
      ) return@runAsync
      if (SmartConditions.getBlockingReason(appCtx, knownForegroundPkg = "") != null) return@runAsync
      val enabled = UltraSaverAccessibilityService.setNormalBatterySaver(appCtx, true)
      if (enabled) {
        AppLogger.log(appCtx, "Gece boşta kalma koruması tetiklendi")
        UltraSaverWidgetProvider.updateAll(appCtx)
      }
    }
  }
}

class PomodoroReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
      val durationMin = SaverPrefs.getPomodoroDurationMinutes(appCtx)
      SaverPrefs.setPomodoroEndMs(appCtx, 0L)
      SaverPrefs.incrementPomodoroCompletedToday(appCtx)
      MonitorScheduler.evaluateAndRewardDailyQuestIfNeeded(appCtx)
      MonitorScheduler.restorePomodoroDndIfNeeded(appCtx)
      val s = AppStrings.fromContext(appCtx)
      if (SaverPrefs.isPomodoroAutoSaverEnabled(appCtx)) {
        UltraSaverAccessibilityService.setNormalBatterySaver(appCtx, true)
      }
      if (SaverPrefs.isCountdownVibrateEnabled(appCtx)) {
        try {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            vm?.defaultVibrator?.vibrate(android.os.VibrationEffect.createOneShot(220L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
          } else {
            @Suppress("DEPRECATION")
            val v = appCtx.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            v?.vibrate(android.os.VibrationEffect.createOneShot(220L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
          }
        } catch (_: Exception) {}
      }
      if (SaverPrefs.isCountdownSoundEnabled(appCtx)) {
        try {
          val uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
          android.media.RingtoneManager.getRingtone(appCtx, uri)?.play()
        } catch (_: Exception) {}
      }
      NotificationHelper.showPomodoroDone(
        appCtx,
        s.pomodoroDoneTitle,
        s.pomodoroSummaryDoneFmt(durationMin)
      )
      UltraSaverWidgetProvider.updateAll(appCtx)
      AppLogger.log(appCtx, "Odak seansı tamamlandı ($durationMin dk)")
    }
  }
}

class VacationExpireReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
      SaverPrefs.setVacationMode(appCtx, false)
      AppLogger.log(appCtx, "Zamanlı tatil modu sona erdi")
      if (SaverPrefs.isAutoMonitorEnabled(appCtx)) {
        MonitorScheduler.evaluateAndScheduleNext(appCtx)
      } else {
        UltraSaverWidgetProvider.updateAll(appCtx)
      }
    }
  }
}

class EmergencyBreatherReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
      MonitorScheduler.restoreEmergencyBreatherIfNeeded(appCtx, force = true)
    }
  }
}
