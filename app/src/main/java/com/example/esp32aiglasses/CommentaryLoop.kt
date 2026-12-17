package com.example.esp32aiglasses

import android.os.SystemClock
import kotlinx.coroutines.*

// Both camera sources share the same response queue, context, scene filter, retry policy and speech lifecycle.
internal suspend fun runCommentaryLoop(
    c: SessionConfig,
    ttsSpeaker: QueueingTtsHelper,
    client: OpenAiClient,
    captureImage: suspend () -> ByteArray,
    onStatus: (String) -> Unit,
    onObservation: (String) -> Unit
) {
    val history = ArrayDeque<String>()
    var previousScene: IntArray? = null
    var lastAnalysisAt = SystemClock.elapsedRealtime()
    var failures = 0
    while (currentCoroutineContext().isActive) {
        onStatus("Waiting for speech backlog...")
        ttsSpeaker.waitForSlot(c.maxAhead)
        currentCoroutineContext().ensureActive()
        try {
            onStatus("Fetching image...")
            val processed = captureImage()
            val signature = if (c.onlyChanged || c.discardOutdated) {
                withContext(Dispatchers.Default) {
                    sceneSignature(processed)
                }
            } else null

            if (signature != null) {
                val scene = signature
                val prior = previousScene
                val changed = sceneHasChanged(prior, scene, c.sceneThreshold)
                val elapsed = SystemClock.elapsedRealtime() - lastAnalysisAt
                if (!c.captureOnce && !shouldAnalyzeScene(c.onlyChanged, changed, elapsed, c.maxSceneSilenceSeconds)) {
                    onStatus("Scene unchanged — waiting for change or refresh")
                    delay(c.captureInterval.coerceAtLeast(1) * 1000L)
                    continue
                }
                if (c.discardOutdated && prior != null && changed) {
                    ttsSpeaker.stopSpeaking()
                    history.clear()
                }
                // Commit the scene only after successful analysis.
            }
            onStatus("Analyzing image...")
            val instruction = buildAnalysisPrompt(c.prompt, c.responseWords, history.toList())
            val text = withContext(Dispatchers.IO) {
                client.analyzeImage(c.apiKey, instruction, processed, c.responseWords)
            }
            currentCoroutineContext().ensureActive()
            lastAnalysisAt = SystemClock.elapsedRealtime()
            if (signature != null) {
                previousScene = signature
            }
            failures = 0
            onObservation(text)
            if (c.memoryCount > 0) {
                history.addLast(text)
                while (history.size > c.memoryCount) history.removeFirst()
            }
            onStatus("Speaking...")
            ttsSpeaker.speakQueued(text)
            if (c.captureOnce) {
                // Do not tear down the foreground service before speech finishes.
                if (!ttsSpeaker.awaitSpeechFinished()) error("Speech completion timed out")
                onStatus("Capture complete")
                return
            }
            delay(c.captureInterval * 1000L)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (c.captureOnce) throw e
            if (e is OpenAiHttpException && e.code != 408 && e.code != 429 && e.code !in 500..599) throw e
            failures++
            if (failures >= 5) throw e
            onStatus("Temporary failure; retry $failures of 4")
            delay((2000L shl (failures - 1)).coerceAtMost(30000L))
        }
    }
}
