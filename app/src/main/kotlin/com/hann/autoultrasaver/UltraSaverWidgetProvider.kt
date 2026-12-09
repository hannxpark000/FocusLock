package com.hann.autoultrasaver

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
      if (ids.isEmpty()) return
      updateWidgets(context, manager, ids, knownTodaySeconds)
    }

    private fun updateWidgets(
      context: Context,
      manager: AppWidgetManager,
      widgetIds: IntArray,
      knownTodaySeconds: Long?
    ) {
      val todaySec = knownTodaySeconds ?: UsageStatsHelper.getTodayScreenTimeSeconds(context)
      val targetMin = SaverPrefs.getEffectiveTargetMinutes(context)
      val targetSec = targetMin * 60L
      val remainingMin = ((targetSec - todaySec).coerceAtLeast(0L) / 60L).toInt()
      val isSnoozed = SaverPrefs.getSnoozedUntilMs(context) > System.currentTimeMillis()
      val snoozeStep = SaverPrefs.getSnoozeStepMinutes(context)

      val usageStr = "${formatShort(todaySec)} / ${formatTarget(targetMin)}"
      val statusStr = when {
        !SaverPrefs.isAutoMonitorEnabled(context) -> "Koruma kapalı"
        SaverPrefs.isVacationMode(context) -> "Donduruldu"
        SaverPrefs.wasTriggeredToday(context) -> "Bugün geçildi"
        isSnoozed -> "Ertelendi"
        else -> "$remainingMin dk kaldı"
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

      for (widgetId in widgetIds) {
        val views = RemoteViews(context.packageName, R.layout.widget_ultra_saver)
        views.setTextViewText(R.id.widget_usage, usageStr)
        views.setTextViewText(R.id.widget_status, statusStr)
        views.setTextViewText(R.id.widget_snooze_btn, "$snoozeStep dk Ertele")
        views.setOnClickPendingIntent(R.id.widget_root, openIntent)
        views.setOnClickPendingIntent(R.id.widget_snooze_btn, snoozeIntent)
        manager.updateAppWidget(widgetId, views)
      }
    }

    private fun formatShort(sec: Long): String {
      val h = sec / 3600
      val m = (sec % 3600) / 60
      return if (h > 0) "$h sa $m dk" else "$m dk"
    }

    private fun formatTarget(minutes: Int): String {
      val h = minutes / 60
      val m = minutes % 60
      return when {
        h > 0 && m == 0 -> "$h saat"
        h > 0 -> "$h sa $m dk"
        else -> "$m dk"
      }
    }
  }
}
