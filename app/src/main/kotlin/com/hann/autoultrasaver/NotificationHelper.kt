package com.hann.autoultrasaver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.hann.autoultrasaver.BackgroundWork.runAsync

object NotificationHelper {
  private const val ALERT_CHANNEL_ID = "ultra_saver_alerts"
  private const val PRE_WARNING_ID = 2001
  const val COUNTDOWN_ID = 2002

  const val ACTION_SNOOZE_15 = "com.hann.autoultrasaver.SNOOZE_15"
  const val ACTION_TRIGGER_NOW = "com.hann.autoultrasaver.TRIGGER_NOW"
  const val EXTRA_FORCE_ULTRA = "force_ultra"

  private fun ensureChannel(context: Context) {
    val s = AppStrings.fromContext(context)
    val nm = context.getSystemService(NotificationManager::class.java)
    if (nm.getNotificationChannel(ALERT_CHANNEL_ID) == null) {
      val channel = NotificationChannel(
        ALERT_CHANNEL_ID,
        s.notifChannelName,
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = s.notifChannelDesc
      }
      nm.createNotificationChannel(channel)
    }
  }

  private fun safeNotify(context: Context, id: Int, notification: android.app.Notification) {
    try {
      val nm = context.getSystemService(NotificationManager::class.java)
      if (!nm.areNotificationsEnabled()) return
      nm.notify(id, notification)
    } catch (_: SecurityException) {
    }
  }

  fun showPreWarning(context: Context, remainingMinutes: Int) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val snoozeStep = SaverPrefs.getSnoozeStepMinutes(context)
    val modeLabel = if (SaverPrefs.getSaverMode(context) == 1) {
      s.normalSaverBtn
    } else {
      OemBatterySaver.ultraFeatureLabel(english = s.isEnglish)
    }
    val openIntent = PendingIntent.getActivity(
      context,
      10,
      Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val snoozeIntent = PendingIntent.getBroadcast(
      context,
      11,
      Intent(context, AlertActionReceiver::class.java).setAction(ACTION_SNOOZE_15),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
      .setContentTitle(s.notifPreTitleFmt(modeLabel))
      .setContentText(s.notifPreBodyFmt(remainingMinutes))
      .setAutoCancel(true)
      .setContentIntent(openIntent)
    if (SaverPrefs.canSnoozeToday(context)) {
      builder.addAction(0, s.snoozeBtnFmt(snoozeStep), snoozeIntent)
    }
    safeNotify(context, PRE_WARNING_ID, builder.build())
  }

  fun showCountdownPrompt(context: Context, forceUltra: Boolean = false) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val countdownSec = SaverPrefs.getCountdownSeconds(context)
    val snoozeStep = SaverPrefs.getSnoozeStepMinutes(context)
    val isUltra = forceUltra || SaverPrefs.getSaverMode(context) == 0
    val modeLabel = if (isUltra) OemBatterySaver.ultraFeatureLabel(english = s.isEnglish) else s.normalSaverBtn
    val snoozeIntent = PendingIntent.getBroadcast(
      context,
      12,
      Intent(context, AlertActionReceiver::class.java).setAction(ACTION_SNOOZE_15),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val nowIntent = PendingIntent.getBroadcast(
      context,
      13,
      Intent(context, AlertActionReceiver::class.java)
        .setAction(ACTION_TRIGGER_NOW)
        .putExtra(EXTRA_FORCE_ULTRA, forceUltra),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
      .setContentTitle(s.notifCountdownTitleFmt(modeLabel))
      .setContentText(s.notifCountdownBodyFmt(countdownSec, modeLabel))
      .setAutoCancel(true)
    if (SaverPrefs.canSnoozeToday(context)) {
      builder.addAction(0, s.snoozeBtnFmt(snoozeStep), snoozeIntent)
    }
    builder.addAction(0, s.switchNowBtn, nowIntent)

    safeNotify(context, COUNTDOWN_ID, builder.build())
  }

  fun cancelCountdown(context: Context) {
    context.getSystemService(NotificationManager::class.java).cancel(COUNTDOWN_ID)
  }
}

class AlertActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    val forceUltra = intent.getBooleanExtra(NotificationHelper.EXTRA_FORCE_ULTRA, false)
    val appCtx = context.applicationContext
    runAsync {
      NotificationHelper.cancelCountdown(appCtx)
      when (action) {
        NotificationHelper.ACTION_SNOOZE_15 -> {
          MonitorScheduler.cancelDelayedTrigger(appCtx)
          val snoozeStep = SaverPrefs.getSnoozeStepMinutes(appCtx)
          val ok = SaverPrefs.snoozeMinutes(appCtx, snoozeStep)
          if (ok) {
            MonitorScheduler.scheduleNextCheck(appCtx, snoozeStep * 60_000L)
            TrackerStateHolder.update { it.copy(statusMessage = "$snoozeStep dakika ertelendi") }
          } else {
            TrackerStateHolder.update { it.copy(statusMessage = "Günlük erteleme hakkı doldu") }
          }
          UltraSaverWidgetProvider.updateAll(appCtx)
        }
        NotificationHelper.ACTION_TRIGGER_NOW -> {
          MonitorScheduler.cancelDelayedTrigger(appCtx)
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
  }
}
