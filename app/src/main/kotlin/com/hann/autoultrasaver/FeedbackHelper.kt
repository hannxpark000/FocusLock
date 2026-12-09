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
  const val REPO_NEW_ISSUE_URL = "https://github.com/hannxpark000/AutoUltraSaver/issues/new"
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
    sb.appendLine("- App: AutoUltraSaver v$appVer")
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
    val tag = if (type == FeedbackType.BUG) "[AutoUltraSaver Bug]" else "[AutoUltraSaver Feature]"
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
}
