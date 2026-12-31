package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.CoffeeMaker
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.CoffeeMaker
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ByokKeyStore
import com.example.data.AdminRepository
import com.example.data.BrewShareLinkHelper
import com.example.data.DialInEngine
import com.example.data.DialInRepository
import com.example.data.InviteLinkHelper
import com.example.data.LocalPhotoStore
import com.example.data.SelectionPreferences
import com.example.data.model.AdminAccess
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.UiState
import com.example.data.signOutFromApp
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.BrewShareManagementDialog
import com.example.ui.components.DialInPhotoEnv
import com.example.ui.components.LocalDialInPhotoEnv
import com.example.ui.components.RecipeShareHelper
import com.example.ui.components.SharedBrewPreviewSheet
import com.example.ui.screens.AdminPanelDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BeansScreen
import com.example.ui.screens.BrewHubScreen
import com.example.ui.screens.HouseholdGateScreen
import com.example.ui.screens.HouseholdScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupWizardScreen
import com.example.ui.screens.StationsScreen
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberResting
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInTheme
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoObsidian
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.AppUpdateViewModel
import com.example.ui.viewmodel.ByokAiViewModel
import com.example.ui.viewmodel.BrewSubTab
import com.example.ui.viewmodel.BusyAction
import com.example.ui.viewmodel.DialInViewModel
import com.example.ui.viewmodel.MainTab
import com.example.update.AppUpdateState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private var pendingInviteCode by mutableStateOf<String?>(null)
    private var pendingSharedBrewId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        extractInviteCode(intent)?.let { pendingInviteCode = it }
        extractSharedBrewId(intent)?.let { pendingSharedBrewId = it }

        setContent {
            DialInTheme {
                DialInRoot(
                    pendingInviteCode = pendingInviteCode,
                    onConsumePendingInvite = { pendingInviteCode = null },
                    pendingSharedBrewId = pendingSharedBrewId,
                    onConsumePendingSharedBrew = { pendingSharedBrewId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractInviteCode(intent)?.let { pendingInviteCode = it }
        extractSharedBrewId(intent)?.let { pendingSharedBrewId = it }
    }

    private fun extractInviteCode(intent: Intent?): String? =
        InviteLinkHelper.extractCodeFromUri(intent?.data)

    private fun extractSharedBrewId(intent: Intent?): String? =
        BrewShareLinkHelper.extractShareIdFromUri(intent?.data)
}

@Composable
private fun DialInRoot(
    pendingInviteCode: String?,
    onConsumePendingInvite: () -> Unit,
    pendingSharedBrewId: String?,
    onConsumePendingSharedBrew: () -> Unit
) {
    val context = LocalContext.current
    val updateVm: AppUpdateViewModel = viewModel()
    val updateState by updateVm.updateState.collectAsStateWithLifecycle()
    val showUpdateDialog by updateVm.showDialog.collectAsStateWithLifecycle()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    LaunchedEffect(Unit) {
        updateVm.checkForUpdates(context, isManual = false)
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(
            pendingInviteCode = pendingInviteCode,
            pendingSharedBrewId = pendingSharedBrewId,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedApp(
                currentUserId = uid,
                pendingInviteCode = pendingInviteCode,
                onConsumePendingInvite = onConsumePendingInvite,
                pendingSharedBrewId = pendingSharedBrewId,
                onConsumePendingSharedBrew = onConsumePendingSharedBrew,
                updateVm = updateVm,
                updateState = updateState
            )
        }
    }

    if (showUpdateDialog) {
        AppUpdateDialog(
            currentVersionLabel = updateVm.currentVersionLabel,
            updateState = updateState,
            onDismiss = { updateVm.dismissUpdateDialog() },
            onOpenReleasePage = { release -> updateVm.openReleasePage(context, release) },
            onRetryCheck = { updateVm.checkForUpdates(context, isManual = true) }
        )
    }
}

@Composable
private fun AuthenticatedApp(
    currentUserId: String,
    pendingInviteCode: String?,
    onConsumePendingInvite: () -> Unit,
    pendingSharedBrewId: String?,
    onConsumePendingSharedBrew: () -> Unit,
    updateVm: AppUpdateViewModel,
    updateState: AppUpdateState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val repository = remember(context) { DialInRepository(context) }
    val localPhotoStore = remember(context) { LocalPhotoStore(context) }
    val selectionPreferences = remember(context) { SelectionPreferences(context) }
    val byokKeyStore = remember(context) { ByokKeyStore(context) }

    val vm: DialInViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer { DialInViewModel(currentUserId, repository, localPhotoStore, selectionPreferences) }
        }
    )
    val aiVm: ByokAiViewModel = viewModel(
        key = "byok_$currentUserId",
        factory = viewModelFactory {
            initializer { ByokAiViewModel(byokKeyStore, localPhotoStore) }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val myHouseholdsState by vm.myHouseholdsState.collectAsStateWithLifecycle()
    val householdState by vm.householdState.collectAsStateWithLifecycle()
    val optimisticHousehold by vm.optimisticHousehold.collectAsStateWithLifecycle()
    val members by vm.membersState.collectAsStateWithLifecycle()
    val grindersState by vm.grindersState.collectAsStateWithLifecycle()
    val stationsState by vm.stationsState.collectAsStateWithLifecycle()
    val beansState by vm.beansState.collectAsStateWithLifecycle()
    val logsState by vm.brewLogsState.collectAsStateWithLifecycle()
    val photoRelays by vm.photoRelaysState.collectAsStateWithLifecycle()
    val photoRequests by vm.photoRequestsState.collectAsStateWithLifecycle()
    val localPhotoVersion by vm.localPhotoChangeVersion.collectAsStateWithLifecycle()
    val globalAppConfig by vm.globalAppConfigState.collectAsStateWithLifecycle()
    LaunchedEffect(globalAppConfig?.blockedGeminiModels) {
        aiVm.updateBlockedGeminiModels(globalAppConfig?.blockedGeminiModels.orEmpty())
    }
    val authUser = Firebase.auth.currentUser
    val isAppAdmin = remember(authUser?.email, authUser?.isEmailVerified) {
        AdminAccess.isAdmin(authUser?.email, authUser?.isEmailVerified == true)
    }
    var showAdminPanel by rememberSaveable { mutableStateOf(false) }
    var dismissedBannerKey by rememberSaveable { mutableStateOf("") }
    var dismissedMinVerKey by rememberSaveable { mutableStateOf("") }
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    var savedTabName by rememberSaveable { mutableStateOf(selectedTab.name) }
    var tabRestored by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val restored = MainTab.entries.firstOrNull { it.name == savedTabName }
        if (restored != null && restored != vm.selectedTab.value) {
            vm.selectTab(restored)
        }
        tabRestored = true
    }
    LaunchedEffect(selectedTab, tabRestored) {
        if (tabRestored && vm.selectedTab.value == selectedTab) {
            savedTabName = selectedTab.name
        }
    }
    val brewSubTab by vm.brewSubTab.collectAsStateWithLifecycle()
    val activeStationId by vm.activeStationId.collectAsStateWithLifecycle()
    val selectedBeanId by vm.selectedBeanId.collectAsStateWithLifecycle()
    val showWizard by vm.showSetupWizard.collectAsStateWithLifecycle()
    val wizardStep by vm.wizardStep.collectAsStateWithLifecycle()
    val wizardMethod by vm.wizardCreatedMethod.collectAsStateWithLifecycle()
    val wizardStationId by vm.wizardCreatedStationId.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val busyAction by vm.busyAction.collectAsStateWithLifecycle()
    val pendingCreation by vm.pendingCreation.collectAsStateWithLifecycle()
    val lastSavedFeedback by vm.lastSavedFeedback.collectAsStateWithLifecycle()
    val preloadedRecipe by vm.preloadedRecipe.collectAsStateWithLifecycle()
    val sharedBrewPreviewState by vm.sharedBrewPreviewState.collectAsStateWithLifecycle()
    val aiSettingsState by aiVm.settingsState.collectAsStateWithLifecycle()
    val isScanningLabel by aiVm.isScanningLabel.collectAsStateWithLifecycle()
    val isParsingBrewText by aiVm.isParsingBrewText.collectAsStateWithLifecycle()
    val isSuggestingStarter by aiVm.isSuggestingStarter.collectAsStateWithLifecycle()
    val aiCoachState by aiVm.coachState.collectAsStateWithLifecycle()
    var managingSharedLog by remember { mutableStateOf<Triple<BrewLog, Bean?, BrewStation?>?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.snackbarEvents.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(vm) {
        vm.undoSnackbarEvents.collect { notice ->
            val result = snackbarHostState.showSnackbar(
                message = notice.message,
                actionLabel = notice.actionLabel,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                notice.onAction?.invoke()
            }
        }
    }
    LaunchedEffect(updateVm) {
        updateVm.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    val doSignOut = {
        signOutFromApp(credentialManager = credentialManager, scope = scope)
    }

    val profile = (profileState as? UiState.Success)?.data
    val household = (householdState as? UiState.Success)?.data ?: optimisticHousehold

    LaunchedEffect(pendingSharedBrewId, household?.id) {
        if (household != null && !pendingSharedBrewId.isNullOrBlank()) {
            vm.loadSharedBrew(pendingSharedBrewId)
            onConsumePendingSharedBrew()
        }
    }

    val handleShareLog: (BrewLog, Bean?, BrewStation?) -> Unit = { log, bean, station ->
        if (log.isShared && log.shareId.isNotBlank() && log.userId == currentUserId) {
            managingSharedLog = Triple(log, bean, station)
        } else {
            vm.shareBrewLog(context, log, bean, station) { shareUrl, _ ->
                RecipeShareHelper.shareRecipe(context, bean, station, log, shareUrl)
            }
        }
    }

    // Deep-link switch confirmation if already inside another household
    var deepLinkSwitchConfirm by remember(pendingInviteCode, household?.id) {
        mutableStateOf(
            if (household != null && !pendingInviteCode.isNullOrBlank() && pendingInviteCode != household.inviteCode) {
                pendingInviteCode
            } else null
        )
    }

    val photoEnv = remember(
        household?.id,
        localPhotoStore,
        photoRelays,
        photoRequests,
        localPhotoVersion
    ) {
        DialInPhotoEnv(
            householdId = household?.id.orEmpty(),
            localPhotoStore = localPhotoStore,
            relaysById = photoRelays.associateBy { it.photoId.ifBlank { it.id } },
            requestsById = photoRequests.associateBy { it.photoId.ifBlank { it.id } },
            localVersion = localPhotoVersion,
            onRetryPhotoRequest = { pid ->
                vm.retryPhotoRequest(pid)
                vm.emitMessage(context.getString(R.string.photo_unavailable_retry_msg))
            }
        )
    }

    CompositionLocalProvider(LocalDialInPhotoEnv provides photoEnv) {
    Scaffold(
        containerColor = EspressoObsidian,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        when {
            profileState is UiState.Loading -> {
                LoadingCenter(message = stringResource(R.string.loading_profile))
            }
            household == null && householdState is UiState.Loading -> {
                LoadingCenter(message = stringResource(R.string.loading_household))
            }
            household == null -> {
                HouseholdGateScreen(
                    currentUserId = currentUserId,
                    myHouseholdsState = myHouseholdsState,
                    pendingInviteCode = pendingInviteCode,
                    pendingSharedBrewId = pendingSharedBrewId,
                    pendingCreation = pendingCreation,
                    busyAction = busyAction,
                    onCreateHousehold = { vm.createHousehold(context, it) },
                    onContinueCreationInBackground = { vm.continueCreationInBackground() },
                    onDismissCreationError = { vm.dismissCreationError() },
                    onSelectHousehold = { vm.selectHousehold(context, it) },
                    onDeleteHousehold = { vm.deleteHousehold(context, it) },
                    onJoinHousehold = { vm.joinHousehold(context, it) },
                    onConsumePendingInvite = onConsumePendingInvite,
                    onSignOut = doSignOut
                )
            }
            showWizard -> {
                SetupWizardScreen(
                    step = wizardStep,
                    createdMethod = wizardMethod,
                    isBusy = isBusy,
                    onCreateFirstStation = { name, method, machine, grinder, unit, threshold ->
                        vm.saveStation(
                            context = context,
                            name = name,
                            method = method,
                            machineName = machine,
                            grinderName = grinder,
                            grindUnit = unit,
                            maintenanceThreshold = threshold,
                            descalingThreshold = if (method == BrewMethod.FILTER) 0 else 200,
                            fromWizard = true
                        )
                    },
                    onCreateFirstBean = { name, roaster, method, roastDate, weight, degassing, notes, region, variety, process, altitude ->
                        vm.saveBean(
                            context = context,
                            name = name,
                            roaster = roaster,
                            method = method,
                            stationId = wizardStationId,
                            roastDate = roastDate,
                            initialWeightG = weight,
                            degassingDays = degassing,
                            expectedTastingNotes = notes,
                            region = region,
                            variety = variety,
                            process = process,
                            altitude = altitude,
                            fromWizard = true
                        )
                    },
                    onSkip = { vm.skipSetupWizard() }
                )
            }
            else -> {
                val rawStations = (stationsState as? UiState.Success)?.data.orEmpty()
                val grinders = (grindersState as? UiState.Success)?.data.orEmpty()
                val grindersById = remember(grinders) { grinders.associateBy { it.id } }
                val stations = remember(rawStations, grindersById) {
                    rawStations.map { st -> st.resolvedWith(grindersById[st.grinderId]) }
                }
                val beans = (beansState as? UiState.Success)?.data.orEmpty()
                val brewLogs = (logsState as? UiState.Success)?.data.orEmpty()
                val activeStation = stations.firstOrNull { it.id == activeStationId } ?: stations.firstOrNull()

                if (selectedTab != MainTab.LOG) {
                    BackHandler { vm.selectTab(MainTab.LOG) }
                }

                val showTopStationSelector = selectedTab == MainTab.LOG ||
                    selectedTab == MainTab.BEANS ||
                    selectedTab == MainTab.STATIONS

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 700.dp

                    val contentBody: @Composable (Modifier) -> Unit = { bodyMod ->
                        Column(
                            modifier = bodyMod
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            DialInTopBar(
                                householdName = household.name,
                                stations = stations,
                                brewLogs = brewLogs,
                                activeStation = activeStation,
                                showStationSelector = showTopStationSelector,
                                onSelectStation = { vm.selectActiveStation(it) },
                                onManageStations = { vm.selectTab(MainTab.STATIONS) }
                            )
                            val cfg = globalAppConfig
                            if (cfg != null) {
                                val bannerKey = "${cfg.maintenanceMode}|${cfg.bannerEnabled}|${cfg.bannerMessage}"
                                val showMaint = cfg.maintenanceMode
                                val showBanner = cfg.bannerEnabled && cfg.bannerMessage.isNotBlank() && dismissedBannerKey != bannerKey
                                if (showMaint || showBanner) {
                                    Surface(
                                        color = if (showMaint) AmberContainer else CopperContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            if (showMaint) AmberResting.copy(alpha = 0.5f) else CopperLight.copy(alpha = 0.4f)
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (showMaint) {
                                                    cfg.bannerMessage.ifBlank { stringResource(R.string.admin_maintenance_banner_default) }
                                                } else {
                                                    cfg.bannerMessage
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (showMaint) AmberResting else CopperLight,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (!showMaint) {
                                                TextButton(
                                                    onClick = { dismissedBannerKey = bannerKey },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Text(stringResource(R.string.action_close), color = CopperLight)
                                                }
                                            }
                                        }
                                    }
                                }
                                val minVer = cfg.minRecommendedVersion.trim()
                                if (cfg.isUpdateRecommended(BuildConfig.VERSION_NAME) && dismissedMinVerKey != minVer) {
                                    Surface(
                                        color = AmberContainer,
                                        border = BorderStroke(1.dp, AmberResting.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.admin_min_version_banner, BuildConfig.VERSION_NAME, minVer),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AmberResting,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { updateVm.checkForUpdates(context, isManual = true) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(stringResource(R.string.admin_update_now_action), color = AmberResting)
                                            }
                                            TextButton(
                                                onClick = { dismissedMinVerKey = minVer },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(stringResource(R.string.action_close), color = CopperLight)
                                            }
                                        }
                                    }
                                }
                            }
                            if (isBusy) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("global_busy_indicator"),
                                    color = CopperLight,
                                    trackColor = EspressoSurface
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)
                                    .align(Alignment.CenterHorizontally)
                            ) {
                                when (selectedTab) {
                                    MainTab.LOG -> when {
                                        stationsState is UiState.Loading || beansState is UiState.Loading -> {
                                            LoadingCenter(message = stringResource(R.string.loading_syncing))
                                        }
                                        stationsState is UiState.Error || beansState is UiState.Error -> {
                                            ErrorRetryCenter(
                                                onRetry = { vm.refreshHouseholdStreams() }
                                            )
                                        }
                                        else -> BrewHubScreen(
                                            subTab = brewSubTab,
                                            onSelectSubTab = { vm.selectBrewSubTab(it) },
                                            currentUserId = currentUserId,
                                            activeStation = activeStation,
                                            beans = beans,
                                            stations = stations,
                                            members = members,
                                            selectedBeanId = selectedBeanId,
                                            logsState = logsState,
                                            brewLogs = brewLogs,
                                            isBusy = isBusy,
                                            lastSavedFeedback = lastSavedFeedback,
                                            preloadedRecipe = preloadedRecipe,
                                            onConsumePreloadedRecipe = { vm.consumePreloadedRecipe() },
                                            onSelectBean = { vm.selectBean(it) },
                                            onGoToStations = { vm.selectTab(MainTab.STATIONS) },
                                            onGoToBeans = { vm.selectTab(MainTab.BEANS) },
                                            onSaveBrew = { st, bn, dose, yield, time, grind, temp, grindPhotoId, grindPhoto, notes, rating, text, waterProf, equipDet, tdsPct ->
                                                vm.logBrew(
                                                    context = context,
                                                    station = st,
                                                    bean = bn,
                                                    doseG = dose,
                                                    yieldG = yield,
                                                    timeSeconds = time,
                                                    grindSetting = grind,
                                                    waterTempC = temp,
                                                    grindPhotoId = grindPhotoId,
                                                    grindPhotoData = grindPhoto,
                                                    tastingNotes = notes,
                                                    rating = rating,
                                                    notes = text,
                                                    waterProfile = waterProf,
                                                    equipmentDetail = equipDet,
                                                    tdsPercent = tdsPct
                                                )
                                            },
                                            onPinFeedbackSweetSpot = {
                                                lastSavedFeedback?.let { fb ->
                                                    vm.toggleSweetSpot(context, fb.beanId, fb.logId, true)
                                                }
                                            },
                                            onDismissFeedback = { vm.dismissLastSavedFeedback() },
                                            onToggleSweetSpot = { beanId, logId, pin ->
                                                vm.toggleSweetSpot(context, beanId, logId, pin)
                                            },
                                            onUseRecipe = { log -> vm.preloadRecipeForLog(log) },
                                            onUpdateLog = { log, method, dose, yield, time, grind, temp, clearTemp, grindPhotoId, photoData, notes, rating, text, waterProf, equipDet, tdsPct, clearTds ->
                                                vm.updateBrewLog(
                                                    context = context,
                                                    log = log,
                                                    method = method,
                                                    doseG = dose,
                                                    yieldG = yield,
                                                    timeSeconds = time,
                                                    grindSetting = grind,
                                                    waterTempC = temp,
                                                    clearWaterTemp = clearTemp,
                                                    grindPhotoId = grindPhotoId,
                                                    grindPhotoData = photoData,
                                                    tastingNotes = notes,
                                                    rating = rating,
                                                    notes = text,
                                                    waterProfile = waterProf,
                                                    equipmentDetail = equipDet,
                                                    tdsPercent = tdsPct,
                                                    clearTds = clearTds
                                                )
                                            },
                                            onDeleteLog = { log, restore ->
                                                vm.deleteBrewLog(context, log, restore)
                                            },
                                            loadingLogsContent = {
                                                LoadingCenter(message = stringResource(R.string.loading_history))
                                            },
                                            errorLogsContent = {
                                                ErrorRetryCenter(onRetry = { vm.refreshHouseholdStreams() })
                                            },
                                            isAiConfigured = aiSettingsState.isConfigured,
                                            isParsingBrewText = isParsingBrewText,
                                            isSuggestingStarter = isSuggestingStarter,
                                            coachState = aiCoachState,
                                            onParseBrewText = { rawText, st, beanList, onRes, onErr ->
                                                aiVm.parseBrewText(context, rawText, st, beanList, onRes, onErr)
                                            },
                                            onSuggestStarterRecipe = { bn, st, onRes, onErr ->
                                                aiVm.suggestStarterRecipe(context, bn, st, onRes, onErr)
                                            },
                                            onAskAiCoach = { bn, st ->
                                                val bnLogs = brewLogs.filter { it.beanId == bn.id }
                                                aiVm.askBrewCoach(context, bn, st, bnLogs)
                                            },
                                            onClearCoach = { aiVm.clearCoachState() },
                                            onShareLog = handleShareLog,
                                            onShowMessage = { vm.emitMessage(it) }
                                        )
                                    }

                                    MainTab.BEANS -> when (beansState) {
                                        is UiState.Loading -> LoadingCenter(message = stringResource(R.string.loading_beans))
                                        is UiState.Error -> ErrorRetryCenter(onRetry = { vm.refreshHouseholdStreams() })
                                        is UiState.Success -> BeansScreen(
                                            beans = beans,
                                            stations = stations,
                                            brewLogs = brewLogs,
                                            activeStation = activeStation,
                                            onSaveBean = { existingId, name, roaster, method, stationId, roastDate, weight, degassing, notes, region, variety, process, altitude, photoId, photoData, remainingG ->
                                                vm.saveBean(
                                                    context = context,
                                                    existingId = existingId,
                                                    name = name,
                                                    roaster = roaster,
                                                    method = method,
                                                    stationId = stationId,
                                                    roastDate = roastDate,
                                                    initialWeightG = weight,
                                                    degassingDays = degassing,
                                                    expectedTastingNotes = notes,
                                                    region = region,
                                                    variety = variety,
                                                    process = process,
                                                    altitude = altitude,
                                                    photoId = photoId,
                                                    photoData = photoData,
                                                    remainingWeightG = remainingG
                                                )
                                            },
                                            onRestockBean = { beanId, addedG, newDate ->
                                                vm.restockBean(context, beanId, addedG, newDate)
                                            },
                                            onDeleteBean = { beanId ->
                                                vm.deleteBean(context, beanId)
                                            },
                                            onUnpinSweetSpot = { log ->
                                                vm.toggleSweetSpot(context, log.beanId, log.id, false)
                                            },
                                            isAiConfigured = aiSettingsState.isConfigured,
                                            isScanningLabel = isScanningLabel,
                                            onScanBeanLabel = { pid, pdata, onRes, onErr ->
                                                aiVm.scanBeanLabel(context, pid, pdata, onRes, onErr)
                                            },
                                            coachState = aiCoachState,
                                            onAskAiCoach = { bn, st ->
                                                val bnLogs = brewLogs.filter { it.beanId == bn.id }
                                                aiVm.askBrewCoach(context, bn, st, bnLogs)
                                            },
                                            onClearCoach = { aiVm.clearCoachState() },
                                            onBrewBean = { bean -> vm.startBrewForBean(bean) },
                                            onShareSweetSpot = { log, bean, st -> handleShareLog(log, bean, st) },
                                            onShowMessage = { vm.emitMessage(it) }
                                        )
                                    }

                                    MainTab.STATIONS -> when (stationsState) {
                                        is UiState.Loading -> LoadingCenter(message = stringResource(R.string.loading_stations))
                                        is UiState.Error -> ErrorRetryCenter(onRetry = { vm.refreshHouseholdStreams() })
                                        is UiState.Success -> StationsScreen(
                                            stations = stations,
                                            grinders = grinders,
                                            beans = beans,
                                            brewLogs = brewLogs,
                                            activeStationId = activeStation?.id,
                                            onResetMaintenance = { stationId, type ->
                                                vm.resetMaintenance(context, stationId, type)
                                            },
                                            onDeleteStation = { stationId ->
                                                vm.deleteStation(context, stationId)
                                            },
                                            onSaveStation = { existingId, name, method, machine, selectedGrinderId, grinder, unit, threshold, descaleThresh, grinderThresh, photoId, photoData, calibrationNote ->
                                                vm.saveStation(
                                                    context = context,
                                                    existingId = existingId,
                                                    name = name,
                                                    method = method,
                                                    machineName = machine,
                                                    selectedGrinderId = selectedGrinderId,
                                                    grinderName = grinder,
                                                    grindUnit = unit,
                                                    maintenanceThreshold = threshold,
                                                    descalingThreshold = descaleThresh,
                                                    grinderCleanThreshold = grinderThresh,
                                                    photoId = photoId,
                                                    photoData = photoData,
                                                    grinderCalibrationNote = calibrationNote
                                                )
                                            },
                                            onSaveGrinder = { existingId, name, unit, cleanThreshold, calibrationNote ->
                                                vm.saveGrinder(
                                                    context = context,
                                                    existingId = existingId,
                                                    name = name,
                                                    grindUnit = unit,
                                                    cleanThreshold = cleanThreshold,
                                                    calibrationNote = calibrationNote
                                                )
                                            },
                                            onResetGrinderClean = { grinderId ->
                                                vm.resetGrinderClean(context, grinderId)
                                            },
                                            onDeleteGrinder = { grinderId ->
                                                vm.deleteGrinder(context, grinderId)
                                            },
                                            onShowMessage = { vm.emitMessage(it) }
                                        )
                                    }

                                    MainTab.HOUSEHOLD -> HouseholdScreen(
                                        currentUserId = currentUserId,
                                        household = household,
                                        members = members,
                                        beans = beans,
                                        brewLogs = brewLogs,
                                        isBusy = isBusy,
                                        busyAction = busyAction,
                                        onRegenerateCode = { vm.regenerateInviteCode(context) },
                                        onRemoveMember = { vm.removeMember(context, it) },
                                        onBlockMember = { vm.blockMember(context, it) },
                                        onUnblockMember = { vm.unblockMember(context, it) },
                                        onSwitchHousehold = { vm.joinHousehold(context, it) },
                                        onLeaveHousehold = { vm.leaveHousehold(context) },
                                        onDeleteHousehold = { vm.deleteHousehold(context) },
                                        onShowMessage = { vm.emitMessage(it) }
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        profile = profile,
                                        isBusy = isBusy,
                                        aiSettingsState = aiSettingsState,
                                        onSelectAiProvider = { aiVm.selectProvider(it) },
                                        onFetchAiModels = { prov, key, modelId, baseUrl, onPicked ->
                                            aiVm.fetchModels(context, prov, key, modelId, baseUrl, onPicked)
                                        },
                                        onSaveAndTestAi = { prov, key, modelId, fallbackModelId, baseUrl ->
                                            aiVm.saveAndTestConfig(context, prov, key, modelId, fallbackModelId, baseUrl)
                                        },
                                        onClearAiProvider = { aiVm.clearProviderConfig(context, it) },
                                        currentVersionLabel = updateVm.currentVersionLabel,
                                        configuredRepoSlug = updateVm.configuredRepoSlug,
                                        isUpdateRepoConfigured = updateVm.isRepoConfigured,
                                        updateState = updateState,
                                        onCheckUpdates = { updateVm.checkForUpdates(context, isManual = true) },
                                        onOpenUpdateDialog = { updateVm.openUpdateDialog() },
                                        isAppAdmin = isAppAdmin,
                                        onOpenAdminPanel = { if (isAppAdmin) showAdminPanel = true },
                                        onSubmitFeedback = { cat, msg, onDone ->
                                            vm.submitFeedback(context, cat, msg, onDone)
                                        },
                                        onSignOut = doSignOut,
                                        onShowMessage = { vm.emitMessage(it) }
                                    )
                                }
                            }
                        }
                    }

                    if (useRail) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            NavigationRail(
                                containerColor = EspressoSurface,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            ) {
                                Spacer(Modifier.weight(1f))
                                MainTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { vm.selectTab(tab) },
                                        icon = { Icon(tabIcon(tab, selected), contentDescription = stringResource(tabLabelRes(tab))) },
                                        label = { Text(stringResource(tabLabelRes(tab))) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = CopperLight,
                                            selectedTextColor = CopperLight,
                                            indicatorColor = CopperContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                            }
                            contentBody(
                                Modifier
                                    .weight(1f)
                                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                            )
                        }
                    } else {
                        val density = LocalDensity.current
                        var navBarHeightPx by remember { mutableIntStateOf(0) }
                        val imeBottomPx = WindowInsets.ime.getBottom(density)
                        val extraImeBottomDp = with(density) {
                            (imeBottomPx - navBarHeightPx).coerceAtLeast(0).toDp()
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            contentBody(
                                Modifier
                                    .weight(1f)
                                    .padding(bottom = extraImeBottomDp)
                            )
                            NavigationBar(
                                containerColor = EspressoSurface,
                                windowInsets = WindowInsets.navigationBars,
                                modifier = Modifier.onSizeChanged { navBarHeightPx = it.height }
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { vm.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = stringResource(tabLabelRes(tab))
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tabLabelRes(tab)),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = CopperLight,
                                            selectedTextColor = CopperLight,
                                            indicatorColor = CopperContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (isAppAdmin && showAdminPanel) {
        val adminRepo = remember(context) { AdminRepository(context) }
        val adminVm: AdminViewModel = viewModel(
            key = "admin_$currentUserId",
            factory = viewModelFactory {
                initializer { AdminViewModel(adminRepo) }
            }
        )
        AdminPanelDialog(
            vm = adminVm,
            onDismiss = { showAdminPanel = false }
        )
    }

    // Deep-link confirmation dialog when user is already inside another household
    deepLinkSwitchConfirm?.let { newCode ->
        AlertDialog(
            onDismissRequest = {
                deepLinkSwitchConfirm = null
                onConsumePendingInvite()
            },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.household_switch_confirm_title)) },
            text = { Text(stringResource(R.string.household_switch_confirm_desc, newCode)) },
            confirmButton = {
                Button(
                    onClick = {
                        vm.joinHousehold(context, newCode)
                        deepLinkSwitchConfirm = null
                        onConsumePendingInvite()
                    }
                ) { Text(stringResource(R.string.household_switch_confirm_action)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    deepLinkSwitchConfirm = null
                    onConsumePendingInvite()
                }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    managingSharedLog?.let { (targetLog, bean, station) ->
        val currentLogs = (logsState as? UiState.Success)?.data.orEmpty()
        val liveLog = currentLogs.firstOrNull { it.id == targetLog.id } ?: targetLog
        val shareUrl = BrewShareLinkHelper.buildShareUrl(liveLog.shareId)
        BrewShareManagementDialog(
            log = liveLog,
            bean = bean,
            station = station,
            shareUrl = shareUrl,
            isBusy = isBusy,
            onShareAgain = {
                RecipeShareHelper.shareRecipe(context, bean, station, liveLog, shareUrl)
            },
            onCopyLink = {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("DialIn", shareUrl))
                vm.emitMessage(context.getString(R.string.share_manage_copied))
            },
            onUnshare = {
                vm.unshareBrewLog(context, liveLog) {
                    managingSharedLog = null
                }
            },
            onDismiss = { managingSharedLog = null }
        )
    }

    val currentStations = (stationsState as? UiState.Success)?.data.orEmpty()
    val currentBeans = (beansState as? UiState.Success)?.data.orEmpty()
    SharedBrewPreviewSheet(
        previewState = sharedBrewPreviewState,
        stations = currentStations,
        beans = currentBeans,
        activeStationId = activeStationId,
        selectedBeanId = selectedBeanId,
        onRetry = { shareId -> vm.loadSharedBrew(shareId) },
        onDismiss = { vm.dismissSharedBrewPreview() },
        onGoToStations = {
            vm.dismissSharedBrewPreview()
            vm.selectTab(MainTab.STATIONS)
        },
        onGoToBeans = {
            vm.dismissSharedBrewPreview()
            vm.selectTab(MainTab.BEANS)
        },
        onImport = { shared, targetStation, targetBean, includeReferenceNote ->
            vm.importSharedBrewToForm(
                context = context,
                sharedBrew = shared,
                targetStation = targetStation,
                targetBean = targetBean,
                includeReferenceNote = includeReferenceNote
            )
        }
    )
}

@Composable
private fun DialInTopBar(
    householdName: String,
    stations: List<BrewStation>,
    brewLogs: List<BrewLog>,
    activeStation: BrewStation?,
    showStationSelector: Boolean,
    onSelectStation: (String) -> Unit,
    onManageStations: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = EspressoObsidian,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = CopperLight
                )
                Text(
                    text = householdName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showStationSelector) {
                val hasMultipleStations = stations.size > 1
                Box {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EspressoSurface,
                        border = BorderStroke(
                            1.dp,
                            if (activeStation?.needsMaintenance() == true) TerracottaWarn else EspressoBorder
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (hasMultipleStations) menuExpanded = true
                                else onManageStations()
                            }
                            .testTag("top_station_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (activeStation?.needsMaintenance() == true) Icons.Rounded.Build
                                else Icons.Rounded.CoffeeMaker,
                                contentDescription = stringResource(R.string.log_station_selector_label),
                                tint = if (activeStation?.needsMaintenance() == true) TerracottaWarn else CopperLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = activeStation?.name ?: stringResource(R.string.stations_add),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp)
                            )
                            if (hasMultipleStations) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (hasMultipleStations) {
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = EspressoSurface
                        ) {
                            stations.forEach { st ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = st.name,
                                                color = if (st.id == activeStation?.id) CopperLight else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = if (st.id == activeStation?.id) FontWeight.Bold else FontWeight.Normal
                                            )
                                            val statusSuffix = when {
                                                st.maintenanceThreshold > 0 -> "${st.shotCount}/${st.maintenanceThreshold}"
                                                st.needsMaintenance() -> stringResource(R.string.stations_maintenance_due)
                                                else -> stringResource(R.string.stations_maintenance_tracking_off)
                                            }
                                            val lastLog = DialInEngine.latestLogForStationOrGrinder(st, stations, brewLogs)
                                            val grindPart = lastLog?.let {
                                                stringResource(
                                                    R.string.stations_dropdown_grind_fmt,
                                                    DialInEngine.formatNumber(it.grindSetting),
                                                    stringResource(st.grindUnitEnum().labelRes)
                                                )
                                            }
                                            val subtitle = listOfNotNull(
                                                stringResource(st.methodEnum().labelRes),
                                                grindPart,
                                                statusSuffix
                                            ).joinToString(" · ")
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (st.needsMaintenance()) TerracottaWarn else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSelectStation(st.id)
                                        menuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingCenter(message: String? = null) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoObsidian),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(color = CopperLight)
            if (!message.isNullOrBlank()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ErrorRetryCenter(onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoObsidian)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.error_generic),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}

private fun tabLabelRes(tab: MainTab): Int = when (tab) {
    MainTab.LOG -> R.string.nav_log
    MainTab.BEANS -> R.string.nav_beans
    MainTab.STATIONS -> R.string.nav_stations
    MainTab.HOUSEHOLD -> R.string.nav_household
    MainTab.SETTINGS -> R.string.nav_settings
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.LOG -> if (selected) Icons.Rounded.LocalCafe else Icons.Outlined.LocalCafe
    MainTab.BEANS -> if (selected) Icons.Rounded.Coffee else Icons.Outlined.Coffee
    MainTab.STATIONS -> if (selected) Icons.Rounded.CoffeeMaker else Icons.Outlined.CoffeeMaker
    MainTab.HOUSEHOLD -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    MainTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
