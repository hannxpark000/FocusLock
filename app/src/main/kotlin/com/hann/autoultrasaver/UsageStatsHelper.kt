package com.hann.autoultrasaver

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class TodayInsights(
  val totalSeconds: Long,
  val unlockCount: Int,
  val avgSessionMinutes: Int,
  val topApps: List<AppUsageItem>,
  val foregroundPackage: String?
)

data class TodaySnapshot(
  val totalSeconds: Long,
  val foregroundPackage: String?
)

object UsageStatsHelper {

  private val excludedSystemPackages = setOf(
    "com.mi.android.globallauncher",
    "com.miui.home",
    "com.android.systemui",
    "com.miui.aod",
    "com.miui.notification",
    "com.miui.keyguard",
    "com.android.settings",
    "com.miui.securitycenter",
    "com.google.android.permissioncontroller",
    "com.google.android.packageinstaller",
    "com.miui.global.packageinstaller",
    "com.google.android.apps.wellbeing",
    "com.xiaomi.discover",
    "com.miui.securityadd",
    "com.google.android.gms",
    "com.android.htmlviewer",
    "com.android.intentresolver",
    // Samsung One UI
    "com.sec.android.app.launcher",
    "com.samsung.android.app.aodservice",
    "com.samsung.android.lool",
    "com.samsung.android.sm",
    "com.samsung.android.forest",
    "com.samsung.android.packageinstaller",
    // OPPO / Realme / OnePlus (ColorOS / OxygenOS)
    "com.oppo.launcher",
    "com.oplus.battery",
    "com.coloros.oppoguardelf",
    "com.coloros.safecenter",
    "com.oplus.safecenter",
    // Huawei / Honor
    "com.huawei.android.launcher",
    "com.huawei.systemmanager",
    "com.hihonor.systemmanager",
    // Pixel / Stock Android
    "com.google.android.apps.nexuslauncher",
    "com.google.android.flipendo"
  )

  private val labelCache = ConcurrentHashMap<String, String>()
  private val pastCacheLock = Any()
  @Volatile private var cachedExcluded: Set<String>? = null
  @Volatile private var cachedPastDayKey: String = ""
  @Volatile private var cachedPast6Days: List<DailyUsageEntry> = emptyList()
  @Volatile private var cachedPrevWeekSeconds: Long? = null

  fun invalidateCaches() {
    synchronized(pastCacheLock) {
      cachedPastDayKey = ""
      cachedPast6Days = emptyList()
      cachedPrevWeekSeconds = null
    }
    cachedExcluded = null
  }

  fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = appOps.unsafeCheckOpNoThrow(
      AppOpsManager.OPSTR_GET_USAGE_STATS,
      Process.myUid(),
      context.packageName
    )
    return mode == AppOpsManager.MODE_ALLOWED
  }

  fun getTodayScreenTimeSeconds(context: Context): Long {
    val cal = startOfToday()
    return getScreenTimeSecondsInRange(context, cal.timeInMillis, System.currentTimeMillis())
  }

  /**
   * Lightweight single-pass query over today's UsageEvents for background monitoring:
   * returns total screen time seconds and accurate current foreground package without
   * resolving app labels or sorting top apps.
   */
  fun getTodaySnapshot(context: Context): TodaySnapshot {
    if (!hasUsageAccess(context)) return TodaySnapshot(0L, null)
    val startMs = startOfToday().timeInMillis
    val endMs = System.currentTimeMillis()
    if (endMs <= startMs) return TodaySnapshot(0L, null)

    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val excluded = getExcludedPackages(context)
    val events = usm.queryEvents(startMs, endMs)
    val event = UsageEvents.Event()

    var totalMs = 0L
    var activePkg: String? = null
    var activeStart: Long? = null
    var lastForegroundPkg: String? = null

    while (events.hasNextEvent()) {
      events.getNextEvent(event)
      val pkg = event.packageName
      when (event.eventType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> {
          lastForegroundPkg = pkg
          val prevStart = activeStart
          if (prevStart != null && activePkg != pkg) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) totalMs += diff
          }
          if (pkg != null && !excluded.contains(pkg)) {
            if (activePkg != pkg || prevStart == null) {
              activePkg = pkg
              activeStart = event.timeStamp
            }
          } else {
            activePkg = null
            activeStart = null
          }
        }
        UsageEvents.Event.ACTIVITY_PAUSED,
        UsageEvents.Event.ACTIVITY_STOPPED -> {
          val prevStart = activeStart
          if (prevStart != null && pkg == activePkg) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) totalMs += diff
            activePkg = null
            activeStart = null
          }
        }
        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
        UsageEvents.Event.DEVICE_SHUTDOWN -> {
          lastForegroundPkg = null
          val prevStart = activeStart
          if (prevStart != null) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) totalMs += diff
            activePkg = null
            activeStart = null
          }
        }
      }
    }

    val remainingStart = activeStart
    if (remainingStart != null) {
      val diff = endMs - remainingStart
      if (diff in 1..14_400_000L) totalMs += diff
    }

    return TodaySnapshot((totalMs / 1000L).coerceAtLeast(0L), lastForegroundPkg)
  }

  /**
   * Single-pass query over today's UsageEvents for total time, unlock count,
   * average session duration, top 5 apps, and current foreground package.
   */
  fun getTodayInsights(context: Context, topLimit: Int = 5): TodayInsights {
    if (!hasUsageAccess(context)) return TodayInsights(0L, 0, 0, emptyList(), null)
    val startMs = startOfToday().timeInMillis
    val endMs = System.currentTimeMillis()
    if (endMs <= startMs) return TodayInsights(0L, 0, 0, emptyList(), null)

    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val excluded = getExcludedPackages(context)
    val pm = context.packageManager

    val events = usm.queryEvents(startMs, endMs)
    val event = UsageEvents.Event()

    val totals = HashMap<String, Long>()
    var activePkg: String? = null
    var activeStart: Long? = null
    var lastForegroundPkg: String? = null
    var unlocks = 0

    while (events.hasNextEvent()) {
      events.getNextEvent(event)
      val pkg = event.packageName
      when (event.eventType) {
        UsageEvents.Event.KEYGUARD_HIDDEN -> {
          unlocks += 1
        }
        UsageEvents.Event.ACTIVITY_RESUMED -> {
          lastForegroundPkg = pkg
          val prevStart = activeStart
          val prevPkg = activePkg
          if (prevStart != null && prevPkg != null && prevPkg != pkg) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) totals[prevPkg] = (totals[prevPkg] ?: 0L) + diff
          }
          if (pkg != null && !excluded.contains(pkg)) {
            if (prevPkg != pkg || prevStart == null) {
              activePkg = pkg
              activeStart = event.timeStamp
            }
          } else {
            activePkg = null
            activeStart = null
          }
        }
        UsageEvents.Event.ACTIVITY_PAUSED,
        UsageEvents.Event.ACTIVITY_STOPPED -> {
          val prevStart = activeStart
          if (prevStart != null && pkg == activePkg) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) totals[pkg] = (totals[pkg] ?: 0L) + diff
            activePkg = null
            activeStart = null
          }
        }
        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
        UsageEvents.Event.DEVICE_SHUTDOWN -> {
          lastForegroundPkg = null
          val prevStart = activeStart
          val prevPkg = activePkg
          if (prevStart != null && prevPkg != null) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) totals[prevPkg] = (totals[prevPkg] ?: 0L) + diff
            activePkg = null
            activeStart = null
          }
        }
      }
    }

    val remainingStart = activeStart
    val remainingPkg = activePkg
    if (remainingStart != null && remainingPkg != null) {
      val diff = endMs - remainingStart
      if (diff in 1..14_400_000L) totals[remainingPkg] = (totals[remainingPkg] ?: 0L) + diff
    }

    val totalSec = (totals.values.sum() / 1000L).coerceAtLeast(0L)
    val avgMin = if (unlocks > 0 && totalSec >= 60L) ((totalSec / 60L) / unlocks).toInt().coerceAtLeast(1) else 0
    val topApps = totals.entries
      .filter { it.value >= 10_000L }
      .sortedByDescending { it.value }
      .take(topLimit)
      .map { (pkg, ms) -> AppUsageItem(pkg, resolveAppLabel(pm, pkg), ms / 1000L) }

    return TodayInsights(totalSec, unlocks, avgMin, topApps, lastForegroundPkg)
  }

  fun getLast7DaysScreenTime(context: Context, todaySeconds: Long? = null): List<DailyUsageEntry> {
    if (!hasUsageAccess(context)) return emptyList()
    val s = AppStrings.fromContext(context)
    val calendarTodayKey = SaverPrefs.todayKey()
    val resetTodayKey = SaverPrefs.todayKey(context)
    val cacheKey = "${calendarTodayKey}_${if (s.isEnglish) "en" else "tr"}"
    val pastSnapshot = ensurePastCache(context, cacheKey, s.isEnglish)

    val todaySec = todaySeconds ?: getTodayScreenTimeSeconds(context)
    val todayEntry = DailyUsageEntry(
      dateKey = calendarTodayKey,
      dayLabel = s.todayLabel,
      seconds = todaySec,
      triggeredAtTime = SaverPrefs.getTriggerTimeForDate(context, resetTodayKey)
        ?: SaverPrefs.getTriggerTimeForDate(context, calendarTodayKey)
    )
    // Refresh triggerTime labels on cached past entries
    val past = pastSnapshot.map { entry ->
      entry.copy(triggeredAtTime = SaverPrefs.getTriggerTimeForDate(context, entry.dateKey))
    }
    return past + todayEntry
  }

  fun getWeekOverWeekDeltaPct(context: Context, history7Days: List<DailyUsageEntry>): Int? {
    if (!hasUsageAccess(context)) return null
    val s = AppStrings.fromContext(context)
    ensurePastCache(context, "${SaverPrefs.todayKey()}_${if (s.isEnglish) "en" else "tr"}", s.isEnglish)
    val prevWeekSec = cachedPrevWeekSeconds ?: return null
    if (prevWeekSec <= 60L) return null
    val thisWeekSec = history7Days.sumOf { it.seconds }
    return (((thisWeekSec - prevWeekSec).toDouble() / prevWeekSec.toDouble()) * 100.0).toInt()
  }

  private fun ensurePastCache(context: Context, todayKey: String, english: Boolean): List<DailyUsageEntry> {
    if (cachedPastDayKey == todayKey && cachedPast6Days.isNotEmpty()) {
      return cachedPast6Days
    }
    synchronized(pastCacheLock) {
      if (cachedPastDayKey == todayKey && cachedPast6Days.isNotEmpty()) {
        return cachedPast6Days
      }
      val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      val dayFmt = SimpleDateFormat("EEE", Locale.forLanguageTag(if (english) "en" else "tr"))

      val dayBounds = LongArray(7)
      val dayKeys = Array(6) { "" }
      val dayLabels = Array(6) { "" }
      for (i in 0 until 6) {
        val daysAgo = 6 - i
        val cal = Calendar.getInstance().apply {
          add(Calendar.DAY_OF_YEAR, -daysAgo)
          set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        dayBounds[i] = cal.timeInMillis
        dayKeys[i] = dateFmt.format(cal.time)
        dayLabels[i] = dayFmt.format(cal.time)
      }
      dayBounds[6] = startOfToday().timeInMillis

      val bucketMs = queryDailyBuckets(context, dayBounds)
      val past = List(6) { i ->
        val key = dayKeys[i]
        DailyUsageEntry(
          dateKey = key,
          dayLabel = dayLabels[i],
          seconds = (bucketMs[i] / 1000L).coerceAtLeast(0L),
          triggeredAtTime = SaverPrefs.getTriggerTimeForDate(context, key)
        )
      }

      val prevWeekStart = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -13)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      }.timeInMillis
      val prevWeek = getScreenTimeSecondsInRange(context, prevWeekStart, dayBounds[0])

      cachedPast6Days = past
      cachedPrevWeekSeconds = prevWeek
      cachedPastDayKey = todayKey
      return past
    }
  }

  private fun queryDailyBuckets(context: Context, dayBounds: LongArray): LongArray {
    val buckets = LongArray(dayBounds.size - 1)
    val startMs = dayBounds.first()
    val endMs = dayBounds.last()
    if (!hasUsageAccess(context) || endMs <= startMs) return buckets

    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val excluded = getExcludedPackages(context)
    val events = usm.queryEvents(startMs, endMs)
    val event = UsageEvents.Event()

    var activePkg: String? = null
    var activeStart: Long? = null

    while (events.hasNextEvent()) {
      events.getNextEvent(event)
      val pkg = event.packageName
      when (event.eventType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> {
          val prevStart = activeStart
          if (prevStart != null && activePkg != pkg) {
            addSessionOverlapToBuckets(prevStart, event.timeStamp, dayBounds, buckets)
          }
          if (pkg != null && !excluded.contains(pkg)) {
            if (activePkg != pkg || prevStart == null) {
              activePkg = pkg
              activeStart = event.timeStamp
            }
          } else {
            activePkg = null
            activeStart = null
          }
        }
        UsageEvents.Event.ACTIVITY_PAUSED,
        UsageEvents.Event.ACTIVITY_STOPPED -> {
          val prevStart = activeStart
          if (prevStart != null && pkg == activePkg) {
            addSessionOverlapToBuckets(prevStart, event.timeStamp, dayBounds, buckets)
            activePkg = null
            activeStart = null
          }
        }
        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
        UsageEvents.Event.DEVICE_SHUTDOWN -> {
          val prevStart = activeStart
          if (prevStart != null) {
            addSessionOverlapToBuckets(prevStart, event.timeStamp, dayBounds, buckets)
            activePkg = null
            activeStart = null
          }
        }
      }
    }

    val remainingStart = activeStart
    if (remainingStart != null) {
      addSessionOverlapToBuckets(remainingStart, endMs, dayBounds, buckets)
    }
    return buckets
  }

  internal fun addSessionOverlapToBuckets(
    sessionStart: Long,
    sessionEnd: Long,
    dayBounds: LongArray,
    buckets: LongArray
  ) {
    val diff = sessionEnd - sessionStart
    if (diff !in 1..14_400_000L) return
    for (i in buckets.indices) {
      val overlapStart = maxOf(sessionStart, dayBounds[i])
      val overlapEnd = minOf(sessionEnd, dayBounds[i + 1])
      if (overlapEnd > overlapStart) {
        buckets[i] += (overlapEnd - overlapStart)
      }
    }
  }

  fun getTopUsedAppsToday(context: Context, limit: Int = 5): List<AppUsageItem> {
    return getTodayInsights(context, limit).topApps
  }

  fun getInstalledLaunchableApps(context: Context): List<InstalledAppInfo> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
    } else {
      @Suppress("DEPRECATION")
      pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
    }
    return resolved
      .mapNotNull { it.activityInfo?.packageName }
      .distinct()
      .filter { it != context.packageName }
      .map { pkg -> InstalledAppInfo(pkg, resolveAppLabel(pm, pkg)) }
      .sortedBy { it.appName.lowercase() }
  }

  fun getCurrentForegroundPackage(context: Context): String? {
    if (!hasUsageAccess(context)) return null
    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val now = System.currentTimeMillis()
    val startMs = startOfToday().timeInMillis
    if (now <= startMs) return null
    val events = usm.queryEvents(startMs, now)
    val event = UsageEvents.Event()
    var lastResumed: String? = null
    while (events.hasNextEvent()) {
      events.getNextEvent(event)
      if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
        lastResumed = event.packageName
      } else if (event.eventType == UsageEvents.Event.SCREEN_NON_INTERACTIVE ||
        event.eventType == UsageEvents.Event.DEVICE_SHUTDOWN
      ) {
        lastResumed = null
      }
    }
    return lastResumed
  }

  private fun startOfToday(): Calendar = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }

  private fun getScreenTimeSecondsInRange(context: Context, startMs: Long, endMs: Long): Long {
    if (!hasUsageAccess(context) || endMs <= startMs) return 0L
    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val excluded = getExcludedPackages(context)

    val events = usm.queryEvents(startMs, endMs)
    val event = UsageEvents.Event()

    var totalMs = 0L
    var activePkg: String? = null
    var activeStart: Long? = null

    while (events.hasNextEvent()) {
      events.getNextEvent(event)
      val pkg = event.packageName
      when (event.eventType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> {
          val prevStart = activeStart
          if (prevStart != null && activePkg != pkg) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) totalMs += diff
          }
          if (pkg != null && !excluded.contains(pkg)) {
            if (activePkg != pkg || prevStart == null) {
              activePkg = pkg
              activeStart = event.timeStamp
            }
          } else {
            activePkg = null
            activeStart = null
          }
        }
        UsageEvents.Event.ACTIVITY_PAUSED,
        UsageEvents.Event.ACTIVITY_STOPPED -> {
          val prevStart = activeStart
          if (prevStart != null && pkg == activePkg) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) totalMs += diff
            activePkg = null
            activeStart = null
          }
        }
        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
        UsageEvents.Event.DEVICE_SHUTDOWN -> {
          val prevStart = activeStart
          if (prevStart != null) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) totalMs += diff
            activePkg = null
            activeStart = null
          }
        }
      }
    }

    val remainingStart = activeStart
    if (remainingStart != null) {
      val diff = endMs - remainingStart
      if (diff in 1..14_400_000L) totalMs += diff
    }

    return (totalMs / 1000L).coerceAtLeast(0L)
  }

  private fun getExcludedPackages(context: Context): Set<String> {
    cachedExcluded?.let { return it }
    val pm = context.packageManager
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val homes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
    } else {
      @Suppress("DEPRECATION")
      pm.queryIntentActivities(homeIntent, PackageManager.MATCH_ALL)
    }.mapNotNull { it.activityInfo?.packageName }.toSet()

    val result = excludedSystemPackages + homes
    cachedExcluded = result
    return result
  }

  private fun resolveAppLabel(pm: PackageManager, pkg: String): String {
    labelCache[pkg]?.let { return it }
    val label = try {
      val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.getApplicationInfo(pkg, 0)
      }
      pm.getApplicationLabel(info).toString()
    } catch (_: Exception) {
      pkg.substringAfterLast('.')
    }
    labelCache[pkg] = label
    return label
  }
}
