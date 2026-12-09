package com.boratreino.core.notify

import android.app.ActivityManager
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** What the phone lets the rest alarm do. Settings reads it to warn when the alarm cannot ring. */
object RestAlarmAccess {
    /** True below Android 12, where exact alarms need no permission. */
    fun exactAlarmsAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    /** True when the "Restricted" battery setting is on for this app, which blocks alarms in the background. */
    fun backgroundRestricted(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted == true

    /** The screen where the user allows exact alarms; the app details screen below Android 12. */
    fun exactAlarmSettingsIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            appDetailsIntent(context)
        }

    /** This app's page in the system settings. */
    fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun packageUri(context: Context): Uri = Uri.parse("package:${context.packageName}")
}
