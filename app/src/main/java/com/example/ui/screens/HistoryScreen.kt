package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.Thermostat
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
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewMethod
import com.example.data.model.BrewStation
import com.example.data.model.GrindUnit
import com.example.data.model.HouseholdMember
import com.example.data.model.PerkUpFlavorCatalog
import com.example.ui.components.EmptyActionCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.NumericStepperCard
import com.example.ui.components.PhotoAttachmentRow
import com.example.ui.components.RecipeShareHelper
import com.example.ui.components.SmartPhotoThumbnail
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
import com.example.ui.theme.SageReady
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
        notes: String
    ) -> Unit,
    onDeleteLog: (log: BrewLog, restoreStock: Boolean) -> Unit,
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
        stationFilterId, beanFilterId, minRating, currentUserId, beanMap, stationMap
    ) {
        val q = searchQuery.trim().lowercase()
        brewLogs.filter { log ->
            val bean = beanMap[log.beanId]
            val station = stationMap[log.stationId]
            val matchesQuery = q.isEmpty() ||
                (bean?.name?.lowercase()?.contains(q) == true) ||
                (bean?.roaster?.lowercase()?.contains(q) == true) ||
                (station?.name?.lowercase()?.contains(q) == true) ||
                log.brewerName.lowercase().contains(q) ||
                log.notes.lowercase().contains(q) ||
                log.tastingNotes.any { it.lowercase().contains(q) }
            val matchesMethod = methodFilter == null || (station?.methodEnum() ?: bean?.methodEnum()) == methodFilter
            val matchesStation = stationFilterId == null || log.stationId == stationFilterId
            val matchesBean = beanFilterId == null || log.beanId == beanFilterId
            val matchesRating = minRating == 0 || log.rating >= minRating
            matchesQuery && matchesMethod && matchesStation && matchesBean && matchesRating &&
                (!onlyMine || log.userId == currentUserId) &&
                (!onlySweetSpot || log.isPinnedSweetSpot)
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
            onSave = { dose, yield, time, grind, temp, clearTemp, photoId, photoData, notesList, rating, text ->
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
                    text
                )
                editingLogId = null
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
    onUseRecipe: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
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
                        onClick = { RecipeShareHelper.shareRecipe(context, bean, station, log) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("share_log_${log.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.action_share),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun EditBrewLogDialog(
    log: BrewLog,
    method: BrewMethod,
    grindUnit: GrindUnit,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
    onSave: (Double, Double, Int, Double, Double?, Boolean, String, String, List<String>, Int, String) -> Unit
) {
    val editKey = log.id
    var doseG by rememberSaveable(editKey) { mutableDoubleStateOf(log.doseG) }
    var yieldG by rememberSaveable(editKey) { mutableDoubleStateOf(log.yieldG) }
    var timeSeconds by rememberSaveable(editKey) { mutableIntStateOf(log.timeSeconds) }
    var grindSetting by rememberSaveable(editKey) { mutableDoubleStateOf(log.grindSetting) }
    var useTemp by rememberSaveable(editKey) { mutableStateOf(log.waterTempC != null) }
    var waterTempC by rememberSaveable(editKey) { mutableDoubleStateOf(log.waterTempC ?: if (method == BrewMethod.ESPRESSO) 93.0 else 94.0) }
    var grindPhotoId by rememberSaveable(editKey) { mutableStateOf(log.grindPhotoId) }
    var grindPhotoData by rememberSaveable(editKey) { mutableStateOf(log.grindPhotoData) }
    var tastingNotesList by rememberSaveable(editKey) { mutableStateOf(ArrayList(log.tastingNotes)) }
    val tastingNotes = tastingNotesList.toSet()
    var rating by rememberSaveable(editKey) { mutableIntStateOf(log.rating) }
    var notes by rememberSaveable(editKey) { mutableStateOf(log.notes) }

    val ratio = DialInEngine.calculateRatio(doseG, yieldG)
    val inIdealRatio = if (method == BrewMethod.ESPRESSO) {
        ratio in DialInEngine.ESPRESSO_MIN_RATIO..DialInEngine.ESPRESSO_MAX_RATIO
    } else {
        ratio in DialInEngine.FILTER_MIN_RATIO..DialInEngine.FILTER_MAX_RATIO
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
                        notes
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
