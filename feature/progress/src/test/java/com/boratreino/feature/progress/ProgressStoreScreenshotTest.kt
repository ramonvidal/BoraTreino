package com.boratreino.feature.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.boratreino.core.model.ProgressRange
import com.boratreino.core.model.StatsPeriod
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Play listing screenshots in English: Leg press over three months (5), the Summary (6) and the Body tab (7). Saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-xxhdpi")
class ProgressStoreScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    /** Light theme on the app background at normal text size, the way the listing shows it. */
    @Composable
    private fun StoreFrame(content: @Composable () -> Unit) {
        BoraTreinoTheme(darkTheme = false) {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    content()
                }
            }
        }
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent { StoreFrame(content) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun `store 5 machine progress`() {
        val machine = buildMachineState(
            ProgressSamples.legPressHistory,
            ProgressRange.THREE_MONTHS,
            ProgressSamples.today,
            selected = null,
            showAll = false,
        )
        shoot("store-en-5-progress-machine") {
            MachineProgressContent(state = machine, actions = MachineProgressActions(), modifier = Modifier.fillMaxSize())
        }
    }

    /**
     * The Summary as the listing shows it: the header (title, period pill, four tabs) above the first screen, the
     * quick "Your body" card, "What matters now" and the frequency.
     */
    @Test
    fun `store 6 summary`() {
        compose.setContent {
            StoreFrame {
                Column(Modifier.fillMaxSize()) {
                    ProgressHeader(
                        page = ProgressPage.SUMMARY,
                        onPage = {},
                        period = StatsPeriod.FOUR_WEEKS,
                        onPeriod = {},
                    )
                    SummaryContent(
                        state = BodyTabSamples.state(),
                        actions = StatsActions(),
                        listState = rememberLazyListState(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/store-en-6-summary.png")
    }

    /** The Body tab as the listing shows it: the weight card, the measurement tiles and the Estimates row. */
    @Test
    fun `store 7 body`() {
        compose.setContent {
            StoreFrame {
                Column(Modifier.fillMaxSize()) {
                    ProgressHeader(
                        page = ProgressPage.BODY,
                        onPage = {},
                        period = StatsPeriod.FOUR_WEEKS,
                        onPeriod = {},
                    )
                    BodyContent(
                        state = BodyTabSamples.state(),
                        actions = StatsActions(),
                        listState = rememberLazyListState(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/store-en-7-body.png")
    }
}
