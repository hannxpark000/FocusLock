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

    assertEquals("FocusLock", AppStrings.forMode(1, enLocale).appName)
    assertEquals("FocusLock", AppStrings.forMode(2, trLocale).appName)

    // Top 10 global languages resolve natively both by explicit mode and system locale
    assertEquals("Inicio", AppStrings.forMode(3, enLocale).homeTitle)
    assertEquals("Inicio", AppStrings.forMode(0, Locale.forLanguageTag("es-ES")).homeTitle)
    assertEquals("首页", AppStrings.forMode(4, enLocale).homeTitle)
    assertEquals("होम", AppStrings.forMode(5, enLocale).homeTitle)
    assertEquals("الرئيسية", AppStrings.forMode(6, enLocale).homeTitle)
    assertEquals("Início", AppStrings.forMode(7, enLocale).homeTitle)
    assertEquals("Accueil", AppStrings.forMode(8, enLocale).homeTitle)
    assertEquals("Start", AppStrings.forMode(9, enLocale).homeTitle)
    assertEquals("Главная", AppStrings.forMode(10, enLocale).homeTitle)
    assertEquals("ホーム", AppStrings.forMode(11, enLocale).homeTitle)
    assertEquals("홈", AppStrings.forMode(12, enLocale).homeTitle)
    assertEquals(13, AppStrings.supportedLanguages.size)
  }
}
