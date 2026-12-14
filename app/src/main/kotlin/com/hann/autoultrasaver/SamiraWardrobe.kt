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
  val progressTarget: Int
)

object SamiraQuestHelper {
  fun questForDateKey(dateKey: String): DailyMicroQuestType {
    val hash = dateKey.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }
    val all = DailyMicroQuestType.entries
    return all[hash % all.size]
  }

  fun evaluateQuest(
    type: DailyMicroQuestType,
    unlockCountToday: Int,
    pomodoroCompletedToday: Int,
    elapsedSeconds: Long,
    targetMinutes: Int,
    mindfulStepBacksToday: Int
  ): DailyMicroQuestStatus {
    return when (type) {
      DailyMicroQuestType.UNDER_UNLOCKS -> {
        val target = 35
        DailyMicroQuestStatus(
          type = type,
          isCompleted = unlockCountToday in 1..target,
          progressCurrent = unlockCountToday.coerceAtLeast(0),
          progressTarget = target
        )
      }
      DailyMicroQuestType.COMPLETE_POMODORO -> {
        val done = pomodoroCompletedToday.coerceAtLeast(0)
        DailyMicroQuestStatus(
          type = type,
          isCompleted = done >= 1,
          progressCurrent = done.coerceAtMost(1),
          progressTarget = 1
        )
      }
      DailyMicroQuestType.UNDER_TARGET_BUDGET -> {
        val budgetMin = ((targetMinutes * 85) / 100).coerceAtLeast(10)
        val elapsedMin = (elapsedSeconds / 60L).toInt().coerceAtLeast(0)
        DailyMicroQuestStatus(
          type = type,
          isCompleted = elapsedMin in 1..budgetMin,
          progressCurrent = elapsedMin,
          progressTarget = budgetMin
        )
      }
      DailyMicroQuestType.MINDFUL_STEP_BACK -> {
        val done = mindfulStepBacksToday.coerceAtLeast(0)
        DailyMicroQuestStatus(
          type = type,
          isCompleted = done >= 1,
          progressCurrent = done.coerceAtMost(1),
          progressTarget = 1
        )
      }
    }
  }
}
