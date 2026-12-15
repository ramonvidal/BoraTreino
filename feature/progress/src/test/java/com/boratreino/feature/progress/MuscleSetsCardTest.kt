package com.boratreino.feature.progress

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.MuscleMachineWeek
import com.boratreino.core.model.StatsReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * "Sets per muscle group": a chip for this week and one for the last four weeks, a bar and a value per group, and, in
 * Analysis, the exercises under a group. The bars are a picture, so the screenshot shows them; the words, the values
 * and the taps are checked here.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h6000dp")
class MuscleSetsCardTest {
    @get:Rule
    val compose = createComposeRule()

    private val base = StatsSamples.full

    /** The four last blocks of [base], oldest first. */
    private val lastFour = base.weeks.takeLast(4).map { it.weekStart }

    /**
     * A four week period. Legs 24 sets in all (Leg press 20, Leg extension 4: 6 a week), Chest 32 (8 a week), Back 6
     * in the oldest week (1.5 a week), the rest 0.
     */
    private val fourWeeks: StatsReport = base.copy(
        weeks = base.weeks.takeLast(4),
        muscleMachineWeeks = buildList {
            add(MuscleMachineWeek(lastFour[3], MuscleGroup.LEGS, 1L, 8))
            add(MuscleMachineWeek(lastFour[3], MuscleGroup.LEGS, 9L, 4))
            lastFour.take(3).forEach { add(MuscleMachineWeek(it, MuscleGroup.LEGS, 1L, 4)) }
            lastFour.forEach { add(MuscleMachineWeek(it, MuscleGroup.CHEST, 2L, 8)) }
            add(MuscleMachineWeek(lastFour[0], MuscleGroup.BACK, 3L, 6))
        },
    )

    /** A one week period: the sets of that week. Legs 12 (Leg press 8, Leg extension 4), Chest 8. */
    private val oneWeek: StatsReport = base.copy(
        weeks = base.weeks.takeLast(1),
        muscleMachineWeeks = listOf(
            MuscleMachineWeek(lastFour[3], MuscleGroup.LEGS, 1L, 8),
            MuscleMachineWeek(lastFour[3], MuscleGroup.LEGS, 9L, 4),
            MuscleMachineWeek(lastFour[3], MuscleGroup.CHEST, 2L, 8),
        ),
    )

    private fun show(
        report: StatsReport = fourWeeks,
        expandable: Boolean = false,
        onOpenMachine: (Long) -> Unit = {},
        onOpen: (() -> Unit)? = null,
    ) {
        compose.setContent {
            StatsCardHost {
                MuscleSetsCard(
                    report = report,
                    machineNames = StatsSamples.machineNames,
                    expandable = expandable,
                    onOpenMachine = onOpenMachine,
                    onOpen = onOpen,
                )
            }
        }
    }

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun notShown(text: String, substring: Boolean = false) =
        compose.onNodeWithText(text, substring = substring).assertDoesNotExist()

    // The card

    @Test
    fun `the card is titled Sets per muscle group`() {
        show()

        shown("Sets per muscle group")
    }

    @Test
    fun `the values are the average sets a week over the period`() {
        show()

        shown("6 sets")
        shown("8 sets")
        shown("1.5 sets")
        // Shoulders, Arms and Core: zeros are shown, they say something
        compose.onAllNodesWithText("0 sets").assertCountEquals(3)
    }

    @Test
    fun `every group but cardio has a row`() {
        show()

        listOf("Legs", "Chest", "Back", "Shoulders", "Arms", "Core").forEach { shown(it) }
        notShown("Cardio")
    }

    @Test
    fun `a single set is singular`() {
        show(report = oneWeek.copy(muscleMachineWeeks = listOf(MuscleMachineWeek(lastFour[3], MuscleGroup.CORE, 2L, 1))))

        shown("1 set")
    }

    // The chips

    @Test
    fun `the card has no chips of its own`() {
        show()

        notShown("This week")
        notShown("4 weeks")
    }

    @Test
    fun `a one week period shows that week's sets`() {
        show(report = oneWeek)

        shown("12 sets")
        shown("8 sets")
        compose.onAllNodesWithText("0 sets").assertCountEquals(4)
    }

    @Test
    fun `a longer period averages over all its weeks`() {
        show(report = base)

        // 13 weeks: Legs 130 sets (10 a week), Chest 104 (8 a week), Back 6 (0.5 a week)
        shown("10 sets")
        shown("8 sets")
        shown("0.5 sets")
    }

    // The average line

    @Test
    fun `more than one week says it is the average week over those weeks`() {
        show()

        shown("Average week over the last 4 weeks")
    }

    @Test
    fun `the average line counts all the weeks of the period`() {
        show(report = base)

        shown("Average week over the last 13 weeks")
    }

    @Test
    fun `one week has no average line`() {
        show(report = oneWeek)

        notShown("Average week", substring = true)
    }

    // The hint

    @Test
    fun `the hint names the 10 to 20 band and does not call it a goal`() {
        show()

        compose.onNodeWithText("Dashed band: 10 to 20 sets a week", substring = true).assertIsDisplayed()
        compose.onNodeWithText("goal", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `only the expandable card tells that a group can be tapped`() {
        show(expandable = false)
        notShown("Tap a group", substring = true)
    }

    @Test
    fun `the expandable card tells that a group can be tapped`() {
        show(expandable = true)

        compose.onNodeWithText("Tap a group to see which exercises", substring = true).assertIsDisplayed()
    }

    // Taps

    @Test
    fun `tapping the card calls onOpen when it is given`() {
        var opened = 0
        show(onOpen = { opened++ })

        compose.onNodeWithText("Sets per muscle group").performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `without expandable a tap on a group shows no exercises`() {
        show(onOpen = {})

        compose.onNodeWithText("6 sets").performClick()

        notShown("Leg press")
        notShown("Leg extension")
    }

    @Test
    fun `expandable shows no exercise until a group is tapped`() {
        show(expandable = true)

        notShown("Leg press")
        notShown("Bench press")
    }

    @Test
    fun `tapping a group shows its exercises with their sets`() {
        show(expandable = true)

        compose.onNodeWithText("6 sets").performClick()

        shown("Leg press")
        shown("Leg extension")
        shown("5 sets")
        notShown("Bench press")
    }

    @Test
    fun `tapping an open group closes it`() {
        show(expandable = true)

        compose.onNodeWithText("6 sets").performClick()
        compose.onNodeWithText("6 sets").performClick()

        notShown("Leg press")
    }

    @Test
    fun `tapping an exercise opens that exercise`() {
        val opened = mutableListOf<Long>()
        show(expandable = true, onOpenMachine = { opened += it })

        compose.onNodeWithText("6 sets").performClick()
        compose.onNodeWithText("Leg press").performClick()
        compose.onNodeWithText("Leg extension").performClick()

        assertEquals(listOf(1L, 9L), opened)
    }

    @Test
    fun `the exercises follow the period`() {
        show(expandable = true)

        compose.onNodeWithText("6 sets").performClick()

        // Leg press 20 sets over four weeks = 5 a week; Leg extension 4 over four weeks = 1 a week
        shown("5 sets")
        shown("1 set")
    }

    // In Analysis and in the Overview

    @Test
    fun `the Analysis shows the card first in the muscles section`() {
        compose.setContent { AnalysisHost(StatsSamples.state(), section = AnalysisSection.MUSCLES) }

        shown("Sets per muscle group")
        assertTrue(yOf("Sets per muscle group") < yOf("Body map"))
    }

    @Test
    fun `in the Analysis a tap on a group opens its exercises and a tap on one opens it`() {
        var opened: Long? = null
        compose.setContent {
            AnalysisHost(
                StatsSamples.state(),
                actions = StatsActions(onOpenMachine = { opened = it }),
                section = AnalysisSection.MUSCLES,
            )
        }

        compose.onAllNodesWithText("10 sets")[0].performClick()
        compose.onNodeWithText("Leg extension").performClick()

        assertEquals(9L, opened)
    }

    @Test
    fun `the Overview shows the card before What matters now`() {
        compose.setContent { OverviewHost(OverviewSamples.state()) }

        shown("Sets per muscle group")
        assertTrue(yOf("Sets per muscle group") < yOf("WHAT MATTERS NOW"))
    }

    @Test
    fun `the Overview card agrees with the low volume finding`() {
        compose.setContent { OverviewHost(OverviewSamples.state()) }

        shown("Shoulders: only 4 sets a week")
        shown("4 sets")
    }

    @Test
    fun `tapping the Overview card opens Analysis at the sets per muscle group card`() {
        val opened = mutableListOf<AnalysisCard?>()
        compose.setContent { OverviewHost(OverviewSamples.state(), StatsActions(onOpenAnalysis = { opened += it })) }

        compose.onNodeWithText("Sets per muscle group").performClick()

        assertEquals(listOf<AnalysisCard?>(AnalysisCard.MUSCLE_SETS), opened)
    }

    @Test
    fun `the Overview card does not expand a group, a tap opens Analysis`() {
        val opened = mutableListOf<AnalysisCard?>()
        compose.setContent { OverviewHost(OverviewSamples.state(), StatsActions(onOpenAnalysis = { opened += it })) }

        // "Leg press" is also in the records row; only an expanded Legs group would add "Leg extension"
        val legPressBefore = compose.onAllNodesWithText("Leg press").fetchSemanticsNodes().size

        compose.onAllNodesWithText("10 sets")[0].performClick()

        notShown("Leg extension")
        assertEquals(legPressBefore, compose.onAllNodesWithText("Leg press").fetchSemanticsNodes().size)
        assertEquals(listOf<AnalysisCard?>(AnalysisCard.MUSCLE_SETS), opened)
    }

    @Test
    fun `an empty period has no sets per muscle group card in the Overview`() {
        compose.setContent { OverviewHost(OverviewSamples.state(report = StatsSamples.empty)) }

        notShown("Sets per muscle group")
    }

    private fun yOf(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
}
