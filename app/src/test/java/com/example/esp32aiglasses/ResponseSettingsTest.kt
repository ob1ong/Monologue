package com.example.esp32aiglasses

import org.junit.Assert.*
import org.junit.Test

class ResponseSettingsTest {
    @Test fun queueLimits() {
        for (ahead in 0..5) {
            assertTrue(hasResponseSlot(ahead, ahead))
            assertFalse(hasResponseSlot(ahead + 1, ahead))
        }
    }
    @Test fun promptAndTokenLimits() {
        assertTrue(buildAnalysisPrompt("", 25, emptyList()).contains("Describe the visible scene"))
        assertTrue(buildAnalysisPrompt("Read signs", 50, listOf("A shop")).contains("A shop"))
        assertEquals(80, responseTokenLimit(25))
        assertTrue(responseTokenLimit(100) > responseTokenLimit(10))
    }
    @Test fun sceneChanges() {
        assertEquals(0.0, sceneDifference(intArrayOf(10, 20), intArrayOf(10, 20)), 0.001)
        assertEquals(25.0, sceneDifference(intArrayOf(10, 20), intArrayOf(30, 50)), 0.001)
    }
    @Test fun sensitivityAndForcedRefresh() {
        val prior = intArrayOf(100, 100, 100, 100)
        val current = intArrayOf(112, 112, 112, 112)
        assertTrue(MonologueDefaults.ONLY_CHANGED)
        assertEquals(12, MonologueDefaults.SCENE_THRESHOLD)
        assertEquals(25, MonologueDefaults.MAX_SCENE_SILENCE_SECONDS)
        assertTrue(sceneHasChanged(null, current, 12))
        assertTrue(sceneHasChanged(prior, current, 12))
        assertFalse(sceneHasChanged(prior, current, 20))
        assertFalse(shouldAnalyzeScene(true, false, 24_999L, 25))
        assertTrue(shouldAnalyzeScene(true, false, 25_000L, 25))
        assertTrue(shouldAnalyzeScene(true, true, 0, 25))
        assertTrue(shouldAnalyzeScene(false, false, 0, 25))
    }
    @Test fun batterySaverIncreasesPredictedRuntime() {
        val normal = estimateBatteryRuntime(3000, "QVGA", 10, 1, 25, 1f, 2, false, false)
        val saver = estimateBatteryRuntime(3000, "QVGA", 10, 1, 25, 1f, 2, false, true)
        assertTrue(saver.first > normal.first)
        assertTrue(saver.second > normal.second)
        val largerBattery = estimateBatteryRuntime(6000, "QVGA", 10, 1, 25, 1f, 2, false, true)
        assertEquals(saver.first * 2, largerBattery.first, 0.001)
        assertEquals(saver.second * 2, largerBattery.second, 0.001)
    }
}
