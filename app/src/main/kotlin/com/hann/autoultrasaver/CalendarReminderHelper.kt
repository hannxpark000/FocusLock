package com.hann.autoultrasaver

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.CalendarContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.hann.autoultrasaver.BackgroundWork.runAsync
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CalendarAccountInfo(
  val id: Long,
  val displayName: String,
  val accountName: String,
  val accountType: String,
  val color: Int,
  val isGoogle: Boolean
)

data class CalendarEventOccurrence(
  val eventId: Long,
  val title: String,
  val location: String,
  val startMs: Long,
  val endMs: Long,
  val allDay: Boolean,
  val calendarId: Long,
  val calendarName: String,
  val calendarColor: Int,
  val reminderMinutesList: List<Int> = emptyList(),
  val isDeclined: Boolean = false,
  val availability: Int = CalendarContract.Events.AVAILABILITY_BUSY
) {
  val instanceKey: String get() = "${eventId}_${startMs}"
}

data class ScheduledCalendarReminder(
  val eventId: Long,
  val instanceKey: String,
  val title: String,
  val location: String,
  val calendarName: String,
  val calendarColor: Int,
  val eventStartMs: Long,
  val triggerAtMs: Long,
  val isSnoozed: Boolean = false
)

object CalendarReminderTtsTiming {
  const val TTS_DELAY_AFTER_ALARM_MS = 3_000L
  const val TTS_RESUME_FALLBACK_MS = 12_000L

  fun computeTtsDelayMs(soundEnabled: Boolean, ttsEnabled: Boolean): Long {
    if (!ttsEnabled) return -1L
    return if (soundEnabled) TTS_DELAY_AFTER_ALARM_MS else 0L
  }

  fun shouldResumeAlarmAfterTts(
    soundEnabled: Boolean,
    alertsStopped: Boolean,
    actionHandled: Boolean,
    nowMs: Long,
    alertTimeoutAtMs: Long
  ): Boolean {
    return soundEnabled && !alertsStopped && !actionHandled && nowMs < alertTimeoutAtMs
  }
}

object CalendarReminderHelper {
  private const val ALARM_REQ_CODE = 3010
  private const val DEFAULT_CALENDAR_COLOR = 0xFF3B82F6.toInt()
  private const val WINDOW_HOURS = 48L
  private const val GRACE_WINDOW_MS = 120_000L

  const val EXTRA_EVENT_ID = "cal_event_id"
  const val EXTRA_INSTANCE_KEY = "cal_instance_key"
  const val EXTRA_TITLE = "cal_title"
  const val EXTRA_LOCATION = "cal_location"
  const val EXTRA_CALENDAR_NAME = "cal_calendar_name"
  const val EXTRA_CALENDAR_COLOR = "cal_calendar_color"
  const val EXTRA_EVENT_START_MS = "cal_event_start_ms"
  const val EXTRA_TRIGGER_AT_MS = "cal_trigger_at_ms"
  const val EXTRA_IS_SNOOZED = "cal_is_snoozed"

  fun computeReminderTriggerTimes(
    occurrence: CalendarEventOccurrence,
    leadMinutesSetting: Int
  ): List<Long> {
    if (leadMinutesSetting >= 0) {
      return listOf(occurrence.startMs - leadMinutesSetting * 60_000L)
    }
    if (occurrence.reminderMinutesList.isNotEmpty()) {
      return occurrence.reminderMinutesList
        .map { it.coerceAtLeast(0) }
        .distinct()
        .map { min -> occurrence.startMs - min * 60_000L }
    }
    return listOf(occurrence.startMs)
  }

  fun selectNextReminder(
    occurrences: List<CalendarEventOccurrence>,
    snoozedReminder: ScheduledCalendarReminder?,
    leadMinutesSetting: Int,
    dismissedKeys: Set<String>,
    nowMs: Long,
    graceWindowMs: Long = GRACE_WINDOW_MS,
    windowHours: Long = WINDOW_HOURS,
    excludedKeys: Set<String> = emptySet(),
    firedTriggerKeys: Set<String> = emptySet()
  ): ScheduledCalendarReminder? {
    val minTrigger = nowMs - graceWindowMs
    val maxTrigger = nowMs + windowHours * 3_600_000L
    val candidates = mutableListOf<ScheduledCalendarReminder>()

    for (occ in occurrences) {
      if (occ.allDay || occ.isDeclined) continue
      val key = occ.instanceKey
      if (dismissedKeys.contains(key) || excludedKeys.contains(key)) continue
      val triggers = computeReminderTriggerTimes(occ, leadMinutesSetting)
      for (triggerAt in triggers) {
        if (firedTriggerKeys.contains("$key|$triggerAt")) continue
        if (triggerAt in minTrigger..maxTrigger) {
          candidates.add(
            ScheduledCalendarReminder(
              eventId = occ.eventId,
              instanceKey = key,
              title = occ.title.ifBlank { "(Untitled)" },
              location = occ.location,
              calendarName = occ.calendarName,
              calendarColor = occ.calendarColor,
              eventStartMs = occ.startMs,
              triggerAtMs = triggerAt,
              isSnoozed = false
            )
          )
        }
      }
    }

    if (snoozedReminder != null &&
      !dismissedKeys.contains(snoozedReminder.instanceKey) &&
      !excludedKeys.contains(snoozedReminder.instanceKey) &&
      !firedTriggerKeys.contains("${snoozedReminder.instanceKey}|${snoozedReminder.triggerAtMs}") &&
      snoozedReminder.triggerAtMs in minTrigger..maxTrigger
    ) {
      candidates.add(snoozedReminder)
    }

    return candidates.minWithOrNull(
      compareBy<ScheduledCalendarReminder> { it.triggerAtMs }
        .thenBy { it.eventStartMs }
        .thenBy { it.eventId }
    )
  }

  fun formatRemainingOrElapsedLabel(
    eventStartMs: Long,
    nowMs: Long,
    s: AppStringsData
  ): String {
    val diffMs = eventStartMs - nowMs
    val diffSec = diffMs / 1000L
    if (diffSec in -59L..59L) {
      return s.calRemStartingNow
    }
    if (diffMs > 0L) {
      val mins = ((diffMs + 59_999L) / 60_000L).coerceAtLeast(1L)
      return if (mins >= 60L) {
        s.calRemStartsInHoursMinFmt(mins / 60L, mins % 60L)
      } else {
        s.calRemStartsInMinFmt(mins)
      }
    }
    val elapsedMins = ((-diffMs) / 60_000L).coerceAtLeast(1L)
    return s.calRemElapsedMinFmt(elapsedMins)
  }

  fun hasCalendarPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.READ_CALENDAR
    ) == PackageManager.PERMISSION_GRANTED

  fun canUseFullScreenIntent(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
    val nm = context.getSystemService(NotificationManager::class.java) ?: return true
    return nm.canUseFullScreenIntent()
  }

  fun openFullScreenIntentSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
    val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
      data = Uri.parse("package:${context.packageName}")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
      context.startActivity(intent)
    } catch (_: Exception) {
      try {
        context.startActivity(
          Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        )
      } catch (_: Exception) {
      }
    }
  }

  fun loadAvailableCalendars(context: Context): List<CalendarAccountInfo> {
    if (!hasCalendarPermission(context)) return emptyList()
    val result = mutableListOf<CalendarAccountInfo>()
    val projection = arrayOf(
      CalendarContract.Calendars._ID,
      CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
      CalendarContract.Calendars.ACCOUNT_NAME,
      CalendarContract.Calendars.ACCOUNT_TYPE,
      CalendarContract.Calendars.CALENDAR_COLOR,
      CalendarContract.Calendars.VISIBLE
    )
    try {
      context.contentResolver.query(
        CalendarContract.Calendars.CONTENT_URI,
        projection,
        "${CalendarContract.Calendars.VISIBLE} = 1",
        null,
        "${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
      )?.use { cursor ->
        val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
        val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
        val accNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
        val accTypeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
        val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
        while (cursor.moveToNext()) {
          val accType = cursor.getString(accTypeIdx) ?: ""
          val isGoogle = accType.equals("com.google", ignoreCase = true)
          result.add(
            CalendarAccountInfo(
              id = cursor.getLong(idIdx),
              displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: "Calendar",
              accountName = cursor.getString(accNameIdx) ?: "",
              accountType = accType,
              color = if (cursor.isNull(colorIdx)) DEFAULT_CALENDAR_COLOR else cursor.getInt(colorIdx),
              isGoogle = isGoogle
            )
          )
        }
      }
    } catch (_: SecurityException) {
    } catch (_: Exception) {
    }
    return result.sortedWith(compareByDescending<CalendarAccountInfo> { it.isGoogle }.thenBy { it.displayName.lowercase() })
  }

  fun queryUpcomingOccurrences(
    context: Context,
    selectedCalendarIds: Set<String>,
    nowMs: Long = System.currentTimeMillis(),
    windowHours: Long = WINDOW_HOURS,
    includeCalendarReminders: Boolean = true
  ): List<CalendarEventOccurrence> {
    if (!hasCalendarPermission(context)) return emptyList()

    val calendars = loadAvailableCalendars(context)
    val allowedCalendarIds: Set<Long> = when {
      selectedCalendarIds.isNotEmpty() -> selectedCalendarIds.mapNotNull { it.toLongOrNull() }.toSet()
      calendars.any { it.isGoogle } -> calendars.filter { it.isGoogle }.map { it.id }.toSet()
      else -> calendars.map { it.id }.toSet()
    }
    if (allowedCalendarIds.isEmpty()) return emptyList()

    val calMetaMap = calendars.associateBy { it.id }
    val beginMs = nowMs - 15 * 60_000L
    val endMs = nowMs + windowHours * 3_600_000L
    val projection = arrayOf(
      CalendarContract.Instances.EVENT_ID,
      CalendarContract.Instances.TITLE,
      CalendarContract.Instances.EVENT_LOCATION,
      CalendarContract.Instances.BEGIN,
      CalendarContract.Instances.END,
      CalendarContract.Instances.ALL_DAY,
      CalendarContract.Instances.CALENDAR_ID,
      CalendarContract.Instances.SELF_ATTENDEE_STATUS,
      CalendarContract.Instances.STATUS,
      CalendarContract.Instances.AVAILABILITY
    )

    val rawOccurrences = mutableListOf<CalendarEventOccurrence>()
    try {
      val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
      ContentUris.appendId(builder, beginMs)
      ContentUris.appendId(builder, endMs)
      context.contentResolver.query(
        builder.build(),
        projection,
        null,
        null,
        "${CalendarContract.Instances.BEGIN} ASC"
      )?.use { cursor ->
        val eventIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
        val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
        val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
        val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
        val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
        val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
        val calIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
        val statusIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.SELF_ATTENDEE_STATUS)
        val eventStatusIdx = cursor.getColumnIndex(CalendarContract.Instances.STATUS)
        val availIdx = cursor.getColumnIndex(CalendarContract.Instances.AVAILABILITY)

        while (cursor.moveToNext()) {
          val calId = cursor.getLong(calIdIdx)
          if (!allowedCalendarIds.contains(calId)) continue
          if (eventStatusIdx >= 0 && !cursor.isNull(eventStatusIdx) &&
            cursor.getInt(eventStatusIdx) == CalendarContract.Events.STATUS_CANCELED
          ) continue
          val allDay = cursor.getInt(allDayIdx) == 1
          val status = if (cursor.isNull(statusIdx)) 0 else cursor.getInt(statusIdx)
          val isDeclined = status == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
          val avail = if (availIdx >= 0 && !cursor.isNull(availIdx)) cursor.getInt(availIdx) else CalendarContract.Events.AVAILABILITY_BUSY
          val meta = calMetaMap[calId]
          rawOccurrences.add(
            CalendarEventOccurrence(
              eventId = cursor.getLong(eventIdIdx),
              title = cursor.getString(titleIdx) ?: "",
              location = cursor.getString(locIdx) ?: "",
              startMs = cursor.getLong(beginIdx),
              endMs = cursor.getLong(endIdx),
              allDay = allDay,
              calendarId = calId,
              calendarName = meta?.displayName ?: "Calendar",
              calendarColor = meta?.color ?: DEFAULT_CALENDAR_COLOR,
              isDeclined = isDeclined,
              availability = avail
            )
          )
        }
      }
    } catch (_: SecurityException) {
    } catch (_: Exception) {
    }

    if (!includeCalendarReminders || rawOccurrences.isEmpty()) {
      return rawOccurrences
    }

    val eventIds = rawOccurrences.map { it.eventId }.distinct()
    val remindersByEvent = queryRemindersForEvents(context, eventIds)

    return rawOccurrences.map { occ ->
      occ.copy(reminderMinutesList = remindersByEvent[occ.eventId].orEmpty())
    }
  }

  private fun queryRemindersForEvents(context: Context, eventIds: List<Long>): Map<Long, List<Int>> {
    val result = mutableMapOf<Long, MutableList<Int>>()
    for (chunk in eventIds.chunked(100)) {
      if (chunk.isEmpty()) continue
      val placeholders = chunk.joinToString(",") { "?" }
      val args = chunk.map { it.toString() }.toTypedArray()
      try {
        context.contentResolver.query(
          CalendarContract.Reminders.CONTENT_URI,
          arrayOf(
            CalendarContract.Reminders.EVENT_ID,
            CalendarContract.Reminders.MINUTES,
            CalendarContract.Reminders.METHOD
          ),
          "${CalendarContract.Reminders.EVENT_ID} IN ($placeholders)",
          args,
          null
        )?.use { cursor ->
          val eventIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Reminders.EVENT_ID)
          val minIdx = cursor.getColumnIndexOrThrow(CalendarContract.Reminders.MINUTES)
          val methodIdx = cursor.getColumnIndexOrThrow(CalendarContract.Reminders.METHOD)
          while (cursor.moveToNext()) {
            val method = if (cursor.isNull(methodIdx)) CalendarContract.Reminders.METHOD_DEFAULT else cursor.getInt(methodIdx)
            if (method == CalendarContract.Reminders.METHOD_SMS || method == CalendarContract.Reminders.METHOD_EMAIL) continue
            val m = cursor.getInt(minIdx)
            if (m >= 0) {
              val eid = cursor.getLong(eventIdIdx)
              result.getOrPut(eid) { mutableListOf() }.add(m)
            }
          }
        }
      } catch (_: SecurityException) {
      } catch (_: Exception) {
      }
    }
    return result
  }

  fun findNextReminder(
    context: Context,
    nowMs: Long = System.currentTimeMillis(),
    excludedKeys: Set<String> = emptySet()
  ): ScheduledCalendarReminder? {
    if (!SaverPrefs.isCalendarReminderEnabled(context) || !hasCalendarPermission(context)) {
      return null
    }
    val leadMinutes = SaverPrefs.getCalendarReminderLeadMinutes(context)
    val selectedIds = SaverPrefs.getCalendarSelectedIds(context)
    val occurrences = queryUpcomingOccurrences(
      context = context,
      selectedCalendarIds = selectedIds,
      nowMs = nowMs,
      includeCalendarReminders = (leadMinutes < 0)
    )
    val dismissed = SaverPrefs.getDismissedCalendarKeys(context, nowMs)
    val snoozed = SaverPrefs.getSnoozedCalendarReminder(context)
    val fired = SaverPrefs.getFiredCalendarTriggerKeys(context, nowMs)
    return selectNextReminder(
      occurrences = occurrences,
      snoozedReminder = snoozed,
      leadMinutesSetting = leadMinutes,
      dismissedKeys = dismissed,
      nowMs = nowMs,
      excludedKeys = excludedKeys,
      firedTriggerKeys = fired
    )
  }

  fun scheduleNextReminder(
    context: Context,
    excludedKeys: Set<String> = emptySet()
  ): ScheduledCalendarReminder? {
    val appCtx = context.applicationContext
    cancelScheduledReminder(appCtx)
    val next = findNextReminder(appCtx, System.currentTimeMillis(), excludedKeys) ?: return null
    val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(appCtx, CalendarReminderReceiver::class.java).apply {
      putExtra(EXTRA_EVENT_ID, next.eventId)
      putExtra(EXTRA_INSTANCE_KEY, next.instanceKey)
      putExtra(EXTRA_TITLE, next.title)
      putExtra(EXTRA_LOCATION, next.location)
      putExtra(EXTRA_CALENDAR_NAME, next.calendarName)
      putExtra(EXTRA_CALENDAR_COLOR, next.calendarColor)
      putExtra(EXTRA_EVENT_START_MS, next.eventStartMs)
      putExtra(EXTRA_TRIGGER_AT_MS, next.triggerAtMs)
      putExtra(EXTRA_IS_SNOOZED, next.isSnoozed)
    }
    val pi = PendingIntent.getBroadcast(
      appCtx,
      ALARM_REQ_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val triggerAt = next.triggerAtMs.coerceAtLeast(System.currentTimeMillis() + 500L)
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      } else {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      }
    } catch (_: SecurityException) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
    }
    return next
  }

  fun cancelScheduledReminder(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = PendingIntent.getBroadcast(
      context,
      ALARM_REQ_CODE,
      Intent(context, CalendarReminderReceiver::class.java),
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )
    if (pi != null) am.cancel(pi)
  }

  fun snoozeReminder(context: Context, reminder: ScheduledCalendarReminder, snoozeMinutes: Int) {
    val appCtx = context.applicationContext
    val triggerAt = System.currentTimeMillis() + snoozeMinutes * 60_000L
    val snoozed = reminder.copy(triggerAtMs = triggerAt, isSnoozed = true)
    SaverPrefs.saveSnoozedCalendarReminder(appCtx, snoozed)
    NotificationHelper.cancelCalendarReminder(appCtx)
    scheduleNextReminder(appCtx)
  }

  fun dismissReminder(context: Context, instanceKey: String) {
    val appCtx = context.applicationContext
    SaverPrefs.markCalendarReminderDismissed(appCtx, instanceKey)
    val snoozed = SaverPrefs.getSnoozedCalendarReminder(appCtx)
    if (snoozed?.instanceKey == instanceKey) {
      SaverPrefs.clearSnoozedCalendarReminder(appCtx)
    }
    NotificationHelper.cancelCalendarReminder(appCtx)
    scheduleNextReminder(appCtx)
  }

  fun buildActivityIntent(
    context: Context,
    reminder: ScheduledCalendarReminder,
    previewMode: Boolean = false
  ): Intent = Intent(context, CalendarReminderActivity::class.java).apply {
    putExtra(EXTRA_EVENT_ID, reminder.eventId)
    putExtra(EXTRA_INSTANCE_KEY, reminder.instanceKey)
    putExtra(EXTRA_TITLE, reminder.title)
    putExtra(EXTRA_LOCATION, reminder.location)
    putExtra(EXTRA_CALENDAR_NAME, reminder.calendarName)
    putExtra(EXTRA_CALENDAR_COLOR, reminder.calendarColor)
    putExtra(EXTRA_EVENT_START_MS, reminder.eventStartMs)
    putExtra(EXTRA_TRIGGER_AT_MS, reminder.triggerAtMs)
    putExtra(EXTRA_IS_SNOOZED, reminder.isSnoozed)
    putExtra(CalendarReminderActivity.EXTRA_PREVIEW_MODE, previewMode)
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  }

  fun launchPreview(context: Context) {
    val appCtx = context.applicationContext
    val s = AppStrings.fromContext(appCtx)
    BackgroundWork.run {
      val now = System.currentTimeMillis()
      val realNext = if (hasCalendarPermission(appCtx)) {
        val lead = SaverPrefs.getCalendarReminderLeadMinutes(appCtx)
        val occs = queryUpcomingOccurrences(
          context = appCtx,
          selectedCalendarIds = SaverPrefs.getCalendarSelectedIds(appCtx),
          nowMs = now,
          includeCalendarReminders = (lead < 0)
        )
        selectNextReminder(
          occurrences = occs,
          snoozedReminder = null,
          leadMinutesSetting = lead,
          dismissedKeys = emptySet(),
          nowMs = now
        )
      } else null

      val reminder = realNext ?: ScheduledCalendarReminder(
        eventId = -1L,
        instanceKey = "preview_${now}",
        title = s.calRemSampleTitle,
        location = s.calRemSampleLocation,
        calendarName = s.calRemSampleCalendar,
        calendarColor = 0xFF4285F4.toInt(),
        eventStartMs = now + 10 * 60_000L,
        triggerAtMs = now,
        isSnoozed = false
      )
      Handler(Looper.getMainLooper()).post {
        try {
          context.startActivity(buildActivityIntent(context, reminder, previewMode = true))
        } catch (_: Exception) {
          appCtx.startActivity(buildActivityIntent(appCtx, reminder, previewMode = true))
        }
      }
    }
  }

  fun formatShortTime(timeMs: Long): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date(timeMs))
}

class CalendarReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    val data = intent ?: return
    runAsync {
      if (!SaverPrefs.isCalendarReminderEnabled(appCtx)) return@runAsync
      val eventId = data.getLongExtra(CalendarReminderHelper.EXTRA_EVENT_ID, -1L)
      val instanceKey = data.getStringExtra(CalendarReminderHelper.EXTRA_INSTANCE_KEY) ?: return@runAsync
      val dismissed = SaverPrefs.getDismissedCalendarKeys(appCtx)
      if (dismissed.contains(instanceKey)) {
        CalendarReminderHelper.scheduleNextReminder(appCtx)
        return@runAsync
      }

      val isSnoozed = data.getBooleanExtra(CalendarReminderHelper.EXTRA_IS_SNOOZED, false)
      if (isSnoozed) {
        val currentSnooze = SaverPrefs.getSnoozedCalendarReminder(appCtx)
        if (currentSnooze?.instanceKey == instanceKey) {
          SaverPrefs.clearSnoozedCalendarReminder(appCtx)
        }
      }

      val triggerAtMs = data.getLongExtra(CalendarReminderHelper.EXTRA_TRIGGER_AT_MS, System.currentTimeMillis())
      SaverPrefs.markCalendarReminderFired(appCtx, instanceKey, triggerAtMs)

      val reminder = ScheduledCalendarReminder(
        eventId = eventId,
        instanceKey = instanceKey,
        title = data.getStringExtra(CalendarReminderHelper.EXTRA_TITLE) ?: "",
        location = data.getStringExtra(CalendarReminderHelper.EXTRA_LOCATION) ?: "",
        calendarName = data.getStringExtra(CalendarReminderHelper.EXTRA_CALENDAR_NAME) ?: "Calendar",
        calendarColor = data.getIntExtra(CalendarReminderHelper.EXTRA_CALENDAR_COLOR, 0xFF3B82F6.toInt()),
        eventStartMs = data.getLongExtra(CalendarReminderHelper.EXTRA_EVENT_START_MS, System.currentTimeMillis()),
        triggerAtMs = triggerAtMs,
        isSnoozed = isSnoozed
      )

      AppLogger.log(appCtx, "Takvim hatırlatıcı tetiklendi: ${reminder.title}")
      NotificationHelper.showCalendarReminderFullScreen(appCtx, reminder)

      val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
      val km = appCtx.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
      val unlocked = km?.isKeyguardLocked != true
      if (pm?.isInteractive == true && unlocked &&
        (Settings.canDrawOverlays(appCtx) || UltraSaverAccessibilityService.instance != null)
      ) {
        val launchCtx = UltraSaverAccessibilityService.instance ?: appCtx
        try {
          launchCtx.startActivity(CalendarReminderHelper.buildActivityIntent(launchCtx, reminder, previewMode = false))
        } catch (_: Exception) {
        }
      }

      // markCalendarReminderFired already recorded instanceKey|triggerAtMs so multi-reminder events still fire later alerts
      CalendarReminderHelper.scheduleNextReminder(appCtx)
    }
  }
}
