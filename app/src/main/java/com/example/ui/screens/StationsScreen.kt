package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CoffeeMaker
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DialInEngine
import com.example.data.MaintenanceNotificationHelper
import com.example.data.MaintenanceType
import com.example.data.model.Bean
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.ui.components.EmptyActionCard
import com.example.ui.components.PhotoAttachmentRow
import com.example.ui.components.SmartPhotoThumbnail
import com.example.ui.components.StatusPill
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaWarn

@Composable
fun StationsScreen(
    stations: List<BrewStation>,
    beans: List<Bean>,
    activeStationId: String?,
    onSelectActive: (String) -> Unit,
    onResetMaintenance: (String, MaintenanceType) -> Unit,
    onDeleteStation: (String) -> Unit,
    onSaveStation: (
        existingId: String?,
        name: String,
        method: BrewMethod,
        machineName: String,
        grinderName: String,
        grindUnit: GrindUnit,
        threshold: Int,
        descalingThreshold: Int,
        grinderCleanThreshold: Int,
        photoId: String,
        photoData: String
    ) -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var showCreate by remember { mutableStateOf(false) }
    var editingStation by remember { mutableStateOf<BrewStation?>(null) }
    var deletingStation by remember { mutableStateOf<BrewStation?>(null) }
    var notificationsGranted by remember {
        mutableStateOf(MaintenanceNotificationHelper.hasNotificationPermission(context))
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        onShowMessage(
            context.getString(
                if (granted) R.string.maint_notif_enabled_msg
                else R.string.maint_notif_denied_msg
            )
        )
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

        // Optional local maintenance notifications card (Android 13+ runtime permission)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EspressoSurface,
                    border = BorderStroke(
                        1.dp,
                        if (notificationsGranted) SageReady.copy(alpha = 0.45f) else EspressoBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (notificationsGranted) Icons.Rounded.NotificationsActive
                                else Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = if (notificationsGranted) SageReady else CopperLight,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.maint_notif_toggle_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        if (notificationsGranted) R.string.maint_notif_toggle_on
                                        else R.string.maint_notif_toggle_off
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!notificationsGranted) {
                            TextButton(
                                onClick = {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier.testTag("enable_maint_notifications_button")
                            ) {
                                Text(stringResource(R.string.maint_notif_enable_action), color = CopperLight)
                            }
                        }
                    }
                }
            }
        }

        if (stations.isEmpty()) {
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
            items(stations, key = { it.id }) { station ->
                val isActive = station.id == activeStationId
                val linkedCount = beans.count {
                    it.stationId == station.id || (it.stationId.isNullOrBlank() && it.methodEnum() == station.methodEnum())
                }
                StationCard(
                    station = station,
                    linkedBeanCount = linkedCount,
                    isActive = isActive,
                    onSetActive = { onSelectActive(station.id) },
                    onResetMaintenance = { type -> onResetMaintenance(station.id, type) },
                    onEdit = { editingStation = station },
                    onDelete = { deletingStation = station }
                )
            }
        }
    }

    if (showCreate || editingStation != null) {
        StationFormDialog(
            existing = editingStation,
            onDismiss = {
                showCreate = false
                editingStation = null
            },
            onError = onShowMessage,
            onSave = { name, method, machine, grinder, unit, groupThresh, descaleThresh, grinderThresh, photoId, photoData ->
                onSaveStation(
                    editingStation?.id,
                    name,
                    method,
                    machine,
                    grinder,
                    unit,
                    groupThresh,
                    descaleThresh,
                    grinderThresh,
                    photoId,
                    photoData
                )
                showCreate = false
                editingStation = null
            }
        )
    }

    deletingStation?.let { station ->
        AlertDialog(
            onDismissRequest = { deletingStation = null },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.stations_delete_title)) },
            text = { Text(stringResource(R.string.stations_delete_message, station.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStation(station.id)
                        deletingStation = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TerracottaWarn),
                    modifier = Modifier.testTag("confirm_delete_station_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingStation = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun StationCard(
    station: BrewStation,
    linkedBeanCount: Int,
    isActive: Boolean,
    onSetActive: () -> Unit,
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
            if (isActive) 1.5.dp else 1.dp,
            when {
                needsMaint -> TerracottaWarn.copy(alpha = 0.7f)
                isActive -> MaterialTheme.colorScheme.primary
                else -> EspressoBorder
            }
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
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
                    }
                }
                if (isActive) {
                    StatusPill(
                        text = stringResource(R.string.stations_active_badge),
                        containerColor = SageContainer,
                        contentColor = SageReady,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
            }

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
            MaintenanceProgressRow(
                label = stringResource(R.string.stations_grinder_clean_label),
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
                if (!isActive) {
                    Button(
                        onClick = onSetActive,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("activate_station_${station.id}")
                    ) {
                        Text(stringResource(R.string.stations_set_active), style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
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
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
    onSave: (String, BrewMethod, String, String, GrindUnit, Int, Int, Int, String, String) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var method by remember(existing) { mutableStateOf(existing?.methodEnum() ?: BrewMethod.ESPRESSO) }
    var machineName by remember(existing) { mutableStateOf(existing?.machineName.orEmpty()) }
    var grinderName by remember(existing) { mutableStateOf(existing?.grinderName.orEmpty()) }
    var grindUnit by remember(existing) { mutableStateOf(existing?.grindUnitEnum() ?: GrindUnit.CLICK) }
    var thresholdText by remember(existing) {
        mutableStateOf((existing?.maintenanceThreshold ?: 50).toString())
    }
    var descaleText by remember(existing) {
        mutableStateOf((existing?.descalingThreshold ?: 200).toString())
    }
    var grinderCleanText by remember(existing) {
        mutableStateOf((existing?.grinderCleanThreshold ?: 100).toString())
    }
    var thresholdEdited by remember(existing) { mutableStateOf(existing != null) }
    var descaleEdited by remember(existing) { mutableStateOf(existing != null) }
    var photoId by remember(existing) { mutableStateOf(existing?.photoId.orEmpty()) }
    var photoData by remember(existing) { mutableStateOf(existing?.photoData.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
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
                                method = m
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
                            onClick = { grindUnit = u },
                            label = { Text(stringResource(u.labelRes), maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            )
                        )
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
                Text(
                    text = stringResource(R.string.stations_form_threshold_hint_zero),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        grinderName,
                        grindUnit,
                        thresholdText.toIntOrNull()?.coerceIn(0, 1000) ?: defaultGroup,
                        descaleText.toIntOrNull()?.coerceIn(0, 2000) ?: defaultDescale,
                        grinderCleanText.toIntOrNull()?.coerceIn(0, 2000) ?: 100,
                        photoId,
                        photoData
                    )
                },
                enabled = name.isNotBlank() && machineName.isNotBlank() && grinderName.isNotBlank()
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
