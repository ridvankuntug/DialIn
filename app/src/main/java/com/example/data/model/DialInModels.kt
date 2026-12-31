package com.example.data.model

import androidx.annotation.Keep
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.AmberResting
import com.example.ui.theme.BerryFruity
import com.example.ui.theme.CocoaChoc
import com.example.ui.theme.CopperLight
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaWarn
import com.example.ui.theme.WaterySlate
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class BrewMethod(val wireValue: String, @StringRes val labelRes: Int) {
    ESPRESSO("ESPRESSO", R.string.method_espresso),
    FILTER("FILTER", R.string.method_filter);

    companion object {
        fun fromWire(raw: String?): BrewMethod =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: ESPRESSO
    }
}

enum class GrindUnit(val wireValue: String, @StringRes val labelRes: Int, val step: Double) {
    CLICK("click", R.string.unit_click, 1.0),
    STEP("step", R.string.unit_step, 0.5),
    NUMBER("number", R.string.unit_number, 0.5),
    MICRON("micron", R.string.unit_micron, 10.0);

    companion object {
        fun fromWire(raw: String?): GrindUnit =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: CLICK
    }
}

enum class TastingNote(
    val key: String,
    @StringRes val labelRes: Int,
    val color: Color,
    val sentimentScore: Int // negative = extraction defect, positive = balanced/pleasant
) {
    BITTER("bitter", R.string.note_bitter, TerracottaWarn, -2),
    SOUR("sour", R.string.note_sour, AmberResting, -2),
    SALTY("salty", R.string.note_salty, Color(0xFFD4894A), -2),
    ASTRINGENT("astringent", R.string.note_astringent, Color(0xFFC95E52), -2),
    DRY("dry", R.string.note_dry, Color(0xFFB57C58), -1),
    SHARP("sharp", R.string.note_sharp, Color(0xFFD97C54), -1),
    WATERY("watery", R.string.note_watery, WaterySlate, -1),
    MUDDY("muddy", R.string.note_muddy, Color(0xFF8C7362), -1),
    FLAT("flat", R.string.note_flat, Color(0xFF8E8A87), -1),
    FULL_BODIED("full_bodied", R.string.note_full_bodied, CopperLight, 1),
    CREAMY("creamy", R.string.note_creamy, Color(0xFFE5B887), 1),
    SILKY("silky", R.string.note_silky, Color(0xFFC8A682), 1),
    SYRUPY("syrupy", R.string.note_syrupy, Color(0xFFC97B4B), 1),
    BRIGHT("bright", R.string.note_bright, Color(0xFFE6C25E), 1),
    CLEAN("clean", R.string.note_clean, Color(0xFF5CA89A), 2),
    LINGERING("lingering", R.string.note_lingering, Color(0xFF7CB88E), 1),
    CHOCOLATE("chocolate", R.string.note_chocolate, CocoaChoc, 1),
    FRUITY("fruity", R.string.note_fruity, BerryFruity, 1),
    SWEET("sweet", R.string.note_sweet, GoldSweetSpot, 2),
    BALANCED("balanced", R.string.note_balanced, SageReady, 2);

    companion object {
        fun fromKey(raw: String?): TastingNote? =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }

        fun orderedList(): List<TastingNote> = listOf(
            BALANCED,
            SWEET,
            CLEAN,
            FULL_BODIED,
            CREAMY,
            SILKY,
            SYRUPY,
            BRIGHT,
            LINGERING,
            SOUR,
            SALTY,
            BITTER,
            ASTRINGENT,
            DRY,
            SHARP,
            WATERY,
            MUDDY,
            FLAT,
            CHOCOLATE,
            FRUITY
        )
    }
}

/**
 * Curated specialty tasting notes and process terms sourced from perkupcoffee.co
 * alongside the 8 core extraction tags used by the local Dial-In engine.
 */
object PerkUpFlavorCatalog {
    const val MAX_SELECTED_NOTES = 12

    val aromaNotes: List<String> = listOf(
        "Bergamot",
        "Limon Çiçeği",
        "Şeftali",
        "Frenk Üzümü",
        "Narenciye",
        "Oolong Çayı",
        "Çiçeksi",
        "Bal",
        "Kırmızı Elma",
        "Mandalina",
        "Ananas",
        "Şeker Kamışı",
        "Erik",
        "Armut",
        "Kayısı",
        "Sütlü Çikolata",
        "Bitter Çikolata",
        "Karamel",
        "Fındık",
        "Portakal Kabuğu",
        "Hafif Limon",
        "Koyu Meyve",
        "Toprak",
        "Sedir Ağacı",
        "Baharatlı",
        "Domates"
    )

    val processSuggestions: List<String> = listOf(
        "Yıkanmış",
        "Naturel",
        "Natural Anaerobic",
        "Honey",
        "Islak Kabuk (Giling Basah)"
    )

    fun colorForAroma(raw: String): Color {
        val lower = raw.lowercase()
        return when {
            lower in listOf("bergamot", "limon çiçeği", "narenciye", "mandalina", "portakal kabuğu", "hafif limon", "ananas") ->
                AmberResting
            lower in listOf("şeftali", "frenk üzümü", "kırmızı elma", "erik", "armut", "kayısı", "koyu meyve", "domates") ->
                BerryFruity
            lower in listOf("sütlü çikolata", "bitter çikolata", "fındık", "toprak", "sedir ağacı", "baharatlı") ->
                CocoaChoc
            lower in listOf("karamel", "bal", "şeker kamışı") ->
                GoldSweetSpot
            lower in listOf("oolong çayı", "çiçeksi") ->
                SageReady
            else -> CopperLight
        }
    }
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val activeHouseholdId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InviteCodeInfo(
    @DocumentId val code: String = "",
    val householdId: String = "",
    val householdName: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Household(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val memberIds: List<String> = emptyList(),
    val blockedIds: List<String> = emptyList(),
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HouseholdMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Grinder(
    @DocumentId val id: String = "",
    val name: String = "",
    val grindUnit: String = GrindUnit.CLICK.wireValue,
    val cleanCount: Int = 0,
    val cleanThreshold: Int = 100,
    val calibrationNote: String = "",
    @ServerTimestamp val lastCleanedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun grindUnitEnum(): GrindUnit = GrindUnit.fromWire(grindUnit)
    fun needsClean(): Boolean = cleanThreshold > 0 && cleanCount >= cleanThreshold
}

@Keep
@IgnoreExtraProperties
data class BrewStation(
    @DocumentId val id: String = "",
    val name: String = "",
    val method: String = BrewMethod.ESPRESSO.wireValue,
    val machineName: String = "",
    val grinderId: String = "",
    val grinderName: String = "",
    val grindUnit: String = GrindUnit.CLICK.wireValue,
    val shotCount: Int = 0,
    val maintenanceThreshold: Int = 50,
    val descalingCount: Int = 0,
    val descalingThreshold: Int = 200,
    val grinderCleanCount: Int = 0,
    val grinderCleanThreshold: Int = 100,
    val grinderCalibrationNote: String = "",
    val photoId: String = "",
    val photoData: String = "",
    @ServerTimestamp val lastCleanedAt: Timestamp? = null,
    @ServerTimestamp val lastDescaledAt: Timestamp? = null,
    @ServerTimestamp val lastGrinderCleanedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun methodEnum(): BrewMethod = BrewMethod.fromWire(method)
    fun grindUnitEnum(): GrindUnit = GrindUnit.fromWire(grindUnit)
    fun hasAnyPhoto(): Boolean = photoId.isNotBlank() || photoData.isNotBlank()
    fun needsGroupClean(): Boolean = maintenanceThreshold > 0 && shotCount >= maintenanceThreshold
    fun needsDescaling(): Boolean = descalingThreshold > 0 && descalingCount >= descalingThreshold
    fun needsGrinderClean(): Boolean = grinderCleanThreshold > 0 && grinderCleanCount >= grinderCleanThreshold
    fun needsMaintenance(): Boolean = needsGroupClean() || needsDescaling() || needsGrinderClean()
    fun resolvedWith(grinder: Grinder?): BrewStation {
        if (grinder == null) return this
        return copy(
            grinderId = grinder.id,
            grinderName = grinder.name.ifBlank { grinderName },
            grindUnit = grinder.grindUnit.ifBlank { grindUnit },
            grinderCleanCount = grinder.cleanCount,
            grinderCleanThreshold = grinder.cleanThreshold,
            grinderCalibrationNote = grinder.calibrationNote,
            lastGrinderCleanedAt = grinder.lastCleanedAt
        )
    }
}

@Keep
@IgnoreExtraProperties
data class Bean(
    @DocumentId val id: String = "",
    val name: String = "",
    val roaster: String = "",
    val method: String = BrewMethod.ESPRESSO.wireValue,
    val stationId: String? = null,
    val roastDate: String = "",
    val initialWeightG: Double = 250.0,
    val remainingWeightG: Double = 250.0,
    val degassingDays: Int = 4,
    val expectedTastingNotes: List<String> = emptyList(),
    val region: String = "",
    val variety: String = "",
    val process: String = "",
    val altitude: String = "",
    val photoId: String = "",
    val photoData: String = "",
    val restockCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun methodEnum(): BrewMethod = BrewMethod.fromWire(method)
    fun expectedNotesEnum(): List<TastingNote> =
        expectedTastingNotes.mapNotNull { TastingNote.fromKey(it) }
    fun hasAnyPhoto(): Boolean = photoId.isNotBlank() || photoData.isNotBlank()
    fun hasOriginInfo(): Boolean =
        region.isNotBlank() || variety.isNotBlank() || process.isNotBlank() || altitude.isNotBlank()
    fun originSummary(): String =
        listOf(region, variety, process, altitude)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" · ")
    fun isEmpty(): Boolean = remainingWeightG <= 0.05
    fun isLowStock(): Boolean = !isEmpty() && remainingWeightG < 40.0
}

@Keep
@IgnoreExtraProperties
data class BrewLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brewerName: String = "",
    val beanId: String = "",
    val stationId: String = "",
    val grinderId: String = "",
    @get:PropertyName("isPinnedSweetSpot")
    @PropertyName("isPinnedSweetSpot")
    val isPinnedSweetSpot: Boolean = false,
    @get:PropertyName("isShared")
    @PropertyName("isShared")
    val isShared: Boolean = false,
    val shareId: String = "",
    val doseG: Double = 18.0,
    val yieldG: Double = 36.0,
    val timeSeconds: Int = 28,
    val grindSetting: Double = 10.0,
    val waterTempC: Double? = null,
    val waterProfile: String = "",
    val equipmentDetail: String = "",
    val tdsPercent: Double? = null,
    val grindPhotoId: String = "",
    val grindPhotoData: String = "",
    val tastingNotes: List<String> = emptyList(),
    val rating: Int = 3,
    val notes: String = "",
    val recommendationKey: String = "",
    val recommendation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun ratio(): Double = if (doseG > 0.0) yieldG / doseG else 0.0
    fun extractionYieldPercent(): Double? {
        val tds = tdsPercent ?: return null
        if (doseG <= 0.0 || yieldG <= 0.0 || tds <= 0.0) return null
        return kotlin.math.round(((yieldG * tds) / doseG) * 100.0) / 100.0
    }
    fun hasBrewDetails(): Boolean =
        waterProfile.isNotBlank() || equipmentDetail.isNotBlank() || (tdsPercent != null && tdsPercent > 0.0)
    fun hasAnyGrindPhoto(): Boolean = grindPhotoId.isNotBlank() || grindPhotoData.isNotBlank()
    fun actualNotesEnum(): List<TastingNote> =
        tastingNotes.mapNotNull { TastingNote.fromKey(it) }
}

@Keep
@IgnoreExtraProperties
data class SharedBrew(
    @DocumentId val id: String = "",
    val shareId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val sourceLogId: String = "",
    val beanName: String = "",
    val beanRoaster: String = "",
    val beanOriginSummary: String = "",
    val method: String = BrewMethod.ESPRESSO.wireValue,
    val machineName: String = "",
    val grinderName: String = "",
    val grindUnit: String = GrindUnit.CLICK.wireValue,
    val doseG: Double = 18.0,
    val yieldG: Double = 36.0,
    val timeSeconds: Int = 28,
    val grindSetting: Double = 10.0,
    val waterTempC: Double? = null,
    val waterProfile: String = "",
    val equipmentDetail: String = "",
    val tdsPercent: Double? = null,
    val tastingNotes: List<String> = emptyList(),
    val rating: Int = 3,
    val notes: String = "",
    @get:PropertyName("isPinnedSweetSpot")
    @PropertyName("isPinnedSweetSpot")
    val isPinnedSweetSpot: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun methodEnum(): BrewMethod = BrewMethod.fromWire(method)
    fun grindUnitEnum(): GrindUnit = GrindUnit.fromWire(grindUnit)
    fun ratio(): Double = if (doseG > 0.0) yieldG / doseG else 0.0
    fun extractionYieldPercent(): Double? {
        val tds = tdsPercent ?: return null
        if (doseG <= 0.0 || yieldG <= 0.0 || tds <= 0.0) return null
        return kotlin.math.round(((yieldG * tds) / doseG) * 100.0) / 100.0
    }
}

object PhotoRequestStatus {
    const val PENDING = "PENDING"
    const val CLAIMED = "CLAIMED"
    const val UNAVAILABLE = "UNAVAILABLE"
}

enum class PhotoVisualState {
    NONE,
    LOCAL_READY,
    LEGACY_BASE64,
    SYNCING,
    UNAVAILABLE
}

@Keep
@IgnoreExtraProperties
data class HouseholdDevice(
    @DocumentId val id: String = "",
    val deviceId: String = "",
    val uid: String = "",
    val platform: String = "android",
    val appVersion: String = "",
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PhotoRelayDoc(
    @DocumentId val id: String = "",
    val photoId: String = "",
    val uploaderUid: String = "",
    val uploaderDeviceId: String = "",
    val dataUri: String = "",
    val targetDeviceIds: List<String> = emptyList(),
    val ackedDeviceIds: List<String> = emptyList(),
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PhotoRequestDoc(
    @DocumentId val id: String = "",
    val photoId: String = "",
    val requesterDeviceIds: List<String> = emptyList(),
    val status: String = PhotoRequestStatus.PENDING,
    val claimDeviceId: String = "",
    val claimExpiresAtMs: Long = 0L,
    val missingConfirmDeviceIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
