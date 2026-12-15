package com.boratreino.feature.today

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.boratreino.core.model.Record
import com.boratreino.core.model.TrainingSummary
import com.boratreino.core.ui.formatKg
import com.boratreino.core.ui.R as CoreUiR
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** One big number with its small label. */
internal data class SummaryStat(val value: String, val label: String)

/** Everything the sheet and the share picture say, already in the app's current language. */
internal data class SummaryTexts(
    val appName: String,
    val title: String,
    val routineName: String,
    val date: String,
    /** In this order, each only when it has something to say: Duration, Sets, Volume, Cardio, Exercises (2 to 5). */
    val stats: List<SummaryStat>,
    val recordsTitle: String,
    /** All the records of the training; the sheet shows up to 5, the picture up to 3. */
    val records: List<String>,
    val compareTitle: String,
    val comparison: List<String>,
)

internal const val SHEET_RECORDS = 5
internal const val PICTURE_RECORDS = 3

/** Builds the texts of [summary] from string resources. */
internal fun summaryTexts(resources: Resources, summary: TrainingSummary, locale: Locale = Locale.getDefault()): SummaryTexts {
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
    val volume = summary.volumeKg
    val volumeText = if (volume >= 1000.0) {
        val tonnes = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
            isGroupingUsed = false
        }.format(volume / 1000.0)
        resources.getString(R.string.summary_tonnes_value, tonnes)
    } else {
        resources.getString(R.string.summary_kg_value, formatKg(volume.roundToInt().toDouble(), locale))
    }
    val minutes = summary.durationMinutes
    val records = summary.records.map { event ->
        when (val record = event.record) {
            is Record.HeaviestWeight ->
                resources.getString(R.string.summary_record_heaviest, event.machine.name, formatKg(record.weightKg, locale))
            is Record.MostReps ->
                resources.getString(R.string.summary_record_most_reps, event.machine.name, record.reps, formatKg(record.weightKg, locale))
            is Record.LongestTime ->
                if (record.weightKg > 0.0) {
                    resources.getString(R.string.summary_record_longest_time, event.machine.name, record.seconds, formatKg(record.weightKg, locale))
                } else {
                    resources.getString(R.string.summary_record_longest_time_no_weight, event.machine.name, record.seconds)
                }
            is Record.LongestDistance ->
                if (record.weightKg > 0.0) {
                    resources.getString(R.string.summary_record_longest_distance, event.machine.name, record.distanceM, formatKg(record.weightKg, locale))
                } else {
                    resources.getString(R.string.summary_record_longest_distance_no_weight, event.machine.name, record.distanceM)
                }
        }
    }
    val comparison = buildList {
        summary.previous?.let { previous ->
            previous.volumeChangePercent?.let { percent ->
                val rounded = percent.roundToInt()
                add(
                    when {
                        rounded > 0 -> resources.getString(R.string.summary_compare_volume_up, rounded)
                        rounded < 0 -> resources.getString(R.string.summary_compare_volume_down, abs(rounded))
                        else -> resources.getString(R.string.summary_compare_volume_same)
                    },
                )
            }
            if (summary.workingSets > 0 || previous.workingSets > 0) add(
                when {
                    previous.setsChange > 0 -> resources.getString(R.string.summary_compare_sets_up, previous.setsChange)
                    previous.setsChange < 0 -> resources.getString(R.string.summary_compare_sets_down, abs(previous.setsChange))
                    else -> resources.getString(R.string.summary_compare_sets_same)
                },
            )
        }
    }
    val stats = buildList {
        if (minutes != null) {
            add(SummaryStat(resources.getString(R.string.summary_minutes_value, minutes), resources.getString(R.string.summary_duration)))
        }
        if (summary.workingSets > 0) add(SummaryStat(summary.workingSets.toString(), resources.getString(R.string.summary_sets)))
        if (volume > 0.0) add(SummaryStat(volumeText, resources.getString(R.string.summary_volume)))
        if (summary.cardioMinutes > 0) {
            add(SummaryStat(resources.getString(R.string.summary_minutes_value, summary.cardioMinutes), resources.getString(R.string.summary_cardio)))
        }
        add(SummaryStat(summary.machineCount.toString(), resources.getString(R.string.summary_machines)))
    }
    return SummaryTexts(
        appName = resources.getString(R.string.today_app_name),
        title = resources.getString(R.string.summary_title),
        routineName = summary.routineName ?: resources.getString(R.string.summary_free_training),
        date = summary.date.format(DateTimeFormatter.ofPattern(pattern, locale)),
        stats = stats,
        recordsTitle = resources.getString(R.string.summary_records_title),
        records = records,
        compareTitle = resources.getString(R.string.summary_compare_title),
        comparison = comparison,
    )
}

private const val WIDTH = 1080
private const val HEIGHT = 1350
// Monolito tokens (see core/ui theme): Page, Ink, Muted, Brand, Line.
private const val PAGE = 0xFF0E0F0C.toInt()
private const val INK = 0xFFF2F2EC.toInt()
private const val MUTED = 0xFF9A9C93.toInt()
private const val BRAND = 0xFFFEC204.toInt()
private const val LINE = 0xFF23251F.toInt()
private const val MARGIN = 90f
private const val DIVIDER_Y = 1080f
private const val DIVIDER_HEIGHT = 2f

private fun loadFont(context: Context, id: Int, fallback: Typeface): Typeface =
    runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback

/**
 * Draws the 1080 x 1350 dark Monolito share picture with plain android.graphics and writes it to
 * cacheDir/shared/training-<sessionId>.png. Nothing leaves the phone until the owner picks an app.
 */
internal fun renderSummaryPng(context: Context, summary: SummaryUi, texts: SummaryTexts): File {
    val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(PAGE)

    val grotesk = loadFont(context, CoreUiR.font.spacegrotesk_bold, Typeface.DEFAULT_BOLD)
    val interBold = loadFont(context, CoreUiR.font.inter_bold, Typeface.DEFAULT_BOLD)
    val inter = loadFont(context, CoreUiR.font.inter_regular, Typeface.DEFAULT)
    val innerWidth = WIDTH - 2 * MARGIN

    fun paint(size: Float, color: Int, face: Typeface) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = face
    }

    fun text(value: String, x: Float, y: Float, paint: TextPaint, width: Float = innerWidth) {
        canvas.drawText(TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString(), x, y, paint)
    }

    // Header: app name left, date right-aligned on the same baseline.
    val date = paint(36f, MUTED, inter).apply { textAlign = Paint.Align.RIGHT }
    val appName = paint(44f, BRAND, interBold)
    val dateWidth = date.measureText(texts.date)
    text(texts.appName, MARGIN, 150f, appName, innerWidth - dateWidth - 30f)
    text(texts.date, WIDTH - MARGIN, 150f, date, innerWidth)

    text(texts.title, MARGIN, 300f, paint(34f, MUTED, inter))
    text(texts.routineName, MARGIN, 470f, paint(160f, INK, grotesk))

    // The numbers in a 2-column grid (up to 5, so up to 3 rows); a third row gets a tighter step to clear the divider.
    val columnWidth = innerWidth / 2
    val rowStep = if (texts.stats.size > 4) 170f else 210f
    texts.stats.take(5).forEachIndexed { index, stat ->
        val x = MARGIN + (index % 2) * columnWidth
        val y = 650f + (index / 2) * rowStep
        text(stat.value, x, y, paint(100f, INK, grotesk), columnWidth - 20f)
        text(stat.label, x, y + 50f, paint(36f, MUTED, inter), columnWidth - 20f)
    }

    val records = texts.records.take(PICTURE_RECORDS)
    val compare = texts.comparison.joinToString("  ·  ")
    if (records.isNotEmpty() || compare.isNotEmpty()) {
        val divider = Paint().apply { color = LINE }
        canvas.drawRect(MARGIN, DIVIDER_Y, WIDTH - MARGIN, DIVIDER_Y + DIVIDER_HEIGHT, divider)
    }
    if (records.isNotEmpty()) {
        text(texts.recordsTitle, MARGIN, 1130f, paint(34f, BRAND, interBold))
        val line = paint(38f, INK, inter)
        records.forEachIndexed { index, record -> text(record, MARGIN, 1182f + index * 48f, line) }
    }
    if (compare.isNotEmpty()) {
        text(compare, MARGIN, if (records.isEmpty()) 1140f else 1325f, paint(32f, MUTED, inter))
    }

    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    val file = File(dir, "training-${summary.summary.sessionId}.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bitmap.recycle()
    return file
}
