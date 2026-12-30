package com.example.esp32aiglasses

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

internal class OpenAiHttpException(val code: Int) : Exception("OpenAI HTTP $code")

internal data class WebSource(val title: String, val url: String)
internal data class AnalysisResult(val text: String, val sources: List<WebSource> = emptyList())

class OpenAiClient {
    private val client = OkHttpClient.Builder()
        .callTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    fun cancelAll() { client.dispatcher.cancelAll() }

    fun analyzeImage(apiKey: String, prompt: String, imageBytes: ByteArray, responseWords: Int = 25): String {
        return analyzeImageDetailed(apiKey, prompt, imageBytes, responseWords).text
    }

    internal fun analyzeImageDetailed(apiKey: String, prompt: String, imageBytes: ByteArray,
        responseWords: Int = 25, webSearch: Boolean = false): AnalysisResult {
        val base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP)

        val bodyJson = JSONObject().apply {
            put("model", "gpt-4.1-mini")
            put("store", false)
            put("max_output_tokens", if (webSearch) maxOf(500, responseTokenLimit(responseWords)) else responseTokenLimit(responseWords))
            if (webSearch) {
                put("tools", JSONArray().put(JSONObject().put("type", "web_search")))
                put("tool_choice", "auto")
            }
            put(
                "input",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put(
                            "content",
                            JSONArray()
                                .put(
                                    JSONObject().apply {
                                        put("type", "input_text")
                                        put("text", prompt)
                                    }
                                )
                                .put(
                                    JSONObject().apply {
                                        put("type", "input_image")
                                        put("image_url", "data:image/jpeg;base64,$base64Image")
                                    }
                                )
                        )
                    }
                )
            )
        }

        val request = Request.Builder()
            .url("https://api.openai.com/v1/responses")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                throw OpenAiHttpException(response.code)
            }

            val json = JSONObject(raw)

            val output = json.optJSONArray("output") ?: JSONArray()
            val texts = mutableListOf<String>()
            val sources = mutableListOf<WebSource>()
            for (i in 0 until output.length()) {
                val parts = output.optJSONObject(i)?.optJSONArray("content") ?: continue
                for (j in 0 until parts.length()) {
                    val part = parts.optJSONObject(j) ?: continue
                    if (part.optString("type") != "output_text") continue
                    part.optString("text").takeIf { it.isNotBlank() }?.let { texts.add(it) }
                    val annotations = part.optJSONArray("annotations") ?: JSONArray()
                    for (k in 0 until annotations.length()) {
                        val a = annotations.optJSONObject(k) ?: continue
                        if (a.optString("type") != "url_citation") continue
                        val url = a.optString("url")
                        if (!url.startsWith("https://") && !url.startsWith("http://")) continue
                        sources.add(WebSource(a.optString("title").ifBlank { url }, url))
                    }
                }
            }
            return AnalysisResult(texts.joinToString("\n").ifBlank {
                json.optString("output_text").ifBlank { "I can't think of anything right now." }
            }, sources.distinctBy { it.url })
        }
    }

    // Only track labels supplied by the user are sent. Never upload local audio or library URIs.
    internal fun selectSoundtrack(apiKey: String, image: ByteArray, settings: CapabilitySettings,
        context: String?, candidates: List<LocalTrack>, recent: List<String>): String {
        val instruction = buildString {
            append("Choose music suitable for the visible environment, not for any inferred sensitive trait of a person. ")
            append("Style: ${settings.soundtrackStyle}. Preferred genres: ${settings.preferredGenres}. ")
            if (settings.speechEnabled && settings.vocalHandling == "instrumentalOnly") append("Choose instrumental music only. ")
            context?.let { append(it); append(" ") }
            if (settings.avoidSongRepeats && recent.isNotEmpty()) append("Avoid recently chosen titles: ${recent.joinToString(", ")}. ")
            if (settings.musicSource != "recommendations") {
                append("Choose one of these user-provided track labels by number. Do not invent a track. Return only its integer number. ")
                candidates.forEachIndexed { index, track -> append("\n${index + 1}. ${track.displayTitle} ${track.genre}") }
            } else {
                append("Recommend one existing song or instrumental work as title — artist. Return only that text, no lyrics or audio. ")
            }
        }
        return analyzeImage(apiKey, instruction, image, 60).trim()
    }
}
