package com.boratreino.feature.progress

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.WeightEntry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Progress tabs: every clickable node is labelled and at least 48 dp tall. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h6000dp")
class ProgressAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = ProgressSamples.today

    @Test
    fun `every clickable node in the Summary is labelled and at least 48 dp tall`() {
        val state = OverviewSamples.state().copy(weights = listOf(WeightEntry(today.minusDays(6), 76.9)))
        compose.setContent { SummaryHost(state) }

        assertClickableNodesAreLabelledAndLarge(compose)
    }

    @Test
    fun `every clickable node in the Strength tab is labelled and at least 48 dp tall`() {
        compose.setContent {
            StrengthHost(
                state = StatsSamples.state(StatsSamples.fullWithTrends),
                progress = buildProgressState(ProgressSamples.overview, today),
            )
        }

        assertClickableNodesAreLabelledAndLarge(compose)
    }

    @Test
    fun `every clickable node in the Body tab is labelled and at least 48 dp tall`() {
        val tapes = listOf(BodyMeasurement(id = 1, date = today.minusDays(2), type = MeasurementType.WAIST, valueCm = 82.5))
        compose.setContent {
            BodyHost(StatsSamples.state().copy(weights = listOf(WeightEntry(today.minusDays(6), 76.9)), measurements = tapes))
        }

        assertClickableNodesAreLabelledAndLarge(compose)
    }
}

/**
 * Every clickable node has a label (its own or its children's text or description). A clickable node that is not
 * inside another clickable one is also at least 48 dp tall; the outer one is checked on its own.
 */
private fun assertClickableNodesAreLabelledAndLarge(compose: ComposeContentTestRule) {
    val clickable = compose.onAllNodes(hasClickAction(), useUnmergedTree = true)
    val nodes = clickable.fetchSemanticsNodes()
    assertTrue("no clickable nodes were found, so the check would pass for nothing", nodes.isNotEmpty())
    nodes.forEachIndexed { index, node ->
        assertTrue("clickable node $index has no text or contentDescription", labelOf(node).isNotBlank())
        if (!hasClickableAncestor(node)) {
            clickable[index].assertHeightIsAtLeast(48.dp)
        }
    }
}

private fun labelOf(node: SemanticsNode): String {
    val own = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
    return (own + node.children.map { labelOf(it) }).filter { it.isNotBlank() }.joinToString(" ")
}

private fun hasClickableAncestor(node: SemanticsNode): Boolean =
    generateSequence(node.parent) { it.parent }.any { it.config.getOrNull(SemanticsActions.OnClick) != null }
