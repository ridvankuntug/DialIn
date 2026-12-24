package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.AdminOverviewMetrics
import com.example.data.model.AdminSnapshot
import com.example.data.model.AppConfig
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.Household
import com.example.data.model.InviteCodeInfo
import com.example.data.model.LabelCount
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.AmberResting
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.AdminSection
import java.util.Locale

@Composable
internal fun AdminOverviewSection(
    metrics: AdminOverviewMetrics,
    onJumpToSection: (AdminSection) -> Unit,
    onCleanupRelays: () -> Unit,
    onCleanupStaleDevices: () -> Unit,
    isBusy: Boolean
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(stringResource(R.string.admin_kpi_users), metrics.totalUsers.toString(), Modifier.weight(1f))
                AdminKpiCard(stringResource(R.string.admin_kpi_households), metrics.totalHouseholds.toString(), Modifier.weight(1f))
                AdminKpiCard(stringResource(R.string.admin_kpi_brews), metrics.totalBrewLogs.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(stringResource(R.string.admin_kpi_beans), metrics.totalBeans.toString(), Modifier.weight(1f))
                AdminKpiCard(stringResource(R.string.admin_kpi_stations), metrics.totalStations.toString(), Modifier.weight(1f))
                AdminKpiCard(stringResource(R.string.admin_kpi_devices), metrics.totalDevices.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(stringResource(R.string.admin_metric_ai_errors), metrics.aiErrorCount.toString(), Modifier.weight(1f))
                AdminKpiCard(stringResource(R.string.admin_metric_ai_fallbacks), metrics.aiFallbackCount.toString(), Modifier.weight(1f))
                AdminKpiCard(stringResource(R.string.admin_tab_feedback), metrics.openFeedbackCount.toString(), Modifier.weight(1f))
            }
        }
        item {
            AdminSectionCard(title = stringResource(R.string.admin_active_title)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AdminMiniStat("24s", "${metrics.activeUsers24h} / ${metrics.activeDevices24h}")
                    AdminMiniStat("7g", "${metrics.activeUsers7d} / ${metrics.activeDevices7d}")
                    AdminMiniStat("30g", "${metrics.activeUsers30d}")
                }
                Text(
                    text = stringResource(R.string.admin_active_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            AdminSectionCard(title = stringResource(R.string.admin_alerts_title)) {
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_orphan_invites),
                    metrics.orphanInviteCodes.size.toString(),
                    highlight = metrics.orphanInviteCodes.isNotEmpty()
                )
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_empty_houses),
                    metrics.emptyHouseholdsCount.toString(),
                    highlight = metrics.emptyHouseholdsCount > 0
                )
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_expired_relays),
                    metrics.expiredRelaysCount.toString(),
                    highlight = metrics.expiredRelaysCount > 0
                )
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_stale_devices),
                    metrics.staleDevicesCount60d.toString(),
                    highlight = metrics.staleDevicesCount60d > 0
                )
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_bean_anomalies),
                    metrics.beanAnomalies.size.toString(),
                    highlight = metrics.beanAnomalies.isNotEmpty()
                )
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_maint_due),
                    metrics.maintenanceDueStations.toString(),
                    highlight = metrics.maintenanceDueStations > 0
                )
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_legacy_photos),
                    metrics.legacyInlinePhotoCount.toString(),
                    highlight = metrics.legacyInlinePhotoCount > 0
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (metrics.expiredRelaysCount > 0) {
                        OutlinedButton(
                            onClick = onCleanupRelays,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.admin_cleanup_relays), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (metrics.staleDevicesCount60d > 0) {
                        OutlinedButton(
                            onClick = onCleanupStaleDevices,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.admin_cleanup_stale_devices), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (metrics.openFeedbackCount > 0 || metrics.aiErrorCount > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (metrics.openFeedbackCount > 0) {
                            OutlinedButton(
                                onClick = { onJumpToSection(AdminSection.FEEDBACK) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(stringResource(R.string.admin_tab_feedback), maxLines = 1) }
                        }
                        if (metrics.aiErrorCount > 0) {
                            OutlinedButton(
                                onClick = { onJumpToSection(AdminSection.LOGS) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(stringResource(R.string.admin_tab_logs), maxLines = 1) }
                        }
                    }
                }
            }
        }
        if (metrics.beanAnomalies.isNotEmpty()) {
            item {
                AdminSectionCard(title = stringResource(R.string.admin_alert_bean_anomalies)) {
                    metrics.beanAnomalies.take(8).forEach { an ->
                        AdminKeyValueRow(
                            "${an.householdName} · ${an.bean.name}",
                            an.reason,
                            highlight = true
                        )
                    }
                }
            }
        }
        item {
            AdminRankingCard(
                title = stringResource(R.string.admin_versions_title),
                items = metrics.versionCounts,
                emptyText = stringResource(R.string.admin_no_data)
            )
        }
    }
}

@Composable
internal fun AdminUsersSection(
    snapshot: AdminSnapshot,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onDeleteDevice: (householdId: String, deviceId: String) -> Unit,
    onAddAdmin: (uid: String, email: String, name: String) -> Unit,
    onRemoveAdmin: (uid: String) -> Unit,
    isBusy: Boolean
) {
    val devicesByUid = remember(snapshot) {
        snapshot.households.flatMap { summary ->
            summary.devices.map { dev -> summary.household.id to dev }
        }.groupBy { (_, dev) -> dev.uid }
    }
    val filtered = remember(snapshot.users, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) snapshot.users
        else snapshot.users.filter {
            it.displayName.lowercase().contains(q) ||
                it.email.orEmpty().lowercase().contains(q) ||
                it.uid.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AdminAdminsCard(
                admins = snapshot.admins,
                onAddAdmin = onAddAdmin,
                onRemoveAdmin = onRemoveAdmin,
                isBusy = isBusy
            )
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                label = { Text(stringResource(R.string.admin_search_users)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filtered, key = { it.uid.ifBlank { it.id } }) { user ->
            val userDevices = devicesByUid[user.uid].orEmpty()
            val houseName = snapshot.households.firstOrNull { it.household.id == user.activeHouseholdId }?.household?.name
            AdminSectionCard(title = null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MemberAvatar(displayName = user.displayName, photoUrl = user.photoUrl, sizeDp = 42)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.displayName.ifBlank { "Barista" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = user.email.orEmpty().ifBlank { user.uid },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!houseName.isNullOrBlank()) {
                    AdminKeyValueRow(stringResource(R.string.admin_active_household), houseName)
                }
                user.createdAt?.toDate()?.time?.let { ts ->
                    AdminKeyValueRow(stringResource(R.string.admin_created_at), DialInEngine.formatTimestamp(ts))
                }
                if (userDevices.isNotEmpty()) {
                    userDevices.forEach { (hid, dev) ->
                        Surface(
                            color = EspressoElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EspressoBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${dev.platform} · v${dev.appVersion.ifBlank { "?" }}",
                                        style = DialInMonoStyle.copy(fontSize = 11.sp),
                                        color = CopperLight
                                    )
                                    Text(
                                        text = dev.lastSeenAt?.toDate()?.time?.let { DialInEngine.formatTimestamp(it) } ?: "—",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteDevice(hid, dev.deviceId.ifBlank { dev.id }) },
                                    enabled = !isBusy,
                                    modifier = Modifier.size(48.dp)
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
    }
}

@Composable
internal fun AdminHouseholdsSection(
    snapshot: AdminSnapshot,
    orphanInvites: List<InviteCodeInfo>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onDeleteInviteCode: (String) -> Unit,
    onRotateInviteCode: (Household) -> Unit,
    onEditBean: (householdId: String, Bean) -> Unit,
    onDeleteBean: (householdId: String, beanId: String) -> Unit,
    onEditBrewLog: (householdId: String, BrewLog) -> Unit,
    onDeleteBrewLog: (householdId: String, logId: String) -> Unit,
    onRequestDeleteHousehold: (householdId: String, name: String, inviteCode: String) -> Unit,
    isBusy: Boolean
) {
    var expandedHouseId by rememberSaveable { mutableStateOf<String?>(null) }
    val filtered = remember(snapshot.households, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) snapshot.households
        else snapshot.households.filter {
            it.household.name.lowercase().contains(q) ||
                it.household.inviteCode.lowercase().contains(q) ||
                it.household.id.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                label = { Text(stringResource(R.string.admin_search_households)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (orphanInvites.isNotEmpty()) {
            item {
                AdminSectionCard(title = stringResource(R.string.admin_orphan_invites_title)) {
                    orphanInvites.forEach { inv ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inv.code, style = DialInMonoStyle, color = AmberResting)
                                Text(inv.householdName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = { onDeleteInviteCode(inv.code) },
                                enabled = !isBusy,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = TerracottaWarn)
                            }
                        }
                    }
                }
            }
        }
        items(filtered, key = { it.household.id }) { summary ->
            val house = summary.household
            val isExpanded = expandedHouseId == house.id
            AdminSectionCard(title = house.name) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.admin_invite_prefix)}: ${house.inviteCode}",
                        style = DialInMonoStyle.copy(fontSize = 12.sp),
                        color = CopperLight
                    )
                    Row {
                        IconButton(
                            onClick = { onRotateInviteCode(house) },
                            enabled = !isBusy,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.household_regenerate_code), tint = CopperLight, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { onRequestDeleteHousehold(house.id, house.name, house.inviteCode) },
                            enabled = !isBusy,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = TerracottaWarn, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AdminMiniStat(stringResource(R.string.admin_stat_members), "${summary.members.size}")
                    AdminMiniStat(stringResource(R.string.admin_kpi_stations), "${summary.stations.size}")
                    AdminMiniStat(stringResource(R.string.admin_kpi_beans), "${summary.beans.size}")
                    AdminMiniStat(stringResource(R.string.admin_kpi_brews), "${summary.brewLogs.size}")
                }
                if (house.blockedIds.isNotEmpty() || summary.legacyPhotoCount > 0) {
                    AdminKeyValueRow(
                        stringResource(R.string.admin_house_extra),
                        "Engelli: ${house.blockedIds.size} · Eski Foto: ${summary.legacyPhotoCount}",
                        highlight = summary.legacyPhotoCount > 0
                    )
                }
                if (summary.beans.isNotEmpty() || summary.brewLogs.isNotEmpty()) {
                    TextButton(
                        onClick = { expandedHouseId = if (isExpanded) null else house.id },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isExpanded) R.string.admin_hide_records else R.string.admin_inspect_records
                            ),
                            color = CopperLight
                        )
                    }
                }
                if (isExpanded) {
                    if (summary.beans.isNotEmpty()) {
                        Text(stringResource(R.string.admin_kpi_beans), style = MaterialTheme.typography.labelSmall, color = CopperLight)
                        summary.beans.take(10).forEach { bn ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${bn.name} · ${bn.roaster}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${DialInEngine.formatNumber(bn.remainingWeightG)} / ${DialInEngine.formatNumber(bn.initialWeightG)} g",
                                        style = DialInMonoStyle.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onEditBean(house.id, bn) }, enabled = !isBusy, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit), tint = CopperLight, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteBean(house.id, bn.id) }, enabled = !isBusy, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = TerracottaWarn, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    if (summary.brewLogs.isNotEmpty()) {
                        Text(stringResource(R.string.admin_kpi_brews), style = MaterialTheme.typography.labelSmall, color = CopperLight)
                        summary.brewLogs.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(8).forEach { lg ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${lg.brewerName} · ${lg.rating}★ · ${DialInEngine.formatNumber(lg.doseG)}g→${DialInEngine.formatNumber(lg.yieldG)}g",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (lg.notes.isNotBlank()) {
                                        Text(lg.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                IconButton(onClick = { onEditBrewLog(house.id, lg) }, enabled = !isBusy, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit), tint = CopperLight, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteBrewLog(house.id, lg.id) }, enabled = !isBusy, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = TerracottaWarn, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminAnalyticsSection(metrics: AdminOverviewMetrics) {
    val totalStations = (metrics.espressoStations + metrics.filterStations).coerceAtLeast(1)
    val espressoFraction = metrics.espressoStations.toFloat() / totalStations.toFloat()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminTrendChartCard(
                series7d = metrics.dailySeries7d,
                series30d = metrics.dailySeries30d
            )
        }
        item {
            AdminSectionCard(title = stringResource(R.string.admin_brew_stats_title)) {
                AdminKeyValueRow(
                    stringResource(R.string.admin_avg_rating),
                    String.format(Locale.US, "%.2f ★", metrics.averageRating)
                )
                AdminKeyValueRow(stringResource(R.string.admin_sweet_spots), metrics.sweetSpotCount.toString())
                AdminKeyValueRow(
                    stringResource(R.string.admin_total_coffee_stock),
                    "${DialInEngine.formatNumber(metrics.totalRemainingWeightG)} / ${DialInEngine.formatNumber(metrics.totalInitialWeightG)} g"
                )
                AdminKeyValueRow(stringResource(R.string.admin_empty_beans), metrics.emptyBeans.toString())
                Text(
                    text = "Espresso (${metrics.espressoStations}) / Filtre (${metrics.filterStations})",
                    style = MaterialTheme.typography.labelSmall,
                    color = CopperLight
                )
                LinearProgressIndicator(
                    progress = { espressoFraction },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                    color = CopperLight,
                    trackColor = EspressoElevated
                )
            }
        }
        item { AdminRankingCard(stringResource(R.string.admin_top_machines), metrics.topMachines, stringResource(R.string.admin_no_data)) }
        item { AdminRankingCard(stringResource(R.string.admin_top_grinders), metrics.topGrinders, stringResource(R.string.admin_no_data)) }
        item { AdminRankingCard(stringResource(R.string.admin_top_roasters), metrics.topRoasters, stringResource(R.string.admin_no_data)) }
        item { AdminRankingCard(stringResource(R.string.admin_top_regions), metrics.topRegions, stringResource(R.string.admin_no_data)) }
        item { AdminRankingCard(stringResource(R.string.admin_top_processes), metrics.topProcesses, stringResource(R.string.admin_no_data)) }
        item { AdminRankingCard(stringResource(R.string.admin_top_notes), metrics.topTastingNotes, stringResource(R.string.admin_no_data)) }
        item { AdminRankingCard(stringResource(R.string.admin_top_recs), metrics.topRecommendations, stringResource(R.string.admin_no_data)) }
    }
}

@Composable
internal fun AdminPhotosSection(
    snapshot: AdminSnapshot,
    metrics: AdminOverviewMetrics,
    onCleanupExpiredRelays: () -> Unit,
    onCleanupUnavailableRequests: () -> Unit,
    onCleanupStaleDevices: () -> Unit,
    onDeleteRelay: (householdId: String, photoId: String) -> Unit,
    onDeleteRequest: (householdId: String, photoId: String) -> Unit,
    isBusy: Boolean
) {
    val kb = (metrics.relayApproxBytes / 1024L).coerceAtLeast(0L)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminSectionCard(title = stringResource(R.string.admin_photo_health_title)) {
                AdminKeyValueRow(stringResource(R.string.admin_active_relays), "${metrics.totalRelays} (~${kb} KB)")
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_expired_relays),
                    metrics.expiredRelaysCount.toString(),
                    highlight = metrics.expiredRelaysCount > 0
                )
                AdminKeyValueRow(
                    stringResource(R.string.admin_photo_requests_label),
                    "P:${metrics.pendingRequestsCount} · C:${metrics.claimedRequestsCount} · U:${metrics.unavailableRequestsCount}"
                )
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_stale_devices),
                    metrics.staleDevicesCount60d.toString(),
                    highlight = metrics.staleDevicesCount60d > 0
                )
                AdminKeyValueRow(
                    stringResource(R.string.admin_alert_legacy_photos),
                    metrics.legacyInlinePhotoCount.toString(),
                    highlight = metrics.legacyInlinePhotoCount > 0
                )
                Button(
                    onClick = onCleanupExpiredRelays,
                    enabled = !isBusy && metrics.expiredRelaysCount > 0,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.admin_cleanup_relays))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCleanupUnavailableRequests,
                        enabled = !isBusy && metrics.unavailableRequestsCount > 0,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.admin_cleanup_unavailable), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = onCleanupStaleDevices,
                        enabled = !isBusy && metrics.staleDevicesCount60d > 0,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.admin_cleanup_stale_devices), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        snapshot.households.forEach { summary ->
            if (summary.relays.isNotEmpty() || summary.requests.isNotEmpty()) {
                item(key = "ph_${summary.household.id}") {
                    AdminSectionCard(title = summary.household.name) {
                        summary.relays.forEach { relay ->
                            val pid = relay.photoId.ifBlank { relay.id }
                            val isExpired = relay.expiresAtMs in 1..System.currentTimeMillis()
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Relay · ${pid.take(14)}",
                                        style = DialInMonoStyle.copy(fontSize = 11.sp),
                                        color = if (isExpired) AmberResting else SageReady
                                    )
                                    Text(
                                        text = "ACK: ${relay.ackedDeviceIds.size}/${relay.targetDeviceIds.size} · ${relay.dataUri.length / 1024} KB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRelay(summary.household.id, pid) },
                                    enabled = !isBusy,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = TerracottaWarn)
                                }
                            }
                        }
                        summary.requests.forEach { req ->
                            val pid = req.photoId.ifBlank { req.id }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Req (${req.status}) · ${pid.take(14)}",
                                        style = DialInMonoStyle.copy(fontSize = 11.sp),
                                        color = CopperLight
                                    )
                                    Text(
                                        text = "İsteyen cihaz: ${req.requesterDeviceIds.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRequest(summary.household.id, pid) },
                                    enabled = !isBusy,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = TerracottaWarn)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminConfigSection(
    config: AppConfig?,
    isBusy: Boolean,
    onSave: (bannerEnabled: Boolean, bannerMessage: String, maintenanceMode: Boolean, minVersion: String, blockedModelsRaw: String) -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit
) {
    val key = config?.updatedAt?.toDate()?.time ?: 0L
    var bannerEnabled by rememberSaveable(key) { mutableStateOf(config?.bannerEnabled == true) }
    var bannerMessage by rememberSaveable(key) { mutableStateOf(config?.bannerMessage.orEmpty()) }
    var maintenanceMode by rememberSaveable(key) { mutableStateOf(config?.maintenanceMode == true) }
    var minVersion by rememberSaveable(key) { mutableStateOf(config?.minRecommendedVersion.orEmpty()) }
    var blockedModels by rememberSaveable(key) {
        mutableStateOf(config?.blockedGeminiModels?.joinToString(", ").orEmpty())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminSectionCard(title = stringResource(R.string.admin_config_title)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.admin_config_banner_toggle), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = bannerEnabled, onCheckedChange = { bannerEnabled = it })
                }
                OutlinedTextField(
                    value = bannerMessage,
                    onValueChange = { bannerMessage = it.take(240) },
                    label = { Text(stringResource(R.string.admin_config_banner_msg)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.admin_config_maintenance_toggle), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
                }
                OutlinedTextField(
                    value = minVersion,
                    onValueChange = { minVersion = it.take(32) },
                    label = { Text(stringResource(R.string.admin_config_min_version)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = blockedModels,
                    onValueChange = { blockedModels = it.take(600) },
                    label = { Text(stringResource(R.string.admin_config_blocked_models)) },
                    placeholder = { Text("gemini-2.5-flash, gemini-1.5-pro") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.admin_config_live_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = SageReady
                )
                Button(
                    onClick = { onSave(bannerEnabled, bannerMessage, maintenanceMode, minVersion, blockedModels) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("admin_save_config_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
        item {
            AdminSectionCard(title = stringResource(R.string.admin_export_section_title)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportJson,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("JSON")
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CSV")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = EspressoSurface),
        border = BorderStroke(1.dp, EspressoBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = DialInMonoStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), color = CopperLight)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun AdminSectionCard(title: String?, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = EspressoSurface),
        border = BorderStroke(1.dp, EspressoBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!title.isNullOrBlank()) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = CopperLight)
            }
            content()
        }
    }
}

@Composable
internal fun AdminMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = DialInMonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun AdminKeyValueRow(label: String, value: String, highlight: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            style = DialInMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = if (highlight) AmberResting else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun AdminRankingCard(title: String, items: List<LabelCount>, emptyText: String) {
    AdminSectionCard(title = title) {
        if (items.isEmpty()) {
            Text(emptyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            items.forEach { item ->
                AdminKeyValueRow(item.label, "${item.count}×")
            }
        }
    }
}
