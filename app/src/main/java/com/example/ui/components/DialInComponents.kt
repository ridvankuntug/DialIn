package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DialInEngine
import com.example.data.model.PerkUpFlavorCatalog
import com.example.data.model.TastingNote
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.LastSavedFeedback
import kotlin.math.abs

@Composable
fun NumericStepperCard(
    label: String,
    value: Double,
    unitSuffix: String,
    onValueChange: (Double) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    minValue: Double = 0.0,
    maxValue: Double = 5000.0,
    allowDecimals: Boolean = true,
    helperBadge: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    tagPrefix: String = "stepper"
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    fun formatForDisplay(v: Double): String =
        if (allowDecimals) DialInEngine.formatNumber(v)
        else kotlin.math.round(v).toInt().toString()

    var isFocused by remember { mutableStateOf(false) }
    var textState by remember { mutableStateOf(formatForDisplay(value)) }

    // Keep text synchronized when external actions (buttons, copy-last, sweet spot) update value.
    LaunchedEffect(value, isFocused) {
        val parsed = DialInEngine.parseDecimalInput(textState)
        if (!isFocused || parsed == null || abs(parsed - value) >= 0.005) {
            if (!isFocused) {
                textState = formatForDisplay(value)
            } else if (parsed != null && abs(parsed - value) >= 0.005) {
                textState = formatForDisplay(value)
            }
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = EspressoSurface,
        border = BorderStroke(
            if (isFocused) 1.5.dp else 1.dp,
            if (isFocused) accentColor else EspressoBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Label + unit pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (unitSuffix.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EspressoElevated
                    ) {
                        Text(
                            text = unitSuffix,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Row 2: Full-width editable numeric input (never clips decimals)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = EspressoElevated,
                border = BorderStroke(
                    1.dp,
                    if (isFocused) accentColor.copy(alpha = 0.75f) else EspressoBorder
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BasicTextField(
                        value = textState,
                        onValueChange = { raw ->
                            val clean = DialInEngine.sanitizeDecimalInput(raw, allowDecimals)
                                .take(if (allowDecimals) 8 else 4)
                            textState = clean
                            val parsed = DialInEngine.parseDecimalInput(clean)
                            if (parsed != null) {
                                val next = if (allowDecimals) {
                                    DialInEngine.roundTo2(parsed.coerceIn(minValue, maxValue))
                                } else {
                                    kotlin.math.round(parsed).coerceIn(minValue, maxValue)
                                }
                                onValueChange(next)
                            }
                        },
                        singleLine = true,
                        textStyle = DialInMonoStyle.copy(
                            fontSize = 23.sp,
                            lineHeight = 28.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(accentColor),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (allowDecimals) KeyboardType.Decimal else KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val parsed = DialInEngine.parseDecimalInput(textState)
                                val committed = if (parsed != null) {
                                    if (allowDecimals) DialInEngine.roundTo2(parsed.coerceIn(minValue, maxValue))
                                    else kotlin.math.round(parsed).coerceIn(minValue, maxValue)
                                } else value
                                onValueChange(committed)
                                textState = formatForDisplay(committed)
                                focusManager.clearFocus()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { state ->
                                if (isFocused && !state.isFocused) {
                                    val parsed = DialInEngine.parseDecimalInput(textState)
                                    val committed = if (parsed != null) {
                                        if (allowDecimals) DialInEngine.roundTo2(parsed.coerceIn(minValue, maxValue))
                                        else kotlin.math.round(parsed).coerceIn(minValue, maxValue)
                                    } else value
                                    onValueChange(committed)
                                    textState = formatForDisplay(committed)
                                }
                                isFocused = state.isFocused
                            }
                            .testTag("${tagPrefix}_input")
                    )
                    if (!helperBadge.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = helperBadge,
                            style = DialInMonoStyle.copy(fontSize = 11.sp),
                            color = accentColor,
                            maxLines = 1
                        )
                    }
                }
            }

            // Row 3: Spacious thumb-friendly - / + buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        focusManager.clearFocus()
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDecrement()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${tagPrefix}_dec"),
                    shape = RoundedCornerShape(12.dp),
                    color = EspressoElevated,
                    border = BorderStroke(1.dp, EspressoBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "$label azalt",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Surface(
                    onClick = {
                        focusManager.clearFocus()
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onIncrement()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${tagPrefix}_inc"),
                    shape = RoundedCornerShape(12.dp),
                    color = CopperContainer,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "$label artır",
                            tint = CopperLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TastingNoteSelector(
    selectedNotes: Set<String>,
    onToggle: (String) -> Unit,
    expectedReference: Set<String> = emptySet(),
    maxSelection: Int = PerkUpFlavorCatalog.MAX_SELECTED_NOTES,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var showPerkUp by remember { mutableStateOf(false) }
    val coreKeys = remember { TastingNote.orderedList().map { it.key }.toSet() }
    val selectedAromas = selectedNotes.filter { it !in coreKeys }
    val expectedAromas = expectedReference.filter { it !in coreKeys }
    val isAtLimit = selectedNotes.size >= maxSelection

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.notes_core_section_title),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TastingNote.orderedList().forEach { note ->
                val isSelected = note.key in selectedNotes
                val isExpected = note.key in expectedReference
                NoteSelectChip(
                    label = stringResource(note.labelRes),
                    color = note.color,
                    isSelected = isSelected,
                    isExpected = isExpected,
                    enabled = isSelected || !isAtLimit,
                    tag = "tasting_chip_${note.key}",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggle(note.key)
                    }
                )
            }
        }

        // Expandable PerkUp Coffee specialty aroma notes
        Surface(
            onClick = { showPerkUp = !showPerkUp },
            shape = RoundedCornerShape(12.dp),
            color = EspressoElevated,
            border = BorderStroke(1.dp, if (selectedAromas.isNotEmpty()) CopperLight.copy(alpha = 0.45f) else EspressoBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("toggle_perkup_notes")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = CopperLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (showPerkUp) {
                            stringResource(R.string.notes_perkup_hide)
                        } else {
                            stringResource(R.string.notes_perkup_show, PerkUpFlavorCatalog.aromaNotes.size)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = CopperLight
                    )
                }
                Icon(
                    imageVector = if (showPerkUp) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Always keep selected or expected aroma notes visible when collapsed
        if (!showPerkUp && (selectedAromas.isNotEmpty() || expectedAromas.isNotEmpty())) {
            val previewAromas = (selectedAromas + expectedAromas).distinct()
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                previewAromas.forEach { aroma ->
                    val isSelected = aroma in selectedNotes
                    val isExpected = aroma in expectedReference
                    NoteSelectChip(
                        label = aroma,
                        color = PerkUpFlavorCatalog.colorForAroma(aroma),
                        isSelected = isSelected,
                        isExpected = isExpected,
                        enabled = isSelected || !isAtLimit,
                        tag = "tasting_aroma_$aroma",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggle(aroma)
                        }
                    )
                }
            }
        }

        AnimatedVisibility(visible = showPerkUp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.notes_perkup_section_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PerkUpFlavorCatalog.aromaNotes.forEach { aroma ->
                        val isSelected = aroma in selectedNotes
                        val isExpected = aroma in expectedReference
                        NoteSelectChip(
                            label = aroma,
                            color = PerkUpFlavorCatalog.colorForAroma(aroma),
                            isSelected = isSelected,
                            isExpected = isExpected,
                            enabled = isSelected || !isAtLimit,
                            tag = "tasting_aroma_$aroma",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggle(aroma)
                            }
                        )
                    }
                }
            }
        }

        if (isAtLimit) {
            Text(
                text = stringResource(R.string.notes_max_limit_hint, maxSelection),
                style = MaterialTheme.typography.labelSmall,
                color = CopperLight
            )
        }
    }
}

@Composable
private fun NoteSelectChip(
    label: String,
    color: Color,
    isSelected: Boolean,
    isExpected: Boolean,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val bg = when {
        isSelected -> color.copy(alpha = 0.24f)
        else -> EspressoSurface
    }
    val border = when {
        isSelected -> color
        isExpected -> color.copy(alpha = 0.55f)
        else -> EspressoBorder
    }
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isSelected || isExpected) color else color.copy(alpha = 0.45f))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onSurface
                    enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                },
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TastingNoteReadOnlyPills(
    notes: List<String>,
    emptyText: String = "—",
    modifier: Modifier = Modifier
) {
    if (notes.isEmpty()) {
        Text(
            text = emptyText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        return
    }
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        notes.forEach { raw ->
            val core = TastingNote.fromKey(raw)
            val label = if (core != null) stringResource(core.labelRes) else raw
            val color = core?.color ?: PerkUpFlavorCatalog.colorForAroma(raw)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = color.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun StarRatingRow(
    rating: Int,
    onRatingChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        (1..5).forEach { value ->
            val filled = value <= rating
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRatingChange(value)
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("rating_star_$value")
            ) {
                Icon(
                    imageVector = if (filled) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    contentDescription = "$value yıldız",
                    tint = if (filled) GoldSweetSpot else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MemberAvatar(
    displayName: String,
    photoUrl: String?,
    sizeDp: Int = 40,
    modifier: Modifier = Modifier
) {
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "B"
    if (!photoUrl.isNullOrBlank()) {
        AsyncImage(
            model = photoUrl,
            contentDescription = displayName,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(CopperContainer)
        )
    } else {
        Box(
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(CopperContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleSmall,
                color = CopperLight
            )
        }
    }
}

@Composable
fun DialInFeedbackCard(
    feedback: LastSavedFeedback?,
    onPinSweetSpot: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = feedback != null,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
            slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { it / 3 }
    ) {
        feedback ?: return@AnimatedVisibility
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CopperContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = CopperLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.log_saved_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = CopperLight
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = feedback.recommendation.message,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )

                val maintText = feedback.maintenanceDueSummary?.takeIf { it.isNotBlank() }
                    ?: if (feedback.maintenanceDueCount != null && feedback.maintenanceThreshold != null) {
                        stringResource(
                            R.string.log_maintenance_alert,
                            feedback.maintenanceDueCount,
                            feedback.maintenanceThreshold
                        )
                    } else null
                if (maintText != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TerracottaContainer,
                        border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = TerracottaWarn,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = maintText,
                                style = MaterialTheme.typography.labelMedium,
                                color = TerracottaWarn
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (feedback.isPinned) {
                        StatusPill(
                            text = stringResource(R.string.log_sweet_spot_pinned),
                            containerColor = GoldContainer,
                            contentColor = GoldSweetSpot,
                            icon = Icons.Rounded.PushPin
                        )
                    } else {
                        TextButton(
                            onClick = onPinSweetSpot,
                            modifier = Modifier.testTag("feedback_pin_sweet_spot")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = GoldSweetSpot,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.log_pin_sweet_spot),
                                color = GoldSweetSpot
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyActionCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = EspressoSurface,
        border = BorderStroke(1.dp, EspressoBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(CopperContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CopperLight,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("empty_state_action")
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}
