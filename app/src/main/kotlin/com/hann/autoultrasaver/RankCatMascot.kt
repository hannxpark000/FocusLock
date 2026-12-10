package com.hann.autoultrasaver

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

@Composable
internal fun RankCatMascot(
  rankLevel: Int,
  accentColor: Color,
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
  mood: CatMood = CatMood.HAPPY,
  tapTrigger: Int = 0
) {
  // Read animation states strictly inside Canvas DrawScope to skip Composition & Layout at 120 Hz.
  val transition = rememberInfiniteTransition(label = "rank_cat")
  val bobDuration = when (mood) {
    CatMood.ALERT -> 1100
    CatMood.SLEEPY -> 2200
    CatMood.HAPPY -> 1500
  }
  val tailDuration = when (mood) {
    CatMood.ALERT -> 750
    CatMood.SLEEPY -> 1900
    CatMood.HAPPY -> 1100
  }
  val bobState = transition.animateFloat(
    initialValue = -1.6f,
    targetValue = 1.6f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = bobDuration, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "cat_bob"
  )
  val tailAngleState = transition.animateFloat(
    initialValue = if (mood == CatMood.SLEEPY) -6f else -12f,
    targetValue = if (mood == CatMood.SLEEPY) 6f else 16f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = tailDuration, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "cat_tail"
  )
  val eyeOpenState = transition.animateFloat(
    initialValue = 1f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = keyframes {
        durationMillis = 3600
        1f at 0
        1f at 3150
        0.1f at 3300
        1f at 3480
      },
      repeatMode = RepeatMode.Restart
    ),
    label = "cat_blink"
  )
  val zzzDriftState = transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "cat_zzz"
  )

  val tapJump = remember { Animatable(0f) }
  LaunchedEffect(tapTrigger) {
    if (tapTrigger > 0) {
      tapJump.animateTo(-5.5f, animationSpec = tween(110, easing = FastOutSlowInEasing))
      tapJump.animateTo(
        0f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium
        )
      )
    }
  }

  // Reuse Path instances across frames for zero-allocation 120 Hz Canvas drawing.
  val tailPath = remember { Path() }
  val leftEar = remember { Path() }
  val rightEar = remember { Path() }
  val leftInner = remember { Path() }
  val rightInner = remember { Path() }
  val mouthPath = remember { Path() }
  val crownPath = remember { Path() }
  val sleepyEyeLeft = remember { Path() }
  val sleepyEyeRight = remember { Path() }
  val zzzPath = remember { Path() }

  val furColor = when (rankLevel) {
    1 -> Color(0xFFF3D5B5) // Warm cream
    2 -> Color(0xFFE5E7EB) // Silver cat
    3 -> Color(0xFFFDE68A) // Golden tabby
    4 -> Color(0xFFBAE6FD) // Diamond ice-blue cat
    5, 6 -> Color(0xFFFEF08A) // Royal gold cat
    else -> Color(0xFFF5E6D3) // Cozy starter cream
  }
  val innerEarColor = Color(0xFFF9A8D4)
  val cheekColor = remember { Color(0xFFF9A8D4).copy(alpha = 0.55f) }
  val collarColor = when (rankLevel) {
    1 -> Color(0xFFCD7F32) // Bronze
    2 -> Color(0xFF94A3B8) // Silver
    3 -> Color(0xFFF59E0B) // Gold
    4 -> Color(0xFF06B6D4) // Diamond
    5, 6 -> Color(0xFFEAB308) // Crown gold
    else -> accentColor
  }
  val haloColor = remember(collarColor) { collarColor.copy(alpha = 0.18f) }
  val outlineColor = Color(0xFF1E293B)
  val whiskerColor = remember { Color(0xFF1E293B).copy(alpha = 0.55f) }
  val goldColor = Color(0xFFFACC15)
  val sleepyAccent = Color(0xFF60A5FA)

  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w * 0.5f
    val yOff = (bobState.value + tapJump.value) * (h / 48f)
    val tailAngle = tailAngleState.value
    val eyeOpen = eyeOpenState.value

    // Soft rank halo behind higher-tier cats
    if (rankLevel >= 4) {
      drawCircle(
        color = haloColor,
        radius = w * 0.44f,
        center = Offset(cx, h * 0.54f + yOff * 0.4f)
      )
    }

    // Animated wagging tail
    rotate(degrees = tailAngle, pivot = Offset(cx + w * 0.18f, h * 0.78f + yOff)) {
      tailPath.reset()
      tailPath.moveTo(cx + w * 0.18f, h * 0.78f + yOff)
      tailPath.cubicTo(
        cx + w * 0.40f, h * 0.76f + yOff,
        cx + w * 0.44f, h * 0.54f + yOff,
        cx + w * 0.34f, h * 0.48f + yOff
      )
      drawPath(
        path = tailPath,
        color = furColor,
        style = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
      )
    }

    // Chubby sitting body
    drawRoundRect(
      color = furColor,
      topLeft = Offset(cx - w * 0.22f, h * 0.56f + yOff),
      size = Size(w * 0.44f, h * 0.32f),
      cornerRadius = CornerRadius(w * 0.20f, w * 0.20f)
    )

    // Left & right ears
    leftEar.reset()
    leftEar.moveTo(cx - w * 0.24f, h * 0.38f + yOff)
    leftEar.lineTo(cx - w * 0.27f, h * 0.15f + yOff)
    leftEar.lineTo(cx - w * 0.08f, h * 0.26f + yOff)
    leftEar.close()

    rightEar.reset()
    rightEar.moveTo(cx + w * 0.24f, h * 0.38f + yOff)
    rightEar.lineTo(cx + w * 0.27f, h * 0.15f + yOff)
    rightEar.lineTo(cx + w * 0.08f, h * 0.26f + yOff)
    rightEar.close()

    drawPath(leftEar, color = furColor)
    drawPath(rightEar, color = furColor)

    // Inner pink ears
    leftInner.reset()
    leftInner.moveTo(cx - w * 0.21f, h * 0.34f + yOff)
    leftInner.lineTo(cx - w * 0.23f, h * 0.20f + yOff)
    leftInner.lineTo(cx - w * 0.11f, h * 0.27f + yOff)
    leftInner.close()

    rightInner.reset()
    rightInner.moveTo(cx + w * 0.21f, h * 0.34f + yOff)
    rightInner.lineTo(cx + w * 0.23f, h * 0.20f + yOff)
    rightInner.lineTo(cx + w * 0.11f, h * 0.27f + yOff)
    rightInner.close()

    drawPath(leftInner, color = innerEarColor)
    drawPath(rightInner, color = innerEarColor)

    // Head
    drawOval(
      color = furColor,
      topLeft = Offset(cx - w * 0.27f, h * 0.23f + yOff),
      size = Size(w * 0.54f, h * 0.42f)
    )

    // Collar + bell/badge
    drawLine(
      color = collarColor,
      start = Offset(cx - w * 0.15f, h * 0.63f + yOff),
      end = Offset(cx + w * 0.15f, h * 0.63f + yOff),
      strokeWidth = h * 0.055f,
      cap = StrokeCap.Round
    )
    drawCircle(
      color = goldColor,
      radius = w * 0.045f,
      center = Offset(cx, h * 0.65f + yOff)
    )

    // Cute rosy cheeks
    drawOval(
      color = cheekColor,
      topLeft = Offset(cx - w * 0.21f, h * 0.46f + yOff),
      size = Size(w * 0.09f, h * 0.055f)
    )
    drawOval(
      color = cheekColor,
      topLeft = Offset(cx + w * 0.12f, h * 0.46f + yOff),
      size = Size(w * 0.09f, h * 0.055f)
    )

    // Eyes vary by mood
    val eyeR = if (mood == CatMood.ALERT) w * 0.050f else w * 0.045f
    if (mood == CatMood.SLEEPY) {
      // Cozy closed sleeping eyes
      val eyeStroke = Stroke(width = w * 0.030f, cap = StrokeCap.Round)
      sleepyEyeLeft.reset()
      sleepyEyeLeft.moveTo(cx - w * 0.17f, h * 0.41f + yOff)
      sleepyEyeLeft.quadraticTo(cx - w * 0.12f, h * 0.445f + yOff, cx - w * 0.07f, h * 0.41f + yOff)
      sleepyEyeRight.reset()
      sleepyEyeRight.moveTo(cx + w * 0.07f, h * 0.41f + yOff)
      sleepyEyeRight.quadraticTo(cx + w * 0.12f, h * 0.445f + yOff, cx + w * 0.17f, h * 0.41f + yOff)
      drawPath(sleepyEyeLeft, color = outlineColor, style = eyeStroke)
      drawPath(sleepyEyeRight, color = outlineColor, style = eyeStroke)

      // Floating sleepy "z" mark
      val zFrac = zzzDriftState.value
      val zx = cx + w * (0.28f + 0.07f * zFrac)
      val zy = h * (0.26f - 0.14f * zFrac)
      val zAlpha = (1f - zFrac).coerceIn(0.15f, 0.9f)
      zzzPath.reset()
      zzzPath.moveTo(zx, zy)
      zzzPath.lineTo(zx + w * 0.08f, zy)
      zzzPath.lineTo(zx, zy + h * 0.08f)
      zzzPath.lineTo(zx + w * 0.08f, zy + h * 0.08f)
      drawPath(
        zzzPath,
        color = sleepyAccent.copy(alpha = zAlpha),
        style = Stroke(width = w * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)
      )
    } else {
      val eyeH = (eyeR * 2f * eyeOpen).coerceAtLeast(h * 0.018f)
      drawOval(
        color = outlineColor,
        topLeft = Offset(cx - w * 0.12f - eyeR, h * 0.41f - eyeH / 2f + yOff),
        size = Size(eyeR * 2f, eyeH)
      )
      drawOval(
        color = outlineColor,
        topLeft = Offset(cx + w * 0.12f - eyeR, h * 0.41f - eyeH / 2f + yOff),
        size = Size(eyeR * 2f, eyeH)
      )
      if (eyeOpen > 0.5f) {
        drawCircle(
          color = Color.White,
          radius = eyeR * 0.35f,
          center = Offset(cx - w * 0.11f, h * 0.395f + yOff)
        )
        drawCircle(
          color = Color.White,
          radius = eyeR * 0.35f,
          center = Offset(cx + w * 0.13f, h * 0.395f + yOff)
        )
      }
      // Subtle perked alert brows when nearing daily limit (70%..99%)
      if (mood == CatMood.ALERT) {
        val browW = w * 0.022f
        drawLine(outlineColor.copy(alpha = 0.7f), Offset(cx - w * 0.16f, h * 0.34f + yOff), Offset(cx - w * 0.08f, h * 0.355f + yOff), browW, StrokeCap.Round)
        drawLine(outlineColor.copy(alpha = 0.7f), Offset(cx + w * 0.16f, h * 0.34f + yOff), Offset(cx + w * 0.08f, h * 0.355f + yOff), browW, StrokeCap.Round)
      }
    }

    // Little nose & ":3" mouth
    drawCircle(
      color = innerEarColor,
      radius = w * 0.025f,
      center = Offset(cx, h * 0.47f + yOff)
    )
    mouthPath.reset()
    mouthPath.moveTo(cx - w * 0.06f, h * 0.51f + yOff)
    mouthPath.quadraticTo(cx - w * 0.025f, h * 0.54f + yOff, cx, h * 0.505f + yOff)
    mouthPath.quadraticTo(cx + w * 0.025f, h * 0.54f + yOff, cx + w * 0.06f, h * 0.51f + yOff)
    drawPath(
      path = mouthPath,
      color = outlineColor,
      style = Stroke(width = w * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Whiskers
    val whiskerStroke = w * 0.018f
    drawLine(whiskerColor, Offset(cx - w * 0.20f, h * 0.45f + yOff), Offset(cx - w * 0.32f, h * 0.43f + yOff), whiskerStroke, StrokeCap.Round)
    drawLine(whiskerColor, Offset(cx - w * 0.20f, h * 0.49f + yOff), Offset(cx - w * 0.32f, h * 0.50f + yOff), whiskerStroke, StrokeCap.Round)
    drawLine(whiskerColor, Offset(cx + w * 0.20f, h * 0.45f + yOff), Offset(cx + w * 0.32f, h * 0.43f + yOff), whiskerStroke, StrokeCap.Round)
    drawLine(whiskerColor, Offset(cx + w * 0.20f, h * 0.49f + yOff), Offset(cx + w * 0.32f, h * 0.50f + yOff), whiskerStroke, StrokeCap.Round)

    // Crown for 6-month (5) and 12-month (6) ranks
    if (rankLevel >= 5) {
      crownPath.reset()
      crownPath.moveTo(cx - w * 0.13f, h * 0.24f + yOff)
      crownPath.lineTo(cx - w * 0.15f, h * 0.10f + yOff)
      crownPath.lineTo(cx - w * 0.05f, h * 0.17f + yOff)
      crownPath.lineTo(cx, h * 0.07f + yOff)
      crownPath.lineTo(cx + w * 0.05f, h * 0.17f + yOff)
      crownPath.lineTo(cx + w * 0.15f, h * 0.10f + yOff)
      crownPath.lineTo(cx + w * 0.13f, h * 0.24f + yOff)
      crownPath.close()
      drawPath(crownPath, color = goldColor)
    }
  }
}
