package com.hann.autoultrasaver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.hann.autoultrasaver.BackgroundWork.runAsync
import java.util.Calendar

object MidnightScheduler {
  private const val REQUEST_CODE = 2026
  private const val EVENING_REQ_CODE = 2027

  internal fun computeRolloverBonusMinutes(baseTargetMinutes: Int, yesterdayMinutes: Int): Int {
    val unused = (baseTargetMinutes - yesterdayMinutes).coerceAtLeast(0)
    return (unused / 2).coerceIn(0, 60)
  }

  fun scheduleNextMidnight(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val resetHour = SaverPrefs.getResetHour(context)
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, resetHour)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 5)
      set(Calendar.MILLISECOND, 0)
      if (!after(now)) {
        add(Calendar.DAY_OF_YEAR, 1)
      }
    }

    val intent = Intent(context, MidnightResetReceiver::class.java)
    val pi = PendingIntent.getBroadcast(
      context,
      REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
      } else {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
      }
    } catch (_: SecurityException) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
    }
  }

  fun scheduleEveningSummary(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      EVENING_REQ_CODE,
      Intent(context, EveningSummaryReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    if (!SaverPrefs.isEveningSummaryEnabled(context)) {
      am.cancel(pi)
      return
    }
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, SaverPrefs.getEveningSummaryHour(context))
      set(Calendar.MINUTE, 30)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
    }
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
  }
}

class MidnightResetReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
      UsageStatsHelper.invalidateCaches()
      MonitorScheduler.cancelDelayedTrigger(appCtx)
      NotificationHelper.cancelCountdown(appCtx)
      val saverMode = SaverPrefs.getSaverMode(appCtx)
      if (saverMode == 0 ||
        saverMode == 2 ||
        SaverPrefs.isLowBatteryUltraEnabled(appCtx) ||
        SaverPrefs.isMindfulPauseEnabled(appCtx)
      ) {
        UltraSaverAccessibilityService.ensureAccessibilityEnabled(appCtx)
      }
      if (SaverPrefs.isRolloverEnabled(appCtx) && UsageStatsHelper.hasUsageAccess(appCtx)) {
        val todayStart = Calendar.getInstance().apply {
          set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val yesterdayStart = (todayStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdaySec = UsageStatsHelper.getScreenTimeSecondsInRange(
          appCtx, yesterdayStart.timeInMillis, todayStart.timeInMillis
        )
        val yesterdayDow = yesterdayStart.get(Calendar.DAY_OF_WEEK)
        val yesterdayWasWeekend = yesterdayDow == Calendar.SATURDAY || yesterdayDow == Calendar.SUNDAY
        val yesterdayTarget = if (SaverPrefs.isWeekendModeEnabled(appCtx) && yesterdayWasWeekend) {
          SaverPrefs.getWeekendTargetMinutes(appCtx)
        } else {
          SaverPrefs.getTargetMinutes(appCtx)
        }
        val yesterdayMin = (yesterdaySec / 60L).toInt()
        val bonus = MidnightScheduler.computeRolloverBonusMinutes(yesterdayTarget, yesterdayMin)
        SaverPrefs.setRolloverBonusForToday(appCtx, bonus)
      } else {
        SaverPrefs.setRolloverBonusForToday(appCtx, 0)
      }
      SaverPrefs.clearTriggeredToday(appCtx, clearBonus = true, resetSnoozeCount = true)
      SaverPrefs.clearUnlockStrictMindfulToday(appCtx)
      AppLogger.log(appCtx, "Günlük sıfırlama çalıştı")

      if (SaverPrefs.isAutoDisableAtMidnight(appCtx)) {
        val ultraActive = OemBatterySaver.isUltraSaverActive(appCtx)
        android.util.Log.i("OtoUltra", "MidnightReset autoDisable=true ultraActive=$ultraActive")
        if (ultraActive) {
          val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
          val km = appCtx.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
          if (pm?.isInteractive != true || km?.isKeyguardLocked == true) {
            SaverPrefs.setPendingMidnightDisable(appCtx, true)
          } else {
            SaverPrefs.setPendingMidnightDisable(appCtx, false)
            UltraSaverAccessibilityService.disableUltraBatterySaver(appCtx)
          }
        } else {
          SaverPrefs.setPendingMidnightDisable(appCtx, false)
          if (UltraSaverAccessibilityService.isNormalBatterySaverActive(appCtx)) {
            UltraSaverAccessibilityService.setNormalBatterySaver(appCtx, false)
          }
        }
        if (SaverPrefs.isDndOnSaverEnabled(appCtx) &&
          !SaverPrefs.isCalendarFocusActive(appCtx) &&
          SaverPrefs.getPomodoroEndMs(appCtx) <= System.currentTimeMillis()
        ) {
          UltraSaverAccessibilityService.setDndEnabled(appCtx, false)
        }
      }

      if (SaverPrefs.isWeeklySummaryEnabled(appCtx) &&
        !SaverPrefs.wasWeeklySummarySentThisWeek(appCtx) &&
        Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY &&
        UsageStatsHelper.hasUsageAccess(appCtx)
      ) {
        val s = AppStrings.fromContext(appCtx)
        val history = UsageStatsHelper.getLast7DaysScreenTime(appCtx)
        val totalSec = history.sumOf { it.seconds }
        val nowMs = System.currentTimeMillis()
        val weekStartMs = Calendar.getInstance().apply {
          add(Calendar.DAY_OF_YEAR, -7)
          set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val topApp = UsageStatsHelper.getTopAppNameInRange(appCtx, weekStartMs, nowMs) ?: "-"
        val streak = SaverPrefs.getStoredStreakDays(appCtx)
        val rankName = StreakRankHelper.tierName(StreakRankHelper.currentTier(streak)?.level ?: 0, s)
        val totalStr = "${totalSec / 3600} ${s.hrUnit} ${(totalSec % 3600) / 60} ${s.minUnit}"
        val enrichedTotal = "$totalStr • 🔥 $streak ${s.streakLabel} ($rankName)"
        NotificationHelper.showWeeklySummary(appCtx, enrichedTotal, topApp)
        SaverPrefs.markWeeklySummarySentThisWeek(appCtx)
      }

      if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
        MonitorScheduler.scheduleNextCheck(appCtx, 60_000L)
      }

      if (SaverPrefs.isAutoBackupEnabled(appCtx)) {
        val treeUri = SaverPrefs.getAutoBackupTreeUri(appCtx)
        val elapsed = System.currentTimeMillis() - SaverPrefs.getLastAutoBackupMs(appCtx)
        if (!treeUri.isNullOrBlank() && elapsed >= 7L * 86_400_000L) {
          if (BackupHelper.runAutoBackupToTree(appCtx, treeUri)) {
            AppLogger.log(appCtx, "Haftalık otomatik yedekleme tamamlandı")
          }
        }
      }

      val effectiveTargetSec = SaverPrefs.getEffectiveTargetMinutes(appCtx) * 60L
      if (UsageStatsHelper.hasUsageAccess(appCtx)) {
        val hist = UsageStatsHelper.getLast7DaysScreenTime(appCtx, 0L)
        val rStreak = StreakRankHelper.computeRecentHistoryStreak(hist, effectiveTargetSec)
        val resolvedStreak = SaverPrefs.reconcileStreakDays(appCtx, rStreak)
        val newRank = SaverPrefs.consumeNewRankCelebrationLevel(appCtx, resolvedStreak)
        if (newRank != null) {
          val sLoc = AppStrings.fromContext(appCtx)
          val rankName = StreakRankHelper.tierName(newRank, sLoc)
          NotificationHelper.showRankUpCelebration(appCtx, sLoc.rankUpNotifTitle, sLoc.rankUpNotifBodyFmt(rankName, resolvedStreak))
        }
      }
      MidnightScheduler.scheduleNextMidnight(appCtx)
      MidnightScheduler.scheduleEveningSummary(appCtx)
      CalendarReminderHelper.scheduleNextReminder(appCtx)
      CalendarFocusHelper.evaluateAndSchedule(appCtx)
      UltraSaverWidgetProvider.updateAll(appCtx, knownTodaySeconds = 0L)
    }
  }
}

class EveningSummaryReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
      if (!SaverPrefs.isEveningSummaryEnabled(appCtx)) return@runAsync
      try {
        if (SaverPrefs.wasEveningSummarySentToday(appCtx)) return@runAsync
        if (!UsageStatsHelper.hasUsageAccess(appCtx)) return@runAsync
        val s = AppStrings.fromContext(appCtx)
        val todaySec = UsageStatsHelper.getTodayScreenTimeSeconds(appCtx)
        val targetMin = SaverPrefs.getEffectiveTargetMinutes(appCtx)
        val targetSec = targetMin * 60L
        val usedStr = "${todaySec / 3600}${s.hrUnit} ${(todaySec % 3600) / 60}${s.minUnit}"
        val goalStr = if (targetMin >= 60 && targetMin % 60 == 0) "${targetMin / 60} ${s.hrFullUnit}" else "$targetMin ${s.minUnit}"
        val body = if (todaySec <= targetSec) {
          val history = UsageStatsHelper.getLast7DaysScreenTime(appCtx, todaySec)
          val pastStreak = StreakRankHelper.computeRecentHistoryStreak(history, targetSec)
          val reconciledPast = SaverPrefs.reconcileStreakDays(appCtx, pastStreak)
          val displayStreak = reconciledPast + if (todaySec > 0L) 1 else 0
          s.eveningNotifGoalMetFmt(usedStr, goalStr, displayStreak)
        } else {
          s.eveningNotifOverFmt(usedStr, goalStr)
        }
        NotificationHelper.showEveningSummary(appCtx, s.eveningNotifTitle, body)
        SaverPrefs.markEveningSummarySentToday(appCtx)
      } finally {
        MidnightScheduler.scheduleEveningSummary(appCtx)
      }
    }
  }
}
