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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.LocalKsColors
import com.example.util.InviteCodeGenerator

@Composable
fun ShareCodeDialog(
    title: String,
    itemLabel: String,
    currentCode: String?,
    isOwner: Boolean,
    isBusy: Boolean,
    onGenerate: () -> Unit,
    onRevoke: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ksColors = LocalKsColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.share_code_hint, itemLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!currentCode.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ksColors.surfaceSubtle,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = currentCode,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 4.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                                .testTag("share_code_value"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        KsPrimaryButton(
                            text = stringResource(R.string.share_code_copy),
                            icon = Icons.Outlined.ContentCopy,
                            enabled = !isBusy,
                            onClick = { onCopy(currentCode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_code_copy_button"),
                        )
                        KsSecondaryButton(
                            text = stringResource(R.string.share),
                            icon = Icons.Outlined.Share,
                            enabled = !isBusy,
                            onClick = { onShare(currentCode) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (isOwner) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(enabled = !isBusy, onClick = onGenerate) {
                                Text(stringResource(R.string.share_code_regenerate), color = AccentBlue)
                            }
                            TextButton(enabled = !isBusy, onClick = onRevoke) {
                                Text(stringResource(R.string.share_code_revoke), color = ksColors.danger)
                            }
                        }
                    }
                } else if (isOwner) {
                    Spacer(modifier = Modifier.height(2.dp))
                    KsPrimaryButton(
                        text = stringResource(R.string.share_code_generate),
                        icon = Icons.Outlined.Key,
                        loading = isBusy,
                        fullWidthRadius = true,
                        onClick = onGenerate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_code_generate_button"),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.share_code_owner_only),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.done))
            }
        },
    )
}

@Composable
fun JoinByCodeDialog(
    title: String,
    hint: String,
    isBusy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    val valid = InviteCodeGenerator.isValid(code)

    fun trigger() {
        if (valid && !isBusy) onSubmit(code)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { raw ->
                        code = InviteCodeGenerator.normalize(raw)
                        if (errorMessage != null) onClearError()
                    },
                    label = { Text(stringResource(R.string.join_code_label)) },
                    placeholder = { Text("ABC234") },
                    singleLine = true,
                    isError = errorMessage != null,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp,
                    ),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { trigger() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_code_input"),
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalKsColors.current.danger,
                    )
                }
            }
        },
        confirmButton = {
            KsPrimaryButton(
                text = stringResource(R.string.join_button),
                enabled = valid,
                loading = isBusy,
                onClick = ::trigger,
                modifier = Modifier.testTag("join_code_submit"),
            )
        },
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
