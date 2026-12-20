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

class AppUpdateViewModel : ViewModel() {

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _showDialog = MutableStateFlow(false)
    val showDialog: StateFlow<Boolean> = _showDialog.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var hasRunStartupCheck = false
    private var checkJob: Job? = null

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

        if (_updateState.value is AppUpdateState.Checking) return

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
        when (val state = _updateState.value) {
            is AppUpdateState.Available -> _showDialog.value = true
            is AppUpdateState.Error -> {
                if (state.release != null) {
                    _showDialog.value = true
                }
            }
            else -> Unit
        }
    }

    fun dismissUpdateDialog() {
        _showDialog.value = false
    }

    fun openReleasePage(context: Context, release: ReleaseInfo) {
        val opened = AppUpdateManager.openReleasePage(context, release.releaseUrl)
        if (opened) {
            _showDialog.value = false
        } else {
            val errMsg = context.getString(R.string.update_error_open_browser)
            _updateState.value = AppUpdateState.Error(
                message = errMsg,
                release = release
            )
            _messages.tryEmit(errMsg)
        }
    }
}
