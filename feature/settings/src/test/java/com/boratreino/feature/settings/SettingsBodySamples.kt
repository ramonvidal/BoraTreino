package com.boratreino.feature.settings

import com.boratreino.core.model.Sex

/** Fixed states of the "Your body" card for the screenshots. */
internal object SettingsBodySamples {
    private val filledDraft = BodyDraft(Sex.MALE, birthYear = 1990, heightCm = 180, weightKg = 80.0)

    /** Nothing typed yet. */
    val empty = BodyCardState(maxBirthYear = 2016)

    /** Part way: sex and height only, so no estimate yet. */
    val partial = BodyCardState(
        draft = BodyDraft(sex = Sex.FEMALE, heightCm = 165),
        maxBirthYear = 2016,
    )

    /** Complete, goal "keep weight". */
    val filled = BodyCardState(draft = filledDraft, basalKcal = 1750, restDayKcal = 2100, maxBirthYear = 2016)

    val goalOver = filled.copy(draft = filledDraft.copy(goalPercent = 10), restDayKcal = 2310)

    val goalUnder = filled.copy(draft = filledDraft.copy(goalPercent = -20), restDayKcal = 1680)

    val manualBasal = filled.copy(draft = filledDraft.copy(manualBmrKcal = 1500), basalKcal = 1500, restDayKcal = 1800)

    val switchedOff = filled.copy(showEstimate = false)

    // Number pad states

    val dialogBirthYear = empty.copy(dialog = BodyField.BIRTH_YEAR)

    val dialogHeightError = filled.copy(dialog = BodyField.HEIGHT, dialogError = true)

    val dialogWeight = filled.copy(dialog = BodyField.WEIGHT)

    val dialogBasal = filled.copy(dialog = BodyField.BASAL)
}
