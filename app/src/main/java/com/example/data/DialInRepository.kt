package com.example.data

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.AppFeedbackItem
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.data.model.Grinder
import com.example.data.model.Household
import com.example.data.model.HouseholdDevice
import com.example.data.model.HouseholdMember
import com.example.data.model.InviteCodeInfo
import com.example.data.model.OperationType
import com.example.data.model.PhotoRelayDoc
import com.example.data.model.PhotoRequestDoc
import com.example.data.model.PhotoRequestStatus
import com.example.data.model.SharedBrew
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.random.Random

class BlockedMemberException : Exception("blocked")
class InviteCodeNotFoundException : Exception("invite_not_found")

enum class MaintenanceType {
    GROUP, DESCALING, GRINDER
}

class DialInRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    init {
        TelemetryRecorder.attach(db)
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    private fun currentDisplayName(): String {
        val user = auth.currentUser
        return user?.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user?.email?.substringBefore("@")?.takeIf { it.isNotEmpty() }
            ?: "Barista"
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- User Profile ---

    suspend fun ensureUserProfile(): Result<UserProfile> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser ?: throw IllegalStateException("No user")
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snap = ref.get().await()
            val displayName = currentDisplayName().take(80)
            val email = user.email?.take(160)
            val photoUrl = user.photoUrl?.toString()?.take(1000)

            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "activeHouseholdId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email != null) updates["email"] = email
                if (photoUrl != null) updates["photoUrl"] = photoUrl
                ref.update(updates).await()
            }
            val updated = ref.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(id = uid, uid = uid, displayName = displayName)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    // --- Household Lifecycle ---

    fun observeHousehold(householdId: String): Flow<Household?> = flow {
        val uid = requireUserId()
        val path = "households/$householdId"
        emitAll(
            db.collection("households").document(householdId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeMembers(householdId: String): Flow<List<HouseholdMember>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/members"
        emitAll(
            db.collection("households").document(householdId).collection("members")
                .snapshots()
                .map { snap ->
                    snap.toObjects(HouseholdMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyHouseholds(): Flow<List<Household>> = flow {
        val uid = requireUserId()
        val path = "households"
        emitAll(
            db.collection("households")
                .whereArrayContains("memberIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun switchToHousehold(householdId: String): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser ?: throw IllegalStateException("No user")
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val snap = userRef.get().await()
            if (snap.exists()) {
                userRef.update(
                    mapOf(
                        "activeHouseholdId" to householdId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "uid" to uid,
                    "displayName" to currentDisplayName().take(80),
                    "email" to user.email?.take(160),
                    "photoUrl" to user.photoUrl?.toString()?.take(1000),
                    "activeHouseholdId" to householdId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createHousehold(rawName: String): Result<Household> {
        var path = "households"
        return try {
            val uid = requireUserId()
            val name = rawName.trim()
            require(name.length in 2..60) { "Household name must be 2..60 chars" }

            val photoUrl = auth.currentUser?.photoUrl?.toString()?.take(1000)
            val displayName = currentDisplayName().take(80)
            val houseRef = db.collection("households").document()
            path = houseRef.path

            // 32^6 > 1B possible codes: avoid slow sequential pre-checks and commit directly.
            // Retry once with a fresh code only on the extremely rare invite-code collision.
            var lastError: Exception? = null
            var createdCode = ""
            repeat(2) {
                val code = generateInviteCode()
                val inviteRef = db.collection("inviteCodes").document(code)
                val memberRef = houseRef.collection("members").document(uid)
                val batch = db.batch()
                batch.set(
                    houseRef,
                    mapOf(
                        "name" to name,
                        "inviteCode" to code,
                        "memberIds" to listOf(uid),
                        "blockedIds" to emptyList<String>(),
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    inviteRef,
                    mapOf(
                        "householdId" to houseRef.id,
                        "householdName" to name,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    memberRef,
                    mapOf(
                        "uid" to uid,
                        "displayName" to displayName,
                        "photoUrl" to photoUrl,
                        "joinedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                )
                try {
                    batch.commit().await()
                    createdCode = code
                    lastError = null
                    return@repeat
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                }
            }
            if (lastError != null || createdCode.isEmpty()) {
                throw lastError ?: IllegalStateException("Household creation failed")
            }
            val code = createdCode

            Result.success(
                Household(
                    id = houseRef.id,
                    name = name,
                    inviteCode = code,
                    memberIds = listOf(uid),
                    blockedIds = emptyList(),
                    ownerId = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinHouseholdByCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        var path = "inviteCodes/$code"
        return try {
            val uid = requireUserId()
            if (!Regex("^[A-Z0-9]{6}$").matches(code)) {
                return Result.failure(InviteCodeNotFoundException())
            }
            val inviteSnap = db.collection("inviteCodes").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(InviteCodeNotFoundException())
            }
            val invite = inviteSnap.toObject(InviteCodeInfo::class.java)
                ?: return Result.failure(InviteCodeNotFoundException())
            val houseId = invite.householdId
            path = "households/$houseId"

            val houseRef = db.collection("households").document(houseId)
            val memberRef = houseRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)
            val photoUrl = auth.currentUser?.photoUrl?.toString()?.take(1000)
            val displayName = currentDisplayName().take(80)

            // First try to read if user is already a member
            val alreadyMember = try {
                houseRef.get().await().exists()
            } catch (_: FirebaseFirestoreException) {
                false
            }

            if (alreadyMember) {
                userRef.update(
                    mapOf(
                        "activeHouseholdId" to houseId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(houseId)
            }

            // Step 1: Commit household membership + member card and wait for server confirmation.
            // Splitting activeHouseholdId update into Step 2 prevents local snapshot listeners from
            // subscribing to stations/beans/brewLogs before memberIds is updated on the server.
            val joinBatch = db.batch()
            joinBatch.update(
                houseRef,
                mapOf(
                    "memberIds" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            joinBatch.set(
                memberRef,
                mapOf(
                    "uid" to uid,
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "joinedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            )
            try {
                joinBatch.commit().await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    return Result.failure(BlockedMemberException())
                }
                throw e
            }

            // Step 2: Now that server security rules recognize uid as a household member,
            // switch activeHouseholdId (creating user doc if missing).
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                userRef.update(
                    mapOf(
                        "activeHouseholdId" to houseId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "uid" to uid,
                    "displayName" to displayName,
                    "email" to auth.currentUser?.email?.take(160),
                    "photoUrl" to photoUrl,
                    "activeHouseholdId" to houseId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(payload).await()
            }
            Result.success(houseId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun regenerateInviteCode(household: Household): Result<String> {
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            require(household.ownerId == uid) { "Only owner can rotate invite code" }
            var newCode = generateInviteCode()
            repeat(5) {
                if (newCode != household.inviteCode) {
                    val exists = db.collection("inviteCodes").document(newCode).get().await().exists()
                    if (!exists) return@repeat
                }
                newCode = generateInviteCode()
            }
            val batch = db.batch()
            batch.delete(db.collection("inviteCodes").document(household.inviteCode))
            batch.set(
                db.collection("inviteCodes").document(newCode),
                mapOf(
                    "householdId" to household.id,
                    "householdName" to household.name,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("households").document(household.id),
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeMember(
        household: Household,
        targetUid: String,
        alsoBlock: Boolean = false
    ): Result<Unit> {
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            require(household.ownerId == uid && targetUid != uid)
            val houseRef = db.collection("households").document(household.id)
            val targetDevicesSnap = houseRef.collection("devices")
                .whereEqualTo("uid", targetUid)
                .get()
                .await()
            val houseUpdate = mutableMapOf<String, Any>(
                "memberIds" to FieldValue.arrayRemove(targetUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (alsoBlock) {
                houseUpdate["blockedIds"] = FieldValue.arrayUnion(targetUid)
            }
            val batch = db.batch()
            batch.update(houseRef, houseUpdate)
            batch.delete(houseRef.collection("members").document(targetUid))
            targetDevicesSnap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun blockMember(household: Household, targetUid: String): Result<Unit> =
        removeMember(household = household, targetUid = targetUid, alsoBlock = true)

    suspend fun unblockMember(household: Household, targetUid: String): Result<Unit> {
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            require(household.ownerId == uid)
            db.collection("households").document(household.id)
                .update(
                    mapOf(
                        "blockedIds" to FieldValue.arrayRemove(targetUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveHousehold(household: Household, deviceId: String? = null): Result<Unit> {
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            val houseRef = db.collection("households").document(household.id)
            val userRef = db.collection("users").document(uid)
            val myDevicesSnap = if (household.ownerId != uid) {
                houseRef.collection("devices").whereEqualTo("uid", uid).get().await()
            } else null

            val batch = db.batch()
            if (household.ownerId != uid) {
                batch.update(
                    houseRef,
                    mapOf(
                        "memberIds" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.delete(houseRef.collection("members").document(uid))
                myDevicesSnap?.documents?.forEach { batch.delete(it.reference) }
                if (!deviceId.isNullOrBlank() && myDevicesSnap?.documents?.none { it.id == deviceId } == true) {
                    val devRef = houseRef.collection("devices").document(deviceId)
                    if (devRef.get().await().exists()) {
                        batch.delete(devRef)
                    }
                }
            }
            batch.update(
                userRef,
                mapOf(
                    "activeHouseholdId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHousehold(household: Household): Result<Unit> {
        val houseRef = db.collection("households").document(household.id)
        val path = houseRef.path
        return try {
            val uid = requireUserId()
            require(household.ownerId == uid) { "Only owner can delete household" }

            val membersSnap = houseRef.collection("members").get().await()
            val grindersSnap = houseRef.collection("grinders").get().await()
            val stationsSnap = houseRef.collection("stations").get().await()
            val beansSnap = houseRef.collection("beans").get().await()
            val logsSnap = houseRef.collection("brewLogs").get().await()
            val devicesSnap = houseRef.collection("devices").get().await()
            val relaySnap = houseRef.collection("photoRelay").get().await()
            val requestsSnap = houseRef.collection("photoRequests").get().await()

            // Delete auxiliary grinder/device/relay/request subcollections in chunked batches first
            // so total writes always stay safely under Firestore's 500-op batch ceiling.
            val auxRefs = grindersSnap.documents.map { it.reference } +
                devicesSnap.documents.map { it.reference } +
                relaySnap.documents.map { it.reference } +
                requestsSnap.documents.map { it.reference }
            auxRefs.chunked(400).forEach { chunk ->
                val chunkBatch = db.batch()
                chunk.forEach { chunkBatch.delete(it) }
                chunkBatch.commit().await()
            }

            val totalDocs = membersSnap.size() + stationsSnap.size() + beansSnap.size() + logsSnap.size()
            require(totalDocs + 3 <= 500) { "Too many documents for single atomic household delete" }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val clearActive = userSnap.exists() && userSnap.getString("activeHouseholdId") == household.id

            val batch = db.batch()
            membersSnap.documents.forEach { batch.delete(it.reference) }
            stationsSnap.documents.forEach { batch.delete(it.reference) }
            beansSnap.documents.forEach { batch.delete(it.reference) }
            logsSnap.documents.forEach { batch.delete(it.reference) }
            if (household.inviteCode.isNotBlank()) {
                batch.delete(db.collection("inviteCodes").document(household.inviteCode))
            }
            batch.delete(houseRef)
            if (clearActive) {
                batch.update(
                    userRef,
                    mapOf(
                        "activeHouseholdId" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Shared Grinders ---

    fun observeGrinders(householdId: String): Flow<List<Grinder>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/grinders"
        emitAll(
            db.collection("households").document(householdId).collection("grinders")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Grinder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveGrinder(
        householdId: String,
        existingId: String? = null,
        name: String,
        grindUnit: GrindUnit,
        cleanThreshold: Int = 100,
        calibrationNote: String = ""
    ): Result<String> {
        var path = "households/$householdId/grinders"
        return try {
            requireUserId()
            val houseRef = db.collection("households").document(householdId)
            val col = houseRef.collection("grinders")
            val cleanName = name.trim().take(80)
            val safeThreshold = cleanThreshold.coerceIn(0, 2000)
            val cleanCalibration = calibrationNote.trim().take(1200)
            if (existingId.isNullOrBlank()) {
                val ref = col.document()
                path = ref.path
                ref.set(
                    mapOf(
                        "name" to cleanName,
                        "grindUnit" to grindUnit.wireValue,
                        "cleanCount" to 0,
                        "cleanThreshold" to safeThreshold,
                        "calibrationNote" to cleanCalibration,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(ref.id)
            } else {
                val ref = col.document(existingId)
                path = ref.path
                val linkedStations = houseRef.collection("stations")
                    .whereEqualTo("grinderId", existingId)
                    .get()
                    .await()
                val batch = db.batch()
                batch.update(
                    ref,
                    mapOf(
                        "name" to cleanName,
                        "grindUnit" to grindUnit.wireValue,
                        "cleanThreshold" to safeThreshold,
                        "calibrationNote" to cleanCalibration,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                linkedStations.documents.forEach { stationDoc ->
                    batch.update(
                        stationDoc.reference,
                        mapOf(
                            "grinderName" to cleanName,
                            "grindUnit" to grindUnit.wireValue,
                            "grinderCleanThreshold" to safeThreshold,
                            "grinderCalibrationNote" to cleanCalibration,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun resetGrinderMaintenance(
        householdId: String,
        grinderId: String
    ): Result<Unit> {
        val path = "households/$householdId/grinders/$grinderId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("grinders").document(grinderId)
                .update(
                    mapOf(
                        "cleanCount" to 0,
                        "lastCleanedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreGrinderMaintenanceCount(
        householdId: String,
        grinderId: String,
        previousCount: Int
    ): Result<Unit> {
        val path = "households/$householdId/grinders/$grinderId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("grinders").document(grinderId)
                .update(
                    mapOf(
                        "cleanCount" to previousCount.coerceIn(0, 100_000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGrinder(householdId: String, grinderId: String): Result<Unit> {
        val path = "households/$householdId/grinders/$grinderId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("grinders").document(grinderId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Stations ---

    fun observeStations(householdId: String): Flow<List<BrewStation>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/stations"
        emitAll(
            db.collection("households").document(householdId).collection("stations")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BrewStation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveStation(
        householdId: String,
        existingId: String? = null,
        name: String,
        method: BrewMethod,
        machineName: String,
        selectedGrinderId: String? = null,
        grinderName: String,
        grindUnit: GrindUnit,
        maintenanceThreshold: Int,
        descalingThreshold: Int = 200,
        grinderCleanThreshold: Int = 100,
        grinderCalibrationNote: String = "",
        photoId: String = "",
        photoData: String = ""
    ): Result<String> {
        var path = "households/$householdId/stations"
        return try {
            requireUserId()
            val houseRef = db.collection("households").document(householdId)
            val col = houseRef.collection("stations")
            val grindersCol = houseRef.collection("grinders")
            val threshold = maintenanceThreshold.coerceIn(0, 1000)
            val safeDescale = descalingThreshold.coerceIn(0, 2000)
            val cleanPhotoId = photoId.trim().take(128)
            val safePhoto = photoData.take(200_000)
            val cleanSelectedGrinderId = selectedGrinderId?.trim().orEmpty()

            var resolvedGrinderId = cleanSelectedGrinderId
            var resolvedGrinderName = grinderName.trim().take(80)
            var resolvedGrindUnit = grindUnit
            var resolvedGrinderThreshold = grinderCleanThreshold.coerceIn(0, 2000)
            var resolvedCalibration = grinderCalibrationNote.trim().take(1200)
            var newGrinderRef: com.google.firebase.firestore.DocumentReference? = null
            var seedCleanCount = 0
            var seedLastCleanedAt: com.google.firebase.Timestamp? = null

            if (cleanSelectedGrinderId.isNotBlank()) {
                val gSnap = grindersCol.document(cleanSelectedGrinderId).get().await()
                if (gSnap.exists()) {
                    resolvedGrinderName = gSnap.getString("name")?.take(80).orEmpty().ifBlank { resolvedGrinderName }
                    resolvedGrindUnit = GrindUnit.fromWire(gSnap.getString("grindUnit"))
                    resolvedGrinderThreshold = (gSnap.get("cleanThreshold") as? Number)?.toInt()?.coerceIn(0, 2000)
                        ?: resolvedGrinderThreshold
                    resolvedCalibration = gSnap.getString("calibrationNote")?.take(1200).orEmpty()
                } else {
                    resolvedGrinderId = ""
                }
            }

            if (resolvedGrinderId.isBlank()) {
                // Auto-create a shared Grinder doc when creating a new station or upgrading a legacy one.
                if (!existingId.isNullOrBlank()) {
                    val existingSnap = col.document(existingId).get().await()
                    if (existingSnap.exists()) {
                        seedCleanCount = ((existingSnap.get("grinderCleanCount") as? Number)?.toInt() ?: 0)
                            .coerceIn(0, 100_000)
                        seedLastCleanedAt = existingSnap.getTimestamp("lastGrinderCleanedAt")
                    }
                }
                val ref = grindersCol.document()
                newGrinderRef = ref
                resolvedGrinderId = ref.id
            }

            val batch = db.batch()
            if (newGrinderRef != null) {
                val grinderPayload = mutableMapOf<String, Any>(
                    "name" to resolvedGrinderName,
                    "grindUnit" to resolvedGrindUnit.wireValue,
                    "cleanCount" to seedCleanCount,
                    "cleanThreshold" to resolvedGrinderThreshold,
                    "calibrationNote" to resolvedCalibration,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (seedLastCleanedAt != null) {
                    grinderPayload["lastCleanedAt"] = seedLastCleanedAt
                }
                batch.set(newGrinderRef, grinderPayload)
            }

            if (existingId.isNullOrBlank()) {
                val ref = col.document()
                path = ref.path
                batch.set(
                    ref,
                    mapOf(
                        "name" to name.trim().take(60),
                        "method" to method.wireValue,
                        "machineName" to machineName.trim().take(80),
                        "grinderId" to resolvedGrinderId,
                        "grinderName" to resolvedGrinderName,
                        "grindUnit" to resolvedGrindUnit.wireValue,
                        "shotCount" to 0,
                        "maintenanceThreshold" to threshold,
                        "descalingCount" to 0,
                        "descalingThreshold" to safeDescale,
                        "grinderCleanCount" to seedCleanCount,
                        "grinderCleanThreshold" to resolvedGrinderThreshold,
                        "grinderCalibrationNote" to resolvedCalibration,
                        "photoId" to cleanPhotoId,
                        "photoData" to safePhoto,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success(ref.id)
            } else {
                val ref = col.document(existingId)
                path = ref.path
                batch.update(
                    ref,
                    mapOf(
                        "name" to name.trim().take(60),
                        "method" to method.wireValue,
                        "machineName" to machineName.trim().take(80),
                        "grinderId" to resolvedGrinderId,
                        "grinderName" to resolvedGrinderName,
                        "grindUnit" to resolvedGrindUnit.wireValue,
                        "maintenanceThreshold" to threshold,
                        "descalingThreshold" to safeDescale,
                        "grinderCleanThreshold" to resolvedGrinderThreshold,
                        "grinderCalibrationNote" to resolvedCalibration,
                        "photoId" to cleanPhotoId,
                        "photoData" to safePhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun resetStationMaintenance(
        householdId: String,
        stationId: String,
        type: MaintenanceType = MaintenanceType.GROUP
    ): Result<Unit> {
        val path = "households/$householdId/stations/$stationId"
        return try {
            requireUserId()
            val payload = when (type) {
                MaintenanceType.GROUP -> mapOf(
                    "shotCount" to 0,
                    "lastCleanedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                MaintenanceType.DESCALING -> mapOf(
                    "descalingCount" to 0,
                    "lastDescaledAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                MaintenanceType.GRINDER -> mapOf(
                    "grinderCleanCount" to 0,
                    "lastGrinderCleanedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            db.collection("households").document(householdId)
                .collection("stations").document(stationId)
                .update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreStationMaintenanceCount(
        householdId: String,
        stationId: String,
        type: MaintenanceType,
        previousCount: Int
    ): Result<Unit> {
        val path = "households/$householdId/stations/$stationId"
        return try {
            requireUserId()
            val safeCount = previousCount.coerceIn(0, 100_000)
            val fieldName = when (type) {
                MaintenanceType.GROUP -> "shotCount"
                MaintenanceType.DESCALING -> "descalingCount"
                MaintenanceType.GRINDER -> "grinderCleanCount"
            }
            db.collection("households").document(householdId)
                .collection("stations").document(stationId)
                .update(
                    mapOf(
                        fieldName to safeCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStation(householdId: String, stationId: String): Result<Unit> {
        val path = "households/$householdId/stations/$stationId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("stations").document(stationId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Beans (restocked in place; deletable when added by mistake) ---

    fun observeBeans(householdId: String): Flow<List<Bean>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/beans"
        emitAll(
            db.collection("households").document(householdId).collection("beans")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Bean::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<Bean> { it.isEmpty() }
                                .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                        )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveBean(
        householdId: String,
        existingId: String? = null,
        name: String,
        roaster: String,
        method: BrewMethod,
        stationId: String?,
        roastDate: String,
        initialWeightG: Double,
        degassingDays: Int,
        expectedTastingNotes: List<String>,
        region: String = "",
        variety: String = "",
        process: String = "",
        altitude: String = "",
        photoId: String = "",
        photoData: String = "",
        remainingWeightG: Double? = null
    ): Result<String> {
        var path = "households/$householdId/beans"
        return try {
            requireUserId()
            val col = db.collection("households").document(householdId).collection("beans")
            val clampedNotes = expectedTastingNotes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12)
            val cleanStationId = stationId?.takeIf { it.isNotBlank() }
            val cleanRegion = region.trim().take(80)
            val cleanVariety = variety.trim().take(80)
            val cleanProcess = process.trim().take(80)
            val cleanAltitude = altitude.trim().take(40)
            val cleanPhotoId = photoId.trim().take(128)
            val safePhoto = photoData.take(200_000)
            if (existingId.isNullOrBlank()) {
                val weight = DialInEngine.roundTo2(initialWeightG.coerceIn(1.0, 50000.0))
                val ref = col.document()
                path = ref.path
                val payload = mapOf(
                    "name" to name.trim().take(80),
                    "roaster" to roaster.trim().take(80),
                    "method" to method.wireValue,
                    "stationId" to cleanStationId,
                    "roastDate" to roastDate.trim(),
                    "initialWeightG" to weight,
                    "remainingWeightG" to weight,
                    "degassingDays" to degassingDays.coerceIn(0, 60),
                    "expectedTastingNotes" to clampedNotes,
                    "region" to cleanRegion,
                    "variety" to cleanVariety,
                    "process" to cleanProcess,
                    "altitude" to cleanAltitude,
                    "photoId" to cleanPhotoId,
                    "photoData" to safePhoto,
                    "restockCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
                Result.success(ref.id)
            } else {
                val ref = col.document(existingId)
                path = ref.path
                val updates = mutableMapOf<String, Any>(
                    "name" to name.trim().take(80),
                    "roaster" to roaster.trim().take(80),
                    "method" to method.wireValue,
                    "stationId" to (cleanStationId ?: ""),
                    "roastDate" to roastDate.trim(),
                    "degassingDays" to degassingDays.coerceIn(0, 60),
                    "expectedTastingNotes" to clampedNotes,
                    "region" to cleanRegion,
                    "variety" to cleanVariety,
                    "process" to cleanProcess,
                    "altitude" to cleanAltitude,
                    "photoId" to cleanPhotoId,
                    "photoData" to safePhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (remainingWeightG != null) {
                    updates["remainingWeightG"] = DialInEngine.roundTo2(remainingWeightG.coerceIn(0.0, 50000.0))
                }
                ref.update(updates).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBean(householdId: String, beanId: String): Result<Unit> {
        val path = "households/$householdId/beans/$beanId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("beans").document(beanId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun restockBean(
        householdId: String,
        beanId: String,
        addedWeightG: Double,
        newRoastDate: String
    ): Result<Unit> {
        val path = "households/$householdId/beans/$beanId"
        return try {
            requireUserId()
            val added = addedWeightG.coerceIn(1.0, 20000.0)
            val beanRef = db.collection("households").document(householdId).collection("beans").document(beanId)
            db.runTransaction { tx ->
                val snap = tx.get(beanRef)
                val currentRem = (snap.get("remainingWeightG") as? Number)?.toDouble() ?: 0.0
                val currentCount = (snap.get("restockCount") as? Number)?.toInt() ?: 0
                val newRemaining = (currentRem + added).coerceAtMost(50000.0)
                tx.update(
                    beanRef,
                    mapOf(
                        "initialWeightG" to added,
                        "remainingWeightG" to newRemaining,
                        "roastDate" to newRoastDate.trim(),
                        "restockCount" to (currentCount + 1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Brew Logs (atomic stock deduct & maintenance counter) ---

    fun observeBrewLogs(householdId: String): Flow<List<BrewLog>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/brewLogs"
        emitAll(
            db.collection("households").document(householdId).collection("brewLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BrewLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun logBrewAtomic(
        householdId: String,
        beanId: String,
        stationId: String,
        doseG: Double,
        yieldG: Double,
        timeSeconds: Int,
        grindSetting: Double,
        waterTempC: Double?,
        waterProfile: String = "",
        equipmentDetail: String = "",
        tdsPercent: Double? = null,
        grindPhotoId: String = "",
        grindPhotoData: String = "",
        tastingNotes: List<String>,
        rating: Int,
        notes: String,
        recommendationKey: String,
        recommendation: String,
        isPinnedSweetSpot: Boolean = false,
        adjustInventoryAndCounters: Boolean = true,
        grinderId: String? = null
    ): Result<String> {
        val houseRef = db.collection("households").document(householdId)
        val logRef = houseRef.collection("brewLogs").document()
        val beanRef = houseRef.collection("beans").document(beanId)
        val stationRef = houseRef.collection("stations").document(stationId)
        return try {
            val uid = requireUserId()
            val brewerName = currentDisplayName().take(80)
            val safeDose = DialInEngine.roundTo2(doseG.coerceIn(0.5, 200.0))
            val safeYield = DialInEngine.roundTo2(yieldG.coerceIn(1.0, 3000.0))
            val safeTime = timeSeconds.coerceIn(1, 1200)
            val safeGrind = DialInEngine.roundTo2(grindSetting.coerceIn(0.0, 5000.0))
            val safeTemp = waterTempC?.let { DialInEngine.roundTo2(it.coerceIn(60.0, 100.0)) }
            val cleanWaterProfile = waterProfile.trim().take(120)
            val cleanEquipmentDetail = equipmentDetail.trim().take(120)
            val safeTds = tdsPercent?.let { DialInEngine.roundTo2(it.coerceIn(0.0, 25.0)) }
            val safeRating = rating.coerceIn(1, 5)
            val cleanGrindPhotoId = grindPhotoId.trim().take(128)
            val safeGrindPhoto = grindPhotoData.take(200_000)

            db.runTransaction { tx ->
                val beanSnap = tx.get(beanRef)
                val stationSnap = tx.get(stationRef)
                val resolvedGrinderId = grinderId?.trim()?.takeIf { it.isNotBlank() }
                    ?: stationSnap.getString("grinderId").orEmpty().trim()
                val grinderRef = if (resolvedGrinderId.isNotBlank()) {
                    houseRef.collection("grinders").document(resolvedGrinderId)
                } else null
                val grinderSnap = grinderRef?.let { tx.get(it) }

                val currentRem = (beanSnap.get("remainingWeightG") as? Number)?.toDouble() ?: 0.0
                val currentShots = (stationSnap.get("shotCount") as? Number)?.toInt() ?: 0
                val currentDescale = (stationSnap.get("descalingCount") as? Number)?.toInt() ?: 0
                val currentGrinder = (stationSnap.get("grinderCleanCount") as? Number)?.toInt() ?: 0
                val currentSharedGrinder = (grinderSnap?.get("cleanCount") as? Number)?.toInt() ?: 0
                val nextRem = DialInEngine.roundTo2(max(0.0, currentRem - safeDose))

                val logPayload = mapOf(
                    "userId" to uid,
                    "brewerName" to brewerName,
                    "beanId" to beanId,
                    "stationId" to stationId,
                    "grinderId" to resolvedGrinderId,
                    "isPinnedSweetSpot" to isPinnedSweetSpot,
                    "doseG" to safeDose,
                    "yieldG" to safeYield,
                    "timeSeconds" to safeTime,
                    "grindSetting" to safeGrind,
                    "waterTempC" to safeTemp,
                    "waterProfile" to cleanWaterProfile,
                    "equipmentDetail" to cleanEquipmentDetail,
                    "tdsPercent" to safeTds,
                    "grindPhotoId" to cleanGrindPhotoId,
                    "grindPhotoData" to safeGrindPhoto,
                    "tastingNotes" to tastingNotes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12),
                    "rating" to safeRating,
                    "notes" to notes.trim().take(500),
                    "recommendationKey" to recommendationKey.take(80),
                    "recommendation" to recommendation.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                tx.set(logRef, logPayload)
                if (adjustInventoryAndCounters && beanSnap.exists()) {
                    tx.update(
                        beanRef,
                        mapOf(
                            "remainingWeightG" to nextRem,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (adjustInventoryAndCounters && stationSnap.exists()) {
                    tx.update(
                        stationRef,
                        mapOf(
                            "shotCount" to (currentShots + 1),
                            "descalingCount" to (currentDescale + 1),
                            "grinderCleanCount" to (currentGrinder + 1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (adjustInventoryAndCounters && grinderRef != null && grinderSnap?.exists() == true) {
                    tx.update(
                        grinderRef,
                        mapOf(
                            "cleanCount" to (currentSharedGrinder + 1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(logRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateBrewLog(
        householdId: String,
        logId: String,
        doseG: Double,
        yieldG: Double,
        timeSeconds: Int,
        grindSetting: Double,
        waterTempC: Double?,
        clearWaterTemp: Boolean = false,
        waterProfile: String = "",
        equipmentDetail: String = "",
        tdsPercent: Double? = null,
        clearTds: Boolean = false,
        grindPhotoId: String? = null,
        grindPhotoData: String? = null,
        tastingNotes: List<String>,
        rating: Int,
        notes: String,
        recommendationKey: String,
        recommendation: String
    ): Result<Unit> {
        val path = "households/$householdId/brewLogs/$logId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "doseG" to DialInEngine.roundTo2(doseG.coerceIn(0.5, 200.0)),
                "yieldG" to DialInEngine.roundTo2(yieldG.coerceIn(1.0, 3000.0)),
                "timeSeconds" to timeSeconds.coerceIn(1, 1200),
                "grindSetting" to DialInEngine.roundTo2(grindSetting.coerceIn(0.0, 5000.0)),
                "waterProfile" to waterProfile.trim().take(120),
                "equipmentDetail" to equipmentDetail.trim().take(120),
                "tastingNotes" to tastingNotes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12),
                "rating" to rating.coerceIn(1, 5),
                "notes" to notes.trim().take(500),
                "recommendationKey" to recommendationKey.take(80),
                "recommendation" to recommendation.take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (clearWaterTemp) {
                updates["waterTempC"] = FieldValue.delete()
            } else if (waterTempC != null) {
                updates["waterTempC"] = DialInEngine.roundTo2(waterTempC.coerceIn(60.0, 100.0))
            }
            if (clearTds) {
                updates["tdsPercent"] = FieldValue.delete()
            } else if (tdsPercent != null) {
                updates["tdsPercent"] = DialInEngine.roundTo2(tdsPercent.coerceIn(0.0, 25.0))
            }
            if (grindPhotoId != null) {
                updates["grindPhotoId"] = grindPhotoId.trim().take(128)
            }
            if (grindPhotoData != null) {
                updates["grindPhotoData"] = grindPhotoData.take(200_000)
            }
            db.collection("households").document(householdId)
                .collection("brewLogs").document(logId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSweetSpot(
        householdId: String,
        beanId: String,
        targetLogId: String,
        pin: Boolean,
        currentPinnedLogIds: List<String>
    ): Result<Unit> {
        val path = "households/$householdId/brewLogs/$targetLogId"
        return try {
            requireUserId()
            val logsCol = db.collection("households").document(householdId).collection("brewLogs")
            val batch = db.batch()
            if (pin) {
                currentPinnedLogIds.filter { it != targetLogId }.forEach { oldId ->
                    batch.update(
                        logsCol.document(oldId),
                        mapOf(
                            "isPinnedSweetSpot" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.update(
                logsCol.document(targetLogId),
                mapOf(
                    "isPinnedSweetSpot" to pin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBrewLog(
        householdId: String,
        log: BrewLog,
        restoreStockAndCounter: Boolean
    ): Result<Unit> {
        val houseRef = db.collection("households").document(householdId)
        val logRef = houseRef.collection("brewLogs").document(log.id)
        return try {
            val uid = requireUserId()
            val sharedRef = if (log.shareId.isNotBlank() && log.userId == uid) {
                db.collection("sharedBrews").document(log.shareId)
            } else {
                null
            }
            if (restoreStockAndCounter) {
                val beanRef = houseRef.collection("beans").document(log.beanId)
                val stationRef = houseRef.collection("stations").document(log.stationId)
                db.runTransaction { tx ->
                    val beanSnap = tx.get(beanRef)
                    val stationSnap = tx.get(stationRef)
                    val resolvedGrinderId = log.grinderId.trim().takeIf { it.isNotBlank() }
                        ?: stationSnap.getString("grinderId").orEmpty().trim()
                    val grinderRef = if (resolvedGrinderId.isNotBlank()) {
                        houseRef.collection("grinders").document(resolvedGrinderId)
                    } else null
                    val grinderSnap = grinderRef?.let { tx.get(it) }
                    val sharedSnap = sharedRef?.let { tx.get(it) }
                    tx.delete(logRef)
                    if (sharedRef != null && sharedSnap?.exists() == true && sharedSnap.getString("authorUid") == uid) {
                        tx.delete(sharedRef)
                    }
                    if (beanSnap.exists()) {
                        val currentRem = (beanSnap.get("remainingWeightG") as? Number)?.toDouble() ?: 0.0
                        val restored = (currentRem + log.doseG).coerceAtMost(50000.0)
                        tx.update(
                            beanRef,
                            mapOf(
                                "remainingWeightG" to restored,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (stationSnap.exists()) {
                        val currentShots = (stationSnap.get("shotCount") as? Number)?.toInt() ?: 0
                        val currentDescale = (stationSnap.get("descalingCount") as? Number)?.toInt() ?: 0
                        val currentGrinder = (stationSnap.get("grinderCleanCount") as? Number)?.toInt() ?: 0
                        tx.update(
                            stationRef,
                            mapOf(
                                "shotCount" to max(0, currentShots - 1),
                                "descalingCount" to max(0, currentDescale - 1),
                                "grinderCleanCount" to max(0, currentGrinder - 1),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (grinderRef != null && grinderSnap?.exists() == true) {
                        val currentSharedGrinder = (grinderSnap.get("cleanCount") as? Number)?.toInt() ?: 0
                        tx.update(
                            grinderRef,
                            mapOf(
                                "cleanCount" to max(0, currentSharedGrinder - 1),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()
            } else {
                val sharedSnap = sharedRef?.get()?.await()
                if (sharedRef != null && sharedSnap?.exists() == true && sharedSnap.getString("authorUid") == uid) {
                    val batch = db.batch()
                    batch.delete(logRef)
                    batch.delete(sharedRef)
                    batch.commit().await()
                } else {
                    logRef.delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, logRef.path)
            Result.failure(e)
        }
    }

    // --- Shared Brew Recipes (/sharedBrews/{shareId}) ---

    suspend fun publishSharedBrew(
        householdId: String,
        log: BrewLog,
        bean: Bean?,
        station: BrewStation?,
        shareId: String
    ): Result<String> {
        var path = "sharedBrews/$shareId"
        return try {
            val uid = requireUserId()
            var cleanShareId = shareId.trim().take(32)
            if (!BrewShareLinkHelper.isValidShareId(cleanShareId)) {
                cleanShareId = BrewShareLinkHelper.generateShareId()
            }
            var sharedRef = db.collection("sharedBrews").document(cleanShareId)
            path = sharedRef.path
            var existingSnap = sharedRef.get().await()
            if (existingSnap.exists() && existingSnap.getString("authorUid") != uid) {
                cleanShareId = BrewShareLinkHelper.generateShareId()
                sharedRef = db.collection("sharedBrews").document(cleanShareId)
                path = sharedRef.path
                existingSnap = sharedRef.get().await()
            }

            val authorName = log.brewerName.trim().ifBlank { currentDisplayName() }.take(80)
            val sourceLogId = log.id.trim().take(128)
            val beanName = bean?.name?.trim()?.ifBlank { null }?.take(80) ?: "DialIn"
            val beanRoaster = bean?.roaster?.trim()?.take(80).orEmpty()
            val beanOriginSummary = bean?.let {
                listOf(it.region, it.variety, it.process, it.altitude)
                    .map { s -> s.trim() }
                    .filter { s -> s.isNotEmpty() }
                    .joinToString(" · ")
                    .take(200)
            }.orEmpty()
            val method = (station?.methodEnum() ?: bean?.methodEnum() ?: BrewMethod.ESPRESSO).wireValue
            val machineName = station?.machineName?.trim()?.take(80).orEmpty()
            val grinderName = station?.grinderName?.trim()?.take(80).orEmpty()
            val grindUnit = (station?.grindUnitEnum() ?: GrindUnit.CLICK).wireValue
            val safeDose = DialInEngine.roundTo2(log.doseG.coerceIn(0.5, 200.0))
            val safeYield = DialInEngine.roundTo2(log.yieldG.coerceIn(1.0, 3000.0))
            val safeTime = log.timeSeconds.coerceIn(1, 1200)
            val safeGrind = DialInEngine.roundTo2(log.grindSetting.coerceIn(0.0, 5000.0))
            val safeTemp = log.waterTempC?.let { DialInEngine.roundTo2(it.coerceIn(60.0, 100.0)) }
            val cleanWaterProfile = log.waterProfile.trim().take(120)
            val cleanEquipDetail = log.equipmentDetail.trim().take(120)
            val safeTds = log.tdsPercent?.let { DialInEngine.roundTo2(it.coerceIn(0.0, 25.0)) }
            val clampedNotes = log.tastingNotes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12)
            val safeRating = log.rating.coerceIn(1, 5)
            val cleanNotes = log.notes.trim().take(500)

            val batch = db.batch()
            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "authorName" to authorName,
                    "sourceLogId" to sourceLogId,
                    "beanName" to beanName,
                    "beanRoaster" to beanRoaster,
                    "beanOriginSummary" to beanOriginSummary,
                    "method" to method,
                    "machineName" to machineName,
                    "grinderName" to grinderName,
                    "grindUnit" to grindUnit,
                    "doseG" to safeDose,
                    "yieldG" to safeYield,
                    "timeSeconds" to safeTime,
                    "grindSetting" to safeGrind,
                    "waterProfile" to cleanWaterProfile,
                    "equipmentDetail" to cleanEquipDetail,
                    "tastingNotes" to clampedNotes,
                    "rating" to safeRating,
                    "notes" to cleanNotes,
                    "isPinnedSweetSpot" to log.isPinnedSweetSpot,
                    "waterTempC" to (safeTemp ?: FieldValue.delete()),
                    "tdsPercent" to (safeTds ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(sharedRef, updates)
            } else {
                val payload = mapOf(
                    "shareId" to cleanShareId,
                    "authorUid" to uid,
                    "authorName" to authorName,
                    "sourceLogId" to sourceLogId,
                    "beanName" to beanName,
                    "beanRoaster" to beanRoaster,
                    "beanOriginSummary" to beanOriginSummary,
                    "method" to method,
                    "machineName" to machineName,
                    "grinderName" to grinderName,
                    "grindUnit" to grindUnit,
                    "doseG" to safeDose,
                    "yieldG" to safeYield,
                    "timeSeconds" to safeTime,
                    "grindSetting" to safeGrind,
                    "waterTempC" to safeTemp,
                    "waterProfile" to cleanWaterProfile,
                    "equipmentDetail" to cleanEquipDetail,
                    "tdsPercent" to safeTds,
                    "tastingNotes" to clampedNotes,
                    "rating" to safeRating,
                    "notes" to cleanNotes,
                    "isPinnedSweetSpot" to log.isPinnedSweetSpot,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(sharedRef, payload)
            }

            if (log.userId == uid && log.id.isNotBlank() && householdId.isNotBlank()) {
                val logRef = db.collection("households").document(householdId)
                    .collection("brewLogs").document(log.id)
                batch.update(
                    logRef,
                    mapOf(
                        "isShared" to true,
                        "shareId" to cleanShareId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(cleanShareId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unshareBrewLog(
        householdId: String,
        log: BrewLog
    ): Result<Unit> {
        val logPath = "households/$householdId/brewLogs/${log.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            var hasOps = false
            if (log.userId == uid && log.id.isNotBlank() && householdId.isNotBlank()) {
                val logRef = db.collection("households").document(householdId)
                    .collection("brewLogs").document(log.id)
                batch.update(
                    logRef,
                    mapOf(
                        "isShared" to false,
                        "shareId" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasOps = true
            }
            if (log.shareId.isNotBlank()) {
                val sharedRef = db.collection("sharedBrews").document(log.shareId)
                val sharedSnap = sharedRef.get().await()
                if (sharedSnap.exists() && sharedSnap.getString("authorUid") == uid) {
                    batch.delete(sharedRef)
                    hasOps = true
                }
            }
            if (hasOps) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun getSharedBrew(shareId: String): Result<SharedBrew?> {
        val clean = shareId.trim()
        val path = "sharedBrews/$clean"
        return try {
            requireUserId()
            if (!BrewShareLinkHelper.isValidShareId(clean)) {
                return Result.success(null)
            }
            val snap = db.collection("sharedBrews").document(clean).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(
                    snap.toObject(SharedBrew::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- Transient Device Relay & Photo Requests ---

    fun observeHouseholdDevices(householdId: String): Flow<List<HouseholdDevice>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/devices"
        emitAll(
            db.collection("households").document(householdId).collection("devices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(HouseholdDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observePhotoRelays(householdId: String): Flow<List<PhotoRelayDoc>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/photoRelay"
        emitAll(
            db.collection("households").document(householdId).collection("photoRelay")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PhotoRelayDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observePhotoRequests(householdId: String): Flow<List<PhotoRequestDoc>> = flow {
        val uid = requireUserId()
        val path = "households/$householdId/photoRequests"
        emitAll(
            db.collection("households").document(householdId).collection("photoRequests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PhotoRequestDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeGlobalAppConfig(): Flow<AppConfig?> = flow {
        val uid = requireUserId()
        val path = "appConfig/global"
        emitAll(
            db.collection("appConfig").document("global")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(null)
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun registerActiveDevice(householdId: String, deviceId: String): Result<Unit> {
        val ref = db.collection("households").document(householdId)
            .collection("devices").document(deviceId)
        return try {
            val uid = requireUserId()
            val snap = ref.get().await()
            val appVersion = BuildConfig.VERSION_NAME.take(32)
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "deviceId" to deviceId,
                        "uid" to uid,
                        "platform" to "android",
                        "appVersion" to appVersion,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (snap.getString("uid") == uid) {
                ref.update(
                    mapOf(
                        "platform" to "android",
                        "appVersion" to appVersion,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun publishPhotoToRelay(
        householdId: String,
        photoId: String,
        uploaderDeviceId: String,
        dataUri: String,
        targetDeviceIds: List<String>,
        expiresAtMs: Long = System.currentTimeMillis() + PhotoRelayPolicy.RELAY_TTL_MS
    ): Result<Unit> {
        val houseRef = db.collection("households").document(householdId)
        val relayRef = houseRef.collection("photoRelay").document(photoId)
        val reqRef = houseRef.collection("photoRequests").document(photoId)
        return try {
            val uid = requireUserId()
            val targets = (targetDeviceIds + uploaderDeviceId)
                .filter { it.isNotBlank() }
                .distinct()
                .take(PhotoRelayPolicy.MAX_DEVICE_LIST_SIZE)
            val safeData = dataUri.take(200_000)
            require(safeData.isNotEmpty()) { "Relay payload cannot be empty" }

            db.runTransaction { tx ->
                val relaySnap = tx.get(relayRef)
                val reqSnap = tx.get(reqRef)
                if (!relaySnap.exists()) {
                    tx.set(
                        relayRef,
                        mapOf(
                            "photoId" to photoId,
                            "uploaderUid" to uid,
                            "uploaderDeviceId" to uploaderDeviceId,
                            "dataUri" to safeData,
                            "targetDeviceIds" to targets,
                            "ackedDeviceIds" to listOf(uploaderDeviceId),
                            "expiresAtMs" to expiresAtMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.update(
                        relayRef,
                        mapOf(
                            "uploaderUid" to uid,
                            "uploaderDeviceId" to uploaderDeviceId,
                            "dataUri" to safeData,
                            "targetDeviceIds" to targets,
                            "ackedDeviceIds" to listOf(uploaderDeviceId),
                            "expiresAtMs" to expiresAtMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (reqSnap.exists()) {
                    tx.delete(reqRef)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, relayRef.path)
            Result.failure(e)
        }
    }

    suspend fun ackPhotoRelayAndDeleteIfDone(
        householdId: String,
        photoId: String,
        deviceId: String,
        activeDevices: List<HouseholdDevice>
    ): Result<Boolean> {
        val houseRef = db.collection("households").document(householdId)
        val relayRef = houseRef.collection("photoRelay").document(photoId)
        val reqRef = houseRef.collection("photoRequests").document(photoId)
        return try {
            requireUserId()
            val deleted = db.runTransaction { tx ->
                val relaySnap = tx.get(relayRef)
                if (!relaySnap.exists()) return@runTransaction true
                val reqSnap = tx.get(reqRef)
                val relay = relaySnap.toObject(
                    PhotoRelayDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction false

                val updatedAcked = (relay.ackedDeviceIds + deviceId)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(PhotoRelayPolicy.MAX_DEVICE_LIST_SIZE)

                val done = PhotoRelayPolicy.isRelayFullyDelivered(
                    relay = relay,
                    activeDevices = activeDevices,
                    extraAckedDeviceIds = setOf(deviceId)
                )

                if (done) {
                    tx.delete(relayRef)
                    if (reqSnap.exists()) {
                        tx.delete(reqRef)
                    }
                    true
                } else {
                    tx.update(
                        relayRef,
                        mapOf(
                            "ackedDeviceIds" to updatedAcked,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    false
                }
            }.await()
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, relayRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePhotoRelay(householdId: String, photoId: String): Result<Unit> {
        val ref = db.collection("households").document(householdId)
            .collection("photoRelay").document(photoId)
        return try {
            requireUserId()
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun cleanupPhotoArtifacts(householdId: String, photoId: String): Result<Unit> {
        val houseRef = db.collection("households").document(householdId)
        val relayRef = houseRef.collection("photoRelay").document(photoId)
        val reqRef = houseRef.collection("photoRequests").document(photoId)
        return try {
            requireUserId()
            if (photoId.isBlank()) return Result.success(Unit)
            val batch = db.batch()
            batch.delete(relayRef)
            batch.delete(reqRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, relayRef.path)
            Result.failure(e)
        }
    }

    suspend fun ensurePhotoRequest(
        householdId: String,
        photoId: String,
        deviceId: String,
        forceReset: Boolean = false
    ): Result<Unit> {
        val houseRef = db.collection("households").document(householdId)
        val reqRef = houseRef.collection("photoRequests").document(photoId)
        val relayRef = houseRef.collection("photoRelay").document(photoId)
        return try {
            requireUserId()
            db.runTransaction { tx ->
                val relaySnap = tx.get(relayRef)
                if (relaySnap.exists()) return@runTransaction
                val reqSnap = tx.get(reqRef)
                if (!reqSnap.exists()) {
                    tx.set(
                        reqRef,
                        mapOf(
                            "photoId" to photoId,
                            "requesterDeviceIds" to listOf(deviceId),
                            "status" to PhotoRequestStatus.PENDING,
                            "claimDeviceId" to "",
                            "claimExpiresAtMs" to 0L,
                            "missingConfirmDeviceIds" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val req = reqSnap.toObject(
                        PhotoRequestDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: return@runTransaction
                    val nextRequesters = (req.requesterDeviceIds + deviceId)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .take(PhotoRelayPolicy.MAX_DEVICE_LIST_SIZE)
                    val shouldResetUnavailable = forceReset && req.status == PhotoRequestStatus.UNAVAILABLE
                    val nextMissing = if (shouldResetUnavailable) emptyList() else req.missingConfirmDeviceIds.filter { it != deviceId }
                    if (nextRequesters != req.requesterDeviceIds ||
                        nextMissing != req.missingConfirmDeviceIds ||
                        shouldResetUnavailable
                    ) {
                        tx.update(
                            reqRef,
                            mapOf(
                                "requesterDeviceIds" to nextRequesters,
                                "status" to if (shouldResetUnavailable) PhotoRequestStatus.PENDING else req.status,
                                "claimDeviceId" to if (shouldResetUnavailable) "" else req.claimDeviceId,
                                "claimExpiresAtMs" to if (shouldResetUnavailable) 0L else req.claimExpiresAtMs,
                                "missingConfirmDeviceIds" to nextMissing,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqRef.path)
            Result.failure(e)
        }
    }

    suspend fun tryClaimPhotoRequest(
        householdId: String,
        photoId: String,
        deviceId: String,
        ownerDeviceIds: Set<String>
    ): Result<Boolean> {
        val houseRef = db.collection("households").document(householdId)
        val reqRef = houseRef.collection("photoRequests").document(photoId)
        val relayRef = houseRef.collection("photoRelay").document(photoId)
        return try {
            requireUserId()
            val claimed = db.runTransaction { tx ->
                val relaySnap = tx.get(relayRef)
                if (relaySnap.exists()) return@runTransaction false
                val reqSnap = tx.get(reqRef)
                if (!reqSnap.exists()) return@runTransaction false
                val req = reqSnap.toObject(
                    PhotoRequestDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction false

                if (!PhotoRelayPolicy.shouldClaimRequest(req, deviceId, ownerDeviceIds)) {
                    return@runTransaction false
                }
                val nextMissing = req.missingConfirmDeviceIds.filter { it != deviceId }
                val leaseUntil = System.currentTimeMillis() + PhotoRelayPolicy.REQUEST_CLAIM_LEASE_MS
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to PhotoRequestStatus.CLAIMED,
                        "claimDeviceId" to deviceId,
                        "claimExpiresAtMs" to leaseUntil,
                        "missingConfirmDeviceIds" to nextMissing,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                true
            }.await()
            Result.success(claimed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            Result.failure(e)
        }
    }

    suspend fun markPhotoMissingOnDevice(
        householdId: String,
        photoId: String,
        deviceId: String,
        activeDevices: List<HouseholdDevice>
    ): Result<Unit> {
        val houseRef = db.collection("households").document(householdId)
        val reqRef = houseRef.collection("photoRequests").document(photoId)
        val relayRef = houseRef.collection("photoRelay").document(photoId)
        return try {
            requireUserId()
            db.runTransaction { tx ->
                val relaySnap = tx.get(relayRef)
                if (relaySnap.exists()) return@runTransaction
                val reqSnap = tx.get(reqRef)
                if (!reqSnap.exists()) return@runTransaction
                val req = reqSnap.toObject(
                    PhotoRequestDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction

                if (req.status == PhotoRequestStatus.UNAVAILABLE) return@runTransaction

                val isRequester = deviceId in req.requesterDeviceIds
                val updatedMissing = if (isRequester) {
                    req.missingConfirmDeviceIds
                } else {
                    (req.missingConfirmDeviceIds + deviceId)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .take(PhotoRelayPolicy.MAX_DEVICE_LIST_SIZE)
                }

                val allMissing = PhotoRelayPolicy.isRequestUnavailableAcrossHousehold(
                    request = req,
                    activeDevices = activeDevices,
                    extraMissingDeviceIds = if (isRequester) emptySet() else setOf(deviceId)
                )

                val releaseClaim = req.claimDeviceId == deviceId
                if (isRequester && !allMissing && !releaseClaim) return@runTransaction

                val nextStatus = when {
                    allMissing -> PhotoRequestStatus.UNAVAILABLE
                    releaseClaim -> PhotoRequestStatus.PENDING
                    else -> req.status
                }
                val nextClaimId = if (allMissing || releaseClaim) "" else req.claimDeviceId
                val nextClaimExp = if (allMissing || releaseClaim) 0L else req.claimExpiresAtMs

                if (updatedMissing != req.missingConfirmDeviceIds ||
                    nextStatus != req.status ||
                    nextClaimId != req.claimDeviceId
                ) {
                    tx.update(
                        reqRef,
                        mapOf(
                            "status" to nextStatus,
                            "claimDeviceId" to nextClaimId,
                            "claimExpiresAtMs" to nextClaimExp,
                            "missingConfirmDeviceIds" to updatedMissing,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitFeedback(
        category: String,
        message: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val user = auth.currentUser ?: throw IllegalStateException("No user")
        val trimmed = message.trim()
        require(trimmed.length in 3..1000) { "Feedback message must be 3..1000 chars" }
        val safeCategory = when (category) {
            AppFeedbackItem.CATEGORY_BUG,
            AppFeedbackItem.CATEGORY_FEATURE,
            AppFeedbackItem.CATEGORY_AI,
            AppFeedbackItem.CATEGORY_OTHER -> category
            else -> AppFeedbackItem.CATEGORY_OTHER
        }
        val docRef = db.collection("appFeedback").document()
        val payload = hashMapOf<String, Any>(
            "userId" to uid,
            "userName" to currentDisplayName().take(80),
            "category" to safeCategory,
            "message" to trimmed,
            "status" to AppFeedbackItem.STATUS_OPEN,
            "appVersion" to BuildConfig.VERSION_NAME.take(32),
            "deviceModel" to "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        user.email?.takeIf { it.isNotBlank() }?.let { payload["userEmail"] = it.take(160) }
        docRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "appFeedback")
        Result.failure(e)
    }
}

