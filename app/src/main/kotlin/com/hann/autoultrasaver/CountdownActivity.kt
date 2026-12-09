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
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hann.autoultrasaver.ui.theme.AutoUltraSaverTheme
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean

class CountdownActivity : ComponentActivity() {

  companion object {
    const val EXTRA_FORCE_ULTRA = "force_ultra"
    const val EXTRA_TRIGGER_REASON = "trigger_reason"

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
    val appCtx = applicationContext
    val s = AppStrings.fromContext(appCtx)
    val triggerReason = intent.getStringExtra(EXTRA_TRIGGER_REASON) ?: s.countdownReasonLimit
    val isUltra = forceUltra || SaverPrefs.getSaverMode(this) == 0
    val modeTitle = if (isUltra) OemBatterySaver.ultraFeatureLabel(english = s.isEnglish) else s.normalSaverBtn
    val totalSec = SaverPrefs.getCountdownSeconds(this)
    val snoozeMin = SaverPrefs.getSnoozeStepMinutes(this)
    val canSnooze = SaverPrefs.canSnoozeToday(this)
    val holdToSnooze = SaverPrefs.isHoldToSnooze(this)

    setContent {
      AutoUltraSaverTheme {
        CompositionLocalProvider(LocalAppStrings provides s) {
          Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF064E3B)
          ) {
            CountdownWarningScreen(
              modeTitle = modeTitle,
              reasonText = triggerReason,
              totalSeconds = totalSec,
              snoozeMinutes = snoozeMin,
              canSnooze = canSnooze,
              holdToSnooze = holdToSnooze,
            onSnooze = {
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
  totalSeconds: Int,
  snoozeMinutes: Int,
  canSnooze: Boolean,
  holdToSnooze: Boolean,
  onSnooze: () -> Unit,
  onTriggerNow: () -> Unit
) {
  var secondsLeft by remember { mutableIntStateOf(totalSeconds) }
  val s = LocalAppStrings.current

  LaunchedEffect(Unit) {
    while (secondsLeft > 0) {
      delay(1000L)
      secondsLeft -= 1
    }
    onTriggerNow()
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .systemBarsPadding()
      .padding(28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Card(
      shape = RoundedCornerShape(28.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(120.dp)) {
          CircularProgressIndicator(
            progress = { secondsLeft.toFloat() / totalSeconds.coerceAtLeast(1).toFloat() },
            strokeWidth = 8.dp,
            color = Color(0xFF059669),
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxSize()
          )
          Text(
            text = "$secondsLeft",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF059669)
          )
        }

        LinearProgressIndicator(
          progress = { secondsLeft.toFloat() / totalSeconds.coerceAtLeast(1).toFloat() },
          color = Color(0xFF059669),
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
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
                  onLongClick = onSnooze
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
              onClick = onSnooze,
              enabled = canSnooze,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f)
            ) {
              Text(if (canSnooze) s.snoozeBtnFmt(snoozeMinutes) else s.quotaReachedBtn)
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
}
