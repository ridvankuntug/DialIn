package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.AiUsageResult
import com.example.ai.ScannedBeanLabel
import com.example.ui.viewmodel.AiCoachUiState
import com.example.data.DialInEngine
import com.example.data.HouseholdStatsCalculator
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.PerkUpFlavorCatalog
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.PhotoAttachmentRow
import com.example.ui.components.SmartPhotoThumbnail
import com.example.ui.components.StatusPill
import com.example.ui.components.TastingNoteReadOnlyPills
import com.example.ui.components.TastingNoteSelector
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
    onShowMessage: (String) -> Unit = {}
) {
    var methodFilterName by rememberSaveable { mutableStateOf<String?>(null) }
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

    val sortedEspresso = remember(beans) {
        beans.filter { it.methodEnum() == BrewMethod.ESPRESSO }
            .sortedWith(compareBy<Bean> { it.isEmpty() }.thenByDescending { it.remainingWeightG })
    }
    val sortedFilter = remember(beans) {
        beans.filter { it.methodEnum() == BrewMethod.FILTER }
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = methodFilter == null,
                    onClick = { methodFilterName = null },
                    label = { Text(stringResource(R.string.beans_filter_all)) },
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
                        label = { Text(stringResource(method.labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CopperContainer,
                            selectedLabelColor = CopperLight
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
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
                            onRestock = { restockingBeanId = bean.id },
                            onEdit = { editingBeanId = bean.id },
                            onDelete = { deletingBeanId = bean.id }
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
                            onRestock = { restockingBeanId = bean.id },
                            onEdit = { editingBeanId = bean.id },
                            onDelete = { deletingBeanId = bean.id }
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
            onRestock = { restockingBeanId = fresh.id },
            onEdit = { editingBeanId = fresh.id },
            onDelete = { deletingBeanId = fresh.id },
            onUnpinSweetSpot = onUnpinSweetSpot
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
    onRestock: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRestock,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("restock_bean_${bean.id}")
                ) {
                    Text(
                        text = stringResource(R.string.beans_restock_action),
                        color = CopperLight,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.beans_edit_action),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_bean_${bean.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.beans_delete_action),
                        tint = TerracottaWarn,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BeanFormDialog(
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
private fun RestockBeanDialog(
    bean: Bean,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit
) {
    var addedText by remember { mutableStateOf("250") }
    var newDate by remember { mutableStateOf(DialInEngine.todayIso()) }

    AlertDialog(
        onDismissRequest = onDismiss,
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
