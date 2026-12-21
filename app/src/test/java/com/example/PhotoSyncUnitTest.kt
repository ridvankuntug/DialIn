package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalPhotoStore
import com.example.data.PhotoRelayPolicy
import com.example.data.model.HouseholdDevice
import com.example.data.model.PhotoRelayDoc
import com.example.data.model.PhotoRequestDoc
import com.example.data.model.PhotoRequestStatus
import com.example.data.model.PhotoVisualState
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoSyncUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createStore(): LocalPhotoStore {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_photo_prefs_${System.nanoTime()}", Context.MODE_PRIVATE)
        return LocalPhotoStore(tempFolder.newFolder("files"), prefs)
    }

    @Test
    fun localPhotoStore_perUserDeviceIds_areIsolatedAndPersistent() {
        val store = createStore()
        val devU1First = store.getOrCreateDeviceId("user_alpha")
        val devU1Second = store.getOrCreateDeviceId("user_alpha")
        val devU2 = store.getOrCreateDeviceId("user_beta")

        assertEquals(devU1First, devU1Second)
        assertNotEquals(devU1First, devU2)
        assertTrue(devU1First.startsWith("dev_"))
        assertTrue(devU2.startsWith("dev_"))
    }

    @Test
    fun localPhotoStore_saveReadDeleteAndHouseholdScopedPrune() {
        val store = createStore()
        val now = 1_750_000_000_000L
        val dummyJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01, 0x02, 0xFF.toByte(), 0xD9.toByte())

        assertTrue(store.savePhotoBytes("ph_active", dummyJpeg, householdId = "house_a", nowMs = now - 60 * 60_000L))
        assertTrue(store.savePhotoBytes("ph_orphan", dummyJpeg, householdId = "house_a", nowMs = now - 60 * 60_000L))
        assertTrue(store.savePhotoBytes("ph_draft", dummyJpeg, householdId = "house_a", nowMs = now - 2 * 60_000L))
        assertTrue(store.savePhotoBytes("ph_other_house", dummyJpeg, householdId = "house_b", nowMs = now - 60 * 60_000L))

        assertTrue(store.hasPhoto("ph_active"))
        assertNotNull(store.readPhotoDataUrl("ph_active"))

        val removed = store.pruneOrphansForHousehold(
            householdId = "house_a",
            activePhotoIds = setOf("ph_active"),
            nowMs = now,
            draftGraceMs = 15 * 60_000L
        )

        assertEquals(1, removed)
        assertTrue(store.hasPhoto("ph_active"))
        assertFalse(store.hasPhoto("ph_orphan"))
        assertTrue(store.hasPhoto("ph_draft"))
        assertTrue(store.hasPhoto("ph_other_house"))

        store.deletePhoto("ph_active")
        assertFalse(store.hasPhoto("ph_active"))

        val wipedOther = store.deleteAllPhotosForHousehold("house_b")
        assertEquals(1, wipedOther)
        assertFalse(store.hasPhoto("ph_other_house"))
        assertTrue(store.hasPhoto("ph_draft"))
    }

    @Test
    fun photoRelayPolicy_filtersGhostDevicesAndChecks14DayTtl() {
        val now = 1_750_000_000_000L
        val active = HouseholdDevice(
            deviceId = "dev_active",
            uid = "u1",
            lastSeenAt = Timestamp(Date(now - 5L * 24 * 60 * 60 * 1000L))
        )
        val ghost = HouseholdDevice(
            deviceId = "dev_ghost",
            uid = "u2",
            lastSeenAt = Timestamp(Date(now - 45L * 24 * 60 * 60 * 1000L))
        )

        val filtered = PhotoRelayPolicy.filterActiveDevices(listOf(active, ghost), nowMs = now)
        assertEquals(listOf("dev_active"), filtered.map { it.deviceId })

        val relayDeliveredExceptGhost = PhotoRelayDoc(
            photoId = "ph_1",
            targetDeviceIds = listOf("dev_active", "dev_ghost"),
            ackedDeviceIds = listOf("dev_active"),
            expiresAtMs = now + 10L * 24 * 60 * 60 * 1000L
        )
        assertTrue(PhotoRelayPolicy.isRelayFullyDelivered(relayDeliveredExceptGhost, filtered, nowMs = now))

        val relayExpired = PhotoRelayDoc(
            photoId = "ph_2",
            targetDeviceIds = listOf("dev_active", "dev_other"),
            ackedDeviceIds = listOf("dev_other"),
            createdAt = Timestamp(Date(now - PhotoRelayPolicy.RELAY_TTL_MS - 1_000L)),
            expiresAtMs = now - 1_000L
        )
        assertTrue(PhotoRelayPolicy.isRelayExpired(relayExpired, nowMs = now))
        assertTrue(PhotoRelayPolicy.isRelayFullyDelivered(relayExpired, filtered, nowMs = now))
    }

    @Test
    fun photoRelayPolicy_claimPriorityLeaseAndUnavailableConfirmation() {
        val now = 1_750_000_000_000L
        val freshReq = PhotoRequestDoc(
            photoId = "ph_req",
            status = PhotoRequestStatus.PENDING,
            requesterDeviceIds = listOf("dev_req"),
            createdAt = Timestamp(Date(now - 3_000L)),
            updatedAt = Timestamp(Date(now - 3_000L))
        )

        // Within 15s owner grace: owner claims immediately, non-owner waits
        assertTrue(PhotoRelayPolicy.shouldClaimRequest(freshReq, "dev_owner", setOf("dev_owner"), nowMs = now))
        assertFalse(PhotoRelayPolicy.shouldClaimRequest(freshReq, "dev_peer", setOf("dev_owner"), nowMs = now))

        // After 15s grace: non-owner peer can claim
        val afterGrace = now + PhotoRelayPolicy.OWNER_CLAIM_GRACE_MS + 1_000L
        assertTrue(PhotoRelayPolicy.shouldClaimRequest(freshReq, "dev_peer", setOf("dev_owner"), nowMs = afterGrace))

        // Active claim blocks other peers until 2-minute lease expires
        val claimedReq = freshReq.copy(
            status = PhotoRequestStatus.CLAIMED,
            claimDeviceId = "dev_peer_1",
            claimExpiresAtMs = now + 60_000L
        )
        assertFalse(PhotoRelayPolicy.shouldClaimRequest(claimedReq, "dev_peer_2", emptySet(), nowMs = now))
        assertTrue(PhotoRelayPolicy.shouldClaimRequest(claimedReq, "dev_peer_2", emptySet(), nowMs = now + 65_000L))

        // All non-requester active devices report missing -> UNAVAILABLE
        val activeDevices = listOf(
            HouseholdDevice(deviceId = "dev_req", lastSeenAt = Timestamp(Date(now))),
            HouseholdDevice(deviceId = "dev_peer_1", lastSeenAt = Timestamp(Date(now))),
            HouseholdDevice(deviceId = "dev_peer_2", lastSeenAt = Timestamp(Date(now)))
        )
        val reqMissingAll = freshReq.copy(missingConfirmDeviceIds = listOf("dev_peer_1"))
        assertFalse(PhotoRelayPolicy.isRequestUnavailableAcrossHousehold(reqMissingAll, activeDevices, nowMs = now))
        assertTrue(
            PhotoRelayPolicy.isRequestUnavailableAcrossHousehold(
                reqMissingAll,
                activeDevices,
                extraMissingDeviceIds = setOf("dev_peer_2"),
                nowMs = now
            )
        )

        // 48h stale fallback transitions to UNAVAILABLE when no non-requester active peers exist
        val soloStaleReq = PhotoRequestDoc(
            photoId = "ph_stale",
            status = PhotoRequestStatus.PENDING,
            requesterDeviceIds = listOf("dev_req"),
            createdAt = Timestamp(Date(now - PhotoRelayPolicy.REQUEST_STALE_TIMEOUT_MS - 1_000L)),
            updatedAt = Timestamp(Date(now - PhotoRelayPolicy.REQUEST_STALE_TIMEOUT_MS - 1_000L))
        )
        assertTrue(
            PhotoRelayPolicy.isRequestUnavailableAcrossHousehold(
                soloStaleReq,
                listOf(HouseholdDevice(deviceId = "dev_req", lastSeenAt = Timestamp(Date(now)))),
                nowMs = now
            )
        )
    }

    @Test
    fun photoRelayPolicy_resolveVisualStates() {
        assertEquals(
            PhotoVisualState.LOCAL_READY,
            PhotoRelayPolicy.resolveVisualState("ph_1", "", hasLocalFile = true, relay = null, request = null)
        )
        assertEquals(
            PhotoVisualState.SYNCING,
            PhotoRelayPolicy.resolveVisualState(
                "ph_1",
                "",
                hasLocalFile = false,
                relay = null,
                request = PhotoRequestDoc(status = PhotoRequestStatus.PENDING)
            )
        )
        assertEquals(
            PhotoVisualState.UNAVAILABLE,
            PhotoRelayPolicy.resolveVisualState(
                "ph_1",
                "",
                hasLocalFile = false,
                relay = null,
                request = PhotoRequestDoc(status = PhotoRequestStatus.UNAVAILABLE)
            )
        )
        assertEquals(
            PhotoVisualState.LEGACY_BASE64,
            PhotoRelayPolicy.resolveVisualState("", "data:image/jpeg;base64,abc", hasLocalFile = false, relay = null, request = null)
        )
        assertEquals(
            PhotoVisualState.NONE,
            PhotoRelayPolicy.resolveVisualState("", "", hasLocalFile = false, relay = null, request = null)
        )
    }
}
