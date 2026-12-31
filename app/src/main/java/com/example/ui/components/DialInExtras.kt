package com.example.ui.components

import android.content.ClipData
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
import com.example.data.NormalizedCropRect
import com.example.data.PhotoHelper
import com.example.data.TelemetryRecorder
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
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.FileProvider
import com.example.data.LocalPhotoStore
import com.example.data.PhotoRelayPolicy
import com.example.data.model.PhotoRelayDoc
import com.example.data.model.PhotoRequestDoc
import com.example.data.model.PhotoVisualState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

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


data class DialInPhotoEnv(
    val householdId: String = "",
    val localPhotoStore: LocalPhotoStore? = null,
    val relaysById: Map<String, PhotoRelayDoc> = emptyMap(),
    val requestsById: Map<String, PhotoRequestDoc> = emptyMap(),
    val localVersion: Int = 0,
    val onRetryPhotoRequest: (String) -> Unit = {}
) {
    fun resolveState(photoId: String, legacyPhotoData: String): PhotoVisualState =
        PhotoRelayPolicy.resolveVisualState(
            photoId = photoId,
            legacyPhotoData = legacyPhotoData,
            hasLocalFile = photoId.isNotBlank() && localPhotoStore?.hasPhoto(photoId) == true,
            relay = relaysById[photoId],
            request = requestsById[photoId]
        )
}

val LocalDialInPhotoEnv = compositionLocalOf { DialInPhotoEnv() }

@Composable
fun SmartPhotoThumbnail(
    photoId: String,
    legacyPhotoData: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    cornerRadius: Dp = 12.dp,
    enableZoom: Boolean = true,
    onRetryRequest: ((String) -> Unit)? = null
) {
    val env = LocalDialInPhotoEnv.current
    val visualState = remember(photoId, legacyPhotoData, env.localVersion, env.relaysById, env.requestsById, env.localPhotoStore) {
        env.resolveState(photoId, legacyPhotoData)
    }
    if (visualState == PhotoVisualState.NONE) return

    var showZoom by remember { mutableStateOf(false) }
    val hasLocal = remember(photoId, env.localVersion, env.localPhotoStore) {
        photoId.isNotBlank() && env.localPhotoStore?.hasPhoto(photoId) == true
    }

    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = photoId,
        key2 = legacyPhotoData,
        key3 = hasLocal
    ) {
        value = when {
            hasLocal -> env.localPhotoStore?.loadBitmap(photoId)
            legacyPhotoData.isNotBlank() -> {
                withContext(Dispatchers.Default) {
                    PhotoHelper.decodeDataUrlToBitmap(legacyPhotoData)
                }
            }
            else -> null
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val syncingCd = stringResource(R.string.photo_syncing_cd)
    val unavailableCd = stringResource(R.string.photo_unavailable_cd)
    val ready = bitmap

    val clickMod = when {
        ready != null && enableZoom -> Modifier.clickable { showZoom = true }
        visualState == PhotoVisualState.UNAVAILABLE && photoId.isNotBlank() -> Modifier.clickable {
            (onRetryRequest ?: env.onRetryPhotoRequest).invoke(photoId)
        }
        else -> Modifier
    }

    val baseModifier = if (ready != null && enableZoom || (visualState == PhotoVisualState.UNAVAILABLE && photoId.isNotBlank())) {
        modifier
            .minimumInteractiveComponentSize()
            .size(size)
    } else {
        modifier.size(size)
    }

    Box(
        modifier = baseModifier
            .clip(shape)
            .background(EspressoElevated)
            .then(clickMod)
            .semantics {
                if (ready == null) {
                    this.contentDescription = when (visualState) {
                        PhotoVisualState.SYNCING -> syncingCd
                        PhotoVisualState.UNAVAILABLE -> unavailableCd
                        else -> contentDescription
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (ready != null) {
            Image(
                bitmap = ready.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (visualState == PhotoVisualState.UNAVAILABLE) {
            Icon(
                imageVector = Icons.Rounded.HideImage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size((size * 0.42f).coerceIn(18.dp, 28.dp))
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Photo,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size((size * 0.44f).coerceIn(18.dp, 30.dp))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(EspressoObsidian.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = CopperLight
                )
            }
        }
    }

    if (showZoom && ready != null) {
        FullScreenPhotoDialog(
            bitmap = ready,
            contentDescription = contentDescription,
            onDismiss = { showZoom = false }
        )
    }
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
    SmartPhotoThumbnail(
        photoId = "",
        legacyPhotoData = photoData,
        contentDescription = contentDescription,
        modifier = modifier,
        size = size,
        cornerRadius = cornerRadius,
        enableZoom = enableZoom
    )
}

@Composable
fun FullScreenPhotoDialog(
    bitmap: Bitmap,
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

private class TakePictureWithGrants : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent {
        return super.createIntent(context, input).apply {
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("photo", input)
        }
    }
}

@Composable
fun PhotoAttachmentRow(
    label: String,
    photoId: String,
    legacyPhotoData: String,
    onPhotoChanged: (newPhotoId: String, newLegacyPhotoData: String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxDimensionPx: Int = 720,
    testTag: String = "photo_attach_button"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val env = LocalDialInPhotoEnv.current
    var isEncoding by remember { mutableStateOf(false) }
    var inlineError by remember { mutableStateOf<String?>(null) }
    val cameraPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("dialin_pending_camera", Context.MODE_PRIVATE)
    }
    var pendingCameraPath by rememberSaveable(testTag) {
        mutableStateOf(cameraPrefs.getString(testTag, null))
    }
    val cropPrefKey = "crop_$testTag"
    var pendingCropPath by rememberSaveable(testTag) {
        mutableStateOf(
            cameraPrefs.getString(cropPrefKey, null)?.takeIf { File(it).exists() }
        )
    }
    var isSavingCrop by remember { mutableStateOf(false) }

    val visualState = remember(photoId, legacyPhotoData, env.localVersion, env.relaysById, env.requestsById, env.localPhotoStore) {
        env.resolveState(photoId, legacyPhotoData)
    }
    val hasPhoto = photoId.isNotBlank() || legacyPhotoData.isNotBlank()

    fun reportError(msg: String) {
        inlineError = msg
        onError(msg)
    }

    fun clearPendingCropFile(deleteFile: Boolean = true) {
        val current = pendingCropPath ?: cameraPrefs.getString(cropPrefKey, null)
        pendingCropPath = null
        cameraPrefs.edit().remove(cropPrefKey).apply()
        if (deleteFile && !current.isNullOrBlank()) {
            runCatching { File(current).delete() }
        }
    }

    fun openCropForUri(uri: Uri, tempCameraFile: File? = null) {
        inlineError = null
        isEncoding = true
        scope.launch {
            try {
                val res = PhotoHelper.prepareCropTempFile(
                    context = context,
                    uri = uri,
                    deleteSourceFile = tempCameraFile
                )
                res.onSuccess { cropFile ->
                    clearPendingCropFile(deleteFile = true)
                    pendingCropPath = cropFile.absolutePath
                    cameraPrefs.edit().putString(cropPrefKey, cropFile.absolutePath).apply()
                }.onFailure { err ->
                    TelemetryRecorder.recordPhotoError("crop_prepare_$testTag", err.javaClass.simpleName)
                    reportError(context.getString(R.string.photo_encode_error))
                }
            } finally {
                isEncoding = false
            }
        }
    }

    fun finalizeCropFile(
        cropFile: File,
        cropRect: NormalizedCropRect,
        rotationDegrees: Int
    ) {
        inlineError = null
        isSavingCrop = true
        isEncoding = true
        scope.launch {
            try {
                val res = PhotoHelper.encodeCroppedFileToJpegBytes(
                    file = cropFile,
                    cropRect = cropRect,
                    rotationDegrees = rotationDegrees,
                    maxDimensionPx = maxDimensionPx
                )
                res.onSuccess { bytes ->
                    val store = env.localPhotoStore
                    if (store != null) {
                        val newId = store.generatePhotoId()
                        val saved = withContext(Dispatchers.IO) {
                            store.savePhotoBytes(
                                photoId = newId,
                                bytes = bytes,
                                householdId = env.householdId.takeIf { it.isNotBlank() }
                            )
                        }
                        if (saved) {
                            onPhotoChanged(newId, "")
                            clearPendingCropFile(deleteFile = true)
                        } else {
                            TelemetryRecorder.recordPhotoError("crop_save_$testTag", "save_bytes_false")
                            reportError(context.getString(R.string.photo_encode_error))
                        }
                    } else {
                        val encoded = PhotoHelper.encodeBytesToDataUrl(bytes)
                        onPhotoChanged("", encoded)
                        clearPendingCropFile(deleteFile = true)
                    }
                }.onFailure { err ->
                    TelemetryRecorder.recordPhotoError("crop_encode_$testTag", err.javaClass.simpleName)
                    reportError(context.getString(R.string.photo_encode_error))
                }
            } finally {
                isSavingCrop = false
                isEncoding = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            openCropForUri(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = TakePictureWithGrants()
    ) { success ->
        val path = pendingCameraPath ?: cameraPrefs.getString(testTag, null)
        pendingCameraPath = null
        cameraPrefs.edit().remove(testTag).apply()
        val file = path?.let(::File)
        if (success && file != null && file.exists() && file.length() > 0L) {
            openCropForUri(Uri.fromFile(file), tempCameraFile = file)
        } else if (file != null) {
            runCatching { file.delete() }
        }
    }

    fun launchCamera() {
        inlineError = null
        val camResult = runCatching {
            val camDir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
            val tempFile = File(camDir, "cap_${UUID.randomUUID()}.jpg")
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, tempFile)
            pendingCameraPath = tempFile.absolutePath
            cameraPrefs.edit().putString(testTag, tempFile.absolutePath).apply()
            cameraLauncher.launch(contentUri)
        }
        camResult.onFailure {
            pendingCameraPath = null
            cameraPrefs.edit().remove(testTag).apply()
            reportError(context.getString(R.string.photo_camera_launch_error))
        }
    }

    pendingCropPath?.let(::File)?.takeIf { it.exists() }?.let { cropFile ->
        PhotoCropDialog(
            sourceFile = cropFile,
            isProcessing = isSavingCrop,
            onCancel = { clearPendingCropFile(deleteFile = true) },
            onUseFull = { rotation ->
                finalizeCropFile(cropFile, NormalizedCropRect.FULL, rotation)
            },
            onConfirmCrop = { rect, rotation ->
                finalizeCropFile(cropFile, rect, rotation)
            }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            shape = RoundedCornerShape(14.dp),
            color = EspressoElevated,
            border = BorderStroke(1.dp, if (hasPhoto) CopperLight.copy(alpha = 0.45f) else EspressoBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (hasPhoto && !isEncoding) {
                        SmartPhotoThumbnail(
                            photoId = photoId,
                            legacyPhotoData = legacyPhotoData,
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
                            text = when {
                                isEncoding -> stringResource(R.string.photo_compressing)
                                visualState == PhotoVisualState.SYNCING -> stringResource(R.string.photo_syncing_cd)
                                visualState == PhotoVisualState.UNAVAILABLE -> stringResource(R.string.photo_unavailable_cd)
                                hasPhoto -> stringResource(R.string.photo_tap_to_zoom)
                                else -> stringResource(R.string.photo_picker_hint)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (hasPhoto) {
                        IconButton(
                            onClick = {
                                inlineError = null
                                onPhotoChanged("", "")
                            },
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
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { launchCamera() },
                        enabled = !isEncoding,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CopperLight.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${testTag}_camera")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = null,
                            tint = CopperLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.photo_action_camera),
                            style = MaterialTheme.typography.labelMedium,
                            color = CopperLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            inlineError = null
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isEncoding,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EspressoBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${testTag}_gallery")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.photo_action_gallery),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        inlineError?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.labelSmall,
                color = TerracottaWarn,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.photo_local_storage_notice),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

object RecipeShareHelper {
    fun buildShareBody(
        context: Context,
        bean: Bean?,
        station: BrewStation?,
        log: BrewLog,
        shareUrl: String? = null
    ): String {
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
        return buildString {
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
            if (!shareUrl.isNullOrBlank()) {
                appendLine()
                appendLine("${context.getString(R.string.share_recipe_link_prefix)}: $shareUrl")
            }
        }.trim()
    }

    fun shareRecipe(
        context: Context,
        bean: Bean?,
        station: BrewStation?,
        log: BrewLog,
        shareUrl: String? = null
    ) {
        val body = buildShareBody(
            context = context,
            bean = bean,
            station = station,
            log = log,
            shareUrl = shareUrl
        )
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
