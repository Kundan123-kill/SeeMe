package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.util.MeetingFormatters

@Composable
fun JoinMeetingDialog(
    defaultDisplayName: String,
    isShareScreenMode: Boolean,
    onDismiss: () -> Unit,
    onStartInstantShare: (() -> Unit)? = null,
    onJoin: (meetingId: String, displayName: String, passcode: String, camOff: Boolean, micOff: Boolean) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var displayName by remember(defaultDisplayName) { mutableStateOf(defaultDisplayName) }
    var passcode by remember { mutableStateOf("") }
    var camOff by remember { mutableStateOf(false) }
    var micOff by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val invalidMsg = stringResource(R.string.join_id_invalid)

    fun submit() {
        val id = MeetingFormatters.extractMeetingId(input)
        if (id == null) {
            errorText = invalidMsg
            return
        }
        onJoin(id, displayName.trim().ifEmpty { defaultDisplayName }, passcode.trim(), camOff, micOff)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = if (isShareScreenMode) "Share screen" else stringResource(R.string.join_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isShareScreenMode) {
                        "Start a new room to present immediately, or enter a meeting ID to share there."
                    } else {
                        "Enter a 10-digit meeting ID or paste an invite link."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.join_id_label)) },
                    placeholder = { Text(stringResource(R.string.join_id_placeholder)) },
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_id_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(50) },
                    label = { Text(stringResource(R.string.onboarding_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_name_input"),
                )
                if (!isShareScreenMode) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it.take(16) },
                        label = { Text(stringResource(R.string.join_passcode_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = micOff,
                            onCheckedChange = { micOff = it },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                        )
                        Text(
                            text = "Mute microphone on join",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = camOff,
                            onCheckedChange = { camOff = it },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                        )
                        Text(
                            text = "Turn off camera on join",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                if (isShareScreenMode && onStartInstantShare != null) {
                    KsSecondaryButton(
                        text = "Start new room & share",
                        onClick = onStartInstantShare,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_instant_share_button"),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    KsPrimaryButton(
                        text = if (isShareScreenMode) "Join & share" else stringResource(R.string.join_button),
                        onClick = { submit() },
                        modifier = Modifier.testTag("join_confirm_button"),
                    )
                }
            }
        }
    }
}
