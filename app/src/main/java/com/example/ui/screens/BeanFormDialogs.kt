package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ai.AiUsageResult
import com.example.ai.ScannedBeanLabel
import com.example.data.DialInEngine
import com.example.data.model.Bean
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.PerkUpFlavorCatalog
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.PhotoAttachmentRow
import com.example.ui.components.TastingNoteSelector
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaWarn

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BeanFormDialog(
    existing: Bean?,
    stations: List<BrewStation>,
    defaultMethod: BrewMethod,
    defaultStationId: String?,
    isAiConfigured: Boolean,
    isScanningLabel: Boolean,
    onScanBeanLabel: (
        photoId: String,
        photoData: String,
        onResult: (AiUsageResult<ScannedBeanLabel>) -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
    onSave: (String, String, BrewMethod, String?, String, Double, Int, List<String>, String, String, String, String, String, String, Double?) -> Unit
) {
    val context = LocalContext.current
    val formKey = existing?.id ?: "new_bean"
    var name by rememberSaveable(formKey) { mutableStateOf(existing?.name.orEmpty()) }
    var roaster by rememberSaveable(formKey) { mutableStateOf(existing?.roaster.orEmpty()) }
    var methodName by rememberSaveable(formKey) {
        mutableStateOf((existing?.methodEnum() ?: defaultMethod).name)
    }
    val method = BrewMethod.entries.firstOrNull { it.name == methodName } ?: defaultMethod
    var stationId by rememberSaveable(formKey) { mutableStateOf(existing?.stationId ?: defaultStationId) }
    var roastDate by rememberSaveable(formKey) { mutableStateOf(existing?.roastDate ?: DialInEngine.todayIso()) }
    var weightText by rememberSaveable(formKey) {
        mutableStateOf(DialInEngine.formatNumber(existing?.initialWeightG ?: 250.0))
    }
    var remainingText by rememberSaveable(formKey) {
        mutableStateOf(DialInEngine.formatNumber(existing?.remainingWeightG ?: 250.0))
    }
    var degassingText by rememberSaveable(formKey) { mutableStateOf((existing?.degassingDays ?: 4).toString()) }
    var region by rememberSaveable(formKey) { mutableStateOf(existing?.region.orEmpty()) }
    var variety by rememberSaveable(formKey) { mutableStateOf(existing?.variety.orEmpty()) }
    var process by rememberSaveable(formKey) { mutableStateOf(existing?.process.orEmpty()) }
    var altitude by rememberSaveable(formKey) { mutableStateOf(existing?.altitude.orEmpty()) }
    var photoId by rememberSaveable(formKey) { mutableStateOf(existing?.photoId.orEmpty()) }
    var photoData by rememberSaveable(formKey) { mutableStateOf(existing?.photoData.orEmpty()) }
    var notesList by rememberSaveable(formKey) {
        mutableStateOf(ArrayList(existing?.expectedTastingNotes.orEmpty()))
    }
    val notes = notesList.toSet()
    var scanStatusMsg by rememberSaveable(formKey) { mutableStateOf<String?>(null) }
    var scanErrorMsg by rememberSaveable(formKey) { mutableStateOf<String?>(null) }

    val matchingStations = stations.filter { it.methodEnum() == method }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        modifier = Modifier.imePadding(),
        containerColor = EspressoSurface,
        title = {
            Text(stringResource(if (existing == null) R.string.beans_add else R.string.beans_edit_action))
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
                    label = { Text(stringResource(R.string.beans_form_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = roaster,
                    onValueChange = { roaster = it.take(80) },
                    label = { Text(stringResource(R.string.beans_form_roaster)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.beans_form_method),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrewMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = {
                                methodName = m.name
                                if (stations.none { it.id == stationId && it.methodEnum() == m }) stationId = null
                            },
                            label = { Text(stringResource(m.labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            )
                        )
                    }
                }
                if (matchingStations.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.beans_form_station),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = stationId.isNullOrBlank(),
                            onClick = { stationId = null },
                            label = { Text(stringResource(R.string.beans_form_station_none), maxLines = 1) }
                        )
                        matchingStations.forEach { st ->
                            FilterChip(
                                selected = stationId == st.id,
                                onClick = { stationId = st.id },
                                label = { Text(st.name, maxLines = 1) }
                            )
                        }
                    }
                }

                // Origin & Process Metadata
                Text(
                    text = stringResource(R.string.beans_origin_section_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = CopperLight,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = region,
                        onValueChange = { region = it.take(80) },
                        label = { Text(stringResource(R.string.beans_form_region)) },
                        placeholder = { Text(stringResource(R.string.beans_form_region_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bean_region_input")
                    )
                    OutlinedTextField(
                        value = variety,
                        onValueChange = { variety = it.take(80) },
                        label = { Text(stringResource(R.string.beans_form_variety)) },
                        placeholder = { Text(stringResource(R.string.beans_form_variety_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bean_variety_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = process,
                        onValueChange = { process = it.take(80) },
                        label = { Text(stringResource(R.string.beans_form_process)) },
                        placeholder = { Text(stringResource(R.string.beans_form_process_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bean_process_input")
                    )
                    OutlinedTextField(
                        value = altitude,
                        onValueChange = { altitude = it.take(40) },
                        label = { Text(stringResource(R.string.beans_form_altitude)) },
                        placeholder = { Text(stringResource(R.string.beans_form_altitude_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bean_altitude_input")
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PerkUpFlavorCatalog.processSuggestions.forEach { preset ->
                        FilterChip(
                            selected = process.equals(preset, ignoreCase = true),
                            onClick = { process = if (process == preset) "" else preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            )
                        )
                    }
                }

                IsoDatePickerField(
                    label = stringResource(R.string.beans_form_roast_date),
                    valueIso = roastDate,
                    onDateSelected = { roastDate = it },
                    testTag = "bean_roast_date_picker"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (existing == null) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = DialInEngine.sanitizeDecimalInput(it).take(8) },
                            label = { Text(stringResource(R.string.beans_form_weight)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        OutlinedTextField(
                            value = remainingText,
                            onValueChange = { remainingText = DialInEngine.sanitizeDecimalInput(it).take(8) },
                            label = { Text(stringResource(R.string.beans_form_remaining_weight)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bean_remaining_weight_input")
                        )
                    }
                    OutlinedTextField(
                        value = degassingText,
                        onValueChange = { degassingText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.beans_form_degassing)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                PhotoAttachmentRow(
                    label = stringResource(R.string.photo_bean_label),
                    photoId = photoId,
                    legacyPhotoData = photoData,
                    onPhotoChanged = { newId, newLegacy ->
                        photoId = newId
                        photoData = newLegacy
                        scanStatusMsg = null
                        scanErrorMsg = null
                    },
                    onError = onError,
                    testTag = "bean_photo_attach_button"
                )
                if (isAiConfigured && (photoId.isNotBlank() || photoData.isNotBlank())) {
                    OutlinedButton(
                        onClick = {
                            scanStatusMsg = null
                            scanErrorMsg = null
                            onScanBeanLabel(
                                photoId,
                                photoData,
                                { usage ->
                                    val scanned = usage.data
                                    scanned.name?.let { name = it }
                                    scanned.roaster?.let { roaster = it }
                                    scanned.method?.let { newMethod ->
                                        methodName = newMethod.name
                                        if (stations.none { it.id == stationId && it.methodEnum() == newMethod }) {
                                            stationId = null
                                        }
                                    }
                                    scanned.roastDate?.let { roastDate = it }
                                    scanned.initialWeightG?.let { w ->
                                        weightText = DialInEngine.formatNumber(w)
                                        if (existing == null) remainingText = weightText
                                    }
                                    scanned.degassingDays?.let { degassingText = it.toString() }
                                    scanned.region?.let { region = it }
                                    scanned.variety?.let { variety = it }
                                    scanned.process?.let { process = it }
                                    scanned.altitude?.let { altitude = it }
                                    if (scanned.expectedTastingNotes.isNotEmpty()) {
                                        notesList = ArrayList(
                                            scanned.expectedTastingNotes.take(PerkUpFlavorCatalog.MAX_SELECTED_NOTES)
                                        )
                                    }
                                    scanStatusMsg = context.getString(
                                        R.string.ai_scan_label_success,
                                        usage.displayModelLabel(
                                            context.getString(R.string.ai_fallback_used_suffix)
                                        )
                                    )
                                },
                                { err -> scanErrorMsg = err }
                            )
                        },
                        enabled = !isScanningLabel,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CopperLight.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_scan_bean_label_button")
                    ) {
                        if (isScanningLabel) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = CopperLight
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.ai_scanning_label), color = CopperLight)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = CopperLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.ai_scan_label_button), color = CopperLight)
                        }
                    }
                    scanStatusMsg?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = SageReady,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    scanErrorMsg?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = TerracottaWarn,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.beans_form_expected_notes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TastingNoteSelector(
                    selectedNotes = notes,
                    maxSelection = PerkUpFlavorCatalog.MAX_SELECTED_NOTES,
                    onToggle = { note ->
                        val next = if (note in notes) notes - note
                        else (notes + note).take(PerkUpFlavorCatalog.MAX_SELECTED_NOTES).toSet()
                        notesList = ArrayList(next)
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val editedRem = if (existing != null) {
                        DialInEngine.parseDecimalInput(remainingText)?.coerceIn(0.0, 50000.0)
                    } else null
                    onSave(
                        name,
                        roaster,
                        method,
                        stationId,
                        roastDate,
                        DialInEngine.parseDecimalInput(weightText) ?: 250.0,
                        degassingText.toIntOrNull() ?: 4,
                        notes.toList(),
                        region,
                        variety,
                        process,
                        altitude,
                        photoId,
                        photoData,
                        editedRem
                    )
                },
                enabled = name.isNotBlank() && roaster.isNotBlank()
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

@Composable
internal fun RestockBeanDialog(
    bean: Bean,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit
) {
    var addedText by remember { mutableStateOf("250") }
    var newDate by remember { mutableStateOf(DialInEngine.todayIso()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        containerColor = EspressoSurface,
        title = { Text(stringResource(R.string.beans_restock_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = bean.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = CopperLight
                )
                OutlinedTextField(
                    value = addedText,
                    onValueChange = { addedText = DialInEngine.sanitizeDecimalInput(it).take(8) },
                    label = { Text(stringResource(R.string.beans_restock_weight_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                IsoDatePickerField(
                    label = stringResource(R.string.beans_restock_roast_label),
                    valueIso = newDate,
                    onDateSelected = { newDate = it },
                    testTag = "restock_roast_date_picker"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(DialInEngine.parseDecimalInput(addedText) ?: 250.0, newDate) },
                enabled = (DialInEngine.parseDecimalInput(addedText) ?: 0.0) > 0.0
            ) {
                Text(stringResource(R.string.beans_restock_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
