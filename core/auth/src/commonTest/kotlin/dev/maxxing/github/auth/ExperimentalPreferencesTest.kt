package dev.maxxing.github.auth

import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExperimentalPreferencesTest {
    private val json = TokenStoreJson

    @Test
    fun defaultPreferencesEnableExpressiveUiOptOut() {
        val prefs = ExperimentalPreferences()
        assertTrue(prefs.expressiveUiEnabled)
    }

    @Test
    fun expressiveUiPreferenceRoundTripsThroughJson() {
        val disabled = ExperimentalPreferences(expressiveUiEnabled = false)
        val encoded = json.encodeToString(disabled)
        val decoded = json.decodeFromString<ExperimentalPreferences>(encoded)
        assertEquals(disabled, decoded)
        assertFalse(decoded.expressiveUiEnabled)
    }
}
