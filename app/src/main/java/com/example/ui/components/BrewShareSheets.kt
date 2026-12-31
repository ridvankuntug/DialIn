package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewStation
import com.example.data.model.SharedBrew
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberResting
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoObsidian
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.SharedBrewPreviewUiState

@Composable
fun BrewShareManagementDialog(
    log: BrewLog,
    bean: Bean?,
    station: BrewStation?,
    shareUrl: String,
    isBusy: Boolean,
    onShareAgain: () -> Unit,
    onCopyLink: () -> Unit,
    onUnshare: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    tint = CopperLight,
                    modifier = Modifier.size(20.dp)
                )
                Text(stringResource(R.string.share_manage_title))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.share_manage_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val summaryTitle = bean?.name ?: "DialIn"
                val stationSub = station?.name?.let { " · $it" }.orEmpty()
                Text(
                    text = "$summaryTitle$stationSub · ${DialInEngine.formatNumber(log.doseG)}g → ${DialInEngine.formatNumber(log.yieldG)}g",
                    style = DialInMonoStyle.copy(fontSize = 12.sp),
                    color = CopperLight
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EspressoElevated,
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.share_manage_link_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = shareUrl,
                            style = DialInMonoStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Button(
                    onClick = onShareAgain,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("share_manage_share_again_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.share_manage_share_again))
                }

                OutlinedButton(
                    onClick = onCopyLink,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("share_manage_copy_button")
                ) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = CopperLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.share_manage_copy), color = CopperLight)
                }

                TextButton(
                    onClick = onUnshare,
                    enabled = !isBusy,
                    colors = ButtonDefaults.textButtonColors(contentColor = TerracottaWarn),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("share_manage_unshare_button")
                ) {
                    Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.share_manage_unshare))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SharedBrewPreviewSheet(
    previewState: SharedBrewPreviewUiState,
    stations: List<BrewStation>,
    beans: List<Bean>,
    activeStationId: String?,
    selectedBeanId: String?,
    onRetry: (String) -> Unit,
    onDismiss: () -> Unit,
    onGoToStations: () -> Unit,
    onGoToBeans: () -> Unit,
    onImport: (sharedBrew: SharedBrew, targetStation: BrewStation, targetBean: Bean, includeReferenceNote: Boolean) -> Unit
) {
    if (previewState is SharedBrewPreviewUiState.Idle) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EspressoObsidian,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        when (previewState) {
            is SharedBrewPreviewUiState.Idle -> Unit

            is SharedBrewPreviewUiState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = CopperLight)
                    Text(
                        text = stringResource(R.string.shared_brew_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            is SharedBrewPreviewUiState.NotFound -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.shared_brew_not_found_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.shared_brew_not_found_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("shared_brew_close_button")
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }

            is SharedBrewPreviewUiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.shared_brew_preview_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = previewState.message.ifBlank { stringResource(R.string.shared_brew_error_desc) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TerracottaWarn
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shared_brew_close_button")
                        ) {
                            Text(stringResource(R.string.action_close))
                        }
                        Button(
                            onClick = { onRetry(previewState.shareId) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shared_brew_retry_button")
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }

            is SharedBrewPreviewUiState.Loaded -> {
                val shared = previewState.sharedBrew
                val targetMethod = shared.methodEnum()
                val defaultStation = remember(shared.shareId, stations, activeStationId) {
                    stations.firstOrNull { it.id == activeStationId && it.methodEnum() == targetMethod }
                        ?: stations.firstOrNull { it.methodEnum() == targetMethod }
                        ?: stations.firstOrNull { it.id == activeStationId }
                        ?: stations.firstOrNull()
                }
                val defaultBean = remember(shared.shareId, beans, selectedBeanId) {
                    beans.firstOrNull { it.id == selectedBeanId && it.methodEnum() == targetMethod }
                        ?: beans.firstOrNull { it.methodEnum() == targetMethod && !it.isEmpty() }
                        ?: beans.firstOrNull { it.methodEnum() == targetMethod }
                        ?: beans.firstOrNull { !it.isEmpty() }
                        ?: beans.firstOrNull()
                }

                var chosenStationId by remember(shared.shareId) { mutableStateOf(defaultStation?.id) }
                var chosenBeanId by remember(shared.shareId) { mutableStateOf(defaultBean?.id) }
                var includeReferenceNote by remember(shared.shareId) { mutableStateOf(true) }

                LaunchedEffect(stations, beans, shared.shareId) {
                    if (chosenStationId == null || stations.none { it.id == chosenStationId }) {
                        chosenStationId = defaultStation?.id
                    }
                    if (chosenBeanId == null || beans.none { it.id == chosenBeanId }) {
                        chosenBeanId = defaultBean?.id
                    }
                }

                val selectedStation = stations.firstOrNull { it.id == chosenStationId }
                val selectedBean = beans.firstOrNull { it.id == chosenBeanId }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.shared_brew_preview_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.shared_brew_author_subtitle, shared.authorName),
                                style = MaterialTheme.typography.bodySmall,
                                color = CopperLight
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = stringResource(targetMethod.labelRes),
                                containerColor = CopperContainer,
                                contentColor = CopperLight
                            )
                            if (shared.isPinnedSweetSpot) {
                                StatusPill(
                                    text = stringResource(R.string.beans_sweet_spot_title),
                                    containerColor = GoldContainer,
                                    contentColor = GoldSweetSpot
                                )
                            }
                        }
                    }

                    // Recipe Parameters HUD
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EspressoSurface,
                        border = BorderStroke(1.dp, EspressoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val unitLabel = stringResource(shared.grindUnitEnum().labelRes)
                            val tempPart = shared.waterTempC?.let { " · ${DialInEngine.formatNumber(it)}°C" }.orEmpty()
                            Text(
                                text = "${DialInEngine.formatNumber(shared.doseG)}g → ${DialInEngine.formatNumber(shared.yieldG)}g · ${DialInEngine.formatRatio(shared.ratio())}",
                                style = DialInMonoStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                color = CopperLight
                            )
                            Text(
                                text = "${DialInEngine.formatDuration(shared.timeSeconds)} · ${DialInEngine.formatNumber(shared.grindSetting)} $unitLabel$tempPart",
                                style = DialInMonoStyle.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (shared.waterProfile.isNotBlank() || shared.equipmentDetail.isNotBlank() || shared.tdsPercent != null) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (shared.waterProfile.isNotBlank()) {
                                        StatusPill(shared.waterProfile, EspressoElevated, MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (shared.equipmentDetail.isNotBlank()) {
                                        StatusPill(shared.equipmentDetail, EspressoElevated, MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    shared.tdsPercent?.let { tds ->
                                        StatusPill(
                                            stringResource(R.string.log_tds_badge_fmt, DialInEngine.formatNumber(tds)),
                                            CopperContainer,
                                            CopperLight
                                        )
                                    }
                                    shared.extractionYieldPercent()?.let { ey ->
                                        StatusPill(
                                            stringResource(R.string.log_ey_badge_fmt, DialInEngine.formatNumber(ey)),
                                            SageContainer,
                                            SageReady
                                        )
                                    }
                                }
                            }

                            if (shared.tastingNotes.isNotEmpty()) {
                                TastingNoteReadOnlyPills(notes = shared.tastingNotes)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    repeat(5) { idx ->
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = if (idx < shared.rating) GoldSweetSpot else EspressoBorder,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (shared.isPinnedSweetSpot) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = GoldSweetSpot,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            if (shared.notes.isNotBlank()) {
                                Text(
                                    text = shared.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Sender Read-Only Reference Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EspressoElevated,
                        border = BorderStroke(1.dp, EspressoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.shared_brew_reference_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = CopperLight
                            )
                            Text(
                                text = stringResource(R.string.shared_brew_reference_disclaimer),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val beanText = listOf(shared.beanName, shared.beanRoaster, shared.beanOriginSummary)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            Text(
                                text = "${stringResource(R.string.shared_brew_ref_bean)}: $beanText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val gearText = listOf(shared.machineName, shared.grinderName)
                                .filter { it.isNotBlank() }
                                .joinToString(" / ")
                            if (gearText.isNotBlank()) {
                                Text(
                                    text = "${stringResource(R.string.shared_brew_ref_station)}: $gearText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Recipient Household Matching (NO auto-add of sender equipment/bean)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EspressoSurface,
                        border = BorderStroke(1.dp, EspressoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.shared_brew_import_target_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (stations.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.shared_brew_no_station_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberResting
                                )
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onGoToStations()
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.log_go_stations))
                                }
                            } else {
                                TargetDropdownSelector(
                                    label = stringResource(R.string.shared_brew_select_station),
                                    selectedText = selectedStation?.let {
                                        "${it.name} (${it.grinderName.ifBlank { stringResource(it.methodEnum().labelRes) }})"
                                    }.orEmpty(),
                                    items = stations,
                                    itemLabel = { "${it.name} · ${it.grinderName}" },
                                    isSelected = { it.id == chosenStationId },
                                    onSelect = { chosenStationId = it.id },
                                    testTag = "shared_brew_station_dropdown"
                                )
                            }

                            if (beans.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.shared_brew_no_bean_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberResting
                                )
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onGoToBeans()
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.log_go_beans))
                                }
                            } else {
                                TargetDropdownSelector(
                                    label = stringResource(R.string.shared_brew_select_bean),
                                    selectedText = selectedBean?.let {
                                        "${it.name} (${it.roaster})"
                                    }.orEmpty(),
                                    items = beans,
                                    itemLabel = { "${it.name} · ${it.roaster}" },
                                    isSelected = { it.id == chosenBeanId },
                                    onSelect = { chosenBeanId = it.id },
                                    testTag = "shared_brew_bean_dropdown"
                                )
                            }

                            if (selectedStation != null) {
                                val senderGrinder = shared.grinderName.trim()
                                val targetGrinder = selectedStation.grinderName.trim()
                                val grinderDiffers = (senderGrinder.isNotBlank() &&
                                    !senderGrinder.equals(targetGrinder, ignoreCase = true)) ||
                                    selectedStation.grindUnitEnum() != shared.grindUnitEnum()
                                if (grinderDiffers) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = AmberContainer,
                                        border = BorderStroke(1.dp, AmberResting.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = AmberResting,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .padding(top = 2.dp)
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.shared_brew_grinder_mismatch_warning,
                                                    senderGrinder.ifBlank { "-" },
                                                    "${DialInEngine.formatNumber(shared.grindSetting)} ${stringResource(shared.grindUnitEnum().labelRes)}",
                                                    targetGrinder.ifBlank { selectedStation.name }
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AmberResting
                                            )
                                        }
                                    }
                                }
                            }

                            // "3'ü sorabilir" — explicitly ask recipient before copying reference notes
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { includeReferenceNote = !includeReferenceNote }
                                    .padding(vertical = 4.dp)
                                    .testTag("shared_brew_include_note_checkbox"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = includeReferenceNote,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(checkedColor = CopperLight)
                                )
                                Text(
                                    text = stringResource(R.string.shared_brew_ask_include_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, EspressoBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shared_brew_close_button")
                        ) {
                            Text(stringResource(R.string.action_close))
                        }
                        Button(
                            onClick = {
                                val st = selectedStation ?: return@Button
                                val bn = selectedBean ?: return@Button
                                onImport(shared, st, bn, includeReferenceNote)
                            },
                            enabled = selectedStation != null && selectedBean != null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 48.dp)
                                .testTag("shared_brew_import_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.shared_brew_import_cta))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> TargetDropdownSelector(
    label: String,
    selectedText: String,
    items: List<T>,
    itemLabel: (T) -> String,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            color = EspressoElevated,
            border = BorderStroke(1.dp, EspressoBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = selectedText.ifBlank { "—" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = null,
                    tint = CopperLight
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = EspressoSurface
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(itemLabel(item), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = if (isSelected(item)) {
                        {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = CopperLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        onSelect(item)
                        expanded = false
                    }
                )
            }
        }
    }
}
