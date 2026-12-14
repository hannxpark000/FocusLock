package com.hann.autoultrasaver

import android.provider.CalendarContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewFeaturesTest {

  @Test
  fun mindfulPause_respectsEnabledSelectedGraceAndOwnPackage() {
    val selected = setOf("com.instagram.android", "com.zhiliaoapp.musically")
    val ownPkg = "com.hann.autoultrasaver"
    val now = 1_000_000L

    assertFalse(
      MindfulPauseHelper.shouldTriggerPause(
        packageName = "com.instagram.android",
        enabled = false,
        selectedApps = selected,
        nowMs = now,
        ownPackageName = ownPkg,
        overlayActive = false,
        graceUntilMs = null
      )
    )
    assertFalse(
      MindfulPauseHelper.shouldTriggerPause(
        packageName = ownPkg,
        enabled = true,
        selectedApps = selected + ownPkg,
        nowMs = now,
        ownPackageName = ownPkg,
        overlayActive = false,
        graceUntilMs = null
      )
    )
    assertFalse(
      MindfulPauseHelper.shouldTriggerPause(
        packageName = "com.android.settings",
        enabled = true,
        selectedApps = selected,
        nowMs = now,
        ownPackageName = ownPkg,
        overlayActive = false,
        graceUntilMs = null
      )
    )
    assertFalse(
      MindfulPauseHelper.shouldTriggerPause(
        packageName = "com.instagram.android",
        enabled = true,
        selectedApps = selected,
        nowMs = now,
        ownPackageName = ownPkg,
        overlayActive = true,
        graceUntilMs = null
      )
    )
    // Within grace period
    assertFalse(
      MindfulPauseHelper.shouldTriggerPause(
        packageName = "com.instagram.android",
        enabled = true,
        selectedApps = selected,
        nowMs = now,
        ownPackageName = ownPkg,
        overlayActive = false,
        graceUntilMs = now + 60_000L
      )
    )
    // After grace period expires
    assertTrue(
      MindfulPauseHelper.shouldTriggerPause(
        packageName = "com.instagram.android",
        enabled = true,
        selectedApps = selected,
        nowMs = now + 65_000L,
        ownPackageName = ownPkg,
        overlayActive = false,
        graceUntilMs = now + 60_000L
      )
    )
  }

  @Test
  fun calendarFocus_matchesBusyAndMeetingClassKeywords() {
    val baseStart = 10_000L
    val baseEnd = 20_000L
    val busyFreeTitle = CalendarEventOccurrence(
      eventId = 1L,
      title = "Deep Work",
      location = "",
      startMs = baseStart,
      endMs = baseEnd,
      allDay = false,
      calendarId = 1L,
      calendarName = "Google",
      calendarColor = 0,
      availability = CalendarContract.Events.AVAILABILITY_BUSY
    )
    val freeClassTitle = busyFreeTitle.copy(
      eventId = 2L,
      title = "[Ders] Veri Yapıları",
      availability = CalendarContract.Events.AVAILABILITY_FREE
    )
    val freeMeetingTitle = busyFreeTitle.copy(
      eventId = 3L,
      title = "[Toplantı] Sprint Planlama",
      availability = CalendarContract.Events.AVAILABILITY_FREE
    )
    val allDayBusy = busyFreeTitle.copy(eventId = 4L, allDay = true)
    val declinedBusy = busyFreeTitle.copy(eventId = 5L, isDeclined = true)

    assertTrue(CalendarFocusHelper.matchesFocusRule(busyFreeTitle, matchBusy = true))
    assertFalse(CalendarFocusHelper.matchesFocusRule(busyFreeTitle, matchBusy = false))
    assertTrue(CalendarFocusHelper.matchesFocusRule(freeClassTitle, matchBusy = false))
    assertTrue(CalendarFocusHelper.matchesFocusRule(freeMeetingTitle, matchBusy = false))
    assertFalse(CalendarFocusHelper.matchesFocusRule(allDayBusy, matchBusy = true))
    assertFalse(CalendarFocusHelper.matchesFocusRule(declinedBusy, matchBusy = true))

    val active = CalendarFocusHelper.findActiveFocusEvent(
      listOf(allDayBusy, declinedBusy, freeClassTitle),
      nowMs = 15_000L,
      matchBusy = false
    )
    assertEquals(2L, active?.eventId)

    val next = CalendarFocusHelper.findNextFocusEvent(
      listOf(freeMeetingTitle.copy(startMs = 30_000L, endMs = 40_000L)),
      nowMs = 15_000L,
      matchBusy = false
    )
    assertEquals(3L, next?.eventId)
  }

  @Test
  fun weeklyReport_computesTotalsSavedTimeAndFocusScore() {
    val history = listOf(
      DailyUsageEntry("2026-12-01", "Pzt", 2400L, null),
      DailyUsageEntry("2026-12-02", "Sal", 3000L, null),
      DailyUsageEntry("2026-12-03", "Çar", 1800L, null),
      DailyUsageEntry("2026-12-04", "Per", 3600L, null),
      DailyUsageEntry("2026-12-05", "Cum", 4200L, "18:10"),
      DailyUsageEntry("2026-12-06", "Cmt", 2100L, null),
      DailyUsageEntry("2026-12-07", "Paz", 2700L, null)
    )
    val topApp = AppUsageItem("com.youtube", "YouTube", 5400L)
    val report = WeeklyReportCoachHelper.computeWeeklyReport(
      weeklyHistory = history,
      targetMinutes = 60,
      topApp = topApp,
      streakDays = 10,
      weekOverWeekDeltaPct = -20
    )

    assertEquals(19800L, report.totalWeeklySeconds)
    assertEquals(6, report.daysUnderTarget) // all except 4200s (>3600s)
    assertEquals(7, report.activeDaysCount)
    assertNotNull(report.savedVsLastWeekSeconds)
    assertTrue((report.savedVsLastWeekSeconds ?: 0L) > 0L)
    assertTrue(report.avgFocusScore in 50..100)
    assertEquals("YouTube", report.topApp?.appName)
  }

  @Test
  fun smartTargetCoach_suggestsTightenStepAndNullAppropriately() {
    // Insufficient data (<3 non-zero days)
    val shortHistory = listOf(
      DailyUsageEntry("2026-12-01", "Pzt", 1800L, null),
      DailyUsageEntry("2026-12-02", "Sal", 1800L, null)
    )
    assertNull(WeeklyReportCoachHelper.computeSmartTargetSuggestion(shortHistory, 60))

    // Consistently under target (avg 30m vs target 60m) -> tighten
    val lowUsage = (1..5).map { DailyUsageEntry("2026-12-0$it", "D$it", 1800L, null) }
    val tighten = WeeklyReportCoachHelper.computeSmartTargetSuggestion(lowUsage, 60)
    assertNotNull(tighten)
    assertEquals(CoachDirection.TIGHTEN, tighten?.direction)
    assertTrue((tighten?.suggestedMinutes ?: 999) < 60)

    // Way above target (avg 120m vs target 60m) -> realistic step
    val highUsage = (1..5).map { DailyUsageEntry("2026-12-0$it", "D$it", 7200L, null) }
    val step = WeeklyReportCoachHelper.computeSmartTargetSuggestion(highUsage, 60)
    assertNotNull(step)
    assertEquals(CoachDirection.REALISTIC_STEP, step?.direction)
    assertTrue((step?.suggestedMinutes ?: 0) > 60)

    // Already optimal (avg 58m vs target 60m) -> null
    val optimalUsage = (1..5).map { DailyUsageEntry("2026-12-0$it", "D$it", 3480L, null) }
    assertNull(WeeklyReportCoachHelper.computeSmartTargetSuggestion(optimalUsage, 60))
  }

  @Test
  fun samiraWardrobe_filtersByUnlockedRank() {
    assertTrue(SamiraWardrobe.isUnlocked(SamiraAccessory.COLLAR, 0))
    assertFalse(SamiraWardrobe.isUnlocked(SamiraAccessory.CAPE, 2))
    assertTrue(SamiraWardrobe.isUnlocked(SamiraAccessory.CAPE, 3))
    assertFalse(SamiraWardrobe.isUnlocked(SamiraAccessory.DIAMOND, 3))
    assertTrue(SamiraWardrobe.isUnlocked(SamiraAccessory.DIAMOND, 4))
    assertFalse(SamiraWardrobe.isUnlocked(SamiraAccessory.CROWN, 4))
    assertTrue(SamiraWardrobe.isUnlocked(SamiraAccessory.CROWN, 5))

    val visibleAtRank3 = SamiraWardrobe.resolveVisibleAccessories(
      rankLevel = 3,
      equippedIds = SamiraAccessory.defaultIds
    )
    assertEquals(setOf(SamiraAccessory.COLLAR, SamiraAccessory.CAPE), visibleAtRank3)
  }

  @Test
  fun allLanguages_haveNonBlankNewFeatureStrings() {
    for (mode in 1..12) {
      val s = AppStrings.forMode(mode)
      assertTrue(s.mindfulPauseTitle.isNotBlank())
      assertTrue(s.calFocusAutoTitle.isNotBlank())
      assertTrue(s.calRemSwipeToDismiss.isNotBlank())
      assertTrue(s.wardrobeTitle.isNotBlank())
      assertTrue(s.weeklyReportTitle.isNotBlank())
      assertTrue(s.uiDensityTitle.isNotBlank())
      assertTrue(s.accentCustom.isNotBlank())
      assertTrue(s.chargingOverheatGuardTitle.isNotBlank())
      assertTrue(s.survivalPackTitle.isNotBlank())
      assertTrue(s.mobileDataRuleTitle.isNotBlank())
      assertTrue(s.sleepGateTitle.isNotBlank())
      assertTrue(s.unlockBudgetTitle.isNotBlank())
      assertTrue(s.piggyBankTitle.isNotBlank())
      assertTrue(s.emergencyBreatherBtn.isNotBlank())
      assertTrue(s.calFocusBufferTitle.isNotBlank())
      assertTrue(s.perDayTargetsTitle.isNotBlank())
      assertTrue(s.dailyQuestTitle.isNotBlank())
      assertTrue(s.heatmap24Title.isNotBlank())
      assertTrue(s.categoryBreakdownTitle.isNotBlank())
      assertTrue(s.minimalistModeTitle.isNotBlank())
      assertTrue(s.mindfulAltTitle.isNotBlank())
    }
  }

  @Test
  fun phase1_chargingOverheatSurvivalPackNetworkAndUnplugBudget() {
    // 1.1 Charging Overheat
    assertTrue(SmartConditions.shouldTriggerChargingOverheat(true, true, 43.0f, 42, true))
    assertFalse(SmartConditions.shouldTriggerChargingOverheat(false, true, 43.0f, 42, true))
    assertFalse(SmartConditions.shouldTriggerChargingOverheat(true, true, 40.0f, 42, true))
    assertFalse(SmartConditions.shouldTriggerChargingOverheat(true, true, 43.0f, 42, false))

    // 1.2 Survival Pack
    val survival = setOf("com.android.phone", "com.whatsapp")
    assertTrue(SmartConditions.isSurvivalPackExempt("com.whatsapp", true, true, survival))
    assertFalse(SmartConditions.isSurvivalPackExempt("com.whatsapp", false, true, survival))
    assertFalse(SmartConditions.isSurvivalPackExempt("com.instagram.android", true, true, survival))

    // 1.3 Mobile Data / Roaming
    assertNull(SmartConditions.resolveNetworkRuleProfile(isWifi = true, isCellular = true, isRoaming = true, true, 1, true, 2))
    assertEquals("roaming" to 2, SmartConditions.resolveNetworkRuleProfile(false, true, true, true, 1, true, 2))
    assertEquals("mobile" to 1, SmartConditions.resolveNetworkRuleProfile(false, true, false, true, 1, true, 2))

    // 1.4 Alarm Drift
    assertEquals(0L, MonitorScheduler.computeAlarmDriftMs(0L, 1_000_000L))
    assertEquals(0L, MonitorScheduler.computeAlarmDriftMs(1_000_000L, 900_000L))
    assertTrue(MonitorScheduler.computeAlarmDriftMs(1_000_000L, 2_000_000L) > MonitorScheduler.OEM_DRIFT_THRESHOLD_MS)

    // 1.5 Unplug Budget
    assertTrue(SmartConditions.shouldSuggestUnplugBudget(wasCharging = true, isCharging = false, batteryPercent = 55))
    assertFalse(SmartConditions.shouldSuggestUnplugBudget(wasCharging = true, isCharging = false, batteryPercent = 70))
    assertFalse(SmartConditions.shouldSuggestUnplugBudget(wasCharging = false, isCharging = false, batteryPercent = 55))
  }

  @Test
  fun phase2_sleepGateUnlockBudgetAndPiggyBank() {
    // 2.2 Sleep Gate gradual fade (sleep at 23:00, base = 5s)
    assertEquals(5, MindfulPauseHelper.computeEffectivePauseSeconds(5, false, 23, 0, 22, 45))
    assertEquals(5, MindfulPauseHelper.computeEffectivePauseSeconds(5, true, 23, 0, 14, 0))
    val midWindow = MindfulPauseHelper.computeEffectivePauseSeconds(5, true, 23, 0, 22, 45)
    assertTrue(midWindow in 6..15)
    assertEquals(15, MindfulPauseHelper.computeEffectivePauseSeconds(5, true, 23, 0, 23, 30))
    assertEquals(15, MindfulPauseHelper.computeEffectivePauseSeconds(5, true, 23, 0, 1, 15))

    // 2.3 Unlock Budget
    val u80 = SmartConditions.evaluateUnlockBudget(40, 50)
    assertTrue(u80.is80Reached)
    assertFalse(u80.is100Reached)
    assertEquals(10, u80.remaining)
    val u100 = SmartConditions.evaluateUnlockBudget(55, 50)
    assertTrue(u100.is100Reached)
    assertEquals(0, u100.remaining)

    // 2.4 Reclaimed Time Piggy Bank
    val hist = listOf(
      DailyUsageEntry("2026-12-01", "Pzt", 1800L, null), // 30m saved under 60m
      DailyUsageEntry("2026-12-02", "Sal", 2400L, null)  // 20m saved under 60m
    )
    val piggy = WeeklyReportCoachHelper.computeReclaimedTimePiggyBank(hist, 60, storedBonusReclaimedMinutes = 10)
    assertEquals(60, piggy.totalReclaimedMinutes)
    assertEquals(30, piggy.pagesEquivalent)
    assertEquals(3, piggy.walksEquivalent)
    assertEquals(2, piggy.pomodorosEquivalent)
  }

  @Test
  fun phase3_calendarBufferAndExcludeKeywords() {
    val occ = CalendarEventOccurrence(
      eventId = 10L,
      title = "Team Sync",
      location = "",
      startMs = 1_000_000L,
      endMs = 2_000_000L,
      allDay = false,
      calendarId = 1L,
      calendarName = "Work",
      calendarColor = 0,
      availability = CalendarContract.Events.AVAILABILITY_BUSY
    )
    // Exclude overrides busy
    assertFalse(CalendarFocusHelper.matchesFocusRule(occ, matchBusy = true, excludeKeywords = listOf("sync")))
    // 10m prep buffer activates event at 400_000L (600_000ms before 1_000_000L)
    val active = CalendarFocusHelper.findActiveFocusEvent(
      occurrences = listOf(occ),
      nowMs = 450_000L,
      matchBusy = true,
      bufferMinutes = 10
    )
    assertEquals(10L, active?.eventId)
  }

  @Test
  fun phase4_and_phase5_samiraShopPoseRecoveryAndCategories() {
    // 4.1 Daily Micro-Quest
    val q = SamiraQuestHelper.questForDateKey("2026-12-13")
    val st = SamiraQuestHelper.evaluateQuest(q, unlockCountToday = 10, pomodoroCompletedToday = 1, elapsedSeconds = 600L, targetMinutes = 60, mindfulStepBacksToday = 1)
    assertTrue(st.isCompleted)

    // 4.2 Paw-purchased items
    assertFalse(SamiraWardrobe.isUnlocked(SamiraAccessory.SCARF, 5, emptySet()))
    assertTrue(SamiraWardrobe.isUnlocked(SamiraAccessory.SCARF, 0, setOf("scarf")))

    // 4.3 CatPose priority: VACATION > FOCUS > CHARGING > NORMAL
    assertEquals(CatPose.VACATION, CatPose.resolve(isVacation = true, isFocusActive = true, isCharging = true))
    assertEquals(CatPose.FOCUS, CatPose.resolve(isVacation = false, isFocusActive = true, isCharging = true))
    assertEquals(CatPose.CHARGING, CatPose.resolve(isVacation = false, isFocusActive = false, isCharging = true))
    assertEquals(CatPose.NORMAL, CatPose.resolve(isVacation = false, isFocusActive = false, isCharging = false))

    // 4.4 Streak Recovery
    val rec = StreakRankHelper.evaluateStreakRecovery(
      pendingStreakDays = 12,
      recoveryDate = "2026-12-13",
      today = "2026-12-13",
      elapsedSeconds = 1800L,
      targetSeconds = 3600L,
      pomodoroCompletedToday = 0
    )
    assertTrue(rec.isActive)
    assertTrue(rec.canClaimNow)

    // 4.4 Next-day reconciliation after recovery preserves & extends recovered streak
    val nextDay = StreakRankHelper.reconcileStreakWithFreeze(
      storedDate = "2026-12-13",
      storedDays = 13,
      today = "2026-12-14",
      recentHistoryStreak = 1,
      freezeEnabled = false,
      freezesRemaining = 0,
      lastFreezeDate = "2026-12-13"
    )
    assertEquals(14, nextDay.streakDays)
    assertFalse(nextDay.consumedFreeze)

    // 5.3 App Category Classification
    assertEquals(AppCategoryBucket.SOCIAL, UsageStatsHelper.classifyAppCategory(-1, "com.instagram.android"))
    assertEquals(AppCategoryBucket.VIDEO, UsageStatsHelper.classifyAppCategory(-1, "com.google.android.youtube"))
    assertEquals(AppCategoryBucket.PRODUCTIVITY, UsageStatsHelper.classifyAppCategory(-1, "com.slack"))

    // 5.5 Alternative Action
    assertNotNull(MindfulPauseHelper.suggestAlternativeAction(347, 14))
  }

  @Test
  fun auditFix_streakFreezeAndRecoveryPreservedAcrossDays2To6() {
    // Freeze/recovery happened on 2026-12-10 with 15-day streak.
    // Simulate consecutive compliant days Day+1 through Day+6 where 6-day history
    // still contains the missed day (2026-12-10) until Day+6.
    var storedDate = "2026-12-10"
    var storedDays = 15
    val freezeDate = "2026-12-10"
    val days = listOf(
      "2026-12-11" to 1,
      "2026-12-12" to 2,
      "2026-12-13" to 3,
      "2026-12-14" to 4,
      "2026-12-15" to 5,
      "2026-12-16" to 6
    )
    days.forEachIndexed { idx, (today, recentHistory) ->
      val res = StreakRankHelper.reconcileStreakWithFreeze(
        storedDate = storedDate,
        storedDays = storedDays,
        today = today,
        recentHistoryStreak = recentHistory,
        freezeEnabled = true,
        freezesRemaining = 0,
        lastFreezeDate = freezeDate
      )
      assertEquals("Failed on $today", 15 + idx + 1, res.streakDays)
      assertFalse(res.consumedFreeze)
      storedDate = today
      storedDays = res.streakDays
    }

    // If the user breaks compliance on Day+3 (recentHistoryStreak == 0), streak MUST reset!
    val broken = StreakRankHelper.reconcileStreakWithFreeze(
      storedDate = "2026-12-12",
      storedDays = 17,
      today = "2026-12-13",
      recentHistoryStreak = 0,
      freezeEnabled = false,
      freezesRemaining = 0,
      lastFreezeDate = freezeDate
    )
    assertEquals(0, broken.streakDays)
  }

  @Test
  fun auditFix_calendarFocusTurkishCaseInsensitiveMatching() {
    val trUpper = CalendarEventOccurrence(
      eventId = 20L,
      title = "İSTATİSTİK DERSİ VE TOPLANTI",
      location = "",
      startMs = 1_000_000L,
      endMs = 2_000_000L,
      allDay = false,
      calendarId = 1L,
      calendarName = "Okul",
      calendarColor = 0,
      availability = CalendarContract.Events.AVAILABILITY_FREE
    )
    assertTrue(CalendarFocusHelper.matchesFocusRule(trUpper, matchBusy = false))
    assertTrue(CalendarFocusHelper.matchesFocusRule(trUpper, matchBusy = false, keywords = listOf("istatistik")))
    assertFalse(CalendarFocusHelper.matchesFocusRule(trUpper, matchBusy = false, excludeKeywords = listOf("toplantı")))
  }

  @Test
  fun auditFix_multiReminderCalendarEventFiresSecondTrigger() {
    val event = CalendarEventOccurrence(
      eventId = 42L,
      title = "Project Review",
      location = "Room 3",
      startMs = 2_000_000L,
      endMs = 5_000_000L,
      allDay = false,
      calendarId = 1L,
      calendarName = "Work",
      calendarColor = 0,
      reminderMinutesList = listOf(15, 5)
    )
    val firstTriggerMs = 2_000_000L - 15 * 60_000L
    val secondTriggerMs = 2_000_000L - 5 * 60_000L
    val firedKey1 = "${event.instanceKey}|$firstTriggerMs"
    val next = CalendarReminderHelper.selectNextReminder(
      occurrences = listOf(event),
      snoozedReminder = null,
      leadMinutesSetting = -1,
      dismissedKeys = emptySet(),
      nowMs = firstTriggerMs + 1000L,
      excludedKeys = emptySet(),
      firedTriggerKeys = setOf(firedKey1)
    )
    assertNotNull(next)
    assertEquals(secondTriggerMs, next?.triggerAtMs)
  }

  @Test
  fun auditFix_all12LanguagesLocalizePhase1To5Strings() {
    val nonEnModes = listOf(1, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)
    nonEnModes.forEach { mode ->
      val s = AppStrings.forMode(mode)
      assertNotEquals("mode=$mode chargingOverheatGuardTitle", EnStrings.chargingOverheatGuardTitle, s.chargingOverheatGuardTitle)
      assertNotEquals("mode=$mode minimalistModeTitle", EnStrings.minimalistModeTitle, s.minimalistModeTitle)
      assertNotEquals("mode=$mode heatmap24Title", EnStrings.heatmap24Title, s.heatmap24Title)
      assertNotEquals("mode=$mode dailyQuestTitle", EnStrings.dailyQuestTitle, s.dailyQuestTitle)
      assertNotEquals("mode=$mode streakRecoveryClaimBtn", EnStrings.streakRecoveryClaimBtn, s.streakRecoveryClaimBtn)
      assertNotEquals("mode=$mode customAccentDialogTitle", EnStrings.customAccentDialogTitle, s.customAccentDialogTitle)
    }
  }

  @Test
  fun auditFix_calendarFocusDetectsBufferedEventAcrossMidnightBoundary() {
    // Event at 00:05 tomorrow with 15-min prep buffer starts focusing at 23:50 today.
    val midnightMs = 24 * 3_600_000L
    val occ = CalendarEventOccurrence(
      eventId = 77L,
      title = "[Toplantı] Gece Yayını",
      location = "",
      startMs = midnightMs + 5 * 60_000L,
      endMs = midnightMs + 65 * 60_000L,
      allDay = false,
      calendarId = 1L,
      calendarName = "Work",
      calendarColor = 0,
      availability = CalendarContract.Events.AVAILABILITY_BUSY
    )
    // At 23:52 (within 15-min buffer before 00:05) -> active!
    val active = CalendarFocusHelper.findActiveFocusEvent(
      occurrences = listOf(occ),
      nowMs = midnightMs - 8 * 60_000L,
      matchBusy = true,
      bufferMinutes = 15
    )
    assertEquals(77L, active?.eventId)

    // At 23:00 -> upcoming next event!
    val next = CalendarFocusHelper.findNextFocusEvent(
      occurrences = listOf(occ),
      nowMs = midnightMs - 60 * 60_000L,
      matchBusy = true,
      bufferMinutes = 15
    )
    assertEquals(77L, next?.eventId)
  }

  @Test
  fun auditFix_mindfulPauseClearGraceImmediatelyReEnablesTrigger() {
    val pkg = "com.instagram.android"
    val now = 5_000_000L
    MindfulPauseHelper.grantGracePeriod(pkg, nowMs = now, graceMs = 300_000L)
    assertFalse(
      MindfulPauseHelper.shouldTriggerPause(
        packageName = pkg,
        enabled = true,
        selectedApps = setOf(pkg),
        nowMs = now + 10_000L,
        ownPackageName = "com.hann.autoultrasaver",
        overlayActive = false
      )
    )
    MindfulPauseHelper.clearGracePeriods()
    assertTrue(
      MindfulPauseHelper.shouldTriggerPause(
        packageName = pkg,
        enabled = true,
        selectedApps = setOf(pkg),
        nowMs = now + 10_000L,
        ownPackageName = "com.hann.autoultrasaver",
        overlayActive = false
      )
    )
  }
}
