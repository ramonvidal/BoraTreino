package com.boratreino.feature.today

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.CardioDraft
import com.boratreino.core.model.CardioRules
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.RoutineItem
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * The machine screen for a cardio machine in a routine: no "Target 3 x 8-12" chip, and a cardio item in
 * "what's next" shows no target text. A weight exercise keeps both, so the absence is not a missing screen.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class MachineCardioTargetScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val at = Instant.parse("2026-12-04T18:12:00Z")

    private val legPress = TodaySamples.legPress
    private val legPressTarget = RoutineItem(7L, legPress.id, 0, 3, 8, 12)

    private val treadmill = Machine(20L, "Treadmill", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, null, null, false)
    private val bike = Machine(21L, "Bike", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, null, null, false)

    /** The cardio item still stores three sets and 8 to 12 reps; the screen must not show them for cardio. */
    private val treadmillTarget = RoutineItem(7L, treadmill.id, 0, 3, 8, 12)

    private fun setContent(state: MachineUiState) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    MachineContent(state = state, actions = MachineActions(), modifier = Modifier.fillMaxSize())
                }
            }
        }
    }

    @Test
    fun `a weight exercise in a routine shows its Target chip`() {
        setContent(
            MachineUiState(
                loaded = true,
                machine = legPress,
                weightKg = 125.0,
                reps = 8,
                target = legPressTarget,
                programmedSets = 3,
                doneSets = 0,
            ),
        )

        compose.onNodeWithText("Target 3 × 8–12").assertExists()
    }

    @Test
    fun `a cardio exercise in a routine shows no Target chip`() {
        setContent(
            MachineUiState(
                loaded = true,
                machine = treadmill,
                cardio = CardioDraft(20, 100, 0),
                target = treadmillTarget,
                programmedSets = 1,
                doneSets = 0,
            ),
        )

        compose.onNodeWithText("Target", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Log 20 min · 100 kcal").assertExists()
    }

    @Test
    fun `a finished cardio exercise lists a weight exercise next with its target`() {
        setContent(completeCardio(nextExercises = listOf(NextExerciseUi(legPress, RoutineItem(7L, legPress.id, 1, 3, 8, 12)))))

        compose.onNodeWithText("Exercise complete").assertExists()
        compose.onNodeWithText("3 × 8–12").assertExists()
    }

    @Test
    fun `a cardio exercise in what's next shows no target text`() {
        setContent(completeCardio(nextExercises = listOf(NextExerciseUi(bike, RoutineItem(7L, bike.id, 1, 3, 8, 12)))))

        compose.onNodeWithText("Exercise complete").assertExists()
        compose.onNodeWithText("Bike").assertExists()
        compose.onNodeWithText("3 × 8–12").assertDoesNotExist()
    }

    /** One entry is the whole cardio exercise: the complete panel, with [nextExercises] under it. */
    private fun completeCardio(nextExercises: List<NextExerciseUi>) = MachineUiState(
        loaded = true,
        machine = treadmill,
        sets = listOf(CardioRules.toSet(1L, 1L, treadmill.id, 0, CardioDraft(20, 100, 0), at)),
        cardio = CardioDraft(20, 100, 0),
        cardioSameAgain = CardioDraft(20, 100, 0),
        target = treadmillTarget,
        programmedSets = 1,
        doneSets = 1,
        nextExercises = nextExercises,
    )
}
