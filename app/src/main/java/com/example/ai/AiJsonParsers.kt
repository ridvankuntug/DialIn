package com.example.ai

import com.example.data.DialInEngine
import com.example.data.model.Bean
import com.example.data.model.BrewMethod
import com.example.data.model.PerkUpFlavorCatalog
import com.example.data.model.TastingNote
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object AiJsonParsers {

    private val PERKUP_SYNONYMS: Map<String, String> = mapOf(
        "bergamot" to "Bergamot",
        "lemon blossom" to "Limon Çiçeği",
        "peach" to "Şeftali",
        "blackcurrant" to "Frenk Üzümü",
        "currant" to "Frenk Üzümü",
        "red currant" to "Frenk Üzümü",
        "citrus" to "Narenciye",
        "oolong" to "Oolong Çayı",
        "oolong tea" to "Oolong Çayı",
        "floral" to "Çiçeksi",
        "jasmine" to "Çiçeksi",
        "honey" to "Bal",
        "red apple" to "Kırmızı Elma",
        "apple" to "Kırmızı Elma",
        "mandarin" to "Mandalina",
        "tangerine" to "Mandalina",
        "pineapple" to "Ananas",
        "cane sugar" to "Şeker Kamışı",
        "brown sugar" to "Şeker Kamışı",
        "plum" to "Erik",
        "pear" to "Armut",
        "apricot" to "Kayısı",
        "milk chocolate" to "Sütlü Çikolata",
        "cocoa" to "Sütlü Çikolata",
        "dark chocolate" to "Bitter Çikolata",
        "caramel" to "Karamel",
        "toffee" to "Karamel",
        "butterscotch" to "Karamel",
        "hazelnut" to "Fındık",
        "nutty" to "Fındık",
        "almond" to "Fındık",
        "orange peel" to "Portakal Kabuğu",
        "orange zest" to "Portakal Kabuğu",
        "orange" to "Portakal Kabuğu",
        "lemon" to "Hafif Limon",
        "dark berry" to "Koyu Meyve",
        "berry" to "Koyu Meyve",
        "blackberry" to "Koyu Meyve",
        "blueberry" to "Koyu Meyve",
        "earthy" to "Toprak",
        "cedar" to "Sedir Ağacı",
        "spicy" to "Baharatlı",
        "spice" to "Baharatlı",
        "tomato" to "Domates"
    )

    private val CORE_SYNONYMS: Map<String, String> = mapOf(
        "acı" to TastingNote.BITTER.key,
        "bitter" to TastingNote.BITTER.key,
        "ekşi" to TastingNote.SOUR.key,
        "sour" to TastingNote.SOUR.key,
        "asidik" to TastingNote.SOUR.key,
        "tuzlu" to TastingNote.SALTY.key,
        "salty" to TastingNote.SALTY.key,
        "buruk" to TastingNote.ASTRINGENT.key,
        "astringent" to TastingNote.ASTRINGENT.key,
        "kuru" to TastingNote.DRY.key,
        "dry" to TastingNote.DRY.key,
        "keskin" to TastingNote.SHARP.key,
        "sharp" to TastingNote.SHARP.key,
        "sulu" to TastingNote.WATERY.key,
        "watery" to TastingNote.WATERY.key,
        "thin" to TastingNote.WATERY.key,
        "bulanık" to TastingNote.MUDDY.key,
        "çamurlu" to TastingNote.MUDDY.key,
        "muddy" to TastingNote.MUDDY.key,
        "sönük" to TastingNote.FLAT.key,
        "düz" to TastingNote.FLAT.key,
        "flat" to TastingNote.FLAT.key,
        "hollow" to TastingNote.FLAT.key,
        "gövdeli" to TastingNote.FULL_BODIED.key,
        "dolgun gövdeli" to TastingNote.FULL_BODIED.key,
        "full-bodied" to TastingNote.FULL_BODIED.key,
        "full bodied" to TastingNote.FULL_BODIED.key,
        "full body" to TastingNote.FULL_BODIED.key,
        "heavy body" to TastingNote.FULL_BODIED.key,
        "kremamsı" to TastingNote.CREAMY.key,
        "creamy" to TastingNote.CREAMY.key,
        "ipeksi" to TastingNote.SILKY.key,
        "kadifemsi" to TastingNote.SILKY.key,
        "silky" to TastingNote.SILKY.key,
        "velvety" to TastingNote.SILKY.key,
        "şurupsi" to TastingNote.SYRUPY.key,
        "şurupsu" to TastingNote.SYRUPY.key,
        "syrupy" to TastingNote.SYRUPY.key,
        "canlı asidite" to TastingNote.BRIGHT.key,
        "parlak asidite" to TastingNote.BRIGHT.key,
        "canlı" to TastingNote.BRIGHT.key,
        "bright" to TastingNote.BRIGHT.key,
        "bright acidity" to TastingNote.BRIGHT.key,
        "temiz bitiş" to TastingNote.CLEAN.key,
        "temiz" to TastingNote.CLEAN.key,
        "berrak" to TastingNote.CLEAN.key,
        "clean" to TastingNote.CLEAN.key,
        "clean finish" to TastingNote.CLEAN.key,
        "uzun bitiş" to TastingNote.LINGERING.key,
        "kalıcı bitiş" to TastingNote.LINGERING.key,
        "lingering" to TastingNote.LINGERING.key,
        "lingering finish" to TastingNote.LINGERING.key,
        "çikolata" to TastingNote.CHOCOLATE.key,
        "çikolatamsı" to TastingNote.CHOCOLATE.key,
        "chocolate" to TastingNote.CHOCOLATE.key,
        "chocolatey" to TastingNote.CHOCOLATE.key,
        "meyve" to TastingNote.FRUITY.key,
        "meyvemsi" to TastingNote.FRUITY.key,
        "fruity" to TastingNote.FRUITY.key,
        "tatlı" to TastingNote.SWEET.key,
        "sweet" to TastingNote.SWEET.key,
        "dengeli" to TastingNote.BALANCED.key,
        "balanced" to TastingNote.BALANCED.key
    )

    fun extractJsonObject(raw: String): JSONObject {
        val trimmed = raw.trim()
        val unwrapped = if (trimmed.startsWith("```")) {
            val firstNewline = trimmed.indexOf('\n')
            val lastFence = trimmed.lastIndexOf("```")
            if (firstNewline > 0 && lastFence > firstNewline) {
                trimmed.substring(firstNewline + 1, lastFence).trim()
            } else {
                trimmed.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            }
        } else {
            trimmed
        }

        val start = unwrapped.indexOf('{')
        val end = unwrapped.lastIndexOf('}')
        val slice = if (start >= 0 && end > start) unwrapped.substring(start, end + 1) else unwrapped
        return JSONObject(slice)
    }

    fun normalizeTastingNotes(rawNotes: List<String>): List<String> {
        val perkupByLower = PerkUpFlavorCatalog.aromaNotes.associateBy { it.lowercase(Locale.forLanguageTag("tr")) }
        val result = linkedSetOf<String>()
        for (raw in rawNotes) {
            val cleaned = raw.trim()
            if (cleaned.isEmpty()) continue
            val lowerEn = cleaned.lowercase(Locale.US)
            val lowerTr = cleaned.lowercase(Locale.forLanguageTag("tr"))

            val mappedCore = TastingNote.fromKey(cleaned)?.key
                ?: CORE_SYNONYMS[lowerTr]
                ?: CORE_SYNONYMS[lowerEn]
            if (mappedCore != null) {
                result.add(mappedCore)
                continue
            }

            val mappedPerkUp = perkupByLower[lowerTr]
                ?: PERKUP_SYNONYMS[lowerEn]
                ?: PerkUpFlavorCatalog.aromaNotes.firstOrNull {
                    lowerTr.contains(it.lowercase(Locale.forLanguageTag("tr"))) ||
                        lowerEn.contains(it.lowercase(Locale.US))
                }
            if (mappedPerkUp != null) {
                result.add(mappedPerkUp)
            }
        }
        return result.take(PerkUpFlavorCatalog.MAX_SELECTED_NOTES)
    }

    fun parseScannedBeanLabel(raw: String): ScannedBeanLabel {
        val obj = extractJsonObject(raw)
        val methodStr = obj.optNullableString("method")
        val method = when {
            methodStr.equals("ESPRESSO", ignoreCase = true) -> BrewMethod.ESPRESSO
            methodStr.equals("FILTER", ignoreCase = true) ||
                methodStr.equals("POUR_OVER", ignoreCase = true) ||
                methodStr.equals("FILTRE", ignoreCase = true) -> BrewMethod.FILTER
            else -> null
        }
        val roastDateRaw = obj.optNullableString("roastDate")?.trim().orEmpty()
        val validDate = roastDateRaw.takeIf { DialInEngine.isValidIsoDate(it) }
        val weight = obj.optNullableDouble("initialWeightG")?.takeIf { it in 20.0..10000.0 }
        val degassing = obj.optNullableInt("degassingDays")?.takeIf { it in 0..45 }
        val rawNotes = obj.optStringArray("expectedTastingNotes")

        return ScannedBeanLabel(
            name = obj.optNullableString("name")?.take(80),
            roaster = obj.optNullableString("roaster")?.take(80),
            method = method,
            roastDate = validDate,
            initialWeightG = weight,
            degassingDays = degassing,
            region = obj.optNullableString("region")?.take(80),
            variety = obj.optNullableString("variety")?.take(80),
            process = obj.optNullableString("process")?.take(80),
            altitude = obj.optNullableString("altitude")?.take(40),
            expectedTastingNotes = normalizeTastingNotes(rawNotes)
        )
    }

    fun parseBrewInput(raw: String, availableBeans: List<Bean>): ParsedBrewInput {
        val obj = extractJsonObject(raw)
        val rawBeanId = obj.optNullableString("beanId")?.trim()
        val matchedBeanId = rawBeanId?.takeIf { id -> availableBeans.any { it.id == id } }
        val dose = obj.optNullableDouble("doseG")?.takeIf { it in 0.5..200.0 }?.let(DialInEngine::roundTo2)
        val yieldG = obj.optNullableDouble("yieldG")?.takeIf { it in 1.0..3000.0 }?.let(DialInEngine::roundTo2)
        val timeSeconds = obj.optNullableInt("timeSeconds")?.takeIf { it in 1..1200 }
        val grind = obj.optNullableDouble("grindSetting")?.takeIf { it in 0.0..5000.0 }?.let(DialInEngine::roundTo2)
        val temp = obj.optNullableDouble("waterTempC")?.takeIf { it in 60.0..100.0 }?.let(DialInEngine::roundTo2)
        val notes = normalizeTastingNotes(obj.optStringArray("tastingNotes"))
        val rating = obj.optNullableInt("rating")?.takeIf { it in 1..5 }
        val textNote = obj.optNullableString("notes")?.trim()?.take(500)

        return ParsedBrewInput(
            beanId = matchedBeanId,
            doseG = dose,
            yieldG = yieldG,
            timeSeconds = timeSeconds,
            grindSetting = grind,
            waterTempC = temp,
            tastingNotes = notes,
            rating = rating,
            notes = textNote
        )
    }

    fun parseStarterRecipe(raw: String, fallbackMethod: BrewMethod): StarterRecipeSuggestion {
        val obj = extractJsonObject(raw)
        val defaultDose = if (fallbackMethod == BrewMethod.ESPRESSO) 18.0 else 15.0
        val defaultYield = if (fallbackMethod == BrewMethod.ESPRESSO) 36.0 else 240.0
        val defaultTime = if (fallbackMethod == BrewMethod.ESPRESSO) 28 else 180

        val dose = (obj.optNullableDouble("doseG") ?: defaultDose)
            .coerceIn(0.5, 200.0)
            .let(DialInEngine::roundTo2)
        val yieldG = (obj.optNullableDouble("yieldG") ?: defaultYield)
            .coerceIn(1.0, 3000.0)
            .let(DialInEngine::roundTo2)
        val timeSeconds = (obj.optNullableInt("timeSeconds") ?: defaultTime).coerceIn(1, 1200)
        val temp = obj.optNullableDouble("waterTempC")?.coerceIn(60.0, 100.0)?.let(DialInEngine::roundTo2)
        val grindHint = obj.optNullableString("grindHint")?.trim().orEmpty()
        val rationale = obj.optNullableString("rationale")?.trim().orEmpty()

        return StarterRecipeSuggestion(
            doseG = dose,
            yieldG = yieldG,
            timeSeconds = timeSeconds,
            grindHint = grindHint,
            waterTempC = temp,
            rationale = rationale
        )
    }

    fun parseCoachAdvice(raw: String): AiCoachAdvice {
        val obj = extractJsonObject(raw)
        val headline = obj.optNullableString("headline")?.trim().orEmpty()
        val advice = obj.optNullableString("advice")?.trim().orEmpty()
        val tweak = obj.optNullableString("suggestedTweak")?.trim().orEmpty()
        if (headline.isBlank() && advice.isBlank()) {
            throw IllegalArgumentException("Empty AI coach response")
        }
        return AiCoachAdvice(
            headline = headline.ifBlank { tweak },
            advice = advice.ifBlank { headline },
            suggestedTweak = tweak
        )
    }

    private val DEPRECATED_GEMINI_REGEX = Regex("^gemini-(1(\\.\\d+)?|2(\\.\\d+)?)(-|$)", RegexOption.IGNORE_CASE)

    private val GEMINI_EXCLUDED_TOKENS = listOf(
        "embedding",
        "imagen",
        "veo",
        "tts",
        "audio",
        "robotics",
        "computer-use",
        "aqa",
        "banana",
        "image",
        "lyria",
        "live",
        "deep-research",
        "learnlm",
        "whisper"
    )

    private val CUSTOM_IMAGE_GEN_TOKENS = listOf(
        "banana",
        "imagen",
        "flux",
        "midjourney",
        "stable-diffusion",
        "sdxl",
        "image-gen",
        "gpt-image",
        "-image"
    )

    fun isDeprecatedGeminiModel(modelId: String): Boolean {
        val clean = modelId.trim().removePrefix("models/")
        return DEPRECATED_GEMINI_REGEX.containsMatchIn(clean)
    }

    fun parseGeminiModels(rawJson: String): List<AiModelOption> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("models") ?: JSONArray()
        val modernItems = mutableListOf<AiModelOption>()
        val legacyItems = mutableListOf<AiModelOption>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val methods = obj.optJSONArray("supportedGenerationMethods")
            val supportsGenerate = (0 until (methods?.length() ?: 0)).any {
                methods?.optString(it) == "generateContent"
            }
            if (!supportsGenerate) continue
            val id = obj.optString("name").removePrefix("models/").trim()
            if (id.isBlank()) continue
            val displayName = obj.optString("displayName").trim().ifBlank { id }
            val lowerId = id.lowercase(Locale.US)
            val lowerName = displayName.lowercase(Locale.US)

            if (GEMINI_EXCLUDED_TOKENS.any { token -> lowerId.contains(token) || lowerName.contains(token) }) {
                continue
            }

            val supportsVision = lowerId.contains("gemini") && !lowerId.contains("gemma")
            val option = AiModelOption(
                id = id,
                displayName = displayName,
                supportsVision = supportsVision,
                subtitle = id
            )
            if (isDeprecatedGeminiModel(id)) {
                legacyItems += option
            } else {
                modernItems += option
            }
        }
        val pool = if (modernItems.isNotEmpty()) modernItems else legacyItems
        return pool.distinctBy { it.id }.sortedWith(
            compareByDescending<AiModelOption> { it.id.contains("gemini-4-hydrogen", ignoreCase = true) }
                .thenByDescending { it.id.contains("gemini-3.8-flash", ignoreCase = true) }
                .thenByDescending { it.id.contains("gemini-3.5-flash-lite", ignoreCase = true) }
                .thenByDescending { it.id.contains("flash", ignoreCase = true) }
                .thenByDescending { !it.id.contains("exp", ignoreCase = true) && !it.id.contains("preview", ignoreCase = true) }
                .thenBy { it.id }
        )
    }

    fun parseOpenAiModels(rawJson: String, isCustomEndpoint: Boolean): List<AiModelOption> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("data") ?: JSONArray()
        val items = mutableListOf<AiModelOption>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val displayName = obj.optString("name").trim().ifBlank { id }
            val lower = id.lowercase(Locale.US)
            val lowerName = displayName.lowercase(Locale.US)
            if (lower.contains("embedding") ||
                lower.contains("whisper") ||
                lower.contains("tts") ||
                lower.contains("dall-e") ||
                lower.contains("moderation") ||
                lower.contains("realtime") ||
                lower.contains("audio") ||
                lower.contains("transcribe") ||
                CUSTOM_IMAGE_GEN_TOKENS.any { token -> lower.contains(token) || lowerName.contains(token) } ||
                (!isCustomEndpoint && lower.contains("image"))
            ) {
                continue
            }
            if (!isCustomEndpoint) {
                val isChatFamily = lower.startsWith("gpt-") ||
                    lower.startsWith("o1") ||
                    lower.startsWith("o3") ||
                    lower.startsWith("o4") ||
                    lower.startsWith("chatgpt-")
                if (!isChatFamily) continue
            }

            val archObj = obj.optJSONObject("architecture")
            val modality = archObj?.optString("modality").orEmpty().lowercase(Locale.US)
            val outputModalities = archObj?.optJSONArray("output_modalities")
            val outputsImage = (0 until (outputModalities?.length() ?: 0)).any {
                outputModalities?.optString(it).equals("image", ignoreCase = true)
            }
            if (outputsImage || modality.endsWith("->image")) continue

            val inputModalities = archObj?.optJSONArray("input_modalities")
            val hasInputImage = (0 until (inputModalities?.length() ?: 0)).any {
                inputModalities?.optString(it).equals("image", ignoreCase = true)
            }
            val visionSupport: Boolean? = when {
                hasInputImage || modality.contains("image") -> true
                modality.isNotBlank() -> false
                else -> inferVisionFromModelId(lower)
            }
            items += AiModelOption(
                id = id,
                displayName = displayName,
                supportsVision = visionSupport,
                subtitle = if (displayName == id) "" else id
            )
        }
        return items.distinctBy { it.id }.sortedWith(
            compareByDescending<AiModelOption> { it.supportsVision == true }
                .thenByDescending { it.id.contains("mini", ignoreCase = true) || it.id.contains("flash", ignoreCase = true) }
                .thenBy { it.id }
        )
    }

    fun parseAnthropicModels(rawJson: String): List<AiModelOption> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("data") ?: JSONArray()
        val items = mutableListOf<AiModelOption>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val display = obj.optString("display_name").trim().ifBlank { id }
            val lower = id.lowercase(Locale.US)
            val vision = lower.contains("claude-3") ||
                lower.contains("claude-sonnet-4") ||
                lower.contains("claude-haiku-4") ||
                lower.contains("claude-opus-4") ||
                lower.contains("claude-4")
            items += AiModelOption(
                id = id,
                displayName = display,
                supportsVision = vision,
                subtitle = if (display == id) "" else id
            )
        }
        return items.distinctBy { it.id }
    }

    fun pickRecommendedModel(
        provider: AiProvider,
        models: List<AiModelOption>,
        excludeIds: Set<String> = emptySet(),
        requireVision: Boolean = false
    ): String? {
        val excludedLower = excludeIds.map { it.lowercase(Locale.US) }.toSet()
        val eligible = models.filter { opt ->
            opt.id.lowercase(Locale.US) !in excludedLower &&
                (!requireVision || opt.supportsVision != false)
        }
        if (eligible.isEmpty()) return null

        val nonDeprecated = if (provider == AiProvider.GEMINI) {
            eligible.filterNot { isDeprecatedGeminiModel(it.id) }.ifEmpty { eligible }
        } else {
            eligible
        }

        val preferredOrder = when (provider) {
            AiProvider.GEMINI -> listOf(
                "gemini-4-hydrogen",
                "gemini-3.8-flash",
                "gemini-3.5-flash-lite",
                "gemini-3",
                "gemini-4",
                "flash-lite",
                "flash"
            )
            AiProvider.OPENAI -> listOf("gpt-4.1-mini", "gpt-4o-mini", "gpt-4.1", "gpt-4o", "mini")
            AiProvider.ANTHROPIC -> listOf("haiku", "sonnet")
            AiProvider.OPENAI_COMPATIBLE -> listOf(
                "gemini-4-hydrogen",
                "gemini-3.5-flash-lite",
                "gemini-3.8-flash",
                "gpt-4.1-mini",
                "gpt-4o-mini",
                "flash",
                "mini"
            )
        }
        for (hint in preferredOrder) {
            val match = nonDeprecated.firstOrNull {
                it.id.contains(hint, ignoreCase = true) && !it.id.contains("thinking", ignoreCase = true)
            }
            if (match != null) return match.id
        }
        return nonDeprecated.firstOrNull { it.supportsVision == true }?.id ?: nonDeprecated.first().id
    }

    fun isModelBlocked(modelId: String, blockedModels: Set<String>): Boolean {
        if (blockedModels.isEmpty()) return false
        val clean = modelId.trim().removePrefix("models/").lowercase(Locale.US)
        return blockedModels.any { blocked ->
            blocked.trim().removePrefix("models/").lowercase(Locale.US) == clean
        }
    }

    fun buildFallbackCandidates(
        config: AiProviderConfig,
        availableModels: List<AiModelOption>,
        hadImage: Boolean,
        maxCandidates: Int = 3,
        blockedGeminiModels: Set<String> = emptySet()
    ): List<String> {
        val activeBlocks = if (config.provider == AiProvider.GEMINI) blockedGeminiModels else emptySet()
        val eligibleAvailable = if (activeBlocks.isEmpty()) availableModels else availableModels.filterNot {
            isModelBlocked(it.id, activeBlocks)
        }

        val candidates = linkedSetOf<String>()
        val primary = config.effectiveModelId()
        if (primary.isNotBlank() && !isModelBlocked(primary, activeBlocks)) candidates.add(primary)

        val explicitFallback = config.effectiveFallbackModelId()
        if (explicitFallback.isNotBlank() && !isModelBlocked(explicitFallback, activeBlocks)) candidates.add(explicitFallback)

        if (config.provider == AiProvider.GEMINI && eligibleAvailable.isEmpty()) {
            listOf("gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-hydrogen")
                .filterNot { isModelBlocked(it, activeBlocks) }
                .forEach { if (candidates.size < maxCandidates) candidates.add(it) }
        }

        while (candidates.size < maxCandidates) {
            val next = pickRecommendedModel(
                provider = config.provider,
                models = eligibleAvailable,
                excludeIds = candidates,
                requireVision = hadImage
            ) ?: break
            candidates.add(next)
        }
        return candidates.toList().take(maxCandidates)
    }

    fun inferVisionFromModelId(lowerId: String): Boolean? = when {
        lowerId.contains("gemini") && !lowerId.contains("gemma") -> true
        lowerId.contains("gpt-4o") || lowerId.contains("gpt-4.1") || lowerId.contains("gpt-4.5") ||
            lowerId.contains("gpt-5") || lowerId.contains("o1") || lowerId.contains("o3") ||
            lowerId.contains("o4-mini") || lowerId.contains("vision") || lowerId.contains("-vl") -> true
        lowerId.contains("claude-3") || lowerId.contains("claude-4") ||
            lowerId.contains("claude-sonnet-4") || lowerId.contains("claude-haiku-4") ||
            lowerId.contains("claude-opus-4") -> true
        else -> null
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return when (val v = opt(key)) {
            is Number -> v.toDouble()
            is String -> DialInEngine.parseDecimalInput(v)
            else -> null
        }
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return when (val v = opt(key)) {
            is Number -> v.toInt()
            is String -> v.trim().toIntOrNull() ?: v.trim().replace(',', '.').toDoubleOrNull()?.toInt()
            else -> null
        }
    }

    private fun JSONObject.optStringArray(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty() && !item.equals("null", ignoreCase = true)) add(item)
            }
        }
    }
}
