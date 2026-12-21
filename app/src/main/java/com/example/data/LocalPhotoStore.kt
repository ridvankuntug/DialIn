package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Pure JVM-friendly device photo cache backed by app-internal storage.
 * Keeps compressed JPEG photos permanently on-device while tracking per-installation
 * deviceId and owning household metadata for safe orphan pruning.
 */
class LocalPhotoStore(
    baseFilesDir: File,
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        baseFilesDir = context.applicationContext.filesDir,
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private val photoDir = File(baseFilesDir, PHOTOS_FOLDER).apply { mkdirs() }
    private val ioLock = Any()

    private val _localChangeVersion = MutableStateFlow(0)
    val localChangeVersion: StateFlow<Int> = _localChangeVersion.asStateFlow()

    fun getOrCreateDeviceId(): String = getOrCreateDeviceIdForKey(KEY_DEVICE_ID)

    fun getOrCreateDeviceId(uid: String): String {
        val cleanUid = uid.trim().take(64)
        if (cleanUid.isBlank()) return getOrCreateDeviceId()
        return getOrCreateDeviceIdForKey("${KEY_DEVICE_ID}_$cleanUid")
    }

    private fun getOrCreateDeviceIdForKey(prefKey: String): String {
        val existing = prefs.getString(prefKey, null)
        if (!existing.isNullOrBlank() && SAFE_ID_REGEX.matches(existing)) {
            return existing
        }
        val created = "dev_" + UUID.randomUUID().toString().replace("-", "").take(20)
        prefs.edit().putString(prefKey, created).apply()
        return created
    }

    fun generatePhotoId(): String =
        "ph_" + UUID.randomUUID().toString().replace("-", "").take(20)

    fun hasPhoto(photoId: String): Boolean {
        val file = photoFile(photoId) ?: return false
        return file.exists() && file.isFile && file.length() > 0L
    }

    fun savePhotoBytes(
        photoId: String,
        bytes: ByteArray,
        householdId: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val target = photoFile(photoId) ?: return false
        if (bytes.isEmpty()) return false
        val ok = synchronized(ioLock) {
            runCatching {
                photoDir.mkdirs()
                val tmp = File(photoDir, "$photoId.tmp")
                tmp.writeBytes(bytes)
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    target.writeBytes(bytes)
                    tmp.delete()
                }
                val editor = prefs.edit().putLong(KEY_TS_PREFIX + photoId, nowMs)
                if (!householdId.isNullOrBlank()) {
                    editor.putString(KEY_OWNER_PREFIX + photoId, householdId)
                }
                editor.apply()
                true
            }.getOrDefault(false)
        }
        if (ok) _localChangeVersion.update { it + 1 }
        return ok
    }

    fun savePhotoFromDataUrl(
        photoId: String,
        dataUrl: String,
        householdId: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val bytes = PhotoHelper.decodeDataUrlToBytes(dataUrl) ?: return false
        return savePhotoBytes(photoId, bytes, householdId, nowMs)
    }

    fun assignHousehold(photoId: String, householdId: String) {
        if (!SAFE_ID_REGEX.matches(photoId) || householdId.isBlank()) return
        prefs.edit().putString(KEY_OWNER_PREFIX + photoId, householdId).apply()
    }

    fun readPhotoBytes(photoId: String): ByteArray? {
        val target = photoFile(photoId) ?: return null
        return synchronized(ioLock) {
            if (!target.exists() || !target.isFile || target.length() == 0L) null
            else runCatching { target.readBytes() }.getOrNull()
        }
    }

    fun readPhotoDataUrl(photoId: String): String? {
        val bytes = readPhotoBytes(photoId) ?: return null
        val encoded = PhotoHelper.encodeBytesToDataUrl(bytes)
        return encoded.takeIf { it.length <= 200_000 }
    }

    suspend fun loadBitmap(photoId: String): Bitmap? = withContext(Dispatchers.IO) {
        val bytes = readPhotoBytes(photoId) ?: return@withContext null
        runCatching {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun deletePhoto(photoId: String) {
        val target = photoFile(photoId) ?: return
        val deleted = synchronized(ioLock) {
            val fileRemoved = !target.exists() || target.delete()
            prefs.edit()
                .remove(KEY_OWNER_PREFIX + photoId)
                .remove(KEY_TS_PREFIX + photoId)
                .apply()
            fileRemoved
        }
        if (deleted) _localChangeVersion.update { it + 1 }
    }

    /**
     * Deletes orphaned local files belonging specifically to [householdId]
     * that are no longer referenced by any station, bean, or brew log in that household,
     * sparing newly captured draft photos within [draftGraceMs].
     */
    fun pruneOrphansForHousehold(
        householdId: String,
        activePhotoIds: Set<String>,
        nowMs: Long = System.currentTimeMillis(),
        draftGraceMs: Long = 15 * 60_000L
    ): Int {
        if (householdId.isBlank()) return 0
        var removedCount = 0
        synchronized(ioLock) {
            val files = photoDir.listFiles().orEmpty()
            files.forEach { file ->
                if (!file.isFile || !file.name.endsWith(".jpg")) return@forEach
                val photoId = file.name.removeSuffix(".jpg")
                if (!SAFE_ID_REGEX.matches(photoId)) return@forEach
                val ownerHid = prefs.getString(KEY_OWNER_PREFIX + photoId, null)
                if (ownerHid != householdId) return@forEach
                if (photoId in activePhotoIds) return@forEach
                val savedAt = prefs.getLong(KEY_TS_PREFIX + photoId, file.lastModified())
                if (nowMs - savedAt < draftGraceMs) return@forEach
                if (file.delete()) {
                    prefs.edit()
                        .remove(KEY_OWNER_PREFIX + photoId)
                        .remove(KEY_TS_PREFIX + photoId)
                        .apply()
                    removedCount++
                }
            }
        }
        if (removedCount > 0) _localChangeVersion.update { it + 1 }
        return removedCount
    }

    fun deleteAllPhotosForHousehold(householdId: String): Int {
        if (householdId.isBlank()) return 0
        var removedCount = 0
        synchronized(ioLock) {
            val files = photoDir.listFiles().orEmpty()
            files.forEach { file ->
                if (!file.isFile || !file.name.endsWith(".jpg")) return@forEach
                val photoId = file.name.removeSuffix(".jpg")
                if (!SAFE_ID_REGEX.matches(photoId)) return@forEach
                val ownerHid = prefs.getString(KEY_OWNER_PREFIX + photoId, null)
                if (ownerHid != householdId) return@forEach
                if (file.delete()) {
                    prefs.edit()
                        .remove(KEY_OWNER_PREFIX + photoId)
                        .remove(KEY_TS_PREFIX + photoId)
                        .apply()
                    removedCount++
                }
            }
        }
        if (removedCount > 0) _localChangeVersion.update { it + 1 }
        return removedCount
    }

    private fun photoFile(photoId: String): File? {
        if (!SAFE_ID_REGEX.matches(photoId)) return null
        return File(photoDir, "$photoId.jpg")
    }

    companion object {
        private const val PREFS_NAME = "dialin_device_photo_prefs"
        private const val PHOTOS_FOLDER = "dialin_photos"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_OWNER_PREFIX = "owner_"
        private const val KEY_TS_PREFIX = "ts_"
        private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
    }
}
