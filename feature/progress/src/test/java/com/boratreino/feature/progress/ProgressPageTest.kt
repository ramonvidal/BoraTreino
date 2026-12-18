package com.boratreino.feature.progress

import org.junit.Assert.assertEquals
import org.junit.Test

/** The four tabs and the saved page name to a page: the current names map to themselves, old ones carry over. */
class ProgressPageTest {
    @Test
    fun `the tab has four pages, Summary, Muscles, Strength and Body, in that order`() {
        assertEquals(
            listOf(ProgressPage.SUMMARY, ProgressPage.MUSCLES, ProgressPage.STRENGTH, ProgressPage.BODY),
            ProgressPage.entries,
        )
    }

    @Test
    fun `the current page names map to themselves`() {
        ProgressPage.entries.forEach { assertEquals(it, progressPageOf(it.name)) }
    }

    @Test
    fun `the old Overview name is the Summary tab`() {
        assertEquals(ProgressPage.SUMMARY, progressPageOf("OVERVIEW"))
    }

    @Test
    fun `the old Exercises name is the Strength tab`() {
        assertEquals(ProgressPage.STRENGTH, progressPageOf("EXERCISES"))
    }

    @Test
    fun `an unknown, empty or missing name is the Summary tab`() {
        assertEquals(ProgressPage.SUMMARY, progressPageOf("HABIT"))
        assertEquals(ProgressPage.SUMMARY, progressPageOf("SOMETHING_ELSE"))
        assertEquals(ProgressPage.SUMMARY, progressPageOf(""))
        assertEquals(ProgressPage.SUMMARY, progressPageOf(null))
    }

    @Test
    fun `names are case sensitive, the saved value is the enum name`() {
        assertEquals(ProgressPage.SUMMARY, progressPageOf("body"))
        assertEquals(ProgressPage.BODY, progressPageOf("BODY"))
    }
}
