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

  @Test
  fun turkishLocale_uppercaseIdsAndKeywordsStillMatchCorrectly() {
    val prev = java.util.Locale.getDefault()
    try {
      java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"))
      assertEquals(OemFamily.XIAOMI, OemBatterySaver.detectOemFamily("XIAOMI", "REDMI"))
      assertEquals(OemFamily.HUAWEI_HONOR, OemBatterySaver.detectOemFamily("HUAWEI", "HONOR"))
      assertEquals("maximum", OemBatterySaver.normalizeKeywordText("MAXIMUM"))
      assertEquals("maksimum", OemBatterySaver.normalizeKeywordText("MAKSİMUM"))
      assertEquals("limit apps", OemBatterySaver.normalizeKeywordText("LIMIT APPS"))
    } finally {
      java.util.Locale.setDefault(prev)
    }
  }

  @Test
  fun accessibilityPathHint_returnsNonBlankLocalizedPathForAllOems() {
    for (family in OemFamily.entries) {
      val tr = OemBatterySaver.accessibilityPathHint(family, english = false)
      val en = OemBatterySaver.accessibilityPathHint(family, english = true)
      assertTrue("TR hint empty for $family", tr.contains("FocusLock"))
      assertTrue("EN hint empty for $family", en.contains("FocusLock"))
    }
  }

  @Test
  fun batteryOptimizationHint_returnsNonBlankLocalizedGuidanceForAllOems() {
    for (family in OemFamily.entries) {
      val tr = OemBatterySaver.batteryOptimizationHint(family, english = false)
      val en = OemBatterySaver.batteryOptimizationHint(family, english = true)
      assertTrue("TR battery hint blank for $family", tr.isNotBlank())
      assertTrue("EN battery hint blank for $family", en.isNotBlank())
    }
  }
}
