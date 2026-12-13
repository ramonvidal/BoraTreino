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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The Automatic backup card on the Data page: the off hint, the folder, the last backup, the failure with
 * "pick again", and the switch that asks for a folder when it is turned on.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h2400dp")
class SettingsAutoBackupTest {
    @get:Rule
    val compose = createComposeRule()

    private val switchLabel = "Back up every week"
    private val offHint = "Saves a backup file to a folder you pick, once a week, and keeps the last four."
    private val failedText = "Couldn't write to the folder. Pick it again."
    private val pickAgain = "Pick the folder again"
    private val backUpNow = "Back up now"

    private fun state(card: AutoBackupCardState) = SettingsUiState(
        loaded = true,
        weeklyGoal = 4,
        installedVersion = "0.40",
        language = AppLanguage.ENGLISH,
        autoBackup = card,
    )

    private fun setContent(state: SettingsUiState, actions: SettingsActions = SettingsActions()) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    SettingsContent(
                        state = state,
                        actions = actions,
                        modifier = Modifier.fillMaxSize(),
                        initialPage = SettingsPage.DATA,
                    )
                }
            }
        }
    }

    // Off

    @Test
    fun `off shows the switch and the hint, and no folder or backup buttons`() {
        setContent(state(AutoBackupCardState(enabled = false)))

        compose.onNodeWithText("Automatic backup").assertExists()
        compose.onNodeWithText(switchLabel).assertExists()
        compose.onNodeWithText(offHint).assertExists()
        compose.onNodeWithText(backUpNow).assertDoesNotExist()
        compose.onNodeWithText(pickAgain).assertDoesNotExist()
    }

    @Test
    fun `off shows no folder and no last backup even when they are stored`() {
        setContent(state(AutoBackupCardState(enabled = false, folderName = "Backups", lastBackup = LocalDate.of(2026, 11, 2))))

        compose.onNodeWithText("Folder: Backups").assertDoesNotExist()
        compose.onNodeWithText(offHint).assertExists()
    }

    // On

    @Test
    fun `on shows the folder name`() {
        setContent(state(AutoBackupCardState(enabled = true, folderName = "Backups")))

        compose.onNodeWithText("Folder: Backups").assertExists()
        compose.onNodeWithText(backUpNow).assertExists()
    }

    @Test
    fun `on with no backup yet says not yet`() {
        setContent(state(AutoBackupCardState(enabled = true, folderName = "Backups", lastBackup = null)))

        compose.onNodeWithText("Not yet").assertExists()
        compose.onNodeWithText(offHint).assertDoesNotExist()
    }

    @Test
    fun `on shows the date of the last backup`() {
        val last = LocalDate.of(2026, 11, 2)
        setContent(state(AutoBackupCardState(enabled = true, folderName = "Backups", lastBackup = last)))

        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(last)
        compose.onNodeWithText("Last: $date").assertExists()
        compose.onNodeWithText("Not yet").assertDoesNotExist()
    }

    @Test
    fun `on with no failure shows no error and no pick again button`() {
        setContent(state(AutoBackupCardState(enabled = true, folderName = "Backups", lastBackup = LocalDate.of(2026, 11, 2))))

        compose.onNodeWithText(failedText).assertDoesNotExist()
        compose.onNodeWithText(pickAgain).assertDoesNotExist()
    }

    // Failed

    @Test
    fun `a failed backup shows the error and a pick again button`() {
        setContent(state(AutoBackupCardState(enabled = true, folderName = "Backups", failed = true)))

        compose.onNodeWithText(failedText).assertExists()
        compose.onNodeWithText(pickAgain).assertExists()
    }

    @Test
    fun `pick again asks for a folder`() {
        var picked = 0
        setContent(
            state(AutoBackupCardState(enabled = true, folderName = "Backups", failed = true)),
            SettingsActions(onAutoBackupPickFolder = { picked++ }),
        )

        compose.onNodeWithText(pickAgain).performClick()

        assertEquals(1, picked)
    }

    @Test
    fun `back up now runs a backup`() {
        var runs = 0
        setContent(
            state(AutoBackupCardState(enabled = true, folderName = "Backups")),
            SettingsActions(onAutoBackupNow = { runs++ }),
        )

        compose.onNodeWithText(backUpNow).performClick()

        assertEquals(1, runs)
    }

    // The switch

    @Test
    fun `turning the switch on reports on`() {
        val changes = mutableListOf<Boolean>()
        setContent(state(AutoBackupCardState(enabled = false)), SettingsActions(onAutoBackupChange = { changes += it }))

        compose.onNodeWithText(switchLabel).performClick()

        assertEquals(listOf(true), changes)
    }

    @Test
    fun `turning the switch off reports off`() {
        val changes = mutableListOf<Boolean>()
        setContent(state(AutoBackupCardState(enabled = true, folderName = "Backups")), SettingsActions(onAutoBackupChange = { changes += it }))

        compose.onNodeWithText(switchLabel).performClick()

        assertEquals(listOf(false), changes)
    }
}
