package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Names and pruning of the automatic backups kept next to the manual ones. */
class AutoBackupRulesTest {
    private fun auto(date: String) = "boratreino-auto-$date.json"

    @Test
    fun `four automatic backups are kept`() {
        assertEquals(4, AutoBackupRules.KEEP)
    }

    @Test
    fun `the file name carries the ISO date`() {
        assertEquals("boratreino-auto-2026-12-13.json", AutoBackupRules.fileName(LocalDate.of(2026, 12, 13)))
    }

    @Test
    fun `a name made by fileName is an automatic file`() {
        assertTrue(AutoBackupRules.isAutoFile(AutoBackupRules.fileName(LocalDate.of(2026, 12, 13))))
    }

    @Test
    fun `other names are not automatic files`() {
        val others = listOf(
            "backup.json",
            "boratreino-auto-2026-12-13.txt",
            "my-boratreino-auto-2026-12-13.json",
            "boratreino-auto-2026-12-13.json.bak",
            "boratreino-auto-.json",
            "",
        )

        others.forEach { assertFalse(it, AutoBackupRules.isAutoFile(it)) }
    }

    @Test
    fun `a date that does not exist is not an automatic file`() {
        assertFalse(AutoBackupRules.isAutoFile("boratreino-auto-2026-02-30.json"))
    }

    @Test
    fun `a date that is not in ISO form is not an automatic file`() {
        assertFalse(AutoBackupRules.isAutoFile("boratreino-auto-2026-1-3.json"))
    }

    @Test
    fun `nothing is deleted while there are four or fewer automatic backups`() {
        val four = listOf("2026-12-01", "2026-12-08", "2026-12-15", "2026-12-22").map { auto(it) }

        assertTrue(AutoBackupRules.toDelete(four).isEmpty())
    }

    @Test
    fun `the oldest automatic backup is deleted when there are five`() {
        val five = listOf("2026-12-22", "2026-12-01", "2026-12-15", "2026-12-08", "2026-11-24").map { auto(it) }

        assertEquals(listOf(auto("2026-11-24")), AutoBackupRules.toDelete(five))
    }

    @Test
    fun `everything but the four newest is deleted`() {
        val seven = listOf("2026-12-01", "2026-11-03", "2026-12-08", "2026-10-27", "2026-12-15", "2026-11-17", "2026-12-22")
            .map { auto(it) }

        val deleted = AutoBackupRules.toDelete(seven)

        assertEquals(setOf(auto("2026-10-27"), auto("2026-11-03"), auto("2026-11-17")), deleted.toSet())
        assertEquals(3, deleted.size)
    }

    @Test
    fun `manual backups and other files are never deleted`() {
        val four = listOf("2026-12-01", "2026-12-08", "2026-12-15", "2026-12-22").map { auto(it) }
        val others = listOf("backup.json", "boratreino-auto-2026-01-01.txt", "boratreino-2025-01-01.json", "notes.json")

        assertTrue(AutoBackupRules.toDelete(four + others).isEmpty())
    }

    @Test
    fun `with other files present only the automatic ones beyond the four newest are listed`() {
        val six = listOf("2026-12-01", "2026-12-08", "2026-12-15", "2026-12-22", "2026-11-10", "2026-11-03")
            .map { auto(it) }
        val others = listOf("backup.json", "boratreino-auto-2026-09-01.txt")

        val deleted = AutoBackupRules.toDelete(six + others)

        assertEquals(setOf(auto("2026-11-03"), auto("2026-11-10")), deleted.toSet())
    }

    @Test
    fun `a name with an impossible date does not count towards the four`() {
        val four = listOf("2026-12-01", "2026-12-08", "2026-12-15", "2026-12-22").map { auto(it) }

        assertTrue(AutoBackupRules.toDelete(four + auto("2026-02-30")).isEmpty())
    }
}
