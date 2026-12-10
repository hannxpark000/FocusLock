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
    weekDeltaPct: Int?
  ): Boolean {
    return try {
      val s = AppStrings.fromContext(context)
      val tier = StreakRankHelper.currentTier(streakDays)
      val rankName = StreakRankHelper.tierName(tier?.level ?: 0, s)
      val rankEmoji = tier?.emoji ?: "🌱"

      val w = 1080
      val h = 640
      val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
      val canvas = android.graphics.Canvas(bmp)
      val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
          0f, 0f, w.toFloat(), h.toFloat(),
          android.graphics.Color.parseColor("#064E3B"),
          android.graphics.Color.parseColor("#0F172A"),
          android.graphics.Shader.TileMode.CLAMP
        )
      }
      canvas.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), 44f, 44f, bgPaint)

      val titlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#6EE7B7")
        textSize = 44f
        isFakeBoldText = true
      }
      canvas.drawText("${s.appName} • $rankEmoji $rankName", 64f, 108f, titlePaint)

      val heroPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 86f
        isFakeBoldText = true
      }
      val hrs = todaySeconds / 3600L
      val mins = (todaySeconds % 3600L) / 60L
      val usageText = if (hrs > 0) "$hrs ${s.hrUnit} $mins ${s.minUnit}" else "$mins ${s.minUnit}"
      canvas.drawText(usageText, 64f, 250f, heroPaint)

      val subPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#CBD5E1")
        textSize = 36f
      }
      canvas.drawText("${s.todayScreenTime}  /  ${s.targetFmt("$targetMinutes ${s.minUnit}")}", 64f, 320f, subPaint)

      val badgePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#1E293B")
      }
      canvas.drawRoundRect(64f, 390f, w - 64f, 556f, 28f, 28f, badgePaint)

      val statPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#A7F3D0")
        textSize = 40f
        isFakeBoldText = true
      }
      val wowStr = if (weekDeltaPct != null) {
        val sign = if (weekDeltaPct > 0) "+" else ""
        "   •   ${sign}${weekDeltaPct}% vs 7d"
      } else ""
      canvas.drawText("🔥 ${s.streakLabel}: $streakDays d$wowStr", 100f, 488f, statPaint)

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
