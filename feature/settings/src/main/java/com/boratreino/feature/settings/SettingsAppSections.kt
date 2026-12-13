package com.boratreino.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.boratreino.core.settings.AppLanguage
import com.boratreino.core.ui.ExerciseCredit

@Composable
internal fun AboutSection(state: SettingsUiState) {
    SectionCard(stringResource(R.string.settings_about_title)) {
        Text(stringResource(R.string.settings_about, state.installedVersion), style = MaterialTheme.typography.bodyLarge)
        ExerciseCredit()
    }
}

@Composable
internal fun LanguageSection(state: SettingsUiState, actions: SettingsActions) {
    SectionCard(stringResource(R.string.settings_language_title)) {
        Column(Modifier.selectableGroup()) {
            AppLanguage.entries.forEach { option ->
                val selected = option == state.language
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(selected = selected, role = Role.RadioButton) { actions.onChooseLanguage(option) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(option.label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
