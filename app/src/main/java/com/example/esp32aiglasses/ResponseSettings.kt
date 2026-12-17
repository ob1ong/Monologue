package com.example.esp32aiglasses

import kotlin.math.abs

// Standard-mode factory defaults; saved user preferences and Vibe overrides win.
internal object MonologueDefaults {
    const val CAPTURE_INTERVAL = 0
    const val RESPONSE_WORDS = 15
    const val MAX_AHEAD = 1
    const val MEMORY_COUNT = 3
    const val ONLY_CHANGED = true
    const val CAMERA_RESOLUTION = "VGA"
    const val CAMERA_QUALITY = 10
    const val SCENE_THRESHOLD = 12
    const val MAX_SCENE_SILENCE_SECONDS = 25
}

// Pending includes the response currently playing. Reserve a slot before fetching.
internal fun hasResponseSlot(pending: Int, ahead: Int): Boolean = pending < ahead.coerceIn(0, 5) + 1

internal fun responseTokenLimit(words: Int): Int = (words.coerceIn(10, 100) * 2 + 30)

internal fun buildAnalysisPrompt(custom: String, words: Int, history: List<String>): String = buildString {
    append(custom.trim().ifBlank { "Describe the visible scene concisely and concretely." })
    append(" Aim for about ${words.coerceIn(10, 100)} words or fewer. Do not invent details.")
    if (history.isNotEmpty()) {
        append("\nPrevious observations (context only; may be outdated):\n")
        history.takeLast(10).forEach { append("- ").append(it).append('\n') }
        append("Focus on the current image and avoid unnecessary repetition.")
    }
}

internal fun sceneDifference(a: IntArray, b: IntArray): Double {
    require(a.size == b.size && a.isNotEmpty())
    return a.indices.sumOf { abs(a[it] - b[it]) }.toDouble() / a.size
}


// Compare with the last successfully analysed frame, not the last skipped frame.
internal fun sceneHasChanged(previous: IntArray?, current: IntArray, threshold: Int): Boolean =
    previous == null || sceneDifference(previous, current) >= threshold.coerceIn(5, 30).toDouble()

// Force another analysis periodically even if the image has not changed.
// A refresh is not a scene change and should not interrupt speech or erase memory.
internal fun shouldAnalyzeScene(
    onlyChanged: Boolean,
    changed: Boolean,
    elapsedSinceAnalysisMs: Long,
    maxSilenceSeconds: Int
): Boolean = !onlyChanged || changed ||
    elapsedSinceAnalysisMs >= maxSilenceSeconds.coerceIn(10, 120) * 1000L

// Illustrative model only: currents and cycle times are assumptions, not measurements.
// Wi-Fi and camera stay on between captures, so longer intervals do not imply deep sleep.
internal fun estimateBatteryRuntime(capacityMah: Int, resolution: String, quality: Int,
    interval: Int, words: Int, speechSpeed: Float, maxAhead: Int, once: Boolean, batterySaver: Boolean = false): Pair<Double, Double> {
    val pixels = when (resolution) {
        "VGA" -> 307200.0; "SVGA" -> 480000.0; "XGA" -> 786432.0
        "SXGA" -> 1310720.0; "UXGA" -> 1920000.0; else -> 76800.0
    }
    val transferSeconds = 0.5 + 0.5 * (pixels / 76800.0) * (1.0 - (quality.coerceIn(10, 40) - 10) / 60.0)
    val speechSeconds = words.coerceIn(10, 100) / (2.5 * speechSpeed.coerceIn(0.5f, 2f))
    // Assume 3 seconds of API latency; speech may overlap capture when buffering.
    val cycleSeconds = if (maxAhead == 0) transferSeconds + 3.0 + speechSeconds + interval.coerceIn(0, 60)
        else maxOf(transferSeconds + 3.0 + interval.coerceIn(0, 60), speechSeconds)
    val duty = if (once) 0.0 else (transferSeconds / cycleSeconds).coerceIn(0.0, 1.0)
    // Conservative illustrative baselines, not measured savings. Camera remains powered.
    val lowCurrent = (if (batterySaver) 130.0 else 150.0) + 35.0 * duty
    val highCurrent = (if (batterySaver) 220.0 else 250.0) + 70.0 * duty
    val usableMah = capacityMah.coerceIn(500, 10000) * 0.85
    // One-shot ignores the small initial capture energy; this is connected idle runtime.
    return (usableMah / highCurrent) to (usableMah / lowCurrent)
}
