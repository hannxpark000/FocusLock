package com.hann.autoultrasaver

import android.Manifest
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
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
private val EmeraldPrimary = Color(0xFF059669)
private val EmeraldSoft = Color(0xFFD1FAE5)
private val AmberSoft = Color(0xFFFEF3C7)
private val AmberText = Color(0xFF92400E)
private val OverLimitRed = Color(0xFFDC2626)

private enum class AppSection(val icon: String, val title: String, val subtitle: String) {
  HOME("🏠", "Ana Sayfa", "Günlük özet ve hızlı kontrol"),
  CONDITIONS("🔋", "Pil & Koşullar", "Otomatik geçiş kuralları"),
  SETTINGS("⚙️", "Ayarlar", "Görünüm, uyarı, yedek ve durum")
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
        Toast.makeText(
          this,
          if (ok) "$min dk ertelendi" else "Bugünkü erteleme hakkı doldu",
          Toast.LENGTH_SHORT
        ).show()
      }
      "com.hann.autoultrasaver.SHORTCUT_NOW" -> {
        SaverPrefs.markTriggeredToday(this)
        UltraSaverAccessibilityService.triggerConfiguredSaver(this)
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
      val battThreshEnabled = SaverPrefs.isBatteryThresholdEnabled(ctx)
      val battThreshPct = SaverPrefs.getBatteryThresholdPercent(ctx)
      val tempThreshEnabled = SaverPrefs.isTempThresholdEnabled(ctx)
      val tempThreshCelsius = SaverPrefs.getTempThresholdCelsius(ctx)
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
      val amoledDark = SaverPrefs.isAmoledDarkMode(ctx)
      val accentIdx = SaverPrefs.getAccentColorIndex(ctx)
      val autoUpdateCheck = SaverPrefs.isAutoUpdateCheckEnabled(ctx)
      val exemptApps = SaverPrefs.getExemptApps(ctx)
      val hasAccess = UsageStatsHelper.hasUsageAccess(ctx)
      val hasSecure = UltraSaverAccessibilityService.hasSecureSettingsPermission(ctx)
      val accessibilityOk = if (saverMode == 0 || lowBattUltraEnabled) {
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
      val streak = computeStreakDays(history, effectiveTarget * 60L)

      if (rescheduleAlarms) {
        MidnightScheduler.scheduleNextMidnight(ctx)
        if (autoEnabled && !vacationMode) {
          val remSec = ((effectiveTarget * 60L) - insights.totalSeconds).coerceAtLeast(0L)
          val nextDelay = MonitorScheduler.computeNextCheckDelayMs(remSec, tempThreshEnabled)
          MonitorScheduler.scheduleNextCheck(ctx, nextDelay)
        } else {
          MonitorScheduler.cancelChecks(ctx)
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
          batteryThresholdEnabled = battThreshEnabled,
          batteryThresholdPercent = battThreshPct,
          tempThresholdEnabled = tempThreshEnabled,
          tempThresholdCelsius = tempThreshCelsius,
          scheduleEnabled = scheduleEnabled,
          scheduleStartHour = startHour,
          scheduleEndHour = endHour,
          weekendModeEnabled = weekendEnabled,
          weekendTargetMinutes = weekendTarget,
          isWeekendToday = SaverPrefs.isWeekendToday(),
          countdownSeconds = countdownSec,
          snoozeStepMinutes = snoozeStep,
          countdownSoundEnabled = soundEnabled,
          countdownVibrateEnabled = vibrateEnabled,
          holdToSnooze = holdToSnooze,
          useCircularGauge = circularGauge,
          themeMode = themeMode,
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
          autoUpdateCheckEnabled = autoUpdateCheck,
          hasInitialSync = true
        )
      }
    }
  }

  private fun computeStreakDays(history: List<DailyUsageEntry>, targetSec: Long): Int {
    if (history.isEmpty() || targetSec <= 0L) return 0
    var streak = 0
    // Count consecutive past days (excluding today) under target
    for (i in (history.size - 2) downTo 0) {
      if (history[i].seconds <= targetSec) streak += 1 else break
    }
    return streak
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoUltraSaverApp(onRefresh: () -> Unit, onSettingsChanged: () -> Unit) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val state by TrackerStateHolder.state.collectAsState()
  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var currentSection by remember { mutableStateOf(AppSection.HOME) }
  var isRefreshing by remember { mutableStateOf(false) }
  var showOnboarding by remember { mutableStateOf(false) }

  LaunchedEffect(state.hasInitialSync) {
    if (state.hasInitialSync &&
      !SaverPrefs.isOnboardingDone(context) &&
      (!state.hasUsageAccess || (state.saverMode == 0 && !state.isAccessibilityEnabled))
    ) {
      showOnboarding = true
    }
  }

  var showExemptDialog by remember { mutableStateOf(false) }
  var showGuideDialog by remember { mutableStateOf(false) }
  var showAllAppsDialog by remember { mutableStateOf(false) }
  var showHealthDialog by remember { mutableStateOf(false) }
  var showLogsDialog by remember { mutableStateOf(false) }
  var showResetConfirmDialog by remember { mutableStateOf(false) }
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
            Toast.makeText(context, "Uygulama güncel (v${UpdateChecker.currentVersionName(context)})", Toast.LENGTH_SHORT).show()
          }
        }.onFailure {
          if (manual) {
            Toast.makeText(context, "Güncelleme kontrol edilemedi", Toast.LENGTH_SHORT).show()
          }
        }
      }
    }
  }

  LaunchedEffect(state.hasInitialSync) {
    if (state.hasInitialSync && SaverPrefs.shouldRunAutoUpdateCheck(context.applicationContext)) {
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
          Toast.makeText(context, if (ok) "Ayarlar yedeklendi" else "Yedekleme başarısız", Toast.LENGTH_SHORT).show()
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
          Toast.makeText(context, if (ok) "CSV dışa aktarıldı" else "Dışa aktarma başarısız", Toast.LENGTH_SHORT).show()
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
          Toast.makeText(context, if (ok) "Ayarlar geri yüklendi" else "Geçersiz yedek dosyası", Toast.LENGTH_SHORT).show()
        }
      }
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  val currentSectionState by rememberUpdatedState(currentSection)
  LaunchedEffect(lifecycleOwner) {
    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
      var tick = 0
      while (true) {
        delay(1000L)
        tick += 1
        if (tick % 10 == 0) {
          onRefresh()
        } else if (currentSectionState == AppSection.HOME && TrackerStateHolder.state.value.hasUsageAccess) {
          TrackerStateHolder.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1L) }
        }
      }
    }
  }

  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      ModalDrawerSheet(modifier = Modifier.width(290.dp)) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
              modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(EmeraldDark),
              contentAlignment = Alignment.Center
            ) {
              Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(46.dp)
              )
            }
            Column {
              Text("Oto Ultra Tasarruf", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text("v${UpdateChecker.currentVersionName(context)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
        HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))

        AppSection.entries.forEach { section ->
          NavigationDrawerItem(
            label = {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(section.icon, style = MaterialTheme.typography.titleMedium)
                Column {
                  Text(section.title, fontWeight = FontWeight.SemiBold)
                  Text(section.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            },
            selected = currentSection == section,
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              currentSection = section
              scope.launch { drawerState.close() }
            },
            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
          )
        }

        Spacer(modifier = Modifier.weight(1f))
        HorizontalDivider()
        TextButton(
          onClick = {
            scope.launch { drawerState.close() }
            showGuideDialog = true
          },
          modifier = Modifier.padding(12.dp)
        ) {
          Text("❓ Kullanım Rehberi")
        }
      }
    }
  ) {
    Scaffold(
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          // Top Bar with Left Drawer Trigger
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
              FilledTonalIconButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  scope.launch { drawerState.open() }
                },
                shape = RoundedCornerShape(12.dp)
              ) {
                Text("☰", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              }
              Column {
                Text(
                  text = if (currentSection == AppSection.HOME) "Oto Ultra Tasarruf" else currentSection.title,
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = currentSection.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
            if (currentSection != AppSection.SETTINGS) {
              FilledTonalButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  currentSection = AppSection.SETTINGS
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
              ) { Text("Ayarlar") }
            }
          }

          when (currentSection) {
            AppSection.HOME -> HomeSection(
              state = state,
              onSettingsChanged = onSettingsChanged,
              onShowAllApps = { showAllAppsDialog = true },
              onExportCsv = { exportCsvLauncher.launch("oto-ultra-haftalik.csv") },
              onSnoozedWithUndo = { mins ->
                scope.launch {
                  val res = snackbarHostState.showSnackbar(
                    message = "$mins dk ertelendi",
                    actionLabel = "Geri Al",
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
              onOpenExemptPicker = { showExemptDialog = true }
            )
            AppSection.SETTINGS -> SettingsSection(
              state = state,
              onSettingsChanged = onSettingsChanged,
              isCheckingUpdate = isCheckingUpdate,
              onCheckUpdate = { checkUpdates(manual = true) },
              onExportJson = { exportLauncher.launch("oto-ultra-tasarruf-yedek.json") },
              onImportJson = { importLauncher.launch(arrayOf("application/json", "*/*")) },
              onOpenHealth = { showHealthDialog = true },
              onOpenLogs = { showLogsDialog = true },
              onOpenGuide = { showGuideDialog = true }
            )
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
      title = { Text("Ayarlar Sıfırlansın mı?") },
      text = { Text("Tüm süre limitleri, akıllı koşullar ve istisna uygulamalar varsayılan ayarlara dönecektir.") },
      dismissButton = { TextButton(onClick = { showResetConfirmDialog = false }) { Text("İptal") } },
      confirmButton = {
        TextButton(onClick = {
          SaverPrefs.resetAll(context)
          onSettingsChanged()
          showResetConfirmDialog = false
          Toast.makeText(context, "Ayarlar sıfırlandı", Toast.LENGTH_SHORT).show()
        }) { Text("Evet, Sıfırla") }
      }
    )
  }

  if (showOnboarding) {
    OnboardingDialog(
      hasUsageAccess = state.hasUsageAccess,
      isAccessibilityEnabled = state.isAccessibilityEnabled,
      onDone = {
        SaverPrefs.setOnboardingDone(context, true)
        showOnboarding = false
      }
    )
  }

  if (showLogsDialog) {
    LogsDialog(onDismiss = { showLogsDialog = false })
  }

  if (showGuideDialog) {
    AlertDialog(
      onDismissRequest = { showGuideDialog = false },
      title = { Text("Hızlı Rehber (v${UpdateChecker.currentVersionName(context)})") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("1. Soldan Çekmeli Menü", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
          Text("Ekranın solundan sağa kaydırarak veya ☰ butonuna basarak Ana Sayfa, Pil & Koşullar ve Ayarlar sekmelerine geçebilirsiniz.", style = MaterialTheme.typography.bodySmall)
          Text("2. Arka Plan Güvenilirliği", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
          Text("Ayarlar → Arka Plan / Pil Ayarları üzerinden sistem arka plan kısıtlamasını kapatın (${OemBatterySaver.oemDisplayName()}).", style = MaterialTheme.typography.bodySmall)
          Text("3. Kontrol Merkezi & Widget", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
          Text("Kontrol Merkezi'ne 'Oto Ultra' kutucuğunu, ana ekrana da Widget'ı ekleyebilirsiniz.", style = MaterialTheme.typography.bodySmall)
        }
      },
      confirmButton = { TextButton(onClick = { showGuideDialog = false }) { Text("Anladım") } }
    )
  }

  availableUpdate?.let { update ->
    AlertDialog(
      onDismissRequest = {
        if (updateDownloadProgress == null) availableUpdate = null
      },
      title = { Text("Yeni Sürüm Mevcut (v${update.versionName})") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "Mevcut sürüm: v${UpdateChecker.currentVersionName(context)} → Yeni: v${update.versionName}",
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
            Text("İndiriliyor: %$pct", style = MaterialTheme.typography.labelSmall)
          }
        }
      },
      dismissButton = {
        if (updateDownloadProgress == null) {
          TextButton(onClick = { availableUpdate = null }) { Text("Daha Sonra") }
        }
      },
      confirmButton = {
        Button(
          enabled = updateDownloadProgress == null,
          onClick = {
            if (!UpdateChecker.canRequestPackageInstalls(context)) {
              Toast.makeText(context, "APK kurulumu için izin verin", Toast.LENGTH_LONG).show()
              UpdateChecker.openInstallPermissionSettings(context)
              return@Button
            }
            updateDownloadProgress = 0
            scope.launch(Dispatchers.IO) {
              val res = UpdateChecker.downloadApk(context.applicationContext, update.apkDownloadUrl) { pct ->
                updateDownloadProgress = pct
              }
              withContext(Dispatchers.Main) {
                updateDownloadProgress = null
                res.onSuccess { file ->
                  val launched = UpdateChecker.launchApkInstaller(context, file)
                  if (launched) {
                    availableUpdate = null
                  } else {
                    Toast.makeText(context, "Kurulum ekranı açılamadı", Toast.LENGTH_SHORT).show()
                  }
                }.onFailure { err ->
                  Toast.makeText(context, err.message ?: "İndirme başarısız", Toast.LENGTH_SHORT).show()
                }
              }
            }
          }
        ) {
          Text(if (updateDownloadProgress != null) "İndiriliyor..." else "İndir ve Güncelle")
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
  onExportCsv: () -> Unit,
  onSnoozedWithUndo: (Int) -> Unit = {}
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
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
          text = "Kurulumu Tamamla",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onErrorContainer
        )
        if (!state.hasUsageAccess) {
          Text("Günlük ekran süreni otomatik takip edebilmek için kullanım erişimi izni gerekiyor.", style = MaterialTheme.typography.bodySmall)
          Button(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }, shape = RoundedCornerShape(12.dp)) {
            Text("Ekran Süresi İznini Ver")
          }
        }
        if (state.saverMode == 0 && !state.isAccessibilityEnabled) {
          Text("Ultra Pil Tasarrufu'nu otomatik açabilmem için erişilebilirlik iznini aç.", style = MaterialTheme.typography.bodySmall)
          Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, shape = RoundedCornerShape(12.dp)) {
            Text("Otomatik Geçiş İznini Aç")
          }
        }
      }
    }
  }

  // Hero Screen-Time Card
  ElevatedCard(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Bugünkü Ekran Süren", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StatusPill(
          isReady = allPermissionsReady && state.isAutoMonitorEnabled && !state.isVacationMode,
          triggeredToday = state.triggeredToday,
          isSnoozed = isSnoozed,
          isVacation = state.isVacationMode
        )
      }

      if (state.useCircularGauge) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.size(176.dp)) {
            CircularProgressIndicator(
              progress = { progress },
              strokeWidth = 10.dp,
              color = gaugeColor,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxSize()
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
              Text(
                text = formatFriendlyDuration(state.elapsedSeconds),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isOverLimit) OverLimitRed else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                textAlign = TextAlign.Center
              )
              Text(
                text = "/ ${formatTargetLabel(state.effectiveTargetMinutes)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      } else {
        Text(
          text = formatFriendlyDuration(state.elapsedSeconds),
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.Bold,
          color = if (isOverLimit) OverLimitRed else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
          progress = { progress },
          color = gaugeColor,
          trackColor = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          text = when {
            !allPermissionsReady -> "İzin bekleniyor"
            state.isVacationMode -> "Tatil / dondurma modu aktif"
            !state.isAutoMonitorEnabled -> "Otomatik koruma kapalı"
            state.triggeredToday -> if (state.saverMode == 1) "Bugün Normal Tasarruf açıldı" else "Bugün Ultra moda geçildi"
            isSnoozed -> {
              val snoozeMin = ((state.snoozedUntilMs - System.currentTimeMillis()) / 60_000L + 1).coerceAtLeast(1)
              "$snoozeMin dk ertelendi"
            }
            state.blockReason != null -> state.blockReason
            remainingSeconds == 0L -> "Süre doldu, geçiş hazır"
            else -> "Kalan: ${formatFriendlyDuration(remainingSeconds)} (~${estimateTriggerTime(remainingSeconds)})"
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text("Hedef: ${formatTargetLabel(state.effectiveTargetMinutes)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = primaryColor)
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStatChip("Kilit", "${state.unlockCountToday}", Modifier.weight(1f))
        MiniStatChip("Oturum", if (state.avgSessionMinutes > 0) "${state.avgSessionMinutes} dk" else "-", Modifier.weight(1f))
        MiniStatChip("Seri", "${state.streakDays} gün", Modifier.weight(1f))
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.triggeredToday) {
          FilledTonalButton(
            onClick = { SaverPrefs.clearTriggeredToday(context); onSettingsChanged() },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f)
          ) { Text("Tekrar Aktifleştir") }
        } else if (isSnoozed) {
          FilledTonalButton(
            onClick = { SaverPrefs.clearSnooze(context); onSettingsChanged() },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f)
          ) { Text("Ertelemeyi İptal Et") }
        } else {
          val canSnooze = state.maxDailySnoozes == 0 || state.snoozesUsedToday < state.maxDailySnoozes
          OutlinedButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (SaverPrefs.snoozeMinutes(context, state.snoozeStepMinutes)) {
                onSettingsChanged()
                onSnoozedWithUndo(state.snoozeStepMinutes)
              } else {
                Toast.makeText(context, "Bugünkü erteleme hakkı doldu", Toast.LENGTH_SHORT).show()
              }
            },
            enabled = canSnooze,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f)
          ) {
            Text(if (canSnooze) "${state.snoozeStepMinutes} dk Ertele" else "Erteleme Hakkı Doldu")
          }
        }
      }
    }
  }

  // Daily Limit & Target Mode Card
  ElevatedCard(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(
        text = if (state.weekendModeEnabled) "Hafta İçi Süre Limiti" else "Günlük Süre Limiti",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
      )
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(30 to "30 dk", 60 to "1 saat", 90 to "1.5 sa", 120 to "2 saat").forEach { (mins, label) ->
          FilterChip(
            selected = state.targetMinutes == mins,
            onClick = { SaverPrefs.setTargetMinutes(context, mins, state.elapsedSeconds); onSettingsChanged() },
            label = { Text(label) },
            modifier = Modifier.weight(1f)
          )
        }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Seçili: ${formatTargetLabel(state.targetMinutes)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(onClick = { SaverPrefs.setTargetMinutes(context, state.targetMinutes - 5, state.elapsedSeconds); onSettingsChanged() }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), shape = RoundedCornerShape(10.dp)) { Text("-5 dk") }
          FilledTonalButton(onClick = { SaverPrefs.setTargetMinutes(context, state.targetMinutes + 5, state.elapsedSeconds); onSettingsChanged() }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), shape = RoundedCornerShape(10.dp)) { Text("+5 dk") }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      Text("Süre Dolunca Geçilecek Mod", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = state.saverMode == 0, onClick = { SaverPrefs.setSaverMode(context, 0); onSettingsChanged() }, label = { Text("Ultra Mod") }, modifier = Modifier.weight(1f))
        FilterChip(selected = state.saverMode == 1, onClick = { SaverPrefs.setSaverMode(context, 1); onSettingsChanged() }, label = { Text("Normal Tasarruf") }, modifier = Modifier.weight(1f))
      }
    }
  }

  if (state.topAppsToday.isNotEmpty()) {
    TopAppsCard(apps = state.topAppsToday, accentColor = primaryColor, onShowAll = onShowAllApps)
  } else {
    ElevatedCard(shape = RoundedCornerShape(22.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
      Text(
        text = "Bugün henüz yeterli uygulama kullanım verisi oluşmadı.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(20.dp)
      )
    }
  }

  if (state.weeklyHistory.isNotEmpty()) {
    WeeklyHistoryCard(entries = state.weeklyHistory, weekDeltaPct = state.weekOverWeekDeltaPct, accentColor = primaryColor, onExportCsv = onExportCsv)
  }

  // Quick Test Actions
  Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(
      onClick = {
        val currentlyOn = UltraSaverAccessibilityService.isNormalBatterySaverActive(context)
        val ok = UltraSaverAccessibilityService.setNormalBatterySaver(context, !currentlyOn)
        Toast.makeText(
          context,
          if (ok) (if (!currentlyOn) "Normal Pil Tasarrufu açıldı" else "Normal Pil Tasarrufu kapatıldı")
          else "Pil tasarrufu ekranı açılıyor...",
          Toast.LENGTH_SHORT
        ).show()
      },
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.weight(1f)
    ) { Text("Normal Tasarruf") }
    OutlinedButton(
      onClick = { UltraSaverAccessibilityService.triggerUltraBatterySaver(context) },
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.weight(1f)
    ) { Text("Ultra Modu Dene") }
  }
}

@Composable
private fun ConditionsSection(
  state: TrackerUiState,
  onSettingsChanged: () -> Unit,
  onOpenExemptPicker: () -> Unit
) {
  val context = LocalContext.current

  ElevatedCard(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Pil Seviyesine Göre Otomasyon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      SettingToggleRow("Normal Tasarruf (%${state.lowBatteryNormalPercent} altı)", "Pil bu seviyenin altına düşünce otomatik Normal Tasarruf aç", state.lowBatteryNormalEnabled) {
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
      SettingToggleRow("Ultra Mod (%${state.lowBatteryUltraPercent} altı)", "Pil kritik seviyeye düşünce otomatik Ultra Moda geç", state.lowBatteryUltraEnabled) {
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
      SettingToggleRow("Şarjda Normal Tasarruf'u Kapat", "Telefon şarja takılınca Normal Pil Tasarrufu'ndan çık", state.autoDisableNormalOnCharge) {
        SaverPrefs.setAutoDisableNormalOnCharge(context, it); onSettingsChanged()
      }
    }
  }

  ElevatedCard(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Text("Akıllı Koşullar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

      SettingToggleRow("Otomatik Koruma", "Limit dolduğunda seçili tasarruf modunu aç", state.isAutoMonitorEnabled) {
        SaverPrefs.setAutoMonitorEnabled(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow("Tatil / Dondurma Modu", "Tüm otomatik geçişleri geçici olarak durdur", state.isVacationMode) {
        SaverPrefs.setVacationMode(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow("Şarjdayken Geçme", "Telefon şarja takılıysa geçişi beklet", state.pauseWhileCharging) {
        SaverPrefs.setPauseWhileCharging(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow("Arama, Kamera & Navigasyon", "Bu uygulamalar açıkken geçişi ertele", state.pauseInCallOrNav) {
        SaverPrefs.setPauseInCallOrNav(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow("Bluetooth Ses Koruması", "Bluetooth kulaklık/araç bağlıyken geçişi ertele", state.pauseOnBluetoothAudio) {
        SaverPrefs.setPauseOnBluetoothAudio(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow("Pil Eşiği (%${state.batteryThresholdPercent} altı)", "Süre dolsa bile yalnızca pil bu seviyenin altındayken geç", state.batteryThresholdEnabled) {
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
      SettingToggleRow("Sıcaklık Koruması (42°C+)", "Pil 42°C üstüne çıkarsa süreyi beklemeden geç", state.tempThresholdEnabled) {
        SaverPrefs.setTempThresholdEnabled(context, it); onSettingsChanged()
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      Row(
        modifier = Modifier.fillMaxWidth().clickable { onOpenExemptPicker() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text("İstisna Uygulamalar", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
          Text(
            if (state.exemptApps.isEmpty()) "Seçili uygulama yok" else "${state.exemptApps.size} uygulama seçili",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        FilledTonalButton(onClick = onOpenExemptPicker, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
          Text("Seç")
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
  onOpenGuide: () -> Unit
) {
  val context = LocalContext.current

  // Schedule & Reset Card
  ElevatedCard(shape = RoundedCornerShape(22.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Zamanlama & Sıfırlama", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

      SettingToggleRow("Normal Moda Otomatik Dön", "Saat %02d:00 olduğunda normal moda geri dön".format(state.resetHour), state.isAutoDisableAtMidnight) {
        SaverPrefs.setAutoDisableAtMidnight(context, it)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0, 2, 4, 6).forEach { hr ->
          CompactChoiceChip(
            label = "%02d:00".format(hr),
            selected = state.resetHour == hr,
            onClick = { SaverPrefs.setResetHour(context, hr); onSettingsChanged() },
            modifier = Modifier.weight(1f)
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow("Hafta Sonu Farklı Limit", "Cumartesi ve Pazar için ${formatTargetLabel(state.weekendTargetMinutes)}", state.weekendModeEnabled) {
        SaverPrefs.setWeekendModeEnabled(context, it); onSettingsChanged()
      }
      if (state.weekendModeEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Hafta sonu: ${formatTargetLabel(state.weekendTargetMinutes)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { SaverPrefs.setWeekendTargetMinutes(context, state.weekendTargetMinutes - 15, state.elapsedSeconds); onSettingsChanged() }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), shape = RoundedCornerShape(10.dp)) { Text("-15 dk") }
            FilledTonalButton(onClick = { SaverPrefs.setWeekendTargetMinutes(context, state.weekendTargetMinutes + 15, state.elapsedSeconds); onSettingsChanged() }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), shape = RoundedCornerShape(10.dp)) { Text("+15 dk") }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      SettingToggleRow("Saat Aralığı Kuralı", "Yalnızca %02d:00–%02d:00 arasında aktif ol".format(state.scheduleStartHour, state.scheduleEndHour), state.scheduleEnabled) {
        SaverPrefs.setScheduleEnabled(context, it); onSettingsChanged()
      }
      if (state.scheduleEnabled) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          HourStepper("Başlangıç", state.scheduleStartHour, { SaverPrefs.setScheduleStartHour(context, state.scheduleStartHour - 1); onSettingsChanged() }, { SaverPrefs.setScheduleStartHour(context, state.scheduleStartHour + 1); onSettingsChanged() }, Modifier.weight(1f))
          HourStepper("Bitiş", state.scheduleEndHour, { SaverPrefs.setScheduleEndHour(context, state.scheduleEndHour - 1); onSettingsChanged() }, { SaverPrefs.setScheduleEndHour(context, state.scheduleEndHour + 1); onSettingsChanged() }, Modifier.weight(1f))
        }
      }
    }
  }

  // Countdown & Alerts Card
  ElevatedCard(shape = RoundedCornerShape(22.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Uyarı & Erteleme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

      Text("Geri Sayım Süresi", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(5, 10, 30).forEach { sec ->
          FilterChip(selected = state.countdownSeconds == sec, onClick = { SaverPrefs.setCountdownSeconds(context, sec) }, label = { Text("$sec sn") }, modifier = Modifier.weight(1f))
        }
      }

      Text("Erteleme Süresi", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(5, 15, 30).forEach { min ->
          FilterChip(selected = state.snoozeStepMinutes == min, onClick = { SaverPrefs.setSnoozeStepMinutes(context, min) }, label = { Text("$min dk") }, modifier = Modifier.weight(1f))
        }
      }

      Text("Günlük Erteleme Sınırı", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to "Sınırsız", 2 to "Max 2", 3 to "Max 3").forEach { (lim, lbl) ->
          FilterChip(selected = state.maxDailySnoozes == lim, onClick = { SaverPrefs.setMaxDailySnoozes(context, lim); onSettingsChanged() }, label = { Text(lbl) }, modifier = Modifier.weight(1f))
        }
      }

      SettingToggleRow("Ara Uyarı Bildirimleri", "%75 ve son 5 dk kala tek seferlik uyarı", state.milestoneAlertsEnabled) { SaverPrefs.setMilestoneAlertsEnabled(context, it) }
      SettingToggleRow("Uyarı Titreşimi", "Geri sayım açılırken hafif titreşim", state.countdownVibrateEnabled) { SaverPrefs.setCountdownVibrateEnabled(context, it) }
      SettingToggleRow("Uyarı Sesi", "Geri sayım açılırken kısa bip sesi", state.countdownSoundEnabled) { SaverPrefs.setCountdownSoundEnabled(context, it) }
      SettingToggleRow("Basılı Tutarak Ertele", "Yanlışlıkla ertelemeyi önler", state.holdToSnooze) { SaverPrefs.setHoldToSnooze(context, it) }
    }
  }

  // Appearance Card
  ElevatedCard(shape = RoundedCornerShape(22.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Görünüm & Tema", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

      Text("Tema Modu", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to "Sistem", 1 to "Açık", 2 to "Koyu").forEach { (mode, lbl) ->
          FilterChip(selected = state.themeMode == mode, onClick = { SaverPrefs.setThemeMode(context, mode) }, label = { Text(lbl) }, modifier = Modifier.weight(1f))
        }
      }

      SettingToggleRow("AMOLED Tam Siyah", "Koyu temada saf siyah arka plan kullan", state.amoledDarkMode) { SaverPrefs.setAmoledDarkMode(context, it) }
      SettingToggleRow("Dairesel Sayaç", "Ana ekrandaki süreyi halka şeklinde göster", state.useCircularGauge) { SaverPrefs.setCircularGauge(context, it) }

      Text("Vurgu Rengi", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to "Zümrüt", 1 to "Mavi", 2 to "Mor", 3 to "Turuncu").forEach { (idx, name) ->
          FilterChip(selected = state.accentColorIndex == idx, onClick = { SaverPrefs.setAccentColorIndex(context, idx) }, label = { Text(name) }, modifier = Modifier.weight(1f))
        }
      }
    }
  }

  // System, Backup & Diagnostics Card
  ElevatedCard(shape = RoundedCornerShape(22.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("Sistem, Yedek & Durum", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      Text(
        "Cihaz profili: ${OemBatterySaver.oemDisplayName()} • ${OemBatterySaver.ultraFeatureLabel()}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      SettingToggleRow(
        "Otomatik Güncelleme Kontrolü",
        "Açılışta GitHub üzerinden yeni sürümü kontrol et",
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
          if (isCheckingUpdate) "Güncelleme kontrol ediliyor..."
          else "Güncellemeyi Kontrol Et (v${UpdateChecker.currentVersionName(context)})"
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { OemBatterySaver.openBackgroundSettings(context) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("Oto Başlatma") }
        FilledTonalButton(onClick = { openAppBatterySettings(context) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("Pil Ayarları") }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onExportJson, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("Ayarları Yedekle") }
        OutlinedButton(onClick = onImportJson, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("Geri Yükle") }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onOpenHealth, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("Uygulama Durumu") }
        OutlinedButton(onClick = onOpenLogs, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("İşlem Geçmişi") }
      }
      TextButton(onClick = onOpenGuide, modifier = Modifier.align(Alignment.CenterHorizontally)) {
        Text("Hızlı Rehber & Sürüm Notları")
      }
    }
  }
}

@Composable
private fun LogsDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  var refreshTrigger by remember { mutableIntStateOf(0) }
  val logs by produceState(initialValue = emptyList<String>(), refreshTrigger) {
    value = withContext(Dispatchers.IO) { AppLogger.getLogs(context.applicationContext) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("İşlem Geçmişi") },
    text = {
      if (logs.isEmpty()) {
        Text("Henüz kayıtlı olay yok.", style = MaterialTheme.typography.bodySmall)
      } else {
        LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
          items(logs) { line ->
            Text(line, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 3.dp))
          }
        }
      }
    },
    dismissButton = {
      Row {
        TextButton(onClick = { AppLogger.clear(context); refreshTrigger += 1 }) { Text("Temizle") }
        TextButton(onClick = {
          val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
          cm.setPrimaryClip(ClipData.newPlainText("OtoUltraLog", logs.joinToString("\n")))
          Toast.makeText(context, "Kopyalandı", Toast.LENGTH_SHORT).show()
        }) { Text("Kopyala") }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
  )
}

@Composable
private fun CompactChoiceChip(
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
        softWrap = false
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
private fun TopAppsCard(apps: List<AppUsageItem>, accentColor: Color, onShowAll: () -> Unit) {
  val maxSec = (apps.firstOrNull()?.seconds ?: 60L).coerceAtLeast(1L)
  ElevatedCard(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Bugün En Çok Kullanılanlar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Tümünü Gör", style = MaterialTheme.typography.labelLarge, color = accentColor, modifier = Modifier.clickable { onShowAll() })
      }
      apps.forEach { app ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(app.appName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
            Text(formatFriendlyDuration(app.seconds), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
}

@Composable
private fun WeeklyHistoryCard(
  entries: List<DailyUsageEntry>,
  weekDeltaPct: Int?,
  accentColor: Color,
  onExportCsv: () -> Unit
) {
  val maxSec = (entries.maxOfOrNull { it.seconds } ?: 3600L).coerceAtLeast(3600L)
  val totalWeekSec = entries.sumOf { it.seconds }
  var selectedIndex by remember(entries.size) { mutableIntStateOf(entries.lastIndex.coerceAtLeast(0)) }
  val selected = entries.getOrNull(selectedIndex)

  ElevatedCard(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
          Text("Son 7 Gün", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          val deltaStr = if (weekDeltaPct != null) {
            val sign = if (weekDeltaPct >= 0) "+" else ""
            " • Geçen haftaya göre $sign$weekDeltaPct%"
          } else ""
          Text("Toplam: ${formatFriendlyDuration(totalWeekSec)}$deltaStr", style = MaterialTheme.typography.labelSmall, color = accentColor, fontWeight = FontWeight.SemiBold)
        }
        FilledTonalButton(
          onClick = onExportCsv,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
          Text("Rapor", maxLines = 1)
        }
      }
      Row(modifier = Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        entries.forEachIndexed { idx, entry ->
          val ratio = (entry.seconds.toFloat() / maxSec.toFloat()).coerceIn(0.06f, 1f)
          val mins = (entry.seconds / 60L).toInt()
          val isSelected = idx == selectedIndex
          Column(
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { selectedIndex = idx }.padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom
          ) {
            Text(
              text = if (mins >= 60) "${mins / 60}s" else "${mins}d",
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
            Text(entry.dayLabel, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSelected || entry.dayLabel == "Bugün") FontWeight.Bold else FontWeight.Normal, maxLines = 1)
          }
        }
      }

      if (selected != null) {
        val triggerText = if (selected.triggeredAtTime != null) "${selected.triggeredAtTime}'te geçildi" else "Geçiş yapılmadı"
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
          Text("${selected.dayLabel}: ${formatFriendlyDuration(selected.seconds)} • $triggerText", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        }
      }
    }
  }
}

@Composable
private fun AllAppsUsageDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val apps by produceState(initialValue = emptyList<AppUsageItem>()) {
    value = withContext(Dispatchers.IO) { UsageStatsHelper.getTopUsedAppsToday(context, 40) }
  }
  var query by remember { mutableStateOf("") }
  val filtered = remember(apps, query) { apps.filter { it.appName.contains(query, ignoreCase = true) } }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Bugünkü Uygulama Süreleri") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Uygulama ara...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
          items(filtered, key = { it.packageName }) { app ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(app.appName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
              Text(formatFriendlyDuration(app.seconds), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
  )
}

@Composable
private fun SystemHealthDialog(state: TrackerUiState, onRequestReset: () -> Unit, onDismiss: () -> Unit) {
  val context = LocalContext.current
  val (batteryExempt, canOverlay, exactAlarm) = remember(context) {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    Triple(
      pm.isIgnoringBatteryOptimizations(context.packageName),
      Settings.canDrawOverlays(context),
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Uygulama Durumu") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HealthRow("Ekran Süresi İzni", state.hasUsageAccess)
        HealthRow("Otomatik Geçiş İzni", state.isAccessibilityEnabled)
        HealthRow("Otomatik İzin Yenileme", state.hasSecureSettings)
        HealthRow("Arka Plan Pil Muafiyeti", batteryExempt)
        HealthRow("Uyarı Ekranı İzni", canOverlay)
        HealthRow("Tam Zamanlı Kontrol", exactAlarm)
      }
    },
    dismissButton = { TextButton(onClick = onRequestReset) { Text("Ayarları Sıfırla") } },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
  )
}

@Composable
private fun OnboardingDialog(
  hasUsageAccess: Boolean,
  isAccessibilityEnabled: Boolean,
  onDone: () -> Unit
) {
  val context = LocalContext.current
  AlertDialog(
    onDismissRequest = onDone,
    title = { Text("Hoş Geldiniz!") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Oto Ultra Tasarruf, günlük ekran sürenize göre telefonunuzu otomatik korur. Başlamak için 2 kısa izin gerekir:", style = MaterialTheme.typography.bodySmall)
        HealthRow("1. Ekran Süresi İzni", hasUsageAccess)
        if (!hasUsageAccess) {
          Button(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }, shape = RoundedCornerShape(10.dp)) {
            Text("Ekran Süresi İznini Ver")
          }
        }
        HealthRow("2. Otomatik Geçiş İzni", isAccessibilityEnabled)
        if (!isAccessibilityEnabled) {
          Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, shape = RoundedCornerShape(10.dp)) {
            Text("Otomatik Geçiş İznini Aç")
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDone) { Text("Başla") } }
  )
}

@Composable
private fun HealthRow(label: String, ok: Boolean) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodySmall)
    Text(if (ok) "Tamam" else "Eksik", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (ok) EmeraldPrimary else MaterialTheme.colorScheme.error)
  }
}

@Composable
private fun HourStepper(label: String, hour: Int, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier) {
  Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), modifier = modifier) {
    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text("$label: %02d:00".format(hour), style = MaterialTheme.typography.labelMedium)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = onMinus, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp), shape = RoundedCornerShape(8.dp)) { Text("-") }
        FilledTonalButton(onClick = onPlus, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp), shape = RoundedCornerShape(8.dp)) { Text("+") }
      }
    }
  }
}

@Composable
private fun ExemptAppsPickerDialog(
  selectedPackages: Set<String>,
  onToggle: (String) -> Unit,
  onClearAll: () -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val apps by produceState(initialValue = emptyList<InstalledAppInfo>()) {
    value = withContext(Dispatchers.IO) { UsageStatsHelper.getInstalledLaunchableApps(context) }
  }
  var query by remember { mutableStateOf("") }
  val filtered = remember(apps, query) { apps.filter { it.appName.contains(query, ignoreCase = true) } }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("İstisna Uygulamalar") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Uygulama ara...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
          items(filtered, key = { it.packageName }) { app ->
            val checked = selectedPackages.contains(app.packageName)
            Row(modifier = Modifier.fillMaxWidth().clickable { onToggle(app.packageName) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = checked, onCheckedChange = { onToggle(app.packageName) })
              Spacer(modifier = Modifier.width(8.dp))
              Text(app.appName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    },
    dismissButton = { if (selectedPackages.isNotEmpty()) TextButton(onClick = onClearAll) { Text("Tümünü Temizle") } },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Tamam") } }
  )
}

@Composable
private fun StatusPill(isReady: Boolean, triggeredToday: Boolean, isSnoozed: Boolean, isVacation: Boolean) {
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
    isVacation -> "Donduruldu"
    triggeredToday -> "Tamamlandı"
    isSnoozed -> "Ertelendi"
    isReady -> "Aktif"
    else -> "Beklemede"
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

private fun formatFriendlyDuration(totalSeconds: Long): String {
  val h = totalSeconds / 3600
  val m = (totalSeconds % 3600) / 60
  val s = totalSeconds % 60
  return when {
    h > 0 -> "$h sa $m dk $s sn"
    m > 0 -> "$m dk $s sn"
    else -> "$s sn"
  }
}

private fun formatTargetLabel(minutes: Int): String {
  val h = minutes / 60
  val m = minutes % 60
  return when {
    h > 0 && m == 0 -> "$h saat"
    h > 0 -> "$h sa $m dk"
    else -> "$m dk"
  }
}
