package com.hann.autoultrasaver

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.hann.autoultrasaver.BackgroundWork.runAsync

class MiniSaverWidgetProvider : AppWidgetProvider() {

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

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle
  ) {
    val appCtx = context.applicationContext
    runAsync {
      updateWidgets(appCtx, appWidgetManager, intArrayOf(appWidgetId), knownTodaySeconds = null)
    }
  }

  companion object {
    fun updateAll(context: Context, knownTodaySeconds: Long? = null) {
      val manager = AppWidgetManager.getInstance(context)
      val ids = manager.getAppWidgetIds(
        ComponentName(context, MiniSaverWidgetProvider::class.java)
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

      val isFocusLocked = SaverPrefs.getFocusLockMode(context) != 0
      val lockPrefix = if (isFocusLocked) "🔒 " else ""
      val usageStr = "${formatCompact(todaySec, s)} / ${formatTargetCompact(targetMin, s)}"
      val badgeStr = when {
        isVacation -> "$lockPrefix${s.statusFrozen}"
        triggeredToday -> "$lockPrefix${s.statusDone}"
        isSnoozed -> "$lockPrefix${s.statusSnoozed}"
        autoEnabled -> "$lockPrefix${s.statusActive}"
        else -> "$lockPrefix${s.statusWaiting}"
      }
      val statusStr = when {
        !autoEnabled -> s.widgetOff
        isVacation -> s.widgetFrozen
        triggeredToday -> s.widgetDone
        isSnoozed -> s.snoozedForMin((snoozeRemainingMs / 60_000L + 1L).coerceAtLeast(1L))
        isOverLimit -> s.limitReachedReady
        SaverPrefs.isMiniWidgetShowEta(context) -> {
          val etaMs = System.currentTimeMillis() + (targetSec - todaySec) * 1000L
          "~${java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(etaMs))}"
        }
        else -> s.widgetRemainingFmt(remainingMin)
      }

      val openIntent = PendingIntent.getActivity(
        context,
        110,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
      )

      val style = WidgetStyleHelper.themeSpec(SaverPrefs.getWidgetTheme(context))
      val badge = WidgetStyleHelper.badgeSpec(
        isVacation = isVacation,
        triggeredToday = triggeredToday,
        isSnoozed = isSnoozed,
        autoEnabled = autoEnabled
      )
      val overRed = 0xFFFCA5A5.toInt()

      for (widgetId in widgetIds) {
        val views = RemoteViews(context.packageName, R.layout.widget_mini_saver)
        views.setInt(R.id.mini_widget_root, "setBackgroundResource", style.bgRes)
        views.setTextViewText(R.id.mini_widget_usage, usageStr)
        views.setTextColor(R.id.mini_widget_usage, if (isOverLimit) overRed else Color.WHITE)

        views.setTextViewText(R.id.mini_widget_badge, badgeStr)
        views.setInt(R.id.mini_widget_badge, "setBackgroundResource", badge.bgRes)
        views.setTextColor(R.id.mini_widget_badge, badge.textColor)

        views.setViewVisibility(R.id.mini_widget_progress, if (isOverLimit) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.mini_widget_progress_over, if (isOverLimit) View.VISIBLE else View.GONE)
        views.setProgressBar(R.id.mini_widget_progress, 100, progressPct, false)
        views.setProgressBar(R.id.mini_widget_progress_over, 100, 100, false)

        views.setTextViewText(R.id.mini_widget_status, statusStr)
        views.setTextColor(R.id.mini_widget_status, if (isOverLimit) overRed else style.statusColor)
        views.setOnClickPendingIntent(R.id.mini_widget_root, openIntent)
        manager.updateAppWidget(widgetId, views)
      }
    }

    private fun formatCompact(sec: Long, s: AppStringsData): String {
      val h = sec / 3600
      val m = (sec % 3600) / 60
      val hrShort = s.hrUnit.take(1)
      val minShort = s.minUnit.take(1)
      return if (h > 0) "$h$hrShort $m$minShort" else "$m ${s.minUnit}"
    }

    private fun formatTargetCompact(minutes: Int, s: AppStringsData): String {
      val h = minutes / 60
      val m = minutes % 60
      val hrShort = s.hrUnit.take(1)
      val minShort = s.minUnit.take(1)
      return when {
        h > 0 && m == 0 -> "$h$hrShort"
        h > 0 -> "$h$hrShort $m$minShort"
        else -> "$m ${s.minUnit}"
      }
    }
  }
}
