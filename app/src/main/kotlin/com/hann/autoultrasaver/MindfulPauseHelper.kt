package com.hann.autoultrasaver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import com.hann.autoultrasaver.BackgroundWork.runAsync
import java.util.concurrent.ConcurrentHashMap

enum class MindfulAlternativeId {
  DRINK_WATER,
  DEEP_BREATH,
  EYE_REST_20_20,
  QUICK_STRETCH,
  READ_TWO_PAGES,
  TIDY_DESK
}

object MindfulPauseHelper {
  const val DEFAULT_PAUSE_SECONDS = 5
  const val DEFAULT_GRACE_MS = 5 * 60_000L
  private const val LAUNCH_DEBOUNCE_MS = 3_000L
  private const val GRACE_REMINDER_REQ_CODE = 3012
  private const val EXTRA_GRACE_PKG = "grace_pkg"
  private const val EXTRA_GRACE_APP_LABEL = "grace_app_label"
  private const val EXTRA_GRACE_MINUTES = "grace_minutes"

  val INTENT_OPTIONS_MINUTES = listOf(2, 5, 10)

  private val continuedUntilMs = ConcurrentHashMap<String, Long>()
  private val scheduledGraceReqCodes = ConcurrentHashMap.newKeySet<Int>()
  @Volatile
  var isOverlayActive: Boolean = false
  @Volatile
  private var lastLaunchPkg: String = ""
  @Volatile
  private var lastLaunchMs: Long = 0L

  fun shouldTriggerPause(
    packageName: String,
    enabled: Boolean,
    selectedApps: Set<String>,
    nowMs: Long,
    ownPackageName: String,
    overlayActive: Boolean = isOverlayActive,
    graceUntilMs: Long? = continuedUntilMs[packageName]
  ): Boolean {
    if (!enabled) return false
    if (overlayActive) return false
    if (packageName.isBlank() || packageName == ownPackageName) return false
    if (packageName !in selectedApps) return false
    if (graceUntilMs != null && nowMs < graceUntilMs) return false
    if (packageName == lastLaunchPkg && (nowMs - lastLaunchMs) < LAUNCH_DEBOUNCE_MS) return false
    return true
  }

  fun markLaunched(packageName: String, nowMs: Long = System.currentTimeMillis()) {
    lastLaunchPkg = packageName
    lastLaunchMs = nowMs
  }

  fun grantGracePeriod(
    packageName: String,
    nowMs: Long = System.currentTimeMillis(),
    graceMs: Long = DEFAULT_GRACE_MS
  ) {
    if (packageName.isNotBlank()) {
      continuedUntilMs[packageName] = nowMs + graceMs
    }
  }

  fun clearGracePeriods(context: Context? = null) {
    continuedUntilMs.clear()
    if (context != null) {
      cancelAllGraceReminders(context)
    }
  }

  fun cancelAllGraceReminders(context: Context) {
    val appCtx = context.applicationContext
    val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val codes = scheduledGraceReqCodes.toList()
    scheduledGraceReqCodes.clear()
    for (reqCode in codes) {
      val pi = PendingIntent.getBroadcast(
        appCtx,
        reqCode,
        Intent(appCtx, MindfulGraceEndReceiver::class.java),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
      )
      if (pi != null) am.cancel(pi)
    }
  }

  /**
   * 2.2 Sleep Gate gradual fade:
   * Within 30 minutes before [sleepGateHour]:[sleepGateMinute], linearly scales pause duration
   * from [baseSeconds] up to [baseSeconds] + 10 (capped at 20s). After sleep gate until 05:00,
   * holds at [baseSeconds] + 10 (capped at 20s).
   */
  fun computeEffectivePauseSeconds(
    baseSeconds: Int,
    sleepGateEnabled: Boolean,
    sleepGateHour: Int,
    sleepGateMinute: Int,
    currentHour: Int,
    currentMinute: Int
  ): Int {
    val safeBase = baseSeconds.coerceIn(3, 15)
    if (!sleepGateEnabled) return safeBase

    val gateTotalMin = (sleepGateHour.coerceIn(0, 23) * 60) + sleepGateMinute.coerceIn(0, 59)
    val nowTotalMin = (currentHour.coerceIn(0, 23) * 60) + currentMinute.coerceIn(0, 59)
    val maxPause = (safeBase + 10).coerceAtMost(20)

    // Handle wrap-around past midnight up to 05:00
    val diffBeforeGate = (gateTotalMin - nowTotalMin + 1440) % 1440
    if (diffBeforeGate in 1..30) {
      val progress = (30 - diffBeforeGate) / 30f
      val extra = kotlin.math.round(progress * (maxPause - safeBase)).toInt()
      return (safeBase + extra).coerceIn(safeBase, maxPause)
    }

    val isAfterGateNight = if (gateTotalMin >= 18 * 60) {
      nowTotalMin >= gateTotalMin || nowTotalMin < 5 * 60
    } else {
      nowTotalMin in gateTotalMin until (gateTotalMin + 360).coerceAtMost(1440)
    }
    return if (isAfterGateNight) maxPause else safeBase
  }

  /**
   * 5.5 Alternative Action Suggestion for Mindful Pause
   */
  fun suggestAlternativeAction(daySeed: Int, hour: Int): MindfulAlternativeId {
    val all = MindfulAlternativeId.entries
    val idx = kotlin.math.abs(daySeed * 31 + hour) % all.size
    return all[idx]
  }

  /**
   * 2.1 Intent Declaration: Schedule gentle notification at end of 2 / 5 / 10 min grace period.
   */
  fun scheduleGraceEndReminder(
    context: Context,
    packageName: String,
    appLabel: String,
    minutes: Int
  ) {
    val appCtx = context.applicationContext
    val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(appCtx, MindfulGraceEndReceiver::class.java).apply {
      putExtra(EXTRA_GRACE_PKG, packageName)
      putExtra(EXTRA_GRACE_APP_LABEL, appLabel)
      putExtra(EXTRA_GRACE_MINUTES, minutes)
    }
    val reqCode = GRACE_REMINDER_REQ_CODE + ((packageName.hashCode() and 0x7FFF) % 500)
    scheduledGraceReqCodes.add(reqCode)
    val pi = PendingIntent.getBroadcast(
      appCtx,
      reqCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val triggerAt = System.currentTimeMillis() + minutes.coerceIn(1, 30) * 60_000L
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      } else {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      }
    } catch (_: SecurityException) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
    }
  }
}

class MindfulGraceEndReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    val pkg = intent?.getStringExtra("grace_pkg") ?: ""
    val appLabel = intent?.getStringExtra("grace_app_label") ?: ""
    val minutes = intent?.getIntExtra("grace_minutes", 5) ?: 5
    runAsync {
      if (!SaverPrefs.isMindfulPauseEnabled(appCtx) || SaverPrefs.isVacationMode(appCtx)) return@runAsync
      val pm = appCtx.getSystemService(Context.POWER_SERVICE) as PowerManager
      if (!pm.isInteractive) return@runAsync
      val fg = UsageStatsHelper.getCurrentForegroundPackage(appCtx)
      if (pkg.isNotBlank() && fg != null && fg != pkg) return@runAsync
      val label = appLabel.ifBlank { pkg }
      NotificationHelper.showMindfulGraceEnded(appCtx, label, minutes)
    }
  }
}
