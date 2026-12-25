package com.example

import com.example.update.AppUpdateManager
import com.example.update.CheckUpdateResult
import com.example.update.ReleaseInfo
import com.example.update.UpdateVersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateUnitTest {

    @Test
    fun placeholderRepo_isNotConfigured() {
        assertFalse(UpdateVersionComparator.isRepoConfigured("KULLANICI_ADI/DialIn"))
        assertFalse(UpdateVersionComparator.isRepoConfigured("YOUR_GITHUB/DialIn"))
        assertFalse(UpdateVersionComparator.isRepoConfigured("invalid-slug"))
        assertFalse(UpdateVersionComparator.isRepoConfigured(""))
        assertTrue(UpdateVersionComparator.isRepoConfigured("ridvankuntug/DialIn"))
    }

    @Test
    fun semanticVersionComparison_detectsNewerReleases() {
        assertTrue(UpdateVersionComparator.isRemoteNewer("v7.10", "7.9"))
        assertTrue(UpdateVersionComparator.isRemoteNewer("v8.0", "7.9"))
        assertTrue(UpdateVersionComparator.isRemoteNewer("7.9.1", "7.9"))
        assertFalse(UpdateVersionComparator.isRemoteNewer("v7.8", "7.9"))
        assertFalse(UpdateVersionComparator.isRemoteNewer("v7.9", "7.9"))
    }

    @Test
    fun legacyCiBuildSuffix_doesNotTriggerFalseUpdateForSameVersion() {
        assertFalse(UpdateVersionComparator.isRemoteNewer("v7.9-b5", "7.9"))
        assertTrue(UpdateVersionComparator.isRemoteNewer("v7.10-b1", "7.9"))
        assertEquals("v7.9", UpdateVersionComparator.formatCurrentVersionLabel("7.9"))
    }

    @Test
    fun latestReleasesWebUrl_formatsCleanly() {
        assertEquals(
            "https://github.com/ridvankuntug/DialIn/releases/latest",
            AppUpdateManager.buildLatestReleasesWebUrl(" ridvankuntug/DialIn/ ")
        )
    }

    @Test
    fun parseReleaseResponse_prefersDirectReleaseApkUrlOverReleasePage() {
        val rawJson = """
            {
              "tag_name": "v23.0",
              "name": "DialIn v23.0",
              "html_url": "https://github.com/ridvankuntug/DialIn/releases/tag/v23.0",
              "body": "Keyboard fix",
              "assets": [
                {
                  "name": "DialIn-v23.0-debug.apk",
                  "size": 10000000,
                  "browser_download_url": "https://github.com/ridvankuntug/DialIn/releases/download/v23.0/DialIn-v23.0-debug.apk"
                },
                {
                  "name": "DialIn-v23.0-release.apk",
                  "size": 12000000,
                  "browser_download_url": "https://github.com/ridvankuntug/DialIn/releases/download/v23.0/DialIn-v23.0-release.apk"
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateManager.parseReleaseResponse(
            context = null,
            bodyText = rawJson,
            repoSlug = "ridvankuntug/DialIn",
            localVersionName = "22.0"
        )
        assertTrue(result is CheckUpdateResult.UpdateAvailable)
        val release = (result as CheckUpdateResult.UpdateAvailable).release
        assertEquals("DialIn-v23.0-release.apk", release.apkFileName)
        assertTrue(release.hasDirectApkDownload())
        assertEquals(
            "https://github.com/ridvankuntug/DialIn/releases/download/v23.0/DialIn-v23.0-release.apk",
            release.preferredDownloadUrl()
        )

        val fallbackOnly = ReleaseInfo(
            tagName = "v23.0",
            releaseName = "DialIn v23.0",
            releaseNotes = "",
            releaseUrl = "https://github.com/ridvankuntug/DialIn/releases/tag/v23.0"
        )
        assertFalse(fallbackOnly.hasDirectApkDownload())
        assertEquals(fallbackOnly.releaseUrl, fallbackOnly.preferredDownloadUrl())
    }
}
