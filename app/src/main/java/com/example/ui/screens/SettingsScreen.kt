package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiProvider
import com.example.data.MaintenanceNotificationHelper
import com.example.data.model.UserProfile
import com.example.ui.components.AiSettingsCard
import com.example.ui.components.AppUpdateCard
import com.example.ui.components.FeedbackDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.SageReady
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.ByokSettingsUiState
import com.example.update.AppUpdateState

@Composable
fun SettingsScreen(
    profile: UserProfile?,
    isBusy: Boolean,
    aiSettingsState: ByokSettingsUiState,
    onSelectAiProvider: (AiProvider) -> Unit,
    onFetchAiModels: (AiProvider, String, String, String, (String) -> Unit) -> Unit,
    onSaveAndTestAi: (AiProvider, String, String, String, String) -> Unit,
    onClearAiProvider: (AiProvider) -> Unit,
    currentVersionLabel: String,
    configuredRepoSlug: String,
    isUpdateRepoConfigured: Boolean,
    updateState: AppUpdateState,
    onCheckUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    isAppAdmin: Boolean = false,
    onOpenAdminPanel: () -> Unit = {},
    onSubmitFeedback: (category: String, message: String, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var notificationsGranted by remember {
        mutableStateOf(MaintenanceNotificationHelper.hasNotificationPermission(context))
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        onShowMessage(
            context.getString(
                if (granted) R.string.maint_notif_enabled_msg
                else R.string.maint_notif_denied_msg
            )
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Account / Profile Summary (household-independent)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = EspressoSurface),
                border = BorderStroke(1.dp, EspressoBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MemberAvatar(
                        displayName = profile?.displayName ?: "Barista",
                        photoUrl = profile?.photoUrl,
                        sizeDp = 50
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName.orEmpty().ifBlank { stringResource(R.string.unknown_brewer) },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!profile?.email.isNullOrBlank()) {
                            Text(
                                text = profile?.email.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Admin Panel Entry (strictly visible only to verified owner email)
        if (isAppAdmin) {
            item {
                Surface(
                    onClick = onOpenAdminPanel,
                    shape = RoundedCornerShape(16.dp),
                    color = EspressoSurface,
                    border = BorderStroke(1.dp, CopperLight.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("open_admin_panel_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = CopperLight
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.admin_panel_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = CopperLight
                            )
                            Text(
                                text = stringResource(R.string.admin_panel_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = stringResource(R.string.admin_open_action),
                            style = MaterialTheme.typography.labelLarge,
                            color = CopperLight
                        )
                    }
                }
            }
        }

        // Maintenance Notifications Setting (moved from Station tab)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EspressoSurface,
                border = BorderStroke(
                    1.dp,
                    if (notificationsGranted) SageReady.copy(alpha = 0.45f) else EspressoBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (notificationsGranted) Icons.Rounded.NotificationsActive
                            else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = if (notificationsGranted) SageReady else CopperLight
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.maint_notif_toggle_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    if (notificationsGranted) R.string.maint_notif_toggle_on
                                    else R.string.maint_notif_toggle_off
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                } else {
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("enable_maint_notifications_button")
                    ) {
                        Text(
                            text = stringResource(
                                if (notificationsGranted) R.string.settings_manage_action
                                else R.string.maint_notif_enable_action
                            ),
                            color = CopperLight
                        )
                    }
                }
            }
        }

        // Language Settings (TR / EN via Android App Locale)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EspressoSurface,
                border = BorderStroke(1.dp, EspressoBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = CopperLight)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.household_language_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.household_language_value),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            } else {
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("change_language_button")
                    ) {
                        Text(stringResource(R.string.household_language_change), color = CopperLight)
                    }
                }
            }
        }

        // Multi-provider BYOK AI Settings
        item {
            AiSettingsCard(
                state = aiSettingsState,
                onSelectProvider = onSelectAiProvider,
                onFetchModels = onFetchAiModels,
                onSaveAndTest = onSaveAndTestAi,
                onClearProvider = onClearAiProvider
            )
        }

        // In-App Update Card (GitHub Releases)
        item {
            AppUpdateCard(
                currentVersionLabel = currentVersionLabel,
                configuredRepoSlug = configuredRepoSlug,
                isRepoConfigured = isUpdateRepoConfigured,
                updateState = updateState,
                onCheckUpdates = onCheckUpdates,
                onOpenUpdateDialog = onOpenUpdateDialog
            )
        }

        // Feedback / Bug Report
        item {
            Surface(
                onClick = { showFeedbackDialog = true },
                shape = RoundedCornerShape(16.dp),
                color = EspressoSurface,
                border = BorderStroke(1.dp, EspressoBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("open_feedback_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Feedback, contentDescription = null, tint = CopperLight)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.feedback_entry_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.feedback_entry_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = stringResource(R.string.feedback_send_action),
                        style = MaterialTheme.typography.labelLarge,
                        color = CopperLight
                    )
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = TerracottaWarn,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.household_sign_out), color = TerracottaWarn)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showFeedbackDialog) {
        FeedbackDialog(
            isBusy = isBusy,
            onDismiss = { showFeedbackDialog = false },
            onSubmit = { cat, msg ->
                onSubmitFeedback(cat, msg) {
                    showFeedbackDialog = false
                }
            }
        )
    }
}
