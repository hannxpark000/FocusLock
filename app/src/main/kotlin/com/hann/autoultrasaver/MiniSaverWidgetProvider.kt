package com.hann.autoultrasaver

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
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

      val usageStr = "${formatCompact(todaySec, s)} / ${formatTargetCompact(targetMin, s)}"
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

      val bgRes = when (SaverPrefs.getWidgetTheme(context)) {
        1 -> R.drawable.widget_bg_amoled
        2 -> R.drawable.widget_bg_glass
        else -> R.drawable.widget_bg
      }

      for (widgetId in widgetIds) {
        val views = RemoteViews(context.packageName, R.layout.widget_mini_saver)
        views.setInt(R.id.mini_widget_root, "setBackgroundResource", bgRes)
        views.setTextViewText(R.id.mini_widget_usage, usageStr)
        views.setTextColor(
          R.id.mini_widget_usage,
          if (isOverLimit) Color.parseColor("#FFFCA5A5") else Color.WHITE
        )
        views.setTextViewText(R.id.mini_widget_badge, badgeStr)
        views.setProgressBar(R.id.mini_widget_progress, 100, progressPct, false)
        views.setTextViewText(R.id.mini_widget_status, statusStr)
        views.setOnClickPendingIntent(R.id.mini_widget_root, openIntent)
        manager.updateAppWidget(widgetId, views)
      }
    }

    private fun formatCompact(sec: Long, s: AppStringsData): String {
      val h = sec / 3600
      val m = (sec % 3600) / 60
      return if (h > 0) "$h${s.hrUnit} $m${s.minUnit}" else "$m ${s.minUnit}"
    }

    private fun formatTargetCompact(minutes: Int, s: AppStringsData): String {
      val h = minutes / 60
      val m = minutes % 60
      return when {
        h > 0 && m == 0 -> "$h ${s.hrFullUnit}"
        h > 0 -> "$h${s.hrUnit} $m${s.minUnit}"
        else -> "$m ${s.minUnit}"
      }
    }
  }
}
