package com.boratreino.feature.settings

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.data.BackupPreview
import com.boratreino.core.data.BackupRepository
import com.boratreino.core.health.HealthAvailability
import com.boratreino.core.health.HealthConnectAccess
import com.boratreino.core.model.BackupData
import com.boratreino.core.model.HealthExport
import com.boratreino.core.model.ReminderSettings
import com.boratreino.core.model.RestTimerSettings
import com.boratreino.core.notify.ReminderScheduler
import com.boratreino.core.notify.RestTimer
import com.boratreino.core.notify.RestTimerState
import com.boratreino.core.settings.HealthSettings
import com.boratreino.core.settings.TrainingSettings
import com.boratreino.core.testing.StubBackupSettings
import com.boratreino.core.testing.StubHealthSettings
import com.boratreino.core.testing.StubTrainingSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Clock

/** The test alarm button: it starts the shortest rest on the timer, and a view model without a timer takes it too. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SettingsViewModelRestTest {
    private class FakeRestTimer : RestTimer {
        override val state: StateFlow<RestTimerState> = MutableStateFlow(RestTimerState())
        override val finished: SharedFlow<Unit> = MutableSharedFlow()
        val starts = mutableListOf<Int>()
        override fun start(seconds: Int, machineId: Long?) {
            starts += seconds
        }
        override fun extend(seconds: Int) = Unit
        override fun skip() = Unit
    }

    private class FakeTrainingSettings : StubTrainingSettings() {
        val rest = MutableStateFlow(RestTimerSettings(enabled = true))
        override val restTimer: Flow<RestTimerSettings> get() = rest
        override suspend fun setRestTimer(settings: RestTimerSettings) {
            rest.value = settings
        }
    }

    private class FakeScheduler : ReminderScheduler {
        override fun reschedule() = Unit
    }

    private class FakeBackup : StubFullBackup()

    private class FakeHealthSettings : StubHealthSettings()

    private class FakeHealthAccess : HealthConnectAccess {
        override suspend fun availability(): HealthAvailability = HealthAvailability.Ready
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

    private val context: Context = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(timer: RestTimer, training: FakeTrainingSettings = FakeTrainingSettings()): SettingsViewModel = SettingsViewModel(
        training,
        FakeBackup(),
        FakeScheduler(),
        FakeHealthSettings(),
        FakeHealthAccess(),
        FakeBodySettings(),
        StubBackupSettings(),
        StubAutoBackupScheduler(),
        context,
        Clock.systemUTC(),
        timer,
    )

    @Test
    fun `the test alarm starts a 15 second rest`() {
        val timer = FakeRestTimer()

        viewModel(timer).testRestAlarm()

        assertEquals(listOf(15), timer.starts)
    }

    @Test
    fun `each press of the test alarm starts its own 15 second rest`() {
        val timer = FakeRestTimer()
        val model = viewModel(timer)

        model.testRestAlarm()
        model.testRestAlarm()

        assertEquals(listOf(15, 15), timer.starts)
    }

    @Test
    fun `the test alarm with the default timer does not fail`() {
        val model = SettingsViewModel(
            FakeTrainingSettings(),
            FakeBackup(),
            FakeScheduler(),
            FakeHealthSettings(),
            FakeHealthAccess(),
            FakeBodySettings(),
            StubBackupSettings(),
            StubAutoBackupScheduler(),
            context,
            Clock.systemUTC(),
        )

        model.testRestAlarm()
    }

    @Test
    fun `the rest alarm warning is hidden when the rest timer is off, even with both problems`() = runTest {
        val training = FakeTrainingSettings().apply { rest.value = RestTimerSettings(enabled = false) }
        val model = viewModel(FakeRestTimer(), training)
        model.setRestAlarmAccess(exactAllowed = false, restricted = true)

        assertFalse(model.state.first { it.loaded }.showRestAlarmWarning)
    }

    @Test
    fun `the rest alarm warning shows when exact alarms are off`() = runTest {
        val model = viewModel(FakeRestTimer())
        model.setRestAlarmAccess(exactAllowed = false, restricted = false)

        assertTrue(model.state.first { it.loaded }.showRestAlarmWarning)
    }

    @Test
    fun `the rest alarm warning shows when the app is background restricted`() = runTest {
        val model = viewModel(FakeRestTimer())
        model.setRestAlarmAccess(exactAllowed = true, restricted = true)

        assertTrue(model.state.first { it.loaded }.showRestAlarmWarning)
    }

    @Test
    fun `the rest alarm warning is hidden when exact alarms are allowed and the app is not restricted`() = runTest {
        val model = viewModel(FakeRestTimer())
        model.setRestAlarmAccess(exactAllowed = true, restricted = false)

        assertFalse(model.state.first { it.loaded }.showRestAlarmWarning)
    }

    @Test
    fun `setting the rest alarm access updates the state`() = runTest {
        val model = viewModel(FakeRestTimer())
        model.setRestAlarmAccess(exactAllowed = false, restricted = true)

        val state = model.state.first { it.loaded }

        assertFalse(state.exactAlarmsAllowed)
        assertTrue(state.backgroundRestricted)
    }
}
