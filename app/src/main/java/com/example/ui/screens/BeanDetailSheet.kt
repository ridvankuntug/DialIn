package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
import com.example.ui.theme.CopperPrimary
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoObsidian
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.SageContainer
import com.example.ui.components.AiCoachPanel
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.AiCoachUiState

private enum class ChartMetric { TIME, GRIND, RATING }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeanDetailSheet(
    bean: Bean,
    logs: List<BrewLog>,
    stations: List<BrewStation> = emptyList(),
    activeStation: BrewStation? = null,
    isAiConfigured: Boolean = false,
    coachState: AiCoachUiState = AiCoachUiState.Idle,
    onAskAiCoach: (BrewStation?) -> Unit = {},
    onClearCoach: () -> Unit = {},
    onDismiss: () -> Unit,
    onBrew: () -> Unit = {},
    onRestock: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUnpinSweetSpot: (BrewLog) -> Unit,
    onShareSweetSpot: (log: BrewLog, bean: Bean, station: BrewStation?) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val beanLogs = remember(logs, bean.id) {
        logs.filter { it.beanId == bean.id }
            .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
    }
    val preferredCoachStation = remember(bean, stations, activeStation) {
        stations.firstOrNull { it.id == bean.stationId } ?: activeStation ?: stations.firstOrNull()
    }
    val sweetSpot = remember(beanLogs) { beanLogs.lastOrNull { it.isPinnedSweetSpot } }
    val resting = remember(bean) { DialInEngine.calculateRestingStatus(bean) }
    val estimatedDaysLeft = remember(bean, logs) { HouseholdStatsCalculator.estimateDaysLeftForBean(bean, logs) }
    val shiftSummaries = remember(beanLogs) { DialInEngine.buildShiftSummaries(context, beanLogs) }
    var metric by remember { mutableStateOf(ChartMetric.TIME) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EspressoObsidian,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (bean.hasAnyPhoto()) {
                        SmartPhotoThumbnail(
                            photoId = bean.photoId,
                            legacyPhotoData = bean.photoData,
                            contentDescription = bean.name,
                            size = 64.dp,
                            cornerRadius = 14.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = bean.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${bean.roaster} · ${stringResource(bean.methodEnum().labelRes)} · ${bean.roastDate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (estimatedDaysLeft != null && estimatedDaysLeft > 0) {
                            Text(
                                text = stringResource(
                                    R.string.stats_runout_days_fmt,
                                    DialInEngine.formatNumber(bean.remainingWeightG),
                                    estimatedDaysLeft
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (estimatedDaysLeft <= 4) AmberResting else CopperLight
                            )
                        }
                    }
                }
                StatusPill(
                    text = if (resting.isResting) stringResource(R.string.beans_status_resting, resting.daysLeft)
                    else stringResource(R.string.beans_status_ready),
                    containerColor = if (resting.isResting) AmberContainer else SageContainer,
                    contentColor = if (resting.isResting) AmberResting else SageReady
                )
            }

            TastingNoteReadOnlyPills(notes = bean.expectedTastingNotes)

            if (bean.hasOriginInfo()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = EspressoSurface,
                    border = BorderStroke(1.dp, EspressoBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.beans_origin_section_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = CopperLight
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OriginSpecCell(
                                label = stringResource(R.string.beans_form_region).substringBefore(" ("),
                                value = bean.region,
                                modifier = Modifier.weight(1f)
                            )
                            OriginSpecCell(
                                label = stringResource(R.string.beans_form_variety).substringBefore(" ("),
                                value = bean.variety,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OriginSpecCell(
                                label = stringResource(R.string.beans_form_process).substringBefore(" ("),
                                value = bean.process,
                                modifier = Modifier.weight(1f)
                            )
                            OriginSpecCell(
                                label = stringResource(R.string.beans_form_altitude).substringBefore(" ("),
                                value = bean.altitude,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onBrew,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("detail_brew_bean_button")
                ) {
                    Icon(Icons.Rounded.Coffee, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.beans_brew_action))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRestock,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CopperPrimary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("detail_restock_button")
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = CopperLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.beans_restock_action), color = CopperLight)
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EspressoBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.beans_edit_action), color = MaterialTheme.colorScheme.onSurface)
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("detail_delete_bean_button")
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

            // Pinned Sweet Spot Card at the TOP
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = if (sweetSpot != null) GoldContainer else EspressoSurface,
                border = BorderStroke(
                    1.dp,
                    if (sweetSpot != null) GoldSweetSpot.copy(alpha = 0.65f) else EspressoBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = GoldSweetSpot,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.beans_sweet_spot_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldSweetSpot
                            )
                        }
                        if (sweetSpot != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        val st = stations.firstOrNull { it.id == sweetSpot.stationId }
                                        onShareSweetSpot(sweetSpot, bean, st)
                                    },
                                    modifier = Modifier.testTag("share_sweet_spot_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.action_share),
                                        tint = GoldSweetSpot,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.action_share),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldSweetSpot
                                    )
                                }
                                TextButton(onClick = { onUnpinSweetSpot(sweetSpot) }) {
                                    Text(
                                        text = stringResource(R.string.history_unpin_sweet_spot),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (sweetSpot == null) {
                        Text(
                            text = stringResource(R.string.beans_sweet_spot_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (sweetSpot.hasAnyGrindPhoto()) {
                                SmartPhotoThumbnail(
                                    photoId = sweetSpot.grindPhotoId,
                                    legacyPhotoData = sweetSpot.grindPhotoData,
                                    contentDescription = stringResource(R.string.photo_grind_label),
                                    size = 56.dp,
                                    cornerRadius = 10.dp
                                )
                            }
                            Text(
                                text = "${DialInEngine.formatNumber(sweetSpot.doseG)}g → ${DialInEngine.formatNumber(sweetSpot.yieldG)}g (${DialInEngine.formatRatio(sweetSpot.ratio())}) · ${DialInEngine.formatDuration(sweetSpot.timeSeconds)} · Öğütme ${DialInEngine.formatNumber(sweetSpot.grindSetting)}",
                                style = DialInMonoStyle.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TastingNoteReadOnlyPills(
                                notes = sweetSpot.tastingNotes,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.beans_sweet_spot_by, sweetSpot.brewerName),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            AiCoachPanel(
                isAiConfigured = isAiConfigured,
                coachState = coachState,
                onAskCoach = { onAskAiCoach(preferredCoachStation) },
                onDismiss = onClearCoach,
                buttonTestTag = "bean_detail_ai_coach_button"
            )

            // Dial-In & Taste Shift Chart
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = EspressoSurface,
                border = BorderStroke(1.dp, EspressoBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.beans_chart_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.beans_chart_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ChartMetric.TIME to R.string.beans_chart_mode_time,
                            ChartMetric.GRIND to R.string.beans_chart_mode_grind,
                            ChartMetric.RATING to R.string.beans_chart_mode_rating
                        ).forEach { (m, label) ->
                            FilterChip(
                                selected = metric == m,
                                onClick = { metric = m },
                                label = { Text(stringResource(label)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CopperContainer,
                                    selectedLabelColor = CopperLight
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    if (beanLogs.size < 2) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .background(EspressoElevated, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.beans_chart_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val chartPoints = beanLogs.takeLast(12)
                        val values = chartPoints.map { log ->
                            when (metric) {
                                ChartMetric.TIME -> log.timeSeconds.toFloat()
                                ChartMetric.GRIND -> log.grindSetting.toFloat()
                                ChartMetric.RATING -> log.rating.toFloat()
                            }
                        }
                        val minRaw = when (metric) {
                            ChartMetric.RATING -> 1f
                            else -> (values.minOrNull() ?: 0f)
                        }
                        val maxRaw = when (metric) {
                            ChartMetric.RATING -> 5f
                            else -> (values.maxOrNull() ?: 1f)
                        }
                        val pad = if (maxRaw - minRaw < 1f) 1f else (maxRaw - minRaw) * 0.18f
                        val minVal = (minRaw - pad).coerceAtLeast(0f)
                        val maxVal = maxRaw + pad

                        val targetBand = if (metric == ChartMetric.TIME) {
                            if (bean.methodEnum() == BrewMethod.ESPRESSO) {
                                DialInEngine.ESPRESSO_MIN_TIME.toFloat() to DialInEngine.ESPRESSO_MAX_TIME.toFloat()
                            } else {
                                DialInEngine.FILTER_MIN_TIME.toFloat() to DialInEngine.FILTER_MAX_TIME.toFloat()
                            }
                        } else null

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .background(EspressoElevated, RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 18.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            val span = (maxVal - minVal).coerceAtLeast(0.1f)
                            fun yFor(v: Float): Float = h - ((v - minVal) / span).coerceIn(0f, 1f) * h
                            fun xFor(i: Int): Float =
                                if (chartPoints.size == 1) w / 2f else w * i / (chartPoints.size - 1)

                            // Ideal target zone band for time
                            if (targetBand != null) {
                                val yTop = yFor(targetBand.second)
                                val yBot = yFor(targetBand.first)
                                drawRect(
                                    color = SageReady.copy(alpha = 0.12f),
                                    topLeft = Offset(0f, yTop),
                                    size = androidx.compose.ui.geometry.Size(w, (yBot - yTop).coerceAtLeast(2f))
                                )
                                drawLine(
                                    color = SageReady.copy(alpha = 0.4f),
                                    start = Offset(0f, yTop),
                                    end = Offset(w, yTop),
                                    strokeWidth = 2f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                                )
                                drawLine(
                                    color = SageReady.copy(alpha = 0.4f),
                                    start = Offset(0f, yBot),
                                    end = Offset(w, yBot),
                                    strokeWidth = 2f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                                )
                            }

                            // Connecting trend line
                            val path = Path()
                            values.forEachIndexed { idx, value ->
                                val px = xFor(idx)
                                val py = yFor(value)
                                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                            }
                            drawPath(
                                path = path,
                                color = CopperPrimary,
                                style = Stroke(width = 5f, cap = StrokeCap.Round)
                            )

                            // Points colored by primary tasting note
                            chartPoints.forEachIndexed { idx, log ->
                                val center = Offset(xFor(idx), yFor(values[idx]))
                                val noteColor = log.actualNotesEnum().firstOrNull()?.color ?: CopperLight
                                if (log.isPinnedSweetSpot) {
                                    drawCircle(color = GoldSweetSpot, radius = 15f, center = center)
                                }
                                drawCircle(color = EspressoObsidian, radius = 11f, center = center)
                                drawCircle(color = noteColor, radius = 8f, center = center)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Min: ${DialInEngine.formatNumber(minRaw.toDouble())}",
                                style = DialInMonoStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Maks: ${DialInEngine.formatNumber(maxRaw.toDouble())}",
                                style = DialInMonoStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Cause & Effect Taste Shift Timeline
                        if (shiftSummaries.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.beans_shift_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = CopperLight,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            shiftSummaries.take(5).forEach { shift ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = EspressoElevated,
                                    border = BorderStroke(1.dp, EspressoBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "${shift.fromLabel} → ${shift.toLabel} · ${shift.paramChange}",
                                                style = DialInMonoStyle.copy(fontSize = 11.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = shift.tasteChange,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (shift.ratingDelta != 0) {
                                            val deltaColor = if (shift.ratingDelta > 0) SageReady else TerracottaWarn
                                            val sign = if (shift.ratingDelta > 0) "+" else ""
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "$sign${shift.ratingDelta}",
                                                    style = DialInMonoStyle.copy(fontSize = 12.sp),
                                                    color = deltaColor
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.Star,
                                                    contentDescription = null,
                                                    tint = deltaColor,
                                                    modifier = Modifier.size(13.dp)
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

            Text(
                text = stringResource(R.string.beans_never_deleted_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OriginSpecCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.ifBlank { "—" },
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = if (value.isNotBlank()) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        )
    }
}
