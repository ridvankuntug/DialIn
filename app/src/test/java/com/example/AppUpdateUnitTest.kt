package com.example

import com.example.update.AppUpdateManager
import com.example.update.UpdateVersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
        assertTrue(UpdateVersionComparator.isRemoteNewer("v6.1", "6.0", 0))
        assertTrue(UpdateVersionComparator.isRemoteNewer("v7.0-b1", "6.0", 12))
        assertTrue(UpdateVersionComparator.isRemoteNewer("6.0.1", "6.0", 0))
        assertFalse(UpdateVersionComparator.isRemoteNewer("v5.9", "6.0", 0))
        assertFalse(UpdateVersionComparator.isRemoteNewer("v6.0", "6.0", 0))
    }

    @Test
    fun ciBuildNumberComparison_preventsInfiniteLoopOnSameVersion() {
        assertTrue(UpdateVersionComparator.isRemoteNewer("v6.0-b1", "6.0", 0))
        assertFalse(UpdateVersionComparator.isRemoteNewer("v6.0-b1", "6.0", 1))
        assertTrue(UpdateVersionComparator.isRemoteNewer("v6.0-b2", "6.0", 1))
        assertFalse(UpdateVersionComparator.isRemoteNewer("v6.0-b2", "6.0", 3))
    }

    @Test
    fun latestReleasesWebUrl_formatsCleanly() {
        assertEquals(
            "https://github.com/ridvankuntug/DialIn/releases/latest",
            AppUpdateManager.buildLatestReleasesWebUrl(" ridvankuntug/DialIn/ ")
        )
    }
}
