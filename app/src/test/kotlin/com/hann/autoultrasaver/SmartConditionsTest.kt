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

  @Test
  fun streakRankTiersMatchAllSixMilestones() {
    assertEquals(null, StreakRankHelper.currentTier(0))
    assertEquals(7, StreakRankHelper.nextTier(0)?.minDays)
    assertEquals(1, StreakRankHelper.currentTier(7)?.level)
    assertEquals(2, StreakRankHelper.currentTier(30)?.level)
    assertEquals(3, StreakRankHelper.currentTier(60)?.level)
    assertEquals(4, StreakRankHelper.currentTier(90)?.level)
    assertEquals(5, StreakRankHelper.currentTier(180)?.level)
    assertEquals(6, StreakRankHelper.currentTier(365)?.level)
    assertEquals(null, StreakRankHelper.nextTier(365))
    assertEquals(1f, StreakRankHelper.progressToNext(365))
  }

  @Test
  fun recentHistoryStreakIgnoresZeroUsageFreshInstallDaysAndStopsOnOverLimit() {
    val freshInstall = List(7) { i -> DailyUsageEntry("2026-12-0${i + 1}", "D$i", 0L, null) }
    assertEquals(0, StreakRankHelper.computeRecentHistoryStreak(freshInstall, targetSec = 3600L))

    val mixed = listOf(
      DailyUsageEntry("2026-12-01", "Pzt", 1800L, null),
      DailyUsageEntry("2026-12-02", "Sal", 4000L, null), // over limit
      DailyUsageEntry("2026-12-03", "Çar", 1200L, null),
      DailyUsageEntry("2026-12-04", "Per", 2400L, null),
      DailyUsageEntry("2026-12-05", "Cum", 3600L, null), // exact target passes
      DailyUsageEntry("2026-12-06", "Cmt", 900L, null),
      DailyUsageEntry("2026-12-07", "Bugün", 5000L, null) // today excluded
    )
    assertEquals(4, StreakRankHelper.computeRecentHistoryStreak(mixed, targetSec = 3600L))
  }

  @Test
  fun reconcileStreakHandlesSameDayMultiDayGapsAndClockSkew() {
    // Broken streak resets immediately
    assertEquals(3, StreakRankHelper.reconcileStreak("2026-12-09", 14, "2026-12-10", 3))
    // Same day is idempotent
    assertEquals(14, StreakRankHelper.reconcileStreak("2026-12-10", 14, "2026-12-10", 6))
    // Next day increments by 1
    assertEquals(15, StreakRankHelper.reconcileStreak("2026-12-09", 14, "2026-12-10", 6))
    // 3-day gap while all 6 recent days passed increments by exact 3 days
    assertEquals(17, StreakRankHelper.reconcileStreak("2026-12-07", 14, "2026-12-10", 6))
    // Gap > 6 days cannot be verified by UsageStats, safely resets to 6
    assertEquals(6, StreakRankHelper.reconcileStreak("2026-12-01", 20, "2026-12-10", 6))
    // Clock moved backwards preserves stored streak without corrupting
    assertEquals(14, StreakRankHelper.reconcileStreak("2026-12-12", 14, "2026-12-10", 6))
  }

  @Test
  fun streakFreezeShieldPreservesActiveStreakAndAdvancesNextDay() {
    // Active 14-day streak missed yesterday (recentHistoryStreak == 0, delta == 1) -> consumes 1 shield
    val shielded = StreakRankHelper.reconcileStreakWithFreeze(
      storedDate = "2026-12-09",
      storedDays = 14,
      today = "2026-12-10",
      recentHistoryStreak = 0,
      freezeEnabled = true,
      freezesRemaining = 2,
      lastFreezeDate = ""
    )
    assertEquals(14, shielded.streakDays)
    assertTrue(shielded.consumedFreeze)

    // Same day re-run is idempotent and does not consume a second shield
    val sameDay = StreakRankHelper.reconcileStreakWithFreeze(
      storedDate = "2026-12-10",
      storedDays = 14,
      today = "2026-12-10",
      recentHistoryStreak = 0,
      freezeEnabled = true,
      freezesRemaining = 1,
      lastFreezeDate = "2026-12-10"
    )
    assertEquals(14, sameDay.streakDays)
    assertFalse(sameDay.consumedFreeze)

    // Next day user meets goal (recentHistoryStreak == 1) -> continues preserved 14-day streak to 15!
    val resumed = StreakRankHelper.reconcileStreakWithFreeze(
      storedDate = "2026-12-10",
      storedDays = 14,
      today = "2026-12-11",
      recentHistoryStreak = 1,
      freezeEnabled = true,
      freezesRemaining = 1,
      lastFreezeDate = "2026-12-10"
    )
    assertEquals(15, resumed.streakDays)
    assertFalse(resumed.consumedFreeze)

    // No shields remaining or feature disabled -> resets to 0
    val noShields = StreakRankHelper.reconcileStreakWithFreeze(
      storedDate = "2026-12-09",
      storedDays = 14,
      today = "2026-12-10",
      recentHistoryStreak = 0,
      freezeEnabled = true,
      freezesRemaining = 0,
      lastFreezeDate = ""
    )
    assertEquals(0, noShields.streakDays)
    assertFalse(noShields.consumedFreeze)
  }

  @Test
  fun catMoodTransitionsAtExpectedUsageThresholds() {
    assertEquals(CatMood.HAPPY, CatMood.fromUsageRatio(0f))
    assertEquals(CatMood.HAPPY, CatMood.fromUsageRatio(0.69f))
    assertEquals(CatMood.ALERT, CatMood.fromUsageRatio(0.70f))
    assertEquals(CatMood.ALERT, CatMood.fromUsageRatio(0.99f))
    assertEquals(CatMood.SLEEPY, CatMood.fromUsageRatio(1.0f))
    assertEquals(CatMood.SLEEPY, CatMood.fromUsageRatio(1.45f))
  }

  @Test
  fun paceAdjustedSecondsScalesSafelyWithPositiveAndNegativePace() {
    assertEquals(1800L, UsageStatsHelper.computePaceAdjustedSeconds(1800L, null))
    assertEquals(1800L, UsageStatsHelper.computePaceAdjustedSeconds(1800L, 0))
    assertEquals(1200L, UsageStatsHelper.computePaceAdjustedSeconds(1800L, 50))
    assertEquals(2250L, UsageStatsHelper.computePaceAdjustedSeconds(1800L, -20))
    // Extreme negative pace clamps at 0.6x divisor -> max ~1.67x
    assertEquals(3000L, UsageStatsHelper.computePaceAdjustedSeconds(1800L, -90))
    assertEquals(0L, UsageStatsHelper.computePaceAdjustedSeconds(0L, 40))
  }

  @Test
  fun continuousSessionAccumulatesAcrossInteractiveChecksAndResetsOnGapOrBlock() {
    val t0 = 1_000_000L
    // Initial check with no prior timestamp keeps prevSec=0
    assertEquals(0L, SmartConditions.computeContinuousSessionSeconds(0L, 0L, t0, isInteractive = true, isBlocked = false))
    // 2 minutes later -> 120s
    assertEquals(120L, SmartConditions.computeContinuousSessionSeconds(0L, t0, t0 + 120_000L, isInteractive = true, isBlocked = false))
    // 3 minutes later -> 300s
    assertEquals(300L, SmartConditions.computeContinuousSessionSeconds(120L, t0 + 120_000L, t0 + 300_000L, isInteractive = true, isBlocked = false))
    // Screen off -> resets to 0
    assertEquals(0L, SmartConditions.computeContinuousSessionSeconds(300L, t0 + 300_000L, t0 + 360_000L, isInteractive = false, isBlocked = false))
    // Blocked condition (charging/exempt/vacation) -> resets to 0
    assertEquals(0L, SmartConditions.computeContinuousSessionSeconds(300L, t0 + 300_000L, t0 + 360_000L, isInteractive = true, isBlocked = true))
    // Moderate alarm batching delay (6.5 min <= 10 min maxGapMs) -> accumulates 390s
    assertEquals(690L, SmartConditions.computeContinuousSessionSeconds(300L, t0, t0 + 390_000L, isInteractive = true, isBlocked = false))
    // Gap > maxGapMs (10 min) -> resets to 0
    assertEquals(0L, SmartConditions.computeContinuousSessionSeconds(300L, t0, t0 + 600_001L, isInteractive = true, isBlocked = false))
    // Clock skew (nowMs < lastCheckMs) preserves safe prevSec
    assertEquals(300L, SmartConditions.computeContinuousSessionSeconds(300L, t0 + 10_000L, t0, isInteractive = true, isBlocked = false))
  }

  @Test
  fun focusScoreReflectsUsageUnlocksSessionAndStreakBoundaries() {
    // Optimal discipline -> 100
    assertEquals(100, StreakRankHelper.computeFocusScore(elapsedSeconds = 1200L, targetSeconds = 3600L, unlockCount = 8, avgSessionMinutes = 4, streakDays = 10))
    // Heavy overuse + many unlocks + long sessions + 0 streak -> 2 (only sessionPoints=2)
    assertEquals(2, StreakRankHelper.computeFocusScore(elapsedSeconds = 6000L, targetSeconds = 3600L, unlockCount = 90, avgSessionMinutes = 25, streakDays = 0))
    // Mid-range usage (75% of target, 30 unlocks, 10m avg, 5d streak)
    val mid = StreakRankHelper.computeFocusScore(elapsedSeconds = 2700L, targetSeconds = 3600L, unlockCount = 30, avgSessionMinutes = 10, streakDays = 5)
    assertTrue("Expected mid score in 60..80, got $mid", mid in 60..80)
    // Zero targetSeconds safely returns 100
    assertEquals(100, StreakRankHelper.computeFocusScore(elapsedSeconds = 1000L, targetSeconds = 0L, unlockCount = 20, avgSessionMinutes = 5, streakDays = 0))
  }

  @Test
  fun rankVisualSpecsAndCatMoodCoverAllTiers() {
    val specs = (0..6).map { StreakRankHelper.visualSpec(it) }
    assertEquals(7, specs.map { it.level }.distinct().size)
    assertEquals(7, specs.map { it.badgeCode }.distinct().size)
    assertTrue(specs.all { it.primaryArgb != 0L && it.frameStartArgb != 0L && it.frameEndArgb != 0L && it.lightTitleArgb != 0L })
    // Out-of-range level falls back safely to starter spec (level 0)
    assertEquals(0, StreakRankHelper.visualSpec(-1).level)
    assertEquals(0, StreakRankHelper.visualSpec(99).level)

    assertEquals(CatMood.HAPPY, CatMood.fromUsageRatio(0f))
    assertEquals(CatMood.HAPPY, CatMood.fromUsageRatio(0.69f))
    assertEquals(CatMood.ALERT, CatMood.fromUsageRatio(0.70f))
    assertEquals(CatMood.ALERT, CatMood.fromUsageRatio(0.99f))
    assertEquals(CatMood.SLEEPY, CatMood.fromUsageRatio(1.00f))
  }
}
