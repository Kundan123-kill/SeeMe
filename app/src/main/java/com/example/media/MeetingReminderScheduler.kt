package com.example.media

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.MeetingEntity
import com.example.data.MeetingStatus
import kotlin.math.abs

class MeetingReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun scheduleMeetingReminder(meeting: MeetingEntity, remindersEnabled: Boolean) {
        if (!remindersEnabled || meeting.meetingStatus != MeetingStatus.UPCOMING) {
            cancelMeetingReminder(meeting.id)
            return
        }
        val triggerAt = meeting.scheduledStartMillis - LEAD_TIME_MILLIS
        if (triggerAt <= System.currentTimeMillis() + 5_000L) {
            cancelMeetingReminder(meeting.id)
            return
        }
        val manager = alarmManager ?: return
        val pending = buildPendingIntent(meeting.id, meeting.title, meeting.scheduledStartMillis)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                manager.set(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        }
    }

    fun cancelMeetingReminder(meetingId: String) {
        val manager = alarmManager ?: return
        val intent = Intent(appContext, MeetingReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_MEETING_ID, meetingId)
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            requestCodeFor(meetingId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        runCatching {
            manager.cancel(pending)
            pending.cancel()
        }
    }

    fun rescheduleAll(meetings: List<MeetingEntity>, remindersEnabled: Boolean) {
        for (meeting in meetings) {
            if (remindersEnabled && meeting.meetingStatus == MeetingStatus.UPCOMING) {
                scheduleMeetingReminder(meeting, true)
            } else {
                cancelMeetingReminder(meeting.id)
            }
        }
    }

    private fun buildPendingIntent(meetingId: String, title: String, startMillis: Long): PendingIntent {
        val intent = Intent(appContext, MeetingReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_MEETING_ID, meetingId)
            putExtra(EXTRA_MEETING_TITLE, title)
            putExtra(EXTRA_START_MILLIS, startMillis)
        }
        return PendingIntent.getBroadcast(
            appContext,
            requestCodeFor(meetingId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun requestCodeFor(meetingId: String): Int =
        10_000 + (abs(meetingId.hashCode()) % 80_000)

    companion object {
        const val LEAD_TIME_MILLIS = 10 * 60 * 1000L
        const val ACTION_REMINDER = "com.example.action.MEETING_REMINDER"
        const val EXTRA_MEETING_ID = "meeting_id"
        const val EXTRA_MEETING_TITLE = "meeting_title"
        const val EXTRA_START_MILLIS = "start_millis"
    }
}
