package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.InviteLinkHelper
import com.example.data.model.Household
import com.example.data.model.UiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.DialInMonoStyle
import com.example.ui.theme.EspressoBorder
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoObsidian
import com.example.ui.theme.EspressoSurface
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldSweetSpot
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaWarn
import com.example.ui.viewmodel.BusyAction
import com.example.ui.viewmodel.PendingHouseholdCreation

@Composable
fun HouseholdGateScreen(
    currentUserId: String,
    myHouseholdsState: UiState<List<Household>>,
    pendingInviteCode: String?,
    pendingSharedBrewId: String? = null,
    pendingCreation: PendingHouseholdCreation?,
    busyAction: BusyAction,
    onCreateHousehold: (String) -> Unit,
    onContinueCreationInBackground: () -> Unit,
    onDismissCreationError: () -> Unit,
    onSelectHousehold: (String) -> Unit,
    onDeleteHousehold: (Household) -> Unit,
    onJoinHousehold: (String) -> Unit,
    onConsumePendingInvite: () -> Unit,
    onSignOut: () -> Unit
) {
    var householdName by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf(pendingInviteCode.orEmpty()) }
    var deletingHouse by remember { mutableStateOf<Household?>(null) }

    val isJoining = busyAction == BusyAction.JOINING_HOUSEHOLD
    val isCreating = busyAction == BusyAction.CREATING_HOUSEHOLD
    val isDeleting = busyAction == BusyAction.DELETING_HOUSEHOLD
    val anyBusy = busyAction != BusyAction.NONE

    LaunchedEffect(pendingInviteCode) {
        if (!pendingInviteCode.isNullOrBlank()) {
            inviteCode = pendingInviteCode.uppercase().take(6)
        }
    }

    // Synchronous waiting view when user tapped "Ev Oluştur" and hasn't pressed "Listeye Dön"
    if (pendingCreation != null && pendingCreation.isWaitingOverlayVisible && pendingCreation.errorMessage == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EspressoObsidian)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .testTag("creating_household_overlay"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = EspressoSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(CopperContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            color = CopperLight,
                            strokeWidth = 3.dp
                        )
                    }
                    Text(
                        text = stringResource(R.string.gate_creating_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.gate_creating_desc, pendingCreation.name),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = CopperLight,
                        trackColor = EspressoElevated
                    )
                    OutlinedButton(
                        onClick = onContinueCreationInBackground,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EspressoBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("creating_continue_bg_button")
                    ) {
                        Text(
                            text = stringResource(R.string.gate_creating_continue_bg),
                            color = CopperLight,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoObsidian)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.gate_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.gate_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Active status banner if deleting / joining / background creating
            if (isDeleting) {
                InlineBusyBanner(text = stringResource(R.string.gate_deleting_household))
            } else if (isJoining) {
                InlineBusyBanner(text = stringResource(R.string.gate_joining_household))
            }

            if (pendingCreation != null && !pendingCreation.isWaitingOverlayVisible) {
                if (pendingCreation.errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TerracottaContainer,
                        border = BorderStroke(1.dp, TerracottaWarn.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = TerracottaWarn,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = pendingCreation.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = TerracottaWarn,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissCreationError,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = TerracottaWarn,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CopperContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("pending_creation_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = CopperLight,
                                strokeWidth = 2.5.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.gate_creating_badge),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CopperLight
                                )
                                Text(
                                    text = stringResource(R.string.gate_creating_background_desc, pendingCreation.name),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Existing households list ("Evlerim")
            when (myHouseholdsState) {
                is UiState.Loading -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EspressoSurface,
                        border = BorderStroke(1.dp, EspressoBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = CopperLight,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = stringResource(R.string.gate_my_households_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val houses = myHouseholdsState.data
                    if (houses.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.gate_my_households_title, houses.size),
                                style = MaterialTheme.typography.titleSmall,
                                color = CopperLight
                            )
                            houses.forEach { house ->
                                val isOwner = house.ownerId == currentUserId
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = EspressoSurface,
                                    border = BorderStroke(1.dp, EspressoBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable(enabled = !anyBusy) { onSelectHousehold(house.id) }
                                        .testTag("gate_house_item_${house.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Home,
                                            contentDescription = null,
                                            tint = CopperLight,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = house.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (isOwner) {
                                                    StatusPill(
                                                        text = stringResource(R.string.household_admin_badge),
                                                        containerColor = GoldContainer,
                                                        contentColor = GoldSweetSpot,
                                                        icon = Icons.Rounded.Shield
                                                    )
                                                }
                                            }
                                            Text(
                                                text = house.inviteCode,
                                                style = DialInMonoStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isOwner) {
                                            IconButton(
                                                onClick = { deletingHouse = house },
                                                enabled = !anyBusy,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("gate_delete_house_${house.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = stringResource(R.string.gate_delete_household_cd),
                                                    tint = TerracottaWarn,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                is UiState.Error -> Unit
            }

            if (!pendingInviteCode.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CopperContainer,
                    border = BorderStroke(1.dp, GoldSweetSpot.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = GoldSweetSpot,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.gate_pending_link_detected, pendingInviteCode),
                            style = MaterialTheme.typography.labelLarge,
                            color = CopperLight
                        )
                    }
                }
            } else if (!pendingSharedBrewId.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CopperContainer,
                    border = BorderStroke(1.dp, GoldSweetSpot.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = GoldSweetSpot,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.shared_brew_gate_hint),
                            style = MaterialTheme.typography.labelLarge,
                            color = CopperLight
                        )
                    }
                }
            }

            // Join via Invite Code
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = EspressoSurface),
                border = BorderStroke(
                    width = if (!pendingInviteCode.isNullOrBlank()) 1.5.dp else 1.dp,
                    color = if (!pendingInviteCode.isNullOrBlank()) MaterialTheme.colorScheme.primary else EspressoBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = null,
                            tint = CopperLight,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = stringResource(R.string.gate_join_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.gate_join_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = inviteCode,
                        onValueChange = { raw ->
                            inviteCode = InviteLinkHelper.sanitizeInviteInput(raw)
                        },
                        label = { Text(stringResource(R.string.gate_invite_code_label)) },
                        placeholder = { Text(stringResource(R.string.gate_invite_code_hint)) },
                        singleLine = true,
                        enabled = !anyBusy,
                        textStyle = DialInMonoStyle.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gate_invite_code_input")
                    )
                    Button(
                        onClick = {
                            onJoinHousehold(inviteCode)
                            onConsumePendingInvite()
                        },
                        enabled = !anyBusy && inviteCode.length == 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("gate_join_button")
                    ) {
                        if (isJoining) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.gate_joining_household),
                                style = MaterialTheme.typography.titleSmall
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.gate_join_action),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }

            // Create New Household
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = EspressoSurface),
                border = BorderStroke(1.dp, EspressoBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = stringResource(R.string.gate_create_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.gate_create_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = householdName,
                        onValueChange = { householdName = it.take(60) },
                        label = { Text(stringResource(R.string.gate_household_name_label)) },
                        placeholder = { Text(stringResource(R.string.gate_household_name_hint)) },
                        singleLine = true,
                        enabled = !anyBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gate_household_name_input")
                    )
                    OutlinedButton(
                        onClick = { onCreateHousehold(householdName) },
                        enabled = !anyBusy && householdName.trim().length >= 2,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = CopperLight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("gate_create_button")
                    ) {
                        if (isCreating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = CopperLight,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.gate_creating_badge),
                                style = MaterialTheme.typography.titleSmall
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.gate_create_action),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            TextButton(
                onClick = onSignOut,
                enabled = !isDeleting,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .height(48.dp)
                    .testTag("gate_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.gate_sign_out),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    deletingHouse?.let { house ->
        AlertDialog(
            onDismissRequest = { deletingHouse = null },
            containerColor = EspressoSurface,
            title = { Text(stringResource(R.string.household_delete_confirm_title)) },
            text = { Text(stringResource(R.string.household_delete_confirm_desc, house.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        deletingHouse = null
                        onDeleteHousehold(house)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TerracottaWarn),
                    modifier = Modifier.testTag("gate_confirm_delete_household")
                ) {
                    Text(stringResource(R.string.household_delete_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingHouse = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun InlineBusyBanner(text: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CopperContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = CopperLight,
                strokeWidth = 2.dp
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = CopperLight
            )
        }
    }
}
