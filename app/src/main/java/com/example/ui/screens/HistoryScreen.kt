package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.data.model.HouseholdMember
import com.example.ui.components.EmptyActionCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SmartPhotoThumbnail
import com.example.ui.components.StatusPill
import com.example.ui.components.TastingNoteReadOnlyPills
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
import com.example.ui.theme.TerracottaWarn

private enum class HistorySortOrder(val labelRes: Int) {
    NEWEST(R.string.history_sort_newest),
    HIGHEST_RATING(R.string.history_sort_rating),
    FASTEST(R.string.history_sort_fastest),
    SLOWEST(R.string.history_sort_slowest)
}

@Composable
fun HistoryScreen(
    currentUserId: String,
    brewLogs: List<BrewLog>,
    beans: List<Bean>,
    stations: List<BrewStation>,
    members: List<HouseholdMember>,
    onToggleSweetSpot: (beanId: String, logId: String, pin: Boolean) -> Unit,
    onUseRecipe: (BrewLog) -> Unit = {},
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
    onShareLog: (log: BrewLog, bean: Bean?, station: BrewStation?) -> Unit = { _, _, _ -> },
    onShowMessage: (String) -> Unit = {},
    showHeader: Boolean = true
) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyMine by remember { mutableStateOf(false) }
    var onlySweetSpot by remember { mutableStateOf(false) }
    var methodFilter by remember { mutableStateOf<BrewMethod?>(null) }
    var stationFilterId by remember { mutableStateOf<String?>(null) }
    var beanFilterId by remember { mutableStateOf<String?>(null) }
    var minRating by remember { mutableIntStateOf(0) }
    var sortOrderName by rememberSaveable { mutableStateOf(HistorySortOrder.NEWEST.name) }
    val sortOrder = HistorySortOrder.entries.firstOrNull { it.name == sortOrderName } ?: HistorySortOrder.NEWEST

    var editingLogId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingLogId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingLog = remember(editingLogId, brewLogs) {
        editingLogId?.let { id -> brewLogs.firstOrNull { it.id == id } }
    }
    val deletingLog = remember(deletingLogId, brewLogs) {
        deletingLogId?.let { id -> brewLogs.firstOrNull { it.id == id } }
    }

    val beanMap = remember(beans) { beans.associateBy { it.id } }
    val stationMap = remember(stations) { stations.associateBy { it.id } }

    val filtered = remember(
        brewLogs, searchQuery, onlyMine, onlySweetSpot, methodFilter,
        stationFilterId, beanFilterId, minRating, sortOrder, currentUserId, beanMap, stationMap
    ) {
        val q = searchQuery.trim().lowercase()
        val matched = brewLogs.filter { log ->
            val bean = beanMap[log.beanId]
            val station = stationMap[log.stationId]
            val matchesQuery = q.isEmpty() ||
                (bean?.name?.lowercase()?.contains(q) == true) ||
                (bean?.roaster?.lowercase()?.contains(q) == true) ||
                (station?.name?.lowercase()?.contains(q) == true) ||
                log.brewerName.lowercase().contains(q) ||
                log.notes.lowercase().contains(q) ||
                log.waterProfile.lowercase().contains(q) ||
                log.equipmentDetail.lowercase().contains(q) ||
                log.tastingNotes.any { it.lowercase().contains(q) }
            val matchesMethod = methodFilter == null || (station?.methodEnum() ?: bean?.methodEnum()) == methodFilter
            val matchesStation = stationFilterId == null || log.stationId == stationFilterId
            val matchesBean = beanFilterId == null || log.beanId == beanFilterId
            val matchesRating = minRating == 0 || log.rating >= minRating
            matchesQuery && matchesMethod && matchesStation && matchesBean && matchesRating &&
                (!onlyMine || log.userId == currentUserId) &&
                (!onlySweetSpot || log.isPinnedSweetSpot)
        }
        when (sortOrder) {
            HistorySortOrder.NEWEST -> matched
            HistorySortOrder.HIGHEST_RATING -> matched.sortedWith(
                compareByDescending<BrewLog> { it.rating }
                    .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
            )
            HistorySortOrder.FASTEST -> matched.sortedWith(
                compareBy<BrewLog> { it.timeSeconds }
                    .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
            )
            HistorySortOrder.SLOWEST -> matched.sortedWith(
                compareByDescending<BrewLog> { it.timeSeconds }
                    .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showHeader) {
            item {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it.take(80) },
                placeholder = { Text(stringResource(R.string.history_search_hint)) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = CopperLight)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )
        }

        // Primary Filters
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
                BrewMethod.entries.forEach { method ->
                    FilterChip(
                        selected = methodFilter == method,
                        onClick = { methodFilter = if (methodFilter == method) null else method },
                        label = { Text(stringResource(method.labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CopperContainer,
                            selectedLabelColor = CopperLight
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                FilterChip(
                    selected = minRating == 4,
                    onClick = { minRating = if (minRating == 4) 0 else 4 },
                    label = { Text(stringResource(R.string.history_filter_rating_4)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = minRating == 5,
                    onClick = { minRating = if (minRating == 5) 0 else 5 },
                    label = { Text(stringResource(R.string.history_filter_rating_5)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        // Sorting Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HistorySortOrder.entries.forEach { order ->
                    FilterChip(
                        selected = sortOrder == order,
                        onClick = { sortOrderName = order.name },
                        label = { Text(stringResource(order.labelRes), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EspressoElevated,
                            selectedLabelColor = CopperLight
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("history_sort_${order.name.lowercase()}")
                    )
                }
            }
        }

        // Station & Bean Dropdown Filters (scalable when beans/stations grow)
        if (stations.size > 1 || beans.size > 1) {
            item {
                var stationMenuOpen by remember { mutableStateOf(false) }
                var beanMenuOpen by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (stations.size > 1) {
                        val activeFilterStation = stationMap[stationFilterId]
                        Box(modifier = Modifier.weight(1f)) {
                            FilterChip(
                                selected = stationFilterId != null,
                                onClick = { stationMenuOpen = true },
                                label = {
                                    Text(
                                        text = activeFilterStation?.name
                                            ?: stringResource(R.string.history_filter_station_all),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CopperContainer,
                                    selectedLabelColor = CopperLight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("history_station_filter_dropdown")
                            )
                            DropdownMenu(
                                expanded = stationMenuOpen,
                                onDismissRequest = { stationMenuOpen = false },
                                containerColor = EspressoSurface
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.history_filter_station_all)) },
                                    trailingIcon = if (stationFilterId == null) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = CopperLight, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        stationFilterId = null
                                        stationMenuOpen = false
                                    }
                                )
                                stations.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text(st.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        trailingIcon = if (stationFilterId == st.id) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = CopperLight, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            stationFilterId = st.id
                                            stationMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (beans.size > 1) {
                        val activeFilterBean = beanMap[beanFilterId]
                        Box(modifier = Modifier.weight(1f)) {
                            FilterChip(
                                selected = beanFilterId != null,
                                onClick = { beanMenuOpen = true },
                                label = {
                                    Text(
                                        text = activeFilterBean?.name
                                            ?: stringResource(R.string.history_filter_bean_all),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CopperContainer,
                                    selectedLabelColor = CopperLight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("history_bean_filter_dropdown")
                            )
                            DropdownMenu(
                                expanded = beanMenuOpen,
                                onDismissRequest = { beanMenuOpen = false },
                                containerColor = EspressoSurface
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.history_filter_bean_all)) },
                                    trailingIcon = if (beanFilterId == null) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = CopperLight, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        beanFilterId = null
                                        beanMenuOpen = false
                                    }
                                )
                                beans.forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text(b.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        trailingIcon = if (beanFilterId == b.id) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = CopperLight, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            beanFilterId = b.id
                                            beanMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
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
                val bean = beanMap[log.beanId]
                val station = stationMap[log.stationId]
                val member = members.firstOrNull { it.uid == log.userId }
                val isOwner = log.userId == currentUserId

                HistoryLogCard(
                    log = log,
                    bean = bean,
                    station = station,
                    brewerPhotoUrl = member?.photoUrl,
                    isOwner = isOwner,
                    onTogglePin = { onToggleSweetSpot(log.beanId, log.id, !log.isPinnedSweetSpot) },
                    onUseRecipe = { onUseRecipe(log) },
                    onShare = { onShareLog(log, bean, station) },
                    onEdit = { editingLogId = log.id },
                    onDelete = { deletingLogId = log.id }
                )
            }
        }
    }

    deletingLog?.let { log ->
        AlertDialog(
            onDismissRequest = { deletingLogId = null },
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
                        deletingLogId = null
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
                            deletingLogId = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = TerracottaWarn),
                        modifier = Modifier.testTag("delete_only_confirm")
                    ) {
                        Text(stringResource(R.string.history_delete_only))
                    }
                    TextButton(onClick = { deletingLogId = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        )
    }

    editingLog?.let { log ->
        val station = stationMap[log.stationId]
        val bean = beanMap[log.beanId]
        EditBrewLogDialog(
            log = log,
            method = station?.methodEnum() ?: bean?.methodEnum() ?: BrewMethod.ESPRESSO,
            grindUnit = station?.grindUnitEnum() ?: GrindUnit.CLICK,
            onDismiss = { editingLogId = null },
            onError = onShowMessage,
            onSave = { dose, yield, time, grind, temp, clearTemp, photoId, photoData, notesList, rating, text, waterProf, equipDet, tdsPct, clearTds ->
                onUpdateLog(
                    log,
                    station?.methodEnum() ?: bean?.methodEnum() ?: BrewMethod.ESPRESSO,
                    dose,
                    yield,
                    time,
                    grind,
                    temp,
                    clearTemp,
                    photoId,
                    photoData,
                    notesList,
                    rating,
                    text,
                    waterProf,
                    equipDet,
                    tdsPct,
                    clearTds
                )
                editingLogId = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryLogCard(
    log: BrewLog,
    bean: Bean?,
    station: BrewStation?,
    brewerPhotoUrl: String?,
    isOwner: Boolean,
    onTogglePin: () -> Unit,
    onUseRecipe: () -> Unit,
    onShare: () -> Unit,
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
                            if (log.isShared && log.shareId.isNotBlank()) {
                                StatusPill(
                                    text = stringResource(R.string.history_shared_badge),
                                    containerColor = SageContainer,
                                    contentColor = SageReady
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

            // Parameters HUD + optional Grind Photo Thumbnail
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EspressoElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (log.hasAnyGrindPhoto()) {
                        SmartPhotoThumbnail(
                            photoId = log.grindPhotoId,
                            legacyPhotoData = log.grindPhotoData,
                            contentDescription = stringResource(R.string.photo_grind_label),
                            size = 44.dp,
                            cornerRadius = 8.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${DialInEngine.formatNumber(log.doseG)}g → ${DialInEngine.formatNumber(log.yieldG)}g · ${DialInEngine.formatRatio(log.ratio())}",
                            style = DialInMonoStyle.copy(fontSize = 13.sp),
                            color = CopperLight
                        )
                        val tempSuffix = log.waterTempC?.let { " · ${DialInEngine.formatNumber(it)}°C" }.orEmpty()
                        Text(
                            text = "${DialInEngine.formatDuration(log.timeSeconds)} · #${DialInEngine.formatNumber(log.grindSetting)}$tempSuffix",
                            style = DialInMonoStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (log.hasBrewDetails()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (log.waterProfile.isNotBlank()) {
                        StatusPill(
                            text = log.waterProfile,
                            containerColor = EspressoElevated,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (log.equipmentDetail.isNotBlank()) {
                        StatusPill(
                            text = log.equipmentDetail,
                            containerColor = EspressoElevated,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    log.tdsPercent?.let { tds ->
                        StatusPill(
                            text = stringResource(R.string.log_tds_badge_fmt, DialInEngine.formatNumber(tds)),
                            containerColor = CopperContainer,
                            contentColor = CopperLight
                        )
                    }
                    log.extractionYieldPercent()?.let { ey ->
                        StatusPill(
                            text = stringResource(R.string.log_ey_badge_fmt, DialInEngine.formatNumber(ey)),
                            containerColor = SageContainer,
                            contentColor = SageReady
                        )
                    }
                }
            }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    TextButton(
                        onClick = onUseRecipe,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("use_recipe_${log.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Replay,
                            contentDescription = null,
                            tint = CopperLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.history_brew_again),
                            style = MaterialTheme.typography.labelMedium,
                            color = CopperLight
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("share_log_${log.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.action_share),
                            tint = if (log.isShared && log.shareId.isNotBlank()) SageReady else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (isOwner) {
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

