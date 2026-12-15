package com.hann.autoultrasaver

enum class SamiraAccessory(
  val id: String,
  val unlockRankLevel: Int,
  val pawCost: Int = 0
) {
  COLLAR("collar", 0, 0),
  CAPE("cape", 3, 0),
  DIAMOND("diamond", 4, 0),
  CROWN("crown", 5, 0),
  SCARF("scarf", 0, 30),
  BOOK("book", 0, 35),
  SUNGLASSES("sunglasses", 0, 40);

  companion object {
    val defaultIds: Set<String> = entries.filter { it.pawCost == 0 }.map { it.id }.toSet()

    fun fromIds(ids: Set<String>): Set<SamiraAccessory> =
      entries.filter { it.id in ids }.toSet()

    fun toIds(accessories: Set<SamiraAccessory>): Set<String> =
      accessories.map { it.id }.toSet()
  }
}

object SamiraWardrobe {
  const val EXTRA_FREEZE_PAW_COST = 50

  fun isUnlocked(
    accessory: SamiraAccessory,
    rankLevel: Int,
    purchasedIds: Set<String> = emptySet()
  ): Boolean {
    if (accessory.pawCost > 0) {
      return accessory.id in purchasedIds
    }
    return rankLevel >= accessory.unlockRankLevel
  }

  fun unlockedAccessories(
    rankLevel: Int,
    purchasedIds: Set<String> = emptySet()
  ): Set<SamiraAccessory> =
    SamiraAccessory.entries.filter { isUnlocked(it, rankLevel, purchasedIds) }.toSet()

  fun resolveVisibleAccessories(
    rankLevel: Int,
    equippedIds: Set<String>?,
    previewMode: Boolean = false,
    purchasedIds: Set<String> = emptySet()
  ): Set<SamiraAccessory> {
    val base = if (equippedIds == null) {
      SamiraAccessory.entries.toSet()
    } else {
      SamiraAccessory.fromIds(equippedIds)
    }
    return base.filter { isUnlocked(it, rankLevel, purchasedIds) }.toSet()
  }
}

enum class DailyMicroQuestType(val rewardPaws: Int = 15) {
  UNDER_UNLOCKS(15),
  COMPLETE_POMODORO(15),
  UNDER_TARGET_BUDGET(15),
  MINDFUL_STEP_BACK(15)
}

data class DailyMicroQuestStatus(
  val type: DailyMicroQuestType,
  val isCompleted: Boolean,
  val progressCurrent: Int,
  val progressTarget: Int,
  val isFailed: Boolean = false,
  val requiresCheckpoint: Boolean = false
)

object SamiraQuestHelper {
  const val QUEST_CHECKPOINT_HOUR = 20

  fun questForDateKey(
    dateKey: String,
    mindfulPauseAvailable: Boolean = true
  ): DailyMicroQuestType {
    val hash = dateKey.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }
    val all = DailyMicroQuestType.entries
    val picked = all[hash % all.size]
    if (picked == DailyMicroQuestType.MINDFUL_STEP_BACK && !mindfulPauseAvailable) {
      return DailyMicroQuestType.COMPLETE_POMODORO
    }
    return picked
  }

  /**
   * Keeps today's assigned quest stable across mid-day setting toggles (e.g. turning Mindful Pause
   * on/off), while preventing a user from getting stuck on an uncompleted MINDFUL_STEP_BACK quest
   * if Mindful Pause is turned off before completion.
   */
  fun resolveStableQuestForDay(
    dateKey: String,
    persistedDateKey: String?,
    persistedTypeName: String?,
    mindfulPauseAvailable: Boolean,
    alreadyCompletedToday: Boolean
  ): DailyMicroQuestType {
    if (persistedDateKey == dateKey && !persistedTypeName.isNullOrBlank()) {
      val persisted = DailyMicroQuestType.entries.firstOrNull { it.name == persistedTypeName }
      if (persisted != null) {
        if (alreadyCompletedToday) return persisted
        if (persisted == DailyMicroQuestType.MINDFUL_STEP_BACK && !mindfulPauseAvailable) {
          return DailyMicroQuestType.COMPLETE_POMODORO
        }
        return persisted
      }
    }
    return questForDateKey(dateKey, mindfulPauseAvailable = mindfulPauseAvailable)
  }

  fun evaluateQuest(
    type: DailyMicroQuestType,
    unlockCountToday: Int,
    pomodoroCompletedToday: Int,
    elapsedSeconds: Long,
    targetMinutes: Int,
    mindfulStepBacksToday: Int,
    currentHour: Int = QUEST_CHECKPOINT_HOUR,
    hasUsageAccess: Boolean = true
  ): DailyMicroQuestStatus {
    return when (type) {
      DailyMicroQuestType.UNDER_UNLOCKS -> {
        val target = 35
        val count = unlockCountToday.coerceAtLeast(0)
        val failed = count > target
        DailyMicroQuestStatus(
          type = type,
          isCompleted = hasUsageAccess && !failed && currentHour >= QUEST_CHECKPOINT_HOUR,
          progressCurrent = count,
          progressTarget = target,
          isFailed = failed,
          requiresCheckpoint = true
        )
      }
      DailyMicroQuestType.COMPLETE_POMODORO -> {
        val done = pomodoroCompletedToday.coerceAtLeast(0)
        DailyMicroQuestStatus(
          type = type,
          isCompleted = done >= 1,
          progressCurrent = done.coerceAtMost(1),
          progressTarget = 1,
          isFailed = false,
          requiresCheckpoint = false
        )
      }
      DailyMicroQuestType.UNDER_TARGET_BUDGET -> {
        val budgetMin = ((targetMinutes * 85) / 100).coerceAtLeast(10)
        val elapsedMin = (elapsedSeconds / 60L).toInt().coerceAtLeast(0)
        val failed = elapsedMin > budgetMin
        DailyMicroQuestStatus(
          type = type,
          isCompleted = hasUsageAccess && !failed && currentHour >= QUEST_CHECKPOINT_HOUR,
          progressCurrent = elapsedMin,
          progressTarget = budgetMin,
          isFailed = failed,
          requiresCheckpoint = true
        )
      }
      DailyMicroQuestType.MINDFUL_STEP_BACK -> {
        val done = mindfulStepBacksToday.coerceAtLeast(0)
        DailyMicroQuestStatus(
          type = type,
          isCompleted = done >= 1,
          progressCurrent = done.coerceAtMost(1),
          progressTarget = 1,
          isFailed = false,
          requiresCheckpoint = false
        )
      }
    }
  }
}
