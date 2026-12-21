package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.DialInEngine
import com.example.data.HouseholdStats
import com.example.data.PhotoHelper
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.BrewStation
import com.example.ui.theme.AmberResting
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoObsidian
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.TerracottaWarn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IsoDatePickerField(
    label: String,
    valueIso: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "iso_date_picker_field"
) {
    var showPicker by remember { mutableStateOf(false) }

    Surface(
        onClick = { showPicker = true },
        shape = RoundedCornerShape(12.dp),
        color = EspressoElevated,
        border = BorderStroke(1.dp, EspressoBorder),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = valueIso.ifBlank { DialInEngine.todayIso() },
                    style = DialInMonoStyle.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = stringResource(R.string.date_picker_open),
                tint = CopperLight,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showPicker) {
        val initialMillis = remember(valueIso) { parseIsoToUtcMillis(valueIso) }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(formatUtcMillisToIso(millis))
                        }
                        showPicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun parseIsoToUtcMillis(iso: String): Long? {
    if (!DialInEngine.isValidIsoDate(iso)) return System.currentTimeMillis()
    return runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        sdf.parse(iso)?.time
    }.getOrNull() ?: System.currentTimeMillis()
}

private fun formatUtcMillisToIso(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(millis))
}

@Composable
fun Base64PhotoThumbnail(
    photoData: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    cornerRadius: Dp = 12.dp,
    enableZoom: Boolean = true
) {
    if (photoData.isBlank()) return
    var showZoom by remember { mutableStateOf(false) }

    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = photoData) {
        value = withContext(Dispatchers.Default) {
            PhotoHelper.decodeDataUrlToBitmap(photoData)
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(EspressoElevated)
            .then(
                if (enableZoom && bitmap != null) Modifier.clickable { showZoom = true }
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        val ready = bitmap
        if (ready != null) {
            Image(
                bitmap = ready.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = CopperLight
            )
        }
    }

    if (showZoom && bitmap != null) {
        FullScreenPhotoDialog(
            bitmap = bitmap!!,
            contentDescription = contentDescription,
            onDismiss = { showZoom = false }
        )
    }
}

@Composable
fun FullScreenPhotoDialog(
    bitmap: android.graphics.Bitmap,
    contentDescription: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EspressoObsidian.copy(alpha = 0.96f))
                .clickable(onClick = onDismiss)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 24.dp, end = 8.dp)
                    .size(48.dp)
                    .background(EspressoSurface.copy(alpha = 0.85f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_close),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun PhotoAttachmentRow(
    label: String,
    photoData: String,
    onPhotoChanged: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxDimensionPx: Int = 720,
    testTag: String = "photo_attach_button"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isEncoding by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isEncoding = true
            scope.launch {
                val res = PhotoHelper.encodeUriToDataUrl(context, uri, maxDimensionPx)
                isEncoding = false
                res.onSuccess { encoded ->
                    onPhotoChanged(encoded)
                }.onFailure {
                    onError(context.getString(R.string.photo_encode_error))
                }
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = EspressoElevated,
        border = BorderStroke(1.dp, if (photoData.isNotBlank()) CopperLight.copy(alpha = 0.45f) else EspressoBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (photoData.isNotBlank()) {
                Base64PhotoThumbnail(
                    photoData = photoData,
                    contentDescription = label,
                    size = 48.dp,
                    cornerRadius = 10.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CopperContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (isEncoding) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = CopperLight
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = CopperLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isEncoding) stringResource(R.string.photo_compressing)
                    else if (photoData.isNotBlank()) stringResource(R.string.photo_tap_to_zoom)
                    else stringResource(R.string.photo_picker_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (photoData.isNotBlank()) {
                IconButton(
                    onClick = { onPhotoChanged("") },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.photo_remove),
                        tint = TerracottaWarn,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isEncoding,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EspressoBorder),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
            ) {
                Text(
                    text = stringResource(
                        if (photoData.isNotBlank()) R.string.photo_change
                        else R.string.photo_add
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = CopperLight,
                    maxLines = 1
                )
            }
        }
    }
}

object RecipeShareHelper {
    fun shareRecipe(
        context: Context,
        bean: Bean?,
        station: BrewStation?,
        log: BrewLog
    ) {
        val beanTitle = bean?.let { "${it.name} (${it.roaster})" } ?: "DialIn"
        val stationLine = station?.let {
            "${it.name} · ${it.machineName} / ${it.grinderName}"
        } ?: ""
        val unitLabel = station?.let { context.getString(it.grindUnitEnum().labelRes) } ?: ""
        val tempPart = log.waterTempC?.let { " · ${DialInEngine.formatNumber(it)}°C" } ?: ""
        val notesPart = if (log.tastingNotes.isNotEmpty()) {
            log.tastingNotes.joinToString(", ")
        } else "—"
        val header = if (log.isPinnedSweetSpot) {
            context.getString(R.string.share_sweet_spot_header)
        } else {
            context.getString(R.string.share_recipe_header)
        }
        val body = buildString {
            appendLine(header)
            appendLine(beanTitle)
            if (stationLine.isNotBlank()) appendLine(stationLine)
            appendLine(
                "${DialInEngine.formatNumber(log.doseG)}g → ${DialInEngine.formatNumber(log.yieldG)}g " +
                    "(${DialInEngine.formatRatio(log.ratio())}) · " +
                    "${DialInEngine.formatDuration(log.timeSeconds)} · " +
                    "${DialInEngine.formatNumber(log.grindSetting)} $unitLabel$tempPart".trim()
            )
            appendLine("${context.getString(R.string.share_tasting_prefix)}: $notesPart")
            appendLine("${context.getString(R.string.share_rating_prefix)}: ${log.rating}/5")
            if (log.notes.isNotBlank()) appendLine(log.notes)
        }.trim()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.action_share))
        )
    }
}

@Composable
fun HouseholdStatsCard(
    stats: HouseholdStats,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = EspressoSurface),
        border = BorderStroke(1.dp, EspressoBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = CopperLight,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.stats_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (stats.totalBrews == 0) {
                Text(
                    text = stringResource(R.string.stats_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatMetricTile(
                    label = stringResource(R.string.stats_weekly),
                    primary = stats.weeklyBrews.toString(),
                    secondary = "${DialInEngine.formatNumber(stats.weeklyDoseG)} g",
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = stringResource(R.string.stats_monthly),
                    primary = stats.monthlyBrews.toString(),
                    secondary = "${DialInEngine.formatNumber(stats.monthlyDoseG)} g",
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = stringResource(R.string.stats_total),
                    primary = stats.totalBrews.toString(),
                    secondary = "${DialInEngine.formatNumber(stats.totalDoseG)} g",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = GoldSweetSpot,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.stats_avg_rating,
                            DialInEngine.formatNumber(DialInEngine.roundTo2(stats.averageRating))
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                stats.topBeanName?.let { topName ->
                    Text(
                        text = stringResource(
                            R.string.stats_top_bean,
                            topName,
                            DialInEngine.formatNumber(DialInEngine.roundTo2(stats.topBeanAvgRating))
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldSweetSpot,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            if (stats.memberStats.isNotEmpty()) {
                val maxBrews = stats.memberStats.maxOf { it.brewCount }.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.stats_leaderboard),
                        style = MaterialTheme.typography.labelLarge,
                        color = CopperLight
                    )
                    stats.memberStats.take(5).forEach { member ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(
                                        R.string.stats_member_fmt,
                                        member.brewCount,
                                        DialInEngine.formatNumber(member.totalDoseG)
                                    ),
                                    style = DialInMonoStyle.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { member.brewCount.toFloat() / maxBrews.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = CopperLight,
                                trackColor = EspressoElevated
                            )
                        }
                    }
                }
            }

            val runoutCandidates = stats.beanRunouts.filter { it.estimatedDaysLeft != null }.take(3)
            if (runoutCandidates.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.stats_runout_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = CopperLight
                    )
                    runoutCandidates.forEach { est ->
                        val days = est.estimatedDaysLeft ?: return@forEach
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = est.beanName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    R.string.stats_runout_days_fmt,
                                    DialInEngine.formatNumber(est.remainingG),
                                    days
                                ),
                                style = DialInMonoStyle.copy(fontSize = 11.sp),
                                color = if (days <= 4) AmberResting else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricTile(
    label: String,
    primary: String,
    secondary: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EspressoElevated,
        border = BorderStroke(1.dp, EspressoBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = primary,
                style = DialInMonoStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                color = CopperLight
            )
            Text(
                text = secondary,
                style = DialInMonoStyle.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
