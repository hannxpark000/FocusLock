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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    isActive = true
    enableEdgeToEdge()

    if (SaverPrefs.isCountdownVibrateEnabled(this)) vibrateSubtle()
    if (SaverPrefs.isCountdownSoundEnabled(this)) playSubtleTone()

    val forceUltra = intent.getBooleanExtra(EXTRA_FORCE_ULTRA, false)
    val previewMode = intent.getBooleanExtra(EXTRA_PREVIEW_MODE, false)
    val appCtx = applicationContext
    val s = AppStrings.fromContext(appCtx)
    val triggerReason = intent.getStringExtra(EXTRA_TRIGGER_REASON) ?: s.countdownReasonLimit
    val customMessage = SaverPrefs.getCustomCountdownMessage(appCtx)
    val isUltra = forceUltra || SaverPrefs.getSaverMode(this) == 0
    val modeTitle = if (isUltra) OemBatterySaver.ultraFeatureLabel(english = s.isEnglish) else s.normalSaverBtn
    val totalSec = SaverPrefs.getCountdownSeconds(this)
    val snoozeMin = SaverPrefs.getSnoozeStepMinutes(this)
    val canSnooze = SaverPrefs.canSnoozeToday(this)
    val holdToSnooze = SaverPrefs.isHoldToSnooze(this)
    val focusLockMode = SaverPrefs.getFocusLockMode(this)
    val focusLockPin = SaverPrefs.getFocusLockPin(this)
    val themeMode = SaverPrefs.getThemeMode(this)
    val amoledDark = SaverPrefs.isAmoledDarkMode(this)
    val accentIndex = SaverPrefs.getAccentColorIndex(this)

    setContent {
      AutoUltraSaverTheme(
        themeMode = themeMode,
        amoledDark = amoledDark,
        accentIndex = accentIndex
      ) {
        val layoutDir = if (s.localeTag == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(
          LocalAppStrings provides s,
          LocalLayoutDirection provides layoutDir
        ) {
          Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF064E3B)
          ) {
            CountdownWarningScreen(
              modeTitle = modeTitle,
              reasonText = triggerReason,
              customMessage = customMessage,
              totalSeconds = totalSec,
              snoozeMinutes = snoozeMin,
              canSnooze = canSnooze,
              holdToSnooze = holdToSnooze,
              focusLockMode = focusLockMode,
              focusLockPin = focusLockPin,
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
              NotificationHelper.cancelCountdown(appCtx)
              MonitorScheduler.cancelDelayedTrigger(appCtx)
              SaverPrefs.markTriggeredToday(appCtx)
              if (forceUltra) {
                UltraSaverAccessibilityService.triggerUltraBatterySaver(appCtx)
              } else {
                UltraSaverAccessibilityService.triggerConfiguredSaver(appCtx)
              }
              BackgroundWork.run { UltraSaverWidgetProvider.updateAll(appCtx) }
              finish()
            }
          )
          }
        }
      }
    }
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
  onSnooze: () -> Unit,
  onTriggerNow: () -> Unit
) {
  var secondsLeft by remember { mutableIntStateOf(totalSeconds) }
  var showFocusChallenge by remember { mutableStateOf(false) }
  val s = LocalAppStrings.current
  val context = androidx.compose.ui.platform.LocalContext.current

  LaunchedEffect(showFocusChallenge) {
    while (secondsLeft > 0 && !showFocusChallenge) {
      delay(1000L)
      secondsLeft -= 1
    }
    if (secondsLeft <= 0 && !showFocusChallenge) {
      onTriggerNow()
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(
        androidx.compose.ui.graphics.Brush.verticalGradient(
          listOf(
            Color(0xFF064E3B).copy(alpha = 0.24f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
          )
        )
      )
      .systemBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    OutlinedCard(
      shape = RoundedCornerShape(28.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
      ) {
        Text(
          text = modeTitle,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold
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
        val animatedFraction by animateFloatAsState(
          targetValue = targetFraction,
          animationSpec = tween(400),
          label = "countdown_ring"
        )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
          CircularProgressIndicator(
            progress = { animatedFraction },
            strokeWidth = 10.dp,
            strokeCap = StrokeCap.Round,
            color = Color(0xFF059669),
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxSize()
          )
          Text(
            text = "$secondsLeft",
            style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = Color(0xFF059669)
          )
        }

        LinearProgressIndicator(
          progress = { animatedFraction },
          color = Color(0xFF059669),
          strokeCap = StrokeCap.Round,
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (canSnooze && holdToSnooze) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                  onClick = {},
                  onLongClick = {
                    when (focusLockMode) {
                      0 -> onSnooze()
                      4 -> showSystemBiometricPrompt(
                        context = context,
                        title = s.focusUnlockTitle,
                        subtitle = s.biometricPromptSub,
                        cancelLabel = s.close,
                        onSuccess = onSnooze,
                        onUnavailable = {
                          Toast.makeText(context, s.biometricUnavailableToast, Toast.LENGTH_SHORT).show()
                        }
                      )
                      else -> showFocusChallenge = true
                    }
                  }
                )
            ) {
              Text(
                text = s.holdToSnoozeBtnFmt(snoozeMinutes),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
              )
            }
          } else {
            OutlinedButton(
              onClick = {
                when (focusLockMode) {
                  0 -> onSnooze()
                  4 -> showSystemBiometricPrompt(
                    context = context,
                    title = s.focusUnlockTitle,
                    subtitle = s.biometricPromptSub,
                    cancelLabel = s.close,
                    onSuccess = onSnooze,
                    onUnavailable = {
                      Toast.makeText(context, s.biometricUnavailableToast, Toast.LENGTH_SHORT).show()
                    }
                  )
                  else -> showFocusChallenge = true
                }
              },
              enabled = canSnooze,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f)
            ) {
              Text(
                text = when {
                  focusLockMode == 3 -> s.strictLockBlockedNotice
                  canSnooze -> s.snoozeBtnFmt(snoozeMinutes)
                  else -> s.quotaReachedBtn
                },
                maxLines = 1
              )
            }
          }
          Button(
            onClick = onTriggerNow,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
            modifier = Modifier.weight(1f)
          ) {
            Text(s.switchNowBtn)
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

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(s.focusUnlockTitle) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = if (mode == 2) s.focusPinPrompt else s.focusMathPromptFmt(a, b),
          style = MaterialTheme.typography.bodyMedium
        )
        OutlinedTextField(
          value = input,
          onValueChange = { if (it.length <= 6) input = it.filter { ch -> ch.isDigit() } },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    confirmButton = {
      Button(onClick = {
        val ok = if (mode == 2) input == expectedPin else input.toIntOrNull() == (a + b)
        if (ok) {
          onUnlocked()
        } else {
          Toast.makeText(context, s.focusWrongAnswer, Toast.LENGTH_SHORT).show()
          input = ""
        }
      }) {
        Text(s.unlockBtn)
      }
    }
  )
}
