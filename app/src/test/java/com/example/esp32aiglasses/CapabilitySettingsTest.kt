package com.example.esp32aiglasses

import org.junit.Assert.*
import org.junit.Test

class CapabilitySettingsTest {
    @Test fun defaultsPreserveMonologueAndPrivacy() {
        val c = CapabilitySettings()
        assertTrue(c.speechEnabled)
        assertFalse(c.musicEnabled)
        assertFalse(c.soundtrackExperimentEnabled)
        assertFalse(c.locationAwareness)
        assertFalse(c.webSearch)
        assertEquals("audius", c.musicSource)
        assertEquals("instrumentalOnly", c.vocalHandling)
    }
    @Test fun audiusStreamUsesOnlyValidatedTrackIds() {
        assertTrue(AudiusLibrary.validId("D7KyD"))
        assertFalse(AudiusLibrary.validId("../other"))
        assertFalse(AudiusLibrary.validId("https://example.com/a"))
        assertEquals("https://api.audius.co/v1/tracks/D7KyD/stream", AudiusLibrary.streamUrl("D7KyD"))
        assertThrows(IllegalArgumentException::class.java) { AudiusLibrary.streamUrl("../other") }
    }
    @Test fun audiusBackoffHonorsRetryAfter() {
        val now = 1_000_000L
        assertEquals(now + 120_000L, AudiusLibrary.retryUntil("30", now))
        assertEquals(now + 900_000L, AudiusLibrary.retryUntil("900", now))
        assertEquals(now + 21_600_000L, AudiusLibrary.retryUntil(null, now))
        assertFalse(AudiusLibrary.validKey("Bearer secret"))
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
        val c = CapabilitySettings(soundtrackExperimentEnabled = true).withOverrides(VibeOverrides(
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
    @Test fun disabledExperimentCannotBeActivatedByVibeCode() {
        for (mode in listOf("soundtrack", "monologueAndSoundtrack")) {
            val c = CapabilitySettings().withOverrides(VibeOverrides(outputMode = mode, musicSource = "audius"))
            assertFalse(c.soundtrackExperimentEnabled)
            assertFalse(c.musicEnabled)
            assertTrue(c.speechEnabled)
        }
    }
    @Test fun disablingExperimentRetainsModeWithoutUsingMusic() {
        val enabled = CapabilitySettings(soundtrackExperimentEnabled = true, outputMode = "soundtrack")
        val disabled = enabled.copy(soundtrackExperimentEnabled = false)
        assertTrue(enabled.musicEnabled)
        assertFalse(disabled.musicEnabled)
        assertTrue(disabled.speechEnabled)
        assertEquals("soundtrack", disabled.outputMode)
    }
    @Test fun enablingExperimentAloneDoesNotStartMusic() {
        val c = CapabilitySettings(soundtrackExperimentEnabled = true)
        assertTrue(c.speechEnabled)
        assertFalse(c.musicEnabled)
    }
    @Test fun musicOnlyDoesNotSpeak() {
        val c = CapabilitySettings(soundtrackExperimentEnabled = true).withOverrides(VibeOverrides(outputMode = "soundtrack"))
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
