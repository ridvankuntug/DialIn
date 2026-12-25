package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AppFeedbackItem
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperLight
import com.example.ui.theme.EspressoSurface

@Composable
fun FeedbackDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (category: String, message: String) -> Unit
) {
    var category by rememberSaveable { mutableStateOf(AppFeedbackItem.CATEGORY_BUG) }
    var message by rememberSaveable { mutableStateOf("") }
    val categories = listOf(
        AppFeedbackItem.CATEGORY_BUG to R.string.feedback_cat_bug,
        AppFeedbackItem.CATEGORY_FEATURE to R.string.feedback_cat_feature,
        AppFeedbackItem.CATEGORY_AI to R.string.feedback_cat_ai,
        AppFeedbackItem.CATEGORY_OTHER to R.string.feedback_cat_other
    )
    val canSend = message.trim().length >= 3 && !isBusy

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        containerColor = EspressoSurface,
        title = { Text(stringResource(R.string.feedback_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { (key, labelRes) ->
                        FilterChip(
                            selected = category == key,
                            onClick = { category = key },
                            label = { Text(stringResource(labelRes), maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CopperContainer,
                                selectedLabelColor = CopperLight
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(1000) },
                    label = { Text(stringResource(R.string.feedback_message_label)) },
                    placeholder = { Text(stringResource(R.string.feedback_message_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_message_input")
                )
                Text(
                    text = stringResource(
                        R.string.feedback_meta_note,
                        BuildConfig.VERSION_NAME,
                        "${Build.MANUFACTURER} ${Build.MODEL}".trim()
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(category, message.trim()) },
                enabled = canSend,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("feedback_submit_button")
            ) {
                Text(stringResource(R.string.feedback_send_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
