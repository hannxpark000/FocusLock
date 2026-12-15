package com.hann.autoultrasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BugFixesVerificationTest {

  // --- Bug 1: MonitorScheduler reliability ---
  @Test
  fun bug1_monitorScheduler_usesExactAlarmNearLimitAndIdleHeartbeatWithoutA11y() {
    assertTrue(MonitorScheduler.shouldUseExactMonitorAlarm(60_000L))
    assertTrue(MonitorScheduler.shouldUseExactMonitorAlarm(120_000L))
    assertFalse(MonitorScheduler.shouldUseExactMonitorAlarm(180_000L))
    assertFalse(MonitorScheduler.shouldUseExactMonitorAlarm(300_000L))

    // Screen off + no accessibility receiver -> keep non-wakeup RTC watchdog alive
    assertTrue(
      MonitorScheduler.shouldKeepIdleHeartbeat(
        isInteractive = false,
        hasAccessibilityScreenReceiver = false,
        autoMonitorEnabled = true,
        isVacation = false
      )
    )
    // Screen off + accessibility screen receiver is bound -> STILL keep non-wakeup RTC watchdog
    // so HyperOS LockScreenClean killing the process during sleep cannot permanently kill monitoring
    assertTrue(
      MonitorScheduler.shouldKeepIdleHeartbeat(
        isInteractive = false,
        hasAccessibilityScreenReceiver = true,
        autoMonitorEnabled = true,
        isVacation = false
      )
    )
    // Interactive screen -> no idle watchdog needed (normal adaptive polling handles it)
    assertFalse(
      MonitorScheduler.shouldKeepIdleHeartbeat(
        isInteractive = true,
        hasAccessibilityScreenReceiver = false,
        autoMonitorEnabled = true,
        isVacation = false
      )
    )
    // Disabled or vacation -> no watchdog
    assertFalse(
      MonitorScheduler.shouldKeepIdleHeartbeat(
        isInteractive = false,
        hasAccessibilityScreenReceiver = false,
        autoMonitorEnabled = false,
        isVacation = false
      )
    )
    assertFalse(
      MonitorScheduler.shouldKeepIdleHeartbeat(
        isInteractive = false,
        hasAccessibilityScreenReceiver = false,
        autoMonitorEnabled = true,
        isVacation = true
      )
    )
  }

  @Test
  fun bug1_postDailyTriggerContinuationAndChargingResolution() {
    // Must continue monitoring after daily trigger when Mindful Pause, Unlock Budget, or Quest is pending
    assertTrue(
      MonitorScheduler.shouldContinueMonitoringAfterDailyTrigger(
        needsLowBattNormal = false,
        needsLowBattUltra = false,
        tempThresholdEnabled = false,
        needsChargeGuard = false,
        unlockBudgetPending = true,
        dailyQuestPending = false,
        needsA11yWatchdog = false
      )
    )
    assertTrue(
      MonitorScheduler.shouldContinueMonitoringAfterDailyTrigger(
        needsLowBattNormal = false,
        needsLowBattUltra = false,
        tempThresholdEnabled = false,
        needsChargeGuard = false,
        unlockBudgetPending = false,
        dailyQuestPending = true,
        needsA11yWatchdog = false
      )
    )
    assertTrue(
      MonitorScheduler.shouldContinueMonitoringAfterDailyTrigger(
        needsLowBattNormal = false,
        needsLowBattUltra = false,
        tempThresholdEnabled = false,
        needsChargeGuard = false,
        unlockBudgetPending = false,
        dailyQuestPending = false,
        needsA11yWatchdog = true
      )
    )
    assertFalse(
      MonitorScheduler.shouldContinueMonitoringAfterDailyTrigger(
        needsLowBattNormal = false,
        needsLowBattUltra = false,
        tempThresholdEnabled = false,
        needsChargeGuard = false,
        unlockBudgetPending = false,
        dailyQuestPending = false,
        needsA11yWatchdog = false
      )
    )

    // Physically unplugged (plugged == 0) must NEVER report charging even with stale FULL/CHARGING status
    assertFalse(SmartConditions.resolveIsCharging(android.os.BatteryManager.BATTERY_STATUS_CHARGING, plugged = 0))
    assertFalse(SmartConditions.resolveIsCharging(android.os.BatteryManager.BATTERY_STATUS_FULL, plugged = 0))
    assertTrue(SmartConditions.resolveIsCharging(android.os.BatteryManager.BATTERY_STATUS_CHARGING, plugged = 2))
    assertTrue(SmartConditions.resolveIsCharging(android.os.BatteryManager.BATTERY_STATUS_FULL, plugged = 1))
    assertFalse(SmartConditions.resolveIsCharging(android.os.BatteryManager.BATTERY_STATUS_DISCHARGING, plugged = 2))
  }

  // --- Bug 2: Unlock Budget strict protection ---
  @Test
  fun bug2_unlockBudgetStrictAction_resolvesActionsAndEnforcesStrictMindfulPause() {
    val under = SmartConditions.evaluateUnlockBudget(25, 30)
    val over = SmartConditions.evaluateUnlockBudget(30, 30)

    assertEquals(-1, SmartConditions.resolveUnlockBudgetAction(true, under, SaverPrefs.UNLOCK_ACTION_ULTRA_SAVER, false, false))
    assertEquals(-1, SmartConditions.resolveUnlockBudgetAction(false, over, SaverPrefs.UNLOCK_ACTION_ULTRA_SAVER, false, false))
    assertEquals(-1, SmartConditions.resolveUnlockBudgetAction(true, over, SaverPrefs.UNLOCK_ACTION_ULTRA_SAVER, true, false))
    assertEquals(-1, SmartConditions.resolveUnlockBudgetAction(true, over, SaverPrefs.UNLOCK_ACTION_ULTRA_SAVER, false, true))

    assertEquals(
      SaverPrefs.UNLOCK_ACTION_NOTIFY_ONLY,
      SmartConditions.resolveUnlockBudgetAction(true, over, SaverPrefs.UNLOCK_ACTION_NOTIFY_ONLY, false, false)
    )
    assertEquals(
      SaverPrefs.UNLOCK_ACTION_NORMAL_SAVER,
      SmartConditions.resolveUnlockBudgetAction(true, over, SaverPrefs.UNLOCK_ACTION_NORMAL_SAVER, false, false)
    )
    assertEquals(
      SaverPrefs.UNLOCK_ACTION_ULTRA_SAVER,
      SmartConditions.resolveUnlockBudgetAction(true, over, SaverPrefs.UNLOCK_ACTION_ULTRA_SAVER, false, false)
    )
    assertEquals(
      SaverPrefs.UNLOCK_ACTION_STRICT_MINDFUL,
      SmartConditions.resolveUnlockBudgetAction(true, over, SaverPrefs.UNLOCK_ACTION_STRICT_MINDFUL, false, false)
    )

    // Strict Mindful Pause override enables pause even if regular toggle is off, boosts duration, and narrows intent options
    assertTrue(MindfulPauseHelper.isEffectivelyEnabled(mindfulPauseEnabled = false, strictUnlockOverrideActive = true))
    assertFalse(MindfulPauseHelper.isEffectivelyEnabled(mindfulPauseEnabled = false, strictUnlockOverrideActive = false))
    assertEquals(
      10,
      MindfulPauseHelper.computeEffectivePauseSeconds(
        baseSeconds = 5,
        sleepGateEnabled = false,
        sleepGateHour = 23,
        sleepGateMinute = 0,
        currentHour = 14,
        currentMinute = 0,
        strictUnlockOverrideActive = true
      )
    )
    assertEquals(
      20,
      MindfulPauseHelper.computeEffectivePauseSeconds(
        baseSeconds = 10,
        sleepGateEnabled = true,
        sleepGateHour = 23,
        sleepGateMinute = 0,
        currentHour = 23,
        currentMinute = 30,
        strictUnlockOverrideActive = true
      )
    )
    assertEquals(listOf(2), MindfulPauseHelper.effectiveIntentOptionsMinutes(strictUnlockOverrideActive = true))
    assertEquals(listOf(2, 5, 10), MindfulPauseHelper.effectiveIntentOptionsMinutes(strictUnlockOverrideActive = false))
  }

  @Test
  fun bug2And3_all12Languages_localizeNewUnlockBudgetAndQuestStrings() {
    for (mode in 1..12) {
      val s = AppStrings.forMode(mode)
      assertTrue(s.unlockBudgetActionTitle.isNotBlank())
      assertTrue(s.unlockBudgetActionNotify.isNotBlank())
      assertTrue(s.unlockBudgetActionNormal.isNotBlank())
      assertTrue(s.unlockBudgetActionUltra.isNotBlank())
      assertTrue(s.unlockBudgetActionStrictMindful.isNotBlank())
      assertTrue(s.unlockBudgetStrictBadge.isNotBlank())
      assertTrue(s.unlockBudgetStrictNeedAppsHint.isNotBlank())
      assertTrue(s.countdownReasonUnlockBudgetFmt(35, 30).isNotBlank())
      assertTrue(s.dailyQuestFailed.isNotBlank())
      assertTrue(s.dailyQuestCheckpointHintFmt(20).isNotBlank())
      if (mode != 2) {
        assertNotEquals("mode=$mode unlockBudgetActionTitle", EnStrings.unlockBudgetActionTitle, s.unlockBudgetActionTitle)
        assertNotEquals("mode=$mode dailyQuestFailed", EnStrings.dailyQuestFailed, s.dailyQuestFailed)
      }
    }
  }

  // --- Bug 3: Daily Micro-Quests accuracy ---
  @Test
  fun bug3_dailyMicroQuests_doNotPrematurelyCompleteAndDetectFailureAccurately() {
    // UNDER_UNLOCKS before 20:00 checkpoint: NOT completed yet, NOT failed
    val morningUnlocks = SamiraQuestHelper.evaluateQuest(
      type = DailyMicroQuestType.UNDER_UNLOCKS,
      unlockCountToday = 5,
      pomodoroCompletedToday = 0,
      elapsedSeconds = 600L,
      targetMinutes = 60,
      mindfulStepBacksToday = 0,
      currentHour = 10,
      hasUsageAccess = true
    )
    assertFalse(morningUnlocks.isCompleted)
    assertFalse(morningUnlocks.isFailed)
    assertTrue(morningUnlocks.requiresCheckpoint)

    // UNDER_UNLOCKS exceeded (55 > 35): FAILS immediately even at 21:00
    val failedUnlocks = SamiraQuestHelper.evaluateQuest(
      type = DailyMicroQuestType.UNDER_UNLOCKS,
      unlockCountToday = 55,
      pomodoroCompletedToday = 0,
      elapsedSeconds = 600L,
      targetMinutes = 60,
      mindfulStepBacksToday = 0,
      currentHour = 21,
      hasUsageAccess = true
    )
    assertFalse(failedUnlocks.isCompleted)
    assertTrue(failedUnlocks.isFailed)

    // UNDER_UNLOCKS at 20:00 checkpoint under limit (including 0 unlocks): COMPLETED
    val eveningUnlocks = SamiraQuestHelper.evaluateQuest(
      type = DailyMicroQuestType.UNDER_UNLOCKS,
      unlockCountToday = 22,
      pomodoroCompletedToday = 0,
      elapsedSeconds = 600L,
      targetMinutes = 60,
      mindfulStepBacksToday = 0,
      currentHour = 20,
      hasUsageAccess = true
    )
    assertTrue(eveningUnlocks.isCompleted)
    assertFalse(eveningUnlocks.isFailed)

    // UNDER_TARGET_BUDGET (60m target -> 51m budget)
    val morningBudget = SamiraQuestHelper.evaluateQuest(
      type = DailyMicroQuestType.UNDER_TARGET_BUDGET,
      unlockCountToday = 5,
      pomodoroCompletedToday = 0,
      elapsedSeconds = 600L,
      targetMinutes = 60,
      mindfulStepBacksToday = 0,
      currentHour = 12,
      hasUsageAccess = true
    )
    assertFalse(morningBudget.isCompleted)
    assertFalse(morningBudget.isFailed)

    val failedBudget = SamiraQuestHelper.evaluateQuest(
      type = DailyMicroQuestType.UNDER_TARGET_BUDGET,
      unlockCountToday = 5,
      pomodoroCompletedToday = 0,
      elapsedSeconds = 3900L, // 65m > 51m
      targetMinutes = 60,
      mindfulStepBacksToday = 0,
      currentHour = 21,
      hasUsageAccess = true
    )
    assertFalse(failedBudget.isCompleted)
    assertTrue(failedBudget.isFailed)

    // Action quests (Pomodoro & Step Back) complete immediately at any hour
    val pomoDone = SamiraQuestHelper.evaluateQuest(
      type = DailyMicroQuestType.COMPLETE_POMODORO,
      unlockCountToday = 0,
      pomodoroCompletedToday = 1,
      elapsedSeconds = 0L,
      targetMinutes = 60,
      mindfulStepBacksToday = 0,
      currentHour = 9,
      hasUsageAccess = false
    )
    assertTrue(pomoDone.isCompleted)
    assertFalse(pomoDone.isFailed)

    // Mindful Pause unavailable -> questForDateKey never assigns impossible MINDFUL_STEP_BACK
    for (day in 1..30) {
      val q = SamiraQuestHelper.questForDateKey("2026-12-%02d".format(day), mindfulPauseAvailable = false)
      assertNotEquals(DailyMicroQuestType.MINDFUL_STEP_BACK, q)
    }

    // Mid-day quest stability: persisted quest stays stable when Mindful Pause is toggled on/off
    assertEquals(
      DailyMicroQuestType.COMPLETE_POMODORO,
      SamiraQuestHelper.resolveStableQuestForDay(
        dateKey = "2026-12-15",
        persistedDateKey = "2026-12-15",
        persistedTypeName = DailyMicroQuestType.COMPLETE_POMODORO.name,
        mindfulPauseAvailable = true,
        alreadyCompletedToday = false
      )
    )
    // Already completed MINDFUL_STEP_BACK stays MINDFUL_STEP_BACK even if Mindful Pause is disabled later
    assertEquals(
      DailyMicroQuestType.MINDFUL_STEP_BACK,
      SamiraQuestHelper.resolveStableQuestForDay(
        dateKey = "2026-12-15",
        persistedDateKey = "2026-12-15",
        persistedTypeName = DailyMicroQuestType.MINDFUL_STEP_BACK.name,
        mindfulPauseAvailable = false,
        alreadyCompletedToday = true
      )
    )
    // Uncompleted MINDFUL_STEP_BACK falls back to COMPLETE_POMODORO if Mindful Pause is turned off
    assertEquals(
      DailyMicroQuestType.COMPLETE_POMODORO,
      SamiraQuestHelper.resolveStableQuestForDay(
        dateKey = "2026-12-15",
        persistedDateKey = "2026-12-15",
        persistedTypeName = DailyMicroQuestType.MINDFUL_STEP_BACK.name,
        mindfulPauseAvailable = false,
        alreadyCompletedToday = false
      )
    )
  }

  // --- Bug 4: Strict Lock / Focus Lock widget & rule protection ---
  @Test
  fun bug4_focusLockGuard_blocksWidgetAndAutoRuleRelaxationsWhenLocked() {
    // Unlocked (0) allows everything
    assertFalse(FocusLockGuard.isWidgetActionBlocked(0, NotificationHelper.ACTION_CYCLE_WIDGET_PROFILE))
    assertFalse(FocusLockGuard.isWidgetActionBlocked(0, NotificationHelper.ACTION_SNOOZE_15))
    assertFalse(FocusLockGuard.isWidgetActionBlocked(0, NotificationHelper.ACTION_TOGGLE_VACATION, isVacationCurrently = false))
    assertFalse(FocusLockGuard.isWidgetActionBlocked(0, NotificationHelper.ACTION_TOGGLE_POMODORO, isPomodoroRunning = true))

    // Strict Lock (3) blocks all profile cycling, snooze, vacation ON, and unplug focus,
    // while ALWAYS allowing Pomodoro start AND stop (Pomodoro never relaxes daily limits)
    assertTrue(FocusLockGuard.isWidgetActionBlocked(3, NotificationHelper.ACTION_CYCLE_WIDGET_PROFILE))
    assertTrue(FocusLockGuard.isWidgetActionBlocked(3, NotificationHelper.ACTION_SNOOZE_15))
    assertTrue(FocusLockGuard.isWidgetActionBlocked(3, NotificationHelper.ACTION_TOGGLE_VACATION, isVacationCurrently = false))
    assertFalse(FocusLockGuard.isWidgetActionBlocked(3, NotificationHelper.ACTION_TOGGLE_VACATION, isVacationCurrently = true))
    assertTrue(FocusLockGuard.isWidgetActionBlocked(3, NotificationHelper.ACTION_APPLY_UNPLUG_FOCUS, currentTargetMinutes = 60, newTargetMinutes = 30))
    assertFalse(FocusLockGuard.isWidgetActionBlocked(3, NotificationHelper.ACTION_TOGGLE_POMODORO, isPomodoroRunning = true))
    assertFalse(FocusLockGuard.isWidgetActionBlocked(3, NotificationHelper.ACTION_TOGGLE_POMODORO, isPomodoroRunning = false))
    assertFalse(FocusLockGuard.isAutoProfileRuleAllowed(focusLockMode = 3, currentTargetMinutes = 60, newTargetMinutes = 30))

    // Other Focus Lock modes (Math=1, PIN=2, Bio=4) also block widget cycling, snooze, vacation ON, and raising target,
    // while allowing Pomodoro start and stop
    for (mode in listOf(1, 2, 4)) {
      assertTrue(FocusLockGuard.isWidgetActionBlocked(mode, NotificationHelper.ACTION_CYCLE_WIDGET_PROFILE))
      assertTrue(FocusLockGuard.isWidgetActionBlocked(mode, NotificationHelper.ACTION_SNOOZE_15))
      assertTrue(FocusLockGuard.isWidgetActionBlocked(mode, NotificationHelper.ACTION_TOGGLE_VACATION, isVacationCurrently = false))
      assertFalse(FocusLockGuard.isWidgetActionBlocked(mode, NotificationHelper.ACTION_TOGGLE_POMODORO, isPomodoroRunning = true))
      assertFalse(FocusLockGuard.isWidgetActionBlocked(mode, NotificationHelper.ACTION_TOGGLE_POMODORO, isPomodoroRunning = false))
      assertTrue(
        FocusLockGuard.isWidgetActionBlocked(
          focusLockMode = mode,
          action = NotificationHelper.ACTION_APPLY_UNPLUG_FOCUS,
          currentTargetMinutes = 20,
          newTargetMinutes = 30
        )
      )
      assertFalse(
        FocusLockGuard.isAutoProfileRuleAllowed(
          focusLockMode = mode,
          currentTargetMinutes = 30,
          newTargetMinutes = 120
        )
      )
      assertTrue(
        FocusLockGuard.isAutoProfileRuleAllowed(
          focusLockMode = mode,
          currentTargetMinutes = 60,
          newTargetMinutes = 30
        )
      )
    }

    // Strict Lock (3) must never be downgraded by automatic restoration (e.g. Calendar Focus exit)
    assertFalse(FocusLockGuard.canRestoreFocusLock(currentLockMode = 3, previousLockMode = 0))
    assertFalse(FocusLockGuard.canRestoreFocusLock(currentLockMode = 3, previousLockMode = 1))
    assertTrue(FocusLockGuard.canRestoreFocusLock(currentLockMode = 3, previousLockMode = 3))
    assertTrue(FocusLockGuard.canRestoreFocusLock(currentLockMode = 1, previousLockMode = 0))
    assertFalse(FocusLockGuard.canRestoreFocusLock(currentLockMode = 1, previousLockMode = -1))
  }

  // --- Bug 6: Calendar Reminder TTS 3-second timing ---
  @Test
  fun bug6_calendarReminderTtsTiming_waits3SecondsWhenSoundOnAndResumesOnlyWhenActive() {
    assertEquals(3_000L, CalendarReminderTtsTiming.computeTtsDelayMs(soundEnabled = true, ttsEnabled = true))
    assertEquals(0L, CalendarReminderTtsTiming.computeTtsDelayMs(soundEnabled = false, ttsEnabled = true))
    assertEquals(-1L, CalendarReminderTtsTiming.computeTtsDelayMs(soundEnabled = true, ttsEnabled = false))
    assertEquals(-1L, CalendarReminderTtsTiming.computeTtsDelayMs(soundEnabled = false, ttsEnabled = false))

    assertTrue(
      CalendarReminderTtsTiming.shouldResumeAlarmAfterTts(
        soundEnabled = true,
        alertsStopped = false,
        actionHandled = false,
        nowMs = 10_000L,
        alertTimeoutAtMs = 25_000L
      )
    )
    assertFalse(
      CalendarReminderTtsTiming.shouldResumeAlarmAfterTts(
        soundEnabled = true,
        alertsStopped = true,
        actionHandled = false,
        nowMs = 10_000L,
        alertTimeoutAtMs = 25_000L
      )
    )
    assertFalse(
      CalendarReminderTtsTiming.shouldResumeAlarmAfterTts(
        soundEnabled = true,
        alertsStopped = false,
        actionHandled = true,
        nowMs = 10_000L,
        alertTimeoutAtMs = 25_000L
      )
    )
    assertFalse(
      CalendarReminderTtsTiming.shouldResumeAlarmAfterTts(
        soundEnabled = true,
        alertsStopped = false,
        actionHandled = false,
        nowMs = 26_000L,
        alertTimeoutAtMs = 25_000L
      )
    )
  }

  // --- Fix 1: Strict Lock blocks ALL Quick Profiles, Custom Profiles & Saver Mode changes ---
  @Test
  fun fix1_strictLock_blocksAllQuickProfilesCustomProfilesAndSaverModeChanges() {
    // Unlocked (0) allows everything
    for (pid in 0..2) {
      assertFalse(FocusLockGuard.requiresUnlockForQuickProfile(0, 30, 0, pid))
    }
    assertFalse(FocusLockGuard.requiresUnlockForCustomProfile(0, 30, 0, 120, 1, pauseCharging = true))
    assertFalse(FocusLockGuard.requiresUnlockForCustomProfileManage(0))
    assertFalse(FocusLockGuard.requiresUnlockForSaverModeChange(0, 0, 1))

    // Strict Lock (3) blocks EVERY quick profile (Normal=0, Focus=1, Travel=2) regardless of target
    for (pid in 0..2) {
      assertTrue(FocusLockGuard.requiresUnlockForQuickProfile(3, 120, 0, pid))
      assertTrue(FocusLockGuard.requiresUnlockForQuickProfile(3, 30, 0, pid))
    }
    // Strict Lock (3) blocks EVERY custom profile apply & add/delete
    assertTrue(FocusLockGuard.requiresUnlockForCustomProfile(3, 60, 0, 20, 0, pauseCharging = false))
    assertTrue(FocusLockGuard.requiresUnlockForCustomProfile(3, 60, 0, 120, 1, pauseCharging = true))
    assertTrue(FocusLockGuard.requiresUnlockForCustomProfileManage(3))
    // Strict Lock (3) blocks changing saver mode in any direction (when different from current)
    assertTrue(FocusLockGuard.requiresUnlockForSaverModeChange(3, 0, 1))
    assertTrue(FocusLockGuard.requiresUnlockForSaverModeChange(3, 0, 2))
    assertTrue(FocusLockGuard.requiresUnlockForSaverModeChange(3, 2, 1))
    assertTrue(FocusLockGuard.requiresUnlockForSaverModeChange(3, 1, 0))
    assertFalse(FocusLockGuard.requiresUnlockForSaverModeChange(3, 0, 0))

    // Math/PIN/Biometric (1, 2, 4) block saver mode downgrades, allow tightening, and protect profiles
    for (mode in listOf(1, 2, 4)) {
      assertTrue(FocusLockGuard.requiresUnlockForSaverModeChange(mode, 0, 1))
      assertTrue(FocusLockGuard.requiresUnlockForSaverModeChange(mode, 0, 2))
      assertTrue(FocusLockGuard.requiresUnlockForSaverModeChange(mode, 2, 1))
      assertFalse(FocusLockGuard.requiresUnlockForSaverModeChange(mode, 1, 0))
      assertFalse(FocusLockGuard.requiresUnlockForSaverModeChange(mode, 2, 0))
      assertTrue(FocusLockGuard.requiresUnlockForQuickProfile(mode, 60, 0, 0))
      assertTrue(FocusLockGuard.requiresUnlockForQuickProfile(mode, 60, 0, 1))
      assertTrue(FocusLockGuard.requiresUnlockForQuickProfile(mode, 60, 0, 2))
      assertTrue(FocusLockGuard.requiresUnlockForCustomProfile(mode, 60, 0, 90, 0))
      assertTrue(FocusLockGuard.requiresUnlockForCustomProfile(mode, 60, 0, 30, 1))
      assertTrue(FocusLockGuard.requiresUnlockForCustomProfile(mode, 60, 0, 30, 0, pauseCharging = true))
      assertFalse(FocusLockGuard.requiresUnlockForCustomProfile(mode, 60, 0, 30, 0, pauseCharging = false))
      assertTrue(FocusLockGuard.requiresUnlockForCustomProfileManage(mode))
    }
  }

  // --- Fix 2: CountdownActivity dismissal guard & Time-Up remaining calculation ---
  @Test
  fun fix2_countdownAndMindfulDismissalGuards() {
    assertTrue(CountdownActivity.shouldBlockDismissal(previewMode = false, actionHandled = false, biometricInProgress = false))
    assertFalse(CountdownActivity.shouldBlockDismissal(previewMode = true, actionHandled = false, biometricInProgress = false))
    assertFalse(CountdownActivity.shouldBlockDismissal(previewMode = false, actionHandled = true, biometricInProgress = false))
    assertFalse(CountdownActivity.shouldBlockDismissal(previewMode = false, actionHandled = false, biometricInProgress = true))

    assertEquals(10, MindfulPauseActivity.computeRemainingTimeUpSeconds(endMs = 20_000L, nowMs = 10_000L))
    assertEquals(10, MindfulPauseActivity.computeRemainingTimeUpSeconds(endMs = 19_001L, nowMs = 10_000L))
    assertEquals(9, MindfulPauseActivity.computeRemainingTimeUpSeconds(endMs = 19_000L, nowMs = 10_000L))
    assertEquals(1, MindfulPauseActivity.computeRemainingTimeUpSeconds(endMs = 10_001L, nowMs = 10_000L))
    assertEquals(0, MindfulPauseActivity.computeRemainingTimeUpSeconds(endMs = 10_000L, nowMs = 10_000L))
    assertEquals(0, MindfulPauseActivity.computeRemainingTimeUpSeconds(endMs = 9_000L, nowMs = 10_000L))
    assertEquals(10, MindfulPauseActivity.computeRemainingTimeUpSeconds(endMs = 50_000L, nowMs = 10_000L))

    // CountdownActivity wall-clock deadline calculation (survives rotation/recreation without resetting)
    assertEquals(10, CountdownActivity.computeRemainingSeconds(endMs = 20_000L, nowMs = 10_000L, totalSeconds = 10))
    assertEquals(4, CountdownActivity.computeRemainingSeconds(endMs = 13_001L, nowMs = 10_000L, totalSeconds = 10))
    assertEquals(0, CountdownActivity.computeRemainingSeconds(endMs = 10_000L, nowMs = 10_000L, totalSeconds = 10))
    assertEquals(10, CountdownActivity.computeRemainingSeconds(endMs = 99_000L, nowMs = 10_000L, totalSeconds = 10))

    // Settings/Security packages must be blocked during active Countdown unless an actual saver toggle is pending
    val supported = setOf("com.android.settings", "com.miui.securitycenter")
    assertTrue(
      UltraSaverAccessibilityService.shouldBlockPackageDuringCountdown(
        pkg = "com.android.settings",
        ownPackageName = "com.hann.autoultrasaver",
        isEnforcementPending = true,
        isBiometricInProgress = false,
        isCountdownActive = false,
        hasPendingSaverAction = false,
        supportedA11yPackages = supported
      )
    )
    assertTrue(
      UltraSaverAccessibilityService.shouldBlockPackageDuringCountdown(
        pkg = "com.miui.securitycenter",
        ownPackageName = "com.hann.autoultrasaver",
        isEnforcementPending = true,
        isBiometricInProgress = false,
        isCountdownActive = false,
        hasPendingSaverAction = false,
        supportedA11yPackages = supported
      )
    )
    assertFalse(
      UltraSaverAccessibilityService.shouldBlockPackageDuringCountdown(
        pkg = "com.miui.securitycenter",
        ownPackageName = "com.hann.autoultrasaver",
        isEnforcementPending = true,
        isBiometricInProgress = false,
        isCountdownActive = false,
        hasPendingSaverAction = true,
        supportedA11yPackages = supported
      )
    )
    assertFalse(
      UltraSaverAccessibilityService.shouldBlockPackageDuringCountdown(
        pkg = "com.android.settings",
        ownPackageName = "com.hann.autoultrasaver",
        isEnforcementPending = true,
        isBiometricInProgress = true,
        isCountdownActive = false,
        hasPendingSaverAction = false,
        supportedA11yPackages = supported
      )
    )
    assertFalse(
      UltraSaverAccessibilityService.shouldBlockPackageDuringCountdown(
        pkg = "com.hann.autoultrasaver",
        ownPackageName = "com.hann.autoultrasaver",
        isEnforcementPending = true,
        isBiometricInProgress = false,
        isCountdownActive = true,
        hasPendingSaverAction = false,
        supportedA11yPackages = supported
      )
    )
  }

  // --- Fix 3: Mindful Pause grace expiry -> 10-second uncloseable Time-Up Lockout ---
  @Test
  fun fix3_mindfulGraceExpiry_enforces10SecondTimeUpLockoutWithoutBypass() {
    val pkg = "com.google.android.youtube"
    val ownPkg = "com.hann.autoultrasaver"
    val selected = setOf(pkg)
    MindfulPauseHelper.clearGracePeriods()

    try {
      val t0 = 10_000_000L
      // 1. Fresh app open -> normal mindful pause
      val fresh = MindfulPauseHelper.resolveAppOpenDecision(
        packageName = pkg,
        enabled = true,
        selectedApps = selected,
        nowMs = t0,
        ownPackageName = ownPkg,
        overlayActive = false
      )
      assertEquals(MindfulLaunchAction.NORMAL_PAUSE, fresh.action)

      // 2. User chooses 2 min grace -> inside grace returns NONE
      MindfulPauseHelper.grantGracePeriod(pkg, nowMs = t0, graceMs = 2 * 60_000L)
      val insideGrace = MindfulPauseHelper.resolveAppOpenDecision(
        packageName = pkg,
        enabled = true,
        selectedApps = selected,
        nowMs = t0 + 60_000L,
        ownPackageName = ownPkg,
        overlayActive = false
      )
      assertEquals(MindfulLaunchAction.NONE, insideGrace.action)

      // 3. Grace expires -> triggers 10-second Time-Up Lockout!
      val expiredTime = t0 + 2 * 60_000L + 500L
      val timeUp = MindfulPauseHelper.resolveAppOpenDecision(
        packageName = pkg,
        enabled = true,
        selectedApps = selected,
        nowMs = expiredTime,
        ownPackageName = ownPkg,
        overlayActive = false
      )
      assertEquals(MindfulLaunchAction.TIME_UP_LOCKOUT, timeUp.action)
      assertEquals(2, timeUp.graceMinutes)
      assertEquals(expiredTime + MindfulPauseHelper.TIME_UP_LOCK_MS, timeUp.timeUpEndMs)

      // 4. Attempting to return to the app 1 second later MUST re-trigger TIME_UP_LOCKOUT with same deadline (no debounce bypass!)
      val reopenAttempt = MindfulPauseHelper.resolveAppOpenDecision(
        packageName = pkg,
        enabled = true,
        selectedApps = selected,
        nowMs = expiredTime + 1_000L,
        ownPackageName = ownPkg,
        overlayActive = false
      )
      assertEquals(MindfulLaunchAction.TIME_UP_LOCKOUT, reopenAttempt.action)
      assertEquals(timeUp.timeUpEndMs, reopenAttempt.timeUpEndMs)
      assertTrue(MindfulPauseHelper.anyActiveTimeUpLockout(expiredTime + 5_000L) != null)
      assertTrue(MindfulPauseHelper.anyActiveTimeUpLockout(expiredTime + 10_000L) == null)

      // 5. After lockout expires/clears, next open is a fresh normal pause
      MindfulPauseHelper.clearTimeUpLockout(pkg)
      val afterLockout = MindfulPauseHelper.resolveAppOpenDecision(
        packageName = pkg,
        enabled = true,
        selectedApps = selected,
        nowMs = expiredTime + 15_000L,
        ownPackageName = ownPkg,
        overlayActive = false
      )
      assertEquals(MindfulLaunchAction.NORMAL_PAUSE, afterLockout.action)

      // 6. markGraceExpired when user was outside app -> reopening triggers 10s Time-Up Lockout
      MindfulPauseHelper.markGraceExpired(pkg, minutes = 5)
      val reopenAfterAlarm = MindfulPauseHelper.resolveAppOpenDecision(
        packageName = pkg,
        enabled = true,
        selectedApps = selected,
        nowMs = expiredTime + 20_000L,
        ownPackageName = ownPkg,
        overlayActive = false
      )
      assertEquals(MindfulLaunchAction.TIME_UP_LOCKOUT, reopenAfterAlarm.action)
      assertEquals(5, reopenAfterAlarm.graceMinutes)

      // 7. Grace expiry receiver decision: only launch immediately when target app is confirmed in foreground
      assertEquals(
        MindfulGraceExpiryAction.LAUNCH_IMMEDIATELY,
        MindfulPauseHelper.resolveGraceExpiryAction(
          targetPackage = pkg,
          usageForegroundPkg = pkg,
          liveActiveWindowPkg = null,
          isScreenInteractive = true
        )
      )
      assertEquals(
        MindfulGraceExpiryAction.LAUNCH_IMMEDIATELY,
        MindfulPauseHelper.resolveGraceExpiryAction(
          targetPackage = pkg,
          usageForegroundPkg = null,
          liveActiveWindowPkg = pkg,
          isScreenInteractive = true
        )
      )
      // User already left to another app or Home, or foreground is unknown/screen off -> MARK_EXPIRED (never hijack)
      assertEquals(
        MindfulGraceExpiryAction.MARK_EXPIRED,
        MindfulPauseHelper.resolveGraceExpiryAction(
          targetPackage = pkg,
          usageForegroundPkg = "com.whatsapp",
          liveActiveWindowPkg = pkg,
          isScreenInteractive = true
        )
      )
      assertEquals(
        MindfulGraceExpiryAction.MARK_EXPIRED,
        MindfulPauseHelper.resolveGraceExpiryAction(
          targetPackage = pkg,
          usageForegroundPkg = null,
          liveActiveWindowPkg = "com.mi.android.globallauncher",
          isScreenInteractive = true
        )
      )
      assertEquals(
        MindfulGraceExpiryAction.MARK_EXPIRED,
        MindfulPauseHelper.resolveGraceExpiryAction(
          targetPackage = pkg,
          usageForegroundPkg = null,
          liveActiveWindowPkg = null,
          isScreenInteractive = true
        )
      )
      assertEquals(
        MindfulGraceExpiryAction.MARK_EXPIRED,
        MindfulPauseHelper.resolveGraceExpiryAction(
          targetPackage = pkg,
          usageForegroundPkg = pkg,
          liveActiveWindowPkg = pkg,
          isScreenInteractive = false
        )
      )

      // 8. Persistence serialization round-trip (process-death resilience)
      val encodedGrace = MindfulPauseHelper.encodeGraceEntry(pkg, 12_345_678L, 5)
      assertEquals(Triple(pkg, 12_345_678L, 5), MindfulPauseHelper.parseGraceEntry(encodedGrace))
      assertEquals(null, MindfulPauseHelper.parseGraceEntry("corrupted"))
      assertEquals(null, MindfulPauseHelper.parseGraceEntry("$pkg|-1|5"))
      val encodedExpired = MindfulPauseHelper.encodeExpiredEntry(pkg, 2)
      assertEquals(pkg to 2, MindfulPauseHelper.parseExpiredEntry(encodedExpired))
      assertEquals(null, MindfulPauseHelper.parseExpiredEntry("bad"))

      // 9. Localized strings present across all 12 languages and distinct in Turkish
      for (mode in 1..12) {
        val s = AppStrings.forMode(mode)
        assertTrue(s.mindfulTimeUpBadge.isNotBlank())
        assertTrue(s.mindfulTimeUpTitleFmt(5).contains("5"))
        assertTrue(s.mindfulTimeUpBodyFmt("YouTube").contains("YouTube"))
        assertTrue(s.mindfulTimeUpLockedBtnFmt(10).contains("10"))
        assertTrue(s.mindfulTimeUpNoBypassHint.isNotBlank())
      }
      assertNotEquals(EnStrings.mindfulTimeUpBadge, TrStrings.mindfulTimeUpBadge)
      assertNotEquals(EnStrings.mindfulTimeUpNoBypassHint, TrStrings.mindfulTimeUpNoBypassHint)
    } finally {
      MindfulPauseHelper.clearGracePeriods()
    }
  }

  // --- Fix 4: Pomodoro card default order, legacy "calendar" migration & active visibility ---
  @Test
  fun fix4_homeCardOrder_migratesLegacyKeyAndShowsPomodoroCard() {
    assertEquals(
      listOf("hero", "quick_actions", "pomodoro", "stats"),
      SaverPrefs.DEFAULT_HOME_CARD_ORDER
    )
    // Legacy "calendar" key migrates to "pomodoro" while keeping user's custom position
    assertEquals(
      listOf("hero", "stats", "pomodoro", "quick_actions"),
      SaverPrefs.normalizeHomeCardOrder(listOf("hero", "stats", "calendar", "quick_actions"))
    )
    // Empty / corrupted / duplicate order still includes all 4 cards including "pomodoro"
    assertEquals(
      SaverPrefs.DEFAULT_HOME_CARD_ORDER,
      SaverPrefs.normalizeHomeCardOrder(emptyList())
    )
    assertEquals(
      listOf("stats", "hero", "quick_actions", "pomodoro"),
      SaverPrefs.normalizeHomeCardOrder(listOf("stats", "unknown_card", "stats"))
    )

    // Default toggle ON shows Pomodoro; toggle OFF hides idle Pomodoro; active Pomodoro ALWAYS shows!
    assertTrue(SaverPrefs.shouldShowPomodoroCardOnHome(showHomePomodoroCard = true, pomodoroEndMs = 0L, nowMs = 1_000L))
    assertFalse(SaverPrefs.shouldShowPomodoroCardOnHome(showHomePomodoroCard = false, pomodoroEndMs = 0L, nowMs = 1_000L))
    assertTrue(SaverPrefs.shouldShowPomodoroCardOnHome(showHomePomodoroCard = false, pomodoroEndMs = 5_000L, nowMs = 1_000L))
    assertFalse(SaverPrefs.shouldShowPomodoroCardOnHome(showHomePomodoroCard = false, pomodoroEndMs = 1_000L, nowMs = 1_000L))
  }
}
