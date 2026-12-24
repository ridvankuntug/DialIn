package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AdminRepository
import com.example.data.model.AdminSnapshot
import com.example.data.model.Household
import com.example.data.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AdminSection {
    OVERVIEW, USERS, HOUSEHOLDS, ANALYTICS, PHOTOS, LOGS, FEEDBACK, CONFIG
}

class AdminViewModel(
    private val repository: AdminRepository
) : ViewModel() {

    private val _snapshotState = MutableStateFlow<UiState<AdminSnapshot>>(UiState.Loading)
    val snapshotState: StateFlow<UiState<AdminSnapshot>> = _snapshotState.asStateFlow()

    private val _selectedSection = MutableStateFlow(AdminSection.OVERVIEW)
    val selectedSection: StateFlow<AdminSection> = _selectedSection.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun selectSection(section: AdminSection) {
        _selectedSection.value = section
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun refresh(showLoading: Boolean = true) {
        viewModelScope.launch {
            if (showLoading || _snapshotState.value !is UiState.Success) {
                _snapshotState.value = UiState.Loading
            }
            _isBusy.value = true
            val res = repository.loadFullSnapshot()
            _isBusy.value = false
            res.onSuccess { snapshot ->
                _snapshotState.value = UiState.Success(snapshot)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Admin verileri yüklenemedi."
                if (_snapshotState.value !is UiState.Success) {
                    _snapshotState.value = UiState.Error(msg)
                } else {
                    _statusMessage.value = msg
                }
            }
        }
    }

    fun addAdmin(context: Context, uid: String, email: String, displayName: String) {
        runAction(context, R.string.admin_added_msg) {
            repository.addAdmin(uid, email, displayName)
        }
    }

    fun removeAdmin(context: Context, uid: String) {
        runAction(context, R.string.admin_removed_msg) {
            repository.removeAdmin(uid)
        }
    }

    fun deleteInviteCode(context: Context, code: String) {
        runAction(context, R.string.admin_deleted_msg) {
            repository.deleteInviteCode(code)
        }
    }

    fun deleteDevice(context: Context, householdId: String, deviceId: String) {
        runAction(context, R.string.admin_deleted_msg) {
            repository.deleteDevice(householdId, deviceId)
        }
    }

    fun deletePhotoRelay(context: Context, householdId: String, photoId: String) {
        runAction(context, R.string.admin_deleted_msg) {
            repository.deletePhotoRelay(householdId, photoId)
        }
    }

    fun deletePhotoRequest(context: Context, householdId: String, photoId: String) {
        runAction(context, R.string.admin_deleted_msg) {
            repository.deletePhotoRequest(householdId, photoId)
        }
    }

    fun deleteBean(context: Context, householdId: String, beanId: String) {
        runAction(context, R.string.admin_deleted_msg) {
            repository.deleteBean(householdId, beanId)
        }
    }

    fun deleteBrewLog(context: Context, householdId: String, logId: String) {
        runAction(context, R.string.admin_deleted_msg) {
            repository.deleteBrewLog(householdId, logId)
        }
    }

    fun deleteHouseholdDeep(context: Context, householdId: String, name: String, inviteCode: String) {
        runAction(context, R.string.admin_household_deleted_msg) {
            repository.deleteHouseholdDeep(householdId, name, inviteCode)
        }
    }

    fun rotateHouseholdInviteCode(context: Context, house: Household) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.rotateHouseholdInviteCode(house)
            _isBusy.value = false
            res.onSuccess { newCode ->
                _statusMessage.value = context.getString(R.string.admin_invite_rotated_msg, newCode)
                refresh(showLoading = false)
            }.onFailure {
                _statusMessage.value = context.getString(R.string.error_generic)
            }
        }
    }

    fun updateBeanAdmin(
        context: Context,
        householdId: String,
        beanId: String,
        name: String,
        roaster: String,
        initialWeightG: Double,
        remainingWeightG: Double
    ) {
        runAction(context, R.string.admin_updated_msg) {
            repository.updateBeanAdmin(householdId, beanId, name, roaster, initialWeightG, remainingWeightG)
        }
    }

    fun updateBrewLogAdmin(
        context: Context,
        householdId: String,
        logId: String,
        rating: Int,
        notes: String
    ) {
        runAction(context, R.string.admin_updated_msg) {
            repository.updateBrewLogAdmin(householdId, logId, rating, notes)
        }
    }

    fun cleanupExpiredRelays(context: Context) {
        val current = (_snapshotState.value as? UiState.Success)?.data ?: return
        runCountAction(context, R.string.admin_relays_cleaned_msg) {
            repository.cleanupExpiredRelays(current)
        }
    }

    fun cleanupUnavailableRequests(context: Context) {
        val current = (_snapshotState.value as? UiState.Success)?.data ?: return
        runCountAction(context, R.string.admin_requests_cleaned_msg) {
            repository.cleanupUnavailableRequests(current)
        }
    }

    fun cleanupStaleDevices(context: Context) {
        val current = (_snapshotState.value as? UiState.Success)?.data ?: return
        runCountAction(context, R.string.admin_devices_cleaned_msg) {
            repository.cleanupStaleDevices(current)
        }
    }

    fun updateFeedbackStatus(context: Context, id: String, status: String) {
        runAction(context, R.string.admin_updated_msg) {
            repository.updateFeedbackStatus(id, status)
        }
    }

    fun deleteFeedback(context: Context, id: String) {
        runAction(context, R.string.admin_deleted_msg) {
            repository.deleteFeedback(id)
        }
    }

    fun clearTelemetry(context: Context) {
        val current = (_snapshotState.value as? UiState.Success)?.data ?: return
        runCountAction(context, R.string.admin_logs_cleared_msg) {
            repository.clearTelemetry(current.telemetry)
        }
    }

    fun clearAuditLogs(context: Context) {
        val current = (_snapshotState.value as? UiState.Success)?.data ?: return
        runCountAction(context, R.string.admin_logs_cleared_msg) {
            repository.clearAuditLogs(current.auditLogs)
        }
    }

    fun saveAppConfig(
        context: Context,
        bannerEnabled: Boolean,
        bannerMessage: String,
        maintenanceMode: Boolean,
        minRecommendedVersion: String,
        blockedModelsRaw: String
    ) {
        val blockedList = blockedModelsRaw
            .split(",", "\n", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        runAction(context, R.string.admin_config_saved_msg) {
            repository.saveAppConfig(
                bannerEnabled = bannerEnabled,
                bannerMessage = bannerMessage,
                maintenanceMode = maintenanceMode,
                minRecommendedVersion = minRecommendedVersion,
                blockedGeminiModels = blockedList
            )
        }
    }

    fun shareJsonExport(context: Context) {
        val current = (_snapshotState.value as? UiState.Success)?.data ?: return
        shareText(context, "application/json", "DialIn Admin Snapshot", AdminRepository.buildJsonExport(current))
    }

    fun shareCsvExport(context: Context) {
        val current = (_snapshotState.value as? UiState.Success)?.data ?: return
        shareText(context, "text/csv", "DialIn Households CSV", AdminRepository.buildCsvExport(current))
    }

    private fun shareText(context: Context, mimeType: String, subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.admin_export_title)))
        }
    }

    private fun runAction(
        context: Context,
        successRes: Int,
        action: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = action()
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = context.getString(successRes)
                refresh(showLoading = false)
            }.onFailure {
                _statusMessage.value = context.getString(R.string.error_generic)
            }
        }
    }

    private fun runCountAction(
        context: Context,
        successFmtRes: Int,
        action: suspend () -> Result<Int>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = action()
            _isBusy.value = false
            res.onSuccess { count ->
                _statusMessage.value = context.getString(successFmtRes, count)
                refresh(showLoading = false)
            }.onFailure {
                _statusMessage.value = context.getString(R.string.error_generic)
            }
        }
    }
}
