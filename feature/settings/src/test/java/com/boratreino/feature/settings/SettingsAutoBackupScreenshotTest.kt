package com.boratreino.feature.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.settings.AppLanguage
import com.boratreino.core.ui.theme.BoraTreinoTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The Data page with automatic backup on and failed, in English and Baianês. Saved to build/outputs/roborazzi. */
private fun failedBackupState(language: AppLanguage) = SettingsUiState(
    loaded = true,
    weeklyGoal = 4,
    installedVersion = "0.40",
    language = language,
    autoBackup = AutoBackupCardState(
        enabled = true,
        folderName = "Backups",
        lastBackup = LocalDate.of(2026, 11, 2),
        failed = true,
    ),
)

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h2400dp")
class SettingsAutoBackupScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `data page automatic backup failed`() {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    SettingsContent(
                        state = failedBackupState(AppLanguage.ENGLISH),
                        actions = SettingsActions(),
                        modifier = Modifier.fillMaxSize(),
                        initialPage = SettingsPage.DATA,
                    )
                }
            }
        }

        compose.onNodeWithText("Couldn't write to the folder. Pick it again.").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-data-auto-backup-failed.png")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h2400dp")
class SettingsAutoBackupPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `data page automatic backup failed pt`() {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    SettingsContent(
                        state = failedBackupState(AppLanguage.BAIANES),
                        actions = SettingsActions(),
                        modifier = Modifier.fillMaxSize(),
                        initialPage = SettingsPage.DATA,
                    )
                }
            }
        }

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-data-auto-backup-failed-pt.png")
    }
}
