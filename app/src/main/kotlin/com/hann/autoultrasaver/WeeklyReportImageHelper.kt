package com.hann.autoultrasaver

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object WeeklyReportImageHelper {

  fun shareWeeklyReportPng(
    context: Context,
    report: WeeklyReportSummary,
    streakDays: Int,
    rankName: String,
    catName: String,
    s: AppStringsData
  ): Boolean {
    return try {
      val width = 1080
      val height = 1350
      val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bitmap)

      val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
          0f, 0f, width.toFloat(), height.toFloat(),
          intArrayOf(0xFF061B15.toInt(), 0xFF0B2E24.toInt(), 0xFF0F172A.toInt()),
          null,
          Shader.TileMode.CLAMP
        )
      }
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

      val cardRect = RectF(64f, 84f, width - 64f, height - 84f)
      val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF102520.toInt()
      }
      val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF34D399.toInt()
        alpha = 110
      }
      canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)
      canvas.drawRoundRect(cardRect, 44f, 44f, cardBorder)

      val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6EE7B7.toInt()
        textSize = 44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFCBD5E1.toInt()
        textSize = 30f
      }
      val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF94A3B8.toInt()
        textSize = 28f
      }
      val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 54f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val accentValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF34D399.toInt()
        textSize = 54f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }

      fun ellipsize(text: String, paint: Paint, maxWidth: Float): String =
        android.text.TextUtils.ellipsize(
          text,
          android.text.TextPaint(paint),
          maxWidth,
          android.text.TextUtils.TruncateAt.END
        ).toString()

      val maxCardTextW = (width - 112f) - 112f
      val displayCat = catName.ifBlank { "Samira" }
      canvas.drawText(ellipsize("🐾 $displayCat · $rankName", titlePaint, maxCardTextW), 112f, 176f, titlePaint)
      canvas.drawText(ellipsize(s.weeklyReportTitle, subtitlePaint, maxCardTextW), 112f, 228f, subtitlePaint)

      // Stat boxes
      val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF16332B.toInt() }
      val totalHours = report.totalWeeklySeconds / 3600L
      val totalMins = (report.totalWeeklySeconds % 3600L) / 60L
      val totalText = if (totalHours > 0) "$totalHours${s.hrUnit} $totalMins${s.minUnit}" else "$totalMins${s.minUnit}"
      val savedText = report.savedVsLastWeekSeconds?.let { sec ->
        val m = kotlin.math.abs(sec / 60L)
        if (sec >= 0) "+$m${s.minUnit}" else "-$m${s.minUnit}"
      } ?: "--"

      val boxes = listOf(
        Triple(s.weeklyReportTotalLabel, totalText, false),
        Triple(s.weeklyReportSavedLabel, savedText, true),
        Triple(s.weeklyReportAvgScoreLabel, "${report.avgFocusScore}/100", true),
        Triple(s.streakLabel, s.streakDaysFmt(streakDays), false)
      )

      val y = 290f
      val maxBoxW = 414f - 56f
      boxes.forEachIndexed { idx, (lbl, valStr, isAccent) ->
        val col = idx % 2
        val row = idx / 2
        val left = 112f + col * 442f
        val top = y + row * 210f
        val rect = RectF(left, top, left + 414f, top + 180f)
        canvas.drawRoundRect(rect, 28f, 28f, boxPaint)
        canvas.drawText(ellipsize(lbl, labelPaint, maxBoxW), left + 28f, top + 58f, labelPaint)
        val vp = if (isAccent) accentValuePaint else valuePaint
        canvas.drawText(ellipsize(valStr, vp, maxBoxW), left + 28f, top + 132f, vp)
      }

      // Days under target & top app
      val summaryY = 760f
      canvas.drawText(
        ellipsize(s.weeklyReportDaysUnderFmt(report.daysUnderTarget, report.activeDaysCount), subtitlePaint, maxCardTextW),
        112f,
        summaryY,
        subtitlePaint
      )
      report.topApp?.let { top ->
        val topMin = (top.seconds / 60L).toInt()
        canvas.drawText(
          ellipsize("${s.weeklyReportTopAppLabel}: ${top.appName} ($topMin ${s.minUnit})", labelPaint, maxCardTextW),
          112f,
          summaryY + 56f,
          labelPaint
        )
      }

      // Signature footer
      val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6EE7B7.toInt()
        textSize = 30f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      canvas.drawText("FocusLock • $displayCat Signature Edition", 112f, height - 140f, footerPaint)

      val dir = File(context.cacheDir, "shares").apply { mkdirs() }
      val file = File(dir, "samira_weekly_report.png")
      FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
      }
      bitmap.recycle()

      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, s.weeklyReportTitle)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      val chooser = Intent.createChooser(shareIntent, s.weeklyReportShareBtn).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(chooser)
      true
    } catch (_: Exception) {
      false
    }
  }
}
