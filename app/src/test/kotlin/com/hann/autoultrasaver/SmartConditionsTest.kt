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

  @Test
  fun rolloverBonusCapsAtSixtyMinutesAndNeverNegative() {
    assertEquals(0, MidnightScheduler.computeRolloverBonusMinutes(baseTargetMinutes = 60, yesterdayMinutes = 90))
    assertEquals(15, MidnightScheduler.computeRolloverBonusMinutes(baseTargetMinutes = 60, yesterdayMinutes = 30))
    assertEquals(60, MidnightScheduler.computeRolloverBonusMinutes(baseTargetMinutes = 240, yesterdayMinutes = 0))
  }

  @Test
  fun bluetoothAllowlistMatchesCaseInsensitivelyOrAllowsAllWhenEmpty() {
    assertTrue(SmartConditions.matchesBluetoothAllowlist(listOf("Pixel Buds"), emptySet()))
    assertTrue(SmartConditions.matchesBluetoothAllowlist(listOf("Sony WH-1000XM5"), setOf("sony wh-1000xm5")))
    assertFalse(SmartConditions.matchesBluetoothAllowlist(listOf("JBL Flip 6"), setOf("Sony WH-1000XM5")))
    assertFalse(SmartConditions.matchesBluetoothAllowlist(emptyList(), setOf("Sony WH-1000XM5")))
  }

  @Test
  fun nightIdleWindowMatchesOvernightUntilSixAm() {
    assertTrue(SmartConditions.isWithinNightIdleWindow(hour = 23, startHour = 23))
    assertTrue(SmartConditions.isWithinNightIdleWindow(hour = 2, startHour = 23))
    assertFalse(SmartConditions.isWithinNightIdleWindow(hour = 6, startHour = 23))
    assertFalse(SmartConditions.isWithinNightIdleWindow(hour = 14, startHour = 22))
  }

  @Test
  fun paceDeltaComparesTodayAgainstExpectedHalfDayAverage() {
    val history = listOf(
      DailyUsageEntry("2026-12-07", "Pzt", 3600L, null),
      DailyUsageEntry("2026-12-08", "Sal", 3600L, null),
      DailyUsageEntry("2026-12-09", "Çar", 2700L, null)
    )
    // At 15:00 (minute 900 -> (900-360)/1080 = 0.5 day fraction), expected = 1800s; 2700s = +50%
    assertEquals(50, UsageStatsHelper.computePaceDeltaPct(2700L, history, currentMinuteOfDay = 900))
    // 900s at 15:00 = -50%
    assertEquals(-50, UsageStatsHelper.computePaceDeltaPct(900L, history, currentMinuteOfDay = 900))
  }

  @Test
  fun rolloverAndScheduleEdgeCasesHold() {
    assertEquals(0, MidnightScheduler.computeRolloverBonusMinutes(baseTargetMinutes = 45, yesterdayMinutes = 45))
    assertEquals(1, MidnightScheduler.computeRolloverBonusMinutes(baseTargetMinutes = 60, yesterdayMinutes = 58))
    assertTrue(SmartConditions.isWithinScheduleWindow(hour = 0, startHour = 23, endHour = 1))
    assertFalse(SmartConditions.isWithinScheduleWindow(hour = 1, startHour = 23, endHour = 1))
  }

  @Test
  fun versionComparisonHandlesMajorMinorAndPatch() {
    assertTrue(UpdateChecker.isNewerVersion("2.12", "2.11"))
    assertTrue(UpdateChecker.isNewerVersion("v2.11.1", "2.11"))
    assertTrue(UpdateChecker.isNewerVersion("3.0", "2.99"))
    assertFalse(UpdateChecker.isNewerVersion("2.11", "2.11"))
    assertFalse(UpdateChecker.isNewerVersion("2.10", "2.11"))
  }

  @Test
  fun languageSelectionDefaultsToEnglishOutsideTurkish() {
    val trLocale = java.util.Locale.forLanguageTag("tr-TR")
    assertFalse(AppStrings.isEnglish(languageMode = 1, locale = java.util.Locale.US))
    assertTrue(AppStrings.isEnglish(languageMode = 2, locale = trLocale))
    assertFalse(AppStrings.isEnglish(languageMode = 0, locale = trLocale))
    assertTrue(AppStrings.isEnglish(languageMode = 0, locale = java.util.Locale.GERMANY))
  }

  @Test
  fun feedbackFormattingIncludesPrefixAndDiagnostics() {
    assertEquals("[FocusLock Bug] Crash", FeedbackHelper.buildEmailSubject(FeedbackType.BUG, "  Crash  "))
    assertEquals("[FocusLock Feature] Widget", FeedbackHelper.buildEmailSubject(FeedbackType.FEATURE, "Widget"))
    assertEquals("Hello", FeedbackHelper.composeFullBody("  Hello  ", null))
    assertEquals("Hello\n\nDiag", FeedbackHelper.composeFullBody("Hello", "Diag"))
  }

  @Test
  fun transientSystemOverlaysDoNotMaskForegroundApp() {
    assertTrue(UsageStatsHelper.isTransientOverlayPackage("com.android.systemui"))
    assertTrue(UsageStatsHelper.isTransientOverlayPackage("com.google.android.permissioncontroller"))
    assertFalse(UsageStatsHelper.isTransientOverlayPackage("com.google.android.youtube"))
    assertFalse(UsageStatsHelper.isTransientOverlayPackage("com.mi.android.globallauncher"))
  }
}
