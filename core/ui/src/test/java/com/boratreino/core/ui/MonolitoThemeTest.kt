package com.boratreino.core.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.ui.theme.BoraTreinoTheme
import com.boratreino.core.ui.theme.Monolito
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The Monolito palette: the exact tokens, how the colour scheme maps them, and the contrast of the key pairs. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h600dp")
class MonolitoThemeTest {
    @get:Rule
    val compose = createComposeRule()

    /** The colour scheme the app shows for the given darkTheme flag, read from the theme while composing. */
    private fun schemeFor(darkTheme: Boolean): ColorScheme {
        var scheme: ColorScheme? = null
        compose.setContent {
            BoraTreinoTheme(darkTheme = darkTheme) {
                scheme = MaterialTheme.colorScheme
            }
        }
        compose.waitForIdle()
        return checkNotNull(scheme)
    }

    // The tokens

    @Test
    fun `the Monolito tokens hold the owner's hex values`() {
        assertEquals(Color(0xFF0E0F0C), Monolito.Page)
        assertEquals(Color(0xFF1A1C17), Monolito.Card)
        assertEquals(Color(0xFF23251F), Monolito.Tile)
        assertEquals(Color(0xFF23251F), Monolito.Line)
        assertEquals(Color(0xFF34372F), Monolito.Outline)
        assertEquals(Color(0xFFF2F2EC), Monolito.Ink)
        assertEquals(Color(0xFF9A9C93), Monolito.Muted)
        assertEquals(Color(0xFFFEC204), Monolito.Brand)
        assertEquals(Color(0xFF0E0F0C), Monolito.OnBrand)
        assertEquals(Color(0xFF33290A), Monolito.BrandSoft)
        assertEquals(Color(0xFFB88A00), Monolito.BrandDeep)
        assertEquals(Color(0xFFFEC204), Monolito.Ok)
        assertEquals(Color(0xFF33290A), Monolito.OkSoft)
        assertEquals(Color(0xFFFF7AB0), Monolito.Pink)
        assertEquals(Color(0xFF3A1F2B), Monolito.PinkSoft)
        assertEquals(Color(0xFFFF9F5A), Monolito.Warn)
        assertEquals(Color(0xFF2E1B0D), Monolito.WarnSoft)
        assertEquals(Color(0xFF6B3A14), Monolito.WarnBorder)
        assertEquals(Color(0xFFFF8A80), Monolito.Error)
    }

    @Test
    fun `Warn differs from the Brand and Ok accent`() {
        assertTrue(Monolito.Warn != Monolito.Brand)
        assertTrue(Monolito.Warn != Monolito.Ok)
    }

    // The colour scheme

    @Test
    fun `primary is Brand and onPrimary is OnBrand`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Brand, scheme.primary)
        assertEquals(Monolito.OnBrand, scheme.onPrimary)
    }

    @Test
    fun `primaryContainer is Brand with OnBrand text on it`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Brand, scheme.primaryContainer)
        assertEquals(Monolito.OnBrand, scheme.onPrimaryContainer)
    }

    @Test
    fun `inversePrimary is the dark yellow`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Color(0xFF7A5C00), scheme.inversePrimary)
    }

    @Test
    fun `secondary is Brand too`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Brand, scheme.secondary)
    }

    @Test
    fun `background and surface are the page colour`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Page, scheme.background)
        assertEquals(Monolito.Page, scheme.surface)
    }

    @Test
    fun `surfaceVariant is the tile colour and onSurfaceVariant the muted grey`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Tile, scheme.surfaceVariant)
        assertEquals(Monolito.Muted, scheme.onSurfaceVariant)
    }

    @Test
    fun `the container surfaces are the card colour except the highest which is the tile colour`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Card, scheme.surfaceContainerLowest)
        assertEquals(Monolito.Card, scheme.surfaceContainerLow)
        assertEquals(Monolito.Card, scheme.surfaceContainer)
        assertEquals(Monolito.Card, scheme.surfaceContainerHigh)
        assertEquals(Monolito.Tile, scheme.surfaceContainerHighest)
    }

    @Test
    fun `outline is Outline and outlineVariant is Line`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Outline, scheme.outline)
        assertEquals(Monolito.Line, scheme.outlineVariant)
    }

    @Test
    fun `error is the error red with its dark container`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Error, scheme.error)
        assertEquals(Color(0xFF3A1512), scheme.errorContainer)
    }

    @Test
    fun `the inverse roles are Ink and Page`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Ink, scheme.inverseSurface)
        assertEquals(Monolito.Page, scheme.inverseOnSurface)
    }

    // The app is always dark

    @Test
    fun `the light flag gives the same Monolito scheme`() {
        val scheme = schemeFor(darkTheme = false)

        assertEquals(Monolito.Page, scheme.background)
        assertEquals(Monolito.Brand, scheme.primary)
    }

    @Test
    fun `the dark flag gives the same Monolito scheme`() {
        val scheme = schemeFor(darkTheme = true)

        assertEquals(Monolito.Page, scheme.background)
        assertEquals(Monolito.Brand, scheme.primary)
    }

    // Contrast

    /** WCAG relative luminance of an sRGB colour. */
    private fun luminance(color: Color): Double {
        fun linear(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }

    /** WCAG contrast ratio between two colours, from 1 to 21. */
    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    @Test
    fun `Ink on Page has a contrast of at least 4_5 to 1`() {
        assertTrue(contrast(Monolito.Ink, Monolito.Page) >= 4.5)
    }

    @Test
    fun `Ink on Card has a contrast of at least 4_5 to 1`() {
        assertTrue(contrast(Monolito.Ink, Monolito.Card) >= 4.5)
    }

    @Test
    fun `Muted on Page has a contrast of at least 4_5 to 1`() {
        assertTrue(contrast(Monolito.Muted, Monolito.Page) >= 4.5)
    }

    @Test
    fun `Muted on Card has a contrast of at least 4_5 to 1`() {
        assertTrue(contrast(Monolito.Muted, Monolito.Card) >= 4.5)
    }

    @Test
    fun `OnBrand on Brand has a contrast of at least 4_5 to 1`() {
        assertTrue(contrast(Monolito.OnBrand, Monolito.Brand) >= 4.5)
    }

    @Test
    fun `Warn on WarnSoft has a contrast of at least 4_5 to 1`() {
        assertTrue(contrast(Monolito.Warn, Monolito.WarnSoft) >= 4.5)
    }
}
