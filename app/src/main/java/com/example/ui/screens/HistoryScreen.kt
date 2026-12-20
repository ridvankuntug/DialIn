package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.HouseholdMember
import com.example.data.model.PerkUpFlavorCatalog
import com.example.ui.components.EmptyActionCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.NumericStepperCard
import com.example.ui.components.StarRatingRow
import com.example.ui.components.StatusPill
import com.example.ui.components.TastingNoteReadOnlyPills
import com.example.ui.components.TastingNoteSelector
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.TerracottaWarn
import kotlin.math.max

@Composable
fun HistoryScreen(
    currentUserId: String,
    brewLogs: List<BrewLog>,
    beans: List<Bean>,
    stations: List<BrewStation>,
    members: List<HouseholdMember>,
    onToggleSweetSpot: (beanId: String, logId: String, pin: Boolean) -> Unit,
    onUpdateLog: (
        log: BrewLog,
        method: BrewMethod,
        doseG: Double,
        yieldG: Double,
        timeSeconds: Int,
        grindSetting: Double,
        waterTempC: Double?,
        tastingNotes: List<String>,
        rating: Int,
        notes: String
    ) -> Unit,
    onDeleteLog: (log: BrewLog, restoreStock: Boolean) -> Unit
) {
    var onlyMine by remember { mutableStateOf(false) }
    var onlySweetSpot by remember { mutableStateOf(false) }
    var beanFilterId by remember { mutableStateOf<String?>(null) }

    var editingLog by remember { mutableStateOf<BrewLog?>(null) }
    var deletingLog by remember { mutableStateOf<BrewLog?>(null) }

    val filtered = remember(brewLogs, onlyMine, onlySweetSpot, beanFilterId, currentUserId) {
        brewLogs.filter { log ->
            (!onlyMine || log.userId == currentUserId) &&
                (!onlySweetSpot || log.isPinnedSweetSpot) &&
                (beanFilterId == null || log.beanId == beanFilterId)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.history_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !onlyMine,
                    onClick = { onlyMine = false },
                    label = { Text(stringResource(R.string.history_filter_all)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CopperContainer,
                        selectedLabelColor = CopperLight
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = onlyMine,
                    onClick = { onlyMine = true },
                    label = { Text(stringResource(R.string.history_filter_mine)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CopperContainer,
                        selectedLabelColor = CopperLight
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = onlySweetSpot,
                    onClick = { onlySweetSpot = !onlySweetSpot },
                    leadingIcon = {
                        Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(stringResource(R.string.history_filter_sweet_spot)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldContainer,
                        selectedLabelColor = GoldSweetSpot,
                        selectedLeadingIconColor = GoldSweetSpot
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        if (beans.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = beanFilterId == null,
                        onClick = { beanFilterId = null },
                        label = { Text(stringResource(R.string.beans_filter_all)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    beans.forEach { b ->
                        FilterChip(
                            selected = beanFilterId == b.id,
                            onClick = { beanFilterId = if (beanFilterId == b.id) null else b.id },
                            label = { Text(b.name, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyActionCard(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.history_empty_title),
                    description = stringResource(R.string.history_empty_desc)
                )
            }
        } else {
            items(filtered, key = { it.id }) { log ->
                val bean = beans.firstOrNull { it.id == log.beanId }
                val station = stations.firstOrNull { it.id == log.stationId }
                val member = members.firstOrNull { it.uid == log.userId }
                val isOwner = log.userId == currentUserId

                HistoryLogCard(
                    log = log,
                    bean = bean,
                    station = station,
                    brewerPhotoUrl = member?.photoUrl,
                    isOwner = isOwner,
                    onTogglePin = { onToggleSweetSpot(log.beanId, log.id, !log.isPinnedSweetSpot) },
                    onEdit = { editingLog = log },
                    onDelete = { deletingLog = log }
                )
            }
        }
    }

    // Delete Confirmation asking whether to restore stock & decrement maintenance
    deletingLog?.let { log ->
        AlertDialog(
            onDismissRequest = { deletingLog = null },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.history_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.history_delete_message,
                        DialInEngine.formatNumber(log.doseG)
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLog(log, true)
                        deletingLog = null
                    },
                    modifier = Modifier.testTag("delete_restore_confirm")
                ) {
                    Text(stringResource(R.string.history_delete_restore))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onDeleteLog(log, false)
                            deletingLog = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = TerracottaWarn),
                        modifier = Modifier.testTag("delete_only_confirm")
                    ) {
                        Text(stringResource(R.string.history_delete_only))
                    }
                    TextButton(onClick = { deletingLog = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        )
    }

    // Owner Edit Dialog
    editingLog?.let { log ->
        val station = stations.firstOrNull { it.id == log.stationId }
        EditBrewLogDialog(
            log = log,
            method = station?.methodEnum() ?: BrewMethod.ESPRESSO,
            onDismiss = { editingLog = null },
            onSave = { dose, yield, time, grind, temp, notesList, rating, text ->
                onUpdateLog(
                    log,
                    station?.methodEnum() ?: BrewMethod.ESPRESSO,
                    dose,
                    yield,
                    time,
                    grind,
                    temp,
                    notesList,
                    rating,
                    text
                )
                editingLog = null
            }
        )
    }
}

@Composable
private fun HistoryLogCard(
    log: BrewLog,
    bean: Bean?,
    station: BrewStation?,
    brewerPhotoUrl: String?,
    isOwner: Boolean,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_card_${log.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = EspressoSurface),
        border = BorderStroke(
            if (log.isPinnedSweetSpot) 1.5.dp else 1.dp,
            if (log.isPinnedSweetSpot) GoldSweetSpot.copy(alpha = 0.7f) else EspressoBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Brewer + Timestamp + Sweet Spot + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    MemberAvatar(
                        displayName = log.brewerName.ifBlank { stringResource(R.string.unknown_brewer) },
                        photoUrl = brewerPhotoUrl,
                        sizeDp = 34
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = log.brewerName.ifBlank { stringResource(R.string.unknown_brewer) },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isOwner) {
                                StatusPill(
                                    text = stringResource(R.string.history_owner_badge),
                                    containerColor = CopperContainer,
                                    contentColor = CopperLight
                                )
                            }
                        }
                        val timeText = log.createdAt?.toDate()?.time?.let { DialInEngine.formatTimestamp(it) }.orEmpty()
                        Text(
                            text = buildString {
                                append(bean?.name ?: "—")
                                if (station != null) append(" · ${station.name}")
                                if (timeText.isNotEmpty()) append(" · $timeText")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("pin_log_${log.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = stringResource(R.string.log_pin_sweet_spot),
                        tint = if (log.isPinnedSweetSpot) GoldSweetSpot else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Parameters HUD
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EspressoElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${DialInEngine.formatNumber(log.doseG)}g → ${DialInEngine.formatNumber(log.yieldG)}g · ${DialInEngine.formatRatio(log.ratio())}",
                        style = DialInMonoStyle.copy(fontSize = 13.sp),
                        color = CopperLight
                    )
                    Text(
                        text = "${DialInEngine.formatDuration(log.timeSeconds)} · #${DialInEngine.formatNumber(log.grindSetting)}",
                        style = DialInMonoStyle.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Side-by-side Expected vs Actual Tasting Profile
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.history_expected_vs_actual),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    TastingNoteReadOnlyPills(
                        notes = bean?.expectedTastingNotes.orEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(EspressoBorder)
                    )
                    TastingNoteReadOnlyPills(
                        notes = log.tastingNotes,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (log.recommendation.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = CopperLight,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 2.dp)
                    )
                    Text(
                        text = log.recommendation,
                        style = MaterialTheme.typography.bodySmall,
                        color = CopperLight
                    )
                }
            }

            if (log.notes.isNotBlank()) {
                Text(
                    text = log.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(5) { idx ->
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = if (idx < log.rating) GoldSweetSpot else EspressoBorder,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (isOwner) {
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_log_${log.id}")
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = TerracottaWarn,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditBrewLogDialog(
    log: BrewLog,
    method: BrewMethod,
    onDismiss: () -> Unit,
    onSave: (Double, Double, Int, Double, Double?, List<String>, Int, String) -> Unit
) {
    var doseG by remember(log) { mutableDoubleStateOf(log.doseG) }
    var yieldG by remember(log) { mutableDoubleStateOf(log.yieldG) }
    var timeSeconds by remember(log) { mutableIntStateOf(log.timeSeconds) }
    var grindSetting by remember(log) { mutableDoubleStateOf(log.grindSetting) }
    var tastingNotes by remember(log) { mutableStateOf(log.tastingNotes.toSet()) }
    var rating by remember(log) { mutableIntStateOf(log.rating) }
    var notes by remember(log) { mutableStateOf(log.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoSurface,
        title = { Text(stringResource(R.string.history_edit_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NumericStepperCard(
                    label = stringResource(R.string.log_dose_label),
                    value = doseG,
                    unitSuffix = "g",
                    minValue = 0.5,
                    maxValue = 200.0,
                    onValueChange = { doseG = it },
                    onDecrement = { doseG = DialInEngine.roundTo2(max(0.5, doseG - 0.5)) },
                    onIncrement = { doseG = DialInEngine.roundTo2((doseG + 0.5).coerceAtMost(200.0)) },
                    tagPrefix = "edit_dose"
                )
                NumericStepperCard(
                    label = stringResource(R.string.log_yield_label),
                    value = yieldG,
                    unitSuffix = "g",
                    minValue = 1.0,
                    maxValue = 3000.0,
                    onValueChange = { yieldG = it },
                    onDecrement = { yieldG = DialInEngine.roundTo2(max(1.0, yieldG - if (method == BrewMethod.ESPRESSO) 1.0 else 10.0)) },
                    onIncrement = { yieldG = DialInEngine.roundTo2((yieldG + if (method == BrewMethod.ESPRESSO) 1.0 else 10.0).coerceAtMost(3000.0)) },
                    tagPrefix = "edit_yield"
                )
                NumericStepperCard(
                    label = stringResource(R.string.log_time_label),
                    value = timeSeconds.toDouble(),
                    unitSuffix = "sn",
                    minValue = 1.0,
                    maxValue = 1200.0,
                    allowDecimals = false,
                    onValueChange = { timeSeconds = it.toInt().coerceIn(1, 1200) },
                    onDecrement = { timeSeconds = max(1, timeSeconds - if (method == BrewMethod.ESPRESSO) 1 else 5) },
                    onIncrement = { timeSeconds = (timeSeconds + if (method == BrewMethod.ESPRESSO) 1 else 5).coerceAtMost(1200) },
                    tagPrefix = "edit_time"
                )
                NumericStepperCard(
                    label = stringResource(R.string.log_grind_label),
                    value = grindSetting,
                    unitSuffix = "",
                    minValue = 0.0,
                    maxValue = 5000.0,
                    onValueChange = { grindSetting = it },
                    onDecrement = { grindSetting = DialInEngine.roundTo2(max(0.0, grindSetting - 0.5)) },
                    onIncrement = { grindSetting = DialInEngine.roundTo2((grindSetting + 0.5).coerceAtMost(5000.0)) },
                    tagPrefix = "edit_grind"
                )
                TastingNoteSelector(
                    selectedNotes = tastingNotes,
                    maxSelection = PerkUpFlavorCatalog.MAX_SELECTED_NOTES,
                    onToggle = { n ->
                        tastingNotes = if (n in tastingNotes) tastingNotes - n
                        else (tastingNotes + n).take(PerkUpFlavorCatalog.MAX_SELECTED_NOTES).toSet()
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
                    onSave(
                        doseG, yieldG, timeSeconds, grindSetting,
                        log.waterTempC, tastingNotes.toList(), rating, notes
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
