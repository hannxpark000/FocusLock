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
}

class MidnightResetReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
      UsageStatsHelper.invalidateCaches()
      MonitorScheduler.cancelDelayedTrigger(appCtx)
      NotificationHelper.cancelCountdown(appCtx)
      if (SaverPrefs.getSaverMode(appCtx) == 0 || SaverPrefs.isLowBatteryUltraEnabled(appCtx)) {
        UltraSaverAccessibilityService.ensureAccessibilityEnabled(appCtx)
      }
      SaverPrefs.clearTriggeredToday(appCtx)
      AppLogger.log(appCtx, "Günlük sıfırlama çalıştı")

      if (SaverPrefs.isAutoDisableAtMidnight(appCtx)) {
        if (OemBatterySaver.isUltraSaverActive(appCtx)) {
          UltraSaverAccessibilityService.disableUltraBatterySaver(appCtx)
        }
        if (UltraSaverAccessibilityService.isNormalBatterySaverActive(appCtx)) {
          UltraSaverAccessibilityService.setNormalBatterySaver(appCtx, false)
        }
      }

      if (SaverPrefs.isAutoMonitorEnabled(appCtx) && !SaverPrefs.isVacationMode(appCtx)) {
        MonitorScheduler.scheduleNextCheck(appCtx, 60_000L)
      }

      MidnightScheduler.scheduleNextMidnight(appCtx)
      UltraSaverWidgetProvider.updateAll(appCtx, knownTodaySeconds = 0L)
    }
  }
}
