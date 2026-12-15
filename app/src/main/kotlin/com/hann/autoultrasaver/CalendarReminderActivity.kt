package com.hann.autoultrasaver

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hann.autoultrasaver.ui.theme.AutoUltraSaverTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class CalendarReminderActivity : ComponentActivity() {

  companion object {
    const val EXTRA_PREVIEW_MODE = "cal_preview_mode"
    private const val SOUND_VIBRATE_TIMEOUT_MS = 25_000L
    private const val AUTO_CLOSE_TIMEOUT_MS = 90_000L
    private const val TTS_UTTERANCE_ID = "cal_rem_tts"
  }

  private val actionHandled = AtomicBoolean(false)
  private val mainHandler = Handler(Looper.getMainLooper())
  private var activeRingtone: Ringtone? = null
  private var geminiMediaPlayer: MediaPlayer? = null
  private var geminiTtsFile: File? = null
  private var geminiTtsReadyFile: File? = null
  private var geminiTtsFetchFinished = false
  private var useGeminiTtsForSession = false
  private var ttsEngine: TextToSpeech? = null
  private var reminderState by mutableStateOf<ScheduledCalendarReminder?>(null)
  private var previewModeState by mutableStateOf(false)
  private var alertsStopped = false
  private var alertSessionId = 0L
  private var soundEnabledForSession = false
  private var ttsReady = false
  private var ttsDelayElapsed = false
  private var ttsSpokenForSession = false
  private var alarmResumedAfterTts = false
  private var pendingTtsText: String = ""
  private var alertStartedAtMs: Long = 0L
  private var alertTimeoutAtMs: Long = 0L
  private val stopAlertRunnable = Runnable { stopAlerts() }
  private var pendingSpeakDelayRunnable: Runnable? = null
  private var pendingResumeFallbackRunnable: Runnable? = null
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
    val sessionId = ++alertSessionId
    alertsStopped = false
    ttsReady = false
    ttsDelayElapsed = false
    ttsSpokenForSession = false
    alarmResumedAfterTts = false
    alertStartedAtMs = System.currentTimeMillis()
    alertTimeoutAtMs = alertStartedAtMs + SOUND_VIBRATE_TIMEOUT_MS

    val vibrateEnabled = SaverPrefs.isCalendarReminderVibrateEnabled(appCtx)
    val soundEnabled = SaverPrefs.isCalendarReminderSoundEnabled(appCtx)
    val ttsEnabled = SaverPrefs.isCalendarReminderTtsEnabled(appCtx)

    if (vibrateEnabled) {
      startGentleVibration()
    }
    val soundActuallyStarted = if (soundEnabled) {
      startGentleSound()
    } else {
      false
    }
    soundEnabledForSession = soundActuallyStarted
    if (ttsEnabled) {
      val ttsDelayMs = CalendarReminderTtsTiming.computeTtsDelayMs(soundActuallyStarted, ttsEnabled)
      prepareTtsAnnouncement(appCtx, ttsDelayMs, sessionId)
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
    val customAccent = SaverPrefs.getCustomAccentColor(appCtx)

    setContent {
      AutoUltraSaverTheme(
        themeMode = themeMode,
        amoledDark = amoledDark,
        accentIndex = accentIndex,
        customAccentArgb = customAccent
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
                BackgroundWork.run {
                  CalendarReminderHelper.snoozeReminder(appCtx, activeReminder, minutes)
                }
              }
              Toast.makeText(this@CalendarReminderActivity, s.calRemSnoozedToastFmt(minutes), Toast.LENGTH_SHORT).show()
              finish()
            },
            onDismiss = {
              if (!actionHandled.compareAndSet(false, true)) return@CalendarReminderScreen
              stopAlerts()
              if (!isPreview) {
                BackgroundWork.run {
                  CalendarReminderHelper.dismissReminder(appCtx, activeReminder.instanceKey)
                }
              }
              finish()
            },
            onStartFocus25 = {
              if (!actionHandled.compareAndSet(false, true)) return@CalendarReminderScreen
              stopAlerts()
              MonitorScheduler.startPomodoro(appCtx, 25)
              if (!isPreview) {
                BackgroundWork.run {
                  CalendarReminderHelper.dismissReminder(appCtx, activeReminder.instanceKey)
                }
              }
              Toast.makeText(this@CalendarReminderActivity, s.calRemStartFocus25Btn, Toast.LENGTH_SHORT).show()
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

  private fun startGentleSound(): Boolean {
    return try {
      stopRingtoneOnly()
      val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      if (am?.ringerMode == AudioManager.RINGER_MODE_SILENT) return false
      val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ?: return false
      val ringtone = RingtoneManager.getRingtone(applicationContext, uri) ?: return false
      ringtone.audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ringtone.isLooping = true
      }
      ringtone.play()
      activeRingtone = ringtone
      true
    } catch (_: Exception) {
      false
    }
  }

  private fun stopRingtoneOnly() {
    try {
      activeRingtone?.stop()
    } catch (_: Exception) {
    }
    activeRingtone = null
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

  private fun prepareTtsAnnouncement(appCtx: Context, delayMs: Long, sessionId: Long) {
    val reminder = reminderState ?: return
    val s = AppStrings.fromContext(appCtx)
    val locale = Locale.forLanguageTag(s.localeTag)
    pendingTtsText = buildString {
      append(reminder.title)
      if (reminder.location.isNotBlank()) {
        append(". ")
        append(reminder.location)
      }
    }
    geminiTtsReadyFile = null
    val geminiKey = SaverPrefs.getGeminiApiKey(appCtx)
    useGeminiTtsForSession = SaverPrefs.isCalendarReminderGeminiTtsEnabled(appCtx) && geminiKey.isNotBlank()
    geminiTtsFetchFinished = !useGeminiTtsForSession
    if (useGeminiTtsForSession && pendingTtsText.isNotBlank()) {
      val textToSynthesize = pendingTtsText
      val targetCacheDir = appCtx.cacheDir
      BackgroundWork.run {
        val wavBytes = GeminiMediaDecisionHelper.synthesizeWavBytes(
          apiKey = geminiKey,
          text = textToSynthesize
        )
        val readyFile = if (wavBytes != null) {
          try {
            File(targetCacheDir, "gemini_tts_$sessionId.wav").apply { writeBytes(wavBytes) }
          } catch (_: Exception) {
            null
          }
        } else null
        mainHandler.post {
          if (sessionId != alertSessionId || alertsStopped || actionHandled.get()) {
            try { readyFile?.delete() } catch (_: Exception) {}
            return@post
          }
          geminiTtsReadyFile = readyFile
          geminiTtsFetchFinished = true
          maybeSpeakPendingTts(sessionId)
        }
      }
    }
    pendingSpeakDelayRunnable?.let { mainHandler.removeCallbacks(it) }
    if (delayMs > 0L) {
      ttsDelayElapsed = false
      val runnable = Runnable {
        if (sessionId != alertSessionId) return@Runnable
        ttsDelayElapsed = true
        maybeSpeakPendingTts(sessionId)
      }
      pendingSpeakDelayRunnable = runnable
      mainHandler.postDelayed(runnable, delayMs)
    } else {
      pendingSpeakDelayRunnable = null
      ttsDelayElapsed = true
    }
    try {
      ttsEngine?.stop()
      ttsEngine?.shutdown()
      var createdEngine: TextToSpeech? = null
      createdEngine = TextToSpeech(appCtx) { status ->
        mainHandler.post {
          if (sessionId != alertSessionId || alertsStopped || actionHandled.get()) {
            try { createdEngine?.shutdown() } catch (_: Exception) {}
            return@post
          }
          if (status == TextToSpeech.SUCCESS) {
            val engine = ttsEngine ?: return@post
            val res = engine.setLanguage(locale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
              engine.language = Locale.getDefault()
            }
            engine.setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            )
            val expectedUtteranceId = "${TTS_UTTERANCE_ID}_$sessionId"
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
              override fun onStart(utteranceId: String?) = Unit
              override fun onDone(utteranceId: String?) {
                if (utteranceId == null || utteranceId == expectedUtteranceId) {
                  mainHandler.post { resumeAlarmAfterTtsIfAllowed(sessionId, "onDone") }
                }
              }
              override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId == null || utteranceId == expectedUtteranceId) {
                  mainHandler.post { resumeAlarmAfterTtsIfAllowed(sessionId, "onStop") }
                }
              }
              @Deprecated("Deprecated in Java")
              override fun onError(utteranceId: String?) {
                if (utteranceId == null || utteranceId == expectedUtteranceId) {
                  mainHandler.post { resumeAlarmAfterTtsIfAllowed(sessionId, "onError") }
                }
              }
              override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == null || utteranceId == expectedUtteranceId) {
                  mainHandler.post { resumeAlarmAfterTtsIfAllowed(sessionId, "onError:$errorCode") }
                }
              }
            })
            ttsReady = true
            maybeSpeakPendingTts(sessionId)
          }
        }
      }
      ttsEngine = createdEngine
    } catch (_: Exception) {
    }
  }

  private fun maybeSpeakPendingTts(sessionId: Long) {
    if (sessionId != alertSessionId || alertsStopped || actionHandled.get() || ttsSpokenForSession) return
    if (!ttsDelayElapsed) return
    if (pendingTtsText.isBlank()) return

    // If Gemini 3.8 TTS is active for this session, wait for its prefetch before falling back to system TTS
    if (useGeminiTtsForSession && !geminiTtsFetchFinished) return

    val readyFile = geminiTtsReadyFile
    if (useGeminiTtsForSession && readyFile != null && readyFile.exists()) {
      if (playGeminiWavAnnouncement(sessionId, readyFile)) {
        ttsSpokenForSession = true
        return
      }
    }

    if (!ttsReady) return
    val engine = ttsEngine ?: return
    ttsSpokenForSession = true
    val elapsedMs = System.currentTimeMillis() - alertStartedAtMs
    if (soundEnabledForSession) {
      // Pause alarm sound cleanly right at +3s so the spoken reminder title is crystal clear
      stopRingtoneOnly()
      Log.i("OtoUltra", "CalendarReminderTTS: paused alarm at +${elapsedMs}ms, speaking '$pendingTtsText'")
      pendingResumeFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
      val fallback = Runnable { resumeAlarmAfterTtsIfAllowed(sessionId, "fallback_timeout") }
      pendingResumeFallbackRunnable = fallback
      mainHandler.postDelayed(fallback, CalendarReminderTtsTiming.TTS_RESUME_FALLBACK_MS)
    } else {
      Log.i("OtoUltra", "CalendarReminderTTS: speaking immediately (+${elapsedMs}ms) '$pendingTtsText'")
    }
    try {
      val utteranceId = "${TTS_UTTERANCE_ID}_$sessionId"
      val result = engine.speak(pendingTtsText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
      if (result != TextToSpeech.SUCCESS) {
        resumeAlarmAfterTtsIfAllowed(sessionId, "speak_error:$result")
      }
    } catch (_: Exception) {
      resumeAlarmAfterTtsIfAllowed(sessionId, "speak_exception")
    }
  }

  private fun playGeminiWavAnnouncement(sessionId: Long, outFile: File): Boolean {
    return try {
      stopGeminiMediaPlayer()
      geminiTtsFile = outFile
      geminiTtsReadyFile = null
      val elapsedMs = System.currentTimeMillis() - alertStartedAtMs
      if (soundEnabledForSession) {
        stopRingtoneOnly()
        Log.i("OtoUltra", "CalendarReminderGeminiTTS: paused alarm at +${elapsedMs}ms, playing Gemini 3.8 WAV")
        pendingResumeFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        val fallback = Runnable { resumeAlarmAfterTtsIfAllowed(sessionId, "gemini_tts_fallback_timeout") }
        pendingResumeFallbackRunnable = fallback
        mainHandler.postDelayed(fallback, CalendarReminderTtsTiming.TTS_RESUME_FALLBACK_MS)
      }
      val mp = MediaPlayer().apply {
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        )
        setDataSource(outFile.absolutePath)
        setOnCompletionListener {
          mainHandler.post {
            stopGeminiMediaPlayer()
            resumeAlarmAfterTtsIfAllowed(sessionId, "gemini_tts_done")
          }
        }
        setOnErrorListener { _, _, _ ->
          mainHandler.post {
            stopGeminiMediaPlayer()
            resumeAlarmAfterTtsIfAllowed(sessionId, "gemini_tts_error")
          }
          true
        }
        prepare()
        start()
      }
      geminiMediaPlayer = mp
      true
    } catch (e: Exception) {
      Log.w("OtoUltra", "CalendarReminderGeminiTTS playback failed, falling back to system TTS", e)
      stopGeminiMediaPlayer()
      false
    }
  }

  private fun stopGeminiMediaPlayer() {
    try {
      geminiMediaPlayer?.stop()
    } catch (_: Exception) {
    }
    try {
      geminiMediaPlayer?.release()
    } catch (_: Exception) {
    }
    geminiMediaPlayer = null
    try {
      geminiTtsFile?.delete()
    } catch (_: Exception) {
    }
    geminiTtsFile = null
  }

  private fun resumeAlarmAfterTtsIfAllowed(sessionId: Long, source: String) {
    if (sessionId != alertSessionId || alarmResumedAfterTts) return
    pendingResumeFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
    pendingResumeFallbackRunnable = null
    if (CalendarReminderTtsTiming.shouldResumeAlarmAfterTts(
        soundEnabled = soundEnabledForSession,
        alertsStopped = alertsStopped,
        actionHandled = actionHandled.get(),
        nowMs = System.currentTimeMillis(),
        alertTimeoutAtMs = alertTimeoutAtMs
      )
    ) {
      alarmResumedAfterTts = true
      Log.i("OtoUltra", "CalendarReminderTTS: resuming alarm after TTS ($source)")
      startGentleSound()
    }
  }

  private fun stopAlerts() {
    alertsStopped = true
    alertSessionId += 1
    mainHandler.removeCallbacks(stopAlertRunnable)
    pendingSpeakDelayRunnable?.let { mainHandler.removeCallbacks(it) }
    pendingSpeakDelayRunnable = null
    pendingResumeFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
    pendingResumeFallbackRunnable = null
    try {
      ttsEngine?.stop()
      ttsEngine?.shutdown()
    } catch (_: Exception) {
    }
    ttsEngine = null
    stopGeminiMediaPlayer()
    try { geminiTtsReadyFile?.delete() } catch (_: Exception) {}
    geminiTtsReadyFile = null
    stopRingtoneOnly()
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
  onDismiss: () -> Unit,
  onStartFocus25: () -> Unit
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

  val isLifecycleActive = rememberIsLifecycleActive()
  val pulseScaleState: State<Float>
  val pulseAlphaState: State<Float>
  if (isLifecycleActive) {
    val infinite = rememberInfiniteTransition(label = "calPulse")
    pulseScaleState = infinite.animateFloat(
      initialValue = 0.94f,
      targetValue = 1.08f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "pulseScale"
    )
    pulseAlphaState = infinite.animateFloat(
      initialValue = 0.20f,
      targetValue = 0.42f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "pulseAlpha"
    )
  } else {
    pulseScaleState = remember { mutableFloatStateOf(1f) }
    pulseAlphaState = remember { mutableFloatStateOf(0.28f) }
  }

  val bgTop = Color(0xFF0B0F17)
  val bgBottom = Color(0xFF06080D)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
      .drawWithCache {
        val center = Offset(size.width * 0.5f, size.height * 0.28f)
        val radius = size.minDimension * 0.78f
        val radialBrush = Brush.radialGradient(
          colors = listOf(accentColor.copy(alpha = 0.24f), Color.Transparent),
          center = center,
          radius = radius
        )
        onDrawBehind {
          drawCircle(
            brush = radialBrush,
            radius = radius,
            center = center
          )
        }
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
                val sc = pulseScaleState.value
                scaleX = sc
                scaleY = sc
                alpha = pulseAlphaState.value
              }
              .clip(CircleShape)
              .background(accentColor)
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }

        Button(
          onClick = onStartFocus25,
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = accentColor.copy(alpha = 0.24f),
            contentColor = Color.White
          ),
          border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
        ) {
          Text(
            text = "🎯 ${s.calRemStartFocus25Btn}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
          )
        }

        SwipeToDismissBar(
          label = s.calRemSwipeToDismiss,
          accentColor = accentColor,
          onAccentColor = onAccentColor,
          resetKey = reminder.instanceKey,
          onDismiss = onDismiss
        )
      }
    }
  }
}

@Composable
private fun SwipeToDismissBar(
  label: String,
  accentColor: Color,
  onAccentColor: Color,
  resetKey: String = "",
  onDismiss: () -> Unit
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val trackHeight = 62.dp
  val thumbSize = 52.dp
  val paddingPx = with(density) { 5.dp.toPx() }
  val thumbSizePx = with(density) { thumbSize.toPx() }
  val offsetX = remember(resetKey) { Animatable(0f) }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxWidth()
      .height(trackHeight)
      .clip(RoundedCornerShape(999.dp))
      .background(Color.White.copy(alpha = 0.10f))
      .semantics(mergeDescendants = true) {
        onClick(label = label) {
          onDismiss()
          true
        }
      },
    contentAlignment = Alignment.CenterStart
  ) {
    val widthPx = with(density) { maxWidth.toPx() }
    val maxDragPx = (widthPx - thumbSizePx - paddingPx * 2f).coerceAtLeast(1f)
    val latestMaxDrag by rememberUpdatedState(maxDragPx)
    val progress = (offsetX.value / maxDragPx).coerceIn(0f, 1f)

    Text(
      text = label,
      color = Color.White.copy(alpha = (0.85f * (1f - progress * 0.8f)).coerceIn(0.15f, 0.85f)),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 48.dp, end = 16.dp)
    )

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Surface(
      modifier = Modifier
        .offset { IntOffset((paddingPx + offsetX.value).roundToInt(), 0) }
        .size(thumbSize)
        .draggable(
          orientation = Orientation.Horizontal,
          reverseDirection = isRtl,
          state = rememberDraggableState { delta ->
            scope.launch {
              offsetX.snapTo((offsetX.value + delta).coerceIn(0f, latestMaxDrag))
            }
          },
          onDragStopped = {
            if (offsetX.value >= latestMaxDrag * 0.72f) {
              offsetX.animateTo(latestMaxDrag, tween(120))
              onDismiss()
            } else {
              offsetX.animateTo(
                0f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
              )
            }
          }
        ),
      shape = CircleShape,
      color = accentColor,
      shadowElevation = 6.dp
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = label,
          tint = onAccentColor,
          modifier = Modifier.size(24.dp)
        )
      }
    }
  }
}
