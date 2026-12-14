package com.hann.autoultrasaver

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

class MindfulPauseActivity : ComponentActivity() {

  companion object {
    const val EXTRA_TARGET_PACKAGE = "mindful_target_package"
  }

  private var targetPackage by mutableStateOf("")
  private var appLabelState by mutableStateOf("")
  private var pauseSecondsState by mutableIntStateOf(MindfulPauseHelper.DEFAULT_PAUSE_SECONDS)
  private var sleepGateBoostedState by mutableStateOf(false)
  private var alternativeIdState by mutableStateOf(MindfulAlternativeId.DRINK_WATER)
  private var intentSeq by mutableIntStateOf(0)

  private fun refreshDynamicPauseContext() {
    val appCtx = applicationContext
    val basePauseSeconds = SaverPrefs.getMindfulPauseSeconds(appCtx)
    val cal = Calendar.getInstance()
    val effectiveSeconds = MindfulPauseHelper.computeEffectivePauseSeconds(
      baseSeconds = basePauseSeconds,
      sleepGateEnabled = SaverPrefs.isSleepGateEnabled(appCtx),
      sleepGateHour = SaverPrefs.getSleepGateHour(appCtx),
      sleepGateMinute = SaverPrefs.getSleepGateMinute(appCtx),
      currentHour = cal.get(Calendar.HOUR_OF_DAY),
      currentMinute = cal.get(Calendar.MINUTE)
    )
    pauseSecondsState = effectiveSeconds
    sleepGateBoostedState = effectiveSeconds > basePauseSeconds
    alternativeIdState = MindfulPauseHelper.suggestAlternativeAction(
      daySeed = cal.get(Calendar.DAY_OF_YEAR),
      hour = cal.get(Calendar.HOUR_OF_DAY)
    )
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    MindfulPauseHelper.isOverlayActive = true

    targetPackage = intent?.getStringExtra(EXTRA_TARGET_PACKAGE) ?: ""
    appLabelState = resolveAppLabel(targetPackage)
    refreshDynamicPauseContext()
    val appCtx = applicationContext
    val s = AppStrings.fromContext(appCtx)
    val themeMode = SaverPrefs.getThemeMode(appCtx)
    val amoledDark = SaverPrefs.isAmoledDarkMode(appCtx)
    val accentIndex = SaverPrefs.getAccentColorIndex(appCtx)
    val customAccent = SaverPrefs.getCustomAccentColor(appCtx)

    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        stepBackToHome()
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
          MindfulPauseScreen(
            appName = appLabelState,
            pauseSeconds = pauseSecondsState,
            sleepGateBoosted = sleepGateBoostedState,
            alternativeId = alternativeIdState,
            resetKey = intentSeq,
            onStepBack = {
              SaverPrefs.incrementMindfulStepBacksToday(appCtx)
              stepBackToHome()
            },
            onAcceptAlternative = {
              SaverPrefs.incrementMindfulStepBacksToday(appCtx)
              SaverPrefs.addPawPoints(appCtx, 5)
              stepBackToHome()
            },
            onContinue = { minutes ->
              MindfulPauseHelper.grantGracePeriod(targetPackage, graceMs = minutes * 60_000L)
              MindfulPauseHelper.scheduleGraceEndReminder(appCtx, targetPackage, appLabelState, minutes)
              MindfulPauseHelper.isOverlayActive = false
              finishAndRemoveTask()
            }
          )
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    MindfulPauseHelper.isOverlayActive = true
  }

  override fun onStop() {
    MindfulPauseHelper.isOverlayActive = false
    super.onStop()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val newPkg = intent.getStringExtra(EXTRA_TARGET_PACKAGE)
    if (!newPkg.isNullOrBlank()) {
      targetPackage = newPkg
      appLabelState = resolveAppLabel(newPkg)
      refreshDynamicPauseContext()
      intentSeq += 1
    }
  }

  override fun onDestroy() {
    MindfulPauseHelper.isOverlayActive = false
    super.onDestroy()
  }

  private fun stepBackToHome() {
    MindfulPauseHelper.isOverlayActive = false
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
private fun MindfulPauseScreen(
  appName: String,
  pauseSeconds: Int,
  sleepGateBoosted: Boolean,
  alternativeId: MindfulAlternativeId,
  resetKey: Int,
  onStepBack: () -> Unit,
  onAcceptAlternative: () -> Unit,
  onContinue: (Int) -> Unit
) {
  val s = LocalAppStrings.current
  val rawPrimary = MaterialTheme.colorScheme.primary
  // Always ensure readable contrast on the dark Mindful Pause backdrop even when Light theme is active
  val primary = remember(rawPrimary) {
    if (rawPrimary.luminance() < 0.25f) lerp(rawPrimary, Color.White, 0.42f) else rawPrimary
  }
  val onPrimaryCta = remember(primary) {
    if (primary.luminance() > 0.52f) Color(0xFF0B0F17) else Color.White
  }
  var remaining by remember(pauseSeconds, resetKey) { mutableIntStateOf(pauseSeconds) }
  var selectedIntentMinutes by remember(resetKey) { mutableIntStateOf(5) }

  LaunchedEffect(pauseSeconds, resetKey) {
    remaining = pauseSeconds
    while (remaining > 0) {
      delay(1000L)
      remaining -= 1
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
          MindfulPauseHelper.INTENT_OPTIONS_MINUTES.forEach { mins ->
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
