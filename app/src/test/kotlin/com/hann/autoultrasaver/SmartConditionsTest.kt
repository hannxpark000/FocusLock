package com.hann.autoultrasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartConditionsTest {

  @Test
  fun adaptivePollingScalesWithRemainingTime() {
    assertEquals(300_000L, MonitorScheduler.computeNextCheckDelayMs(1800L, isTempTriggerEnabled = false))
    assertEquals(180_000L, MonitorScheduler.computeNextCheckDelayMs(1800L, isTempTriggerEnabled = true))
    assertEquals(120_000L, MonitorScheduler.computeNextCheckDelayMs(600L, isTempTriggerEnabled = false))
    assertEquals(60_000L, MonitorScheduler.computeNextCheckDelayMs(120L, isTempTriggerEnabled = false))
  }

  @Test
  fun daytimeWindowMatchesCorrectly() {
    assertTrue(SmartConditions.isWithinScheduleWindow(hour = 12, startHour = 8, endHour = 23))
    assertTrue(SmartConditions.isWithinScheduleWindow(hour = 8, startHour = 8, endHour = 23))
    assertFalse(SmartConditions.isWithinScheduleWindow(hour = 23, startHour = 8, endHour = 23))
    assertFalse(SmartConditions.isWithinScheduleWindow(hour = 3, startHour = 8, endHour = 23))
  }

  @Test
  fun overnightWindowMatchesCorrectly() {
    assertTrue(SmartConditions.isWithinScheduleWindow(hour = 23, startHour = 22, endHour = 6))
    assertTrue(SmartConditions.isWithinScheduleWindow(hour = 2, startHour = 22, endHour = 6))
    assertFalse(SmartConditions.isWithinScheduleWindow(hour = 14, startHour = 22, endHour = 6))
    assertFalse(SmartConditions.isWithinScheduleWindow(hour = 6, startHour = 22, endHour = 6))
  }

  @Test
  fun equalStartAndEndHoursMeanFull24HourWindow() {
    assertTrue(SmartConditions.isWithinScheduleWindow(hour = 0, startHour = 0, endHour = 0))
    assertTrue(SmartConditions.isWithinScheduleWindow(hour = 12, startHour = 8, endHour = 8))
    assertTrue(SmartConditions.isWithinScheduleWindow(hour = 23, startHour = 8, endHour = 8))
  }

  @Test
  fun usageBucketingSplitsSessionAcrossMidnightAndRejectsOutliers() {
    val day0 = 1_000_000L
    val day1 = day0 + 86_400_000L
    val day2 = day1 + 86_400_000L
    val bounds = longArrayOf(day0, day1, day2)
    val buckets = LongArray(2)

    // 10-minute session crossing midnight: 4 min in day0, 6 min in day1
    UsageStatsHelper.addSessionOverlapToBuckets(
      sessionStart = day1 - 240_000L,
      sessionEnd = day1 + 360_000L,
      dayBounds = bounds,
      buckets = buckets
    )
    assertEquals(240_000L, buckets[0])
    assertEquals(360_000L, buckets[1])

    // Outlier (> 4 hours) and negative/zero durations must be ignored
    UsageStatsHelper.addSessionOverlapToBuckets(day0, day0 + 20_000_000L, bounds, buckets)
    UsageStatsHelper.addSessionOverlapToBuckets(day1, day1 - 5_000L, bounds, buckets)
    UsageStatsHelper.addSessionOverlapToBuckets(day1, day1, bounds, buckets)
    assertEquals(240_000L, buckets[0])
    assertEquals(360_000L, buckets[1])
  }
}
