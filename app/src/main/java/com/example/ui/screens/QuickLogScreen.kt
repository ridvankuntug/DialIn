package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.CoffeeMaker
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.AiUsageResult
import com.example.ai.ParsedBrewInput
import com.example.ai.StarterRecipeSuggestion
import com.example.data.DialInEngine
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.PerkUpFlavorCatalog
import com.example.ui.components.AiCoachPanel
import com.example.ui.components.DialInFeedbackCard
import com.example.ui.components.EmptyActionCard
import com.example.ui.components.NumericStepperCard
import com.example.ui.components.PhotoAttachmentRow
import com.example.ui.components.SmartPhotoThumbnail
import com.example.ui.components.StarRatingRow
import com.example.ui.components.StatusPill
import com.example.ui.components.TastingNoteReadOnlyPills
import com.example.ui.components.TastingNoteSelector
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberResting
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.AiCoachUiState
import com.example.ui.viewmodel.LastSavedFeedback
import com.example.ui.viewmodel.PreloadedBrewRecipe
import kotlin.math.max

@Composable
fun QuickLogScreen(
    activeStation: BrewStation?,
    beans: List<Bean>,
    selectedBeanId: String?,
    brewLogs: List<BrewLog>,
    isBusy: Boolean,
    lastSavedFeedback: LastSavedFeedback?,
    preloadedRecipe: PreloadedBrewRecipe? = null,
    onConsumePreloadedRecipe: () -> Unit = {},
    onSelectBean: (String) -> Unit,
    onGoToStations: () -> Unit,
    onGoToBeans: () -> Unit,
    onSaveBrew: (
        station: BrewStation,
        bean: Bean,
        doseG: Double,
        yieldG: Double,
        timeSeconds: Int,
        grindSetting: Double,
        waterTempC: Double?,
        grindPhotoId: String,
        grindPhotoData: String,
        tastingNotes: List<String>,
        rating: Int,
        notes: String
    ) -> Unit,
    onPinFeedbackSweetSpot: () -> Unit,
    onDismissFeedback: () -> Unit,
    isAiConfigured: Boolean = false,
    isParsingBrewText: Boolean = false,
    isSuggestingStarter: Boolean = false,
    coachState: AiCoachUiState = AiCoachUiState.Idle,
    onParseBrewText: (
        rawText: String,
        station: BrewStation,
        beans: List<Bean>,
        onResult: (AiUsageResult<ParsedBrewInput>) -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onSuggestStarterRecipe: (
        bean: Bean,
        station: BrewStation,
        onResult: (AiUsageResult<StarterRecipeSuggestion>) -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, _ -> },
    onAskAiCoach: (bean: Bean, station: BrewStation) -> Unit = { _, _ -> },
    onClearCoach: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current

    if (activeStation == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyActionCard(
                icon = Icons.Rounded.CoffeeMaker,
                title = stringResource(R.string.log_no_station_title),
                description = stringResource(R.string.log_no_station_desc),
                actionLabel = stringResource(R.string.log_go_stations),
                onAction = onGoToStations
            )
        }
        return
    }

    val method = activeStation.methodEnum()
    val grindUnit = activeStation.grindUnitEnum()

    // Show all household beans (user may brew filter beans on an espresso machine or vice versa),
    // prioritizing beans linked to this station/method and non-empty jars first.
    val orderedBeans = remember(beans, method, activeStation.id) {
        beans.sortedWith(
            compareByDescending<Bean> { it.stationId == activeStation.id }
                .thenByDescending { it.methodEnum() == method }
                .thenBy { it.isEmpty() }
                .thenBy { it.name.lowercase() }
        )
    }
    val selectedBean = orderedBeans.firstOrNull { it.id == selectedBeanId }
        ?: orderedBeans.firstOrNull { !it.isEmpty() }
        ?: orderedBeans.firstOrNull()

    LaunchedEffect(selectedBean?.id) {
        if (selectedBean != null && selectedBean.id != selectedBeanId) {
            onSelectBean(selectedBean.id)
        }
    }

    if (selectedBean == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyActionCard(
                icon = Icons.Rounded.Inventory2,
                title = stringResource(R.string.log_no_bean_title),
                description = stringResource(R.string.log_no_bean_desc),
                actionLabel = stringResource(R.string.log_go_beans),
                onAction = onGoToBeans
            )
        }
        return
    }

    val stationKey = activeStation.id
    val methodKey = method.name
    var doseG by rememberSaveable(methodKey) { mutableDoubleStateOf(if (method == BrewMethod.ESPRESSO) 18.0 else 15.0) }
    var yieldG by rememberSaveable(methodKey) { mutableDoubleStateOf(if (method == BrewMethod.ESPRESSO) 36.0 else 240.0) }
    var timeSeconds by rememberSaveable(methodKey) { mutableIntStateOf(if (method == BrewMethod.ESPRESSO) 28 else 180) }
    var ratioLocked by rememberSaveable(methodKey) { mutableStateOf(false) }
    var targetRatio by rememberSaveable(methodKey) { mutableDoubleStateOf(if (method == BrewMethod.ESPRESSO) 2.0 else 16.0) }
    var grindSetting by rememberSaveable(stationKey) {
        mutableDoubleStateOf(
            when (grindUnit.wireValue) {
                "micron" -> if (method == BrewMethod.ESPRESSO) 250.0 else 750.0
                else -> if (method == BrewMethod.ESPRESSO) 10.0 else 22.0
            }
        )
    }
    var useTemp by rememberSaveable(methodKey) { mutableStateOf(method == BrewMethod.FILTER) }
    var waterTempC by rememberSaveable(methodKey) { mutableDoubleStateOf(if (method == BrewMethod.ESPRESSO) 93.0 else 94.0) }
    var grindPhotoId by rememberSaveable { mutableStateOf("") }
    var grindPhotoData by rememberSaveable { mutableStateOf("") }
    var actualNotesList by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    val actualNotes = actualNotesList.toSet()
    var rating by rememberSaveable { mutableIntStateOf(4) }
    var notesText by rememberSaveable { mutableStateOf("") }
    var showTextParser by rememberSaveable { mutableStateOf(false) }
    var freeTextInput by rememberSaveable { mutableStateOf("") }
    var textParseError by rememberSaveable { mutableStateOf<String?>(null) }
    var starterSuggestionBanner by remember { mutableStateOf<AiUsageResult<StarterRecipeSuggestion>?>(null) }

    LaunchedEffect(preloadedRecipe?.nonce) {
        val recipe = preloadedRecipe ?: return@LaunchedEffect
        doseG = recipe.doseG
        yieldG = recipe.yieldG
        timeSeconds = recipe.timeSeconds
        grindSetting = recipe.grindSetting
        ratioLocked = false
        targetRatio = DialInEngine.calculateRatio(recipe.doseG, recipe.yieldG).let {
            if (it > 0.0) DialInEngine.roundTo2(it) else targetRatio
        }
        if (recipe.waterTempC != null) {
            useTemp = true
            waterTempC = recipe.waterTempC
        } else {
            useTemp = false
        }
        onConsumePreloadedRecipe()
        onShowMessage(context.getString(R.string.log_recipe_loaded))
    }

    val beanLogs = remember(brewLogs, selectedBean.id) {
        brewLogs.filter { it.beanId == selectedBean.id }
    }
    val lastBrewForBean = remember(beanLogs, activeStation.id) {
        beanLogs.firstOrNull { it.stationId == activeStation.id } ?: beanLogs.firstOrNull()
    }
    val sweetSpotForBean = remember(beanLogs) {
        beanLogs.firstOrNull { it.isPinnedSweetSpot }
    }

    val ratio = DialInEngine.calculateRatio(doseG, yieldG)
    val inIdealRatio = if (method == BrewMethod.ESPRESSO) {
        ratio in DialInEngine.ESPRESSO_MIN_RATIO..DialInEngine.ESPRESSO_MAX_RATIO
    } else {
        ratio in DialInEngine.FILTER_MIN_RATIO..DialInEngine.FILTER_MAX_RATIO
    }
    val inIdealTime = if (method == BrewMethod.ESPRESSO) {
        timeSeconds in DialInEngine.ESPRESSO_MIN_TIME..DialInEngine.ESPRESSO_MAX_TIME
    } else {
        timeSeconds in DialInEngine.FILTER_MIN_TIME..DialInEngine.FILTER_MAX_TIME
    }

    val restingStatus = remember(selectedBean) { DialInEngine.calculateRestingStatus(selectedBean) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Post-save local Dial-In recommendation card
        DialInFeedbackCard(
            feedback = lastSavedFeedback,
            onPinSweetSpot = onPinFeedbackSweetSpot,
            onDismiss = onDismissFeedback
        )

        if (isAiConfigured && (lastSavedFeedback != null || coachState !is AiCoachUiState.Idle || beanLogs.isNotEmpty())) {
            AiCoachPanel(
                isAiConfigured = isAiConfigured,
                coachState = coachState,
                onAskCoach = { onAskAiCoach(selectedBean, activeStation) },
                onDismiss = onClearCoach,
                buttonTestTag = "quick_log_ai_coach_button"
            )
        }

        // Multi-maintenance warning if any station threshold is reached
        if (activeStation.needsMaintenance()) {
            val dueParts = buildList {
                if (activeStation.needsGroupClean()) {
                    add(stringResource(R.string.maint_type_group_short, activeStation.shotCount, activeStation.maintenanceThreshold))
                }
                if (activeStation.needsDescaling()) {
                    add(stringResource(R.string.maint_type_descaling_short, activeStation.descalingCount, activeStation.descalingThreshold))
                }
                if (activeStation.needsGrinderClean()) {
                    add(stringResource(R.string.maint_type_grinder_short, activeStation.grinderCleanCount, activeStation.grinderCleanThreshold))
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TerracottaContainer,
                border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = TerracottaWarn,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.maint_due_banner, dueParts.joinToString(" · ")),
                        style = MaterialTheme.typography.labelLarge,
                        color = TerracottaWarn
                    )
                }
            }
        }

        // Bean Selector Dropdown (scales cleanly for large bean collections; allows any bean on any station)
        var beanMenuExpanded by remember { mutableStateOf(false) }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.log_bean_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { beanMenuExpanded = true },
                    shape = RoundedCornerShape(16.dp),
                    color = EspressoSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .testTag("log_bean_dropdown")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (selectedBean.hasAnyPhoto()) {
                            SmartPhotoThumbnail(
                                photoId = selectedBean.photoId,
                                legacyPhotoData = selectedBean.photoData,
                                contentDescription = selectedBean.name,
                                size = 38.dp,
                                cornerRadius = 10.dp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(CopperContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Coffee,
                                    contentDescription = null,
                                    tint = CopperLight,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedBean.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${selectedBean.roaster} · ${stringResource(selectedBean.methodEnum().labelRes)} · ${DialInEngine.formatNumber(selectedBean.remainingWeightG)} g",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedBean.isEmpty()) TerracottaWarn else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = stringResource(R.string.log_bean_select_cd),
                            tint = CopperLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = beanMenuExpanded,
                    onDismissRequest = { beanMenuExpanded = false },
                    containerColor = EspressoSurface,
                    modifier = Modifier.widthIn(min = 260.dp, max = 380.dp)
                ) {
                    orderedBeans.forEach { bean ->
                        val isSelected = bean.id == selectedBean.id
                        DropdownMenuItem(
                            modifier = Modifier.testTag("log_bean_option_${bean.id}"),
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bean.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) CopperLight else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${bean.roaster} · ${stringResource(bean.methodEnum().labelRes)} · ${DialInEngine.formatNumber(bean.remainingWeightG)} g",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (bean.isEmpty()) TerracottaWarn else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
                            },
                            onClick = {
                                onSelectBean(bean.id)
                                beanMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        if (isAiConfigured) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EspressoSurface,
                border = BorderStroke(1.dp, CopperLight.copy(alpha = if (showTextParser) 0.55f else 0.35f)),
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
                            .clickable {
                                showTextParser = !showTextParser
                                textParseError = null
                            }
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

                    AnimatedVisibility(visible = showTextParser) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = freeTextInput,
                                onValueChange = { freeTextInput = it.take(700) },
                                placeholder = { Text(stringResource(R.string.ai_brew_text_hint)) },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_brew_text_input")
                            )
                            textParseError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TerracottaWarn
                                )
                            }
                            Button(
                                onClick = {
                                    textParseError = null
                                    onParseBrewText(
                                        freeTextInput,
                                        activeStation,
                                        orderedBeans,
                                        { usage ->
                                            val p = usage.data
                                            p.beanId?.let { onSelectBean(it) }
                                            p.doseG?.let { doseG = it }
                                            p.yieldG?.let { yieldG = it }
                                            p.timeSeconds?.let { timeSeconds = it }
                                            p.grindSetting?.let { grindSetting = it }
                                            p.waterTempC?.let {
                                                useTemp = true
                                                waterTempC = it
                                            }
                                            if (p.tastingNotes.isNotEmpty()) {
                                                actualNotesList = ArrayList(
                                                    p.tastingNotes
                                                        .take(PerkUpFlavorCatalog.MAX_SELECTED_NOTES)
                                                        .distinct()
                                                )
                                            }
                                            p.rating?.let { rating = it }
                                            p.notes?.let { notesText = it }
                                            ratioLocked = false
                                            showTextParser = false
                                            freeTextInput = ""
                                            onShowMessage(
                                                context.getString(
                                                    R.string.ai_brew_text_filled,
                                                    p.filledFieldsCount(),
                                                    usage.displayModelLabel(
                                                        context.getString(R.string.ai_fallback_used_suffix)
                                                    )
                                                )
                                            )
                                        },
                                        { err -> textParseError = err }
                                    )
                                },
                                enabled = !isParsingBrewText && freeTextInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_brew_text_apply_button")
                            ) {
                                if (isParsingBrewText) {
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

        // Quick Fill Actions: Sweet Spot, Duplicate Last Brew & AI Starter Recipe
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (sweetSpotForBean != null) {
                OutlinedButton(
                    onClick = {
                        doseG = sweetSpotForBean.doseG
                        yieldG = sweetSpotForBean.yieldG
                        timeSeconds = sweetSpotForBean.timeSeconds
                        grindSetting = sweetSpotForBean.grindSetting
                        if (sweetSpotForBean.waterTempC != null) {
                            useTemp = true
                            waterTempC = sweetSpotForBean.waterTempC
                        }
                        onShowMessage(context.getString(R.string.log_copied_sweet_spot))
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldSweetSpot.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("start_sweet_spot_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = GoldSweetSpot,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.log_start_sweet_spot),
                        color = GoldSweetSpot,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    val prev = lastBrewForBean
                    if (prev == null) {
                        onShowMessage(context.getString(R.string.log_no_previous_brew))
                    } else {
                        doseG = prev.doseG
                        yieldG = prev.yieldG
                        timeSeconds = prev.timeSeconds
                        grindSetting = prev.grindSetting
                        if (prev.waterTempC != null) {
                            useTemp = true
                            waterTempC = prev.waterTempC
                        }
                        onShowMessage(context.getString(R.string.log_copied_last))
                    }
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, EspressoBorder),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("copy_last_brew_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = CopperLight,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.log_copy_last),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isAiConfigured) {
            OutlinedButton(
                onClick = {
                    starterSuggestionBanner = null
                    onSuggestStarterRecipe(
                        selectedBean,
                        activeStation,
                        { usage ->
                            val s = usage.data
                            doseG = s.doseG
                            yieldG = s.yieldG
                            timeSeconds = s.timeSeconds
                            s.waterTempC?.let {
                                useTemp = true
                                waterTempC = it
                            }
                            ratioLocked = false
                            starterSuggestionBanner = usage
                            onShowMessage(
                                context.getString(
                                    R.string.ai_starter_applied,
                                    usage.displayModelLabel(
                                        context.getString(R.string.ai_fallback_used_suffix)
                                    )
                                )
                            )
                        },
                        onShowMessage
                    )
                },
                enabled = !isSuggestingStarter,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CopperLight.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ai_starter_recipe_button")
            ) {
                if (isSuggestingStarter) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CopperLight
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.ai_starter_loading), color = CopperLight)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = CopperLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.ai_starter_button), color = CopperLight)
                }
            }

            starterSuggestionBanner?.let { usage ->
                val s = usage.data
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CopperContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, CopperLight.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (s.grindHint.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.ai_starter_grind_hint, s.grindHint),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = CopperLight
                            )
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
        }

        // High-Contrast Ratio & Target Telemetry Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = EspressoSurface,
            border = BorderStroke(1.dp, if (inIdealRatio && inIdealTime) SageReady.copy(alpha = 0.5f) else EspressoBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.log_ratio_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = DialInEngine.formatRatio(ratio),
                        style = DialInMonoStyle.copy(fontSize = 32.sp, lineHeight = 36.sp),
                        color = if (inIdealRatio) SageReady else CopperLight
                    )
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = if (restingStatus.isResting)
                            stringResource(R.string.beans_status_resting, restingStatus.daysLeft)
                        else stringResource(R.string.beans_status_ready),
                        containerColor = if (restingStatus.isResting) AmberContainer else SageContainer,
                        contentColor = if (restingStatus.isResting) AmberResting else SageReady
                    )
                    Text(
                        text = if (method == BrewMethod.ESPRESSO)
                            stringResource(R.string.log_target_espresso)
                        else stringResource(R.string.log_target_filter),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (selectedBean.isEmpty()) {
            Text(
                text = stringResource(R.string.log_zero_stock_warning),
                style = MaterialTheme.typography.labelMedium,
                color = AmberResting,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Target Ratio Lock Bar (bidirectional: editing dose or yield updates the other to keep target ratio)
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
                        .testTag("ratio_lock_chip")
                )

                ratioPresets.forEach { preset ->
                    val isPresetSelected = ratioLocked && kotlin.math.abs(targetRatio - preset) < 0.05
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
            if (!ratioLocked) {
                Text(
                    text = stringResource(R.string.log_ratio_unlock_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // Tactile One-Handed Steppers with Direct 2-Decimal Manual Input
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NumericStepperCard(
                label = stringResource(R.string.log_dose_label),
                value = doseG,
                unitSuffix = "g",
                minValue = 0.5,
                maxValue = 200.0,
                onValueChange = { nextDose ->
                    doseG = nextDose
                    if (ratioLocked) {
                        yieldG = DialInEngine.calculateLockedYield(nextDose, targetRatio)
                    }
                },
                onDecrement = {
                    val nextDose = DialInEngine.roundTo2(max(0.5, doseG - 0.5))
                    doseG = nextDose
                    if (ratioLocked) {
                        yieldG = DialInEngine.calculateLockedYield(nextDose, targetRatio)
                    }
                },
                onIncrement = {
                    val nextDose = DialInEngine.roundTo2((doseG + 0.5).coerceAtMost(200.0))
                    doseG = nextDose
                    if (ratioLocked) {
                        yieldG = DialInEngine.calculateLockedYield(nextDose, targetRatio)
                    }
                },
                tagPrefix = "dose",
                modifier = Modifier.weight(1f)
            )
            NumericStepperCard(
                label = stringResource(R.string.log_yield_label),
                value = yieldG,
                unitSuffix = "g",
                minValue = 1.0,
                maxValue = 3000.0,
                onValueChange = { nextYield ->
                    yieldG = nextYield
                    if (ratioLocked) {
                        doseG = DialInEngine.calculateLockedDose(nextYield, targetRatio, doseG)
                    }
                },
                onDecrement = {
                    val step = if (method == BrewMethod.ESPRESSO) 1.0 else 10.0
                    val nextYield = DialInEngine.roundTo2(max(1.0, yieldG - step))
                    yieldG = nextYield
                    if (ratioLocked) {
                        doseG = DialInEngine.calculateLockedDose(nextYield, targetRatio, doseG)
                    }
                },
                onIncrement = {
                    val step = if (method == BrewMethod.ESPRESSO) 1.0 else 10.0
                    val nextYield = DialInEngine.roundTo2((yieldG + step).coerceAtMost(3000.0))
                    yieldG = nextYield
                    if (ratioLocked) {
                        doseG = DialInEngine.calculateLockedDose(nextYield, targetRatio, doseG)
                    }
                },
                tagPrefix = "yield",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NumericStepperCard(
                label = stringResource(R.string.log_time_label),
                value = timeSeconds.toDouble(),
                unitSuffix = "sn",
                minValue = 1.0,
                maxValue = 1200.0,
                allowDecimals = false,
                helperBadge = if (method == BrewMethod.FILTER && timeSeconds >= 120)
                    DialInEngine.formatDuration(timeSeconds) else null,
                accentColor = if (inIdealTime) SageReady else CopperLight,
                onValueChange = { timeSeconds = it.toInt().coerceIn(1, 1200) },
                onDecrement = {
                    val step = if (method == BrewMethod.ESPRESSO) 1 else 5
                    timeSeconds = max(1, timeSeconds - step)
                },
                onIncrement = {
                    val step = if (method == BrewMethod.ESPRESSO) 1 else 5
                    timeSeconds = (timeSeconds + step).coerceAtMost(1200)
                },
                tagPrefix = "time",
                modifier = Modifier.weight(1f)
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
                tagPrefix = "grind",
                modifier = Modifier.weight(1f)
            )
        }

        // Optional Water Temperature (prominent in FILTER, toggleable in ESPRESSO)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FilterChip(
                selected = useTemp,
                onClick = { useTemp = !useTemp },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Thermostat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = { Text(stringResource(R.string.log_temp_label)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CopperContainer,
                    selectedLabelColor = CopperLight,
                    selectedLeadingIconColor = CopperLight
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            )
            if (useTemp) {
                Text(
                    text = "${DialInEngine.formatNumber(waterTempC)} °C",
                    style = DialInMonoStyle.copy(fontSize = 18.sp),
                    color = CopperLight
                )
            }
        }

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
                tagPrefix = "temp",
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Optional Grind Setting Photo (Camera or Zero-Permission Photo Picker)
        PhotoAttachmentRow(
            label = stringResource(R.string.photo_grind_label),
            photoId = grindPhotoId,
            legacyPhotoData = grindPhotoData,
            onPhotoChanged = { newId, newLegacy ->
                grindPhotoId = newId
                grindPhotoData = newLegacy
            },
            onError = onShowMessage,
            testTag = "log_grind_photo_button"
        )

        // Two-Layer Tasting Profile Comparison
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = EspressoSurface,
            border = BorderStroke(1.dp, EspressoBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.log_expected_notes),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TastingNoteReadOnlyPills(notes = selectedBean.expectedTastingNotes)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(EspressoBorder)
                )

                Text(
                    text = stringResource(R.string.log_actual_notes),
                    style = MaterialTheme.typography.labelLarge,
                    color = CopperLight
                )
                TastingNoteSelector(
                    selectedNotes = actualNotes,
                    expectedReference = selectedBean.expectedTastingNotes.toSet(),
                    maxSelection = PerkUpFlavorCatalog.MAX_SELECTED_NOTES,
                    onToggle = { note ->
                        val next = if (note in actualNotes) actualNotes - note
                        else (actualNotes + note).take(PerkUpFlavorCatalog.MAX_SELECTED_NOTES).toSet()
                        actualNotesList = ArrayList(next)
                    }
                )
            }
        }

        // Rating & Notes
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = EspressoSurface,
            border = BorderStroke(1.dp, EspressoBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.log_rating_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StarRatingRow(rating = rating, onRatingChange = { rating = it })
                }
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it.take(500) },
                    label = { Text(stringResource(R.string.log_notes_label)) },
                    placeholder = { Text(stringResource(R.string.log_notes_hint)) },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("log_notes_input")
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Primary Save Action
        Button(
            onClick = {
                onSaveBrew(
                    activeStation,
                    selectedBean,
                    doseG,
                    yieldG,
                    timeSeconds,
                    grindSetting,
                    if (useTemp) waterTempC else null,
                    grindPhotoId,
                    grindPhotoData,
                    actualNotes.toList(),
                    rating,
                    notesText
                )
                actualNotesList = ArrayList()
                rating = 4
                notesText = ""
                grindPhotoId = ""
                grindPhotoData = ""
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag("save_brew_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.loading_saving),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.log_save_button),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
