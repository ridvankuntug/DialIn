package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiJsonParsers
import com.example.ai.AiProvider
import com.example.ai.ByokKeyStore
import com.example.ai.SecretCipher
import com.example.data.model.Bean
import com.example.data.model.BrewMethod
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
    fun parseGeminiModels_filtersNonGenerateModelsAndPicksFlashDefault() {
        val raw = """
            {
              "models": [
                {
                  "name": "models/text-embedding-004",
                  "displayName": "Text Embedding",
                  "supportedGenerationMethods": ["embedContent"]
                },
                {
                  "name": "models/gemini-2.5-pro",
                  "displayName": "Gemini 2.5 Pro",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.5-flash",
                  "displayName": "Gemini 2.5 Flash",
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
        assertEquals(2, models.size)
        assertTrue(models.any { it.id == "gemini-2.5-flash" && it.supportsVision == true })
        assertTrue(models.none { it.id.contains("embedding") || it.id.contains("imagen") })
        assertEquals("gemini-2.5-flash", AiJsonParsers.pickRecommendedModel(AiProvider.GEMINI, models))
    }

    @Test
    fun parseOpenAiAndCustomModels_detectsVisionAndExcludesAudioTools() {
        val openAiJson = """
            {
              "data": [
                {"id": "whisper-1"},
                {"id": "tts-1"},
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
                  "id": "meta-llama/llama-3.3-70b-instruct",
                  "name": "Llama 3.3 70B",
                  "architecture": {"modality": "text->text", "input_modalities": ["text"]}
                },
                {
                  "id": "google/gemini-2.5-flash",
                  "name": "Gemini 2.5 Flash",
                  "architecture": {"modality": "text+image->text", "input_modalities": ["text", "image"]}
                }
              ]
            }
        """.trimIndent()
        val customModels = AiJsonParsers.parseOpenAiModels(customJson, isCustomEndpoint = true)
        assertEquals(2, customModels.size)
        val llama = customModels.first { it.id.contains("llama") }
        val gem = customModels.first { it.id.contains("gemini") }
        assertFalse(llama.supportsVision ?: true)
        assertTrue(gem.supportsVision == true)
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
            modelId = "gemini-2.5-flash",
            customBaseUrl = ""
        )
        assertEquals(AiProvider.GEMINI, snap1.activeProvider)
        assertEquals("AIzaTestSecret123", snap1.activeConfig().apiKey)
        assertTrue(snap1.activeConfig().isConfigured())
        // Verify raw SharedPreferences does NOT contain plaintext key
        val allValues = prefs.all.values.joinToString("|")
        assertFalse(allValues.contains("AIzaTestSecret123"))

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
        assertEquals("sk-or-test-456", snap4.configsByProvider[AiProvider.OPENAI_COMPATIBLE]?.apiKey)
    }
}
