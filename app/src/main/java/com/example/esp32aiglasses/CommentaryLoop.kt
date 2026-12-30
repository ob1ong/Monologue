package com.example.esp32aiglasses

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.*

internal data class ObservationDetails(
    val text: String, val sources: List<WebSource> = emptyList(),
    val soundtrack: String = "", val locationUsed: Boolean = false
)

// Both camera sources share the same response queue, context, scene filter, retry policy and speech lifecycle.
internal suspend fun runCommentaryLoop(
    c: SessionConfig,
    ttsSpeaker: QueueingTtsHelper,
    client: OpenAiClient,
    context: Context,
    soundtrack: SoundtrackPlayer,
    captureImage: suspend () -> ByteArray,
    onStatus: (String) -> Unit,
    onObservation: (ObservationDetails) -> Unit
) {
    val history = ArrayDeque<String>()
    val recentSongs = ArrayDeque<String>()
    var previousScene: IntArray? = null
    var lastAnalysisAt = SystemClock.elapsedRealtime()
    var lastWebAttempt = -1L
    var cachedWeb: AnalysisResult? = null
    var failures = 0
    val options = c.capabilities
    val location = SessionLocation(context, options)
    location.start()
    try {
        while (currentCoroutineContext().isActive) {
            val musicBlocked = if (options.musicEnabled && options.musicSource == "audius") AudiusLibrary(context).blockReason() else null
            if (musicBlocked != null && !options.speechEnabled) {
                onStatus(musicBlocked)
                if (c.captureOnce) break
                delay(30_000L)
                continue
            }
            if (options.speechEnabled) {
                onStatus("Waiting for speech backlog...")
                ttsSpeaker.waitForSlot(c.maxAhead)
            }
            currentCoroutineContext().ensureActive()
            try {
                onStatus("Fetching image...")
                val processed = captureImage()
                val signature = if (c.onlyChanged || options.webSearch || options.musicEnabled) {
                    withContext(Dispatchers.Default) { sceneSignature(processed) }
                } else null
                val changed = signature?.let { sceneHasChanged(previousScene, it, c.sceneThreshold) } ?: true
                val elapsed = SystemClock.elapsedRealtime() - lastAnalysisAt
                val shouldSpeak = options.speechEnabled && (c.captureOnce || shouldAnalyzeScene(c.onlyChanged, changed, elapsed, c.maxSceneSilenceSeconds))
                val shouldSelect = options.musicEnabled && musicBlocked == null && soundtrack.shouldSelect(changed)
                if (!shouldSpeak && !shouldSelect) {
                    onStatus(if (options.musicEnabled) "Waiting for scene change or soundtrack refresh" else "Waiting for scene change")
                    delay(c.captureInterval.coerceAtLeast(if (options.speechEnabled) 1 else 5) * 1000L)
                    continue
                }
                val place = location.contextText()
                var selected = ""
                if (shouldSelect) {
                    soundtrack.markAttempt()
                    val candidates = soundtrack.candidates()
                    if (options.musicSource != "recommendations" && candidates.isEmpty()) {
                        onStatus("No eligible tracks. Add verified music in Settings.")
                    } else {
                        try {
                            onStatus("Selecting soundtrack...")
                            val result = withContext(Dispatchers.IO) {
                                client.selectSoundtrack(c.apiKey, processed, options, place, candidates, recentSongs.toList())
                            }
                            currentCoroutineContext().ensureActive()
                            if (options.musicSource != "recommendations") {
                                val index = result.toIntOrNull()?.minus(1)
                                if (index != null && index in candidates.indices) {
                                    val track = candidates[index]
                                    val remote = options.musicSource == "audius" && !c.captureOnce
                                    val stream = if (remote) withContext(Dispatchers.IO) {
                                        AudiusLibrary(context).approvedStream(track)
                                    } else null
                                    currentCoroutineContext().ensureActive()
                                    if (!remote || stream != null) {
                                        soundtrack.play(track, c.captureOnce, stream)
                                        selected = soundtrack.selection
                                    } else onStatus("Audius track no longer available or changed")
                                }
                            } else if (result.isNotBlank()) {
                                soundtrack.recommend(result)
                                selected = soundtrack.selection
                            }
                            if (selected.isNotBlank()) {
                                recentSongs.addLast(selected)
                                while (recentSongs.size > 12) recentSongs.removeFirst()
                            }
                        } catch (e: CancellationException) { throw e } catch (e: AudiusLibrary.RequestPaused) { onStatus(e.message.orEmpty()) } catch (_: Exception) { onStatus("Soundtrack unavailable; continuing") }
                    }
                }

                var text = ""
                var sources = emptyList<WebSource>()
                if (shouldSpeak) {
                    onStatus("Analyzing image...")
                    val now = SystemClock.elapsedRealtime()
                    val webAllowed = options.webSearch && (lastWebAttempt < 0 || (changed && now - lastWebAttempt >= 120_000L))
                    if (webAllowed) lastWebAttempt = now
                    if (changed) cachedWeb = null
                    val cached = if (!webAllowed) cachedWeb else null
                    val instructions = buildString {
                        append(buildAnalysisPrompt(c.prompt, c.responseWords, history.toList()))
                        place?.let { append("\n"); append(it) }
                        if (webAllowed) append("\nSearch the web only if it meaningfully improves this observation. Distinguish sourced facts from visual inference. Do not search for private individuals or send private details in queries. Keep commentary natural and concise.")
                        cached?.let { append("\nPreviously researched context for this scene (may be stale): "); append(it.text) }
                    }
                    val analyzed = withContext(Dispatchers.IO) {
                        try { client.analyzeImageDetailed(c.apiKey, instructions, processed, c.responseWords, webAllowed) } catch (e: Exception) {
                            if (e is CancellationException || !webAllowed) throw e
                            currentCoroutineContext().ensureActive()
                            client.analyzeImageDetailed(c.apiKey, instructions + "\nWeb search is unavailable. Do not claim verification.", processed, c.responseWords)
                        }
                    }
                    currentCoroutineContext().ensureActive()
                    text = analyzed.text
                    sources = (analyzed.sources + (cached?.sources ?: emptyList())).distinctBy { it.url }
                    if (analyzed.sources.isNotEmpty()) cachedWeb = analyzed
                    lastAnalysisAt = SystemClock.elapsedRealtime()
                    if (c.memoryCount > 0) {
                        history.addLast(text)
                        while (history.size > c.memoryCount) history.removeFirst()
                    }
                    onStatus("Speaking...")
                    soundtrack.speech(true)
                    try { ttsSpeaker.speakQueued(text) } catch (e: Exception) { soundtrack.speech(false); throw e }
                }
                if (text.isNotBlank() || selected.isNotBlank()) onObservation(ObservationDetails(text, sources, selected, place != null))
                if (signature != null) previousScene = signature
                failures = 0
                if (c.captureOnce) {
                    if (options.speechEnabled && !ttsSpeaker.awaitSpeechFinished()) error("Speech completion timed out")
                    onStatus("Capture complete")
                    return
                }
                delay(c.captureInterval.coerceAtLeast(if (options.speechEnabled) 0 else 5) * 1000L)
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
    } finally { location.close(); soundtrack.close() }
}
