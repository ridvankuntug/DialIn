package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiUsageResult
import com.example.ai.StarterRecipeSuggestion
import com.example.data.DialInEngine
import com.example.data.model.BrewMethod
import com.example.ui.components.StatusPill
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaWarn
import kotlin.math.abs

@Composable
internal fun QuickLogTextParserCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    rawInput: String,
    onInputChange: (String) -> Unit,
    errorMessage: String?,
    isParsing: Boolean,
    onApply: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EspressoSurface,
        border = BorderStroke(1.dp, CopperLight.copy(alpha = if (expanded) 0.55f else 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 4.dp)
                    .testTag("ai_brew_text_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = CopperLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.ai_brew_text_toggle),
                        style = MaterialTheme.typography.labelLarge,
                        color = CopperLight
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = null,
                    tint = CopperLight
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rawInput,
                        onValueChange = { onInputChange(it.take(700)) },
                        placeholder = { Text(stringResource(R.string.ai_brew_text_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_brew_text_input")
                    )
                    errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = TerracottaWarn
                        )
                    }
                    Button(
                        onClick = onApply,
                        enabled = !isParsing && rawInput.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_brew_text_apply_button")
                    ) {
                        if (isParsing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.ai_brew_text_parsing))
                        } else {
                            Text(stringResource(R.string.ai_brew_text_apply))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuickLogStarterBanner(
    usage: AiUsageResult<StarterRecipeSuggestion>,
    grindUnitLabel: String,
    onApplyGrind: (Double) -> Unit
) {
    val s = usage.data
    val parsedGrind = remember(s.grindHint) {
        DialInEngine.extractSuggestedGrindSetting(s.grindHint)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CopperContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, CopperLight.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (s.grindHint.isNotBlank()) {
                Text(
                    text = stringResource(R.string.ai_starter_grind_hint, s.grindHint),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = CopperLight
                )
            }
            if (parsedGrind != null) {
                OutlinedButton(
                    onClick = { onApplyGrind(parsedGrind) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CopperLight.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_starter_apply_grind_button")
                ) {
                    Text(
                        text = stringResource(
                            R.string.ai_starter_apply_grind_fmt,
                            "${DialInEngine.formatNumber(parsedGrind)} $grindUnitLabel"
                        ),
                        color = CopperLight,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
            if (s.rationale.isNotBlank()) {
                Text(
                    text = s.rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = stringResource(
                    R.string.ai_coach_model_badge,
                    usage.displayModelLabel(stringResource(R.string.ai_fallback_used_suffix))
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun QuickLogRatioLockBar(
    method: BrewMethod,
    ratioLocked: Boolean,
    targetRatio: Double,
    onToggleLock: () -> Unit,
    onSelectPreset: (Double) -> Unit
) {
    val ratioPresets = remember(method) {
        if (method == BrewMethod.ESPRESSO) listOf(1.8, 2.0, 2.2, 2.5)
        else listOf(15.0, 16.0, 17.0)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = ratioLocked,
                onClick = onToggleLock,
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
                    .testTag("ratio_lock_chip")
            )

            ratioPresets.forEach { preset ->
                val isPresetSelected = ratioLocked && abs(targetRatio - preset) < 0.05
                FilterChip(
                    selected = isPresetSelected,
                    onClick = { onSelectPreset(preset) },
                    label = { Text("1:${DialInEngine.formatNumber(preset)}", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SageContainer,
                        selectedLabelColor = SageReady
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        if (!ratioLocked) {
            Text(
                text = stringResource(R.string.log_ratio_unlock_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
internal fun QuickLogOptionalDetailsCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    doseG: Double,
    yieldG: Double,
    waterProfile: String,
    onWaterProfileChange: (String) -> Unit,
    equipmentDetail: String,
    onEquipmentDetailChange: (String) -> Unit,
    tdsText: String,
    onTdsTextChange: (String) -> Unit
) {
    val parsedTds = DialInEngine.parseDecimalInput(tdsText)?.takeIf { it in 0.0..25.0 }
    val liveEy = DialInEngine.calculateExtractionYield(doseG, yieldG, parsedTds)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = EspressoSurface,
        border = BorderStroke(1.dp, EspressoBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggle)
                    .testTag("log_details_toggle"),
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
                        modifier = Modifier.size(18.dp)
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
                    Spacer(Modifier.width(6.dp))
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = CopperLight
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = waterProfile,
                        onValueChange = { onWaterProfileChange(it.take(120)) },
                        label = { Text(stringResource(R.string.log_water_profile_label)) },
                        placeholder = { Text(stringResource(R.string.log_water_profile_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("log_water_profile_input")
                    )
                    OutlinedTextField(
                        value = equipmentDetail,
                        onValueChange = { onEquipmentDetailChange(it.take(120)) },
                        label = { Text(stringResource(R.string.log_equipment_detail_label)) },
                        placeholder = { Text(stringResource(R.string.log_equipment_detail_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("log_equipment_detail_input")
                    )
                    OutlinedTextField(
                        value = tdsText,
                        onValueChange = { onTdsTextChange(DialInEngine.sanitizeDecimalInput(it).take(6)) },
                        label = { Text(stringResource(R.string.log_tds_label)) },
                        placeholder = { Text(stringResource(R.string.log_tds_hint)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("log_tds_input")
                    )
                }
            }
        }
    }
}
