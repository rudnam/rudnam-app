package com.rudnam.app.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseVersionParserTest {

    @Test
    fun `parses newer android-N release with apk asset`() {
        val json = """
            {
              "tag_name": "android-5",
              "name": "Android 1.2.0",
              "html_url": "https://github.com/rudnam/rudnam-app/releases/tag/android-5",
              "assets": [
                {
                  "name": "rudnam-1.2.0.aab",
                  "browser_download_url": "https://github.com/rudnam/rudnam-app/releases/download/android-5/rudnam-1.2.0.aab"
                },
                {
                  "name": "rudnam-1.2.0.apk",
                  "browser_download_url": "https://github.com/rudnam/rudnam-app/releases/download/android-5/rudnam-1.2.0.apk"
                }
              ]
            }
        """.trimIndent()

        val result = ReleaseVersionParser.parseLatestReleaseJson(json, currentVersionCode = 4)
        assertNotNull(result)
        assertEquals(5, result?.versionCode)
        assertEquals("1.2.0", result?.versionName)
        assertEquals(
            "https://github.com/rudnam/rudnam-app/releases/download/android-5/rudnam-1.2.0.apk",
            result?.downloadUrl
        )
    }

    @Test
    fun `returns null when version is same or older`() {
        val json = """{"tag_name": "android-4", "name": "Android 1.1.0"}"""
        assertNull(ReleaseVersionParser.parseLatestReleaseJson(json, currentVersionCode = 4))
        assertNull(ReleaseVersionParser.parseLatestReleaseJson(json, currentVersionCode = 5))
    }

    @Test
    fun `returns null for non-android tags`() {
        val json = """{"tag_name": "v1.2.0", "name": "1.2.0"}"""
        assertNull(ReleaseVersionParser.parseLatestReleaseJson(json, currentVersionCode = 1))
    }

    @Test
    fun `falls back to html_url when no apk asset exists`() {
        val json = """
            {
              "tag_name": "android-6",
              "name": "Android 1.3.0",
              "html_url": "https://github.com/rudnam/rudnam-app/releases/tag/android-6",
              "assets": []
            }
        """.trimIndent()

        val result = ReleaseVersionParser.parseLatestReleaseJson(json, currentVersionCode = 4)
        assertEquals(
            "https://github.com/rudnam/rudnam-app/releases/tag/android-6",
            result?.downloadUrl
        )
    }
}
