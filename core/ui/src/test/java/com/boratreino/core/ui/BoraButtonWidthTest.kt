package com.boratreino.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** BoraButton wraps its content and follows the modifier it is given. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h400dp")
class BoraButtonWidthTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `next to a long text the text takes more than half the row and the button is narrower than the row`() {
        compose.setContent {
            BoraTreinoTheme {
                Surface {
                    Row(Modifier.width(320.dp).testTag("row"), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Last time: 3 sets of 12 reps at 40 kg on the leg press, so try 42.5 kg today",
                            Modifier.weight(1f).testTag("text"),
                        )
                        BoraButton(
                            text = "Add",
                            onClick = {},
                            style = BoraButtonStyle.Tonal,
                            modifier = Modifier.testTag("button"),
                        )
                    }
                }
            }
        }

        val rowWidth = compose.onNodeWithTag("row").fetchSemanticsNode().size.width
        val textWidth = compose.onNodeWithTag("text").fetchSemanticsNode().size.width
        val buttonWidth = compose.onNodeWithTag("button").fetchSemanticsNode().size.width

        assertTrue("text width $textWidth should be more than half of $rowWidth", textWidth > rowWidth / 2)
        assertTrue("button width $buttonWidth should be narrower than $rowWidth", buttonWidth < rowWidth)
    }

    @Test
    fun `a button with fillMaxWidth is as wide as its parent`() {
        compose.setContent {
            BoraTreinoTheme {
                Surface {
                    Box(Modifier.width(240.dp).testTag("parent")) {
                        BoraButton(
                            text = "Save",
                            onClick = {},
                            modifier = Modifier.fillMaxWidth().testTag("button"),
                        )
                    }
                }
            }
        }

        val parentWidth = compose.onNodeWithTag("parent").fetchSemanticsNode().size.width
        val buttonWidth = compose.onNodeWithTag("button").fetchSemanticsNode().size.width

        assertEquals(parentWidth, buttonWidth)
    }
}
