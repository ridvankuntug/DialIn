package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.AdminOverviewMetrics
import com.example.data.model.AdminRegistryEntry
import com.example.data.model.AdminSnapshot
import com.example.data.model.AppFeedbackItem
import com.example.data.model.AppTelemetryEvent
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.DailyTimeSeriesPoint
import com.example.ui.theme.AmberResting
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaWarn

@Composable
internal fun AdminTrendChartCard(
    series7d: List<DailyTimeSeriesPoint>,
    series30d: List<DailyTimeSeriesPoint>
) {
    var rangeDays by rememberSaveable { mutableIntStateOf(7) }
    var metricIndex by rememberSaveable { mutableIntStateOf(0) } // 0=brews, 1=users, 2=aiErrors
    val points = if (rangeDays == 7) series7d else series30d
    val values = remember(points, metricIndex) {
        points.map { p ->
            when (metricIndex) {
                1 -> p.newUsers
                2 -> p.aiErrors
                else -> p.brewLogs
            }
        }
    }
    val total = remember(values) { values.sum() }
    val barColor: Color = when (metricIndex) {
        1 -> SageReady
        2 -> TerracottaWarn
        else -> CopperLight
    }

    AdminSectionCard(title = stringResource(R.string.admin_trend_title)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = rangeDays == 7,
                onClick = { rangeDays = 7 },
                label = { Text("7g") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CopperContainer,
                    selectedLabelColor = CopperLight
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = rangeDays == 30,
                onClick = { rangeDays = 30 },
                label = { Text("30g") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CopperContainer,
                    selectedLabelColor = CopperLight
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val metrics = listOf(
                0 to R.string.admin_kpi_brews,
                1 to R.string.admin_kpi_users,
                2 to R.string.admin_metric_ai_errors
            )
            metrics.forEach { (idx, resId) ->
                FilterChip(
                    selected = metricIndex == idx,
                    onClick = { metricIndex = idx },
                    label = { Text(stringResource(resId), maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Text(
            text = stringResource(R.string.admin_trend_total_fmt, rangeDays, total),
            style = DialInMonoStyle.copy(fontSize = 12.sp),
            color = barColor
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .padding(top = 6.dp)
        ) {
            if (values.isEmpty()) return@Canvas
            val maxVal = (values.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
            val slotW = size.width / values.size.toFloat()
            val barW = (slotW * 0.64f).coerceAtLeast(4f)
            val baselineY = size.height - 4f
            drawLine(
                color = EspressoBorder,
                start = Offset(0f, baselineY),
                end = Offset(size.width, baselineY),
                strokeWidth = 2f
            )
            values.forEachIndexed { idx, v ->
                val frac = v.toFloat() / maxVal
                val h = ((size.height - 14f) * frac).coerceAtLeast(if (v > 0) 6f else 2f)
                val x = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = if (v > 0) barColor else EspressoElevated,
                    topLeft = Offset(x, baselineY - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        if (points.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(points[points.size / 2].label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun AdminAdminsCard(
    admins: List<AdminRegistryEntry>,
    onAddAdmin: (uid: String, email: String, name: String) -> Unit,
    onRemoveAdmin: (uid: String) -> Unit,
    isBusy: Boolean
) {
    var uidInput by rememberSaveable { mutableStateOf("") }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var nameInput by rememberSaveable { mutableStateOf("") }

    AdminSectionCard(title = stringResource(R.string.admin_co_admins_title)) {
        Text(
            text = stringResource(R.string.admin_co_admins_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        admins.forEach { entry ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.displayName.ifBlank { entry.email.ifBlank { entry.uid } },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = entry.uid,
                        style = DialInMonoStyle.copy(fontSize = 11.sp),
                        color = CopperLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { onRemoveAdmin(entry.uid.ifBlank { entry.id }) },
                    enabled = !isBusy,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = TerracottaWarn)
                }
            }
        }
        OutlinedTextField(
            value = uidInput,
            onValueChange = { uidInput = it.take(128) },
            label = { Text("UID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = emailInput,
                onValueChange = { emailInput = it.take(160) },
                label = { Text("E-posta") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it.take(80) },
                label = { Text("Ad") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedButton(
            onClick = {
                if (uidInput.isNotBlank()) {
                    onAddAdmin(uidInput.trim(), emailInput.trim(), nameInput.trim())
                    uidInput = ""
                    emailInput = ""
                    nameInput = ""
                }
            },
            enabled = !isBusy && uidInput.trim().length >= 3,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.admin_add_co_admin))
        }
    }
}

@Composable
internal fun AdminLogsSection(
    snapshot: AdminSnapshot,
    metrics: AdminOverviewMetrics,
    onClearTelemetry: () -> Unit,
    onClearAuditLogs: () -> Unit,
    isBusy: Boolean
) {
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0=telemetry, 1=audit
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    label = { Text("${stringResource(R.string.admin_logs_telemetry)} (${snapshot.telemetry.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CopperContainer,
                        selectedLabelColor = CopperLight
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    label = { Text("${stringResource(R.string.admin_logs_audit)} (${snapshot.auditLogs.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CopperContainer,
                        selectedLabelColor = CopperLight
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        if (mode == 0) {
            item {
                AdminSectionCard(title = stringResource(R.string.admin_telemetry_summary_title)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        AdminMiniStat(stringResource(R.string.admin_metric_ai_errors), "${metrics.aiErrorCount}")
                        AdminMiniStat(stringResource(R.string.admin_metric_ai_fallbacks), "${metrics.aiFallbackCount}")
                        AdminMiniStat(stringResource(R.string.admin_metric_photo_errors), "${metrics.photoErrorCount}")
                    }
                    if (snapshot.telemetry.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearTelemetry,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.admin_clear_logs))
                        }
                    }
                }
            }
            if (metrics.topAiErrors.isNotEmpty()) {
                item { AdminRankingCard(stringResource(R.string.admin_top_ai_errors), metrics.topAiErrors, stringResource(R.string.admin_no_data)) }
            }
            if (metrics.topFallbackModels.isNotEmpty()) {
                item { AdminRankingCard(stringResource(R.string.admin_top_fallbacks), metrics.topFallbackModels, stringResource(R.string.admin_no_data)) }
            }
            if (snapshot.telemetry.isEmpty()) {
                item { AdminSectionCard(null) { Text(stringResource(R.string.admin_no_data), style = MaterialTheme.typography.bodySmall) } }
            } else {
                items(snapshot.telemetry, key = { it.id }) { ev ->
                    val badgeColor = when (ev.type) {
                        AppTelemetryEvent.TYPE_AI_ERROR -> TerracottaWarn
                        AppTelemetryEvent.TYPE_PHOTO_ERROR -> AmberResting
                        else -> CopperLight
                    }
                    AdminSectionCard(null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ev.type, style = DialInMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = badgeColor)
                            Text(
                                ev.createdAt?.toDate()?.time?.let { DialInEngine.formatTimestamp(it) } ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = buildString {
                                append(ev.source)
                                if (ev.provider.isNotBlank()) append(" · ${ev.provider}")
                                if (ev.modelId.isNotBlank()) append(" · ${ev.modelId}")
                                if (ev.fallbackFromModel.isNotBlank()) append(" (from ${ev.fallbackFromModel})")
                                if (ev.httpStatus != null && ev.httpStatus > 0) append(" · HTTP ${ev.httpStatus}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (ev.errorKind.isNotBlank() || ev.detail.isNotBlank()) {
                            Text(
                                text = listOf(ev.errorKind, ev.detail).filter { it.isNotBlank() }.joinToString(" — "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            if (snapshot.auditLogs.isNotEmpty()) {
                item {
                    OutlinedButton(
                        onClick = onClearAuditLogs,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.admin_clear_logs))
                    }
                }
            }
            if (snapshot.auditLogs.isEmpty()) {
                item { AdminSectionCard(null) { Text(stringResource(R.string.admin_no_data), style = MaterialTheme.typography.bodySmall) } }
            } else {
                items(snapshot.auditLogs, key = { it.id }) { lg ->
                    AdminSectionCard(null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(lg.action, style = DialInMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = CopperLight)
                            Text(
                                lg.createdAt?.toDate()?.time?.let { DialInEngine.formatTimestamp(it) } ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(lg.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("${lg.actorEmail} · ${lg.target}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminFeedbackSection(
    items: List<AppFeedbackItem>,
    onToggleStatus: (id: String, newStatus: String) -> Unit,
    onDelete: (id: String) -> Unit,
    isBusy: Boolean
) {
    var statusFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, OPEN, RESOLVED
    val filtered = remember(items, statusFilter) {
        when (statusFilter) {
            AppFeedbackItem.STATUS_OPEN -> items.filter { it.status == AppFeedbackItem.STATUS_OPEN }
            AppFeedbackItem.STATUS_RESOLVED -> items.filter { it.status == AppFeedbackItem.STATUS_RESOLVED }
            else -> items
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "ALL" to stringResource(R.string.beans_filter_all),
                    AppFeedbackItem.STATUS_OPEN to stringResource(R.string.admin_feedback_open),
                    AppFeedbackItem.STATUS_RESOLVED to stringResource(R.string.admin_feedback_resolved)
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CopperContainer,
                            selectedLabelColor = CopperLight
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item { AdminSectionCard(null) { Text(stringResource(R.string.admin_no_data), style = MaterialTheme.typography.bodySmall) } }
        } else {
            items(filtered, key = { it.id }) { fb ->
                val isResolved = fb.status == AppFeedbackItem.STATUS_RESOLVED
                AdminSectionCard(null) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Surface(
                            color = EspressoElevated,
                            border = BorderStroke(1.dp, if (isResolved) SageReady.copy(alpha = 0.5f) else AmberResting.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${fb.category} · ${if (isResolved) "✓" else "AÇIK"}",
                                style = DialInMonoStyle.copy(fontSize = 11.sp),
                                color = if (isResolved) SageReady else AmberResting,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            fb.createdAt?.toDate()?.time?.let { DialInEngine.formatTimestamp(it) } ?: "—",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(fb.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = listOfNotNull(
                            fb.userName.ifBlank { null },
                            fb.userEmail.ifBlank { null },
                            fb.appVersion.takeIf { it.isNotBlank() }?.let { "v$it" },
                            fb.deviceModel.ifBlank { null }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = {
                                onToggleStatus(
                                    fb.id,
                                    if (isResolved) AppFeedbackItem.STATUS_OPEN else AppFeedbackItem.STATUS_RESOLVED
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (isResolved) AmberResting else SageReady)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (isResolved) R.string.admin_feedback_reopen else R.string.admin_feedback_mark_resolved
                                ),
                                maxLines = 1
                            )
                        }
                        IconButton(
                            onClick = { onDelete(fb.id) },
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

@Composable
internal fun AdminEditBeanDialog(
    bean: Bean,
    onDismiss: () -> Unit,
    onSave: (name: String, roaster: String, initialG: Double, remainingG: Double) -> Unit
) {
    var name by rememberSaveable(bean.id) { mutableStateOf(bean.name) }
    var roaster by rememberSaveable(bean.id) { mutableStateOf(bean.roaster) }
    var initialText by rememberSaveable(bean.id) { mutableStateOf(DialInEngine.formatNumber(bean.initialWeightG)) }
    var remainingText by rememberSaveable(bean.id) { mutableStateOf(DialInEngine.formatNumber(bean.remainingWeightG)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        containerColor = EspressoSurface,
        title = { Text(stringResource(R.string.admin_edit_bean_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, label = { Text(stringResource(R.string.beans_form_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = roaster, onValueChange = { roaster = it.take(80) }, label = { Text(stringResource(R.string.beans_form_roaster)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = initialText, onValueChange = { initialText = it }, label = { Text("İlk (g)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = remainingText, onValueChange = { remainingText = it }, label = { Text("Kalan (g)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val initG = DialInEngine.parseDecimalInput(initialText) ?: bean.initialWeightG
                    val remG = DialInEngine.parseDecimalInput(remainingText) ?: bean.remainingWeightG
                    onSave(name.trim(), roaster.trim(), initG.coerceAtLeast(1.0), remG.coerceAtLeast(0.0))
                },
                enabled = name.isNotBlank() && roaster.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
internal fun AdminEditBrewLogDialog(
    log: BrewLog,
    onDismiss: () -> Unit,
    onSave: (rating: Int, notes: String) -> Unit
) {
    var rating by rememberSaveable(log.id) { mutableIntStateOf(log.rating.coerceIn(1, 5)) }
    var notes by rememberSaveable(log.id) { mutableStateOf(log.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        containerColor = EspressoSurface,
        title = { Text(stringResource(R.string.admin_edit_brew_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { star ->
                        FilterChip(
                            selected = rating == star,
                            onClick = { rating = star },
                            label = { Text("$star★") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text(stringResource(R.string.log_notes_label)) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("admin_edit_log_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(rating, notes.trim()) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
