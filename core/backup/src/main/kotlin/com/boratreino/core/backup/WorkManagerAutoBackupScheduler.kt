package com.boratreino.core.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.boratreino.core.settings.BackupSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** One unique periodic work, "auto-backup", every 7 days while the battery is not low. */
@Singleton
internal class WorkManagerAutoBackupScheduler internal constructor(
    private val context: Context,
    private val settings: BackupSettings,
    private val scope: CoroutineScope,
) : AutoBackupScheduler {

    @Inject
    constructor(@ApplicationContext context: Context, settings: BackupSettings) :
        this(context, settings, CoroutineScope(SupervisorJob() + Dispatchers.Default))

    override fun enable(folderUri: String) {
        launchSafely {
            settings.setAutoBackup(enabled = true, folderUri = folderUri)
            arm()
        }
    }

    override fun disable() {
        launchSafely {
            settings.setAutoBackup(enabled = false)
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }

    override fun runNow() {
        launchSafely {
            val request = OneTimeWorkRequestBuilder<AutoBackupWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }

    override fun reschedule() {
        launchSafely {
            if (settings.autoBackupEnabled.first()) arm() else WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }

    override fun folderName(folderUri: String): String? =
        try {
            DocumentFile.fromTreeUri(context, Uri.parse(folderUri))?.name
        } catch (e: Exception) {
            null
        }

    private fun arm() {
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(PERIOD_DAYS, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    private fun launchSafely(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // WorkManager not ready or settings unreadable: the next app start tries again.
            }
        }
    }

    internal companion object {
        const val WORK_NAME = "auto-backup"
        const val NOW_WORK_NAME = "auto-backup-now"
        const val PERIOD_DAYS = 7L
    }
}
