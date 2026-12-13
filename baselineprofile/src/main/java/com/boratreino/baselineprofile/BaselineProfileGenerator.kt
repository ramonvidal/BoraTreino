package com.boratreino.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the app's Baseline Profile (startup, Today, an exercise, Calendar, Progress) on a connected
 * English emulator. Run by `./gradlew :app:generateBaselineProfile` (.github/workflows/baseline-profile.yml);
 * the result lands in app/src/main/generated/baselineProfiles/.
 *
 * Every step after startup is tolerant: a step whose screen element is not found is skipped, so a UI change
 * gives a smaller profile instead of a failed run.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = PACKAGE,
        maxIterations = MAX_ITERATIONS,
        stableIterations = STABLE_ITERATIONS,
        includeInStartupProfile = true,
    ) {
        // A notification permission dialog would cover the screens below.
        device.executeShellCommand("pm grant $PACKAGE android.permission.POST_NOTIFICATIONS")
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.text(TODAY)), UI_TIMEOUT)

        setUpIfFreshInstall()
        scrollToday()
        openAnExercise()
        openTab(CALENDAR)
        openTab(PROGRESS)
    }

    /** A fresh install shows "Set up in 3 steps" on Today: tick two exercises, keep the routine, finish. */
    private fun MacrobenchmarkScope.setUpIfFreshInstall() {
        val setup = find(By.text(SETUP_BUTTON), SHORT_TIMEOUT) ?: return
        setup.click()
        if (find(By.text(SETUP_GYM_TITLE), UI_TIMEOUT) == null) return
        SETUP_EXERCISES.forEach { name -> find(By.text(name), SHORT_TIMEOUT)?.click() }
        repeat(SETUP_NEXT_TAPS) { find(By.text(SETUP_NEXT), SHORT_TIMEOUT)?.click() }
        find(By.text(SETUP_FINISH), SHORT_TIMEOUT)?.click()
        device.wait(Until.hasObject(By.text(TODAY)), UI_TIMEOUT)
        // If the flow did not end on Today, go back there rather than lose the rest of the journey.
        if (!device.hasObject(By.text(TODAY))) device.pressBack()
        device.waitForIdle()
    }

    /** Scrolls Today down and back up, away from the bottom edge (a swipe from there is the home gesture). */
    private fun MacrobenchmarkScope.scrollToday() {
        val x = device.displayWidth / 2
        val top = device.displayHeight * SWIPE_TOP_TENTHS / TENTHS
        val bottom = device.displayHeight * SWIPE_BOTTOM_TENTHS / TENTHS
        device.swipe(x, bottom, x, top, SWIPE_STEPS)
        device.waitForIdle()
        device.swipe(x, top, x, bottom, SWIPE_STEPS)
        device.waitForIdle()
    }

    /** Opens the routine's next exercise (or one of the set-up ones) on Today, then goes back. */
    private fun MacrobenchmarkScope.openAnExercise() {
        val target = find(By.textStartsWith(HERO_START), SHORT_TIMEOUT)
            ?: find(By.textStartsWith(HERO_CONTINUE), SHORT_TIMEOUT)
            ?: SETUP_EXERCISES.firstNotNullOfOrNull { find(By.text(it), SHORT_TIMEOUT) }
            ?: return
        target.click()
        // The exercise screen hides the bottom bar; wait for that, then let it settle.
        device.wait(Until.gone(By.text(CALENDAR)), UI_TIMEOUT)
        device.waitForIdle()
        device.pressBack()
        device.wait(Until.hasObject(By.text(TODAY)), UI_TIMEOUT)
    }

    private fun MacrobenchmarkScope.openTab(label: String) {
        val tab = find(By.text(label), UI_TIMEOUT) ?: return
        tab.click()
        device.waitForIdle()
        // Let the tab load its data and draw.
        device.wait(Until.hasObject(By.text(label).selected(true)), SHORT_TIMEOUT)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.find(selector: BySelector, timeout: Long): UiObject2? =
        device.wait(Until.findObject(selector), timeout)

    private companion object {
        /** The sideload application id; the play flavor runs the same code. */
        const val PACKAGE = "com.boratreino"

        // Visible English text: app/src/main (tab labels), feature/today and feature/setup strings.
        const val TODAY = "Today"
        const val CALENDAR = "Calendar"
        const val PROGRESS = "Progress"
        const val SETUP_BUTTON = "Set up in 3 steps"
        const val SETUP_GYM_TITLE = "What does your gym have?"
        const val SETUP_NEXT = "Next"
        const val SETUP_FINISH = "Finish"
        const val HERO_START = "Start: "
        const val HERO_CONTINUE = "Continue: "

        /** Starter exercises in the first group (legs) of set-up's first step: StarterMachines in :core:model. */
        val SETUP_EXERCISES = listOf("Leg press", "Leg extension")

        /** Gym step to routine step, routine step to days step; the days step shows Finish. */
        const val SETUP_NEXT_TAPS = 2

        const val MAX_ITERATIONS = 8
        const val STABLE_ITERATIONS = 3
        const val UI_TIMEOUT = 10_000L
        const val SHORT_TIMEOUT = 2_000L
        const val TENTHS = 10
        const val SWIPE_TOP_TENTHS = 3
        const val SWIPE_BOTTOM_TENTHS = 6
        const val SWIPE_STEPS = 25
    }
}
