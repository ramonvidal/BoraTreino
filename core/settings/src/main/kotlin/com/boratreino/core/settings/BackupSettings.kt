package com.boratreino.core.settings

import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** This phone's automatic backup choices. Stays on this phone and is not part of the backup. */
interface BackupSettings {
    /** Write a backup to the chosen folder every week; off by default. */
    val autoBackupEnabled: Flow<Boolean>

    /** The folder the owner picked (a document tree Uri as text); null until one is picked. */
    val autoBackupFolderUri: Flow<String?>

    /** When the last automatic backup was written; null when none was yet. */
    val lastAutoBackup: Flow<Instant?>

    /** The last automatic backup could not be written (for example the folder permission was lost). */
    val lastAutoBackupFailed: Flow<Boolean>

    /** Turns it on (with the folder) or off. A null [folderUri] while on keeps the stored folder; off keeps it too. */
    suspend fun setAutoBackup(enabled: Boolean, folderUri: String? = null)

    /** A backup was written at [at]; clears the failure flag. */
    suspend fun setLastAutoBackup(at: Instant)

    suspend fun setLastAutoBackupFailed(failed: Boolean)
}
