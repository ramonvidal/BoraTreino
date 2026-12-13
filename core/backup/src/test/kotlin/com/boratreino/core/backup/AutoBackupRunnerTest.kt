package com.boratreino.core.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.data.BackupPreview
import com.boratreino.core.model.BackupData
import com.boratreino.core.testing.StubBackupSettings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * The automatic backup's run: when it does nothing, and that a failure is recorded for the Data page.
 * Writing into a document tree needs a provider Robolectric does not have, so the file names and the pruning are
 * checked through AutoBackupRules.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AutoBackupRunnerTest {
    private val clock: Clock = Clock.fixed(Instant.parse("2026-11-02T06:00:00Z"), ZoneOffset.UTC)

    /** Counts the failure flags written and the backups exported. */
    private class RecordingSettings(enabled: Boolean, folderUri: String?) : StubBackupSettings(enabled = enabled, folderUri = folderUri) {
        val failedWrites = mutableListOf<Boolean>()
        val successWrites = mutableListOf<Instant>()

        override suspend fun setLastAutoBackupFailed(failed: Boolean) {
            failedWrites += failed
        }

        override suspend fun setLastAutoBackup(at: Instant) {
            successWrites += at
        }
    }

    private class FailingBackup : FullBackup {
        override suspend fun export(): String = error("database is closed")
        override fun preview(text: String): BackupPreview = throw UnsupportedOperationException()
        override suspend fun import(data: BackupData) = throw UnsupportedOperationException()
        override fun suggestedFileName(): String = "boratreino-backup.json"
    }

    private class EmptyBackup : FullBackup {
        var exports = 0
        override suspend fun export(): String {
            exports++
            return "{}"
        }
        override fun preview(text: String): BackupPreview = throw UnsupportedOperationException()
        override suspend fun import(data: BackupData) = throw UnsupportedOperationException()
        override fun suggestedFileName(): String = "boratreino-backup.json"
    }

    private fun runner(settings: RecordingSettings, backup: FullBackup = EmptyBackup()) = AutoBackupRunner(
        context = RuntimeEnvironment.getApplication(),
        backup = backup,
        settings = settings,
        clock = clock,
    )

    @Test
    fun `nothing is written when automatic backup is off`() = runTest {
        val settings = RecordingSettings(enabled = false, folderUri = "content://example/tree/backups")
        val backup = EmptyBackup()

        runner(settings, backup).run()

        assertEquals(0, backup.exports)
        assertTrue(settings.failedWrites.isEmpty())
        assertTrue(settings.successWrites.isEmpty())
    }

    @Test
    fun `no folder is a failure to show on the Data page`() = runTest {
        val settings = RecordingSettings(enabled = true, folderUri = null)

        runner(settings).run()

        assertEquals(listOf(true), settings.failedWrites)
        assertTrue(settings.successWrites.isEmpty())
    }

    @Test
    fun `a failed export is recorded as a failure and does not throw`() = runTest {
        val settings = RecordingSettings(enabled = true, folderUri = "content://example/tree/backups")

        runner(settings, FailingBackup()).run()

        assertEquals(listOf(true), settings.failedWrites)
        assertTrue(settings.successWrites.isEmpty())
    }

    @Test
    fun `a folder that cannot be read is recorded as a failure`() = runTest {
        val settings = RecordingSettings(enabled = true, folderUri = "content://example.missing/tree/gone")

        runner(settings).run()

        assertEquals(listOf(true), settings.failedWrites)
        assertTrue(settings.successWrites.isEmpty())
    }
}
