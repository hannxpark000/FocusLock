package com.hann.autoultrasaver

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
  val versionName: String,
  val tagName: String,
  val releaseNotes: String,
  val apkDownloadUrl: String,
  val releasePageUrl: String
)

object UpdateChecker {
  val isPlayBuild: Boolean
    get() = BuildConfig.IS_PLAY_BUILD

  private const val LATEST_RELEASE_API =
    "https://api.github.com/repos/hannxpark000/FocusLock/releases/latest"
  private const val RELEASES_FALLBACK_URL =
    "https://github.com/hannxpark000/FocusLock/releases/latest"

  fun currentVersionName(context: Context): String {
    return try {
      val pm = context.packageManager
      val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, 0)
      }
      info.versionName ?: "2.1"
    } catch (_: Exception) {
      "2.1"
    }
  }

  fun currentVersionCode(context: Context): Int {
    return try {
      val pm = context.packageManager
      val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, 0)
      }
      info.longVersionCode.toInt()
    } catch (_: Exception) {
      1
    }
  }

  fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
    val remoteParts = parseVersionParts(remoteTag)
    val currentParts = parseVersionParts(currentVersion)
    if (remoteParts.isEmpty() || currentParts.isEmpty()) return false
    val maxLen = maxOf(remoteParts.size, currentParts.size)
    for (i in 0 until maxLen) {
      val r = remoteParts.getOrElse(i) { 0 }
      val c = currentParts.getOrElse(i) { 0 }
      if (r > c) return true
      if (r < c) return false
    }
    return false
  }

  private fun parseVersionParts(raw: String): List<Int> {
    return raw.trim()
      .removePrefix("v")
      .removePrefix("V")
      .substringBefore("-")
      .split(".")
      .mapNotNull { it.toIntOrNull() }
  }

  fun parseLatestRelease(jsonStr: String, currentVersion: String): ReleaseUpdateInfo? {
    if (jsonStr.isBlank()) return null
    val isDraft = Regex("\"draft\"\\s*:\\s*true").containsMatchIn(jsonStr)
    val isPre = Regex("\"prerelease\"\\s*:\\s*true").containsMatchIn(jsonStr)
    if (isDraft || isPre) return null

    val tag = extractJsonString(jsonStr, "tag_name")?.trim() ?: return null
    if (tag.isBlank() || !isNewerVersion(tag, currentVersion)) return null

    val apkUrl = Regex("\"browser_download_url\"\\s*:\\s*\"(https://[^\"]+\\.apk)\"")
      .find(jsonStr)
      ?.groupValues
      ?.getOrNull(1)
    val pageUrl = extractJsonString(jsonStr, "html_url") ?: RELEASES_FALLBACK_URL
    val notes = extractJsonString(jsonStr, "body")
      ?.replace("\\r\\n", "\n")
      ?.replace("\\n", "\n")
      ?.replace("\\t", "  ")
      ?.replace("\\\"", "\"")
      ?.replace("\\\\", "\\")
      ?.trim()
      ?: ""

    return ReleaseUpdateInfo(
      versionName = tag.removePrefix("v").removePrefix("V"),
      tagName = tag,
      releaseNotes = notes,
      apkDownloadUrl = apkUrl ?: pageUrl,
      releasePageUrl = pageUrl
    )
  }

  private fun extractJsonString(json: String, key: String): String? {
    val pattern = Regex("\"${Regex.escape(key)}\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
    return pattern.find(json)?.groupValues?.getOrNull(1)
  }

  fun checkForUpdate(context: Context): Result<ReleaseUpdateInfo?> {
    return try {
      val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 6000
        readTimeout = 6000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "FocusLock-Android")
      }
      try {
        val code = conn.responseCode
        if (code !in 200..299) {
          return Result.failure(IllegalStateException("HTTP $code"))
        }
        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val current = currentVersionName(context)
        Result.success(parseLatestRelease(body, current))
      } finally {
        conn.disconnect()
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun canRequestPackageInstalls(context: Context): Boolean {
    return context.packageManager.canRequestPackageInstalls()
  }

  fun openInstallPermissionSettings(context: Context) {
    val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
      data = Uri.fromParts("package", context.packageName, null)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
      context.startActivity(intent)
    } catch (_: Exception) {
    }
  }

  fun downloadApk(
    context: Context,
    downloadUrl: String,
    onProgress: (Int) -> Unit
  ): Result<File> {
    if (!downloadUrl.endsWith(".apk", ignoreCase = true)) {
      return Result.failure(IllegalArgumentException("Doğrudan APK bağlantısı bulunamadı"))
    }
    return try {
      val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
      updatesDir.listFiles()?.forEach { it.delete() }
      val targetFile = File(updatesDir, "FocusLock-update.apk")

      var currentUrl = downloadUrl
      var conn: HttpURLConnection
      var redirects = 0
      while (true) {
        val candidate = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
          instanceFollowRedirects = false
          connectTimeout = 10_000
          readTimeout = 15_000
          setRequestProperty("User-Agent", "FocusLock-Android")
        }
        val code = try {
          candidate.responseCode
        } catch (e: Exception) {
          candidate.disconnect()
          throw e
        }
        if (code in 300..399 && redirects < 5) {
          val next = candidate.getHeaderField("Location")
          candidate.disconnect()
          if (next.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Yönlendirme hatası"))
          }
          currentUrl = URL(URL(currentUrl), next).toString()
          redirects += 1
          continue
        }
        if (code !in 200..299) {
          candidate.disconnect()
          return Result.failure(IllegalStateException("İndirme hatası: HTTP $code"))
        }
        conn = candidate
        break
      }

      try {
        val totalBytes = conn.contentLengthLong
        var lastPct = -1
        conn.inputStream.use { input ->
          targetFile.outputStream().use { output ->
            val buffer = ByteArray(16 * 1024)
            var downloaded = 0L
            while (true) {
              val read = input.read(buffer)
              if (read == -1) break
              output.write(buffer, 0, read)
              downloaded += read
              if (totalBytes > 0L) {
                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                if (pct != lastPct) {
                  lastPct = pct
                  onProgress(pct)
                }
              }
            }
          }
        }
      } finally {
        conn.disconnect()
      }
      onProgress(100)
      Result.success(targetFile)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun launchApkInstaller(context: Context, apkFile: File): Boolean {
    return try {
      val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apkFile
      )
      val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
      true
    } catch (_: Exception) {
      false
    }
  }
}
