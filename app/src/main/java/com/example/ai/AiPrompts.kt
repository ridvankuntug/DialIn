package com.example.ai

import com.example.data.DialInEngine
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewStation
import com.example.data.model.PerkUpFlavorCatalog
import com.example.data.model.TastingNote
import java.util.Locale

data class PromptPair(
    val systemPrompt: String,
    val userPrompt: String
)

object AiPrompts {

    private fun isTurkishLocale(): Boolean =
        Locale.getDefault().language.equals("tr", ignoreCase = true)

    private fun allowedNotesPromptBlock(): String {
        val core = TastingNote.entries.joinToString(", ") { it.key }
        val perkup = PerkUpFlavorCatalog.aromaNotes.joinToString(", ")
        return "Core keys: [$core]. Specialty PerkUp notes: [$perkup]."
    }

    fun buildBeanScanPrompts(): PromptPair {
        val today = DialInEngine.todayIso()
        val system = """
            You are a specialty coffee assistant extracting metadata from a coffee bag label image.
            Return ONLY valid JSON with these exact keys (use null if illegible or absent):
            {
              "name": string|null,
              "roaster": string|null,
              "method": "ESPRESSO"|"FILTER"|null,
              "roastDate": "YYYY-MM-DD"|null,
              "initialWeightG": number|null,
              "degassingDays": integer|null,
              "region": string|null,
              "variety": string|null,
              "process": string|null,
              "altitude": string|null,
              "expectedTastingNotes": string[]
            }
            Rules:
            - Today is $today. Convert dates like "14/12/2026" or "14 Dec" to "YYYY-MM-DD".
            - Convert weight like "1 kg" to 1000, "250g" to 250.
            - For expectedTastingNotes, map ONLY to items from this allowed list (max 6 items): ${allowedNotesPromptBlock()}
            - Output raw JSON only, no markdown fences or explanation.
        """.trimIndent()

        val user = "Extract coffee bean label details from this image into the requested JSON format."
        return PromptPair(system, user)
    }

    fun buildBrewParsePrompts(
        rawText: String,
        activeStation: BrewStation,
        beans: List<Bean>
    ): PromptPair {
        val beanSummary = beans.take(40).joinToString("\n") { bean ->
            "- id=${bean.id} | name=${bean.name} | roaster=${bean.roaster} | method=${bean.method}"
        }
        val system = """
            You extract coffee brew log parameters or roaster recipes from free-form text into JSON.
            Return ONLY valid JSON with these exact keys (use null when not stated):
            {
              "beanId": string|null,
              "doseG": number|null,
              "yieldG": number|null,
              "timeSeconds": integer|null,
              "grindSetting": number|null,
              "waterTempC": number|null,
              "tastingNotes": string[],
              "rating": integer|null,
              "notes": string|null
            }
            Rules:
            - Active station: ${activeStation.name} (${activeStation.methodEnum().wireValue}), machine=${activeStation.machineName}, grinder=${activeStation.grinderName}, grindUnit=${activeStation.grindUnit}.
            - Only set "beanId" if the text clearly matches one of the household beans below; otherwise null.
            - Convert durations like "2:45" or "2 dk 30 sn" to total seconds (e.g., 165).
            - Convert "1:2" ratio if doseG is known (e.g. 18g at 1:2 -> yieldG=36).
            - For tastingNotes, choose ONLY matching tags from: ${allowedNotesPromptBlock()}
            - rating must be an integer 1..5 only if explicitly expressed, else null.
            - Put any extra pour steps, bloom details, or qualitative remarks in "notes".
            - Output raw JSON only.
        """.trimIndent()

        val user = """
            Household beans:
            ${beanSummary.ifBlank { "(none)" }}

            User text / recipe:
            $rawText
        """.trimIndent()
        return PromptPair(system, user)
    }

    internal fun grinderCalibrationNote(grinderName: String?, grindUnit: String?): String? {
        val normalized = grinderName.orEmpty()
            .lowercase(Locale.US)
            .replace(Regex("[\\s_-]+"), "")
        if (normalized.isBlank()) return null
        val isMolentG50 = normalized.contains("molentg50") ||
            (normalized.contains("molent") && normalized.contains("g50")) ||
            normalized == "g50+" ||
            normalized == "g50plus"
        if (!isMolentG50) return null
        val unitLabel = grindUnit?.takeIf { it.isNotBlank() } ?: "click"
        return """
            Grinder Calibration Reference (Molent G50 / G50+ — proportional fallback when user logs lack a closer baseline):
            - Never output raw Comandante C40 click values for Molent G50/G50+. Because Molent G50/G50+ advances 0.07 mm (70 µm) per click (16 clicks/turn) with a nonlinear burr-opening slope, scale continuously relative to C40 rather than using rigid boxes:
              • Tight/near-zero (C40 ≤ 10): ~55%-65% of C40 (×0.60, e.g., C40 10 -> ~6 $unitLabel).
              • Transition zone (C40 11-17): multiplier ramps smoothly from ~0.65× up to ~1.55×.
              • Medium/Filter & Pour-Over (C40 18-26): +45% to +65% (×1.45-1.65, center ~1.55×; e.g., C40 20-24 -> ~31-37 $unitLabel; step ratio ~1.55 Molent clicks per 1 C40 click).
              • Coarse (C40 ≥ 28): ~+50% to +55% (×1.50-1.55, e.g., C40 32 -> ~48-50 $unitLabel).
            - Allow ±2-3 $unitLabel tolerance for individual zero-point calibration; always prioritize the user's own logged grind settings first and adjust proportionally (±1-3 $unitLabel for fine dial-in, ±4-6 for larger shifts).
        """.trimIndent()
    }

    fun buildStarterRecipePrompts(
        bean: Bean,
        station: BrewStation
    ): PromptPair {
        val lang = if (isTurkishLocale()) "Turkish" else "English"
        val resting = DialInEngine.calculateRestingStatus(bean)
        val grinderLabel = station.grinderName.ifBlank { "Unspecified" }
        val calibrationBlock = grinderCalibrationNote(station.grinderName, station.grindUnit)
            ?.let { "\n            $it" }
            .orEmpty()
        val system = """
            You are an expert specialty coffee barista suggesting a practical starter dial-in recipe.
            Respond in $lang.
            Return ONLY valid JSON with exact keys:
            {
              "doseG": number,
              "yieldG": number,
              "timeSeconds": integer,
              "grindHint": string,
              "waterTempC": number|null,
              "rationale": string
            }
            Rules:
            - Tailor doseG, yieldG, timeSeconds, waterTempC, and grindHint strictly to the station method (${station.methodEnum().wireValue}), machine (${station.machineName}), and exact grinder ($grinderLabel, unit=${station.grindUnit}).
            - Never default to Comandante C40 click numbers unless the station grinder is actually a Comandante.
            - Note that users may brew filter beans on an espresso machine or vice versa depending on active station method.
            - Keep "grindHint" concise (max 70 chars) with a practical starting setting calibrated for $grinderLabel (${station.grindUnit}).
            - Keep "rationale" concise (1-2 clear sentences referencing bean roast age/origin/process).
            - Output raw JSON only.$calibrationBlock
        """.trimIndent()

        val user = """
            Station: ${station.name} | Method: ${station.method} | Machine: ${station.machineName} | Grinder: $grinderLabel (${station.grindUnit})
            Bean: ${bean.name} by ${bean.roaster}
            Roast date: ${bean.roastDate} (${resting.daysSinceRoast} days since roast, degassing target ${bean.degassingDays} days)
            Origin: ${bean.originSummary().ifBlank { "Unspecified" }}
            Expected notes: ${bean.expectedTastingNotes.joinToString(", ").ifBlank { "Unspecified" }}
        """.trimIndent()
        return PromptPair(system, user)
    }

    fun buildCoachPrompts(
        bean: Bean,
        station: BrewStation?,
        recentLogs: List<BrewLog>
    ): PromptPair {
        val lang = if (isTurkishLocale()) "Turkish" else "English"
        val resting = DialInEngine.calculateRestingStatus(bean)
        val grinderLabel = station?.grinderName?.ifBlank { "Unspecified" } ?: "Unspecified"
        val grindUnitLabel = station?.grindUnit ?: "steps/clicks"
        val calibrationBlock = grinderCalibrationNote(station?.grinderName, station?.grindUnit)
            ?.let { "\n            $it" }
            .orEmpty()
        val logsBlock = recentLogs.take(6).mapIndexed { index, log ->
            val temp = log.waterTempC?.let { "${DialInEngine.formatNumber(it)}C" } ?: "-"
            val notes = log.tastingNotes.joinToString(", ").ifBlank { "-" }
            val remark = log.notes.take(80).ifBlank { "-" }
            "#${index + 1} (most recent=1): ${DialInEngine.formatNumber(log.doseG)}g -> ${DialInEngine.formatNumber(log.yieldG)}g " +
                "(${DialInEngine.formatRatio(log.ratio())}), ${log.timeSeconds}s, grind=${DialInEngine.formatNumber(log.grindSetting)}, " +
                "temp=$temp, rating=${log.rating}/5, sweetSpot=${log.isPinnedSweetSpot}, taste=[$notes], note=$remark"
        }.joinToString("\n")

        val system = """
            You are an expert specialty coffee dial-in coach analyzing real brew telemetry.
            Respond in $lang.
            Return ONLY valid JSON with exact keys:
            {
              "headline": string,
              "advice": string,
              "suggestedTweak": string
            }
            Rules:
            - Compare the latest brew with earlier brews of this bean to identify trends (e.g. grind shifts, extraction speed, resting/degassing age).
            - Reference concrete numbers calibrated strictly to the user's grinder ($grinderLabel) and unit ($grindUnitLabel) as well as their logged grind numbers — never assume Comandante C40 click values unless the grinder is a Comandante.
            - Keep "headline" under 65 chars, "advice" 2-3 clear actionable sentences, and "suggestedTweak" a 1-line summary (e.g., "Öğütme -1 klik · Sıcaklık 94°C").
            - Output raw JSON only.$calibrationBlock
        """.trimIndent()

        val user = """
            Active Station: ${station?.let { "${it.name} | ${it.method} | ${it.machineName} / $grinderLabel (${it.grindUnit})" } ?: "Unspecified"}
            Bean: ${bean.name} (${bean.roaster}) | Bean Method: ${bean.method}
            Roast Date: ${bean.roastDate} (${resting.daysSinceRoast} days old; degassing=${bean.degassingDays}d)
            Origin/Process: ${bean.originSummary().ifBlank { "Unspecified" }}
            Expected Tasting Notes: ${bean.expectedTastingNotes.joinToString(", ").ifBlank { "Unspecified" }}
            Recent Brews (newest first):
            ${logsBlock.ifBlank { "No brew logs yet." }}
        """.trimIndent()
        return PromptPair(system, user)
    }
}
