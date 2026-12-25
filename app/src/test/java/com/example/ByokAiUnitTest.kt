package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiErrorKind
import com.example.ai.AiJsonParsers
import com.example.ai.AiModelOption
import com.example.ai.AiPrompts
import com.example.ai.AiProvider
import com.example.ai.AiProviderConfig
import com.example.ai.ByokAiClient
import com.example.ai.ByokAiException
import com.example.ai.ByokKeyStore
import com.example.ai.SecretCipher
import com.example.data.model.Bean
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ByokAiUnitTest {

    @Test
    fun parseScannedBeanLabel_extractsMetadataAndNormalizesFlavorNotes() {
        val raw = """
            ```json
            {
              "name": "Guji Shakiso",
              "roaster": "Kafein Kültür",
              "method": "FILTER",
              "roastDate": "2026-12-10",
              "initialWeightG": 250,
              "degassingDays": 7,
              "region": "Guji",
              "variety": "Heirloom",
              "process": "Natural",
              "altitude": "2100m",
              "expectedTastingNotes": ["Bergamot", "Peach", "Caramel", "Sweet", "Fruity"]
            }
            ```
        """.trimIndent()

        val parsed = AiJsonParsers.parseScannedBeanLabel(raw)
        assertEquals("Guji Shakiso", parsed.name)
        assertEquals("Kafein Kültür", parsed.roaster)
        assertEquals(BrewMethod.FILTER, parsed.method)
        assertEquals("2026-12-10", parsed.roastDate)
        assertEquals(250.0, parsed.initialWeightG ?: 0.0, 0.01)
        assertEquals(7, parsed.degassingDays)
        assertEquals("Guji", parsed.region)
        assertEquals("Heirloom", parsed.variety)
        assertEquals("Natural", parsed.process)
        assertEquals("2100m", parsed.altitude)
        assertEquals(
            listOf("Bergamot", "Şeftali", "Karamel", "sweet", "fruity"),
            parsed.expectedTastingNotes
        )
    }

    @Test
    fun parseBrewInput_validatesBeanIdAndClampsOutOfRangeFields() {
        val beans = listOf(
            Bean(id = "bean_1", name = "Worka", roaster = "Probador"),
            Bean(id = "bean_2", name = "El Paraiso", roaster = "Kronotrop")
        )
        val raw = """
            {
              "beanId": "bean_2",
              "doseG": 18.5,
              "yieldG": 37.0,
              "timeSeconds": 29,
              "grindSetting": 11.5,
              "waterTempC": 93.0,
              "tastingNotes": ["Tatlı", "Chocolatey", "Hazelnut"],
              "rating": 5,
              "notes": "Temiz akış, 5 sn pre-infusion"
            }
        """.trimIndent()

        val parsed = AiJsonParsers.parseBrewInput(raw, beans)
        assertEquals("bean_2", parsed.beanId)
        assertEquals(18.5, parsed.doseG ?: 0.0, 0.01)
        assertEquals(37.0, parsed.yieldG ?: 0.0, 0.01)
        assertEquals(29, parsed.timeSeconds)
        assertEquals(11.5, parsed.grindSetting ?: 0.0, 0.01)
        assertEquals(93.0, parsed.waterTempC ?: 0.0, 0.01)
        assertEquals(listOf("sweet", "chocolate", "Fındık"), parsed.tastingNotes)
        assertEquals(5, parsed.rating)
        assertEquals("Temiz akış, 5 sn pre-infusion", parsed.notes)
        assertEquals(9, parsed.filledFieldsCount())

        val unknownBeanRaw = """{"beanId": "unknown_id", "doseG": 15.0}"""
        val partial = AiJsonParsers.parseBrewInput(unknownBeanRaw, beans)
        assertNull(partial.beanId)
        assertEquals(15.0, partial.doseG ?: 0.0, 0.01)
        assertEquals(1, partial.filledFieldsCount())
    }

    @Test
    fun parseGeminiModels_filtersImageGenAndDeprecatedWhenModernExist() {
        val raw = """
            {
              "models": [
                {
                  "name": "models/text-embedding-004",
                  "displayName": "Text Embedding",
                  "supportedGenerationMethods": ["embedContent"]
                },
                {
                  "name": "models/gemini-2.5-flash",
                  "displayName": "Gemini 2.5 Flash",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.5-flash-image-preview",
                  "displayName": "Nano Banana",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-3.5-flash-lite",
                  "displayName": "Gemini 3.5 Flash Lite",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-3.8-flash",
                  "displayName": "Gemini 3.8 Flash",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-4-hydrogen",
                  "displayName": "Gemini 4 Hydrogen",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/imagen-3.0-generate",
                  "displayName": "Imagen 3",
                  "supportedGenerationMethods": ["generateContent"]
                }
              ]
            }
        """.trimIndent()

        val models = AiJsonParsers.parseGeminiModels(raw)
        assertEquals(3, models.size)
        assertTrue(models.none { it.id.contains("embedding") || it.id.contains("imagen") })
        assertTrue(models.none { it.id.contains("image") || it.displayName.contains("Banana", ignoreCase = true) })
        assertTrue(models.none { it.id == "gemini-2.5-flash" })
        assertEquals("gemini-4-hydrogen", AiJsonParsers.pickRecommendedModel(AiProvider.GEMINI, models))
        assertTrue(AiJsonParsers.isDeprecatedGeminiModel("gemini-2.5-flash"))
        assertTrue(AiJsonParsers.isDeprecatedGeminiModel("models/gemini-1.5-pro"))
        assertFalse(AiJsonParsers.isDeprecatedGeminiModel("gemini-3.8-flash"))
        assertFalse(AiJsonParsers.isDeprecatedGeminiModel("gemini-4-hydrogen"))
    }

    @Test
    fun parseOpenAiAndCustomModels_detectsVisionAndExcludesImageAndAudioTools() {
        val openAiJson = """
            {
              "data": [
                {"id": "whisper-1"},
                {"id": "tts-1"},
                {"id": "gpt-image-1"},
                {"id": "gpt-4.1-mini"},
                {"id": "gpt-4o"}
              ]
            }
        """.trimIndent()
        val openAiModels = AiJsonParsers.parseOpenAiModels(openAiJson, isCustomEndpoint = false)
        assertEquals(2, openAiModels.size)
        assertEquals("gpt-4.1-mini", AiJsonParsers.pickRecommendedModel(AiProvider.OPENAI, openAiModels))

        val customJson = """
            {
              "data": [
                {
                  "id": "google/nano-banana-pro",
                  "name": "Nano Banana Pro",
                  "architecture": {"modality": "text+image->image", "input_modalities": ["text", "image"], "output_modalities": ["image"]}
                },
                {
                  "id": "meta-llama/llama-3.3-70b-instruct",
                  "name": "Llama 3.3 70B",
                  "architecture": {"modality": "text->text", "input_modalities": ["text"]}
                },
                {
                  "id": "google/gemini-3.8-flash",
                  "name": "Gemini 3.8 Flash",
                  "architecture": {"modality": "text+image->text", "input_modalities": ["text", "image"], "output_modalities": ["text"]}
                }
              ]
            }
        """.trimIndent()
        val customModels = AiJsonParsers.parseOpenAiModels(customJson, isCustomEndpoint = true)
        assertEquals(2, customModels.size)
        assertTrue(customModels.none { it.id.contains("banana") })
        val llama = customModels.first { it.id.contains("llama") }
        val gem = customModels.first { it.id.contains("gemini") }
        assertFalse(llama.supportsVision ?: true)
        assertTrue(gem.supportsVision == true)
    }

    @Test
    fun buildFallbackCandidates_respectsOrderAndVisionRequirement() {
        val liveModels = listOf(
            AiModelOption("gemini-4-hydrogen", "Gemini 4 Hydrogen", supportsVision = true),
            AiModelOption("gemini-3.8-flash", "Gemini 3.8 Flash", supportsVision = true),
            AiModelOption("gemma-3-27b", "Gemma 3 27B", supportsVision = false)
        )
        val cfg = AiProviderConfig(
            provider = AiProvider.GEMINI,
            apiKey = "AIzaKey",
            modelId = "gemini-2.5-flash",
            fallbackModelId = "gemini-3.5-flash-lite"
        )
        val candidates = AiJsonParsers.buildFallbackCandidates(
            config = cfg,
            availableModels = liveModels,
            hadImage = true,
            maxCandidates = 3
        )
        assertEquals(
            listOf("gemini-2.5-flash", "gemini-3.5-flash-lite", "gemini-4-hydrogen"),
            candidates
        )

        val defaultOnly = AiJsonParsers.buildFallbackCandidates(
            config = cfg.copy(fallbackModelId = ""),
            availableModels = emptyList(),
            hadImage = false,
            maxCandidates = 3
        )
        assertEquals(
            listOf("gemini-2.5-flash", "gemini-3.5-flash-lite", "gemini-3.8-flash"),
            defaultOnly
        )
    }

    @Test
    fun clientFallbackRules_matchDeprecatedAndRetryableErrorsOnly() {
        val client = ByokAiClient()
        val deprecatedErr = client.mapHttpError(
            provider = AiProvider.GEMINI,
            status = 400,
            rawBody = """{"error":{"message":"Model gemini-2.5-flash is deprecated and no longer available."}}""",
            hadImage = false
        )
        assertEquals(AiErrorKind.MODEL_NOT_FOUND, deprecatedErr.kind)
        assertTrue(client.isFallbackEligible(deprecatedErr, hadImage = false))
        assertTrue(client.isFallbackEligible(ByokAiException(AiErrorKind.RATE_LIMIT, 429, "quota"), hadImage = false))
        assertTrue(client.isFallbackEligible(ByokAiException(AiErrorKind.TIMEOUT, null, "timeout"), hadImage = false))
        assertTrue(client.isFallbackEligible(ByokAiException(AiErrorKind.UNKNOWN, 503, "unavailable"), hadImage = false))
        assertTrue(client.isFallbackEligible(ByokAiException(AiErrorKind.VISION_UNSUPPORTED, 400, "no vision"), hadImage = true))
        assertFalse(client.isFallbackEligible(ByokAiException(AiErrorKind.VISION_UNSUPPORTED, 400, "no vision"), hadImage = false))
        assertFalse(client.isFallbackEligible(ByokAiException(AiErrorKind.INVALID_KEY, 401, "bad key"), hadImage = false))
        assertFalse(client.isFallbackEligible(ByokAiException(AiErrorKind.NETWORK, null, "offline"), hadImage = false))
        assertFalse(client.isFallbackEligible(ByokAiException(AiErrorKind.UNKNOWN, 400, "bad"), hadImage = false))
    }

    @Test
    fun byokKeyStore_storesEncryptedPerProviderConfigsAndSwitchesActiveProvider() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_byok_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val testCipher = object : SecretCipher {
            override fun encrypt(plainText: String): String = "ENC:" + plainText.reversed()
            override fun decrypt(cipherText: String): String? =
                if (cipherText.startsWith("ENC:")) cipherText.removePrefix("ENC:").reversed() else null
        }
        val store = ByokKeyStore(prefs, testCipher)

        val snap1 = store.saveProviderConfig(
            provider = AiProvider.GEMINI,
            apiKey = "AIzaTestSecret123",
            modelId = "gemini-4-hydrogen",
            customBaseUrl = "",
            fallbackModelId = "gemini-3.8-flash"
        )
        assertEquals(AiProvider.GEMINI, snap1.activeProvider)
        assertEquals("AIzaTestSecret123", snap1.activeConfig().apiKey)
        assertEquals("gemini-3.8-flash", snap1.activeConfig().fallbackModelId)
        assertTrue(snap1.activeConfig().isConfigured())
        // Verify raw SharedPreferences does NOT contain plaintext key
        val allValues = prefs.all.values.joinToString("|")
        assertFalse(allValues.contains("AIzaTestSecret123"))

        val snapSameFallback = store.saveProviderConfig(
            provider = AiProvider.GEMINI,
            apiKey = "AIzaTestSecret123",
            modelId = "gemini-4-hydrogen",
            customBaseUrl = "",
            fallbackModelId = "gemini-4-hydrogen"
        )
        assertEquals("", snapSameFallback.activeConfig().fallbackModelId)

        val snap2 = store.saveProviderConfig(
            provider = AiProvider.OPENAI_COMPATIBLE,
            apiKey = "sk-or-test-456",
            modelId = "openai/gpt-4.1-mini",
            customBaseUrl = "https://openrouter.ai/api/v1/"
        )
        assertEquals(AiProvider.OPENAI_COMPATIBLE, snap2.activeProvider)
        assertEquals("https://openrouter.ai/api/v1", snap2.activeConfig().effectiveBaseUrl())

        // Previous Gemini config remains intact when switching back
        val snap3 = store.setActiveProvider(AiProvider.GEMINI)
        assertEquals("AIzaTestSecret123", snap3.activeConfig().apiKey)

        // Clearing removes only that provider
        val snap4 = store.clearProviderConfig(AiProvider.GEMINI)
        assertEquals("", snap4.configsByProvider[AiProvider.GEMINI]?.apiKey)
        assertEquals("", snap4.configsByProvider[AiProvider.GEMINI]?.fallbackModelId)
        assertEquals("sk-or-test-456", snap4.configsByProvider[AiProvider.OPENAI_COMPATIBLE]?.apiKey)
    }

    @Test
    fun prompts_useCustomStationCalibrationNoteWithoutHardcodedMolentRules() {
        val bean = Bean(id = "b1", name = "Worka", roaster = "Probador", method = BrewMethod.FILTER.name)
        val plainMolent = BrewStation(
            id = "s1",
            name = "V60",
            method = BrewMethod.FILTER.name,
            machineName = "Hario V60",
            grinderName = "Molent G50+",
            grindUnit = "click",
            grinderCalibrationNote = ""
        )
        val customNote = "Custom zero offset: +2 clicks; target 30-34 for V60."
        val customStation = plainMolent.copy(
            id = "s2",
            grinderName = "1Zpresso JX-Pro",
            grinderCalibrationNote = customNote
        )

        val starterPlain = AiPrompts.buildStarterRecipePrompts(bean, plainMolent)
        assertTrue(starterPlain.userPrompt.contains("Molent G50+"))
        assertFalse(starterPlain.systemPrompt.contains("Grinder Calibration Reference (Molent G50"))
        assertFalse(starterPlain.systemPrompt.contains("×1.45-1.65"))

        val coachPlain = AiPrompts.buildCoachPrompts(bean, plainMolent, emptyList())
        assertFalse(coachPlain.systemPrompt.contains("Grinder Calibration Reference (Molent G50"))

        val starterCustom = AiPrompts.buildStarterRecipePrompts(bean, customStation)
        assertTrue(starterCustom.systemPrompt.contains("User-Provided Grinder Calibration Note"))
        assertTrue(starterCustom.systemPrompt.contains(customNote))

        val coachCustom = AiPrompts.buildCoachPrompts(bean, customStation, emptyList())
        assertTrue(coachCustom.systemPrompt.contains(customNote))

        val parseCustom = AiPrompts.buildBrewParsePrompts("15g 240g 2:50", customStation, listOf(bean))
        assertTrue(parseCustom.systemPrompt.contains(customNote))
    }
}
