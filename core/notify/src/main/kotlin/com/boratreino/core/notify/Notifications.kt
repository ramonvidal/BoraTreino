package com.boratreino.core.notify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.provider.Settings
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.Instant

/** Creates the notification channels. Safe to call more than once; the app calls it at startup. */
fun createNotificationChannels(context: Context) {
    try {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(Notifications.REST_CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.notify_rest_channel))
                .setDescription(context.getString(R.string.notify_rest_channel_description))
                .setVibrationEnabled(true)
                .setVibrationPattern(Notifications.REST_VIBRATION)
                .build(),
        )
        // A second channel for the alert: the "rest" channel cannot be changed once created and may have been
        // muted by the user; this one is loud, with the default notification sound.
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(Notifications.REST_OVER_CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.notify_rest_over_channel))
                .setDescription(context.getString(R.string.notify_rest_over_channel_description))
                .setVibrationEnabled(true)
                .setVibrationPattern(Notifications.REST_VIBRATION)
                .setSound(
                    Settings.System.DEFAULT_NOTIFICATION_URI,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .build(),
        )
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(Notifications.REMINDERS_CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.notify_reminders_channel))
                .setDescription(context.getString(R.string.notify_reminders_channel_description))
                .build(),
        )
    } catch (e: RuntimeException) {
        // No notification service: nothing to create, nothing to show.
    }
}

/** Builds and posts this module's notifications. Every post is guarded by the permission and never throws. */
internal object Notifications {
    const val REST_CHANNEL_ID = "rest"
    const val REST_OVER_CHANNEL_ID = "rest_over"
    const val REMINDERS_CHANNEL_ID = "reminders"
    const val REST_ONGOING_ID = 1_001
    const val REST_OVER_ID = 1_002
    const val REMINDER_ID = 2_001
    val REST_VIBRATION = longArrayOf(0, 250, 120, 250)

    /** How long the "Set logged" note stays when no rest follows it. */
    private const val NOTE_TIMEOUT_MS = 20_000L

    // Request codes of the notification actions: unique per action (0 is the open-app activity, 1 the rest alarm).
    private const val REQUEST_LOG = 10
    private const val REQUEST_UNDO = 11

    private fun logActionIntent(context: Context, machineId: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_LOG,
            Intent(context, RestActionReceiver::class.java)
                .setAction(RestActionReceiver.ACTION_LOG_SET)
                .putExtra(RestActionReceiver.EXTRA_MACHINE_ID, machineId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun undoActionIntent(context: Context, machineId: Long, setId: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_UNDO,
            Intent(context, RestActionReceiver::class.java)
                .setAction(RestActionReceiver.ACTION_UNDO)
                .putExtra(RestActionReceiver.EXTRA_MACHINE_ID, machineId)
                .putExtra(RestActionReceiver.EXTRA_SET_ID, setId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun NotificationCompat.Builder.addLogAction(
        context: Context,
        machineId: Long?,
        logLabel: String?,
    ): NotificationCompat.Builder {
        if (machineId != null && logLabel != null) addAction(0, logLabel, logActionIntent(context, machineId))
        return this
    }

    private fun NotificationCompat.Builder.addUndoAction(context: Context, note: RestNote): NotificationCompat.Builder {
        val setId = note.setId ?: return this
        return addAction(0, context.getString(R.string.notify_undo), undoActionIntent(context, note.machineId, setId))
    }

    /** Opens the app without this module having to know its activity. */
    fun openAppIntent(context: Context): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

    /**
     * Silent, ongoing, with a system chronometer counting down to [endsAt]. [logLabel] adds the "Log ..." action for
     * [machineId]; a [note] (a set the action just logged) replaces the text and offers Undo instead.
     */
    fun postRestOngoing(
        context: Context,
        endsAt: Instant,
        machineId: Long? = null,
        logLabel: String? = null,
        note: RestNote? = null,
    ) {
        val builder = NotificationCompat.Builder(context, REST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notify_rest))
            .setContentText(note?.text ?: context.getString(R.string.notify_next_set))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(true)
            .setWhen(endsAt.toEpochMilli())
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setContentIntent(openAppIntent(context))
        if (note != null) builder.addUndoAction(context, note) else builder.addLogAction(context, machineId, logLabel)
        post(context, REST_ONGOING_ID, builder.build())
    }

    /** After the action logged a set and no rest follows: a short-lived note with the set and Undo. */
    fun postSetLogged(context: Context, note: RestNote) {
        val builder = NotificationCompat.Builder(context, REST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notify_rest))
            .setContentText(note.text)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter(NOTE_TIMEOUT_MS)
            .setContentIntent(openAppIntent(context))
        builder.addUndoAction(context, note)
        post(context, REST_ONGOING_ID, builder.build())
    }

    /**
     * Swaps the countdown for the alert. Alert-once, so the alarm and the in-process timer can both
     * call it and the phone buzzes once.
     */
    fun postRestOver(context: Context, machineId: Long? = null, logLabel: String? = null) {
        cancel(context, REST_ONGOING_ID)
        val builder = NotificationCompat.Builder(context, REST_OVER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notify_rest_over))
            .setContentText(context.getString(R.string.notify_next_set))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(REST_VIBRATION)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
        builder.addLogAction(context, machineId, logLabel)
        post(context, REST_OVER_ID, builder.build())
    }

    fun postReminder(context: Context, title: String, text: String?) {
        val builder = NotificationCompat.Builder(context, REMINDERS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
        if (text != null) {
            builder.setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
        }
        post(context, REMINDER_ID, builder.build())
    }

    fun cancel(context: Context, id: Int) {
        try {
            NotificationManagerCompat.from(context).cancel(id)
        } catch (e: RuntimeException) {
            // Notification service unavailable.
        }
    }

    @Suppress("MissingPermission") // Checked by NotificationPermission.isGranted before notify.
    private fun post(context: Context, id: Int, notification: android.app.Notification) {
        if (!NotificationPermission.isGranted(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: RuntimeException) {
            // SecurityException or a missing service: the timer still works without the notification.
        }
    }
}
