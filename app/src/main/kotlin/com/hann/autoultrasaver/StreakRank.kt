package com.hann.autoultrasaver

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class RankTier(
  val level: Int,
  val minDays: Int,
  val emoji: String
)

object StreakRankHelper {
  val tiers: List<RankTier> = listOf(
    RankTier(level = 1, minDays = 7, emoji = "🥉"),   // 1 hafta
    RankTier(level = 2, minDays = 30, emoji = "🥈"),  // 1 ay
    RankTier(level = 3, minDays = 60, emoji = "🥇"),  // 2 ay
    RankTier(level = 4, minDays = 90, emoji = "💎"),  // 3 ay
    RankTier(level = 5, minDays = 180, emoji = "👑"), // 6 ay
    RankTier(level = 6, minDays = 365, emoji = "🏆")  // 12 ay
  )

  fun currentTier(streakDays: Int): RankTier? {
    return tiers.lastOrNull { streakDays >= it.minDays }
  }

  fun nextTier(streakDays: Int): RankTier? {
    return tiers.firstOrNull { streakDays < it.minDays }
  }

  fun progressToNext(streakDays: Int): Float {
    val next = nextTier(streakDays) ?: return 1f
    val prevMin = currentTier(streakDays)?.minDays ?: 0
    val span = (next.minDays - prevMin).coerceAtLeast(1)
    return ((streakDays - prevMin).toFloat() / span.toFloat()).coerceIn(0f, 1f)
  }

  fun tierName(level: Int, s: AppStringsData): String = when (level) {
    1 -> s.rank1Week
    2 -> s.rank1Month
    3 -> s.rank2Months
    4 -> s.rank3Months
    5 -> s.rank6Months
    6 -> s.rank12Months
    else -> s.rankStarter
  }

  /**
   * Counts consecutive past days (excluding today's trailing entry) that had real usage
   * within [targetSec]. Requiring `seconds in 1..targetSec` prevents brand-new installs
   * with empty UsageStats history from falsely starting with a 6-day streak.
   */
  fun computeRecentHistoryStreak(history: List<DailyUsageEntry>, targetSec: Long): Int {
    if (history.size < 2 || targetSec <= 0L) return 0
    var streak = 0
    for (i in (history.size - 2) downTo 0) {
      val sec = history[i].seconds
      if (sec in 1L..targetSec) {
        streak += 1
      } else {
        break
      }
    }
    return streak
  }

  const val MAX_FREEZES_PER_MONTH = 2

  data class StreakReconcileResult(
    val streakDays: Int,
    val consumedFreeze: Boolean
  )

  /**
   * Pure date-aware streak reconciliation with optional monthly Streak Freeze shield.
   * When a user with an active streak breaks yesterday's target on a consecutive day (delta == 1),
   * and [freezeEnabled] is true with [freezesRemaining] > 0 and not already consumed today,
   * 1 shield is consumed to preserve [storedDays] instead of resetting to 0.
   */
  fun reconcileStreakWithFreeze(
    storedDate: String,
    storedDays: Int,
    today: String,
    recentHistoryStreak: Int,
    freezeEnabled: Boolean,
    freezesRemaining: Int,
    lastFreezeDate: String
  ): StreakReconcileResult {
    val safeStored = storedDays.coerceAtLeast(0)
    val safeRecent = recentHistoryStreak.coerceAtLeast(0)
    val delta = if (storedDate.isNotBlank()) daysBetweenDateKeys(storedDate, today) else null

    // Same day already saved (including if a freeze already protected today)
    if (delta == 0) {
      return StreakReconcileResult(maxOf(safeStored, safeRecent), consumedFreeze = false)
    }

    // Active streak interrupted on a single day -> offer Streak Freeze protection
    if (safeRecent == 0 && safeStored >= 1 && delta == 1 &&
      freezeEnabled && freezesRemaining > 0 && lastFreezeDate != today
    ) {
      return StreakReconcileResult(streakDays = safeStored, consumedFreeze = true)
    }

    // Day after a freeze shield protected yesterday: yesterday passed (safeRecent == 1),
    // so extend the preserved storedDays by 1!
    if (delta == 1 && safeRecent >= 1 && safeStored >= 1 && lastFreezeDate == storedDate) {
      return StreakReconcileResult(streakDays = safeStored + 1, consumedFreeze = false)
    }

    val standard = reconcileStreak(storedDate, storedDays, today, recentHistoryStreak)
    return StreakReconcileResult(streakDays = standard, consumedFreeze = false)
  }

  /**
   * Pure date-aware streak reconciliation beyond the 6-day UsageStats history window.
   * Uses calendar day delta between [storedDate] and [today] ("yyyy-MM-dd") so:
   * - Same-day re-runs are idempotent.
   * - 1..6 day gaps while all 6 recent days passed advance by exact elapsed days.
   * - Gaps > 6 days cannot be verified by UsageStats and reset safely to [recentHistoryStreak].
   */
  fun reconcileStreak(
    storedDate: String,
    storedDays: Int,
    today: String,
    recentHistoryStreak: Int
  ): Int {
    val safeStored = storedDays.coerceAtLeast(0)
    val safeRecent = recentHistoryStreak.coerceAtLeast(0)
    if (safeRecent < 6) return safeRecent
    if (storedDate.isBlank() || safeStored < 6) return safeRecent
    val delta = daysBetweenDateKeys(storedDate, today) ?: return safeRecent
    return when {
      delta == 0 -> maxOf(safeStored, safeRecent)
      delta in 1..6 -> safeStored + delta
      delta < 0 -> maxOf(safeStored, safeRecent)
      else -> safeRecent
    }
  }

  internal fun daysBetweenDateKeys(fromKey: String, toKey: String): Int? {
    return try {
      val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
      }
      val fromMs = fmt.parse(fromKey)?.time ?: return null
      val toMs = fmt.parse(toKey)?.time ?: return null
      ((toMs - fromMs) / 86_400_000L).toInt()
    } catch (_: Exception) {
      null
    }
  }
}
