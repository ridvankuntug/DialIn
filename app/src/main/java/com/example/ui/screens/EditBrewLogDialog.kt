package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.GrindUnit
import com.example.data.model.PerkUpFlavorCatalog
import com.example.ui.components.NumericStepperCard
import com.example.ui.components.PhotoAttachmentRow
import com.example.ui.components.StarRatingRow
import com.example.ui.components.StatusPill
import com.example.ui.components.TastingNoteSelector
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageReady
import kotlin.math.abs
import kotlin.math.max

@Composable
internal fun EditBrewLogDialog(
    log: BrewLog,
    method: BrewMethod,
    grindUnit: GrindUnit,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
    onSave: (
        doseG: Double,
        yieldG: Double,
        timeSeconds: Int,
        grindSetting: Double,
        waterTempC: Double?,
        clearWaterTemp: Boolean,
        grindPhotoId: String,
        grindPhotoData: String,
        tastingNotes: List<String>,
        rating: Int,
        notes: String,
        waterProfile: String,
        equipmentDetail: String,
        tdsPercent: Double?,
        clearTds: Boolean
    ) -> Unit
) {
    val editKey = log.id
    var doseG by rememberSaveable(editKey) { mutableDoubleStateOf(log.doseG) }
    var yieldG by rememberSaveable(editKey) { mutableDoubleStateOf(log.yieldG) }
    var timeSeconds by rememberSaveable(editKey) { mutableIntStateOf(log.timeSeconds) }
    var grindSetting by rememberSaveable(editKey) { mutableDoubleStateOf(log.grindSetting) }
    var ratioLocked by rememberSaveable(editKey) { mutableStateOf(false) }
    var targetRatio by rememberSaveable(editKey) {
        mutableDoubleStateOf(
            DialInEngine.calculateRatio(log.doseG, log.yieldG).let {
                if (it > 0.0) DialInEngine.roundTo2(it)
                else if (method == BrewMethod.ESPRESSO) 2.0 else 16.0
            }
        )
    }
    var useTemp by rememberSaveable(editKey) { mutableStateOf(log.waterTempC != null) }
    var waterTempC by rememberSaveable(editKey) {
        mutableDoubleStateOf(log.waterTempC ?: if (method == BrewMethod.ESPRESSO) 93.0 else 94.0)
    }
    var grindPhotoId by rememberSaveable(editKey) { mutableStateOf(log.grindPhotoId) }
    var grindPhotoData by rememberSaveable(editKey) { mutableStateOf(log.grindPhotoData) }
    var tastingNotesList by rememberSaveable(editKey) { mutableStateOf(ArrayList(log.tastingNotes)) }
    val tastingNotes = tastingNotesList.toSet()
    var rating by rememberSaveable(editKey) { mutableIntStateOf(log.rating) }
    var notes by rememberSaveable(editKey) { mutableStateOf(log.notes) }

    var detailsExpanded by rememberSaveable(editKey) { mutableStateOf(false) }
    var waterProfile by rememberSaveable(editKey) { mutableStateOf(log.waterProfile) }
    var equipmentDetail by rememberSaveable(editKey) { mutableStateOf(log.equipmentDetail) }
    var tdsText by rememberSaveable(editKey) {
        mutableStateOf(log.tdsPercent?.let { DialInEngine.formatNumber(it) }.orEmpty())
    }

    val ratio = DialInEngine.calculateRatio(doseG, yieldG)
    val inIdealRatio = if (method == BrewMethod.ESPRESSO) {
        ratio in DialInEngine.ESPRESSO_MIN_RATIO..DialInEngine.ESPRESSO_MAX_RATIO
    } else {
        ratio in DialInEngine.FILTER_MIN_RATIO..DialInEngine.FILTER_MAX_RATIO
    }
    val parsedTds = DialInEngine.parseDecimalInput(tdsText)?.takeIf { it in 0.0..25.0 }
    val liveEy = DialInEngine.calculateExtractionYield(doseG, yieldG, parsedTds)
    val ratioPresets = remember(method) {
        if (method == BrewMethod.ESPRESSO) listOf(1.8, 2.0, 2.2, 2.5)
        else listOf(15.0, 16.0, 17.0)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        modifier = Modifier.imePadding(),
        containerColor = EspressoSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.history_edit_title))
                StatusPill(
                    text = DialInEngine.formatRatio(ratio),
                    containerColor = EspressoElevated,
                    contentColor = if (inIdealRatio) SageReady else CopperLight
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Bidirectional Ratio Lock Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = ratioLocked,
                        onClick = {
                            val next = !ratioLocked
                            ratioLocked = next
                            if (next) {
                                val currentRatio = DialInEngine.calculateRatio(doseG, yieldG)
                                if (currentRatio > 0.0) targetRatio = DialInEngine.roundTo2(currentRatio)
                                yieldG = DialInEngine.calculateLockedYield(doseG, targetRatio)
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (ratioLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (ratioLocked) {
                                    stringResource(R.string.log_ratio_locked_fmt, DialInEngine.formatRatio(targetRatio))
                                } else {
                                    stringResource(R.string.log_ratio_lock)
                                },
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CopperContainer,
                            selectedLabelColor = CopperLight,
                            selectedLeadingIconColor = CopperLight
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("edit_ratio_lock_chip")
                    )

                    ratioPresets.forEach { preset ->
                        val isPresetSelected = ratioLocked && abs(targetRatio - preset) < 0.05
                        FilterChip(
                            selected = isPresetSelected,
                            onClick = {
                                targetRatio = preset
                                ratioLocked = true
                                yieldG = DialInEngine.calculateLockedYield(doseG, preset)
                            },
                            label = { Text("1:${DialInEngine.formatNumber(preset)}", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SageContainer,
                                selectedLabelColor = SageReady
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                NumericStepperCard(
                    label = stringResource(R.string.log_dose_label),
                    value = doseG,
                    unitSuffix = "g",
                    minValue = 0.5,
                    maxValue = 200.0,
                    onValueChange = { nextDose ->
                        doseG = nextDose
                        if (ratioLocked) yieldG = DialInEngine.calculateLockedYield(nextDose, targetRatio)
                    },
                    onDecrement = {
                        val nextDose = DialInEngine.roundTo2(max(0.5, doseG - 0.5))
                        doseG = nextDose
                        if (ratioLocked) yieldG = DialInEngine.calculateLockedYield(nextDose, targetRatio)
                    },
                    onIncrement = {
                        val nextDose = DialInEngine.roundTo2((doseG + 0.5).coerceAtMost(200.0))
                        doseG = nextDose
                        if (ratioLocked) yieldG = DialInEngine.calculateLockedYield(nextDose, targetRatio)
                    },
                    tagPrefix = "edit_dose"
                )
                NumericStepperCard(
                    label = stringResource(R.string.log_yield_label),
                    value = yieldG,
                    unitSuffix = "g",
                    minValue = 1.0,
                    maxValue = 3000.0,
                    onValueChange = { nextYield ->
                        yieldG = nextYield
                        if (ratioLocked) doseG = DialInEngine.calculateLockedDose(nextYield, targetRatio, doseG)
                    },
                    onDecrement = {
                        val step = if (method == BrewMethod.ESPRESSO) 1.0 else 10.0
                        val nextYield = DialInEngine.roundTo2(max(1.0, yieldG - step))
                        yieldG = nextYield
                        if (ratioLocked) doseG = DialInEngine.calculateLockedDose(nextYield, targetRatio, doseG)
                    },
                    onIncrement = {
                        val step = if (method == BrewMethod.ESPRESSO) 1.0 else 10.0
                        val nextYield = DialInEngine.roundTo2((yieldG + step).coerceAtMost(3000.0))
                        yieldG = nextYield
                        if (ratioLocked) doseG = DialInEngine.calculateLockedDose(nextYield, targetRatio, doseG)
                    },
                    tagPrefix = "edit_yield"
                )
                NumericStepperCard(
                    label = stringResource(R.string.log_time_label),
                    value = timeSeconds.toDouble(),
                    unitSuffix = "sn",
                    minValue = 1.0,
                    maxValue = 1200.0,
                    allowDecimals = false,
                    helperBadge = if (method == BrewMethod.FILTER && timeSeconds >= 120)
                        DialInEngine.formatDuration(timeSeconds) else null,
                    onValueChange = { timeSeconds = it.toInt().coerceIn(1, 1200) },
                    onDecrement = { timeSeconds = max(1, timeSeconds - if (method == BrewMethod.ESPRESSO) 1 else 5) },
                    onIncrement = { timeSeconds = (timeSeconds + if (method == BrewMethod.ESPRESSO) 1 else 5).coerceAtMost(1200) },
                    tagPrefix = "edit_time"
                )
                NumericStepperCard(
                    label = stringResource(R.string.log_grind_label),
                    value = grindSetting,
                    unitSuffix = stringResource(grindUnit.labelRes),
                    minValue = 0.0,
                    maxValue = 5000.0,
                    onValueChange = { grindSetting = it },
                    onDecrement = { grindSetting = DialInEngine.roundTo2(max(0.0, grindSetting - grindUnit.step)) },
                    onIncrement = { grindSetting = DialInEngine.roundTo2((grindSetting + grindUnit.step).coerceAtMost(5000.0)) },
                    tagPrefix = "edit_grind"
                )
                FilterChip(
                    selected = useTemp,
                    onClick = { useTemp = !useTemp },
                    leadingIcon = {
                        Icon(Icons.Rounded.Thermostat, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    label = { Text(stringResource(R.string.log_temp_label)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CopperContainer,
                        selectedLabelColor = CopperLight,
                        selectedLeadingIconColor = CopperLight
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                AnimatedVisibility(visible = useTemp) {
                    NumericStepperCard(
                        label = stringResource(R.string.log_temp_label),
                        value = waterTempC,
                        unitSuffix = "°C",
                        minValue = 60.0,
                        maxValue = 100.0,
                        onValueChange = { waterTempC = it },
                        onDecrement = { waterTempC = DialInEngine.roundTo2(max(60.0, waterTempC - 1.0)) },
                        onIncrement = { waterTempC = DialInEngine.roundTo2((waterTempC + 1.0).coerceAtMost(100.0)) },
                        tagPrefix = "edit_temp"
                    )
                }

                // Expandable Optional Brew Details
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EspressoElevated,
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { detailsExpanded = !detailsExpanded }
                                .testTag("edit_details_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = CopperLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.log_details_toggle),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CopperLight
                                )
                            }
                            if (liveEy != null) {
                                StatusPill(
                                    text = stringResource(R.string.log_ey_badge_fmt, DialInEngine.formatNumber(liveEy)),
                                    containerColor = SageContainer,
                                    contentColor = SageReady
                                )
                            }
                            Icon(
                                imageVector = if (detailsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = CopperLight
                            )
                        }
                        AnimatedVisibility(visible = detailsExpanded) {
                            Column(
                                modifier = Modifier.padding(bottom = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = waterProfile,
                                    onValueChange = { waterProfile = it.take(120) },
                                    label = { Text(stringResource(R.string.log_water_profile_label)) },
                                    placeholder = { Text(stringResource(R.string.log_water_profile_hint)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_water_profile_input")
                                )
                                OutlinedTextField(
                                    value = equipmentDetail,
                                    onValueChange = { equipmentDetail = it.take(120) },
                                    label = { Text(stringResource(R.string.log_equipment_detail_label)) },
                                    placeholder = { Text(stringResource(R.string.log_equipment_detail_hint)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_equipment_detail_input")
                                )
                                OutlinedTextField(
                                    value = tdsText,
                                    onValueChange = { tdsText = DialInEngine.sanitizeDecimalInput(it).take(6) },
                                    label = { Text(stringResource(R.string.log_tds_label)) },
                                    placeholder = { Text(stringResource(R.string.log_tds_hint)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_tds_input")
                                )
                            }
                        }
                    }
                }

                PhotoAttachmentRow(
                    label = stringResource(R.string.photo_grind_label),
                    photoId = grindPhotoId,
                    legacyPhotoData = grindPhotoData,
                    onPhotoChanged = { newId, newLegacy ->
                        grindPhotoId = newId
                        grindPhotoData = newLegacy
                    },
                    onError = onError,
                    testTag = "edit_grind_photo_button"
                )
                TastingNoteSelector(
                    selectedNotes = tastingNotes,
                    maxSelection = PerkUpFlavorCatalog.MAX_SELECTED_NOTES,
                    onToggle = { n ->
                        val next = if (n in tastingNotes) tastingNotes - n
                        else (tastingNotes + n).take(PerkUpFlavorCatalog.MAX_SELECTED_NOTES).toSet()
                        tastingNotesList = ArrayList(next)
                    }
                )
                StarRatingRow(rating = rating, onRatingChange = { rating = it })
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text(stringResource(R.string.log_notes_label)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clearTemp = !useTemp && log.waterTempC != null
                    val clearTds = parsedTds == null && log.tdsPercent != null
                    onSave(
                        doseG,
                        yieldG,
                        timeSeconds,
                        grindSetting,
                        if (useTemp) waterTempC else null,
                        clearTemp,
                        grindPhotoId,
                        grindPhotoData,
                        tastingNotes.toList(),
                        rating,
                        notes,
                        waterProfile.trim(),
                        equipmentDetail.trim(),
                        parsedTds,
                        clearTds
                    )
                }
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
