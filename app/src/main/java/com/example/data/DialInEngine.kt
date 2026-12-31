package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.data.model.TastingNote
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class DialInResult(
    val key: String,
    val message: String
)

data class BeanRestingStatus(
    val isResting: Boolean,
    val daysLeft: Int,
    val daysSinceRoast: Int
)

data class BrewShiftSummary(
    val fromLabel: String,
    val toLabel: String,
    val paramChange: String,
    val tasteChange: String,
    val ratingDelta: Int
)

object DialInEngine {

    const val ESPRESSO_MIN_RATIO = 1.8
    const val ESPRESSO_MAX_RATIO = 2.5
    const val ESPRESSO_MIN_TIME = 22
    const val ESPRESSO_MAX_TIME = 34

    const val FILTER_MIN_RATIO = 15.0
    const val FILTER_MAX_RATIO = 17.0
    const val FILTER_MIN_TIME = 150
    const val FILTER_MAX_TIME = 210

    fun calculateRatio(doseG: Double, yieldG: Double): Double =
        if (doseG > 0.0) yieldG / doseG else 0.0

    fun calculateLockedYield(doseG: Double, targetRatio: Double): Double =
        roundTo2((doseG * targetRatio).coerceIn(1.0, 3000.0))

    fun calculateLockedDose(
        yieldG: Double,
        targetRatio: Double,
        fallbackDoseG: Double = 0.5
    ): Double =
        if (targetRatio > 0.0) roundTo2((yieldG / targetRatio).coerceIn(0.5, 200.0))
        else roundTo2(fallbackDoseG.coerceIn(0.5, 200.0))

    fun formatRatio(ratio: Double): String =
        if (ratio >= 10.0) String.format(Locale.US, "1:%.1f", ratio)
        else String.format(Locale.US, "1:%.2f", ratio)

    fun roundTo2(value: Double): Double =
        kotlin.math.round(value * 100.0) / 100.0

    fun formatNumber(value: Double): String {
        val rounded = roundTo2(value)
        if (kotlin.math.abs(rounded) < 0.0001) return "0"
        val formatted = String.format(Locale.US, "%.2f", rounded)
        return formatted.trimEnd('0').trimEnd('.')
    }

    /**
     * Filters manual numeric entry to allow digits plus a single '.' or ',' decimal separator
     * with at most 2 fractional digits.
     */
    fun sanitizeDecimalInput(raw: String, allowDecimals: Boolean = true): String {
        if (!allowDecimals) return raw.filter(Char::isDigit)
        val normalized = raw.replace(',', '.')
        val sb = StringBuilder()
        var hasDot = false
        var decimalsCount = 0
        for (ch in normalized) {
            when {
                ch.isDigit() -> {
                    if (!hasDot) {
                        sb.append(ch)
                    } else if (decimalsCount < 2) {
                        sb.append(ch)
                        decimalsCount++
                    }
                }
                ch == '.' && !hasDot -> {
                    if (sb.isEmpty()) sb.append('0')
                    sb.append('.')
                    hasDot = true
                }
            }
        }
        return sb.toString()
    }

    fun parseDecimalInput(raw: String): Double? =
        raw.trim().replace(',', '.').toDoubleOrNull()

    fun calculateExtractionYield(
        doseG: Double,
        yieldG: Double,
        tdsPercent: Double?
    ): Double? {
        val tds = tdsPercent ?: return null
        if (doseG <= 0.0 || yieldG <= 0.0 || tds <= 0.0 || tds > 25.0) return null
        return roundTo2((yieldG * tds) / doseG)
    }

    /**
     * Extracts a practical grind setting from free-form AI hint text.
     * Supports ranges like "31-37 click" (returns midpoint 34.0) or single values like "2.5 step".
     */
    fun extractSuggestedGrindSetting(hint: String): Double? {
        val trimmed = hint.trim()
        if (trimmed.isEmpty()) return null
        val rangeMatch = Regex("""(\d+(?:[.,]\d+)?)\s*[-–—~]\s*(\d+(?:[.,]\d+)?)""").find(trimmed)
        if (rangeMatch != null) {
            val a = parseDecimalInput(rangeMatch.groupValues[1])
            val b = parseDecimalInput(rangeMatch.groupValues[2])
            if (a != null && b != null) {
                return roundTo2(((a + b) / 2.0).coerceIn(0.0, 5000.0))
            }
        }
        val singleMatch = Regex("""(\d+(?:[.,]\d+)?)""").find(trimmed) ?: return null
        val value = parseDecimalInput(singleMatch.groupValues[1]) ?: return null
        return roundTo2(value.coerceIn(0.0, 5000.0))
    }

    fun formatDuration(seconds: Int): String =
        if (seconds >= 120) {
            val m = seconds / 60
            val s = seconds % 60
            String.format(Locale.US, "%d:%02d", m, s)
        } else {
            "$seconds sn"
        }

    fun evaluate(
        context: Context,
        method: BrewMethod,
        doseG: Double,
        yieldG: Double,
        timeSeconds: Int,
        tastingNotes: List<TastingNote>,
        rating: Int,
        waterTempC: Double? = null
    ): DialInResult {
        val ratio = calculateRatio(doseG, yieldG)
        val hasSour = TastingNote.SOUR in tastingNotes || TastingNote.SALTY in tastingNotes
        val hasBitter = TastingNote.BITTER in tastingNotes
        val hasDry = TastingNote.DRY in tastingNotes || TastingNote.ASTRINGENT in tastingNotes
        val hasWatery = TastingNote.WATERY in tastingNotes
        val hasSweetOrBalanced =
            TastingNote.BALANCED in tastingNotes ||
                TastingNote.SWEET in tastingNotes ||
                TastingNote.CLEAN in tastingNotes

        return if (method == BrewMethod.ESPRESSO) {
            when {
                timeSeconds < ESPRESSO_MIN_TIME && hasSour ->
                    DialInResult("rec_espresso_fast_sour", context.getString(R.string.rec_espresso_fast_sour))
                timeSeconds < ESPRESSO_MIN_TIME && hasWatery ->
                    DialInResult("rec_espresso_fast_watery", context.getString(R.string.rec_espresso_fast_watery))
                timeSeconds < ESPRESSO_MIN_TIME ->
                    DialInResult("rec_espresso_fast", context.getString(R.string.rec_espresso_fast, timeSeconds))
                timeSeconds > ESPRESSO_MAX_TIME && (hasBitter || hasDry) ->
                    DialInResult("rec_espresso_slow_bitter", context.getString(R.string.rec_espresso_slow_bitter))
                timeSeconds > ESPRESSO_MAX_TIME ->
                    DialInResult("rec_espresso_slow", context.getString(R.string.rec_espresso_slow, timeSeconds))
                ratio > ESPRESSO_MAX_RATIO && (hasBitter || hasDry) ->
                    DialInResult("rec_espresso_high_ratio_bitter", context.getString(R.string.rec_espresso_high_ratio_bitter))
                ratio < ESPRESSO_MIN_RATIO && hasSour ->
                    DialInResult("rec_espresso_low_ratio_sour", context.getString(R.string.rec_espresso_low_ratio_sour))
                hasSour && waterTempC != null && waterTempC >= 95.0 ->
                    DialInResult("rec_espresso_sour_high_temp", context.getString(R.string.rec_espresso_sour_high_temp, formatNumber(waterTempC)))
                hasSour && waterTempC != null && waterTempC <= 91.5 ->
                    DialInResult("rec_espresso_sour_low_temp", context.getString(R.string.rec_espresso_sour_low_temp, formatNumber(waterTempC)))
                hasSour ->
                    DialInResult("rec_espresso_sour_balanced_time", context.getString(R.string.rec_espresso_sour_balanced_time))
                (hasBitter || hasDry) && waterTempC != null && waterTempC >= 94.0 ->
                    DialInResult("rec_espresso_bitter_high_temp", context.getString(R.string.rec_espresso_bitter_high_temp, formatNumber(waterTempC)))
                hasBitter || hasDry ->
                    DialInResult("rec_espresso_bitter_balanced_time", context.getString(R.string.rec_espresso_bitter_balanced_time))
                rating >= 4 && hasSweetOrBalanced ->
                    DialInResult("rec_espresso_sweet_spot", context.getString(R.string.rec_espresso_sweet_spot))
                else ->
                    DialInResult("rec_espresso_keep", context.getString(R.string.rec_espresso_keep))
            }
        } else {
            when {
                timeSeconds < FILTER_MIN_TIME && hasSour ->
                    DialInResult("rec_filter_fast_sour", context.getString(R.string.rec_filter_fast_sour))
                timeSeconds < FILTER_MIN_TIME && hasWatery ->
                    DialInResult("rec_filter_fast_watery", context.getString(R.string.rec_filter_fast_watery))
                timeSeconds < FILTER_MIN_TIME ->
                    DialInResult("rec_filter_fast", context.getString(R.string.rec_filter_fast))
                timeSeconds > FILTER_MAX_TIME && (hasBitter || hasDry) ->
                    DialInResult("rec_filter_slow_bitter", context.getString(R.string.rec_filter_slow_bitter))
                timeSeconds > FILTER_MAX_TIME ->
                    DialInResult("rec_filter_slow", context.getString(R.string.rec_filter_slow))
                ratio > FILTER_MAX_RATIO && hasWatery ->
                    DialInResult("rec_filter_high_ratio_watery", context.getString(R.string.rec_filter_high_ratio_watery))
                ratio < FILTER_MIN_RATIO && (hasBitter || hasDry) ->
                    DialInResult("rec_filter_low_ratio_heavy", context.getString(R.string.rec_filter_low_ratio_heavy))
                hasSour && waterTempC != null && waterTempC >= 96.0 ->
                    DialInResult("rec_filter_sour_high_temp", context.getString(R.string.rec_filter_sour_high_temp, formatNumber(waterTempC)))
                hasSour && waterTempC != null && waterTempC <= 91.5 ->
                    DialInResult("rec_filter_sour_low_temp", context.getString(R.string.rec_filter_sour_low_temp, formatNumber(waterTempC)))
                hasSour ->
                    DialInResult("rec_filter_sour_balanced_time", context.getString(R.string.rec_filter_sour_balanced_time))
                (hasBitter || hasDry) && waterTempC != null && waterTempC >= 95.0 ->
                    DialInResult("rec_filter_bitter_high_temp", context.getString(R.string.rec_filter_bitter_high_temp, formatNumber(waterTempC)))
                hasBitter || hasDry ->
                    DialInResult("rec_filter_bitter_balanced_time", context.getString(R.string.rec_filter_bitter_balanced_time))
                rating >= 4 && hasSweetOrBalanced ->
                    DialInResult("rec_filter_sweet_spot", context.getString(R.string.rec_filter_sweet_spot))
                else ->
                    DialInResult("rec_filter_keep", context.getString(R.string.rec_filter_keep))
            }
        }
    }

    fun calculateRestingStatus(bean: Bean, nowMillis: Long = System.currentTimeMillis()): BeanRestingStatus {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val roastDate = runCatching { sdf.parse(bean.roastDate) }.getOrNull()
            ?: return BeanRestingStatus(isResting = false, daysLeft = 0, daysSinceRoast = bean.degassingDays)

        val calNow = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMs = calNow.timeInMillis - roastDate.time
        val daysSince = TimeUnit.MILLISECONDS.toDays(diffMs).toInt().coerceAtLeast(0)
        val daysLeft = (bean.degassingDays - daysSince).coerceAtLeast(0)
        return BeanRestingStatus(
            isResting = daysLeft > 0,
            daysLeft = daysLeft,
            daysSinceRoast = daysSince
        )
    }

    fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun isValidIsoDate(dateStr: String): Boolean {
        if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(dateStr)) return false
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        return runCatching { sdf.parse(dateStr) != null }.getOrDefault(false)
    }

    fun formatTimestamp(tsMillis: Long): String =
        SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(Date(tsMillis))

    fun formatDateShort(tsMillis: Long): String =
        SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(tsMillis))

    /**
     * Returns the most recent brew log recorded on the given station.
     * Ties and null timestamps preserve the original list order (DESC stream order).
     */
    fun latestLogForStation(stationId: String, logs: List<BrewLog>): BrewLog? {
        if (stationId.isBlank()) return null
        return logs
            .filter { it.stationId == stationId }
            .maxByOrNull { it.createdAt?.toDate()?.time ?: Long.MIN_VALUE }
    }

    /**
     * Returns the most recent brew log made using the given shared grinder.
     * Matches either explicit log.grinderId or legacy logs whose station links to grinderId.
     */
    fun latestLogForGrinder(
        grinderId: String,
        stations: List<BrewStation>,
        logs: List<BrewLog>
    ): BrewLog? {
        if (grinderId.isBlank()) return null
        val linkedStationIds = stations.asSequence()
            .filter { it.grinderId == grinderId }
            .map { it.id }
            .toSet()
        return logs
            .filter { log ->
                log.grinderId == grinderId ||
                    (log.grinderId.isBlank() && log.stationId in linkedStationIds)
            }
            .maxByOrNull { it.createdAt?.toDate()?.time ?: Long.MIN_VALUE }
    }

    /**
     * Resolves the most recent brew log reflecting where the grinder dial currently sits:
     * uses shared grinder history when linked, falling back to station-only logs for legacy stations.
     */
    fun latestLogForStationOrGrinder(
        station: BrewStation,
        stations: List<BrewStation>,
        logs: List<BrewLog>
    ): BrewLog? {
        if (station.grinderId.isNotBlank()) {
            val grinderLog = latestLogForGrinder(station.grinderId, stations, logs)
            if (grinderLog != null) return grinderLog
        }
        return latestLogForStation(station.id, logs)
    }

    /**
     * Maps a grinder setting onto a 0..1 dial sweep position scaled to practical ranges per unit.
     */
    fun grinderDialFraction(grindSetting: Double, unit: GrindUnit): Float {
        if (grindSetting <= 0.0) return 0f
        val fraction = when (unit) {
            GrindUnit.CLICK -> grindSetting / 60.0
            GrindUnit.STEP -> grindSetting / 40.0
            GrindUnit.NUMBER -> grindSetting / 20.0
            GrindUnit.MICRON -> (grindSetting - 100.0) / 1400.0
        }
        return fraction.coerceIn(0.0, 1.0).toFloat()
    }

    /**
     * Generates concise Turkish cause-and-effect summaries comparing consecutive brews
     * of the same bean so the user sees what parameter change shifted the cup flavor.
     */
    fun buildShiftSummaries(
        context: Context,
        chronologicalLogs: List<BrewLog>
    ): List<BrewShiftSummary> {
        if (chronologicalLogs.size < 2) return emptyList()
        val summaries = mutableListOf<BrewShiftSummary>()
        for (i in 1 until chronologicalLogs.size) {
            val prev = chronologicalLogs[i - 1]
            val curr = chronologicalLogs[i]
            val parts = mutableListOf<String>()

            val grindDiff = curr.grindSetting - prev.grindSetting
            if (abs(grindDiff) >= 0.01) {
                parts.add("Öğütme ${formatNumber(prev.grindSetting)} → ${formatNumber(curr.grindSetting)}")
            }
            val doseDiff = curr.doseG - prev.doseG
            if (abs(doseDiff) >= 0.01) {
                val sign = if (doseDiff > 0) "+" else ""
                parts.add("Doz $sign${formatNumber(doseDiff)}g")
            }
            val timeDiff = curr.timeSeconds - prev.timeSeconds
            if (timeDiff != 0) {
                val sign = if (timeDiff > 0) "+" else ""
                parts.add("Süre $sign$timeDiff sn")
            }
            if (parts.isEmpty()) {
                val ratioDiff = curr.ratio() - prev.ratio()
                if (abs(ratioDiff) >= 0.05) {
                    parts.add("Oran ${formatRatio(prev.ratio())} → ${formatRatio(curr.ratio())}")
                } else {
                    parts.add("Aynı parametrelerle tekrar")
                }
            }

            val prevNotes = prev.actualNotesEnum().toSet()
            val currNotes = curr.actualNotesEnum().toSet()
            val added = currNotes - prevNotes
            val removed = prevNotes - currNotes

            val tasteChange = when {
                TastingNote.BITTER in added && TastingNote.BITTER !in prevNotes ->
                    "Tat acılaştı"
                TastingNote.ASTRINGENT in added && TastingNote.ASTRINGENT !in prevNotes ->
                    "Burukluk arttı"
                TastingNote.SOUR in added && TastingNote.SOUR !in prevNotes ->
                    "Tat ekşileşti"
                TastingNote.SALTY in added && TastingNote.SALTY !in prevNotes ->
                    "Tuzlu/az çözünmüş tat belirdi"
                TastingNote.DRY in added ->
                    "Bitiş daha kuru oldu"
                TastingNote.SHARP in added ->
                    "Keskinlik arttı"
                TastingNote.MUDDY in added ->
                    "Fincan bulanıklaştı"
                TastingNote.FLAT in added ->
                    "Tat profili sönükleşti"
                TastingNote.WATERY in added ->
                    "Gövde daha sulu oldu"
                TastingNote.BALANCED in added &&
                    (TastingNote.SOUR in removed || TastingNote.BITTER in removed || TastingNote.ASTRINGENT in removed) ->
                    "Ekşi/acı azaldı, fincan dengelendi"
                TastingNote.CLEAN in added ->
                    "Bitiş daha temiz oldu"
                TastingNote.FULL_BODIED in added ->
                    "Gövde belirgin arttı"
                TastingNote.CREAMY in added ->
                    "Kremamsı doku öne çıktı"
                TastingNote.SILKY in added ->
                    "Doku daha ipeksi oldu"
                TastingNote.SYRUPY in added ->
                    "Şurupsu yoğunluk arttı"
                TastingNote.BRIGHT in added ->
                    "Canlı asidite öne çıktı"
                TastingNote.LINGERING in added ->
                    "Bitiş daha uzun ve kalıcı oldu"
                TastingNote.SWEET in added ->
                    "Tatlılık belirgin arttı"
                TastingNote.FRUITY in added ->
                    "Meyvemsi notalar açıldı"
                TastingNote.CHOCOLATE in added ->
                    "Çikolatamsı gövde öne çıktı"
                curr.rating > prev.rating ->
                    "Genel puan yükseldi (${prev.rating} → ${curr.rating})"
                curr.rating < prev.rating ->
                    "Genel puan düştü (${prev.rating} → ${curr.rating})"
                else ->
                    "Tat profili benzer kaldı"
            }

            val fromLabel = "#$i"
            val toLabel = "#${i + 1}"
            summaries.add(
                BrewShiftSummary(
                    fromLabel = fromLabel,
                    toLabel = toLabel,
                    paramChange = parts.joinToString(" · "),
                    tasteChange = tasteChange,
                    ratingDelta = curr.rating - prev.rating
                )
            )
        }
        return summaries.reversed()
    }
}
