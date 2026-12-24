package com.example.ai

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

enum class AiErrorKind {
    NOT_CONFIGURED,
    INVALID_KEY,
    RATE_LIMIT,
    MODEL_NOT_FOUND,
    VISION_UNSUPPORTED,
    BAD_REQUEST,
    TIMEOUT,
    NETWORK,
    PARSE_ERROR,
    UNKNOWN
}

class ByokAiException(
    val kind: AiErrorKind,
    val httpStatus: Int? = null,
    override val message: String
) : Exception(message)

class ByokAiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val blockedGeminiModelsProvider: () -> Set<String> = { emptySet() }
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchAvailableModels(config: AiProviderConfig): Result<List<AiModelOption>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiKey = config.apiKey.trim()
                if (apiKey.isBlank()) {
                    throw ByokAiException(AiErrorKind.NOT_CONFIGURED, message = "API key is empty")
                }
                val baseUrl = config.effectiveBaseUrl()
                if (config.provider.supportsCustomBaseUrl && !baseUrl.startsWith("http")) {
                    throw ByokAiException(AiErrorKind.BAD_REQUEST, message = "Invalid base URL")
                }

                val request = when (config.provider) {
                    AiProvider.GEMINI -> Request.Builder()
                        .url("$baseUrl/models?pageSize=100&key=$apiKey")
                        .get()
                        .build()

                    AiProvider.OPENAI, AiProvider.OPENAI_COMPATIBLE -> Request.Builder()
                        .url("$baseUrl/models")
                        .header("Authorization", "Bearer $apiKey")
                        .get()
                        .build()

                    AiProvider.ANTHROPIC -> Request.Builder()
                        .url("$baseUrl/models")
                        .header("x-api-key", apiKey)
                        .header("anthropic-version", ANTHROPIC_VERSION)
                        .get()
                        .build()
                }

                val (status, body) = executeRequest(request)
                if (status !in 200..299) {
                    throw mapHttpError(config.provider, status, body, hadImage = false)
                }

                when (config.provider) {
                    AiProvider.GEMINI -> {
                        val blocked = blockedGeminiModelsProvider()
                        AiJsonParsers.parseGeminiModels(body).filterNot {
                            AiJsonParsers.isModelBlocked(it.id, blocked)
                        }
                    }
                    AiProvider.OPENAI -> AiJsonParsers.parseOpenAiModels(body, isCustomEndpoint = false)
                    AiProvider.OPENAI_COMPATIBLE -> AiJsonParsers.parseOpenAiModels(body, isCustomEndpoint = true)
                    AiProvider.ANTHROPIC -> AiJsonParsers.parseAnthropicModels(body)
                }
            }
        }

    suspend fun testConnection(
        config: AiProviderConfig,
        availableModels: List<AiModelOption> = emptyList(),
        onModelsDiscovered: (List<AiModelOption>) -> Unit = {}
    ): Result<AiUsageResult<String>> =
        executeWithFallback(
            config = config,
            systemPrompt = "Respond concisely with raw JSON: {\"status\":\"ok\"}",
            userPrompt = "Reply with {\"status\":\"ok\"}.",
            imageJpegBytes = null,
            maxTokens = 256,
            expectJsonObject = true,
            availableModels = availableModels,
            onModelsDiscovered = onModelsDiscovered
        )

    suspend fun generateJson(
        config: AiProviderConfig,
        prompts: PromptPair,
        imageJpegBytes: ByteArray? = null,
        maxTokens: Int = 2048,
        availableModels: List<AiModelOption> = emptyList(),
        onModelsDiscovered: (List<AiModelOption>) -> Unit = {}
    ): Result<AiUsageResult<String>> =
        executeWithFallback(
            config = config,
            systemPrompt = prompts.systemPrompt,
            userPrompt = prompts.userPrompt,
            imageJpegBytes = imageJpegBytes,
            maxTokens = maxTokens,
            expectJsonObject = true,
            availableModels = availableModels,
            onModelsDiscovered = onModelsDiscovered
        )

    private suspend fun executeWithFallback(
        config: AiProviderConfig,
        systemPrompt: String,
        userPrompt: String,
        imageJpegBytes: ByteArray?,
        maxTokens: Int,
        expectJsonObject: Boolean,
        availableModels: List<AiModelOption>,
        onModelsDiscovered: (List<AiModelOption>) -> Unit
    ): Result<AiUsageResult<String>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured()) {
            return@withContext Result.failure(
                ByokAiException(AiErrorKind.NOT_CONFIGURED, message = "AI provider is not configured")
            )
        }

        val hadImage = imageJpegBytes != null
        val primaryModel = config.effectiveModelId()
        val blockedGemini = blockedGeminiModelsProvider()
        val primaryWasBlocked = config.provider == AiProvider.GEMINI &&
            AiJsonParsers.isModelBlocked(primaryModel, blockedGemini)
        val candidatesQueue = ArrayDeque(
            AiJsonParsers.buildFallbackCandidates(
                config = config,
                availableModels = availableModels,
                hadImage = hadImage,
                maxCandidates = MAX_FALLBACK_ATTEMPTS,
                blockedGeminiModels = blockedGemini
            )
        )
        val tried = linkedSetOf<String>()
        var discoveredAttempted = availableModels.isNotEmpty()
        var lastError: Throwable? = null
        var attemptIndex = 0

        while (attemptIndex < MAX_FALLBACK_ATTEMPTS) {
            if (candidatesQueue.isEmpty()) break
            val modelId = candidatesQueue.removeFirst()
            if (!tried.add(modelId.lowercase(Locale.US))) continue

            try {
                val usage = executeSingleModel(
                    config = config,
                    modelId = modelId,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    imageJpegBytes = imageJpegBytes,
                    maxTokens = maxTokens,
                    expectJsonObject = expectJsonObject
                )
                val fellBack = attemptIndex > 0 || primaryWasBlocked
                return@withContext Result.success(
                    usage.copy(
                        usedFallback = fellBack,
                        originalModel = if (fellBack) primaryModel else null
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                lastError = err
                val byokEx = err as? ByokAiException
                if (byokEx == null || !isFallbackEligible(byokEx, hadImage)) {
                    return@withContext Result.failure(err)
                }

                attemptIndex++
                if (attemptIndex >= MAX_FALLBACK_ATTEMPTS) break

                val shouldDiscoverNow = !discoveredAttempted &&
                    (candidatesQueue.isEmpty() || byokEx.kind == AiErrorKind.MODEL_NOT_FOUND)
                if (shouldDiscoverNow) {
                    discoveredAttempted = true
                    val discovered = fetchAvailableModels(config).getOrNull().orEmpty()
                    if (discovered.isNotEmpty()) {
                        onModelsDiscovered(discovered)
                        val refreshed = AiJsonParsers.buildFallbackCandidates(
                            config = config,
                            availableModels = discovered,
                            hadImage = hadImage,
                            maxCandidates = MAX_FALLBACK_ATTEMPTS + tried.size,
                            blockedGeminiModels = blockedGemini
                        ).filter { candidate ->
                            candidate.lowercase(Locale.US) !in tried
                        }
                        if (refreshed.isNotEmpty()) {
                            candidatesQueue.clear()
                            refreshed.forEach { candidatesQueue.addLast(it) }
                        }
                    }
                }
            }
        }

        Result.failure(
            lastError ?: ByokAiException(
                AiErrorKind.MODEL_NOT_FOUND,
                message = "No compatible model available"
            )
        )
    }

    private fun executeSingleModel(
        config: AiProviderConfig,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        imageJpegBytes: ByteArray?,
        maxTokens: Int,
        expectJsonObject: Boolean
    ): AiUsageResult<String> {
        val apiKey = config.apiKey.trim()
        val baseUrl = config.effectiveBaseUrl()

        val request = when (config.provider) {
            AiProvider.GEMINI -> buildGeminiRequest(
                baseUrl = baseUrl,
                apiKey = apiKey,
                modelId = modelId,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                imageBytes = imageJpegBytes,
                maxTokens = maxTokens,
                expectJson = expectJsonObject && !modelId.contains("gemma", ignoreCase = true)
            )

            AiProvider.OPENAI, AiProvider.OPENAI_COMPATIBLE -> buildOpenAiRequest(
                baseUrl = baseUrl,
                apiKey = apiKey,
                modelId = modelId,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                imageBytes = imageJpegBytes,
                maxTokens = maxTokens,
                useResponseFormatJson = expectJsonObject && config.provider == AiProvider.OPENAI
            )

            AiProvider.ANTHROPIC -> buildAnthropicRequest(
                baseUrl = baseUrl,
                apiKey = apiKey,
                modelId = modelId,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                imageBytes = imageJpegBytes,
                maxTokens = maxTokens
            )
        }

        val (status, body) = executeRequest(request)
        if (status !in 200..299) {
            throw mapHttpError(config.provider, status, body, hadImage = imageJpegBytes != null)
        }

        val (text, reportedModel) = parseProviderTextAndModel(config.provider, body)
        if (text.isBlank()) {
            throw ByokAiException(AiErrorKind.PARSE_ERROR, message = "Model returned empty content")
        }
        return AiUsageResult(
            data = text,
            provider = config.provider,
            requestedModel = modelId,
            reportedModel = reportedModel
        )
    }

    private fun buildGeminiRequest(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        imageBytes: ByteArray?,
        maxTokens: Int,
        expectJson: Boolean
    ): Request {
        val parts = JSONArray().apply {
            put(JSONObject().put("text", userPrompt))
            if (imageBytes != null && imageBytes.isNotEmpty()) {
                val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
                put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", "image/jpeg")
                            .put("data", b64)
                    )
                )
            }
        }
        val genConfig = JSONObject()
            .put("temperature", 0.2)
            .put("maxOutputTokens", maxTokens)
        if (expectJson) {
            genConfig.put("responseMimeType", "application/json")
        }
        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts)
                )
            )
            .put("generationConfig", genConfig)

        val cleanModel = modelId.removePrefix("models/")
        return Request.Builder()
            .url("$baseUrl/models/$cleanModel:generateContent?key=$apiKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
    }

    private fun buildOpenAiRequest(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        imageBytes: ByteArray?,
        maxTokens: Int,
        useResponseFormatJson: Boolean
    ): Request {
        val userContent: Any = if (imageBytes != null && imageBytes.isNotEmpty()) {
            val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            JSONArray().apply {
                put(JSONObject().put("type", "text").put("text", userPrompt))
                put(
                    JSONObject()
                        .put("type", "image_url")
                        .put(
                            "image_url",
                            JSONObject().put("url", "data:image/jpeg;base64,$b64")
                        )
                )
            }
        } else {
            userPrompt
        }

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            put(JSONObject().put("role", "user").put("content", userContent))
        }

        val payload = JSONObject()
            .put("model", modelId)
            .put("messages", messages)
            .put("temperature", 0.2)
            .put("max_tokens", maxTokens)
        if (useResponseFormatJson) {
            payload.put("response_format", JSONObject().put("type", "json_object"))
        }

        return Request.Builder()
            .url("$baseUrl/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
    }

    private fun buildAnthropicRequest(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        imageBytes: ByteArray?,
        maxTokens: Int
    ): Request {
        val userContent = JSONArray().apply {
            if (imageBytes != null && imageBytes.isNotEmpty()) {
                val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
                put(
                    JSONObject()
                        .put("type", "image")
                        .put(
                            "source",
                            JSONObject()
                                .put("type", "base64")
                                .put("media_type", "image/jpeg")
                                .put("data", b64)
                        )
                )
            }
            put(JSONObject().put("type", "text").put("text", userPrompt))
        }

        val payload = JSONObject()
            .put("model", modelId)
            .put("max_tokens", maxTokens)
            .put("temperature", 0.2)
            .put("system", systemPrompt)
            .put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", userContent)
                )
            )

        return Request.Builder()
            .url("$baseUrl/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", ANTHROPIC_VERSION)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
    }

    private fun executeRequest(request: Request): Pair<Int, String> {
        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                return response.code to body
            }
        } catch (e: SocketTimeoutException) {
            throw ByokAiException(AiErrorKind.TIMEOUT, message = e.message ?: "Timeout")
        } catch (e: IOException) {
            throw ByokAiException(AiErrorKind.NETWORK, message = e.message ?: "Network error")
        }
    }

    internal fun parseProviderTextAndModel(provider: AiProvider, rawBody: String): Pair<String, String?> {
        val root = JSONObject(rawBody)
        return when (provider) {
            AiProvider.GEMINI -> {
                val modelVersion = root.optString("modelVersion").trim().takeIf { it.isNotEmpty() }
                val candidates = root.optJSONArray("candidates")
                val parts = candidates?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                val sb = StringBuilder()
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val partObj = parts.optJSONObject(i) ?: continue
                        if (partObj.optBoolean("thought", false)) continue
                        val t = partObj.optString("text")
                        if (t.isNotEmpty()) sb.append(t)
                    }
                }
                sb.toString() to modelVersion
            }

            AiProvider.OPENAI, AiProvider.OPENAI_COMPATIBLE -> {
                val model = root.optString("model").trim().takeIf { it.isNotEmpty() }
                val message = root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                val rawContent = message?.opt("content")
                val text = when (rawContent) {
                    is String -> rawContent
                    is JSONArray -> buildString {
                        for (i in 0 until rawContent.length()) {
                            val item = rawContent.optJSONObject(i) ?: continue
                            append(item.optString("text"))
                        }
                    }
                    else -> ""
                }
                text to model
            }

            AiProvider.ANTHROPIC -> {
                val model = root.optString("model").trim().takeIf { it.isNotEmpty() }
                val content = root.optJSONArray("content")
                val sb = StringBuilder()
                if (content != null) {
                    for (i in 0 until content.length()) {
                        val block = content.optJSONObject(i) ?: continue
                        if (block.optString("type") == "text") {
                            sb.append(block.optString("text"))
                        }
                    }
                }
                sb.toString() to model
            }
        }
    }

    internal fun mapHttpError(
        provider: AiProvider,
        status: Int,
        rawBody: String,
        hadImage: Boolean
    ): ByokAiException {
        val msg = extractErrorMessage(rawBody)
        val lower = msg.lowercase()
        val kind = when {
            status == 401 || status == 403 ||
                lower.contains("api key") ||
                lower.contains("invalid x-api-key") ||
                lower.contains("incorrect api key") ||
                lower.contains("unauthorized") -> AiErrorKind.INVALID_KEY

            status == 429 ||
                lower.contains("quota") ||
                lower.contains("rate limit") ||
                lower.contains("insufficient_quota") -> AiErrorKind.RATE_LIMIT

            hadImage && (lower.contains("image") || lower.contains("vision") || lower.contains("multimodal") || lower.contains("inline_data")) ->
                AiErrorKind.VISION_UNSUPPORTED

            status == 404 ||
                lower.contains("not found") ||
                lower.contains("does not exist") ||
                lower.contains("deprecated") ||
                lower.contains("no longer available") ||
                lower.contains("no longer supported") ||
                lower.contains("retired") ||
                lower.contains("is not supported for generatecontent") ->
                AiErrorKind.MODEL_NOT_FOUND

            status in 400..499 -> AiErrorKind.BAD_REQUEST
            else -> AiErrorKind.UNKNOWN
        }
        return ByokAiException(
            kind = kind,
            httpStatus = status,
            message = msg.ifBlank { "${provider.displayName} HTTP $status" }
        )
    }

    internal fun isFallbackEligible(error: ByokAiException, hadImage: Boolean): Boolean =
        when (error.kind) {
            AiErrorKind.MODEL_NOT_FOUND,
            AiErrorKind.RATE_LIMIT,
            AiErrorKind.TIMEOUT -> true

            AiErrorKind.VISION_UNSUPPORTED -> hadImage

            AiErrorKind.UNKNOWN -> error.httpStatus != null && error.httpStatus in 500..599

            AiErrorKind.NOT_CONFIGURED,
            AiErrorKind.INVALID_KEY,
            AiErrorKind.BAD_REQUEST,
            AiErrorKind.NETWORK,
            AiErrorKind.PARSE_ERROR -> false
        }

    private fun extractErrorMessage(rawBody: String): String =
        runCatching {
            val root = JSONObject(rawBody)
            root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: root.optString("message").takeIf { it.isNotBlank() }
                ?: rawBody.take(180)
        }.getOrDefault(rawBody.take(180))

    companion object {
        private const val ANTHROPIC_VERSION = "2023-06-01"
        const val MAX_FALLBACK_ATTEMPTS = 3
    }
}
