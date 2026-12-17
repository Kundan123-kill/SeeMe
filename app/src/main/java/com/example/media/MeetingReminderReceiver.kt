package com.example.media

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.UserPreferencesRepository
import com.example.util.MeetingFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

class MeetingReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MeetingReminderScheduler.ACTION_REMINDER) return
        val meetingId = intent.getStringExtra(MeetingReminderScheduler.EXTRA_MEETING_ID).orEmpty()
        if (meetingId.isBlank()) return
        val title = intent.getStringExtra(MeetingReminderScheduler.EXTRA_MEETING_TITLE)
            ?.takeIf { it.isNotBlank() } ?: context.getString(R.string.app_name)
        val startMillis = intent.getLongExtra(MeetingReminderScheduler.EXTRA_START_MILLIS, 0L)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context.applicationContext).preferences.first()
                if (!prefs.notificationsEnabled || !prefs.meetingRemindersEnabled) return@launch
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return@launch
                }
                ensureChannel(context)
                val timeLabel = if (startMillis > 0L) {
                    MeetingFormatters.formatTimeOnly(startMillis)
                } else {
                    "soon"
                }
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    data = Uri.parse(MeetingFormatters.deepLink(meetingId))
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPending = PendingIntent.getActivity(
                    context,
                    20_000 + (abs(meetingId.hashCode()) % 70_000),
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_seeme)
                    .setContentTitle(title)
                    .setContentText(context.getString(R.string.reminder_notification_body, timeLabel))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setContentIntent(openPending)
                    .build()
                runCatching {
                    NotificationManagerCompat.from(context)
                        .notify(5_000 + (abs(meetingId.hashCode()) % 40_000), notification)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            )
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "seeme_meeting_reminders"
    }
}
