package com.hann.autoultrasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WidgetStyleHelperTest {

  @Test
  fun themeSpec_resolvesAllThreeThemesDistinctly() {
    val emerald = WidgetStyleHelper.themeSpec(0)
    val amoled = WidgetStyleHelper.themeSpec(1)
    val glass = WidgetStyleHelper.themeSpec(2)

    assertEquals(R.drawable.widget_bg, emerald.bgRes)
    assertEquals(R.drawable.widget_pill_emerald, emerald.pillRes)

    assertEquals(R.drawable.widget_bg_amoled, amoled.bgRes)
    assertEquals(R.drawable.widget_pill_amoled, amoled.pillRes)

    assertEquals(R.drawable.widget_bg_glass, glass.bgRes)
    assertEquals(R.drawable.widget_pill_glass, glass.pillRes)

    assertNotEquals(emerald.bgRes, amoled.bgRes)
    assertNotEquals(amoled.bgRes, glass.bgRes)
    assertNotEquals(emerald.bgRes, glass.bgRes)

    // Unknown theme index falls back to Emerald
    assertEquals(emerald, WidgetStyleHelper.themeSpec(99))
  }

  @Test
  fun badgeSpec_prioritizesStatesCorrectly() {
    val frozen = WidgetStyleHelper.badgeSpec(isVacation = true, triggeredToday = true, isSnoozed = true, autoEnabled = true)
    assertEquals(R.drawable.widget_badge_frozen, frozen.bgRes)

    val done = WidgetStyleHelper.badgeSpec(isVacation = false, triggeredToday = true, isSnoozed = true, autoEnabled = true)
    assertEquals(R.drawable.widget_badge_done, done.bgRes)

    val snoozed = WidgetStyleHelper.badgeSpec(isVacation = false, triggeredToday = false, isSnoozed = true, autoEnabled = true)
    assertEquals(R.drawable.widget_badge_snoozed, snoozed.bgRes)

    val active = WidgetStyleHelper.badgeSpec(isVacation = false, triggeredToday = false, isSnoozed = false, autoEnabled = true)
    assertEquals(R.drawable.widget_badge_active, active.bgRes)

    val waiting = WidgetStyleHelper.badgeSpec(isVacation = false, triggeredToday = false, isSnoozed = false, autoEnabled = false)
    assertEquals(R.drawable.widget_badge_waiting, waiting.bgRes)
  }
}
