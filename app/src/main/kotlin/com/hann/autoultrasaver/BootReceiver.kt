package com.hann.autoultrasaver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hann.autoultrasaver.BackgroundWork.runAsync

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    val appCtx = context.applicationContext
    runAsync {
      when (action) {
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED -> {
          if (action == Intent.ACTION_TIME_CHANGED || action == Intent.ACTION_TIMEZONE_CHANGED) {
            UsageStatsHelper.invalidateCaches()
          }
          val saverMode = SaverPrefs.getSaverMode(appCtx)
          val needsA11y = saverMode == 0 ||
            saverMode == 2 ||
            SaverPrefs.isLowBatteryUltraEnabled(appCtx) ||
            SaverPrefs.isMindfulPauseEnabled(appCtx) ||
            SaverPrefs.isUnlockStrictMindfulActiveToday(appCtx)
          if (needsA11y) {
            val forceRebind = action == Intent.ACTION_MY_PACKAGE_REPLACED || action == Intent.ACTION_BOOT_COMPLETED
            UltraSaverAccessibilityService.ensureAccessibilityEnabled(appCtx, forceRebindIfListed = forceRebind)
          }
          MidnightScheduler.scheduleNextMidnight(appCtx)
          MidnightScheduler.scheduleEveningSummary(appCtx)
          MonitorScheduler.reschedulePomodoroIfActive(appCtx)
          MonitorScheduler.rescheduleVacationExpiryIfActive(appCtx)
          MonitorScheduler.rescheduleEmergencyBreatherIfActive(appCtx)
          CalendarReminderHelper.scheduleNextReminder(appCtx)
          CalendarFocusHelper.evaluateAndSchedule(appCtx)
          if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
            MonitorScheduler.scheduleNextCheck(appCtx, 15_000L)
          }
          UltraSaverWidgetProvider.updateAll(appCtx)
        }
        Intent.ACTION_POWER_CONNECTED -> {
          if (UltraSaverAccessibilityService.instance != null) return@runAsync
          val batt = SmartConditions.readBatterySnapshot(appCtx)
          val overheatActive = SmartConditions.shouldTriggerChargingOverheat(
            isCharging = true,
            isTempEnabled = SaverPrefs.isTempThresholdEnabled(appCtx),
            tempCelsius = batt.tempCelsius,
            thresholdCelsius = SaverPrefs.getTempThresholdCelsius(appCtx),
            overheatGuardEnabled = SaverPrefs.isChargingOverheatGuardEnabled(appCtx)
          )
          if (SaverPrefs.isAutoDisableNormalOnCharge(appCtx) &&
            !overheatActive &&
            UltraSaverAccessibilityService.isNormalBatterySaverActive(appCtx) &&
            !OemBatterySaver.isUltraSaverActive(appCtx)
          ) {
            UltraSaverAccessibilityService.setNormalBatterySaver(appCtx, false)
          }
          if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
            MonitorScheduler.evaluateAndScheduleNext(appCtx)
          } else {
            UltraSaverWidgetProvider.updateAll(appCtx)
          }
        }
        Intent.ACTION_POWER_DISCONNECTED -> {
          if (UltraSaverAccessibilityService.instance != null) return@runAsync
          SaverPrefs.clearChargeGuardSent(appCtx)
          if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
            MonitorScheduler.evaluateAndScheduleNext(appCtx)
          }
        }
      }
    }
  }
}
