package com.boratreino

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiScrollable
import androidx.test.uiautomator.UiSelector
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.ByteArrayOutputStream

/**
 * Smoke tests against the real installed app (no Hilt test setup, no fakes), driven with UiAutomator.
 * They assume an English emulator, the sideload debug variant (application id `com.boratreino`).
 */
class DeviceSmokeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context: Context = instrumentation.targetContext
    private val pkg = context.packageName

    // The instrumentation runs inside the app's own process, so nothing here may force-stop, kill or
    // clear the package under test; launching uses CLEAR_TASK instead.

    /** On failure, prints what the screen showed: the CI text log is the only thing we can read. */
    @get:Rule
    val dumpOnFailure = object : TestWatcher() {
        override fun failed(e: Throwable?, description: Description?) {
            runCatching {
                val out = ByteArrayOutputStream()
                device.dumpWindowHierarchy(out)
                val xml = out.toString("UTF-8")
                val texts = Regex("""text="([^"]+)"""").findAll(xml).map { it.groupValues[1] }.toList()
                Log.e(TAG, "FAILED ${description?.methodName}: ${e?.message}")
                Log.e(TAG, "Visible texts: $texts")
                Log.e(TAG, "Window hierarchy:\n$xml")
                println("FAILED ${description?.methodName}: ${e?.message}\nVisible texts: $texts")
            }
        }
    }

    @Before
    fun setUp() {
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        device.pressHome()
        // Rest alarm needs both; the shell identity of UiAutomation is allowed to grant them.
        device.executeShellCommand("pm grant $pkg android.permission.POST_NOTIFICATIONS")
        device.executeShellCommand("appops set $pkg SCHEDULE_EXACT_ALARM allow")
        clearNotifications()
    }

    @After
    fun tearDown() {
        device.wakeUp()
        device.executeShellCommand("cmd statusbar collapse")
        device.pressHome()
    }

    @Test
    fun appOpensOnTheTodayTab() {
        launchApp()
        assertNotNull("Today tab not shown", device.wait(Until.findObject(By.text(TODAY)), UI_TIMEOUT))
        assertTrue("App crashed or left the foreground", device.hasObject(By.pkg(pkg)))
    }

    @Test
    fun restOverNotificationArrivesWithAppInBackground() {
        launchApp()
        startRestAlarmTest()
        device.pressHome()
        assertRestOverNotification(WAIT_BACKGROUND_MS)
    }

    @Test
    fun restOverNotificationArrivesWithScreenOff() {
        launchApp()
        startRestAlarmTest()
        device.sleep()
        Thread.sleep(SCREEN_OFF_WAIT_MS)
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        assertRestOverNotification(WAIT_AFTER_WAKE_MS)
    }

    private fun launchApp() {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)!!
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        assertTrue("App did not come to the foreground", device.wait(Until.hasObject(By.pkg(pkg).depth(0)), UI_TIMEOUT))
    }

    /** Settings tab, Training page, "Test the alarm (15 s)". */
    private fun startRestAlarmTest() {
        val settingsTab = device.wait(Until.findObject(By.text(SETTINGS)), UI_TIMEOUT)
        assertNotNull("Settings tab not shown", settingsTab)
        settingsTab.click()
        val training = device.wait(Until.findObject(By.text(TRAINING)), UI_TIMEOUT)
        assertNotNull("Training page row not shown (tapped Settings tab)", training)
        training.click()
        assertTrue(
            "Training page did not open: \"$REST_TIMER\" not shown after tapping the Training row",
            device.wait(Until.hasObject(By.text(REST_TIMER)), UI_TIMEOUT),
        )
        val button = findOnPage(TEST_ALARM)
        assertNotNull("Test the alarm button not found on the Training page (\"$REST_TIMER\" was shown)", button)
        button!!.click()
    }

    private fun findNow(text: String) =
        device.findObject(By.text(text)) ?: device.findObject(By.textContains(text.substringBefore(" (")))

    /** Looks for [text], scrolling the page down: scrollUntil first, then plain swipes. */
    private fun findOnPage(text: String): androidx.test.uiautomator.UiObject2? {
        findNow(text)?.let { return it }
        runCatching {
            device.findObject(By.scrollable(true))
                ?.scrollUntil(Direction.DOWN, Until.hasObject(By.textContains(text.substringBefore(" ("))))
        }
        findNow(text)?.let { return it }
        val w = device.displayWidth
        val h = device.displayHeight
        repeat(SWIPES) {
            // Away from the bottom edge: a swipe that starts there is the home gesture and leaves the app.
            device.swipe(w / 2, h * 6 / 10, w / 2, h * 3 / 10, SWIPE_STEPS)
            device.waitForIdle()
            findNow(text)?.let { return it }
        }
        return null
    }

    /** Polls the shade until the "Rest over" notification shows, or fails after [timeoutMs]. */
    private fun assertRestOverNotification(timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        var found = false
        while (!found && System.currentTimeMillis() < deadline) {
            device.openNotification()
            found = device.wait(Until.hasObject(By.text(REST_OVER)), SHADE_POLL_MS)
            if (!found) {
                device.executeShellCommand("cmd statusbar collapse")
                Thread.sleep(POLL_PAUSE_MS)
            }
        }
        assertTrue("\"$REST_OVER\" notification did not arrive", found)
    }

    /** Best effort: leaves the shade empty so an old notification can't satisfy a test. */
    private fun clearNotifications() {
        device.openNotification()
        device.wait(Until.hasObject(By.res("com.android.systemui:id/notification_stack_scroller")), SHADE_POLL_MS)
        val clear = device.findObject(By.text("Clear all")) ?: device.findObject(By.text("Clear"))
        clear?.click()
        device.executeShellCommand("cmd statusbar collapse")
        device.pressHome()
    }

    private companion object {
        const val TAG = "DeviceSmokeTest"
        // Strings from app, feature/settings and core/notify (English).
        const val TODAY = "Today"
        const val SETTINGS = "Settings"
        const val TRAINING = "Training"
        const val REST_TIMER = "Rest timer"
        const val SWIPES = 8
        const val SWIPE_STEPS = 25
        const val TEST_ALARM = "Test the alarm (15 s)"
        const val REST_OVER = "Rest over"

        const val UI_TIMEOUT = 20_000L
        const val SHADE_POLL_MS = 5_000L
        const val POLL_PAUSE_MS = 1_000L
        // The alarm is 15 s; generous margins for a slow CI emulator.
        const val WAIT_BACKGROUND_MS = 45_000L
        const val SCREEN_OFF_WAIT_MS = 25_000L
        const val WAIT_AFTER_WAKE_MS = 20_000L
    }
}
