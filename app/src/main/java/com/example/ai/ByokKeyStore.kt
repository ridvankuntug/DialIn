package com.example.ai

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecretCipher {
    fun encrypt(plainText: String): String
    fun decrypt(cipherText: String): String?
}

class AndroidKeyStoreCipher(
    private val keyAlias: String = "dialin_byok_aes_key"
) : SecretCipher {

    override fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    override fun decrypt(cipherText: String): String? {
        if (cipherText.isBlank()) return ""
        return runCatching {
            val combined = Base64.decode(cipherText, Base64.NO_WRAP)
            if (combined.size < 2) return@runCatching null
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || combined.size <= 1 + ivLen) return@runCatching null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val encrypted = combined.copyOfRange(1 + ivLen, combined.size)
            val key = getExistingKey() ?: return@runCatching null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun getExistingKey(): SecretKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return (ks.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}

class ByokKeyStore(
    private val prefs: SharedPreferences,
    private val cipher: SecretCipher = AndroidKeyStoreCipher()
) {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        cipher = AndroidKeyStoreCipher()
    )

    @Synchronized
    fun getSnapshot(): ByokSettingsSnapshot {
        val active = AiProvider.fromId(prefs.getString(KEY_ACTIVE_PROVIDER, AiProvider.GEMINI.id))
        val map = AiProvider.entries.associateWith { provider ->
            readConfigLocked(provider)
        }
        return ByokSettingsSnapshot(
            activeProvider = active,
            configsByProvider = map
        )
    }

    @Synchronized
    fun saveProviderConfig(
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        customBaseUrl: String,
        fallbackModelId: String = "",
        setAsActive: Boolean = true
    ): ByokSettingsSnapshot {
        val trimmedKey = apiKey.trim()
        val encryptedKey = if (trimmedKey.isNotEmpty()) {
            runCatching { cipher.encrypt(trimmedKey) }.getOrNull().orEmpty()
        } else {
            ""
        }
        val cleanModel = modelId.trim().ifBlank { provider.defaultModel }
        val cleanFallback = fallbackModelId.trim()
            .takeIf { it.isNotBlank() && !it.equals(cleanModel, ignoreCase = true) }
            .orEmpty()
        val cleanUrl = customBaseUrl.trim().trimEnd('/').ifBlank { provider.defaultBaseUrl }

        prefs.edit().apply {
            if (encryptedKey.isNotEmpty()) {
                putString(keyPref(provider), encryptedKey)
            } else {
                remove(keyPref(provider))
            }
            putString(modelPref(provider), cleanModel)
            if (cleanFallback.isNotEmpty()) {
                putString(fallbackModelPref(provider), cleanFallback)
            } else {
                remove(fallbackModelPref(provider))
            }
            if (provider.supportsCustomBaseUrl) {
                putString(urlPref(provider), cleanUrl)
            }
            if (setAsActive) {
                putString(KEY_ACTIVE_PROVIDER, provider.id)
            }
            apply()
        }
        return getSnapshot()
    }

    @Synchronized
    fun setActiveProvider(provider: AiProvider): ByokSettingsSnapshot {
        prefs.edit().putString(KEY_ACTIVE_PROVIDER, provider.id).apply()
        return getSnapshot()
    }

    @Synchronized
    fun clearProviderConfig(provider: AiProvider): ByokSettingsSnapshot {
        prefs.edit().apply {
            remove(keyPref(provider))
            remove(modelPref(provider))
            remove(fallbackModelPref(provider))
            remove(urlPref(provider))
            apply()
        }
        return getSnapshot()
    }

    private fun readConfigLocked(provider: AiProvider): AiProviderConfig {
        val enc = prefs.getString(keyPref(provider), null).orEmpty()
        val decryptedKey = if (enc.isNotBlank()) {
            val plain = cipher.decrypt(enc)
            if (plain == null) {
                prefs.edit().remove(keyPref(provider)).apply()
                ""
            } else {
                plain
            }
        } else {
            ""
        }
        val model = prefs.getString(modelPref(provider), null)?.trim().orEmpty()
            .ifBlank { provider.defaultModel }
        val fallbackModel = prefs.getString(fallbackModelPref(provider), null)?.trim().orEmpty()
        val baseUrl = if (provider.supportsCustomBaseUrl) {
            prefs.getString(urlPref(provider), null)?.trim().orEmpty().ifBlank { provider.defaultBaseUrl }
        } else {
            provider.defaultBaseUrl
        }
        return AiProviderConfig(
            provider = provider,
            apiKey = decryptedKey,
            modelId = model,
            fallbackModelId = fallbackModel,
            customBaseUrl = baseUrl
        )
    }

    companion object {
        private const val PREFS_NAME = "dialin_byok_prefs"
        private const val KEY_ACTIVE_PROVIDER = "active_provider"
        private fun keyPref(provider: AiProvider) = "enc_key_${provider.id}"
        private fun modelPref(provider: AiProvider) = "model_${provider.id}"
        private fun fallbackModelPref(provider: AiProvider) = "fallback_model_${provider.id}"
        private fun urlPref(provider: AiProvider) = "url_${provider.id}"
    }
}
