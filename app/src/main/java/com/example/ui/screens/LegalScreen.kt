package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.KsCard

private data class LegalSection(
    val heading: String,
    val body: String,
)

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    LegalDocumentScreen(
        title = stringResource(R.string.privacy_policy),
        updated = "Last updated: December 16, 2026",
        intro = "SEEME, developed by Kundan Sharma, is built to keep your personal workspace on your own device. There are no user accounts, no advertising networks, and no third-party analytics trackers inside this app.",
        sections = listOf(
            LegalSection(
                heading = "1. Information Stored Locally on Your Device",
                body = "Your display name, optional profile photo, presence status, audio/video/notification preferences, theme setting, scheduled meetings, calendar items, past meeting log, team chat conversations, attached files, documents, whiteboards, meeting notes, and saved in-meeting chat history are stored exclusively in local storage on your device using Android Room and DataStore. Uninstalling the app or deleting items inside the app removes that local copy.",
            ),
            LegalSection(
                heading = "2. Real-Time Meeting Media and Signaling",
                body = "When you join a live meeting connected to a configured LiveKit server, your device uses your display name, a randomly generated local participant identifier, and the 10-digit meeting ID to obtain a short-lived room access token (from your configured token endpoint, or signed locally in direct prototype builds). During an active call, live audio, video, screen-share streams, in-meeting chat messages, hand-raise states, and reactions pass through the LiveKit server to reach other participants in that room. SEEME itself does not record calls.",
            ),
            LegalSection(
                heading = "3. Device Permissions",
                body = "SEEME requests permissions only when you use the feature that needs them:\n• Camera: captures your video feed during pre-join preview and active meetings.\n• Microphone: captures your voice, measures the pre-join input meter, and powers optional live captions.\n• Screen capture (MediaProjection): shares your screen or a selected app window only after you approve the Android system prompt.\n• Notifications: displays the required ongoing indicator while screen sharing is active and respects your notification toggles in Settings.\n• Photos and files: avatars and chat images use the Android Photo Picker, and file attachments use the Android system document picker without broad storage permissions.",
            ),
            LegalSection(
                heading = "4. Optional Live Captions and Meeting Notes",
                body = "If you turn on live captions during a meeting, SEEME delegates speech recognition to your device's configured Android speech recognition service. Captions appear on screen during the call and are only appended to your local Meeting Notes if you explicitly start notes and enable the \"Use live captions as transcript\" option.",
            ),
            LegalSection(
                heading = "5. No Ads, Tracking, or Data Sales",
                body = "SEEME contains no advertisements, no behavioral profiling, no telemetry SDKs, and no third-party analytics. We do not sell, rent, or trade your personal information.",
            ),
            LegalSection(
                heading = "6. Self-Hosted and Custom Server Infrastructure",
                body = "If you or your organization connects SEEME to a LiveKit Cloud deployment or self-hosted token server, network traffic passes through that operator's infrastructure in accordance with their privacy policy and security configuration. When configured with a token server (recommended for release builds), API secrets used to sign LiveKit tokens stay strictly on the server and are never stored inside the Android app. Optional direct prototype builds bundle configured LiveKit credentials inside the app for private testing only and must not be distributed publicly.",
            ),
            LegalSection(
                heading = "7. Your Controls and Contact",
                body = "You can update your display name, change your status, replace or remove your avatar, delete individual meetings, chats, documents, whiteboards, or meeting notes, or revoke Android permissions at any time from Settings. For questions regarding this Privacy Policy, please contact the developer, Kundan Sharma, through the distribution channel where you obtained SEEME.",
            ),
        ),
        onBack = onBack,
    )
}

@Composable
fun TermsOfServiceScreen(onBack: () -> Unit) {
    LegalDocumentScreen(
        title = stringResource(R.string.terms_of_service),
        updated = "Last updated: December 16, 2026",
        intro = "By installing or using SEEME (developed by Kundan Sharma), you agree to these Terms of Service. Please read them carefully before starting or joining a meeting.",
        sections = listOf(
            LegalSection(
                heading = "1. Description of the Service",
                body = "SEEME is a unified workspace and video meeting app that lets you create instant 10-digit meeting rooms, schedule meetings with calendar (.ics) exports, join meetings via ID or link, organize local team chats, draft rich-text documents, sketch whiteboards with PNG export, save local meeting notes, and communicate using video, audio, screen sharing, reactions, and text chat over LiveKit infrastructure.",
            ),
            LegalSection(
                heading = "2. Acceptable Use",
                body = "You are responsible for your conduct and for any audio, video, screen content, files, or text messages you share in a meeting. You agree not to use SEEME to violate applicable laws, harass or impersonate others, transmit unlawful or harmful material, disrupt LiveKit servers or other participants' sessions, or attempt to bypass meeting passcodes, locks, or waiting rooms.",
            ),
            LegalSection(
                heading = "3. Host Responsibilities",
                body = "The person who creates a meeting acts as its host and may use controls such as muting participants, removing participants, enabling a waiting room, locking the meeting, or ending the meeting for everyone. Hosts are responsible for sharing meeting IDs, invite links, and passcodes only with intended participants.",
            ),
            LegalSection(
                heading = "4. Recording and Consent",
                body = "SEEME does not include built-in cloud recording. If any participant uses external tools, device-level screen recording, or saved caption transcripts to capture a meeting, they are solely responsible for informing other participants and obtaining any consent required by law.",
            ),
            LegalSection(
                heading = "5. Local Data and Backups",
                body = "Because SEEME stores your profile, scheduled meetings, team chats, documents, whiteboards, and meeting notes strictly on your device without an account or cloud sync, you are responsible for exporting or backing up any important content before clearing app data or uninstalling.",
            ),
            LegalSection(
                heading = "6. Third-Party LiveKit Infrastructure",
                body = "Live multi-device meetings depend on an external LiveKit server and token-signing endpoint configured by you or your administrator. Availability, media quality, bandwidth limits, and uptime of those endpoints are governed by the respective server provider.",
            ),
            LegalSection(
                heading = "7. Intellectual Property",
                body = "The SEEME name, original brand mark, visual design, and source code are the work of Kundan Sharma, except for third-party open-source libraries included under their respective licenses.",
            ),
            LegalSection(
                heading = "8. Disclaimer and Limitation of Liability",
                body = "SEEME is provided \"as is\" and \"as available\" without warranties of any kind, whether express or implied. To the maximum extent permitted by applicable law, Kundan Sharma shall not be liable for any indirect, incidental, special, or consequential damages, or for loss of data or interrupted calls arising from use of the app.",
            ),
            LegalSection(
                heading = "9. Changes to These Terms",
                body = "These Terms may be updated from time to time as SEEME evolves. Continued use of the app after updated terms are included in a release indicates acceptance of the revised Terms.",
            ),
        ),
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LegalDocumentScreen(
    title: String,
    updated: String,
    intro: String,
    sections: List<LegalSection>,
    onBack: () -> Unit,
) {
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
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                    title = { Text(text = title, style = MaterialTheme.typography.titleMedium) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = updated,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = intro,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                items(sections) { section ->
                    KsCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = section.heading,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = section.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.developer_credit),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                }
            }
        }
    }
}
