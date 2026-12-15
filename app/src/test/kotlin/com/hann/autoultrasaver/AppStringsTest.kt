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

    // Verify localeTag matches each supported language for localized date formatting
    assertEquals("tr", AppStrings.forMode(1, enLocale).localeTag)
    assertEquals("en", AppStrings.forMode(2, trLocale).localeTag)
    assertEquals("es", AppStrings.forMode(3, enLocale).localeTag)
    assertEquals("zh", AppStrings.forMode(4, enLocale).localeTag)
    assertEquals("hi", AppStrings.forMode(5, enLocale).localeTag)
    assertEquals("ar", AppStrings.forMode(6, enLocale).localeTag)
    assertEquals("pt", AppStrings.forMode(7, enLocale).localeTag)
    assertEquals("fr", AppStrings.forMode(8, enLocale).localeTag)
    assertEquals("de", AppStrings.forMode(9, enLocale).localeTag)
    assertEquals("ru", AppStrings.forMode(10, enLocale).localeTag)
    assertEquals("ja", AppStrings.forMode(11, enLocale).localeTag)
    assertEquals("ko", AppStrings.forMode(12, enLocale).localeTag)
  }

  @Test
  fun timeFormatStringsProduceConsistentAsciiClockLabelsAcrossLocales() {
    val prev = Locale.getDefault()
    try {
      Locale.setDefault(Locale.forLanguageTag("ar-EG"))
      for (s in listOf(TrStrings, EnStrings)) {
        assertTrue(s.autoReturnSubFmt(0).contains("00:00"))
        assertTrue(s.activeWindowSubFmt(8, 23).contains("08:00–23:00"))
        assertTrue(s.blockScheduleFmt(8, 23).contains("08:00–23:00"))
        assertTrue(s.nightIdleSubFmt(23, 20).contains("23:00"))
        assertTrue(s.eveningSummarySubFmt(21).contains("21:30"))
        assertTrue(s.breakWindowSubFmt(12, 13).contains("12:00–13:00"))
        assertTrue(s.blockBreakFmt(12, 13).contains("12:00–13:00"))
      }
      // All 12 explicit languages have non-blank localized Rank & Stats labels
      for (mode in 1..12) {
        val s = AppStrings.forMode(mode)
        assertTrue("rankDialogTitle blank for mode $mode", s.rankDialogTitle.isNotBlank())
        assertTrue("statsCardTitle blank for mode $mode", s.statsCardTitle.isNotBlank())
        assertTrue("catTapQuotes empty for mode $mode", s.catTapQuotes.isNotEmpty())
        assertTrue("focusLockStrict blank for mode $mode", s.focusLockStrict.isNotBlank())
        assertTrue("tempThreshTitleFmt missing degree for mode $mode", s.tempThreshTitleFmt(40).contains("40"))
        assertTrue("rankUpNotifTitle blank for mode $mode", s.rankUpNotifTitle.isNotBlank())
        assertTrue("monthlyTrendLabel blank for mode $mode", s.monthlyTrendLabel.isNotBlank())
        assertTrue("onboardingLangBtn blank for mode $mode", s.onboardingLangBtn.isNotBlank())
        assertTrue("shareCardBtn blank for mode $mode", s.shareCardBtn.isNotBlank())
        assertTrue("widgetPomodoroStartBtn blank for mode $mode", s.widgetPomodoroStartBtn.isNotBlank())
        assertTrue("quickTargetLabel blank for mode $mode", s.quickTargetLabel.isNotBlank())
        assertTrue("catPaceLessFmt missing pct for mode $mode", s.catPaceLessFmt(20).contains("20"))
        assertTrue("oemDiagTitle blank for mode $mode", s.oemDiagTitle.isNotBlank())
        assertTrue("focusLockBiometric blank for mode $mode", s.focusLockBiometric.isNotBlank())
        assertTrue("morningSummaryTitle blank for mode $mode", s.morningSummaryTitle.isNotBlank())
        assertTrue("whatsNew 2.20 missing for mode $mode", s.whatsNewBodyForVersion("2.20").isNotBlank())
        assertTrue("sessionLimitTitleFmt missing min for mode $mode", s.sessionLimitTitleFmt(30).contains("30"))
        assertTrue("countdownReasonSessionLimitFmt missing min for mode $mode", s.countdownReasonSessionLimitFmt(30).contains("30"))
        assertTrue("focusScoreLabel blank for mode $mode", s.focusScoreLabel.isNotBlank())
        assertTrue("heroStyleSegmented blank for mode $mode", s.heroStyleSegmented.isNotBlank())
        assertTrue("cardStyleGlass blank for mode $mode", s.cardStyleGlass.isNotBlank())
        assertTrue("batteryAutoCardTitle blank for mode $mode", s.batteryAutoCardTitle.isNotBlank())
        assertTrue("condPauseCardTitle blank for mode $mode", s.condPauseCardTitle.isNotBlank())
        assertTrue("condProtectionCardTitle blank for mode $mode", s.condProtectionCardTitle.isNotBlank())
        assertTrue("scheduleResetTitle blank for mode $mode", s.scheduleResetTitle.isNotBlank())
        assertTrue("appearanceTitle blank for mode $mode", s.appearanceTitle.isNotBlank())
        assertTrue("settingsBackupCardTitle blank for mode $mode", s.settingsBackupCardTitle.isNotBlank())
        assertTrue("settingsHelpCardTitle blank for mode $mode", s.settingsHelpCardTitle.isNotBlank())
        assertTrue("conditionsTitle blank for mode $mode", s.conditionsTitle.isNotBlank())
        assertTrue("conditionsSubtitle blank for mode $mode", s.conditionsSubtitle.isNotBlank())
        assertTrue("scheduleTitle blank for mode $mode", s.scheduleTitle.isNotBlank())
        assertTrue("scheduleSubtitle blank for mode $mode", s.scheduleSubtitle.isNotBlank())
        assertTrue("settingsTitle blank for mode $mode", s.settingsTitle.isNotBlank())
        assertTrue("settingsSubtitle blank for mode $mode", s.settingsSubtitle.isNotBlank())
        assertTrue("searchNoResults blank for mode $mode", s.searchNoResults.isNotBlank())
        assertTrue("homeTitle too long for 360dp nav in mode $mode: ${s.homeTitle}", s.homeTitle.length <= 16)
        assertTrue("conditionsTitle too long for 360dp nav in mode $mode: ${s.conditionsTitle}", s.conditionsTitle.length <= 16)
        assertTrue("scheduleTitle too long for 360dp nav in mode $mode: ${s.scheduleTitle}", s.scheduleTitle.length <= 16)
        assertTrue("settingsTitle too long for 360dp nav in mode $mode: ${s.settingsTitle}", s.settingsTitle.length <= 16)
        if (mode != 2) {
          assertTrue("monthlyTrendLabel not translated for mode $mode", s.monthlyTrendLabel != EnStrings.monthlyTrendLabel)
          assertTrue("focusScoreLabel not translated for mode $mode", s.focusScoreLabel != EnStrings.focusScoreLabel)
          assertTrue("heroStyleSegmented not translated for mode $mode", s.heroStyleSegmented != EnStrings.heroStyleSegmented)
          assertTrue("cardStyleGlass not translated for mode $mode", s.cardStyleGlass != EnStrings.cardStyleGlass)
          assertTrue("scheduleTitle not translated for mode $mode", s.scheduleTitle != EnStrings.scheduleTitle)
          assertTrue("conditionsTitle not translated for mode $mode", s.conditionsTitle != EnStrings.conditionsTitle)
          assertTrue("searchNoResults not translated for mode $mode", s.searchNoResults != EnStrings.searchNoResults)
        }
      }
      assertTrue("TrStrings.guide1Body should mention Zamanlama", TrStrings.guide1Body.contains(TrStrings.scheduleTitle))
      assertTrue("EnStrings.guide1Body should mention Schedule", EnStrings.guide1Body.contains(EnStrings.scheduleTitle))
    } finally {
      Locale.setDefault(prev)
    }
  }
}
