package com.boratreino.feature.progress

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressMachineRouteTest {

    @Test
    fun `progressMachineRoute opens the progress of that exercise`() {
        assertEquals("progress/machine/7", progressMachineRoute(7))
    }

    @Test
    fun `progressMachineRoute is the same route the Progress tab opens for an exercise`() {
        assertEquals(machineProgressRoute(7), progressMachineRoute(7))
    }
}
