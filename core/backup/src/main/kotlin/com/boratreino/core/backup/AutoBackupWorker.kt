package com.boratreino.core.backup

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Writes one automatic backup. Always succeeds: a failure is shown on the Data page and the next run tries again. */
@HiltWorker
internal class AutoBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val runner: AutoBackupRunner,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        runner.run()
        return Result.success()
    }
}
