package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.BrewMethod
import com.example.data.model.GrindUnit
import com.example.data.model.PerkUpFlavorCatalog
import com.example.ui.components.TastingNoteSelector
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoObsidian
import com.example.ui.theme.EspressoSurface

@Composable
fun SetupWizardScreen(
    step: Int,
    createdMethod: BrewMethod,
    isBusy: Boolean,
    onCreateFirstStation: (
        name: String,
        method: BrewMethod,
        machineName: String,
        grinderName: String,
        grindUnit: GrindUnit,
        threshold: Int
    ) -> Unit,
    onCreateFirstBean: (
        name: String,
        roaster: String,
        method: BrewMethod,
        roastDate: String,
        weightG: Double,
        degassingDays: Int,
        expectedNotes: List<String>,
        region: String,
        variety: String,
        process: String,
        altitude: String
    ) -> Unit,
    onSkip: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoObsidian)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.wizard_step_label, step),
                    style = MaterialTheme.typography.labelLarge,
                    color = CopperLight
                )
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.testTag("wizard_skip_button")
                ) {
                    Text(
                        text = stringResource(R.string.wizard_skip),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LinearProgressIndicator(
                progress = { if (step == 1) 0.5f else 1f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = EspressoSurface
            )

            Spacer(modifier = Modifier.height(20.dp))

            AnimatedContent(
                targetState = step,
                label = "wizard_step_content",
                modifier = Modifier.weight(1f)
            ) { currentStep ->
                if (currentStep == 1) {
                    WizardStationStep(
                        isBusy = isBusy,
                        onSubmit = onCreateFirstStation
                    )
                } else {
                    WizardBeanStep(
                        defaultMethod = createdMethod,
                        isBusy = isBusy,
                        onSubmit = onCreateFirstBean
                    )
                }
            }
        }
    }
}

@Composable
private fun WizardStationStep(
    isBusy: Boolean,
    onSubmit: (String, BrewMethod, String, String, GrindUnit, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(BrewMethod.ESPRESSO) }
    var machineName by remember { mutableStateOf("") }
    var grinderName by remember { mutableStateOf("") }
    var grindUnit by remember { mutableStateOf(GrindUnit.CLICK) }
    var thresholdText by remember { mutableStateOf("50") }
    var thresholdEdited by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.wizard_station_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.wizard_station_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EspressoSurface,
            border = BorderStroke(1.dp, EspressoBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.stations_form_name)) },
                    placeholder = { Text(stringResource(R.string.stations_form_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_station_name")
                )

                Text(
                    text = stringResource(R.string.stations_form_method),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrewMethod.entries.forEach { item ->
                        FilterChip(
                            selected = method == item,
                            onClick = {
                                method = item
                                if (!thresholdEdited) {
                                    thresholdText = if (item == BrewMethod.FILTER) "0" else "50"
                                }
                            },
                            label = { Text(stringResource(item.labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = machineName,
                    onValueChange = { machineName = it.take(80) },
                    label = { Text(stringResource(R.string.stations_form_machine)) },
                    placeholder = { Text(stringResource(R.string.stations_form_machine_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_station_machine")
                )

                OutlinedTextField(
                    value = grinderName,
                    onValueChange = { grinderName = it.take(80) },
                    label = { Text(stringResource(R.string.stations_form_grinder)) },
                    placeholder = { Text(stringResource(R.string.stations_form_grinder_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_station_grinder")
                )

                Text(
                    text = stringResource(R.string.stations_form_unit),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GrindUnit.entries.forEach { unit ->
                        FilterChip(
                            selected = grindUnit == unit,
                            onClick = { grindUnit = unit },
                            label = { Text(stringResource(unit.labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = {
                        thresholdEdited = true
                        thresholdText = it.filter(Char::isDigit).take(4)
                    },
                    label = { Text(stringResource(R.string.stations_form_threshold)) },
                    supportingText = { Text(stringResource(R.string.stations_form_threshold_hint_zero)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = {
                val defaultThreshold = if (method == BrewMethod.FILTER) 0 else 50
                onSubmit(
                    name,
                    method,
                    machineName,
                    grinderName,
                    grindUnit,
                    thresholdText.toIntOrNull()?.coerceIn(0, 1000) ?: defaultThreshold
                )
            },
            enabled = !isBusy && name.isNotBlank() && machineName.isNotBlank() && grinderName.isNotBlank(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("wizard_next_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.loading_saving),
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Text(
                    text = stringResource(R.string.wizard_next),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WizardBeanStep(
    defaultMethod: BrewMethod,
    isBusy: Boolean,
    onSubmit: (String, String, BrewMethod, String, Double, Int, List<String>, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var roaster by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var variety by remember { mutableStateOf("") }
    var process by remember { mutableStateOf("") }
    var altitude by remember { mutableStateOf("") }
    var roastDate by remember { mutableStateOf(DialInEngine.todayIso()) }
    var weightText by remember { mutableStateOf("250") }
    var degassingText by remember { mutableStateOf("4") }
    var expectedNotes by remember { mutableStateOf(setOf<String>()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.wizard_bean_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.wizard_bean_subtitle, stringResource(defaultMethod.labelRes)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EspressoSurface,
            border = BorderStroke(1.dp, EspressoBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text(stringResource(R.string.beans_form_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_bean_name")
                )
                OutlinedTextField(
                    value = roaster,
                    onValueChange = { roaster = it.take(80) },
                    label = { Text(stringResource(R.string.beans_form_roaster)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_bean_roaster")
                )

                Text(
                    text = stringResource(R.string.beans_origin_section_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = CopperLight
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = region,
                        onValueChange = { region = it.take(80) },
                        label = { Text(stringResource(R.string.beans_form_region)) },
                        placeholder = { Text(stringResource(R.string.beans_form_region_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = variety,
                        onValueChange = { variety = it.take(80) },
                        label = { Text(stringResource(R.string.beans_form_variety)) },
                        placeholder = { Text(stringResource(R.string.beans_form_variety_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = process,
                        onValueChange = { process = it.take(80) },
                        label = { Text(stringResource(R.string.beans_form_process)) },
                        placeholder = { Text(stringResource(R.string.beans_form_process_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = altitude,
                        onValueChange = { altitude = it.take(40) },
                        label = { Text(stringResource(R.string.beans_form_altitude)) },
                        placeholder = { Text(stringResource(R.string.beans_form_altitude_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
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

                OutlinedTextField(
                    value = roastDate,
                    onValueChange = { roastDate = it.take(10) },
                    label = { Text(stringResource(R.string.beans_form_roast_date)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = DialInEngine.sanitizeDecimalInput(it).take(8) },
                        label = { Text(stringResource(R.string.beans_form_weight)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = degassingText,
                        onValueChange = { degassingText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.beans_form_degassing)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = stringResource(R.string.beans_form_expected_notes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TastingNoteSelector(
                    selectedNotes = expectedNotes,
                    maxSelection = PerkUpFlavorCatalog.MAX_SELECTED_NOTES,
                    onToggle = { note ->
                        expectedNotes = if (note in expectedNotes) expectedNotes - note
                        else (expectedNotes + note).take(PerkUpFlavorCatalog.MAX_SELECTED_NOTES).toSet()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = {
                onSubmit(
                    name,
                    roaster,
                    defaultMethod,
                    roastDate,
                    DialInEngine.parseDecimalInput(weightText) ?: 250.0,
                    degassingText.toIntOrNull() ?: 4,
                    expectedNotes.toList(),
                    region,
                    variety,
                    process,
                    altitude
                )
            },
            enabled = !isBusy && name.isNotBlank() && roaster.isNotBlank(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("wizard_finish_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.loading_saving),
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Text(
                    text = stringResource(R.string.wizard_finish),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
