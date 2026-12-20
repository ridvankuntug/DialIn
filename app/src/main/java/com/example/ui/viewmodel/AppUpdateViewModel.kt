package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.R
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateState
import com.example.update.CheckUpdateResult
import com.example.update.ReleaseInfo
import com.example.update.UpdateVersionComparator
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class AppUpdateViewModel : ViewModel() {

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _showDialog = MutableStateFlow(false)
    val showDialog: StateFlow<Boolean> = _showDialog.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var hasRunStartupCheck = false
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    val currentVersionLabel: String
        get() = UpdateVersionComparator.formatCurrentVersionLabel(
            versionName = BuildConfig.VERSION_NAME,
            ciBuildNumber = BuildConfig.CI_BUILD_NUMBER
        )

    val configuredRepoSlug: String
        get() = BuildConfig.GITHUB_UPDATE_REPO

    val isRepoConfigured: Boolean
        get() = UpdateVersionComparator.isRepoConfigured(BuildConfig.GITHUB_UPDATE_REPO)

    fun checkForUpdates(context: Context, isManual: Boolean) {
        if (!isManual && hasRunStartupCheck) return
        if (!isManual) hasRunStartupCheck = true

        val current = _updateState.value
        if (current is AppUpdateState.Checking || current is AppUpdateState.Downloading) {
            if (current is AppUpdateState.Downloading && isManual) {
                _showDialog.value = true
            }
            return
        }

        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            if (isManual) {
                _updateState.value = AppUpdateState.Checking
            }

            when (val result = AppUpdateManager.checkLatestRelease(context.applicationContext)) {
                is CheckUpdateResult.NotConfigured -> {
                    if (isManual) {
                        _updateState.value = AppUpdateState.NotConfigured
                        _messages.tryEmit(context.getString(R.string.update_error_not_configured))
                    } else {
                        _updateState.value = AppUpdateState.Idle
                    }
                }
                is CheckUpdateResult.UpToDate -> {
                    _updateState.value = AppUpdateState.UpToDate(result.currentVersionLabel)
                    if (isManual) {
                        _messages.tryEmit(context.getString(R.string.update_up_to_date, result.currentVersionLabel))
                    }
                }
                is CheckUpdateResult.UpdateAvailable -> {
                    _updateState.value = AppUpdateState.Available(result.release)
                    _showDialog.value = true
                }
                is CheckUpdateResult.Failure -> {
                    if (isManual) {
                        _updateState.value = AppUpdateState.Error(result.message)
                        _messages.tryEmit(result.message)
                    } else {
                        _updateState.value = AppUpdateState.Idle
                    }
                }
            }
        }
    }

    fun openUpdateDialog() {
        when (_updateState.value) {
            is AppUpdateState.Available,
            is AppUpdateState.Downloading,
            is AppUpdateState.NeedsInstallPermission,
            is AppUpdateState.ReadyToInstall -> _showDialog.value = true
            is AppUpdateState.Error -> {
                if ((_updateState.value as AppUpdateState.Error).release != null) {
                    _showDialog.value = true
                }
            }
            else -> Unit
        }
    }

    fun dismissUpdateDialog() {
        _showDialog.value = false
    }

    fun startDownloadAndInstall(context: Context, release: ReleaseInfo) {
        if (downloadJob?.isActive == true) return
        val appContext = context.applicationContext
        _showDialog.value = true
        downloadJob = viewModelScope.launch {
            _updateState.value = AppUpdateState.Downloading(
                release = release,
                progressPercent = if (release.apkSizeBytes > 0L) 0 else null,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes
            )

            val downloadResult = AppUpdateManager.downloadApk(
                context = appContext,
                release = release
            ) { downloaded, total, pct ->
                _updateState.value = AppUpdateState.Downloading(
                    release = release,
                    progressPercent = pct,
                    downloadedBytes = downloaded,
                    totalBytes = total
                )
            }

            downloadResult.onSuccess { apkFile ->
                proceedToInstall(context, release, apkFile)
            }.onFailure {
                _updateState.value = AppUpdateState.Error(
                    message = appContext.getString(R.string.update_error_download),
                    release = release
                )
            }
        }
    }

    fun cancelDownload(release: ReleaseInfo) {
        downloadJob?.cancel()
        downloadJob = null
        _updateState.value = AppUpdateState.Available(release)
        _showDialog.value = false
    }

    fun requestInstallPermission(context: Context) {
        AppUpdateManager.openInstallPermissionSettings(context)
    }

    fun retryInstall(context: Context) {
        val state = _updateState.value
        val (release, path) = when (state) {
            is AppUpdateState.NeedsInstallPermission -> state.release to state.apkFilePath
            is AppUpdateState.ReadyToInstall -> state.release to state.apkFilePath
            else -> return
        }
        val file = File(path)
        if (!file.exists()) {
            startDownloadAndInstall(context, release)
            return
        }
        proceedToInstall(context, release, file)
    }

    fun onResumeCheckInstallPermission(context: Context) {
        val state = _updateState.value as? AppUpdateState.NeedsInstallPermission ?: return
        if (AppUpdateManager.canInstallPackages(context)) {
            val file = File(state.apkFilePath)
            if (file.exists()) {
                proceedToInstall(context, state.release, file)
            } else {
                _updateState.value = AppUpdateState.Available(state.release)
            }
        }
    }

    private fun proceedToInstall(context: Context, release: ReleaseInfo, apkFile: File) {
        if (!AppUpdateManager.canInstallPackages(context)) {
            _updateState.value = AppUpdateState.NeedsInstallPermission(
                release = release,
                apkFilePath = apkFile.absolutePath
            )
            _showDialog.value = true
            return
        }
        _updateState.value = AppUpdateState.ReadyToInstall(
            release = release,
            apkFilePath = apkFile.absolutePath
        )
        val launched = AppUpdateManager.launchApkInstaller(context, apkFile)
        if (!launched) {
            _updateState.value = AppUpdateState.Error(
                message = context.getString(R.string.update_error_install_launch),
                release = release
            )
        }
    }
}
