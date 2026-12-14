package com.hann.autoultrasaver

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hann.autoultrasaver.ui.theme.AutoUltraSaverTheme
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

class CountdownActivity : ComponentActivity() {

  companion object {
    const val EXTRA_FORCE_ULTRA = "force_ultra"
    const val EXTRA_TRIGGER_REASON = "trigger_reason"
    const val EXTRA_PREVIEW_MODE = "preview_mode"

    @Volatile
    var isActive: Boolean = false
      private set
  }

  private val actionHandled = AtomicBoolean(false)
  private var toneGenerator: ToneGenerator? = null
  private val mainHandler = Handler(Looper.getMainLooper())
  private val releaseToneRunnable = Runnable { releaseToneGenerator() }
  private var forceUltraState by mutableStateOf(false)
  private var previewModeState by mutableStateOf(false)
  private var triggerReasonState by mutableStateOf("")
  private var launchSeq by mutableIntStateOf(0)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    isActive = true
    enableEdgeToEdge()

    if (SaverPrefs.isCountdownVibrateEnabled(this)) vibrateSubtle()
    if (SaverPrefs.isCountdownSoundEnabled(this)) playSubtleTone()

    val appCtx = applicationContext
    val s = AppStrings.fromContext(appCtx)
    forceUltraState = intent.getBooleanExtra(EXTRA_FORCE_ULTRA, false)
    previewModeState = intent.getBooleanExtra(EXTRA_PREVIEW_MODE, false)
    triggerReasonState = intent.getStringExtra(EXTRA_TRIGGER_REASON) ?: s.countdownReasonLimit
    val customMessage = SaverPrefs.getCustomCountdownMessage(appCtx)
    val totalSec = SaverPrefs.getCountdownSeconds(this)
    val snoozeMin = SaverPrefs.getSnoozeStepMinutes(this)
    val canSnooze = SaverPrefs.canSnoozeToday(this)
    val holdToSnooze = SaverPrefs.isHoldToSnooze(this)
    val focusLockMode = SaverPrefs.getFocusLockMode(this)
    val focusLockPin = SaverPrefs.getFocusLockPin(this)
    val themeMode = SaverPrefs.getThemeMode(this)
    val amoledDark = SaverPrefs.isAmoledDarkMode(this)
    val accentIndex = SaverPrefs.getAccentColorIndex(this)
    val customAccent = SaverPrefs.getCustomAccentColor(this)

    setContent {
      AutoUltraSaverTheme(
        themeMode = themeMode,
        amoledDark = amoledDark,
        accentIndex = accentIndex,
        customAccentArgb = customAccent
      ) {
        val layoutDir = if (s.localeTag == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
        val forceUltra = forceUltraState
        val previewMode = previewModeState
        val isUltra = forceUltra || SaverPrefs.getSaverMode(appCtx) == 0
        val modeTitle = if (isUltra) OemBatterySaver.ultraFeatureLabel(english = s.isEnglish) else s.normalSaverBtn
        CompositionLocalProvider(
          LocalAppStrings provides s,
          LocalLayoutDirection provides layoutDir
        ) {
          Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
          ) {
            CountdownWarningScreen(
              modeTitle = modeTitle,
              reasonText = triggerReasonState,
              customMessage = customMessage,
              totalSeconds = totalSec,
              snoozeMinutes = snoozeMin,
              canSnooze = canSnooze,
              holdToSnooze = holdToSnooze,
              focusLockMode = focusLockMode,
              focusLockPin = focusLockPin,
              resetKey = launchSeq,
            onSnooze = {
              if (previewMode) {
                finish()
                return@CountdownWarningScreen
              }
              if (!actionHandled.compareAndSet(false, true)) return@CountdownWarningScreen
              val ok = SaverPrefs.snoozeMinutes(appCtx, snoozeMin)
              if (ok) {
                NotificationHelper.cancelCountdown(appCtx)
                MonitorScheduler.cancelDelayedTrigger(appCtx)
                MonitorScheduler.scheduleNextCheck(appCtx, snoozeMin * 60_000L)
                BackgroundWork.run { UltraSaverWidgetProvider.updateAll(appCtx) }
                finish()
              } else {
                actionHandled.set(false)
              }
            },
            onTriggerNow = {
              if (previewMode) {
                finish()
                return@CountdownWarningScreen
              }
              if (!actionHandled.compareAndSet(false, true)) return@CountdownWarningScreen
              BackgroundWork.run {
                NotificationHelper.cancelCountdown(appCtx)
                MonitorScheduler.cancelDelayedTrigger(appCtx)
                SaverPrefs.markTriggeredToday(appCtx)
                if (forceUltra) {
                  UltraSaverAccessibilityService.triggerUltraBatterySaver(appCtx)
                } else {
                  UltraSaverAccessibilityService.triggerConfiguredSaver(appCtx)
                }
                UltraSaverWidgetProvider.updateAll(appCtx)
              }
              finish()
            }
          )
          }
        }
      }
    }
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val s = AppStrings.fromContext(applicationContext)
    actionHandled.set(false)
    forceUltraState = intent.getBooleanExtra(EXTRA_FORCE_ULTRA, false)
    previewModeState = intent.getBooleanExtra(EXTRA_PREVIEW_MODE, false)
    triggerReasonState = intent.getStringExtra(EXTRA_TRIGGER_REASON) ?: s.countdownReasonLimit
    launchSeq += 1
  }

  override fun onStart() {
    super.onStart()
    isActive = true
  }

  override fun onStop() {
    super.onStop()
    isActive = false
  }

  override fun onDestroy() {
    isActive = false
    mainHandler.removeCallbacks(releaseToneRunnable)
    releaseToneGenerator()
    super.onDestroy()
  }

  private fun vibrateSubtle() {
    try {
      val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
      }
      vibrator.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
    } catch (_: Exception) {
    }
  }

  private fun playSubtleTone() {
    try {
      releaseToneGenerator()
      val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
      toneGenerator = tg
      tg.startTone(ToneGenerator.TONE_PROP_BEEP, 220)
      mainHandler.postDelayed(releaseToneRunnable, 350L)
    } catch (_: Exception) {
      releaseToneGenerator()
    }
  }

  private fun releaseToneGenerator() {
    try {
      toneGenerator?.release()
    } catch (_: Exception) {
    } finally {
      toneGenerator = null
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CountdownWarningScreen(
  modeTitle: String,
  reasonText: String,
  customMessage: String,
  totalSeconds: Int,
  snoozeMinutes: Int,
  canSnooze: Boolean,
  holdToSnooze: Boolean,
  focusLockMode: Int,
  focusLockPin: String,
  resetKey: Int = 0,
  onSnooze: () -> Unit,
  onTriggerNow: () -> Unit
) {
  var secondsLeft by remember(totalSeconds, resetKey) { mutableIntStateOf(totalSeconds) }
  var showFocusChallenge by remember(resetKey) { mutableStateOf(false) }
  var isBiometricPending by remember(resetKey) { mutableStateOf(false) }
  val isAuthPaused = showFocusChallenge || isBiometricPending
  val s = LocalAppStrings.current
  val context = LocalContext.current

  LaunchedEffect(isAuthPaused, resetKey) {
    while (secondsLeft > 0 && !isAuthPaused) {
      delay(1000L)
      secondsLeft -= 1
    }
    if (secondsLeft <= 0 && !isAuthPaused) {
      onTriggerNow()
    }
  }

  val baseAccent = MaterialTheme.colorScheme.primary
  val isUrgent = secondsLeft <= 3
  val accentColor by animateColorAsState(
    targetValue = if (isUrgent) Color(0xFFEF4444) else baseAccent,
    animationSpec = tween(320),
    label = "countdown_accent"
  )
  val endAccent = MaterialTheme.colorScheme.tertiary

  val isLifecycleActive = rememberIsLifecycleActive() && !isAuthPaused
  val pulseState: State<Float> = if (isLifecycleActive) {
    val pulseTransition = rememberInfiniteTransition(label = "countdown_pulse")
    pulseTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = if (isUrgent) 700 else 1250, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "countdown_pulse_val"
    )
  } else {
    remember { mutableFloatStateOf(0.35f) }
  }

  val cardEntrance = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    cardEntrance.animateTo(
      1f,
      animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
    )
  }

  val bgColor = MaterialTheme.colorScheme.background

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bgColor)
  ) {
    // Lifecycle-gated ambient warning glow (cached brush + GPU transform, zero per-frame allocations)
    val glowColor = if (isUrgent) Color(0xFFEF4444) else baseAccent
    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          val pulse = pulseState.value
          val s = 0.94f + pulse * 0.14f
          scaleX = s
          scaleY = s
          transformOrigin = TransformOrigin(0.5f, 0.34f)
          alpha = (if (isUrgent) 0.65f else 0.45f) + pulse * (if (isUrgent) 0.35f else 0.30f)
        }
        .drawWithCache {
          val brush = Brush.radialGradient(
            colors = listOf(
              glowColor.copy(alpha = 0.34f),
              glowColor.copy(alpha = 0.09f),
              Color.Transparent
            ),
            center = Offset(size.width * 0.5f, size.height * 0.34f),
            radius = size.maxDimension * 0.54f
          )
          onDrawBehind {
            drawRect(brush = brush)
          }
        }
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .systemBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      OutlinedCard(
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.32f)),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            val e = cardEntrance.value
            alpha = e
            scaleX = 0.94f + 0.06f * e
            scaleY = 0.94f + 0.06f * e
          }
      ) {
        Column(
          modifier = Modifier.padding(26.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = accentColor.copy(alpha = 0.14f),
            modifier = Modifier.size(44.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp)
              )
            }
          }
          Text(
            text = modeTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
          )
          Text(
            text = reasonText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
          )
          if (customMessage.isNotBlank()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            ) {
              Text(
                text = customMessage,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
              )
            }
          }

          val targetFraction = secondsLeft.toFloat() / totalSeconds.coerceAtLeast(1).toFloat()
          val animatedFractionState = animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = tween(420, easing = FastOutSlowInEasing),
            label = "countdown_ring"
          )

          val density = LocalDensity.current
          val trackStroke = remember(density) { Stroke(width = with(density) { 10.dp.toPx() }, cap = StrokeCap.Round) }
          val haloStroke = remember(density) { Stroke(width = with(density) { 18.dp.toPx() }, cap = StrokeCap.Round) }
          val innerStroke = remember(density) { Stroke(width = with(density) { 1.5.dp.toPx() }) }
          val trackColor = MaterialTheme.colorScheme.surfaceVariant
          val arcBrush = remember(accentColor, endAccent) {
            Brush.sweepGradient(listOf(accentColor, endAccent, accentColor))
          }

          Box(contentAlignment = Alignment.Center, modifier = Modifier.size(156.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val pulse = pulseState.value
              val pad = haloStroke.width / 2f + 4.dp.toPx()
              val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
              val topLeft = Offset(pad, pad)
              val cx = size.width / 2f
              val cy = size.height / 2f

              // Outer pulsing halo
              drawCircle(
                color = accentColor.copy(alpha = 0.08f + pulse * 0.12f),
                radius = (size.minDimension / 2f) * (0.90f + pulse * 0.09f),
                center = Offset(cx, cy)
              )
              // Track
              drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = trackStroke
              )
              // Inner hairline ring
              val innerPad = pad + 11.dp.toPx()
              drawArc(
                color = trackColor.copy(alpha = 0.55f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(innerPad, innerPad),
                size = Size(size.width - innerPad * 2f, size.height - innerPad * 2f),
                style = innerStroke
              )
              val sweep = 360f * animatedFractionState.value.coerceIn(0f, 1f)
              // Soft glow under active arc
              drawArc(
                color = accentColor.copy(alpha = 0.16f + pulse * 0.14f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = haloStroke
              )
              // Active arc
              drawArc(
                brush = arcBrush,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = trackStroke
              )
              // Luminous orb at arc tip
              if (sweep > 4f) {
                val rad = Math.toRadians((-90f + sweep).toDouble())
                val r = arcSize.width / 2f
                val tipX = cx + (kotlin.math.cos(rad) * r).toFloat()
                val tipY = cy + (kotlin.math.sin(rad) * r).toFloat()
                drawCircle(
                  color = accentColor.copy(alpha = 0.35f + pulse * 0.25f),
                  radius = 9.dp.toPx(),
                  center = Offset(tipX, tipY)
                )
                drawCircle(
                  color = Color.White.copy(alpha = 0.92f),
                  radius = 4.dp.toPx(),
                  center = Offset(tipX, tipY)
                )
              }
            }
            AnimatedContent(
              targetState = secondsLeft,
              transitionSpec = {
                (fadeIn(tween(140)) + scaleIn(initialScale = 1.18f, animationSpec = tween(180))) togetherWith
                  (fadeOut(tween(100)) + scaleOut(targetScale = 0.86f, animationSpec = tween(120)))
              },
              label = "countdown_number"
            ) { sec ->
              Text(
                text = "$sec",
                style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = accentColor
              )
            }
          }

          LinearProgressIndicator(
            progress = { animatedFractionState.value },
            color = accentColor,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp))
          )

        val effectiveCanSnooze = canSnooze && focusLockMode != 3
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (effectiveCanSnooze && holdToSnooze) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                  onClick = {},
                  onLongClick = {
                    when (focusLockMode) {
                      0 -> onSnooze()
                      3 -> Toast.makeText(context, s.strictLockActiveToast, Toast.LENGTH_SHORT).show()
                      4 -> {
                        isBiometricPending = true
                        showSystemBiometricPrompt(
                          context = context,
                          title = s.focusUnlockTitle,
                          subtitle = s.biometricPromptSub,
                          cancelLabel = s.close,
                          onSuccess = {
                            isBiometricPending = false
                            onSnooze()
                          },
                          onUnavailable = {
                            isBiometricPending = false
                            Toast.makeText(context, s.biometricUnavailableToast, Toast.LENGTH_SHORT).show()
                          },
                          onDismiss = { isBiometricPending = false }
                        )
                      }
                      else -> showFocusChallenge = true
                    }
                  }
                )
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
              ) {
                Text(
                  text = s.holdToSnoozeBtnFmt(snoozeMinutes),
                  style = MaterialTheme.typography.labelLarge,
                  textAlign = TextAlign.Center,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          } else {
            OutlinedButton(
              onClick = {
                when (focusLockMode) {
                  0 -> onSnooze()
                  3 -> Toast.makeText(context, s.strictLockActiveToast, Toast.LENGTH_SHORT).show()
                  4 -> {
                    isBiometricPending = true
                    showSystemBiometricPrompt(
                      context = context,
                      title = s.focusUnlockTitle,
                      subtitle = s.biometricPromptSub,
                      cancelLabel = s.close,
                      onSuccess = {
                        isBiometricPending = false
                        onSnooze()
                      },
                      onUnavailable = {
                        isBiometricPending = false
                        Toast.makeText(context, s.biometricUnavailableToast, Toast.LENGTH_SHORT).show()
                      },
                      onDismiss = { isBiometricPending = false }
                    )
                  }
                  else -> showFocusChallenge = true
                }
              },
              enabled = effectiveCanSnooze,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
            ) {
              Text(
                text = when {
                  focusLockMode == 3 -> s.strictLockBlockedNotice
                  effectiveCanSnooze -> s.snoozeBtnFmt(snoozeMinutes)
                  else -> s.quotaReachedBtn
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
          Button(
            onClick = onTriggerNow,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = accentColor,
              contentColor = if (isUrgent) Color.White else MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
          ) {
            Text(s.switchNowBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
    }
  }

  if (showFocusChallenge) {
    FocusLockChallengeDialog(
      mode = focusLockMode,
      expectedPin = focusLockPin,
      onUnlocked = {
        showFocusChallenge = false
        onSnooze()
      },
      onDismiss = { showFocusChallenge = false }
    )
  }
}

@Composable
fun FocusLockChallengeDialog(
  mode: Int,
  expectedPin: String,
  onUnlocked: () -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val s = LocalAppStrings.current
  val (a, b) = remember { Random.nextInt(12, 49) to Random.nextInt(11, 39) }
  var input by remember { mutableStateOf("") }
  var wrongTick by remember { mutableIntStateOf(0) }
  val shakeOffset = remember { Animatable(0f) }

  LaunchedEffect(wrongTick) {
    if (wrongTick > 0) {
      val offsets = listOf(-18f, 18f, -12f, 12f, -6f, 0f)
      for (x in offsets) {
        shakeOffset.animateTo(x, animationSpec = tween(42))
      }
    }
  }

  val submit = {
    val ok = if (mode == 2) input == expectedPin else input.toIntOrNull() == (a + b)
    if (ok) {
      onUnlocked()
    } else {
      wrongTick += 1
      Toast.makeText(context, s.focusWrongAnswer, Toast.LENGTH_SHORT).show()
      input = ""
    }
  }

  AlertDialog(
    shape = RoundedCornerShape(24.dp),
    onDismissRequest = onDismiss,
    icon = {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        modifier = Modifier.size(44.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
          )
        }
      }
    },
    title = { Text(s.focusUnlockTitle, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.graphicsLayer { translationX = shakeOffset.value }
      ) {
        Text(
          text = if (mode == 2) s.focusPinPrompt else s.focusMathPromptFmt(a, b),
          style = MaterialTheme.typography.bodyMedium
        )
        OutlinedTextField(
          value = input,
          onValueChange = { if (it.length <= 6) input = it.filter { ch -> ch.isDigit() } },
          keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done
          ),
          keyboardActions = KeyboardActions(onDone = { submit() }),
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    confirmButton = {
      Button(
        shape = RoundedCornerShape(12.dp),
        onClick = submit
      ) {
        Text(s.unlockBtn)
      }
    }
  )
}
