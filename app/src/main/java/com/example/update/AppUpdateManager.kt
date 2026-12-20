package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext

data class ReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkFileName: String = "",
    val apkSizeBytes: Long = 0L
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data object NotConfigured : AppUpdateState
    data class UpToDate(val currentVersionLabel: String) : AppUpdateState
    data class Available(val release: ReleaseInfo) : AppUpdateState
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

    fun buildLatestReleasesWebUrl(repoSlug: String = BuildConfig.GITHUB_UPDATE_REPO): String {
        val cleanSlug = repoSlug.trim().trim('/')
        return "https://github.com/$cleanSlug/releases/latest"
    }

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

                    val htmlUrl = json.optString("html_url").trim()
                        .takeIf { it.startsWith("https://") }
                        ?: buildLatestReleasesWebUrl(repoSlug)

                    val assets = json.optJSONArray("assets")
                    var apkName = ""
                    var apkSize = 0L
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkName = name
                                apkSize = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }

                    val releaseName = json.optString("name").trim().ifBlank { tagName }
                    val releaseNotes = json.optString("body").trim()
                    CheckUpdateResult.UpdateAvailable(
                        ReleaseInfo(
                            tagName = tagName,
                            releaseName = releaseName,
                            releaseNotes = releaseNotes,
                            releaseUrl = htmlUrl,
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

    fun openReleasePage(context: Context, releaseUrl: String): Boolean {
        val safeUrl = releaseUrl.trim().takeIf { it.startsWith("https://") } ?: return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
