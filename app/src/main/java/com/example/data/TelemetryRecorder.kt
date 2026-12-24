package com.example.data

import com.example.BuildConfig
import com.example.data.model.AppTelemetryEvent
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

/**
 * Fire-and-forget anonymized telemetry recorder for AI errors, model fallbacks,
 * and photo processing failures. Never sends API keys, prompt contents, or photo data.
 */
object TelemetryRecorder {
    private val firestoreRef = AtomicReference<FirebaseFirestore?>(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun attach(db: FirebaseFirestore) {
        firestoreRef.set(db)
    }

    fun recordAiFallback(
        source: String,
        provider: String,
        fromModel: String,
        toModel: String
    ) {
        enqueue(
            type = AppTelemetryEvent.TYPE_AI_FALLBACK,
            source = source,
            provider = provider,
            modelId = toModel,
            fallbackFromModel = fromModel,
            detail = "fallback"
        )
    }

    fun recordAiError(
        source: String,
        provider: String,
        modelId: String,
        errorKind: String,
        httpStatus: Int? = null,
        detail: String = ""
    ) {
        enqueue(
            type = AppTelemetryEvent.TYPE_AI_ERROR,
            source = source,
            provider = provider,
            modelId = modelId,
            errorKind = errorKind,
            httpStatus = httpStatus,
            detail = detail
        )
    }

    fun recordPhotoError(source: String, detail: String = "") {
        enqueue(
            type = AppTelemetryEvent.TYPE_PHOTO_ERROR,
            source = source,
            errorKind = "PHOTO_DECODE",
            detail = detail
        )
    }

    private fun enqueue(
        type: String,
        source: String,
        errorKind: String = "",
        provider: String = "",
        modelId: String = "",
        fallbackFromModel: String = "",
        httpStatus: Int? = null,
        detail: String = ""
    ) {
        val db = firestoreRef.get() ?: return
        val id = "ev_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val payload = hashMapOf<String, Any>(
            "type" to type,
            "source" to source.trim().ifBlank { "unknown" }.take(60),
            "appVersion" to BuildConfig.VERSION_NAME.take(32),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (errorKind.isNotBlank()) payload["errorKind"] = errorKind.take(48)
        if (provider.isNotBlank()) payload["provider"] = provider.take(32)
        if (modelId.isNotBlank()) payload["modelId"] = modelId.removePrefix("models/").take(80)
        if (fallbackFromModel.isNotBlank()) {
            payload["fallbackFromModel"] = fallbackFromModel.removePrefix("models/").take(80)
        }
        if (httpStatus != null && httpStatus in 0..999) payload["httpStatus"] = httpStatus
        if (detail.isNotBlank()) payload["detail"] = sanitizeDetail(detail).take(240)

        scope.launch {
            runCatching {
                db.collection("appTelemetry").document(id).set(payload).await()
            }
        }
    }

    internal fun sanitizeDetail(raw: String): String =
        raw.replace(Regex("""AIza[0-9A-Za-z_\-]{10,}"""), "[REDACTED]")
            .replace(Regex("""sk-[0-9A-Za-z_\-]{10,}"""), "[REDACTED]")
            .replace(Regex("""key=[^&\s]+"""), "key=[REDACTED]")
            .trim()
}
