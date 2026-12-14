package com.hann.autoultrasaver

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.CalendarContract
import com.hann.autoultrasaver.BackgroundWork.runAsync

object CalendarFocusHelper {
  private const val FOCUS_ALARM_REQ_CODE = 3011

  val DEFAULT_KEYWORDS = listOf(
    "[ders]", "[toplantı]", "[toplanti]", "[meeting]", "[class]", "[lecture]",
    "ders", "toplantı", "meeting"
  )

  private fun normalizeFocusText(raw: String): String =
    OemBatterySaver.normalizeKeywordText(raw).replace('ı', 'i')

  fun matchesFocusRule(
    occ: CalendarEventOccurrence,
    matchBusy: Boolean,
    keywords: List<String> = DEFAULT_KEYWORDS,
    excludeKeywords: List<String> = emptyList()
  ): Boolean {
    if (occ.allDay || occ.isDeclined) return false
    if (occ.endMs <= occ.startMs) return false
    val normalizedTitle = normalizeFocusText(occ.title)
    if (excludeKeywords.any { ex ->
        val trimmed = normalizeFocusText(ex.trim())
        trimmed.isNotEmpty() && normalizedTitle.contains(trimmed)
      }
    ) {
      return false
    }
    if (matchBusy && occ.availability == CalendarContract.Events.AVAILABILITY_BUSY) {
      return true
    }
    return keywords.any { kw ->
      val trimmed = normalizeFocusText(kw.trim())
      trimmed.isNotEmpty() && normalizedTitle.contains(trimmed)
    }
  }

  fun findActiveFocusEvent(
    occurrences: List<CalendarEventOccurrence>,
    nowMs: Long,
    matchBusy: Boolean,
    keywords: List<String> = DEFAULT_KEYWORDS,
    excludeKeywords: List<String> = emptyList(),
    bufferMinutes: Int = 0
  ): CalendarEventOccurrence? {
    val bufferMs = bufferMinutes.coerceIn(0, 30) * 60_000L
    return occurrences
      .filter {
        (it.startMs - bufferMs) <= nowMs &&
          nowMs < it.endMs &&
          matchesFocusRule(it, matchBusy, keywords, excludeKeywords)
      }
      .maxByOrNull { it.endMs }
  }

  fun findNextFocusEvent(
    occurrences: List<CalendarEventOccurrence>,
    nowMs: Long,
    matchBusy: Boolean,
    keywords: List<String> = DEFAULT_KEYWORDS,
    excludeKeywords: List<String> = emptyList(),
    bufferMinutes: Int = 0
  ): CalendarEventOccurrence? {
    val bufferMs = bufferMinutes.coerceIn(0, 30) * 60_000L
    return occurrences
      .filter { (it.startMs - bufferMs) > nowMs && matchesFocusRule(it, matchBusy, keywords, excludeKeywords) }
      .minByOrNull { it.startMs - bufferMs }
  }

  fun evaluateAndSchedule(context: Context) {
    val appCtx = context.applicationContext
    if (!SaverPrefs.isCalendarFocusAutoEnabled(appCtx) ||
      !CalendarReminderHelper.hasCalendarPermission(appCtx)
    ) {
      restoreIfActive(appCtx)
      cancelAlarm(appCtx)
      return
    }

    val nowMs = System.currentTimeMillis()
    val matchBusy = SaverPrefs.isCalendarFocusMatchBusy(appCtx)
    val customKw = SaverPrefs.getCalendarFocusCustomKeywords(appCtx)
    val keywords = (DEFAULT_KEYWORDS + customKw).distinct()
    val excludeKw = SaverPrefs.getCalendarFocusExcludeKeywords(appCtx)
    val bufferMin = SaverPrefs.getCalendarFocusBufferMinutes(appCtx)
    val bufferMs = bufferMin.coerceIn(0, 30) * 60_000L
    val occs = CalendarReminderHelper.queryUpcomingOccurrences(
      context = appCtx,
      selectedCalendarIds = SaverPrefs.getCalendarSelectedIds(appCtx),
      nowMs = nowMs,
      windowHours = 48L,
      includeCalendarReminders = false
    )

    val active = findActiveFocusEvent(occs, nowMs, matchBusy, keywords, excludeKw, bufferMin)
    if (active != null) {
      activateForEvent(appCtx, active)
      scheduleAlarmAt(appCtx, active.endMs)
      return
    }

    // No active matching event -> restore if we had activated earlier
    restoreIfActive(appCtx)

    val next = findNextFocusEvent(occs, nowMs, matchBusy, keywords, excludeKw, bufferMin)
    if (next != null) {
      scheduleAlarmAt(appCtx, (next.startMs - bufferMs).coerceAtLeast(nowMs + 1_000L))
    } else {
      cancelAlarm(appCtx)
    }
  }

  private fun activateForEvent(context: Context, event: CalendarEventOccurrence) {
    val wasActive = SaverPrefs.isCalendarFocusActive(context)
    if (!wasActive) {
      if (SaverPrefs.isCalendarFocusAutoDnd(context) &&
        UltraSaverAccessibilityService.hasDndAccess(context)
      ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val prevFilter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        SaverPrefs.setCalendarFocusPrevDndFilter(context, prevFilter)
        UltraSaverAccessibilityService.setDndEnabled(context, true)
      } else {
        SaverPrefs.setCalendarFocusPrevDndFilter(context, -1)
      }

      if (SaverPrefs.isCalendarFocusAutoLock(context)) {
        val currentLock = SaverPrefs.getFocusLockMode(context)
        SaverPrefs.setCalendarFocusPrevLockMode(context, currentLock)
        if (currentLock == 0) {
          // Activate Math Focus Lock during meeting/class if no lock was set
          SaverPrefs.setFocusLockMode(context, 1)
        }
      } else {
        SaverPrefs.setCalendarFocusPrevLockMode(context, -1)
      }
      AppLogger.log(context, "Takvim Odak Otomasyonu başladı: ${event.title}")
    }
    SaverPrefs.setCalendarFocusActive(context, true, event.title, event.endMs)
  }

  fun restoreIfActive(context: Context) {
    if (!SaverPrefs.isCalendarFocusActive(context)) return
    val endedTitle = SaverPrefs.getCalendarFocusActiveTitle(context)
    val breatherActive = SaverPrefs.getEmergencyBreatherEndMs(context) > System.currentTimeMillis()

    val prevDnd = SaverPrefs.getCalendarFocusPrevDndFilter(context)
    if (breatherActive) {
      if (prevDnd >= 0) {
        SaverPrefs.setEmergencyBreatherPrevDndFilter(context, prevDnd)
      }
    } else if (prevDnd >= 0 && UltraSaverAccessibilityService.hasDndAccess(context)) {
      try {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.setInterruptionFilter(prevDnd)
      } catch (_: Exception) {
      }
    }
    SaverPrefs.setCalendarFocusPrevDndFilter(context, -1)

    val prevLock = SaverPrefs.getCalendarFocusPrevLockMode(context)
    if (breatherActive) {
      if (prevLock >= 0) {
        SaverPrefs.setEmergencyBreatherPrevLockMode(context, prevLock)
      }
    } else if (prevLock >= 0) {
      SaverPrefs.setFocusLockMode(context, prevLock)
    }
    SaverPrefs.setCalendarFocusPrevLockMode(context, -1)

    SaverPrefs.setCalendarFocusActive(context, false, "", 0L)
    if (SaverPrefs.isCalendarFocusSoftExitEnabled(context) && endedTitle.isNotBlank()) {
      NotificationHelper.showCalendarFocusSoftExit(context, endedTitle)
    }
    AppLogger.log(context, "Takvim Odak Otomasyonu sona erdi, ayarlar geri alındı")
  }

  private fun scheduleAlarmAt(context: Context, triggerAtMs: Long) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      FOCUS_ALARM_REQ_CODE,
      Intent(context, CalendarFocusReceiver::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val safeAt = triggerAtMs.coerceAtLeast(System.currentTimeMillis() + 1_000L)
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeAt, pi)
      } else {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeAt, pi)
      }
    } catch (_: SecurityException) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeAt, pi)
    }
  }

  fun cancelAlarm(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      FOCUS_ALARM_REQ_CODE,
      Intent(context, CalendarFocusReceiver::class.java),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) am.cancel(pi)
  }
}

class CalendarFocusReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    runAsync {
      CalendarFocusHelper.evaluateAndSchedule(appCtx)
      UltraSaverWidgetProvider.updateAll(appCtx)
    }
  }
}
