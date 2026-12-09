package com.hann.autoultrasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackHelperTest {

  @Test
  fun buildGitHubIssueUrl_encodesBugAndFeatureProperly() {
    val bugUrl = FeedbackHelper.buildGitHubIssueUrl(
      type = FeedbackType.BUG,
      title = "Otomatik geçmedi",
      body = "Test body\nLine 2"
    )
    assertTrue(bugUrl.startsWith(FeedbackHelper.REPO_NEW_ISSUE_URL))
    assertTrue(bugUrl.contains("labels=bug"))
    assertTrue(bugUrl.contains("%5BBug%5D%20Otomatik"))

    val featUrl = FeedbackHelper.buildGitHubIssueUrl(
      type = FeedbackType.FEATURE,
      title = "Yeni özellik",
      body = "Detay"
    )
    assertTrue(featUrl.contains("labels=enhancement"))
    assertTrue(featUrl.contains("%5BFeature%5D%20Yeni"))
  }

  @Test
  fun buildEmailSubjectAndBody_formatsCleanly() {
    assertEquals(
      "[AutoUltraSaver Bug] Test başlık",
      FeedbackHelper.buildEmailSubject(FeedbackType.BUG, "  Test başlık  ")
    )
    assertEquals(
      "[AutoUltraSaver Feature] İstek",
      FeedbackHelper.buildEmailSubject(FeedbackType.FEATURE, "İstek")
    )
    assertEquals("Hello", FeedbackHelper.composeFullBody("  Hello ", null))
    assertEquals("Hello\n\nDiag", FeedbackHelper.composeFullBody("Hello", "Diag"))
  }
}
