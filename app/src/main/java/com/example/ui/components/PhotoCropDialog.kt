package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.NormalizedCropRect
import com.example.data.PhotoHelper
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoObsidian
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.TerracottaWarn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

private enum class CropDragMode {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM,
    MOVE
}

@Composable
fun PhotoCropDialog(
    sourceFile: File,
    isProcessing: Boolean = false,
    onCancel: () -> Unit,
    onUseFull: (rotationDegrees: Int) -> Unit,
    onConfirmCrop: (cropRect: NormalizedCropRect, rotationDegrees: Int) -> Unit
) {
    val fileKey = sourceFile.absolutePath
    var baseBitmap by remember(fileKey) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(fileKey) { mutableStateOf(false) }
    var rotationDegrees by rememberSaveable(fileKey) { mutableIntStateOf(0) }

    var cropLeft by rememberSaveable(fileKey) { mutableFloatStateOf(0f) }
    var cropTop by rememberSaveable(fileKey) { mutableFloatStateOf(0f) }
    var cropRight by rememberSaveable(fileKey) { mutableFloatStateOf(1f) }
    var cropBottom by rememberSaveable(fileKey) { mutableFloatStateOf(1f) }

    LaunchedEffect(fileKey) {
        loadFailed = false
        val loaded = PhotoHelper.loadPreviewBitmapFromFile(sourceFile)
        if (loaded == null) {
            loadFailed = true
        } else {
            baseBitmap = loaded
        }
    }

    var displayBitmap by remember(fileKey) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(baseBitmap, rotationDegrees) {
        val base = baseBitmap ?: run {
            displayBitmap = null
            return@LaunchedEffect
        }
        val normRot = ((rotationDegrees % 360) + 360) % 360
        displayBitmap = if (normRot == 0) {
            base
        } else {
            withContext(Dispatchers.Default) {
                runCatching { PhotoHelper.rotateBitmap(base, normRot.toFloat()) }.getOrDefault(base)
            }
        }
    }

    val activeRect = NormalizedCropRect(cropLeft, cropTop, cropRight, cropBottom).normalized()

    fun applyRect(rect: NormalizedCropRect) {
        val n = rect.normalized()
        cropLeft = n.left
        cropTop = n.top
        cropRight = n.right
        cropBottom = n.bottom
    }

    Dialog(
        onDismissRequest = { if (!isProcessing) onCancel() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("photo_crop_dialog"),
            color = EspressoObsidian
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onCancel,
                        enabled = !isProcessing,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("photo_crop_cancel")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_cancel),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.photo_crop_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.photo_crop_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            rotationDegrees = (rotationDegrees + 90) % 360
                            applyRect(NormalizedCropRect.FULL)
                        },
                        enabled = !isProcessing && displayBitmap != null,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("photo_crop_rotate")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RotateRight,
                            contentDescription = stringResource(R.string.photo_crop_rotate),
                            tint = CopperLight
                        )
                    }
                }

                // Crop Stage
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = displayBitmap
                    when {
                        loadFailed -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.photo_encode_error),
                                    color = TerracottaWarn,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                OutlinedButton(
                                    onClick = onCancel,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.action_close))
                                }
                            }
                        }
                        bmp == null -> {
                            CircularProgressIndicator(color = CopperLight)
                        }
                        else -> {
                            val density = LocalDensity.current
                            val containerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                            val containerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                            val imgRect = remember(containerW, containerH, bmp.width, bmp.height) {
                                computeFitRect(
                                    containerWidth = containerW,
                                    containerHeight = containerH,
                                    imageWidth = bmp.width.toFloat(),
                                    imageHeight = bmp.height.toFloat()
                                )
                            }
                            val touchRadiusPx = with(density) { 28.dp.toPx() }
                            val edgeSlopPx = with(density) { 22.dp.toPx() }
                            val borderWidthPx = with(density) { 2.dp.toPx() }
                            val guideWidthPx = with(density) { 1.dp.toPx() }
                            val cornerThicknessPx = with(density) { 4.dp.toPx() }
                            val cornerLenPx = with(density) { 22.dp.toPx() }
                            val copperColor = CopperLight

                            var dragMode by remember { mutableStateOf(CropDragMode.NONE) }
                            val imageBitmap = remember(bmp) { bmp.asImageBitmap() }

                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    bitmap = imageBitmap,
                                    contentDescription = stringResource(R.string.photo_crop_title),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("photo_crop_canvas")
                                        .pointerInput(imgRect, isProcessing) {
                                            if (isProcessing) return@pointerInput
                                            detectDragGestures(
                                                onDragStart = { start ->
                                                    val leftPx = imgRect.left + cropLeft * imgRect.width
                                                    val topPx = imgRect.top + cropTop * imgRect.height
                                                    val rightPx = imgRect.left + cropRight * imgRect.width
                                                    val bottomPx = imgRect.top + cropBottom * imgRect.height
                                                    dragMode = resolveDragMode(
                                                        point = start,
                                                        left = leftPx,
                                                        top = topPx,
                                                        right = rightPx,
                                                        bottom = bottomPx,
                                                        cornerRadius = touchRadiusPx,
                                                        edgeSlop = edgeSlopPx
                                                    )
                                                },
                                                onDragEnd = { dragMode = CropDragMode.NONE },
                                                onDragCancel = { dragMode = CropDragMode.NONE },
                                                onDrag = { change, dragAmount ->
                                                    if (dragMode == CropDragMode.NONE) return@detectDragGestures
                                                    change.consume()
                                                    val dx = dragAmount.x / imgRect.width.coerceAtLeast(1f)
                                                    val dy = dragAmount.y / imgRect.height.coerceAtLeast(1f)
                                                    val minSize = NormalizedCropRect.MIN_SIZE
                                                    when (dragMode) {
                                                        CropDragMode.TOP_LEFT -> {
                                                            cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSize)
                                                            cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSize)
                                                        }
                                                        CropDragMode.TOP_RIGHT -> {
                                                            cropRight = (cropRight + dx).coerceIn(cropLeft + minSize, 1f)
                                                            cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSize)
                                                        }
                                                        CropDragMode.BOTTOM_LEFT -> {
                                                            cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSize)
                                                            cropBottom = (cropBottom + dy).coerceIn(cropTop + minSize, 1f)
                                                        }
                                                        CropDragMode.BOTTOM_RIGHT -> {
                                                            cropRight = (cropRight + dx).coerceIn(cropLeft + minSize, 1f)
                                                            cropBottom = (cropBottom + dy).coerceIn(cropTop + minSize, 1f)
                                                        }
                                                        CropDragMode.LEFT -> {
                                                            cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSize)
                                                        }
                                                        CropDragMode.RIGHT -> {
                                                            cropRight = (cropRight + dx).coerceIn(cropLeft + minSize, 1f)
                                                        }
                                                        CropDragMode.TOP -> {
                                                            cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSize)
                                                        }
                                                        CropDragMode.BOTTOM -> {
                                                            cropBottom = (cropBottom + dy).coerceIn(cropTop + minSize, 1f)
                                                        }
                                                        CropDragMode.MOVE -> {
                                                            val w = cropRight - cropLeft
                                                            val h = cropBottom - cropTop
                                                            val newL = (cropLeft + dx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
                                                            val newT = (cropTop + dy).coerceIn(0f, (1f - h).coerceAtLeast(0f))
                                                            cropLeft = newL
                                                            cropTop = newT
                                                            cropRight = newL + w
                                                            cropBottom = newT + h
                                                        }
                                                        CropDragMode.NONE -> Unit
                                                    }
                                                }
                                            )
                                        }
                                ) {
                                    val fitRect = computeFitRect(
                                        containerWidth = size.width,
                                        containerHeight = size.height,
                                        imageWidth = bmp.width.toFloat(),
                                        imageHeight = bmp.height.toFloat()
                                    )
                                    val l = fitRect.left + cropLeft * fitRect.width
                                    val t = fitRect.top + cropTop * fitRect.height
                                    val r = fitRect.left + cropRight * fitRect.width
                                    val b = fitRect.top + cropBottom * fitRect.height
                                    val cropW = (r - l).coerceAtLeast(1f)
                                    val cropH = (b - t).coerceAtLeast(1f)

                                    val scrim = Color.Black.copy(alpha = 0.62f)
                                    // Top, bottom, left, right scrims around the crop window
                                    drawRect(scrim, Offset(fitRect.left, fitRect.top), Size(fitRect.width, (t - fitRect.top).coerceAtLeast(0f)))
                                    drawRect(scrim, Offset(fitRect.left, b), Size(fitRect.width, (fitRect.bottom - b).coerceAtLeast(0f)))
                                    drawRect(scrim, Offset(fitRect.left, t), Size((l - fitRect.left).coerceAtLeast(0f), cropH))
                                    drawRect(scrim, Offset(r, t), Size((fitRect.right - r).coerceAtLeast(0f), cropH))

                                    // Rule of thirds grid
                                    val thirdW = cropW / 3f
                                    val thirdH = cropH / 3f
                                    val gridColor = Color.White.copy(alpha = 0.35f)
                                    drawLine(gridColor, Offset(l + thirdW, t), Offset(l + thirdW, b), strokeWidth = guideWidthPx)
                                    drawLine(gridColor, Offset(l + thirdW * 2f, t), Offset(l + thirdW * 2f, b), strokeWidth = guideWidthPx)
                                    drawLine(gridColor, Offset(l, t + thirdH), Offset(r, t + thirdH), strokeWidth = guideWidthPx)
                                    drawLine(gridColor, Offset(l, t + thirdH * 2f), Offset(r, t + thirdH * 2f), strokeWidth = guideWidthPx)

                                    // Border frame
                                    drawRect(
                                        color = copperColor,
                                        topLeft = Offset(l, t),
                                        size = Size(cropW, cropH),
                                        style = Stroke(width = borderWidthPx)
                                    )

                                    // L-shaped corner handles
                                    val len = min(cornerLenPx, min(cropW, cropH) / 2.2f)
                                    val handleColor = Color.White
                                    // Top-left
                                    drawLine(handleColor, Offset(l, t), Offset(l + len, t), strokeWidth = cornerThicknessPx)
                                    drawLine(handleColor, Offset(l, t), Offset(l, t + len), strokeWidth = cornerThicknessPx)
                                    // Top-right
                                    drawLine(handleColor, Offset(r, t), Offset(r - len, t), strokeWidth = cornerThicknessPx)
                                    drawLine(handleColor, Offset(r, t), Offset(r, t + len), strokeWidth = cornerThicknessPx)
                                    // Bottom-left
                                    drawLine(handleColor, Offset(l, b), Offset(l + len, b), strokeWidth = cornerThicknessPx)
                                    drawLine(handleColor, Offset(l, b), Offset(l, b - len), strokeWidth = cornerThicknessPx)
                                    // Bottom-right
                                    drawLine(handleColor, Offset(r, b), Offset(r - len, b), strokeWidth = cornerThicknessPx)
                                    drawLine(handleColor, Offset(r, b), Offset(r, b - len), strokeWidth = cornerThicknessPx)
                                }
                            }
                        }
                    }
                }

                // Quick aspect presets
                if (displayBitmap != null) {
                    val bmp = displayBitmap!!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val chipColors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CopperContainer,
                            selectedLabelColor = CopperLight
                        )
                        FilterChip(
                            selected = activeRect.isFullImage(),
                            onClick = { applyRect(NormalizedCropRect.FULL) },
                            enabled = !isProcessing,
                            label = { Text(stringResource(R.string.photo_crop_preset_full)) },
                            colors = chipColors,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                applyRect(NormalizedCropRect.centeredAspect(bmp.width, bmp.height, 1f))
                            },
                            enabled = !isProcessing,
                            label = { Text("1:1") },
                            colors = chipColors,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                applyRect(NormalizedCropRect.centeredAspect(bmp.width, bmp.height, 4f / 3f))
                            },
                            enabled = !isProcessing,
                            label = { Text("4:3") },
                            colors = chipColors,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                applyRect(NormalizedCropRect.centeredAspect(bmp.width, bmp.height, 3f / 4f))
                            },
                            enabled = !isProcessing,
                            label = { Text("3:4") },
                            colors = chipColors,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                // Bottom actions
                Surface(
                    color = EspressoSurface,
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onUseFull(rotationDegrees) },
                            enabled = !isProcessing && displayBitmap != null,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, EspressoBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("photo_crop_use_full")
                        ) {
                            Text(
                                text = stringResource(R.string.photo_crop_use_full),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Button(
                            onClick = { onConfirmCrop(activeRect, rotationDegrees) },
                            enabled = !isProcessing && displayBitmap != null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("photo_crop_confirm")
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Crop,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.photo_crop_apply),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun computeFitRect(
    containerWidth: Float,
    containerHeight: Float,
    imageWidth: Float,
    imageHeight: Float
): Rect {
    if (containerWidth <= 0f || containerHeight <= 0f || imageWidth <= 0f || imageHeight <= 0f) {
        return Rect(0f, 0f, 1f, 1f)
    }
    val scale = min(containerWidth / imageWidth, containerHeight / imageHeight)
    val drawW = imageWidth * scale
    val drawH = imageHeight * scale
    val left = (containerWidth - drawW) / 2f
    val top = (containerHeight - drawH) / 2f
    return Rect(left, top, left + drawW, top + drawH)
}

private fun resolveDragMode(
    point: Offset,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    cornerRadius: Float,
    edgeSlop: Float
): CropDragMode {
    val corners = listOf(
        CropDragMode.TOP_LEFT to Offset(left, top),
        CropDragMode.TOP_RIGHT to Offset(right, top),
        CropDragMode.BOTTOM_LEFT to Offset(left, bottom),
        CropDragMode.BOTTOM_RIGHT to Offset(right, bottom)
    )
    val nearestCorner = corners.minByOrNull { (_, pos) -> hypot(point.x - pos.x, point.y - pos.y) }
    if (nearestCorner != null && hypot(point.x - nearestCorner.second.x, point.y - nearestCorner.second.y) <= cornerRadius) {
        return nearestCorner.first
    }
    if (point.y in (top - edgeSlop)..(bottom + edgeSlop)) {
        if (abs(point.x - left) <= edgeSlop) return CropDragMode.LEFT
        if (abs(point.x - right) <= edgeSlop) return CropDragMode.RIGHT
    }
    if (point.x in (left - edgeSlop)..(right + edgeSlop)) {
        if (abs(point.y - top) <= edgeSlop) return CropDragMode.TOP
        if (abs(point.y - bottom) <= edgeSlop) return CropDragMode.BOTTOM
    }
    if (point.x in left..right && point.y in top..bottom) {
        return CropDragMode.MOVE
    }
    return CropDragMode.NONE
}
