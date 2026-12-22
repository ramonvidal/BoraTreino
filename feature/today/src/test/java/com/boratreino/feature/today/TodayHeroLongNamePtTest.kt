package com.boratreino.feature.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The same long-name hero check in Baianês: "Concluir treino" keeps its shape next to a long routine name. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h1600dp")
class TodayHeroLongNamePtTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `in pt with a long routine name Concluir treino keeps its shape and the switcher stays`() {
        compose.setHeroWithName(LONG_NAME_PT)

        assertFinishIsNotSqueezed(compose, "Concluir treino")
        compose.switcher(LONG_NAME_PT).assertIsDisplayed()
    }
}
