package com.example.esp32aiglasses

import org.junit.Assert.*
import org.junit.Test

class CapabilitySettingsTest {
    @Test fun defaultsPreserveMonologueAndPrivacy() {
        val c = CapabilitySettings()
        assertTrue(c.speechEnabled)
        assertFalse(c.musicEnabled)
        assertFalse(c.locationAwareness)
        assertFalse(c.webSearch)
        assertEquals("catalogue", c.musicSource)
        assertEquals("instrumentalOnly", c.vocalHandling)
    }
    @Test fun importedOverridesCannotExpandPrivacyPermissions() {
        val c = CapabilitySettings().withOverrides(VibeOverrides(
            locationAwareness = true, locationPrecision = "precise", webSearch = true
        ))
        assertFalse(c.locationAwareness)
        assertEquals("approximate", c.locationPrecision)
        assertFalse(c.webSearch)
    }
    @Test fun authorisedCapabilitiesCanBeNarrowedByAnExperience() {
        val global = CapabilitySettings(locationAwareness = true, locationPrecision = "precise", webSearch = true)
        val c = global.withOverrides(VibeOverrides(locationAwareness = false,
            locationPrecision = "approximate", webSearch = false))
        assertFalse(c.locationAwareness)
        assertEquals("approximate", c.locationPrecision)
        assertFalse(c.webSearch)
    }
    @Test fun combinedModeKeepsSpeechAndMusic() {
        val c = CapabilitySettings().withOverrides(VibeOverrides(
            outputMode = "monologueAndSoundtrack", musicVolume = 45,
            duckingVolume = 10, minimumSongIntervalSeconds = 120
        ))
        assertTrue(c.speechEnabled)
        assertTrue(c.musicEnabled)
        assertEquals(45, c.musicVolume)
        assertEquals(10, c.duckingVolume)
        assertEquals(120, c.minimumSongIntervalSeconds)
        assertEquals("instrumentalOnly", c.vocalHandling)
    }
    @Test fun musicOnlyDoesNotSpeak() {
        val c = CapabilitySettings().withOverrides(VibeOverrides(outputMode = "soundtrack"))
        assertTrue(c.musicEnabled)
        assertFalse(c.speechEnabled)
    }
    @Test fun stackedExperiencesKeepLastExplicitOverride() {
        val a = VibeExperience("a", "Travel", "Observe", 4, 25, true,
            emptyList(), VibeOverrides(musicVolume = 40, outputMode = "soundtrack"))
        val b = a.copy(id = "b", name = "Nature", overrides = VibeOverrides(musicVolume = 60))
        val combined = combineExperiences(listOf(a,b), "Stack")
        assertEquals(60, combined.overrides.musicVolume)
        assertEquals("soundtrack", combined.overrides.outputMode)
    }
}
