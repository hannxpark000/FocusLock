package com.hann.autoultrasaver

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import java.util.Locale

interface AppStringsData {
  val isEnglish: Boolean
  val localeTag: String
  val appName: String
  val settings: String
  val homeTitle: String
  val homeSubtitle: String
  val conditionsTitle: String
  val conditionsSubtitle: String
  val scheduleTitle: String
  val scheduleSubtitle: String
  val settingsTitle: String
  val settingsSubtitle: String
  val searchNoResults: String
  val usageGuide: String
  val setupComplete: String
  val usagePermDesc: String
  val grantUsagePerm: String
  val accPermDesc: String
  val openAccPerm: String
  val todayScreenTime: String
  val statusFrozen: String
  val statusDone: String
  val statusSnoozed: String
  val statusActive: String
  val statusWaiting: String
  val waitingForPerm: String
  val vacationActive: String
  val autoProtectionOff: String
  val normalOpenedToday: String
  val ultraTriggeredToday: String
  val snoozedForMin: (Long) -> String
  val limitReachedReady: String
  val remainingFmt: (String, String) -> String
  val targetFmt: (String) -> String
  val unlocksLabel: String
  val sessionLabel: String
  val streakLabel: String
  val streakDaysFmt: (Int) -> String
  val rearmButton: String
  val cancelSnoozeButton: String
  val snoozeBtnFmt: (Int) -> String
  val snoozeLimitReached: String
  val snoozedToastFmt: (Int) -> String
  val undo: String
  val weekdayLimitTitle: String
  val dailyLimitTitle: String
  val selectedFmt: (String) -> String
  val modeOnLimitTitle: String
  val ultraModeChip: String
  val normalSaverChip: String
  val stagedModeChip: String
  val quickProfilesTitle: String
  val profileNormal: String
  val profileFocus: String
  val profileTravel: String
  val profileAppliedFmt: (String) -> String
  val appLimitsTitle: String
  val appLimitsSubEmpty: String
  val appLimitsSubCountFmt: (Int) -> String
  val appLimitsDialogTitle: String
  val appLimitsNone: String
  val focusLockTitle: String
  val focusLockOff: String
  val focusLockMath: String
  val focusLockPin: String
  val focusPinHint: String
  val focusUnlockTitle: String
  val focusMathPromptFmt: (Int, Int) -> String
  val focusPinPrompt: String
  val focusWrongAnswer: String
  val unlockBtn: String
  val widgetThemeTitle: String
  val widgetEmerald: String
  val widgetAmoled: String
  val widgetGlass: String
  val widgetFreezeBtn: String
  val widgetUnfreezeBtn: String
  val weeklySummaryTitle: String
  val weeklySummarySub: String
  val notifWeeklyTitle: String
  val notifWeeklyBodyFmt: (String, String) -> String
  val hourlyCardTitle: String
  val restrictedGuideBtn: String
  val restrictedGuideTitle: String
  val restrictedGuideBody: String
  val openAppInfoBtn: String
  val countdownReasonAppLimitFmt: (String, Int) -> String
  val stagedNormalToast: String
  val dndOnSaverTitle: String
  val dndOnSaverSub: String
  val dndPermToast: String
  val rolloverTitle: String
  val rolloverSub: String
  val rolloverBonusFmt: (Int) -> String
  val saveCustomProfileBtn: String
  val saveCustomProfileTitle: String
  val customProfileHint: String
  val saveBtn: String
  val btSpecificTitle: String
  val btAllDevices: String
  val btSelectedFmt: (Int) -> String
  val btPickerTitle: String
  val btNoConnectedDevices: String
  val monthlySummaryTitle: String
  val monthlyAvgLabel: String
  val monthlyGoalRateLabel: String
  val monthlyPeakLabel: String
  val appDetailShareFmt: (Int) -> String
  val appDetailLast7Days: String
  val logFilterAll: String
  val logFilterTriggers: String
  val logFilterSnoozes: String
  val logFilterOther: String
  val shareBtn: String
  val notEnoughDataToday: String
  val topAppsTitle: String
  val seeAll: String
  val last7DaysTitle: String
  val totalFmt: (String) -> String
  val vsLastWeekFmt: (String, Int) -> String
  val reportBtn: String
  val triggeredAtFmt: (String) -> String
  val notTriggered: String
  val normalSaverBtn: String
  val tryUltraBtn: String
  val normalSaverOnToast: String
  val normalSaverOffToast: String
  val openingBatteryScreenToast: String
  val batteryAutoCardTitle: String
  val normalBelowTitle: (Int) -> String
  val normalBelowSub: String
  val ultraBelowTitle: (Int) -> String
  val ultraBelowSub: String
  val disableNormalOnChargeTitle: String
  val disableNormalOnChargeSub: String
  val autoProtectionTitle: String
  val autoProtectionSub: String
  val vacationModeTitle: String
  val vacationModeSub: String
  val pauseChargingTitle: String
  val pauseChargingSub: String
  val pauseCallNavTitle: String
  val pauseCallNavSub: String
  val pauseBtTitle: String
  val pauseBtSub: String
  val batteryThreshTitle: (Int) -> String
  val batteryThreshSub: String
  val tempThreshTitle: String
  val tempThreshSub: String
  val exemptAppsTitle: String
  val noExemptApps: String
  val exemptAppsCountFmt: (Int) -> String
  val choose: String
  val scheduleResetTitle: String
  val autoReturnTitle: String
  val autoReturnSubFmt: (Int) -> String
  val weekendLimitTitle: String
  val weekendLimitSubFmt: (String) -> String
  val weekendLabelFmt: (String) -> String
  val activeWindowTitle: String
  val activeWindowSubFmt: (Int, Int) -> String
  val startLabel: String
  val endLabel: String
  val alertsSnoozeTitle: String
  val countdownDurationTitle: String
  val snoozeDurationTitle: String
  val maxSnoozesTitle: String
  val unlimited: String
  val maxNFmt: (Int) -> String
  val milestoneAlertsTitle: String
  val milestoneAlertsSub: String
  val vibrateTitle: String
  val vibrateSub: String
  val soundTitle: String
  val soundSub: String
  val holdToSnoozeTitle: String
  val holdToSnoozeSub: String
  val appearanceTitle: String
  val languageTitle: String
  val langSystem: String
  val themeModeTitle: String
  val themeSystem: String
  val themeLight: String
  val themeDark: String
  val amoledTitle: String
  val amoledSub: String
  val circularGaugeTitle: String
  val circularGaugeSub: String
  val accentColorTitle: String
  val accentEmerald: String
  val accentBlue: String
  val accentPurple: String
  val accentOrange: String
  val deviceProfileFmt: (String, String) -> String
  val autoUpdateTitle: String
  val autoUpdateSub: String
  val checkingUpdate: String
  val checkUpdateFmt: (String) -> String
  val appUpToDateFmt: (String) -> String
  val updateCheckFailed: String
  val autostartBtn: String
  val batterySettingsBtn: String
  val backupBtn: String
  val restoreBtn: String
  val appHealthBtn: String
  val logsBtn: String
  val feedbackBtn: String
  val feedbackDialogTitle: String
  val feedbackTypeBug: String
  val feedbackTypeFeature: String
  val feedbackTitleHint: String
  val feedbackDescHint: String
  val feedbackIncludeLogs: String
  val feedbackEmptyToast: String
  val feedbackSendGitHub: String
  val feedbackSendEmail: String
  val feedbackNoBrowserToast: String
  val feedbackNoEmailToast: String
  val guideNotesBtn: String
  val backupSaved: String
  val backupFailed: String
  val csvExported: String
  val exportFailed: String
  val backupRestored: String
  val invalidBackup: String
  val todayLabel: String
  val close: String
  val ok: String
  val cancel: String
  val clear: String
  val copy: String
  val copied: String
  val clearAll: String
  val searchAppHint: String
  val allAppsUsageTitle: String
  val logsTitle: String
  val noLogsYet: String
  val appHealthTitle: String
  val resetSettings: String
  val resetConfirmTitle: String
  val resetConfirmBody: String
  val yesReset: String
  val settingsResetDone: String
  val healthUsage: String
  val healthAcc: String
  val healthSecure: String
  val healthBatteryOpt: String
  val healthOverlay: String
  val healthExactAlarm: String
  val healthOk: String
  val healthMissing: String
  val healthOptionalAdb: String
  val guideTitleFmt: (String) -> String
  val guide1Title: String
  val guide1Body: String
  val guide2Title: String
  val guide2BodyFmt: (String) -> String
  val guide3Title: String
  val guide3Body: String
  val understood: String
  val newVersionTitleFmt: (String) -> String
  val versionCompareFmt: (String, String) -> String
  val downloadingFmt: (Int) -> String
  val later: String
  val downloadAndInstall: String
  val downloading: String
  val allowInstallToast: String
  val installerFailedToast: String
  val downloadFailedToast: String
  val countdownReasonLimit: String
  val countdownReasonBatteryFmt: (Int) -> String
  val countdownReasonTempFmt: (Int) -> String
  val holdToSnoozeBtnFmt: (Int) -> String
  val quotaReachedBtn: String
  val switchNowBtn: String
  val tileClosed: String
  val tileFrozen: String
  val tileDone: String
  val tileRemainingFmt: (Int) -> String
  val widgetOff: String
  val widgetFrozen: String
  val widgetDone: String
  val widgetRemainingFmt: (Int) -> String
  val notifChannelName: String
  val notifChannelDesc: String
  val notifPreTitleFmt: (String) -> String
  val notifPreBodyFmt: (Int) -> String
  val notifCountdownTitleFmt: (String) -> String
  val notifCountdownBodyFmt: (Int, String) -> String
  val blockCharging: String
  val blockScheduleFmt: (Int, Int) -> String
  val blockBatteryFmt: (Int, Int) -> String
  val blockBluetooth: String
  val blockExempt: String
  val blockCall: String
  val blockProtectedApp: String
  val secUnit: String
  val minUnit: String
  val hrUnit: String
  val hrFullUnit: String
  // v2.7 strings
  val groupLimitsTitle: String
  val groupLimitsSub: String
  val groupLimitsCountFmt: (Int) -> String
  val addGroupBtn: String
  val groupNameHint: String
  val groupLimitMinFmt: (Int) -> String
  val nightIdleTitle: String
  val nightIdleSubFmt: (Int, Int) -> String
  val wifiRulesTitle: String
  val wifiRulesSub: String
  val wifiRulesCountFmt: (Int) -> String
  val wifiSsidHint: String
  val wifiUseCurrentBtn: String
  val wifiLocationPermToast: String
  val wifiAddRuleBtn: String
  val onboardingStep1Title: String
  val onboardingStep1Body: String
  val onboardingStep2Title: String
  val onboardingStep2Body: String
  val onboardingStep3Title: String
  val onboardingStep3Body: String
  val onboardingNext: String
  val onboardingSkip: String
  val onboardingFinish: String
  val chartAllAppsChip: String
  val shareWeeklyCardBtn: String
  val weeklyShareTitle: String
  val healthCheckBannerTitle: String
  val healthFixBtn: String
  val autoBackupTitle: String
  val autoBackupSub: String
  val autoBackupChooseFolder: String
  val autoBackupNowBtn: String
  val autoBackupDoneToast: String
  val autoBackupFailToast: String
  val deleteBtn: String
  // v2.8 strings
  val eveningSummaryTitle: String
  val eveningSummarySubFmt: (Int) -> String
  val eveningNotifTitle: String
  val eveningNotifGoalMetFmt: (String, String, Int) -> String
  val eveningNotifOverFmt: (String, String) -> String
  val paceFasterFmt: (Int) -> String
  val paceSlowerFmt: (Int) -> String
  val chargingUsageFmt: (String) -> String
  val customCountdownMsgTitle: String
  val customCountdownMsgHint: String
  val searchSettingsHint: String
  val breakWindowTitle: String
  val breakWindowSubFmt: (Int, Int) -> String
  val blockBreakFmt: (Int, Int) -> String
  val simulatorBtn: String
  val simulatorTitle: String
  val simulatorReady: String
  val simulatorBlockedFmt: (String) -> String
  val simulatorPreviewBtn: String
  // v2.9 strings
  val accentDynamicLabel: String
  val whatsNewTitleFmt: (String) -> String
  val whatsNewBodyForVersion: (String) -> String
  val pomodoroTitle: String
  val pomodoroRunningFmt: (String) -> String
  val pomodoroStart25: String
  val pomodoroStart45: String
  val pomodoroCancel: String
  val pomodoroDoneTitle: String
  val pomodoroDoneBody: String
  val blockCarMode: String
  val appDetailLast30Days: String
  val miniWidgetEtaTitle: String
  val miniWidgetEtaSub: String
  val exportTxtBtn: String
  val logsSavedTxtToast: String
  val pomodoroAutoSaverLabel: String
  val whatsNewBtn: String
  // v2.11 strings
  val chargeGuardTitleFmt: (Int) -> String
  val chargeGuardSub: String
  val chargeGuardNotifTitle: String
  val chargeGuardNotifBodyFmt: (Int) -> String
  val extendToday30Btn: String
  val todayBonusFmt: (Int) -> String
  // Category titles
  val condProtectionCardTitle: String
  val condPauseCardTitle: String
  val condAppsContextCardTitle: String
  val condTimeWindowsCardTitle: String
  val settingsBackupCardTitle: String
  val settingsHelpCardTitle: String
  // Rank system
  val rankDialogTitle: String
  val rankStarter: String
  val rank1Week: String
  val rank1Month: String
  val rank2Months: String
  val rank3Months: String
  val rank6Months: String
  val rank12Months: String
  val rankNextGoalFmt: (String, Int) -> String
  val rankMaxReached: String
  val rankReqDaysFmt: (Int) -> String
  // v2.15 Play Store & UX polish strings
  val streakFreezeTitle: String
  val streakFreezeSub: String
  val streakFreezeLeftFmt: (Int) -> String
  val streakFreezeSavedLog: String
  val notifAppPreTitleFmt: (String) -> String
  val notifAppPreBodyFmt: (String, Int) -> String
  val disclosureTitle: String
  val disclosureBody: String
  val disclosureAgreeBtn: String
  val privacyInfoBtn: String
  val statsCardTitle: String
  val statsTabToday: String
  val statsTab7Days: String
  val statsTab30Days: String
  val statsTabHourly: String
  val homeCardsTitle: String
  val showStatsCardTitle: String
  val showStatsCardSub: String
  val showPomodoroCardTitle: String
  val showPomodoroCardSub: String
  val quickTestTitle: String
  val catTapQuotes: List<String>
  val catSleepyQuote: String
  val tempThreshTitleFmt: (Int) -> String
  val tempThreshSubFmt: (Int) -> String
  val focusLockStrict: String
  val strictLockActiveToast: String
  val strictLockBlockedNotice: String
  val rankUpNotifTitle: String
  val rankUpNotifBodyFmt: (String, Int) -> String
  val rankUpBannerFmt: (String) -> String
  val monthlyTrendLabel: String
  val onboardingLangBtn: String
  val shareCardBtn: String
  val widgetPomodoroStartBtn: String
  val widgetPomodoroStopBtn: String
  val quickTargetLabel: String
  val catPaceLessFmt: (Int) -> String
  val catPaceMoreFmt: (Int) -> String
  val catNearLimitFmt: (Int) -> String
  val oemDiagTitle: String
  val oemDiagMethodSecure: String
  val oemDiagMethodAcc: String
  val oemDiagMethodFallback: String
  val focusLockBiometric: String
  val biometricPromptSub: String
  val biometricUnavailableToast: String
  val morningSummaryTitle: String
  val morningSummarySub: String
  val morningNotifTitle: String
  val morningNotifBodyFmt: (Int, Int) -> String
  val freeze1hChip: String
  val freeze3hChip: String
  val freezeUntilMorningChip: String
  val freezeUntilFmt: (String) -> String
  val catNameHint: String
  val sessionLimitTitleFmt: (Int) -> String
  val sessionLimitSub: String
  val countdownReasonSessionLimitFmt: (Int) -> String
  val focusScoreLabel: String
  val quickActionsTitle: String
  val quickActionSaverOn: String
  val quickActionSaverOff: String
  val quickActionFreeze: String
  val quickActionUnfreeze: String
  val quickActionFocus25: String
  val quickActionTriggerNow: String
  val heroStyleTitle: String
  val heroStyleBar: String
  val heroStyleRing: String
  val heroStyleSegmented: String
  val cardStyleTitle: String
  val cardStyleOutlined: String
  val cardStyleSoft: String
  val cardStyleGlass: String
  val calRemCardTitle: String
  val calRemEnableTitle: String
  val calRemEnableSub: String
  val calRemPermMissing: String
  val calRemPermGrantBtn: String
  val calRemFsiMissing: String
  val calRemFsiGrantBtn: String
  val calRemLeadTitle: String
  val calRemLeadCalendar: String
  val calRemLeadAtEvent: String
  val calRemLeadMinFmt: (Int) -> String
  val calRemPickCalendarsTitle: String
  val calRemPickCalendarsAllSub: String
  val calRemPickCalendarsCountFmt: (Int) -> String
  val calRemNoCalendarsFound: String
  val calRemGoogleBadge: String
  val calRemSoundTitle: String
  val calRemVibrateTitle: String
  val calRemNextFmt: (String, String) -> String
  val calRemNoUpcoming: String
  val calRemPreviewBtn: String
  val calRemPreviewBadge: String
  val calRemChannelName: String
  val calRemChannelDesc: String
  val calRemStartsInMinFmt: (Long) -> String
  val calRemStartsInHoursMinFmt: (Long, Long) -> String
  val calRemStartingNow: String
  val calRemElapsedMinFmt: (Long) -> String
  val calRemSnoozeLabel: String
  val calRemSnooze5m: String
  val calRemSnooze15m: String
  val calRemSnooze1h: String
  val calRemSnoozedToastFmt: (Int) -> String
  val calRemDoneBtn: String
  val calRemSampleTitle: String
  val calRemSampleLocation: String
  val calRemSampleCalendar: String
  // Feature 1: Mindful Pause
  val mindfulPauseTitle: String
  val mindfulPauseSub: String
  val mindfulPauseAppsTitle: String
  val mindfulPauseAppsSubEmpty: String
  val mindfulPauseAppsSubCountFmt: (Int) -> String
  val mindfulPausePromptTitle: String
  val mindfulPausePromptBodyFmt: (String) -> String
  val mindfulPauseStepBackBtn: String
  val mindfulPauseContinueBtn: String
  val mindfulPauseWaitFmt: (Int) -> String
  // Feature 2: Calendar Meeting/Class Focus Automation
  val calFocusAutoTitle: String
  val calFocusAutoSub: String
  val calFocusMatchBusyTitle: String
  val calFocusMatchBusySub: String
  val calFocusAutoDndTitle: String
  val calFocusAutoLockTitle: String
  val calFocusActiveBannerFmt: (String) -> String
  // Feature 3: Calendar Swipe & TTS
  val calRemSwipeToDismiss: String
  val calRemTtsTitle: String
  val calRemTtsSub: String
  // Feature 4: Samira Wardrobe
  val wardrobeTitle: String
  val wardrobeSub: String
  val wardrobeCollar: String
  val wardrobeCape: String
  val wardrobeDiamond: String
  val wardrobeCrown: String
  val wardrobeLockedRankFmt: (Int) -> String
  val wardrobePreviewLabel: String
  val wardrobeResetPreview: String
  // Feature 5: Weekly Focus Report
  val weeklyReportTitle: String
  val weeklyReportTotalLabel: String
  val weeklyReportSavedLabel: String
  val weeklyReportTopAppLabel: String
  val weeklyReportAvgScoreLabel: String
  val weeklyReportShareBtn: String
  val weeklyReportDaysUnderFmt: (Int, Int) -> String
  // Feature 6: Smart Target Coach
  val coachChipTightenFmt: (Int, Int) -> String
  val coachChipStepFmt: (Int, Int) -> String
  val coachAppliedToastFmt: (Int) -> String
  // Feature 7: Pomodoro Auto-DND & Summary
  val pomodoroAutoDndTitle: String
  val pomodoroAutoDndSub: String
  val pomodoroSummaryDoneFmt: (Int) -> String
  // Feature 8: Widget Next Calendar & Samira Badge
  val widgetShowCalTitle: String
  val widgetShowCalSub: String
  val widgetShowSamiraTitle: String
  val widgetShowSamiraSub: String
  val samiraMoodHappy: String
  val samiraMoodAlert: String
  val samiraMoodSleepy: String
  // Feature 9: UI Density & Custom Accent
  val uiDensityTitle: String
  val uiDensitySpacious: String
  val uiDensityCompact: String
  val accentCustom: String
  val customAccentDialogTitle: String
  val customAccentApplyBtn: String
  // Phase 1-5 (25 Features)
  val chargingOverheatGuardTitle: String
  val chargingOverheatGuardSub: String
  val chargingOverheatNotifTitleFmt: (Int) -> String
  val chargingOverheatNotifBody: String
  val survivalPackTitle: String
  val survivalPackSubEmpty: String
  val survivalPackSubCountFmt: (Int) -> String
  val mobileDataRuleTitle: String
  val mobileDataRuleSub: String
  val roamingRuleTitle: String
  val roamingRuleSub: String
  val oemDriftBannerTitleFmt: (Int) -> String
  val oemDriftBannerBody: String
  val oemDriftFixBtn: String
  val oemDriftDismissBtn: String
  val unplugBudgetTitleFmt: (Int) -> String
  val unplugBudgetBody: String
  val unplugBudgetApplyBtn: String
  val unplugBudgetToggleTitle: String
  val unplugBudgetToggleSub: String
  val mindfulIntentLabel: String
  val mindfulIntentMinFmt: (Int) -> String
  val mindfulIntentEndTitleFmt: (Int) -> String
  val mindfulIntentEndBodyFmt: (String) -> String
  val sleepGateTitle: String
  val sleepGateSubFmt: (Int, Int) -> String
  val unlockBudgetTitle: String
  val unlockBudgetSubFmt: (Int) -> String
  val unlockBudget80TitleFmt: (Int, Int) -> String
  val unlockBudget80Body: String
  val unlockBudgetOverTitleFmt: (Int, Int) -> String
  val unlockBudgetOverBody: String
  val unlockBudgetProgressFmt: (Int, Int) -> String
  val unlockBudgetActionTitle: String
  val unlockBudgetActionNotify: String
  val unlockBudgetActionNormal: String
  val unlockBudgetActionUltra: String
  val unlockBudgetActionStrictMindful: String
  val unlockBudgetStrictBadge: String
  val unlockBudgetStrictNeedAppsHint: String
  val countdownReasonUnlockBudgetFmt: (Int, Int) -> String
  val piggyBankTitle: String
  val piggyBankMinFmt: (Int) -> String
  val piggyBankEquivFmt: (Int, Int) -> String
  val emergencyBreatherBtn: String
  val emergencyBreatherActiveFmt: (String) -> String
  val emergencyBreatherStopBtn: String
  val calFocusBufferTitle: String
  val calFocusBufferNone: String
  val calFocusBufferMinFmt: (Int) -> String
  val calFocusKeywordsTitle: String
  val calFocusKeywordsSub: String
  val calFocusIncludeLabel: String
  val calFocusExcludeLabel: String
  val calFocusSoftExitTitle: String
  val calFocusSoftExitSub: String
  val calFocusSoftExitBodyFmt: (String) -> String
  val perDayTargetsTitle: String
  val perDayTargetsSub: String
  val calRemStartFocus25Btn: String
  val dailyQuestTitle: String
  val dailyQuestCompleted: String
  val dailyQuestFailed: String
  val dailyQuestCheckpointHintFmt: (Int) -> String
  val dailyQuestUnderUnlocksFmt: (Int, Int) -> String
  val dailyQuestPomodoroFmt: (Int, Int) -> String
  val dailyQuestUnderTargetFmt: (Int, Int) -> String
  val dailyQuestStepBackFmt: (Int, Int) -> String
  val pawPointsBalanceFmt: (Int) -> String
  val wardrobeScarf: String
  val wardrobeBook: String
  val wardrobeSunglasses: String
  val wardrobeBuyFmt: (Int) -> String
  val wardrobeExtraFreezeTitle: String
  val wardrobeExtraFreezeSubFmt: (Int) -> String
  val streakRecoveryTitleFmt: (Int) -> String
  val streakRecoverySub: String
  val streakRecoveryClaimBtn: String
  val weeklyReportSharePngBtn: String
  val heatmap24Title: String
  val heatmap24TapHint: String
  val heatmapBreakAddedFmt: (Int) -> String
  val categoryBreakdownTitle: String
  val categorySocial: String
  val categoryVideo: String
  val categoryGame: String
  val categoryProductivity: String
  val categoryOther: String
  val minimalistModeTitle: String
  val minimalistModeSub: String
  val minimalistExitBtn: String
  val homeCardOrderTitle: String
  val homeCardOrderSub: String
  val mindfulAltTitle: String
  val mindfulAltAcceptBtn: String
  val mindfulAltWater: String
  val mindfulAltBreath: String
  val mindfulAltEyeRest: String
  val mindfulAltStretch: String
  val mindfulAltRead: String
  val mindfulAltTidy: String
  val aiCoachBtn: String
  val aiCoachTitle: String
  val aiCoachSub: String
  val aiCoachAnalyzeBtn: String
  val aiCoachRefreshing: String
  val aiCoachApiKeyLabel: String
  val aiCoachApiKeyHint: String
  val aiCoachGetKeyBtn: String
  val aiCoachModelLabel: String
  val aiCoachSummaryLabel: String
  val aiCoachTipsLabel: String
  val aiCoachApplyTargetFmt: (Int) -> String
  val aiCoachAppliedToastFmt: (Int) -> String
  val aiCoachErrMissingKey: String
  val aiCoachErrInvalidKey: String
  val aiCoachErrRateLimit: String
  val aiCoachErrNetworkFmt: (String) -> String
  val aiCoachPrivacyNote: String
  val aiCoachLanguageName: String
  val calRemGeminiTtsTitle: String
  val calRemGeminiTtsSub: String
  val calFocusAiTitle: String
  val calFocusAiSub: String
  val geminiNeedsKeyToast: String
  // Mindful Pause Time-Up 10s Lockout
  val mindfulTimeUpBadge: String
  val mindfulTimeUpTitleFmt: (Int) -> String
  val mindfulTimeUpBodyFmt: (String) -> String
  val mindfulTimeUpLockedBtnFmt: (Int) -> String
  val mindfulTimeUpNoBypassHint: String
}

object TrStrings : AppStringsData {
  override val isEnglish = false
  override val localeTag = "tr"
  override val appName = "FocusLock"
  override val settings = "Ayarlar"
  override val homeTitle = "Ana Sayfa"
  override val homeSubtitle = "Günlük özet ve hızlı kontrol"
  override val conditionsTitle = "Kurallar"
  override val conditionsSubtitle = "Pil, koruma ve akıllı kurallar"
  override val scheduleTitle = "Zamanlama"
  override val scheduleSubtitle = "Saatler, uyarılar ve takvim"
  override val settingsTitle = "Ayarlar"
  override val settingsSubtitle = "Görünüm, yedekleme ve sistem"
  override val usageGuide = "❓ Kullanım Rehberi"
  override val setupComplete = "Kurulumu Tamamla"
  override val usagePermDesc = "Günlük ekran süreni otomatik takip edebilmek için kullanım erişimi izni gerekiyor."
  override val grantUsagePerm = "Ekran Süresi İznini Ver"
  override val accPermDesc = "Ultra Pil Tasarrufu'nu otomatik açabilmem için erişilebilirlik iznini aç."
  override val openAccPerm = "Otomatik Geçiş İznini Aç"
  override val todayScreenTime = "Bugünkü Ekran Süren"
  override val statusFrozen = "Donduruldu"
  override val statusDone = "Tamamlandı"
  override val statusSnoozed = "Ertelendi"
  override val statusActive = "Aktif"
  override val statusWaiting = "Beklemede"
  override val waitingForPerm = "İzin bekleniyor"
  override val vacationActive = "Tatil / dondurma modu aktif"
  override val autoProtectionOff = "Otomatik koruma kapalı"
  override val normalOpenedToday = "Bugün Normal Tasarruf açıldı"
  override val ultraTriggeredToday = "Bugün Ultra moda geçildi"
  override val snoozedForMin: (Long) -> String = { m -> "$m dk ertelendi" }
  override val limitReachedReady = "Süre doldu, geçiş hazır"
  override val remainingFmt: (String, String) -> String = { rem, est -> "Kalan: $rem (~$est)" }
  override val targetFmt: (String) -> String = { t -> "Hedef: $t" }
  override val unlocksLabel = "Kilit"
  override val sessionLabel = "Oturum"
  override val streakLabel = "Seri"
  override val streakDaysFmt: (Int) -> String = { d -> "$d gün" }
  override val rearmButton = "Tekrar Aktifleştir"
  override val cancelSnoozeButton = "Ertelemeyi İptal Et"
  override val snoozeBtnFmt: (Int) -> String = { m -> "$m dk Ertele" }
  override val snoozeLimitReached = "Erteleme Hakkı Doldu"
  override val snoozedToastFmt: (Int) -> String = { m -> "$m dk ertelendi" }
  override val undo = "Geri Al"
  override val weekdayLimitTitle = "Hafta İçi Süre Limiti"
  override val dailyLimitTitle = "Günlük Süre Limiti"
  override val selectedFmt: (String) -> String = { t -> "Seçili: $t" }
  override val modeOnLimitTitle = "Süre Dolunca Geçilecek Mod"
  override val ultraModeChip = "Ultra Mod"
  override val normalSaverChip = "Normal Tasarruf"
  override val stagedModeChip = "Kademeli"
  override val quickProfilesTitle = "Hızlı Profiller"
  override val profileNormal = "Normal"
  override val profileFocus = "Odak"
  override val profileTravel = "Seyahat"
  override val profileAppliedFmt: (String) -> String = { p -> "$p profili uygulandı" }
  override val appLimitsTitle = "Uygulama Bazlı Limitler"
  override val appLimitsSubEmpty = "Henüz uygulama limiti eklenmedi"
  override val appLimitsSubCountFmt: (Int) -> String = { n -> "$n uygulama için günlük limit aktif" }
  override val appLimitsDialogTitle = "Uygulama Günlük Limitleri"
  override val appLimitsNone = "Limitsiz"
  override val focusLockTitle = "Odak Kilidi (Erteleme / Limit Artırma)"
  override val focusLockOff = "Kapalı"
  override val focusLockMath = "Matematik"
  override val focusLockPin = "4 Haneli PIN"
  override val focusPinHint = "4 haneli PIN"
  override val focusUnlockTitle = "Odak Kilidini Aç"
  override val focusMathPromptFmt: (Int, Int) -> String = { a, b -> "Devam etmek için çöz: $a + $b = ?" }
  override val focusPinPrompt = "4 haneli PIN kodunu girin:"
  override val focusWrongAnswer = "Hatalı yanıt veya PIN"
  override val unlockBtn = "Doğrula"
  override val widgetThemeTitle = "Widget Teması"
  override val widgetEmerald = "Zümrüt"
  override val widgetAmoled = "AMOLED"
  override val widgetGlass = "Cam"
  override val widgetFreezeBtn = "Dondur"
  override val widgetUnfreezeBtn = "Devam Et"
  override val weeklySummaryTitle = "Haftalık Özet Bildirimi"
  override val weeklySummarySub = "Pazar akşamı haftalık ekran süresi özeti gönder"
  override val notifWeeklyTitle = "Haftalık Ekran Süresi Özeti"
  override val notifWeeklyBodyFmt: (String, String) -> String = { total, top -> "Son 7 gün toplam: $total • En çok: $top" }
  override val hourlyCardTitle = "Bugünkü Saatlik Dağılım"
  override val restrictedGuideBtn = "Kısıtlanmış Ayarlar?"
  override val restrictedGuideTitle = "Erişilebilirlik Açılmıyor mu?"
  override val restrictedGuideBody = "Android 13+ cihazlarda güvenlik nedeniyle Erişilebilirlik kilitli görünebilir:\n\n1. Aşağıdaki butondan Uygulama Bilgileri'ni açın.\n2. Sağ üstteki (⋮) menüden 'Kısıtlanmış ayarlara izin ver' seçeneğine dokunun.\n3. Geri dönüp Erişilebilirlik servisini açın."
  override val openAppInfoBtn = "Uygulama Bilgilerini Aç"
  override val countdownReasonAppLimitFmt: (String, Int) -> String = { app, min -> "$app için günlük $min dk limiti doldu. Geçiş yapılıyor:" }
  override val stagedNormalToast = "Kademeli koruma: Normal Pil Tasarrufu açıldı (+15 dk sonra Ultra)"
  override val dndOnSaverTitle = "Süre Dolunca Rahatsız Etme (DND)"
  override val dndOnSaverSub = "Tasarruf moduna geçince cihazı Rahatsız Etme'ye al"
  override val dndPermToast = "Rahatsız Etme erişim izni verin"
  override val rolloverTitle = "Artan Süreyi Devret"
  override val rolloverSub = "Dün hedefin altında kalındıysa artan sürenin yarısını (max 60 dk) ekle"
  override val rolloverBonusFmt: (Int) -> String = { m -> " (+$m dk devir)" }
  override val saveCustomProfileBtn = "+ Özel"
  override val saveCustomProfileTitle = "Özel Profil Kaydet"
  override val customProfileHint = "Profil adı (örn. Akşam)"
  override val saveBtn = "Kaydet"
  override val btSpecificTitle = "Bluetooth Cihaz Filtresi"
  override val btAllDevices = "Tüm Bluetooth ses cihazları"
  override val btSelectedFmt: (Int) -> String = { n -> "$n özel cihaz seçili (örn. araç kiti)" }
  override val btPickerTitle = "Bluetooth Cihaz Seç"
  override val btNoConnectedDevices = "Şu an bağlı Bluetooth ses cihazı algılanmadı. Cihazı bağlayıp tekrar deneyin."
  override val monthlySummaryTitle = "Son 30 Gün Özeti"
  override val monthlyAvgLabel = "Günlük Ort."
  override val monthlyGoalRateLabel = "Hedef Uyumu"
  override val monthlyPeakLabel = "En Yoğun"
  override val appDetailShareFmt: (Int) -> String = { p -> "Bugünkü ekran süresinin %$p kadarı" }
  override val appDetailLast7Days = "Son 7 Günlük Kullanım"
  override val logFilterAll = "Tümü"
  override val logFilterTriggers = "Geçişler"
  override val logFilterSnoozes = "Erteleme"
  override val logFilterOther = "Diğer"
  override val shareBtn = "Paylaş"
  override val notEnoughDataToday = "Bugün henüz yeterli uygulama kullanım verisi oluşmadı."
  override val topAppsTitle = "Bugün En Çok Kullanılanlar"
  override val seeAll = "Tümünü Gör"
  override val last7DaysTitle = "Son 7 Gün"
  override val totalFmt: (String) -> String = { t -> "Toplam: $t" }
  override val vsLastWeekFmt: (String, Int) -> String = { sign, pct -> " • Geçen haftaya göre $sign$pct%" }
  override val reportBtn = "Rapor"
  override val triggeredAtFmt: (String) -> String = { t -> "$t'te geçildi" }
  override val notTriggered = "Geçiş yapılmadı"
  override val normalSaverBtn = "Normal Tasarruf"
  override val tryUltraBtn = "Ultra Modu Dene"
  override val normalSaverOnToast = "Normal Pil Tasarrufu açıldı"
  override val normalSaverOffToast = "Normal Pil Tasarrufu kapatıldı"
  override val openingBatteryScreenToast = "Pil tasarrufu ekranı açılıyor..."
  override val batteryAutoCardTitle = "Pil Kuralları"
  override val normalBelowTitle: (Int) -> String = { p -> "Normal Tasarruf (%$p altı)" }
  override val normalBelowSub = "Pil bu seviyenin altına düşünce otomatik Normal Tasarruf aç"
  override val ultraBelowTitle: (Int) -> String = { p -> "Ultra Mod (%$p altı)" }
  override val ultraBelowSub = "Pil kritik seviyeye düşünce otomatik Ultra Moda geç"
  override val disableNormalOnChargeTitle = "Şarjda Normal Tasarruf'u Kapat"
  override val disableNormalOnChargeSub = "Telefon şarja takılınca Normal Pil Tasarrufu'ndan çık"
  override val autoProtectionTitle = "Otomatik Koruma"
  override val autoProtectionSub = "Limit dolduğunda seçili tasarruf modunu aç"
  override val vacationModeTitle = "Tatil / Dondurma Modu"
  override val vacationModeSub = "Tüm otomatik geçişleri geçici olarak durdur"
  override val pauseChargingTitle = "Şarjdayken Geçme"
  override val pauseChargingSub = "Telefon şarja takılıysa geçişi beklet"
  override val pauseCallNavTitle = "Arama, Kamera & Navigasyon"
  override val pauseCallNavSub = "Bu uygulamalar açıkken geçişi ertele"
  override val pauseBtTitle = "Bluetooth Ses Koruması"
  override val pauseBtSub = "Bluetooth kulaklık/araç bağlıyken geçişi ertele"
  override val batteryThreshTitle: (Int) -> String = { p -> "Pil Eşiği (%$p altı)" }
  override val batteryThreshSub = "Süre dolsa bile yalnızca pil bu seviyenin altındayken geç"
  override val tempThreshTitle = "Sıcaklık Koruması (42°C+)"
  override val tempThreshSub = "Pil 42°C üstüne çıkarsa süreyi beklemeden geç"
  override val exemptAppsTitle = "İstisna Uygulamalar"
  override val noExemptApps = "Seçili uygulama yok"
  override val exemptAppsCountFmt: (Int) -> String = { n -> "$n uygulama seçili" }
  override val choose = "Seç"
  override val scheduleResetTitle = "Zamanlama & Bildirimler"
  override val autoReturnTitle = "Normal Moda Otomatik Dön"
  override val autoReturnSubFmt: (Int) -> String = { h -> String.format(Locale.US, "Saat %02d:00 olduğunda normal moda geri dön", h) }
  override val weekendLimitTitle = "Hafta Sonu Farklı Limit"
  override val weekendLimitSubFmt: (String) -> String = { t -> "Cumartesi ve Pazar için $t" }
  override val weekendLabelFmt: (String) -> String = { t -> "Hafta sonu: $t" }
  override val activeWindowTitle = "Saat Aralığı Kuralı"
  override val activeWindowSubFmt: (Int, Int) -> String = { s, e -> String.format(Locale.US, "Yalnızca %02d:00–%02d:00 arasında aktif ol", s, e) }
  override val startLabel = "Başlangıç"
  override val endLabel = "Bitiş"
  override val alertsSnoozeTitle = "Uyarı & Erteleme"
  override val countdownDurationTitle = "Geri Sayım Süresi"
  override val snoozeDurationTitle = "Erteleme Süresi"
  override val maxSnoozesTitle = "Günlük Erteleme Sınırı"
  override val unlimited = "Sınırsız"
  override val maxNFmt: (Int) -> String = { n -> "Max $n" }
  override val milestoneAlertsTitle = "Ara Uyarı Bildirimleri"
  override val milestoneAlertsSub = "%75 ve son 5 dk kala tek seferlik uyarı"
  override val vibrateTitle = "Uyarı Titreşimi"
  override val vibrateSub = "Geri sayım açılırken hafif titreşim"
  override val soundTitle = "Uyarı Sesi"
  override val soundSub = "Geri sayım açılırken kısa bip sesi"
  override val holdToSnoozeTitle = "Basılı Tutarak Ertele"
  override val holdToSnoozeSub = "Yanlışlıkla ertelemeyi önler"
  override val appearanceTitle = "Görünüm & Dil"
  override val languageTitle = "Uygulama Dili"
  override val langSystem = "Sistem"
  override val themeModeTitle = "Tema Modu"
  override val themeSystem = "Sistem"
  override val themeLight = "Açık"
  override val themeDark = "Koyu"
  override val amoledTitle = "AMOLED Tam Siyah"
  override val amoledSub = "Koyu temada saf siyah arka plan kullan"
  override val circularGaugeTitle = "Dairesel Sayaç"
  override val circularGaugeSub = "Ana ekrandaki süreyi halka şeklinde göster"
  override val accentColorTitle = "Vurgu Rengi"
  override val accentEmerald = "Zümrüt"
  override val accentBlue = "Mavi"
  override val accentPurple = "Mor"
  override val accentOrange = "Turuncu"
  override val deviceProfileFmt: (String, String) -> String = { oem, feat -> "Cihaz profili: $oem • $feat" }
  override val autoUpdateTitle = "Otomatik Güncelleme Kontrolü"
  override val autoUpdateSub = "Açılışta GitHub üzerinden yeni sürümü kontrol et"
  override val checkingUpdate = "Güncelleme kontrol ediliyor..."
  override val checkUpdateFmt: (String) -> String = { v -> "Güncellemeyi Kontrol Et (v$v)" }
  override val appUpToDateFmt: (String) -> String = { v -> "Uygulama güncel (v$v)" }
  override val updateCheckFailed = "Güncelleme kontrol edilemedi"
  override val autostartBtn = "Oto Başlatma"
  override val batterySettingsBtn = "Pil Ayarları"
  override val backupBtn = "Ayarları Yedekle"
  override val restoreBtn = "Geri Yükle"
  override val appHealthBtn = "Uygulama Durumu"
  override val logsBtn = "İşlem Geçmişi"
  override val feedbackBtn = "Hata / İstek Bildir"
  override val feedbackDialogTitle = "Geri Bildirim Gönder"
  override val feedbackTypeBug = "🐞 Hata Bildir"
  override val feedbackTypeFeature = "💡 Özellik İste"
  override val feedbackTitleHint = "Kısa başlık (örn. Otomatik geçmedi)"
  override val feedbackDescHint = "Detaylı açıklama yazın..."
  override val feedbackIncludeLogs = "Cihaz bilgisini ve son logları ekle"
  override val feedbackEmptyToast = "Lütfen başlık ve açıklama girin"
  override val feedbackSendGitHub = "GitHub Issue Aç"
  override val feedbackSendEmail = "E-posta Gönder"
  override val feedbackNoBrowserToast = "Tarayıcı açılamadı"
  override val feedbackNoEmailToast = "E-posta uygulaması bulunamadı"
  override val guideNotesBtn = "Hızlı Rehber & Sürüm Notları"
  override val backupSaved = "Ayarlar yedeklendi"
  override val backupFailed = "Yedekleme başarısız"
  override val csvExported = "CSV dışa aktarıldı"
  override val exportFailed = "Dışa aktarma başarısız"
  override val backupRestored = "Ayarlar geri yüklendi"
  override val invalidBackup = "Geçersiz yedek dosyası"
  override val todayLabel = "Bugün"
  override val close = "Kapat"
  override val ok = "Tamam"
  override val cancel = "İptal"
  override val clear = "Temizle"
  override val copy = "Kopyala"
  override val copied = "Kopyalandı"
  override val clearAll = "Tümünü Temizle"
  override val searchAppHint = "Uygulama ara..."
  override val allAppsUsageTitle = "Bugünkü Uygulama Süreleri"
  override val logsTitle = "İşlem Geçmişi"
  override val noLogsYet = "Henüz kayıtlı olay yok."
  override val appHealthTitle = "Uygulama Durumu"
  override val resetSettings = "Ayarları Sıfırla"
  override val resetConfirmTitle = "Ayarlar Sıfırlansın mı?"
  override val resetConfirmBody = "Tüm süre limitleri, akıllı koşullar ve istisna uygulamalar varsayılan ayarlara dönecektir."
  override val yesReset = "Evet, Sıfırla"
  override val settingsResetDone = "Ayarlar sıfırlandı"
  override val healthUsage = "Ekran Süresi İzni"
  override val healthAcc = "Otomatik Geçiş İzni"
  override val healthSecure = "Otomatik İzin Yenileme"
  override val healthBatteryOpt = "Arka Plan Pil Muafiyeti"
  override val healthOverlay = "Uyarı Ekranı İzni"
  override val healthExactAlarm = "Tam Zamanlı Kontrol"
  override val healthOk = "Tamam"
  override val healthMissing = "Eksik"
  override val healthOptionalAdb = "Opsiyonel (ADB)"
  override val guideTitleFmt: (String) -> String = { v -> "Hızlı Rehber (v$v)" }
  override val guide1Title = "1. Alt Gezinme Çubuğu & Kartlar"
  override val guide1Body = "Ekranın altındaki çubuktan Ana Sayfa, Kurallar, Zamanlama ve Ayarlar arasında tek dokunuşla geçin; kategori kartlarına tıklayarak açıp kapatabilir veya arama çubuğuyla ayar bulabilirsiniz."
  override val guide2Title = "2. Arka Plan Güvenilirliği"
  override val guide2BodyFmt: (String) -> String = { oem -> "Ayarlar → Gelişmiş & Tanılama altından arka plan başlatma ve pil kısıtlamasını kapatın ($oem)." }
  override val guide3Title = "3. Hızlı Kutucuklar & Widget"
  override val guide3Body = "Kontrol Merkezi'ne 'FocusLock' ve 'Dondur' kutucuklarını, ana ekrana 4x2 (Pomodoro tuşlu) veya 2x1 Mini Widget'ı ekleyebilir; Odak Sayacı (15/25/45/60 dk), Katı/Biyometrik Kilit, PNG Odak Kartı ve Şarj Koruma Uyarısı'ndan yararlanabilirsiniz."
  override val understood = "Anladım"
  override val newVersionTitleFmt: (String) -> String = { v -> "Yeni Sürüm Mevcut (v$v)" }
  override val versionCompareFmt: (String, String) -> String = { cur, next -> "Mevcut sürüm: v$cur → Yeni: v$next" }
  override val downloadingFmt: (Int) -> String = { p -> "İndiriliyor: %$p" }
  override val later = "Daha Sonra"
  override val downloadAndInstall = "İndir ve Güncelle"
  override val downloading = "İndiriliyor..."
  override val allowInstallToast = "APK kurulumu için izin verin"
  override val installerFailedToast = "Kurulum ekranı açılamadı"
  override val downloadFailedToast = "İndirme başarısız"
  override val countdownReasonLimit = "Günlük ekran süresi limitine ulaşıldı. Otomatik geçiş yapılıyor:"
  override val countdownReasonBatteryFmt: (Int) -> String = { p -> "Pil seviyesi %$p altına düştü. Otomatik geçiş yapılıyor:" }
  override val countdownReasonTempFmt: (Int) -> String = { c -> "Pil sıcaklığı ${c}°C üstüne çıktı. Otomatik geçiş yapılıyor:" }
  override val holdToSnoozeBtnFmt: (Int) -> String = { m -> "Basılı Tut ($m dk)" }
  override val quotaReachedBtn = "Hak Doldu"
  override val switchNowBtn = "Şimdi Geç"
  override val tileClosed = "Kapalı"
  override val tileFrozen = "Donduruldu"
  override val tileDone = "Tamamlandı"
  override val tileRemainingFmt: (Int) -> String = { m -> "$m dk kaldı" }
  override val widgetOff = "Koruma kapalı"
  override val widgetFrozen = "Donduruldu"
  override val widgetDone = "Bugün geçildi"
  override val widgetRemainingFmt: (Int) -> String = { m -> "$m dk kaldı" }
  override val notifChannelName = "Ultra Tasarruf Uyarıları"
  override val notifChannelDesc = "Süre dolmadan önce ve geçiş sırasında tek seferlik uyarı gösterir"
  override val notifPreTitleFmt: (String) -> String = { mode -> "$mode yaklaşıyor" }
  override val notifPreBodyFmt: (Int) -> String = { m -> "Günlük süre limitine $m dk kaldı." }
  override val notifCountdownTitleFmt: (String) -> String = { mode -> "Süre doldu — $mode açılıyor" }
  override val notifCountdownBodyFmt: (Int, String) -> String = { s, mode -> "$s saniye içinde $mode etkinleştirilecek." }
  override val blockCharging = "Cihaz şarjda olduğu için beklemede"
  override val blockScheduleFmt: (Int, Int) -> String = { s, e -> String.format(Locale.US, "Aktif saat aralığı dışında (%02d:00–%02d:00)", s, e) }
  override val blockBatteryFmt: (Int, Int) -> String = { pct, lim -> "Pil %$pct (hedef eşik %$lim altı)" }
  override val blockBluetooth = "Bluetooth kulaklık/araç bağlıyken erteleniyor"
  override val blockExempt = "İstisna uygulama açıkken erteleniyor"
  override val blockCall = "Görüşme sırasında geçiş erteleniyor"
  override val blockProtectedApp = "Kamera, navigasyon veya arama açıkken erteleniyor"
  override val secUnit = "sn"
  override val minUnit = "dk"
  override val hrUnit = "sa"
  override val hrFullUnit = "saat"
  override val groupLimitsTitle = "Uygulama Grubu Limitleri"
  override val groupLimitsSub = "Sosyal medya veya oyunlar için ortak limit"
  override val groupLimitsCountFmt: (Int) -> String = { c -> "$c grup tanımlı" }
  override val addGroupBtn = "+ Grup Ekle"
  override val groupNameHint = "Grup adı (ör. Sosyal Medya)"
  override val groupLimitMinFmt: (Int) -> String = { m -> "Günlük limit: $m dk" }
  override val nightIdleTitle = "Gece Boşta Kalma Koruması"
  override val nightIdleSubFmt: (Int, Int) -> String = { h, m -> String.format(Locale.US, "%02d:00 sonrası ekran %d dk kapalı kalırsa tasarrufa geç", h, m) }
  override val wifiRulesTitle = "Wi-Fi Ağına Göre Profil"
  override val wifiRulesSub = "Belirli Wi-Fi ağlarına bağlanınca profili otomatik seç"
  override val wifiRulesCountFmt: (Int) -> String = { c -> "$c Wi-Fi kuralı" }
  override val wifiSsidHint = "Wi-Fi adı (SSID)"
  override val wifiUseCurrentBtn = "Mevcut Wi-Fi"
  override val wifiLocationPermToast = "Wi-Fi adını okuyabilmek için konum izni gerekli."
  override val wifiAddRuleBtn = "+ Kural Ekle"
  override val onboardingStep1Title = "1/3 • Ekran Süresi Takibi"
  override val onboardingStep1Body = "Günlük ekran süreni otomatik ölçebilmek için Kullanım Erişimi iznini ver."
  override val onboardingStep2Title = "2/3 • Otomatik Tasarruf Geçişi"
  override val onboardingStep2Body = "Süre dolduğunda tasarruf modunu açabilmek için Erişilebilirlik iznini aç ve pil kısıtlamasını kaldır."
  override val onboardingStep3Title = "3/3 • Günlük Hedefini Seç"
  override val onboardingStep3Body = "Her gün ne kadar ekran süresi sonrası tasarruf moduna geçilsin?"
  override val onboardingNext = "İleri"
  override val onboardingSkip = "Atla"
  override val onboardingFinish = "Başla"
  override val chartAllAppsChip = "Tümü"
  override val shareWeeklyCardBtn = "Paylaş"
  override val weeklyShareTitle = "Haftalık Ekran Süresi Özeti"
  override val healthCheckBannerTitle = "Sistem İzin Kontrolü"
  override val healthFixBtn = "Onar"
  override val autoBackupTitle = "Haftalık Otomatik Yedekleme"
  override val autoBackupSub = "Seçilen klasöre her hafta otomatik JSON yedeği al"
  override val autoBackupChooseFolder = "Klasör Seç"
  override val autoBackupNowBtn = "Şimdi Yedekle"
  override val autoBackupDoneToast = "Otomatik yedek kaydedildi."
  override val autoBackupFailToast = "Yedek kaydedilemedi."
  override val deleteBtn = "Sil"
  override val eveningSummaryTitle = "Gün Sonu Başarı Bildirimi"
  override val eveningSummarySubFmt: (Int) -> String = { h -> String.format(Locale.US, "Her akşam %02d:30'da günlük özet bildirimi gönder", h) }
  override val eveningNotifTitle = "Gün Sonu Özeti"
  override val eveningNotifGoalMetFmt: (String, String, Int) -> String = { used, goal, streak -> "Bugün $used / $goal kullandın — hedef tuttu! (Seri: $streak gün)" }
  override val eveningNotifOverFmt: (String, String) -> String = { used, goal -> "Bugün $used ekran süresi (hedef: $goal)." }
  override val paceFasterFmt: (Int) -> String = { pct -> "Tempo: Normalden %$pct daha hızlı" }
  override val paceSlowerFmt: (Int) -> String = { pct -> "Tempo: Normalden %$pct daha tasarruflu" }
  override val chargingUsageFmt: (String) -> String = { dur -> "Şarjda kullanım: $dur" }
  override val customCountdownMsgTitle = "Özel Geri Sayım Mesajı"
  override val customCountdownMsgHint = "Örn. Telefonu bırak, uyku/ders zamanı!"
  override val searchSettingsHint = "Ayar veya kural ara..."
  override val searchNoResults = "Eşleşen ayar veya kural bulunamadı."
  override val breakWindowTitle = "Öğle / Mola İstisna Penceresi"
  override val breakWindowSubFmt: (Int, Int) -> String = { s, e -> String.format(Locale.US, "%02d:00–%02d:00 arası otomatik geçişi duraklat", s, e) }
  override val blockBreakFmt: (Int, Int) -> String = { s, e -> String.format(Locale.US, "Mola penceresi (%02d:00–%02d:00) aktif", s, e) }
  override val simulatorBtn = "Koşul Testi / Simülatör"
  override val simulatorTitle = "Koşul Simülatörü"
  override val simulatorReady = "Tüm koşullar uygun — süre dolduğunda geçiş tetiklenir."
  override val simulatorBlockedFmt: (String) -> String = { r -> "Şu an engelli: $r" }
  override val simulatorPreviewBtn = "Geri Sayımı Önizle"
  override val accentDynamicLabel = "Dinamik"
  override val whatsNewTitleFmt: (String) -> String = { v -> "Yenilikler • v$v" }
  override val whatsNewBodyForVersion: (String) -> String = { v ->
    when (v) {
      "2.20" -> "• Samira AI Odak Koçu (Gemini 4 Hydrogen / 3.5 Flash-Lite, store=false), Gemini 3.8 Doğal Ses (AI TTS) ve Gemini Decision 1 akıllı takvim sınıflandırma\n• Katı Kilit açıkken Hızlı Profiller engellendi; Widget'tan Pomodoro başlatma/durdurma Katı Kilit'ten bağımsız hale getirildi ve Ana Sayfa Pomodoro kartı geri getirildi\n• CountdownActivity ve MindfulPauseActivity tam ekran immersive kilitlendi; Mindful süresi dolunca 10 sn kapatılamayan tam ekran uyarı eklendi"
      "2.19" -> "• 25 yeni özellik (Faz 1–5): Şarjda aşırı ısı koruması, Hayatta Kalma Paketi, Mobil/Roaming profili, OEM alarm sapması dedektörü ve dinamik pil bütçesi\n• Niyet beyanlı Mindful Pause (2/5/10 dk) + alternatif eylem kartı, Gece Uyku Kapısı, Kilit Açma Bütçesi, Acil 5 dk Nefes Molası ve 7 günlük limit şeridi\n• Samira Günün Görevi, Pati Puanı mağazası, bağlamsal pozlar, Telafi Günü, Haftalık Odak Karnesi PNG ve 24 saatlik ısı haritası\n• Bildirim/Widget/Hızlı Ayarlar/Kısayol genelinde Odak Kilidi koruması, WCAG AA kontrast ve tam denetim düzeltmeleri"
      "2.18" -> "• Google Takvim'den etkinlik/hatırlatıcı çekip kilit ekranında gösteren Samsung Reminder tarzı tam ekran hatırlatıcı\n• Yeni Kalkan-Kilit Adaptive İkon, 2D anime tam animasyonlu kedi maskotu (Samira) ve 120 Hz GPU katmanlı UI animasyonları\n• Ana Sayfa, Pil & Koşullar ve Ayarlar sekmelerinde sadeleştirilmiş kategori düzeni, QuickActionDock, Odak Skoru ve Kesintisiz Oturum Limiti\n• Yenilenen 2x1 / 4x2 widget tasarımı, Samsung One UI 9.0 Maksimum mod geçişi ve kalıcı erişilebilirlik izni düzeltmeleri"
      "2.17" -> "• Gece 00:00 sıfırlamasında HyperOS Ultra Modu'nun erişilebilirlik servisini kapatma/çökertme sorunu giderildi\n• Kilit ekranı arkasında kalan gece kapatma işlemi artık kilit açıldığında otomatik tamamlanıyor\n• Erişilebilirlik bağlantısı ve iç içe anahtar (Switch) algılama güvenilirliği artırıldı"
      "2.16" -> "• Katı Odak Kilidi, Biyometrik Kilit (Parmak İzi/Yüz) ve seçilebilir sıcaklık eşiği (38–45°C)\n• 30 günlük etkileşimli eğilim grafiği, PNG Odak Kartı paylaşımı ve tempo duyarlı tahmin\n• Widget'ta tek dokunuşla 25 dk Pomodoro, 15/25/45/60 dk odak ve Sabah Günaydın özeti\n• Rütbe atlama kutlaması, akıllı kedi baloncuğu, hızlı hedef çipleri ve arama vurgulama"
      "2.15" -> "• 120 Hz animasyonlu Seri Rank Sistemi & canlı tepkili kedi maskotu\n• Aylık 2 haklı Seri Koruma Kalkanı ve Medya/Video oynatılırken duraklatma\n• Tek sekmeli İstatistikler kartı, tablet 2 sütunlu Bento düzeni & %80 uygulama limit uyarısı\n• Samsung One UI Maksimum Güç Tasarrufu, R8 ve pil/UI kararlılık düzeltmeleri"
      "2.14" -> "• İstisna uygulamalar artık günlük ekran süresinden düşülüyor\n• FocusLock'un kendi açık kalma süresi ekran süresine sayılmıyor\n• Sistem arayüzü/izin pencerelerinin istisna uygulamayı maskeleme hatası giderildi"
      "2.13" -> "• Odak Halkası + Kilit yeni uygulama logosu\n• En popüler 10 küresel dil desteği (toplam 12 dil + Sistem)\n• Yeni kaydırılabilir Dil Seçici penceresi"
      "2.12" -> "• Yeni marka adı: FocusLock: Screen Time Limit\n• Uygulama Durumu ekranında eksik izinler için tek dokunuşla ayar yönlendirmesi\n• ADB izni için 'Opsiyonel (ADB)' bilgilendirmesi"
      "2.11" -> "• Alt gezinme çubuğu ve açılır/kapanır akordeon kategori kartları\n• Bento kart tasarımı, AMOLED kontrastı ve geri sayım halkası cilası\n• Pil Şarj Koruma Uyarısı (%80 / %85 / %90 dolunca bildirim)\n• Ana ekranda 'Bugünlük +30 dk Uzat' ve aktif kural çipleri"
      "2.10" -> "• Tatil Modu (Dondur) için ayrı Hızlı Ayar kutucuğu\n• Odak Sayacı bitişinde otomatik Normal Tasarruf açma seçeneği\n• Ayarlar'dan Yenilikler penceresine erişim"
      "2.9" -> "• Material You dinamik tema desteği\n• Hızlı Odak / Pomodoro sayacı\n• Araç modu koruması ve 30 günlük uygulama trendi"
      else -> "• Güncel sürüm v$v iyileştirmeleri ve performans düzeltmeleri"
    }
  }
  override val pomodoroTitle = "Hızlı Odak Sayacı"
  override val pomodoroRunningFmt: (String) -> String = { rem -> "Odaklanılıyor • $rem" }
  override val pomodoroStart25 = "25 dk Odak"
  override val pomodoroStart45 = "45 dk Odak"
  override val pomodoroCancel = "İptal"
  override val pomodoroDoneTitle = "Odak Seansı Tamamlandı"
  override val pomodoroDoneBody = "Harika iş! Kısa bir mola verebilirsin."
  override val blockCarMode = "Araç modu aktifken otomatik geçiş duraklatıldı"
  override val appDetailLast30Days = "Son 30 gün (dk)"
  override val miniWidgetEtaTitle = "Mini Widget'ta Bitiş Saati Göster"
  override val miniWidgetEtaSub = "2x1 widget üzerinde kalan dakika yerine tahmini saat (~17:40) göster"
  override val exportTxtBtn = "Kaydet"
  override val logsSavedTxtToast = "Log dosyası kaydedildi."
  override val pomodoroAutoSaverLabel = "Bitişte Normal Tasarrufu aç"
  override val whatsNewBtn = "Yenilikler"
  override val chargeGuardTitleFmt: (Int) -> String = { p -> "Şarj Koruma Uyarısı (%$p)" }
  override val chargeGuardSub = "Şarjdayken pil bu seviyeye ulaşınca tek seferlik bildirim gönder"
  override val chargeGuardNotifTitle = "Pil Şarj Seviyesine Ulaştı"
  override val chargeGuardNotifBodyFmt: (Int) -> String = { p -> "Pil %$p seviyesine ulaştı. Pil sağlığını korumak için şarjdan çıkarabilirsin." }
  override val extendToday30Btn = "+30 dk Bugün"
  override val todayBonusFmt: (Int) -> String = { m -> "Bugünlük ek süre: +$m dk" }
  override val condProtectionCardTitle = "Ek Koruma & Ağ"
  override val condPauseCardTitle = "Akıllı Duraklatma"
  override val condAppsContextCardTitle = "Uygulama, Grup & Wi-Fi Kuralları"
  override val condTimeWindowsCardTitle = "Mola & Gece Koruması"
  override val settingsBackupCardTitle = "Yedekleme & Veri"
  override val settingsHelpCardTitle = "Gelişmiş & Tanılama"
  override val rankDialogTitle = "Seri Rank Sistemi"
  override val rankStarter = "Başlangıç"
  override val rank1Week = "1 Hafta • Odak Çaylağı"
  override val rank1Month = "1 Ay • Zaman Ustası"
  override val rank2Months = "2 Ay • Dijital Denge"
  override val rank3Months = "3 Ay • Odak Şampiyonu"
  override val rank6Months = "6 Ay • Demir İrade"
  override val rank12Months = "12 Ay • Efsanevi Odak"
  override val rankNextGoalFmt: (String, Int) -> String = { next, rem -> "Sonraki: $next ($rem gün kaldı)" }
  override val rankMaxReached = "En yüksek ranka ulaştın!"
  override val rankReqDaysFmt: (Int) -> String = { d -> "$d gün seri" }
  override val streakFreezeTitle = "Seri Koruma Kalkanı"
  override val streakFreezeSub = "Ayda 2 kez: Limiti aştığın tek günde serini otomatik koru"
  override val streakFreezeLeftFmt: (Int) -> String = { n -> "🛡️ Bu ay $n koruma hakkı" }
  override val streakFreezeSavedLog = "Seri koruma kalkanı kullanıldı (seri korundu)"
  override val notifAppPreTitleFmt: (String) -> String = { app -> "$app limitine az kaldı" }
  override val notifAppPreBodyFmt: (String, Int) -> String = { app, m -> "$app günlük limitine yaklaşık $m dk kaldı (%80)." }
  override val disclosureTitle = "Gizlilik & İzin Beyanı"
  override val disclosureBody = "FocusLock tamamen cihaz içinde çalışır; ekran süresi verilerin hiçbir sunucuya gönderilmez veya üçüncü taraflarla paylaşılmaz.\n\n• Kullanım Erişimi: Yalnızca günlük ekran süreni ve seçtiğin uygulama limitlerini ölçmek için kullanılır.\n• Erişilebilirlik Servisi: Yalnızca süren dolduğunda cihazın Pil Tasarrufu / Ultra Tasarruf anahtarını otomatik açıp kapatmak için kullanılır; kişisel içerik veya şifre okumaz."
  override val disclosureAgreeBtn = "Anladım, Devam Et"
  override val privacyInfoBtn = "Gizlilik & İzin Beyanı"
  override val statsCardTitle = "İstatistikler"
  override val statsTabToday = "Bugün"
  override val statsTab7Days = "7 Gün"
  override val statsTab30Days = "30 Gün"
  override val statsTabHourly = "Saatlik"
  override val homeCardsTitle = "Ana Sayfa Kartları"
  override val showStatsCardTitle = "İstatistikler Kartını Göster"
  override val showStatsCardSub = "Ana sayfada Bugün / 7 Gün / 30 Gün / Saatlik sekmelerini göster"
  override val showPomodoroCardTitle = "Odak Sayacını Göster"
  override val showPomodoroCardSub = "Ana sayfada Hızlı Odak / Pomodoro kartını göster"
  override val quickTestTitle = "Hızlı Geçiş Testi"
  override val catTapQuotes = listOf(
    "Mır mır! Harika odaklanıyorsun 🐾",
    "Ekran süren kontrol altında, devam! ✨",
    "Her gün yeni bir rütbeye bir adım daha 🏆"
  )
  override val catSleepyQuote = "Uykum geldi… Telefonu bırakıp dinlenme zamanı! 😴"
  override val tempThreshTitleFmt: (Int) -> String = { c -> "Sıcaklık Koruması (${c}°C+)" }
  override val tempThreshSubFmt: (Int) -> String = { c -> "Pil ${c}°C üstüne çıkarsa süreyi beklemeden geç" }
  override val focusLockStrict = "Katı Kilit"
  override val strictLockActiveToast = "Katı Odak Kilidi aktif — günlük sıfırlamaya kadar ertelenemez veya artırılamaz"
  override val strictLockBlockedNotice = "Katı Kilit aktif (Erteleme kapalı)"
  override val rankUpNotifTitle = "Yeni Rütbe Açıldı!"
  override val rankUpNotifBodyFmt: (String, Int) -> String = { rank, days -> "Tebrikler! $days günlük seri ile $rank rütbesine ulaştın." }
  override val rankUpBannerFmt: (String) -> String = { rank -> "Yeni Rütbe: $rank! Harika gidiyorsun." }
  override val monthlyTrendLabel = "30 Günlük Eğilim"
  override val onboardingLangBtn = "Dil"
  override val shareCardBtn = "Kartı Paylaş"
  override val widgetPomodoroStartBtn = "▶ 25 dk"
  override val widgetPomodoroStopBtn = "⏹ Durdur"
  override val quickTargetLabel = "Hızlı Hedef"
  override val catPaceLessFmt: (Int) -> String = { p -> "Normalden %$p daha az ekran süresi, harika! 🐾" }
  override val catPaceMoreFmt: (Int) -> String = { p -> "Bugün tempo +%$p yüksek, dikkat! 👀" }
  override val catNearLimitFmt: (Int) -> String = { m -> "Hedefe yalnızca $m dk kaldı! ⏳" }
  override val oemDiagTitle = "OEM Geçiş Yöntemi"
  override val oemDiagMethodSecure = "Secure Settings (Doğrudan)"
  override val oemDiagMethodAcc = "Erişilebilirlik Otomasyonu"
  override val oemDiagMethodFallback = "Sistem Pil Ekranı (Yedek)"
  override val focusLockBiometric = "Biyometrik"
  override val biometricPromptSub = "Devam etmek için parmak izi veya yüz doğrulaması yapın"
  override val biometricUnavailableToast = "Biyometrik doğrulama kullanılamıyor"
  override val morningSummaryTitle = "Sabah Günaydın Özeti"
  override val morningSummarySub = "Sabah ilk açılışta seri ve bugünkü hedefi bildir"
  override val morningNotifTitle = "Günaydın! Yeni Odak Günü ☀️"
  override val morningNotifBodyFmt: (Int, Int) -> String = { streak, target -> "Seri: $streak gün • Bugünkü hedef: $target dk" }
  override val freeze1hChip = "1 sa"
  override val freeze3hChip = "3 sa"
  override val freezeUntilMorningChip = "Yarın 08:00"
  override val freezeUntilFmt: (String) -> String = { t -> "$t'e kadar donduruldu" }
  override val catNameHint = "Maskot adı (örn. Mırnav)"
  override val sessionLimitTitleFmt: (Int) -> String = { m -> "Kesintisiz oturum sınırı ($m dk)" }
  override val sessionLimitSub = "Tek oturuşta uzun ekran kullanımında mola sayacını başlatır"
  override val countdownReasonSessionLimitFmt: (Int) -> String = { m -> "$m dk kesintisiz ekran kullanımı aşıldı" }
  override val focusScoreLabel = "Odak Skoru"
  override val quickActionsTitle = "Hızlı Aksiyonlar"
  override val quickActionSaverOn = "Tasarruf Açık"
  override val quickActionSaverOff = "Tasarruf"
  override val quickActionFreeze = "Dondur"
  override val quickActionUnfreeze = "Donduruldu"
  override val quickActionFocus25 = "25 dk Odak"
  override val quickActionTriggerNow = "Başlat"
  override val heroStyleTitle = "Sayaç görünümü"
  override val heroStyleBar = "Çubuk"
  override val heroStyleRing = "Halka"
  override val heroStyleSegmented = "Bölümlü"
  override val cardStyleTitle = "Kart yüzeyi"
  override val cardStyleOutlined = "Çerçeveli"
  override val cardStyleSoft = "Yumuşak"
  override val cardStyleGlass = "Cam"
  override val calRemCardTitle = "Takvim Tam Ekran Hatırlatıcı"
  override val calRemEnableTitle = "Google Takvim tam ekran uyarısı"
  override val calRemEnableSub = "Etkinlik saati geldiğinde kilit ekranında bile tam ekran hatırlatma gösterir"
  override val calRemPermMissing = "Takvim okuma izni gerekli"
  override val calRemPermGrantBtn = "İzin Ver"
  override val calRemFsiMissing = "Android 14+ tam ekran bildirim izni kapalı"
  override val calRemFsiGrantBtn = "Tam Ekran İzni"
  override val calRemLeadTitle = "Hatırlatma zamanı"
  override val calRemLeadCalendar = "Takvim"
  override val calRemLeadAtEvent = "Anında"
  override val calRemLeadMinFmt: (Int) -> String = { m -> "$m dk önce" }
  override val calRemPickCalendarsTitle = "İzlenecek takvimler"
  override val calRemPickCalendarsAllSub = "Tüm Google takvimleri izleniyor"
  override val calRemPickCalendarsCountFmt: (Int) -> String = { n -> "$n takvim seçili" }
  override val calRemNoCalendarsFound = "Cihazda senkronize takvim bulunamadı"
  override val calRemGoogleBadge = "Google"
  override val calRemSoundTitle = "Hatırlatma sesi"
  override val calRemVibrateTitle = "Titreşim"
  override val calRemNextFmt: (String, String) -> String = { title, time -> "Sıradaki: $title • $time" }
  override val calRemNoUpcoming = "Önümüzdeki 48 saatte yaklaşan hatırlatma yok"
  override val calRemPreviewBtn = "Önizle / Test Et"
  override val calRemPreviewBadge = "ÖNİZLEME MODU"
  override val calRemChannelName = "Takvim Tam Ekran Hatırlatıcı"
  override val calRemChannelDesc = "Yaklaşan Google Takvim etkinlikleri için tam ekran hatırlatma uyarısı"
  override val calRemStartsInMinFmt: (Long) -> String = { m -> "$m dk sonra" }
  override val calRemStartsInHoursMinFmt: (Long, Long) -> String = { h, m -> if (m > 0L) "$h sa $m dk sonra" else "$h sa sonra" }
  override val calRemStartingNow = "Şimdi başlıyor"
  override val calRemElapsedMinFmt: (Long) -> String = { m -> "$m dk geçti" }
  override val calRemSnoozeLabel = "Ertele"
  override val calRemSnooze5m = "5 dk"
  override val calRemSnooze15m = "15 dk"
  override val calRemSnooze1h = "1 saat"
  override val calRemSnoozedToastFmt: (Int) -> String = { m -> if (m >= 60) "${m / 60} saat ertelendi" else "$m dk ertelendi" }
  override val calRemDoneBtn = "Tamamlandı / Kapat"
  override val calRemSampleTitle = "Ürün Tasarım Toplantısı"
  override val calRemSampleLocation = "Google Meet • Toplantı Odası B"
  override val calRemSampleCalendar = "Google Takvim"
  override val mindfulPauseTitle = "Mindful Pause (5 sn Dürtü Freni)"
  override val mindfulPauseSub = "Seçili dikkat dağıtıcı uygulamalara girmeden önce 5 sn nefes molası"
  override val mindfulPauseAppsTitle = "Mindful Pause uygulamaları"
  override val mindfulPauseAppsSubEmpty = "Henüz uygulama seçilmedi"
  override val mindfulPauseAppsSubCountFmt: (Int) -> String = { n -> "$n uygulama seçili" }
  override val mindfulPausePromptTitle = "Gerçekten açmak istiyor musun?"
  override val mindfulPausePromptBodyFmt: (String) -> String = { app -> "$app uygulamasını açmadan önce bir nefes al ve niyetini kontrol et." }
  override val mindfulPauseStepBackBtn = "Vazgeç"
  override val mindfulPauseContinueBtn = "Devam Et"
  override val mindfulPauseWaitFmt: (Int) -> String = { sec -> "Nefes al… ${sec}s" }
  override val calFocusAutoTitle = "Toplantı / Ders Otomasyonu"
  override val calFocusAutoSub = "Meşgul veya [Ders] / [Toplantı] etkinliklerinde otomatik DND + Odak kilidi"
  override val calFocusMatchBusyTitle = "Meşgul (Busy) etkinlikleri dahil et"
  override val calFocusMatchBusySub = "Kapalıysa yalnızca başlığında [Ders] / [Toplantı] geçenler tetiklenir"
  override val calFocusAutoDndTitle = "Etkinlikte Rahatsız Etme (DND)"
  override val calFocusAutoLockTitle = "Etkinlikte Odak Kilidi"
  override val calFocusActiveBannerFmt: (String) -> String = { t -> "Takvim Odak Aktif: $t" }
  override val calRemSwipeToDismiss = "Kapatmak için sağa kaydır >>>"
  override val calRemTtsTitle = "Sesli okuma (TTS)"
  override val calRemTtsSub = "Hatırlatma açıldığında etkinlik başlığını sesli okur"
  override val wardrobeTitle = "Samira Gardırop & Aksesuar Atölyesi"
  override val wardrobeSub = "Rütbelerle açılan aksesuarları tak/çıkar veya yaklaşan rütbeleri önizle"
  override val wardrobeCollar = "Fular"
  override val wardrobeCape = "Pelerin"
  override val wardrobeDiamond = "Elmas Kolye"
  override val wardrobeCrown = "Kraliyet Tacı"
  override val wardrobeLockedRankFmt: (Int) -> String = { lvl -> "Rütbe $lvl" }
  override val wardrobePreviewLabel = "Canlı Önizleme"
  override val wardrobeResetPreview = "Gerçek Rütbeye Dön"
  override val weeklyReportTitle = "Haftalık Odak Karnesi"
  override val weeklyReportTotalLabel = "7 Gün Toplam"
  override val weeklyReportSavedLabel = "Geçen Haftaya Göre"
  override val weeklyReportTopAppLabel = "En Çok Zaman Alan"
  override val weeklyReportAvgScoreLabel = "Ort. Odak Skoru"
  override val weeklyReportShareBtn = "Karneyi Paylaş"
  override val weeklyReportDaysUnderFmt: (Int, Int) -> String = { u, t -> "$u/$t gün hedef altında" }
  override val coachChipTightenFmt: (Int, Int) -> String = { avg, sug -> "Koç: 7g ort. $avg dk → Hedefi $sug dk yap" }
  override val coachChipStepFmt: (Int, Int) -> String = { avg, sug -> "Koç: 7g ort. $avg dk → Gerçekçi adım: $sug dk" }
  override val coachAppliedToastFmt: (Int) -> String = { m -> "Hedef $m dk olarak güncellendi" }
  override val pomodoroAutoDndTitle = "Odak sırasında otomatik DND"
  override val pomodoroAutoDndSub = "Sayaç başladığında Rahatsız Etme açılır, bitince eski haline döner"
  override val pomodoroSummaryDoneFmt: (Int) -> String = { m -> "$m dk odak tamamlandı! Harika iş." }
  override val widgetShowCalTitle = "Widget'ta sıradaki takvim etkinliği"
  override val widgetShowCalSub = "4×2 widget'ta yaklaşan Google Takvim hatırlatmasını gösterir"
  override val widgetShowSamiraTitle = "Widget'ta Samira rozeti"
  override val widgetShowSamiraSub = "4×2 widget'ta Samira'nın anlık ruh halini gösterir"
  override val samiraMoodHappy = "Mutlu"
  override val samiraMoodAlert = "Dikkatli"
  override val samiraMoodSleepy = "Uykulu"
  override val uiDensityTitle = "Kart yoğunluğu"
  override val uiDensitySpacious = "Ferah"
  override val uiDensityCompact = "Kompakt"
  override val accentCustom = "Özel"
  override val customAccentDialogTitle = "Özel Vurgu Rengi"
  override val customAccentApplyBtn = "Rengi Uygula"
  override val chargingOverheatGuardTitle = "Şarjda aşırı ısı koruması"
  override val chargingOverheatGuardSub = "Şarjda duraklatma açıkken bile yüksek ısıda uyarır ve tasarrufu açar"
  override val chargingOverheatNotifTitleFmt: (Int) -> String = { t -> "Şarjda aşırı ısınma: ${t}°C" }
  override val chargingOverheatNotifBody = "Güvenlik için normal pil tasarrufu açıldı. Kabloyu ve kılıfı kontrol et."
  override val survivalPackTitle = "Düşük Pil Hayatta Kalma Paketi"
  override val survivalPackSubEmpty = "Düşük pil tetiklendiğinde acil izinli uygulama seçilmedi"
  override val survivalPackSubCountFmt: (Int) -> String = { n -> "Düşük pilde $n acil uygulama korunur" }
  override val mobileDataRuleTitle = "Mobil Veri Profili"
  override val mobileDataRuleSub = "Wi-Fi yokken hücresel veride otomatik profil uygular"
  override val roamingRuleTitle = "Roaming (Dolaşım) Profili"
  override val roamingRuleSub = "Yurt dışı / dolaşımda otomatik tasarruf profili uygular"
  override val oemDriftBannerTitleFmt: (Int) -> String = { m -> "OEM Pil Kısıtlaması Algılandı (${m} dk gecikme)" }
  override val oemDriftBannerBody = "Sistem arka plan alarmını geciktirdi. Kısıtlamayı kaldırmak için pil ayarını aç."
  override val oemDriftFixBtn = "Pil Ayarını Aç"
  override val oemDriftDismissBtn = "Kapat"
  override val unplugBudgetTitleFmt: (Int) -> String = { p -> "Şarjdan çekildi: %$p pil" }
  override val unplugBudgetBody = "Pil %70 altında. Günü çıkarmak için Odak profiline geçmek ister misin?"
  override val unplugBudgetApplyBtn = "Odak Profiline Geç"
  override val unplugBudgetToggleTitle = "Şarjdan çekince pil bütçesi önerisi"
  override val unplugBudgetToggleSub = "Pil %70 altındayken şarjdan çekilirse tasarruf profili önerir"
  override val mindfulIntentLabel = "Niyet süresi seç:"
  override val mindfulIntentMinFmt: (Int) -> String = { m -> "$m dk" }
  override val mindfulIntentEndTitleFmt: (Int) -> String = { m -> "$m dk niyetin doldu" }
  override val mindfulIntentEndBodyFmt: (String) -> String = { app -> "$app için belirlediğin süre bitti. Mola zamanı mı?" }
  override val sleepGateTitle = "Gece Uyku Kapısı (Kademeli Solma)"
  override val sleepGateSubFmt: (Int, Int) -> String = { h, m -> "Uyku saati %02d:%02d öncesi 30 dk bekleme süresi artar".format(h, m) }
  override val unlockBudgetTitle = "Günlük Kilit Açma Bütçesi"
  override val unlockBudgetSubFmt: (Int) -> String = { lim -> "Hedef: günde en fazla $lim kilit açma (%80 eşiğinde uyarır)" }
  override val unlockBudget80TitleFmt: (Int, Int) -> String = { c, l -> "Kilit açma bütçesi %80 ($c/$l)" }
  override val unlockBudget80Body = "Bugün ekranı sık açtın. Kısa bir nefes molası iyi gelebilir."
  override val unlockBudgetOverTitleFmt: (Int, Int) -> String = { c, l -> "Kilit açma bütçesi doldu ($c/$l)" }
  override val unlockBudgetOverBody = "Günlük kilit açma hedefine ulaştın."
  override val unlockBudgetProgressFmt: (Int, Int) -> String = { c, l -> "Kilit: $c / $l" }
  override val unlockBudgetActionTitle = "Limit aşılınca uygulanacak aksiyon"
  override val unlockBudgetActionNotify = "Sadece Bildirim"
  override val unlockBudgetActionNormal = "Normal Tasarruf"
  override val unlockBudgetActionUltra = "Ultra Mod"
  override val unlockBudgetActionStrictMindful = "Sıkı Mindful Pause"
  override val unlockBudgetStrictBadge = "Kilit Bütçesi Aşıldı · Sıkı Mod"
  override val unlockBudgetStrictNeedAppsHint = "Sıkı mod için Mindful Pause uygulamalarını seçin"
  override val countdownReasonUnlockBudgetFmt: (Int, Int) -> String = { c, l -> "Günlük kilit açma bütçesi aşıldı ($c/$l). Geçiş yapılıyor:" }
  override val piggyBankTitle = "Geri Kazanılan Zaman Kumbarası"
  override val piggyBankMinFmt: (Int) -> String = { m -> "$m dk birikti" }
  override val piggyBankEquivFmt: (Int, Int) -> String = { pages, walks -> "~$pages sayfa kitap · $walks yürüyüş" }
  override val emergencyBreatherBtn = "5 dk Acil Nefes Molası"
  override val emergencyBreatherActiveFmt: (String) -> String = { rem -> "Nefes Molası aktif: $rem" }
  override val emergencyBreatherStopBtn = "Molayı Bitir"
  override val calFocusBufferTitle = "Hazırlık Tamponu (Etkinlik Öncesi)"
  override val calFocusBufferNone = "Tam saatinde"
  override val calFocusBufferMinFmt: (Int) -> String = { m -> "$m dk önce" }
  override val calFocusKeywordsTitle = "Anahtar Kelimeler & Hariç Tutma"
  override val calFocusKeywordsSub = "Özel odak kelimeleri ve hariç tutulacak başlıkları düzenle"
  override val calFocusIncludeLabel = "Odak kelimeleri (virgülle)"
  override val calFocusExcludeLabel = "Hariç tut (virgülle)"
  override val calFocusSoftExitTitle = "Yumuşak Çıkış Özeti"
  override val calFocusSoftExitSub = "Etkinlik bitince ayarlar eski haline döner ve özet bildirimi gelir"
  override val calFocusSoftExitBodyFmt: (String) -> String = { t -> "'$t' sona erdi — Odak ve DND eski haline döndü." }
  override val perDayTargetsTitle = "Haftalık 7 Gün Bazlı Limit Şeridi"
  override val perDayTargetsSub = "Pzt–Paz her gün için ayrı ekran süresi hedefi belirle"
  override val calRemStartFocus25Btn = "25 dk Odak Başlat"
  override val dailyQuestTitle = "Günün Küçük Görevi"
  override val dailyQuestCompleted = "Tamamlandı! (+15 🐾)"
  override val dailyQuestFailed = "Bugün limit aşıldı · Yarın yeni görev!"
  override val dailyQuestCheckpointHintFmt: (Int) -> String = { h -> "Saat %02d:00 kontrolünde tamamlanır".format(h) }
  override val dailyQuestUnderUnlocksFmt: (Int, Int) -> String = { c, t -> "Kilit açmayı $t altında tut ($c/$t)" }
  override val dailyQuestPomodoroFmt: (Int, Int) -> String = { c, t -> "1 Odak seansı tamamla ($c/$t)" }
  override val dailyQuestUnderTargetFmt: (Int, Int) -> String = { c, t -> "Kullanımı $t dk altında tut ($c/$t dk)" }
  override val dailyQuestStepBackFmt: (Int, Int) -> String = { c, t -> "Mindful Pause'da 1 kez Vazgeç ($c/$t)" }
  override val pawPointsBalanceFmt: (Int) -> String = { p -> "$p 🐾 Pati Puanı" }
  override val wardrobeScarf = "Kış Atkısı"
  override val wardrobeBook = "Odak Kitabı"
  override val wardrobeSunglasses = "Güneş Gözlüğü"
  override val wardrobeBuyFmt: (Int) -> String = { c -> "Aç ($c 🐾)" }
  override val wardrobeExtraFreezeTitle = "Ekstra Streak Freeze (+1)"
  override val wardrobeExtraFreezeSubFmt: (Int) -> String = { c -> "$c 🐾 ile 1 ek seri koruma kalkanı al" }
  override val streakRecoveryTitleFmt: (Int) -> String = { d -> "Telafi Günü: $d günlük serini kurtar!" }
  override val streakRecoverySub = "Bugün hedefin %75'inin altında kal veya 2 Odak seansı tamamla."
  override val streakRecoveryClaimBtn = "Seriyi Kurtar"
  override val weeklyReportSharePngBtn = "Karneyi PNG Paylaş"
  override val heatmap24Title = "24 Saatlik Dikkat Dağılımı"
  override val heatmap24TapHint = "Bir saate dokunarak Mola Penceresi ekle"
  override val heatmapBreakAddedFmt: (Int) -> String = { h -> "%02d:00–%02d:00 Mola Penceresi eklendi".format(h, (h + 1) % 24) }
  override val categoryBreakdownTitle = "Kategori Dağılımı"
  override val categorySocial = "Sosyal"
  override val categoryVideo = "Video"
  override val categoryGame = "Oyun"
  override val categoryProductivity = "Üretkenlik"
  override val categoryOther = "Diğer"
  override val minimalistModeTitle = "Minimalist Odak Görünümü"
  override val minimalistModeSub = "Ana sayfada yalnızca temel sayaç ve hızlı odak kontrollerini gösterir"
  override val minimalistExitBtn = "Tam Görünüme Dön"
  override val homeCardOrderTitle = "Ana Sayfa Kart Sıralaması"
  override val homeCardOrderSub = "Kartların Ana Sayfa'daki sırasını değiştir"
  override val mindfulAltTitle = "Alternatif Eylem Önerisi"
  override val mindfulAltAcceptBtn = "Bunu Yapıyorum (+5 🐾)"
  override val mindfulAltWater = "200 ml su iç ve omuzlarını gevşet"
  override val mindfulAltBreath = "5 derin nefes al (4 sn al, 4 sn ver)"
  override val mindfulAltEyeRest = "20 saniye uzağa bakarak gözlerini dinlendir"
  override val mindfulAltStretch = "Ayağa kalkıp 30 saniye esne"
  override val mindfulAltRead = "Kitaptan veya notlarından 2 sayfa oku"
  override val mindfulAltTidy = "Masanı 2 dakika hızlıca toparla"
  override val aiCoachBtn = "✨ AI Koç"
  override val aiCoachTitle = "Samira AI Odak Koçu"
  override val aiCoachSub = "Gemini 4 ile ekran süreni analiz edip kişisel odak planı oluşturur"
  override val aiCoachAnalyzeBtn = "Analiz Et"
  override val aiCoachRefreshing = "Samira verilerini inceliyor..."
  override val aiCoachApiKeyLabel = "Gemini API Anahtarı"
  override val aiCoachApiKeyHint = "AIza..."
  override val aiCoachGetKeyBtn = "AI Studio'dan Anahtar Al"
  override val aiCoachModelLabel = "Gemini Modeli"
  override val aiCoachSummaryLabel = "Özet Analiz"
  override val aiCoachTipsLabel = "Kişisel Öneriler"
  override val aiCoachApplyTargetFmt: (Int) -> String = { m -> "Önerilen Hedefi Uygula ($m dk)" }
  override val aiCoachAppliedToastFmt: (Int) -> String = { m -> "Günlük hedef $m dk olarak güncellendi" }
  override val aiCoachErrMissingKey = "Önce Gemini API anahtarını gir."
  override val aiCoachErrInvalidKey = "API anahtarı geçersiz veya yetkisiz. AI Studio'dan kontrol et."
  override val aiCoachErrRateLimit = "İstek limiti aşıldı. Biraz bekleyip tekrar dene."
  override val aiCoachErrNetworkFmt: (String) -> String = { msg -> "Bağlantı/yanıt hatası: $msg" }
  override val aiCoachPrivacyNote = "Yalnızca dokunduğunda çalışır • store=false (sunucuda saklanmaz) • anahtar yedeğe aktarılmaz"
  override val aiCoachLanguageName = "Turkish"
  override val calRemGeminiTtsTitle = "Gemini 3.8 Doğal Ses (AI TTS)"
  override val calRemGeminiTtsSub = "Sistem sesi yerine sıcak ve doğal Gemini 3.8 sesiyle okur (çevrimdışıysa sistem TTS'e döner)"
  override val calFocusAiTitle = "Gemini Decision 1 Akıllı Sınıflandırma"
  override val calFocusAiSub = "Takvim etkinlik başlıklarını sabit kelime listesi yerine yapay zekâyla odak/normal diye ayırır"
  override val geminiNeedsKeyToast = "Çalışması için Ana Sayfa → ✨ AI Koç bölümünden Gemini API anahtarını ekle"
  override val mindfulTimeUpBadge = "Süre Doldu"
  override val mindfulTimeUpTitleFmt: (Int) -> String = { m -> "$m dk süren doldu!" }
  override val mindfulTimeUpBodyFmt: (String) -> String = { app -> "$app için belirlediğin izin süresi bitti. Kısa bir mola için ana ekrana dönülüyor." }
  override val mindfulTimeUpLockedBtnFmt: (Int) -> String = { sec -> "Ana ekrana dönülüyor… $sec sn" }
  override val mindfulTimeUpNoBypassHint = "Bu uyarı 10 saniye boyunca kapatılamaz ve geçilemez"
}

object EnStrings : AppStringsData {
  override val isEnglish = true
  override val localeTag = "en"
  override val appName = "FocusLock"
  override val settings = "Settings"
  override val homeTitle = "Home"
  override val homeSubtitle = "Daily summary and quick controls"
  override val conditionsTitle = "Rules"
  override val conditionsSubtitle = "Battery, protection & smart rules"
  override val scheduleTitle = "Schedule"
  override val scheduleSubtitle = "Timers, alerts & calendar"
  override val settingsTitle = "Settings"
  override val settingsSubtitle = "Appearance, backup & system"
  override val usageGuide = "❓ User Guide"
  override val setupComplete = "Complete Setup"
  override val usagePermDesc = "Usage access permission is required to track your daily screen-on time automatically."
  override val grantUsagePerm = "Grant Usage Access"
  override val accPermDesc = "Enable Accessibility permission so the app can toggle Ultra Battery Saver automatically."
  override val openAccPerm = "Enable Auto-Switch"
  override val todayScreenTime = "Today's Screen Time"
  override val statusFrozen = "Paused"
  override val statusDone = "Completed"
  override val statusSnoozed = "Snoozed"
  override val statusActive = "Active"
  override val statusWaiting = "Waiting"
  override val waitingForPerm = "Permission needed"
  override val vacationActive = "Vacation / freeze mode active"
  override val autoProtectionOff = "Auto protection is off"
  override val normalOpenedToday = "Battery Saver enabled today"
  override val ultraTriggeredToday = "Ultra mode triggered today"
  override val snoozedForMin: (Long) -> String = { m -> "Snoozed for $m min" }
  override val limitReachedReady = "Limit reached, ready to switch"
  override val remainingFmt: (String, String) -> String = { rem, est -> "Remaining: $rem (~$est)" }
  override val targetFmt: (String) -> String = { t -> "Goal: $t" }
  override val unlocksLabel = "Unlocks"
  override val sessionLabel = "Session"
  override val streakLabel = "Streak"
  override val streakDaysFmt: (Int) -> String = { d -> "$d d" }
  override val rearmButton = "Re-arm Today"
  override val cancelSnoozeButton = "Cancel Snooze"
  override val snoozeBtnFmt: (Int) -> String = { m -> "Snooze $m min" }
  override val snoozeLimitReached = "Snooze Limit Reached"
  override val snoozedToastFmt: (Int) -> String = { m -> "Snoozed for $m min" }
  override val undo = "Undo"
  override val weekdayLimitTitle = "Weekday Screen Limit"
  override val dailyLimitTitle = "Daily Screen Limit"
  override val selectedFmt: (String) -> String = { t -> "Selected: $t" }
  override val modeOnLimitTitle = "Mode When Limit Reached"
  override val ultraModeChip = "Ultra Mode"
  override val normalSaverChip = "Standard Saver"
  override val stagedModeChip = "Staged"
  override val quickProfilesTitle = "Quick Profiles"
  override val profileNormal = "Normal"
  override val profileFocus = "Focus"
  override val profileTravel = "Travel"
  override val profileAppliedFmt: (String) -> String = { p -> "$p profile applied" }
  override val appLimitsTitle = "Per-App Daily Limits"
  override val appLimitsSubEmpty = "No per-app limits set"
  override val appLimitsSubCountFmt: (Int) -> String = { n -> "Daily quota active for $n app(s)" }
  override val appLimitsDialogTitle = "Per-App Daily Quotas"
  override val appLimitsNone = "No limit"
  override val focusLockTitle = "Focus Lock (Snooze / Limit Raise)"
  override val focusLockOff = "Off"
  override val focusLockMath = "Math"
  override val focusLockPin = "4-Digit PIN"
  override val focusPinHint = "4-digit PIN"
  override val focusUnlockTitle = "Unlock Focus Lock"
  override val focusMathPromptFmt: (Int, Int) -> String = { a, b -> "Solve to continue: $a + $b = ?" }
  override val focusPinPrompt = "Enter 4-digit PIN:"
  override val focusWrongAnswer = "Incorrect answer or PIN"
  override val unlockBtn = "Unlock"
  override val widgetThemeTitle = "Widget Theme"
  override val widgetEmerald = "Emerald"
  override val widgetAmoled = "AMOLED"
  override val widgetGlass = "Glass"
  override val widgetFreezeBtn = "Pause"
  override val widgetUnfreezeBtn = "Resume"
  override val weeklySummaryTitle = "Weekly Summary Alert"
  override val weeklySummarySub = "Send a weekly screen-time digest on Sunday"
  override val notifWeeklyTitle = "Weekly Screen-Time Summary"
  override val notifWeeklyBodyFmt: (String, String) -> String = { total, top -> "Last 7 days: $total • Top app: $top" }
  override val hourlyCardTitle = "Today's Hourly Distribution"
  override val restrictedGuideBtn = "Restricted Settings?"
  override val restrictedGuideTitle = "Accessibility Locked?"
  override val restrictedGuideBody = "On Android 13+, Accessibility may be restricted for sideloaded apps:\n\n1. Tap Open App Info below.\n2. Tap the top-right (⋮) menu and choose 'Allow restricted settings'.\n3. Return and enable Accessibility."
  override val openAppInfoBtn = "Open App Info"
  override val countdownReasonAppLimitFmt: (String, Int) -> String = { app, min -> "$app reached its daily $min min limit. Switching:" }
  override val stagedNormalToast = "Staged protection: Standard Saver enabled (+15m to Ultra)"
  override val dndOnSaverTitle = "Enable Do Not Disturb"
  override val dndOnSaverSub = "Turn on DND automatically when switching to saver mode"
  override val dndPermToast = "Grant Do Not Disturb access permission"
  override val rolloverTitle = "Unused Time Rollover"
  override val rolloverSub = "Carry over half of yesterday's unused limit (up to 60m)"
  override val rolloverBonusFmt: (Int) -> String = { m -> " (+${m}m rollover)" }
  override val saveCustomProfileBtn = "+ Custom"
  override val saveCustomProfileTitle = "Save Custom Profile"
  override val customProfileHint = "Profile name (e.g. Evening)"
  override val saveBtn = "Save"
  override val btSpecificTitle = "Bluetooth Device Filter"
  override val btAllDevices = "Any Bluetooth audio device"
  override val btSelectedFmt: (Int) -> String = { n -> "$n specific device(s) pinned" }
  override val btPickerTitle = "Select Bluetooth Device"
  override val btNoConnectedDevices = "No connected Bluetooth audio device detected right now."
  override val monthlySummaryTitle = "30-Day Summary"
  override val monthlyAvgLabel = "Daily Avg"
  override val monthlyGoalRateLabel = "Goal Rate"
  override val monthlyPeakLabel = "Peak Day"
  override val appDetailShareFmt: (Int) -> String = { p -> "$p% of today's screen time" }
  override val appDetailLast7Days = "Last 7 Days Usage"
  override val logFilterAll = "All"
  override val logFilterTriggers = "Triggers"
  override val logFilterSnoozes = "Snoozes"
  override val logFilterOther = "Other"
  override val shareBtn = "Share"
  override val notEnoughDataToday = "Not enough app usage data recorded yet today."
  override val topAppsTitle = "Most Used Today"
  override val seeAll = "See All"
  override val last7DaysTitle = "Last 7 Days"
  override val totalFmt: (String) -> String = { t -> "Total: $t" }
  override val vsLastWeekFmt: (String, Int) -> String = { sign, pct -> " • $sign$pct% vs last week" }
  override val reportBtn = "Report"
  override val triggeredAtFmt: (String) -> String = { t -> "Triggered at $t" }
  override val notTriggered = "Not triggered"
  override val normalSaverBtn = "Standard Saver"
  override val tryUltraBtn = "Test Ultra Mode"
  override val normalSaverOnToast = "Standard Battery Saver enabled"
  override val normalSaverOffToast = "Standard Battery Saver disabled"
  override val openingBatteryScreenToast = "Opening battery saver settings..."
  override val batteryAutoCardTitle = "Battery Rules"
  override val normalBelowTitle: (Int) -> String = { p -> "Standard Saver (below $p%)" }
  override val normalBelowSub = "Automatically turn on Standard Battery Saver below this level"
  override val ultraBelowTitle: (Int) -> String = { p -> "Ultra Mode (below $p%)" }
  override val ultraBelowSub = "Switch to Ultra Mode automatically at critical battery"
  override val disableNormalOnChargeTitle = "Turn Off Saver on Charge"
  override val disableNormalOnChargeSub = "Exit Standard Battery Saver when plugged into a charger"
  override val autoProtectionTitle = "Auto Protection"
  override val autoProtectionSub = "Enable the chosen saver mode when your limit is reached"
  override val vacationModeTitle = "Vacation / Freeze Mode"
  override val vacationModeSub = "Temporarily pause all automatic transitions"
  override val pauseChargingTitle = "Pause While Charging"
  override val pauseChargingSub = "Hold transition while the device is plugged in"
  override val pauseCallNavTitle = "Calls, Camera & Navigation"
  override val pauseCallNavSub = "Delay switching while these apps or calls are active"
  override val pauseBtTitle = "Bluetooth Audio Guard"
  override val pauseBtSub = "Delay switching while Bluetooth headphones or car audio are connected"
  override val batteryThreshTitle: (Int) -> String = { p -> "Battery Threshold (below $p%)" }
  override val batteryThreshSub = "Only switch after time limit if battery is below this level"
  override val tempThreshTitle = "Temperature Guard (42°C+)"
  override val tempThreshSub = "Switch immediately if battery temperature exceeds 42°C"
  override val exemptAppsTitle = "Exempt Apps"
  override val noExemptApps = "No apps selected"
  override val exemptAppsCountFmt: (Int) -> String = { n -> "$n app(s) selected" }
  override val choose = "Choose"
  override val scheduleResetTitle = "Schedule & Notifications"
  override val autoReturnTitle = "Auto Return to Normal Mode"
  override val autoReturnSubFmt: (Int) -> String = { h -> String.format(Locale.US, "Return to normal mode at %02d:00", h) }
  override val weekendLimitTitle = "Weekend Custom Limit"
  override val weekendLimitSubFmt: (String) -> String = { t -> "$t for Saturday and Sunday" }
  override val weekendLabelFmt: (String) -> String = { t -> "Weekend: $t" }
  override val activeWindowTitle = "Active Hours Window"
  override val activeWindowSubFmt: (Int, Int) -> String = { s, e -> String.format(Locale.US, "Active only between %02d:00–%02d:00", s, e) }
  override val startLabel = "Start"
  override val endLabel = "End"
  override val alertsSnoozeTitle = "Alerts & Snooze"
  override val countdownDurationTitle = "Countdown Duration"
  override val snoozeDurationTitle = "Snooze Duration"
  override val maxSnoozesTitle = "Daily Snooze Limit"
  override val unlimited = "Unlimited"
  override val maxNFmt: (Int) -> String = { n -> "Max $n" }
  override val milestoneAlertsTitle = "Milestone Alerts"
  override val milestoneAlertsSub = "One-time notification at 75% and 5 min remaining"
  override val vibrateTitle = "Alert Vibration"
  override val vibrateSub = "Subtle vibration when countdown opens"
  override val soundTitle = "Alert Sound"
  override val soundSub = "Short beep when countdown opens"
  override val holdToSnoozeTitle = "Hold to Snooze"
  override val holdToSnoozeSub = "Prevents accidental snoozing"
  override val appearanceTitle = "Appearance & Language"
  override val languageTitle = "App Language"
  override val langSystem = "System"
  override val themeModeTitle = "Theme Mode"
  override val themeSystem = "System"
  override val themeLight = "Light"
  override val themeDark = "Dark"
  override val amoledTitle = "AMOLED Pure Black"
  override val amoledSub = "Use pure black background in dark theme"
  override val circularGaugeTitle = "Circular Gauge"
  override val circularGaugeSub = "Show today's screen time as a progress ring"
  override val accentColorTitle = "Accent Color"
  override val accentEmerald = "Emerald"
  override val accentBlue = "Blue"
  override val accentPurple = "Purple"
  override val accentOrange = "Orange"
  override val deviceProfileFmt: (String, String) -> String = { oem, feat -> "Device profile: $oem • $feat" }
  override val autoUpdateTitle = "Auto Update Check"
  override val autoUpdateSub = "Check GitHub Releases for new versions on launch"
  override val checkingUpdate = "Checking for updates..."
  override val checkUpdateFmt: (String) -> String = { v -> "Check for Updates (v$v)" }
  override val appUpToDateFmt: (String) -> String = { v -> "App is up to date (v$v)" }
  override val updateCheckFailed = "Could not check for updates"
  override val autostartBtn = "Autostart"
  override val batterySettingsBtn = "Battery Settings"
  override val backupBtn = "Backup Settings"
  override val restoreBtn = "Restore"
  override val appHealthBtn = "App Status"
  override val logsBtn = "Activity Log"
  override val feedbackBtn = "Report Bug / Request Feature"
  override val feedbackDialogTitle = "Send Feedback"
  override val feedbackTypeBug = "🐞 Report Bug"
  override val feedbackTypeFeature = "💡 Feature Request"
  override val feedbackTitleHint = "Short title (e.g. Auto-switch issue)"
  override val feedbackDescHint = "Describe what happened or what you'd like..."
  override val feedbackIncludeLogs = "Include device info & recent logs"
  override val feedbackEmptyToast = "Please enter a title and description"
  override val feedbackSendGitHub = "GitHub Issue"
  override val feedbackSendEmail = "Send Email"
  override val feedbackNoBrowserToast = "Could not open browser"
  override val feedbackNoEmailToast = "No email app found"
  override val guideNotesBtn = "Quick Guide & Notes"
  override val backupSaved = "Settings backed up"
  override val backupFailed = "Backup failed"
  override val csvExported = "CSV exported"
  override val exportFailed = "Export failed"
  override val backupRestored = "Settings restored"
  override val invalidBackup = "Invalid backup file"
  override val todayLabel = "Today"
  override val close = "Close"
  override val ok = "OK"
  override val cancel = "Cancel"
  override val clear = "Clear"
  override val copy = "Copy"
  override val copied = "Copied"
  override val clearAll = "Clear All"
  override val searchAppHint = "Search apps..."
  override val allAppsUsageTitle = "Today's App Usage"
  override val logsTitle = "Activity Log"
  override val noLogsYet = "No logged events yet."
  override val appHealthTitle = "App Status"
  override val resetSettings = "Reset Settings"
  override val resetConfirmTitle = "Reset Settings?"
  override val resetConfirmBody = "All time limits, smart conditions, and exempt apps will return to defaults."
  override val yesReset = "Yes, Reset"
  override val settingsResetDone = "Settings reset"
  override val healthUsage = "Usage Access"
  override val healthAcc = "Auto-Switch (Accessibility)"
  override val healthSecure = "Auto Permission Restore"
  override val healthBatteryOpt = "Battery Unrestricted"
  override val healthOverlay = "Overlay Permission"
  override val healthExactAlarm = "Exact Alarms"
  override val healthOk = "OK"
  override val healthMissing = "Missing"
  override val healthOptionalAdb = "Optional (ADB)"
  override val guideTitleFmt: (String) -> String = { v -> "Quick Guide (v$v)" }
  override val guide1Title = "1. Bottom Bar & Category Cards"
  override val guide1Body = "Use the bottom bar to switch between Home, Rules, Schedule, and Settings in one tap; tap any category card to expand/collapse it or use the search bar."
  override val guide2Title = "2. Background Reliability"
  override val guide2BodyFmt: (String) -> String = { oem -> "Disable background restrictions under Settings → Advanced & Diagnostics ($oem)." }
  override val guide3Title = "3. Quick Tiles & Widgets"
  override val guide3Body = "Add the 'FocusLock' and 'Freeze Mode' Quick Settings tiles or the 4x2 (with Pomodoro toggle) / 2x1 Mini Widget, and try Focus Timer (15/25/45/60m), Strict/Biometric Lock, Shareable PNG Card & Charge Guard."
  override val understood = "Got it"
  override val newVersionTitleFmt: (String) -> String = { v -> "New Update Available (v$v)" }
  override val versionCompareFmt: (String, String) -> String = { cur, next -> "Current: v$cur → New: v$next" }
  override val downloadingFmt: (Int) -> String = { p -> "Downloading: $p%" }
  override val later = "Later"
  override val downloadAndInstall = "Download & Install"
  override val downloading = "Downloading..."
  override val allowInstallToast = "Allow installing unknown apps to continue"
  override val installerFailedToast = "Could not open installer"
  override val downloadFailedToast = "Download failed"
  override val countdownReasonLimit = "Daily screen-time limit reached. Switching automatically:"
  override val countdownReasonBatteryFmt: (Int) -> String = { p -> "Battery dropped below $p%. Switching automatically:" }
  override val countdownReasonTempFmt: (Int) -> String = { c -> "Battery temperature exceeded ${c}°C. Switching automatically:" }
  override val holdToSnoozeBtnFmt: (Int) -> String = { m -> "Hold ($m min)" }
  override val quotaReachedBtn = "Limit Reached"
  override val switchNowBtn = "Switch Now"
  override val tileClosed = "Off"
  override val tileFrozen = "Paused"
  override val tileDone = "Done"
  override val tileRemainingFmt: (Int) -> String = { m -> "$m min left" }
  override val widgetOff = "Protection off"
  override val widgetFrozen = "Paused"
  override val widgetDone = "Done today"
  override val widgetRemainingFmt: (Int) -> String = { m -> "$m min left" }
  override val notifChannelName = "Ultra Saver Alerts"
  override val notifChannelDesc = "Shows one-time alerts before your limit and during transitions"
  override val notifPreTitleFmt: (String) -> String = { mode -> "$mode approaching" }
  override val notifPreBodyFmt: (Int) -> String = { m -> "$m min remaining until your daily limit." }
  override val notifCountdownTitleFmt: (String) -> String = { mode -> "Time's up — enabling $mode" }
  override val notifCountdownBodyFmt: (Int, String) -> String = { s, mode -> "$mode will start in $s seconds." }
  override val blockCharging = "Paused while device is charging"
  override val blockScheduleFmt: (Int, Int) -> String = { s, e -> String.format(Locale.US, "Outside active hours (%02d:00–%02d:00)", s, e) }
  override val blockBatteryFmt: (Int, Int) -> String = { pct, lim -> "Battery at $pct% (threshold: below $lim%)" }
  override val blockBluetooth = "Paused while Bluetooth audio is connected"
  override val blockExempt = "Paused while an exempt app is open"
  override val blockCall = "Paused during an active call"
  override val blockProtectedApp = "Paused while camera, navigation, or dialer is open"
  override val secUnit = "s"
  override val minUnit = "m"
  override val hrUnit = "h"
  override val hrFullUnit = "hr"
  override val groupLimitsTitle = "App Group Limits"
  override val groupLimitsSub = "Shared daily limit for Social Media or Games"
  override val groupLimitsCountFmt: (Int) -> String = { c -> "$c groups configured" }
  override val addGroupBtn = "+ Add Group"
  override val groupNameHint = "Group name (e.g. Social Media)"
  override val groupLimitMinFmt: (Int) -> String = { m -> "Daily limit: $m min" }
  override val nightIdleTitle = "Night Idle Protection"
  override val nightIdleSubFmt: (Int, Int) -> String = { h, m -> String.format(Locale.US, "Switch to saver if screen stays off %dm after %02d:00", m, h) }
  override val wifiRulesTitle = "Wi-Fi Profile Automation"
  override val wifiRulesSub = "Automatically switch profile when joining a Wi-Fi network"
  override val wifiRulesCountFmt: (Int) -> String = { c -> "$c Wi-Fi rules" }
  override val wifiSsidHint = "Wi-Fi name (SSID)"
  override val wifiUseCurrentBtn = "Current Wi-Fi"
  override val wifiLocationPermToast = "Location permission is needed to read the Wi-Fi SSID."
  override val wifiAddRuleBtn = "+ Add Rule"
  override val onboardingStep1Title = "1/3 • Screen Time Tracking"
  override val onboardingStep1Body = "Grant Usage Access so the app can measure your daily screen time."
  override val onboardingStep2Title = "2/3 • Automatic Saver Switch"
  override val onboardingStep2Body = "Enable Accessibility Service and disable battery restrictions for reliable switching."
  override val onboardingStep3Title = "3/3 • Pick Your Daily Goal"
  override val onboardingStep3Body = "How much daily screen time before battery saver activates?"
  override val onboardingNext = "Next"
  override val onboardingSkip = "Skip"
  override val onboardingFinish = "Get Started"
  override val chartAllAppsChip = "All"
  override val shareWeeklyCardBtn = "Share"
  override val weeklyShareTitle = "Weekly Screen Time Summary"
  override val healthCheckBannerTitle = "Permission Health Check"
  override val healthFixBtn = "Fix"
  override val autoBackupTitle = "Weekly Auto-Backup"
  override val autoBackupSub = "Automatically save a JSON backup to a chosen folder weekly"
  override val autoBackupChooseFolder = "Choose Folder"
  override val autoBackupNowBtn = "Backup Now"
  override val autoBackupDoneToast = "Auto-backup saved."
  override val autoBackupFailToast = "Could not save auto-backup."
  override val deleteBtn = "Delete"
  override val eveningSummaryTitle = "Evening Summary Notification"
  override val eveningSummarySubFmt: (Int) -> String = { h -> String.format(Locale.US, "Send a daily summary at %02d:30 each evening", h) }
  override val eveningNotifTitle = "Evening Summary"
  override val eveningNotifGoalMetFmt: (String, String, Int) -> String = { used, goal, streak -> "Used $used / $goal today — goal met! (Streak: ${streak}d)" }
  override val eveningNotifOverFmt: (String, String) -> String = { used, goal -> "Screen time today: $used (goal: $goal)." }
  override val paceFasterFmt: (Int) -> String = { pct -> "Pace: $pct% faster than usual" }
  override val paceSlowerFmt: (Int) -> String = { pct -> "Pace: $pct% more frugal than usual" }
  override val chargingUsageFmt: (String) -> String = { dur -> "While charging: $dur" }
  override val customCountdownMsgTitle = "Custom Countdown Message"
  override val customCountdownMsgHint = "e.g. Put the phone down, rest time!"
  override val searchSettingsHint = "Search settings or rules..."
  override val searchNoResults = "No matching settings or rules found."
  override val breakWindowTitle = "Break / Lunch Exception Window"
  override val breakWindowSubFmt: (Int, Int) -> String = { s, e -> String.format(Locale.US, "Pause auto-switch between %02d:00–%02d:00", s, e) }
  override val blockBreakFmt: (Int, Int) -> String = { s, e -> String.format(Locale.US, "Break window (%02d:00–%02d:00) active", s, e) }
  override val simulatorBtn = "Rule Simulator / Dry-Run"
  override val simulatorTitle = "Condition Simulator"
  override val simulatorReady = "All conditions clear — saver would trigger at limit."
  override val simulatorBlockedFmt: (String) -> String = { r -> "Currently blocked: $r" }
  override val simulatorPreviewBtn = "Preview Countdown"
  override val accentDynamicLabel = "Dynamic"
  override val whatsNewTitleFmt: (String) -> String = { v -> "What's New • v$v" }
  override val whatsNewBodyForVersion: (String) -> String = { v ->
    when (v) {
      "2.20" -> "• Samira AI Focus Coach (Gemini 4 Hydrogen / 3.5 Flash-Lite, store=false), Gemini 3.8 Natural Voice (AI TTS) & Gemini Decision 1 smart calendar classification\n• Blocked Quick Profiles under Strict Lock; fixed Widget Pomodoro start/stop under Strict Lock & restored Home Pomodoro card\n• Immersive sticky lock on CountdownActivity & MindfulPauseActivity with 10-second unclosable Mindful Time-Up screen"
      "2.19" -> "• 25 new features (Phases 1–5): Charging overheat guard, Survival Whitelist, Cellular/Roaming trigger, OEM alarm drift watchdog & unplug-aware budget\n• Intent-based Mindful Pause (2/5/10m) + replacement habits, Wind-Down Gate, Pickup Budget, Emergency 5m Breather & 7-day limit strip\n• Samira Daily Micro-Quests, Paw Points shop, contextual poses, Streak Recovery, Weekly Report PNG & 24h attention heatmap\n• System-wide Focus Lock enforcement across notifications/widgets/QS tiles/shortcuts, WCAG AA contrast & full-audit fixes"
      "2.18" -> "• Google Calendar full-screen lockscreen reminders (Samsung Reminder style) via CalendarContract\n• New Shield-Lock Adaptive Icon, 2D anime fully animated cat mascot (Samira), and 120 Hz GPU-layered UI animations\n• Simplified Home, Conditions & Settings categories, QuickActionDock, Focus Score & Continuous Session Limit\n• Redesigned 2x1 / 4x2 widgets, Samsung One UI 9.0 Maximum mode switch fix & persistent accessibility recovery"
      "2.17" -> "• Fixed HyperOS Ultra Mode disabling/crashing accessibility service during 00:00 midnight reset\n• Pending midnight disable behind lockscreen now retries automatically on device unlock\n• Improved async accessibility binding and nested Switch detection on SuperPowerSettings"
      "2.16" -> "• Strict & Biometric Focus Lock plus selectable temperature guard (38–45°C)\n• Interactive 30-day trend bars, shareable PNG Focus Card & pace-aware ETA\n• Widget 1-tap 25m Pomodoro, 15/25/45/60m focus timer & Morning Focus Briefing\n• Rank-up celebration, smart mascot bubble, quick target chips & search highlighting"
      "2.15" -> "• 120 Hz animated Streak Rank System & reactive interactive cat mascot\n• Monthly Streak Freeze Shield (2x/mo) & Pause During Media Playback\n• Unified tabbed Statistics card, tablet 2-column Bento layout & 80% app quota alert\n• Samsung One UI Maximum Power Saving, R8 & stability fixes"
      "2.14" -> "• Exempt apps are now excluded from today's screen-time counter\n• FocusLock itself is excluded from screen-time tracking\n• Fixed transient system overlays & midnight boundary masking exempt apps"
      "2.13" -> "• New Focus Ring + Padlock app icon\n• Added 10 top global languages (12 languages + System)\n• New scrollable Language Picker dialog"
      "2.12" -> "• Rebranded to FocusLock: Screen Time Limit\n• 1-tap permission quick-fix links in App Status dialog\n• Clarified ADB permission as Optional (ADB)"
      "2.11" -> "• Bottom navigation bar & expandable accordion category cards\n• Bento card design, AMOLED contrast & countdown ring polish\n• Battery Charge Guard alert (notify at 80% / 85% / 90%)\n• Quick '+30m Today' extension & active rule chips on Home"
      "2.10" -> "• Dedicated Quick Settings tile for Freeze / Vacation mode\n• Optional Battery Saver activation when Focus Timer ends\n• What's New dialog accessible from Settings"
      "2.9" -> "• Material You dynamic color support\n• Quick Focus / Pomodoro timer\n• Car Mode protection & 30-day app usage trend"
      else -> "• Latest v$v improvements and performance fixes"
    }
  }
  override val pomodoroTitle = "Quick Focus Timer"
  override val pomodoroRunningFmt: (String) -> String = { rem -> "Focusing • $rem" }
  override val pomodoroStart25 = "25m Focus"
  override val pomodoroStart45 = "45m Focus"
  override val pomodoroCancel = "Cancel"
  override val pomodoroDoneTitle = "Focus Session Complete"
  override val pomodoroDoneBody = "Great job! Time for a short break."
  override val blockCarMode = "Paused while Car Mode is active"
  override val appDetailLast30Days = "Last 30 days (min)"
  override val miniWidgetEtaTitle = "Show Estimated Time on Mini Widget"
  override val miniWidgetEtaSub = "Show estimated limit time (~17:40) instead of remaining minutes on 2x1 widget"
  override val exportTxtBtn = "Save"
  override val logsSavedTxtToast = "Log file saved."
  override val pomodoroAutoSaverLabel = "Enable Battery Saver when done"
  override val whatsNewBtn = "What's New"
  override val chargeGuardTitleFmt: (Int) -> String = { p -> "Charge Guard Alert ($p%)" }
  override val chargeGuardSub = "Send a one-time notification when charging reaches this level"
  override val chargeGuardNotifTitle = "Battery Charge Target Reached"
  override val chargeGuardNotifBodyFmt: (Int) -> String = { p -> "Battery reached $p%. Unplug to help preserve battery health." }
  override val extendToday30Btn = "+30m Today"
  override val todayBonusFmt: (Int) -> String = { m -> "Today's extension: +$m min" }
  override val condProtectionCardTitle = "Extra Protection & Network"
  override val condPauseCardTitle = "Smart Pause"
  override val condAppsContextCardTitle = "App, Group & Wi-Fi Rules"
  override val condTimeWindowsCardTitle = "Break & Night Idle Windows"
  override val settingsBackupCardTitle = "Backup & Data"
  override val settingsHelpCardTitle = "Advanced & Diagnostics"
  override val rankDialogTitle = "Streak Rank System"
  override val rankStarter = "Starter"
  override val rank1Week = "1 Week • Focus Rookie"
  override val rank1Month = "1 Month • Time Master"
  override val rank2Months = "2 Months • Digital Balance"
  override val rank3Months = "3 Months • Focus Champion"
  override val rank6Months = "6 Months • Iron Will"
  override val rank12Months = "12 Months • Focus Legend"
  override val rankNextGoalFmt: (String, Int) -> String = { next, rem -> "Next: $next ($rem days left)" }
  override val rankMaxReached = "Highest rank unlocked!"
  override val rankReqDaysFmt: (Int) -> String = { d -> "$d day streak" }
  override val streakFreezeTitle = "Streak Freeze Shield"
  override val streakFreezeSub = "Up to 2x/month: auto-preserve your streak on a single missed day"
  override val streakFreezeLeftFmt: (Int) -> String = { n -> "🛡️ $n freeze(s) left this month" }
  override val streakFreezeSavedLog = "Streak Freeze shield used (streak preserved)"
  override val notifAppPreTitleFmt: (String) -> String = { app -> "$app nearing daily limit" }
  override val notifAppPreBodyFmt: (String, Int) -> String = { app, m -> "About $m min left on $app's daily limit (80%)." }
  override val disclosureTitle = "Privacy & Permission Disclosure"
  override val disclosureBody = "FocusLock runs 100% on-device. Your screen-time data is never uploaded to any server or shared with third parties.\n\n• Usage Access: Used strictly to measure daily screen time and per-app limits.\n• Accessibility Service: Used strictly to toggle your device's Battery Saver / Ultra Saver switch when your limit is reached; it never reads passwords or personal messages."
  override val disclosureAgreeBtn = "I Understand, Continue"
  override val privacyInfoBtn = "Privacy & Disclosure"
  override val statsCardTitle = "Statistics"
  override val statsTabToday = "Today"
  override val statsTab7Days = "7 Days"
  override val statsTab30Days = "30 Days"
  override val statsTabHourly = "Hourly"
  override val homeCardsTitle = "Home Screen Cards"
  override val showStatsCardTitle = "Show Statistics Card"
  override val showStatsCardSub = "Display tabbed Today / 7d / 30d / Hourly stats on Home"
  override val showPomodoroCardTitle = "Show Focus Timer Card"
  override val showPomodoroCardSub = "Display Quick Focus / Pomodoro timer on Home"
  override val quickTestTitle = "Quick Switch Test"
  override val catTapQuotes = listOf(
    "Purr! Great focus today 🐾",
    "Screen time under control — keep it up! ✨",
    "One more day closer to the next rank! 🏆"
  )
  override val catSleepyQuote = "Getting sleepy… Time to put the phone down! 😴"
  override val tempThreshTitleFmt: (Int) -> String = { c -> "Temperature Guard (${c}°C+)" }
  override val tempThreshSubFmt: (Int) -> String = { c -> "Switch immediately if battery temperature exceeds ${c}°C" }
  override val focusLockStrict = "Strict"
  override val strictLockActiveToast = "Strict Focus Lock is active — cannot snooze or raise limit until daily reset"
  override val strictLockBlockedNotice = "Strict Lock active (Snooze disabled)"
  override val rankUpNotifTitle = "New Rank Unlocked!"
  override val rankUpNotifBodyFmt: (String, Int) -> String = { rank, days -> "Congrats! You reached $rank with a $days-day streak." }
  override val rankUpBannerFmt: (String) -> String = { rank -> "Rank Up: $rank! Keep the streak alive." }
  override val monthlyTrendLabel = "30-Day Trend"
  override val onboardingLangBtn = "Language"
  override val shareCardBtn = "Share Card"
  override val widgetPomodoroStartBtn = "▶ 25m"
  override val widgetPomodoroStopBtn = "⏹ Stop"
  override val quickTargetLabel = "Quick Target"
  override val catPaceLessFmt: (Int) -> String = { p -> "$p% less screen time than usual, purr! 🐾" }
  override val catPaceMoreFmt: (Int) -> String = { p -> "Pace is +$p% higher today, stay sharp! 👀" }
  override val catNearLimitFmt: (Int) -> String = { m -> "Only $m min left to daily limit! ⏳" }
  override val oemDiagTitle = "OEM Switch Method"
  override val oemDiagMethodSecure = "Secure Settings (Direct)"
  override val oemDiagMethodAcc = "Accessibility Automation"
  override val oemDiagMethodFallback = "System Battery Screen (Fallback)"
  override val focusLockBiometric = "Biometric"
  override val biometricPromptSub = "Authenticate with fingerprint or face to continue"
  override val biometricUnavailableToast = "Biometric authentication unavailable"
  override val morningSummaryTitle = "Morning Focus Briefing"
  override val morningSummarySub = "Notify your streak and today's goal on first morning unlock"
  override val morningNotifTitle = "Good Morning! Fresh Focus Day ☀️"
  override val morningNotifBodyFmt: (Int, Int) -> String = { streak, target -> "Streak: $streak d • Today's goal: $target min" }
  override val freeze1hChip = "1h"
  override val freeze3hChip = "3h"
  override val freezeUntilMorningChip = "08:00 AM"
  override val freezeUntilFmt: (String) -> String = { t -> "Paused until $t" }
  override val catNameHint = "Mascot name (e.g. Whiskers)"
  override val sessionLimitTitleFmt: (Int) -> String = { m -> "Continuous session limit ($m min)" }
  override val sessionLimitSub = "Triggers countdown after uninterrupted screen-on use"
  override val countdownReasonSessionLimitFmt: (Int) -> String = { m -> "$m min continuous session limit reached" }
  override val focusScoreLabel = "Focus Score"
  override val quickActionsTitle = "Quick Actions"
  override val quickActionSaverOn = "Saver On"
  override val quickActionSaverOff = "Saver"
  override val quickActionFreeze = "Freeze"
  override val quickActionUnfreeze = "Frozen"
  override val quickActionFocus25 = "25m Focus"
  override val quickActionTriggerNow = "Trigger"
  override val heroStyleTitle = "Gauge style"
  override val heroStyleBar = "Bar"
  override val heroStyleRing = "Ring"
  override val heroStyleSegmented = "Segmented"
  override val cardStyleTitle = "Card style"
  override val cardStyleOutlined = "Outlined"
  override val cardStyleSoft = "Soft"
  override val cardStyleGlass = "Glass"
  override val calRemCardTitle = "Calendar Full-Screen Reminder"
  override val calRemEnableTitle = "Google Calendar full-screen alert"
  override val calRemEnableSub = "Shows a full-screen reminder even on lock screen when an event is due"
  override val calRemPermMissing = "Calendar read permission required"
  override val calRemPermGrantBtn = "Grant"
  override val calRemFsiMissing = "Android 14+ full-screen intent permission is off"
  override val calRemFsiGrantBtn = "Allow Full Screen"
  override val calRemLeadTitle = "Reminder timing"
  override val calRemLeadCalendar = "Calendar"
  override val calRemLeadAtEvent = "At start"
  override val calRemLeadMinFmt: (Int) -> String = { m -> "$m min before" }
  override val calRemPickCalendarsTitle = "Monitored calendars"
  override val calRemPickCalendarsAllSub = "Monitoring all Google calendars"
  override val calRemPickCalendarsCountFmt: (Int) -> String = { n -> "$n calendars selected" }
  override val calRemNoCalendarsFound = "No synced calendars found on device"
  override val calRemGoogleBadge = "Google"
  override val calRemSoundTitle = "Reminder sound"
  override val calRemVibrateTitle = "Vibration"
  override val calRemNextFmt: (String, String) -> String = { title, time -> "Next: $title • $time" }
  override val calRemNoUpcoming = "No upcoming reminders in the next 48h"
  override val calRemPreviewBtn = "Preview / Test"
  override val calRemPreviewBadge = "PREVIEW MODE"
  override val calRemChannelName = "Calendar Full-Screen Reminder"
  override val calRemChannelDesc = "Full-screen reminder alerts for upcoming Google Calendar events"
  override val calRemStartsInMinFmt: (Long) -> String = { m -> "In $m min" }
  override val calRemStartsInHoursMinFmt: (Long, Long) -> String = { h, m -> if (m > 0L) "In ${h}h ${m}m" else "In ${h}h" }
  override val calRemStartingNow = "Starting now"
  override val calRemElapsedMinFmt: (Long) -> String = { m -> "$m min ago" }
  override val calRemSnoozeLabel = "Snooze"
  override val calRemSnooze5m = "5 min"
  override val calRemSnooze15m = "15 min"
  override val calRemSnooze1h = "1 hour"
  override val calRemSnoozedToastFmt: (Int) -> String = { m -> if (m >= 60) "Snoozed for ${m / 60}h" else "Snoozed for $m min" }
  override val calRemDoneBtn = "Done / Dismiss"
  override val calRemSampleTitle = "Product Design Sync"
  override val calRemSampleLocation = "Google Meet • Room B"
  override val calRemSampleCalendar = "Google Calendar"
  override val mindfulPauseTitle = "Mindful Pause (5s Impulse Brake)"
  override val mindfulPauseSub = "5-second breathing pause before opening selected distracting apps"
  override val mindfulPauseAppsTitle = "Mindful Pause apps"
  override val mindfulPauseAppsSubEmpty = "No apps selected yet"
  override val mindfulPauseAppsSubCountFmt: (Int) -> String = { n -> "$n apps selected" }
  override val mindfulPausePromptTitle = "Do you really want to open this?"
  override val mindfulPausePromptBodyFmt: (String) -> String = { app -> "Take a breath and check your intention before opening $app." }
  override val mindfulPauseStepBackBtn = "Step Back"
  override val mindfulPauseContinueBtn = "Continue"
  override val mindfulPauseWaitFmt: (Int) -> String = { sec -> "Breathe… ${sec}s" }
  override val calFocusAutoTitle = "Meeting / Class Automation"
  override val calFocusAutoSub = "Auto DND + Focus Lock during Busy or [Class] / [Meeting] events"
  override val calFocusMatchBusyTitle = "Include Busy events"
  override val calFocusMatchBusySub = "When off, only events with [Class] / [Meeting] in title trigger"
  override val calFocusAutoDndTitle = "Auto Do Not Disturb during event"
  override val calFocusAutoLockTitle = "Auto Focus Lock during event"
  override val calFocusActiveBannerFmt: (String) -> String = { t -> "Calendar Focus Active: $t" }
  override val calRemSwipeToDismiss = "Swipe right to dismiss >>>"
  override val calRemTtsTitle = "Read aloud (TTS)"
  override val calRemTtsSub = "Speaks the event title when the reminder opens"
  override val wardrobeTitle = "Samira Wardrobe & Accessory Workshop"
  override val wardrobeSub = "Equip rank-unlocked accessories or live-preview upcoming ranks"
  override val wardrobeCollar = "Scarf"
  override val wardrobeCape = "Cape"
  override val wardrobeDiamond = "Diamond Necklace"
  override val wardrobeCrown = "Royal Crown"
  override val wardrobeLockedRankFmt: (Int) -> String = { lvl -> "Rank $lvl" }
  override val wardrobePreviewLabel = "Live Preview"
  override val wardrobeResetPreview = "Back to My Rank"
  override val weeklyReportTitle = "Weekly Focus Report"
  override val weeklyReportTotalLabel = "7-Day Total"
  override val weeklyReportSavedLabel = "vs Last Week"
  override val weeklyReportTopAppLabel = "Top App"
  override val weeklyReportAvgScoreLabel = "Avg Focus Score"
  override val weeklyReportShareBtn = "Share Report"
  override val weeklyReportDaysUnderFmt: (Int, Int) -> String = { u, t -> "$u/$t days under target" }
  override val coachChipTightenFmt: (Int, Int) -> String = { avg, sug -> "Coach: 7d avg $avg min → Set target to $sug min" }
  override val coachChipStepFmt: (Int, Int) -> String = { avg, sug -> "Coach: 7d avg $avg min → Realistic step: $sug min" }
  override val coachAppliedToastFmt: (Int) -> String = { m -> "Target updated to $m min" }
  override val pomodoroAutoDndTitle = "Auto DND during focus"
  override val pomodoroAutoDndSub = "Enables Do Not Disturb on start and restores when finished"
  override val pomodoroSummaryDoneFmt: (Int) -> String = { m -> "$m min focus session complete! Great work." }
  override val widgetShowCalTitle = "Next calendar event on widget"
  override val widgetShowCalSub = "Shows upcoming Google Calendar reminder on 4×2 widget"
  override val widgetShowSamiraTitle = "Samira mood badge on widget"
  override val widgetShowSamiraSub = "Shows Samira's live mood badge on 4×2 widget"
  override val samiraMoodHappy = "Happy"
  override val samiraMoodAlert = "Alert"
  override val samiraMoodSleepy = "Sleepy"
  override val uiDensityTitle = "Card density"
  override val uiDensitySpacious = "Spacious"
  override val uiDensityCompact = "Compact"
  override val accentCustom = "Custom"
  override val customAccentDialogTitle = "Custom Accent Color"
  override val customAccentApplyBtn = "Apply Color"
  override val chargingOverheatGuardTitle = "Charging overheat guard"
  override val chargingOverheatGuardSub = "Alerts and enables normal saver on high temp even while charging"
  override val chargingOverheatNotifTitleFmt: (Int) -> String = { t -> "Charging overheat: ${t}°C" }
  override val chargingOverheatNotifBody = "Normal battery saver enabled for safety. Check cable and case."
  override val survivalPackTitle = "Low Battery Survival Pack"
  override val survivalPackSubEmpty = "No emergency apps selected for low-battery trigger"
  override val survivalPackSubCountFmt: (Int) -> String = { n -> "$n emergency apps kept allowed on low battery" }
  override val mobileDataRuleTitle = "Mobile Data Profile"
  override val mobileDataRuleSub = "Automatically switches profile on cellular data"
  override val roamingRuleTitle = "Roaming Profile"
  override val roamingRuleSub = "Automatically switches to saver profile when roaming"
  override val oemDriftBannerTitleFmt: (Int) -> String = { m -> "OEM Battery Restriction Detected (${m}m delay)" }
  override val oemDriftBannerBody = "System delayed background check alarm. Open battery settings to unrestrict."
  override val oemDriftFixBtn = "Battery Settings"
  override val oemDriftDismissBtn = "Dismiss"
  override val unplugBudgetTitleFmt: (Int) -> String = { p -> "Unplugged at $p% battery" }
  override val unplugBudgetBody = "Battery is under 70%. Switch to Focus profile to make it last?"
  override val unplugBudgetApplyBtn = "Switch to Focus"
  override val unplugBudgetToggleTitle = "Unplug battery budget prompt"
  override val unplugBudgetToggleSub = "Suggests saver profile when unplugged below 70%"
  override val mindfulIntentLabel = "Declare intent duration:"
  override val mindfulIntentMinFmt: (Int) -> String = { m -> "${m}m" }
  override val mindfulIntentEndTitleFmt: (Int) -> String = { m -> "${m}m intent ended" }
  override val mindfulIntentEndBodyFmt: (String) -> String = { app -> "Your planned time in $app is up. Ready for a break?" }
  override val sleepGateTitle = "Night Sleep Gate (Gradual Fade)"
  override val sleepGateSubFmt: (Int, Int) -> String = { h, m -> "Increases pause duration 30m before %02d:%02d".format(h, m) }
  override val unlockBudgetTitle = "Daily Unlock Budget"
  override val unlockBudgetSubFmt: (Int) -> String = { lim -> "Target: max $lim unlocks/day (alerts at 80%)" }
  override val unlockBudget80TitleFmt: (Int, Int) -> String = { c, l -> "Unlock budget at 80% ($c/$l)" }
  override val unlockBudget80Body = "Frequent pickups today. A short breather might help."
  override val unlockBudgetOverTitleFmt: (Int, Int) -> String = { c, l -> "Unlock budget reached ($c/$l)" }
  override val unlockBudgetOverBody = "You have reached your daily unlock limit."
  override val unlockBudgetProgressFmt: (Int, Int) -> String = { c, l -> "Unlocks: $c / $l" }
  override val unlockBudgetActionTitle = "Action when limit is exceeded"
  override val unlockBudgetActionNotify = "Notify Only"
  override val unlockBudgetActionNormal = "Normal Saver"
  override val unlockBudgetActionUltra = "Ultra Mode"
  override val unlockBudgetActionStrictMindful = "Strict Mindful Pause"
  override val unlockBudgetStrictBadge = "Unlock Budget Exceeded · Strict Mode"
  override val unlockBudgetStrictNeedAppsHint = "Select Mindful Pause apps for strict enforcement"
  override val countdownReasonUnlockBudgetFmt: (Int, Int) -> String = { c, l -> "Daily unlock budget exceeded ($c/$l). Switching:" }
  override val piggyBankTitle = "Reclaimed Time Piggy Bank"
  override val piggyBankMinFmt: (Int) -> String = { m -> "$m min saved" }
  override val piggyBankEquivFmt: (Int, Int) -> String = { pages, walks -> "~$pages book pages · $walks walks" }
  override val emergencyBreatherBtn = "5m Emergency Breather"
  override val emergencyBreatherActiveFmt: (String) -> String = { rem -> "Breather active: $rem" }
  override val emergencyBreatherStopBtn = "End Breather"
  override val calFocusBufferTitle = "Prep Buffer (Before Event)"
  override val calFocusBufferNone = "Exact start"
  override val calFocusBufferMinFmt: (Int) -> String = { m -> "${m}m before" }
  override val calFocusKeywordsTitle = "Keywords & Exclusions"
  override val calFocusKeywordsSub = "Customize focus keywords and excluded event titles"
  override val calFocusIncludeLabel = "Focus keywords (comma-separated)"
  override val calFocusExcludeLabel = "Exclude keywords (comma-separated)"
  override val calFocusSoftExitTitle = "Soft Exit Summary"
  override val calFocusSoftExitSub = "Restores settings and sends a gentle summary when event ends"
  override val calFocusSoftExitBodyFmt: (String) -> String = { t -> "'$t' ended — Focus & DND restored." }
  override val perDayTargetsTitle = "7-Day Per-Day Target Strip"
  override val perDayTargetsSub = "Set custom screen time limits for Mon–Sun"
  override val calRemStartFocus25Btn = "Start 25m Focus"
  override val dailyQuestTitle = "Daily Micro-Quest"
  override val dailyQuestCompleted = "Completed! (+15 🐾)"
  override val dailyQuestFailed = "Limit exceeded today · New quest tomorrow!"
  override val dailyQuestCheckpointHintFmt: (Int) -> String = { h -> "Completes at %02d:00 daily check".format(h) }
  override val dailyQuestUnderUnlocksFmt: (Int, Int) -> String = { c, t -> "Keep unlocks under $t ($c/$t)" }
  override val dailyQuestPomodoroFmt: (Int, Int) -> String = { c, t -> "Complete 1 Focus session ($c/$t)" }
  override val dailyQuestUnderTargetFmt: (Int, Int) -> String = { c, t -> "Stay under $t min ($c/$t min)" }
  override val dailyQuestStepBackFmt: (Int, Int) -> String = { c, t -> "Step back once in Mindful Pause ($c/$t)" }
  override val pawPointsBalanceFmt: (Int) -> String = { p -> "$p 🐾 Paw Points" }
  override val wardrobeScarf = "Cozy Scarf"
  override val wardrobeBook = "Focus Book"
  override val wardrobeSunglasses = "Sunglasses"
  override val wardrobeBuyFmt: (Int) -> String = { c -> "Unlock ($c 🐾)" }
  override val wardrobeExtraFreezeTitle = "Extra Streak Freeze (+1)"
  override val wardrobeExtraFreezeSubFmt: (Int) -> String = { c -> "Get 1 extra streak shield for $c 🐾" }
  override val streakRecoveryTitleFmt: (Int) -> String = { d -> "Recovery Day: Save your $d-day streak!" }
  override val streakRecoverySub = "Stay under 75% of today's goal or complete 2 Focus sessions."
  override val streakRecoveryClaimBtn = "Recover Streak"
  override val weeklyReportSharePngBtn = "Share PNG Card"
  override val heatmap24Title = "24-Hour Attention Heatmap"
  override val heatmap24TapHint = "Tap an hour cell to add a Break Window"
  override val heatmapBreakAddedFmt: (Int) -> String = { h -> "Added Break Window %02d:00–%02d:00".format(h, (h + 1) % 24) }
  override val categoryBreakdownTitle = "Category Breakdown"
  override val categorySocial = "Social"
  override val categoryVideo = "Video"
  override val categoryGame = "Games"
  override val categoryProductivity = "Productivity"
  override val categoryOther = "Other"
  override val minimalistModeTitle = "Minimalist Focus View"
  override val minimalistModeSub = "Shows only essential gauge and quick focus controls on Home"
  override val minimalistExitBtn = "Exit Minimalist"
  override val homeCardOrderTitle = "Home Card Order"
  override val homeCardOrderSub = "Reorder cards on the Home tab"
  override val mindfulAltTitle = "Alternative Action"
  override val mindfulAltAcceptBtn = "I'll Do This (+5 🐾)"
  override val mindfulAltWater = "Drink 200 ml of water and relax your shoulders"
  override val mindfulAltBreath = "Take 5 deep breaths (4s in, 4s out)"
  override val mindfulAltEyeRest = "Look 20 feet away for 20 seconds to rest your eyes"
  override val mindfulAltStretch = "Stand up and stretch for 30 seconds"
  override val mindfulAltRead = "Read 2 pages of a book or your notes"
  override val mindfulAltTidy = "Tidy up your desk for 2 minutes"
  override val aiCoachBtn = "✨ AI Coach"
  override val aiCoachTitle = "Samira AI Focus Coach"
  override val aiCoachSub = "Analyzes your screen-time habits with Gemini 4 to build a tailored plan"
  override val aiCoachAnalyzeBtn = "Analyze Now"
  override val aiCoachRefreshing = "Samira is analyzing your habits..."
  override val aiCoachApiKeyLabel = "Gemini API Key"
  override val aiCoachApiKeyHint = "AIza..."
  override val aiCoachGetKeyBtn = "Get Key on AI Studio"
  override val aiCoachModelLabel = "Gemini Model"
  override val aiCoachSummaryLabel = "Summary"
  override val aiCoachTipsLabel = "Tailored Tips"
  override val aiCoachApplyTargetFmt: (Int) -> String = { m -> "Apply Suggested Goal ($m min)" }
  override val aiCoachAppliedToastFmt: (Int) -> String = { m -> "Daily goal updated to $m min" }
  override val aiCoachErrMissingKey = "Enter your Gemini API key first."
  override val aiCoachErrInvalidKey = "Invalid or unauthorized API key. Check AI Studio."
  override val aiCoachErrRateLimit = "Rate limit reached. Please try again shortly."
  override val aiCoachErrNetworkFmt: (String) -> String = { msg -> "Request failed: $msg" }
  override val aiCoachPrivacyNote = "On-demand only • store=false (not stored on server) • key excluded from backups"
  override val aiCoachLanguageName = "English"
  override val calRemGeminiTtsTitle = "Gemini 3.8 Natural Voice (AI TTS)"
  override val calRemGeminiTtsSub = "Reads reminders in a warm Gemini 3.8 voice (automatically falls back to system TTS offline)"
  override val calFocusAiTitle = "Gemini Decision 1 Smart Classification"
  override val calFocusAiSub = "Uses calibrated AI decisions to classify calendar titles as focus vs. casual automatically"
  override val geminiNeedsKeyToast = "Add your Gemini API key in Home → ✨ AI Coach to activate"
  override val mindfulTimeUpBadge = "Time's Up"
  override val mindfulTimeUpTitleFmt: (Int) -> String = { m -> "Your ${m}m limit is up!" }
  override val mindfulTimeUpBodyFmt: (String) -> String = { app -> "Your planned time in $app has ended. Returning to the home screen for a break." }
  override val mindfulTimeUpLockedBtnFmt: (Int) -> String = { sec -> "Returning home… ${sec}s" }
  override val mindfulTimeUpNoBypassHint = "This warning cannot be dismissed or bypassed for 10 seconds"
}

val LocalAppStrings = compositionLocalOf<AppStringsData> { TrStrings }

data class LanguageOption(
  val id: Int,
  val nativeName: String
)

object AppStrings {
  val supportedLanguages: List<LanguageOption> = listOf(
    LanguageOption(0, "System"),
    LanguageOption(2, "English"),
    LanguageOption(1, "Türkçe"),
    LanguageOption(3, "Español"),
    LanguageOption(4, "中文 (简体)"),
    LanguageOption(5, "हिन्दी"),
    LanguageOption(6, "العربية"),
    LanguageOption(7, "Português"),
    LanguageOption(8, "Français"),
    LanguageOption(9, "Deutsch"),
    LanguageOption(10, "Русский"),
    LanguageOption(11, "日本語"),
    LanguageOption(12, "한국어")
  )

  fun isEnglish(languageMode: Int, locale: Locale = Locale.getDefault()): Boolean {
    return when (languageMode) {
      1 -> false
      in 2..12 -> true
      else -> !locale.language.equals("tr", ignoreCase = true)
    }
  }

  private fun modeForLocale(locale: Locale): Int {
    return when (locale.language.lowercase(Locale.US)) {
      "tr" -> 1
      "es" -> 3
      "zh" -> 4
      "hi" -> 5
      "ar" -> 6
      "pt" -> 7
      "fr" -> 8
      "de" -> 9
      "ru" -> 10
      "ja" -> 11
      "ko" -> 12
      else -> 2
    }
  }

  fun languageDisplayName(mode: Int, systemLabel: String, locale: Locale = Locale.getDefault()): String {
    if (mode == 0) {
      val resolved = supportedLanguages.firstOrNull { it.id == modeForLocale(locale) }?.nativeName ?: "English"
      return "$systemLabel ($resolved)"
    }
    return supportedLanguages.firstOrNull { it.id == mode }?.nativeName ?: "English"
  }

  fun forMode(languageMode: Int, locale: Locale = Locale.getDefault()): AppStringsData {
    val resolved = if (languageMode == 0) modeForLocale(locale) else languageMode
    return when (resolved) {
      1 -> TrStrings
      3 -> EsStrings
      4 -> ZhStrings
      5 -> HiStrings
      6 -> ArStrings
      7 -> PtStrings
      8 -> FrStrings
      9 -> DeStrings
      10 -> RuStrings
      11 -> JaStrings
      12 -> KoStrings
      else -> EnStrings
    }
  }

  fun fromContext(context: Context): AppStringsData {
    return forMode(SaverPrefs.getAppLanguage(context))
  }
}
