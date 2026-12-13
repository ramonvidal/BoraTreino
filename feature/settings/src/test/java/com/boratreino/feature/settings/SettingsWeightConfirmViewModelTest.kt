package com.boratreino.feature.settings

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.health.HealthAvailability
import com.boratreino.core.health.HealthConnectAccess
import com.boratreino.core.model.HealthExport
import com.boratreino.core.model.WeightEntry
import com.boratreino.core.notify.ReminderScheduler
import com.boratreino.core.testing.StubBackupSettings
import com.boratreino.core.testing.StubHealthSettings
import com.boratreino.core.testing.StubTrainingSettings
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Logging a body weight that looks unlikely: the view model asks first and writes the weight only after the owner says yes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SettingsWeightConfirmViewModelTest {
    private class QuietScheduler : ReminderScheduler {
        override fun reschedule() = Unit
    }

    private class QuietAccess : HealthConnectAccess {
        override suspend fun availability(): HealthAvailability = HealthAvailability.Unsupported
        override val permissions: Set<String> = emptySet()
        override fun permissionContract(): ActivityResultContract<Set<String>, Set<String>> =
            object : ActivityResultContract<Set<String>, Set<String>>() {
                override fun createIntent(context: Context, input: Set<String>): Intent = Intent()
                override fun parseResult(resultCode: Int, intent: Intent?): Set<String> = emptySet()
            }
        override fun installIntent(): Intent = Intent()
        override suspend fun write(exports: List<HealthExport>) = Unit
        override suspend fun delete(sessionIds: Set<Long>) = Unit
    }

    private val today = LocalDate.of(2026, 11, 5)
    private val clock: Clock = Clock.fixed(Instant.parse("2026-11-05T12:00:00Z"), ZoneOffset.UTC)
    private lateinit var fake: FakeBodySettings
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        fake = FakeBodySettings()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.start(previousKg: Double?) {
        if (previousKg != null) {
            fake.weightsFlow.value = listOf(WeightEntry(LocalDate.of(2026, 11, 1), previousKg))
        }
        viewModel = SettingsViewModel(
            StubTrainingSettings(weeklyGoal = 3), QuietBackup(), QuietScheduler(), StubHealthSettings(),
            QuietAccess(), fake, StubBackupSettings(), StubAutoBackupScheduler(), RuntimeEnvironment.getApplication(), clock,
        )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private class QuietBackup : StubFullBackup()

    private fun logWeight(text: String) {
        viewModel.openBodyField(BodyField.LOG_WEIGHT)
        viewModel.confirmBodyValue(text)
    }

    @Test
    fun `a weight far from the last one waits for the owner's OK`() = runTest {
        start(previousKg = 88.0)

        logWeight("51")

        assertEquals(WeightConfirm(kg = 51.0, previousKg = 88.0), viewModel.state.value.weightConfirm)
        assertEquals(emptyList<Pair<LocalDate, Double>>(), fake.addedWeights)
    }

    @Test
    fun `the owner's OK saves the unlikely weight`() = runTest {
        start(previousKg = 88.0)
        logWeight("51")

        viewModel.confirmUnlikelyWeight()

        assertNull(viewModel.state.value.weightConfirm)
        assertEquals(listOf(today to 51.0), fake.addedWeights)
    }

    @Test
    fun `cancelling drops the unlikely weight`() = runTest {
        start(previousKg = 88.0)
        logWeight("51")

        viewModel.dismissUnlikelyWeight()

        assertNull(viewModel.state.value.weightConfirm)
        assertEquals(emptyList<Pair<LocalDate, Double>>(), fake.addedWeights)
    }

    @Test
    fun `a plausible weight is saved without asking`() = runTest {
        start(previousKg = 88.0)

        logWeight("87")

        assertNull(viewModel.state.value.weightConfirm)
        assertEquals(listOf(today to 87.0), fake.addedWeights)
    }
}
