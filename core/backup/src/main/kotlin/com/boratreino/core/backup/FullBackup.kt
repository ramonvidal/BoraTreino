package com.boratreino.core.backup

import com.boratreino.core.data.BackupPreview
import com.boratreino.core.model.BackupData

/** The whole backup: the database (through the backup repository) plus the owner's body profile and weights. */
interface FullBackup {
    /** Backup file text with everything on this phone, body data included. */
    suspend fun export(): String

    /** Reads backup file text without changing anything. */
    fun preview(text: String): BackupPreview

    /**
     * Replaces everything on this phone with [data], an open session included. The body profile and weights
     * are written back only when the file has them (older backups do not).
     */
    suspend fun import(data: BackupData)

    /** For example "boratreino-backup-2026-11-02.json". */
    fun suggestedFileName(): String
}
