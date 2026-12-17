package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.livekit.LiveKitConfig
import com.example.ui.components.KsCard
import com.example.ui.components.KsSecondaryButton
import com.example.ui.components.KsSectionLabel
import com.example.ui.components.KsSegmentedControl
import com.example.ui.components.SeemeLogo
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalKsColors
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.ConnectionTestState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    isTestingSpeaker: Boolean,
    appViewModel: AppViewModel,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    currentUserEmail: String? = null,
    onSignOut: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val ksColors = LocalKsColors.current
    val connectionTest by appViewModel.connectionTestState.collectAsStateWithLifecycle()
    var showEditNameDialog by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            appViewModel.pickAndSaveAvatar(context, uri)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        appViewModel.setNotificationsEnabled(granted)
        if (!granted) {
            onShowMessage("Notification permission was denied.")
        }
    }

    fun handleNotificationsToggle(enabled: Boolean) {
        if (!enabled) {
            appViewModel.setNotificationsEnabled(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            appViewModel.setNotificationsEnabled(true)
        }
    }

    val listContent: @Composable (Modifier) -> Unit = { containerModifier ->
        Box(
            modifier = containerModifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (onBack == null) {
                    item {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                // Profile
                item {
                    Column {
                        KsSectionLabel(stringResource(R.string.settings_section_profile))
                        KsCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    UserAvatar(
                                        name = prefs.displayName.ifBlank { "SE" },
                                        avatarPath = prefs.avatarPath,
                                        size = 56.dp,
                                    )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prefs.displayName.ifBlank { "Guest" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_profile_sync_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { showEditNameDialog = true },
                                    modifier = Modifier.testTag("settings_edit_name_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit display name",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                KsSecondaryButton(
                                    text = if (prefs.avatarPath == null) {
                                        stringResource(R.string.onboarding_add_photo)
                                    } else {
                                        stringResource(R.string.onboarding_change_photo)
                                    },
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    modifier = Modifier.testTag("settings_change_photo_button"),
                                )
                                if (prefs.avatarPath != null) {
                                    TextButton(
                                        onClick = { appViewModel.removeAvatar(prefs.avatarPath) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.onboarding_remove_photo),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (currentUserEmail != null || onSignOut != null) {
                item {
                    Column {
                        KsSectionLabel(stringResource(R.string.settings_section_account))
                        KsCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = currentUserEmail?.takeIf { it.isNotBlank() } ?: "Signed in with Google",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (onSignOut != null) {
                                    KsSecondaryButton(
                                        text = stringResource(R.string.settings_sign_out),
                                        icon = Icons.AutoMirrored.Outlined.Logout,
                                        contentColor = ksColors.danger,
                                        borderColor = ksColors.danger,
                                        onClick = { confirmSignOut = true },
                                        modifier = Modifier.testTag("settings_sign_out_button"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Video
            item {
                Column {
                    KsSectionLabel(stringResource(R.string.settings_section_video))
                    KsCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_default_camera),
                                checked = prefs.defaultCameraOn,
                                onCheckedChange = appViewModel::setDefaultCameraOn,
                                testTag = "settings_default_camera_switch",
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_mirror_video),
                                subtitle = "Applies to your front camera preview.",
                                checked = prefs.mirrorVideo,
                                onCheckedChange = appViewModel::setMirrorVideo,
                                testTag = "settings_mirror_video_switch",
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_hd_video),
                                subtitle = "Higher detail when bandwidth allows.",
                                checked = prefs.hdVideo,
                                onCheckedChange = appViewModel::setHdVideo,
                                testTag = "settings_hd_video_switch",
                            )
                        }
                    }
                }
            }

            // Audio
            item {
                Column {
                    KsSectionLabel(stringResource(R.string.settings_section_audio))
                    KsCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_default_mic),
                                checked = prefs.defaultMicOn,
                                onCheckedChange = appViewModel::setDefaultMicOn,
                                testTag = "settings_default_mic_switch",
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_noise_suppression),
                                checked = prefs.noiseSuppression,
                                onCheckedChange = appViewModel::setNoiseSuppression,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_echo_cancellation),
                                checked = prefs.echoCancellation,
                                onCheckedChange = appViewModel::setEchoCancellation,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_speaker_test),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_speaker_test_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                KsSecondaryButton(
                                    text = if (isTestingSpeaker) {
                                        stringResource(R.string.settings_speaker_testing)
                                    } else {
                                        stringResource(R.string.settings_speaker_test_action)
                                    },
                                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                                    enabled = !isTestingSpeaker,
                                    onClick = {
                                        appViewModel.testSpeaker { ok ->
                                            if (!ok) onShowMessage("Could not play test tone.")
                                        }
                                    },
                                    modifier = Modifier.testTag("settings_speaker_test_button"),
                                )
                            }
                        }
                    }
                }
            }

            // General
            item {
                Column {
                    KsSectionLabel(stringResource(R.string.settings_section_general))
                    KsCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_theme),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                val modes = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM)
                                KsSegmentedControl(
                                    options = listOf(
                                        stringResource(R.string.settings_theme_light),
                                        stringResource(R.string.settings_theme_dark),
                                        stringResource(R.string.settings_theme_system),
                                    ),
                                    selectedIndex = modes.indexOf(prefs.themeMode).coerceAtLeast(0),
                                    onSelect = { appViewModel.setThemeMode(modes[it]) },
                                    modifier = Modifier.testTag("settings_theme_selector"),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_language),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.settings_language_english),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_reduce_motion),
                                subtitle = stringResource(R.string.settings_reduce_motion_hint),
                                checked = prefs.reduceMotion,
                                onCheckedChange = appViewModel::setReduceMotion,
                                testTag = "settings_reduce_motion_switch",
                            )
                        }
                    }
                }
            }

            // Notifications
            item {
                Column {
                    KsSectionLabel(stringResource(R.string.settings_section_notifications))
                    KsCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_notifications_enable),
                                checked = prefs.notificationsEnabled,
                                onCheckedChange = ::handleNotificationsToggle,
                                testTag = "settings_notifications_enable_switch",
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_notifications_reminders),
                                subtitle = stringResource(R.string.settings_reminders_hint),
                                checked = prefs.meetingRemindersEnabled && prefs.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && !prefs.notificationsEnabled) handleNotificationsToggle(true)
                                    appViewModel.setMeetingRemindersEnabled(enabled)
                                },
                                testTag = "settings_notifications_reminders_switch",
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_notifications_chat),
                                subtitle = stringResource(R.string.settings_chat_alerts_hint),
                                checked = prefs.chatNotificationsEnabled && prefs.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && !prefs.notificationsEnabled) handleNotificationsToggle(true)
                                    appViewModel.setChatNotificationsEnabled(enabled)
                                },
                                testTag = "settings_notifications_chat_switch",
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsToggleRow(
                                title = stringResource(R.string.settings_autostart_notes),
                                subtitle = "Automatically begin local meeting notes when joining a call.",
                                checked = prefs.autoStartMeetingNotes,
                                onCheckedChange = appViewModel::setAutoStartMeetingNotes,
                                testTag = "settings_autostart_notes_switch",
                            )
                        }
                    }
                }
            }

            // Connection status (read-only; credentials configured via build secrets)
            item {
                val configured = LiveKitConfig.isConfigured
                val dotColor = if (configured) ksColors.success else ksColors.warning
                Column {
                    KsSectionLabel(stringResource(R.string.settings_section_connection))
                    KsCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = LiveKitConfig.statusTitle(),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = LiveKitConfig.statusSummary(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val checks = listOf(
                                "LIVEKIT_URL" to LiveKitConfig.hasValidUrl,
                                "LIVEKIT_API_KEY" to LiveKitConfig.hasApiKey,
                                "LIVEKIT_API_SECRET" to LiveKitConfig.hasApiSecret,
                                "LIVEKIT_TOKEN_ENDPOINT" to LiveKitConfig.hasTokenEndpoint,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                checks.forEach { (label, present) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = if (present) "Set" else "Not set",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (present) ksColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val testState = connectionTest
                            val isTesting = testState is ConnectionTestState.Testing
                            KsSecondaryButton(
                                text = if (isTesting) {
                                    stringResource(R.string.settings_testing_connection)
                                } else {
                                    stringResource(R.string.settings_test_connection)
                                },
                                enabled = !isTesting,
                                onClick = appViewModel::testLiveKitConnection,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_test_connection_button"),
                            )
                            if (testState is ConnectionTestState.Result) {
                                val result = testState.result
                                val latencySuffix = result.latencyMs?.let { " · $it ms" }.orEmpty()
                                Text(
                                    text = "${result.message}$latencySuffix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (result.reachable) ksColors.success else ksColors.danger,
                                    modifier = Modifier.testTag("settings_connection_test_result"),
                                )
                            }
                        }
                    }
                }
            }

            // Legal
            item {
                Column {
                    KsSectionLabel(stringResource(R.string.settings_section_legal))
                    KsCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            SettingsNavRow(
                                title = stringResource(R.string.privacy_policy),
                                icon = Icons.Outlined.PrivacyTip,
                                onClick = onOpenPrivacy,
                                testTag = "settings_privacy_row",
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsNavRow(
                                title = stringResource(R.string.terms_of_service),
                                icon = Icons.Outlined.Description,
                                onClick = onOpenTerms,
                                testTag = "settings_terms_row",
                            )
                        }
                    }
                }
            }

            // About
            item {
                Column {
                    KsSectionLabel(stringResource(R.string.settings_section_about))
                    KsCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            SeemeLogo(size = 40.dp)
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Version ${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(R.string.developer_credit),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (onBack != null) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("settings_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.back),
                                )
                            }
                        },
                        title = {
                            Text(
                                text = stringResource(R.string.settings_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            },
        ) { innerPadding ->
            listContent(Modifier.padding(innerPadding))
        }
    } else {
        listContent(Modifier)
    }

    if (showEditNameDialog) {
        var draft by remember(prefs.displayName) { mutableStateOf(prefs.displayName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Edit display name") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(50) },
                    label = { Text(stringResource(R.string.onboarding_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.trim().isNotEmpty(),
                    onClick = {
                        appViewModel.updateDisplayName(draft.trim())
                        showEditNameDialog = false
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (confirmSignOut && onSignOut != null) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.settings_sign_out_title)) },
            text = { Text(stringResource(R.string.settings_sign_out_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("settings_sign_out_confirm"),
                ) {
                    Text(stringResource(R.string.settings_sign_out), color = ksColors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
