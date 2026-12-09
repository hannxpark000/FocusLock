package com.hann.autoultrasaver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import com.hann.autoultrasaver.BackgroundWork.runAsync

object MonitorScheduler {
  private const val MONITOR_REQ_CODE = 3001
  private const val DELAYED_TRIGGER_REQ_CODE = 3002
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
      if (SaverPrefs.isLowBatteryNormalEnabled(context) || SaverPrefs.isTempThresholdEnabled(context)) {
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

    val saverMode = SaverPrefs.getSaverMode(context)
    val lowBattUltraEnabled = SaverPrefs.isLowBatteryUltraEnabled(context)
    val accessibilityOk = if (saverMode == 0 || lowBattUltraEnabled) {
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
    val snoozedUntil = SaverPrefs.getSnoozedUntilMs(context)
    val isSnoozed = snoozedUntil > System.currentTimeMillis()
    val battery = SmartConditions.readBatterySnapshot(context)
    val blockReason = SmartConditions.getBlockingReason(
      context = context,
      knownForegroundPkg = snapshot.foregroundPackage,
      batterySnapshot = battery
    )

    TrackerStateHolder.update {
      it.copy(
        hasUsageAccess = hasAccess,
        isAccessibilityEnabled = accessibilityOk,
        hasSecureSettings = UltraSaverAccessibilityService.hasSecureSettingsPermission(context),
        elapsedSeconds = todaySec,
        effectiveTargetMinutes = targetMin,
        triggeredToday = triggeredToday,
        snoozedUntilMs = snoozedUntil,
        blockReason = blockReason
      )
    }
    UltraSaverWidgetProvider.updateAll(context, knownTodaySeconds = todaySec)

    if (!SaverPrefs.isAutoMonitorEnabled(context) || !hasAccess) {
      return Long.MAX_VALUE
    }

    val charging = battery.isCharging
    val batteryPct = battery.percent

    if (SaverPrefs.isAutoDisableNormalOnCharge(context) &&
      charging &&
      UltraSaverAccessibilityService.isNormalBatterySaverActive(context)
    ) {
      UltraSaverAccessibilityService.setNormalBatterySaver(context, false)
    }

    if (!charging && !SaverPrefs.isVacationMode(context) && !isSnoozed) {
      if (lowBattUltraEnabled &&
        batteryPct <= SaverPrefs.getLowBatteryUltraPercent(context) &&
        !triggeredToday &&
        accessibilityOk &&
        blockReason == null
      ) {
        launchCountdownOrFallback(
          context = context,
          forceUltra = true,
          reason = "Pil seviyesi %$batteryPct altına düştü. Otomatik geçiş yapılıyor:"
        )
        return 60L
      }

      if (SaverPrefs.isLowBatteryNormalEnabled(context) &&
        batteryPct <= SaverPrefs.getLowBatteryNormalPercent(context) &&
        !UltraSaverAccessibilityService.isNormalBatterySaverActive(context)
      ) {
        UltraSaverAccessibilityService.setNormalBatterySaver(context, true)
      }
    }

    val needsAccessibility = saverMode == 0
    if ((needsAccessibility && !accessibilityOk) || triggeredToday || isSnoozed) {
      return Long.MAX_VALUE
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
      if (saverMode == 1) {
        SaverPrefs.markTriggeredToday(context)
        UltraSaverAccessibilityService.setNormalBatterySaver(context, true)
        UltraSaverWidgetProvider.updateAll(context, knownTodaySeconds = todaySec)
      } else {
        val reason = if (highTemp && todaySec < targetSec) {
          "Pil sıcaklığı ${battery.tempCelsius.toInt()}°C üstüne çıktı. Otomatik geçiş yapılıyor:"
        } else {
          "Günlük ekran süresi limitine ulaşıldı. Otomatik geçiş yapılıyor:"
        }
        launchCountdownOrFallback(context = context, forceUltra = false, reason = reason)
      }
      return 60L
    }

    return remainingSec
  }

  private fun launchCountdownOrFallback(context: Context, forceUltra: Boolean, reason: String) {
    if (CountdownActivity.isActive) return
    val warningIntent = Intent(context, CountdownActivity::class.java).apply {
      putExtra(CountdownActivity.EXTRA_FORCE_ULTRA, forceUltra)
      putExtra(CountdownActivity.EXTRA_TRIGGER_REASON, reason)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
    try {
      context.startActivity(warningIntent)
    } catch (_: Exception) {
      NotificationHelper.showCountdownPrompt(context, forceUltra = forceUltra)
      scheduleDelayedTrigger(context, SaverPrefs.getCountdownSeconds(context) * 1000L, forceUltra = forceUltra)
    }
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
