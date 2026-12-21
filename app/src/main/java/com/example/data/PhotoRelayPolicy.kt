package com.example.data

import com.example.data.model.HouseholdDevice
import com.example.data.model.PhotoRelayDoc
import com.example.data.model.PhotoRequestDoc
import com.example.data.model.PhotoRequestStatus
import com.example.data.model.PhotoVisualState

/**
 * Pure deterministic policy rules for transient Firestore photo relay delivery,
 * 14-day TTL expiration, 30-day active-device filtering, peer claim locking,
 * and UI visual state resolution.
 */
object PhotoRelayPolicy {

    const val RELAY_TTL_MS = 14L * 24L * 60L * 60L * 1000L
    const val ACTIVE_DEVICE_WINDOW_MS = 30L * 24L * 60L * 60L * 1000L
    const val REQUEST_CLAIM_LEASE_MS = 2L * 60L * 1000L
    const val OWNER_CLAIM_GRACE_MS = 15_000L
    const val REQUEST_STALE_TIMEOUT_MS = 48L * 60L * 60L * 1000L
    const val MAX_DEVICE_LIST_SIZE = 50

    fun filterActiveDevices(
        devices: List<HouseholdDevice>,
        nowMs: Long = System.currentTimeMillis()
    ): List<HouseholdDevice> {
        val cutoff = nowMs - ACTIVE_DEVICE_WINDOW_MS
        return devices.filter { dev ->
            dev.deviceId.isNotBlank() &&
                ((dev.lastSeenAt?.toDate()?.time ?: dev.updatedAt?.toDate()?.time ?: nowMs) >= cutoff)
        }
    }

    fun buildTargetDeviceIds(
        activeDevices: List<HouseholdDevice>,
        selfDeviceId: String
    ): List<String> = (activeDevices.map { it.deviceId } + selfDeviceId)
        .filter { it.isNotBlank() }
        .distinct()
        .take(MAX_DEVICE_LIST_SIZE)

    fun isRelayExpired(
        relay: PhotoRelayDoc,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val createdMs = relay.createdAt?.toDate()?.time
        val expiredByServerCreated = createdMs != null && (createdMs + RELAY_TTL_MS <= nowMs)
        val expiredByField = relay.expiresAtMs > 0L && relay.expiresAtMs <= nowMs
        return expiredByServerCreated || expiredByField
    }

    fun isRelayFullyDelivered(
        relay: PhotoRelayDoc,
        activeDevices: List<HouseholdDevice>,
        extraAckedDeviceIds: Set<String> = emptySet(),
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (isRelayExpired(relay, nowMs)) return true
        val activeIds = activeDevices.map { it.deviceId }.toSet()
        val effectiveTargets = relay.targetDeviceIds.filter { target ->
            // If we haven't loaded active devices yet, honor targetDeviceIds as-is;
            // once active devices are known, skip devices inactive > 30 days.
            activeIds.isEmpty() || target in activeIds
        }
        if (effectiveTargets.isEmpty()) return true
        val acked = relay.ackedDeviceIds.toSet() + extraAckedDeviceIds
        return effectiveTargets.all { it in acked }
    }

    fun shouldClaimRequest(
        request: PhotoRequestDoc,
        selfDeviceId: String,
        ownerDeviceIds: Set<String>,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        return when (request.status) {
            PhotoRequestStatus.UNAVAILABLE -> false
            PhotoRequestStatus.CLAIMED -> {
                request.claimDeviceId == selfDeviceId || request.claimExpiresAtMs <= nowMs
            }
            PhotoRequestStatus.PENDING -> {
                if (ownerDeviceIds.isEmpty() || selfDeviceId in ownerDeviceIds) {
                    true
                } else {
                    val refMs = request.updatedAt?.toDate()?.time ?: request.createdAt?.toDate()?.time ?: nowMs
                    (nowMs - refMs) >= OWNER_CLAIM_GRACE_MS
                }
            }
            else -> true
        }
    }

    fun isRequestUnavailableAcrossHousehold(
        request: PhotoRequestDoc,
        activeDevices: List<HouseholdDevice>,
        extraMissingDeviceIds: Set<String> = emptySet(),
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (request.status == PhotoRequestStatus.UNAVAILABLE) return true
        val missing = request.missingConfirmDeviceIds.toSet() + extraMissingDeviceIds
        val requesters = request.requesterDeviceIds.toSet()
        val nonRequesterActiveIds = activeDevices
            .map { it.deviceId }
            .filter { it.isNotBlank() && it !in requesters }

        if (nonRequesterActiveIds.isNotEmpty() && nonRequesterActiveIds.all { it in missing }) {
            return true
        }

        val createdMs = request.createdAt?.toDate()?.time ?: return false
        return (nowMs - createdMs >= REQUEST_STALE_TIMEOUT_MS) && nonRequesterActiveIds.isEmpty()
    }

    fun resolveVisualState(
        photoId: String,
        legacyPhotoData: String,
        hasLocalFile: Boolean,
        relay: PhotoRelayDoc?,
        request: PhotoRequestDoc?
    ): PhotoVisualState {
        if (photoId.isNotBlank()) {
            return when {
                hasLocalFile -> PhotoVisualState.LOCAL_READY
                relay != null -> PhotoVisualState.SYNCING
                request?.status == PhotoRequestStatus.UNAVAILABLE -> PhotoVisualState.UNAVAILABLE
                else -> PhotoVisualState.SYNCING
            }
        }
        return if (legacyPhotoData.isNotBlank()) {
            PhotoVisualState.LEGACY_BASE64
        } else {
            PhotoVisualState.NONE
        }
    }
}
