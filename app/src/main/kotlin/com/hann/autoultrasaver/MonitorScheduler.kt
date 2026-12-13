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
  private const val EXTRA_FORCE_ULTRA = "force_ultra"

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
    if (!pm.isInteractive) return

    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      MONITOR_REQ_CODE,
      Intent(context, MonitorReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val triggerAt = System.currentTimeMillis() + delayMs
    // Use Doze-friendly inexact alarm for periodic checks to allow system batching
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
  }

  fun cancelChecks(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      MONITOR_REQ_CODE,
      Intent(context, MonitorReceiver::class.java),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) am.cancel(pi)
  }

  fun scheduleDelayedTrigger(context: Context, delayMs: Long = 10_000L, forceUltra: Boolean = false) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, DelayedTriggerReceiver::class.java).apply {
      putExtra(EXTRA_FORCE_ULTRA, forceUltra)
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

  fun cancelPomodoro(context: Context) {
    SaverPrefs.setPomodoroEndMs(context, 0L)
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

  fun evaluateAndScheduleNext(context: Context) {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (!pm.isInteractive) {
      cancelChecks(context)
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
      if (needsLowBattNormal ||
        needsLowBattUltra ||
        SaverPrefs.isTempThresholdEnabled(context) ||
        needsChargeGuard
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

    val saverMode = SaverPrefs.getSaverMode(context)
    val lowBattUltraEnabled = SaverPrefs.isLowBatteryUltraEnabled(context)
    val accessibilityOk = if (saverMode == 0 || saverMode == 2 || lowBattUltraEnabled) {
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
        chargingScreenSecondsToday = chargingSec
      )
    }
    UltraSaverWidgetProvider.updateAll(context, knownTodaySeconds = todaySec)

    if (!SaverPrefs.isAutoMonitorEnabled(context) || !hasAccess) {
      return Long.MAX_VALUE
    }

    val charging = battery.isCharging
    val batteryPct = battery.percent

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
          reason = s.countdownReasonBatteryFmt(batteryPct)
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
    if ((needsAccessibility && !accessibilityOk) || triggeredToday || isSnoozed) {
      return Long.MAX_VALUE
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
          reason = s.countdownReasonAppLimitFmt(appName, appLimitMin)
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
          reason = s.countdownReasonAppLimitFmt(matchedGroup.name, matchedGroup.limitMinutes)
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
          reason = reason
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
        SaverPrefs.markTriggeredToday(context)
        UltraSaverAccessibilityService.setNormalBatterySaver(context, true)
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
        launchCountdownOrFallback(context = context, forceUltra = saverMode == 2, reason = reason)
      }
      return 60L
    }

    if (sessionLimitEnabled && blockReason == null) {
      val sessionRemainingSec = (sessionLimitMin * 60L - nextContinuousSec).coerceAtLeast(60L)
      return minOf(remainingSec, sessionRemainingSec)
    }
    return remainingSec
  }

  private fun launchCountdownOrFallback(context: Context, forceUltra: Boolean, reason: String) {
    if (CountdownActivity.isActive) return
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
    val unlocked = km?.isKeyguardLocked != true
    val canLaunchFromBg = unlocked && (
      UltraSaverAccessibilityService.instance != null ||
        Settings.canDrawOverlays(context)
      )
    if (canLaunchFromBg) {
      val warningIntent = Intent(context, CountdownActivity::class.java).apply {
        putExtra(CountdownActivity.EXTRA_FORCE_ULTRA, forceUltra)
        putExtra(CountdownActivity.EXTRA_TRIGGER_REASON, reason)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
      val launchCtx = UltraSaverAccessibilityService.instance ?: context
      try {
        launchCtx.startActivity(warningIntent)
        return
      } catch (_: Exception) {
      }
    }
    NotificationHelper.showCountdownPrompt(context, forceUltra = forceUltra)
    scheduleDelayedTrigger(context, SaverPrefs.getCountdownSeconds(context) * 1000L, forceUltra = forceUltra)
  }
}

class MonitorReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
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
    runAsync {
      NotificationHelper.cancelCountdown(appCtx)
      if (!SaverPrefs.isAutoMonitorEnabled(appCtx)) return@runAsync
      if (SaverPrefs.wasTriggeredToday(appCtx)) return@runAsync
      if (SaverPrefs.getSnoozedUntilMs(appCtx) > System.currentTimeMillis()) return@runAsync
      if (SmartConditions.getBlockingReason(appCtx) != null) return@runAsync

      SaverPrefs.markTriggeredToday(appCtx)
      if (forceUltra) {
        UltraSaverAccessibilityService.triggerUltraBatterySaver(appCtx)
      } else {
        UltraSaverAccessibilityService.triggerConfiguredSaver(appCtx)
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
      SaverPrefs.setPomodoroEndMs(appCtx, 0L)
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
      NotificationHelper.showPomodoroDone(appCtx, s.pomodoroDoneTitle, s.pomodoroDoneBody)
      AppLogger.log(appCtx, "Odak seansı tamamlandı")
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
