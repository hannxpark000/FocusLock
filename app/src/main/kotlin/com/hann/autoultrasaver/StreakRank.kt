package com.hann.autoultrasaver

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class RankTier(
  val level: Int,
  val minDays: Int,
  val emoji: String
)

data class RankVisualSpec(
  val level: Int,
  val primaryArgb: Long,
  val secondaryArgb: Long,
  val glowArgb: Long,
  val frameStartArgb: Long,
  val frameEndArgb: Long,
  val darkBgStartArgb: Long,
  val darkBgEndArgb: Long,
  val lightBgStartArgb: Long,
  val lightBgEndArgb: Long,
  val lightTitleArgb: Long,
  val badgeCode: String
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

  fun visualSpec(level: Int): RankVisualSpec = when (level) {
    1 -> RankVisualSpec( // 1 Week • Bronze
      level = 1,
      primaryArgb = 0xFFD97706L,
      secondaryArgb = 0xFFF59E0BL,
      glowArgb = 0xFFFBBF24L,
      frameStartArgb = 0xFFCD7F32L,
      frameEndArgb = 0xFFFDE68AL,
      darkBgStartArgb = 0xFF2B1B0EL,
      darkBgEndArgb = 0xFF141118L,
      lightBgStartArgb = 0xFFFFF7EDL,
      lightBgEndArgb = 0xFFFEF3C7L,
      lightTitleArgb = 0xFF9A3412L,
      badgeCode = "I"
    )
    2 -> RankVisualSpec( // 1 Month • Silver
      level = 2,
      primaryArgb = 0xFF64748BL,
      secondaryArgb = 0xFFCBD5E1L,
      glowArgb = 0xFFE2E8F0L,
      frameStartArgb = 0xFF64748BL,
      frameEndArgb = 0xFFF8FAFC,
      darkBgStartArgb = 0xFF1E293BL,
      darkBgEndArgb = 0xFF0F172AL,
      lightBgStartArgb = 0xFFF8FAFC,
      lightBgEndArgb = 0xFFE2E8F0L,
      lightTitleArgb = 0xFF334155L,
      badgeCode = "II"
    )
    3 -> RankVisualSpec( // 2 Months • Imperial Gold
      level = 3,
      primaryArgb = 0xFFD97706L,
      secondaryArgb = 0xFFFACC15L,
      glowArgb = 0xFFFEF08AL,
      frameStartArgb = 0xFFB45309L,
      frameEndArgb = 0xFFFEF08AL,
      darkBgStartArgb = 0xFF2D2006L,
      darkBgEndArgb = 0xFF14110FL,
      lightBgStartArgb = 0xFFFFFBEBL,
      lightBgEndArgb = 0xFFFEF08AL,
      lightTitleArgb = 0xFF92400EL,
      badgeCode = "III"
    )
    4 -> RankVisualSpec( // 3 Months • Astral Diamond
      level = 4,
      primaryArgb = 0xFF0284C7L,
      secondaryArgb = 0xFF38BDF8L,
      glowArgb = 0xFF67E8F9L,
      frameStartArgb = 0xFF0284C7L,
      frameEndArgb = 0xFFA5F3FCL,
      darkBgStartArgb = 0xFF0C2438L,
      darkBgEndArgb = 0xFF0B1324L,
      lightBgStartArgb = 0xFFF0F9FFL,
      lightBgEndArgb = 0xFFCFFAFEL,
      lightTitleArgb = 0xFF075985L,
      badgeCode = "IV"
    )
    5 -> RankVisualSpec( // 6 Months • Royal Amethyst & Gold
      level = 5,
      primaryArgb = 0xFF9333EAL,
      secondaryArgb = 0xFFF472B6L,
      glowArgb = 0xFFFDE047L,
      frameStartArgb = 0xFF7E22CEL,
      frameEndArgb = 0xFFFDE047L,
      darkBgStartArgb = 0xFF28123EL,
      darkBgEndArgb = 0xFF130D24L,
      lightBgStartArgb = 0xFFFAF5FFL,
      lightBgEndArgb = 0xFFF3E8FFL,
      lightTitleArgb = 0xFF6B21A8L,
      badgeCode = "V"
    )
    6 -> RankVisualSpec( // 12 Months • Celestial Emerald-Gold
      level = 6,
      primaryArgb = 0xFF059669L,
      secondaryArgb = 0xFFFACC15L,
      glowArgb = 0xFF6EE7B7L,
      frameStartArgb = 0xFF059669L,
      frameEndArgb = 0xFFFEF08AL,
      darkBgStartArgb = 0xFF063327L,
      darkBgEndArgb = 0xFF0B191EL,
      lightBgStartArgb = 0xFFECFDF5L,
      lightBgEndArgb = 0xFFFEF9C3L,
      lightTitleArgb = 0xFF065F46L,
      badgeCode = "VI"
    )
    else -> RankVisualSpec( // Starter
      level = 0,
      primaryArgb = 0xFF10B981L,
      secondaryArgb = 0xFF34D399L,
      glowArgb = 0xFFA7F3D0L,
      frameStartArgb = 0xFF10B981L,
      frameEndArgb = 0xFF6EE7B7L,
      darkBgStartArgb = 0xFF0B241CL,
      darkBgEndArgb = 0xFF0F172AL,
      lightBgStartArgb = 0xFFECFDF5L,
      lightBgEndArgb = 0xFFD1FAE5L,
      lightTitleArgb = 0xFF065F46L,
      badgeCode = "★"
    )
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

    // Days 1..5 after a freeze shield or recovery protected a missed day:
    // UsageStats 6-day window still contains the single protected gap until recentHistoryStreak >= 6.
    // As long as every elapsed day since lastFreezeDate passed (safeRecent >= daysSinceProtected),
    // preserve and extend storedDays by delta so the streak never collapses on Day +2..+5!
    if (delta != null && delta in 1..6 && safeRecent >= delta && safeStored >= 1 && lastFreezeDate.isNotBlank()) {
      val daysFromProtectedToStored = daysBetweenDateKeys(lastFreezeDate, storedDate)
      val daysFromProtectedToToday = daysBetweenDateKeys(lastFreezeDate, today)
      if (daysFromProtectedToStored != null && daysFromProtectedToStored in 0..5 &&
        daysFromProtectedToToday != null && daysFromProtectedToToday in 1..6 &&
        safeRecent >= daysFromProtectedToToday
      ) {
        return StreakReconcileResult(streakDays = safeStored + delta, consumedFreeze = false)
      }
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

  /**
   * Computes a 0..100 Daily Focus Score from usage ratio, unlock discipline,
   * average session length, and active streak momentum.
   */
  fun computeFocusScore(
    elapsedSeconds: Long,
    targetSeconds: Long,
    unlockCount: Int,
    avgSessionMinutes: Int,
    streakDays: Int
  ): Int {
    if (targetSeconds <= 0L) return 100
    val ratio = (elapsedSeconds.coerceAtLeast(0L).toFloat() / targetSeconds.toFloat()).coerceAtLeast(0f)
    val usagePoints = when {
      ratio <= 0.5f -> 55f
      ratio <= 1.0f -> 55f - ((ratio - 0.5f) / 0.5f) * 25f
      ratio <= 1.5f -> 30f - ((ratio - 1.0f) / 0.5f) * 25f
      else -> 0f
    }
    val safeUnlocks = unlockCount.coerceAtLeast(0)
    val unlockPoints = when {
      safeUnlocks <= 15 -> 25f
      safeUnlocks <= 45 -> 25f - ((safeUnlocks - 15) / 30f) * 15f
      safeUnlocks <= 80 -> 10f - ((safeUnlocks - 45) / 35f) * 10f
      else -> 0f
    }
    val sessionPoints = when {
      avgSessionMinutes <= 0 -> 8f
      avgSessionMinutes <= 5 -> 10f
      avgSessionMinutes <= 15 -> 6f
      else -> 2f
    }
    val streakPoints = streakDays.coerceIn(0, 10).toFloat()
    return kotlin.math.round(usagePoints + unlockPoints + sessionPoints + streakPoints).toInt().coerceIn(0, 100)
  }

  data class StreakRecoveryStatus(
    val isActive: Boolean,
    val pendingStreakDays: Int,
    val canClaimNow: Boolean
  )

  fun evaluateStreakRecovery(
    pendingStreakDays: Int,
    recoveryDate: String,
    today: String,
    elapsedSeconds: Long,
    targetSeconds: Long,
    pomodoroCompletedToday: Int
  ): StreakRecoveryStatus {
    if (pendingStreakDays < 2 || recoveryDate.isBlank()) {
      return StreakRecoveryStatus(isActive = false, pendingStreakDays = 0, canClaimNow = false)
    }
    val delta = daysBetweenDateKeys(recoveryDate, today)
    if (delta != 0) {
      return StreakRecoveryStatus(isActive = false, pendingStreakDays = 0, canClaimNow = false)
    }
    val under75Pct = targetSeconds > 0L && elapsedSeconds <= (targetSeconds * 3L) / 4L
    val canClaim = under75Pct || pomodoroCompletedToday >= 2
    return StreakRecoveryStatus(
      isActive = true,
      pendingStreakDays = pendingStreakDays,
      canClaimNow = canClaim
    )
  }
}
