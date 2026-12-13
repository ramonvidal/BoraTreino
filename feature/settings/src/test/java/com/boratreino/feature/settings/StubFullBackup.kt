package com.boratreino.feature.settings

import com.boratreino.core.backup.AutoBackupScheduler
import com.boratreino.core.backup.FullBackup
import com.boratreino.core.data.BackupPreview
import com.boratreino.core.model.BackupData

/** A [FullBackup] for tests: exports "", every file previews as invalid, [import] changes nothing. */
open class StubFullBackup : FullBackup {
    override suspend fun export(): String = ""
    override fun preview(text: String): BackupPreview = BackupPreview.Invalid("")
    override suspend fun import(data: BackupData) = Unit
    override fun suggestedFileName(): String = "boratreino-backup.json"
}

/** An [AutoBackupScheduler] for tests that records what was asked. */
open class StubAutoBackupScheduler : AutoBackupScheduler {
    val enabledWith = mutableListOf<String>()
    var disabled = 0
    var ranNow = 0
    override fun enable(folderUri: String) {
        enabledWith += folderUri
    }
    override fun disable() {
        disabled++
    }
    override fun runNow() {
        ranNow++
    }
    override fun reschedule() = Unit
    override fun folderName(folderUri: String): String? = null
}
