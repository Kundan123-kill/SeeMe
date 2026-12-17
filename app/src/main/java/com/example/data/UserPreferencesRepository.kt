package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.ksMeetDataStore: DataStore<Preferences> by preferencesDataStore(name = "ks_meet_prefs")

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
}

enum class UserPresenceStatus(val label: String) {
    AVAILABLE("Available"),
    BUSY("Busy"),
    AWAY("Away"),
}

data class UserPreferences(
    val isLoaded: Boolean = false,
    val onboardingComplete: Boolean = false,
    val displayName: String = "",
    val avatarPath: String? = null,
    val presenceStatus: UserPresenceStatus = UserPresenceStatus.AVAILABLE,
    val localParticipantId: String = "",
    val defaultCameraOn: Boolean = true,
    val mirrorVideo: Boolean = true,
    val hdVideo: Boolean = true,
    val defaultMicOn: Boolean = true,
    val noiseSuppression: Boolean = true,
    val echoCancellation: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reduceMotion: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val meetingRemindersEnabled: Boolean = true,
    val chatNotificationsEnabled: Boolean = true,
    val autoStartMeetingNotes: Boolean = false,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val AVATAR_PATH = stringPreferencesKey("avatar_path")
        val PRESENCE_STATUS = stringPreferencesKey("presence_status")
        val PARTICIPANT_ID = stringPreferencesKey("participant_id")
        val DEFAULT_CAMERA_ON = booleanPreferencesKey("default_camera_on")
        val MIRROR_VIDEO = booleanPreferencesKey("mirror_video")
        val HD_VIDEO = booleanPreferencesKey("hd_video")
        val DEFAULT_MIC_ON = booleanPreferencesKey("default_mic_on")
        val NOISE_SUPPRESSION = booleanPreferencesKey("noise_suppression")
        val ECHO_CANCELLATION = booleanPreferencesKey("echo_cancellation")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val MEETING_REMINDERS = booleanPreferencesKey("meeting_reminders_enabled")
        val CHAT_NOTIFICATIONS = booleanPreferencesKey("chat_notifications_enabled")
        val AUTO_START_NOTES = booleanPreferencesKey("auto_start_meeting_notes")
    }

    val preferences: Flow<UserPreferences> = context.ksMeetDataStore.data.map { prefs ->
        UserPreferences(
            isLoaded = true,
            onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "",
            avatarPath = prefs[Keys.AVATAR_PATH],
            presenceStatus = prefs[Keys.PRESENCE_STATUS]
                ?.let { runCatching { UserPresenceStatus.valueOf(it) }.getOrNull() }
                ?: UserPresenceStatus.AVAILABLE,
            localParticipantId = prefs[Keys.PARTICIPANT_ID] ?: "",
            defaultCameraOn = prefs[Keys.DEFAULT_CAMERA_ON] ?: true,
            mirrorVideo = prefs[Keys.MIRROR_VIDEO] ?: true,
            hdVideo = prefs[Keys.HD_VIDEO] ?: true,
            defaultMicOn = prefs[Keys.DEFAULT_MIC_ON] ?: true,
            noiseSuppression = prefs[Keys.NOISE_SUPPRESSION] ?: true,
            echoCancellation = prefs[Keys.ECHO_CANCELLATION] ?: true,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            meetingRemindersEnabled = prefs[Keys.MEETING_REMINDERS] ?: true,
            chatNotificationsEnabled = prefs[Keys.CHAT_NOTIFICATIONS] ?: true,
            autoStartMeetingNotes = prefs[Keys.AUTO_START_NOTES] ?: false,
        )
    }

    suspend fun ensureParticipantId(): String {
        var resolved = ""
        context.ksMeetDataStore.edit { prefs ->
            val existing = prefs[Keys.PARTICIPANT_ID]
            if (!existing.isNullOrBlank()) {
                resolved = existing
            } else {
                resolved = "seeme-${UUID.randomUUID()}"
                prefs[Keys.PARTICIPANT_ID] = resolved
            }
        }
        return resolved
    }

    suspend fun completeOnboarding(displayName: String, avatarPath: String?) {
        val trimmed = displayName.trim().take(50)
        context.ksMeetDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = trimmed
            if (avatarPath.isNullOrBlank()) {
                prefs.remove(Keys.AVATAR_PATH)
            } else {
                prefs[Keys.AVATAR_PATH] = avatarPath
            }
            if (prefs[Keys.PARTICIPANT_ID].isNullOrBlank()) {
                prefs[Keys.PARTICIPANT_ID] = "seeme-${UUID.randomUUID()}"
            }
            prefs[Keys.ONBOARDING_COMPLETE] = true
        }
    }

    suspend fun updateDisplayName(displayName: String) {
        val trimmed = displayName.trim().take(50)
        if (trimmed.isEmpty()) return
        context.ksMeetDataStore.edit { it[Keys.DISPLAY_NAME] = trimmed }
    }

    suspend fun updateAvatarPath(avatarPath: String?) {
        context.ksMeetDataStore.edit { prefs ->
            if (avatarPath.isNullOrBlank()) {
                prefs.remove(Keys.AVATAR_PATH)
            } else {
                prefs[Keys.AVATAR_PATH] = avatarPath
            }
        }
    }

    suspend fun setPresenceStatus(status: UserPresenceStatus) {
        context.ksMeetDataStore.edit { it[Keys.PRESENCE_STATUS] = status.name }
    }

    suspend fun setDefaultCameraOn(enabled: Boolean) = updateBool(Keys.DEFAULT_CAMERA_ON, enabled)
    suspend fun setMirrorVideo(enabled: Boolean) = updateBool(Keys.MIRROR_VIDEO, enabled)
    suspend fun setHdVideo(enabled: Boolean) = updateBool(Keys.HD_VIDEO, enabled)
    suspend fun setDefaultMicOn(enabled: Boolean) = updateBool(Keys.DEFAULT_MIC_ON, enabled)
    suspend fun setNoiseSuppression(enabled: Boolean) = updateBool(Keys.NOISE_SUPPRESSION, enabled)
    suspend fun setEchoCancellation(enabled: Boolean) = updateBool(Keys.ECHO_CANCELLATION, enabled)
    suspend fun setReduceMotion(enabled: Boolean) = updateBool(Keys.REDUCE_MOTION, enabled)
    suspend fun setNotificationsEnabled(enabled: Boolean) = updateBool(Keys.NOTIFICATIONS_ENABLED, enabled)
    suspend fun setMeetingRemindersEnabled(enabled: Boolean) = updateBool(Keys.MEETING_REMINDERS, enabled)
    suspend fun setChatNotificationsEnabled(enabled: Boolean) = updateBool(Keys.CHAT_NOTIFICATIONS, enabled)
    suspend fun setAutoStartMeetingNotes(enabled: Boolean) = updateBool(Keys.AUTO_START_NOTES, enabled)

    suspend fun setThemeMode(mode: ThemeMode) {
        context.ksMeetDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    private suspend fun updateBool(key: Preferences.Key<Boolean>, value: Boolean) {
        context.ksMeetDataStore.edit { it[key] = value }
    }
}
