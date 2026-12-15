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
  private const val CALENDAR_CHANNEL_ID = "calendar_full_screen_alerts"
  private const val PRE_WARNING_ID = 2001
  const val COUNTDOWN_ID = 2002
  private const val WEEKLY_SUMMARY_ID = 2003
  private const val APP_PREWARN_ID = 2009
  const val CALENDAR_REMINDER_ID = 2010
  private const val CHARGING_OVERHEAT_ID = 2011
  internal const val UNPLUG_BUDGET_ID = 2012
  private const val MINDFUL_GRACE_END_ID = 2013
  private const val UNLOCK_BUDGET_ID = 2014
  private const val CAL_FOCUS_SOFT_EXIT_ID = 2015

  const val ACTION_SNOOZE_15 = "com.hann.autoultrasaver.SNOOZE_15"
  const val ACTION_TRIGGER_NOW = "com.hann.autoultrasaver.TRIGGER_NOW"
  const val ACTION_TOGGLE_VACATION = "com.hann.autoultrasaver.TOGGLE_VACATION"
  const val ACTION_TOGGLE_POMODORO = "com.hann.autoultrasaver.TOGGLE_POMODORO"
  const val ACTION_CAL_SNOOZE_5 = "com.hann.autoultrasaver.CAL_SNOOZE_5"
  const val ACTION_CAL_DISMISS = "com.hann.autoultrasaver.CAL_DISMISS"
  const val ACTION_CYCLE_WIDGET_PROFILE = "com.hann.autoultrasaver.CYCLE_WIDGET_PROFILE"
  const val ACTION_APPLY_UNPLUG_FOCUS = "com.hann.autoultrasaver.APPLY_UNPLUG_FOCUS"
  const val EXTRA_FORCE_ULTRA = "force_ultra"
  const val EXTRA_MARK_DAILY_TRIGGER = "mark_daily_trigger"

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
    if (SaverPrefs.canSnoozeToday(context) && SaverPrefs.getFocusLockMode(context) == 0) {
      builder.addAction(0, s.snoozeBtnFmt(snoozeStep), snoozeIntent)
    }
    safeNotify(context, PRE_WARNING_ID, builder.build())
  }

  fun showAppLimitPreWarning(context: Context, appName: String, remainingMinutes: Int) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val openIntent = PendingIntent.getActivity(
      context,
      21,
      Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
      .setContentTitle(s.notifAppPreTitleFmt(appName))
      .setContentText(s.notifAppPreBodyFmt(appName, remainingMinutes))
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, APP_PREWARN_ID, notification)
  }

  fun showCountdownPrompt(
    context: Context,
    forceUltra: Boolean = false,
    markDailyTrigger: Boolean = true
  ) {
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
        .putExtra(EXTRA_FORCE_ULTRA, forceUltra)
        .putExtra(EXTRA_MARK_DAILY_TRIGGER, markDailyTrigger),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val openCountdownIntent = PendingIntent.getActivity(
      context,
      20,
      Intent(context, CountdownActivity::class.java)
        .putExtra(CountdownActivity.EXTRA_FORCE_ULTRA, forceUltra)
        .putExtra(CountdownActivity.EXTRA_MARK_DAILY_TRIGGER, markDailyTrigger)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
      .setContentTitle(s.notifCountdownTitleFmt(modeLabel))
      .setContentText(s.notifCountdownBodyFmt(countdownSec, modeLabel))
      .setContentIntent(openCountdownIntent)
      .setAutoCancel(true)
    if (SaverPrefs.canSnoozeToday(context) && SaverPrefs.getFocusLockMode(context) == 0) {
      builder.addAction(0, s.snoozeBtnFmt(snoozeStep), snoozeIntent)
    }
    builder.addAction(0, s.switchNowBtn, nowIntent)

    safeNotify(context, COUNTDOWN_ID, builder.build())
  }

  fun cancelCountdown(context: Context) {
    context.getSystemService(NotificationManager::class.java).cancel(COUNTDOWN_ID)
  }

  fun showWeeklySummary(context: Context, totalFormatted: String, topAppName: String) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val openIntent = PendingIntent.getActivity(
      context,
      14,
      Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
      .setContentTitle(s.notifWeeklyTitle)
      .setContentText(s.notifWeeklyBodyFmt(totalFormatted, topAppName))
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, WEEKLY_SUMMARY_ID, notification)
  }

  fun showEveningSummary(context: Context, title: String, body: String) {
    ensureChannel(context)
    val openIntent = PendingIntent.getActivity(
      context,
      15,
      Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, WEEKLY_SUMMARY_ID + 1, notification)
  }

  fun showChargeGuardAlert(context: Context, percent: Int) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val openIntent = PendingIntent.getActivity(
      context,
      16,
      Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
      .setContentTitle(s.chargeGuardNotifTitle)
      .setContentText(s.chargeGuardNotifBodyFmt(percent))
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, WEEKLY_SUMMARY_ID + 2, notification)
  }

  fun showPomodoroDone(context: Context, title: String, body: String) {
    ensureChannel(context)
    val openIntent = PendingIntent.getActivity(
      context,
      17,
      Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle(title)
      .setContentText(body)
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, WEEKLY_SUMMARY_ID + 3, notification)
  }

  fun showRankUpCelebration(context: Context, title: String, body: String) {
    ensureChannel(context)
    val openIntent = PendingIntent.getActivity(
      context,
      18,
      Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.btn_star_big_on)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, WEEKLY_SUMMARY_ID + 4, notification)
  }

  fun showMorningSummary(context: Context, title: String, body: String) {
    ensureChannel(context)
    val openIntent = PendingIntent.getActivity(
      context,
      19,
      Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle(title)
      .setContentText(body)
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, WEEKLY_SUMMARY_ID + 5, notification)
  }

  private fun ensureCalendarChannel(context: Context) {
    val s = AppStrings.fromContext(context)
    val nm = context.getSystemService(NotificationManager::class.java)
    if (nm.getNotificationChannel(CALENDAR_CHANNEL_ID) == null) {
      val channel = NotificationChannel(
        CALENDAR_CHANNEL_ID,
        s.calRemChannelName,
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = s.calRemChannelDesc
        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        setSound(null, null)
        enableVibration(false)
      }
      nm.createNotificationChannel(channel)
    }
  }

  fun showCalendarReminderFullScreen(context: Context, reminder: ScheduledCalendarReminder) {
    ensureCalendarChannel(context)
    val s = AppStrings.fromContext(context)
    val fullScreenIntent = PendingIntent.getActivity(
      context,
      31,
      CalendarReminderHelper.buildActivityIntent(context, reminder, previewMode = false),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val snooze5Intent = PendingIntent.getBroadcast(
      context,
      32,
      Intent(context, AlertActionReceiver::class.java).apply {
        action = ACTION_CAL_SNOOZE_5
        putExtra(CalendarReminderHelper.EXTRA_EVENT_ID, reminder.eventId)
        putExtra(CalendarReminderHelper.EXTRA_INSTANCE_KEY, reminder.instanceKey)
        putExtra(CalendarReminderHelper.EXTRA_TITLE, reminder.title)
        putExtra(CalendarReminderHelper.EXTRA_LOCATION, reminder.location)
        putExtra(CalendarReminderHelper.EXTRA_CALENDAR_NAME, reminder.calendarName)
        putExtra(CalendarReminderHelper.EXTRA_CALENDAR_COLOR, reminder.calendarColor)
        putExtra(CalendarReminderHelper.EXTRA_EVENT_START_MS, reminder.eventStartMs)
      },
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val dismissIntent = PendingIntent.getBroadcast(
      context,
      33,
      Intent(context, AlertActionReceiver::class.java).apply {
        action = ACTION_CAL_DISMISS
        putExtra(CalendarReminderHelper.EXTRA_INSTANCE_KEY, reminder.instanceKey)
      },
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    val timeLabel = CalendarReminderHelper.formatShortTime(reminder.eventStartMs)
    val statusLabel = CalendarReminderHelper.formatRemainingOrElapsedLabel(
      reminder.eventStartMs,
      System.currentTimeMillis(),
      s
    )
    val body = buildString {
      append(timeLabel)
      append(" • ")
      append(statusLabel)
      if (reminder.location.isNotBlank()) {
        append(" • ")
        append(reminder.location)
      }
    }

    val notification = NotificationCompat.Builder(context, CALENDAR_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle(reminder.title)
      .setContentText(body)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setAutoCancel(true)
      .setContentIntent(fullScreenIntent)
      .setFullScreenIntent(fullScreenIntent, true)
      .addAction(0, s.calRemSnooze5m, snooze5Intent)
      .addAction(0, s.calRemDoneBtn, dismissIntent)
      .build()

    safeNotify(context, CALENDAR_REMINDER_ID, notification)
  }

  fun cancelCalendarReminder(context: Context) {
    context.getSystemService(NotificationManager::class.java).cancel(CALENDAR_REMINDER_ID)
  }

  fun showChargingOverheatAlert(context: Context, tempCelsius: Int) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val openIntent = PendingIntent.getActivity(
      context, 41, Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_dialog_alert)
      .setContentTitle(s.chargingOverheatNotifTitleFmt(tempCelsius))
      .setContentText(s.chargingOverheatNotifBody)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, CHARGING_OVERHEAT_ID, notification)
  }

  fun showUnplugBudgetSuggestion(context: Context, batteryPercent: Int) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val openIntent = PendingIntent.getActivity(
      context, 42, Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val applyIntent = PendingIntent.getBroadcast(
      context, 43, Intent(context, AlertActionReceiver::class.java).setAction(ACTION_APPLY_UNPLUG_FOCUS),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
      .setContentTitle(s.unplugBudgetTitleFmt(batteryPercent))
      .setContentText(s.unplugBudgetBody)
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .addAction(0, s.unplugBudgetApplyBtn, applyIntent)
      .build()
    safeNotify(context, UNPLUG_BUDGET_ID, notification)
  }

  fun showMindfulGraceEnded(
    context: Context,
    appLabel: String,
    minutes: Int,
    fullScreenIntent: Intent? = null
  ) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val targetIntent = fullScreenIntent ?: Intent(context, MainActivity::class.java)
    val openIntent = PendingIntent.getActivity(
      context,
      44,
      targetIntent,
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_dialog_info)
      .setContentTitle(s.mindfulIntentEndTitleFmt(minutes))
      .setContentText(s.mindfulIntentEndBodyFmt(appLabel))
      .setPriority(if (fullScreenIntent != null) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(openIntent)
    if (fullScreenIntent != null) {
      builder
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setFullScreenIntent(openIntent, true)
    }
    safeNotify(context, MINDFUL_GRACE_END_ID, builder.build())
  }

  fun showUnlockBudgetAlert(context: Context, unlockCount: Int, limit: Int, isOver: Boolean) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val openIntent = PendingIntent.getActivity(
      context, 45, Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val title = if (isOver) s.unlockBudgetOverTitleFmt(unlockCount, limit) else s.unlockBudget80TitleFmt(unlockCount, limit)
    val body = if (isOver) s.unlockBudgetOverBody else s.unlockBudget80Body
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_dialog_info)
      .setContentTitle(title)
      .setContentText(body)
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, UNLOCK_BUDGET_ID, notification)
  }

  fun showCalendarFocusSoftExit(context: Context, title: String) {
    ensureChannel(context)
    val s = AppStrings.fromContext(context)
    val openIntent = PendingIntent.getActivity(
      context, 46, Intent(context, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_menu_today)
      .setContentTitle(s.calFocusSoftExitTitle)
      .setContentText(s.calFocusSoftExitBodyFmt(title))
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setAutoCancel(true)
      .setContentIntent(openIntent)
      .build()
    safeNotify(context, CAL_FOCUS_SOFT_EXIT_ID, notification)
  }
}

class AlertActionReceiver : BroadcastReceiver() {
  private fun notifyFocusLockBlocked(appCtx: Context, actionTag: String) {
    val s = AppStrings.fromContext(appCtx)
    AppLogger.log(appCtx, "Odak Kilidi aktif: widget/bildirim işlemi engellendi ($actionTag)")
    android.os.Handler(android.os.Looper.getMainLooper()).post {
      android.widget.Toast.makeText(appCtx, s.strictLockActiveToast, android.widget.Toast.LENGTH_SHORT).show()
    }
    UltraSaverWidgetProvider.updateAll(appCtx)
  }

  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    val forceUltra = intent.getBooleanExtra(NotificationHelper.EXTRA_FORCE_ULTRA, false)
    val markDailyTrigger = intent.getBooleanExtra(NotificationHelper.EXTRA_MARK_DAILY_TRIGGER, true)
    val appCtx = context.applicationContext
    runAsync {
      val lockMode = SaverPrefs.getFocusLockMode(appCtx)
      when (action) {
        NotificationHelper.ACTION_SNOOZE_15 -> {
          if (FocusLockGuard.isWidgetActionBlocked(lockMode, action)) {
            notifyFocusLockBlocked(appCtx, "SNOOZE")
            return@runAsync
          }
          NotificationHelper.cancelCountdown(appCtx)
          MonitorScheduler.cancelDelayedTrigger(appCtx)
          val snoozeStep = SaverPrefs.getSnoozeStepMinutes(appCtx)
          val ok = SaverPrefs.snoozeMinutes(appCtx, snoozeStep)
          if (ok) {
            MonitorScheduler.scheduleNextCheck(appCtx, snoozeStep * 60_000L)
          }
          UltraSaverWidgetProvider.updateAll(appCtx)
        }
        NotificationHelper.ACTION_TRIGGER_NOW -> {
          NotificationHelper.cancelCountdown(appCtx)
          MonitorScheduler.cancelDelayedTrigger(appCtx)
          val activated = if (forceUltra) {
            UltraSaverAccessibilityService.triggerUltraBatterySaver(appCtx)
          } else {
            UltraSaverAccessibilityService.triggerConfiguredSaver(appCtx)
          }
          if (activated && markDailyTrigger) {
            SaverPrefs.markTriggeredToday(appCtx)
          }
          UltraSaverWidgetProvider.updateAll(appCtx)
        }
        NotificationHelper.ACTION_TOGGLE_VACATION -> {
          val isVacationNow = SaverPrefs.isVacationMode(appCtx)
          val next = !isVacationNow
          if (FocusLockGuard.isWidgetActionBlocked(lockMode, action, isVacationCurrently = isVacationNow)) {
            notifyFocusLockBlocked(appCtx, "VACATION")
            return@runAsync
          }
          if (!next) {
            MonitorScheduler.cancelVacationExpiry(appCtx)
          }
          SaverPrefs.setVacationMode(appCtx, next)
          if (next) {
            NotificationHelper.cancelCountdown(appCtx)
            MonitorScheduler.cancelChecks(appCtx)
            MonitorScheduler.cancelDelayedTrigger(appCtx)
            MonitorScheduler.cancelNightIdleCheck(appCtx)
          } else if (SaverPrefs.isAutoMonitorEnabled(appCtx)) {
            MonitorScheduler.evaluateAndScheduleNext(appCtx)
          }
          UltraSaverWidgetProvider.updateAll(appCtx)
        }
        NotificationHelper.ACTION_TOGGLE_POMODORO -> {
          val now = System.currentTimeMillis()
          val running = SaverPrefs.getPomodoroEndMs(appCtx) > now
          if (FocusLockGuard.isWidgetActionBlocked(lockMode, action, isPomodoroRunning = running)) {
            notifyFocusLockBlocked(appCtx, "POMODORO_STOP")
            return@runAsync
          }
          if (running) {
            MonitorScheduler.cancelPomodoro(appCtx)
          } else {
            MonitorScheduler.startPomodoro(appCtx, 25)
          }
          UltraSaverWidgetProvider.updateAll(appCtx)
        }
        NotificationHelper.ACTION_CAL_SNOOZE_5 -> {
          val instanceKey = intent.getStringExtra(CalendarReminderHelper.EXTRA_INSTANCE_KEY) ?: return@runAsync
          val reminder = ScheduledCalendarReminder(
            eventId = intent.getLongExtra(CalendarReminderHelper.EXTRA_EVENT_ID, -1L),
            instanceKey = instanceKey,
            title = intent.getStringExtra(CalendarReminderHelper.EXTRA_TITLE) ?: "",
            location = intent.getStringExtra(CalendarReminderHelper.EXTRA_LOCATION) ?: "",
            calendarName = intent.getStringExtra(CalendarReminderHelper.EXTRA_CALENDAR_NAME) ?: "Calendar",
            calendarColor = intent.getIntExtra(CalendarReminderHelper.EXTRA_CALENDAR_COLOR, 0xFF3B82F6.toInt()),
            eventStartMs = intent.getLongExtra(CalendarReminderHelper.EXTRA_EVENT_START_MS, System.currentTimeMillis()),
            triggerAtMs = System.currentTimeMillis(),
            isSnoozed = true
          )
          CalendarReminderHelper.snoozeReminder(appCtx, reminder, 5)
        }
        NotificationHelper.ACTION_CAL_DISMISS -> {
          val instanceKey = intent.getStringExtra(CalendarReminderHelper.EXTRA_INSTANCE_KEY) ?: return@runAsync
          CalendarReminderHelper.dismissReminder(appCtx, instanceKey)
        }
        NotificationHelper.ACTION_CYCLE_WIDGET_PROFILE -> {
          if (FocusLockGuard.isWidgetActionBlocked(lockMode, action)) {
            notifyFocusLockBlocked(appCtx, "CYCLE_PROFILE")
            return@runAsync
          }
          val nextProfile = (SaverPrefs.getActiveQuickProfile(appCtx) + 1) % 3
          SaverPrefs.applyQuickProfile(appCtx, nextProfile)
          AppLogger.log(appCtx, "Widget profil döngüsü: #$nextProfile")
          UltraSaverWidgetProvider.updateAll(appCtx)
        }
        NotificationHelper.ACTION_APPLY_UNPLUG_FOCUS -> {
          val currentTarget = SaverPrefs.getTargetMinutes(appCtx)
          if (FocusLockGuard.isWidgetActionBlocked(
              focusLockMode = lockMode,
              action = action,
              currentTargetMinutes = currentTarget,
              newTargetMinutes = SmartConditions.quickProfileTargetMinutes(1)
            )
          ) {
            notifyFocusLockBlocked(appCtx, "UNPLUG_FOCUS")
            return@runAsync
          }
          SaverPrefs.applyQuickProfile(appCtx, 1)
          SaverPrefs.setUnplugBudgetBannerPct(appCtx, 0)
          appCtx.getSystemService(NotificationManager::class.java).cancel(NotificationHelper.UNPLUG_BUDGET_ID)
          AppLogger.log(appCtx, "Şarjdan çekme bütçesi: Odak profili uygulandı")
          UltraSaverWidgetProvider.updateAll(appCtx)
        }
      }
    }
  }
}
