package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.Bean
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.ui.components.EmptyActionCard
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
    onResetMaintenance: (String) -> Unit,
    onSaveStation: (
        existingId: String?,
        name: String,
        method: BrewMethod,
        machineName: String,
        grinderName: String,
        grindUnit: GrindUnit,
        threshold: Int
    ) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var editingStation by remember { mutableStateOf<BrewStation?>(null) }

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
                    onResetMaintenance = { onResetMaintenance(station.id) },
                    onEdit = { editingStation = station }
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
            onSave = { name, method, machine, grinder, unit, threshold ->
                onSaveStation(editingStation?.id, name, method, machine, grinder, unit, threshold)
                showCreate = false
                editingStation = null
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
    onResetMaintenance: () -> Unit,
    onEdit: () -> Unit
) {
    val needsMaint = station.needsMaintenance()
    val progress = (station.shotCount.toFloat() / station.maintenanceThreshold.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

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
                if (isActive) {
                    StatusPill(
                        text = stringResource(R.string.stations_active_badge),
                        containerColor = SageContainer,
                        contentColor = SageReady,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
            }

            // Maintenance Counter
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = null,
                            tint = if (needsMaint) TerracottaWarn else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.stations_maintenance_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (needsMaint) TerracottaWarn else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (needsMaint) {
                            StatusPill(
                                text = stringResource(R.string.stations_maintenance_due),
                                containerColor = TerracottaContainer,
                                contentColor = TerracottaWarn
                            )
                        }
                        Text(
                            text = "${station.shotCount} / ${station.maintenanceThreshold}",
                            style = DialInMonoStyle.copy(fontSize = 14.sp),
                            color = if (needsMaint) TerracottaWarn else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (needsMaint) TerracottaWarn else MaterialTheme.colorScheme.primary,
                    trackColor = EspressoElevated
                )
                station.lastCleanedAt?.toDate()?.time?.let { cleanedMs ->
                    Text(
                        text = stringResource(R.string.stations_last_cleaned, DialInEngine.formatDateShort(cleanedMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onResetMaintenance,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (needsMaint) TerracottaWarn else EspressoBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reset_maint_${station.id}")
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = if (needsMaint) TerracottaWarn else CopperLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.stations_maintenance_reset),
                        color = if (needsMaint) TerracottaWarn else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                if (!isActive) {
                    Button(
                        onClick = onSetActive,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("activate_station_${station.id}")
                    ) {
                        Text(stringResource(R.string.stations_set_active), style = MaterialTheme.typography.labelLarge)
                    }
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_edit), color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun StationFormDialog(
    existing: BrewStation?,
    onDismiss: () -> Unit,
    onSave: (String, BrewMethod, String, String, GrindUnit, Int) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var method by remember(existing) { mutableStateOf(existing?.methodEnum() ?: BrewMethod.ESPRESSO) }
    var machineName by remember(existing) { mutableStateOf(existing?.machineName.orEmpty()) }
    var grinderName by remember(existing) { mutableStateOf(existing?.grinderName.orEmpty()) }
    var grindUnit by remember(existing) { mutableStateOf(existing?.grindUnitEnum() ?: GrindUnit.CLICK) }
    var thresholdText by remember(existing) {
        mutableStateOf((existing?.maintenanceThreshold ?: 50).toString())
    }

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
                            onClick = { method = m },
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
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.stations_form_threshold)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        method,
                        machineName,
                        grinderName,
                        grindUnit,
                        thresholdText.toIntOrNull()?.coerceIn(1, 1000) ?: 50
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
