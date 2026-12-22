package com.boratreino.feature.today

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.StarterMachine
import com.boratreino.core.ui.theme.BoraTreinoTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The states the add / another-workout screenshots show, in English and in Baianês. */
internal object AddAnotherSamples {
    private val spinning = Machine(41L, "Spinning", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, null, null, false)
    private val treadmill = StarterMachine("Treadmill", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, "Esteira")

    /** Routine B in progress: the hero says Continue, with "Add" and "Finish training" under it. */
    val heroWithAdd: TodayUiState = TodaySamples.routineBInProgress

    /** Routine B finished and its session closed: the hero offers "Another workout or class". */
    val done: TodayUiState = TodaySamples.routineBInProgress.let { state ->
        val routines = requireNotNull(state.routines)
        state.copy(
            session = null,
            heroPrimary = HeroAction.ANOTHER,
            nextExerciseId = null,
            routines = routines.copy(
                machines = routines.machines.map { it.copy(done = true, highlighted = false, setCount = it.target.targetSets) },
                alsoThisSession = emptyList(),
            ),
        )
    }

    /** Recent, Cardio right after it, the muscle groups, and More exercises folded. */
    val picker = PickerUiState(
        loaded = true,
        recent = listOf(TodaySamples.latPulldown, TodaySamples.legPress, TodaySamples.seatedRow),
        cardio = listOf(spinning),
        cardioStarters = listOf(treadmill),
        groups = listOf(
            MachineGroup(MuscleGroup.LEGS, listOf(TodaySamples.legExtension)),
            MachineGroup(MuscleGroup.CHEST, listOf(TodaySamples.chestPress)),
            MachineGroup(MuscleGroup.SHOULDERS, listOf(TodaySamples.shoulderPress)),
        ),
        starterGroups = TodaySamples.startersNotAdded(),
    )

    /** "spin" typed: only the matching exercises are left, and More exercises is open. */
    val pickerQuery: PickerUiState = picker.copy(
        query = "spin",
        recent = emptyList(),
        cardio = filterMachinesByName(picker.cardio, "spin"),
        cardioStarters = emptyList(),
        groups = emptyList(),
        starterGroups = emptyList(),
        moreExpanded = true,
    )
}

private fun ComposeContentTestRule.shootToday(name: String, state: TodayUiState) {
    setContent {
        BoraTreinoTheme {
            Surface(Modifier.fillMaxSize()) {
                TodayContent(state = state, actions = TodayActions(), modifier = Modifier.fillMaxSize())
            }
        }
    }
    onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
}

private fun ComposeContentTestRule.shootPicker(name: String, state: PickerUiState) {
    setContent {
        BoraTreinoTheme {
            Surface(Modifier.fillMaxSize()) {
                PickerFrame(state)
            }
        }
    }
    onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
}

@Composable
private fun PickerFrame(state: PickerUiState) {
    PickerContent(state = state, actions = PickerActions(), modifier = Modifier.fillMaxSize())
}

/** The hero's "Add", "Another workout or class" and the picker with search and Cardio, in English. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class TodayAddAnotherScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `hero with Add`() = compose.shootToday("today-hero-add", AddAnotherSamples.heroWithAdd)

    @Test
    fun `done state with Another workout or class`() = compose.shootToday("today-done-another", AddAnotherSamples.done)

    @Test
    fun `picker with search and Cardio`() = compose.shootPicker("picker-search-cardio", AddAnotherSamples.picker)

    @Test
    fun `picker with a query typed`() = compose.shootPicker("picker-search-query", AddAnotherSamples.pickerQuery)
}

/** The same screens in Baianês, to check the translated text fits. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h1600dp")
class TodayAddAnotherPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `hero with Add pt`() = compose.shootToday("today-hero-add-pt", AddAnotherSamples.heroWithAdd)

    @Test
    fun `done state with Another workout or class pt`() = compose.shootToday("today-done-another-pt", AddAnotherSamples.done)

    @Test
    fun `picker with search and Cardio pt`() = compose.shootPicker("picker-search-cardio-pt", AddAnotherSamples.picker)

    @Test
    fun `picker with a query typed pt`() = compose.shootPicker("picker-search-query-pt", AddAnotherSamples.pickerQuery)
}
