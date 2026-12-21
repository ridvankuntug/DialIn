package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.data.model.Household
import com.example.data.model.HouseholdMember
import com.example.data.model.InviteCodeInfo
import com.example.data.model.OperationType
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

    suspend fun blockMember(household: Household, targetUid: String): Result<Unit> {
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            require(household.ownerId == uid && targetUid != uid)
            val batch = db.batch()
            batch.update(
                db.collection("households").document(household.id),
                mapOf(
                    "memberIds" to FieldValue.arrayRemove(targetUid),
                    "blockedIds" to FieldValue.arrayUnion(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(
                db.collection("households").document(household.id)
                    .collection("members").document(targetUid)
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

    suspend fun leaveHousehold(household: Household): Result<Unit> {
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val batch = db.batch()
            if (household.ownerId != uid) {
                batch.update(
                    db.collection("households").document(household.id),
                    mapOf(
                        "memberIds" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.delete(
                    db.collection("households").document(household.id)
                        .collection("members").document(uid)
                )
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
            val stationsSnap = houseRef.collection("stations").get().await()
            val beansSnap = houseRef.collection("beans").get().await()
            val logsSnap = houseRef.collection("brewLogs").get().await()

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
        grinderName: String,
        grindUnit: GrindUnit,
        maintenanceThreshold: Int,
        descalingThreshold: Int = 200,
        grinderCleanThreshold: Int = 100,
        photoData: String = ""
    ): Result<String> {
        var path = "households/$householdId/stations"
        return try {
            requireUserId()
            val col = db.collection("households").document(householdId).collection("stations")
            val threshold = maintenanceThreshold.coerceIn(1, 1000)
            val safeDescale = descalingThreshold.coerceIn(1, 2000)
            val safeGrinder = grinderCleanThreshold.coerceIn(1, 2000)
            val safePhoto = photoData.take(200_000)
            if (existingId.isNullOrBlank()) {
                val ref = col.document()
                path = ref.path
                ref.set(
                    mapOf(
                        "name" to name.trim().take(60),
                        "method" to method.wireValue,
                        "machineName" to machineName.trim().take(80),
                        "grinderName" to grinderName.trim().take(80),
                        "grindUnit" to grindUnit.wireValue,
                        "shotCount" to 0,
                        "maintenanceThreshold" to threshold,
                        "descalingCount" to 0,
                        "descalingThreshold" to safeDescale,
                        "grinderCleanCount" to 0,
                        "grinderCleanThreshold" to safeGrinder,
                        "photoData" to safePhoto,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(ref.id)
            } else {
                val ref = col.document(existingId)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to name.trim().take(60),
                        "method" to method.wireValue,
                        "machineName" to machineName.trim().take(80),
                        "grinderName" to grinderName.trim().take(80),
                        "grindUnit" to grindUnit.wireValue,
                        "maintenanceThreshold" to threshold,
                        "descalingThreshold" to safeDescale,
                        "grinderCleanThreshold" to safeGrinder,
                        "photoData" to safePhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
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

    // --- Beans (NEVER deleted; restocked in place) ---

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
        grindPhotoData: String = "",
        tastingNotes: List<String>,
        rating: Int,
        notes: String,
        recommendationKey: String,
        recommendation: String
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
            val safeRating = rating.coerceIn(1, 5)
            val safeGrindPhoto = grindPhotoData.take(200_000)

            db.runTransaction { tx ->
                val beanSnap = tx.get(beanRef)
                val stationSnap = tx.get(stationRef)
                val currentRem = (beanSnap.get("remainingWeightG") as? Number)?.toDouble() ?: 0.0
                val currentShots = (stationSnap.get("shotCount") as? Number)?.toInt() ?: 0
                val currentDescale = (stationSnap.get("descalingCount") as? Number)?.toInt() ?: 0
                val currentGrinder = (stationSnap.get("grinderCleanCount") as? Number)?.toInt() ?: 0
                val nextRem = DialInEngine.roundTo2(max(0.0, currentRem - safeDose))

                val logPayload = mapOf(
                    "userId" to uid,
                    "brewerName" to brewerName,
                    "beanId" to beanId,
                    "stationId" to stationId,
                    "isPinnedSweetSpot" to false,
                    "doseG" to safeDose,
                    "yieldG" to safeYield,
                    "timeSeconds" to safeTime,
                    "grindSetting" to safeGrind,
                    "waterTempC" to safeTemp,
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
                tx.update(
                    beanRef,
                    mapOf(
                        "remainingWeightG" to nextRem,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    stationRef,
                    mapOf(
                        "shotCount" to (currentShots + 1),
                        "descalingCount" to (currentDescale + 1),
                        "grinderCleanCount" to (currentGrinder + 1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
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
            requireUserId()
            if (restoreStockAndCounter) {
                val beanRef = houseRef.collection("beans").document(log.beanId)
                val stationRef = houseRef.collection("stations").document(log.stationId)
                db.runTransaction { tx ->
                    val beanSnap = tx.get(beanRef)
                    val stationSnap = tx.get(stationRef)
                    tx.delete(logRef)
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
                }.await()
            } else {
                logRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, logRef.path)
            Result.failure(e)
        }
    }
}
