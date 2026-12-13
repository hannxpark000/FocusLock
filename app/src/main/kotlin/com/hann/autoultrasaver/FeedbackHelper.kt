package com.hann.autoultrasaver

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.net.URLEncoder

enum class FeedbackType {
  BUG,
  FEATURE
}

object FeedbackHelper {
  const val REPO_NEW_ISSUE_URL = "https://github.com/hannxpark000/FocusLock/issues/new"
  const val CONTACT_EMAIL = "yasinberat823@gmail.com"

  fun buildDeviceDiagnostics(context: Context, includeLogs: Boolean): String {
    val appVer = UpdateChecker.currentVersionName(context)
    val oem = OemBatterySaver.oemDisplayName()
    val usageOk = UsageStatsHelper.hasUsageAccess(context)
    val accOk = UltraSaverAccessibilityService.isServiceEnabled(context)
    val secureOk = UltraSaverAccessibilityService.hasSecureSettingsPermission(context)
    val mode = when (SaverPrefs.getSaverMode(context)) {
      1 -> "Normal"
      2 -> "Staged"
      else -> "Ultra"
    }

    val sb = StringBuilder()
    sb.appendLine("---")
    sb.appendLine("**Device / Diagnostic Info:**")
    sb.appendLine("- App: FocusLock v$appVer")
    sb.appendLine("- Device: ${Build.MANUFACTURER} ${Build.MODEL} ($oem)")
    sb.appendLine("- Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
    sb.appendLine("- Mode: $mode | Usage: $usageOk | Accessibility: $accOk | SecureSettings: $secureOk")

    if (includeLogs) {
      val logs = AppLogger.getLogs(context).take(8)
      if (logs.isNotEmpty()) {
        sb.appendLine()
        sb.appendLine("**Recent Logs:**")
        sb.appendLine("```")
        logs.forEach { sb.appendLine(it) }
        sb.appendLine("```")
      }
    }
    return sb.toString().trim()
  }

  fun composeFullBody(userMessage: String, diagnostics: String?): String {
    val cleanMsg = userMessage.trim()
    return if (diagnostics.isNullOrBlank()) cleanMsg else "$cleanMsg\n\n$diagnostics"
  }

  fun buildGitHubIssueUrl(type: FeedbackType, title: String, body: String): String {
    val prefix = if (type == FeedbackType.BUG) "[Bug] " else "[Feature] "
    val finalTitle = (prefix + title.trim()).take(120)
    val label = if (type == FeedbackType.BUG) "bug" else "enhancement"
    val clippedBody = body.take(2800)

    return "$REPO_NEW_ISSUE_URL?title=${encodeUrlParam(finalTitle)}" +
      "&body=${encodeUrlParam(clippedBody)}" +
      "&labels=${encodeUrlParam(label)}"
  }

  fun buildEmailSubject(type: FeedbackType, title: String): String {
    val tag = if (type == FeedbackType.BUG) "[FocusLock Bug]" else "[FocusLock Feature]"
    return "$tag ${title.trim()}".take(140)
  }

  private fun encodeUrlParam(value: String): String {
    return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
  }

  fun openGitHubIssue(context: Context, type: FeedbackType, title: String, fullBody: String): Boolean {
    val url = buildGitHubIssueUrl(type, title, fullBody)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
      context.startActivity(intent)
      true
    } catch (_: Exception) {
      false
    }
  }

  fun openEmailClient(context: Context, type: FeedbackType, title: String, fullBody: String): Boolean {
    val subject = buildEmailSubject(type, title)
    val mailtoUri = Uri.parse(
      "mailto:$CONTACT_EMAIL?subject=${encodeUrlParam(subject)}&body=${encodeUrlParam(fullBody)}"
    )
    val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
      context.startActivity(intent)
      true
    } catch (_: Exception) {
      false
    }
  }

  fun shareFocusCardImage(
    context: Context,
    streakDays: Int,
    todaySeconds: Long,
    targetMinutes: Int,
    weekDeltaPct: Int?,
    focusScore: Int? = null,
    catName: String = ""
  ): Boolean {
    return try {
      val s = AppStrings.fromContext(context)
      val tier = StreakRankHelper.currentTier(streakDays)
      val level = tier?.level ?: 0
      val spec = StreakRankHelper.visualSpec(level)
      val rankName = StreakRankHelper.tierName(level, s)
      val rankEmoji = tier?.emoji ?: "🌱"

      val w = 1080
      val h = 640
      val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
      val canvas = android.graphics.Canvas(bmp)

      val bgStart = spec.darkBgStartArgb.toInt()
      val bgEnd = spec.darkBgEndArgb.toInt()
      val frameStart = spec.frameStartArgb.toInt()
      val frameEnd = spec.frameEndArgb.toInt()
      val glowColor = spec.glowArgb.toInt()

      val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
          0f, 0f, w.toFloat(), h.toFloat(),
          bgStart,
          bgEnd,
          android.graphics.Shader.TileMode.CLAMP
        )
      }
      canvas.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), 44f, 44f, bgPaint)

      // Subtle diagonal light sheen
      val sheenPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
          w * 0.25f, 0f, w * 0.85f, h.toFloat(),
          intArrayOf(
            android.graphics.Color.TRANSPARENT,
            android.graphics.Color.argb(26, 255, 255, 255),
            android.graphics.Color.TRANSPARENT
          ),
          floatArrayOf(0f, 0.5f, 1f),
          android.graphics.Shader.TileMode.CLAMP
        )
      }
      canvas.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), 44f, 44f, sheenPaint)

      // Metallic rank border frame
      val borderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 6f
        shader = android.graphics.LinearGradient(
          0f, 0f, w.toFloat(), h.toFloat(),
          frameStart,
          frameEnd,
          android.graphics.Shader.TileMode.CLAMP
        )
      }
      canvas.drawRoundRect(6f, 6f, w - 6f, h - 6f, 40f, 40f, borderPaint)

      // Right-side glowing rank medallion + mini anime cat crest
      val medCx = w - 210f
      val medCy = 235f
      val haloPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.RadialGradient(
          medCx, medCy, 175f,
          android.graphics.Color.argb(95, android.graphics.Color.red(glowColor), android.graphics.Color.green(glowColor), android.graphics.Color.blue(glowColor)),
          android.graphics.Color.TRANSPARENT,
          android.graphics.Shader.TileMode.CLAMP
        )
      }
      canvas.drawCircle(medCx, medCy, 175f, haloPaint)

      val medRingPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 8f
        shader = android.graphics.LinearGradient(
          medCx - 110f, medCy - 110f, medCx + 110f, medCy + 110f,
          frameStart, frameEnd, android.graphics.Shader.TileMode.CLAMP
        )
      }
      canvas.drawCircle(medCx, medCy, 112f, medRingPaint)

      // Anime cat head crest inside medallion (rank-aware)
      val furHex = when (level) {
        1 -> "#FFF3E0"
        2 -> "#F8FAFC"
        3 -> "#FFF8DC"
        4 -> "#E0F2FE"
        5 -> "#FAF5FF"
        6 -> "#FEFCE8"
        else -> "#FFF7ED"
      }
      val furPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor(furHex)
      }
      val inkPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#1E1B2E")
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
      }
      if (level >= 3) {
        val capePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = spec.primaryArgb.toInt()
        }
        val capePath = android.graphics.Path().apply {
          moveTo(medCx - 48f, medCy + 42f)
          quadTo(medCx - 78f, medCy + 82f, medCx - 64f, medCy + 102f)
          quadTo(medCx, medCy + 114f, medCx + 64f, medCy + 102f)
          quadTo(medCx + 78f, medCy + 82f, medCx + 48f, medCy + 42f)
          close()
        }
        canvas.drawPath(capePath, capePaint)
      }
      val earPath = android.graphics.Path().apply {
        moveTo(medCx - 64f, medCy - 12f)
        lineTo(medCx - 72f, medCy - 76f)
        lineTo(medCx - 20f, medCy - 46f)
        close()
        moveTo(medCx + 64f, medCy - 12f)
        lineTo(medCx + 72f, medCy - 76f)
        lineTo(medCx + 20f, medCy - 46f)
        close()
      }
      canvas.drawPath(earPath, furPaint)
      canvas.drawPath(earPath, inkPaint)

      val innerEarPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#F9A8D4")
      }
      val innerEarPath = android.graphics.Path().apply {
        moveTo(medCx - 54f, medCy - 20f)
        lineTo(medCx - 60f, medCy - 60f)
        lineTo(medCx - 28f, medCy - 42f)
        close()
        moveTo(medCx + 54f, medCy - 20f)
        lineTo(medCx + 60f, medCy - 60f)
        lineTo(medCx + 28f, medCy - 42f)
        close()
      }
      canvas.drawPath(innerEarPath, innerEarPaint)

      canvas.drawOval(medCx - 72f, medCy - 52f, medCx + 72f, medCy + 64f, furPaint)
      canvas.drawOval(medCx - 72f, medCy - 52f, medCx + 72f, medCy + 64f, inkPaint)

      // Anime eyes + dual catchlights
      val irisPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = frameStart
      }
      val pupilPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#111827")
      }
      val whitePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
      }
      canvas.drawOval(medCx - 44f, medCy - 16f, medCx - 16f, medCy + 16f, irisPaint)
      canvas.drawOval(medCx + 16f, medCy - 16f, medCx + 44f, medCy + 16f, irisPaint)
      canvas.drawCircle(medCx - 30f, medCy + 2f, 8f, pupilPaint)
      canvas.drawCircle(medCx + 30f, medCy + 2f, 8f, pupilPaint)
      canvas.drawCircle(medCx - 35f, medCy - 7f, 5f, whitePaint)
      canvas.drawCircle(medCx + 25f, medCy - 7f, 5f, whitePaint)
      canvas.drawCircle(medCx - 23f, medCy + 8f, 2.8f, whitePaint)
      canvas.drawCircle(medCx + 37f, medCy + 8f, 2.8f, whitePaint)

      // Blush & ":3" smile
      val blushPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(115, 251, 113, 133)
      }
      canvas.drawOval(medCx - 58f, medCy + 14f, medCx - 32f, medCy + 28f, blushPaint)
      canvas.drawOval(medCx + 32f, medCy + 14f, medCx + 58f, medCy + 28f, blushPaint)
      val mouthPath = android.graphics.Path().apply {
        moveTo(medCx - 16f, medCy + 24f)
        quadTo(medCx - 8f, medCy + 34f, medCx, medCy + 22f)
        quadTo(medCx + 8f, medCy + 34f, medCx + 16f, medCy + 24f)
      }
      canvas.drawPath(mouthPath, inkPaint)

      // Diamond pendant (tier 4) or golden bell on collar
      if (level == 4) {
        val diaPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = android.graphics.Color.parseColor("#38BDF8")
        }
        val diaPath = android.graphics.Path().apply {
          moveTo(medCx, medCy + 56f)
          lineTo(medCx + 14f, medCy + 72f)
          lineTo(medCx, medCy + 88f)
          lineTo(medCx - 14f, medCy + 72f)
          close()
        }
        canvas.drawPath(diaPath, diaPaint)
      } else {
        val bellPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = android.graphics.Color.parseColor("#FACC15")
        }
        canvas.drawCircle(medCx, medCy + 70f, 11f, bellPaint)
        canvas.drawCircle(medCx, medCy + 70f, 11f, inkPaint)
      }

      if (level >= 5) {
        val crownPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
          color = android.graphics.Color.parseColor("#FACC15")
        }
        val crownPath = android.graphics.Path().apply {
          moveTo(medCx - 34f, medCy - 48f)
          lineTo(medCx - 40f, medCy - 88f)
          lineTo(medCx - 14f, medCy - 66f)
          lineTo(medCx, medCy - 96f)
          lineTo(medCx + 14f, medCy - 66f)
          lineTo(medCx + 40f, medCy - 88f)
          lineTo(medCx + 34f, medCy - 48f)
          close()
        }
        canvas.drawPath(crownPath, crownPaint)
        canvas.drawPath(crownPath, inkPaint)
      }

      // Decorative 4-point sparkles around medallion
      val starPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = frameEnd
      }
      val sparkleOffsets = listOf(
        Pair(medCx - 122f, medCy - 92f) to 14f,
        Pair(medCx + 124f, medCy - 72f) to 12f,
        Pair(medCx + 114f, medCy + 96f) to 10f
      )
      sparkleOffsets.forEach { (pt, r) ->
        val sp = android.graphics.Path().apply {
          val inner = r * 0.32f
          moveTo(pt.first, pt.second - r)
          lineTo(pt.first + inner, pt.second - inner)
          lineTo(pt.first + r, pt.second)
          lineTo(pt.first + inner, pt.second + inner)
          lineTo(pt.first, pt.second + r)
          lineTo(pt.first - inner, pt.second + inner)
          lineTo(pt.first - r, pt.second)
          lineTo(pt.first - inner, pt.second - inner)
          close()
        }
        canvas.drawPath(sp, starPaint)
      }

      // Rank pill header (constrained to avoid colliding with medallion)
      val headerText = buildString {
        append(s.appName)
        if (catName.isNotBlank()) append(" • $catName")
        append(" • $rankEmoji $rankName")
      }
      val titlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = frameEnd
        textSize = 36f
        isFakeBoldText = true
      }
      val maxHeaderW = (medCx - 140f) - 64f
      while (titlePaint.measureText(headerText) > maxHeaderW && titlePaint.textSize > 24f) {
        titlePaint.textSize -= 2f
      }
      val fittedHeader = android.text.TextUtils.ellipsize(
        headerText,
        android.text.TextPaint(titlePaint),
        maxHeaderW,
        android.text.TextUtils.TruncateAt.END
      ).toString()
      canvas.drawText(fittedHeader, 64f, 106f, titlePaint)

      val heroPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 86f
        isFakeBoldText = true
      }
      val hrs = todaySeconds / 3600L
      val mins = (todaySeconds % 3600L) / 60L
      val usageText = if (hrs > 0) "$hrs ${s.hrUnit} $mins ${s.minUnit}" else "$mins ${s.minUnit}"
      canvas.drawText(usageText, 64f, 245f, heroPaint)

      val subPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#CBD5E1")
        textSize = 32f
      }
      val subText = "${s.todayScreenTime}  /  ${s.targetFmt("$targetMinutes ${s.minUnit}")}"
      while (subPaint.measureText(subText) > maxHeaderW && subPaint.textSize > 22f) {
        subPaint.textSize -= 2f
      }
      canvas.drawText(subText, 64f, 314f, subPaint)

      val badgePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(145, 15, 23, 42)
      }
      canvas.drawRoundRect(64f, 396f, w - 64f, 560f, 28f, 28f, badgePaint)
      val badgeBorderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 2.5f
        color = frameStart
      }
      canvas.drawRoundRect(64f, 396f, w - 64f, 560f, 28f, 28f, badgeBorderPaint)

      val statPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = frameEnd
        textSize = 34f
        isFakeBoldText = true
      }
      val scorePart = if (focusScore != null) "   •   ⚡ ${s.focusScoreLabel}: $focusScore/100" else ""
      val wowStr = if (weekDeltaPct != null) {
        val sign = if (weekDeltaPct > 0) "+" else ""
        "   •   ${sign}${weekDeltaPct}% (7d)"
      } else ""
      val statText = "🔥 ${s.streakLabel}: ${s.streakDaysFmt(streakDays)}$scorePart$wowStr"
      val maxStatW = (w - 64f) - 98f - 28f
      while (statPaint.measureText(statText) > maxStatW && statPaint.textSize > 22f) {
        statPaint.textSize -= 2f
      }
      canvas.drawText(statText, 98f, 490f, statPaint)

      val dir = java.io.File(context.cacheDir, "shares").apply { mkdirs() }
      val file = java.io.File(dir, "focus_card.png")
      java.io.FileOutputStream(file).use { out ->
        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, out)
      }
      bmp.recycle()

      val uri = androidx.core.content.FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
      )
      val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(shareIntent, s.shareCardBtn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      true
    } catch (_: Exception) {
      false
    }
  }
}
