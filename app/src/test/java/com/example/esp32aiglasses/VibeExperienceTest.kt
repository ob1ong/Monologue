package com.example.esp32aiglasses

import org.junit.Assert.*
import org.junit.Test

class VibeExperienceTest {
    private val base = VibeExperience("original", "Travel", "Describe the environment", 3, 25, true,
        listOf(VibeControl("Humour", "slider", 5, "Humour level")))

    @Test fun duplicatePreservesOriginalAndHasDistinctIdentity() {
        val duplicate = base.duplicate()
        assertNotEquals(base.id, duplicate.id)
        assertEquals("Travel (copy)", duplicate.name)
        assertEquals(base.instructions(), duplicate.instructions())
        assertEquals(base.interval, duplicate.interval)
        assertEquals(base.words, duplicate.words)
        assertEquals(base.onlyChanged, duplicate.onlyChanged)
        assertEquals("Travel", base.name)
    }

    @Test fun combinedExperienceKeepsEffectiveSettings() {
        val second = base.copy(id = "second", name = "Nature", interval = 8, words = 50, onlyChanged = false)
        val stacked = combineExperiences(listOf(base, second), "Stack")
        assertEquals(8, stacked.interval)
        assertEquals(50, stacked.words)
        assertFalse(stacked.onlyChanged)
    }
}
