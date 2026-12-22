package com.example.ai

import com.example.data.model.BrewMethod

enum class AiProvider(
    val id: String,
    val displayName: String,
    val defaultModel: String,
    val defaultBaseUrl: String,
    val supportsCustomBaseUrl: Boolean = false
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini",
        defaultModel = "gemini-4-hydrogen",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta"
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        defaultModel = "gpt-4.1-mini",
        defaultBaseUrl = "https://api.openai.com/v1"
    ),
    ANTHROPIC(
        id = "anthropic",
        displayName = "Claude",
        defaultModel = "claude-3-5-haiku-latest",
        defaultBaseUrl = "https://api.anthropic.com/v1"
    ),
    OPENAI_COMPATIBLE(
        id = "custom",
        displayName = "Özel (OpenAI)",
        defaultModel = "",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        supportsCustomBaseUrl = true
    );

    companion object {
        fun fromId(raw: String?): AiProvider =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: GEMINI
    }
}

data class AiModelOption(
    val id: String,
    val displayName: String,
    val supportsVision: Boolean? = null,
    val subtitle: String = ""
)

data class AiProviderConfig(
    val provider: AiProvider = AiProvider.GEMINI,
    val apiKey: String = "",
    val modelId: String = provider.defaultModel,
    val fallbackModelId: String = "",
    val customBaseUrl: String = provider.defaultBaseUrl
) {
    fun effectiveModelId(): String = modelId.trim().ifBlank { provider.defaultModel }

    fun effectiveFallbackModelId(): String = fallbackModelId.trim()
        .takeIf { it.isNotBlank() && !it.equals(effectiveModelId(), ignoreCase = true) }
        .orEmpty()

    fun effectiveBaseUrl(): String {
        val raw = if (provider.supportsCustomBaseUrl) {
            customBaseUrl.trim().ifBlank { provider.defaultBaseUrl }
        } else {
            provider.defaultBaseUrl
        }
        return raw.trimEnd('/')
    }

    fun isConfigured(): Boolean =
        apiKey.isNotBlank() &&
            effectiveModelId().isNotBlank() &&
            (!provider.supportsCustomBaseUrl || effectiveBaseUrl().startsWith("http"))
}

data class ByokSettingsSnapshot(
    val activeProvider: AiProvider = AiProvider.GEMINI,
    val configsByProvider: Map<AiProvider, AiProviderConfig> = emptyMap()
) {
    fun activeConfig(): AiProviderConfig =
        configsByProvider[activeProvider] ?: AiProviderConfig(provider = activeProvider)
}

data class AiUsageResult<T>(
    val data: T,
    val provider: AiProvider,
    val requestedModel: String,
    val reportedModel: String? = null,
    val usedFallback: Boolean = false,
    val originalModel: String? = null
) {
    fun displayModelLabel(fallbackSuffix: String? = "yedek"): String {
        val cleanReported = reportedModel?.trim()?.removePrefix("models/")?.takeIf { it.isNotBlank() }
        val modelShown = cleanReported ?: requestedModel
        val base = "${provider.displayName} · $modelShown"
        return if (usedFallback && !fallbackSuffix.isNullOrBlank()) {
            "$base ($fallbackSuffix)"
        } else {
            base
        }
    }
}

data class ScannedBeanLabel(
    val name: String? = null,
    val roaster: String? = null,
    val method: BrewMethod? = null,
    val roastDate: String? = null,
    val initialWeightG: Double? = null,
    val degassingDays: Int? = null,
    val region: String? = null,
    val variety: String? = null,
    val process: String? = null,
    val altitude: String? = null,
    val expectedTastingNotes: List<String> = emptyList()
)

data class ParsedBrewInput(
    val beanId: String? = null,
    val doseG: Double? = null,
    val yieldG: Double? = null,
    val timeSeconds: Int? = null,
    val grindSetting: Double? = null,
    val waterTempC: Double? = null,
    val tastingNotes: List<String> = emptyList(),
    val rating: Int? = null,
    val notes: String? = null
) {
    fun filledFieldsCount(): Int {
        var count = 0
        if (!beanId.isNullOrBlank()) count++
        if (doseG != null) count++
        if (yieldG != null) count++
        if (timeSeconds != null) count++
        if (grindSetting != null) count++
        if (waterTempC != null) count++
        if (tastingNotes.isNotEmpty()) count++
        if (rating != null) count++
        if (!notes.isNullOrBlank()) count++
        return count
    }
}

data class StarterRecipeSuggestion(
    val doseG: Double,
    val yieldG: Double,
    val timeSeconds: Int,
    val grindHint: String,
    val waterTempC: Double? = null,
    val rationale: String = ""
)

data class AiCoachAdvice(
    val headline: String,
    val advice: String,
    val suggestedTweak: String = ""
)
