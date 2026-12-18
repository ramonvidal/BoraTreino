package com.boratreino.feature.progress

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.WeightEntry
import com.boratreino.core.ui.BoraButton
import java.time.LocalDate
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

private const val HERO_WEIGHT_SIZE = 56
private const val TILE_VALUE_SIZE = 26

/**
 * The Body tab: the weight card with its "Log weight" button, the measurement tiles (each with its own "+"), the
 * detail of the tile or of the weight picked, the waist to hip ratio and the collapsed "Estimates". Drawn from its
 * state alone; it hosts the one log sheet (see [rememberMeasurementLogger]).
 */
@Composable
internal fun BodyContent(
    state: StatsUiState,
    actions: StatsActions,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val report = state.report
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var estimatesOpen by rememberSaveable { mutableStateOf(false) }
    val openLog = rememberMeasurementLogger(state, actions)
    val selected = MeasureChoice.fromKey(selectedKey)
    val keys = pageItemKeys(ProgressPage.BODY, state, measureDetail = selected != null)
    LazyColumn(
        modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = PageSidePadding, end = PageSidePadding, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (report == null) return@LazyColumn
        items(keys.size, key = { keys[it] }) { index ->
            when (keys[index]) {
                ItemKey.WEIGHT -> WeightHeroCard(
                    weights = state.weights,
                    from = report.from,
                    today = report.to,
                    onLog = { openLog(MeasureChoice.Weight) },
                    onHistory = { selectedKey = MeasureChoice.Weight.key },
                )
                ItemKey.MEASURE_GRID -> MeasureTileGrid(
                    tiles = measureTiles(state.measurements, report.from),
                    selected = selected,
                    onSelect = { choice -> selectedKey = if (choice == selected) null else choice.key },
                    onAdd = { choice -> openLog(choice) },
                )
                ItemKey.MEASURE_DETAIL -> selected?.let { choice ->
                    MeasurementsCard(
                        measurements = state.measurements,
                        from = report.from,
                        today = report.to,
                        selected = choice,
                        onSelect = {},
                        onLog = { openLog(choice) },
                        onDelete = { actions.onDeleteMeasurement(it.id) },
                        onUndo = actions.onUndoDeleteMeasurement,
                        weights = state.weights,
                        onDeleteWeight = { actions.onDeleteWeight(it.date) },
                        onUndoWeight = actions.onUndoDeleteWeight,
                        showChips = false,
                    )
                }
                AnalysisCard.PROPORTIONS.name -> ProportionsCard(report.waistHip, report.to)
                ItemKey.ESTIMATES -> EstimatesSection(
                    subtitle = stringResource(R.string.estimates_body_hint),
                    expanded = estimatesOpen,
                    onToggle = { estimatesOpen = !estimatesOpen },
                ) {
                    val cards = estimateCardsOf(state, ProgressPage.BODY)
                    if (AnalysisCard.BODY_COMPOSITION in cards) BodyCompositionCard(state, report.to)
                    if (AnalysisCard.ENERGY in cards) state.energy?.let { EnergyCard(it) }
                }
                else -> Unit
            }
        }
    }
}

/** "Weight" in brand colour, the latest kg large with "N days ago" at the right, the change, a chart and a full-width "Log weight". */
@Composable
internal fun WeightHeroCard(
    weights: List<WeightEntry>,
    from: LocalDate?,
    today: LocalDate,
    onLog: () -> Unit,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val latest = latestWeight(weights)
    val series = weightSeries(weights, from)
    val line = weightChangeLine(weights, from)
    HighlightCard(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.progress_metric_weight).uppercase(Locale.getDefault()),
                style = captionStyle(),
                color = colors.primary,
                modifier = Modifier.weight(1f),
            )
            daysSinceLastWeight(weights, today)?.let { days ->
                Text(daysAgoText(days), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        if (latest == null) {
            Text(
                stringResource(R.string.stats_weight_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        } else {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(formatDecimal(latest.kg, 1), style = numberStyle(HERO_WEIGHT_SIZE))
                Text(
                    stringResource(R.string.body_unit_kg),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            if (line != null) {
                Text(line, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (series.size >= 2) {
                MeasurementChart(
                    values = series.map { it.second },
                    name = stringResource(R.string.progress_metric_weight),
                    descriptionRes = R.string.stats_weight_chart,
                )
            }
        }
        BoraButton(
            text = stringResource(R.string.body_log_weight),
            onClick = onLog,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            leadingIcon = CoreUiR.drawable.ic_add,
        )
        if (latest != null) {
            Row(
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onHistory),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.body_history),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                )
                Icon(
                    painterResource(CoreUiR.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * "Measurements": one tile per tape type, [tileColumns] to a row. A tap on a tile calls [onSelect] (the detail card opens
 * under the grid), the small "+" calls [onAdd] with that type.
 */
@Composable
internal fun MeasureTileGrid(
    tiles: List<MeasureTile>,
    selected: MeasureChoice?,
    onSelect: (MeasureChoice) -> Unit,
    onAdd: (MeasureChoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val columns = tileColumns(LocalDensity.current.fontScale)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.stats_measure_title).uppercase(Locale.getDefault()),
            style = captionStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        tiles.chunked(columns).forEach { rowTiles ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowTiles.forEach { tile ->
                    val choice = MeasureChoice.Tape(tile.type)
                    MeasureTileCard(
                        tile = tile,
                        selected = selected == choice,
                        onSelect = { onSelect(choice) },
                        onAdd = { onAdd(choice) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Keeps the tile widths equal when the last row is not full.
                repeat(columns - rowTiles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One tile: the name, the latest value in cm (or a dash), the change in the period, and a small "+" at the corner. */
@Composable
internal fun MeasureTileCard(
    tile: MeasureTile,
    selected: Boolean,
    onSelect: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val name = tile.type.label()
    val addDescription = stringResource(R.string.body_tile_add, name)
    val sub = when {
        tile.latestCm == null -> stringResource(R.string.body_tile_none)
        tile.changeCm != null -> stringResource(R.string.body_tile_change, signedDecimal(tile.changeCm))
        tile.entriesInPeriod == 1 -> stringResource(R.string.body_tile_one)
        else -> stringResource(R.string.body_tile_no_period)
    }
    Box(
        modifier
            .clip(shape)
            .background(colors.surfaceVariant)
            .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant), shape)
            .clickable(role = Role.Button, onClick = onSelect),
    ) {
        Column(Modifier.padding(start = 14.dp, top = 12.dp, end = 52.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    tile.latestCm?.let { formatDecimal(it, 1) } ?: stringResource(R.string.body_value_none),
                    style = numberStyle(TILE_VALUE_SIZE),
                )
                if (tile.latestCm != null) {
                    Text(
                        stringResource(R.string.body_unit_cm),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }
            Text(sub, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .clickable(role = Role.Button, onClick = onAdd)
                .semantics { contentDescription = addDescription },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(colors.background), contentAlignment = Alignment.Center) {
                Icon(painterResource(CoreUiR.drawable.ic_add), contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
