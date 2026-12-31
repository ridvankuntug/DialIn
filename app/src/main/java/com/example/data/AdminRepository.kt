package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminHouseholdSummary
import com.example.data.model.AdminMetricsCalculator
import com.example.data.model.AdminRegistryEntry
import com.example.data.model.AdminSnapshot
import com.example.data.model.AppConfig
import com.example.data.model.AppFeedbackItem
import com.example.data.model.AppTelemetryEvent
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewStation
import com.example.data.model.Household
import com.example.data.model.HouseholdDevice
import com.example.data.model.HouseholdMember
import com.example.data.model.InviteCodeInfo
import com.example.data.model.OperationType
import com.example.data.model.PhotoRelayDoc
import com.example.data.model.PhotoRequestDoc
import com.example.data.model.PhotoRequestStatus
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

class AdminRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireAdminEmail(): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("Admin must be signed in.")
        return user.email ?: ""
    }

    private suspend fun recordAudit(action: String, target: String, summary: String) {
        runCatching {
            val email = auth.currentUser?.email.orEmpty().take(160)
            if (email.isBlank()) return
            db.collection("adminAuditLogs").document().set(
                mapOf(
                    "actorEmail" to email,
                    "action" to action.take(64),
                    "target" to target.take(160),
                    "summary" to summary.take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    suspend fun loadFullSnapshot(): Result<AdminSnapshot> = try {
        requireAdminEmail()
        coroutineScope {
            val usersDeferred = async {
                db.collection("users").get().await()
                    .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            val invitesDeferred = async {
                db.collection("inviteCodes").get().await()
                    .toObjects(InviteCodeInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            val configDeferred = async {
                val snap = db.collection("appConfig").document("global").get().await()
                if (!snap.exists()) null
                else snap.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            val adminsDeferred = async {
                runCatching {
                    db.collection("admins").get().await()
                        .toObjects(AdminRegistryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }.getOrDefault(emptyList())
            }
            val feedbackDeferred = async {
                runCatching {
                    db.collection("appFeedback")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(200)
                        .get().await()
                        .toObjects(AppFeedbackItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.getOrDefault(emptyList())
            }
            val telemetryDeferred = async {
                runCatching {
                    db.collection("appTelemetry")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(250)
                        .get().await()
                        .toObjects(AppTelemetryEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.getOrDefault(emptyList())
            }
            val auditDeferred = async {
                runCatching {
                    db.collection("adminAuditLogs")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(150)
                        .get().await()
                        .toObjects(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.getOrDefault(emptyList())
            }
            val housesDeferred = async {
                db.collection("households").get().await()
                    .toObjects(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }

            val houses = housesDeferred.await()
            val summaries = houses.map { house ->
                async { loadHouseholdSummary(house) }
            }.awaitAll()

            Result.success(
                AdminSnapshot(
                    users = usersDeferred.await(),
                    inviteCodes = invitesDeferred.await(),
                    households = summaries,
                    appConfig = configDeferred.await(),
                    admins = adminsDeferred.await(),
                    feedback = feedbackDeferred.await(),
                    telemetry = telemetryDeferred.await(),
                    auditLogs = auditDeferred.await(),
                    loadedAtMs = System.currentTimeMillis()
                )
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "admin_snapshot")
        Result.failure(e)
    }

    private suspend fun loadHouseholdSummary(house: Household): AdminHouseholdSummary = coroutineScope {
        val houseRef = db.collection("households").document(house.id)
        val membersDef = async {
            houseRef.collection("members").get().await()
                .toObjects(HouseholdMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val stationsDef = async {
            houseRef.collection("stations").get().await()
                .toObjects(BrewStation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val beansDef = async {
            houseRef.collection("beans").get().await()
                .toObjects(Bean::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val logsDef = async {
            houseRef.collection("brewLogs").get().await()
                .toObjects(BrewLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val devicesDef = async {
            houseRef.collection("devices").get().await()
                .toObjects(HouseholdDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val relaysDef = async {
            houseRef.collection("photoRelay").get().await()
                .toObjects(PhotoRelayDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val requestsDef = async {
            houseRef.collection("photoRequests").get().await()
                .toObjects(PhotoRequestDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        AdminHouseholdSummary(
            household = house,
            members = membersDef.await(),
            stations = stationsDef.await(),
            beans = beansDef.await(),
            brewLogs = logsDef.await(),
            devices = devicesDef.await(),
            relays = relaysDef.await(),
            requests = requestsDef.await()
        )
    }

    // --- Co-Admin Registry (/admins) ---

    suspend fun addAdmin(uid: String, email: String, displayName: String): Result<Unit> = try {
        val actor = requireAdminEmail()
        val cleanUid = uid.trim()
        require(cleanUid.isNotEmpty()) { "UID required" }
        val payload = hashMapOf<String, Any>(
            "uid" to cleanUid,
            "addedBy" to actor.take(160),
            "createdAt" to FieldValue.serverTimestamp()
        )
        email.trim().takeIf { it.isNotEmpty() }?.let { payload["email"] = it.take(160) }
        displayName.trim().takeIf { it.isNotEmpty() }?.let { payload["displayName"] = it.take(80) }
        db.collection("admins").document(cleanUid).set(payload).await()
        recordAudit("ADD_ADMIN", cleanUid, "Eklendi: ${email.ifBlank { cleanUid }}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "admins/$uid")
        Result.failure(e)
    }

    suspend fun removeAdmin(uid: String): Result<Unit> = runAdminDelete("admins/$uid") {
        db.collection("admins").document(uid).delete().await()
        recordAudit("REMOVE_ADMIN", uid, "Admin yetkisi kaldırıldı")
    }

    // --- Deletes & Cleanups ---

    suspend fun deleteInviteCode(code: String): Result<Unit> = runAdminDelete("inviteCodes/$code") {
        db.collection("inviteCodes").document(code).delete().await()
        recordAudit("DELETE_INVITE", code, "Yetim davet kodu silindi")
    }

    suspend fun deleteDevice(householdId: String, deviceId: String): Result<Unit> = runAdminDelete(
        "households/$householdId/devices/$deviceId"
    ) {
        db.collection("households").document(householdId)
            .collection("devices").document(deviceId)
            .delete().await()
        recordAudit("DELETE_DEVICE", "$householdId/$deviceId", "Cihaz kaydı silindi")
    }

    suspend fun deletePhotoRelay(householdId: String, photoId: String): Result<Unit> = runAdminDelete(
        "households/$householdId/photoRelay/$photoId"
    ) {
        db.collection("households").document(householdId)
            .collection("photoRelay").document(photoId)
            .delete().await()
    }

    suspend fun deletePhotoRequest(householdId: String, photoId: String): Result<Unit> = runAdminDelete(
        "households/$householdId/photoRequests/$photoId"
    ) {
        db.collection("households").document(householdId)
            .collection("photoRequests").document(photoId)
            .delete().await()
    }

    suspend fun deleteBean(householdId: String, beanId: String): Result<Unit> = runAdminDelete(
        "households/$householdId/beans/$beanId"
    ) {
        db.collection("households").document(householdId)
            .collection("beans").document(beanId)
            .delete().await()
        recordAudit("DELETE_BEAN", "$householdId/$beanId", "Çekirdek silindi")
    }

    suspend fun deleteBrewLog(householdId: String, logId: String): Result<Unit> = runAdminDelete(
        "households/$householdId/brewLogs/$logId"
    ) {
        db.collection("households").document(householdId)
            .collection("brewLogs").document(logId)
            .delete().await()
        recordAudit("DELETE_BREW_LOG", "$householdId/$logId", "Demleme kaydı silindi")
    }

    suspend fun cleanupExpiredRelays(
        snapshot: AdminSnapshot,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Int> = try {
        requireAdminEmail()
        val expiredRefs = snapshot.households.flatMap { summary ->
            summary.relays
                .filter { it.expiresAtMs in 1..nowMs }
                .map { relay ->
                    val id = relay.photoId.ifBlank { relay.id }
                    db.collection("households").document(summary.household.id)
                        .collection("photoRelay").document(id)
                }
        }
        batchDeleteRefs(expiredRefs)
        if (expiredRefs.isNotEmpty()) {
            recordAudit("CLEANUP_RELAYS", "global", "${expiredRefs.size} süresi dolmuş relay silindi")
        }
        Result.success(expiredRefs.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "admin_cleanup_relays")
        Result.failure(e)
    }

    suspend fun cleanupUnavailableRequests(snapshot: AdminSnapshot): Result<Int> = try {
        requireAdminEmail()
        val refs = snapshot.households.flatMap { summary ->
            summary.requests
                .filter { it.status == PhotoRequestStatus.UNAVAILABLE }
                .map { req ->
                    val id = req.photoId.ifBlank { req.id }
                    db.collection("households").document(summary.household.id)
                        .collection("photoRequests").document(id)
                }
        }
        batchDeleteRefs(refs)
        if (refs.isNotEmpty()) {
            recordAudit("CLEANUP_REQUESTS", "global", "${refs.size} UNAVAILABLE fotoğraf isteği silindi")
        }
        Result.success(refs.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "admin_cleanup_requests")
        Result.failure(e)
    }

    suspend fun cleanupStaleDevices(
        snapshot: AdminSnapshot,
        olderThanDays: Long = AdminMetricsCalculator.STALE_DEVICE_DAYS,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Int> = try {
        requireAdminEmail()
        val cutoff = nowMs - olderThanDays * 24L * 60L * 60L * 1000L
        val refs = snapshot.households.flatMap { summary ->
            summary.devices
                .filter { (it.lastSeenAt?.toDate()?.time ?: 0L) in 1 until cutoff }
                .map { dev ->
                    val id = dev.deviceId.ifBlank { dev.id }
                    db.collection("households").document(summary.household.id)
                        .collection("devices").document(id)
                }
        }
        batchDeleteRefs(refs)
        if (refs.isNotEmpty()) {
            recordAudit("CLEANUP_DEVICES", "global", "${refs.size} pasif cihaz (${olderThanDays}+ gün) silindi")
        }
        Result.success(refs.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "admin_cleanup_devices")
        Result.failure(e)
    }

    suspend fun deleteHouseholdDeep(householdId: String, name: String, inviteCode: String): Result<Unit> = try {
        requireAdminEmail()
        val houseRef = db.collection("households").document(householdId)
        val subCollections = listOf("members", "grinders", "stations", "beans", "brewLogs", "devices", "photoRelay", "photoRequests")
        val childRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
        for (colName in subCollections) {
            val snap = houseRef.collection(colName).get().await()
            snap.documents.forEach { childRefs.add(it.reference) }
        }
        if (inviteCode.isNotBlank()) {
            childRefs.add(db.collection("inviteCodes").document(inviteCode))
        }
        batchDeleteRefs(childRefs)
        houseRef.delete().await()
        recordAudit("DELETE_HOUSEHOLD", householdId, "Ev silindi: $name")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "households/$householdId")
        Result.failure(e)
    }

    // --- Admin Edits & Invite Rotation ---

    suspend fun rotateHouseholdInviteCode(house: Household): Result<String> = try {
        requireAdminEmail()
        val uid = auth.currentUser?.uid ?: throw IllegalStateException("No admin uid")
        val newCode = generateInviteCode()
        val batch = db.batch()
        if (house.inviteCode.isNotBlank()) {
            batch.delete(db.collection("inviteCodes").document(house.inviteCode))
        }
        batch.set(
            db.collection("inviteCodes").document(newCode),
            mapOf(
                "householdId" to house.id,
                "householdName" to house.name,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("households").document(house.id),
            mapOf(
                "inviteCode" to newCode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        recordAudit("ROTATE_INVITE", house.id, "${house.name}: ${house.inviteCode} → $newCode")
        Result.success(newCode)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "households/${house.id}")
        Result.failure(e)
    }

    suspend fun updateBeanAdmin(
        householdId: String,
        beanId: String,
        name: String,
        roaster: String,
        initialWeightG: Double,
        remainingWeightG: Double
    ): Result<Unit> = try {
        requireAdminEmail()
        db.collection("households").document(householdId)
            .collection("beans").document(beanId)
            .update(
                mapOf(
                    "name" to name.trim().take(80),
                    "roaster" to roaster.trim().take(80),
                    "initialWeightG" to initialWeightG.coerceIn(1.0, 50000.0),
                    "remainingWeightG" to remainingWeightG.coerceIn(0.0, 50000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        recordAudit("EDIT_BEAN", "$householdId/$beanId", "$name (${remainingWeightG}g / ${initialWeightG}g)")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "households/$householdId/beans/$beanId")
        Result.failure(e)
    }

    suspend fun updateBrewLogAdmin(
        householdId: String,
        logId: String,
        rating: Int,
        notes: String
    ): Result<Unit> = try {
        requireAdminEmail()
        db.collection("households").document(householdId)
            .collection("brewLogs").document(logId)
            .update(
                mapOf(
                    "rating" to rating.coerceIn(1, 5),
                    "notes" to notes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        recordAudit("EDIT_BREW_LOG", "$householdId/$logId", "Puan: $rating")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "households/$householdId/brewLogs/$logId")
        Result.failure(e)
    }

    // --- Feedback, Telemetry & Audit Log Management ---

    suspend fun updateFeedbackStatus(id: String, status: String): Result<Unit> = try {
        requireAdminEmail()
        val safeStatus = if (status == AppFeedbackItem.STATUS_RESOLVED) {
            AppFeedbackItem.STATUS_RESOLVED
        } else AppFeedbackItem.STATUS_OPEN
        db.collection("appFeedback").document(id).update(
            mapOf(
                "status" to safeStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        recordAudit("FEEDBACK_STATUS", id, "Durum: $safeStatus")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "appFeedback/$id")
        Result.failure(e)
    }

    suspend fun deleteFeedback(id: String): Result<Unit> = runAdminDelete("appFeedback/$id") {
        db.collection("appFeedback").document(id).delete().await()
    }

    suspend fun clearTelemetry(events: List<AppTelemetryEvent>): Result<Int> = try {
        requireAdminEmail()
        val refs = events.mapNotNull { ev ->
            ev.id.takeIf { it.isNotBlank() }?.let { db.collection("appTelemetry").document(it) }
        }
        batchDeleteRefs(refs)
        if (refs.isNotEmpty()) {
            recordAudit("CLEAR_TELEMETRY", "appTelemetry", "${refs.size} günlük silindi")
        }
        Result.success(refs.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "appTelemetry")
        Result.failure(e)
    }

    suspend fun clearAuditLogs(logs: List<AdminAuditLog>): Result<Int> = try {
        requireAdminEmail()
        val refs = logs.mapNotNull { lg ->
            lg.id.takeIf { it.isNotBlank() }?.let { db.collection("adminAuditLogs").document(it) }
        }
        batchDeleteRefs(refs)
        Result.success(refs.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "adminAuditLogs")
        Result.failure(e)
    }

    // --- Remote Config ---

    suspend fun saveAppConfig(
        bannerEnabled: Boolean,
        bannerMessage: String,
        maintenanceMode: Boolean,
        minRecommendedVersion: String,
        blockedGeminiModels: List<String>
    ): Result<Unit> = try {
        val email = requireAdminEmail()
        val cleanBlocked = blockedGeminiModels.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(30)
        val payload = mapOf(
            "bannerEnabled" to bannerEnabled,
            "bannerMessage" to bannerMessage.trim().take(240),
            "maintenanceMode" to maintenanceMode,
            "minRecommendedVersion" to minRecommendedVersion.trim().take(32),
            "blockedGeminiModels" to cleanBlocked,
            "updatedBy" to email.take(160),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("appConfig").document("global").set(payload).await()
        recordAudit(
            "SAVE_CONFIG",
            "appConfig/global",
            "banner=$bannerEnabled maint=$maintenanceMode minVer=${minRecommendedVersion.trim()} blocked=${cleanBlocked.size}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "appConfig/global")
        Result.failure(e)
    }

    private suspend fun batchDeleteRefs(refs: List<com.google.firebase.firestore.DocumentReference>) {
        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    private suspend fun runAdminDelete(path: String, block: suspend () -> Unit): Result<Unit> = try {
        requireAdminEmail()
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, path)
        Result.failure(e)
    }

    companion object {
        fun buildJsonExport(snapshot: AdminSnapshot): String {
            val metrics = AdminMetricsCalculator.compute(snapshot)
            val root = JSONObject()
            root.put("exportedAtMs", System.currentTimeMillis())
            root.put(
                "summary",
                JSONObject()
                    .put("totalUsers", metrics.totalUsers)
                    .put("totalHouseholds", metrics.totalHouseholds)
                    .put("totalInviteCodes", metrics.totalInviteCodes)
                    .put("orphanInviteCodes", metrics.orphanInviteCodes.size)
                    .put("totalStations", metrics.totalStations)
                    .put("maintenanceDueStations", metrics.maintenanceDueStations)
                    .put("totalBeans", metrics.totalBeans)
                    .put("beanAnomalies", metrics.beanAnomalies.size)
                    .put("totalBrewLogs", metrics.totalBrewLogs)
                    .put("totalDevices", metrics.totalDevices)
                    .put("staleDevices60d", metrics.staleDevicesCount60d)
                    .put("activeUsers24h", metrics.activeUsers24h)
                    .put("activeUsers7d", metrics.activeUsers7d)
                    .put("activeUsers30d", metrics.activeUsers30d)
                    .put("averageRating", metrics.averageRating)
                    .put("sweetSpotCount", metrics.sweetSpotCount)
                    .put("totalRelays", metrics.totalRelays)
                    .put("expiredRelaysCount", metrics.expiredRelaysCount)
                    .put("unavailableRequestsCount", metrics.unavailableRequestsCount)
                    .put("legacyInlinePhotoCount", metrics.legacyInlinePhotoCount)
                    .put("aiErrors", metrics.aiErrorCount)
                    .put("aiFallbacks", metrics.aiFallbackCount)
                    .put("photoErrors", metrics.photoErrorCount)
                    .put("openFeedback", metrics.openFeedbackCount)
            )
            val housesArr = JSONArray()
            snapshot.households.forEach { s ->
                housesArr.put(
                    JSONObject()
                        .put("id", s.household.id)
                        .put("name", s.household.name)
                        .put("inviteCode", s.household.inviteCode)
                        .put("ownerId", s.household.ownerId)
                        .put("members", s.members.size)
                        .put("blocked", s.household.blockedIds.size)
                        .put("stations", s.stations.size)
                        .put("beans", s.beans.size)
                        .put("brewLogs", s.brewLogs.size)
                        .put("devices", s.devices.size)
                        .put("relays", s.relays.size)
                        .put("requests", s.requests.size)
                        .put("legacyPhotos", s.legacyPhotoCount)
                )
            }
            root.put("households", housesArr)
            return root.toString(2)
        }

        fun buildCsvExport(snapshot: AdminSnapshot): String {
            fun esc(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
            val sb = StringBuilder()
            sb.appendLine("household_id,name,invite_code,owner_id,members,blocked,stations,beans,brew_logs,devices,relays,requests,legacy_photos")
            snapshot.households.forEach { s ->
                sb.appendLine(
                    listOf(
                        esc(s.household.id),
                        esc(s.household.name),
                        esc(s.household.inviteCode),
                        esc(s.household.ownerId),
                        s.members.size,
                        s.household.blockedIds.size,
                        s.stations.size,
                        s.beans.size,
                        s.brewLogs.size,
                        s.devices.size,
                        s.relays.size,
                        s.requests.size,
                        s.legacyPhotoCount
                    ).joinToString(",")
                )
            }
            return sb.toString()
        }
    }
}
