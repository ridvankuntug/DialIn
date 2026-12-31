package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiUsageResult
import com.example.ai.ParsedBrewInput
import com.example.ai.StarterRecipeSuggestion
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.HouseholdMember
import com.example.data.model.UiState
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoSurface
import com.example.ui.viewmodel.AiCoachUiState
import com.example.ui.viewmodel.BrewSubTab
import com.example.ui.viewmodel.LastSavedFeedback
import com.example.ui.viewmodel.PreloadedBrewRecipe

@Composable
fun BrewHubScreen(
    subTab: BrewSubTab,
    onSelectSubTab: (BrewSubTab) -> Unit,
    currentUserId: String,
    activeStation: BrewStation?,
    beans: List<Bean>,
    stations: List<BrewStation>,
    members: List<HouseholdMember>,
    selectedBeanId: String?,
    logsState: UiState<List<BrewLog>>,
    brewLogs: List<BrewLog>,
    isBusy: Boolean,
    lastSavedFeedback: LastSavedFeedback?,
    preloadedRecipe: PreloadedBrewRecipe?,
    onConsumePreloadedRecipe: () -> Unit,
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
        notes: String,
        waterProfile: String,
        equipmentDetail: String,
        tdsPercent: Double?
    ) -> Unit,
    onPinFeedbackSweetSpot: () -> Unit,
    onDismissFeedback: () -> Unit,
    onToggleSweetSpot: (beanId: String, logId: String, pin: Boolean) -> Unit,
    onUseRecipe: (BrewLog) -> Unit,
    onUpdateLog: (
        log: BrewLog,
        method: BrewMethod,
        doseG: Double,
        yieldG: Double,
        timeSeconds: Int,
        grindSetting: Double,
        waterTempC: Double?,
        clearWaterTemp: Boolean,
        grindPhotoId: String?,
        grindPhotoData: String?,
        tastingNotes: List<String>,
        rating: Int,
        notes: String,
        waterProfile: String,
        equipmentDetail: String,
        tdsPercent: Double?,
        clearTds: Boolean
    ) -> Unit,
    onDeleteLog: (log: BrewLog, restoreStock: Boolean) -> Unit,
    loadingLogsContent: @Composable () -> Unit,
    errorLogsContent: @Composable () -> Unit,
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
    onShareLog: (log: BrewLog, bean: Bean?, station: BrewStation?) -> Unit = { _, _, _ -> },
    onShowMessage: (String) -> Unit
) {
    if (subTab == BrewSubTab.HISTORY) {
        BackHandler { onSelectSubTab(BrewSubTab.NEW_BREW) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = EspressoSurface,
            border = BorderStroke(1.dp, EspressoBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BrewSubTabButton(
                    selected = subTab == BrewSubTab.NEW_BREW,
                    icon = Icons.Rounded.LocalCafe,
                    label = stringResource(R.string.brew_subtab_new),
                    onClick = { onSelectSubTab(BrewSubTab.NEW_BREW) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("brew_subtab_new")
                )
                BrewSubTabButton(
                    selected = subTab == BrewSubTab.HISTORY,
                    icon = Icons.Rounded.History,
                    label = if (brewLogs.isNotEmpty()) {
                        stringResource(R.string.brew_subtab_history_count, brewLogs.size)
                    } else {
                        stringResource(R.string.brew_subtab_history)
                    },
                    onClick = { onSelectSubTab(BrewSubTab.HISTORY) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("brew_subtab_history")
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (subTab) {
                BrewSubTab.NEW_BREW -> QuickLogScreen(
                    activeStation = activeStation,
                    beans = beans,
                    selectedBeanId = selectedBeanId,
                    brewLogs = brewLogs,
                    isBusy = isBusy,
                    lastSavedFeedback = lastSavedFeedback,
                    preloadedRecipe = preloadedRecipe,
                    onConsumePreloadedRecipe = onConsumePreloadedRecipe,
                    onSelectBean = onSelectBean,
                    onGoToStations = onGoToStations,
                    onGoToBeans = onGoToBeans,
                    onSaveBrew = onSaveBrew,
                    onPinFeedbackSweetSpot = onPinFeedbackSweetSpot,
                    onDismissFeedback = onDismissFeedback,
                    isAiConfigured = isAiConfigured,
                    isParsingBrewText = isParsingBrewText,
                    isSuggestingStarter = isSuggestingStarter,
                    coachState = coachState,
                    onParseBrewText = onParseBrewText,
                    onSuggestStarterRecipe = onSuggestStarterRecipe,
                    onAskAiCoach = onAskAiCoach,
                    onClearCoach = onClearCoach,
                    onShowMessage = onShowMessage
                )

                BrewSubTab.HISTORY -> when (logsState) {
                    is UiState.Loading -> loadingLogsContent()
                    is UiState.Error -> errorLogsContent()
                    is UiState.Success -> HistoryScreen(
                        currentUserId = currentUserId,
                        brewLogs = brewLogs,
                        beans = beans,
                        stations = stations,
                        members = members,
                        onToggleSweetSpot = onToggleSweetSpot,
                        onUseRecipe = onUseRecipe,
                        onUpdateLog = onUpdateLog,
                        onDeleteLog = onDeleteLog,
                        onShareLog = onShareLog,
                        onShowMessage = onShowMessage,
                        showHeader = false
                    )
                }
            }
        }
    }
}

@Composable
private fun BrewSubTabButton(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) CopperContainer else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, CopperLight.copy(alpha = 0.45f)) else null,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) CopperLight else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) CopperLight else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
