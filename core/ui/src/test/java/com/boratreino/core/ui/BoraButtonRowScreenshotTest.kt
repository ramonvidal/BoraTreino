package com.boratreino.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.ui.theme.BoraTreinoTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val LONG_TEXT =
    "Last time: 3 sets of 12 reps at 40 kg on the leg press, so try 42.5 kg today if the last set felt easy"

/** A Tonal button next to a long text in a Row: the text takes the room the button leaves. Saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h400dp")
class BoraButtonRowScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `tonal button next to a long text`() {
        compose.setContent {
            BoraTreinoTheme {
                Surface {
                    Row(
                        Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(LONG_TEXT, Modifier.weight(1f))
                        BoraButton(text = "Add", onClick = {}, style = BoraButtonStyle.Tonal)
                    }
                }
            }
        }

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bora-button-next-to-text.png")
    }
}
