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

internal data class WidgetThemeSpec(
  val bgRes: Int,
  val pillRes: Int,
  val titleColor: Int,
  val metaColor: Int,
  val statusColor: Int
)

internal data class WidgetBadgeSpec(
  val bgRes: Int,
  val textColor: Int
)

internal object WidgetStyleHelper {
  fun themeSpec(theme: Int): WidgetThemeSpec = when (theme) {
    1 -> WidgetThemeSpec(
      bgRes = R.drawable.widget_bg_amoled,
      pillRes = R.drawable.widget_pill_amoled,
      titleColor = 0xFF6EE7B7.toInt(),
      metaColor = 0xFFE2E8F0.toInt(),
      statusColor = 0xFFE2E8F0.toInt()
    )
    2 -> WidgetThemeSpec(
      bgRes = R.drawable.widget_bg_glass,
      pillRes = R.drawable.widget_pill_glass,
      titleColor = 0xFFA7F3D0.toInt(),
      metaColor = 0xFFD1FAE5.toInt(),
      statusColor = 0xFFE6FFFA.toInt()
    )
    else -> WidgetThemeSpec(
      bgRes = R.drawable.widget_bg,
      pillRes = R.drawable.widget_pill_emerald,
      titleColor = 0xFFA7F3D0.toInt(),
      metaColor = 0xFFD1FAE5.toInt(),
      statusColor = 0xFFD1FAE5.toInt()
    )
  }

  fun badgeSpec(
    isVacation: Boolean,
    triggeredToday: Boolean,
    isSnoozed: Boolean,
    autoEnabled: Boolean
  ): WidgetBadgeSpec = when {
    isVacation -> WidgetBadgeSpec(
      bgRes = R.drawable.widget_badge_frozen,
      textColor = 0xFFE0F2FE.toInt()
    )
    triggeredToday -> WidgetBadgeSpec(
      bgRes = R.drawable.widget_badge_done,
      textColor = 0xFFFEE2E2.toInt()
    )
    isSnoozed -> WidgetBadgeSpec(
      bgRes = R.drawable.widget_badge_snoozed,
      textColor = 0xFFFEF3C7.toInt()
    )
    autoEnabled -> WidgetBadgeSpec(
      bgRes = R.drawable.widget_badge_active,
      textColor = 0xFFD1FAE5.toInt()
    )
    else -> WidgetBadgeSpec(
      bgRes = R.drawable.widget_badge_waiting,
      textColor = 0xFFE2E8F0.toInt()
    )
  }
}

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
        ComponentName(context, UltraSaverWidgetProvider::class.java)
      )
      val miniIds = manager.getAppWidgetIds(
        ComponentName(context, MiniSaverWidgetProvider::class.java)
      )
      if (ids.isEmpty() && miniIds.isEmpty()) return
      val hasAccess = UsageStatsHelper.hasUsageAccess(context)
      val insights = if (ids.isNotEmpty() && hasAccess) {
        UsageStatsHelper.getTodayInsights(context, topLimit = 0)
      } else {
        null
      }
      val todaySec = knownTodaySeconds
        ?: insights?.totalSeconds
        ?: UsageStatsHelper.getTodayScreenTimeSeconds(context)
      if (ids.isNotEmpty()) {
        updateWidgets(context, manager, ids, todaySec, insights)
      }
      if (miniIds.isNotEmpty()) {
        MiniSaverWidgetProvider.updateAll(context, todaySec)
      }
    }

    private fun updateWidgets(
      context: Context,
      manager: AppWidgetManager,
      widgetIds: IntArray,
      knownTodaySeconds: Long?,
      knownInsights: TodayInsights? = null
    ) {
      val s = AppStrings.fromContext(context)
      val hasAccess = UsageStatsHelper.hasUsageAccess(context)
      val insights = knownInsights ?: if (hasAccess) {
        UsageStatsHelper.getTodayInsights(context, topLimit = 0)
      } else {
        null
      }
      val todaySec = knownTodaySeconds ?: insights?.totalSeconds ?: 0L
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
      val focusLockMode = SaverPrefs.getFocusLockMode(context)
      val isFocusLocked = focusLockMode != 0
      val canSnooze = SaverPrefs.canSnoozeToday(context) && !isFocusLocked

      val streakDays = if (hasAccess) SaverPrefs.getStoredStreakDays(context) else 0
      val usageRatio = (todaySec.toFloat() / targetSec.toFloat()).coerceAtLeast(0f)
      val samiraMood = CatMood.fromUsageRatio(usageRatio)
      val showSamiraBadge = SaverPrefs.isWidgetShowSamiraBadge(context)
      val samiraBadgeText = if (showSamiraBadge) {
        val rankEmoji = StreakRankHelper.currentTier(streakDays)?.emoji ?: "🌱"
        val moodEmoji = when (samiraMood) {
          CatMood.HAPPY -> "😺 ${s.samiraMoodHappy}"
          CatMood.ALERT -> "😼 ${s.samiraMoodAlert}"
          CatMood.SLEEPY -> "😴 ${s.samiraMoodSleepy}"
        }
        val catLabel = SaverPrefs.getCatName(context).takeIf { it.isNotBlank() }?.let { "$it · " } ?: ""
        "$rankEmoji $catLabel$moodEmoji"
      } else null

      val showNextCal = SaverPrefs.isWidgetShowNextCalendar(context)
      val nextCalText = if (showNextCal && CalendarReminderHelper.hasCalendarPermission(context)) {
        val nextRem = CalendarReminderHelper.findNextReminder(context)
        nextRem?.let { "📅 ${CalendarReminderHelper.formatShortTime(it.eventStartMs)} · ${it.title}" }
      } else null
      val focusScore = if (hasAccess && insights != null) {
        StreakRankHelper.computeFocusScore(
          elapsedSeconds = todaySec,
          targetSeconds = targetSec,
          unlockCount = insights.unlockCount,
          avgSessionMinutes = insights.avgSessionMinutes,
          streakDays = streakDays
        )
      } else {
        null
      }
      val metaStr = if (focusScore != null) "🔥 $streakDays · ★ $focusScore" else null

      val usageStr = "${formatShort(todaySec, s)} / ${formatTarget(targetMin, s)}"
      val activeProfile = SaverPrefs.getActiveQuickProfile(context)
      val profileSuffix = when (activeProfile) {
        1 -> " · ${s.profileFocus}"
        2 -> " · ${s.profileTravel}"
        else -> ""
      }
      val lockPrefix = if (isFocusLocked) "🔒 " else ""
      val badgeStr = when {
        isVacation -> "$lockPrefix${s.statusFrozen}"
        triggeredToday -> "$lockPrefix${s.statusDone}"
        isSnoozed -> "$lockPrefix${s.statusSnoozed}"
        autoEnabled -> "$lockPrefix${s.statusActive}$profileSuffix"
        else -> "$lockPrefix${s.statusWaiting}$profileSuffix"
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
      val cycleProfileIntent = PendingIntent.getBroadcast(
        context,
        104,
        Intent(context, AlertActionReceiver::class.java).setAction(NotificationHelper.ACTION_CYCLE_WIDGET_PROFILE),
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
        val options = manager.getAppWidgetOptions(widgetId)
        val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val showMeta = metaStr != null && (minWidthDp == 0 || minWidthDp >= 220)

        val views = RemoteViews(context.packageName, R.layout.widget_ultra_saver)
        views.setInt(R.id.widget_root, "setBackgroundResource", style.bgRes)
        views.setTextViewText(R.id.widget_title, s.appName)
        views.setTextColor(R.id.widget_title, style.titleColor)

        views.setViewVisibility(R.id.widget_meta, if (showMeta) View.VISIBLE else View.GONE)
        if (metaStr != null) {
          views.setTextViewText(R.id.widget_meta, metaStr)
          views.setTextColor(R.id.widget_meta, style.metaColor)
        }

        views.setTextViewText(R.id.widget_badge, badgeStr)
        views.setInt(R.id.widget_badge, "setBackgroundResource", badge.bgRes)
        views.setTextColor(R.id.widget_badge, badge.textColor)

        views.setTextViewText(R.id.widget_usage, usageStr)
        views.setTextColor(R.id.widget_usage, if (isOverLimit) overRed else Color.WHITE)

        views.setTextViewText(R.id.widget_status, statusStr)
        views.setTextColor(R.id.widget_status, if (isOverLimit) overRed else style.statusColor)

        views.setViewVisibility(R.id.widget_progress, if (isOverLimit) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_progress_over, if (isOverLimit) View.VISIBLE else View.GONE)
        views.setProgressBar(R.id.widget_progress, 100, progressPct, false)
        views.setProgressBar(R.id.widget_progress_over, 100, 100, false)

        val showExtraRow = (nextCalText != null) || (samiraBadgeText != null)
        views.setViewVisibility(R.id.widget_extra_row, if (showExtraRow) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_calendar_next, if (nextCalText != null) View.VISIBLE else View.GONE)
        if (nextCalText != null) {
          views.setTextViewText(R.id.widget_calendar_next, nextCalText)
          views.setTextColor(R.id.widget_calendar_next, style.metaColor)
        }
        views.setViewVisibility(R.id.widget_samira_badge, if (samiraBadgeText != null) View.VISIBLE else View.GONE)
        if (samiraBadgeText != null) {
          views.setTextViewText(R.id.widget_samira_badge, samiraBadgeText)
          views.setTextColor(R.id.widget_samira_badge, style.titleColor)
        }

        views.setInt(
          R.id.widget_pomodoro_btn,
          "setBackgroundResource",
          if (pomodoroRunning) R.drawable.widget_btn_active_amber else style.pillRes
        )
        views.setTextViewText(
          R.id.widget_pomodoro_btn,
          if (pomodoroRunning) s.widgetPomodoroStopBtn else s.widgetPomodoroStartBtn
        )
        views.setInt(
          R.id.widget_freeze_btn,
          "setBackgroundResource",
          if (isVacation) R.drawable.widget_btn_active_cyan else style.pillRes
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
        views.setOnClickPendingIntent(R.id.widget_badge, cycleProfileIntent)
        views.setOnClickPendingIntent(R.id.widget_title, cycleProfileIntent)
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
