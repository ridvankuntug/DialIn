package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.BlockedMemberException
import com.example.data.BrewShareLinkHelper
import com.example.data.DialInEngine
import com.example.data.DialInRepository
import com.example.data.DialInResult
import com.example.data.InviteCodeNotFoundException
import com.example.data.LocalPhotoStore
import com.example.data.MaintenanceNotificationHelper
import com.example.data.MaintenanceType
import com.example.data.PhotoSyncCoordinator
import com.example.data.SelectionPreferences
import com.example.data.model.AppConfig
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.data.model.Grinder
import com.example.data.model.Household
import com.example.data.model.HouseholdDevice
import com.example.data.model.HouseholdMember
import com.example.data.model.PhotoRelayDoc
import com.example.data.model.PhotoRequestDoc
import com.example.data.model.SharedBrew
import com.example.data.model.TastingNote
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    LOG, BEANS, STATIONS, HOUSEHOLD, SETTINGS
}

enum class BrewSubTab {
    NEW_BREW, HISTORY
}

data class LastSavedFeedback(
    val logId: String,
    val beanId: String,
    val recommendation: DialInResult,
    val doseG: Double,
    val isPinned: Boolean = false,
    val maintenanceDueCount: Int? = null,
    val maintenanceThreshold: Int? = null,
    val maintenanceDueSummary: String? = null
)

data class PreloadedBrewRecipe(
    val beanId: String,
    val stationId: String,
    val doseG: Double,
    val yieldG: Double,
    val timeSeconds: Int,
    val grindSetting: Double,
    val waterTempC: Double?,
    val waterProfile: String? = null,
    val equipmentDetail: String? = null,
    val tdsPercent: Double? = null,
    val notes: String? = null,
    val nonce: Long = System.nanoTime()
)

sealed interface SharedBrewPreviewUiState {
    data object Idle : SharedBrewPreviewUiState
    data class Loading(val shareId: String) : SharedBrewPreviewUiState
    data class Loaded(val sharedBrew: SharedBrew) : SharedBrewPreviewUiState
    data class NotFound(val shareId: String) : SharedBrewPreviewUiState
    data class Error(val shareId: String, val message: String) : SharedBrewPreviewUiState
}

data class PendingHouseholdCreation(
    val name: String,
    val isWaitingOverlayVisible: Boolean,
    val errorMessage: String? = null
)

data class SnackbarNotice(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

enum class BusyAction {
    NONE,
    CREATING_HOUSEHOLD,
    JOINING_HOUSEHOLD,
    DELETING_HOUSEHOLD,
    ROTATING_CODE,
    SAVING_STATION,
    DELETING_STATION,
    RESETTING_MAINTENANCE,
    SAVING_BEAN,
    RESTOCKING_BEAN,
    DELETING_BEAN,
    SAVING_BREW,
    UPDATING_BREW,
    DELETING_BREW,
    SHARING_BREW,
    UNSHARING_BREW
}

@OptIn(ExperimentalCoroutinesApi::class)
class DialInViewModel(
    val userId: String,
    private val repository: DialInRepository,
    val localPhotoStore: LocalPhotoStore? = null,
    private val selectionPreferences: SelectionPreferences? = null
) : ViewModel() {

    private val photoSyncCoordinator: PhotoSyncCoordinator? =
        localPhotoStore?.let { PhotoSyncCoordinator(userId, repository, it) }

    val localPhotoChangeVersion: StateFlow<Int> =
        localPhotoStore?.localChangeVersion ?: MutableStateFlow(0).asStateFlow()

    private val _selectedTab = MutableStateFlow(MainTab.LOG)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _brewSubTab = MutableStateFlow(BrewSubTab.NEW_BREW)
    val brewSubTab: StateFlow<BrewSubTab> = _brewSubTab.asStateFlow()

    private val _activeStationId = MutableStateFlow<String?>(null)
    val activeStationId: StateFlow<String?> = _activeStationId.asStateFlow()

    private val _selectedBeanId = MutableStateFlow<String?>(null)
    val selectedBeanId: StateFlow<String?> = _selectedBeanId.asStateFlow()

    private val _showSetupWizard = MutableStateFlow(false)
    val showSetupWizard: StateFlow<Boolean> = _showSetupWizard.asStateFlow()

    private val _wizardStep = MutableStateFlow(1)
    val wizardStep: StateFlow<Int> = _wizardStep.asStateFlow()

    private val _wizardCreatedMethod = MutableStateFlow(BrewMethod.ESPRESSO)
    val wizardCreatedMethod: StateFlow<BrewMethod> = _wizardCreatedMethod.asStateFlow()

    private val _wizardCreatedStationId = MutableStateFlow<String?>(null)
    val wizardCreatedStationId: StateFlow<String?> = _wizardCreatedStationId.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _busyAction = MutableStateFlow(BusyAction.NONE)
    val busyAction: StateFlow<BusyAction> = _busyAction.asStateFlow()

    private val _pendingCreation = MutableStateFlow<PendingHouseholdCreation?>(null)
    val pendingCreation: StateFlow<PendingHouseholdCreation?> = _pendingCreation.asStateFlow()

    private val _optimisticHousehold = MutableStateFlow<Household?>(null)
    val optimisticHousehold: StateFlow<Household?> = _optimisticHousehold.asStateFlow()

    private val _lastSavedFeedback = MutableStateFlow<LastSavedFeedback?>(null)
    val lastSavedFeedback: StateFlow<LastSavedFeedback?> = _lastSavedFeedback.asStateFlow()

    private val _preloadedRecipe = MutableStateFlow<PreloadedBrewRecipe?>(null)
    val preloadedRecipe: StateFlow<PreloadedBrewRecipe?> = _preloadedRecipe.asStateFlow()

    private val _sharedBrewPreviewState = MutableStateFlow<SharedBrewPreviewUiState>(SharedBrewPreviewUiState.Idle)
    val sharedBrewPreviewState: StateFlow<SharedBrewPreviewUiState> = _sharedBrewPreviewState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _undoSnackbarEvents = MutableSharedFlow<SnackbarNotice>(extraBufferCapacity = 8)
    val undoSnackbarEvents: SharedFlow<SnackbarNotice> = _undoSnackbarEvents.asSharedFlow()

    private val pendingPhotoCleanupJobs = mutableMapOf<String, kotlinx.coroutines.Job>()

    private val streamKeepAlive = SharingStarted.WhileSubscribed(120_000L)

    private val _profileState = repository.observeUserProfile()
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .unwrapFirestoreError("Profil yüklenemedi.")
        .stateIn(viewModelScope, streamKeepAlive, UiState.Loading)
    val profileState: StateFlow<UiState<UserProfile?>> = _profileState

    val myHouseholdsState: StateFlow<UiState<List<Household>>> = repository.observeMyHouseholds()
        .map<List<Household>, UiState<List<Household>>> { UiState.Success(it) }
        .unwrapFirestoreError("Ev listesi yüklenemedi.")
        .stateIn(viewModelScope, streamKeepAlive, UiState.Loading)

    val globalAppConfigState: StateFlow<AppConfig?> = repository.observeGlobalAppConfig()
        .stateIn(viewModelScope, streamKeepAlive, null)

    val activeHouseholdId: StateFlow<String?> = _profileState
        .map { state ->
            (state as? UiState.Success)?.data?.activeHouseholdId?.takeIf { it.isNotBlank() }
        }
        .stateIn(viewModelScope, streamKeepAlive, null)

    private val _streamRefreshNonce = MutableStateFlow(0)

    val effectiveHouseholdId: StateFlow<String?> = combine(
        activeHouseholdId,
        _optimisticHousehold
    ) { serverHid, opt ->
        opt?.id ?: serverHid
    }.stateIn(viewModelScope, streamKeepAlive, null)

    private val activeStreamTarget: StateFlow<Pair<String?, Int>> = combine(
        effectiveHouseholdId,
        _streamRefreshNonce
    ) { hid, nonce -> hid to nonce }
        .stateIn(viewModelScope, streamKeepAlive, null to 0)

    val householdState: StateFlow<UiState<Household?>> = observeHouseholdScoped(
        emptyValue = null,
        errorMessage = "Ortak ev yüklenemedi."
    ) { hid ->
        repository.observeHousehold(hid).map { serverHouse ->
            if (serverHouse != null &&
                serverHouse.id == _optimisticHousehold.value?.id &&
                activeHouseholdId.value == serverHouse.id
            ) {
                _optimisticHousehold.value = null
            }
            serverHouse
        }
    }

    val membersState: StateFlow<List<HouseholdMember>> = activeStreamTarget
        .flatMapLatest { (hid, _) ->
            if (hid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMembers(hid)
                .retryOnTransientPermissionDenied()
                .catch { error ->
                    val fsErr = findFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, streamKeepAlive, emptyList())

    val grindersState: StateFlow<UiState<List<Grinder>>> = observeHouseholdScoped(
        emptyValue = emptyList(),
        errorMessage = "Öğütücüler yüklenemedi."
    ) { hid ->
        repository.observeGrinders(hid)
    }

    val stationsState: StateFlow<UiState<List<BrewStation>>> = observeHouseholdScoped(
        emptyValue = emptyList(),
        errorMessage = "İstasyonlar yüklenemedi."
    ) { hid ->
        repository.observeStations(hid).map { list ->
            if (_activeStationId.value == null || list.none { it.id == _activeStationId.value }) {
                val savedId = selectionPreferences?.getLastStationId(userId, hid)
                _activeStationId.value = list.firstOrNull { it.id == savedId }?.id
                    ?: list.firstOrNull()?.id
            }
            list
        }
    }

    val beansState: StateFlow<UiState<List<Bean>>> = observeHouseholdScoped(
        emptyValue = emptyList(),
        errorMessage = "Çekirdekler yüklenemedi."
    ) { hid ->
        repository.observeBeans(hid).map { list ->
            if (_selectedBeanId.value == null || list.none { it.id == _selectedBeanId.value }) {
                val savedId = selectionPreferences?.getLastBeanId(userId, hid)
                _selectedBeanId.value = list.firstOrNull { it.id == savedId }?.id
                    ?: list.firstOrNull { !it.isEmpty() }?.id
                    ?: list.firstOrNull()?.id
            }
            list
        }
    }

    val brewLogsState: StateFlow<UiState<List<BrewLog>>> = observeHouseholdScoped(
        emptyValue = emptyList(),
        errorMessage = "Geçmiş kayıtlar yüklenemedi."
    ) { hid ->
        repository.observeBrewLogs(hid)
    }

    val devicesState: StateFlow<List<HouseholdDevice>> = activeStreamTarget
        .flatMapLatest { (hid, _) ->
            if (hid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeHouseholdDevices(hid)
                .retryOnTransientPermissionDenied()
                .catch { error ->
                    val fsErr = findFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, streamKeepAlive, emptyList())

    val photoRelaysState: StateFlow<List<PhotoRelayDoc>> = activeStreamTarget
        .flatMapLatest { (hid, _) ->
            if (hid.isNullOrBlank()) flowOf(emptyList())
            else repository.observePhotoRelays(hid)
                .retryOnTransientPermissionDenied()
                .catch { error ->
                    val fsErr = findFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, streamKeepAlive, emptyList())

    val photoRequestsState: StateFlow<List<PhotoRequestDoc>> = activeStreamTarget
        .flatMapLatest { (hid, _) ->
            if (hid.isNullOrBlank()) flowOf(emptyList())
            else repository.observePhotoRequests(hid)
                .retryOnTransientPermissionDenied()
                .catch { error ->
                    val fsErr = findFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, streamKeepAlive, emptyList())

    private fun <T> observeHouseholdScoped(
        emptyValue: T,
        errorMessage: String,
        upstream: (String) -> Flow<T>
    ): StateFlow<UiState<T>> {
        var lastSuccessHid: String? = null
        var lastSuccessState: UiState.Success<T>? = null
        return activeStreamTarget
            .flatMapLatest { (hid, _) ->
                if (hid.isNullOrBlank()) {
                    lastSuccessHid = null
                    lastSuccessState = null
                    flowOf(UiState.Success(emptyValue))
                } else {
                    val cached = if (lastSuccessHid == hid) lastSuccessState else null
                    upstream(hid)
                        .retryOnTransientPermissionDenied()
                        .map<T, UiState<T>> { value ->
                            val success = UiState.Success(value)
                            lastSuccessHid = hid
                            lastSuccessState = success
                            success
                        }
                        .onStart { emit(cached ?: UiState.Loading) }
                        .unwrapFirestoreError(errorMessage)
                }
            }
            .stateIn(viewModelScope, streamKeepAlive, UiState.Loading)
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }

        if (photoSyncCoordinator != null) {
            viewModelScope.launch {
                val coreFlow = combine(
                    effectiveHouseholdId,
                    stationsState,
                    beansState,
                    brewLogsState,
                    membersState
                ) { hid, stationsUi, beansUi, logsUi, members ->
                    CoreSyncSnapshot(hid, stationsUi, beansUi, logsUi, members)
                }
                val relayFlow = combine(
                    devicesState,
                    photoRelaysState,
                    photoRequestsState
                ) { devices, relays, requests ->
                    Triple(devices, relays, requests)
                }
                combine(coreFlow, relayFlow) { core, relayTriple ->
                    core to relayTriple
                }.collect { (core, relayTriple) ->
                    val hid = core.householdId
                    if (hid.isNullOrBlank()) return@collect
                    val stations = (core.stationsUi as? UiState.Success)?.data.orEmpty()
                    val beans = (core.beansUi as? UiState.Success)?.data.orEmpty()
                    val logs = (core.logsUi as? UiState.Success)?.data.orEmpty()
                    val memberUids = core.members.map { it.uid }.filter { it.isNotBlank() }.toSet()
                    val allDataLoaded = core.stationsUi is UiState.Success &&
                        core.beansUi is UiState.Success &&
                        core.logsUi is UiState.Success
                    try {
                        photoSyncCoordinator.syncHouseholdSnapshot(
                            householdId = hid,
                            stations = stations,
                            beans = beans,
                            brewLogs = logs,
                            devices = relayTriple.first,
                            relays = relayTriple.second,
                            requests = relayTriple.third,
                            allDataLoaded = allDataLoaded,
                            memberUids = memberUids
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Ignore transient sync cycle error; next snapshot or retry recovers cleanly.
                    }
                }
            }
        }
    }

    fun retryPhotoRequest(photoId: String) {
        val hid = effectiveHouseholdId.value ?: return
        val coordinator = photoSyncCoordinator ?: return
        viewModelScope.launch {
            coordinator.retryPhotoRequest(hid, photoId)
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun selectBrewSubTab(subTab: BrewSubTab) {
        _brewSubTab.value = subTab
    }

    fun selectActiveStation(stationId: String) {
        _activeStationId.value = stationId
        effectiveHouseholdId.value?.let { hid ->
            selectionPreferences?.setLastStationId(userId, hid, stationId)
        }
    }

    fun selectBean(beanId: String) {
        _selectedBeanId.value = beanId
        effectiveHouseholdId.value?.let { hid ->
            selectionPreferences?.setLastBeanId(userId, hid, beanId)
        }
    }

    fun dismissLastSavedFeedback() {
        _lastSavedFeedback.value = null
    }

    fun preloadRecipeForLog(log: BrewLog) {
        selectActiveStation(log.stationId)
        selectBean(log.beanId)
        _preloadedRecipe.value = PreloadedBrewRecipe(
            beanId = log.beanId,
            stationId = log.stationId,
            doseG = log.doseG,
            yieldG = log.yieldG,
            timeSeconds = log.timeSeconds,
            grindSetting = log.grindSetting,
            waterTempC = log.waterTempC
        )
        _brewSubTab.value = BrewSubTab.NEW_BREW
        _selectedTab.value = MainTab.LOG
    }

    fun startBrewForBean(bean: Bean) {
        val stations = (stationsState.value as? UiState.Success)?.data.orEmpty()
        val targetStationId = resolveStationIdForBean(
            bean = bean,
            activeStationId = _activeStationId.value,
            stations = stations
        )
        if (!targetStationId.isNullOrBlank() && targetStationId != _activeStationId.value) {
            selectActiveStation(targetStationId)
        }
        selectBean(bean.id)
        _preloadedRecipe.value = null
        if (_lastSavedFeedback.value?.beanId != bean.id) {
            _lastSavedFeedback.value = null
        }
        _brewSubTab.value = BrewSubTab.NEW_BREW
        _selectedTab.value = MainTab.LOG
    }

    fun consumePreloadedRecipe() {
        _preloadedRecipe.value = null
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun skipSetupWizard() {
        _showSetupWizard.value = false
    }

    fun continueCreationInBackground() {
        _pendingCreation.value = _pendingCreation.value?.copy(isWaitingOverlayVisible = false)
    }

    fun dismissCreationError() {
        _pendingCreation.value = null
    }

    fun refreshHouseholdStreams() {
        _streamRefreshNonce.value = _streamRefreshNonce.value + 1
    }

    fun selectHousehold(context: Context, householdId: String) {
        val cachedHouse = (myHouseholdsState.value as? UiState.Success)?.data?.firstOrNull { it.id == householdId }
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.JOINING_HOUSEHOLD
            if (cachedHouse != null) {
                _optimisticHousehold.value = cachedHouse
            }
            val res = repository.switchToHousehold(householdId)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                _activeStationId.value = null
                _selectedBeanId.value = null
                _showSetupWizard.value = false
                _selectedTab.value = MainTab.LOG
            }.onFailure {
                _optimisticHousehold.value = null
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun createHousehold(context: Context, name: String) {
        val trimmed = name.trim()
        if (trimmed.length < 2) {
            emitMessage(context.getString(R.string.gate_error_name_required))
            return
        }
        if (_pendingCreation.value != null && _pendingCreation.value?.errorMessage == null) {
            // Already creating a household
            return
        }
        viewModelScope.launch {
            _pendingCreation.value = PendingHouseholdCreation(
                name = trimmed,
                isWaitingOverlayVisible = true,
                errorMessage = null
            )
            _isBusy.value = true
            _busyAction.value = BusyAction.CREATING_HOUSEHOLD
            val result = repository.createHousehold(trimmed)
            val stillWaiting = _pendingCreation.value?.isWaitingOverlayVisible == true
            result.onSuccess { created ->
                if (stillWaiting) {
                    // Show Setup Wizard immediately (0ms gap) while syncing activeHouseholdId on profile
                    _optimisticHousehold.value = created
                    _activeStationId.value = null
                    _selectedBeanId.value = null
                    _wizardStep.value = 1
                    _wizardCreatedStationId.value = null
                    _showSetupWizard.value = true
                    _pendingCreation.value = null

                    val switchRes = repository.switchToHousehold(created.id)
                    _isBusy.value = false
                    _busyAction.value = BusyAction.NONE
                    switchRes.onFailure {
                        emitMessage(context.getString(R.string.gate_creating_ready, created.name))
                    }
                } else {
                    _isBusy.value = false
                    _busyAction.value = BusyAction.NONE
                    _pendingCreation.value = null
                    emitMessage(context.getString(R.string.gate_creating_ready, created.name))
                }
            }.onFailure {
                _isBusy.value = false
                _busyAction.value = BusyAction.NONE
                val msg = context.getString(R.string.gate_creating_failed)
                _pendingCreation.value = PendingHouseholdCreation(
                    name = trimmed,
                    isWaitingOverlayVisible = false,
                    errorMessage = msg
                )
                emitMessage(msg)
            }
        }
    }

    fun joinHousehold(context: Context, rawCode: String, onJoined: () -> Unit = {}) {
        val code = rawCode.trim().uppercase()
        if (!Regex("^[A-Z0-9]{6}$").matches(code)) {
            emitMessage(context.getString(R.string.gate_error_code_format))
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.JOINING_HOUSEHOLD
            val result = repository.joinHouseholdByCode(code)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            result.onSuccess {
                _activeStationId.value = null
                _selectedBeanId.value = null
                _showSetupWizard.value = false
                _selectedTab.value = MainTab.LOG
                _streamRefreshNonce.value = _streamRefreshNonce.value + 1
                onJoined()
            }.onFailure { err ->
                when (err) {
                    is InviteCodeNotFoundException -> emitMessage(context.getString(R.string.gate_error_code_not_found))
                    is BlockedMemberException -> emitMessage(context.getString(R.string.gate_error_blocked))
                    else -> emitMessage(context.getString(R.string.error_generic))
                }
            }
        }
    }

    fun regenerateInviteCode(context: Context) {
        val house = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.ROTATING_CODE
            val res = repository.regenerateInviteCode(house)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                emitMessage(context.getString(R.string.household_code_regenerated))
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun removeMember(context: Context, targetUid: String) {
        val house = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.removeMember(house, targetUid, alsoBlock = false)
            _isBusy.value = false
            res.onSuccess {
                emitMessage(context.getString(R.string.household_remove_member_success))
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun blockMember(context: Context, targetUid: String) {
        val house = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.blockMember(house, targetUid)
            _isBusy.value = false
            res.onSuccess {
                emitMessage(context.getString(R.string.household_block_member_success))
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun unblockMember(context: Context, targetUid: String) {
        val house = (householdState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.unblockMember(house, targetUid)
            _isBusy.value = false
            res.onFailure { emitMessage(context.getString(R.string.error_generic)) }
        }
    }

    fun leaveHousehold(context: Context) {
        val house = (householdState.value as? UiState.Success)?.data ?: _optimisticHousehold.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.leaveHousehold(house, photoSyncCoordinator?.deviceId)
            _isBusy.value = false
            res.onSuccess {
                localPhotoStore?.deleteAllPhotosForHousehold(house.id)
                _optimisticHousehold.value = null
                _activeStationId.value = null
                _selectedBeanId.value = null
                _showSetupWizard.value = false
                _selectedTab.value = MainTab.LOG
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun deleteHousehold(context: Context, targetHousehold: Household? = null, onDeleted: () -> Unit = {}) {
        val house = targetHousehold ?: (householdState.value as? UiState.Success)?.data ?: _optimisticHousehold.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.DELETING_HOUSEHOLD
            val res = repository.deleteHousehold(house)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                localPhotoStore?.deleteAllPhotosForHousehold(house.id)
                if (effectiveHouseholdId.value == house.id || targetHousehold == null) {
                    _optimisticHousehold.value = null
                    _activeStationId.value = null
                    _selectedBeanId.value = null
                    _showSetupWizard.value = false
                    _lastSavedFeedback.value = null
                    _selectedTab.value = MainTab.LOG
                }
                emitMessage(context.getString(R.string.household_deleted_success))
                onDeleted()
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun saveGrinder(
        context: Context,
        existingId: String? = null,
        name: String,
        grindUnit: GrindUnit,
        cleanThreshold: Int = 100,
        calibrationNote: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val hid = effectiveHouseholdId.value ?: return
        if (name.isBlank()) {
            emitMessage(context.getString(R.string.grinders_validation_error))
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.SAVING_STATION
            val res = repository.saveGrinder(
                householdId = hid,
                existingId = existingId,
                name = name,
                grindUnit = grindUnit,
                cleanThreshold = cleanThreshold,
                calibrationNote = calibrationNote
            )
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                emitMessage(context.getString(R.string.grinders_saved_success))
                onSuccess()
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun resetGrinderClean(context: Context, grinderId: String) {
        val hid = effectiveHouseholdId.value ?: return
        val grinder = (grindersState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == grinderId }
        val previousCount = grinder?.cleanCount ?: 0
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.RESETTING_MAINTENANCE
            val res = repository.resetGrinderMaintenance(hid, grinderId)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                if (previousCount > 0) {
                    _undoSnackbarEvents.tryEmit(
                        SnackbarNotice(
                            message = context.getString(R.string.stations_grinder_reset_success),
                            actionLabel = context.getString(R.string.action_undo),
                            onAction = {
                                viewModelScope.launch {
                                    repository.restoreGrinderMaintenanceCount(hid, grinderId, previousCount)
                                        .onSuccess { emitMessage(context.getString(R.string.undo_restored_msg)) }
                                        .onFailure { emitMessage(context.getString(R.string.error_generic)) }
                                }
                            }
                        )
                    )
                } else {
                    emitMessage(context.getString(R.string.stations_grinder_reset_success))
                }
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun deleteGrinder(context: Context, grinderId: String) {
        val hid = effectiveHouseholdId.value ?: return
        val stations = (stationsState.value as? UiState.Success)?.data.orEmpty()
        val linkedStations = stations.filter { it.grinderId == grinderId }
        if (linkedStations.isNotEmpty()) {
            emitMessage(
                context.getString(
                    R.string.grinders_delete_blocked_linked,
                    linkedStations.joinToString(", ") { it.name }
                )
            )
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.DELETING_STATION
            val res = repository.deleteGrinder(hid, grinderId)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                emitMessage(context.getString(R.string.grinders_deleted_success))
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun saveStation(
        context: Context,
        existingId: String? = null,
        name: String,
        method: BrewMethod,
        machineName: String,
        selectedGrinderId: String? = null,
        grinderName: String,
        grindUnit: GrindUnit,
        maintenanceThreshold: Int,
        descalingThreshold: Int = 200,
        grinderCleanThreshold: Int = 100,
        grinderCalibrationNote: String = "",
        photoId: String = "",
        photoData: String = "",
        fromWizard: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        val hid = effectiveHouseholdId.value ?: return
        val hasSelectedGrinder = !selectedGrinderId.isNullOrBlank()
        if (name.isBlank() || machineName.isBlank() || (!hasSelectedGrinder && grinderName.isBlank())) {
            emitMessage(context.getString(R.string.stations_validation_error))
            return
        }
        val oldPhotoId = existingId?.let { id ->
            (stationsState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }?.photoId
        }.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.SAVING_STATION
            val res = repository.saveStation(
                householdId = hid,
                existingId = existingId,
                name = name,
                method = method,
                machineName = machineName,
                selectedGrinderId = selectedGrinderId,
                grinderName = grinderName,
                grindUnit = grindUnit,
                maintenanceThreshold = maintenanceThreshold,
                descalingThreshold = descalingThreshold,
                grinderCleanThreshold = grinderCleanThreshold,
                grinderCalibrationNote = grinderCalibrationNote,
                photoId = photoId,
                photoData = photoData
            )
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess { id ->
                if (photoId.isNotBlank() && photoId != oldPhotoId) {
                    photoSyncCoordinator?.publishNewPhotoIfNeeded(hid, photoId, devicesState.value)
                }
                if (oldPhotoId.isNotBlank() && oldPhotoId != photoId) {
                    repository.cleanupPhotoArtifacts(hid, oldPhotoId)
                    localPhotoStore?.deletePhoto(oldPhotoId)
                }
                selectActiveStation(id)
                if (fromWizard) {
                    _wizardCreatedMethod.value = method
                    _wizardCreatedStationId.value = id
                    _wizardStep.value = 2
                }
                onSuccess()
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun deleteStation(context: Context, stationId: String) {
        val hid = effectiveHouseholdId.value ?: return
        val oldPhotoId = (stationsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == stationId }?.photoId.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.DELETING_STATION
            val res = repository.deleteStation(hid, stationId)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                if (oldPhotoId.isNotBlank()) {
                    repository.cleanupPhotoArtifacts(hid, oldPhotoId)
                    localPhotoStore?.deletePhoto(oldPhotoId)
                }
                if (_activeStationId.value == stationId) {
                    _activeStationId.value = null
                    selectionPreferences?.setLastStationId(userId, hid, null)
                }
                emitMessage(context.getString(R.string.stations_deleted_success))
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun resetMaintenance(
        context: Context,
        stationId: String,
        type: MaintenanceType = MaintenanceType.GROUP
    ) {
        val hid = effectiveHouseholdId.value ?: return
        val station = (stationsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == stationId }
        if (type == MaintenanceType.GRINDER && station != null && station.grinderId.isNotBlank()) {
            val grinderExists = (grindersState.value as? UiState.Success)?.data
                ?.any { it.id == station.grinderId } == true
            if (grinderExists) {
                resetGrinderClean(context, station.grinderId)
                return
            }
        }
        val previousCount = when (type) {
            MaintenanceType.GROUP -> station?.shotCount ?: 0
            MaintenanceType.DESCALING -> station?.descalingCount ?: 0
            MaintenanceType.GRINDER -> station?.grinderCleanCount ?: 0
        }
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.RESETTING_MAINTENANCE
            val res = repository.resetStationMaintenance(hid, stationId, type)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                val msgRes = when (type) {
                    MaintenanceType.GROUP -> R.string.stations_maintenance_reset_success
                    MaintenanceType.DESCALING -> R.string.stations_descaling_reset_success
                    MaintenanceType.GRINDER -> R.string.stations_grinder_reset_success
                }
                if (previousCount > 0) {
                    _undoSnackbarEvents.tryEmit(
                        SnackbarNotice(
                            message = context.getString(msgRes),
                            actionLabel = context.getString(R.string.action_undo),
                            onAction = {
                                viewModelScope.launch {
                                    repository.restoreStationMaintenanceCount(hid, stationId, type, previousCount)
                                        .onSuccess { emitMessage(context.getString(R.string.undo_restored_msg)) }
                                        .onFailure { emitMessage(context.getString(R.string.error_generic)) }
                                }
                            }
                        )
                    )
                } else {
                    emitMessage(context.getString(msgRes))
                }
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun saveBean(
        context: Context,
        existingId: String? = null,
        name: String,
        roaster: String,
        method: BrewMethod,
        stationId: String?,
        roastDate: String,
        initialWeightG: Double,
        degassingDays: Int,
        expectedTastingNotes: List<String>,
        region: String = "",
        variety: String = "",
        process: String = "",
        altitude: String = "",
        photoId: String = "",
        photoData: String = "",
        remainingWeightG: Double? = null,
        fromWizard: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        val hid = effectiveHouseholdId.value ?: return
        if (name.isBlank() || roaster.isBlank() || !DialInEngine.isValidIsoDate(roastDate) || initialWeightG <= 0.0) {
            emitMessage(context.getString(R.string.beans_validation_error))
            return
        }
        val oldPhotoId = existingId?.let { id ->
            (beansState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }?.photoId
        }.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.SAVING_BEAN
            val res = repository.saveBean(
                householdId = hid,
                existingId = existingId,
                name = name,
                roaster = roaster,
                method = method,
                stationId = stationId,
                roastDate = roastDate,
                initialWeightG = initialWeightG,
                degassingDays = degassingDays,
                expectedTastingNotes = expectedTastingNotes,
                region = region,
                variety = variety,
                process = process,
                altitude = altitude,
                photoId = photoId,
                photoData = photoData,
                remainingWeightG = remainingWeightG
            )
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess { id ->
                if (photoId.isNotBlank() && photoId != oldPhotoId) {
                    photoSyncCoordinator?.publishNewPhotoIfNeeded(hid, photoId, devicesState.value)
                }
                if (oldPhotoId.isNotBlank() && oldPhotoId != photoId) {
                    repository.cleanupPhotoArtifacts(hid, oldPhotoId)
                    localPhotoStore?.deletePhoto(oldPhotoId)
                }
                selectBean(id)
                if (fromWizard) {
                    _showSetupWizard.value = false
                    _brewSubTab.value = BrewSubTab.NEW_BREW
                    _selectedTab.value = MainTab.LOG
                }
                onSuccess()
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun deleteBean(context: Context, beanId: String) {
        val hid = effectiveHouseholdId.value ?: return
        val oldPhotoId = (beansState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == beanId }?.photoId.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.DELETING_BEAN
            val res = repository.deleteBean(hid, beanId)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                if (oldPhotoId.isNotBlank()) {
                    repository.cleanupPhotoArtifacts(hid, oldPhotoId)
                    localPhotoStore?.deletePhoto(oldPhotoId)
                }
                if (_selectedBeanId.value == beanId) {
                    val remaining = (beansState.value as? UiState.Success)?.data
                        ?.filter { it.id != beanId }.orEmpty()
                    val nextId = remaining.firstOrNull { !it.isEmpty() }?.id
                        ?: remaining.firstOrNull()?.id
                    _selectedBeanId.value = nextId
                    selectionPreferences?.setLastBeanId(userId, hid, nextId)
                }
                emitMessage(context.getString(R.string.beans_deleted_success))
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun restockBean(context: Context, beanId: String, addedWeightG: Double, newRoastDate: String) {
        val hid = effectiveHouseholdId.value ?: return
        if (addedWeightG <= 0.0 || !DialInEngine.isValidIsoDate(newRoastDate)) {
            emitMessage(context.getString(R.string.beans_validation_error))
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.RESTOCKING_BEAN
            val res = repository.restockBean(hid, beanId, addedWeightG, newRoastDate)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                emitMessage(context.getString(R.string.beans_restock_success, DialInEngine.formatNumber(addedWeightG)))
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun logBrew(
        context: Context,
        station: BrewStation,
        bean: Bean,
        doseG: Double,
        yieldG: Double,
        timeSeconds: Int,
        grindSetting: Double,
        waterTempC: Double?,
        waterProfile: String = "",
        equipmentDetail: String = "",
        tdsPercent: Double? = null,
        grindPhotoId: String = "",
        grindPhotoData: String = "",
        tastingNotes: List<String>,
        rating: Int,
        notes: String
    ) {
        val hid = effectiveHouseholdId.value ?: return
        val coreNotes = tastingNotes.mapNotNull { TastingNote.fromKey(it) }
        val recommendation = DialInEngine.evaluate(
            context = context,
            method = station.methodEnum(),
            doseG = doseG,
            yieldG = yieldG,
            timeSeconds = timeSeconds,
            tastingNotes = coreNotes,
            rating = rating,
            waterTempC = waterTempC
        )
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.SAVING_BREW
            val res = repository.logBrewAtomic(
                householdId = hid,
                beanId = bean.id,
                stationId = station.id,
                doseG = doseG,
                yieldG = yieldG,
                timeSeconds = timeSeconds,
                grindSetting = grindSetting,
                waterTempC = waterTempC,
                waterProfile = waterProfile,
                equipmentDetail = equipmentDetail,
                tdsPercent = tdsPercent,
                grindPhotoId = grindPhotoId,
                grindPhotoData = grindPhotoData,
                tastingNotes = tastingNotes,
                rating = rating,
                notes = notes,
                recommendationKey = recommendation.key,
                recommendation = recommendation.message,
                grinderId = station.grinderId.takeIf { it.isNotBlank() }
            )
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess { logId ->
                if (grindPhotoId.isNotBlank()) {
                    photoSyncCoordinator?.publishNewPhotoIfNeeded(hid, grindPhotoId, devicesState.value)
                }
                val newShots = station.shotCount + 1
                val newDescale = station.descalingCount + 1
                val newGrinder = station.grinderCleanCount + 1
                val dueLabels = mutableListOf<String>()
                if (station.maintenanceThreshold > 0 && newShots >= station.maintenanceThreshold) {
                    dueLabels += context.getString(R.string.maint_type_group_short, newShots, station.maintenanceThreshold)
                }
                if (station.descalingThreshold > 0 && newDescale >= station.descalingThreshold) {
                    dueLabels += context.getString(R.string.maint_type_descaling_short, newDescale, station.descalingThreshold)
                }
                if (station.grinderCleanThreshold > 0 && newGrinder >= station.grinderCleanThreshold) {
                    dueLabels += context.getString(R.string.maint_type_grinder_short, newGrinder, station.grinderCleanThreshold)
                }
                val dueSummary = dueLabels.takeIf { it.isNotEmpty() }?.joinToString(" · ")
                val maintenanceDue = if (station.maintenanceThreshold > 0 && newShots >= station.maintenanceThreshold) newShots else null

                if (dueSummary != null) {
                    MaintenanceNotificationHelper.showMaintenanceDueNotification(
                        context = context,
                        stationId = station.id,
                        stationName = station.name,
                        dueSummary = dueSummary
                    )
                }

                _lastSavedFeedback.value = LastSavedFeedback(
                    logId = logId,
                    beanId = bean.id,
                    recommendation = recommendation,
                    doseG = doseG,
                    isPinned = false,
                    maintenanceDueCount = maintenanceDue,
                    maintenanceThreshold = if (maintenanceDue != null) station.maintenanceThreshold else null,
                    maintenanceDueSummary = dueSummary
                )
                emitMessage(context.getString(R.string.log_stock_deducted, DialInEngine.formatNumber(doseG)))
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun updateBrewLog(
        context: Context,
        log: BrewLog,
        method: BrewMethod,
        doseG: Double,
        yieldG: Double,
        timeSeconds: Int,
        grindSetting: Double,
        waterTempC: Double?,
        clearWaterTemp: Boolean = false,
        waterProfile: String = "",
        equipmentDetail: String = "",
        tdsPercent: Double? = null,
        clearTds: Boolean = false,
        grindPhotoId: String? = null,
        grindPhotoData: String? = null,
        tastingNotes: List<String>,
        rating: Int,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        val hid = effectiveHouseholdId.value ?: return
        val coreNotes = tastingNotes.mapNotNull { TastingNote.fromKey(it) }
        val rec = DialInEngine.evaluate(
            context = context,
            method = method,
            doseG = doseG,
            yieldG = yieldG,
            timeSeconds = timeSeconds,
            tastingNotes = coreNotes,
            rating = rating,
            waterTempC = if (clearWaterTemp) null else waterTempC
        )
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.UPDATING_BREW
            val res = repository.updateBrewLog(
                householdId = hid,
                logId = log.id,
                doseG = doseG,
                yieldG = yieldG,
                timeSeconds = timeSeconds,
                grindSetting = grindSetting,
                waterTempC = waterTempC,
                clearWaterTemp = clearWaterTemp,
                waterProfile = waterProfile,
                equipmentDetail = equipmentDetail,
                tdsPercent = tdsPercent,
                clearTds = clearTds,
                grindPhotoId = grindPhotoId,
                grindPhotoData = grindPhotoData,
                tastingNotes = tastingNotes,
                rating = rating,
                notes = notes,
                recommendationKey = rec.key,
                recommendation = rec.message
            )
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                if (grindPhotoId != null && grindPhotoId != log.grindPhotoId) {
                    if (grindPhotoId.isNotBlank()) {
                        photoSyncCoordinator?.publishNewPhotoIfNeeded(hid, grindPhotoId, devicesState.value)
                    }
                    if (log.grindPhotoId.isNotBlank()) {
                        repository.cleanupPhotoArtifacts(hid, log.grindPhotoId)
                        localPhotoStore?.deletePhoto(log.grindPhotoId)
                    }
                }
                if (log.isShared && log.shareId.isNotBlank() && log.userId == userId) {
                    val bean = (beansState.value as? UiState.Success)?.data?.firstOrNull { it.id == log.beanId }
                    val station = (stationsState.value as? UiState.Success)?.data?.firstOrNull { it.id == log.stationId }
                    val updatedLog = log.copy(
                        doseG = doseG,
                        yieldG = yieldG,
                        timeSeconds = timeSeconds,
                        grindSetting = grindSetting,
                        waterTempC = if (clearWaterTemp) null else waterTempC,
                        waterProfile = waterProfile,
                        equipmentDetail = equipmentDetail,
                        tdsPercent = if (clearTds) null else tdsPercent,
                        tastingNotes = tastingNotes,
                        rating = rating,
                        notes = notes
                    )
                    repository.publishSharedBrew(hid, updatedLog, bean, station, log.shareId)
                }
                onSuccess()
            }.onFailure { emitMessage(context.getString(R.string.error_generic)) }
        }
    }

    fun shareBrewLog(
        context: Context,
        log: BrewLog,
        bean: Bean?,
        station: BrewStation?,
        onReady: (shareUrl: String, shareId: String) -> Unit
    ) {
        val hid = effectiveHouseholdId.value ?: return
        val targetShareId = if (log.isShared && log.shareId.isNotBlank() && log.userId == userId) {
            log.shareId
        } else {
            BrewShareLinkHelper.generateShareId()
        }
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.SHARING_BREW
            val res = repository.publishSharedBrew(
                householdId = hid,
                log = log,
                bean = bean,
                station = station,
                shareId = targetShareId
            )
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess { savedShareId ->
                val url = BrewShareLinkHelper.buildShareUrl(savedShareId)
                onReady(url, savedShareId)
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun unshareBrewLog(context: Context, log: BrewLog, onSuccess: () -> Unit = {}) {
        val hid = effectiveHouseholdId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.UNSHARING_BREW
            val res = repository.unshareBrewLog(hid, log)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                emitMessage(context.getString(R.string.share_unshared_success))
                onSuccess()
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun loadSharedBrew(shareId: String) {
        val clean = shareId.trim()
        if (!BrewShareLinkHelper.isValidShareId(clean)) {
            _sharedBrewPreviewState.value = SharedBrewPreviewUiState.NotFound(clean)
            return
        }
        viewModelScope.launch {
            _sharedBrewPreviewState.value = SharedBrewPreviewUiState.Loading(clean)
            val res = repository.getSharedBrew(clean)
            res.onSuccess { shared ->
                _sharedBrewPreviewState.value = if (shared != null) {
                    SharedBrewPreviewUiState.Loaded(shared)
                } else {
                    SharedBrewPreviewUiState.NotFound(clean)
                }
            }.onFailure { err ->
                _sharedBrewPreviewState.value = SharedBrewPreviewUiState.Error(
                    shareId = clean,
                    message = err.message.orEmpty()
                )
            }
        }
    }

    fun dismissSharedBrewPreview() {
        _sharedBrewPreviewState.value = SharedBrewPreviewUiState.Idle
    }

    fun importSharedBrewToForm(
        context: Context,
        sharedBrew: SharedBrew,
        targetStation: BrewStation,
        targetBean: Bean,
        includeReferenceNote: Boolean
    ) {
        val noteBody = if (includeReferenceNote) {
            val gearText = listOf(sharedBrew.machineName, sharedBrew.grinderName)
                .filter { it.isNotBlank() }
                .joinToString(" / ")
            val unitLabel = context.getString(sharedBrew.grindUnitEnum().labelRes)
            val beanRef = listOf(sharedBrew.beanName, sharedBrew.beanRoaster)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            buildString {
                appendLine(context.getString(R.string.shared_brew_import_note_header, sharedBrew.authorName))
                if (beanRef.isNotBlank()) {
                    appendLine(context.getString(R.string.shared_brew_import_note_bean, beanRef))
                }
                val grindSummary = "${DialInEngine.formatNumber(sharedBrew.grindSetting)} $unitLabel"
                if (gearText.isNotBlank()) {
                    appendLine(context.getString(R.string.shared_brew_import_note_gear, gearText, grindSummary))
                } else {
                    appendLine(context.getString(R.string.shared_brew_import_note_grind_only, grindSummary))
                }
                if (sharedBrew.equipmentDetail.isNotBlank()) {
                    appendLine(sharedBrew.equipmentDetail)
                }
                if (sharedBrew.notes.isNotBlank()) {
                    append(sharedBrew.notes)
                }
            }.trim().take(500)
        } else {
            ""
        }

        selectActiveStation(targetStation.id)
        selectBean(targetBean.id)
        _preloadedRecipe.value = PreloadedBrewRecipe(
            beanId = targetBean.id,
            stationId = targetStation.id,
            doseG = sharedBrew.doseG,
            yieldG = sharedBrew.yieldG,
            timeSeconds = sharedBrew.timeSeconds,
            grindSetting = sharedBrew.grindSetting,
            waterTempC = sharedBrew.waterTempC,
            waterProfile = sharedBrew.waterProfile,
            equipmentDetail = if (includeReferenceNote) sharedBrew.equipmentDetail else "",
            tdsPercent = sharedBrew.tdsPercent,
            notes = noteBody
        )
        _sharedBrewPreviewState.value = SharedBrewPreviewUiState.Idle
        _brewSubTab.value = BrewSubTab.NEW_BREW
        _selectedTab.value = MainTab.LOG
        emitMessage(context.getString(R.string.shared_brew_imported_msg))
    }

    fun toggleSweetSpot(context: Context, beanId: String, logId: String, pin: Boolean) {
        val hid = effectiveHouseholdId.value ?: return
        val currentLogs = (brewLogsState.value as? UiState.Success)?.data ?: emptyList()
        val pinnedIds = currentLogs.filter { it.beanId == beanId && it.isPinnedSweetSpot }.map { it.id }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.toggleSweetSpot(hid, beanId, logId, pin, pinnedIds)
            _isBusy.value = false
            res.onSuccess {
                if (_lastSavedFeedback.value?.logId == logId) {
                    _lastSavedFeedback.value = _lastSavedFeedback.value?.copy(isPinned = pin)
                }
                if (pin) emitMessage(context.getString(R.string.log_sweet_spot_pinned))
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun deleteBrewLog(context: Context, log: BrewLog, restoreStock: Boolean) {
        val hid = effectiveHouseholdId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _busyAction.value = BusyAction.DELETING_BREW
            val res = repository.deleteBrewLog(hid, log, restoreStock)
            _isBusy.value = false
            _busyAction.value = BusyAction.NONE
            res.onSuccess {
                val photoIdToCleanup = log.grindPhotoId
                if (photoIdToCleanup.isNotBlank()) {
                    pendingPhotoCleanupJobs.remove(photoIdToCleanup)?.cancel()
                    pendingPhotoCleanupJobs[photoIdToCleanup] = viewModelScope.launch {
                        delay(15_000L)
                        repository.cleanupPhotoArtifacts(hid, photoIdToCleanup)
                        localPhotoStore?.deletePhoto(photoIdToCleanup)
                        pendingPhotoCleanupJobs.remove(photoIdToCleanup)
                    }
                }
                if (_lastSavedFeedback.value?.logId == log.id) {
                    _lastSavedFeedback.value = null
                }
                val msg = context.getString(
                    if (restoreStock) R.string.history_deleted_restored
                    else R.string.history_deleted_only
                )
                _undoSnackbarEvents.tryEmit(
                    SnackbarNotice(
                        message = msg,
                        actionLabel = context.getString(R.string.action_undo),
                        onAction = {
                            if (photoIdToCleanup.isNotBlank()) {
                                pendingPhotoCleanupJobs.remove(photoIdToCleanup)?.cancel()
                            }
                            viewModelScope.launch {
                                repository.logBrewAtomic(
                                    householdId = hid,
                                    beanId = log.beanId,
                                    stationId = log.stationId,
                                    doseG = log.doseG,
                                    yieldG = log.yieldG,
                                    timeSeconds = log.timeSeconds,
                                    grindSetting = log.grindSetting,
                                    waterTempC = log.waterTempC,
                                    waterProfile = log.waterProfile,
                                    equipmentDetail = log.equipmentDetail,
                                    tdsPercent = log.tdsPercent,
                                    grindPhotoId = log.grindPhotoId,
                                    grindPhotoData = log.grindPhotoData,
                                    tastingNotes = log.tastingNotes,
                                    rating = log.rating,
                                    notes = log.notes,
                                    recommendationKey = log.recommendationKey,
                                    recommendation = log.recommendation,
                                    isPinnedSweetSpot = log.isPinnedSweetSpot,
                                    adjustInventoryAndCounters = restoreStock,
                                    grinderId = log.grinderId.takeIf { it.isNotBlank() }
                                ).onSuccess {
                                    emitMessage(context.getString(R.string.undo_restored_msg))
                                }.onFailure {
                                    emitMessage(context.getString(R.string.error_generic))
                                }
                            }
                        }
                    )
                )
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    fun submitFeedback(
        context: Context,
        category: String,
        message: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitFeedback(category, message)
            _isBusy.value = false
            res.onSuccess {
                emitMessage(context.getString(R.string.feedback_sent_success))
                onSuccess()
            }.onFailure {
                emitMessage(context.getString(R.string.error_generic))
            }
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.retryOnTransientPermissionDenied():
        kotlinx.coroutines.flow.Flow<T> = retryWhen { cause, attempt ->
        val fsErr = findFirestoreException(cause)
        if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && attempt < 3) {
            delay(450L * (attempt + 1))
            true
        } else {
            false
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<UiState<T>>.unwrapFirestoreError(
        fallbackMessage: String
    ): kotlinx.coroutines.flow.Flow<UiState<T>> = catch { error ->
        val fsErr = findFirestoreException(error)
        if (fsErr == null && error is CancellationException) throw error
        emit(UiState.Error((fsErr ?: error).message ?: fallbackMessage))
    }

    private fun findFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    companion object {
        fun resolveStationIdForBean(
            bean: Bean,
            activeStationId: String?,
            stations: List<BrewStation>
        ): String? {
            val linkedId = bean.stationId
            if (!linkedId.isNullOrBlank() && stations.any { it.id == linkedId }) {
                return linkedId
            }
            val current = stations.firstOrNull { it.id == activeStationId }
            if (current != null && current.methodEnum() == bean.methodEnum()) {
                return current.id
            }
            return stations.firstOrNull { it.methodEnum() == bean.methodEnum() }?.id
                ?: current?.id
                ?: stations.firstOrNull()?.id
        }
    }
}

private data class CoreSyncSnapshot(
    val householdId: String?,
    val stationsUi: UiState<List<BrewStation>>,
    val beansUi: UiState<List<Bean>>,
    val logsUi: UiState<List<BrewLog>>,
    val members: List<HouseholdMember> = emptyList()
)
