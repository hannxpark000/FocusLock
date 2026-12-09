package com.hann.autoultrasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

  @Test
  fun isNewerVersion_comparesSemverProperly() {
    assertTrue(UpdateChecker.isNewerVersion("v2.1", "2.0"))
    assertTrue(UpdateChecker.isNewerVersion("v2.1.1", "2.1"))
    assertTrue(UpdateChecker.isNewerVersion("3.0", "2.9.9"))
    assertFalse(UpdateChecker.isNewerVersion("v2.1", "2.1"))
    assertFalse(UpdateChecker.isNewerVersion("v2.0", "2.1"))
  }

  @Test
  fun parseLatestRelease_returnsInfoWhenNewerApkExists() {
    val json = """
      {
        "tag_name": "v2.2",
        "draft": false,
        "prerelease": false,
        "html_url": "https://github.com/hannxpark000/AutoUltraSaver/releases/tag/v2.2",
        "body": "Bug fixes and improvements",
        "assets": [
          {
            "name": "app-release.apk",
            "browser_download_url": "https://github.com/hannxpark000/AutoUltraSaver/releases/download/v2.2/app-release.apk"
          }
        ]
      }
    """.trimIndent()

    val info = UpdateChecker.parseLatestRelease(json, "2.1")
    assertNotNull(info)
    assertEquals("2.2", info?.versionName)
    assertEquals(
      "https://github.com/hannxpark000/AutoUltraSaver/releases/download/v2.2/app-release.apk",
      info?.apkDownloadUrl
    )
    assertNull(UpdateChecker.parseLatestRelease(json, "2.2"))
  }
}
