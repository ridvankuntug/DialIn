package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.BrewLog
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.data.model.Grinder
import com.example.ui.components.StatusPill
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.CopperPrimary
import com.example.ui.theme.CremaText
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.FoamSecondary
import com.example.ui.theme.MutedUmber
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaWarn

@Composable
internal fun GrinderCard(
    grinder: Grinder,
    linkedStations: List<BrewStation>,
    lastLog: BrewLog?,
    onResetClean: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val unit = grinder.grindUnitEnum()
    val unitLabel = stringResource(unit.labelRes)
    val isDisabled = grinder.cleanThreshold <= 0
    val isDue = grinder.needsClean()
    val progress = if (isDisabled) 0f else (grinder.cleanCount.toFloat() / grinder.cleanThreshold.toFloat()).coerceIn(0f, 1f)
    val sourceStationName = remember(lastLog?.stationId, linkedStations) {
        lastLog?.let { log -> linkedStations.firstOrNull { it.id == log.stationId }?.name }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = EspressoSurface),
        border = BorderStroke(
            1.dp,
            if (isDue) TerracottaWarn.copy(alpha = 0.65f) else EspressoBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grinder_card_${grinder.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = CopperLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = grinder.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = CremaText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = unitLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = CopperLight
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedUmber
                        )
                        Text(
                            text = if (linkedStations.isEmpty()) {
                                stringResource(R.string.grinders_unlinked)
                            } else {
                                linkedStations.joinToString(", ") { it.name }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = FoamSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (linkedStations.size > 1) {
                            StatusPill(
                                text = stringResource(R.string.grinders_linked_stations_fmt, linkedStations.size),
                                containerColor = CopperContainer,
                                contentColor = CopperLight
                            )
                        }
                        if (grinder.calibrationNote.isNotBlank()) {
                            StatusPill(
                                text = stringResource(R.string.stations_calibration_badge),
                                containerColor = EspressoElevated,
                                contentColor = FoamSecondary
                            )
                        }
                    }
                }

                // Compact live dial badge showing where this grinder currently sits
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (lastLog != null) CopperContainer.copy(alpha = 0.6f) else EspressoElevated,
                    border = BorderStroke(
                        1.dp,
                        if (lastLog != null) CopperPrimary.copy(alpha = 0.4f) else EspressoBorder
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        if (lastLog != null) {
                            Text(
                                text = stringResource(
                                    R.string.stations_dropdown_grind_fmt,
                                    DialInEngine.formatNumber(lastLog.grindSetting),
                                    unitLabel
                                ),
                                style = DialInMonoStyle.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CremaText,
                                maxLines = 1
                            )
                            if (!sourceStationName.isNullOrBlank()) {
                                Text(
                                    text = sourceStationName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CopperLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.grinders_last_setting_none),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedUmber,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Compact cleaning progress + action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.stations_grinder_clean_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDue) TerracottaWarn else FoamSecondary
                        )
                        if (isDisabled) {
                            Text(
                                text = stringResource(R.string.stations_maintenance_tracking_off),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedUmber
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
                                    text = "${grinder.cleanCount} / ${grinder.cleanThreshold}",
                                    style = DialInMonoStyle.copy(fontSize = 11.5.sp),
                                    color = if (isDue) TerracottaWarn else CremaText
                                )
                            }
                        }
                    }
                    if (!isDisabled) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (isDue) TerracottaWarn else CopperPrimary,
                            trackColor = EspressoElevated
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))
                if (!isDisabled) {
                    IconButton(
                        onClick = onResetClean,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("reset_grinder_card_${grinder.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.stations_maintenance_reset),
                            tint = if (isDue) TerracottaWarn else CopperLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("edit_grinder_${grinder.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.action_edit),
                        tint = FoamSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_grinder_${grinder.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = if (linkedStations.isEmpty()) TerracottaWarn else MutedUmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun GrinderFormDialog(
    existing: Grinder?,
    onDismiss: () -> Unit,
    onSave: (name: String, grindUnit: GrindUnit, cleanThreshold: Int, calibrationNote: String) -> Unit
) {
    val formKey = existing?.id ?: "new_grinder"
    var name by rememberSaveable(formKey) { mutableStateOf(existing?.name.orEmpty()) }
    var grindUnitName by rememberSaveable(formKey) {
        mutableStateOf((existing?.grindUnitEnum() ?: GrindUnit.CLICK).name)
    }
    val grindUnit = GrindUnit.entries.firstOrNull { it.name == grindUnitName } ?: GrindUnit.CLICK
    var cleanThresholdText by rememberSaveable(formKey) {
        mutableStateOf((existing?.cleanThreshold ?: 100).toString())
    }
    var calibrationNote by rememberSaveable(formKey) {
        mutableStateOf(existing?.calibrationNote.orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        modifier = Modifier.imePadding(),
        containerColor = EspressoSurface,
        title = {
            Text(
                stringResource(
                    if (existing == null) R.string.grinders_form_title_new
                    else R.string.grinders_form_title_edit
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
                    onValueChange = { name = it.take(80) },
                    label = { Text(stringResource(R.string.stations_form_grinder)) },
                    placeholder = { Text(stringResource(R.string.stations_form_grinder_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grinder_form_name_input")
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
                OutlinedTextField(
                    value = cleanThresholdText,
                    onValueChange = { cleanThresholdText = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.grinders_form_clean_threshold)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.stations_form_threshold_hint_zero),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        .testTag("grinder_form_calibration_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim(),
                        grindUnit,
                        cleanThresholdText.toIntOrNull()?.coerceIn(0, 2000) ?: 100,
                        calibrationNote.trim()
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_grinder_button")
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
