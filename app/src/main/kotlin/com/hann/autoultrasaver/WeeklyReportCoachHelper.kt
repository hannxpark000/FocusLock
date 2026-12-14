package com.hann.autoultrasaver

import kotlin.math.roundToInt

data class WeeklyReportSummary(
  val totalWeeklySeconds: Long,
  val dailyAvgMinutes: Int,
  val savedVsLastWeekSeconds: Long?, // positive = saved time (used less than last week)
  val weekDeltaPct: Int?,
  val topApp: AppUsageItem?,
  val avgFocusScore: Int,
  val daysUnderTarget: Int,
  val activeDaysCount: Int
)

enum class CoachDirection {
  TIGHTEN,
  REALISTIC_STEP
}

data class SmartTargetSuggestion(
  val suggestedMinutes: Int,
  val currentMinutes: Int,
  val avgDailyMinutes: Int,
  val direction: CoachDirection
)

object WeeklyReportCoachHelper {

  fun computeWeeklyReport(
    weeklyHistory: List<DailyUsageEntry>,
    targetMinutes: Int,
    topApp: AppUsageItem?,
    streakDays: Int,
    weekOverWeekDeltaPct: Int?
  ): WeeklyReportSummary {
    val last7 = weeklyHistory.takeLast(7)
    val totalSec = last7.sumOf { it.seconds.coerceAtLeast(0L) }
    val activeDays = last7.count { it.seconds > 0L }.coerceAtLeast(1)
    val dailyAvgMin = ((totalSec / activeDays.toFloat()) / 60f).roundToInt()
    val targetSec = (targetMinutes.coerceAtLeast(1) * 60L)
    val daysUnder = last7.count { it.seconds <= targetSec }

    val avgScore = if (last7.isEmpty()) {
      0
    } else {
      val scores = last7.map { entry ->
        StreakRankHelper.computeFocusScore(
          elapsedSeconds = entry.seconds,
          targetSeconds = targetSec,
          unlockCount = 20,
          avgSessionMinutes = 8,
          streakDays = streakDays
        )
      }
      scores.average().roundToInt().coerceIn(0, 100)
    }

    // If weekOverWeekDeltaPct is -15, this week is 15% less than last week -> saved = lastWeek - thisWeek
    val savedSec = weekOverWeekDeltaPct?.let { delta ->
      if (delta <= -100) null
      else {
        val factor = 1.0 + (delta / 100.0)
        if (factor <= 0.05) null
        else {
          val prevWeekSec = (totalSec / factor).roundToInt().toLong()
          prevWeekSec - totalSec
        }
      }
    }

    return WeeklyReportSummary(
      totalWeeklySeconds = totalSec,
      dailyAvgMinutes = dailyAvgMin,
      savedVsLastWeekSeconds = savedSec,
      weekDeltaPct = weekOverWeekDeltaPct,
      topApp = topApp,
      avgFocusScore = avgScore,
      daysUnderTarget = daysUnder,
      activeDaysCount = last7.size
    )
  }

  fun computeSmartTargetSuggestion(
    weeklyHistory: List<DailyUsageEntry>,
    currentTargetMinutes: Int
  ): SmartTargetSuggestion? {
    val nonZero = weeklyHistory.takeLast(7).filter { it.seconds > 0L }
    if (nonZero.size < 3) return null

    val avgMin = (nonZero.map { it.seconds / 60.0 }.average()).roundToInt()
    val safeCurrent = currentTargetMinutes.coerceIn(10, 360)

    // Case 1: User consistently beats current target by >= 12 min -> suggest a healthier tighter goal
    if (avgMin <= safeCurrent - 12 && safeCurrent > 15) {
      val raw = ((avgMin + safeCurrent) / 2.0)
      val rounded = ((raw / 5.0).roundToInt() * 5).coerceIn(15, safeCurrent - 5)
      if (rounded < safeCurrent) {
        return SmartTargetSuggestion(
          suggestedMinutes = rounded,
          currentMinutes = safeCurrent,
          avgDailyMinutes = avgMin,
          direction = CoachDirection.TIGHTEN
        )
      }
    }

    // Case 2: User is way above target (>= +30 min) -> suggest a realistic intermediate stepping stone
    if (avgMin >= safeCurrent + 30 && safeCurrent < 300) {
      val step = (avgMin - 15).coerceAtLeast(safeCurrent + 10)
      val rounded = ((step / 5.0).roundToInt() * 5).coerceIn(safeCurrent + 5, 300)
      if (rounded > safeCurrent) {
        return SmartTargetSuggestion(
          suggestedMinutes = rounded,
          currentMinutes = safeCurrent,
          avgDailyMinutes = avgMin,
          direction = CoachDirection.REALISTIC_STEP
        )
      }
    }

    return null
  }

  data class ReclaimedTimePiggyBank(
    val totalReclaimedMinutes: Int,
    val pagesEquivalent: Int,
    val walksEquivalent: Int,
    val pomodorosEquivalent: Int
  )

  fun computeReclaimedTimePiggyBank(
    weeklyHistory: List<DailyUsageEntry>,
    targetMinutes: Int,
    storedBonusReclaimedMinutes: Int = 0
  ): ReclaimedTimePiggyBank {
    val targetSec = targetMinutes.coerceAtLeast(1) * 60L
    val savedFromHistoryMin = weeklyHistory.takeLast(7)
      .filter { it.seconds in 1L until targetSec }
      .sumOf { ((targetSec - it.seconds) / 60L).toInt() }
    val totalMin = (savedFromHistoryMin + storedBonusReclaimedMinutes.coerceAtLeast(0)).coerceAtLeast(0)
    return ReclaimedTimePiggyBank(
      totalReclaimedMinutes = totalMin,
      pagesEquivalent = totalMin / 2,
      walksEquivalent = totalMin / 20,
      pomodorosEquivalent = totalMin / 25
    )
  }
}
