package com.hann.autoultrasaver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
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

enum class MindfulLaunchAction {
  NONE,
  NORMAL_PAUSE,
  TIME_UP_LOCKOUT
}

enum class MindfulGraceExpiryAction {
  LAUNCH_IMMEDIATELY,
  MARK_EXPIRED
}

data class MindfulTimeUpLockout(
  val endMs: Long,
  val graceMinutes: Int
)

data class MindfulLaunchDecision(
  val action: MindfulLaunchAction,
  val graceMinutes: Int = 0,
  val timeUpEndMs: Long = 0L
)

object MindfulPauseHelper {
  const val DEFAULT_PAUSE_SECONDS = 5
  const val DEFAULT_GRACE_MS = 5 * 60_000L
  const val TIME_UP_LOCK_SECONDS = 10
  const val TIME_UP_LOCK_MS = TIME_UP_LOCK_SECONDS * 1_000L
  private const val LAUNCH_DEBOUNCE_MS = 3_000L
  private const val GRACE_REMINDER_REQ_CODE = 3012
  private const val EXTRA_GRACE_PKG = "grace_pkg"
  private const val EXTRA_GRACE_APP_LABEL = "grace_app_label"
  private const val EXTRA_GRACE_MINUTES = "grace_minutes"
  private const val STATE_PREFS_NAME = "mindful_pause_state_prefs"
  private const val KEY_GRACE_ENTRIES = "grace_entries"
  private const val KEY_EXPIRED_ENTRIES = "expired_entries"
  private const val KEY_LOCKOUT_ENTRIES = "lockout_entries"

  val INTENT_OPTIONS_MINUTES = listOf(2, 5, 10)
  val STRICT_INTENT_OPTIONS_MINUTES = listOf(2)

  fun isEffectivelyEnabled(
    mindfulPauseEnabled: Boolean,
    strictUnlockOverrideActive: Boolean
  ): Boolean = mindfulPauseEnabled || strictUnlockOverrideActive

  fun effectiveIntentOptionsMinutes(strictUnlockOverrideActive: Boolean): List<Int> =
    if (strictUnlockOverrideActive) STRICT_INTENT_OPTIONS_MINUTES else INTENT_OPTIONS_MINUTES

  fun resolveGraceExpiryAction(
    targetPackage: String,
    usageForegroundPkg: String?,
    liveActiveWindowPkg: String?,
    isScreenInteractive: Boolean
  ): MindfulGraceExpiryAction {
    if (targetPackage.isBlank() || !isScreenInteractive) {
      return MindfulGraceExpiryAction.MARK_EXPIRED
    }
    val liveFg = usageForegroundPkg?.takeIf { it.isNotBlank() }
      ?: liveActiveWindowPkg?.takeIf { it.isNotBlank() }
    return if (liveFg == targetPackage) {
      MindfulGraceExpiryAction.LAUNCH_IMMEDIATELY
    } else {
      MindfulGraceExpiryAction.MARK_EXPIRED
    }
  }

  private val continuedUntilMs = ConcurrentHashMap<String, Long>()
  private val graceMinutesByPkg = ConcurrentHashMap<String, Int>()
  private val pendingExpiredGraceMinutes = ConcurrentHashMap<String, Int>()
  private val activeTimeUpLockouts = ConcurrentHashMap<String, MindfulTimeUpLockout>()
  private val scheduledGraceReqCodes = ConcurrentHashMap.newKeySet<Int>()
  private val stateLock = Any()
  @Volatile
  private var hydratedFromPrefs: Boolean = false
  @Volatile
  var isOverlayActive: Boolean = false
  @Volatile
  private var lastLaunchPkg: String = ""
  @Volatile
  private var lastLaunchMs: Long = 0L

  internal fun encodeGraceEntry(pkg: String, endMs: Long, minutes: Int): String = "$pkg|$endMs|$minutes"
  internal fun encodeExpiredEntry(pkg: String, minutes: Int): String = "$pkg|$minutes"

  internal fun parseGraceEntry(raw: String): Triple<String, Long, Int>? {
    val parts = raw.split('|')
    if (parts.size != 3) return null
    val pkg = parts[0].trim()
    val endMs = parts[1].toLongOrNull() ?: return null
    val mins = parts[2].toIntOrNull() ?: return null
    if (pkg.isEmpty() || endMs <= 0L || mins <= 0) return null
    return Triple(pkg, endMs, mins)
  }

  internal fun parseExpiredEntry(raw: String): Pair<String, Int>? {
    val parts = raw.split('|')
    if (parts.size != 2) return null
    val pkg = parts[0].trim()
    val mins = parts[1].toIntOrNull() ?: return null
    if (pkg.isEmpty() || mins <= 0) return null
    return pkg to mins
  }

  private fun ensureHydrated(context: Context?) {
    if (context == null || hydratedFromPrefs) return
    synchronized(stateLock) {
      if (hydratedFromPrefs) return
      try {
        val sp = context.applicationContext.getSharedPreferences(STATE_PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        sp.getStringSet(KEY_GRACE_ENTRIES, emptySet())?.forEach { entry ->
          parseGraceEntry(entry)?.let { (pkg, endMs, mins) ->
            continuedUntilMs.putIfAbsent(pkg, endMs)
            graceMinutesByPkg.putIfAbsent(pkg, mins)
          }
        }
        sp.getStringSet(KEY_EXPIRED_ENTRIES, emptySet())?.forEach { entry ->
          parseExpiredEntry(entry)?.let { (pkg, mins) ->
            pendingExpiredGraceMinutes.putIfAbsent(pkg, mins)
          }
        }
        sp.getStringSet(KEY_LOCKOUT_ENTRIES, emptySet())?.forEach { entry ->
          parseGraceEntry(entry)?.let { (pkg, endMs, mins) ->
            if (endMs > now) {
              activeTimeUpLockouts.putIfAbsent(pkg, MindfulTimeUpLockout(endMs = endMs, graceMinutes = mins))
            }
          }
        }
      } catch (_: Exception) {
      } finally {
        hydratedFromPrefs = true
      }
    }
  }

  private fun persistState(context: Context?) {
    if (context == null) return
    synchronized(stateLock) {
      try {
        val now = System.currentTimeMillis()
        val graceSet = continuedUntilMs.entries.map { (pkg, endMs) ->
          encodeGraceEntry(pkg, endMs, graceMinutesByPkg[pkg] ?: 5)
        }.toSet()
        val expiredSet = pendingExpiredGraceMinutes.entries.map { (pkg, mins) ->
          encodeExpiredEntry(pkg, mins)
        }.toSet()
        val lockoutSet = activeTimeUpLockouts.entries
          .filter { (_, v) -> v.endMs > now }
          .map { (pkg, v) -> encodeGraceEntry(pkg, v.endMs, v.graceMinutes) }
          .toSet()
        context.applicationContext
          .getSharedPreferences(STATE_PREFS_NAME, Context.MODE_PRIVATE)
          .edit()
          .putStringSet(KEY_GRACE_ENTRIES, graceSet)
          .putStringSet(KEY_EXPIRED_ENTRIES, expiredSet)
          .putStringSet(KEY_LOCKOUT_ENTRIES, lockoutSet)
          .apply()
      } catch (_: Exception) {
      }
    }
  }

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

  /**
   * Resolves whether opening [packageName] should launch the normal Mindful Pause,
   * the mandatory 10-second Time-Up Lockout, or nothing.
   */
  fun resolveAppOpenDecision(
    packageName: String,
    enabled: Boolean,
    selectedApps: Set<String>,
    nowMs: Long,
    ownPackageName: String,
    overlayActive: Boolean = isOverlayActive,
    context: Context? = null
  ): MindfulLaunchDecision {
    ensureHydrated(context)
    if (packageName.isBlank() || packageName == ownPackageName) {
      return MindfulLaunchDecision(MindfulLaunchAction.NONE)
    }
    // 1. Active 10-second Time-Up lockout cannot be bypassed or debounced
    val activeLockout = activeTimeUpLockout(packageName, nowMs, context)
    if (activeLockout != null) {
      return if (overlayActive) {
        MindfulLaunchDecision(MindfulLaunchAction.NONE)
      } else {
        MindfulLaunchDecision(
          action = MindfulLaunchAction.TIME_UP_LOCKOUT,
          graceMinutes = activeLockout.graceMinutes,
          timeUpEndMs = activeLockout.endMs
        )
      }
    }
    if (!enabled || overlayActive || packageName !in selectedApps) {
      return MindfulLaunchDecision(MindfulLaunchAction.NONE)
    }
    // 2. Grace period expired (either flagged by alarm or detected directly by timestamp)
    val pendingMinutes = pendingExpiredGraceMinutes.remove(packageName)
    if (pendingMinutes != null) {
      continuedUntilMs.remove(packageName)
      graceMinutesByPkg.remove(packageName)
      val endMs = startTimeUpLockout(packageName, pendingMinutes, nowMs, context)
      return MindfulLaunchDecision(
        action = MindfulLaunchAction.TIME_UP_LOCKOUT,
        graceMinutes = pendingMinutes,
        timeUpEndMs = endMs
      )
    }
    val graceUntil = continuedUntilMs[packageName]
    if (graceUntil != null) {
      if (nowMs < graceUntil) {
        return MindfulLaunchDecision(MindfulLaunchAction.NONE)
      }
      // Grace period expired naturally -> enforce 10-second Time-Up warning
      continuedUntilMs.remove(packageName)
      val minutes = graceMinutesByPkg.remove(packageName) ?: 5
      val endMs = startTimeUpLockout(packageName, minutes, nowMs, context)
      return MindfulLaunchDecision(
        action = MindfulLaunchAction.TIME_UP_LOCKOUT,
        graceMinutes = minutes,
        timeUpEndMs = endMs
      )
    }
    // 3. Normal Mindful Pause
    if (packageName == lastLaunchPkg && (nowMs - lastLaunchMs) < LAUNCH_DEBOUNCE_MS) {
      return MindfulLaunchDecision(MindfulLaunchAction.NONE)
    }
    return MindfulLaunchDecision(MindfulLaunchAction.NORMAL_PAUSE)
  }

  fun markLaunched(packageName: String, nowMs: Long = System.currentTimeMillis()) {
    lastLaunchPkg = packageName
    lastLaunchMs = nowMs
  }

  fun clearLaunchDebounce() {
    lastLaunchPkg = ""
    lastLaunchMs = 0L
  }

  fun grantGracePeriod(
    packageName: String,
    nowMs: Long = System.currentTimeMillis(),
    graceMs: Long = DEFAULT_GRACE_MS,
    context: Context? = null
  ) {
    ensureHydrated(context)
    if (packageName.isNotBlank()) {
      continuedUntilMs[packageName] = nowMs + graceMs
      graceMinutesByPkg[packageName] = (graceMs / 60_000L).toInt().coerceAtLeast(1)
      pendingExpiredGraceMinutes.remove(packageName)
      activeTimeUpLockouts.remove(packageName)
      persistState(context)
    }
  }

  fun markGraceExpired(packageName: String, minutes: Int, context: Context? = null) {
    ensureHydrated(context)
    if (packageName.isNotBlank()) {
      continuedUntilMs.remove(packageName)
      graceMinutesByPkg.remove(packageName)
      pendingExpiredGraceMinutes[packageName] = minutes.coerceAtLeast(1)
      persistState(context)
    }
  }

  fun startTimeUpLockout(
    packageName: String,
    graceMinutes: Int,
    nowMs: Long = System.currentTimeMillis(),
    context: Context? = null
  ): Long {
    ensureHydrated(context)
    val safeMinutes = graceMinutes.coerceAtLeast(1)
    val endMs = nowMs + TIME_UP_LOCK_MS
    if (packageName.isNotBlank()) {
      continuedUntilMs.remove(packageName)
      graceMinutesByPkg.remove(packageName)
      pendingExpiredGraceMinutes.remove(packageName)
      activeTimeUpLockouts[packageName] = MindfulTimeUpLockout(endMs = endMs, graceMinutes = safeMinutes)
      persistState(context)
    }
    return endMs
  }

  fun activeTimeUpLockout(
    packageName: String,
    nowMs: Long = System.currentTimeMillis(),
    context: Context? = null
  ): MindfulTimeUpLockout? {
    ensureHydrated(context)
    if (packageName.isBlank()) return null
    val lockout = activeTimeUpLockouts[packageName] ?: return null
    if (nowMs >= lockout.endMs) {
      activeTimeUpLockouts.remove(packageName, lockout)
      persistState(context)
      return null
    }
    return lockout
  }

  fun anyActiveTimeUpLockout(
    nowMs: Long = System.currentTimeMillis(),
    context: Context? = null
  ): Pair<String, MindfulTimeUpLockout>? {
    ensureHydrated(context)
    var pruned = false
    for ((pkg, lockout) in activeTimeUpLockouts.entries) {
      if (nowMs < lockout.endMs) {
        if (pruned) persistState(context)
        return pkg to lockout
      } else {
        activeTimeUpLockouts.remove(pkg, lockout)
        pruned = true
      }
    }
    if (pruned) persistState(context)
    return null
  }

  fun clearTimeUpLockout(packageName: String, context: Context? = null) {
    ensureHydrated(context)
    if (packageName.isNotBlank()) {
      activeTimeUpLockouts.remove(packageName)
      persistState(context)
    }
  }

  fun clearGracePeriods(context: Context? = null) {
    continuedUntilMs.clear()
    graceMinutesByPkg.clear()
    pendingExpiredGraceMinutes.clear()
    activeTimeUpLockouts.clear()
    clearLaunchDebounce()
    if (context != null) {
      hydratedFromPrefs = true
      persistState(context)
      cancelAllGraceReminders(context)
    }
  }

  fun buildTimeUpIntent(
    context: Context,
    packageName: String,
    graceMinutes: Int,
    timeUpEndMs: Long
  ): Intent = Intent(context, MindfulPauseActivity::class.java).apply {
    putExtra(MindfulPauseActivity.EXTRA_TARGET_PACKAGE, packageName)
    putExtra(MindfulPauseActivity.EXTRA_TIME_UP_MODE, true)
    putExtra(MindfulPauseActivity.EXTRA_GRACE_MINUTES, graceMinutes.coerceAtLeast(1))
    putExtra(MindfulPauseActivity.EXTRA_TIME_UP_END_MS, timeUpEndMs)
    addFlags(
      Intent.FLAG_ACTIVITY_NEW_TASK or
        Intent.FLAG_ACTIVITY_CLEAR_TOP or
        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
    )
  }

  fun launchTimeUpWarning(
    context: Context,
    packageName: String,
    appLabel: String,
    graceMinutes: Int,
    nowMs: Long = System.currentTimeMillis()
  ): Boolean {
    val appCtx = context.applicationContext
    val endMs = startTimeUpLockout(packageName, graceMinutes, nowMs, appCtx)
    val intent = buildTimeUpIntent(appCtx, packageName, graceMinutes, endMs)
    val a11yService = UltraSaverAccessibilityService.instance
    if (a11yService != null) {
      try {
        UltraSaverAccessibilityService.syncTemporaryWatchAllPackages()
        a11yService.startActivity(intent)
        Log.i("OtoUltra", "MindfulPause 10s Time-Up launched via Accessibility for pkg=$packageName")
        return true
      } catch (e: Exception) {
        Log.w("OtoUltra", "MindfulPause Time-Up a11y launch failed for $packageName: ${e.message}")
      }
    }
    var launchedDirectly = false
    try {
      appCtx.startActivity(intent)
      launchedDirectly = true
    } catch (e: Exception) {
      Log.w("OtoUltra", "MindfulPause Time-Up direct launch failed for $packageName: ${e.message}")
    }
    // Always post high-priority full-screen intent notification when AccessibilityService is unavailable
    NotificationHelper.showMindfulGraceEnded(
      context = appCtx,
      appLabel = appLabel.ifBlank { packageName },
      minutes = graceMinutes,
      fullScreenIntent = intent
    )
    return launchedDirectly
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
    currentMinute: Int,
    strictUnlockOverrideActive: Boolean = false
  ): Int {
    val safeBase = baseSeconds.coerceIn(3, 15)
    val strictBonus = if (strictUnlockOverrideActive) 5 else 0
    if (!sleepGateEnabled) return (safeBase + strictBonus).coerceAtMost(20)

    val gateTotalMin = (sleepGateHour.coerceIn(0, 23) * 60) + sleepGateMinute.coerceIn(0, 59)
    val nowTotalMin = (currentHour.coerceIn(0, 23) * 60) + currentMinute.coerceIn(0, 59)
    val maxPause = (safeBase + 10).coerceAtMost(20)

    // Handle wrap-around past midnight up to 05:00
    val diffBeforeGate = (gateTotalMin - nowTotalMin + 1440) % 1440
    val sleepAdjusted = if (diffBeforeGate in 1..30) {
      val progress = (30 - diffBeforeGate) / 30f
      val extra = kotlin.math.round(progress * (maxPause - safeBase)).toInt()
      (safeBase + extra).coerceIn(safeBase, maxPause)
    } else {
      val isAfterGateNight = if (gateTotalMin >= 18 * 60) {
        nowTotalMin >= gateTotalMin || nowTotalMin < 5 * 60
      } else {
        nowTotalMin in gateTotalMin until (gateTotalMin + 360).coerceAtMost(1440)
      }
      if (isAfterGateNight) maxPause else safeBase
    }
    return (sleepAdjusted + strictBonus).coerceAtMost(20)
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
   * 2.1 Intent Declaration: Schedule end-of-grace alarm for 2 / 5 / 10 min grace period.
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
      val active = MindfulPauseHelper.isEffectivelyEnabled(
        mindfulPauseEnabled = SaverPrefs.isMindfulPauseEnabled(appCtx),
        strictUnlockOverrideActive = SaverPrefs.isUnlockStrictMindfulActiveToday(appCtx)
      )
      if (!active || SaverPrefs.isVacationMode(appCtx)) return@runAsync
      val pm = appCtx.getSystemService(Context.POWER_SERVICE) as PowerManager
      val usageFg = if (pm.isInteractive) UsageStatsHelper.getCurrentForegroundPackage(appCtx) else null
      val liveA11yFg = if (pm.isInteractive) {
        try {
          UltraSaverAccessibilityService.instance?.rootInActiveWindow?.packageName?.toString()
        } catch (_: Exception) {
          null
        }
      } else null
      val expiryAction = MindfulPauseHelper.resolveGraceExpiryAction(
        targetPackage = pkg,
        usageForegroundPkg = usageFg,
        liveActiveWindowPkg = liveA11yFg,
        isScreenInteractive = pm.isInteractive
      )
      val label = appLabel.ifBlank { pkg }
      if (expiryAction == MindfulGraceExpiryAction.MARK_EXPIRED) {
        // User already left the app (or screen is off) — persist expiry so re-opening
        // immediately enforces the 10-second Time-Up lockout without hijacking other apps.
        if (pkg.isNotBlank()) {
          MindfulPauseHelper.markGraceExpired(pkg, minutes, appCtx)
        }
        return@runAsync
      }
      MindfulPauseHelper.launchTimeUpWarning(
        context = appCtx,
        packageName = pkg,
        appLabel = label,
        graceMinutes = minutes
      )
    }
  }
}
