package com.boratreino.core.notify

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/** Exact alarms follow what the system says on Android 12 and later. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RestAlarmAccessTest {
    @After
    fun reset() = ShadowAlarmManager.setCanScheduleExactAlarms(true)

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `exact alarms are allowed when the system allows them`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)

        assertTrue(RestAlarmAccess.exactAlarmsAllowed(context))
    }

    @Test
    fun `exact alarms are not allowed when the system refuses them`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)

        assertFalse(RestAlarmAccess.exactAlarmsAllowed(context))
    }
}

/** Below Android 12 exact alarms need no permission, so they count as allowed whatever the system reports. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class RestAlarmAccessBeforeAndroid12Test {
    @Test
    fun `exact alarms are allowed below Android 12`() {
        assertTrue(RestAlarmAccess.exactAlarmsAllowed(RuntimeEnvironment.getApplication()))
    }
}
