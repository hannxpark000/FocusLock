package com.hann.autoultrasaver

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class CalendarReminderActivity : ComponentActivity() {

  companion object {
    const val EXTRA_PREVIEW_MODE = "cal_preview_mode"
    private const val SOUND_VIBRATE_TIMEOUT_MS = 25_000L
    private const val AUTO_CLOSE_TIMEOUT_MS = 90_000L
  }

  private val actionHandled = AtomicBoolean(false)
  private val mainHandler = Handler(Looper.getMainLooper())
  private var activeRingtone: Ringtone? = null
  private var reminderState by mutableStateOf<ScheduledCalendarReminder?>(null)
  private var previewModeState by mutableStateOf(false)
  private val stopAlertRunnable = Runnable { stopAlerts() }
  private val autoCloseRunnable = Runnable {
    stopAlerts()
    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    finish()
  }

  private fun parseReminder(srcIntent: Intent?, s: AppStringsData): Pair<ScheduledCalendarReminder, Boolean> {
    val previewMode = srcIntent?.getBooleanExtra(EXTRA_PREVIEW_MODE, false) ?: false
    val eventId = srcIntent?.getLongExtra(CalendarReminderHelper.EXTRA_EVENT_ID, -1L) ?: -1L
    val instanceKey = srcIntent?.getStringExtra(CalendarReminderHelper.EXTRA_INSTANCE_KEY) ?: "cal_${System.currentTimeMillis()}"
    val title = srcIntent?.getStringExtra(CalendarReminderHelper.EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: s.calRemSampleTitle
    val location = srcIntent?.getStringExtra(CalendarReminderHelper.EXTRA_LOCATION) ?: ""
    val calendarName = srcIntent?.getStringExtra(CalendarReminderHelper.EXTRA_CALENDAR_NAME)?.takeIf { it.isNotBlank() } ?: s.calRemSampleCalendar
    val calendarColorInt = srcIntent?.getIntExtra(CalendarReminderHelper.EXTRA_CALENDAR_COLOR, 0xFF4285F4.toInt()) ?: 0xFF4285F4.toInt()
    val eventStartMs = srcIntent?.getLongExtra(CalendarReminderHelper.EXTRA_EVENT_START_MS, System.currentTimeMillis()) ?: System.currentTimeMillis()
    val triggerAtMs = srcIntent?.getLongExtra(CalendarReminderHelper.EXTRA_TRIGGER_AT_MS, System.currentTimeMillis()) ?: System.currentTimeMillis()
    val isSnoozed = srcIntent?.getBooleanExtra(CalendarReminderHelper.EXTRA_IS_SNOOZED, false) ?: false

    val reminder = ScheduledCalendarReminder(
      eventId = eventId,
      instanceKey = instanceKey,
      title = title,
      location = location,
      calendarName = calendarName,
      calendarColor = calendarColorInt,
      eventStartMs = eventStartMs,
      triggerAtMs = triggerAtMs,
      isSnoozed = isSnoozed
    )
    return reminder to previewMode
  }

  private fun startAlertsAndTimers(appCtx: Context) {
    stopAlerts()
    mainHandler.removeCallbacks(autoCloseRunnable)
    if (SaverPrefs.isCalendarReminderVibrateEnabled(appCtx)) {
      startGentleVibration()
    }
    if (SaverPrefs.isCalendarReminderSoundEnabled(appCtx)) {
      startGentleSound()
    }
    mainHandler.postDelayed(stopAlertRunnable, SOUND_VIBRATE_TIMEOUT_MS)
    mainHandler.postDelayed(autoCloseRunnable, AUTO_CLOSE_TIMEOUT_MS)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    setShowWhenLocked(true)
    setTurnScreenOn(true)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val appCtx = applicationContext
    val s = AppStrings.fromContext(appCtx)
    val (parsedReminder, parsedPreview) = parseReminder(intent, s)
    reminderState = parsedReminder
    previewModeState = parsedPreview
    startAlertsAndTimers(appCtx)

    val themeMode = SaverPrefs.getThemeMode(appCtx)
    val amoledDark = SaverPrefs.isAmoledDarkMode(appCtx)
    val accentIndex = SaverPrefs.getAccentColorIndex(appCtx)

    setContent {
      AutoUltraSaverTheme(
        themeMode = themeMode,
        amoledDark = amoledDark,
        accentIndex = accentIndex
      ) {
        val layoutDir = if (s.localeTag == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
        val activeReminder = reminderState ?: parsedReminder
        val isPreview = previewModeState
        CompositionLocalProvider(
          LocalAppStrings provides s,
          LocalLayoutDirection provides layoutDir
        ) {
          CalendarReminderScreen(
            reminder = activeReminder,
            previewMode = isPreview,
            onSnooze = { minutes ->
              if (!actionHandled.compareAndSet(false, true)) return@CalendarReminderScreen
              stopAlerts()
              if (!isPreview) {
                CalendarReminderHelper.snoozeReminder(appCtx, activeReminder, minutes)
              }
              Toast.makeText(this@CalendarReminderActivity, s.calRemSnoozedToastFmt(minutes), Toast.LENGTH_SHORT).show()
              finish()
            },
            onDismiss = {
              if (!actionHandled.compareAndSet(false, true)) return@CalendarReminderScreen
              stopAlerts()
              if (!isPreview) {
                CalendarReminderHelper.dismissReminder(appCtx, activeReminder.instanceKey)
              }
              finish()
            }
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val appCtx = applicationContext
    val s = AppStrings.fromContext(appCtx)
    val (parsedReminder, parsedPreview) = parseReminder(intent, s)
    actionHandled.set(false)
    reminderState = parsedReminder
    previewModeState = parsedPreview
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    startAlertsAndTimers(appCtx)
  }

  private fun startGentleSound() {
    try {
      val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      if (am?.ringerMode == AudioManager.RINGER_MODE_SILENT) return
      val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ?: return
      val ringtone = RingtoneManager.getRingtone(applicationContext, uri) ?: return
      ringtone.audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
      ringtone.play()
      activeRingtone = ringtone
    } catch (_: Exception) {
    }
  }

  private fun startGentleVibration() {
    try {
      val pattern = longArrayOf(0L, 280L, 180L, 280L, 1400L)
      val effect = VibrationEffect.createWaveform(pattern, 0)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator?.vibrate(effect)
      } else {
        @Suppress("DEPRECATION")
        val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        v?.vibrate(effect)
      }
    } catch (_: Exception) {
    }
  }

  private fun stopAlerts() {
    mainHandler.removeCallbacks(stopAlertRunnable)
    try {
      activeRingtone?.stop()
    } catch (_: Exception) {
    }
    activeRingtone = null
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator?.cancel()
      } else {
        @Suppress("DEPRECATION")
        val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        v?.cancel()
      }
    } catch (_: Exception) {
    }
  }

  override fun onDestroy() {
    mainHandler.removeCallbacksAndMessages(null)
    stopAlerts()
    super.onDestroy()
  }
}

@Composable
private fun CalendarReminderScreen(
  reminder: ScheduledCalendarReminder,
  previewMode: Boolean,
  onSnooze: (Int) -> Unit,
  onDismiss: () -> Unit
) {
  val s = LocalAppStrings.current
  val accentColor = remember(reminder.calendarColor) {
    Color(reminder.calendarColor).let { c ->
      if (c.alpha < 0.5f) Color(0xFF4285F4) else c
    }
  }
  val onAccentColor = remember(accentColor) {
    if (accentColor.luminance() > 0.52f) Color(0xFF0B0F17) else Color.White
  }
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(15_000L)
      nowMs = System.currentTimeMillis()
    }
  }

  val eventTimeText = remember(reminder.eventStartMs) {
    SimpleDateFormat("HH:mm", Locale.US).format(Date(reminder.eventStartMs))
  }
  val eventDateText = remember(reminder.eventStartMs, s.localeTag) {
    SimpleDateFormat("EEEE, d MMM", Locale.forLanguageTag(s.localeTag)).format(Date(reminder.eventStartMs))
  }
  val statusText = remember(reminder.eventStartMs, nowMs, s) {
    CalendarReminderHelper.formatRemainingOrElapsedLabel(reminder.eventStartMs, nowMs, s)
  }

  val infinite = rememberInfiniteTransition(label = "calPulse")
  val pulseScale by infinite.animateFloat(
    initialValue = 0.94f,
    targetValue = 1.08f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "pulseScale"
  )
  val pulseAlpha by infinite.animateFloat(
    initialValue = 0.20f,
    targetValue = 0.42f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "pulseAlpha"
  )

  val bgTop = Color(0xFF0B0F17)
  val bgBottom = Color(0xFF06080D)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
      .drawBehind {
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = 0.24f), Color.Transparent),
            center = Offset(size.width * 0.5f, size.height * 0.28f),
            radius = size.minDimension * 0.78f
          ),
          radius = size.minDimension * 0.78f,
          center = Offset(size.width * 0.5f, size.height * 0.28f)
        )
      }
      .systemBarsPadding()
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top badges
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (previewMode) {
          Surface(
            color = accentColor.copy(alpha = 0.18f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
          ) {
            Text(
              text = s.calRemPreviewBadge,
              color = Color.White,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
          }
        }

        Surface(
          color = Color.White.copy(alpha = 0.08f),
          shape = RoundedCornerShape(999.dp),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Box(
              modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(accentColor)
            )
            Text(
              text = reminder.calendarName,
              color = Color.White.copy(alpha = 0.92f),
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      // Center hero clock + event info
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(92.dp)
        ) {
          Box(
            modifier = Modifier
              .size(88.dp)
              .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
              }
              .clip(CircleShape)
              .background(accentColor.copy(alpha = pulseAlpha))
          )
          Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = accentColor.copy(alpha = 0.25f),
            border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.75f))
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(30.dp)
              )
            }
          }
        }

        Text(
          text = eventTimeText,
          color = Color.White,
          fontSize = 60.sp,
          lineHeight = 64.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-1.5).sp
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.DateRange,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = eventDateText,
            color = Color.White.copy(alpha = 0.78f),
            style = MaterialTheme.typography.bodyLarge
          )
        }

        Surface(
          color = accentColor.copy(alpha = 0.22f),
          shape = RoundedCornerShape(999.dp),
          border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
        ) {
          Text(
            text = statusText,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = reminder.title,
          color = Color.White,
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis
        )

        if (reminder.location.isNotBlank()) {
          Surface(
            color = Color.White.copy(alpha = 0.06f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Place,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
              )
              Text(
                text = reminder.location,
                color = Color.White.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }

      // Bottom snooze chips + Dismiss CTA
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Text(
          text = s.calRemSnoozeLabel,
          color = Color.White.copy(alpha = 0.65f),
          style = MaterialTheme.typography.labelLarge
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          listOf(
            5 to s.calRemSnooze5m,
            15 to s.calRemSnooze15m,
            60 to s.calRemSnooze1h
          ).forEach { (minutes, label) ->
            OutlinedButton(
              onClick = { onSnooze(minutes) },
              modifier = Modifier
                .weight(1f)
                .height(48.dp),
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.White.copy(alpha = 0.08f),
                contentColor = Color.White
              ),
              contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
              )
            }
          }
        }

        Button(
          onClick = onDismiss,
          modifier = Modifier
            .fillMaxWidth()
            .height(58.dp),
          shape = RoundedCornerShape(18.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = accentColor,
            contentColor = onAccentColor
          )
        ) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = s.calRemDoneBtn,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
        }
      }
    }
  }
}
