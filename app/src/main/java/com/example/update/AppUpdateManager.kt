package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

data class ReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data object NotConfigured : AppUpdateState
    data class UpToDate(val currentVersionLabel: String) : AppUpdateState
    data class Available(val release: ReleaseInfo) : AppUpdateState
    data class Downloading(
        val release: ReleaseInfo,
        val progressPercent: Int?,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class NeedsInstallPermission(
        val release: ReleaseInfo,
        val apkFilePath: String
    ) : AppUpdateState
    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkFilePath: String
    ) : AppUpdateState
    data class Error(
        val message: String,
        val release: ReleaseInfo? = null
    ) : AppUpdateState
}

internal data class ParsedVersion(
    val baseSegments: List<Int>,
    val buildNumber: Int?
)

object UpdateVersionComparator {

    fun isRepoConfigured(repoSlug: String = BuildConfig.GITHUB_UPDATE_REPO): Boolean {
        val trimmed = repoSlug.trim()
        if (trimmed.isEmpty() || trimmed.contains(" ")) return false
        val parts = trimmed.split("/")
        if (parts.size != 2) return false
        val owner = parts[0]
        val repo = parts[1]
        if (owner.isBlank() || repo.isBlank()) return false
        val placeholderTokens = listOf("KULLANICI_ADI", "YOUR_GITHUB", "OWNER", "USERNAME")
        if (placeholderTokens.any { owner.equals(it, ignoreCase = true) }) return false
        return true
    }

    fun formatCurrentVersionLabel(
        versionName: String = BuildConfig.VERSION_NAME,
        ciBuildNumber: Int = BuildConfig.CI_BUILD_NUMBER
    ): String {
        return if (ciBuildNumber > 0) "v$versionName-b$ciBuildNumber" else "v$versionName"
    }

    fun isRemoteNewer(
        remoteTag: String,
        localVersionName: String = BuildConfig.VERSION_NAME,
        localBuildNumber: Int = BuildConfig.CI_BUILD_NUMBER
    ): Boolean {
        val remote = parseVersion(remoteTag) ?: return false
        val local = parseVersion(localVersionName) ?: return false

        val maxLen = maxOf(remote.baseSegments.size, local.baseSegments.size)
        for (i in 0 until maxLen) {
            val r = remote.baseSegments.getOrElse(i) { 0 }
            val l = local.baseSegments.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }

        val remoteBuild = remote.buildNumber ?: 0
        return remoteBuild > localBuildNumber
    }

    internal fun parseVersion(raw: String): ParsedVersion? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        if (cleaned.isEmpty()) return null

        val match = Regex("""^(\d+(?:\.\d+)*)(?:[-+](?:b|build\.?)?(\d+))?.*$""", RegexOption.IGNORE_CASE)
            .find(cleaned) ?: return null

        val baseParts = match.groupValues[1]
            .split(".")
            .mapNotNull { it.toIntOrNull() }
        if (baseParts.isEmpty()) return null

        val buildNum = match.groupValues.getOrNull(2)?.toIntOrNull()
        return ParsedVersion(baseSegments = baseParts, buildNumber = buildNum)
    }
}

sealed interface CheckUpdateResult {
    data object NotConfigured : CheckUpdateResult
    data class UpToDate(val currentVersionLabel: String) : CheckUpdateResult
    data class UpdateAvailable(val release: ReleaseInfo) : CheckUpdateResult
    data class Failure(val message: String) : CheckUpdateResult
}

object AppUpdateManager {

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 5

    suspend fun checkLatestRelease(
        context: Context,
        repoSlug: String = BuildConfig.GITHUB_UPDATE_REPO,
        localVersionName: String = BuildConfig.VERSION_NAME,
        localBuildNumber: Int = BuildConfig.CI_BUILD_NUMBER
    ): CheckUpdateResult = withContext(Dispatchers.IO) {
        if (!UpdateVersionComparator.isRepoConfigured(repoSlug)) {
            return@withContext CheckUpdateResult.NotConfigured
        }

        val endpoint = "https://api.github.com/repos/$repoSlug/releases/latest"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "DialIn-Android/$localVersionName")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }

            val code = connection.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val bodyText = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(bodyText)
                    val tagName = json.optString("tag_name").trim()
                    if (tagName.isEmpty()) {
                        return@withContext CheckUpdateResult.Failure(
                            context.getString(R.string.update_error_invalid_release)
                        )
                    }

                    val currentLabel = UpdateVersionComparator.formatCurrentVersionLabel(
                        versionName = localVersionName,
                        ciBuildNumber = localBuildNumber
                    )
                    if (!UpdateVersionComparator.isRemoteNewer(tagName, localVersionName, localBuildNumber)) {
                        return@withContext CheckUpdateResult.UpToDate(currentLabel)
                    }

                    val assets = json.optJSONArray("assets")
                    var apkUrl = ""
                    var apkName = ""
                    var apkSize = 0L
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            val dlUrl = asset.optString("browser_download_url")
                            if (name.endsWith(".apk", ignoreCase = true) && dlUrl.startsWith("https://")) {
                                apkUrl = dlUrl
                                apkName = name
                                apkSize = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }

                    if (apkUrl.isEmpty()) {
                        return@withContext CheckUpdateResult.Failure(
                            context.getString(R.string.update_error_no_apk, tagName)
                        )
                    }

                    val releaseName = json.optString("name").trim().ifBlank { tagName }
                    val releaseNotes = json.optString("body").trim()
                    CheckUpdateResult.UpdateAvailable(
                        ReleaseInfo(
                            tagName = tagName,
                            releaseName = releaseName,
                            releaseNotes = releaseNotes,
                            apkDownloadUrl = apkUrl,
                            apkFileName = apkName,
                            apkSizeBytes = apkSize
                        )
                    )
                }
                HttpURLConnection.HTTP_NOT_FOUND -> {
                    CheckUpdateResult.Failure(context.getString(R.string.update_error_no_release))
                }
                HttpURLConnection.HTTP_FORBIDDEN -> {
                    CheckUpdateResult.Failure(context.getString(R.string.update_error_rate_limit))
                }
                else -> {
                    CheckUpdateResult.Failure(context.getString(R.string.update_error_http, code))
                }
            }
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            CheckUpdateResult.Failure(context.getString(R.string.update_error_network))
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long, percent: Int?) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old ->
            runCatching { old.delete() }
        }

        val safeName = release.apkFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "dialin-update.apk" }
        val tempFile = File(updatesDir, "$safeName.part")
        val targetFile = File(updatesDir, safeName)

        var connection: HttpURLConnection? = null
        try {
            var currentUrl = release.apkDownloadUrl
            var redirectCount = 0
            while (true) {
                coroutineContext.ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", "DialIn-Android/${BuildConfig.VERSION_NAME}")
                }
                connection = conn
                val status = conn.responseCode
                if (status in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || redirectCount >= MAX_REDIRECTS) {
                        error("Redirect error ($status)")
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirectCount++
                    continue
                }
                if (status != HttpURLConnection.HTTP_OK) {
                    error("HTTP $status")
                }
                break
            }

            val activeConn = connection ?: error("Missing HTTP connection")
            val contentLength = activeConn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloaded = 0L
            var lastReportedPct = -1
            var lastReportTime = 0L

            activeConn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val pct = if (contentLength > 0L) {
                            ((downloaded * 100) / contentLength).toInt().coerceIn(0, 100)
                        } else null
                        val now = System.currentTimeMillis()
                        if (pct != lastReportedPct || now - lastReportTime >= 150L) {
                            lastReportedPct = pct ?: -1
                            lastReportTime = now
                            onProgress(downloaded, contentLength, pct)
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(downloaded, contentLength, 100)
            Result.success(targetFile)
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            coroutineContext.ensureActive()
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}
