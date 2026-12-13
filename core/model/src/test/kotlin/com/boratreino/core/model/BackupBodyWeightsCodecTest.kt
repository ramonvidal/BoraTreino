package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** The body profile and weigh-ins in a backup (format 13), and older files without them. */
class BackupBodyWeightsCodecTest {
    private val exportedAt: Instant = Instant.parse("2026-12-01T08:00:00Z")

    private val body = BodyProfile(Sex.FEMALE, 1990, 165, 62.5, goalAdjustmentPercent = -10, manualBmrKcal = 1400)
    private val weights = listOf(
        WeightEntry(LocalDate.of(2026, 11, 1), 62.4),
        WeightEntry(LocalDate.of(2026, 10, 1), 63.1),
    )

    private fun history(body: BodyProfile?, weights: List<WeightEntry>) = BackupData(
        machines = emptyList(),
        plans = emptyList(),
        routines = emptyList(),
        items = emptyList(),
        sessions = emptyList(),
        sets = emptyList(),
        body = body,
        weights = weights,
    )

    /** A version 13 file with no training data and the given body value as JSON text. */
    private fun fileWithBody(bodyJson: String, weightsJson: String = "[]") =
        """{"app":"boratreino","version":13,"machines":[],"plans":[],"routines":[],"items":[],"sessions":[],"sets":[],""" +
            """"body":$bodyJson,"weights":$weightsJson}"""

    private val validBody = """{"sex":"FEMALE","birthYear":1990,"heightCm":165,"weightKg":62.5}"""

    // Round trip

    @Test
    fun `body and weigh-ins come back unchanged`() {
        val text = BackupCodec.encode(history(body, weights), exportedAt)

        val ok = BackupCodec.decode(text) as BackupDecodeResult.Ok

        assertEquals(body, ok.data.body)
        assertEquals(weights.toSet(), ok.data.weights.toSet())
        assertEquals(weights.size, ok.data.weights.size)
    }

    @Test
    fun `no body and no weigh-ins come back as null and empty`() {
        val text = BackupCodec.encode(history(null, emptyList()), exportedAt)

        val ok = BackupCodec.decode(text) as BackupDecodeResult.Ok

        assertNull(ok.data.body)
        assertTrue(ok.data.weights.isEmpty())
    }

    @Test
    fun `a backup written now is format 13 and names the body and weigh-ins`() {
        val text = BackupCodec.encode(history(body, weights), exportedAt)

        assertTrue(text.startsWith("{\"app\":\"boratreino\",\"version\":13"))
        assertTrue(text.contains("\"sex\":\"FEMALE\""))
        assertTrue(text.contains("\"heightCm\":165"))
        assertTrue(text.contains("\"manualBmrKcal\":1400"))
        assertTrue(text.contains("\"date\":\"2026-11-01\""))
        assertTrue(text.contains("\"kg\":62.4"))
    }

    // Older files

    @Test
    fun `a version 12 file without body or weights imports with null and empty`() {
        val version12 = """
            {"app":"boratreino","version":12,"exportedAt":"2026-11-02T20:15:30.250Z",
             "machines":[],"plans":[],"routines":[],"items":[],"sessions":[],"sets":[]}
        """.trimIndent()

        val result = BackupCodec.decode(version12)

        assertTrue("expected Ok, got $result", result is BackupDecodeResult.Ok)
        val ok = result as BackupDecodeResult.Ok
        assertNull(ok.data.body)
        assertTrue(ok.data.weights.isEmpty())
    }

    @Test
    fun `a version 13 file with a null body and no weights list imports with null and empty`() {
        val json = """{"app":"boratreino","version":13,"machines":[],"plans":[],"routines":[],"items":[],"sessions":[],"sets":[],"body":null}"""

        val ok = BackupCodec.decode(json) as BackupDecodeResult.Ok

        assertNull(ok.data.body)
        assertTrue(ok.data.weights.isEmpty())
    }

    @Test
    fun `a valid body written by hand is read`() {
        val ok = BackupCodec.decode(fileWithBody(validBody)) as BackupDecodeResult.Ok

        assertEquals(BodyProfile(Sex.FEMALE, 1990, 165, 62.5), ok.data.body)
    }

    // Bad body and weigh-ins

    @Test
    fun `an unknown sex is invalid`() {
        val bad = """{"sex":"OTHER","birthYear":1990,"heightCm":165,"weightKg":62.5}"""

        assertTrue(BackupCodec.decode(fileWithBody(bad)) is BackupDecodeResult.Invalid)
    }

    @Test
    fun `a body without its height is invalid`() {
        val bad = """{"sex":"MALE","birthYear":1990,"weightKg":62.5}"""

        assertTrue(BackupCodec.decode(fileWithBody(bad)) is BackupDecodeResult.Invalid)
    }

    @Test
    fun `a height written as text is invalid`() {
        val bad = """{"sex":"MALE","birthYear":1990,"heightCm":"tall","weightKg":62.5}"""

        assertTrue(BackupCodec.decode(fileWithBody(bad)) is BackupDecodeResult.Invalid)
    }

    @Test
    fun `a body that is not an object is invalid`() {
        assertTrue(BackupCodec.decode(fileWithBody("\"FEMALE\"")) is BackupDecodeResult.Invalid)
    }

    @Test
    fun `a weigh-in with an impossible date is invalid`() {
        val bad = """[{"date":"2026-13-01","kg":60}]"""

        assertTrue(BackupCodec.decode(fileWithBody(validBody, bad)) is BackupDecodeResult.Invalid)
    }

    @Test
    fun `a weigh-in without its weight is invalid`() {
        val bad = """[{"date":"2026-11-01"}]"""

        assertTrue(BackupCodec.decode(fileWithBody(validBody, bad)) is BackupDecodeResult.Invalid)
    }
}
