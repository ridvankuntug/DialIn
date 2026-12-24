package com.example

import com.example.data.model.AdminAccess
import com.example.data.model.AdminHouseholdSummary
import com.example.data.model.AdminMetricsCalculator
import com.example.data.model.AdminSnapshot
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewStation
import com.example.data.model.Household
import com.example.data.model.HouseholdDevice
import com.example.data.model.InviteCodeInfo
import com.example.data.model.PhotoRelayDoc
import com.example.data.model.PhotoRequestDoc
import com.example.data.model.PhotoRequestStatus
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminMetricsUnitTest {

    @Test
    fun `AdminAccess strictly allows only verified owner email`() {
        assertTrue(AdminAccess.isAdmin("RidvanKuntug@gmail.com", true))
        assertTrue(AdminAccess.isAdmin("  ridvankuntug@gmail.com ", true))
        assertFalse(AdminAccess.isAdmin("ridvankuntug@gmail.com", false))
        assertFalse(AdminAccess.isAdmin("someone@gmail.com", true))
        assertFalse(AdminAccess.isAdmin(null, true))
    }

    @Test
    fun `AdminMetricsCalculator aggregates KPIs, orphans, expired relays, and versions`() {
        val now = 1_700_000_000_000L
        val snapshot = AdminSnapshot(
            users = listOf(
                UserProfile(uid = "u1", displayName = "Rıdvan", email = "ridvankuntug@gmail.com"),
                UserProfile(uid = "u2", displayName = "Ali", email = "ali@example.com")
            ),
            inviteCodes = listOf(
                InviteCodeInfo(code = "VALID1", householdId = "h1", householdName = "Bar"),
                InviteCodeInfo(code = "ORPHN1", householdId = "h_missing", householdName = "Old Bar")
            ),
            households = listOf(
                AdminHouseholdSummary(
                    household = Household(id = "h1", name = "Bar", inviteCode = "VALID1", memberIds = listOf("u1", "u2")),
                    members = emptyList(),
                    stations = listOf(
                        BrewStation(id = "s1", name = "Esp", method = "ESPRESSO", machineName = "Lelit", grinderName = "DF64", shotCount = 60, maintenanceThreshold = 50),
                        BrewStation(id = "s2", name = "V60", method = "FILTER", machineName = "V60", grinderName = "DF64", shotCount = 10, maintenanceThreshold = 0)
                    ),
                    beans = listOf(
                        Bean(id = "b1", name = "Kenya", roaster = "Roast A", region = "Nyeri", process = "Washed", initialWeightG = 250.0, remainingWeightG = 0.0),
                        Bean(id = "b2", name = "Ethiopia", roaster = "Roast A", region = "Yirgacheffe", process = "Natural", initialWeightG = 250.0, remainingWeightG = 100.0, photoData = "data:image/jpeg;base64,abc")
                    ),
                    brewLogs = listOf(
                        BrewLog(id = "l1", userId = "u1", rating = 5, isPinnedSweetSpot = true, tastingNotes = listOf("sweet", "fruity"), recommendationKey = "rec_keep"),
                        BrewLog(id = "l2", userId = "u2", rating = 3, isPinnedSweetSpot = false, tastingNotes = listOf("sour"), recommendationKey = "rec_finer")
                    ),
                    devices = listOf(
                        HouseholdDevice(id = "d1", deviceId = "d1", uid = "u1", appVersion = "18.0"),
                        HouseholdDevice(id = "d2", deviceId = "d2", uid = "u2", appVersion = "18.0")
                    ),
                    relays = listOf(
                        PhotoRelayDoc(id = "r1", photoId = "r1", dataUri = "x".repeat(2048), expiresAtMs = now - 1000L),
                        PhotoRelayDoc(id = "r2", photoId = "r2", dataUri = "y".repeat(1024), expiresAtMs = now + 50_000L)
                    ),
                    requests = listOf(
                        PhotoRequestDoc(id = "q1", photoId = "q1", status = PhotoRequestStatus.PENDING)
                    )
                )
            ),
            appConfig = null,
            loadedAtMs = now
        )

        val m = AdminMetricsCalculator.compute(snapshot, nowMs = now)
        assertEquals(2, m.totalUsers)
        assertEquals(1, m.totalHouseholds)
        assertEquals(1, m.orphanInviteCodes.size)
        assertEquals("ORPHN1", m.orphanInviteCodes.first().code)
        assertEquals(1, m.maintenanceDueStations)
        assertEquals(1, m.emptyBeans)
        assertEquals(4.0, m.averageRating, 0.001)
        assertEquals(1, m.sweetSpotCount)
        assertEquals(1, m.expiredRelaysCount)
        assertEquals(3072L, m.relayApproxBytes)
        assertEquals(1, m.pendingRequestsCount)
        assertEquals(1, m.legacyInlinePhotoCount)
        assertEquals("DF64", m.topGrinders.first().label)
        assertEquals(2, m.topGrinders.first().count)
        assertEquals("18.0", m.versionCounts.first().label)
        assertEquals(7, m.dailySeries7d.size)
        assertEquals(30, m.dailySeries30d.size)
    }

    @Test
    fun `Blocked Gemini models filter out matching candidates and respect prefix`() {
        val cfg = com.example.ai.AiProviderConfig(
            provider = com.example.ai.AiProvider.GEMINI,
            apiKey = "test",
            modelId = "gemini-2.5-flash",
            fallbackModelId = "models/gemini-3.5-flash-lite"
        )
        val blocked = setOf("gemini-2.5-flash", "gemini-3.5-flash-lite")
        val candidates = com.example.ai.AiJsonParsers.buildFallbackCandidates(
            config = cfg,
            availableModels = emptyList(),
            hadImage = false,
            maxCandidates = 3,
            blockedGeminiModels = blocked
        )
        assertFalse(candidates.any { it.contains("2.5-flash") })
        assertFalse(candidates.any { it.contains("3.5-flash-lite") })
        assertTrue(candidates.contains("gemini-3.8-flash"))
    }

    @Test
    fun `AppConfig isUpdateRecommended and TelemetryRecorder sanitize secrets`() {
        val cfg = com.example.data.model.AppConfig(minRecommendedVersion = "19.0")
        assertTrue(cfg.isUpdateRecommended("18.0"))
        assertFalse(cfg.isUpdateRecommended("19.0"))
        assertFalse(cfg.isUpdateRecommended("20.1"))

        val cleaned = com.example.data.TelemetryRecorder.sanitizeDetail(
            "Error calling ?key=AIzaSySecret1234567890 and sk-abcdef1234567890"
        )
        assertFalse(cleaned.contains("AIzaSySecret"))
        assertFalse(cleaned.contains("sk-abcdef"))
        assertTrue(cleaned.contains("[REDACTED]"))
    }

    @Test
    fun `Bean anomalies, stale devices, and CSV export are computed accurately`() {
        val now = 1_700_000_000_000L
        val oldTs = com.google.firebase.Timestamp(java.util.Date(now - 75L * 24 * 60 * 60 * 1000L))
        val snapshot = AdminSnapshot(
            users = emptyList(),
            inviteCodes = emptyList(),
            households = listOf(
                AdminHouseholdSummary(
                    household = Household(id = "h1", name = "Bar, \"Main\"", inviteCode = "ABC123"),
                    members = emptyList(),
                    stations = emptyList(),
                    beans = listOf(
                        Bean(id = "b_bad", name = "Weird", roaster = "R", roastDate = "2026-12-01", initialWeightG = 250.0, remainingWeightG = -5.0),
                        Bean(id = "b_over", name = "Over", roaster = "R", roastDate = "2026-12-01", initialWeightG = 250.0, remainingWeightG = 400.0, restockCount = 0)
                    ),
                    brewLogs = emptyList(),
                    devices = listOf(
                        HouseholdDevice(id = "d_old", deviceId = "d_old", uid = "u1", lastSeenAt = oldTs)
                    ),
                    relays = emptyList(),
                    requests = emptyList()
                )
            ),
            appConfig = null,
            loadedAtMs = now
        )
        val m = AdminMetricsCalculator.compute(snapshot, nowMs = now)
        assertEquals(2, m.beanAnomalies.size)
        assertEquals(1, m.staleDevicesCount60d)

        val csv = com.example.data.AdminRepository.buildCsvExport(snapshot)
        assertTrue(csv.contains("household_id,name,invite_code"))
        assertTrue(csv.contains("\"Bar, \"\"Main\"\"\""))
    }
}

