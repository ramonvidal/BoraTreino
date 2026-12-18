package com.boratreino.feature.progress

import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyTrendRules
import com.boratreino.core.model.MeasurementRules
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.TrendRules
import com.boratreino.core.model.TrendVerdict
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate
import kotlin.math.abs

/** At this font scale or above the measurement tiles go one per row, so the numbers keep their room. */
internal const val TILE_SINGLE_COLUMN_SCALE = 1.5f

/** Pure: tiles per row of the measurement grid. */
internal fun tileColumns(fontScale: Float): Int = if (fontScale >= TILE_SINGLE_COLUMN_SCALE) 1 else 2

/** Pure: whole days from the newest weight entry to [today]; null with no entries. */
internal fun daysSinceLastWeight(weights: List<WeightEntry>, today: LocalDate): Int? =
    latestWeight(weights)?.let { daysSince(it.date, today) }

/** One tile of the Body tab's grid: the latest value of a tape [type], its change over the period and the period's entry count. */
internal data class MeasureTile(
    val type: MeasurementType,
    /** The newest value in cm; null when this type was never measured. */
    val latestCm: Double?,
    /** Last minus first entry inside the period; null with fewer than two entries in it. */
    val changeCm: Double?,
    /** Entries of this type from [from] on (one per day). */
    val entriesInPeriod: Int,
)

/** Pure: one tile per [MeasurementType], in enum order, for the period starting at [from] (null = everything). */
internal fun measureTiles(measurements: List<BodyMeasurement>, from: LocalDate?): List<MeasureTile> =
    MeasurementType.entries.map { type ->
        val series = MeasurementRules.series(measurements, type, from)
        MeasureTile(
            type = type,
            latestCm = MeasurementRules.latest(measurements, type)?.valueCm,
            changeCm = MeasurementRules.change(series),
            entriesInPeriod = series.size,
        )
    }

/** The weekly weight change the trend rule is sure about: [verdict] is rising, falling or plateau, [perWeekKg] is the size, never negative. */
internal data class WeightTrend(val verdict: TrendVerdict, val perWeekKg: Double)

/** Pure: the trend of a weight [series] (oldest first), or null while there is not enough data for a verdict. */
internal fun weightTrend(series: List<Pair<LocalDate, Double>>): WeightTrend? {
    val result = TrendRules.verdict(series, minPoints = BodyTrendRules.MIN_BODY_POINTS)
    val fit = result.fit
    if (result.verdict == TrendVerdict.NOT_ENOUGH_DATA || fit == null) return null
    return WeightTrend(result.verdict, abs(fit.slopePerWeek))
}
