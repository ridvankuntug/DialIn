package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CoffeeMaker
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DialInEngine
import com.example.data.MaintenanceType
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.data.model.Grinder
import com.example.ui.components.EmptyActionCard
import com.example.ui.components.PhotoAttachmentRow
import com.example.ui.components.SmartPhotoThumbnail
import com.example.ui.components.StatusPill
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.CopperPrimary
import com.example.ui.theme.CremaText
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoBorderSubtle
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoObsidian
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.FoamSecondary
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.MutedUmber
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaWarn
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StationsScreen(
    stations: List<BrewStation>,
    grinders: List<Grinder> = emptyList(),
    beans: List<Bean>,
    brewLogs: List<BrewLog> = emptyList(),
    activeStationId: String?,
    onResetMaintenance: (String, MaintenanceType) -> Unit,
    onDeleteStation: (String) -> Unit,
    onSaveStation: (
        existingId: String?,
        name: String,
        method: BrewMethod,
        machineName: String,
        selectedGrinderId: String?,
        grinderName: String,
        grindUnit: GrindUnit,
        threshold: Int,
        descalingThreshold: Int,
        grinderCleanThreshold: Int,
        photoId: String,
        photoData: String,
        grinderCalibrationNote: String
    ) -> Unit,
    onSaveGrinder: (
        existingId: String?,
        name: String,
        grindUnit: GrindUnit,
        cleanThreshold: Int,
        calibrationNote: String
    ) -> Unit = { _, _, _, _, _ -> },
    onResetGrinderClean: (String) -> Unit = {},
    onDeleteGrinder: (String) -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var editingStationId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingStationId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateGrinder by rememberSaveable { mutableStateOf(false) }
    var editingGrinderId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingGrinderId by rememberSaveable { mutableStateOf<String?>(null) }

    val editingStation = remember(editingStationId, stations) {
        editingStationId?.let { id -> stations.firstOrNull { it.id == id } }
    }
    val deletingStation = remember(deletingStationId, stations) {
        deletingStationId?.let { id -> stations.firstOrNull { it.id == id } }
    }
    val editingGrinder = remember(editingGrinderId, grinders) {
        editingGrinderId?.let { id -> grinders.firstOrNull { it.id == id } }
    }
    val deletingGrinder = remember(deletingGrinderId, grinders) {
        deletingGrinderId?.let { id -> grinders.firstOrNull { it.id == id } }
    }
    val displayedStation = remember(stations, activeStationId) {
        stations.firstOrNull { it.id == activeStationId } ?: stations.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.stations_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (displayedStation != null) {
                    Button(
                        onClick = { showCreate = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_station_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.stations_add))
                    }
                }
            }
        }

        if (displayedStation == null) {
            item {
                EmptyActionCard(
                    icon = Icons.Rounded.CoffeeMaker,
                    title = stringResource(R.string.stations_empty_title),
                    description = stringResource(R.string.stations_empty_desc),
                    actionLabel = stringResource(R.string.stations_add),
                    onAction = { showCreate = true }
                )
            }
        } else {
            item(key = displayedStation.id) {
                val linkedCount = beans.count {
                    it.stationId == displayedStation.id ||
                        (it.stationId.isNullOrBlank() && it.methodEnum() == displayedStation.methodEnum())
                }
                val lastLog = remember(displayedStation, stations, brewLogs) {
                    DialInEngine.latestLogForStationOrGrinder(displayedStation, stations, brewLogs)
                }
                val lastBeanName = remember(lastLog?.beanId, beans) {
                    lastLog?.let { log -> beans.firstOrNull { it.id == log.beanId }?.name }
                }
                val lastSourceStationName = remember(lastLog?.stationId, displayedStation.id, stations) {
                    lastLog?.takeIf { it.stationId != displayedStation.id }?.let { log ->
                        stations.firstOrNull { it.id == log.stationId }?.name
                    }
                }
                val sharedGrinderStationsCount = remember(displayedStation.grinderId, stations) {
                    if (displayedStation.grinderId.isBlank()) 0
                    else stations.count { it.grinderId == displayedStation.grinderId }
                }
                StationCard(
                    station = displayedStation,
                    linkedBeanCount = linkedCount,
                    sharedGrinderStationsCount = sharedGrinderStationsCount,
                    lastLog = lastLog,
                    lastBeanName = lastBeanName,
                    lastSourceStationName = lastSourceStationName,
                    onResetMaintenance = { type -> onResetMaintenance(displayedStation.id, type) },
                    onEdit = { editingStationId = displayedStation.id },
                    onDelete = { deletingStationId = displayedStation.id }
                )
            }
            if (stations.size > 1) {
                item {
                    Text(
                        text = stringResource(R.string.stations_single_switch_hint, stations.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // Shared Household Grinders section (cleanly below the active Station card)
        if (grinders.isNotEmpty() || displayedStation != null) {
            item(key = "grinders_header") {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.grinders_section_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = { showCreateGrinder = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EspressoBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_grinder_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CopperLight)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.grinders_add), color = CopperLight)
                    }
                }
            }

            if (grinders.isEmpty()) {
                item(key = "grinders_empty_hint") {
                    Text(
                        text = stringResource(R.string.grinders_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            } else {
                items(grinders, key = { "grinder_${it.id}" }) { grinder ->
                    val linkedStations = remember(grinder.id, stations) {
                        stations.filter { it.grinderId == grinder.id }
                    }
                    val grinderLastLog = remember(grinder.id, stations, brewLogs) {
                        DialInEngine.latestLogForGrinder(grinder.id, stations, brewLogs)
                    }
                    GrinderCard(
                        grinder = grinder,
                        linkedStations = linkedStations,
                        lastLog = grinderLastLog,
                        onResetClean = { onResetGrinderClean(grinder.id) },
                        onEdit = { editingGrinderId = grinder.id },
                        onDelete = { deletingGrinderId = grinder.id }
                    )
                }
            }
        }
    }

    if (showCreate || editingStation != null) {
        StationFormDialog(
            existing = editingStation,
            grinders = grinders,
            stations = stations,
            onDismiss = {
                showCreate = false
                editingStationId = null
            },
            onError = onShowMessage,
            onSave = { name, method, machine, selectedGrinderId, grinder, unit, groupThresh, descaleThresh, grinderThresh, photoId, photoData, calibrationNote ->
                onSaveStation(
                    editingStation?.id,
                    name,
                    method,
                    machine,
                    selectedGrinderId,
                    grinder,
                    unit,
                    groupThresh,
                    descaleThresh,
                    grinderThresh,
                    photoId,
                    photoData,
                    calibrationNote
                )
                showCreate = false
                editingStationId = null
            }
        )
    }

    if (showCreateGrinder || editingGrinder != null) {
        GrinderFormDialog(
            existing = editingGrinder,
            onDismiss = {
                showCreateGrinder = false
                editingGrinderId = null
            },
            onSave = { name, unit, cleanThreshold, calibrationNote ->
                onSaveGrinder(
                    editingGrinder?.id,
                    name,
                    unit,
                    cleanThreshold,
                    calibrationNote
                )
                showCreateGrinder = false
                editingGrinderId = null
            }
        )
    }

    deletingStation?.let { station ->
        AlertDialog(
            onDismissRequest = { deletingStationId = null },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.stations_delete_title)) },
            text = { Text(stringResource(R.string.stations_delete_message, station.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStation(station.id)
                        deletingStationId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TerracottaWarn),
                    modifier = Modifier.testTag("confirm_delete_station_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingStationId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    deletingGrinder?.let { grinder ->
        val linkedStations = remember(grinder.id, stations) {
            stations.filter { it.grinderId == grinder.id }
        }
        val isBlocked = linkedStations.isNotEmpty()
        AlertDialog(
            onDismissRequest = { deletingGrinderId = null },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.grinders_delete_title)) },
            text = {
                Text(
                    if (isBlocked) {
                        stringResource(
                            R.string.grinders_delete_blocked_linked,
                            linkedStations.joinToString(", ") { it.name }
                        )
                    } else {
                        stringResource(R.string.grinders_delete_message, grinder.name)
                    }
                )
            },
            confirmButton = {
                if (isBlocked) {
                    Button(onClick = { deletingGrinderId = null }) {
                        Text(stringResource(R.string.action_close))
                    }
                } else {
                    Button(
                        onClick = {
                            onDeleteGrinder(grinder.id)
                            deletingGrinderId = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TerracottaWarn),
                        modifier = Modifier.testTag("confirm_delete_grinder_button")
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                }
            },
            dismissButton = {
                if (!isBlocked) {
                    TextButton(onClick = { deletingGrinderId = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        )
    }
}

@Composable
private fun StationCard(
    station: BrewStation,
    linkedBeanCount: Int,
    sharedGrinderStationsCount: Int,
    lastLog: BrewLog?,
    lastBeanName: String?,
    lastSourceStationName: String?,
    onResetMaintenance: (MaintenanceType) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val needsMaint = station.needsMaintenance()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("station_card_${station.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = EspressoSurface),
        border = BorderStroke(
            1.dp,
            if (needsMaint) TerracottaWarn.copy(alpha = 0.7f) else EspressoBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (station.hasAnyPhoto()) {
                    SmartPhotoThumbnail(
                        photoId = station.photoId,
                        legacyPhotoData = station.photoData,
                        contentDescription = station.name,
                        size = 54.dp,
                        cornerRadius = 12.dp
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${station.machineName} · ${station.grinderName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${stringResource(station.methodEnum().labelRes)} · ${stringResource(station.grindUnitEnum().labelRes)} · ${stringResource(R.string.stations_linked_beans, linkedBeanCount)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CopperLight
                    )
                    if (station.grinderCalibrationNote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        StatusPill(
                            text = stringResource(R.string.stations_calibration_badge),
                            containerColor = CopperContainer,
                            contentColor = CopperLight
                        )
                    }
                }
            }

            // Last Used Grinder Setting Hero Panel (primary live bar telemetry)
            LastGrinderSettingPanel(
                station = station,
                lastLog = lastLog,
                lastBeanName = lastBeanName,
                lastSourceStationName = lastSourceStationName,
                isSharedGrinder = sharedGrinderStationsCount > 1
            )

            // 3 Multi-Maintenance Progress Bars
            MaintenanceProgressRow(
                label = stringResource(R.string.stations_maintenance_label),
                count = station.shotCount,
                threshold = station.maintenanceThreshold,
                lastResetMs = station.lastCleanedAt?.toDate()?.time,
                onReset = { onResetMaintenance(MaintenanceType.GROUP) },
                resetTag = "reset_maint_${station.id}"
            )
            MaintenanceProgressRow(
                label = stringResource(R.string.stations_descaling_label),
                count = station.descalingCount,
                threshold = station.descalingThreshold,
                lastResetMs = station.lastDescaledAt?.toDate()?.time,
                onReset = { onResetMaintenance(MaintenanceType.DESCALING) },
                resetTag = "reset_descale_${station.id}"
            )
            val grinderCleanLabel = if (sharedGrinderStationsCount > 1) {
                stringResource(
                    R.string.stations_grinder_shared_label_fmt,
                    stringResource(R.string.stations_grinder_clean_label),
                    sharedGrinderStationsCount
                )
            } else {
                stringResource(R.string.stations_grinder_clean_label)
            }
            MaintenanceProgressRow(
                label = grinderCleanLabel,
                count = station.grinderCleanCount,
                threshold = station.grinderCleanThreshold,
                lastResetMs = station.lastGrinderCleanedAt?.toDate()?.time,
                onReset = { onResetMaintenance(MaintenanceType.GRINDER) },
                resetTag = "reset_grinder_${station.id}"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_edit), color = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_station_${station.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = TerracottaWarn,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LastGrinderSettingPanel(
    station: BrewStation,
    lastLog: BrewLog?,
    lastBeanName: String?,
    lastSourceStationName: String? = null,
    isSharedGrinder: Boolean = false
) {
    val unit = station.grindUnitEnum()
    val unitLabel = stringResource(unit.labelRes)
    val dialFraction = remember(lastLog?.grindSetting, unit) {
        lastLog?.let { DialInEngine.grinderDialFraction(it.grindSetting, unit) }
    }
    val hasLog = lastLog != null

    val borderColor = if (hasLog) CopperPrimary.copy(alpha = 0.42f) else EspressoBorder
    val bgBrush = if (hasLog) {
        Brush.linearGradient(
            colors = listOf(
                CopperContainer.copy(alpha = 0.62f),
                EspressoElevated
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                EspressoElevated,
                EspressoElevated
            )
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("station_last_grind_panel_${station.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = if (hasLog) CopperLight else MutedUmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.stations_last_grind_label),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (hasLog) CopperLight else MutedUmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isSharedGrinder) {
                            StatusPill(
                                text = stringResource(R.string.grinders_shared_badge),
                                containerColor = EspressoElevated,
                                contentColor = CopperLight
                            )
                        }
                        if (lastLog?.isPinnedSweetSpot == true) {
                            StatusPill(
                                text = stringResource(R.string.stations_last_grind_sweet_spot),
                                containerColor = GoldContainer,
                                contentColor = GoldSweetSpot,
                                icon = Icons.Rounded.PushPin
                            )
                        }
                    }

                    if (lastLog != null) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = DialInEngine.formatNumber(lastLog.grindSetting),
                                style = DialInMonoStyle.copy(
                                    fontSize = 32.sp,
                                    lineHeight = 34.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CremaText,
                                maxLines = 1,
                                modifier = Modifier
                                    .alignByBaseline()
                                    .testTag("station_last_grind_value_${station.id}")
                            )
                            Text(
                                text = unitLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                color = CopperLight,
                                maxLines = 1,
                                modifier = Modifier
                                    .alignByBaseline()
                                    .padding(bottom = 2.dp)
                            )
                        }

                        val sourceStationLabel = lastSourceStationName?.trim()?.takeIf { it.isNotEmpty() }
                            ?.let { stringResource(R.string.stations_last_grind_from_fmt, it) }
                            .orEmpty()
                        val metaText = remember(sourceStationLabel, lastBeanName, lastLog.brewerName, lastLog.createdAt) {
                            val timeText = lastLog.createdAt?.toDate()?.time?.let {
                                DialInEngine.formatTimestamp(it)
                            }.orEmpty()
                            listOf(
                                sourceStationLabel,
                                lastBeanName.orEmpty().trim(),
                                lastLog.brewerName.trim(),
                                timeText
                            ).filter { it.isNotEmpty() }.joinToString(" · ")
                        }
                        if (metaText.isNotEmpty()) {
                            Text(
                                text = metaText,
                                style = MaterialTheme.typography.labelSmall,
                                color = FoamSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.stations_last_grind_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = FoamSecondary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Text(
                            text = stringResource(R.string.stations_last_grind_empty_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedUmber
                        )
                    }
                }

                GrinderDialGauge(
                    fraction = dialFraction,
                    modifier = Modifier.size(64.dp)
                )
            }

            if (lastLog != null) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = EspressoBorderSubtle
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shotSummary = remember(lastLog.doseG, lastLog.yieldG, lastLog.timeSeconds) {
                        val dose = DialInEngine.formatNumber(lastLog.doseG)
                        val yield = DialInEngine.formatNumber(lastLog.yieldG)
                        val ratio = DialInEngine.formatRatio(lastLog.ratio())
                        val duration = DialInEngine.formatDuration(lastLog.timeSeconds)
                        "${dose}g → ${yield}g · $ratio · $duration"
                    }
                    Text(
                        text = shotSummary,
                        style = DialInMonoStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = FoamSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (lastLog.rating > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = GoldSweetSpot,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.stations_last_grind_rating_fmt, lastLog.rating),
                                style = DialInMonoStyle.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = CremaText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GrinderDialGauge(
    fraction: Float?,
    modifier: Modifier = Modifier
) {
    val hasValue = fraction != null
    val activeFraction = (fraction ?: 0f).coerceIn(0f, 1f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val side = minOf(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = side * 0.48f
            val arcRadius = side * 0.37f
            val innerDiscRadius = side * 0.25f

            val startAngleDeg = 135f
            val sweepTotalDeg = 270f
            val activeSweepDeg = sweepTotalDeg * activeFraction
            val indicatorAngleDeg = startAngleDeg + activeSweepDeg

            // Machined espresso collar backing disc
            drawCircle(
                color = EspressoObsidian,
                radius = outerRadius,
                center = center
            )
            drawCircle(
                color = if (hasValue) CopperPrimary.copy(alpha = 0.28f) else EspressoBorder,
                radius = outerRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // 19 precision calibration ticks along the 270° collar arc
            val tickCount = 19
            for (i in 0 until tickCount) {
                val t = i.toFloat() / (tickCount - 1)
                val angleRad = ((startAngleDeg + sweepTotalDeg * t) * PI / 180.0).toFloat()
                val isMajor = i % 3 == 0
                val rOuter = outerRadius - 2.dp.toPx()
                val rInner = rOuter - (if (isMajor) 4.5.dp.toPx() else 2.5.dp.toPx())
                val tickPassed = hasValue && t <= activeFraction + 0.001f
                drawLine(
                    color = when {
                        tickPassed -> CopperLight.copy(alpha = if (isMajor) 0.95f else 0.7f)
                        isMajor -> EspressoBorder
                        else -> EspressoBorderSubtle
                    },
                    start = Offset(
                        center.x + cos(angleRad) * rInner,
                        center.y + sin(angleRad) * rInner
                    ),
                    end = Offset(
                        center.x + cos(angleRad) * rOuter,
                        center.y + sin(angleRad) * rOuter
                    ),
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Track arc
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            drawArc(
                color = EspressoBorderSubtle,
                startAngle = startAngleDeg,
                sweepAngle = sweepTotalDeg,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Active copper sweep arc
            if (hasValue) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to CopperPrimary,
                        0.5f to CopperLight,
                        1.0f to CopperPrimary
                    ),
                    startAngle = startAngleDeg,
                    sweepAngle = activeSweepDeg.coerceAtLeast(3f),
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                val needleRad = (indicatorAngleDeg * PI / 180.0).toFloat()
                val tip = Offset(
                    center.x + cos(needleRad) * arcRadius,
                    center.y + sin(needleRad) * arcRadius
                )
                val tail = Offset(
                    center.x + cos(needleRad) * (innerDiscRadius * 0.65f),
                    center.y + sin(needleRad) * (innerDiscRadius * 0.65f)
                )
                drawLine(
                    color = CopperLight,
                    start = tail,
                    end = tip,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = CopperLight,
                    radius = 2.6.dp.toPx(),
                    center = tip
                )
            }

            // Center burr axle cap
            drawCircle(
                color = EspressoElevated,
                radius = innerDiscRadius * 0.62f,
                center = center
            )
            drawCircle(
                color = if (hasValue) CopperLight.copy(alpha = 0.85f) else EspressoBorder,
                radius = innerDiscRadius * 0.25f,
                center = center
            )
        }
    }
}

@Composable
private fun MaintenanceProgressRow(
    label: String,
    count: Int,
    threshold: Int,
    lastResetMs: Long?,
    onReset: () -> Unit,
    resetTag: String
) {
    val isDisabled = threshold <= 0
    val isDue = !isDisabled && count >= threshold
    val progress = if (isDisabled) 0f else (count.toFloat() / threshold.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EspressoElevated,
        border = BorderStroke(1.dp, if (isDue) TerracottaWarn.copy(alpha = 0.6f) else EspressoBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (isDisabled) 10.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Build,
                        contentDescription = null,
                        tint = if (isDue) TerracottaWarn else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            isDue -> TerracottaWarn
                            isDisabled -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
                if (isDisabled) {
                    StatusPill(
                        text = stringResource(R.string.stations_maintenance_not_required),
                        containerColor = EspressoSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isDue) {
                            StatusPill(
                                text = stringResource(R.string.stations_maintenance_due),
                                containerColor = TerracottaContainer,
                                contentColor = TerracottaWarn
                            )
                        }
                        Text(
                            text = "$count / $threshold",
                            style = DialInMonoStyle.copy(fontSize = 12.sp),
                            color = if (isDue) TerracottaWarn else MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = onReset,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag(resetTag)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.stations_maintenance_reset),
                                tint = if (isDue) TerracottaWarn else CopperLight,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            if (!isDisabled) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (isDue) TerracottaWarn else MaterialTheme.colorScheme.primary,
                    trackColor = EspressoSurface
                )
                if (lastResetMs != null) {
                    Text(
                        text = stringResource(R.string.stations_last_cleaned, DialInEngine.formatDateShort(lastResetMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StationFormDialog(
    existing: BrewStation?,
    grinders: List<Grinder>,
    stations: List<BrewStation>,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
    onSave: (String, BrewMethod, String, String?, String, GrindUnit, Int, Int, Int, String, String, String) -> Unit
) {
    val formKey = existing?.id ?: "new_station"
    var name by rememberSaveable(formKey) { mutableStateOf(existing?.name.orEmpty()) }
    var methodName by rememberSaveable(formKey) {
        mutableStateOf((existing?.methodEnum() ?: BrewMethod.ESPRESSO).name)
    }
    val method = BrewMethod.entries.firstOrNull { it.name == methodName } ?: BrewMethod.ESPRESSO
    var machineName by rememberSaveable(formKey) { mutableStateOf(existing?.machineName.orEmpty()) }

    val existingLinkedGrinder = remember(existing?.grinderId, grinders) {
        existing?.grinderId?.takeIf { it.isNotBlank() }?.let { gid -> grinders.firstOrNull { it.id == gid } }
    }
    var useExistingGrinder by rememberSaveable(formKey) {
        mutableStateOf(
            if (grinders.isEmpty()) false
            else if (existing == null) true
            else existingLinkedGrinder != null
        )
    }
    var selectedGrinderId by rememberSaveable(formKey) {
        mutableStateOf(existingLinkedGrinder?.id ?: grinders.firstOrNull()?.id.orEmpty())
    }
    var grinderMenuExpanded by remember { mutableStateOf(false) }

    var grinderName by rememberSaveable(formKey) { mutableStateOf(existing?.grinderName.orEmpty()) }
    var grindUnitName by rememberSaveable(formKey) {
        mutableStateOf((existing?.grindUnitEnum() ?: GrindUnit.CLICK).name)
    }
    val grindUnit = GrindUnit.entries.firstOrNull { it.name == grindUnitName } ?: GrindUnit.CLICK
    var thresholdText by rememberSaveable(formKey) {
        mutableStateOf((existing?.maintenanceThreshold ?: 50).toString())
    }
    var descaleText by rememberSaveable(formKey) {
        mutableStateOf((existing?.descalingThreshold ?: 200).toString())
    }
    var grinderCleanText by rememberSaveable(formKey) {
        mutableStateOf((existing?.grinderCleanThreshold ?: 100).toString())
    }
    var thresholdEdited by rememberSaveable(formKey) { mutableStateOf(existing != null) }
    var descaleEdited by rememberSaveable(formKey) { mutableStateOf(existing != null) }
    var photoId by rememberSaveable(formKey) { mutableStateOf(existing?.photoId.orEmpty()) }
    var photoData by rememberSaveable(formKey) { mutableStateOf(existing?.photoData.orEmpty()) }
    var calibrationNote by rememberSaveable(formKey) { mutableStateOf(existing?.grinderCalibrationNote.orEmpty()) }

    val activePickedGrinder = remember(useExistingGrinder, selectedGrinderId, grinders) {
        if (useExistingGrinder) grinders.firstOrNull { it.id == selectedGrinderId } ?: grinders.firstOrNull()
        else null
    }
    val canSave = name.isNotBlank() && machineName.isNotBlank() &&
        if (activePickedGrinder != null) true else grinderName.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        modifier = Modifier.imePadding(),
        containerColor = EspressoSurface,
        title = {
            Text(
                stringResource(
                    if (existing == null) R.string.stations_form_title_new
                    else R.string.stations_form_title_edit
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.stations_form_name)) },
                    placeholder = { Text(stringResource(R.string.stations_form_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.stations_form_method),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrewMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = {
                                methodName = m.name
                                if (existing == null) {
                                    if (!thresholdEdited) {
                                        thresholdText = if (m == BrewMethod.FILTER) "0" else "50"
                                    }
                                    if (!descaleEdited) {
                                        descaleText = if (m == BrewMethod.FILTER) "0" else "200"
                                    }
                                }
                            },
                            label = { Text(stringResource(m.labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = machineName,
                    onValueChange = { machineName = it.take(80) },
                    label = { Text(stringResource(R.string.stations_form_machine)) },
                    placeholder = { Text(stringResource(R.string.stations_form_machine_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Smart inline shared grinder picker
                if (grinders.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = useExistingGrinder,
                            onClick = {
                                useExistingGrinder = true
                                if (selectedGrinderId.isBlank()) {
                                    selectedGrinderId = grinders.firstOrNull()?.id.orEmpty()
                                }
                            },
                            label = { Text(stringResource(R.string.stations_form_grinder_mode_existing), maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            ),
                            modifier = Modifier.testTag("station_grinder_mode_existing")
                        )
                        FilterChip(
                            selected = !useExistingGrinder,
                            onClick = { useExistingGrinder = false },
                            label = { Text(stringResource(R.string.stations_form_grinder_mode_new), maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            ),
                            modifier = Modifier.testTag("station_grinder_mode_new")
                        )
                    }
                }

                if (activePickedGrinder != null) {
                    val linkedCount = stations.count { it.grinderId == activePickedGrinder.id }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EspressoElevated,
                            border = BorderStroke(1.dp, CopperPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { grinderMenuExpanded = true }
                                .testTag("station_grinder_picker_button")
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
                                        text = stringResource(R.string.stations_form_select_grinder),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CopperLight
                                    )
                                    Text(
                                        text = "${activePickedGrinder.name} · ${stringResource(activePickedGrinder.grindUnitEnum().labelRes)}" +
                                            if (linkedCount > 0) " · ${stringResource(R.string.grinders_linked_stations_fmt, linkedCount)}" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CremaText,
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
                            expanded = grinderMenuExpanded,
                            onDismissRequest = { grinderMenuExpanded = false },
                            containerColor = EspressoSurface
                        ) {
                            grinders.forEach { g ->
                                val gCount = stations.count { it.grinderId == g.id }
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = g.name,
                                                color = if (g.id == activePickedGrinder.id) CopperLight else CremaText,
                                                fontWeight = if (g.id == activePickedGrinder.id) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text(
                                                text = listOfNotNull(
                                                    stringResource(g.grindUnitEnum().labelRes),
                                                    if (gCount > 0) stringResource(R.string.grinders_linked_stations_fmt, gCount)
                                                    else stringResource(R.string.grinders_unlinked)
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = FoamSecondary
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedGrinderId = g.id
                                        grinderMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(
                            if (existing != null) R.string.stations_form_grinder_edit_hint
                            else R.string.stations_form_grinder_shared_hint
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    OutlinedTextField(
                        value = grinderName,
                        onValueChange = { grinderName = it.take(80) },
                        label = { Text(stringResource(R.string.stations_form_grinder)) },
                        placeholder = { Text(stringResource(R.string.stations_form_grinder_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = stringResource(R.string.stations_form_unit),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GrindUnit.entries.forEach { u ->
                            FilterChip(
                                selected = grindUnit == u,
                                onClick = { grindUnitName = u.name },
                                label = { Text(stringResource(u.labelRes), maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CopperContainer,
                                    selectedLabelColor = CopperLight
                                )
                            )
                        }
                    }
                }

                PhotoAttachmentRow(
                    label = stringResource(R.string.photo_station_label),
                    photoId = photoId,
                    legacyPhotoData = photoData,
                    onPhotoChanged = { newId, newLegacy ->
                        photoId = newId
                        photoData = newLegacy
                    },
                    onError = onError,
                    testTag = "station_photo_attach_button"
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = {
                        thresholdEdited = true
                        thresholdText = it.filter(Char::isDigit).take(4)
                    },
                    label = { Text(stringResource(R.string.stations_form_threshold)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (activePickedGrinder == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = descaleText,
                            onValueChange = {
                                descaleEdited = true
                                descaleText = it.filter(Char::isDigit).take(4)
                            },
                            label = { Text(stringResource(R.string.stations_form_descaling_threshold)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = grinderCleanText,
                            onValueChange = { grinderCleanText = it.filter(Char::isDigit).take(4) },
                            label = { Text(stringResource(R.string.stations_form_grinder_threshold)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = descaleText,
                        onValueChange = {
                            descaleEdited = true
                            descaleText = it.filter(Char::isDigit).take(4)
                        },
                        label = { Text(stringResource(R.string.stations_form_descaling_threshold)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = stringResource(R.string.stations_form_threshold_hint_zero),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activePickedGrinder == null) {
                    OutlinedTextField(
                        value = calibrationNote,
                        onValueChange = { calibrationNote = it.take(1200) },
                        label = { Text(stringResource(R.string.stations_form_calibration_label)) },
                        placeholder = { Text(stringResource(R.string.stations_form_calibration_hint)) },
                        supportingText = {
                            Text(
                                text = "${calibrationNote.length} / 1200",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("station_calibration_note_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val defaultGroup = if (method == BrewMethod.FILTER) 0 else 50
                    val defaultDescale = if (method == BrewMethod.FILTER) 0 else 200
                    onSave(
                        name,
                        method,
                        machineName,
                        activePickedGrinder?.id,
                        activePickedGrinder?.name ?: grinderName,
                        activePickedGrinder?.grindUnitEnum() ?: grindUnit,
                        thresholdText.toIntOrNull()?.coerceIn(0, 1000) ?: defaultGroup,
                        descaleText.toIntOrNull()?.coerceIn(0, 2000) ?: defaultDescale,
                        activePickedGrinder?.cleanThreshold
                            ?: (grinderCleanText.toIntOrNull()?.coerceIn(0, 2000) ?: 100),
                        photoId,
                        photoData,
                        activePickedGrinder?.calibrationNote ?: calibrationNote.trim()
                    )
                },
                enabled = canSave
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
