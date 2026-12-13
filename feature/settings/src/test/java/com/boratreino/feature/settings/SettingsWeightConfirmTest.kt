package com.boratreino.feature.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.settings.AppLanguage
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The question asked before an unlikely body weight is saved: Save writes it, Cancel drops it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class SettingsWeightConfirmTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setContent(confirm: WeightConfirm, actions: SettingsActions) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    SettingsContent(
                        state = SettingsUiState(
                            loaded = true,
                            weeklyGoal = 4,
                            installedVersion = "0.40",
                            language = AppLanguage.ENGLISH,
                            weightConfirm = confirm,
                        ),
                        actions = actions,
                        modifier = Modifier.fillMaxSize(),
                        initialPage = SettingsPage.BODY,
                    )
                }
            }
        }
    }

    @Test
    fun `an unlikely weight asks to save it against the last weight`() {
        setContent(WeightConfirm(kg = 51.0, previousKg = 88.0), SettingsActions())

        compose.onNodeWithText("Save 51 kg? Your last weight was 88 kg.").assertExists()
    }

    @Test
    fun `an unlikely first weight asks to save it without a last weight`() {
        setContent(WeightConfirm(kg = 51.0, previousKg = null), SettingsActions())

        compose.onNodeWithText("Save 51 kg?").assertExists()
    }

    @Test
    fun `save confirms the weight`() {
        var confirmed = 0
        var dismissed = 0
        setContent(
            WeightConfirm(kg = 51.0, previousKg = 88.0),
            SettingsActions(onConfirmWeight = { confirmed++ }, onDismissWeight = { dismissed++ }),
        )

        compose.onNodeWithText("Save").performClick()

        assertEquals(1, confirmed)
        assertEquals(0, dismissed)
    }

    @Test
    fun `cancel drops the weight`() {
        var confirmed = 0
        var dismissed = 0
        setContent(
            WeightConfirm(kg = 51.0, previousKg = 88.0),
            SettingsActions(onConfirmWeight = { confirmed++ }, onDismissWeight = { dismissed++ }),
        )

        compose.onNodeWithText("Cancel").performClick()

        assertEquals(0, confirmed)
        assertEquals(1, dismissed)
    }

    @Test
    fun `no dialog without a pending weight`() {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    SettingsContent(
                        state = SettingsUiState(loaded = true, installedVersion = "0.40", language = AppLanguage.ENGLISH),
                        actions = SettingsActions(),
                        modifier = Modifier.fillMaxSize(),
                        initialPage = SettingsPage.BODY,
                    )
                }
            }
        }

        compose.onNodeWithText("Save 51 kg?").assertDoesNotExist()
    }
}
