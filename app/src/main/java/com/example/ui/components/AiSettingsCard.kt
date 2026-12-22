package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiModelOption
import com.example.ai.AiProvider
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.ByokSettingsUiState

@Composable
fun AiSettingsCard(
    state: ByokSettingsUiState,
    onSelectProvider: (AiProvider) -> Unit,
    onFetchModels: (provider: AiProvider, apiKey: String, modelId: String, customBaseUrl: String, onPicked: (String) -> Unit) -> Unit,
    onSaveAndTest: (provider: AiProvider, apiKey: String, modelId: String, fallbackModelId: String, customBaseUrl: String) -> Unit,
    onClearProvider: (AiProvider) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeProvider = state.snapshot.activeProvider
    val savedConfig = state.snapshot.configsByProvider[activeProvider]
    val fetchedModels = state.modelsByProvider[activeProvider].orEmpty()

    var apiKeyInput by remember(activeProvider, savedConfig?.apiKey) {
        mutableStateOf(savedConfig?.apiKey.orEmpty())
    }
    var modelInput by remember(activeProvider, savedConfig?.modelId) {
        mutableStateOf(savedConfig?.modelId.orEmpty().ifBlank { activeProvider.defaultModel })
    }
    var fallbackModelInput by remember(activeProvider, savedConfig?.fallbackModelId) {
        mutableStateOf(savedConfig?.fallbackModelId.orEmpty())
    }
    var baseUrlInput by remember(activeProvider, savedConfig?.customBaseUrl) {
        mutableStateOf(savedConfig?.customBaseUrl.orEmpty().ifBlank { activeProvider.defaultBaseUrl })
    }
    var showKey by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var fallbackMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(activeProvider) {
        showKey = false
        modelMenuExpanded = false
        fallbackMenuExpanded = false
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = EspressoSurface),
        border = BorderStroke(
            1.dp,
            if (state.isConfigured) SageReady.copy(alpha = 0.45f) else EspressoBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_settings_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.ai_settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val activeLabel = state.activeModelLabel()
                StatusPill(
                    text = if (activeLabel != null) {
                        stringResource(R.string.ai_status_active, activeLabel)
                    } else {
                        stringResource(R.string.ai_status_off)
                    },
                    containerColor = if (activeLabel != null) SageContainer else EspressoElevated,
                    contentColor = if (activeLabel != null) SageReady else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = stringResource(R.string.ai_settings_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Provider selector chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ai_provider_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiProvider.entries.forEach { provider ->
                        val isSelected = activeProvider == provider
                        val hasKeyForProvider = state.snapshot.configsByProvider[provider]?.apiKey?.isNotBlank() == true
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectProvider(provider) },
                            leadingIcon = if (hasKeyForProvider) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = { Text(provider.displayName, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight,
                                selectedLeadingIconColor = CopperLight
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ai_provider_${provider.id}")
                        )
                    }
                }
            }

            // Optional custom Base URL
            AnimatedVisibility(visible = activeProvider.supportsCustomBaseUrl) {
                OutlinedTextField(
                    value = baseUrlInput,
                    onValueChange = { baseUrlInput = it.trim().take(200) },
                    label = { Text(stringResource(R.string.ai_custom_url_label)) },
                    placeholder = { Text(stringResource(R.string.ai_custom_url_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_custom_url_input")
                )
            }

            // Masked API key field
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it.take(300) },
                label = { Text(stringResource(R.string.ai_api_key_label)) },
                placeholder = { Text(stringResource(R.string.ai_api_key_hint)) },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = stringResource(
                                if (showKey) R.string.ai_key_hide_cd else R.string.ai_key_show_cd
                            )
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_api_key_input")
            )

            // Fetch Models button on its own row above the Model field
            val canFetchModels = !state.isFetchingModels && !state.isTestingConnection && apiKeyInput.isNotBlank()
            OutlinedButton(
                onClick = {
                    onFetchModels(activeProvider, apiKeyInput, modelInput, baseUrlInput) { picked ->
                        modelInput = picked
                        if (fallbackModelInput.equals(picked, ignoreCase = true)) {
                            fallbackModelInput = ""
                        }
                    }
                },
                enabled = canFetchModels,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (canFetchModels) CopperLight.copy(alpha = 0.5f) else EspressoBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ai_fetch_models_button")
            ) {
                if (state.isFetchingModels) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CopperLight
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ai_fetching_models),
                        color = CopperLight,
                        maxLines = 1
                    )
                } else {
                    val fetchContentColor = if (canFetchModels) {
                        CopperLight
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    }
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = fetchContentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ai_fetch_models_action),
                        color = fetchContentColor,
                        maxLines = 1
                    )
                }
            }

            // Full-width Model field + Dropdown
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = modelInput,
                    onValueChange = { modelInput = it.trim().take(120) },
                    label = { Text(stringResource(R.string.ai_model_label)) },
                    placeholder = { Text(stringResource(R.string.ai_model_hint)) },
                    singleLine = true,
                    trailingIcon = if (fetchedModels.isNotEmpty()) {
                        {
                            IconButton(onClick = { modelMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = stringResource(R.string.ai_model_label),
                                    tint = CopperLight
                                )
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_model_input")
                )

                DropdownMenu(
                    expanded = modelMenuExpanded && fetchedModels.isNotEmpty(),
                    onDismissRequest = { modelMenuExpanded = false },
                    containerColor = EspressoSurface,
                    modifier = Modifier.widthIn(min = 260.dp, max = 380.dp)
                ) {
                    fetchedModels.forEach { option ->
                        val isSelected = modelInput.equals(option.id, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                ModelOptionRow(
                                    option = option,
                                    isSelected = isSelected
                                )
                            },
                            onClick = {
                                modelInput = option.id
                                modelMenuExpanded = false
                            }
                        )
                    }
                }
            }

            if (fetchedModels.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EspressoElevated,
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { modelMenuExpanded = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.ai_models_fetched_count, fetchedModels.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = CopperLight
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = CopperLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            val fallbackCandidates = remember(fetchedModels, modelInput) {
                fetchedModels.filterNot { it.id.equals(modelInput.trim(), ignoreCase = true) }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = fallbackModelInput,
                    onValueChange = { fallbackModelInput = it.trim().take(120) },
                    label = { Text(stringResource(R.string.ai_fallback_model_label)) },
                    placeholder = { Text(stringResource(R.string.ai_fallback_model_hint)) },
                    singleLine = true,
                    trailingIcon = if (fallbackCandidates.isNotEmpty()) {
                        {
                            IconButton(onClick = { fallbackMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = stringResource(R.string.ai_fallback_model_label),
                                    tint = CopperLight
                                )
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_fallback_model_input")
                )

                DropdownMenu(
                    expanded = fallbackMenuExpanded && fallbackCandidates.isNotEmpty(),
                    onDismissRequest = { fallbackMenuExpanded = false },
                    containerColor = EspressoSurface,
                    modifier = Modifier.widthIn(min = 260.dp, max = 380.dp)
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.ai_fallback_model_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            fallbackModelInput = ""
                            fallbackMenuExpanded = false
                        }
                    )
                    fallbackCandidates.forEach { option ->
                        val isSelected = fallbackModelInput.equals(option.id, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                ModelOptionRow(
                                    option = option,
                                    isSelected = isSelected
                                )
                            },
                            onClick = {
                                fallbackModelInput = option.id
                                fallbackMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.ai_fallback_auto_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Action row: Save & Test + Clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        onSaveAndTest(activeProvider, apiKeyInput, modelInput, fallbackModelInput, baseUrlInput)
                    },
                    enabled = !state.isTestingConnection && !state.isFetchingModels && apiKeyInput.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_save_test_button")
                ) {
                    if (state.isTestingConnection) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.ai_testing_connection), maxLines = 1)
                    } else {
                        Text(stringResource(R.string.ai_save_test_action), maxLines = 1)
                    }
                }

                if (!savedConfig?.apiKey.isNullOrBlank() || apiKeyInput.isNotBlank()) {
                    TextButton(
                        onClick = {
                            apiKeyInput = ""
                            fallbackModelInput = ""
                            onClearProvider(activeProvider)
                        },
                        enabled = !state.isTestingConnection && !state.isFetchingModels,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ai_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = TerracottaWarn,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.ai_clear_action), color = TerracottaWarn)
                    }
                }
            }

            // Feedback message
            state.statusMessage?.let { okMsg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SageContainer,
                    border = BorderStroke(1.dp, SageReady.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = okMsg,
                        style = MaterialTheme.typography.labelMedium,
                        color = SageReady,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            state.errorMessage?.let { errMsg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TerracottaContainer,
                    border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.labelMedium,
                        color = TerracottaWarn,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(14.dp)
                )
                Text(
                    text = stringResource(R.string.ai_security_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ModelOptionRow(
    option: AiModelOption,
    isSelected: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.displayName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isSelected) CopperLight else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val metaParts = buildList {
                if (option.subtitle.isNotBlank()) add(option.subtitle)
                when (option.supportsVision) {
                    true -> add(stringResource(R.string.ai_vision_supported))
                    false -> add(stringResource(R.string.ai_text_only))
                    null -> Unit
                }
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = CopperLight,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
