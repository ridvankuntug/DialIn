package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.AiUsageResult
import com.example.ai.ScannedBeanLabel
import com.example.data.DialInEngine
import com.example.data.HouseholdStatsCalculator
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.ui.components.SmartPhotoThumbnail
import com.example.ui.components.StatusPill
import com.example.ui.components.TastingNoteReadOnlyPills
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberResting
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.AiCoachUiState

@Composable
fun BeansScreen(
    beans: List<Bean>,
    stations: List<BrewStation>,
    brewLogs: List<BrewLog>,
    activeStation: BrewStation?,
    onSaveBean: (
        existingId: String?,
        name: String,
        roaster: String,
        method: BrewMethod,
        stationId: String?,
        roastDate: String,
        initialWeightG: Double,
        degassingDays: Int,
        expectedNotes: List<String>,
        region: String,
        variety: String,
        process: String,
        altitude: String,
        photoId: String,
        photoData: String,
        remainingWeightG: Double?
    ) -> Unit,
    onRestockBean: (beanId: String, addedG: Double, newRoastDate: String) -> Unit,
    onDeleteBean: (beanId: String) -> Unit = {},
    onUnpinSweetSpot: (BrewLog) -> Unit,
    isAiConfigured: Boolean = false,
    isScanningLabel: Boolean = false,
    onScanBeanLabel: (
        photoId: String,
        photoData: String,
        onResult: (AiUsageResult<ScannedBeanLabel>) -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, _ -> },
    coachState: AiCoachUiState = AiCoachUiState.Idle,
    onAskAiCoach: (Bean, BrewStation?) -> Unit = { _, _ -> },
    onClearCoach: () -> Unit = {},
    onBrewBean: (Bean) -> Unit = {},
    onShareSweetSpot: (log: BrewLog, bean: Bean, station: BrewStation?) -> Unit = { _, _, _ -> },
    onShowMessage: (String) -> Unit = {}
) {
    var methodFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    var hideEmpty by rememberSaveable { mutableStateOf(false) }
    val methodFilter = methodFilterName?.let { name ->
        BrewMethod.entries.firstOrNull { it.name == name }
    }
    var editingBeanId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var restockingBeanId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailBeanId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingBeanId by rememberSaveable { mutableStateOf<String?>(null) }

    val editingBean = remember(editingBeanId, beans) {
        editingBeanId?.let { id -> beans.firstOrNull { it.id == id } }
    }
    val restockingBean = remember(restockingBeanId, beans) {
        restockingBeanId?.let { id -> beans.firstOrNull { it.id == id } }
    }
    val detailBean = remember(detailBeanId, beans) {
        detailBeanId?.let { id -> beans.firstOrNull { it.id == id } }
    }
    val deletingBean = remember(deletingBeanId, beans) {
        deletingBeanId?.let { id -> beans.firstOrNull { it.id == id } }
    }

    val emptyCountInFilter = remember(beans, methodFilter) {
        beans.count { (methodFilter == null || it.methodEnum() == methodFilter) && it.isEmpty() }
    }
    val sortedEspresso = remember(beans, hideEmpty) {
        beans.filter { it.methodEnum() == BrewMethod.ESPRESSO && (!hideEmpty || !it.isEmpty()) }
            .sortedWith(compareBy<Bean> { it.isEmpty() }.thenByDescending { it.remainingWeightG })
    }
    val sortedFilter = remember(beans, hideEmpty) {
        beans.filter { it.methodEnum() == BrewMethod.FILTER && (!hideEmpty || !it.isEmpty()) }
            .sortedWith(compareBy<Bean> { it.isEmpty() }.thenByDescending { it.remainingWeightG })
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
                    text = stringResource(R.string.beans_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_bean_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.beans_add))
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = methodFilter == null,
                    onClick = { methodFilterName = null },
                    label = { Text(stringResource(R.string.beans_filter_all), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CopperContainer,
                        selectedLabelColor = CopperLight
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                BrewMethod.entries.forEach { method ->
                    FilterChip(
                        selected = methodFilter == method,
                        onClick = { methodFilterName = method.name },
                        label = { Text(stringResource(method.labelRes), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CopperContainer,
                            selectedLabelColor = CopperLight
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                FilterChip(
                    selected = hideEmpty,
                    onClick = { hideEmpty = !hideEmpty },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.beans_hide_empty), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CopperContainer,
                        selectedLabelColor = CopperLight,
                        selectedLeadingIconColor = CopperLight
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("beans_hide_empty_chip")
                )
            }
            if (hideEmpty && emptyCountInFilter > 0) {
                Text(
                    text = stringResource(R.string.beans_hidden_empty_fmt, emptyCountInFilter),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }
        }

        if (beans.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = EspressoSurface,
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_beans_1797771596260),
                            contentDescription = stringResource(R.string.beans_empty_title),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                        )
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.beans_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.beans_empty_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else if (hideEmpty &&
            ((methodFilter == null && sortedEspresso.isEmpty() && sortedFilter.isEmpty()) ||
                (methodFilter == BrewMethod.ESPRESSO && sortedEspresso.isEmpty()) ||
                (methodFilter == BrewMethod.FILTER && sortedFilter.isEmpty()))
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EspressoSurface,
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.beans_all_empty_hidden),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            if (methodFilter == null || methodFilter == BrewMethod.ESPRESSO) {
                if (sortedEspresso.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.beans_section_espresso),
                            style = MaterialTheme.typography.titleSmall,
                            color = CopperLight,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(sortedEspresso, key = { it.id }) { bean ->
                        val estDays = remember(bean, brewLogs) {
                            HouseholdStatsCalculator.estimateDaysLeftForBean(bean, brewLogs)
                        }
                        BeanCard(
                            bean = bean,
                            stationName = stations.firstOrNull { it.id == bean.stationId }?.name,
                            hasSweetSpot = brewLogs.any { it.beanId == bean.id && it.isPinnedSweetSpot },
                            estimatedDaysLeft = estDays,
                            onOpenDetail = { detailBeanId = bean.id },
                            onRestock = { restockingBeanId = bean.id }
                        )
                    }
                }
            }

            if (methodFilter == null || methodFilter == BrewMethod.FILTER) {
                if (sortedFilter.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.beans_section_filter),
                            style = MaterialTheme.typography.titleSmall,
                            color = CopperLight,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(sortedFilter, key = { it.id }) { bean ->
                        val estDays = remember(bean, brewLogs) {
                            HouseholdStatsCalculator.estimateDaysLeftForBean(bean, brewLogs)
                        }
                        BeanCard(
                            bean = bean,
                            stationName = stations.firstOrNull { it.id == bean.stationId }?.name,
                            hasSweetSpot = brewLogs.any { it.beanId == bean.id && it.isPinnedSweetSpot },
                            estimatedDaysLeft = estDays,
                            onOpenDetail = { detailBeanId = bean.id },
                            onRestock = { restockingBeanId = bean.id }
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.beans_never_deleted_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
    }

    // Detail Sheet
    detailBean?.let { selected ->
        val fresh = beans.firstOrNull { it.id == selected.id } ?: selected
        BeanDetailSheet(
            bean = fresh,
            logs = brewLogs,
            stations = stations,
            activeStation = activeStation,
            isAiConfigured = isAiConfigured,
            coachState = coachState,
            onAskAiCoach = { st -> onAskAiCoach(fresh, st) },
            onClearCoach = onClearCoach,
            onDismiss = {
                onClearCoach()
                detailBeanId = null
            },
            onBrew = {
                onClearCoach()
                detailBeanId = null
                onBrewBean(fresh)
            },
            onRestock = { restockingBeanId = fresh.id },
            onEdit = { editingBeanId = fresh.id },
            onDelete = { deletingBeanId = fresh.id },
            onUnpinSweetSpot = onUnpinSweetSpot,
            onShareSweetSpot = onShareSweetSpot
        )
    }

    // Create / Edit Dialog
    if (showCreateDialog || editingBean != null) {
        BeanFormDialog(
            existing = editingBean,
            stations = stations,
            defaultMethod = activeStation?.methodEnum() ?: BrewMethod.ESPRESSO,
            defaultStationId = activeStation?.id,
            isAiConfigured = isAiConfigured,
            isScanningLabel = isScanningLabel,
            onScanBeanLabel = onScanBeanLabel,
            onDismiss = {
                showCreateDialog = false
                editingBeanId = null
            },
            onError = onShowMessage,
            onSave = { name, roaster, method, stationId, roastDate, weight, degassing, notes, region, variety, process, altitude, photoId, photoData, remainingG ->
                onSaveBean(
                    editingBean?.id,
                    name,
                    roaster,
                    method,
                    stationId,
                    roastDate,
                    weight,
                    degassing,
                    notes,
                    region,
                    variety,
                    process,
                    altitude,
                    photoId,
                    photoData,
                    remainingG
                )
                showCreateDialog = false
                editingBeanId = null
            }
        )
    }

    // Restock Dialog
    restockingBean?.let { bean ->
        RestockBeanDialog(
            bean = bean,
            onDismiss = { restockingBeanId = null },
            onConfirm = { addedG, newDate ->
                onRestockBean(bean.id, addedG, newDate)
                restockingBeanId = null
            }
        )
    }

    // Delete Confirmation Dialog
    deletingBean?.let { bean ->
        val linkedLogCount = remember(brewLogs, bean.id) {
            brewLogs.count { it.beanId == bean.id }
        }
        AlertDialog(
            onDismissRequest = { deletingBeanId = null },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.beans_delete_title)) },
            text = {
                Text(
                    if (linkedLogCount > 0) {
                        stringResource(R.string.beans_delete_message_with_logs, bean.name, linkedLogCount)
                    } else {
                        stringResource(R.string.beans_delete_message, bean.name)
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBean(bean.id)
                        if (detailBeanId == bean.id) {
                            onClearCoach()
                            detailBeanId = null
                        }
                        if (editingBeanId == bean.id) editingBeanId = null
                        if (restockingBeanId == bean.id) restockingBeanId = null
                        deletingBeanId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TerracottaWarn),
                    modifier = Modifier.testTag("confirm_delete_bean_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBeanId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun BeanCard(
    bean: Bean,
    stationName: String?,
    hasSweetSpot: Boolean,
    estimatedDaysLeft: Int?,
    onOpenDetail: () -> Unit,
    onRestock: () -> Unit
) {
    val resting = remember(bean) { DialInEngine.calculateRestingStatus(bean) }
    val progress = if (bean.initialWeightG > 0.0) {
        (bean.remainingWeightG / bean.initialWeightG).toFloat().coerceIn(0f, 1f)
    } else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (bean.isEmpty()) 0.62f else 1f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenDetail)
            .testTag("bean_card_${bean.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = EspressoSurface),
        border = BorderStroke(1.dp, if (hasSweetSpot) GoldSweetSpot.copy(alpha = 0.45f) else EspressoBorder)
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
                    if (bean.hasAnyPhoto()) {
                        SmartPhotoThumbnail(
                            photoId = bean.photoId,
                            legacyPhotoData = bean.photoData,
                            contentDescription = bean.name,
                            size = 52.dp,
                            cornerRadius = 12.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = bean.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = buildString {
                                append(bean.roaster)
                                if (!stationName.isNullOrBlank()) append(" · $stationName")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (bean.hasOriginInfo()) {
                            Text(
                                text = bean.originSummary(),
                                style = MaterialTheme.typography.labelSmall,
                                color = CopperLight
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill(
                        text = if (resting.isResting)
                            stringResource(R.string.beans_status_resting, resting.daysLeft)
                        else stringResource(R.string.beans_status_ready),
                        containerColor = if (resting.isResting) AmberContainer else SageContainer,
                        contentColor = if (resting.isResting) AmberResting else SageReady
                    )
                    if (hasSweetSpot) {
                        StatusPill(
                            text = "Sweet Spot",
                            containerColor = GoldContainer,
                            contentColor = GoldSweetSpot,
                            icon = Icons.Rounded.PushPin
                        )
                    }
                }
            }

            // Remaining weight bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.beans_remaining_fmt,
                            DialInEngine.formatNumber(bean.remainingWeightG)
                        ),
                        style = DialInMonoStyle.copy(fontSize = 13.sp),
                        color = when {
                            bean.isEmpty() -> TerracottaWarn
                            bean.isLowStock() -> AmberResting
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (bean.isEmpty()) {
                            StatusPill(
                                text = stringResource(R.string.beans_status_empty),
                                containerColor = TerracottaContainer,
                                contentColor = TerracottaWarn
                            )
                        } else if (bean.isLowStock()) {
                            StatusPill(
                                text = stringResource(R.string.beans_status_low),
                                containerColor = AmberContainer,
                                contentColor = AmberResting
                            )
                        } else if (estimatedDaysLeft != null && estimatedDaysLeft > 0) {
                            Text(
                                text = stringResource(R.string.beans_est_days_short, estimatedDaysLeft),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (estimatedDaysLeft <= 4) AmberResting else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (bean.restockCount > 0) {
                            Text(
                                text = stringResource(R.string.beans_restock_count_badge, bean.restockCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = when {
                        bean.isEmpty() -> TerracottaWarn
                        bean.isLowStock() -> AmberResting
                        else -> MaterialTheme.colorScheme.primary
                    },
                    trackColor = EspressoElevated
                )
            }

            TastingNoteReadOnlyPills(notes = bean.expectedTastingNotes)

            OutlinedButton(
                onClick = onRestock,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("restock_bean_${bean.id}")
            ) {
                Text(
                    text = stringResource(R.string.beans_restock_action),
                    color = CopperLight,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

