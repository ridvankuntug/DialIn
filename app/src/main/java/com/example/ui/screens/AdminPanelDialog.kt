package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AdminMetricsCalculator
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.UiState
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoObsidian
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.AdminSection
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun AdminPanelDialog(
    vm: AdminViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val snapshotState by vm.snapshotState.collectAsStateWithLifecycle()
    val selectedSection by vm.selectedSection.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()

    var pendingDeleteHouse by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var editingBean by remember { mutableStateOf<Pair<String, Bean>?>(null) }
    var editingBrewLog by remember { mutableStateOf<Pair<String, BrewLog>?>(null) }
    var userSearchQuery by rememberSaveable { mutableStateOf("") }
    var houseSearchQuery by rememberSaveable { mutableStateOf("") }
    var exportMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.refresh(showLoading = snapshotState !is UiState.Success)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("admin_panel_dialog"),
            color = EspressoObsidian
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            ) {
                // Header
                Surface(
                    color = EspressoSurface,
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("admin_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = CopperLight,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.admin_panel_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.admin_panel_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CopperLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { exportMenuExpanded = true },
                                    enabled = snapshotState is UiState.Success && !isBusy,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("admin_export_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.admin_export_title),
                                        tint = CopperLight
                                    )
                                }
                                DropdownMenu(
                                    expanded = exportMenuExpanded,
                                    onDismissRequest = { exportMenuExpanded = false },
                                    containerColor = EspressoSurface
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("JSON") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = null,
                                                tint = CopperLight,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            exportMenuExpanded = false
                                            vm.shareJsonExport(context)
                                        },
                                        modifier = Modifier.testTag("admin_export_json_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("CSV") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = null,
                                                tint = CopperLight,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            exportMenuExpanded = false
                                            vm.shareCsvExport(context)
                                        },
                                        modifier = Modifier.testTag("admin_export_csv_item")
                                    )
                                }
                            }
                            IconButton(
                                onClick = { vm.refresh(showLoading = false) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("admin_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.admin_refresh),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (isBusy) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = CopperLight,
                                trackColor = EspressoObsidian
                            )
                        }

                        val openFeedbackCount = (snapshotState as? UiState.Success)?.data?.let {
                            AdminMetricsCalculator.compute(it).openFeedbackCount
                        } ?: 0

                        // Section tabs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AdminSection.entries.forEach { sec ->
                                val label = when (sec) {
                                    AdminSection.OVERVIEW -> stringResource(R.string.admin_tab_overview)
                                    AdminSection.USERS -> stringResource(R.string.admin_tab_users)
                                    AdminSection.HOUSEHOLDS -> stringResource(R.string.admin_tab_households)
                                    AdminSection.ANALYTICS -> stringResource(R.string.admin_tab_analytics)
                                    AdminSection.PHOTOS -> stringResource(R.string.admin_tab_photos)
                                    AdminSection.LOGS -> stringResource(R.string.admin_tab_logs)
                                    AdminSection.FEEDBACK -> if (openFeedbackCount > 0) {
                                        "${stringResource(R.string.admin_tab_feedback)} ($openFeedbackCount)"
                                    } else stringResource(R.string.admin_tab_feedback)
                                    AdminSection.CONFIG -> stringResource(R.string.admin_tab_config)
                                }
                                FilterChip(
                                    selected = selectedSection == sec,
                                    onClick = { vm.selectSection(sec) },
                                    label = { Text(label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CopperContainer,
                                        selectedLabelColor = CopperLight
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_tab_${sec.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Inline status toast banner
                statusMessage?.let { msg ->
                    Surface(
                        color = EspressoSurface,
                        border = BorderStroke(1.dp, SageReady.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = SageReady,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { vm.clearStatusMessage() },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.action_close), color = CopperLight)
                            }
                        }
                    }
                }

                // Main Content
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (val state = snapshotState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = CopperLight)
                                Text(
                                    text = stringResource(R.string.admin_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TerracottaWarn
                                )
                                OutlinedButton(
                                    onClick = { vm.refresh(showLoading = true) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.action_retry))
                                }
                            }
                        }
                        is UiState.Success -> {
                            val snapshot = state.data
                            val metrics = remember(snapshot) { AdminMetricsCalculator.compute(snapshot) }
                            when (selectedSection) {
                                AdminSection.OVERVIEW -> AdminOverviewSection(
                                    metrics = metrics,
                                    onJumpToSection = { vm.selectSection(it) }
                                )
                                AdminSection.USERS -> AdminUsersSection(
                                    snapshot = snapshot,
                                    searchQuery = userSearchQuery,
                                    onSearchQueryChange = { userSearchQuery = it },
                                    onDeleteDevice = { hid, devId -> vm.deleteDevice(context, hid, devId) },
                                    onAddAdmin = { uid, email, name -> vm.addAdmin(context, uid, email, name) },
                                    onRemoveAdmin = { uid -> vm.removeAdmin(context, uid) },
                                    isBusy = isBusy
                                )
                                AdminSection.HOUSEHOLDS -> AdminHouseholdsSection(
                                    snapshot = snapshot,
                                    orphanInvites = metrics.orphanInviteCodes,
                                    searchQuery = houseSearchQuery,
                                    onSearchQueryChange = { houseSearchQuery = it },
                                    onDeleteInviteCode = { code -> vm.deleteInviteCode(context, code) },
                                    onRotateInviteCode = { house -> vm.rotateHouseholdInviteCode(context, house) },
                                    onEditBean = { hid, bean -> editingBean = hid to bean },
                                    onDeleteBean = { hid, bid -> vm.deleteBean(context, hid, bid) },
                                    onEditBrewLog = { hid, log -> editingBrewLog = hid to log },
                                    onDeleteBrewLog = { hid, lid -> vm.deleteBrewLog(context, hid, lid) },
                                    onRequestDeleteHousehold = { hid, name, code ->
                                        pendingDeleteHouse = Triple(hid, name, code)
                                    },
                                    isBusy = isBusy
                                )
                                AdminSection.ANALYTICS -> AdminAnalyticsSection(metrics = metrics)
                                AdminSection.PHOTOS -> AdminPhotosSection(
                                    snapshot = snapshot,
                                    metrics = metrics,
                                    onCleanupExpiredRelays = { vm.cleanupExpiredRelays(context) },
                                    onCleanupUnavailableRequests = { vm.cleanupUnavailableRequests(context) },
                                    onCleanupStaleDevices = { vm.cleanupStaleDevices(context) },
                                    onDeleteRelay = { hid, pid -> vm.deletePhotoRelay(context, hid, pid) },
                                    onDeleteRequest = { hid, pid -> vm.deletePhotoRequest(context, hid, pid) },
                                    isBusy = isBusy
                                )
                                AdminSection.LOGS -> AdminLogsSection(
                                    snapshot = snapshot,
                                    metrics = metrics,
                                    onClearTelemetry = { vm.clearTelemetry(context) },
                                    onClearAuditLogs = { vm.clearAuditLogs(context) },
                                    isBusy = isBusy
                                )
                                AdminSection.FEEDBACK -> AdminFeedbackSection(
                                    items = snapshot.feedback,
                                    onToggleStatus = { id, status -> vm.updateFeedbackStatus(context, id, status) },
                                    onDelete = { id -> vm.deleteFeedback(context, id) },
                                    isBusy = isBusy
                                )
                                AdminSection.CONFIG -> AdminConfigSection(
                                    config = snapshot.appConfig,
                                    isBusy = isBusy,
                                    onSave = { enabled, msg, maint, minVer, blocked ->
                                        vm.saveAppConfig(context, enabled, msg, maint, minVer, blocked)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteHouse?.let { (hid, name, code) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteHouse = null },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.admin_delete_house_title)) },
            text = { Text(stringResource(R.string.admin_delete_house_msg, name)) },
            confirmButton = {
                Button(
                    onClick = {
                        vm.deleteHouseholdDeep(context, hid, name, code)
                        pendingDeleteHouse = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TerracottaWarn)
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteHouse = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    editingBean?.let { (hid, bean) ->
        AdminEditBeanDialog(
            bean = bean,
            onDismiss = { editingBean = null },
            onSave = { name, roaster, initG, remG ->
                vm.updateBeanAdmin(context, hid, bean.id, name, roaster, initG, remG)
                editingBean = null
            }
        )
    }

    editingBrewLog?.let { (hid, log) ->
        AdminEditBrewLogDialog(
            log = log,
            onDismiss = { editingBrewLog = null },
            onSave = { rating, notes ->
                vm.updateBrewLogAdmin(context, hid, log.id, rating, notes)
                editingBrewLog = null
            }
        )
    }
}
