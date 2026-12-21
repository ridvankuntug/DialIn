package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.HouseholdStatsCalculator
import com.example.data.InviteLinkHelper
import com.example.data.model.Bean
import com.example.data.model.BrewLog
import com.example.data.model.Household
import com.example.data.model.HouseholdMember
import com.example.data.model.UserProfile
import com.example.ui.components.AppUpdateCard
import com.example.ui.components.HouseholdStatsCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.StatusPill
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
import com.example.ui.viewmodel.BusyAction
import com.example.update.AppUpdateState

@Composable
fun HouseholdScreen(
    currentUserId: String,
    profile: UserProfile?,
    household: Household,
    members: List<HouseholdMember>,
    beans: List<Bean> = emptyList(),
    brewLogs: List<BrewLog> = emptyList(),
    isBusy: Boolean,
    busyAction: BusyAction,
    currentVersionLabel: String,
    configuredRepoSlug: String,
    isUpdateRepoConfigured: Boolean,
    updateState: AppUpdateState,
    onCheckUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onRegenerateCode: () -> Unit,
    onRemoveMember: (String) -> Unit,
    onBlockMember: (String) -> Unit,
    onUnblockMember: (String) -> Unit,
    onSwitchHousehold: (String) -> Unit,
    onLeaveHousehold: () -> Unit,
    onDeleteHousehold: () -> Unit,
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isAdmin = household.ownerId == currentUserId
    val deepLink = InviteLinkHelper.buildShareUrl(household.inviteCode)

    var showRotateConfirm by remember { mutableStateOf(false) }
    var removingMember by remember { mutableStateOf<HouseholdMember?>(null) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var switchCodeInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.household_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Profile Summary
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
                    if (isAdmin) {
                        StatusPill(
                            text = stringResource(R.string.household_admin_badge),
                            containerColor = GoldContainer,
                            contentColor = GoldSweetSpot,
                            icon = Icons.Rounded.Shield
                        )
                    }
                }
            }
        }

        // Household Consumption & Barista Stats
        item {
            val stats = remember(brewLogs, beans) {
                HouseholdStatsCalculator.calculate(brewLogs, beans)
            }
            HouseholdStatsCard(stats = stats)
        }

        // Invite Code & Deep Link Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = EspressoSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = household.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.household_invite_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isAdmin) {
                            TextButton(
                                onClick = { showRotateConfirm = true },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("rotate_invite_code_button")
                            ) {
                                if (busyAction == BusyAction.ROTATING_CODE) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = CopperLight,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.household_regenerate_code))
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EspressoElevated,
                        border = BorderStroke(1.dp, EspressoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = household.inviteCode,
                                style = DialInMonoStyle.copy(
                                    fontSize = 32.sp,
                                    letterSpacing = 6.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CopperLight
                            )
                            Text(
                                text = deepLink,
                                style = DialInMonoStyle.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "DialIn Code", household.inviteCode)
                                onShowMessage(context.getString(R.string.household_code_copied))
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EspressoBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("copy_invite_code_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.household_copy_code), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "DialIn Link", deepLink)
                                onShowMessage(context.getString(R.string.household_link_copied))
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EspressoBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("copy_invite_link_button")
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.household_copy_link), maxLines = 1)
                        }
                    }

                    Button(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    context.getString(R.string.household_share_text, household.inviteCode, deepLink)
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.household_share)))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("share_invite_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.household_share))
                    }
                }
            }
        }

        // Members List
        item {
            Text(
                text = stringResource(R.string.household_members_title, members.size),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(members, key = { it.uid }) { member ->
            val isOwnerRow = member.uid == household.ownerId
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EspressoSurface,
                border = BorderStroke(1.dp, EspressoBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemberAvatar(displayName = member.displayName, photoUrl = member.photoUrl, sizeDp = 40)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = member.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isOwnerRow) {
                            Text(
                                text = stringResource(R.string.household_admin_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldSweetSpot
                            )
                        }
                    }
                    if (isAdmin && !isOwnerRow) {
                        TextButton(
                            onClick = { removingMember = member },
                            enabled = !isBusy,
                            colors = ButtonDefaults.textButtonColors(contentColor = TerracottaWarn),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("remove_member_${member.uid}")
                        ) {
                            Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.household_remove_member), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Blocked list for admin
        if (isAdmin && household.blockedIds.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.household_blocked_title, household.blockedIds.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = TerracottaWarn
                )
            }
            items(household.blockedIds, key = { "blocked_$it" }) { blockedUid ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TerracottaContainer,
                    border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = blockedUid.take(14) + "…",
                            style = DialInMonoStyle.copy(fontSize = 12.sp),
                            color = TerracottaWarn
                        )
                        TextButton(onClick = { onUnblockMember(blockedUid) }) {
                            Text(stringResource(R.string.household_unblock), color = CopperLight)
                        }
                    }
                }
            }
        }

        // Switch Household
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = EspressoSurface),
                border = BorderStroke(1.dp, EspressoBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.household_switch_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = switchCodeInput,
                            onValueChange = { raw ->
                                switchCodeInput = InviteLinkHelper.sanitizeInviteInput(raw)
                            },
                            label = { Text(stringResource(R.string.gate_invite_code_label)) },
                            singleLine = true,
                            textStyle = DialInMonoStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onSwitchHousehold(switchCodeInput)
                                switchCodeInput = ""
                            },
                            enabled = !isBusy && switchCodeInput.length == 6,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            if (busyAction == BusyAction.JOINING_HOUSEHOLD) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(stringResource(R.string.gate_join_action))
                            }
                        }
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
                        modifier = Modifier.testTag("change_language_button")
                    ) {
                        Text(stringResource(R.string.household_language_change), color = CopperLight)
                    }
                }
            }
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

        // Leave / Return & Sign Out
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (isAdmin) onLeaveHousehold() else showLeaveConfirm = true
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EspressoBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("leave_household_button")
                ) {
                    Text(
                        text = stringResource(
                            if (isAdmin) R.string.household_back_to_list else R.string.household_leave
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = TerracottaWarn,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.household_sign_out), color = TerracottaWarn)
                }
            }
        }

        // Delete Household (Admin / Owner only)
        if (isAdmin) {
            item {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = TerracottaContainer.copy(alpha = 0.45f),
                        contentColor = TerracottaWarn
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("delete_household_button")
                ) {
                    if (busyAction == BusyAction.DELETING_HOUSEHOLD) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = TerracottaWarn,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.gate_deleting_household))
                    } else {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = TerracottaWarn,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.household_delete))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        } else {
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showRotateConfirm) {
        AlertDialog(
            onDismissRequest = { showRotateConfirm = false },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.household_regenerate_confirm_title)) },
            text = { Text(stringResource(R.string.household_regenerate_confirm_desc)) },
            confirmButton = {
                Button(onClick = {
                    showRotateConfirm = false
                    onRegenerateCode()
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showRotateConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    removingMember?.let { member ->
        AlertDialog(
            onDismissRequest = { removingMember = null },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.household_member_action_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = stringResource(R.string.household_member_action_desc, member.displayName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onRemoveMember(member.uid)
                                removingMember = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("confirm_remove_only_${member.uid}"),
                            border = BorderStroke(1.dp, CopperLight.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CopperLight)
                        ) {
                            Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.household_remove_only))
                        }
                        Button(
                            onClick = {
                                onBlockMember(member.uid)
                                removingMember = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("confirm_remove_and_block_${member.uid}"),
                            colors = ButtonDefaults.buttonColors(containerColor = TerracottaWarn)
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.household_block_member))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { removingMember = null },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("cancel_remove_member")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.household_leave_confirm_title)) },
            text = { Text(stringResource(R.string.household_leave_confirm_desc)) },
            confirmButton = {
                Button(onClick = {
                    showLeaveConfirm = false
                    onLeaveHousehold()
                }) { Text(stringResource(R.string.household_leave)) }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.household_delete_confirm_title)) },
            text = { Text(stringResource(R.string.household_delete_confirm_desc, household.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteHousehold()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TerracottaWarn),
                    modifier = Modifier.testTag("confirm_delete_household_button")
                ) { Text(stringResource(R.string.household_delete_confirm_action)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
