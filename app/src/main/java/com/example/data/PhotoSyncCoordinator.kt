package com.example.data

import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewStation
import com.example.data.model.HouseholdDevice
import com.example.data.model.PhotoRelayDoc
import com.example.data.model.PhotoRequestDoc
import com.example.data.model.PhotoRequestStatus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Coordinates local-first photo storage, transient Firestore photoRelay fan-out,
 * 14-day TTL & ACK-based cloud deletion, and peer-assisted re-upload of missing photos.
 */
class PhotoSyncCoordinator(
    private val userId: String,
    private val repository: DialInRepository,
    private val localPhotoStore: LocalPhotoStore
) {
    private val syncMutex = Mutex()
    private val lastHeartbeatByHousehold = mutableMapOf<String, Long>()
    private val lastRequestAttemptMs = mutableMapOf<String, Long>()

    val deviceId: String
        get() = localPhotoStore.getOrCreateDeviceId(userId)

    suspend fun publishNewPhotoIfNeeded(
        householdId: String,
        photoId: String,
        devices: List<HouseholdDevice>
    ) {
        if (householdId.isBlank() || photoId.isBlank()) return
        localPhotoStore.assignHousehold(photoId, householdId)
        val dataUrl = localPhotoStore.readPhotoDataUrl(photoId) ?: return
        val selfDeviceId = deviceId
        val activeDevices = PhotoRelayPolicy.filterActiveDevices(devices)
        val targets = PhotoRelayPolicy.buildTargetDeviceIds(activeDevices, selfDeviceId)
        val hasPeerDevices = targets.any { it != selfDeviceId }
        if (!hasPeerDevices) {
            // Only our own device is active right now; keep photo 100% local at 0 MB cloud cost.
            // If another member joins later, their device opens a photoRequest and we upload then.
            return
        }
        repository.publishPhotoToRelay(
            householdId = householdId,
            photoId = photoId,
            uploaderDeviceId = selfDeviceId,
            dataUri = dataUrl,
            targetDeviceIds = targets
        )
    }

    suspend fun retryPhotoRequest(householdId: String, photoId: String) {
        if (householdId.isBlank() || photoId.isBlank()) return
        lastRequestAttemptMs["$householdId:$photoId"] = System.currentTimeMillis()
        repository.ensurePhotoRequest(
            householdId = householdId,
            photoId = photoId,
            deviceId = deviceId,
            forceReset = true
        )
    }

    suspend fun syncHouseholdSnapshot(
        householdId: String,
        stations: List<BrewStation>,
        beans: List<Bean>,
        brewLogs: List<BrewLog>,
        devices: List<HouseholdDevice>,
        relays: List<PhotoRelayDoc>,
        requests: List<PhotoRequestDoc>,
        allDataLoaded: Boolean,
        memberUids: Set<String> = emptySet()
    ) {
        if (householdId.isBlank()) return
        syncMutex.withLock {
            val nowMs = System.currentTimeMillis()
            val selfDeviceId = deviceId

            // 1. Throttled heartbeat (every 10 minutes while household is active)
            val lastBeat = lastHeartbeatByHousehold[householdId] ?: 0L
            if (nowMs - lastBeat >= HEARTBEAT_INTERVAL_MS || devices.none { it.deviceId == selfDeviceId }) {
                val regRes = repository.registerActiveDevice(householdId, selfDeviceId)
                if (regRes.isSuccess) {
                    lastHeartbeatByHousehold[householdId] = nowMs
                }
            }

            val memberScopedDevices = if (memberUids.isEmpty()) devices
            else devices.filter { it.uid in memberUids }
            val activeDevices = PhotoRelayPolicy.filterActiveDevices(memberScopedDevices, nowMs)
            val referencedPhotoIds = buildSet {
                stations.forEach { if (it.photoId.isNotBlank()) add(it.photoId) }
                beans.forEach { if (it.photoId.isNotBlank()) add(it.photoId) }
                brewLogs.forEach { if (it.grindPhotoId.isNotBlank()) add(it.grindPhotoId) }
            }

            val relaysById = relays.associateBy { it.photoId.ifBlank { it.id } }
            val requestsById = requests.associateBy { it.photoId.ifBlank { it.id } }

            // 2. Consume incoming relays -> save to local files -> ACK & delete if delivered or 14d TTL expired
            for (relay in relays) {
                val pid = relay.photoId.ifBlank { relay.id }
                if (pid.isBlank()) continue
                if (PhotoRelayPolicy.isRelayExpired(relay, nowMs)) {
                    repository.deletePhotoRelay(householdId, pid)
                    continue
                }
                if (allDataLoaded && pid !in referencedPhotoIds) {
                    // Orphaned relay whose entity photo was removed or deleted
                    repository.deletePhotoRelay(householdId, pid)
                    continue
                }
                if (!localPhotoStore.hasPhoto(pid)) {
                    localPhotoStore.savePhotoFromDataUrl(pid, relay.dataUri, householdId, nowMs)
                } else {
                    localPhotoStore.assignHousehold(pid, householdId)
                }

                if (selfDeviceId !in relay.ackedDeviceIds ||
                    PhotoRelayPolicy.isRelayFullyDelivered(
                        relay = relay,
                        activeDevices = activeDevices,
                        extraAckedDeviceIds = setOf(selfDeviceId),
                        nowMs = nowMs
                    )
                ) {
                    repository.ackPhotoRelayAndDeleteIfDone(
                        householdId = householdId,
                        photoId = pid,
                        deviceId = selfDeviceId,
                        activeDevices = activeDevices
                    )
                }
            }

            // 3. Open photoRequests for missing referenced photos (only after entities loaded)
            if (allDataLoaded) {
                for (photoId in referencedPhotoIds) {
                    if (localPhotoStore.hasPhoto(photoId)) continue
                    if (relaysById.containsKey(photoId)) continue

                    val req = requestsById[photoId]
                    val needsRequest = req == null ||
                        (req.status != PhotoRequestStatus.UNAVAILABLE && selfDeviceId !in req.requesterDeviceIds)
                    if (needsRequest) {
                        val key = "$householdId:$photoId"
                        val lastTry = lastRequestAttemptMs[key] ?: 0L
                        if (nowMs - lastTry >= REQUEST_COOLDOWN_MS) {
                            lastRequestAttemptMs[key] = nowMs
                            repository.ensurePhotoRequest(householdId, photoId, selfDeviceId)
                        }
                    }
                }
            }

            // 4. Fulfill peer photoRequests if we hold the photo locally (capped per sync pass)
            val logCreatorUidByPhoto = brewLogs
                .filter { it.grindPhotoId.isNotBlank() && it.userId.isNotBlank() }
                .associate { it.grindPhotoId to it.userId }

            var fulfilledCount = 0
            for (req in requests) {
                val pid = req.photoId.ifBlank { req.id }
                if (pid.isBlank()) continue

                if (allDataLoaded && pid !in referencedPhotoIds) {
                    repository.cleanupPhotoArtifacts(householdId, pid)
                    continue
                }
                if (req.status == PhotoRequestStatus.UNAVAILABLE) continue
                if (relaysById.containsKey(pid)) continue

                if (localPhotoStore.hasPhoto(pid)) {
                    localPhotoStore.assignHousehold(pid, householdId)
                    if (fulfilledCount >= MAX_FULFILL_PER_PASS) continue

                    val ownerUid = logCreatorUidByPhoto[pid]
                    val ownerDeviceIds = if (ownerUid != null) {
                        activeDevices.filter { it.uid == ownerUid }.map { it.deviceId }.toSet()
                    } else {
                        emptySet()
                    }

                    if (PhotoRelayPolicy.shouldClaimRequest(req, selfDeviceId, ownerDeviceIds, nowMs)) {
                        val claimed = repository.tryClaimPhotoRequest(
                            householdId = householdId,
                            photoId = pid,
                            deviceId = selfDeviceId,
                            ownerDeviceIds = ownerDeviceIds
                        ).getOrDefault(false)

                        if (claimed) {
                            val dataUrl = localPhotoStore.readPhotoDataUrl(pid)
                            if (!dataUrl.isNullOrBlank()) {
                                val targets = (PhotoRelayPolicy.buildTargetDeviceIds(activeDevices, selfDeviceId) +
                                    req.requesterDeviceIds)
                                    .filter { it.isNotBlank() }
                                    .distinct()
                                    .take(PhotoRelayPolicy.MAX_DEVICE_LIST_SIZE)
                                val pubRes = repository.publishPhotoToRelay(
                                    householdId = householdId,
                                    photoId = pid,
                                    uploaderDeviceId = selfDeviceId,
                                    dataUri = dataUrl,
                                    targetDeviceIds = targets
                                )
                                if (pubRes.isSuccess) {
                                    fulfilledCount++
                                }
                            } else {
                                repository.markPhotoMissingOnDevice(householdId, pid, selfDeviceId, activeDevices)
                            }
                        }
                    }
                } else {
                    val staleUnavailable = PhotoRelayPolicy.isRequestUnavailableAcrossHousehold(
                        request = req,
                        activeDevices = activeDevices,
                        nowMs = nowMs
                    )
                    val shouldReportMissing =
                        (selfDeviceId !in req.requesterDeviceIds && selfDeviceId !in req.missingConfirmDeviceIds) ||
                            req.claimDeviceId == selfDeviceId ||
                            staleUnavailable
                    if (shouldReportMissing) {
                        repository.markPhotoMissingOnDevice(householdId, pid, selfDeviceId, activeDevices)
                    }
                }
            }

            // 5. Safe orphan pruning on-device once all 3 collections are loaded
            if (allDataLoaded) {
                localPhotoStore.pruneOrphansForHousehold(
                    householdId = householdId,
                    activePhotoIds = referencedPhotoIds,
                    nowMs = nowMs
                )
            }
        }
    }

    companion object {
        private const val HEARTBEAT_INTERVAL_MS = 10L * 60L * 1000L
        private const val REQUEST_COOLDOWN_MS = 30_000L
        private const val MAX_FULFILL_PER_PASS = 5
    }
}
