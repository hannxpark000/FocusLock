package com.hann.autoultrasaver

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hann.autoultrasaver.ui.theme.AutoUltraSaverTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val EmeraldDark = Color(0xFF064E3B)
internal val EmeraldPrimary = Color(0xFF059669)
private val EmeraldSoft = Color(0xFFD1FAE5)
private val AmberSoft = Color(0xFFFEF3C7)
private val AmberText = Color(0xFF92400E)
private val OverLimitRed = Color(0xFFDC2626)

private enum class AppSection {
  HOME,
  CONDITIONS,
  SETTINGS
}

private fun sectionTitle(section: AppSection, s: AppStringsData): String = when (section) {
  AppSection.HOME -> s.homeTitle
  AppSection.CONDITIONS -> s.conditionsTitle
  AppSection.SETTINGS -> s.settingsTitle
}

private fun sectionSubtitle(section: AppSection, s: AppStringsData): String = when (section) {
  AppSection.HOME -> s.homeSubtitle
  AppSection.CONDITIONS -> s.conditionsSubtitle
  AppSection.SETTINGS -> s.settingsSubtitle
}

class MainActivity : ComponentActivity() {

  private var syncJob: Job? = null
  private var quickRefreshJob: Job? = null

  private val requestNotificationPermission =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleShortcutIntent(intent)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED
      ) {
        requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }

    setContent {
      val themeConfig by remember {
        TrackerStateHolder.state
          .map { Triple(it.themeMode, it.amoledDarkMode, it.accentColorIndex) }
          .distinctUntilChanged()
      }.collectAsState(initial = Triple(0, false, 0))
      AutoUltraSaverTheme(
        themeMode = themeConfig.first,
        amoledDark = themeConfig.second,
        accentIndex = themeConfig.third
      ) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
          AutoUltraSaverApp(
            onRefresh = { refreshTodayOnly() },
            onSettingsChanged = { syncAndSchedule(rescheduleAlarms = true) }
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleShortcutIntent(intent)
    syncAndSchedule(rescheduleAlarms = true)
  }

  override fun onResume() {
    super.onResume()
    syncAndSchedule(rescheduleAlarms = true)
  }

  private fun handleShortcutIntent(intent: Intent?) {
    when (intent?.action) {
      "com.hann.autoultrasaver.SHORTCUT_SNOOZE" -> {
        val min = SaverPrefs.getSnoozeStepMinutes(this)
        val ok = SaverPrefs.snoozeMinutes(this, min)
        val s = AppStrings.fromContext(this)
        Toast.makeText(
          this,
          if (ok) s.snoozedToastFmt(min) else s.snoozeLimitReached,
          Toast.LENGTH_SHORT
        ).show()
      }
      "com.hann.autoultrasaver.SHORTCUT_NOW" -> {
        SaverPrefs.markTriggeredToday(this)
        UltraSaverAccessibilityService.triggerConfiguredSaver(this)
      }
      "com.hann.autoultrasaver.SHORTCUT_VACATION" -> {
        val next = !SaverPrefs.isVacationMode(this)
        SaverPrefs.setVacationMode(this, next)
        val s = AppStrings.fromContext(this)
        Toast.makeText(this, if (next) s.statusFrozen else s.statusActive, Toast.LENGTH_SHORT).show()
      }
      "com.hann.autoultrasaver.SHORTCUT_NORMAL_SAVER" -> {
        val currentlyOn = UltraSaverAccessibilityService.isNormalBatterySaverActive(this)
        UltraSaverAccessibilityService.setNormalBatterySaver(this, !currentlyOn)
      }
    }
  }

  private fun refreshTodayOnly() {
    if (syncJob?.isActive == true) return
    quickRefreshJob?.cancel()
    quickRefreshJob = lifecycleScope.launch(Dispatchers.IO) {
      val ctx = applicationContext
      val hasAccess = UsageStatsHelper.hasUsageAccess(ctx)
      val insights = if (hasAccess) UsageStatsHelper.getTodayInsights(ctx, 5) else TodayInsights(0L, 0, 0, emptyList(), null)
      val blockReason = SmartConditions.getBlockingReason(ctx, insights.foregroundPackage)
      val snoozedUntil = SaverPrefs.getSnoozedUntilMs(ctx)
      val triggeredToday = SaverPrefs.wasTriggeredToday(ctx)
      TrackerStateHolder.update {
        it.copy(
          hasUsageAccess = hasAccess,
          elapsedSeconds = insights.totalSeconds,
          unlockCountToday = insights.unlockCount,
          avgSessionMinutes = insights.avgSessionMinutes,
          topAppsToday = insights.topApps,
          hourlyBlocksToday = insights.hourlyBlocksMinutes,
          blockReason = blockReason,
          snoozedUntilMs = snoozedUntil,
          triggeredToday = triggeredToday
        )
      }
    }
  }

  private fun syncAndSchedule(rescheduleAlarms: Boolean = true) {
    quickRefreshJob?.cancel()
    syncJob?.cancel()
    syncJob = lifecycleScope.launch(Dispatchers.IO) {
      val ctx = applicationContext
      SmartConditions.applyWifiProfileRuleIfNeeded(ctx)
      val autoEnabled = SaverPrefs.isAutoMonitorEnabled(ctx)
      val saverMode = SaverPrefs.getSaverMode(ctx)
      val lowBattNormalEnabled = SaverPrefs.isLowBatteryNormalEnabled(ctx)
      val lowBattNormalPct = SaverPrefs.getLowBatteryNormalPercent(ctx)
      val lowBattUltraEnabled = SaverPrefs.isLowBatteryUltraEnabled(ctx)
      val lowBattUltraPct = SaverPrefs.getLowBatteryUltraPercent(ctx)
      val disableNormalOnCharge = SaverPrefs.isAutoDisableNormalOnCharge(ctx)
      val vacationMode = SaverPrefs.isVacationMode(ctx)
      val autoMidnight = SaverPrefs.isAutoDisableAtMidnight(ctx)
      val resetHour = SaverPrefs.getResetHour(ctx)
      val maxSnoozes = SaverPrefs.getMaxDailySnoozes(ctx)
      val snoozesUsed = SaverPrefs.getSnoozesUsedToday(ctx)
      val milestoneAlerts = SaverPrefs.isMilestoneAlertsEnabled(ctx)
      val pauseCharging = SaverPrefs.isPauseWhileCharging(ctx)
      val pauseCallNav = SaverPrefs.isPauseInCallOrNav(ctx)
      val pauseBt = SaverPrefs.isPauseOnBluetoothAudio(ctx)
      val pauseMedia = SaverPrefs.isPauseOnMediaPlayback(ctx)
      val streakFreezeEnabled = SaverPrefs.isStreakFreezeEnabled(ctx)
      val showHomeStats = SaverPrefs.isShowHomeStatsCard(ctx)
      val showHomePomodoro = SaverPrefs.isShowHomePomodoroCard(ctx)
      val battThreshEnabled = SaverPrefs.isBatteryThresholdEnabled(ctx)
      val battThreshPct = SaverPrefs.getBatteryThresholdPercent(ctx)
      val tempThreshEnabled = SaverPrefs.isTempThresholdEnabled(ctx)
      val scheduleEnabled = SaverPrefs.isScheduleEnabled(ctx)
      val startHour = SaverPrefs.getScheduleStartHour(ctx)
      val endHour = SaverPrefs.getScheduleEndHour(ctx)
      val weekendEnabled = SaverPrefs.isWeekendModeEnabled(ctx)
      val weekendTarget = SaverPrefs.getWeekendTargetMinutes(ctx)
      val countdownSec = SaverPrefs.getCountdownSeconds(ctx)
      val snoozeStep = SaverPrefs.getSnoozeStepMinutes(ctx)
      val soundEnabled = SaverPrefs.isCountdownSoundEnabled(ctx)
      val vibrateEnabled = SaverPrefs.isCountdownVibrateEnabled(ctx)
      val holdToSnooze = SaverPrefs.isHoldToSnooze(ctx)
      val circularGauge = SaverPrefs.isCircularGauge(ctx)
      val themeMode = SaverPrefs.getThemeMode(ctx)
      val appLanguage = SaverPrefs.getAppLanguage(ctx)
      val amoledDark = SaverPrefs.isAmoledDarkMode(ctx)
      val accentIdx = SaverPrefs.getAccentColorIndex(ctx)
      val autoUpdateCheck = SaverPrefs.isAutoUpdateCheckEnabled(ctx)
      val focusLockMode = SaverPrefs.getFocusLockMode(ctx)
      val focusLockPin = SaverPrefs.getFocusLockPin(ctx)
      val widgetTheme = SaverPrefs.getWidgetTheme(ctx)
      val weeklySummary = SaverPrefs.isWeeklySummaryEnabled(ctx)
      val dndOnSaver = SaverPrefs.isDndOnSaverEnabled(ctx)
      val rolloverEnabled = SaverPrefs.isRolloverEnabled(ctx)
      val rolloverBonus = SaverPrefs.getRolloverBonusMinutes(ctx)
      val btAllowedDevices = SaverPrefs.getBtAllowedDevices(ctx)
      val appLimits = SaverPrefs.getAppLimits(ctx)
      val appGroupLimits = SaverPrefs.getAppGroupLimits(ctx)
      val nightIdleEnabled = SaverPrefs.isNightIdleEnabled(ctx)
      val nightIdleStart = SaverPrefs.getNightIdleStartHour(ctx)
      val nightIdleDelay = SaverPrefs.getNightIdleDelayMinutes(ctx)
      val customProfiles = SaverPrefs.getCustomProfiles(ctx)
      val wifiRuleEnabled = SaverPrefs.isWifiRuleEnabled(ctx)
      val wifiRules = SaverPrefs.getWifiRules(ctx)
      val autoBackupEnabled = SaverPrefs.isAutoBackupEnabled(ctx)
      val autoBackupTreeUri = SaverPrefs.getAutoBackupTreeUri(ctx)
      val eveningSummaryEnabled = SaverPrefs.isEveningSummaryEnabled(ctx)
      val eveningSummaryHour = SaverPrefs.getEveningSummaryHour(ctx)
      val chargingScreenSec = SaverPrefs.getChargingScreenSecondsToday(ctx)
      val customCountdownMsg = SaverPrefs.getCustomCountdownMessage(ctx)
      val breakWindowEnabled = SaverPrefs.isBreakWindowEnabled(ctx)
      val breakStartHour = SaverPrefs.getBreakStartHour(ctx)
      val breakEndHour = SaverPrefs.getBreakEndHour(ctx)
      val pomodoroEndMs = SaverPrefs.getPomodoroEndMs(ctx)
      val pomodoroAutoSaver = SaverPrefs.isPomodoroAutoSaverEnabled(ctx)
      val miniWidgetShowEta = SaverPrefs.isMiniWidgetShowEta(ctx)
      val chargeGuardEnabled = SaverPrefs.isChargeGuardEnabled(ctx)
      val chargeGuardPct = SaverPrefs.getChargeGuardPercent(ctx)
      val todayBonusMin = SaverPrefs.getTodayBonusMinutes(ctx)
      val exemptApps = SaverPrefs.getExemptApps(ctx)
      val hasAccess = UsageStatsHelper.hasUsageAccess(ctx)
      val hasSecure = UltraSaverAccessibilityService.hasSecureSettingsPermission(ctx)
      val accessibilityOk = if (saverMode == 0 || saverMode == 2 || lowBattUltraEnabled) {
        UltraSaverAccessibilityService.ensureAccessibilityEnabled(ctx)
      } else {
        UltraSaverAccessibilityService.isServiceEnabled(ctx)
      }
      val insights = if (hasAccess) UsageStatsHelper.getTodayInsights(ctx, 5) else TodayInsights(0L, 0, 0, emptyList(), null)
      val target = SaverPrefs.getTargetMinutes(ctx)
      val effectiveTarget = SaverPrefs.getEffectiveTargetMinutes(ctx)
      val triggeredToday = SaverPrefs.wasTriggeredToday(ctx)
      val snoozedUntil = SaverPrefs.getSnoozedUntilMs(ctx)
      val blockReason = SmartConditions.getBlockingReason(ctx, insights.foregroundPackage)
      val history = if (hasAccess) UsageStatsHelper.getLast7DaysScreenTime(ctx, insights.totalSeconds) else emptyList()
      val wowDelta = if (hasAccess) UsageStatsHelper.getWeekOverWeekDeltaPct(ctx, history) else null
      val paceDelta = if (hasAccess) UsageStatsHelper.computePaceDeltaPct(insights.totalSeconds, history) else null
      val monthlyStats = if (hasAccess) UsageStatsHelper.getMonthlyStats(ctx, effectiveTarget, insights.totalSeconds) else null
      val recentStreak = StreakRankHelper.computeRecentHistoryStreak(history, effectiveTarget * 60L)
      val streak = if (hasAccess) SaverPrefs.reconcileStreakDays(ctx, recentStreak) else 0

      if (rescheduleAlarms) {
        MidnightScheduler.scheduleNextMidnight(ctx)
        MidnightScheduler.scheduleEveningSummary(ctx)
        if (autoEnabled && !vacationMode) {
          val now = System.currentTimeMillis()
          when {
            snoozedUntil > now -> {
              val wakeDelay = (snoozedUntil - now).coerceIn(5_000L, 1_800_000L)
              MonitorScheduler.scheduleNextCheck(ctx, wakeDelay)
            }
            triggeredToday -> {
              val needsChargeGuard = chargeGuardEnabled &&
                !SaverPrefs.wasChargeGuardSent(ctx) &&
                SmartConditions.readBatterySnapshot(ctx).isCharging
              val needsLowBattNormal = lowBattNormalEnabled && !SaverPrefs.wasLowBatteryNormalSent(ctx)
              val needsLowBattUltra = lowBattUltraEnabled && !SaverPrefs.wasLowBatteryUltraSent(ctx)
              if (needsLowBattNormal || needsLowBattUltra || tempThreshEnabled || needsChargeGuard) {
                MonitorScheduler.scheduleNextCheck(ctx, 300_000L)
              } else {
                MonitorScheduler.cancelChecks(ctx)
              }
            }
            else -> {
              val remSec = ((effectiveTarget * 60L) - insights.totalSeconds).coerceAtLeast(0L)
              val nextDelay = MonitorScheduler.computeNextCheckDelayMs(remSec, tempThreshEnabled)
              MonitorScheduler.scheduleNextCheck(ctx, nextDelay)
            }
          }
        } else {
          MonitorScheduler.cancelChecks(ctx)
          if (vacationMode) {
            MonitorScheduler.cancelNightIdleCheck(ctx)
          }
        }
        UltraSaverWidgetProvider.updateAll(ctx, knownTodaySeconds = insights.totalSeconds)
      }

      TrackerStateHolder.update {
        it.copy(
          isAutoMonitorEnabled = autoEnabled,
          saverMode = saverMode,
          lowBatteryNormalEnabled = lowBattNormalEnabled,
          lowBatteryNormalPercent = lowBattNormalPct,
          lowBatteryUltraEnabled = lowBattUltraEnabled,
          lowBatteryUltraPercent = lowBattUltraPct,
          autoDisableNormalOnCharge = disableNormalOnCharge,
          isVacationMode = vacationMode,
          isAutoDisableAtMidnight = autoMidnight,
          resetHour = resetHour,
          maxDailySnoozes = maxSnoozes,
          snoozesUsedToday = snoozesUsed,
          milestoneAlertsEnabled = milestoneAlerts,
          pauseWhileCharging = pauseCharging,
          pauseInCallOrNav = pauseCallNav,
          pauseOnBluetoothAudio = pauseBt,
          pauseOnMediaPlayback = pauseMedia,
          streakFreezeEnabled = streakFreezeEnabled,
          streakFreezesLeft = SaverPrefs.getStreakFreezesLeftThisMonth(ctx),
          showHomeStatsCard = showHomeStats,
          showHomePomodoroCard = showHomePomodoro,
          batteryThresholdEnabled = battThreshEnabled,
          batteryThresholdPercent = battThreshPct,
          tempThresholdEnabled = tempThreshEnabled,
          scheduleEnabled = scheduleEnabled,
          scheduleStartHour = startHour,
          scheduleEndHour = endHour,
          weekendModeEnabled = weekendEnabled,
          weekendTargetMinutes = weekendTarget,
          countdownSeconds = countdownSec,
          snoozeStepMinutes = snoozeStep,
          countdownSoundEnabled = soundEnabled,
          countdownVibrateEnabled = vibrateEnabled,
          holdToSnooze = holdToSnooze,
          useCircularGauge = circularGauge,
          themeMode = themeMode,
          appLanguage = appLanguage,
          amoledDarkMode = amoledDark,
          accentColorIndex = accentIdx,
          exemptApps = exemptApps,
          hasUsageAccess = hasAccess,
          hasSecureSettings = hasSecure,
          isAccessibilityEnabled = accessibilityOk,
          elapsedSeconds = insights.totalSeconds,
          unlockCountToday = insights.unlockCount,
          avgSessionMinutes = insights.avgSessionMinutes,
          streakDays = streak,
          weekOverWeekDeltaPct = wowDelta,
          targetMinutes = target,
          effectiveTargetMinutes = effectiveTarget,
          triggeredToday = triggeredToday,
          snoozedUntilMs = snoozedUntil,
          blockReason = blockReason,
          weeklyHistory = history,
          topAppsToday = insights.topApps,
          hourlyBlocksToday = insights.hourlyBlocksMinutes,
          autoUpdateCheckEnabled = autoUpdateCheck,
          focusLockMode = focusLockMode,
          focusLockPin = focusLockPin,
          widgetTheme = widgetTheme,
          weeklySummaryEnabled = weeklySummary,
          dndOnSaverEnabled = dndOnSaver,
          rolloverEnabled = rolloverEnabled,
          rolloverBonusMinutes = rolloverBonus,
          btAllowedDevices = btAllowedDevices,
          monthlyStats = monthlyStats,
          appGroupLimits = appGroupLimits,
          nightIdleEnabled = nightIdleEnabled,
          nightIdleStartHour = nightIdleStart,
          nightIdleDelayMinutes = nightIdleDelay,
          customProfiles = customProfiles,
          wifiRuleEnabled = wifiRuleEnabled,
          wifiRules = wifiRules,
          autoBackupEnabled = autoBackupEnabled,
          autoBackupTreeUri = autoBackupTreeUri,
          eveningSummaryEnabled = eveningSummaryEnabled,
          eveningSummaryHour = eveningSummaryHour,
          chargingScreenSecondsToday = chargingScreenSec,
          paceDeltaPct = paceDelta,
          customCountdownMessage = customCountdownMsg,
          breakWindowEnabled = breakWindowEnabled,
          breakStartHour = breakStartHour,
          breakEndHour = breakEndHour,
          pomodoroEndMs = pomodoroEndMs,
          pomodoroAutoSaverEnabled = pomodoroAutoSaver,
          miniWidgetShowEta = miniWidgetShowEta,
          chargeGuardEnabled = chargeGuardEnabled,
          chargeGuardPercent = chargeGuardPct,
          todayBonusMinutes = todayBonusMin,
          appLimits = appLimits,
          hasInitialSync = true
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoUltraSaverApp(onRefresh: () -> Unit, onSettingsChanged: () -> Unit) {
  val context = LocalContext.current
  val state by TrackerStateHolder.state.collectAsState()
  val appStrings = remember(state.appLanguage) { AppStrings.forMode(state.appLanguage) }
  val layoutDir = if (appStrings.localeTag == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
  CompositionLocalProvider(
    LocalAppStrings provides appStrings,
    LocalLayoutDirection provides layoutDir
  ) {
    AutoUltraSaverAppContent(
      state = state,
      onRefresh = onRefresh,
      onSettingsChanged = onSettingsChanged
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutoUltraSaverAppContent(
  state: TrackerUiState,
  onRefresh: () -> Unit,
  onSettingsChanged: () -> Unit
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val s = LocalAppStrings.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var currentSectionOrdinal by rememberSaveable { mutableIntStateOf(AppSection.HOME.ordinal) }
  val currentSection = AppSection.entries.getOrElse(currentSectionOrdinal) { AppSection.HOME }
  val mainScrollState = rememberScrollState()
  LaunchedEffect(currentSection) {
    mainScrollState.scrollTo(0)
  }
  var isRefreshing by remember { mutableStateOf(false) }
  var showOnboarding by remember { mutableStateOf(false) }
  var showWhatsNew by remember { mutableStateOf(false) }

  LaunchedEffect(state.hasInitialSync) {
    if (state.hasInitialSync) {
      if (!SaverPrefs.isOnboardingDone(context) &&
        (!state.hasUsageAccess || (state.saverMode == 0 && !state.isAccessibilityEnabled))
      ) {
        showOnboarding = true
      } else if (SaverPrefs.getLastSeenVersionCode(context) < UpdateChecker.currentVersionCode(context)) {
        showWhatsNew = true
      }
    }
  }

  var showExemptDialog by remember { mutableStateOf(false) }
  var showGuideDialog by remember { mutableStateOf(false) }
  var showAllAppsDialog by remember { mutableStateOf(false) }
  var showHealthDialog by remember { mutableStateOf(false) }
  var showLogsDialog by remember { mutableStateOf(false) }
  var showFeedbackDialog by remember { mutableStateOf(false) }
  var showAppLimitsDialog by remember { mutableStateOf(false) }
  var showRestrictedGuideDialog by remember { mutableStateOf(false) }
  var showPrivacyDialog by remember { mutableStateOf(false) }
  var pendingProtectedAction by remember { mutableStateOf<(() -> Unit)?>(null) }
  var showResetConfirmDialog by remember { mutableStateOf(false) }

  fun runProtected(action: () -> Unit) {
    if (state.focusLockMode == 0) {
      action()
    } else {
      pendingProtectedAction = action
    }
  }
  var availableUpdate by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
  var isCheckingUpdate by remember { mutableStateOf(false) }
  var updateDownloadProgress by remember { mutableStateOf<Int?>(null) }

  fun checkUpdates(manual: Boolean) {
    if (isCheckingUpdate) return
    isCheckingUpdate = true
    scope.launch(Dispatchers.IO) {
      val appCtx = context.applicationContext
      SaverPrefs.markUpdateCheckedNow(appCtx)
      val result = UpdateChecker.checkForUpdate(appCtx)
      withContext(Dispatchers.Main) {
        isCheckingUpdate = false
        result.onSuccess { info ->
          if (info != null) {
            availableUpdate = info
          } else if (manual) {
            Toast.makeText(context, s.appUpToDateFmt(UpdateChecker.currentVersionName(context)), Toast.LENGTH_SHORT).show()
          }
        }.onFailure {
          if (manual) {
            Toast.makeText(context, s.updateCheckFailed, Toast.LENGTH_SHORT).show()
          }
        }
      }
    }
  }

  LaunchedEffect(state.hasInitialSync) {
    if (state.hasInitialSync &&
      !UpdateChecker.isPlayBuild &&
      SaverPrefs.shouldRunAutoUpdateCheck(context.applicationContext)
    ) {
      checkUpdates(manual = false)
    }
  }

  val exportLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      scope.launch(Dispatchers.IO) {
        val ok = BackupHelper.writeToUri(context.applicationContext, uri)
        withContext(Dispatchers.Main) {
          Toast.makeText(context, if (ok) s.backupSaved else s.backupFailed, Toast.LENGTH_SHORT).show()
        }
      }
    }
  }

  val exportCsvLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("text/csv")
  ) { uri ->
    if (uri != null) {
      scope.launch(Dispatchers.IO) {
        val ok = BackupHelper.writeCsvToUri(context.applicationContext, uri)
        withContext(Dispatchers.Main) {
          Toast.makeText(context, if (ok) s.csvExported else s.exportFailed, Toast.LENGTH_SHORT).show()
        }
      }
    }
  }

  val importLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      scope.launch(Dispatchers.IO) {
        val ok = BackupHelper.importFromUri(context.applicationContext, uri)
        withContext(Dispatchers.Main) {
          if (ok) onSettingsChanged()
          Toast.makeText(context, if (ok) s.backupRestored else s.invalidBackup, Toast.LENGTH_SHORT).show()
        }
      }
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  val currentSectionState by rememberUpdatedState(currentSection)
  LaunchedEffect(lifecycleOwner) {
    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
      while (true) {
        delay(10_000L)
        if (currentSectionState == AppSection.HOME) {
          onRefresh()
        }
      }
    }
  }

  Scaffold(
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    bottomBar = {
      NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
      ) {
        AppSection.entries.forEach { section ->
          val navIcon = when (section) {
            AppSection.HOME -> Icons.Rounded.Home
            AppSection.CONDITIONS -> Icons.Rounded.Build
            AppSection.SETTINGS -> Icons.Rounded.Settings
          }
          NavigationBarItem(
            selected = currentSection == section,
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              currentSectionOrdinal = section.ordinal
            },
            icon = { Icon(navIcon, contentDescription = sectionTitle(section, s)) },
            label = { Text(sectionTitle(section, s), maxLines = 1) }
          )
        }
      }
    }
  ) { innerPadding ->
    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = {
        scope.launch {
          isRefreshing = true
          onSettingsChanged()
          delay(450L)
          isRefreshing = false
        }
      },
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(mainScrollState)
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // Clean Top Header
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(EmeraldDark),
              contentAlignment = Alignment.Center
            ) {
              Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(40.dp)
              )
            }
            Column {
              Text(
                text = if (currentSection == AppSection.HOME) s.appName else sectionTitle(currentSection, s),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = sectionSubtitle(currentSection, s),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          IconButton(onClick = { showGuideDialog = true }) {
            Icon(Icons.Rounded.Info, contentDescription = s.usageGuide, tint = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }

        AnimatedContent(
          targetState = currentSection,
          transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
          label = "section_switch"
        ) { targetSection ->
          Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (targetSection) {
              AppSection.HOME -> HomeSection(
                state = state,
                onSettingsChanged = onSettingsChanged,
                onShowAllApps = { showAllAppsDialog = true },
                onOpenRestrictedGuide = { showRestrictedGuideDialog = true },
                onRequireFocusUnlock = { runProtected(it) },
                onExportCsv = { exportCsvLauncher.launch("focuslock-weekly.csv") },
                onSnoozedWithUndo = { mins ->
                  scope.launch {
                    val res = snackbarHostState.showSnackbar(
                      message = s.snoozedToastFmt(mins),
                      actionLabel = s.undo,
                      duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                      SaverPrefs.clearSnooze(context)
                      onSettingsChanged()
                    }
                  }
                }
              )
              AppSection.CONDITIONS -> ConditionsSection(
                state = state,
                onSettingsChanged = onSettingsChanged,
                onRequireFocusUnlock = { runProtected(it) },
                onOpenExemptPicker = { showExemptDialog = true },
                onOpenAppLimits = { showAppLimitsDialog = true }
              )
              AppSection.SETTINGS -> SettingsSection(
                state = state,
                onSettingsChanged = onSettingsChanged,
                isCheckingUpdate = isCheckingUpdate,
                onCheckUpdate = { checkUpdates(manual = true) },
                onExportJson = { exportLauncher.launch("focuslock-backup.json") },
                onImportJson = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                onOpenHealth = { showHealthDialog = true },
                onOpenLogs = { showLogsDialog = true },
                onOpenFeedback = { showFeedbackDialog = true },
                onOpenGuide = { showGuideDialog = true },
                onOpenWhatsNew = { showWhatsNew = true },
                onOpenPrivacy = { showPrivacyDialog = true }
              )
            }
          }
        }
      }
    }
  }

  if (showExemptDialog) {
    ExemptAppsPickerDialog(
      selectedPackages = state.exemptApps,
      onToggle = { SaverPrefs.toggleExemptApp(context, it); onSettingsChanged() },
      onClearAll = { SaverPrefs.setExemptApps(context, emptySet()); onSettingsChanged() },
      onDismiss = { showExemptDialog = false }
    )
  }

  if (showAllAppsDialog) {
    AllAppsUsageDialog(onDismiss = { showAllAppsDialog = false })
  }

  if (showHealthDialog) {
    SystemHealthDialog(
      state = state,
      onRequestReset = { showHealthDialog = false; showResetConfirmDialog = true },
      onDismiss = { showHealthDialog = false }
    )
  }

  if (showResetConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showResetConfirmDialog = false },
      title = { Text(s.resetConfirmTitle) },
      text = { Text(s.resetConfirmBody) },
      dismissButton = { TextButton(onClick = { showResetConfirmDialog = false }) { Text(s.cancel) } },
      confirmButton = {
        TextButton(onClick = {
          SaverPrefs.resetAll(context)
          onSettingsChanged()
          showResetConfirmDialog = false
          Toast.makeText(context, s.settingsResetDone, Toast.LENGTH_SHORT).show()
        }) { Text(s.yesReset) }
      }
    )
  }

  if (showOnboarding) {
    OnboardingDialog(
      hasUsageAccess = state.hasUsageAccess,
      isAccessibilityEnabled = state.isAccessibilityEnabled,
      currentTargetMinutes = state.targetMinutes,
      onSelectTarget = { min ->
        SaverPrefs.setTargetMinutes(context, min, state.elapsedSeconds)
        onSettingsChanged()
      },
      onDone = {
        SaverPrefs.setOnboardingDone(context, true)
        SaverPrefs.setLastSeenVersionCode(context, UpdateChecker.currentVersionCode(context))
        showOnboarding = false
      }
    )
  }

  if (showWhatsNew) {
    val currentVer = remember { UpdateChecker.currentVersionName(context) }
    val currentCode = remember { UpdateChecker.currentVersionCode(context) }
    AlertDialog(
      onDismissRequest = {
        SaverPrefs.setLastSeenVersionCode(context, currentCode)
        showWhatsNew = false
      },
      title = { Text(s.whatsNewTitleFmt(currentVer)) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          Text(s.whatsNewBodyForVersion(currentVer), style = MaterialTheme.typography.bodyMedium)
        }
      },
      confirmButton = {
        TextButton(onClick = {
          SaverPrefs.setLastSeenVersionCode(context, currentCode)
          showWhatsNew = false
        }) { Text(s.understood) }
      }
    )
  }

  if (showLogsDialog) {
    LogsDialog(onDismiss = { showLogsDialog = false })
  }

  if (showFeedbackDialog) {
    FeedbackDialog(onDismiss = { showFeedbackDialog = false })
  }

  if (showPrivacyDialog) {
    PrivacyDisclosureDialog(onDismiss = { showPrivacyDialog = false })
  }

  if (showAppLimitsDialog) {
    AppLimitsPickerDialog(
      currentLimits = state.appLimits,
      onSetLimit = { pkg, mins -> SaverPrefs.setAppLimit(context, pkg, mins); onSettingsChanged() },
      onDismiss = { showAppLimitsDialog = false }
    )
  }

  if (showRestrictedGuideDialog) {
    AlertDialog(
      onDismissRequest = { showRestrictedGuideDialog = false },
      title = { Text(s.restrictedGuideTitle) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          Text(s.restrictedGuideBody, style = MaterialTheme.typography.bodySmall)
        }
      },
      dismissButton = {
        TextButton(onClick = { showRestrictedGuideDialog = false }) { Text(s.close) }
      },
      confirmButton = {
        Button(onClick = {
          showRestrictedGuideDialog = false
          openAppBatterySettings(context)
        }) {
          Text(s.openAppInfoBtn)
        }
      }
    )
  }

  pendingProtectedAction?.let { unlockedAction ->
    FocusLockChallengeDialog(
      mode = state.focusLockMode,
      expectedPin = state.focusLockPin,
      onUnlocked = {
        pendingProtectedAction = null
        unlockedAction()
      },
      onDismiss = { pendingProtectedAction = null }
    )
  }

  if (showGuideDialog) {
    AlertDialog(
      onDismissRequest = { showGuideDialog = false },
      title = { Text(s.guideTitleFmt(UpdateChecker.currentVersionName(context))) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(s.guide1Title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
          Text(s.guide1Body, style = MaterialTheme.typography.bodySmall)
          Text(s.guide2Title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
          Text(s.guide2BodyFmt(OemBatterySaver.oemDisplayName()), style = MaterialTheme.typography.bodySmall)
          Text(s.guide3Title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
          Text(s.guide3Body, style = MaterialTheme.typography.bodySmall)
        }
      },
      confirmButton = { TextButton(onClick = { showGuideDialog = false }) { Text(s.understood) } }
    )
  }

  availableUpdate?.let { update ->
    AlertDialog(
      onDismissRequest = {
        if (updateDownloadProgress == null) availableUpdate = null
      },
      title = { Text(s.newVersionTitleFmt(update.versionName)) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            s.versionCompareFmt(UpdateChecker.currentVersionName(context), update.versionName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          if (update.releaseNotes.isNotBlank()) {
            Text(
              text = update.releaseNotes.take(400),
              style = MaterialTheme.typography.bodySmall
            )
          }
          updateDownloadProgress?.let { pct ->
            LinearProgressIndicator(
              progress = { (pct / 100f).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth()
            )
            Text(s.downloadingFmt(pct), style = MaterialTheme.typography.labelSmall)
          }
        }
      },
      dismissButton = {
        if (updateDownloadProgress == null) {
          TextButton(onClick = { availableUpdate = null }) { Text(s.later) }
        }
      },
      confirmButton = {
        Button(
          enabled = updateDownloadProgress == null,
          onClick = {
            if (!UpdateChecker.canRequestPackageInstalls(context)) {
              Toast.makeText(context, s.allowInstallToast, Toast.LENGTH_LONG).show()
              UpdateChecker.openInstallPermissionSettings(context)
              return@Button
            }
            updateDownloadProgress = 0
            scope.launch(Dispatchers.IO) {
              val res = UpdateChecker.downloadApk(context.applicationContext, update.apkDownloadUrl) { pct ->
                scope.launch(Dispatchers.Main) {
                  updateDownloadProgress = pct
                }
              }
              withContext(Dispatchers.Main) {
                updateDownloadProgress = null
                res.onSuccess { file ->
                  val launched = UpdateChecker.launchApkInstaller(context, file)
                  if (launched) {
                    availableUpdate = null
                  } else {
                    Toast.makeText(context, s.installerFailedToast, Toast.LENGTH_SHORT).show()
                  }
                }.onFailure { err ->
                  Toast.makeText(context, err.message ?: s.downloadFailedToast, Toast.LENGTH_SHORT).show()
                }
              }
            }
          }
        ) {
          Text(if (updateDownloadProgress != null) s.downloading else s.downloadAndInstall)
        }
      }
    )
  }
}

@Composable
private fun HomeSection(
  state: TrackerUiState,
  onSettingsChanged: () -> Unit,
  onShowAllApps: () -> Unit,
  onOpenRestrictedGuide: () -> Unit,
  onRequireFocusUnlock: (() -> Unit) -> Unit,
  onExportCsv: () -> Unit,
  onSnoozedWithUndo: (Int) -> Unit = {}
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val s = LocalAppStrings.current
  val targetSeconds = (state.effectiveTargetMinutes * 60L).coerceAtLeast(1L)
  val progress = (state.elapsedSeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)
  val remainingSeconds = (targetSeconds - state.elapsedSeconds).coerceAtLeast(0L)
  val allPermissionsReady = state.hasUsageAccess && (state.saverMode == 1 || state.isAccessibilityEnabled)
  val isSnoozed = state.snoozedUntilMs > System.currentTimeMillis()
  val isOverLimit = state.elapsedSeconds >= targetSeconds
  val primaryColor = MaterialTheme.colorScheme.primary
  val gaugeColor = if (isOverLimit) OverLimitRed else primaryColor

  if (!allPermissionsReady) {
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = s.setupComplete,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onErrorContainer
        )
        if (!state.hasUsageAccess) {
          Text(s.usagePermDesc, style = MaterialTheme.typography.bodySmall)
          Button(onClick = { try { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (_: Exception) {} }, shape = RoundedCornerShape(12.dp)) {
            Text(s.grantUsagePerm)
          }
        }
        if ((state.saverMode == 0 || state.saverMode == 2) && !state.isAccessibilityEnabled) {
          Text(s.accPermDesc, style = MaterialTheme.typography.bodySmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) {} }, shape = RoundedCornerShape(12.dp)) {
              Text(s.openAccPerm)
            }
            TextButton(onClick = onOpenRestrictedGuide) {
              Text(s.restrictedGuideBtn)
            }
          }
        }
      }
    }
  }

  // Background Health Check Banner when core permissions are granted but battery/exact alarm is restricted
  val homeLifecycleOwner = LocalLifecycleOwner.current
  var healthResumeTick by remember { mutableIntStateOf(0) }
  DisposableEffect(homeLifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) healthResumeTick += 1
    }
    homeLifecycleOwner.lifecycle.addObserver(obs)
    onDispose { homeLifecycleOwner.lifecycle.removeObserver(obs) }
  }
  val (batteryOptOk, exactAlarmOk) = remember(context, healthResumeTick) {
    val pmHealth = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val amHealth = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    pmHealth.isIgnoringBatteryOptimizations(context.packageName) to
      (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) amHealth.canScheduleExactAlarms() else true)
  }
  if (allPermissionsReady && (!batteryOptOk || !exactAlarmOk)) {
    ElevatedCard(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(s.healthCheckBannerTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (!batteryOptOk) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(s.healthBatteryOpt, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            FilledTonalButton(
              onClick = {
                try {
                  context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                } catch (_: Exception) {
                  openAppBatterySettings(context)
                }
              },
              shape = RoundedCornerShape(8.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) { Text(s.healthFixBtn) }
          }
        }
        if (!exactAlarmOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(s.healthExactAlarm, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            FilledTonalButton(
              onClick = {
                try {
                  context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                } catch (_: Exception) {
                  openAppBatterySettings(context)
                }
              },
              shape = RoundedCornerShape(8.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) { Text(s.healthFixBtn) }
          }
        }
      }
    }
  }

  // Hero Screen-Time Card
  val catMood = CatMood.fromUsageRatio(state.elapsedSeconds.toFloat() / targetSeconds.toFloat())
  var catTapCount by remember { mutableIntStateOf(0) }
  var showRankDialog by remember { mutableStateOf(false) }

  val heroCard: @Composable () -> Unit = {
  OutlinedCard(
    shape = RoundedCornerShape(24.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(s.todayScreenTime, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StatusPill(
          isReady = allPermissionsReady && state.isAutoMonitorEnabled && !state.isVacationMode,
          triggeredToday = state.triggeredToday,
          isSnoozed = isSnoozed,
          isVacation = state.isVacationMode
        )
      }

      val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(450),
        label = "hero_progress"
      )
      val animatedGaugeColor by animateColorAsState(
        targetValue = gaugeColor,
        animationSpec = tween(350),
        label = "hero_gauge_color"
      )

      if (state.useCircularGauge) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.size(184.dp)) {
            CircularProgressIndicator(
              progress = { animatedProgress },
              strokeWidth = 12.dp,
              strokeCap = StrokeCap.Round,
              color = animatedGaugeColor,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxSize()
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
              Text(
                text = formatFriendlyDuration(state.elapsedSeconds, s),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isOverLimit) OverLimitRed else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                textAlign = TextAlign.Center
              )
              Text(
                text = "/ ${formatTargetLabel(state.effectiveTargetMinutes, s)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      } else {
        Text(
          text = formatFriendlyDuration(state.elapsedSeconds, s),
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.Bold,
          color = if (isOverLimit) OverLimitRed else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
          progress = { animatedProgress },
          color = animatedGaugeColor,
          trackColor = MaterialTheme.colorScheme.surfaceVariant,
          strokeCap = StrokeCap.Round,
          modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          text = when {
            !allPermissionsReady -> s.waitingForPerm
            state.isVacationMode -> s.vacationActive
            !state.isAutoMonitorEnabled -> s.autoProtectionOff
            state.triggeredToday -> if (state.saverMode == 1) s.normalOpenedToday else s.ultraTriggeredToday
            isSnoozed -> {
              val snoozeMin = ((state.snoozedUntilMs - System.currentTimeMillis()) / 60_000L + 1).coerceAtLeast(1)
              s.snoozedForMin(snoozeMin)
            }
            state.blockReason != null -> state.blockReason
            remainingSeconds == 0L -> s.limitReachedReady
            else -> s.remainingFmt(formatFriendlyDuration(remainingSeconds, s), estimateTriggerTime(remainingSeconds))
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(s.targetFmt(formatTargetLabel(state.effectiveTargetMinutes, s)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = primaryColor)
      }
      if (state.rolloverBonusMinutes > 0) {
        Text(
          text = s.rolloverBonusFmt(state.rolloverBonusMinutes),
          style = MaterialTheme.typography.labelSmall,
          color = primaryColor,
          fontWeight = FontWeight.Medium
        )
      }
      if (state.todayBonusMinutes > 0) {
        Text(
          text = s.todayBonusFmt(state.todayBonusMinutes),
          style = MaterialTheme.typography.labelSmall,
          color = primaryColor,
          fontWeight = FontWeight.Medium
        )
      }
      state.paceDeltaPct?.let { delta ->
        if (kotlin.math.abs(delta) >= 5) {
          val paceText = if (delta > 0) s.paceFasterFmt(delta) else s.paceSlowerFmt(-delta)
          val paceColor = if (delta > 0) Color(0xFFD97706) else primaryColor
          Text(
            text = paceText,
            style = MaterialTheme.typography.labelSmall,
            color = paceColor,
            fontWeight = FontWeight.Medium
          )
        }
      }
      if (state.chargingScreenSecondsToday >= 60L) {
        Text(
          text = s.chargingUsageFmt(formatFriendlyDuration(state.chargingScreenSecondsToday, s)),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStatChip(s.unlocksLabel, "${state.unlockCountToday}", Modifier.weight(1f))
        MiniStatChip(s.sessionLabel, if (state.avgSessionMinutes > 0) "${state.avgSessionMinutes} ${s.minUnit}" else "-", Modifier.weight(1f))
        MiniStatChip(s.streakLabel, s.streakDaysFmt(state.streakDays), Modifier.weight(1f))
      }

      val currentRank = StreakRankHelper.currentTier(state.streakDays)
      val nextRank = StreakRankHelper.nextTier(state.streakDays)
      val rankFrac = StreakRankHelper.progressToNext(state.streakDays)
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .clickable { showRankDialog = true }
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          RankCatMascot(
            rankLevel = currentRank?.level ?: 0,
            accentColor = primaryColor,
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                catTapCount += 1
                val msg = if (catMood == CatMood.SLEEPY) s.catSleepyQuote
                else s.catTapQuotes[(catTapCount - 1) % s.catTapQuotes.size]
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
              },
            size = 46.dp,
            mood = catMood,
            tapTrigger = catTapCount
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${currentRank?.emoji ?: "🌱"} ${StreakRankHelper.tierName(currentRank?.level ?: 0, s)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = primaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
              )
              Text(
                text = if (nextRank != null) {
                  s.rankNextGoalFmt(StreakRankHelper.tierName(nextRank.level, s).substringBefore(" •"), (nextRank.minDays - state.streakDays).coerceAtLeast(1))
                } else {
                  s.rankMaxReached
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            LinearProgressIndicator(
              progress = { rankFrac },
              color = primaryColor,
              trackColor = MaterialTheme.colorScheme.surface,
              strokeCap = StrokeCap.Round,
              modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
            )
          }
        }
      }
      if (showRankDialog) {
        RankTiersDialog(
          streakDays = state.streakDays,
          accentColor = primaryColor,
          mood = catMood,
          streakFreezeEnabled = state.streakFreezeEnabled,
          freezesLeft = state.streakFreezesLeft,
          onDismiss = { showRankDialog = false }
        )
      }

      val activeRuleChips = buildList {
        if (state.isVacationMode) add(s.statusFrozen)
        if (state.pauseWhileCharging) add(s.pauseChargingTitle)
        if (state.dndOnSaverEnabled) add("DND")
        if (state.nightIdleEnabled) add(String.format(Locale.US, "%02d:00", state.nightIdleStartHour))
        if (state.breakWindowEnabled) add(String.format(Locale.US, "%02d–%02d", state.breakStartHour, state.breakEndHour))
        if (state.wifiRuleEnabled && state.wifiRules.isNotEmpty()) add("Wi-Fi (${state.wifiRules.size})")
        if (state.chargeGuardEnabled) add("%${state.chargeGuardPercent}")
      }
      if (activeRuleChips.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          activeRuleChips.forEach { chipLabel ->
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
              Text(
                text = chipLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (state.triggeredToday) {
          FilledTonalButton(
            onClick = { SaverPrefs.clearTriggeredToday(context); onSettingsChanged() },
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier.weight(1f)
          ) { Text(s.rearmButton, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
        } else if (isSnoozed) {
          FilledTonalButton(
            onClick = { SaverPrefs.clearSnooze(context); onSettingsChanged() },
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier.weight(1f)
          ) { Text(s.cancelSnoozeButton, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
        } else {
          val canSnooze = state.maxDailySnoozes == 0 || state.snoozesUsedToday < state.maxDailySnoozes
          OutlinedButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onRequireFocusUnlock {
                if (SaverPrefs.snoozeMinutes(context, state.snoozeStepMinutes)) {
                  onSettingsChanged()
                  onSnoozedWithUndo(state.snoozeStepMinutes)
                } else {
                  Toast.makeText(context, s.snoozeLimitReached, Toast.LENGTH_SHORT).show()
                }
              }
            },
            enabled = canSnooze,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier.weight(1f)
          ) {
            Text(
              if (canSnooze) s.snoozeBtnFmt(state.snoozeStepMinutes) else s.snoozeLimitReached,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        OutlinedButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onRequireFocusUnlock {
              SaverPrefs.addTodayBonusMinutes(context, 30, state.elapsedSeconds)
              onSettingsChanged()
            }
          },
          enabled = state.todayBonusMinutes < 120,
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
          Text(s.extendToday30Btn, maxLines = 1, softWrap = false)
        }
      }
    }
  }
  }

  // Daily Limit & Target Mode Card
  val limitCard: @Composable () -> Unit = {
  OutlinedCard(
    shape = RoundedCornerShape(22.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(
        text = if (state.weekendModeEnabled) s.weekdayLimitTitle else s.dailyLimitTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
      )
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
          30 to "30 ${s.minUnit}",
          60 to "1 ${s.hrFullUnit}",
          90 to "1.5 ${s.hrUnit}",
          120 to "2 ${s.hrFullUnit}"
        ).forEach { (mins, label) ->
          FilterChip(
            selected = state.targetMinutes == mins,
            onClick = {
              if (mins > state.targetMinutes) {
                onRequireFocusUnlock { SaverPrefs.setTargetMinutes(context, mins, state.elapsedSeconds); onSettingsChanged() }
              } else {
                SaverPrefs.setTargetMinutes(context, mins, state.elapsedSeconds); onSettingsChanged()
              }
            },
            label = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.weight(1f)
          )
        }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(s.selectedFmt(formatTargetLabel(state.targetMinutes, s)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(onClick = { SaverPrefs.setTargetMinutes(context, state.targetMinutes - 5, state.elapsedSeconds); onSettingsChanged() }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), shape = RoundedCornerShape(10.dp)) { Text("-5 ${s.minUnit}") }
          FilledTonalButton(onClick = { onRequireFocusUnlock { SaverPrefs.setTargetMinutes(context, state.targetMinutes + 5, state.elapsedSeconds); onSettingsChanged() } }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), shape = RoundedCornerShape(10.dp)) { Text("+5 ${s.minUnit}") }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      Text(s.modeOnLimitTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CompactChoiceChip(label = s.ultraModeChip, selected = state.saverMode == 0, onClick = { SaverPrefs.setSaverMode(context, 0); onSettingsChanged() }, modifier = Modifier.weight(1f))
        CompactChoiceChip(label = s.normalSaverChip, selected = state.saverMode == 1, onClick = { SaverPrefs.setSaverMode(context, 1); onSettingsChanged() }, modifier = Modifier.weight(1f))
        CompactChoiceChip(label = s.stagedModeChip, selected = state.saverMode == 2, onClick = { SaverPrefs.setSaverMode(context, 2); onSettingsChanged() }, modifier = Modifier.weight(1f))
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      var showSaveCustomProfile by remember { mutableStateOf(false) }
      Text(s.quickProfilesTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0 to s.profileNormal, 1 to s.profileFocus, 2 to s.profileTravel).forEach { (pid, plabel) ->
          OutlinedButton(
            onClick = {
              SaverPrefs.applyQuickProfile(context, pid, state.elapsedSeconds)
              onSettingsChanged()
              Toast.makeText(context, s.profileAppliedFmt(plabel), Toast.LENGTH_SHORT).show()
            },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier.weight(1f)
          ) { Text(plabel, maxLines = 1) }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        state.customProfiles.forEach { cp ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .clickable {
                  SaverPrefs.applyNamedCustomProfile(context, cp, state.elapsedSeconds)
                  onSettingsChanged()
                  Toast.makeText(context, s.profileAppliedFmt(cp.name), Toast.LENGTH_SHORT).show()
                }
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            ) {
              Text(
                cp.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Spacer(Modifier.width(4.dp))
              Text(
                "×",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier
                  .clip(CircleShape)
                  .clickable {
                    SaverPrefs.deleteCustomProfile(context, cp.name)
                    onSettingsChanged()
                  }
                  .padding(horizontal = 4.dp)
              )
            }
          }
        }
        OutlinedButton(
          onClick = { showSaveCustomProfile = true },
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) { Text(s.saveCustomProfileBtn, maxLines = 1) }
      }
      if (showSaveCustomProfile) {
        SaveCustomProfileDialog(
          initialName = "",
          onSave = { name ->
            SaverPrefs.saveNamedCustomProfile(context, name)
            showSaveCustomProfile = false
            onSettingsChanged()
          },
          onDismiss = { showSaveCustomProfile = false }
        )
      }
    }
  }
  }

  var selectedAppForDetail by remember { mutableStateOf<AppUsageItem?>(null) }
  val statsCard: @Composable () -> Unit = {
    UnifiedStatsCard(
      topApps = state.topAppsToday,
      weeklyHistory = state.weeklyHistory,
      weekDeltaPct = state.weekOverWeekDeltaPct,
      monthlyStats = state.monthlyStats,
      hourlyBlocks = state.hourlyBlocksToday,
      accentColor = primaryColor,
      onShowAllApps = onShowAllApps,
      onAppClick = { selectedAppForDetail = it },
      onExportCsv = onExportCsv
    )
  }
  val pomodoroCard: @Composable () -> Unit = {
    PomodoroFocusCard(
      pomodoroEndMs = state.pomodoroEndMs,
      autoSaverEnabled = state.pomodoroAutoSaverEnabled,
      accentColor = primaryColor,
      onToggleAutoSaver = { SaverPrefs.setPomodoroAutoSaverEnabled(context, it) },
      onStart = { mins -> MonitorScheduler.startPomodoro(context, mins) },
      onCancel = { MonitorScheduler.cancelPomodoro(context) }
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val isTabletWide = maxWidth >= 600.dp
    if (isTabletWide) {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
          Box(modifier = Modifier.weight(1f)) { heroCard() }
          Box(modifier = Modifier.weight(1f)) { limitCard() }
        }
        when {
          state.showHomeStatsCard && state.showHomePomodoroCard -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
              Box(modifier = Modifier.weight(1f)) { statsCard() }
              Box(modifier = Modifier.weight(1f)) { pomodoroCard() }
            }
          }
          state.showHomeStatsCard -> statsCard()
          state.showHomePomodoroCard -> pomodoroCard()
        }
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
        heroCard()
        limitCard()
        if (state.showHomeStatsCard) statsCard()
        if (state.showHomePomodoroCard) pomodoroCard()
      }
    }
  }

  selectedAppForDetail?.let { detailApp ->
    AppUsageDetailDialog(
      app = detailApp,
      totalTodaySeconds = state.elapsedSeconds,
      accentColor = primaryColor,
      onDismiss = { selectedAppForDetail = null }
    )
  }
}

@Composable
private fun ConditionsSection(
  state: TrackerUiState,
  onSettingsChanged: () -> Unit,
  onRequireFocusUnlock: (() -> Unit) -> Unit,
  onOpenExemptPicker: () -> Unit,
  onOpenAppLimits: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  var condQuery by remember { mutableStateOf("") }
  val q = condQuery.trim()
  val showBatteryCard = q.isEmpty() ||
    s.batteryAutoCardTitle.contains(q, ignoreCase = true) ||
    s.normalSaverBtn.contains(q, ignoreCase = true) ||
    s.ultraModeChip.contains(q, ignoreCase = true) ||
    s.chargeGuardSub.contains(q, ignoreCase = true) ||
    s.disableNormalOnChargeTitle.contains(q, ignoreCase = true)
  val showProtectionCard = q.isEmpty() ||
    s.condProtectionCardTitle.contains(q, ignoreCase = true) ||
    s.autoProtectionTitle.contains(q, ignoreCase = true) ||
    s.vacationModeTitle.contains(q, ignoreCase = true) ||
    s.dndOnSaverTitle.contains(q, ignoreCase = true) ||
    s.streakFreezeTitle.contains(q, ignoreCase = true)
  val showPauseCard = q.isEmpty() ||
    s.condPauseCardTitle.contains(q, ignoreCase = true) ||
    s.pauseChargingTitle.contains(q, ignoreCase = true) ||
    s.pauseCallNavTitle.contains(q, ignoreCase = true) ||
    s.pauseBtTitle.contains(q, ignoreCase = true) ||
    s.pauseMediaTitle.contains(q, ignoreCase = true) ||
    s.batteryThreshSub.contains(q, ignoreCase = true) ||
    s.tempThreshTitle.contains(q, ignoreCase = true)
  val showAppsContextCard = q.isEmpty() ||
    s.condAppsContextCardTitle.contains(q, ignoreCase = true) ||
    s.exemptAppsTitle.contains(q, ignoreCase = true) ||
    s.appLimitsTitle.contains(q, ignoreCase = true) ||
    s.groupLimitsTitle.contains(q, ignoreCase = true) ||
    s.wifiRulesTitle.contains(q, ignoreCase = true)
  val showTimeWindowsCard = q.isEmpty() ||
    s.condTimeWindowsCardTitle.contains(q, ignoreCase = true) ||
    s.nightIdleTitle.contains(q, ignoreCase = true) ||
    s.breakWindowTitle.contains(q, ignoreCase = true)

  var expandedCondList by rememberSaveable { mutableStateOf(listOf(0, 1)) }
  val expandedCond = expandedCondList.toSet()
  fun toggleCond(idx: Int) {
    expandedCondList = if (expandedCond.contains(idx)) expandedCondList - idx else expandedCondList + idx
  }
  val wifiPermLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      SaverPrefs.setWifiRuleEnabled(context, true)
      onSettingsChanged()
    } else {
      Toast.makeText(context, s.wifiLocationPermToast, Toast.LENGTH_LONG).show()
    }
  }

  OutlinedTextField(
    value = condQuery,
    onValueChange = { condQuery = it },
    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
    placeholder = { Text(s.searchSettingsHint) },
    singleLine = true,
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth()
  )

  if (showBatteryCard) {
  val battActive = listOf(state.lowBatteryNormalEnabled, state.lowBatteryUltraEnabled, state.autoDisableNormalOnCharge, state.chargeGuardEnabled).count { it }
  ExpandableCategoryCard(
    title = s.batteryAutoCardTitle,
    icon = Icons.Rounded.CheckCircle,
    badgeText = if (battActive > 0) "$battActive" else null,
    expanded = q.isNotEmpty() || expandedCond.contains(0),
    onToggle = { toggleCond(0) }
  ) {
      SettingToggleRow(s.normalBelowTitle(state.lowBatteryNormalPercent), s.normalBelowSub, state.lowBatteryNormalEnabled) {
        SaverPrefs.setLowBatteryNormalEnabled(context, it); onSettingsChanged()
      }
      if (state.lowBatteryNormalEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(15, 20, 25, 30).forEach { pct ->
            FilterChip(selected = state.lowBatteryNormalPercent == pct, onClick = { SaverPrefs.setLowBatteryNormalPercent(context, pct); onSettingsChanged() }, label = { Text("%$pct") }, modifier = Modifier.weight(1f))
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.ultraBelowTitle(state.lowBatteryUltraPercent), s.ultraBelowSub, state.lowBatteryUltraEnabled) {
        SaverPrefs.setLowBatteryUltraEnabled(context, it); onSettingsChanged()
      }
      if (state.lowBatteryUltraEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(5, 10, 15, 20).forEach { pct ->
            FilterChip(selected = state.lowBatteryUltraPercent == pct, onClick = { SaverPrefs.setLowBatteryUltraPercent(context, pct); onSettingsChanged() }, label = { Text("%$pct") }, modifier = Modifier.weight(1f))
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.disableNormalOnChargeTitle, s.disableNormalOnChargeSub, state.autoDisableNormalOnCharge) {
        SaverPrefs.setAutoDisableNormalOnCharge(context, it); onSettingsChanged()
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.chargeGuardTitleFmt(state.chargeGuardPercent), s.chargeGuardSub, state.chargeGuardEnabled) {
        SaverPrefs.setChargeGuardEnabled(context, it); onSettingsChanged()
      }
      if (state.chargeGuardEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(80, 85, 90).forEach { pct ->
            FilterChip(
              selected = state.chargeGuardPercent == pct,
              onClick = { SaverPrefs.setChargeGuardPercent(context, pct); onSettingsChanged() },
              label = { Text("%$pct") },
              modifier = Modifier.weight(1f)
            )
          }
        }
      }
  }
  }

  if (showProtectionCard) {
  val protActive = listOf(state.isAutoMonitorEnabled, state.isVacationMode, state.dndOnSaverEnabled, state.streakFreezeEnabled).count { it }
  ExpandableCategoryCard(
    title = s.condProtectionCardTitle,
    icon = Icons.Rounded.CheckCircle,
    badgeText = "$protActive",
    expanded = q.isNotEmpty() || expandedCond.contains(1),
    onToggle = { toggleCond(1) }
  ) {

      SettingToggleRow(s.autoProtectionTitle, s.autoProtectionSub, state.isAutoMonitorEnabled) { enabled ->
        if (!enabled) {
          onRequireFocusUnlock { SaverPrefs.setAutoMonitorEnabled(context, false); onSettingsChanged() }
        } else {
          SaverPrefs.setAutoMonitorEnabled(context, true); onSettingsChanged()
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.vacationModeTitle, s.vacationModeSub, state.isVacationMode) {
        SaverPrefs.setVacationMode(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.dndOnSaverTitle, s.dndOnSaverSub, state.dndOnSaverEnabled) { enabled ->
        if (enabled && !UltraSaverAccessibilityService.hasDndAccess(context)) {
          Toast.makeText(context, s.dndPermToast, Toast.LENGTH_LONG).show()
          UltraSaverAccessibilityService.openDndSettings(context)
        } else {
          SaverPrefs.setDndOnSaverEnabled(context, enabled)
          onSettingsChanged()
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(
        s.streakFreezeTitle,
        "${s.streakFreezeSub}\n${s.streakFreezeLeftFmt(state.streakFreezesLeft)}",
        state.streakFreezeEnabled
      ) {
        SaverPrefs.setStreakFreezeEnabled(context, it); onSettingsChanged()
      }
  }
  }

  if (showPauseCard) {
  val pauseActive = listOf(state.pauseWhileCharging, state.pauseInCallOrNav, state.pauseOnBluetoothAudio, state.pauseOnMediaPlayback, state.batteryThresholdEnabled, state.tempThresholdEnabled).count { it }
  ExpandableCategoryCard(
    title = s.condPauseCardTitle,
    icon = Icons.Rounded.Notifications,
    badgeText = if (pauseActive > 0) "$pauseActive" else null,
    expanded = q.isNotEmpty() || expandedCond.contains(2),
    onToggle = { toggleCond(2) }
  ) {

      SettingToggleRow(s.pauseChargingTitle, s.pauseChargingSub, state.pauseWhileCharging) {
        SaverPrefs.setPauseWhileCharging(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.pauseCallNavTitle, s.pauseCallNavSub, state.pauseInCallOrNav) {
        SaverPrefs.setPauseInCallOrNav(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.pauseMediaTitle, s.pauseMediaSub, state.pauseOnMediaPlayback) {
        SaverPrefs.setPauseOnMediaPlayback(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      var showBtPicker by remember { mutableStateOf(false) }
      SettingToggleRow(s.pauseBtTitle, s.pauseBtSub, state.pauseOnBluetoothAudio) {
        SaverPrefs.setPauseOnBluetoothAudio(context, it); onSettingsChanged()
      }
      if (state.pauseOnBluetoothAudio) {
        Row(
          modifier = Modifier.fillMaxWidth().clickable { showBtPicker = true },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(s.btSpecificTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
              if (state.btAllowedDevices.isEmpty()) s.btAllDevices else s.btSelectedFmt(state.btAllowedDevices.size),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          FilledTonalButton(onClick = { showBtPicker = true }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            Text(s.choose)
          }
        }
      }
      if (showBtPicker) {
        BtDevicePickerDialog(
          selectedDevices = state.btAllowedDevices,
          onSave = { selected ->
            SaverPrefs.setBtAllowedDevices(context, selected)
            showBtPicker = false
            onSettingsChanged()
          },
          onDismiss = { showBtPicker = false }
        )
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.batteryThreshTitle(state.batteryThresholdPercent), s.batteryThreshSub, state.batteryThresholdEnabled) {
        SaverPrefs.setBatteryThresholdEnabled(context, it); onSettingsChanged()
      }
      if (state.batteryThresholdEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(20, 30, 40, 50).forEach { pct ->
            FilterChip(selected = state.batteryThresholdPercent == pct, onClick = { SaverPrefs.setBatteryThresholdPercent(context, pct); onSettingsChanged() }, label = { Text("%$pct") }, modifier = Modifier.weight(1f))
          }
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.tempThreshTitle, s.tempThreshSub, state.tempThresholdEnabled) {
        SaverPrefs.setTempThresholdEnabled(context, it); onSettingsChanged()
      }
  }
  }

  if (showAppsContextCard) {
  val appsCtxCount = state.exemptApps.size + state.appLimits.size + state.appGroupLimits.size + state.wifiRules.size
  ExpandableCategoryCard(
    title = s.condAppsContextCardTitle,
    icon = Icons.Rounded.Build,
    badgeText = if (appsCtxCount > 0) "$appsCtxCount" else null,
    expanded = q.isNotEmpty() || expandedCond.contains(3),
    onToggle = { toggleCond(3) }
  ) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable { onOpenExemptPicker() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(s.exemptAppsTitle, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
          Text(
            if (state.exemptApps.isEmpty()) s.noExemptApps else s.exemptAppsCountFmt(state.exemptApps.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        FilledTonalButton(onClick = onOpenExemptPicker, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
          Text(s.choose)
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      Row(
        modifier = Modifier.fillMaxWidth().clickable { onOpenAppLimits() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(s.appLimitsTitle, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
          Text(
            if (state.appLimits.isEmpty()) s.appLimitsSubEmpty else s.appLimitsSubCountFmt(state.appLimits.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        FilledTonalButton(onClick = onOpenAppLimits, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
          Text(s.choose)
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      var showGroupLimitsDialog by remember { mutableStateOf(false) }
      Row(
        modifier = Modifier.fillMaxWidth().clickable { showGroupLimitsDialog = true },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(s.groupLimitsTitle, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
          Text(
            if (state.appGroupLimits.isEmpty()) s.groupLimitsSub else s.groupLimitsCountFmt(state.appGroupLimits.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        FilledTonalButton(onClick = { showGroupLimitsDialog = true }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
          Text(s.choose)
        }
      }
      if (showGroupLimitsDialog) {
        AppGroupLimitsDialog(
          groups = state.appGroupLimits,
          onSaveGroups = { updated ->
            SaverPrefs.setAppGroupLimits(context, updated)
            onSettingsChanged()
          },
          onDismiss = { showGroupLimitsDialog = false }
        )
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      var showWifiRulesDialog by remember { mutableStateOf(false) }
      SettingToggleRow(s.wifiRulesTitle, s.wifiRulesSub, state.wifiRuleEnabled) { enabled ->
        if (enabled && !SmartConditions.hasWifiLocationPermission(context)) {
          wifiPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
          SaverPrefs.setWifiRuleEnabled(context, enabled)
          onSettingsChanged()
        }
      }
      if (state.wifiRuleEnabled) {
        Row(
          modifier = Modifier.fillMaxWidth().clickable { showWifiRulesDialog = true },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(s.wifiRulesCountFmt(state.wifiRules.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          FilledTonalButton(onClick = { showWifiRulesDialog = true }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            Text(s.choose)
          }
        }
      }
      if (showWifiRulesDialog) {
        WifiRulesDialog(
          rules = state.wifiRules,
          customProfiles = state.customProfiles,
          onSaveRules = { updated ->
            SaverPrefs.setWifiRules(context, updated)
            onSettingsChanged()
          },
          onDismiss = { showWifiRulesDialog = false }
        )
      }
  }
  }

  if (showTimeWindowsCard) {
  val twActive = listOf(state.nightIdleEnabled, state.breakWindowEnabled).count { it }
  ExpandableCategoryCard(
    title = s.condTimeWindowsCardTitle,
    icon = Icons.Rounded.DateRange,
    badgeText = if (twActive > 0) "$twActive" else null,
    expanded = q.isNotEmpty() || expandedCond.contains(4),
    onToggle = { toggleCond(4) }
  ) {

      SettingToggleRow(
        s.nightIdleTitle,
        s.nightIdleSubFmt(state.nightIdleStartHour, state.nightIdleDelayMinutes),
        state.nightIdleEnabled
      ) {
        SaverPrefs.setNightIdleEnabled(context, it); onSettingsChanged()
      }
      if (state.nightIdleEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(22, 23).forEach { hr ->
            CompactChoiceChip(
              label = String.format(Locale.US, "%02d:00", hr),
              selected = state.nightIdleStartHour == hr,
              onClick = { SaverPrefs.setNightIdleStartHour(context, hr); onSettingsChanged() },
              modifier = Modifier.weight(1f)
            )
          }
          listOf(15, 20, 30).forEach { dm ->
            CompactChoiceChip(
              label = "$dm ${s.minUnit}",
              selected = state.nightIdleDelayMinutes == dm,
              onClick = { SaverPrefs.setNightIdleDelayMinutes(context, dm); onSettingsChanged() },
              modifier = Modifier.weight(1f)
            )
          }
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(
        s.breakWindowTitle,
        s.breakWindowSubFmt(state.breakStartHour, state.breakEndHour),
        state.breakWindowEnabled
      ) {
        SaverPrefs.setBreakWindowEnabled(context, it); onSettingsChanged()
      }
      if (state.breakWindowEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          HourStepper(s.startLabel, state.breakStartHour, { SaverPrefs.setBreakStartHour(context, state.breakStartHour - 1); onSettingsChanged() }, { SaverPrefs.setBreakStartHour(context, state.breakStartHour + 1); onSettingsChanged() }, Modifier.weight(1f))
          HourStepper(s.endLabel, state.breakEndHour, { SaverPrefs.setBreakEndHour(context, state.breakEndHour - 1); onSettingsChanged() }, { SaverPrefs.setBreakEndHour(context, state.breakEndHour + 1); onSettingsChanged() }, Modifier.weight(1f))
        }
      }
  }
  }
}

@Composable
private fun SettingsSection(
  state: TrackerUiState,
  onSettingsChanged: () -> Unit,
  isCheckingUpdate: Boolean,
  onCheckUpdate: () -> Unit,
  onExportJson: () -> Unit,
  onImportJson: () -> Unit,
  onOpenHealth: () -> Unit,
  onOpenLogs: () -> Unit,
  onOpenFeedback: () -> Unit,
  onOpenGuide: () -> Unit,
  onOpenWhatsNew: () -> Unit,
  onOpenPrivacy: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  var settingsQuery by remember { mutableStateOf("") }
  val sq = settingsQuery.trim()
  val showScheduleCard = sq.isEmpty() ||
    s.scheduleResetTitle.contains(sq, ignoreCase = true) ||
    s.autoReturnTitle.contains(sq, ignoreCase = true) ||
    s.rolloverTitle.contains(sq, ignoreCase = true) ||
    s.weekendLimitTitle.contains(sq, ignoreCase = true) ||
    s.activeWindowTitle.contains(sq, ignoreCase = true) ||
    s.eveningSummaryTitle.contains(sq, ignoreCase = true)
  val showAlertsCard = sq.isEmpty() ||
    s.alertsSnoozeTitle.contains(sq, ignoreCase = true) ||
    s.countdownDurationTitle.contains(sq, ignoreCase = true) ||
    s.customCountdownMsgTitle.contains(sq, ignoreCase = true) ||
    s.focusLockTitle.contains(sq, ignoreCase = true)
  val showAppearanceCard = sq.isEmpty() ||
    s.appearanceTitle.contains(sq, ignoreCase = true) ||
    s.languageTitle.contains(sq, ignoreCase = true) ||
    s.amoledTitle.contains(sq, ignoreCase = true) ||
    s.accentColorTitle.contains(sq, ignoreCase = true) ||
    s.widgetThemeTitle.contains(sq, ignoreCase = true) ||
    s.miniWidgetEtaTitle.contains(sq, ignoreCase = true)
  val showBackupCard = sq.isEmpty() ||
    s.settingsBackupCardTitle.contains(sq, ignoreCase = true) ||
    s.backupBtn.contains(sq, ignoreCase = true) ||
    s.restoreBtn.contains(sq, ignoreCase = true) ||
    s.autoBackupTitle.contains(sq, ignoreCase = true) ||
    s.autoUpdateTitle.contains(sq, ignoreCase = true)
  val showHelpCard = sq.isEmpty() ||
    s.settingsHelpCardTitle.contains(sq, ignoreCase = true) ||
    s.autostartBtn.contains(sq, ignoreCase = true) ||
    s.batterySettingsBtn.contains(sq, ignoreCase = true) ||
    s.appHealthBtn.contains(sq, ignoreCase = true) ||
    s.logsBtn.contains(sq, ignoreCase = true) ||
    s.simulatorBtn.contains(sq, ignoreCase = true) ||
    s.feedbackBtn.contains(sq, ignoreCase = true) ||
    s.guideNotesBtn.contains(sq, ignoreCase = true) ||
    s.whatsNewBtn.contains(sq, ignoreCase = true)

  var expandedSettingsList by rememberSaveable { mutableStateOf(listOf(0, 2)) }
  val expandedSettings = expandedSettingsList.toSet()
  fun toggleSettingCard(idx: Int) {
    expandedSettingsList = if (expandedSettings.contains(idx)) expandedSettingsList - idx else expandedSettingsList + idx
  }
  val autoBackupScope = rememberCoroutineScope()
  val autoBackupFolderLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocumentTree()
  ) { uri ->
    if (uri != null) {
      try {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
      } catch (_: Exception) {
      }
      SaverPrefs.setAutoBackupTreeUri(context, uri.toString())
      SaverPrefs.setAutoBackupEnabled(context, true)
      onSettingsChanged()
    }
  }

  OutlinedTextField(
    value = settingsQuery,
    onValueChange = { settingsQuery = it },
    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
    placeholder = { Text(s.searchSettingsHint) },
    singleLine = true,
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth()
  )

  // Schedule & Reset Card
  if (showScheduleCard) {
  ExpandableCategoryCard(
    title = s.scheduleResetTitle,
    icon = Icons.Rounded.DateRange,
    expanded = sq.isNotEmpty() || expandedSettings.contains(0),
    onToggle = { toggleSettingCard(0) }
  ) {

      SettingToggleRow(s.autoReturnTitle, s.autoReturnSubFmt(state.resetHour), state.isAutoDisableAtMidnight) {
        SaverPrefs.setAutoDisableAtMidnight(context, it)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0, 2, 4, 6).forEach { hr ->
          CompactChoiceChip(
            label = String.format(Locale.US, "%02d:00", hr),
            selected = state.resetHour == hr,
            onClick = { SaverPrefs.setResetHour(context, hr); onSettingsChanged() },
            modifier = Modifier.weight(1f)
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.rolloverTitle, s.rolloverSub, state.rolloverEnabled) {
        SaverPrefs.setRolloverEnabled(context, it); onSettingsChanged()
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.weekendLimitTitle, s.weekendLimitSubFmt(formatTargetLabel(state.weekendTargetMinutes, s)), state.weekendModeEnabled) {
        SaverPrefs.setWeekendModeEnabled(context, it, state.elapsedSeconds); onSettingsChanged()
      }
      if (state.weekendModeEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(s.weekendLabelFmt(formatTargetLabel(state.weekendTargetMinutes, s)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { SaverPrefs.setWeekendTargetMinutes(context, state.weekendTargetMinutes - 15, state.elapsedSeconds); onSettingsChanged() }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), shape = RoundedCornerShape(10.dp)) { Text("-15 ${s.minUnit}") }
            FilledTonalButton(onClick = { SaverPrefs.setWeekendTargetMinutes(context, state.weekendTargetMinutes + 15, state.elapsedSeconds); onSettingsChanged() }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), shape = RoundedCornerShape(10.dp)) { Text("+15 ${s.minUnit}") }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(s.activeWindowTitle, s.activeWindowSubFmt(state.scheduleStartHour, state.scheduleEndHour), state.scheduleEnabled) {
        SaverPrefs.setScheduleEnabled(context, it); onSettingsChanged()
      }
      if (state.scheduleEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          HourStepper(s.startLabel, state.scheduleStartHour, { SaverPrefs.setScheduleStartHour(context, state.scheduleStartHour - 1); onSettingsChanged() }, { SaverPrefs.setScheduleStartHour(context, state.scheduleStartHour + 1); onSettingsChanged() }, Modifier.weight(1f))
          HourStepper(s.endLabel, state.scheduleEndHour, { SaverPrefs.setScheduleEndHour(context, state.scheduleEndHour - 1); onSettingsChanged() }, { SaverPrefs.setScheduleEndHour(context, state.scheduleEndHour + 1); onSettingsChanged() }, Modifier.weight(1f))
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow(
        s.eveningSummaryTitle,
        s.eveningSummarySubFmt(state.eveningSummaryHour),
        state.eveningSummaryEnabled
      ) {
        SaverPrefs.setEveningSummaryEnabled(context, it); onSettingsChanged()
      }
      if (state.eveningSummaryEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(20, 21, 22).forEach { hr ->
            CompactChoiceChip(
              label = String.format(Locale.US, "%02d:30", hr),
              selected = state.eveningSummaryHour == hr,
              onClick = { SaverPrefs.setEveningSummaryHour(context, hr); onSettingsChanged() },
              modifier = Modifier.weight(1f)
            )
          }
        }
      }
  }
  }

  // Countdown & Alerts Card
  if (showAlertsCard) {
  ExpandableCategoryCard(
    title = s.alertsSnoozeTitle,
    icon = Icons.Rounded.Notifications,
    expanded = sq.isNotEmpty() || expandedSettings.contains(1),
    onToggle = { toggleSettingCard(1) }
  ) {

      Text(s.countdownDurationTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(5, 10, 30).forEach { sec ->
          FilterChip(selected = state.countdownSeconds == sec, onClick = { SaverPrefs.setCountdownSeconds(context, sec) }, label = { Text("$sec ${s.secUnit}") }, modifier = Modifier.weight(1f))
        }
      }
      var customMsgDraft by remember { mutableStateOf(state.customCountdownMessage) }
      LaunchedEffect(state.customCountdownMessage) {
        if (customMsgDraft.trim() != state.customCountdownMessage) {
          customMsgDraft = state.customCountdownMessage
        }
      }
      Text(s.customCountdownMsgTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      OutlinedTextField(
        value = customMsgDraft,
        onValueChange = {
          if (it.length <= 80) {
            customMsgDraft = it
            SaverPrefs.setCustomCountdownMessage(context, it)
          }
        },
        placeholder = { Text(s.customCountdownMsgHint) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )

      Text(s.snoozeDurationTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(5, 15, 30).forEach { min ->
          FilterChip(selected = state.snoozeStepMinutes == min, onClick = { SaverPrefs.setSnoozeStepMinutes(context, min) }, label = { Text("$min ${s.minUnit}") }, modifier = Modifier.weight(1f))
        }
      }

      Text(s.maxSnoozesTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to s.unlimited, 2 to s.maxNFmt(2), 3 to s.maxNFmt(3)).forEach { (lim, lbl) ->
          FilterChip(selected = state.maxDailySnoozes == lim, onClick = { SaverPrefs.setMaxDailySnoozes(context, lim); onSettingsChanged() }, label = { Text(lbl) }, modifier = Modifier.weight(1f))
        }
      }

      SettingToggleRow(s.milestoneAlertsTitle, s.milestoneAlertsSub, state.milestoneAlertsEnabled) { SaverPrefs.setMilestoneAlertsEnabled(context, it) }
      SettingToggleRow(s.weeklySummaryTitle, s.weeklySummarySub, state.weeklySummaryEnabled) { SaverPrefs.setWeeklySummaryEnabled(context, it) }
      SettingToggleRow(s.vibrateTitle, s.vibrateSub, state.countdownVibrateEnabled) { SaverPrefs.setCountdownVibrateEnabled(context, it) }
      SettingToggleRow(s.soundTitle, s.soundSub, state.countdownSoundEnabled) { SaverPrefs.setCountdownSoundEnabled(context, it) }
      SettingToggleRow(s.holdToSnoozeTitle, s.holdToSnoozeSub, state.holdToSnooze) { SaverPrefs.setHoldToSnooze(context, it) }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      Text(s.focusLockTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CompactChoiceChip(label = s.focusLockOff, selected = state.focusLockMode == 0, onClick = { SaverPrefs.setFocusLockMode(context, 0) }, modifier = Modifier.weight(1f))
        CompactChoiceChip(label = s.focusLockMath, selected = state.focusLockMode == 1, onClick = { SaverPrefs.setFocusLockMode(context, 1) }, modifier = Modifier.weight(1f))
        CompactChoiceChip(label = s.focusLockPin, selected = state.focusLockMode == 2, onClick = { SaverPrefs.setFocusLockMode(context, 2) }, modifier = Modifier.weight(1f))
      }
      if (state.focusLockMode == 2) {
        var pinDraft by remember(state.focusLockPin) { mutableStateOf(state.focusLockPin) }
        OutlinedTextField(
          value = pinDraft,
          onValueChange = {
            val digits = it.filter { ch -> ch.isDigit() }.take(4)
            pinDraft = digits
            if (digits.length == 4) SaverPrefs.setFocusLockPin(context, digits)
          },
          label = { Text(s.focusPinHint) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
  }
  }

  // Appearance Card
  if (showAppearanceCard) {
  ExpandableCategoryCard(
    title = s.appearanceTitle,
    icon = Icons.Rounded.Settings,
    expanded = sq.isNotEmpty() || expandedSettings.contains(2),
    onToggle = { toggleSettingCard(2) }
  ) {

      var showLanguageDialog by remember { mutableStateOf(false) }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .clickable { showLanguageDialog = true }
          .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(s.languageTitle, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
          Text(
            text = AppStrings.languageDisplayName(state.appLanguage, s.langSystem),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        FilledTonalButton(
          onClick = { showLanguageDialog = true },
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        ) {
          Text(s.choose)
        }
      }
      if (showLanguageDialog) {
        LanguagePickerDialog(
          selectedLanguage = state.appLanguage,
          onSelect = { lang ->
            SaverPrefs.setAppLanguage(context, lang)
            UsageStatsHelper.invalidateCaches()
            onSettingsChanged()
          },
          onDismiss = { showLanguageDialog = false }
        )
      }

      Text(s.themeModeTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to s.themeSystem, 1 to s.themeLight, 2 to s.themeDark).forEach { (mode, lbl) ->
          FilterChip(selected = state.themeMode == mode, onClick = { SaverPrefs.setThemeMode(context, mode) }, label = { Text(lbl) }, modifier = Modifier.weight(1f))
        }
      }

      SettingToggleRow(s.amoledTitle, s.amoledSub, state.amoledDarkMode) { SaverPrefs.setAmoledDarkMode(context, it) }
      SettingToggleRow(s.circularGaugeTitle, s.circularGaugeSub, state.useCircularGauge) { SaverPrefs.setCircularGauge(context, it) }

      Text(s.accentColorTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        val accentList = buildList {
          add(0 to s.accentEmerald)
          add(1 to s.accentBlue)
          add(2 to s.accentPurple)
          add(3 to s.accentOrange)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(4 to s.accentDynamicLabel)
        }
        accentList.forEach { (idx, name) ->
          FilterChip(selected = state.accentColorIndex == idx, onClick = { SaverPrefs.setAccentColorIndex(context, idx) }, label = { Text(name, maxLines = 1) })
        }
      }

      Text(s.widgetThemeTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0 to s.widgetEmerald, 1 to s.widgetAmoled, 2 to s.widgetGlass).forEach { (wt, label) ->
          CompactChoiceChip(
            label = label,
            selected = state.widgetTheme == wt,
            onClick = {
              SaverPrefs.setWidgetTheme(context, wt)
              BackgroundWork.run {
                UltraSaverWidgetProvider.updateAll(context.applicationContext, knownTodaySeconds = state.elapsedSeconds)
              }
            },
            modifier = Modifier.weight(1f)
          )
        }
      }
      SettingToggleRow(s.miniWidgetEtaTitle, s.miniWidgetEtaSub, state.miniWidgetShowEta) {
        SaverPrefs.setMiniWidgetShowEta(context, it)
        BackgroundWork.run {
          MiniSaverWidgetProvider.updateAll(context.applicationContext, knownTodaySeconds = state.elapsedSeconds)
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      Text(s.homeCardsTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      SettingToggleRow(s.showStatsCardTitle, s.showStatsCardSub, state.showHomeStatsCard) {
        SaverPrefs.setShowHomeStatsCard(context, it)
      }
      SettingToggleRow(s.showPomodoroCardTitle, s.showPomodoroCardSub, state.showHomePomodoroCard) {
        SaverPrefs.setShowHomePomodoroCard(context, it)
      }
  }
  }

  // Backup & Updates Card
  if (showBackupCard) {
  ExpandableCategoryCard(
    title = s.settingsBackupCardTitle,
    icon = Icons.Rounded.Refresh,
    expanded = sq.isNotEmpty() || expandedSettings.contains(3),
    onToggle = { toggleSettingCard(3) }
  ) {

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onExportJson, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text(s.backupBtn) }
        OutlinedButton(onClick = onImportJson, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text(s.restoreBtn) }
      }
      SettingToggleRow(s.autoBackupTitle, s.autoBackupSub, state.autoBackupEnabled) { enabled ->
        if (enabled && state.autoBackupTreeUri.isNullOrBlank()) {
          autoBackupFolderLauncher.launch(null)
        } else {
          SaverPrefs.setAutoBackupEnabled(context, enabled)
          onSettingsChanged()
        }
      }
      if (state.autoBackupEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { autoBackupFolderLauncher.launch(null) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
          ) { Text(s.autoBackupChooseFolder, maxLines = 1) }
          FilledTonalButton(
            onClick = {
              val tree = state.autoBackupTreeUri ?: return@FilledTonalButton
              autoBackupScope.launch(Dispatchers.IO) {
                val ok = BackupHelper.runAutoBackupToTree(context.applicationContext, tree)
                withContext(Dispatchers.Main) {
                  Toast.makeText(context, if (ok) s.autoBackupDoneToast else s.autoBackupFailToast, Toast.LENGTH_SHORT).show()
                }
              }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
          ) { Text(s.autoBackupNowBtn, maxLines = 1) }
        }
      }
      if (!UpdateChecker.isPlayBuild) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        SettingToggleRow(
          s.autoUpdateTitle,
          s.autoUpdateSub,
          state.autoUpdateCheckEnabled
        ) {
          SaverPrefs.setAutoUpdateCheckEnabled(context, it)
        }
        OutlinedButton(
          onClick = onCheckUpdate,
          enabled = !isCheckingUpdate,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            if (isCheckingUpdate) s.checkingUpdate
            else s.checkUpdateFmt(UpdateChecker.currentVersionName(context))
          )
        }
      }
  }
  }

  // System, Diagnostics & Help Card
  if (showHelpCard) {
  ExpandableCategoryCard(
    title = s.settingsHelpCardTitle,
    icon = Icons.Rounded.Info,
    expanded = sq.isNotEmpty() || expandedSettings.contains(4),
    onToggle = { toggleSettingCard(4) }
  ) {
      Text(
        s.deviceProfileFmt(OemBatterySaver.oemDisplayName(), OemBatterySaver.ultraFeatureLabel(english = s.isEnglish)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { OemBatterySaver.openBackgroundSettings(context) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text(s.autostartBtn) }
        FilledTonalButton(onClick = { openAppBatterySettings(context) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text(s.batterySettingsBtn) }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onOpenHealth, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text(s.appHealthBtn) }
        OutlinedButton(onClick = onOpenLogs, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text(s.logsBtn) }
      }
      var showSimulator by remember { mutableStateOf(false) }
      OutlinedButton(onClick = { showSimulator = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(s.simulatorBtn)
      }
      if (showSimulator) {
        ConditionSimulatorDialog(state = state, onDismiss = { showSimulator = false })
      }
      Text(s.quickTestTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = {
            val currentlyOn = UltraSaverAccessibilityService.isNormalBatterySaverActive(context)
            val ok = UltraSaverAccessibilityService.setNormalBatterySaver(context, !currentlyOn)
            Toast.makeText(
              context,
              if (ok) (if (!currentlyOn) s.normalSaverOnToast else s.normalSaverOffToast)
              else s.openingBatteryScreenToast,
              Toast.LENGTH_SHORT
            ).show()
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f)
        ) { Text(s.normalSaverBtn, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        OutlinedButton(
          onClick = { UltraSaverAccessibilityService.triggerUltraBatterySaver(context) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f)
        ) { Text(s.tryUltraBtn, maxLines = 1, overflow = TextOverflow.Ellipsis) }
      }
      OutlinedButton(onClick = onOpenPrivacy, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(s.privacyInfoBtn)
      }
      FilledTonalButton(onClick = onOpenFeedback, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(s.feedbackBtn)
      }
      Row(modifier = Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onOpenGuide) { Text(s.guideNotesBtn) }
        TextButton(onClick = onOpenWhatsNew) { Text(s.whatsNewBtn) }
      }
  }
  }
}

@Composable
private fun ExpandableCategoryCard(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  badgeText: String? = null,
  expanded: Boolean,
  onToggle: () -> Unit,
  content: @Composable ColumnScope.() -> Unit
) {
  OutlinedCard(
    shape = RoundedCornerShape(22.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .animateContentSize(animationSpec = tween(220))
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .clickable { onToggle() }
          .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
          Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (!badgeText.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            ) {
              Text(
                badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
              )
            }
          }
          Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
      if (expanded) {
        content()
      }
    }
  }
}

@Composable
internal fun CompactChoiceChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier = modifier
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp)
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun MiniStatChip(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
private fun UnifiedStatsCard(
  topApps: List<AppUsageItem>,
  weeklyHistory: List<DailyUsageEntry>,
  weekDeltaPct: Int?,
  monthlyStats: MonthlyStats?,
  hourlyBlocks: List<Int>,
  accentColor: Color,
  onShowAllApps: () -> Unit,
  onAppClick: (AppUsageItem) -> Unit,
  onExportCsv: () -> Unit
) {
  val s = LocalAppStrings.current
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }

  OutlinedCard(
    shape = RoundedCornerShape(22.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(s.statsCardTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (selectedTab == 0 && topApps.isNotEmpty()) {
          Text(
            s.seeAll,
            style = MaterialTheme.typography.labelLarge,
            color = accentColor,
            modifier = Modifier.clickable { onShowAllApps() }
          )
        }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
          0 to s.statsTabToday,
          1 to s.statsTab7Days,
          2 to s.statsTab30Days,
          3 to s.statsTabHourly
        ).forEach { (idx, lbl) ->
          CompactChoiceChip(
            label = lbl,
            selected = selectedTab == idx,
            onClick = { selectedTab = idx },
            modifier = Modifier.weight(1f)
          )
        }
      }

      when (selectedTab) {
        0 -> {
          if (topApps.isEmpty()) {
            Text(s.notEnoughDataToday, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            TopAppsContent(apps = topApps, accentColor = accentColor, onAppClick = onAppClick)
          }
        }
        1 -> {
          if (weeklyHistory.isEmpty()) {
            Text(s.notEnoughDataToday, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            WeeklyHistoryContent(
              entries = weeklyHistory,
              topApps = topApps,
              weekDeltaPct = weekDeltaPct,
              accentColor = accentColor,
              onExportCsv = onExportCsv
            )
          }
        }
        2 -> {
          if (monthlyStats == null) {
            Text(s.notEnoughDataToday, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            MonthlySummaryContent(stats = monthlyStats)
          }
        }
        else -> {
          if (hourlyBlocks.none { it > 0 }) {
            Text(s.notEnoughDataToday, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            HourlyUsageContent(blocksMinutes = hourlyBlocks, accentColor = accentColor)
          }
        }
      }
    }
  }
}

@Composable
private fun TopAppsContent(
  apps: List<AppUsageItem>,
  accentColor: Color,
  onAppClick: (AppUsageItem) -> Unit = {}
) {
  val s = LocalAppStrings.current
  val maxSec = (apps.firstOrNull()?.seconds ?: 60L).coerceAtLeast(1L)
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    apps.forEach { app ->
      Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onAppClick(app) }.padding(vertical = 2.dp)
      ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
          Row(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIconImage(packageName = app.packageName, modifier = Modifier.size(22.dp))
            Text(app.appName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          Text(formatFriendlyDuration(app.seconds, s), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
          progress = { (app.seconds.toFloat() / maxSec.toFloat()).coerceIn(0.04f, 1f) },
          color = accentColor,
          trackColor = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
        )
      }
    }
  }
}

@Composable
private fun PomodoroFocusCard(
  pomodoroEndMs: Long,
  autoSaverEnabled: Boolean,
  accentColor: Color,
  onToggleAutoSaver: (Boolean) -> Unit,
  onStart: (Int) -> Unit,
  onCancel: () -> Unit
) {
  val s = LocalAppStrings.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val isRunning = pomodoroEndMs > nowMs
  LaunchedEffect(pomodoroEndMs, lifecycleOwner) {
    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
      while (pomodoroEndMs > System.currentTimeMillis()) {
        nowMs = System.currentTimeMillis()
        delay(1000L)
      }
      nowMs = System.currentTimeMillis()
    }
  }
  val remSec = ((pomodoroEndMs - nowMs) / 1000L).coerceAtLeast(0L)
  val remText = String.format(Locale.US, "%02d:%02d", remSec / 60L, remSec % 60L)

  OutlinedCard(
    shape = RoundedCornerShape(22.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = if (isRunning) s.pomodoroRunningFmt(remText) else s.pomodoroTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (isRunning) accentColor else MaterialTheme.colorScheme.onSurface
      )
      if (isRunning) {
        OutlinedButton(
          onClick = onCancel,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) { Text(s.pomodoroCancel) }
      } else {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(
            onClick = { onStart(25) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
          ) { Text(s.pomodoroStart25, maxLines = 1) }
          FilledTonalButton(
            onClick = { onStart(45) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
          ) { Text(s.pomodoroStart45, maxLines = 1) }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth().clickable { onToggleAutoSaver(!autoSaverEnabled) },
        verticalAlignment = Alignment.CenterVertically
      ) {
        Checkbox(checked = autoSaverEnabled, onCheckedChange = onToggleAutoSaver)
        Spacer(Modifier.width(4.dp))
        Text(s.pomodoroAutoSaverLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

@Composable
private fun MonthlySummaryContent(stats: MonthlyStats) {
  val s = LocalAppStrings.current
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    MiniStatChip(
      label = s.monthlyAvgLabel,
      value = formatTargetLabel(stats.avgDailyMinutes, s),
      modifier = Modifier.weight(1f)
    )
    MiniStatChip(
      label = s.monthlyGoalRateLabel,
      value = "%${stats.goalMetPct}",
      modifier = Modifier.weight(1f)
    )
    MiniStatChip(
      label = s.monthlyPeakLabel,
      value = "${stats.peakDayLabel} (${formatTargetLabel(stats.peakMinutes, s)})",
      modifier = Modifier.weight(1f)
    )
  }
}

@Composable
private fun WeeklyHistoryContent(
  entries: List<DailyUsageEntry>,
  topApps: List<AppUsageItem>,
  weekDeltaPct: Int?,
  accentColor: Color,
  onExportCsv: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val shareScope = rememberCoroutineScope()
  var selectedAppPkg by remember { mutableStateOf<String?>(null) }
  val app7Days by produceState<List<Pair<String, Int>>>(initialValue = emptyList(), key1 = selectedAppPkg) {
    val pkg = selectedAppPkg
    value = if (pkg == null) emptyList()
    else withContext(Dispatchers.IO) { UsageStatsHelper.getAppLast7DaysMinutes(context.applicationContext, pkg) }
  }

  val displayEntries = remember(entries, selectedAppPkg, app7Days) {
    val pkg = selectedAppPkg
    if (pkg == null || app7Days.size != entries.size) {
      entries
    } else {
      entries.mapIndexed { idx, e ->
        e.copy(seconds = app7Days[idx].second * 60L, triggeredAtTime = null)
      }
    }
  }
  val maxSec = (displayEntries.maxOfOrNull { it.seconds } ?: 3600L).coerceAtLeast(if (selectedAppPkg == null) 3600L else 60L)
  val totalWeekSec = displayEntries.sumOf { it.seconds }
  var selectedIndex by remember(displayEntries.size) { mutableIntStateOf(displayEntries.lastIndex.coerceAtLeast(0)) }
  val selected = displayEntries.getOrNull(selectedIndex)

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        val deltaStr = if (selectedAppPkg == null && weekDeltaPct != null) {
          val sign = if (weekDeltaPct >= 0) "+" else ""
          s.vsLastWeekFmt(sign, weekDeltaPct)
        } else ""
        Text("${s.totalFmt(formatFriendlyDuration(totalWeekSec, s))}$deltaStr", style = MaterialTheme.typography.labelSmall, color = accentColor, fontWeight = FontWeight.SemiBold)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilledTonalButton(
          onClick = {
            shareScope.launch(Dispatchers.IO) {
              shareWeeklySummaryImage(context.applicationContext, entries, entries.sumOf { it.seconds }, accentColor.toArgb(), s)
            }
          },
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) { Text(s.shareWeeklyCardBtn, maxLines = 1) }
        FilledTonalButton(
          onClick = onExportCsv,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) { Text(s.reportBtn, maxLines = 1) }
      }
    }
    if (topApps.isNotEmpty()) {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        CompactChoiceChip(
          label = s.chartAllAppsChip,
          selected = selectedAppPkg == null,
          onClick = { selectedAppPkg = null }
        )
        topApps.take(3).forEach { app ->
          CompactChoiceChip(
            label = app.appName.take(14),
            selected = selectedAppPkg == app.packageName,
            onClick = { selectedAppPkg = app.packageName }
          )
        }
      }
    }
    Row(modifier = Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
      displayEntries.forEachIndexed { idx, entry ->
        val ratio = (entry.seconds.toFloat() / maxSec.toFloat()).coerceIn(0.06f, 1f)
        val mins = (entry.seconds / 60L).toInt()
        val isSelected = idx == selectedIndex
        Column(
          modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { selectedIndex = idx }.padding(vertical = 2.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Bottom
        ) {
          Text(
            text = if (mins >= 60) "${mins / 60}${s.hrUnit.first()}" else "${mins}${s.minUnit.first()}",
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center
          )
          Spacer(modifier = Modifier.height(4.dp))
          Box(
            modifier = Modifier.fillMaxWidth(0.58f).height((84f * ratio).dp).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).background(
              when {
                isSelected -> EmeraldDark
                entry.triggeredAtTime != null -> accentColor
                else -> accentColor.copy(alpha = 0.45f)
              }
            )
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(entry.dayLabel, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSelected || entry.dayLabel == s.todayLabel) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
        }
      }
    }

    if (selected != null) {
      val triggerText = if (selected.triggeredAtTime != null) s.triggeredAtFmt(selected.triggeredAtTime) else s.notTriggered
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
        Text("${selected.dayLabel}: ${formatFriendlyDuration(selected.seconds, s)} • $triggerText", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
      }
    }
  }
}

@Composable
private fun HourlyUsageContent(blocksMinutes: List<Int>, accentColor: Color) {
  val s = LocalAppStrings.current
  val labels = listOf("00-04", "04-08", "08-12", "12-16", "16-20", "20-24")
  val maxMin = (blocksMinutes.maxOrNull() ?: 30).coerceAtLeast(30)
  val peakIdx = blocksMinutes.indices.maxByOrNull { blocksMinutes[it] } ?: -1

  Row(
    modifier = Modifier.fillMaxWidth().height(110.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.Bottom
  ) {
        blocksMinutes.take(6).forEachIndexed { idx, mins ->
          val ratio = (mins.toFloat() / maxMin.toFloat()).coerceIn(0.06f, 1f)
          val isPeak = idx == peakIdx && mins > 0
          Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom
          ) {
            Text(
              text = "${mins}${s.minUnit.first()}",
              style = MaterialTheme.typography.labelSmall,
              color = if (isPeak) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
              modifier = Modifier
                .fillMaxWidth(0.55f)
                .height((62f * ratio).dp)
                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                .background(if (isPeak) accentColor else accentColor.copy(alpha = 0.45f))
            )
            Spacer(modifier = Modifier.height(6.dp))
        Text(labels[idx], style = MaterialTheme.typography.labelSmall, maxLines = 1)
      }
    }
  }
}

@Composable
private fun HourStepper(label: String, hour: Int, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier) {
  Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), modifier = modifier) {
    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(String.format(Locale.US, "%s: %02d:00", label, hour), style = MaterialTheme.typography.labelMedium)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = onMinus, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp), shape = RoundedCornerShape(8.dp)) { Text("-") }
        FilledTonalButton(onClick = onPlus, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp), shape = RoundedCornerShape(8.dp)) { Text("+") }
      }
    }
  }
}

@Composable
private fun StatusPill(isReady: Boolean, triggeredToday: Boolean, isSnoozed: Boolean, isVacation: Boolean) {
  val s = LocalAppStrings.current
  val bg = when {
    isVacation || triggeredToday || isSnoozed -> AmberSoft
    isReady -> EmeraldSoft
    else -> MaterialTheme.colorScheme.surfaceVariant
  }
  val fg = when {
    isVacation || triggeredToday || isSnoozed -> AmberText
    isReady -> EmeraldDark
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  val label = when {
    isVacation -> s.statusFrozen
    triggeredToday -> s.statusDone
    isSnoozed -> s.statusSnoozed
    isReady -> s.statusActive
    else -> s.statusWaiting
  }

  Row(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(fg))
    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = fg)
  }
}

@Composable
private fun SettingToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  val haptic = LocalHapticFeedback.current
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(checked = checked, onCheckedChange = {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onCheckedChange(it)
    })
  }
}

private fun estimateTriggerTime(remainingSeconds: Long): String {
  val targetMs = System.currentTimeMillis() + remainingSeconds * 1000L
  return SimpleDateFormat("HH:mm", Locale.US).format(Date(targetMs))
}

private fun openAppBatterySettings(context: Context) {
  try {
    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { data = Uri.fromParts("package", context.packageName, null) })
  } catch (_: Exception) {}
}

internal fun formatFriendlyDuration(totalSeconds: Long, s: AppStringsData): String {
  val h = totalSeconds / 3600
  val m = (totalSeconds % 3600) / 60
  val sec = totalSeconds % 60
  return when {
    h > 0 -> "$h ${s.hrUnit} $m ${s.minUnit} $sec ${s.secUnit}"
    m > 0 -> "$m ${s.minUnit} $sec ${s.secUnit}"
    else -> "$sec ${s.secUnit}"
  }
}

internal fun formatTargetLabel(minutes: Int, s: AppStringsData): String {
  val h = minutes / 60
  val m = minutes % 60
  return when {
    h > 0 && m == 0 -> "$h ${s.hrFullUnit}"
    h > 0 -> "$h ${s.hrUnit} $m ${s.minUnit}"
    else -> "$m ${s.minUnit}"
  }
}

private suspend fun shareWeeklySummaryImage(
  context: Context,
  entries: List<DailyUsageEntry>,
  totalWeekSec: Long,
  accentArgb: Int,
  s: AppStringsData
) {
  try {
    val width = 840
    val height = 460
    val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.parseColor("#0F172A"))

    val titlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      textSize = 34f
      isFakeBoldText = true
    }
    val subPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#94A3B8")
      textSize = 24f
    }
    val barPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = accentArgb
    }
    val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#CBD5E1")
      textSize = 22f
      textAlign = android.graphics.Paint.Align.CENTER
    }

    canvas.drawText(s.appName, 44f, 62f, titlePaint)
    canvas.drawText(
      "${s.weeklyShareTitle} • ${formatFriendlyDuration(totalWeekSec, s)}",
      44f,
      102f,
      subPaint
    )

    val maxSec = (entries.maxOfOrNull { it.seconds } ?: 3600L).coerceAtLeast(3600L)
    val count = entries.size.coerceAtLeast(1)
    val areaLeft = 56f
    val areaWidth = width - 112f
    val slotW = areaWidth / count
    val barW = slotW * 0.48f
    val baseY = 390f
    val maxBarH = 210f

    entries.forEachIndexed { idx, entry ->
      val ratio = (entry.seconds.toFloat() / maxSec.toFloat()).coerceIn(0.06f, 1f)
      val barH = maxBarH * ratio
      val cx = areaLeft + slotW * idx + slotW / 2f
      val left = cx - barW / 2f
      val top = baseY - barH
      canvas.drawRoundRect(left, top, left + barW, baseY, 12f, 12f, barPaint)
      val mins = (entry.seconds / 60L).toInt()
      val valText = if (mins >= 60) "${mins / 60}${s.hrUnit}" else "$mins${s.minUnit}"
      canvas.drawText(valText, cx, top - 12f, labelPaint)
      canvas.drawText(entry.dayLabel, cx, baseY + 34f, labelPaint)
    }

    val sharesDir = java.io.File(context.cacheDir, "shares").apply { mkdirs() }
    val outFile = java.io.File(sharesDir, "weekly_summary.png")
    java.io.FileOutputStream(outFile).use { fos ->
      bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, fos)
    }
    bitmap.recycle()

    val uri = androidx.core.content.FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      outFile
    )
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
      type = "image/png"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_TEXT, "${s.weeklyShareTitle}: ${formatFriendlyDuration(totalWeekSec, s)}")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    withContext(Dispatchers.Main) {
      context.startActivity(Intent.createChooser(shareIntent, s.shareWeeklyCardBtn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
  } catch (_: Exception) {
  }
}

