package com.boratreino.feature.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.boratreino.core.model.RestTimerSettings
import com.boratreino.core.settings.AppLanguage
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The rest timer section with both rest alarm warnings, in Baianês, to check the longer text fits; saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h4000dp")
class SettingsRestAlarmPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `settings rest alarm warning pt`() {
        val state = SettingsUiState(
            loaded = true,
            restTimer = RestTimerSettings(enabled = true, defaultSeconds = 90),
            exactAlarmsAllowed = false,
            backgroundRestricted = true,
            notificationsGranted = true,
            is24Hour = true,
            installedVersion = "0.40",
            language = AppLanguage.BAIANES,
        )
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    SettingsContent(
                        state = state,
                        actions = SettingsActions(),
                        modifier = Modifier.fillMaxSize(),
                        initialPage = SettingsPage.TRAINING,
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-rest-alarm-warning-pt.png")
    }
}
