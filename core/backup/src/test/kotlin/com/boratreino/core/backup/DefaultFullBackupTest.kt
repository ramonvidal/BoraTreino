package com.boratreino.core.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.BackupData
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.Sex
import com.boratreino.core.model.WeightEntry
import com.boratreino.core.testing.StubBackupRepository
import com.boratreino.core.testing.StubBodySettings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The whole backup: the database plus the body profile and weigh-ins, written and read back together. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DefaultFullBackupTest {
    private val profile = BodyProfile(sex = Sex.FEMALE, birthYear = 1990, heightCm = 165, weightKg = 62.0)
    private val weights = listOf(
        WeightEntry(LocalDate.parse("2026-11-03"), 62.4),
        WeightEntry(LocalDate.parse("2026-11-01"), 63.1),
    )

    /** Records what was encoded and imported; the database part is empty. */
    private class RecordingRepository : StubBackupRepository() {
        var encoded: BackupData? = null
        var imported: BackupData? = null

        override fun encode(data: BackupData): String {
            encoded = data
            return "encoded"
        }

        override suspend fun import(data: BackupData) {
            imported = data
        }
    }

    /** Records the body writes in the order they happen. */
    private class RecordingBody(profile: BodyProfile?, weights: List<WeightEntry>) :
        StubBodySettings(profile = profile, weights = weights) {
        val addedWeights = mutableListOf<WeightEntry>()
        var savedProfile: BodyProfile? = null

        override suspend fun addWeight(date: LocalDate, kg: Double) {
            addedWeights += WeightEntry(date, kg)
        }

        override suspend fun setProfile(profile: BodyProfile) {
            savedProfile = profile
        }
    }

    private fun backupOf(body: BodyProfile? = null, weights: List<WeightEntry> = emptyList()) = BackupData(
        machines = emptyList(), plans = emptyList(), routines = emptyList(),
        items = emptyList(), sessions = emptyList(), sets = emptyList(),
        body = body, weights = weights,
    )

    @Test
    fun `export carries the body profile and the weigh-ins from body settings`() = runTest {
        val repository = RecordingRepository()
        val backup = DefaultFullBackup(repository, RecordingBody(profile, weights))

        backup.export()

        val encoded = repository.encoded
        assertEquals(profile, encoded?.body)
        assertEquals(weights, encoded?.weights)
    }

    @Test
    fun `export without a body profile writes no profile`() = runTest {
        val repository = RecordingRepository()
        val backup = DefaultFullBackup(repository, RecordingBody(profile = null, weights = emptyList()))

        backup.export()

        assertNull(repository.encoded?.body)
        assertEquals(emptyList<WeightEntry>(), repository.encoded?.weights)
    }

    @Test
    fun `export returns the text the repository encodes`() = runTest {
        val backup = DefaultFullBackup(RecordingRepository(), RecordingBody(profile, weights))

        assertEquals("encoded", backup.export())
    }

    @Test
    fun `import writes the weigh-ins oldest first`() = runTest {
        val body = RecordingBody(profile = null, weights = emptyList())
        val backup = DefaultFullBackup(RecordingRepository(), body)

        backup.import(backupOf(weights = weights))

        assertEquals(
            listOf(LocalDate.parse("2026-11-01"), LocalDate.parse("2026-11-03")),
            body.addedWeights.map { it.date },
        )
        assertEquals(listOf(63.1, 62.4), body.addedWeights.map { it.kg })
    }

    @Test
    fun `import writes the profile when the file has one`() = runTest {
        val body = RecordingBody(profile = null, weights = emptyList())
        val backup = DefaultFullBackup(RecordingRepository(), body)

        backup.import(backupOf(body = profile))

        assertEquals(profile, body.savedProfile)
    }

    @Test
    fun `import leaves the profile alone when the file has none`() = runTest {
        val body = RecordingBody(profile = profile, weights = emptyList())
        val backup = DefaultFullBackup(RecordingRepository(), body)

        backup.import(backupOf(body = null, weights = weights))

        assertNull(body.savedProfile)
    }

    @Test
    fun `import hands the whole backup data to the database`() = runTest {
        val repository = RecordingRepository()
        val backup = DefaultFullBackup(repository, RecordingBody(profile = null, weights = emptyList()))
        val data = backupOf(body = profile, weights = weights)

        backup.import(data)

        assertEquals(data, repository.imported)
    }
}
