package com.hann.autoultrasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppStringsTest {

  @Test
  fun languageMode_resolvesSystemAndExplicitLanguages() {
    val trLocale = Locale.forLanguageTag("tr-TR")
    val enLocale = Locale.forLanguageTag("en-US")
    val deLocale = Locale.forLanguageTag("de-DE")

    // System mode (0): Turkish for tr, English for others
    assertFalse(AppStrings.isEnglish(0, trLocale))
    assertTrue(AppStrings.isEnglish(0, enLocale))
    assertTrue(AppStrings.isEnglish(0, deLocale))

    // Explicit Turkish (1) and English (2)
    assertFalse(AppStrings.isEnglish(1, enLocale))
    assertTrue(AppStrings.isEnglish(2, trLocale))

    assertEquals("Oto Ultra Tasarruf", AppStrings.forMode(1, enLocale).appName)
    assertEquals("AutoUltraSaver", AppStrings.forMode(2, trLocale).appName)
  }
}
