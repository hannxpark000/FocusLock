package com.hann.autoultrasaver

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.hann.autoultrasaver.BackgroundWork.runAsync

class UltraSaverWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray
  ) {
    if (appWidgetIds.isEmpty()) return
    val appCtx = context.applicationContext
    val idsCopy = appWidgetIds.copyOf()
    runAsync {
      updateWidgets(appCtx, appWidgetManager, idsCopy, knownTodaySeconds = null)
    }
  }

  companion object {
    fun updateAll(context: Context, knownTodaySeconds: Long? = null) {
      val manager = AppWidgetManager.getInstance(context)
      val ids = manager.getAppWidgetIds(
        ComponentName(context, UltraSaverWidgetProvider::class.java)
      )
      val miniIds = manager.getAppWidgetIds(
        ComponentName(context, MiniSaverWidgetProvider::class.java)
      )
      if (ids.isEmpty() && miniIds.isEmpty()) return
      val todaySec = knownTodaySeconds ?: UsageStatsHelper.getTodayScreenTimeSeconds(context)
      if (ids.isNotEmpty()) {
        updateWidgets(context, manager, ids, todaySec)
      }
      if (miniIds.isNotEmpty()) {
        MiniSaverWidgetProvider.updateAll(context, todaySec)
      }
    }

    private fun updateWidgets(
      context: Context,
      manager: AppWidgetManager,
      widgetIds: IntArray,
      knownTodaySeconds: Long?
    ) {
      val s = AppStrings.fromContext(context)
      val todaySec = knownTodaySeconds ?: UsageStatsHelper.getTodayScreenTimeSeconds(context)
      val targetMin = SaverPrefs.getEffectiveTargetMinutes(context)
      val targetSec = (targetMin * 60L).coerceAtLeast(1L)
      val progressPct = ((todaySec * 100L) / targetSec).toInt().coerceIn(0, 100)
      val isOverLimit = todaySec >= targetSec
      val remainingMin = ((targetSec - todaySec).coerceAtLeast(0L) / 60L).toInt()
      val snoozeRemainingMs = SaverPrefs.getSnoozedUntilMs(context) - System.currentTimeMillis()
      val isSnoozed = snoozeRemainingMs > 0L
      val autoEnabled = SaverPrefs.isAutoMonitorEnabled(context)
      val isVacation = SaverPrefs.isVacationMode(context)
      val triggeredToday = SaverPrefs.wasTriggeredToday(context)
      val snoozeStep = SaverPrefs.getSnoozeStepMinutes(context)
      val canSnooze = SaverPrefs.canSnoozeToday(context)

      val usageStr = "${formatShort(todaySec, s)} / ${formatTarget(targetMin, s)}"
      val badgeStr = when {
        isVacation -> s.statusFrozen
        triggeredToday -> s.statusDone
        isSnoozed -> s.statusSnoozed
        autoEnabled -> s.statusActive
        else -> s.statusWaiting
      }
      val statusStr = when {
        !autoEnabled -> s.widgetOff
        isVacation -> s.widgetFrozen
        triggeredToday -> s.widgetDone
        isSnoozed -> s.snoozedForMin((snoozeRemainingMs / 60_000L + 1L).coerceAtLeast(1L))
        isOverLimit -> s.limitReachedReady
        else -> s.widgetRemainingFmt(remainingMin)
      }

      val openIntent = PendingIntent.getActivity(
        context,
        100,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
      )
      val snoozeIntent = PendingIntent.getBroadcast(
        context,
        101,
        Intent(context, AlertActionReceiver::class.java).setAction(NotificationHelper.ACTION_SNOOZE_15),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
      )
      val freezeIntent = PendingIntent.getBroadcast(
        context,
        102,
        Intent(context, AlertActionReceiver::class.java).setAction(NotificationHelper.ACTION_TOGGLE_VACATION),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
      )
      val pomodoroRunning = SaverPrefs.getPomodoroEndMs(context) > System.currentTimeMillis()
      val pomodoroIntent = PendingIntent.getBroadcast(
        context,
        103,
        Intent(context, AlertActionReceiver::class.java).setAction(NotificationHelper.ACTION_TOGGLE_POMODORO),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
      )

      val bgRes = when (SaverPrefs.getWidgetTheme(context)) {
        1 -> R.drawable.widget_bg_amoled
        2 -> R.drawable.widget_bg_glass
        else -> R.drawable.widget_bg
      }

      for (widgetId in widgetIds) {
        val views = RemoteViews(context.packageName, R.layout.widget_ultra_saver)
        views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
        views.setTextViewText(R.id.widget_title, s.appName)
        views.setTextViewText(R.id.widget_badge, badgeStr)
        views.setTextViewText(R.id.widget_usage, usageStr)
        views.setTextColor(
          R.id.widget_usage,
          if (isOverLimit) Color.parseColor("#FFFCA5A5") else Color.WHITE
        )
        views.setProgressBar(R.id.widget_progress, 100, progressPct, false)
        views.setTextViewText(R.id.widget_status, statusStr)
        views.setTextViewText(
          R.id.widget_pomodoro_btn,
          if (pomodoroRunning) s.widgetPomodoroStopBtn else s.widgetPomodoroStartBtn
        )
        views.setTextViewText(
          R.id.widget_freeze_btn,
          if (isVacation) s.widgetUnfreezeBtn else s.widgetFreezeBtn
        )
        views.setViewVisibility(
          R.id.widget_snooze_btn,
          if (canSnooze && !triggeredToday && !isSnoozed) View.VISIBLE else View.GONE
        )
        views.setTextViewText(R.id.widget_snooze_btn, s.snoozeBtnFmt(snoozeStep))
        views.setOnClickPendingIntent(R.id.widget_root, openIntent)
        views.setOnClickPendingIntent(R.id.widget_pomodoro_btn, pomodoroIntent)
        views.setOnClickPendingIntent(R.id.widget_freeze_btn, freezeIntent)
        views.setOnClickPendingIntent(R.id.widget_snooze_btn, snoozeIntent)
        manager.updateAppWidget(widgetId, views)
      }
    }

    private fun formatShort(sec: Long, s: AppStringsData): String {
      val h = sec / 3600
      val m = (sec % 3600) / 60
      return if (h > 0) "$h ${s.hrUnit} $m ${s.minUnit}" else "$m ${s.minUnit}"
    }

    private fun formatTarget(minutes: Int, s: AppStringsData): String {
      val h = minutes / 60
      val m = minutes % 60
      return when {
        h > 0 && m == 0 -> "$h ${s.hrFullUnit}"
        h > 0 -> "$h ${s.hrUnit} $m ${s.minUnit}"
        else -> "$m ${s.minUnit}"
      }
    }
  }
}
