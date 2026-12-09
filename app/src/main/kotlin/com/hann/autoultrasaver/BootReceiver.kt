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
          if (saverMode == 0 || saverMode == 2 || SaverPrefs.isLowBatteryUltraEnabled(appCtx)) {
            UltraSaverAccessibilityService.ensureAccessibilityEnabled(appCtx)
          }
          MidnightScheduler.scheduleNextMidnight(appCtx)
          MidnightScheduler.scheduleEveningSummary(appCtx)
          MonitorScheduler.reschedulePomodoroIfActive(appCtx)
          if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
            MonitorScheduler.scheduleNextCheck(appCtx, 15_000L)
          }
          UltraSaverWidgetProvider.updateAll(appCtx)
        }
        Intent.ACTION_POWER_DISCONNECTED -> {
          SaverPrefs.clearChargeGuardSent(appCtx)
          if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
            MonitorScheduler.evaluateAndScheduleNext(appCtx)
          }
        }
      }
    }
  }
}
