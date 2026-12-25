package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.TerracottaWarn
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateState
import com.example.update.ReleaseInfo

@Composable
fun AppUpdateCard(
    currentVersionLabel: String,
    configuredRepoSlug: String,
    isRepoConfigured: Boolean,
    updateState: AppUpdateState,
    onCheckUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit
) {
    val isChecking = updateState is AppUpdateState.Checking
    val availableRelease = when (updateState) {
        is AppUpdateState.Available -> updateState.release
        is AppUpdateState.Error -> updateState.release
        else -> null
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = EspressoSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (availableRelease != null) GoldSweetSpot.copy(alpha = 0.6f) else EspressoBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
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
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = if (availableRelease != null) GoldSweetSpot else CopperLight
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.update_card_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.update_current_version, currentVersionLabel),
                            style = DialInMonoStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (availableRelease != null) {
                    StatusPill(
                        text = stringResource(R.string.update_available_badge, availableRelease.tagName),
                        containerColor = GoldContainer,
                        contentColor = GoldSweetSpot,
                        icon = Icons.Rounded.NewReleases
                    )
                }
            }

            Text(
                text = if (isRepoConfigured) {
                    stringResource(R.string.update_repo_source, configuredRepoSlug)
                } else {
                    stringResource(R.string.update_repo_not_configured)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (updateState) {
                is AppUpdateState.UpToDate -> {
                    Text(
                        text = stringResource(R.string.update_up_to_date, updateState.currentVersionLabel),
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldSweetSpot
                    )
                }
                is AppUpdateState.NotConfigured -> {
                    Text(
                        text = stringResource(R.string.update_error_not_configured),
                        style = MaterialTheme.typography.labelMedium,
                        color = TerracottaWarn
                    )
                }
                is AppUpdateState.Error -> {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.labelMedium,
                        color = TerracottaWarn
                    )
                }
                else -> Unit
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCheckUpdates,
                    enabled = !isChecking,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("check_updates_button")
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = CopperLight,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.update_checking))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.update_check_action))
                    }
                }

                if (availableRelease != null) {
                    val hasDirectApk = availableRelease.hasDirectApkDownload()
                    Button(
                        onClick = onOpenUpdateDialog,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_update_dialog_button")
                    ) {
                        Icon(
                            if (hasDirectApk) Icons.Rounded.Download else Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(
                                if (hasDirectApk) R.string.update_download_apk else R.string.update_open_release_page
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppUpdateDialog(
    currentVersionLabel: String,
    updateState: AppUpdateState,
    onDismiss: () -> Unit,
    onOpenReleasePage: (ReleaseInfo) -> Unit,
    onRetryCheck: () -> Unit
) {
    when (updateState) {
        is AppUpdateState.Available -> {
            val release = updateState.release
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = EspressoSurface,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.NewReleases,
                        contentDescription = null,
                        tint = GoldSweetSpot
                    )
                },
                title = {
                    Text(
                        text = stringResource(R.string.update_available_title, release.tagName),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = stringResource(R.string.update_available_subtitle, currentVersionLabel),
                            style = DialInMonoStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (release.apkFileName.isNotBlank() && release.apkSizeBytes > 0L) {
                            Text(
                                text = "${release.apkFileName} (${AppUpdateManager.formatBytes(release.apkSizeBytes)})",
                                style = DialInMonoStyle.copy(fontSize = 12.sp),
                                color = CopperLight
                            )
                        }
                        Text(
                            text = stringResource(
                                if (release.hasDirectApkDownload()) R.string.update_direct_download_hint
                                else R.string.update_browser_redirect_hint
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = EspressoElevated,
                            border = BorderStroke(1.dp, EspressoBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.update_notes_label),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = CopperLight
                                )
                                Text(
                                    text = release.releaseNotes.ifBlank {
                                        stringResource(R.string.update_notes_empty)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    val hasDirectApk = release.hasDirectApkDownload()
                    Button(
                        onClick = { onOpenReleasePage(release) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_open_release_button")
                    ) {
                        Icon(
                            if (hasDirectApk) Icons.Rounded.Download else Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(
                                if (hasDirectApk) R.string.update_download_apk else R.string.update_open_release_page
                            )
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.update_later))
                    }
                }
            )
        }

        is AppUpdateState.Error -> {
            val rel = updateState.release
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = EspressoSurface,
                title = { Text(stringResource(R.string.update_card_title)) },
                text = { Text(updateState.message, color = TerracottaWarn) },
                confirmButton = {
                    Button(
                        onClick = {
                            if (rel != null) onOpenReleasePage(rel) else onRetryCheck()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = stringResource(
                                when {
                                    rel == null -> R.string.action_retry
                                    rel.hasDirectApkDownload() -> R.string.update_download_apk
                                    else -> R.string.update_open_release_page
                                }
                            )
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            )
        }

        else -> Unit
    }
}
