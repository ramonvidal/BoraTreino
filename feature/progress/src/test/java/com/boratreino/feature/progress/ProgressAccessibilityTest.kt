package com.boratreino.feature.progress

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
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
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Progress tab overview: every clickable node is labelled and at least 48 dp tall. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class ProgressAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `every clickable node in the overview is labelled and at least 48 dp tall`() {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    ProgressContent(
                        state = buildProgressState(ProgressSamples.overview, ProgressSamples.today),
                        actions = ProgressActions(),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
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
