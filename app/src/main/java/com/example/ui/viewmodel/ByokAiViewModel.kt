package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.AiCoachAdvice
import com.example.ai.AiErrorKind
import com.example.ai.AiJsonParsers
import com.example.ai.AiModelOption
import com.example.ai.AiPrompts
import com.example.ai.AiProvider
import com.example.ai.AiProviderConfig
import com.example.ai.AiUsageResult
import com.example.ai.ByokAiClient
import com.example.ai.ByokAiException
import com.example.ai.ByokKeyStore
import com.example.ai.ByokSettingsSnapshot
import com.example.ai.ParsedBrewInput
import com.example.ai.ScannedBeanLabel
import com.example.ai.StarterRecipeSuggestion
import com.example.data.LocalPhotoStore
import com.example.data.PhotoHelper
import com.example.data.TelemetryRecorder
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewStation
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AiCoachUiState {
    data object Idle : AiCoachUiState
    data object Loading : AiCoachUiState
    data class Success(val result: AiUsageResult<AiCoachAdvice>) : AiCoachUiState
    data class Error(val message: String) : AiCoachUiState
}

data class ByokSettingsUiState(
    val snapshot: ByokSettingsSnapshot = ByokSettingsSnapshot(),
    val modelsByProvider: Map<AiProvider, List<AiModelOption>> = emptyMap(),
    val isFetchingModels: Boolean = false,
    val isTestingConnection: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val activeConfig: AiProviderConfig
        get() = snapshot.activeConfig()

    val isConfigured: Boolean
        get() = activeConfig.isConfigured()

    fun activeModelLabel(): String? = if (isConfigured) {
        "${activeConfig.provider.displayName} · ${activeConfig.effectiveModelId()}"
    } else null
}

class ByokAiViewModel(
    private val keyStore: ByokKeyStore,
    private val localPhotoStore: LocalPhotoStore,
    private val blockedGeminiRef: AtomicReference<Set<String>> = AtomicReference(emptySet()),
    private val client: ByokAiClient = ByokAiClient(
        blockedGeminiModelsProvider = { blockedGeminiRef.get() }
    )
) : ViewModel() {

    fun updateBlockedGeminiModels(models: List<String>) {
        blockedGeminiRef.set(models.map { it.trim() }.filter { it.isNotEmpty() }.toSet())
    }

    private val _settingsState = MutableStateFlow(
        ByokSettingsUiState(snapshot = keyStore.getSnapshot())
    )
    val settingsState: StateFlow<ByokSettingsUiState> = _settingsState.asStateFlow()

    private val _isScanningLabel = MutableStateFlow(false)
    val isScanningLabel: StateFlow<Boolean> = _isScanningLabel.asStateFlow()

    private val _isParsingBrewText = MutableStateFlow(false)
    val isParsingBrewText: StateFlow<Boolean> = _isParsingBrewText.asStateFlow()

    private val _isSuggestingStarter = MutableStateFlow(false)
    val isSuggestingStarter: StateFlow<Boolean> = _isSuggestingStarter.asStateFlow()

    private val _coachState = MutableStateFlow<AiCoachUiState>(AiCoachUiState.Idle)
    val coachState: StateFlow<AiCoachUiState> = _coachState.asStateFlow()

    fun selectProvider(provider: AiProvider) {
        val updated = keyStore.setActiveProvider(provider)
        _settingsState.update {
            it.copy(
                snapshot = updated,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    fun fetchModels(
        context: Context,
        provider: AiProvider,
        apiKey: String,
        currentModelId: String,
        customBaseUrl: String,
        onModelAutoPicked: (String) -> Unit
    ) {
        val draftConfig = AiProviderConfig(
            provider = provider,
            apiKey = apiKey.trim(),
            modelId = currentModelId.trim(),
            customBaseUrl = customBaseUrl.trim()
        )
        if (draftConfig.apiKey.isBlank()) {
            _settingsState.update {
                it.copy(errorMessage = context.getString(R.string.ai_error_not_configured), statusMessage = null)
            }
            return
        }

        viewModelScope.launch {
            _settingsState.update { it.copy(isFetchingModels = true, errorMessage = null, statusMessage = null) }
            try {
                val res = client.fetchAvailableModels(draftConfig)
                res.onSuccess { models ->
                    val currentMap = _settingsState.value.modelsByProvider.toMutableMap()
                    currentMap[provider] = models
                    val recommended = if (currentModelId.isBlank() || models.none { it.id == currentModelId.trim() }) {
                        AiJsonParsers.pickRecommendedModel(provider, models)
                    } else null
                    if (!recommended.isNullOrBlank()) {
                        onModelAutoPicked(recommended)
                    }
                    _settingsState.update {
                        it.copy(
                            modelsByProvider = currentMap,
                            isFetchingModels = false,
                            statusMessage = if (models.isEmpty()) {
                                context.getString(R.string.ai_models_empty)
                            } else {
                                context.getString(R.string.ai_models_fetched_count, models.size)
                            },
                            errorMessage = null
                        )
                    }
                }.onFailure { err ->
                    _settingsState.update {
                        it.copy(
                            isFetchingModels = false,
                            errorMessage = formatAiError(context, err),
                            statusMessage = null
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun saveAndTestConfig(
        context: Context,
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        fallbackModelId: String = "",
        customBaseUrl: String
    ) {
        val cleanModel = modelId.trim().ifBlank { provider.defaultModel }
        val cleanUrl = customBaseUrl.trim().ifBlank { provider.defaultBaseUrl }
        val savedSnapshot = keyStore.saveProviderConfig(
            provider = provider,
            apiKey = apiKey,
            modelId = cleanModel,
            customBaseUrl = cleanUrl,
            fallbackModelId = fallbackModelId,
            setAsActive = true
        )
        val activeCfg = savedSnapshot.activeConfig()
        if (!activeCfg.isConfigured()) {
            _settingsState.update {
                it.copy(
                    snapshot = savedSnapshot,
                    errorMessage = context.getString(R.string.ai_error_not_configured),
                    statusMessage = null
                )
            }
            return
        }

        val cachedModels = _settingsState.value.modelsByProvider[provider].orEmpty()
        viewModelScope.launch {
            _settingsState.update {
                it.copy(
                    snapshot = savedSnapshot,
                    isTestingConnection = true,
                    statusMessage = null,
                    errorMessage = null
                )
            }
            try {
                val res = client.testConnection(
                    config = activeCfg,
                    availableModels = cachedModels,
                    onModelsDiscovered = { cacheDiscoveredModels(provider, it) }
                )
                res.onSuccess { usage ->
                    recordAiSuccess("test_connection", usage)
                    val label = usage.displayModelLabel(context.getString(R.string.ai_fallback_used_suffix))
                    _settingsState.update {
                        it.copy(
                            isTestingConnection = false,
                            statusMessage = context.getString(R.string.ai_test_success, label),
                            errorMessage = null
                        )
                    }
                }.onFailure { err ->
                    recordAiFailure("test_connection", activeCfg, err)
                    _settingsState.update {
                        it.copy(
                            isTestingConnection = false,
                            errorMessage = formatAiError(context, err),
                            statusMessage = null
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun clearProviderConfig(context: Context, provider: AiProvider) {
        val updated = keyStore.clearProviderConfig(provider)
        _settingsState.update {
            it.copy(
                snapshot = updated,
                statusMessage = context.getString(R.string.ai_cleared_msg, provider.displayName),
                errorMessage = null
            )
        }
    }

    fun scanBeanLabel(
        context: Context,
        photoId: String,
        legacyPhotoData: String,
        onResult: (AiUsageResult<ScannedBeanLabel>) -> Unit,
        onError: (String) -> Unit
    ) {
        val cfg = _settingsState.value.activeConfig
        if (!cfg.isConfigured()) {
            onError(context.getString(R.string.ai_error_not_configured))
            return
        }
        if (photoId.isBlank() && legacyPhotoData.isBlank()) {
            onError(context.getString(R.string.ai_scan_label_no_photo))
            return
        }

        val cachedModels = _settingsState.value.modelsByProvider[cfg.provider].orEmpty()
        viewModelScope.launch {
            _isScanningLabel.value = true
            try {
                val bytes = withContext(Dispatchers.IO) {
                    when {
                        photoId.isNotBlank() -> localPhotoStore.readPhotoBytes(photoId)
                        else -> PhotoHelper.decodeDataUrlToBytes(legacyPhotoData)
                    }
                }
                if (bytes == null || bytes.isEmpty()) {
                    onError(context.getString(R.string.ai_scan_label_no_photo))
                    return@launch
                }

                val prompts = AiPrompts.buildBeanScanPrompts()
                val rawRes = client.generateJson(
                    config = cfg,
                    prompts = prompts,
                    imageJpegBytes = bytes,
                    maxTokens = 2048,
                    availableModels = cachedModels,
                    onModelsDiscovered = { cacheDiscoveredModels(cfg.provider, it) }
                )
                rawRes.onSuccess { usage ->
                    recordAiSuccess("scan_bean_label", usage)
                    val parsed = runCatching { AiJsonParsers.parseScannedBeanLabel(usage.data) }
                    parsed.onSuccess { label ->
                        onResult(
                            AiUsageResult(
                                data = label,
                                provider = usage.provider,
                                requestedModel = usage.requestedModel,
                                reportedModel = usage.reportedModel,
                                usedFallback = usage.usedFallback,
                                originalModel = usage.originalModel
                            )
                        )
                    }.onFailure {
                        onError(context.getString(R.string.ai_error_parse))
                    }
                }.onFailure { err ->
                    recordAiFailure("scan_bean_label", cfg, err)
                    onError(formatAiError(context, err))
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isScanningLabel.value = false
            }
        }
    }

    fun parseBrewText(
        context: Context,
        rawText: String,
        activeStation: BrewStation,
        beans: List<Bean>,
        onResult: (AiUsageResult<ParsedBrewInput>) -> Unit,
        onError: (String) -> Unit
    ) {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return
        val cfg = _settingsState.value.activeConfig
        if (!cfg.isConfigured()) {
            onError(context.getString(R.string.ai_error_not_configured))
            return
        }

        val cachedModels = _settingsState.value.modelsByProvider[cfg.provider].orEmpty()
        viewModelScope.launch {
            _isParsingBrewText.value = true
            try {
                val prompts = AiPrompts.buildBrewParsePrompts(trimmed, activeStation, beans)
                val rawRes = client.generateJson(
                    config = cfg,
                    prompts = prompts,
                    imageJpegBytes = null,
                    maxTokens = 2048,
                    availableModels = cachedModels,
                    onModelsDiscovered = { cacheDiscoveredModels(cfg.provider, it) }
                )
                rawRes.onSuccess { usage ->
                    recordAiSuccess("parse_brew_text", usage)
                    val parsed = runCatching { AiJsonParsers.parseBrewInput(usage.data, beans) }
                    parsed.onSuccess { brewInput ->
                        if (brewInput.filledFieldsCount() == 0) {
                            onError(context.getString(R.string.ai_brew_text_empty_result))
                        } else {
                            onResult(
                                AiUsageResult(
                                    data = brewInput,
                                    provider = usage.provider,
                                    requestedModel = usage.requestedModel,
                                    reportedModel = usage.reportedModel,
                                    usedFallback = usage.usedFallback,
                                    originalModel = usage.originalModel
                                )
                            )
                        }
                    }.onFailure {
                        onError(context.getString(R.string.ai_error_parse))
                    }
                }.onFailure { err ->
                    recordAiFailure("parse_brew_text", cfg, err)
                    onError(formatAiError(context, err))
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isParsingBrewText.value = false
            }
        }
    }

    fun suggestStarterRecipe(
        context: Context,
        bean: Bean,
        station: BrewStation,
        onResult: (AiUsageResult<StarterRecipeSuggestion>) -> Unit,
        onError: (String) -> Unit
    ) {
        val cfg = _settingsState.value.activeConfig
        if (!cfg.isConfigured()) {
            onError(context.getString(R.string.ai_error_not_configured))
            return
        }

        val cachedModels = _settingsState.value.modelsByProvider[cfg.provider].orEmpty()
        viewModelScope.launch {
            _isSuggestingStarter.value = true
            try {
                val prompts = AiPrompts.buildStarterRecipePrompts(bean, station)
                val rawRes = client.generateJson(
                    config = cfg,
                    prompts = prompts,
                    imageJpegBytes = null,
                    maxTokens = 2048,
                    availableModels = cachedModels,
                    onModelsDiscovered = { cacheDiscoveredModels(cfg.provider, it) }
                )
                rawRes.onSuccess { usage ->
                    recordAiSuccess("starter_recipe", usage)
                    val parsed = runCatching { AiJsonParsers.parseStarterRecipe(usage.data, station.methodEnum()) }
                    parsed.onSuccess { starter ->
                        onResult(
                            AiUsageResult(
                                data = starter,
                                provider = usage.provider,
                                requestedModel = usage.requestedModel,
                                reportedModel = usage.reportedModel,
                                usedFallback = usage.usedFallback,
                                originalModel = usage.originalModel
                            )
                        )
                    }.onFailure {
                        onError(context.getString(R.string.ai_error_parse))
                    }
                }.onFailure { err ->
                    recordAiFailure("starter_recipe", cfg, err)
                    onError(formatAiError(context, err))
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isSuggestingStarter.value = false
            }
        }
    }

    fun askBrewCoach(
        context: Context,
        bean: Bean,
        station: BrewStation?,
        beanLogsNewestFirst: List<BrewLog>
    ) {
        val cfg = _settingsState.value.activeConfig
        if (!cfg.isConfigured()) {
            _coachState.value = AiCoachUiState.Error(context.getString(R.string.ai_error_not_configured))
            return
        }

        val cachedModels = _settingsState.value.modelsByProvider[cfg.provider].orEmpty()
        viewModelScope.launch {
            _coachState.value = AiCoachUiState.Loading
            try {
                val prompts = AiPrompts.buildCoachPrompts(bean, station, beanLogsNewestFirst)
                val rawRes = client.generateJson(
                    config = cfg,
                    prompts = prompts,
                    imageJpegBytes = null,
                    maxTokens = 2048,
                    availableModels = cachedModels,
                    onModelsDiscovered = { cacheDiscoveredModels(cfg.provider, it) }
                )
                rawRes.onSuccess { usage ->
                    recordAiSuccess("brew_coach", usage)
                    val parsed = runCatching { AiJsonParsers.parseCoachAdvice(usage.data) }
                    parsed.onSuccess { advice ->
                        _coachState.value = AiCoachUiState.Success(
                            AiUsageResult(
                                data = advice,
                                provider = usage.provider,
                                requestedModel = usage.requestedModel,
                                reportedModel = usage.reportedModel,
                                usedFallback = usage.usedFallback,
                                originalModel = usage.originalModel
                            )
                        )
                    }.onFailure {
                        _coachState.value = AiCoachUiState.Error(context.getString(R.string.ai_error_parse))
                    }
                }.onFailure { err ->
                    recordAiFailure("brew_coach", cfg, err)
                    _coachState.value = AiCoachUiState.Error(formatAiError(context, err))
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    private fun cacheDiscoveredModels(provider: AiProvider, models: List<AiModelOption>) {
        if (models.isEmpty()) return
        _settingsState.update { state ->
            state.copy(modelsByProvider = state.modelsByProvider + (provider to models))
        }
    }

    fun clearCoachState() {
        _coachState.value = AiCoachUiState.Idle
    }

    private fun recordAiSuccess(source: String, usage: AiUsageResult<String>) {
        if (usage.usedFallback) {
            TelemetryRecorder.recordAiFallback(
                source = source,
                provider = usage.provider.name,
                fromModel = usage.originalModel.orEmpty(),
                toModel = usage.reportedModel ?: usage.requestedModel
            )
        }
    }

    private fun recordAiFailure(source: String, cfg: AiProviderConfig, err: Throwable) {
        val ex = err as? ByokAiException
        TelemetryRecorder.recordAiError(
            source = source,
            provider = cfg.provider.name,
            modelId = cfg.effectiveModelId(),
            errorKind = ex?.kind?.name ?: AiErrorKind.UNKNOWN.name,
            httpStatus = ex?.httpStatus,
            detail = ex?.message ?: err.javaClass.simpleName
        )
    }

    private fun formatAiError(context: Context, error: Throwable): String {
        val ex = error as? ByokAiException
        return when (ex?.kind) {
            AiErrorKind.NOT_CONFIGURED -> context.getString(R.string.ai_error_not_configured)
            AiErrorKind.INVALID_KEY -> context.getString(R.string.ai_error_invalid_key)
            AiErrorKind.RATE_LIMIT -> context.getString(R.string.ai_error_rate_limit)
            AiErrorKind.MODEL_NOT_FOUND -> context.getString(R.string.ai_error_model_not_found)
            AiErrorKind.VISION_UNSUPPORTED -> context.getString(R.string.ai_error_vision_unsupported)
            AiErrorKind.TIMEOUT -> context.getString(R.string.ai_error_timeout)
            AiErrorKind.NETWORK -> context.getString(R.string.ai_error_network)
            AiErrorKind.PARSE_ERROR -> context.getString(R.string.ai_error_parse)
            else -> ex?.message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.error_generic)
        }
    }
}
