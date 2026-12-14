package com.hann.autoultrasaver

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class CatMood {
  HAPPY,
  ALERT,
  SLEEPY;

  companion object {
    fun fromUsageRatio(ratio: Float): CatMood = when {
      ratio >= 1.0f -> SLEEPY
      ratio >= 0.70f -> ALERT
      else -> HAPPY
    }
  }
}

enum class CatPose {
  NORMAL,
  FOCUS,
  CHARGING,
  VACATION;

  companion object {
    fun resolve(isVacation: Boolean, isFocusActive: Boolean, isCharging: Boolean): CatPose = when {
      isVacation -> VACATION
      isFocusActive -> FOCUS
      isCharging -> CHARGING
      else -> NORMAL
    }
  }
}

@Composable
internal fun rememberIsLifecycleActive(): Boolean {
  val lifecycleOwner = LocalLifecycleOwner.current
  var isActive by remember(lifecycleOwner) {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
  }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, _ ->
      isActive = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }
  return isActive
}

private val StaticZeroState = object : State<Float> {
  override val value: Float = 0f
}
private val StaticOneState = object : State<Float> {
  override val value: Float = 1f
}

@Composable
internal fun RankCatMascot(
  rankLevel: Int,
  accentColor: Color,
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
  mood: CatMood = CatMood.HAPPY,
  pose: CatPose = CatPose.NORMAL,
  tapTrigger: Int = 0,
  equippedAccessories: Set<SamiraAccessory>? = null
) {
  val isActive = rememberIsLifecycleActive()
  val density = LocalDensity.current
  val px = with(density) { size.toPx() }.coerceAtLeast(1f)
  val activeAccessories = remember(equippedAccessories, rankLevel) {
    equippedAccessories ?: SamiraWardrobe.unlockedAccessories(rankLevel)
  }
  val showCape = remember(activeAccessories, rankLevel) { SamiraAccessory.CAPE in activeAccessories && rankLevel >= 3 }
  val showCrown = remember(activeAccessories, rankLevel) { SamiraAccessory.CROWN in activeAccessories && rankLevel >= 5 }
  val showCollar = remember(activeAccessories) { SamiraAccessory.COLLAR in activeAccessories }
  val showDiamond = remember(activeAccessories, rankLevel) { SamiraAccessory.DIAMOND in activeAccessories && rankLevel >= 4 }
  val showScarf = remember(activeAccessories) { SamiraAccessory.SCARF in activeAccessories }
  val showBook = remember(activeAccessories) { SamiraAccessory.BOOK in activeAccessories }
  val showSunglasses = remember(activeAccessories) { SamiraAccessory.SUNGLASSES in activeAccessories }

  // Lifecycle-gated infinite transitions: zero frames scheduled when screen is off or backgrounded.
  val breathState: State<Float>
  val headTiltState: State<Float>
  val earTwitchState: State<Float>
  val tailWaveState: State<Float>
  val blinkState: State<Float>
  val sparkleState: State<Float>
  val zzzState: State<Float>

  if (isActive) {
    val transition = rememberInfiniteTransition(label = "samira_anime_cat")
    val breathMs = when (mood) {
      CatMood.ALERT -> 1250
      CatMood.SLEEPY -> 2400
      CatMood.HAPPY -> 1650
    }
    val tailMs = when (mood) {
      CatMood.ALERT -> 820
      CatMood.SLEEPY -> 2100
      CatMood.HAPPY -> 1200
    }
    breathState = transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = breathMs, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "breath"
    )
    headTiltState = transition.animateFloat(
      initialValue = if (mood == CatMood.SLEEPY) -1.2f else -2.8f,
      targetValue = if (mood == CatMood.SLEEPY) 1.2f else 2.8f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = breathMs * 2, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "head_tilt"
    )
    earTwitchState = transition.animateFloat(
      initialValue = 0f,
      targetValue = 0f,
      animationSpec = infiniteRepeatable(
        animation = keyframes {
          durationMillis = 4200
          0f at 0
          0f at 2600
          1f at 2690
          -0.4f at 2790
          0f at 2900
          0f at 4200
        },
        repeatMode = RepeatMode.Restart
      ),
      label = "ear_twitch"
    )
    tailWaveState = transition.animateFloat(
      initialValue = -1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = tailMs, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "tail_wave"
    )
    blinkState = transition.animateFloat(
      initialValue = 1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = keyframes {
          durationMillis = 3600
          1f at 0
          1f at 3180
          0.08f at 3280
          1f at 3420
          1f at 3600
        },
        repeatMode = RepeatMode.Restart
      ),
      label = "blink"
    )
    sparkleState = transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 2800, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "sparkle"
    )
    zzzState = transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "zzz"
    )
  } else {
    breathState = StaticZeroState
    headTiltState = StaticZeroState
    earTwitchState = StaticZeroState
    tailWaveState = StaticZeroState
    blinkState = StaticOneState
    sparkleState = StaticZeroState
    zzzState = StaticZeroState
  }

  val tapJump = remember { Animatable(0f) }
  val tapBurst = remember { Animatable(0f) }
  LaunchedEffect(tapTrigger) {
    if (tapTrigger > 0) {
      tapJump.animateTo(-0.13f, animationSpec = tween(110, easing = FastOutSlowInEasing))
      tapJump.animateTo(
        0f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium
        )
      )
    }
  }
  LaunchedEffect(tapTrigger) {
    if (tapTrigger > 0) {
      tapBurst.snapTo(0.01f)
      tapBurst.animateTo(1f, animationSpec = tween(720, easing = FastOutSlowInEasing))
      tapBurst.snapTo(0f)
    }
  }

  // Pre-allocate all Paths, Brushes, Strokes, and Colors outside DrawScope for 120 Hz zero-allocation rendering.
  val tailPath = remember { Path() }
  val capePath = remember { Path() }
  val bodyPath = remember { Path() }
  val headPath = remember { Path() }
  val headShadowPath = remember { Path() }
  val leftEarPath = remember { Path() }
  val rightEarPath = remember { Path() }
  val leftInnerEarPath = remember { Path() }
  val rightInnerEarPath = remember { Path() }
  val earTuftPath = remember { Path() }
  val chestTuftPath = remember { Path() }
  val lashPath = remember { Path() }
  val mouthPath = remember { Path() }
  val collarPath = remember { Path() }
  val crownPath = remember { Path() }
  val diamondPath = remember { Path() }
  val starPath = remember { Path() }
  val heartPath = remember { Path() }
  val zzzPath = remember { Path() }

  val palette = remember(rankLevel, accentColor) {
    val spec = StreakRankHelper.visualSpec(rankLevel)
    val furTop = when (rankLevel) {
      1 -> Color(0xFFFFF3E0) // Warm cream peach
      2 -> Color(0xFFF8FAFC) // Moonlit silver-white
      3 -> Color(0xFFFFF8DC) // Golden cream
      4 -> Color(0xFFE0F2FE) // Celestial ice-white
      5 -> Color(0xFFFAF5FF) // Royal pearl-lavender
      6 -> Color(0xFFFEFCE8) // Radiant starlight cream
      else -> Color(0xFFFFF7ED) // Cozy cream
    }
    val furBottom = when (rankLevel) {
      1 -> Color(0xFFF3CFA4)
      2 -> Color(0xFFCBD5E1)
      3 -> Color(0xFFFDE08D)
      4 -> Color(0xFFBAE6FD)
      5 -> Color(0xFFE9D5FF)
      6 -> Color(0xFFFDE68A)
      else -> Color(0xFFF3DEC7)
    }
    val furShadow = when (rankLevel) {
      1 -> Color(0xFFE0B482)
      2 -> Color(0xFF94A3B8)
      3 -> Color(0xFFEAB308).copy(alpha = 0.35f)
      4 -> Color(0xFF7DD3FC).copy(alpha = 0.45f)
      5 -> Color(0xFFC084FC).copy(alpha = 0.35f)
      6 -> Color(0xFFF59E0B).copy(alpha = 0.30f)
      else -> Color(0xFFE0C3A6)
    }
    val irisTop = when (rankLevel) {
      1 -> Color(0xFF92400E)
      2 -> Color(0xFF4338CA)
      3 -> Color(0xFFB45309)
      4 -> Color(0xFF0369A1)
      5 -> Color(0xFF6B21A8)
      6 -> Color(0xFF047857)
      else -> Color(0xFF0F766E)
    }
    val irisBottom = when (rankLevel) {
      1 -> Color(0xFFFBBF24)
      2 -> Color(0xFFA5B4FC)
      3 -> Color(0xFFFDE047)
      4 -> Color(0xFF67E8F9)
      5 -> Color(0xFFF472B6)
      6 -> Color(0xFF6EE7B7)
      else -> Color(0xFF5EEAD4)
    }
    val collar = when (rankLevel) {
      0 -> accentColor
      else -> Color(spec.primaryArgb)
    }
    val cape = when (rankLevel) {
      3 -> Color(0xFFB45309)
      4 -> Color(0xFF0284C7)
      5 -> Color(0xFF7E22CE)
      6 -> Color(0xFF059669)
      else -> collar
    }
    CatPalette(
      furTop = furTop,
      furBottom = furBottom,
      furShadow = furShadow,
      innerEar = Color(0xFFF9A8D4),
      tuftWhite = Color(0xFFFFFBF7),
      cheekBlush = Color(0xFFFB7185).copy(alpha = 0.42f),
      cheekLine = Color(0xFFF43F5E).copy(alpha = 0.55f),
      inkOutline = Color(0xFF1E1B2E),
      whisker = Color(0xFF334155).copy(alpha = 0.55f),
      irisTop = irisTop,
      irisBottom = irisBottom,
      pupil = Color(0xFF111827),
      collar = collar,
      cape = cape,
      capeTrim = Color(0xFFFACC15),
      gold = Color(0xFFFACC15),
      goldHighlight = Color(0xFFFEF9C3),
      glow = Color(spec.glowArgb),
      sleepyBlue = Color(0xFF93C5FD),
      burstHeart = Color(0xFFFB7185),
      burstStar = Color(0xFFFACC15)
    )
  }

  val brushes = remember(px, palette) {
    CatBrushes(
      fur = Brush.verticalGradient(
        colors = listOf(palette.furTop, palette.furBottom),
        startY = px * 0.14f,
        endY = px * 0.90f
      ),
      iris = Brush.verticalGradient(
        colors = listOf(palette.irisTop, palette.irisBottom),
        startY = px * 0.34f,
        endY = px * 0.52f
      ),
      aura = Brush.radialGradient(
        colors = listOf(palette.glow.copy(alpha = 0.34f), palette.glow.copy(alpha = 0.08f), Color.Transparent),
        center = Offset(px * 0.5f, px * 0.52f),
        radius = px * 0.48f
      ),
      cape = Brush.verticalGradient(
        colors = listOf(palette.cape, palette.cape.copy(alpha = 0.85f)),
        startY = px * 0.54f,
        endY = px * 0.92f
      ),
      inkStrokeThin = Stroke(width = (px * 0.022f).coerceAtLeast(1.1f), cap = StrokeCap.Round, join = StrokeJoin.Round),
      inkStrokeMed = Stroke(width = (px * 0.030f).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round),
      lashStroke = Stroke(width = (px * 0.034f).coerceAtLeast(1.6f), cap = StrokeCap.Round, join = StrokeJoin.Round),
      tuftStroke = Stroke(width = (px * 0.018f).coerceAtLeast(1.0f), cap = StrokeCap.Round, join = StrokeJoin.Round),
      tailFillStroke = Stroke(width = px * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round),
      tailOutlineStroke = Stroke(width = px * 0.142f, cap = StrokeCap.Round, join = StrokeJoin.Round),
      collarStroke = Stroke(width = px * 0.056f, cap = StrokeCap.Round),
      zzzStroke = Stroke(width = (px * 0.024f).coerceAtLeast(1.2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
  }

  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w * 0.5f

    val breath = breathState.value
    val headTilt = headTiltState.value
    val earTwitch = earTwitchState.value
    val tailWave = tailWaveState.value
    val eyeOpen = blinkState.value
    val sparkle = sparkleState.value
    val zFrac = zzzState.value
    val burst = tapBurst.value
    val jumpOffset = tapJump.value * h

    val breathY = (breath - 0.5f) * h * 0.022f
    val bodyScaleY = 1f + (breath - 0.5f) * 0.035f
    val yOff = breathY + jumpOffset

    // 1. Rank Aura & Orbiting Starlight (Tier >= 1)
    if (rankLevel >= 1) {
      val auraAlphaScale = if (rankLevel >= 3) 1f else 0.55f
      drawCircle(
        brush = brushes.aura,
        radius = w * (if (rankLevel >= 3) 0.48f else 0.43f),
        center = Offset(cx, h * 0.52f + yOff * 0.35f),
        alpha = auraAlphaScale
      )
      val starCount = when {
        rankLevel >= 5 -> 4
        rankLevel >= 3 -> 3
        else -> 2
      }
      for (i in 0 until starCount) {
        val angle = (sparkle * 2f * PI.toFloat()) + (i * (2f * PI.toFloat() / starCount))
        val sx = cx + cos(angle) * w * 0.41f
        val sy = h * 0.48f + sin(angle) * h * 0.34f + yOff * 0.3f
        val twinkle = 0.55f + 0.45f * sin(sparkle * 4f * PI.toFloat() + i * 1.4f)
        val starColor = if (rankLevel >= 3) palette.goldHighlight else palette.glow
        drawFourPointStar(starPath, Offset(sx, sy), w * 0.040f * twinkle, starColor.copy(alpha = 0.85f * twinkle))
      }
    }

    // 2. Royal Capelet behind body (Tier >= 3)
    if (showCape) {
      val capeFlare = w * (0.24f + if (rankLevel >= 5) 0.06f else 0.02f)
      capePath.reset()
      capePath.moveTo(cx - w * 0.14f, h * 0.60f + yOff)
      capePath.quadraticTo(cx - capeFlare, h * 0.72f + yOff, cx - capeFlare * 1.05f, h * 0.87f + yOff)
      capePath.quadraticTo(cx, h * 0.91f + yOff, cx + capeFlare * 1.05f, h * 0.87f + yOff)
      capePath.quadraticTo(cx + capeFlare, h * 0.72f + yOff, cx + w * 0.14f, h * 0.60f + yOff)
      capePath.close()
      drawPath(capePath, brush = brushes.cape)
      drawPath(capePath, color = palette.capeTrim, style = brushes.inkStrokeThin)
    }

    // 3. Smooth S-Curve Wagging Tail
    val tailStartX = cx + w * 0.15f
    val tailStartY = h * 0.79f + yOff
    val swingX = tailWave * w * 0.085f
    val swingY = tailWave * h * 0.025f
    tailPath.reset()
    tailPath.moveTo(tailStartX, tailStartY)
    tailPath.cubicTo(
      cx + w * 0.34f + swingX * 0.4f, h * 0.84f + yOff,
      cx + w * 0.44f + swingX, h * 0.64f + yOff + swingY,
      cx + w * 0.33f + swingX * 1.15f, h * 0.48f + yOff - swingY
    )
    drawPath(tailPath, color = palette.inkOutline, style = brushes.tailOutlineStroke)
    drawPath(tailPath, brush = brushes.fur, style = brushes.tailFillStroke)

    // 4. Chubby Anime Sitting Body + Paws + Chest Tuft
    val bodyTop = h * 0.57f + yOff
    val bodyHeight = h * 0.30f * bodyScaleY
    bodyPath.reset()
    bodyPath.moveTo(cx - w * 0.16f, bodyTop)
    bodyPath.cubicTo(
      cx - w * 0.25f, bodyTop + bodyHeight * 0.45f,
      cx - w * 0.23f, bodyTop + bodyHeight,
      cx - w * 0.10f, bodyTop + bodyHeight
    )
    bodyPath.lineTo(cx + w * 0.10f, bodyTop + bodyHeight)
    bodyPath.cubicTo(
      cx + w * 0.23f, bodyTop + bodyHeight,
      cx + w * 0.25f, bodyTop + bodyHeight * 0.45f,
      cx + w * 0.16f, bodyTop
    )
    bodyPath.close()
    drawPath(bodyPath, brush = brushes.fur)
    drawPath(bodyPath, color = palette.inkOutline, style = brushes.inkStrokeMed)

    // Fluffy chest tuft
    chestTuftPath.reset()
    chestTuftPath.moveTo(cx - w * 0.075f, h * 0.66f + yOff)
    chestTuftPath.quadraticTo(cx - w * 0.03f, h * 0.73f + yOff, cx, h * 0.705f + yOff)
    chestTuftPath.quadraticTo(cx + w * 0.03f, h * 0.73f + yOff, cx + w * 0.075f, h * 0.66f + yOff)
    chestTuftPath.close()
    drawPath(chestTuftPath, color = palette.tuftWhite)

    // Tucked cute front paws
    val pawY = bodyTop + bodyHeight - h * 0.045f
    drawOval(
      color = palette.tuftWhite,
      topLeft = Offset(cx - w * 0.145f, pawY),
      size = Size(w * 0.105f, h * 0.065f)
    )
    drawOval(
      color = palette.inkOutline,
      topLeft = Offset(cx - w * 0.145f, pawY),
      size = Size(w * 0.105f, h * 0.065f),
      style = brushes.inkStrokeThin
    )
    drawOval(
      color = palette.tuftWhite,
      topLeft = Offset(cx + w * 0.040f, pawY),
      size = Size(w * 0.105f, h * 0.065f)
    )
    drawOval(
      color = palette.inkOutline,
      topLeft = Offset(cx + w * 0.040f, pawY),
      size = Size(w * 0.105f, h * 0.065f),
      style = brushes.inkStrokeThin
    )

    // 5. Head Group (with gentle anime head tilt)
    val headPivot = Offset(cx, h * 0.56f + yOff)
    rotate(degrees = headTilt, pivot = headPivot) {
      // Left & Right Anime Ears (left ear twitches)
      rotate(degrees = earTwitch * 7f, pivot = Offset(cx - w * 0.19f, h * 0.30f + yOff)) {
        leftEarPath.reset()
        leftEarPath.moveTo(cx - w * 0.255f, h * 0.39f + yOff)
        leftEarPath.quadraticTo(cx - w * 0.295f, h * 0.22f + yOff, cx - w * 0.265f, h * 0.135f + yOff)
        leftEarPath.quadraticTo(cx - w * 0.155f, h * 0.18f + yOff, cx - w * 0.085f, h * 0.26f + yOff)
        leftEarPath.close()
        drawPath(leftEarPath, brush = brushes.fur)
        drawPath(leftEarPath, color = palette.inkOutline, style = brushes.inkStrokeMed)

        leftInnerEarPath.reset()
        leftInnerEarPath.moveTo(cx - w * 0.225f, h * 0.34f + yOff)
        leftInnerEarPath.lineTo(cx - w * 0.240f, h * 0.19f + yOff)
        leftInnerEarPath.lineTo(cx - w * 0.120f, h * 0.265f + yOff)
        leftInnerEarPath.close()
        drawPath(leftInnerEarPath, color = palette.innerEar)

        // Fluffy inner-ear fur tuft
        earTuftPath.reset()
        earTuftPath.moveTo(cx - w * 0.205f, h * 0.315f + yOff)
        earTuftPath.quadraticTo(cx - w * 0.175f, h * 0.295f + yOff, cx - w * 0.150f, h * 0.315f + yOff)
        earTuftPath.quadraticTo(cx - w * 0.175f, h * 0.335f + yOff, cx - w * 0.205f, h * 0.315f + yOff)
        drawPath(earTuftPath, color = palette.tuftWhite)
      }

      rotate(degrees = -earTwitch * 4f, pivot = Offset(cx + w * 0.19f, h * 0.30f + yOff)) {
        rightEarPath.reset()
        rightEarPath.moveTo(cx + w * 0.255f, h * 0.39f + yOff)
        rightEarPath.quadraticTo(cx + w * 0.295f, h * 0.22f + yOff, cx + w * 0.265f, h * 0.135f + yOff)
        rightEarPath.quadraticTo(cx + w * 0.155f, h * 0.18f + yOff, cx + w * 0.085f, h * 0.26f + yOff)
        rightEarPath.close()
        drawPath(rightEarPath, brush = brushes.fur)
        drawPath(rightEarPath, color = palette.inkOutline, style = brushes.inkStrokeMed)

        rightInnerEarPath.reset()
        rightInnerEarPath.moveTo(cx + w * 0.225f, h * 0.34f + yOff)
        rightInnerEarPath.lineTo(cx + w * 0.240f, h * 0.19f + yOff)
        rightInnerEarPath.lineTo(cx + w * 0.120f, h * 0.265f + yOff)
        rightInnerEarPath.close()
        drawPath(rightInnerEarPath, color = palette.innerEar)

        // Fluffy inner-ear fur tuft
        earTuftPath.reset()
        earTuftPath.moveTo(cx + w * 0.205f, h * 0.315f + yOff)
        earTuftPath.quadraticTo(cx + w * 0.175f, h * 0.295f + yOff, cx + w * 0.150f, h * 0.315f + yOff)
        earTuftPath.quadraticTo(cx + w * 0.175f, h * 0.335f + yOff, cx + w * 0.205f, h * 0.315f + yOff)
        drawPath(earTuftPath, color = palette.tuftWhite)
      }

      // Anime Chibi Head Silhouette (rounded top + soft chubby cheeks)
      headPath.reset()
      headPath.moveTo(cx, h * 0.23f + yOff)
      headPath.cubicTo(
        cx + w * 0.20f, h * 0.23f + yOff,
        cx + w * 0.295f, h * 0.34f + yOff,
        cx + w * 0.285f, h * 0.465f + yOff
      )
      headPath.cubicTo(
        cx + w * 0.275f, h * 0.585f + yOff,
        cx + w * 0.15f, h * 0.635f + yOff,
        cx, h * 0.635f + yOff
      )
      headPath.cubicTo(
        cx - w * 0.15f, h * 0.635f + yOff,
        cx - w * 0.275f, h * 0.585f + yOff,
        cx - w * 0.285f, h * 0.465f + yOff
      )
      headPath.cubicTo(
        cx - w * 0.295f, h * 0.34f + yOff,
        cx - w * 0.20f, h * 0.23f + yOff,
        cx, h * 0.23f + yOff
      )
      headPath.close()
      drawPath(headPath, brush = brushes.fur)

      // Cel-shaded lower-right cheek/chin shadow crescent
      headShadowPath.reset()
      headShadowPath.moveTo(cx - w * 0.17f, h * 0.58f + yOff)
      headShadowPath.cubicTo(
        cx - w * 0.05f, h * 0.625f + yOff,
        cx + w * 0.18f, h * 0.59f + yOff,
        cx + w * 0.25f, h * 0.46f + yOff
      )
      headShadowPath.cubicTo(
        cx + w * 0.255f, h * 0.56f + yOff,
        cx + w * 0.13f, h * 0.63f + yOff,
        cx, h * 0.63f + yOff
      )
      headShadowPath.cubicTo(
        cx - w * 0.09f, h * 0.63f + yOff,
        cx - w * 0.15f, h * 0.605f + yOff,
        cx - w * 0.17f, h * 0.58f + yOff
      )
      headShadowPath.close()
      drawPath(headShadowPath, color = palette.furShadow)

      // Soft top-left anime hair/fur highlight
      drawOval(
        color = Color.White.copy(alpha = 0.45f),
        topLeft = Offset(cx - w * 0.14f, h * 0.26f + yOff),
        size = Size(w * 0.14f, h * 0.045f)
      )

      // Crisp head outline
      drawPath(headPath, color = palette.inkOutline, style = brushes.inkStrokeMed)

      // Rosy anime cheeks + diagonal blush lines
      drawOval(
        color = palette.cheekBlush,
        topLeft = Offset(cx - w * 0.23f, h * 0.485f + yOff),
        size = Size(w * 0.095f, h * 0.052f)
      )
      drawOval(
        color = palette.cheekBlush,
        topLeft = Offset(cx + w * 0.135f, h * 0.485f + yOff),
        size = Size(w * 0.095f, h * 0.052f)
      )
      for (i in 0..1) {
        val dx = i * w * 0.025f
        drawLine(
          color = palette.cheekLine,
          start = Offset(cx - w * 0.205f + dx, h * 0.522f + yOff),
          end = Offset(cx - w * 0.185f + dx, h * 0.495f + yOff),
          strokeWidth = (w * 0.014f).coerceAtLeast(1f),
          cap = StrokeCap.Round
        )
        drawLine(
          color = palette.cheekLine,
          start = Offset(cx + w * 0.160f + dx, h * 0.522f + yOff),
          end = Offset(cx + w * 0.180f + dx, h * 0.495f + yOff),
          strokeWidth = (w * 0.014f).coerceAtLeast(1f),
          cap = StrokeCap.Round
        )
      }

      // 6. Big Shiny 2D Anime Eyes
      val isHappyBurstEyes = burst in 0.05f..0.62f
      val leftEyeCx = cx - w * 0.118f
      val rightEyeCx = cx + w * 0.118f
      val eyeCy = h * 0.425f + yOff

      if (mood == CatMood.SLEEPY && !isHappyBurstEyes) {
        // Cozy closed anime sleeping eyes
        drawAnimeClosedEye(lashPath, leftEyeCx, eyeCy, w * 0.062f, h * 0.025f, upward = false, palette.inkOutline, brushes.lashStroke)
        drawAnimeClosedEye(lashPath, rightEyeCx, eyeCy, w * 0.062f, h * 0.025f, upward = false, palette.inkOutline, brushes.lashStroke)
      } else if (isHappyBurstEyes) {
        // Joyful "^ ^" curved anime eyes on tap
        drawAnimeClosedEye(lashPath, leftEyeCx, eyeCy + h * 0.01f, w * 0.060f, h * 0.032f, upward = true, palette.inkOutline, brushes.lashStroke)
        drawAnimeClosedEye(lashPath, rightEyeCx, eyeCy + h * 0.01f, w * 0.060f, h * 0.032f, upward = true, palette.inkOutline, brushes.lashStroke)
      } else {
        val eyeRx = if (mood == CatMood.ALERT) w * 0.068f else w * 0.064f
        val eyeRy = (if (mood == CatMood.ALERT) h * 0.076f else h * 0.070f) * eyeOpen
        if (eyeOpen < 0.25f) {
          drawAnimeClosedEye(lashPath, leftEyeCx, eyeCy, w * 0.060f, h * 0.015f, upward = false, palette.inkOutline, brushes.lashStroke)
          drawAnimeClosedEye(lashPath, rightEyeCx, eyeCy, w * 0.060f, h * 0.015f, upward = false, palette.inkOutline, brushes.lashStroke)
        } else {
          drawAnimeOpenEye(
            cx = leftEyeCx,
            cy = eyeCy,
            rx = eyeRx,
            ry = eyeRy,
            isLeft = true,
            irisBrush = brushes.iris,
            pupilColor = palette.pupil,
            lashColor = palette.inkOutline,
            lashStroke = brushes.lashStroke,
            lashPath = lashPath,
            starPath = starPath,
            showStarHighlight = rankLevel >= 3 || mood == CatMood.HAPPY
          )
          drawAnimeOpenEye(
            cx = rightEyeCx,
            cy = eyeCy,
            rx = eyeRx,
            ry = eyeRy,
            isLeft = false,
            irisBrush = brushes.iris,
            pupilColor = palette.pupil,
            lashColor = palette.inkOutline,
            lashStroke = brushes.lashStroke,
            lashPath = lashPath,
            starPath = starPath,
            showStarHighlight = rankLevel >= 3 || mood == CatMood.HAPPY
          )
        }

        if (mood == CatMood.ALERT) {
          // Surprised/alert raised anime brows
          drawLine(
            color = palette.inkOutline.copy(alpha = 0.82f),
            start = Offset(cx - w * 0.175f, h * 0.328f + yOff),
            end = Offset(cx - w * 0.085f, h * 0.312f + yOff),
            strokeWidth = (w * 0.022f).coerceAtLeast(1.1f),
            cap = StrokeCap.Round
          )
          drawLine(
            color = palette.inkOutline.copy(alpha = 0.82f),
            start = Offset(cx + w * 0.175f, h * 0.328f + yOff),
            end = Offset(cx + w * 0.085f, h * 0.312f + yOff),
            strokeWidth = (w * 0.022f).coerceAtLeast(1.1f),
            cap = StrokeCap.Round
          )
        }
      }

      // Cute pink anime nose & ":3" / surprised / happy mouth
      drawCircle(
        color = palette.innerEar,
        radius = w * 0.022f,
        center = Offset(cx, h * 0.492f + yOff)
      )
      mouthPath.reset()
      if (isHappyBurstEyes) {
        mouthPath.moveTo(cx - w * 0.055f, h * 0.525f + yOff)
        mouthPath.quadraticTo(cx, h * 0.585f + yOff, cx + w * 0.055f, h * 0.525f + yOff)
        mouthPath.close()
        drawPath(mouthPath, color = palette.burstHeart)
        drawPath(mouthPath, color = palette.inkOutline, style = brushes.tuftStroke)
      } else if (mood == CatMood.ALERT) {
        drawOval(
          color = palette.burstHeart.copy(alpha = 0.85f),
          topLeft = Offset(cx - w * 0.022f, h * 0.522f + yOff),
          size = Size(w * 0.044f, h * 0.038f)
        )
        drawOval(
          color = palette.inkOutline,
          topLeft = Offset(cx - w * 0.022f, h * 0.522f + yOff),
          size = Size(w * 0.044f, h * 0.038f),
          style = brushes.tuftStroke
        )
      } else {
        mouthPath.moveTo(cx - w * 0.058f, h * 0.528f + yOff)
        mouthPath.quadraticTo(cx - w * 0.025f, h * 0.558f + yOff, cx, h * 0.522f + yOff)
        mouthPath.quadraticTo(cx + w * 0.025f, h * 0.558f + yOff, cx + w * 0.058f, h * 0.528f + yOff)
        drawPath(mouthPath, color = palette.inkOutline, style = brushes.inkStrokeThin)
      }

      // Delicate anime whiskers
      val wStroke = (w * 0.015f).coerceAtLeast(1f)
      drawLine(palette.whisker, Offset(cx - w * 0.22f, h * 0.47f + yOff), Offset(cx - w * 0.35f, h * 0.445f + yOff), wStroke, StrokeCap.Round)
      drawLine(palette.whisker, Offset(cx - w * 0.22f, h * 0.505f + yOff), Offset(cx - w * 0.35f, h * 0.515f + yOff), wStroke, StrokeCap.Round)
      drawLine(palette.whisker, Offset(cx + w * 0.22f, h * 0.47f + yOff), Offset(cx + w * 0.35f, h * 0.445f + yOff), wStroke, StrokeCap.Round)
      drawLine(palette.whisker, Offset(cx + w * 0.22f, h * 0.505f + yOff), Offset(cx + w * 0.35f, h * 0.515f + yOff), wStroke, StrokeCap.Round)

      // Ornate Royal Crown for Tier >= 5
      if (showCrown) {
        crownPath.reset()
        crownPath.moveTo(cx - w * 0.13f, h * 0.245f + yOff)
        crownPath.lineTo(cx - w * 0.155f, h * 0.095f + yOff)
        crownPath.lineTo(cx - w * 0.055f, h * 0.165f + yOff)
        crownPath.lineTo(cx, h * 0.060f + yOff)
        crownPath.lineTo(cx + w * 0.055f, h * 0.165f + yOff)
        crownPath.lineTo(cx + w * 0.155f, h * 0.095f + yOff)
        crownPath.lineTo(cx + w * 0.13f, h * 0.245f + yOff)
        crownPath.close()
        drawPath(crownPath, color = palette.gold)
        drawPath(crownPath, color = palette.inkOutline, style = brushes.tuftStroke)
        drawCircle(
          color = if (rankLevel == 6) Color(0xFF10B981) else Color(0xFFA855F7),
          radius = w * 0.024f,
          center = Offset(cx, h * 0.18f + yOff)
        )
      }

      if (showSunglasses) {
        val glassY = h * 0.375f + yOff
        drawRoundRect(
          color = Color(0xFF0F172A),
          topLeft = Offset(cx - w * 0.18f, glassY),
          size = Size(w * 0.145f, h * 0.088f),
          cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
        drawRoundRect(
          color = Color(0xFF0F172A),
          topLeft = Offset(cx + w * 0.035f, glassY),
          size = Size(w * 0.145f, h * 0.088f),
          cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
        drawLine(
          color = Color(0xFF334155),
          start = Offset(cx - w * 0.035f, glassY + h * 0.03f),
          end = Offset(cx + w * 0.035f, glassY + h * 0.03f),
          strokeWidth = w * 0.022f
        )
      }
    }

    // 7. Curved Collar & Bell / Diamond Crystal Pendant
    if (showScarf) {
      // Cozy Winter Scarf
      drawRoundRect(
        color = Color(0xFFE11D48),
        topLeft = Offset(cx - w * 0.16f, h * 0.605f + yOff),
        size = Size(w * 0.32f, h * 0.068f),
        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
      )
      drawRoundRect(
        color = Color(0xFFFB7185),
        topLeft = Offset(cx + w * 0.04f, h * 0.635f + yOff),
        size = Size(w * 0.075f, h * 0.135f),
        cornerRadius = CornerRadius(w * 0.025f, w * 0.025f)
      )
    }
    if (showCollar) {
      collarPath.reset()
      collarPath.moveTo(cx - w * 0.145f, h * 0.625f + yOff)
      collarPath.quadraticTo(cx, h * 0.658f + yOff, cx + w * 0.145f, h * 0.625f + yOff)
      drawPath(collarPath, color = palette.collar, style = brushes.collarStroke)
    }
    if (showDiamond) {
      // Diamond pendant
      val dy = h * 0.665f + yOff
      diamondPath.reset()
      diamondPath.moveTo(cx, dy - h * 0.045f)
      diamondPath.lineTo(cx + w * 0.045f, dy)
      diamondPath.lineTo(cx, dy + h * 0.052f)
      diamondPath.lineTo(cx - w * 0.045f, dy)
      diamondPath.close()
      drawPath(diamondPath, color = Color(0xFF38BDF8))
      drawPath(diamondPath, color = Color.White.copy(alpha = 0.8f), style = brushes.tuftStroke)
    } else if (showCollar) {
      // Golden bell with highlight
      val bellCenter = Offset(cx, h * 0.66f + yOff)
      drawCircle(color = palette.gold, radius = w * 0.046f, center = bellCenter)
      drawCircle(color = palette.inkOutline, radius = w * 0.046f, center = bellCenter, style = brushes.tuftStroke)
      drawCircle(color = palette.goldHighlight, radius = w * 0.015f, center = Offset(cx - w * 0.014f, bellCenter.y - w * 0.014f))
    }

    if (showBook) {
      // Cozy Focus Book beside paws
      val bkLeft = cx - w * 0.30f
      val bkTop = h * 0.74f + yOff
      drawRoundRect(
        color = Color(0xFF2563EB),
        topLeft = Offset(bkLeft, bkTop),
        size = Size(w * 0.15f, h * 0.11f),
        cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
      )
      drawRoundRect(
        color = Color(0xFFF8FAFC),
        topLeft = Offset(bkLeft + w * 0.02f, bkTop + h * 0.015f),
        size = Size(w * 0.11f, h * 0.075f),
        cornerRadius = CornerRadius(w * 0.01f, w * 0.01f)
      )
    }

    // 7b. Contextual Pose Cues (Focus / Charging / Vacation)
    when (pose) {
      CatPose.FOCUS -> {
        // Focused indigo ring cue above head
        drawCircle(
          color = Color(0xFF818CF8).copy(alpha = 0.65f),
          radius = w * 0.065f,
          center = Offset(cx - w * 0.28f, h * 0.24f + yOff),
          style = brushes.tuftStroke
        )
        drawCircle(
          color = Color(0xFFA5B4FC),
          radius = w * 0.024f,
          center = Offset(cx - w * 0.28f, h * 0.24f + yOff)
        )
      }
      CatPose.CHARGING -> {
        // Warm amber energy spark
        drawCircle(
          color = Color(0xFFFBBF24).copy(alpha = 0.28f),
          radius = w * 0.09f,
          center = Offset(cx - w * 0.29f, h * 0.27f + yOff)
        )
        drawCircle(
          color = Color(0xFFF59E0B),
          radius = w * 0.042f,
          center = Offset(cx - w * 0.29f, h * 0.27f + yOff)
        )
      }
      CatPose.VACATION -> {
        // Sunny vacation orb
        drawCircle(
          color = Color(0xFF38BDF8).copy(alpha = 0.26f),
          radius = w * 0.095f,
          center = Offset(cx - w * 0.29f, h * 0.23f + yOff)
        )
        drawCircle(
          color = Color(0xFFFACC15),
          radius = w * 0.050f,
          center = Offset(cx - w * 0.29f, h * 0.23f + yOff)
        )
      }
      CatPose.NORMAL -> Unit
    }

    // 8. Floating Sleepy "Z" mark
    if (mood == CatMood.SLEEPY) {
      val zx = cx + w * (0.28f + 0.08f * zFrac)
      val zy = h * (0.25f - 0.15f * zFrac)
      val zAlpha = (1f - zFrac).coerceIn(0.15f, 0.92f)
      zzzPath.reset()
      zzzPath.moveTo(zx, zy)
      zzzPath.lineTo(zx + w * 0.08f, zy)
      zzzPath.lineTo(zx, zy + h * 0.08f)
      zzzPath.lineTo(zx + w * 0.08f, zy + h * 0.08f)
      drawPath(zzzPath, color = palette.sleepyBlue.copy(alpha = zAlpha), style = brushes.zzzStroke)
    }

    // 9. Tap Reaction: Radiating Hearts & Stars Burst
    if (burst > 0.01f && burst < 0.99f) {
      val burstAlpha = (1f - burst).coerceIn(0f, 1f)
      val spread = w * (0.18f + 0.34f * burst)
      for (i in 0 until 6) {
        val rad = (-PI.toFloat() * 0.85f) + i * (PI.toFloat() * 0.70f / 5f)
        val pxPos = Offset(
          x = cx + cos(rad) * spread,
          y = h * 0.36f + sin(rad) * spread * 0.9f
        )
        val pSize = w * 0.055f * (1f - burst * 0.35f)
        if (i % 2 == 0) {
          drawMiniHeart(heartPath, pxPos, pSize, palette.burstHeart.copy(alpha = burstAlpha))
        } else {
          drawFourPointStar(starPath, pxPos, pSize, palette.burstStar.copy(alpha = burstAlpha))
        }
      }
    }
  }
}

private fun DrawScope.drawAnimeClosedEye(
  path: Path,
  cx: Float,
  cy: Float,
  halfW: Float,
  archH: Float,
  upward: Boolean,
  color: Color,
  stroke: Stroke
) {
  path.reset()
  path.moveTo(cx - halfW, cy)
  path.quadraticTo(cx, if (upward) cy - archH else cy + archH, cx + halfW, cy)
  drawPath(path, color = color, style = stroke)
}

private fun DrawScope.drawAnimeOpenEye(
  cx: Float,
  cy: Float,
  rx: Float,
  ry: Float,
  isLeft: Boolean,
  irisBrush: Brush,
  pupilColor: Color,
  lashColor: Color,
  lashStroke: Stroke,
  lashPath: Path,
  starPath: Path,
  showStarHighlight: Boolean
) {
  val topLeft = Offset(cx - rx, cy - ry)
  val eyeSize = Size(rx * 2f, ry * 2f)

  // Sclera base
  drawOval(color = Color.White, topLeft = topLeft, size = eyeSize)

  // Multi-layered Iris gradient
  val irisRx = rx * 0.84f
  val irisRy = ry * 0.90f
  drawOval(
    brush = irisBrush,
    topLeft = Offset(cx - irisRx, cy - irisRy + ry * 0.06f),
    size = Size(irisRx * 2f, irisRy * 2f)
  )

  // Deep Pupil
  drawOval(
    color = pupilColor,
    topLeft = Offset(cx - irisRx * 0.52f, cy - irisRy * 0.44f + ry * 0.08f),
    size = Size(irisRx * 1.04f, irisRy * 0.92f)
  )

  // Dual Anime Specular Catchlights
  drawCircle(
    color = Color.White,
    radius = rx * 0.30f,
    center = Offset(cx - rx * 0.28f, cy - ry * 0.30f)
  )
  if (showStarHighlight) {
    drawFourPointStar(
      starPath,
      Offset(cx + rx * 0.26f, cy + ry * 0.32f),
      rx * 0.24f,
      Color.White.copy(alpha = 0.92f)
    )
  } else {
    drawCircle(
      color = Color.White.copy(alpha = 0.88f),
      radius = rx * 0.16f,
      center = Offset(cx + rx * 0.26f, cy + ry * 0.32f)
    )
  }

  // Curved Anime Upper Eyelash with subtle outer wing
  lashPath.reset()
  val wingDir = if (isLeft) -1f else 1f
  lashPath.moveTo(cx - rx * 1.08f, cy - ry * 0.15f)
  lashPath.quadraticTo(cx, cy - ry * 1.18f, cx + rx * 1.08f, cy - ry * 0.15f)
  if (wingDir < 0f) {
    lashPath.moveTo(cx - rx * 1.02f, cy - ry * 0.22f)
    lashPath.lineTo(cx - rx * 1.25f, cy - ry * 0.45f)
  } else {
    lashPath.moveTo(cx + rx * 1.02f, cy - ry * 0.22f)
    lashPath.lineTo(cx + rx * 1.25f, cy - ry * 0.45f)
  }
  drawPath(lashPath, color = lashColor, style = lashStroke)
}

private fun DrawScope.drawFourPointStar(
  path: Path,
  center: Offset,
  radius: Float,
  color: Color
) {
  if (radius <= 0.4f) return
  val inner = radius * 0.32f
  path.reset()
  path.moveTo(center.x, center.y - radius)
  path.lineTo(center.x + inner, center.y - inner)
  path.lineTo(center.x + radius, center.y)
  path.lineTo(center.x + inner, center.y + inner)
  path.lineTo(center.x, center.y + radius)
  path.lineTo(center.x - inner, center.y + inner)
  path.lineTo(center.x - radius, center.y)
  path.lineTo(center.x - inner, center.y - inner)
  path.close()
  drawPath(path, color = color)
}

private fun DrawScope.drawMiniHeart(
  path: Path,
  center: Offset,
  size: Float,
  color: Color
) {
  if (size <= 0.5f) return
  path.reset()
  path.moveTo(center.x, center.y + size * 0.55f)
  path.cubicTo(
    center.x - size * 1.1f, center.y - size * 0.15f,
    center.x - size * 0.55f, center.y - size * 0.95f,
    center.x, center.y - size * 0.35f
  )
  path.cubicTo(
    center.x + size * 0.55f, center.y - size * 0.95f,
    center.x + size * 1.1f, center.y - size * 0.15f,
    center.x, center.y + size * 0.55f
  )
  path.close()
  drawPath(path, color = color)
}

private data class CatPalette(
  val furTop: Color,
  val furBottom: Color,
  val furShadow: Color,
  val innerEar: Color,
  val tuftWhite: Color,
  val cheekBlush: Color,
  val cheekLine: Color,
  val inkOutline: Color,
  val whisker: Color,
  val irisTop: Color,
  val irisBottom: Color,
  val pupil: Color,
  val collar: Color,
  val cape: Color,
  val capeTrim: Color,
  val gold: Color,
  val goldHighlight: Color,
  val glow: Color,
  val sleepyBlue: Color,
  val burstHeart: Color,
  val burstStar: Color
)

private data class CatBrushes(
  val fur: Brush,
  val iris: Brush,
  val aura: Brush,
  val cape: Brush,
  val inkStrokeThin: Stroke,
  val inkStrokeMed: Stroke,
  val lashStroke: Stroke,
  val tuftStroke: Stroke,
  val tailFillStroke: Stroke,
  val tailOutlineStroke: Stroke,
  val collarStroke: Stroke,
  val zzzStroke: Stroke
)

@Composable
internal fun RankEmblemBadge(
  rankLevel: Int,
  modifier: Modifier = Modifier,
  size: Dp = 36.dp,
  unlocked: Boolean = true,
  animated: Boolean = true
) {
  val isActive = rememberIsLifecycleActive() && animated && unlocked
  val px = with(LocalDensity.current) { size.toPx() }.coerceAtLeast(1f)
  val pulseState: State<Float> = if (isActive) {
    val transition = rememberInfiniteTransition(label = "rank_emblem_$rankLevel")
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 2400, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "emblem_pulse"
    )
  } else {
    StaticZeroState
  }

  val spec = remember(rankLevel) { StreakRankHelper.visualSpec(rankLevel) }
  val hexPath = remember { Path() }
  val innerHexPath = remember { Path() }
  val crestPath = remember { Path() }
  val starPath = remember { Path() }

  val frameBrush = remember(px, rankLevel, unlocked) {
    if (unlocked) {
      Brush.linearGradient(
        colors = listOf(Color(spec.frameStartArgb), Color(spec.frameEndArgb), Color(spec.primaryArgb)),
        start = Offset.Zero,
        end = Offset(px, px)
      )
    } else {
      Brush.linearGradient(
        colors = listOf(Color(0xFF64748B).copy(alpha = 0.45f), Color(0xFF94A3B8).copy(alpha = 0.35f)),
        start = Offset.Zero,
        end = Offset(px, px)
      )
    }
  }
  val coreBrush = remember(px, rankLevel, unlocked) {
    if (unlocked) {
      Brush.radialGradient(
        colors = listOf(Color(spec.primaryArgb).copy(alpha = 0.92f), Color(spec.darkBgEndArgb)),
        center = Offset(px * 0.5f, px * 0.45f),
        radius = px * 0.55f
      )
    } else {
      Brush.radialGradient(
        colors = listOf(Color(0xFF334155).copy(alpha = 0.5f), Color(0xFF1E293B).copy(alpha = 0.6f)),
        center = Offset(px * 0.5f, px * 0.5f),
        radius = px * 0.5f
      )
    }
  }
  val frameStroke = remember(px) { Stroke(width = (px * 0.08f).coerceAtLeast(1.5f), join = StrokeJoin.Round) }
  val glowColor = remember(rankLevel) { Color(spec.glowArgb) }
  val crestColor = remember(rankLevel, unlocked) {
    if (unlocked) Color(spec.frameEndArgb) else Color(0xFF94A3B8).copy(alpha = 0.55f)
  }

  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val rOuter = w * 0.44f
    val rInner = w * 0.36f
    val pulse = pulseState.value

    if (unlocked && rankLevel >= 3) {
      val glowAlpha = 0.16f + 0.10f * sin(pulse * 2f * PI.toFloat())
      drawCircle(color = glowColor.copy(alpha = glowAlpha), radius = w * 0.49f, center = Offset(cx, cy))
    }

    buildHexagonPath(hexPath, cx, cy, rOuter)
    buildHexagonPath(innerHexPath, cx, cy, rInner)

    drawPath(innerHexPath, brush = coreBrush)
    drawPath(hexPath, brush = frameBrush, style = frameStroke)

    // Rank-specific crest icon inside the badge
    when (rankLevel) {
      1 -> { // Bronze Star Shield
        drawFourPointStar(crestPath, Offset(cx, cy), rInner * 0.55f, crestColor)
      }
      2 -> { // Silver Twin Wings / Chevron
        crestPath.reset()
        crestPath.moveTo(cx - rInner * 0.50f, cy + rInner * 0.15f)
        crestPath.lineTo(cx, cy - rInner * 0.42f)
        crestPath.lineTo(cx + rInner * 0.50f, cy + rInner * 0.15f)
        crestPath.lineTo(cx, cy - rInner * 0.05f)
        crestPath.close()
        drawPath(crestPath, color = crestColor)
      }
      3 -> { // Gold Medal Sunburst
        drawCircle(color = crestColor, radius = rInner * 0.34f, center = Offset(cx, cy))
        drawFourPointStar(crestPath, Offset(cx, cy), rInner * 0.64f, crestColor.copy(alpha = 0.72f))
      }
      4 -> { // Astral Diamond
        crestPath.reset()
        crestPath.moveTo(cx, cy - rInner * 0.58f)
        crestPath.lineTo(cx + rInner * 0.48f, cy)
        crestPath.lineTo(cx, cy + rInner * 0.58f)
        crestPath.lineTo(cx - rInner * 0.48f, cy)
        crestPath.close()
        drawPath(crestPath, color = crestColor)
      }
      5 -> { // Royal Crown
        crestPath.reset()
        crestPath.moveTo(cx - rInner * 0.50f, cy + rInner * 0.32f)
        crestPath.lineTo(cx - rInner * 0.56f, cy - rInner * 0.24f)
        crestPath.lineTo(cx - rInner * 0.20f, cy + rInner * 0.04f)
        crestPath.lineTo(cx, cy - rInner * 0.42f)
        crestPath.lineTo(cx + rInner * 0.20f, cy + rInner * 0.04f)
        crestPath.lineTo(cx + rInner * 0.56f, cy - rInner * 0.24f)
        crestPath.lineTo(cx + rInner * 0.50f, cy + rInner * 0.32f)
        crestPath.close()
        drawPath(crestPath, color = crestColor)
      }
      6 -> { // Celestial Halo Crown + Star
        crestPath.reset()
        crestPath.moveTo(cx - rInner * 0.52f, cy + rInner * 0.34f)
        crestPath.lineTo(cx - rInner * 0.58f, cy - rInner * 0.20f)
        crestPath.lineTo(cx - rInner * 0.20f, cy + rInner * 0.06f)
        crestPath.lineTo(cx, cy - rInner * 0.46f)
        crestPath.lineTo(cx + rInner * 0.20f, cy + rInner * 0.06f)
        crestPath.lineTo(cx + rInner * 0.58f, cy - rInner * 0.20f)
        crestPath.lineTo(cx + rInner * 0.52f, cy + rInner * 0.34f)
        crestPath.close()
        drawPath(crestPath, color = crestColor)
        drawCircle(color = Color(0xFF10B981), radius = rInner * 0.16f, center = Offset(cx, cy + rInner * 0.14f))
      }
      else -> { // Starter Sprout / Spark
        drawFourPointStar(crestPath, Offset(cx, cy), rInner * 0.46f, crestColor)
      }
    }

    if (unlocked && animated) {
      val twinkle = 0.4f + 0.6f * kotlin.math.abs(sin(pulse * PI.toFloat()))
      drawFourPointStar(starPath, Offset(cx + rOuter * 0.68f, cy - rOuter * 0.68f), w * 0.11f * twinkle, Color.White.copy(alpha = 0.85f * twinkle))
    }
  }
}

private fun buildHexagonPath(path: Path, cx: Float, cy: Float, radius: Float) {
  path.reset()
  for (i in 0 until 6) {
    val angle = (PI / 3.0 * i - PI / 2.0).toFloat()
    val x = cx + cos(angle) * radius
    val y = cy + sin(angle) * radius
    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
  }
  path.close()
}

@Composable
internal fun RankShimmerSweep(
  shimmerColor: Color,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 18.dp
) {
  val isActive = rememberIsLifecycleActive()
  val sweepState: State<Float> = if (isActive) {
    val transition = rememberInfiniteTransition(label = "rank_shimmer_sweep")
    transition.animateFloat(
      initialValue = -0.5f,
      targetValue = 1.5f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 3200, delayMillis = 1400, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "sweep_frac"
    )
  } else {
    StaticZeroState
  }

  val density = LocalDensity.current
  val bandWidthPx = with(density) { 140.dp.toPx() }
  val sweepBrush = remember(shimmerColor, bandWidthPx) {
    Brush.linearGradient(
      colors = listOf(
        Color.Transparent,
        shimmerColor.copy(alpha = 0.16f),
        shimmerColor.copy(alpha = 0.05f),
        Color.Transparent
      ),
      start = Offset.Zero,
      end = Offset(bandWidthPx, bandWidthPx * 0.55f)
    )
  }
  val clipShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

  Canvas(modifier = modifier.clip(clipShape)) {
    if (!isActive) return@Canvas
    val w = this.size.width
    val h = this.size.height
    val offsetX = (w + bandWidthPx) * sweepState.value - bandWidthPx
    translate(left = offsetX, top = 0f) {
      drawRect(
        brush = sweepBrush,
        topLeft = Offset.Zero,
        size = Size(bandWidthPx, h)
      )
    }
  }
}

@Composable
internal fun RankSparkleAura(
  sparkleColor: Color,
  rankLevel: Int,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 18.dp
) {
  val isActive = rememberIsLifecycleActive()
  val phaseState: State<Float> = if (isActive) {
    val transition = rememberInfiniteTransition(label = "rank_sparkle_aura")
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 3400, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "sparkle_phase"
    )
  } else {
    StaticZeroState
  }

  val starPath = remember { Path() }
  val clipShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
  val starCount = when {
    rankLevel >= 5 -> 6
    rankLevel >= 3 -> 5
    rankLevel >= 1 -> 4
    else -> 3
  }

  Canvas(modifier = modifier.clip(clipShape)) {
    if (!isActive) return@Canvas
    val w = this.size.width
    val h = this.size.height
    val phase = phaseState.value
    for (i in 0 until starCount) {
      val seed = (i + 1) * 0.27f
      val xFrac = ((0.18f + i * 0.19f) % 0.86f) + 0.07f
      val baseY = h * (0.20f + ((i * 0.29f) % 0.62f))
      val floatY = baseY - sin((phase + seed) * 2f * PI.toFloat()) * h * 0.08f
      val twinkle = 0.25f + 0.75f * kotlin.math.abs(sin((phase + seed * 1.7f) * 2f * PI.toFloat()))
      val radius = (3.5f + (rankLevel.coerceAtLeast(0) * 0.45f)) * (0.65f + 0.35f * twinkle)
      drawFourPointStar(
        path = starPath,
        center = Offset(w * xFrac, floatY),
        radius = radius,
        color = sparkleColor.copy(alpha = 0.55f * twinkle)
      )
    }
  }
}

@Composable
internal fun ShimmerBarOverlay(
  shimmerColor: Color,
  fraction: Float,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 4.dp
) {
  ShimmerBarOverlay(
    shimmerColor = shimmerColor,
    fractionProvider = { fraction },
    active = fraction > 0.02f,
    modifier = modifier,
    cornerRadius = cornerRadius
  )
}

@Composable
internal fun ShimmerBarOverlay(
  shimmerColor: Color,
  fractionProvider: () -> Float,
  active: Boolean = true,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 4.dp
) {
  val isActive = rememberIsLifecycleActive() && active
  val sweepState: State<Float> = if (isActive) {
    val transition = rememberInfiniteTransition(label = "bar_shimmer")
    transition.animateFloat(
      initialValue = -0.35f,
      targetValue = 1.35f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 2200, delayMillis = 900, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "bar_shimmer_frac"
    )
  } else {
    StaticZeroState
  }

  val density = LocalDensity.current
  val bandPx = with(density) { 64.dp.toPx() }
  val bandBrush = remember(shimmerColor, bandPx) {
    Brush.horizontalGradient(
      colors = listOf(
        Color.Transparent,
        shimmerColor.copy(alpha = 0.42f),
        Color.Transparent
      ),
      startX = 0f,
      endX = bandPx
    )
  }
  val clipShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

  Canvas(modifier = modifier.clip(clipShape)) {
    if (!isActive) return@Canvas
    val frac = fractionProvider().coerceIn(0f, 1f)
    if (frac <= 0.02f) return@Canvas
    val fillW = this.size.width * frac
    if (fillW <= 2f) return@Canvas
    val offsetX = (fillW + bandPx) * sweepState.value - bandPx
    if (offsetX + bandPx > 0f && offsetX < fillW) {
      translate(left = offsetX, top = 0f) {
        drawRect(
          brush = bandBrush,
          topLeft = Offset.Zero,
          size = Size(bandPx.coerceAtMost(fillW - offsetX).coerceAtLeast(0f), this.size.height)
        )
      }
    }
  }
}
