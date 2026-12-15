package com.hann.autoultrasaver

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hann.autoultrasaver.ui.theme.AutoUltraSaverTheme
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean

class MindfulPauseActivity : ComponentActivity() {

  companion object {
    const val EXTRA_TARGET_PACKAGE = "mindful_target_package"
    const val EXTRA_STRICT_UNLOCK_MODE = "mindful_strict_unlock_mode"
    const val EXTRA_TIME_UP_MODE = "mindful_time_up_mode"
    const val EXTRA_GRACE_MINUTES = "mindful_grace_minutes"
    const val EXTRA_TIME_UP_END_MS = "mindful_time_up_end_ms"

    fun computeRemainingTimeUpSeconds(endMs: Long, nowMs: Long): Int {
      if (endMs <= nowMs) return 0
      return ((endMs - nowMs + 999L) / 1000L)
        .toInt()
        .coerceIn(0, MindfulPauseHelper.TIME_UP_LOCK_SECONDS)
    }
  }

  private val intentionalExit = AtomicBoolean(false)
  private val mainHandler = Handler(Looper.getMainLooper())
  private val reopenTimeUpRunnable = Runnable {
    if (!MindfulPauseHelper.isOverlayActive &&
      !intentionalExit.get() &&
      isTimeUpModeState &&
      System.currentTimeMillis() < timeUpEndMsState
    ) {
      reopenTimeUpOverlay()
    }
  }
  private var targetPackage by mutableStateOf("")
  private var appLabelState by mutableStateOf("")
  private var pauseSecondsState by mutableIntStateOf(MindfulPauseHelper.DEFAULT_PAUSE_SECONDS)
  private var sleepGateBoostedState by mutableStateOf(false)
  private var strictUnlockModeState by mutableStateOf(false)
  private var alternativeIdState by mutableStateOf(MindfulAlternativeId.DRINK_WATER)
  private var isTimeUpModeState by mutableStateOf(false)
  private var graceMinutesState by mutableIntStateOf(5)
  private var timeUpEndMsState by mutableLongStateOf(0L)
  private var remainingPauseSecondsRef: Int = MindfulPauseHelper.DEFAULT_PAUSE_SECONDS
  private var intentSeq by mutableIntStateOf(0)

  private fun refreshDynamicPauseContext(strictIntentFlag: Boolean = false) {
    val appCtx = applicationContext
    val basePauseSeconds = SaverPrefs.getMindfulPauseSeconds(appCtx)
    val cal = Calendar.getInstance()
    val strictActive = strictIntentFlag || SaverPrefs.isUnlockStrictMindfulActiveToday(appCtx)
    strictUnlockModeState = strictActive
    val effectiveSeconds = MindfulPauseHelper.computeEffectivePauseSeconds(
      baseSeconds = basePauseSeconds,
      sleepGateEnabled = SaverPrefs.isSleepGateEnabled(appCtx),
      sleepGateHour = SaverPrefs.getSleepGateHour(appCtx),
      sleepGateMinute = SaverPrefs.getSleepGateMinute(appCtx),
      currentHour = cal.get(Calendar.HOUR_OF_DAY),
      currentMinute = cal.get(Calendar.MINUTE),
      strictUnlockOverrideActive = strictActive
    )
    pauseSecondsState = effectiveSeconds
    remainingPauseSecondsRef = effectiveSeconds
    val sleepOnly = MindfulPauseHelper.computeEffectivePauseSeconds(
      baseSeconds = basePauseSeconds,
      sleepGateEnabled = SaverPrefs.isSleepGateEnabled(appCtx),
      sleepGateHour = SaverPrefs.getSleepGateHour(appCtx),
      sleepGateMinute = SaverPrefs.getSleepGateMinute(appCtx),
      currentHour = cal.get(Calendar.HOUR_OF_DAY),
      currentMinute = cal.get(Calendar.MINUTE),
      strictUnlockOverrideActive = false
    )
    sleepGateBoostedState = sleepOnly > basePauseSeconds
    alternativeIdState = MindfulPauseHelper.suggestAlternativeAction(
      daySeed = cal.get(Calendar.DAY_OF_YEAR),
      hour = cal.get(Calendar.HOUR_OF_DAY)
    )
  }

  private fun applyIntentState(
    incoming: Intent?,
    isNewIntent: Boolean,
    shouldVibrateOnTimeUp: Boolean = true
  ) {
    val newPkg = incoming?.getStringExtra(EXTRA_TARGET_PACKAGE) ?: ""
    val newTimeUp = incoming?.getBooleanExtra(EXTRA_TIME_UP_MODE, false) == true
    val newGraceMin = (incoming?.getIntExtra(EXTRA_GRACE_MINUTES, 5) ?: 5).coerceAtLeast(1)
    val requestedEndMs = incoming?.getLongExtra(EXTRA_TIME_UP_END_MS, 0L) ?: 0L

    if (isNewIntent && isTimeUpModeState && newTimeUp && newPkg == targetPackage &&
      System.currentTimeMillis() < timeUpEndMsState
    ) {
      // Same active 10s Time-Up warning being re-brought to foreground; keep original deadline
      applyImmersiveStickySystemBars(window)
      return
    }

    intentionalExit.set(false)
    if (newPkg.isNotBlank()) {
      targetPackage = newPkg
      appLabelState = resolveAppLabel(newPkg)
    }
    isTimeUpModeState = newTimeUp
    if (newTimeUp) {
      graceMinutesState = newGraceMin
      val now = System.currentTimeMillis()
      val resolvedEndMs = if (requestedEndMs > now) {
        requestedEndMs
      } else {
        MindfulPauseHelper.startTimeUpLockout(targetPackage, newGraceMin, now, applicationContext)
      }
      timeUpEndMsState = resolvedEndMs
      UltraSaverAccessibilityService.syncTemporaryWatchAllPackages(applicationContext)
      if (shouldVibrateOnTimeUp) {
        vibrateTimeUpAlert()
      }
    } else {
      timeUpEndMsState = 0L
      refreshDynamicPauseContext(incoming?.getBooleanExtra(EXTRA_STRICT_UNLOCK_MODE, false) == true)
    }
    if (isNewIntent) {
      intentSeq += 1
    }
  }

  private fun reopenTimeUpOverlay() {
    val reopen = MindfulPauseHelper.buildTimeUpIntent(
      context = applicationContext,
      packageName = targetPackage,
      graceMinutes = graceMinutesState,
      timeUpEndMs = timeUpEndMsState
    )
    try {
      val a11y = UltraSaverAccessibilityService.instance
      if (a11y != null) {
        a11y.startActivity(reopen)
      } else {
        startActivity(reopen)
      }
    } catch (_: Exception) {
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setFinishOnTouchOutside(false)
    enableEdgeToEdge()
    applyImmersiveStickySystemBars(window)
    MindfulPauseHelper.isOverlayActive = true

    applyIntentState(intent, isNewIntent = false, shouldVibrateOnTimeUp = savedInstanceState == null)
    val appCtx = applicationContext
    val s = AppStrings.fromContext(appCtx)
    val themeMode = SaverPrefs.getThemeMode(appCtx)
    val amoledDark = SaverPrefs.isAmoledDarkMode(appCtx)
    val accentIndex = SaverPrefs.getAccentColorIndex(appCtx)
    val customAccent = SaverPrefs.getCustomAccentColor(appCtx)

    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        // Back gesture/button is strictly disabled on both Mindful Pause and 10s Time-Up warning
        applyImmersiveStickySystemBars(window)
      }
    })

    setContent {
      AutoUltraSaverTheme(
        themeMode = themeMode,
        amoledDark = amoledDark,
        accentIndex = accentIndex,
        customAccentArgb = customAccent
      ) {
        val layoutDir = if (s.localeTag == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(
          LocalAppStrings provides s,
          LocalLayoutDirection provides layoutDir
        ) {
          if (isTimeUpModeState) {
            MindfulTimeUpScreen(
              appName = appLabelState,
              graceMinutes = graceMinutesState,
              timeUpEndMs = timeUpEndMsState,
              resetKey = intentSeq,
              onTimeUpFinished = {
                stepBackToHome()
              }
            )
          } else {
            MindfulPauseScreen(
              appName = appLabelState,
              pauseSeconds = pauseSecondsState,
              sleepGateBoosted = sleepGateBoostedState,
              strictUnlockMode = strictUnlockModeState,
              alternativeId = alternativeIdState,
              resetKey = intentSeq,
              onRemainingChanged = { remainingPauseSecondsRef = it },
              onStepBack = {
                SaverPrefs.incrementMindfulStepBacksToday(appCtx)
                BackgroundWork.run { MonitorScheduler.evaluateAndRewardDailyQuestIfNeeded(appCtx) }
                stepBackToHome()
              },
              onAcceptAlternative = {
                SaverPrefs.incrementMindfulStepBacksToday(appCtx)
                SaverPrefs.addPawPoints(appCtx, 5)
                BackgroundWork.run { MonitorScheduler.evaluateAndRewardDailyQuestIfNeeded(appCtx) }
                stepBackToHome()
              },
              onContinue = { minutes ->
                intentionalExit.set(true)
                mainHandler.removeCallbacks(reopenTimeUpRunnable)
                MindfulPauseHelper.grantGracePeriod(targetPackage, graceMs = minutes * 60_000L, context = appCtx)
                MindfulPauseHelper.scheduleGraceEndReminder(appCtx, targetPackage, appLabelState, minutes)
                MindfulPauseHelper.isOverlayActive = false
                finishAndRemoveTask()
              }
            )
          }
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    MindfulPauseHelper.isOverlayActive = true
  }

  override fun onResume() {
    super.onResume()
    mainHandler.removeCallbacks(reopenTimeUpRunnable)
    applyImmersiveStickySystemBars(window)
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) {
      applyImmersiveStickySystemBars(window)
    }
  }

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    if (intentionalExit.get()) return
    val now = System.currentTimeMillis()
    if (isTimeUpModeState && now < timeUpEndMsState) {
      // User tried to minimize/escape the 10s Time-Up warning — bring it right back
      reopenTimeUpOverlay()
      mainHandler.removeCallbacks(reopenTimeUpRunnable)
      mainHandler.postDelayed(reopenTimeUpRunnable, 220L)
      return
    }
    if (!isTimeUpModeState) {
      // User tried to leave Mindful Pause without explicitly continuing — redirect to Home
      // and clear debounce so returning to the protected app immediately re-triggers Mindful Pause.
      MindfulPauseHelper.clearLaunchDebounce()
      stepBackToHome()
    }
  }

  override fun onStop() {
    MindfulPauseHelper.isOverlayActive = false
    super.onStop()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    applyIntentState(intent, isNewIntent = true)
  }

  override fun onDestroy() {
    mainHandler.removeCallbacks(reopenTimeUpRunnable)
    MindfulPauseHelper.isOverlayActive = false
    if (isTimeUpModeState && (intentionalExit.get() || System.currentTimeMillis() >= timeUpEndMsState)) {
      MindfulPauseHelper.clearTimeUpLockout(targetPackage, applicationContext)
      UltraSaverAccessibilityService.syncTemporaryWatchAllPackages(applicationContext)
    }
    super.onDestroy()
  }

  private fun stepBackToHome() {
    intentionalExit.set(true)
    mainHandler.removeCallbacks(reopenTimeUpRunnable)
    MindfulPauseHelper.isOverlayActive = false
    if (isTimeUpModeState) {
      MindfulPauseHelper.clearTimeUpLockout(targetPackage, applicationContext)
      UltraSaverAccessibilityService.syncTemporaryWatchAllPackages(applicationContext)
    }
    try {
      UltraSaverAccessibilityService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    } catch (_: Exception) {
    }
    try {
      startActivity(
        Intent(Intent.ACTION_MAIN).apply {
          addCategory(Intent.CATEGORY_HOME)
          flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
      )
    } catch (_: Exception) {
    }
    finishAndRemoveTask()
  }

  private fun vibrateTimeUpAlert() {
    try {
      val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
      }
      vibrator.vibrate(VibrationEffect.createOneShot(240L, VibrationEffect.DEFAULT_AMPLITUDE))
    } catch (_: Exception) {
    }
  }

  private fun resolveAppLabel(pkg: String): String {
    if (pkg.isBlank()) return ""
    return try {
      val pm = packageManager
      val info = pm.getApplicationInfo(pkg, 0)
      pm.getApplicationLabel(info).toString()
    } catch (_: Exception) {
      pkg.substringAfterLast('.')
    }
  }
}

@Composable
private fun MindfulTimeUpScreen(
  appName: String,
  graceMinutes: Int,
  timeUpEndMs: Long,
  resetKey: Int,
  onTimeUpFinished: () -> Unit
) {
  BackHandler(enabled = true) {
    // Back gesture/button strictly blocked during 10s Time-Up warning
  }
  val s = LocalAppStrings.current
  var remaining by remember(timeUpEndMs, resetKey) {
    mutableIntStateOf(
      MindfulPauseActivity.computeRemainingTimeUpSeconds(timeUpEndMs, System.currentTimeMillis())
        .coerceAtLeast(1)
    )
  }

  LaunchedEffect(timeUpEndMs, resetKey) {
    while (true) {
      val left = MindfulPauseActivity.computeRemainingTimeUpSeconds(timeUpEndMs, System.currentTimeMillis())
      remaining = left
      if (left <= 0) {
        onTimeUpFinished()
        break
      }
      delay(250L)
    }
  }

  val isLifecycleActive = rememberIsLifecycleActive()
  val pulseScaleState: State<Float> = if (isLifecycleActive) {
    val infinite = rememberInfiniteTransition(label = "timeUpPulse")
    infinite.animateFloat(
      initialValue = 0.90f,
      targetValue = 1.12f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "timeUpPulseScale"
    )
  } else {
    remember { mutableFloatStateOf(1f) }
  }

  val urgentRed = Color(0xFFEF4444)
  val urgentSoft = Color(0xFFFCA5A5)
  val bgTop = Color(0xFF1A090B)
  val bgBottom = Color(0xFF090405)
  val progress = (remaining.toFloat() / MindfulPauseHelper.TIME_UP_LOCK_SECONDS.toFloat()).coerceIn(0f, 1f)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
      .systemBarsPadding()
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = urgentRed.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, urgentRed.copy(alpha = 0.65f))
      ) {
        Text(
          text = "⏱ ${s.mindfulTimeUpBadge}",
          color = Color(0xFFFEE2E2),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
        )
      }

      Spacer(modifier = Modifier.height(28.dp))

      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(180.dp)
      ) {
        Box(
          modifier = Modifier
            .size(160.dp)
            .graphicsLayer {
              val sc = pulseScaleState.value
              scaleX = sc
              scaleY = sc
            }
            .clip(CircleShape)
            .background(urgentRed.copy(alpha = 0.22f))
        )
        Surface(
          modifier = Modifier.size(116.dp),
          shape = CircleShape,
          color = urgentRed.copy(alpha = 0.30f),
          border = BorderStroke(2.5.dp, urgentRed)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = "${remaining}s",
              color = Color.White,
              fontSize = 36.sp,
              fontWeight = FontWeight.ExtraBold
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))

      Text(
        text = s.mindfulTimeUpTitleFmt(graceMinutes),
        color = Color.White,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = s.mindfulTimeUpBodyFmt(appName.ifBlank { s.appName }),
        color = Color.White.copy(alpha = 0.84f),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(20.dp))

      LinearProgressIndicator(
        progress = { progress },
        color = urgentRed,
        trackColor = Color.White.copy(alpha = 0.14f),
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
        modifier = Modifier
          .fillMaxWidth()
          .height(8.dp)
          .clip(RoundedCornerShape(4.dp))
      )

      Spacer(modifier = Modifier.height(18.dp))

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, urgentSoft.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = "🔒 ${s.mindfulTimeUpNoBypassHint}",
          color = Color(0xFFFECACA),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Medium,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
      }

      Spacer(modifier = Modifier.height(24.dp))

      // Non-interactive locked status button (no close/continue allowed for 10 seconds)
      OutlinedButton(
        onClick = {},
        enabled = false,
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, urgentRed.copy(alpha = 0.35f)),
        colors = ButtonDefaults.outlinedButtonColors(
          disabledContentColor = Color.White.copy(alpha = 0.78f)
        )
      ) {
        Text(
          text = s.mindfulTimeUpLockedBtnFmt(remaining),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun MindfulPauseScreen(
  appName: String,
  pauseSeconds: Int,
  sleepGateBoosted: Boolean,
  strictUnlockMode: Boolean,
  alternativeId: MindfulAlternativeId,
  resetKey: Int,
  onRemainingChanged: (Int) -> Unit,
  onStepBack: () -> Unit,
  onAcceptAlternative: () -> Unit,
  onContinue: (Int) -> Unit
) {
  BackHandler(enabled = true) {
    // Back button/gesture blocked to prevent bypassing Mindful Pause
  }
  val s = LocalAppStrings.current
  val rawPrimary = MaterialTheme.colorScheme.primary
  // Always ensure readable contrast on the dark Mindful Pause backdrop even when Light theme is active
  val primary = remember(rawPrimary) {
    if (rawPrimary.luminance() < 0.25f) lerp(rawPrimary, Color.White, 0.42f) else rawPrimary
  }
  val onPrimaryCta = remember(primary) {
    if (primary.luminance() > 0.52f) Color(0xFF0B0F17) else Color.White
  }
  val intentOptions = remember(strictUnlockMode) {
    MindfulPauseHelper.effectiveIntentOptionsMinutes(strictUnlockMode)
  }
  var remaining by remember(pauseSeconds, resetKey) { mutableIntStateOf(pauseSeconds) }
  var selectedIntentMinutes by remember(resetKey, strictUnlockMode) {
    mutableIntStateOf(if (strictUnlockMode) intentOptions.first() else 5)
  }

  LaunchedEffect(pauseSeconds, resetKey) {
    remaining = pauseSeconds
    onRemainingChanged(remaining)
    while (remaining > 0) {
      delay(1000L)
      remaining -= 1
      onRemainingChanged(remaining)
    }
  }

  val isLifecycleActive = rememberIsLifecycleActive()
  val breathScaleState: State<Float> = if (isLifecycleActive) {
    val infinite = rememberInfiniteTransition(label = "mindfulBreath")
    infinite.animateFloat(
      initialValue = 0.86f,
      targetValue = 1.14f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 2500, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "breathScale"
    )
  } else {
    remember { mutableFloatStateOf(1f) }
  }

  val bgTop = Color(0xFF0A0F14)
  val bgBottom = Color(0xFF05070A)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
      .systemBarsPadding()
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = primary.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, primary.copy(alpha = 0.45f))
      ) {
        Text(
          text = s.mindfulPauseTitle,
          color = Color.White,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(164.dp)
        ) {
          Box(
            modifier = Modifier
              .size(144.dp)
              .graphicsLayer {
                val sc = breathScaleState.value
                scaleX = sc
                scaleY = sc
              }
              .clip(CircleShape)
              .background(primary.copy(alpha = 0.22f))
          )
          Surface(
            modifier = Modifier.size(104.dp),
            shape = CircleShape,
            color = primary.copy(alpha = 0.28f),
            border = BorderStroke(2.dp, primary.copy(alpha = 0.85f))
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = if (remaining > 0) "${remaining}s" else "✓",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }

        Text(
          text = s.mindfulPausePromptTitle,
          color = Color.White,
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center
        )

        Text(
          text = s.mindfulPausePromptBodyFmt(appName.ifBlank { s.appName }),
          color = Color.White.copy(alpha = 0.78f),
          style = MaterialTheme.typography.bodyLarge,
          textAlign = TextAlign.Center
        )

        if (strictUnlockMode) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFFEF4444).copy(alpha = 0.22f),
            border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.55f))
          ) {
            Text(
              text = "🔓 ${s.unlockBudgetStrictBadge}",
              color = Color(0xFFFEE2E2),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
          }
        }

        if (sleepGateBoosted) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFF6366F1).copy(alpha = 0.2f),
            border = BorderStroke(1.dp, Color(0xFF818CF8).copy(alpha = 0.45f))
          ) {
            Text(
              text = "🌙 ${s.sleepGateTitle}",
              color = Color(0xFFE0E7FF),
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
          }
        }

        // 5.5 Alternative Action Suggestion Card
        val altText = when (alternativeId) {
          MindfulAlternativeId.DRINK_WATER -> s.mindfulAltWater
          MindfulAlternativeId.DEEP_BREATH -> s.mindfulAltBreath
          MindfulAlternativeId.EYE_REST_20_20 -> s.mindfulAltEyeRest
          MindfulAlternativeId.QUICK_STRETCH -> s.mindfulAltStretch
          MindfulAlternativeId.READ_TWO_PAGES -> s.mindfulAltRead
          MindfulAlternativeId.TIDY_DESK -> s.mindfulAltTidy
        }
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color.White.copy(alpha = 0.07f),
          border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = "✨ ${s.mindfulAltTitle}",
              color = primary,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = altText,
              color = Color.White.copy(alpha = 0.9f),
              style = MaterialTheme.typography.bodyMedium
            )
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = primary.copy(alpha = 0.22f),
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onAcceptAlternative() }
            ) {
              Text(
                text = s.mindfulAltAcceptBtn,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
              )
            }
          }
        }
      }

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // 2.1 Intent Declaration Chips (2m / 5m / 10m)
        Text(
          text = s.mindfulIntentLabel,
          color = Color.White.copy(alpha = 0.7f),
          style = MaterialTheme.typography.labelMedium
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          intentOptions.forEach { mins ->
            val selected = selectedIntentMinutes == mins
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (selected) primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
              border = BorderStroke(
                1.dp,
                if (selected) primary else Color.White.copy(alpha = 0.16f)
              ),
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable { selectedIntentMinutes = mins }
            ) {
              Text(
                text = s.mindfulIntentMinFmt(mins),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 8.dp)
              )
            }
          }
        }

        Button(
          onClick = onStepBack,
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = primary,
            contentColor = onPrimaryCta
          )
        ) {
          Text(
            text = s.mindfulPauseStepBackBtn,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        OutlinedButton(
          onClick = { onContinue(selectedIntentMinutes) },
          enabled = remaining == 0,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(
            1.dp,
            if (remaining == 0) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f)
          ),
          colors = ButtonDefaults.outlinedButtonColors(
            contentColor = Color.White,
            disabledContentColor = Color.White.copy(alpha = 0.45f)
          )
        ) {
          Text(
            text = if (remaining > 0) {
              s.mindfulPauseWaitFmt(remaining)
            } else {
              "${s.mindfulPauseContinueBtn} (${s.mindfulIntentMinFmt(selectedIntentMinutes)})"
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
      }
    }
  }
}
