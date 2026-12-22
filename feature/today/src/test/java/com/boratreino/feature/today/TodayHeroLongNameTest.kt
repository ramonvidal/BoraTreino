package com.boratreino.feature.today

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.math.abs

/**
 * The Today hero's row with the routine switcher and "Finish training" when the routine name is long. The button
 * must keep its shape (not one letter per line) and wrap to its own line; with a short name both share one row.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class TodayHeroLongNameTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `with a long routine name Finish training keeps its shape and the switcher stays`() {
        compose.setHeroWithName(LONG_NAME_EN)

        assertFinishIsNotSqueezed(compose, "Finish training")
        compose.switcher(LONG_NAME_EN).assertIsDisplayed()
    }

    @Test
    fun `with a short routine name the switcher and Finish training share one row`() {
        compose.setHeroWithName("Routine B")

        val switcherTop = compose.switcher("Routine B").fetchSemanticsNode().boundsInRoot.top
        val finishTop = compose.onNodeWithText("Finish training").fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "the switcher (top $switcherTop) and Finish training (top $finishTop) are not on one row",
            abs(switcherTop - finishTop) <= ROW_TOLERANCE_PX,
        )
    }
}

internal const val LONG_NAME_EN = "Chest, triceps and shoulders press day"
internal const val LONG_NAME_PT = "Peito, tríceps e ombro"

/** The tolerance for "same row", in pixels. */
internal const val ROW_TOLERANCE_PX = 4f

/** An open Routine B session whose switcher shows [name]. */
internal fun heroWithName(name: String): TodayUiState {
    val state = TodaySamples.routineBInProgress
    val routines = requireNotNull(state.routines)
    return state.copy(today = LocalDate.of(2026, 11, 9), routines = routines.copy(activeName = name))
}

internal fun ComposeContentTestRule.setHeroWithName(name: String) {
    setContent {
        BoraTreinoTheme {
            Surface(Modifier.fillMaxSize()) {
                TodayContent(state = heroWithName(name), actions = TodayActions(), modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/** The routine switcher pill, found by its label. */
internal fun ComposeContentTestRule.switcher(name: String): SemanticsNodeInteraction =
    onNode(hasClickAction() and hasText(name, substring = true))

/** The button is not a column of letters: it is wider than it is tall, and under 80 dp tall. */
internal fun assertFinishIsNotSqueezed(compose: ComposeContentTestRule, label: String) {
    val bounds = compose.onNodeWithText(label).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    assertTrue(
        "\"$label\" is ${bounds.width} px wide and ${bounds.height} px tall, squeezed into a column",
        bounds.height < 2 * bounds.width,
    )
    val maxHeightPx = with(compose.density) { 80.dp.toPx() }
    assertTrue("\"$label\" is ${bounds.height} px tall, over 80 dp", bounds.height < maxHeightPx)
}
