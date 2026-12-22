package com.boratreino.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boratreino.core.model.StarterMachine
import com.boratreino.core.ui.MachineThumb
import com.boratreino.core.ui.label
import kotlinx.coroutines.launch
import com.boratreino.core.ui.R as CoreUiR

internal data class PickerActions(
    val onBack: () -> Unit = {},
    val onOpenMachine: (machineId: Long) -> Unit = {},
    val onAddStarter: (StarterMachine) -> Unit = {},
    val onToggleMore: () -> Unit = {},
    val onNewMachine: () -> Unit = {},
    val onQueryChange: (String) -> Unit = {},
)

@Composable
internal fun PickerScreen(
    onBack: () -> Unit,
    /** Opens the machine; the second value is the routine to offer "Add to routine" for (null: no offer). */
    onOpenMachine: (machineId: Long, offerRoutineId: Long?) -> Unit,
    onNewMachine: () -> Unit,
    viewModel: PickerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    PickerContent(
        state = state,
        actions = PickerActions(
            onBack = onBack,
            // Added for today at once; the machine screen offers "Add to routine" when it applies.
            onOpenMachine = { id -> scope.launch { onOpenMachine(id, viewModel.routineToOffer(id)) } },
            // Added first, then opened: one tap from the list to the machine screen.
            onAddStarter = { starter ->
                scope.launch {
                    val id = viewModel.addStarter(starter)
                    onOpenMachine(id, viewModel.routineToOffer(id))
                }
            },
            onQueryChange = viewModel::setQuery,
            onToggleMore = viewModel::toggleMore,
            onNewMachine = onNewMachine,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickerContent(
    state: PickerUiState,
    actions: PickerActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.today_picker_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(painterResource(CoreUiR.drawable.ic_back), stringResource(CoreUiR.string.back))
                    }
                },
            )
        },
    ) { innerPadding ->
        if (!state.loaded) return@Scaffold
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Never focused by itself: the keyboard opens only when the field is tapped.
            item(key = "search") { SearchField(state.query, actions.onQueryChange) }
            recentSection(state, actions)
            cardioSection(state, actions)
            for (group in state.groups) {
                item(key = "gh-${group.group}") { SectionTitle(group.group.label()) }
                items(group.machines, key = { "m${it.id}" }) { machine ->
                    MachineRow(
                        machine.name,
                        machine.setupNote,
                        onClick = { actions.onOpenMachine(machine.id) },
                        leading = { RowThumb(machine) },
                    )
                }
            }
            moreSection(state, actions)
            item(key = "new") {
                AddButton(stringResource(R.string.today_new_machine), actions.onNewMachine)
            }
        }
    }
}

/** The search box at the top of the picker. */
@Composable
private fun SearchField(initial: String, onChange: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; onChange(it) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.today_search)) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { text = ""; onChange("") }) {
                    Icon(painterResource(CoreUiR.drawable.ic_close), stringResource(CoreUiR.string.cancel))
                }
            }
        },
        singleLine = true,
    )
}

/** Cardio, pinned under Recent: the owner's own cardio machines, then the library ones. */
private fun LazyListScope.cardioSection(state: PickerUiState, actions: PickerActions) {
    if (state.cardio.isEmpty() && state.cardioStarters.isEmpty()) return
    item(key = "cardio-h") { SectionTitle(stringResource(R.string.today_cardio)) }
    items(state.cardio, key = { "c${it.id}" }) { machine ->
        MachineRow(
            machine.name,
            machine.setupNote,
            onClick = { actions.onOpenMachine(machine.id) },
            leading = { RowThumb(machine) },
        )
    }
    items(state.cardioStarters, key = { "cs${it.name}" }) { starter ->
        MachineRow(
            starter.displayName(state.portuguese),
            null,
            onClick = { actions.onAddStarter(starter) },
            leading = { MachineThumb(starter.name, starter.muscleGroup, size = 44.dp) },
        )
    }
}

private fun LazyListScope.recentSection(state: PickerUiState, actions: PickerActions) {
    if (state.recent.isEmpty()) return
    item(key = "recent-h") { SectionTitle(stringResource(R.string.today_recent)) }
    items(state.recent, key = { "r${it.id}" }) { machine ->
        MachineRow(
            machine.name,
            machine.muscleGroup.label(),
            onClick = { actions.onOpenMachine(machine.id) },
            leading = { RowThumb(machine) },
        )
    }
}

private fun LazyListScope.moreSection(state: PickerUiState, actions: PickerActions) {
    if (state.starterGroups.isEmpty()) return
    item(key = "more-h") {
        MachineRow(
            title = stringResource(R.string.today_more_machines),
            supporting = null,
            onClick = actions.onToggleMore,
            trailing = {
                val icon = if (state.moreExpanded) CoreUiR.drawable.ic_expand_less else CoreUiR.drawable.ic_expand_more
                Icon(painterResource(icon), contentDescription = null)
            },
        )
    }
    if (!state.moreExpanded) return
    for (group in state.starterGroups) {
        item(key = "sh-${group.group}") { SectionTitle(group.group.label()) }
        items(group.starters, key = { "s${it.name}" }) { starter ->
            MachineRow(
                starter.displayName(state.portuguese),
                null,
                onClick = { actions.onAddStarter(starter) },
                leading = { MachineThumb(starter.name, starter.muscleGroup, size = 44.dp) },
            )
        }
    }
}
