package com.hann.autoultrasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OemBatterySaverTest {

  @Test
  fun detectOemFamily_identifiesMajorBrands() {
    assertEquals(OemFamily.XIAOMI, OemBatterySaver.detectOemFamily("Xiaomi", "POCO"))
    assertEquals(OemFamily.XIAOMI, OemBatterySaver.detectOemFamily("Redmi", "Redmi"))
    assertEquals(OemFamily.SAMSUNG, OemBatterySaver.detectOemFamily("samsung", "samsung"))
    assertEquals(OemFamily.OPLUS, OemBatterySaver.detectOemFamily("OnePlus", "OnePlus"))
    assertEquals(OemFamily.OPLUS, OemBatterySaver.detectOemFamily("OPPO", "realme"))
    assertEquals(OemFamily.HUAWEI_HONOR, OemBatterySaver.detectOemFamily("HUAWEI", "HONOR"))
    assertEquals(OemFamily.PIXEL_AOSP, OemBatterySaver.detectOemFamily("Google", "google"))
    assertEquals(OemFamily.PIXEL_AOSP, OemBatterySaver.detectOemFamily("motorola", "motorola"))
  }

  @Test
  fun accessibilityPackagesAndKeywords_arePopulatedForEveryOem() {
    for (family in OemFamily.entries) {
      val packages = OemBatterySaver.supportedAccessibilityPackages(family)
      val keywords = OemBatterySaver.ultraSwitchKeywords(family)
      assertTrue("Packages empty for $family", packages.isNotEmpty())
      assertTrue("android.settings missing for $family", packages.contains("com.android.settings"))
      assertTrue("Keywords empty for $family", keywords.isNotEmpty())
    }
  }
}
