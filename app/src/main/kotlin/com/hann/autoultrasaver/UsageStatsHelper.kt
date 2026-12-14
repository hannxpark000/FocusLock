package com.hann.autoultrasaver

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class AppCategoryBucket {
  SOCIAL,
  VIDEO,
  GAME,
  PRODUCTIVITY,
  OTHER
}

data class TodayInsights(
  val totalSeconds: Long,
  val unlockCount: Int,
  val avgSessionMinutes: Int,
  val topApps: List<AppUsageItem>,
  val foregroundPackage: String?,
  val hourlyBlocksMinutes: List<Int> = emptyList(),
  val hourly24Minutes: List<Int> = emptyList(),
  val categoryTotalsSeconds: Map<AppCategoryBucket, Long> = emptyMap()
)

data class TodaySnapshot(
  val totalSeconds: Long,
  val foregroundPackage: String?,
  val foregroundAppSeconds: Long = 0L,
  val appSecondsMap: Map<String, Long> = emptyMap(),
  val unlockCount: Int = 0
)

data class MonthlyStats(
  val avgDailyMinutes: Int,
  val goalMetPct: Int,
  val peakDayLabel: String,
  val peakMinutes: Int,
  val dailyMinutes: List<Int> = emptyList()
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

  private val transientOverlayPackages = setOf(
    "com.android.systemui",
    "com.miui.notification",
    "com.miui.keyguard",
    "com.miui.aod",
    "com.samsung.android.app.aodservice",
    "com.google.android.permissioncontroller",
    "com.android.permissioncontroller",
    "com.samsung.android.permissioncontroller",
    "com.google.android.gms",
    "com.android.intentresolver",
    "com.miui.securityadd"
  )

  internal fun isTransientOverlayPackage(pkg: String?): Boolean =
    pkg != null && transientOverlayPackages.contains(pkg)

  private val labelCache = ConcurrentHashMap<String, String>()
  private val pastCacheLock = Any()
  @Volatile private var cachedExcluded: Set<String>? = null
  @Volatile private var cachedPastDayKey: String = ""
  @Volatile private var cachedPast6Days: List<DailyUsageEntry> = emptyList()
  @Volatile private var cachedPrevWeekSeconds: Long? = null
  @Volatile private var cachedMonthlyDayKey: String = ""
  @Volatile private var cachedMonthlyPastMinutes: IntArray = IntArray(0)
  @Volatile private var cachedMonthlyPastLabels: Array<String> = emptyArray()

  fun invalidateCaches() {
    synchronized(pastCacheLock) {
      cachedPastDayKey = ""
      cachedPast6Days = emptyList()
      cachedPrevWeekSeconds = null
      cachedMonthlyDayKey = ""
      cachedMonthlyPastMinutes = IntArray(0)
      cachedMonthlyPastLabels = emptyArray()
    }
    cachedExcluded = null
  }

  @Suppress("DEPRECATION")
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
          if (!isTransientOverlayPackage(pkg)) {
            lastForegroundPkg = pkg
          }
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

    if (lastForegroundPkg == null && (endMs - startMs) < 2 * 3_600_000L) {
      lastForegroundPkg = getCurrentForegroundPackage(context)
    }

    val totalSec = (totals.values.sum() / 1000L).coerceAtLeast(0L)
    val fgSec = if (lastForegroundPkg != null) ((totals[lastForegroundPkg] ?: 0L) / 1000L) else 0L
    val secMap = totals.mapValues { (_, ms) -> (ms / 1000L).coerceAtLeast(0L) }
    return TodaySnapshot(totalSec, lastForegroundPkg, fgSec, secMap, unlocks)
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
    val blockBounds = LongArray(7) { i -> startMs + i * 14_400_000L }
    val blockBuckets = LongArray(6)
    val hourBounds = LongArray(25) { i -> startMs + i * 3_600_000L }
    val hourBuckets = LongArray(24)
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
          if (!isTransientOverlayPackage(pkg)) {
            lastForegroundPkg = pkg
          }
          val prevStart = activeStart
          val prevPkg = activePkg
          if (prevStart != null && prevPkg != null && prevPkg != pkg) {
            val diff = event.timeStamp - prevStart
            if (diff in 1..14_400_000L) {
              totals[prevPkg] = (totals[prevPkg] ?: 0L) + diff
              addSessionOverlapToBuckets(prevStart, event.timeStamp, blockBounds, blockBuckets)
              addSessionOverlapToBuckets(prevStart, event.timeStamp, hourBounds, hourBuckets)
            }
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
            if (diff in 1..14_400_000L) {
              totals[pkg] = (totals[pkg] ?: 0L) + diff
              addSessionOverlapToBuckets(prevStart, event.timeStamp, blockBounds, blockBuckets)
              addSessionOverlapToBuckets(prevStart, event.timeStamp, hourBounds, hourBuckets)
            }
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
            if (diff in 1..14_400_000L) {
              totals[prevPkg] = (totals[prevPkg] ?: 0L) + diff
              addSessionOverlapToBuckets(prevStart, event.timeStamp, blockBounds, blockBuckets)
              addSessionOverlapToBuckets(prevStart, event.timeStamp, hourBounds, hourBuckets)
            }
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
      if (diff in 1..14_400_000L) {
        totals[remainingPkg] = (totals[remainingPkg] ?: 0L) + diff
        addSessionOverlapToBuckets(remainingStart, endMs, blockBounds, blockBuckets)
        addSessionOverlapToBuckets(remainingStart, endMs, hourBounds, hourBuckets)
      }
    }

    if (lastForegroundPkg == null && (endMs - startMs) < 2 * 3_600_000L) {
      lastForegroundPkg = getCurrentForegroundPackage(context)
    }

    val totalSec = (totals.values.sum() / 1000L).coerceAtLeast(0L)
    val avgMin = if (unlocks > 0 && totalSec >= 60L) ((totalSec / 60L) / unlocks).toInt().coerceAtLeast(1) else 0
    val topApps = totals.entries
      .filter { it.value >= 10_000L }
      .sortedByDescending { it.value }
      .take(topLimit)
      .map { (pkg, ms) -> AppUsageItem(pkg, resolveAppLabel(pm, pkg), ms / 1000L) }
    val hourlyBlocks = blockBuckets.map { (it / 60_000L).toInt().coerceAtLeast(0) }
    val hourly24 = hourBuckets.map { (it / 60_000L).toInt().coerceAtLeast(0) }
    val catTotals = HashMap<AppCategoryBucket, Long>()
    totals.forEach { (pkg, ms) ->
      if (ms >= 5_000L) {
        val bucket = resolveAppCategory(pm, pkg)
        catTotals[bucket] = (catTotals[bucket] ?: 0L) + (ms / 1000L)
      }
    }

    return TodayInsights(
      totalSeconds = totalSec,
      unlockCount = unlocks,
      avgSessionMinutes = avgMin,
      topApps = topApps,
      foregroundPackage = lastForegroundPkg,
      hourlyBlocksMinutes = hourlyBlocks,
      hourly24Minutes = hourly24,
      categoryTotalsSeconds = catTotals
    )
  }

  private val categoryCache = ConcurrentHashMap<String, AppCategoryBucket>()

  private fun resolveAppCategory(pm: PackageManager, pkg: String): AppCategoryBucket {
    categoryCache[pkg]?.let { return it }
    val rawCat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      try {
        pm.getApplicationInfo(pkg, 0).category
      } catch (_: Exception) {
        ApplicationInfo.CATEGORY_UNDEFINED
      }
    } else {
      -1
    }
    val bucket = classifyAppCategory(rawCat, pkg)
    categoryCache[pkg] = bucket
    return bucket
  }

  fun classifyAppCategory(category: Int, packageName: String): AppCategoryBucket {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      when (category) {
        ApplicationInfo.CATEGORY_SOCIAL -> return AppCategoryBucket.SOCIAL
        ApplicationInfo.CATEGORY_VIDEO,
        ApplicationInfo.CATEGORY_AUDIO -> return AppCategoryBucket.VIDEO
        ApplicationInfo.CATEGORY_GAME -> return AppCategoryBucket.GAME
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategoryBucket.PRODUCTIVITY
      }
    }
    val lower = packageName.lowercase(Locale.ROOT)
    return when {
      lower.contains("instagram") || lower.contains("whatsapp") || lower.contains("twitter") ||
        lower.contains("facebook") || lower.contains("snapchat") || lower.contains("telegram") ||
        lower.contains("discord") || lower.contains("reddit") || lower.contains("threads") -> AppCategoryBucket.SOCIAL
      lower.contains("youtube") || lower.contains("tiktok") || lower.contains("musically") ||
        lower.contains("netflix") || lower.contains("twitch") || lower.contains("spotify") ||
        lower.contains("primevideo") -> AppCategoryBucket.VIDEO
      lower.contains("game") || lower.contains("supercell") || lower.contains("pubg") ||
        lower.contains("roblox") || lower.contains("minecraft") -> AppCategoryBucket.GAME
      lower.contains("docs") || lower.contains("notion") || lower.contains("slack") ||
        lower.contains("teams") || lower.contains("outlook") || lower.contains("calendar") ||
        lower.contains("office") || lower.contains("obsidian") -> AppCategoryBucket.PRODUCTIVITY
      else -> AppCategoryBucket.OTHER
    }
  }

  fun getLast7DaysScreenTime(context: Context, todaySeconds: Long? = null): List<DailyUsageEntry> {
    if (!hasUsageAccess(context)) return emptyList()
    val s = AppStrings.fromContext(context)
    val calendarTodayKey = SaverPrefs.todayKey()
    val resetTodayKey = SaverPrefs.todayKey(context)
    val cacheKey = "${calendarTodayKey}_${s.localeTag}"
    val pastSnapshot = ensurePastCache(context, cacheKey, s.localeTag)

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
    ensurePastCache(context, "${SaverPrefs.todayKey()}_${s.localeTag}", s.localeTag)
    val prevWeekSec = cachedPrevWeekSeconds ?: return null
    if (prevWeekSec <= 60L) return null
    val thisWeekSec = history7Days.sumOf { it.seconds }
    return (((thisWeekSec - prevWeekSec).toDouble() / prevWeekSec.toDouble()) * 100.0).toInt()
  }

  fun computePaceDeltaPct(
    todaySeconds: Long,
    history7Days: List<DailyUsageEntry>,
    currentMinuteOfDay: Int = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
  ): Int? {
    val pastDays = history7Days.dropLast(1).filter { it.seconds > 0L }
    if (pastDays.isEmpty()) return null
    val avgPastSec = pastDays.sumOf { it.seconds }.toDouble() / pastDays.size.toDouble()
    val dayFraction = ((currentMinuteOfDay - 360).coerceAtLeast(60) / 1080.0).coerceIn(0.15, 1.0)
    val expectedNow = avgPastSec * dayFraction
    if (expectedNow < 300.0) return null
    return (((todaySeconds.toDouble() - expectedNow) / expectedNow) * 100.0).toInt()
  }

  fun computePaceAdjustedSeconds(remainingSeconds: Long, paceDeltaPct: Int?): Long {
    if (remainingSeconds <= 0L) return 0L
    if (paceDeltaPct == null || paceDeltaPct == 0) return remainingSeconds
    // Higher positive paceDeltaPct means faster usage -> shorter time remaining.
    val factor = (1.0 + (paceDeltaPct.coerceIn(-40, 80) / 100.0)).coerceIn(0.6, 1.8)
    return (remainingSeconds.toDouble() / factor).toLong().coerceAtLeast(60L)
  }

  private fun ensurePastCache(context: Context, todayKey: String, localeTag: String): List<DailyUsageEntry> {
    if (cachedPastDayKey == todayKey && cachedPast6Days.isNotEmpty()) {
      return cachedPast6Days
    }
    synchronized(pastCacheLock) {
      if (cachedPastDayKey == todayKey && cachedPast6Days.isNotEmpty()) {
        return cachedPast6Days
      }
      val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      val dayFmt = SimpleDateFormat("EEE", Locale.forLanguageTag(localeTag))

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

  fun getTopAppNameInRange(context: Context, startMs: Long, endMs: Long): String? {
    if (!hasUsageAccess(context) || endMs <= startMs) return null
    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val excluded = getExcludedPackages(context)
    val events = usm.queryEvents(startMs, endMs)
    val event = UsageEvents.Event()
    val totals = HashMap<String, Long>()
    var activePkg: String? = null
    var activeStart: Long? = null
    while (events.hasNextEvent()) {
      events.getNextEvent(event)
      val pkg = event.packageName
      when (event.eventType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> {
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
    val topPkg = totals.maxByOrNull { it.value }?.takeIf { it.value >= 10_000L }?.key ?: return null
    return resolveAppLabel(context.packageManager, topPkg)
  }

  fun getMonthlyStats(
    context: Context,
    targetMinutes: Int,
    todaySeconds: Long = getTodayScreenTimeSeconds(context)
  ): MonthlyStats {
    if (!hasUsageAccess(context)) return MonthlyStats(0, 100, "-", 0)
    val s = AppStrings.fromContext(context)
    val langTag = s.localeTag
    val cacheKey = "${SaverPrefs.todayKey()}_$langTag"
    var pastMinutes = cachedMonthlyPastMinutes
    var pastLabels = cachedMonthlyPastLabels
    if (cachedMonthlyDayKey != cacheKey || pastMinutes.size != 29) {
      synchronized(pastCacheLock) {
        if (cachedMonthlyDayKey != cacheKey || cachedMonthlyPastMinutes.size != 29) {
          val labelFmt = SimpleDateFormat("d MMM", Locale.forLanguageTag(langTag))
          val dayBounds = LongArray(30)
          val labels = Array(29) { "" }
          for (i in 0 until 29) {
            val daysAgo = 29 - i
            val cal = Calendar.getInstance().apply {
              add(Calendar.DAY_OF_YEAR, -daysAgo)
              set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            dayBounds[i] = cal.timeInMillis
            labels[i] = labelFmt.format(cal.time)
          }
          dayBounds[29] = startOfToday().timeInMillis
          val bucketMs = queryDailyBuckets(context, dayBounds)
          val mins = IntArray(29) { i -> (bucketMs[i] / 60_000L).toInt().coerceAtLeast(0) }
          cachedMonthlyPastMinutes = mins
          cachedMonthlyPastLabels = labels
          cachedMonthlyDayKey = cacheKey
        }
        pastMinutes = cachedMonthlyPastMinutes
        pastLabels = cachedMonthlyPastLabels
      }
    }

    val todayMin = (todaySeconds / 60L).toInt().coerceAtLeast(0)
    val todayLabel = SimpleDateFormat("d MMM", Locale.forLanguageTag(langTag))
      .format(Calendar.getInstance().time)

    val allEntries = ArrayList<Pair<String, Int>>(30)
    for (i in pastMinutes.indices) {
      if (pastMinutes[i] > 0) allEntries.add(pastLabels[i] to pastMinutes[i])
    }
    if (todayMin > 0 || allEntries.isEmpty()) {
      allEntries.add(todayLabel to todayMin)
    }

    val avg = if (allEntries.isEmpty()) 0 else allEntries.sumOf { it.second } / allEntries.size
    val goalMetCount = allEntries.count { it.second <= targetMinutes }
    val goalPct = if (allEntries.isEmpty()) 100 else (goalMetCount * 100) / allEntries.size
    val peak = allEntries.maxByOrNull { it.second } ?: (todayLabel to 0)
    val dailySeries = pastMinutes.toList() + todayMin
    return MonthlyStats(
      avgDailyMinutes = avg,
      goalMetPct = goalPct,
      peakDayLabel = peak.first,
      peakMinutes = peak.second,
      dailyMinutes = dailySeries
    )
  }

  fun getAppLast7DaysMinutes(context: Context, packageName: String, days: Int = 7): List<Pair<String, Int>> {
    if (!hasUsageAccess(context)) return emptyList()
    val count = days.coerceIn(1, 30)
    val s = AppStrings.fromContext(context)
    val pattern = if (count <= 7) "EEE" else "d"
    val dayFmt = SimpleDateFormat(pattern, Locale.forLanguageTag(s.localeTag))
    val dayBounds = LongArray(count + 1)
    val dayLabels = Array(count) { "" }
    for (i in 0 until count) {
      val daysAgo = (count - 1) - i
      val cal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -daysAgo)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
      }
      dayBounds[i] = cal.timeInMillis
      dayLabels[i] = dayFmt.format(cal.time)
    }
    val endMs = System.currentTimeMillis()
    dayBounds[count] = endMs
    val startMs = dayBounds[0]
    if (endMs <= startMs) return List(count) { i -> dayLabels[i] to 0 }

    val buckets = LongArray(count)
    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val events = usm.queryEvents(startMs, endMs)
    val event = UsageEvents.Event()
    var activeStart: Long? = null

    while (events.hasNextEvent()) {
      events.getNextEvent(event)
      val pkg = event.packageName
      when (event.eventType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> {
          val prevStart = activeStart
          if (prevStart != null && pkg != packageName) {
            addSessionOverlapToBuckets(prevStart, event.timeStamp, dayBounds, buckets)
            activeStart = null
          } else if (pkg == packageName && prevStart == null) {
            activeStart = event.timeStamp
          }
        }
        UsageEvents.Event.ACTIVITY_PAUSED,
        UsageEvents.Event.ACTIVITY_STOPPED -> {
          val prevStart = activeStart
          if (prevStart != null && pkg == packageName) {
            addSessionOverlapToBuckets(prevStart, event.timeStamp, dayBounds, buckets)
            activeStart = null
          }
        }
        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
        UsageEvents.Event.DEVICE_SHUTDOWN -> {
          val prevStart = activeStart
          if (prevStart != null) {
            addSessionOverlapToBuckets(prevStart, event.timeStamp, dayBounds, buckets)
            activeStart = null
          }
        }
      }
    }
    val remaining = activeStart
    if (remaining != null) {
      addSessionOverlapToBuckets(remaining, endMs, dayBounds, buckets)
    }
    return List(count) { i -> dayLabels[i] to (buckets[i] / 60_000L).toInt().coerceAtLeast(0) }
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
    val startMs = minOf(startOfToday().timeInMillis, now - 2 * 3_600_000L)
    if (now <= startMs) return null
    val events = usm.queryEvents(startMs, now)
    val event = UsageEvents.Event()
    var lastResumed: String? = null
    while (events.hasNextEvent()) {
      events.getNextEvent(event)
      if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
        if (!isTransientOverlayPackage(event.packageName)) {
          lastResumed = event.packageName
        }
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

  fun getScreenTimeSecondsInRange(context: Context, startMs: Long, endMs: Long): Long {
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

    val result = excludedSystemPackages + homes + context.packageName + SaverPrefs.getExemptApps(context)
    cachedExcluded = result
    return result
  }

  fun resolveAppName(context: Context, packageName: String): String {
    return resolveAppLabel(context.packageManager, packageName)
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
