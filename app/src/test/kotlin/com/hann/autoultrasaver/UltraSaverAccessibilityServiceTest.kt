package com.hann.autoultrasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UltraSaverAccessibilityServiceTest {

  private val pkg = "com.hann.autoultrasaver"
  private val comp = "com.hann.autoultrasaver/com.hann.autoultrasaver.UltraSaverAccessibilityService"

  @Test
  fun planAccessibilityServicesUpdate_emptyCurrent_addsComponentCleanly() {
    val plan = UltraSaverAccessibilityService.planAccessibilityServicesUpdate("", comp, pkg)
    assertFalse(plan.alreadyListed)
    assertEquals("", plan.withoutUs)
    assertEquals(comp, plan.restored)
  }

  @Test
  fun planAccessibilityServicesUpdate_otherServicePresent_preservesOtherService() {
    val other = "com.google.android.marvin.talkback/.TalkBackService"
    val plan = UltraSaverAccessibilityService.planAccessibilityServicesUpdate(other, comp, pkg)
    assertFalse(plan.alreadyListed)
    assertEquals(other, plan.withoutUs)
    assertEquals("$other:$comp", plan.restored)
  }

  @Test
  fun planAccessibilityServicesUpdate_alreadyListedWithOthers_detectsAndPreservesOthersOnCycle() {
    val other1 = "com.samsung.accessibility/.assistantmenu.serviceframework.AssistantMenuService"
    val other2 = "com.google.android.marvin.talkback/.TalkBackService"
    val current = "$other1:$comp:$other2"
    val plan = UltraSaverAccessibilityService.planAccessibilityServicesUpdate(current, comp, pkg)
    assertTrue(plan.alreadyListed)
    assertEquals("$other1:$other2", plan.withoutUs)
    assertEquals("$other1:$other2:$comp", plan.restored)
  }

  @Test
  fun planAccessibilityServicesUpdate_shortComponentFormat_stillDetected() {
    val shortComp = "com.hann.autoultrasaver/.UltraSaverAccessibilityService"
    val plan = UltraSaverAccessibilityService.planAccessibilityServicesUpdate(shortComp, comp, pkg)
    assertTrue(plan.alreadyListed)
    assertEquals("", plan.withoutUs)
    assertEquals(comp, plan.restored)
  }

  @Test
  fun planAccessibilityServicesUpdate_similarPackagePrefix_notTreatedAsUs() {
    val other = "com.hann.autoultrasaver.pro/.OtherAccessibilityService"
    val plan = UltraSaverAccessibilityService.planAccessibilityServicesUpdate(other, comp, pkg)
    assertFalse(plan.alreadyListed)
    assertEquals(other, plan.withoutUs)
    assertEquals("$other:$comp", plan.restored)
  }
}
