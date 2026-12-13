package com.boratreino.core.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.boratreino.core.model.AutoBackupRules
import com.boratreino.core.settings.BackupSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Writes one automatic backup into the chosen folder and keeps only the newest [AutoBackupRules.KEEP]. */
internal class AutoBackupRunner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backup: FullBackup,
    private val settings: BackupSettings,
    private val clock: Clock,
) {
    /** Never throws (except cancellation): a failure is recorded in the settings for the Data page. */
    suspend fun run() {
        if (!settings.autoBackupEnabled.first()) return
        val folderUri = settings.autoBackupFolderUri.first()
        if (folderUri == null) {
            settings.setLastAutoBackupFailed(true)
            return
        }
        try {
            val text = backup.export()
            withContext(Dispatchers.IO) { write(folderUri, text) }
            settings.setLastAutoBackup(clock.instant())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            settings.setLastAutoBackupFailed(true)
        }
    }

    private fun write(folderUri: String, text: String) {
        val folder = DocumentFile.fromTreeUri(context, Uri.parse(folderUri))
        if (folder == null || !folder.exists() || !folder.canWrite()) error("Folder is not writable")
        val name = AutoBackupRules.fileName(LocalDate.now(clock))
        // Same day twice: the newer file replaces the older.
        folder.findFile(name)?.delete()
        val file = folder.createFile(MIME_JSON, name) ?: error("Could not create $name")
        val stream = context.contentResolver.openOutputStream(file.uri, "wt") ?: error("No output stream")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        val names = folder.listFiles().mapNotNull { it.name }
        for (old in AutoBackupRules.toDelete(names)) folder.findFile(old)?.delete()
    }

    private companion object {
        const val MIME_JSON = "application/json"
    }
}
