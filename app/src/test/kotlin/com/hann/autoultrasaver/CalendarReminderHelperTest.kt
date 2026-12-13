package com.hann.autoultrasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarReminderHelperTest {

  private val baseNow = 1_700_000_000_000L

  private fun sampleOcc(
    eventId: Long = 1L,
    title: String = "Standup",
    startOffsetMin: Long = 30L,
    allDay: Boolean = false,
    isDeclined: Boolean = false,
    reminders: List<Int> = emptyList()
  ): CalendarEventOccurrence {
    val startMs = baseNow + startOffsetMin * 60_000L
    return CalendarEventOccurrence(
      eventId = eventId,
      title = title,
      location = "Room A",
      startMs = startMs,
      endMs = startMs + 30 * 60_000L,
      allDay = allDay,
      calendarId = 10L,
      calendarName = "Work",
      calendarColor = 0xFF4285F4.toInt(),
      reminderMinutesList = reminders,
      isDeclined = isDeclined
    )
  }

  @Test
  fun computeReminderTriggerTimes_respectsExplicitLeadAndCalendarReminders() {
    val occ = sampleOcc(startOffsetMin = 60L, reminders = listOf(15, 5, 15))

    // Explicit 10 min before
    assertEquals(
      listOf(occ.startMs - 10 * 60_000L),
      CalendarReminderHelper.computeReminderTriggerTimes(occ, 10)
    )

    // Explicit 0 min (at event start)
    assertEquals(
      listOf(occ.startMs),
      CalendarReminderHelper.computeReminderTriggerTimes(occ, 0)
    )

    // Calendar reminders (-1) deduplicates and preserves reminder offsets
    assertEquals(
      listOf(occ.startMs - 15 * 60_000L, occ.startMs - 5 * 60_000L),
      CalendarReminderHelper.computeReminderTriggerTimes(occ, -1)
    )

    // Calendar reminders (-1) with empty list falls back to event start
    val noRemOcc = sampleOcc(startOffsetMin = 60L, reminders = emptyList())
    assertEquals(
      listOf(noRemOcc.startMs),
      CalendarReminderHelper.computeReminderTriggerTimes(noRemOcc, -1)
    )
  }

  @Test
  fun selectNextReminder_filtersAllDayDeclinedDismissedAndSelectsEarliest() {
    val allDay = sampleOcc(eventId = 1L, title = "Holiday", startOffsetMin = 10L, allDay = true)
    val declined = sampleOcc(eventId = 2L, title = "Declined", startOffsetMin = 15L, isDeclined = true)
    val dismissed = sampleOcc(eventId = 3L, title = "Dismissed", startOffsetMin = 20L)
    val later = sampleOcc(eventId = 4L, title = "Later", startOffsetMin = 90L)
    val earlier = sampleOcc(eventId = 5L, title = "Earlier", startOffsetMin = 40L)
    val tooFar = sampleOcc(eventId = 6L, title = "Next Week", startOffsetMin = 60L * 72L)

    val next = CalendarReminderHelper.selectNextReminder(
      occurrences = listOf(allDay, declined, dismissed, later, earlier, tooFar),
      snoozedReminder = null,
      leadMinutesSetting = 10,
      dismissedKeys = setOf(dismissed.instanceKey),
      nowMs = baseNow
    )

    assertNotNull(next)
    assertEquals(5L, next!!.eventId)
    assertEquals("Earlier", next.title)
    assertEquals(earlier.startMs - 10 * 60_000L, next.triggerAtMs)
  }

  @Test
  fun selectNextReminder_prioritizesSnoozedWhenEarlierAndRespectsGraceWindow() {
    val upcoming = sampleOcc(eventId = 10L, title = "Meeting", startOffsetMin = 60L)
    val snoozed = ScheduledCalendarReminder(
      eventId = 99L,
      instanceKey = "99_${baseNow}",
      title = "Snoozed Call",
      location = "",
      calendarName = "Personal",
      calendarColor = 0xFF10B981.toInt(),
      eventStartMs = baseNow,
      triggerAtMs = baseNow + 5 * 60_000L,
      isSnoozed = true
    )

    val picked = CalendarReminderHelper.selectNextReminder(
      occurrences = listOf(upcoming),
      snoozedReminder = snoozed,
      leadMinutesSetting = 10,
      dismissedKeys = emptySet(),
      nowMs = baseNow
    )
    assertNotNull(picked)
    assertTrue(picked!!.isSnoozed)
    assertEquals(99L, picked.eventId)

    // Excluded key skips the firing instance
    val afterExclude = CalendarReminderHelper.selectNextReminder(
      occurrences = listOf(upcoming),
      snoozedReminder = snoozed,
      leadMinutesSetting = 10,
      dismissedKeys = emptySet(),
      nowMs = baseNow,
      excludedKeys = setOf(snoozed.instanceKey)
    )
    assertNotNull(afterExclude)
    assertEquals(10L, afterExclude!!.eventId)

    // Past trigger outside grace window is ignored
    val expired = sampleOcc(eventId = 11L, title = "Old", startOffsetMin = 5L) // trigger with 15m lead = -10m
    val none = CalendarReminderHelper.selectNextReminder(
      occurrences = listOf(expired),
      snoozedReminder = null,
      leadMinutesSetting = 15,
      dismissedKeys = emptySet(),
      nowMs = baseNow
    )
    assertNull(none)
  }

  @Test
  fun selectNextReminder_skipsAlreadyFiredTriggerWithinGraceWindowButAllowsNewSnooze() {
    val occ = sampleOcc(eventId = 20L, title = "Standup", startOffsetMin = 9L) // with 10m lead -> trigger = baseNow - 1m (inside 2m grace)
    val triggerAt = occ.startMs - 10 * 60_000L
    val firedKey = "${occ.instanceKey}|$triggerAt"

    // Without firedTriggerKeys, it would be selected inside grace window
    val selectedWithoutFired = CalendarReminderHelper.selectNextReminder(
      occurrences = listOf(occ),
      snoozedReminder = null,
      leadMinutesSetting = 10,
      dismissedKeys = emptySet(),
      nowMs = baseNow
    )
    assertNotNull(selectedWithoutFired)

    // With firedTriggerKeys, it must NOT re-fire
    val skipped = CalendarReminderHelper.selectNextReminder(
      occurrences = listOf(occ),
      snoozedReminder = null,
      leadMinutesSetting = 10,
      dismissedKeys = emptySet(),
      nowMs = baseNow,
      firedTriggerKeys = setOf(firedKey)
    )
    assertNull(skipped)

    // Snoozing creates a new triggerAtMs, so it SHOULD be selected even though original trigger fired
    val snoozed = ScheduledCalendarReminder(
      eventId = occ.eventId,
      instanceKey = occ.instanceKey,
      title = occ.title,
      location = occ.location,
      calendarName = occ.calendarName,
      calendarColor = occ.calendarColor,
      eventStartMs = occ.startMs,
      triggerAtMs = baseNow + 5 * 60_000L,
      isSnoozed = true
    )
    val pickedSnooze = CalendarReminderHelper.selectNextReminder(
      occurrences = listOf(occ),
      snoozedReminder = snoozed,
      leadMinutesSetting = 10,
      dismissedKeys = emptySet(),
      nowMs = baseNow,
      firedTriggerKeys = setOf(firedKey)
    )
    assertNotNull(pickedSnooze)
    assertTrue(pickedSnooze!!.isSnoozed)
    assertEquals(baseNow + 5 * 60_000L, pickedSnooze.triggerAtMs)
  }

  @Test
  fun formatRemainingOrElapsedLabel_formatsTrAndEnCorrectly() {
    assertEquals(
      TrStrings.calRemStartingNow,
      CalendarReminderHelper.formatRemainingOrElapsedLabel(baseNow + 30_000L, baseNow, TrStrings)
    )
    assertEquals(
      "10 dk sonra",
      CalendarReminderHelper.formatRemainingOrElapsedLabel(baseNow + 10 * 60_000L, baseNow, TrStrings)
    )
    assertEquals(
      "In 10 min",
      CalendarReminderHelper.formatRemainingOrElapsedLabel(baseNow + 10 * 60_000L, baseNow, EnStrings)
    )
    assertEquals(
      "1 sa 15 dk sonra",
      CalendarReminderHelper.formatRemainingOrElapsedLabel(baseNow + 75 * 60_000L, baseNow, TrStrings)
    )
    assertEquals(
      "In 1h 15m",
      CalendarReminderHelper.formatRemainingOrElapsedLabel(baseNow + 75 * 60_000L, baseNow, EnStrings)
    )
    assertEquals(
      "5 dk geçti",
      CalendarReminderHelper.formatRemainingOrElapsedLabel(baseNow - 5 * 60_000L, baseNow, TrStrings)
    )
    assertEquals(
      "5 min ago",
      CalendarReminderHelper.formatRemainingOrElapsedLabel(baseNow - 5 * 60_000L, baseNow, EnStrings)
    )
  }
}
