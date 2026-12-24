package com.example.data.model

import androidx.annotation.Keep
import com.example.update.UpdateVersionComparator
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "",
    val bannerEnabled: Boolean = false,
    val bannerMessage: String = "",
    val maintenanceMode: Boolean = false,
    val minRecommendedVersion: String = "",
    val blockedGeminiModels: List<String> = emptyList(),
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isUpdateRecommended(currentVersionName: String): Boolean {
        val target = minRecommendedVersion.trim()
        if (target.isEmpty()) return false
        return UpdateVersionComparator.isRemoteNewer(target, currentVersionName)
    }
}

@Keep
@IgnoreExtraProperties
data class AdminRegistryEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppFeedbackItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val category: String = CATEGORY_BUG,
    val message: String = "",
    val status: String = STATUS_OPEN,
    val appVersion: String = "",
    val deviceModel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val CATEGORY_BUG = "BUG"
        const val CATEGORY_FEATURE = "FEATURE"
        const val CATEGORY_AI = "AI"
        const val CATEGORY_OTHER = "OTHER"

        const val STATUS_OPEN = "OPEN"
        const val STATUS_RESOLVED = "RESOLVED"
    }
}

@Keep
@IgnoreExtraProperties
data class AppTelemetryEvent(
    @DocumentId val id: String = "",
    val type: String = TYPE_AI_ERROR,
    val source: String = "",
    val errorKind: String = "",
    val provider: String = "",
    val modelId: String = "",
    val fallbackFromModel: String = "",
    val httpStatus: Int? = null,
    val appVersion: String = "",
    val detail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    companion object {
        const val TYPE_AI_ERROR = "AI_ERROR"
        const val TYPE_AI_FALLBACK = "AI_FALLBACK"
        const val TYPE_PHOTO_ERROR = "PHOTO_ERROR"
    }
}

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val target: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object AdminAccess {
    const val APP_ADMIN_EMAIL = "ridvankuntug@gmail.com"

    fun isAdmin(email: String?, emailVerified: Boolean): Boolean =
        emailVerified && email?.trim()?.equals(APP_ADMIN_EMAIL, ignoreCase = true) == true
}

data class AdminHouseholdSummary(
    val household: Household,
    val members: List<HouseholdMember>,
    val stations: List<BrewStation>,
    val beans: List<Bean>,
    val brewLogs: List<BrewLog>,
    val devices: List<HouseholdDevice>,
    val relays: List<PhotoRelayDoc>,
    val requests: List<PhotoRequestDoc>
) {
    val legacyPhotoCount: Int
        get() = stations.count { it.photoData.isNotBlank() } +
            beans.count { it.photoData.isNotBlank() } +
            brewLogs.count { it.grindPhotoData.isNotBlank() }
}

data class AdminSnapshot(
    val users: List<UserProfile>,
    val inviteCodes: List<InviteCodeInfo>,
    val households: List<AdminHouseholdSummary>,
    val appConfig: AppConfig?,
    val admins: List<AdminRegistryEntry> = emptyList(),
    val feedback: List<AppFeedbackItem> = emptyList(),
    val telemetry: List<AppTelemetryEvent> = emptyList(),
    val auditLogs: List<AdminAuditLog> = emptyList(),
    val loadedAtMs: Long = System.currentTimeMillis()
)

data class LabelCount(
    val label: String,
    val count: Int
)

data class DailyTimeSeriesPoint(
    val dayKey: String,
    val label: String,
    val newUsers: Int,
    val brewLogs: Int,
    val aiErrors: Int
)

data class BeanAnomaly(
    val householdId: String,
    val householdName: String,
    val bean: Bean,
    val reason: String
)

data class AdminOverviewMetrics(
    val totalUsers: Int,
    val totalHouseholds: Int,
    val totalInviteCodes: Int,
    val orphanInviteCodes: List<InviteCodeInfo>,
    val emptyHouseholdsCount: Int,
    val totalStations: Int,
    val maintenanceDueStations: Int,
    val totalBeans: Int,
    val emptyBeans: Int,
    val totalBrewLogs: Int,
    val totalDevices: Int,
    val activeUsers24h: Int,
    val activeUsers7d: Int,
    val activeUsers30d: Int,
    val activeDevices24h: Int,
    val activeDevices7d: Int,
    val staleDevicesCount60d: Int,
    val versionCounts: List<LabelCount>,
    val espressoStations: Int,
    val filterStations: Int,
    val topMachines: List<LabelCount>,
    val topGrinders: List<LabelCount>,
    val topRoasters: List<LabelCount>,
    val topRegions: List<LabelCount>,
    val topProcesses: List<LabelCount>,
    val topTastingNotes: List<LabelCount>,
    val topRecommendations: List<LabelCount>,
    val totalInitialWeightG: Double,
    val totalRemainingWeightG: Double,
    val averageRating: Double,
    val sweetSpotCount: Int,
    val totalRelays: Int,
    val expiredRelaysCount: Int,
    val relayApproxBytes: Long,
    val totalPhotoRequests: Int,
    val pendingRequestsCount: Int,
    val claimedRequestsCount: Int,
    val unavailableRequestsCount: Int,
    val legacyInlinePhotoCount: Int,
    val beanAnomalies: List<BeanAnomaly>,
    val dailySeries7d: List<DailyTimeSeriesPoint>,
    val dailySeries30d: List<DailyTimeSeriesPoint>,
    val aiErrorCount: Int,
    val aiFallbackCount: Int,
    val photoErrorCount: Int,
    val topAiErrors: List<LabelCount>,
    val topFallbackModels: List<LabelCount>,
    val openFeedbackCount: Int
)

object AdminMetricsCalculator {
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    const val STALE_DEVICE_DAYS = 60L

    fun compute(snapshot: AdminSnapshot, nowMs: Long = snapshot.loadedAtMs): AdminOverviewMetrics {
        val householdIds = snapshot.households.map { it.household.id }.toSet()
        val orphanInvites = snapshot.inviteCodes.filter { it.householdId !in householdIds }
        val allStations = snapshot.households.flatMap { it.stations }
        val allBeans = snapshot.households.flatMap { it.beans }
        val allLogs = snapshot.households.flatMap { it.brewLogs }
        val allDevices = snapshot.households.flatMap { it.devices }
        val allRelays = snapshot.households.flatMap { it.relays }
        val allRequests = snapshot.households.flatMap { it.requests }

        val cutoff24h = nowMs - DAY_MS
        val cutoff7d = nowMs - 7 * DAY_MS
        val cutoff30d = nowMs - 30 * DAY_MS
        val staleCutoff = nowMs - STALE_DEVICE_DAYS * DAY_MS

        val activeDeviceUids24h = allDevices
            .filter { (it.lastSeenAt?.toDate()?.time ?: 0L) >= cutoff24h }
        val activeDeviceUids7d = allDevices
            .filter { (it.lastSeenAt?.toDate()?.time ?: 0L) >= cutoff7d }
        val activeDeviceUids30d = allDevices
            .filter { (it.lastSeenAt?.toDate()?.time ?: 0L) >= cutoff30d }
        val staleDevicesCount = allDevices
            .count { (it.lastSeenAt?.toDate()?.time ?: 0L) in 1 until staleCutoff }

        val activeUsers24h = (activeDeviceUids24h.map { it.uid } +
            allLogs.filter { (it.createdAt?.toDate()?.time ?: 0L) >= cutoff24h }.map { it.userId })
            .filter { it.isNotBlank() }.toSet().size
        val activeUsers7d = (activeDeviceUids7d.map { it.uid } +
            allLogs.filter { (it.createdAt?.toDate()?.time ?: 0L) >= cutoff7d }.map { it.userId })
            .filter { it.isNotBlank() }.toSet().size
        val activeUsers30d = (activeDeviceUids30d.map { it.uid } +
            allLogs.filter { (it.createdAt?.toDate()?.time ?: 0L) >= cutoff30d }.map { it.userId })
            .filter { it.isNotBlank() }.toSet().size

        val beanAnomalies = snapshot.households.flatMap { summary ->
            summary.beans.mapNotNull { bean ->
                val reason = when {
                    bean.remainingWeightG < 0.0 -> "Negatif kalan gramaj"
                    bean.initialWeightG <= 0.0 -> "Geçersiz ilk gramaj"
                    bean.restockCount == 0 && bean.remainingWeightG > bean.initialWeightG * 1.05 ->
                        "Kalan > İlk gramaj"
                    bean.roastDate.isBlank() -> "Kavrum tarihi eksik"
                    else -> null
                }
                reason?.let { BeanAnomaly(summary.household.id, summary.household.name, bean, it) }
            }
        }

        val series30 = buildDailySeries(snapshot, days = 30, nowMs = nowMs)
        val series7 = series30.takeLast(7)

        val aiErrors = snapshot.telemetry.filter { it.type == AppTelemetryEvent.TYPE_AI_ERROR }
        val aiFallbacks = snapshot.telemetry.filter { it.type == AppTelemetryEvent.TYPE_AI_FALLBACK }
        val photoErrors = snapshot.telemetry.filter { it.type == AppTelemetryEvent.TYPE_PHOTO_ERROR }

        val avgRating = if (allLogs.isNotEmpty()) allLogs.map { it.rating }.average() else 0.0
        val totalRelayBytes = allRelays.sumOf { it.dataUri.length.toLong() }

        return AdminOverviewMetrics(
            totalUsers = snapshot.users.size,
            totalHouseholds = snapshot.households.size,
            totalInviteCodes = snapshot.inviteCodes.size,
            orphanInviteCodes = orphanInvites,
            emptyHouseholdsCount = snapshot.households.count { it.brewLogs.isEmpty() },
            totalStations = allStations.size,
            maintenanceDueStations = allStations.count { it.needsMaintenance() },
            totalBeans = allBeans.size,
            emptyBeans = allBeans.count { it.isEmpty() },
            totalBrewLogs = allLogs.size,
            totalDevices = allDevices.size,
            activeUsers24h = activeUsers24h,
            activeUsers7d = activeUsers7d,
            activeUsers30d = activeUsers30d,
            activeDevices24h = activeDeviceUids24h.size,
            activeDevices7d = activeDeviceUids7d.size,
            staleDevicesCount60d = staleDevicesCount,
            versionCounts = topCounts(allDevices.map { it.appVersion.ifBlank { "Eski / ?" } }, limit = 8),
            espressoStations = allStations.count { it.methodEnum() == BrewMethod.ESPRESSO },
            filterStations = allStations.count { it.methodEnum() == BrewMethod.FILTER },
            topMachines = topCounts(allStations.map { it.machineName }),
            topGrinders = topCounts(allStations.map { it.grinderName }),
            topRoasters = topCounts(allBeans.map { it.roaster }),
            topRegions = topCounts(allBeans.map { it.region }),
            topProcesses = topCounts(allBeans.map { it.process }),
            topTastingNotes = topCounts(allLogs.flatMap { it.tastingNotes }, limit = 10),
            topRecommendations = topCounts(allLogs.map { it.recommendationKey }, limit = 8),
            totalInitialWeightG = allBeans.sumOf { it.initialWeightG },
            totalRemainingWeightG = allBeans.sumOf { it.remainingWeightG },
            averageRating = avgRating,
            sweetSpotCount = allLogs.count { it.isPinnedSweetSpot },
            totalRelays = allRelays.size,
            expiredRelaysCount = allRelays.count { it.expiresAtMs in 1..nowMs },
            relayApproxBytes = totalRelayBytes,
            totalPhotoRequests = allRequests.size,
            pendingRequestsCount = allRequests.count { it.status == PhotoRequestStatus.PENDING },
            claimedRequestsCount = allRequests.count { it.status == PhotoRequestStatus.CLAIMED },
            unavailableRequestsCount = allRequests.count { it.status == PhotoRequestStatus.UNAVAILABLE },
            legacyInlinePhotoCount = snapshot.households.sumOf { it.legacyPhotoCount },
            beanAnomalies = beanAnomalies,
            dailySeries7d = series7,
            dailySeries30d = series30,
            aiErrorCount = aiErrors.size,
            aiFallbackCount = aiFallbacks.size,
            photoErrorCount = photoErrors.size,
            topAiErrors = topCounts(aiErrors.map { it.errorKind.ifBlank { "UNKNOWN" } }, limit = 6),
            topFallbackModels = topCounts(aiFallbacks.map {
                val from = it.fallbackFromModel.ifBlank { "?" }
                val to = it.modelId.ifBlank { "?" }
                "$from → $to"
            }, limit = 6),
            openFeedbackCount = snapshot.feedback.count { it.status == AppFeedbackItem.STATUS_OPEN }
        )
    }

    private fun buildDailySeries(
        snapshot: AdminSnapshot,
        days: Int,
        nowMs: Long
    ): List<DailyTimeSeriesPoint> {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("dd/MM", Locale.US)

        val userCounts = mutableMapOf<String, Int>()
        snapshot.users.forEach { u ->
            u.createdAt?.toDate()?.let { d ->
                val k = keyFmt.format(d)
                userCounts[k] = (userCounts[k] ?: 0) + 1
            }
        }
        val brewCounts = mutableMapOf<String, Int>()
        snapshot.households.forEach { h ->
            h.brewLogs.forEach { log ->
                log.createdAt?.toDate()?.let { d ->
                    val k = keyFmt.format(d)
                    brewCounts[k] = (brewCounts[k] ?: 0) + 1
                }
            }
        }
        val aiErrCounts = mutableMapOf<String, Int>()
        snapshot.telemetry.filter { it.type == AppTelemetryEvent.TYPE_AI_ERROR }.forEach { ev ->
            ev.createdAt?.toDate()?.let { d ->
                val k = keyFmt.format(d)
                aiErrCounts[k] = (aiErrCounts[k] ?: 0) + 1
            }
        }

        val cal = Calendar.getInstance()
        cal.time = Date(nowMs)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, -(days - 1))

        return (0 until days).map {
            val date = cal.time
            val key = keyFmt.format(date)
            val label = labelFmt.format(date)
            cal.add(Calendar.DAY_OF_YEAR, 1)
            DailyTimeSeriesPoint(
                dayKey = key,
                label = label,
                newUsers = userCounts[key] ?: 0,
                brewLogs = brewCounts[key] ?: 0,
                aiErrors = aiErrCounts[key] ?: 0
            )
        }
    }

    private fun topCounts(values: List<String>, limit: Int = 6): List<LabelCount> =
        values.map { it.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit)
            .map { LabelCount(it.key, it.value) }
}
