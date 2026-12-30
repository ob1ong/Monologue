package com.example.esp32aiglasses

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID
import java.util.concurrent.TimeUnit

internal data class VibeControl(
    val label: String,
    val type: String,
    val value: Int,
    val effect: String
)

internal data class VibeOverrides(
    val speechSpeed: Float? = null,
    val speechPitch: Float? = null,
    val memoryCount: Int? = null,
    val maxAhead: Int? = null,
    val sceneThreshold: Int? = null,
    val maxSceneSilence: Int? = null,
    val cameraQuality: Int? = null,
    val cameraResolution: String? = null,
    val batterySaver: Boolean? = null,
    val voiceName: String? = null,
    val aiVoice: Boolean? = null,
    val aiVoiceName: String? = null,
    val aiVoiceStyle: String? = null,
    val aiFallback: Boolean? = null,
    val outputMode: String? = null,
    val locationAwareness: Boolean? = null,
    val locationPrecision: String? = null,
    val webSearch: Boolean? = null,
    val musicSource: String? = null,
    val soundtrackStyle: String? = null,
    val preferredGenres: String? = null,
    val vocalHandling: String? = null,
    val musicVolume: Int? = null,
    val duckingVolume: Int? = null,
    val minimumSongIntervalSeconds: Int? = null,
    val finishCurrentTrack: Boolean? = null,
    val avoidSongRepeats: Boolean? = null
) {
    fun json(): JSONObject = JSONObject().apply {
        speechSpeed?.let { put("speechSpeed", it) }
        speechPitch?.let { put("speechPitch", it) }
        memoryCount?.let { put("memoryCount", it) }
        maxAhead?.let { put("maxAhead", it) }
        sceneThreshold?.let { put("sceneThreshold", it) }
        maxSceneSilence?.let { put("maxSceneSilence", it) }
        cameraQuality?.let { put("cameraQuality", it) }
        cameraResolution?.let { put("cameraResolution", it) }
        batterySaver?.let { put("batterySaver", it) }
        voiceName?.let { put("voiceName", it) }
        aiVoice?.let { put("aiVoice", it) }
        aiVoiceName?.let { put("aiVoiceName", it) }
        aiVoiceStyle?.let { put("aiVoiceStyle", it) }
        aiFallback?.let { put("aiFallback", it) }
        outputMode?.let { put("outputMode", it) }
        locationAwareness?.let { put("locationAwareness", it) }
        locationPrecision?.let { put("locationPrecision", it) }
        webSearch?.let { put("webSearch", it) }
        musicSource?.let { put("musicSource", it) }
        soundtrackStyle?.let { put("soundtrackStyle", it) }
        preferredGenres?.let { put("preferredGenres", it) }
        vocalHandling?.let { put("vocalHandling", it) }
        musicVolume?.let { put("musicVolume", it) }
        duckingVolume?.let { put("duckingVolume", it) }
        minimumSongIntervalSeconds?.let { put("minimumSongIntervalSeconds", it) }
        finishCurrentTrack?.let { put("finishCurrentTrack", it) }
        avoidSongRepeats?.let { put("avoidSongRepeats", it) }
    }

    fun summary(): List<String> = buildList {
        speechSpeed?.let { add("Speech speed: " + (String.format(java.util.Locale.US, "%.1fx", it))) }
        speechPitch?.let { add("Speech pitch: " + (String.format(java.util.Locale.US, "%.1fx", it))) }
        memoryCount?.let { add("Context memory: " + (it.toString())) }
        maxAhead?.let { add("Responses loaded ahead: " + (it.toString())) }
        sceneThreshold?.let { add("Scene-change threshold: " + (it.toString())) }
        maxSceneSilence?.let { add("Maximum silence (seconds): " + (it.toString())) }
        cameraQuality?.let { add("JPEG compression: " + (it.toString())) }
        cameraResolution?.let { add("Camera resolution: " + (it.toString())) }
        batterySaver?.let { add("Battery saver: " + (if (it) "On" else "Off")) }
        voiceName?.let { add("Android voice: " + (it.ifBlank { "System default" })) }
        aiVoice?.let { add("Natural AI voice: " + (if (it) "On" else "Off")) }
        aiVoiceName?.let { add("AI voice: " + (it.toString())) }
        aiVoiceStyle?.let { add("AI voice instructions: " + ("Custom")) }
        aiFallback?.let { add("Android voice fallback: " + (if (it) "On" else "Off")) }
        outputMode?.let { add("Output mode: " + it) }
        locationAwareness?.let { add("Location awareness: " + it) }
        locationPrecision?.let { add("Location precision: " + it) }
        webSearch?.let { add("Live web search: " + it) }
        musicSource?.let { add("Music source: " + it) }
        soundtrackStyle?.let { add("Soundtrack style: " + it) }
        preferredGenres?.let { add("Preferred genres: " + it) }
        vocalHandling?.let { add("Vocal handling: " + it) }
        musicVolume?.let { add("Music volume (%): " + it) }
        duckingVolume?.let { add("Music volume during speech (%): " + it) }
        minimumSongIntervalSeconds?.let { add("Minimum song interval (seconds): " + it) }
        finishCurrentTrack?.let { add("Finish current track: " + it) }
        avoidSongRepeats?.let { add("Avoid repeats: " + it) }
    }

    companion object {
        fun parse(j: JSONObject): VibeOverrides =
            VibeOverrides(
                speechSpeed = (j.opt("speechSpeed") as? Number)?.toFloat()?.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f),
                speechPitch = (j.opt("speechPitch") as? Number)?.toFloat()?.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f),
                memoryCount = (j.opt("memoryCount") as? Number)?.toInt()?.coerceIn(0, 10),
                maxAhead = (j.opt("maxAhead") as? Number)?.toInt()?.coerceIn(0, 5),
                sceneThreshold = (j.opt("sceneThreshold") as? Number)?.toInt()?.coerceIn(5, 30),
                maxSceneSilence = (j.opt("maxSceneSilence") as? Number)?.toInt()?.coerceIn(10, 120),
                cameraQuality = (j.opt("cameraQuality") as? Number)?.toInt()?.coerceIn(10, 40),
                cameraResolution = (j.opt("cameraResolution") as? String)?.takeIf { it in listOf("QVGA", "VGA", "SVGA", "XGA", "SXGA", "UXGA") },
                batterySaver = j.opt("batterySaver") as? Boolean,
                voiceName = (j.opt("voiceName") as? String)?.take(250),
                aiVoice = j.opt("aiVoice") as? Boolean,
                aiVoiceName = (j.opt("aiVoiceName") as? String)?.takeIf { it in AiVoiceClient.voices },
                aiVoiceStyle = (j.opt("aiVoiceStyle") as? String)?.take(1500),
                aiFallback = j.opt("aiFallback") as? Boolean,
                outputMode = (j.opt("outputMode") as? String)?.takeIf { value -> outputModes.any { it.first == value } },
                locationAwareness = j.opt("locationAwareness") as? Boolean,
                locationPrecision = (j.opt("locationPrecision") as? String)?.takeIf { value -> locationPrecisions.any { it.first == value } },
                webSearch = j.opt("webSearch") as? Boolean,
                musicSource = (j.opt("musicSource") as? String)?.let { if (it == "catalogue") "audius" else it }?.takeIf { value -> musicSources.any { it.first == value } },
                soundtrackStyle = (j.opt("soundtrackStyle") as? String)?.takeIf { value -> soundtrackStyles.any { it.first == value } },
                preferredGenres = (j.opt("preferredGenres") as? String)?.take(250),
                vocalHandling = (j.opt("vocalHandling") as? String)?.takeIf { value -> vocalModes.any { it.first == value } },
                musicVolume = (j.opt("musicVolume") as? Number)?.toInt()?.coerceIn(0,100),
                duckingVolume = (j.opt("duckingVolume") as? Number)?.toInt()?.coerceIn(0,100),
                minimumSongIntervalSeconds = (j.opt("minimumSongIntervalSeconds") as? Number)?.toInt()?.coerceIn(30,1800),
                finishCurrentTrack = j.opt("finishCurrentTrack") as? Boolean,
                avoidSongRepeats = j.opt("avoidSongRepeats") as? Boolean
            )
    }
}

internal data class VibeExperience(
    val id: String,
    val name: String,
    val prompt: String,
    val interval: Int,
    val words: Int,
    val onlyChanged: Boolean,
    val controls: List<VibeControl>,
    val overrides: VibeOverrides = VibeOverrides()
) {
    fun duplicate(): VibeExperience = copy(
        id = UUID.randomUUID().toString(),
        name = name.take(53) + " (copy)",
        controls = controls.toList()
    )

    fun instructions(): String = buildString {
        append(prompt)
        controls.forEach {
            val value = if (it.type == "toggle") {
                if (it.value == 1) "enabled" else "disabled"
            } else "${it.value}/10"

            append("\n${it.label}: $value. ${it.effect}")
        }
    }

    fun json(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("prompt", prompt)
        put("interval", interval)
        put("words", words)
        put("onlyChanged", onlyChanged)
        put("overrides", overrides.json())

        put("controls", JSONArray().apply {
            controls.forEach {
                put(JSONObject()
                    .put("label", it.label)
                    .put("type", it.type)
                    .put("value", it.value)
                    .put("effect", it.effect))
            }
        })
    }

    companion object {
        fun parse(j: JSONObject): VibeExperience {
            val name = j.getString("name").trim()
            val prompt = j.getString("prompt").trim()

            require(name.isNotEmpty() && name.length <= 60)
            require(prompt.isNotEmpty() && prompt.length <= 48000)

            val a = j.optJSONArray("controls") ?: JSONArray()
            require(a.length() <= 64)

            val controls = (0 until a.length()).map { i ->
                val c = a.getJSONObject(i)
                val type = c.getString("type")

                require(type == "slider" || type == "toggle")

                VibeControl(
                    c.getString("label").take(80),
                    type,
                    c.getInt("value").coerceIn(
                        0, if (type == "toggle") 1 else 10
                    ),
                    c.getString("effect").take(500)
                )
            }

            return VibeExperience(
                j.optString("id").ifBlank {
                    UUID.randomUUID().toString()
                },
                name,
                prompt,
                j.getInt("interval").coerceIn(0, 60),
                j.getInt("words").coerceIn(10, 100),
                j.getBoolean("onlyChanged"),
                controls,
                VibeOverrides.parse(
                    j.optJSONObject("overrides") ?: JSONObject()
                )
            )
        }
    }
}


internal fun combineExperiences(
    modes: List<VibeExperience>,
    name: String,
    id: String = UUID.randomUUID().toString()
): VibeExperience {
    require(modes.isNotEmpty())
    require(modes.size <= 8) {
        "Select a maximum of eight experiences"
    }

    val controls = modes.flatMapIndexed { index, mode ->
        mode.controls.map { control ->
            control.copy(
                label = (
                    "${index + 1}. ${mode.name.take(35)} / " +
                    control.label
                ).take(80)
            )
        }
    }

    require(controls.size <= 64) {
        "Combined experiences exceed 64 controls"
    }

    val combinedPrompt = buildString {
        append(
            "Combine the following abilities into one coherent " +
            "visual commentary response. Use abilities relevant " +
            "to the current scene. Avoid duplicate commentary. " +
            "Resolve competing instructions sensibly. " +
            "Do not invent observations or claim access to " +
            "unavailable sensors, services or tools.\n\n"
        )

        modes.forEachIndexed { index, mode ->
            append("Ability ${index + 1}: ${mode.name}\n")
            append(mode.prompt)
            append("\n\n")
        }

        append(
            "Custom control names are prefixed with the " +
            "corresponding ability number."
        )
    }

    require(combinedPrompt.length <= 48000) {
        "Combined instructions are too large"
    }


    val mergedOverrides = VibeOverrides(
        speechSpeed = modes.mapNotNull { it.overrides.speechSpeed }.lastOrNull(),
        speechPitch = modes.mapNotNull { it.overrides.speechPitch }.lastOrNull(),
        memoryCount = modes.mapNotNull { it.overrides.memoryCount }.lastOrNull(),
        maxAhead = modes.mapNotNull { it.overrides.maxAhead }.lastOrNull(),
        sceneThreshold = modes.mapNotNull { it.overrides.sceneThreshold }.lastOrNull(),
        maxSceneSilence = modes.mapNotNull { it.overrides.maxSceneSilence }.lastOrNull(),
        cameraQuality = modes.mapNotNull { it.overrides.cameraQuality }.lastOrNull(),
        cameraResolution = modes.mapNotNull { it.overrides.cameraResolution }.lastOrNull(),
        batterySaver = modes.mapNotNull { it.overrides.batterySaver }.lastOrNull(),
        voiceName = modes.mapNotNull { it.overrides.voiceName }.lastOrNull(),
        aiVoice = modes.mapNotNull { it.overrides.aiVoice }.lastOrNull(),
        aiVoiceName = modes.mapNotNull { it.overrides.aiVoiceName }.lastOrNull(),
        aiVoiceStyle = modes.mapNotNull { it.overrides.aiVoiceStyle }.lastOrNull(),
        aiFallback = modes.mapNotNull { it.overrides.aiFallback }.lastOrNull(),
        outputMode = modes.mapNotNull { it.overrides.outputMode }.lastOrNull(),
        locationAwareness = modes.mapNotNull { it.overrides.locationAwareness }.lastOrNull(),
        locationPrecision = modes.mapNotNull { it.overrides.locationPrecision }.lastOrNull(),
        webSearch = modes.mapNotNull { it.overrides.webSearch }.lastOrNull(),
        musicSource = modes.mapNotNull { it.overrides.musicSource }.lastOrNull(),
        soundtrackStyle = modes.mapNotNull { it.overrides.soundtrackStyle }.lastOrNull(),
        preferredGenres = modes.mapNotNull { it.overrides.preferredGenres }.lastOrNull(),
        vocalHandling = modes.mapNotNull { it.overrides.vocalHandling }.lastOrNull(),
        musicVolume = modes.mapNotNull { it.overrides.musicVolume }.lastOrNull(),
        duckingVolume = modes.mapNotNull { it.overrides.duckingVolume }.lastOrNull(),
        minimumSongIntervalSeconds = modes.mapNotNull { it.overrides.minimumSongIntervalSeconds }.lastOrNull(),
        finishCurrentTrack = modes.mapNotNull { it.overrides.finishCurrentTrack }.lastOrNull(),
        avoidSongRepeats = modes.mapNotNull { it.overrides.avoidSongRepeats }.lastOrNull()
    )

    return VibeExperience(
        id = id,
        name = name.take(60),
        prompt = combinedPrompt,

        // Use the slowest capture delay to limit API costs.
        interval = modes.maxOf { it.interval },

        // Use the longest requested response allowance.
        words = modes.maxOf { it.words },

        // Skip unchanged scenes only if every mode permits it.
        onlyChanged = modes.all { it.onlyChanged },

        controls = controls,
        overrides = mergedOverrides
    )
}

internal class VibeStore(context: Context) {
    private val prefs = context.getSharedPreferences(
        "monologue_vibe", Context.MODE_PRIVATE
    )

    fun all(): List<VibeExperience> = runCatching {
        val array = JSONArray(
            prefs.getString("experiences", "[]") ?: "[]"
        )

        (0 until array.length()).mapNotNull { index ->
            runCatching {
                VibeExperience.parse(
                    array.getJSONObject(index)
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    private fun readIds(key: String): List<String> =
        runCatching {
            val array = JSONArray(
                prefs.getString(key, "[]") ?: "[]"
            )
            (0 until array.length()).map {
                array.getString(it)
            }.distinct()
        }.getOrDefault(emptyList())

    private fun encodeIds(ids: List<String>): String {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        return array.toString()
    }

    fun activeIds(): List<String> {
        val ids = if (prefs.contains("active_ids")) {
            readIds("active_ids")
        } else {
            // Migrate existing single-experience installations.
            listOfNotNull(
                prefs.getString("active", null)
                    ?.takeIf { it.isNotBlank() }
            )
        }

        val valid = all().map { it.id }.toSet()
        return ids.filter { it in valid }.take(8)
    }

    fun activeModes(): List<VibeExperience> {
        val modes = all()
        return activeIds().mapNotNull { id ->
            modes.firstOrNull { it.id == id }
        }
    }

    fun active(): VibeExperience? {
        val modes = activeModes()

        return when (modes.size) {
            0 -> null
            1 -> modes.first()
            else -> combineExperiences(
                modes,
                "${modes.size} stacked experiences",
                "active_stack"
            )
        }
    }

    fun activate(id: String?) {
        activateMany(listOfNotNull(id))
    }

    fun activateMany(ids: List<String>) {
        val distinct = ids.distinct()

        require(distinct.size <= 8) {
            "A maximum of eight experiences can be active"
        }

        val modes = all()
        val selected = distinct.map { id ->
            modes.firstOrNull { it.id == id }
                ?: error("Experience not found")
        }

        // Validate the combined configuration before saving.
        if (selected.size > 1) {
            combineExperiences(selected, "Validation")
        }

        val previous = activeIds()

        if (previous == distinct) return

        prefs.edit()
            .putString(
                "previous_active_ids",
                encodeIds(previous)
            )
            .putString("active_ids", encodeIds(distinct))
            .remove("active")
            .apply()
    }

    fun undoActivation() {
        val valid = all().map { it.id }.toSet()

        activateMany(
            readIds("previous_active_ids")
                .filter { it in valid }
        )
    }

    fun save(mode: VibeExperience) {
        // Validate persisted configuration.
        VibeExperience.parse(mode.json())

        val modes = all().filterNot {
            it.id == mode.id
        } + mode

        require(modes.size <= 50) {
            "Maximum 50 saved experiences"
        }

        val active = activeIds().mapNotNull { id ->
            modes.firstOrNull { it.id == id }
        }

        if (active.size > 1) {
            combineExperiences(active, "Validation")
        }

        val array = JSONArray()
        modes.forEach { array.put(it.json()) }

        prefs.edit().putString(
            "experiences", array.toString()
        ).apply()
    }

    fun delete(id: String) {
        activateMany(activeIds().filterNot { it == id })

        val array = JSONArray()

        all().filterNot { it.id == id }.forEach {
            array.put(it.json())
        }

        prefs.edit()
            .putString("experiences", array.toString())
            .apply()
    }
}

internal class VibeCodeEngine {
    private val client = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    fun cancel() = client.dispatcher.cancelAll()

    suspend fun generate(
        key: String,
        request: String,
        previous: VibeExperience? = null,
        androidVoices: List<String> = emptyList()
    ): VibeExperience = withContext(Dispatchers.IO) {
        require(key.isNotBlank()) {
            "Enter your OpenAI API key first"
        }

        require(request.length in 1..4000)

        val instructions = """
            You configure audio-first AI camera glasses.
            Return a JSON object only.

            Available capabilities:
            Camera image analysis, spoken commentary,
            context memory, capture delay, response length,
            scene-change filtering and custom prompt controls.

            Optional overrides may change real session settings.
            Use the "overrides" object for these settings.
            Omit settings that should use global values.
            Do not enable a paid AI voice unless specifically requested.
            Android and Natural AI voice are alternative engines.
            If AI voice is requested, set aiVoice to true and use aiVoiceName.
            If Android voice is requested, set aiVoice to false and use voiceName.
            Do not choose an Android voice alongside AI voice unless
            the user specifically requests an Android fallback voice.
            Never choose a different language unless requested.

            Supported override keys:
            speechSpeed: number 0.5 to 2.0
            speechPitch: number 0.5 to 2.0, Android only
            memoryCount: integer 0 to 10
            maxAhead: integer 0 to 5
            sceneThreshold: integer 5 to 30
            maxSceneSilence: integer 10 to 120 seconds
            cameraQuality: integer 10 to 40; lower means better quality
            cameraResolution: QVGA, VGA, SVGA, XGA, SXGA, UXGA
            batterySaver: boolean, glasses only
            voiceName: exact Android voice name, or empty for system default
            aiVoice: boolean
            aiVoiceName: exact supported AI voice name
            aiVoiceStyle: string up to 1500 characters
            aiFallback: boolean
            outputMode: monologue, soundtrack, monologueAndSoundtrack
            locationAwareness: boolean
            locationPrecision: approximate, precise
            webSearch: boolean
            musicSource: audius, local, recommendations
            soundtrackStyle: cinematic, cultural, personal, discovery
            preferredGenres: string up to 250 characters
            vocalHandling: instrumentalOnly, pauseDuringSpeech, allowVocals
            musicVolume: integer 0 to 100
            duckingVolume: integer 0 to 100
            minimumSongIntervalSeconds: integer 30 to 1800
            finishCurrentTrack: boolean
            avoidSongRepeats: boolean
            Location and web search overrides require explicit global user opt-in. Never claim access if not enabled.

            Available Android voices:
            ${androidVoices.joinToString(", ").take(6000)}

            Available AI voices:
            ${AiVoiceClient.voices.joinToString(", ")}

            Example: "overrides": {"speechSpeed": 0.8, "memoryCount": 5}

            During refinement, omit unchanged override keys.
            Set an existing override to null to restore the global setting.

            Custom controls influence the vision prompt.
            Do not claim to implement arbitrary executable code,
            microphone or unavailable sensors. Web search and GPS are optional capabilities and require the user to enable them.

            Required JSON:
            {
              "name": "Experience name",
              "prompt": "Detailed vision instructions",
              "interval": 5,
              "words": 25,
              "onlyChanged": true,
              "overrides": {},
              "controls": [
                {
                  "label": "Detail",
                  "type": "slider",
                  "value": 5,
                  "effect": "Higher values give more detail"
                }
              ]
            }

            interval: integer 0 to 60
            words: integer 10 to 100
            controls: maximum 8
            slider: integer 0 to 10
            toggle: integer 0 or 1
            Keep controls relevant to the request.
            Return valid JSON only.
        """.trimIndent()

        val input = buildString {
            append(request)
            previous?.let {
                append("\nExisting configuration:\n")
                append(it.json().toString())
            }
        }

        val body = JSONObject()
            .put("model", "gpt-4.1-mini")
            .put("instructions", instructions)
            .put("input", "Return valid JSON only.\n\n" + input)
            .put("store", false)
            .put("max_output_tokens", 2500)
            .put("text", JSONObject().put(
                "format", JSONObject().put(
                    "type", "json_object"
                )
            ))

        val httpRequest = Request.Builder()
            .url("https://api.openai.com/v1/responses")
            .addHeader("Authorization", "Bearer $key")
            .post(body.toString().toRequestBody(
                "application/json".toMediaType()
            ))
            .build()

        client.newCall(httpRequest).execute().use { response ->
            if (!response.isSuccessful) {
                val rawError = response.body?.string().orEmpty()
                val detail = runCatching {
                    JSONObject(rawError)
                        .getJSONObject("error")
                        .optString("message")
                }.getOrDefault("Request rejected")

                val safeDetail = detail.replace(
                    Regex("sk-[A-Za-z0-9_-]+"),
                    "[redacted]"
                )

                error("OpenAI HTTP ${response.code}: ${safeDetail.take(500)}")
            }

            val json = JSONObject(
                response.body?.string().orEmpty()
            )

            val output = json.getJSONArray("output")
            val result = StringBuilder()

            for (i in 0 until output.length()) {
                val content = output.optJSONObject(i)
                    ?.optJSONArray("content") ?: continue

                for (n in 0 until content.length()) {
                    val item = content.optJSONObject(n) ?: continue

                    if (item.optString("type") == "output_text") {
                        result.append(item.optString("text"))
                    }
                }
            }

            val config = JSONObject(result.toString())
            config.remove("id")

            previous?.let {
                config.put("id", it.id)
                val merged = it.overrides.json()
                val changes = config.optJSONObject("overrides")
                if (changes != null) {
                    val keys = changes.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (changes.isNull(key)) merged.remove(key)
                        else merged.put(key, changes.get(key))
                    }
                }
                config.put("overrides", merged)
            }

            VibeExperience.parse(config)
        }
    }
}

@Composable
internal fun VibeCodeScreen(
    apiKey: String,
    store: VibeStore,
    running: Boolean,
    onTest: (VibeExperience) -> Unit,
    onActivate: (VibeExperience?) -> Unit,
    onResetPrompt: () -> Unit,
    onRecommendedPrompt: (VibeExperience) -> Unit,
    androidVoices: List<String> = emptyList(),
    globalAiVoice: Boolean = false,
    globalAiFallback: Boolean = true
) {
    val scope = rememberCoroutineScope()
    val engine = remember { VibeCodeEngine() }

    var request by remember { mutableStateOf("") }
    var draft by remember {
        mutableStateOf<VibeExperience?>(null)
    }

    var saved by remember { mutableStateOf(store.all()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var selectedIds by remember {
        mutableStateOf(store.activeIds())
    }

    var mergeName by remember {
        mutableStateOf("")
    }

    var showMerge by remember {
        mutableStateOf(false)
    }

    var deleteCandidate by remember {
        mutableStateOf<VibeExperience?>(null)
    }

    DisposableEffect(engine) {
        onDispose { engine.cancel() }
    }

    Text(
        "Your glasses. Your imagination.",
        style = MaterialTheme.typography.headlineSmall
    )

    Text("Create experiences using your existing OpenAI key.")

    if (apiKey.isBlank()) {
        Text(
            "Add your OpenAI API key in Settings.",
            color = MaterialTheme.colorScheme.error
        )
    }

    OutlinedTextField(
        value = request,
        onValueChange = { request = it.take(4000) },
        label = { Text("What should your glasses do?") },
        minLines = 3,
        modifier = Modifier.fillMaxWidth()
    )

    Button(
        enabled = !busy && !running &&
            apiKey.isNotBlank() && request.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            busy = true
            message = ""

            scope.launch {
                try {
                    draft = engine.generate(
                        apiKey, request, draft, androidVoices
                    )
                    draft?.let(onRecommendedPrompt)
                    message = "Review your experience."
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message = e.message ?: "Generation failed"
                } finally {
                    busy = false
                }
            }
        }
    ) {
        Text(
            if (busy) "Generating..."
            else if (draft != null) "Refine experience"
            else "Generate experience"
        )
    }

    if (busy) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedButton(
            onClick = { engine.cancel() }
        ) { Text("Cancel generation") }
    }

    if (message.isNotBlank()) Text(message)

    draft?.let { mode ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    mode.name,
                    style = MaterialTheme.typography.titleLarge
                )

                OutlinedTextField(
                    value = mode.name,
                    onValueChange = { draft = mode.copy(name = it.take(60)) },
                    label = { Text("Experience name") },
                    singleLine = true,
                    enabled = !busy && !running,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mode.prompt,
                    onValueChange = {
                        val updated = mode.copy(prompt = it.take(48000))
                        draft = updated
                        onRecommendedPrompt(updated)
                    },
                    label = { Text("Recommended prompt") },
                    supportingText = {
                        Text("Automatically synced to Custom prompt")
                    },
                    minLines = 4,
                    enabled = !busy && !running,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { onTest(mode) },
                    enabled = !running && !busy && apiKey.isNotBlank() &&
                        mode.prompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Test experience (single capture)") }

                Text("Capture delay: ${mode.interval}s")

                Slider(
                    value = mode.interval.toFloat(),
                    onValueChange = {
                        draft = mode.copy(interval = it.toInt())
                    },
                    valueRange = 0f..60f,
                    enabled = !busy && !running
                )

                Text("Response length: ${mode.words} words")

                Slider(
                    value = mode.words.toFloat(),
                    onValueChange = {
                        draft = mode.copy(words = it.toInt())
                    },
                    valueRange = 10f..100f,
                    enabled = !busy && !running
                )

                Row {
                    Text("Only visual changes", Modifier.weight(1f))

                    Switch(
                        checked = mode.onlyChanged,
                        onCheckedChange = {
                            draft = mode.copy(onlyChanged = it)
                        },
                        enabled = !busy && !running
                    )
                }

                ExperienceOverrideEditor(
                    options = mode.overrides,
                    androidVoices = androidVoices,
                    globalAiVoice = globalAiVoice,
                    globalAiFallback = globalAiFallback,
                    enabled = !busy && !running,
                    onChange = { draft = mode.copy(overrides = it) }
                )

                mode.controls.forEachIndexed { index, control ->
                    Text(control.label)

                    Text(
                        control.effect,
                        style = MaterialTheme.typography.bodySmall
                    )

                    fun update(value: Int) {
                        val controls = mode.controls.toMutableList()
                        controls[index] = control.copy(value = value)
                        draft = mode.copy(controls = controls)
                    }

                    if (control.type == "toggle") {
                        Switch(
                            checked = control.value == 1,
                            onCheckedChange = {
                                update(if (it) 1 else 0)
                            },
                            enabled = !busy && !running
                        )
                    } else {
                        Text("${control.value}/10")

                        Slider(
                            value = control.value.toFloat(),
                            onValueChange = {
                                update(it.toInt())
                            },
                            valueRange = 0f..10f,
                            steps = 9,
                            enabled = !busy && !running
                        )
                    }
                }

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !running && !busy &&
                        mode.name.isNotBlank() && mode.prompt.isNotBlank(),
                    onClick = {
                        try {
                            store.save(mode.copy(name = mode.name.trim()))
                            store.activate(mode.id)
                            selectedIds = store.activeIds()
                            onActivate(store.active())
                            saved = store.all()
                            message = "Experience activated"
                            draft = null
                            request = ""
                        } catch (e: Exception) {
                            message = e.message ?: "Save failed"
                        }
                    }
                ) { Text("Save and activate") }

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !running && !busy &&
                        mode.name.isNotBlank() && mode.prompt.isNotBlank(),
                    onClick = {
                        try {
                            store.save(mode.copy(name = mode.name.trim()))
                            saved = store.all()
                            onActivate(store.active())
                            draft = null
                            request = ""
                            message = "Experience saved"
                        } catch (e: Exception) {
                            message = e.message ?: "Save failed"
                        }
                    }
                ) { Text("Save to library") }

                OutlinedButton(
                    onClick = { draft = null },
                    enabled = !busy
                ) { Text("Discard preview") }
            }
        }
    }

    Text(
        "Saved experiences",
        style = MaterialTheme.typography.titleLarge
    )


    Text(
        "Active: " + store.activeModes()
            .joinToString(", ") { it.name }
            .ifBlank { "Standard" },
        style = MaterialTheme.typography.bodyMedium
    )

    Text(
        "Select experiences to stack or merge.",
        style = MaterialTheme.typography.bodySmall
    )

    saved.forEach { mode ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(
                            mode.name,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            "${mode.controls.size} custom controls · " +
                            "${mode.overrides.summary().size} setting overrides",
                            style = MaterialTheme.typography.bodySmall
                        )

                        if (mode.id in store.activeIds()) {
                            Text(
                                "Active",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Checkbox(
                        checked = mode.id in selectedIds,
                        enabled = !busy && !running,
                        onCheckedChange = { checked ->
                            if (checked) {
                                if (selectedIds.size < 8) {
                                    selectedIds =
                                        selectedIds + mode.id
                                } else {
                                    message =
                                        "Maximum eight experiences"
                                }
                            } else {
                                selectedIds =
                                    selectedIds - mode.id
                            }
                        }
                    )
                }

                Row {
                    TextButton(
                        enabled = !running && !busy,
                        onClick = {
                            draft = mode
                            request = ""
                            message =
                                "Editing ${mode.name}. " +
                                "Adjust controls or describe a refinement."
                        }
                    ) { Text("Modify") }

                    TextButton(
                        enabled = !running && !busy,
                        onClick = {
                            deleteCandidate = mode
                        }
                    ) { Text("Delete") }
                }
                Row {
                    TextButton(
                        enabled = !running && !busy,
                        onClick = {
                            draft = mode.duplicate()
                            request = ""
                            message = "Editing a new copy. Save it to keep the original unchanged."
                        }
                    ) { Text("Duplicate") }
                    TextButton(
                        enabled = !running && !busy && apiKey.isNotBlank(),
                        onClick = { onTest(mode) }
                    ) { Text("Test") }
                }
            }
        }
    }

    Text("${selectedIds.size} experiences selected")

    Button(
        modifier = Modifier.fillMaxWidth(),
        enabled = selectedIds.isNotEmpty() &&
            !running && !busy,
        onClick = {
            try {
                store.activateMany(selectedIds)
                store.active()?.let(onRecommendedPrompt)
                onActivate(store.active())
                message =
                    "${selectedIds.size} experiences activated"
            } catch (e: Exception) {
                message = e.message ?: "Activation failed"
            }
        }
    ) {
        Text(
            if (selectedIds.size > 1)
                "Stack selected experiences"
            else "Activate selected experience"
        )
    }

    OutlinedButton(
        modifier = Modifier.fillMaxWidth(),
        enabled = selectedIds.size >= 2 &&
            !running && !busy,
        onClick = {
            mergeName = ""
            showMerge = true
        }
    ) { Text("Merge selected experiences") }

    if (showMerge) {
        AlertDialog(
            onDismissRequest = {
                showMerge = false
            },
            title = {
                Text("Merge experiences")
            },
            text = {
                Column(
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Create a new experience while retaining " +
                        "the original experiences."
                    )

                    selectedIds.forEach { id ->
                        saved.firstOrNull {
                            it.id == id
                        }?.let {
                            Text("- ${it.name}")
                        }
                    }

                    OutlinedTextField(
                        value = mergeName,
                        onValueChange = {
                            mergeName = it.take(60)
                        },
                        label = {
                            Text("Combined experience name")
                        },
                        singleLine = true
                    )

                    Text(
                        "Conflicting optional overrides use the last selected experience. " +
                        "The merged experience uses the slowest " +
                        "capture delay and longest response allowance."
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = mergeName.isNotBlank(),
                    onClick = {
                        try {
                            val modes =
                                selectedIds.mapNotNull { id ->
                                    saved.firstOrNull {
                                        it.id == id
                                    }
                                }

                            require(modes.size >= 2)

                            draft = combineExperiences(
                                modes,
                                mergeName.trim()
                            )
                            draft?.let(onRecommendedPrompt)

                            showMerge = false
                            request = ""

                            message =
                                "Merged preview ready. Review " +
                                "all controls before saving."
                        } catch (e: Exception) {
                            message =
                                e.message ?: "Merge failed"
                            showMerge = false
                        }
                    }
                ) { Text("Create preview") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMerge = false }
                ) { Text("Cancel") }
            }
        )
    }

    deleteCandidate?.let { mode ->
        AlertDialog(
            onDismissRequest = {
                deleteCandidate = null
            },
            title = {
                Text("Delete ${mode.name}?")
            },
            text = {
                Text(
                    "This removes the saved experience. " +
                    "Other experiences remain unchanged."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        try {
                            store.delete(mode.id)
                            selectedIds =
                                selectedIds - mode.id
                            saved = store.all()
                            onActivate(store.active())
                            if (draft?.id == mode.id) {
                                draft = null
                            }
                            message = "Experience deleted"
                        } catch (e: Exception) {
                            message =
                                e.message ?: "Delete failed"
                        } finally {
                            deleteCandidate = null
                        }
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        deleteCandidate = null
                    }
                ) { Text("Cancel") }
            }
        )
    }

    OutlinedButton(
        modifier = Modifier.fillMaxWidth(),
        enabled = !running && !busy,
        onClick = {
            try {
                store.undoActivation()
                selectedIds = store.activeIds()
                onActivate(store.active())
                message =
                    "Previous active selection restored"
            } catch (e: Exception) {
                message = e.message ?: "Undo failed"
            }
        }
    ) { Text("Undo activation") }

    OutlinedButton(
        modifier = Modifier.fillMaxWidth(),
        enabled = !running && !busy,
        onClick = {
            store.activateMany(emptyList())
            selectedIds = emptyList()
            onActivate(null)
            onResetPrompt()
            message = "Standard experience restored"
        }
    ) { Text("Reset to standard experience") }

    Text(
        "Saved experiences and API key are retained.",
        style = MaterialTheme.typography.bodySmall
    )
}



@Composable
internal fun ExperienceOverrideEditor(
    options: VibeOverrides,
    androidVoices: List<String>,
    globalAiVoice: Boolean,
    globalAiFallback: Boolean,
    enabled: Boolean,
    onChange: (VibeOverrides) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    if (options.speechSpeed != null) {
        VibeNumberOverride(
            "Speech speed",
            options.speechSpeed?.toFloat(),
            1f, 0.5f, 2f, 0.1f, enabled
        ) { onChange(options.copy(speechSpeed = it)) }
    }

    if (options.speechPitch != null) {
        VibeNumberOverride(
            "Speech pitch",
            options.speechPitch?.toFloat(),
            1f, 0.5f, 2f, 0.1f, enabled
        ) { onChange(options.copy(speechPitch = it)) }
    }

    if (options.memoryCount != null) {
        VibeNumberOverride(
            "Context memory",
            options.memoryCount?.toFloat(),
            3f, 0f, 10f, 1f, enabled
        ) { onChange(options.copy(memoryCount = it?.toInt())) }
    }

    if (options.maxAhead != null) {
        VibeNumberOverride(
            "Responses loaded ahead",
            options.maxAhead?.toFloat(),
            0f, 0f, 5f, 1f, enabled
        ) { onChange(options.copy(maxAhead = it?.toInt())) }
    }

    if (options.sceneThreshold != null) {
        VibeNumberOverride(
            "Scene-change threshold",
            options.sceneThreshold?.toFloat(),
            15f, 5f, 30f, 1f, enabled
        ) { onChange(options.copy(sceneThreshold = it?.toInt())) }
    }

    if (options.maxSceneSilence != null) {
        VibeNumberOverride(
            "Maximum silence (seconds)",
            options.maxSceneSilence?.toFloat(),
            60f, 10f, 120f, 1f, enabled
        ) { onChange(options.copy(maxSceneSilence = it?.toInt())) }
    }

    if (options.cameraQuality != null) {
        VibeNumberOverride(
            "JPEG compression",
            options.cameraQuality?.toFloat(),
            15f, 10f, 40f, 1f, enabled
        ) { onChange(options.copy(cameraQuality = it?.toInt())) }
    }

    if (options.cameraResolution != null) {
        VibeChoiceOverride(
            "Camera resolution", options.cameraResolution,
            listOf("QVGA", "VGA", "SVGA", "XGA", "SXGA", "UXGA").map { it to it }, enabled
        ) { onChange(options.copy(cameraResolution = it)) }
    }

    if (options.batterySaver != null) {
        VibeChoiceOverride(
            "Battery saver", options.batterySaver,
            listOf(true to "On", false to "Off"), enabled
        ) { onChange(options.copy(batterySaver = it)) }
    }


    val effectiveAiVoice = options.aiVoice ?: globalAiVoice
    val effectiveFallback = options.aiFallback ?: globalAiFallback

    val hasVoiceOverrides =
        options.aiVoice != null ||
        options.voiceName != null ||
        options.aiVoiceName != null ||
        options.aiVoiceStyle != null ||
        options.aiFallback != null

    if (hasVoiceOverrides) {
        VibeChoiceOverride(
            "Voice engine", options.aiVoice,
            listOf(
                false to "Android voice",
                true to "Natural AI voice"
            ), enabled
        ) { onChange(options.copy(aiVoice = it)) }

        if (effectiveAiVoice) {
            VibeChoiceOverride(
                "AI voice", options.aiVoiceName,
                AiVoiceClient.voices.map { it to it },
                enabled
            ) { onChange(options.copy(aiVoiceName = it)) }

            VibeChoiceOverride(
                "Android fallback", options.aiFallback,
                listOf(true to "On", false to "Off"),
                enabled
            ) { onChange(options.copy(aiFallback = it)) }
        }

        if (!effectiveAiVoice || effectiveFallback) {
            VibeChoiceOverride(
                if (effectiveAiVoice)
                    "Android fallback voice"
                else "Android voice",
                options.voiceName,
                (listOf("" to "System default") +
                    androidVoices.map { it to it }).distinct(),
                enabled
            ) { onChange(options.copy(voiceName = it)) }
        }
    }

    options.aiVoiceStyle?.takeIf { effectiveAiVoice }?.let { style ->
        Row {
            Text("AI voice instructions", Modifier.weight(1f))
            TextButton(
                enabled = enabled,
                onClick = {
                    onChange(options.copy(aiVoiceStyle = null))
                }
            ) { Text("Use global") }
        }

        OutlinedTextField(
            value = style,
            onValueChange = {
                onChange(options.copy(aiVoiceStyle = it.take(1500)))
            },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (hasVoiceOverrides && effectiveAiVoice) {
        Text(
            "AI speech may incur additional API charges.",
            style = MaterialTheme.typography.bodySmall
        )
    }

    if (options.outputMode != null) VibeChoiceOverride("Output mode", options.outputMode, outputModes, enabled) {
        onChange(options.copy(outputMode = it))
    }
    if (options.locationAwareness != null) VibeChoiceOverride("Location awareness", options.locationAwareness, listOf(true to "On", false to "Off"), enabled) {
        onChange(options.copy(locationAwareness = it))
    }
    if (options.locationPrecision != null) VibeChoiceOverride("Location precision", options.locationPrecision, locationPrecisions, enabled) {
        onChange(options.copy(locationPrecision = it))
    }
    if (options.webSearch != null) VibeChoiceOverride("Live web search", options.webSearch, listOf(true to "On", false to "Off"), enabled) {
        onChange(options.copy(webSearch = it))
    }
    if (options.musicSource != null) VibeChoiceOverride("Music source", options.musicSource, musicSources, enabled) {
        onChange(options.copy(musicSource = it))
    }
    if (options.soundtrackStyle != null) VibeChoiceOverride("Soundtrack style", options.soundtrackStyle, soundtrackStyles, enabled) {
        onChange(options.copy(soundtrackStyle = it))
    }
    options.preferredGenres?.let { value ->
        Row { Text("Preferred genres", Modifier.weight(1f)); TextButton(enabled = enabled, onClick = { onChange(options.copy(preferredGenres = null)) }) { Text("Use global") } }
        OutlinedTextField(value = value, onValueChange = { onChange(options.copy(preferredGenres = it.take(250))) },
            enabled = enabled, modifier = Modifier.fillMaxWidth())
    }
    if (options.vocalHandling != null) VibeChoiceOverride("Vocal handling", options.vocalHandling, vocalModes, enabled) {
        onChange(options.copy(vocalHandling = it))
    }
    if (options.musicVolume != null) VibeNumberOverride("Music volume (%)", options.musicVolume?.toFloat(),
        70f, 0f, 100f, 5f, enabled) { onChange(options.copy(musicVolume = it?.toInt())) }
    if (options.duckingVolume != null) VibeNumberOverride("Music volume during speech (%)", options.duckingVolume?.toFloat(),
        20f, 0f, 100f, 5f, enabled) { onChange(options.copy(duckingVolume = it?.toInt())) }
    if (options.minimumSongIntervalSeconds != null) VibeNumberOverride("Minimum song interval (seconds)", options.minimumSongIntervalSeconds?.toFloat(),
        180f, 30f, 1800f, 30f, enabled) { onChange(options.copy(minimumSongIntervalSeconds = it?.toInt())) }
    if (options.finishCurrentTrack != null) VibeChoiceOverride("Finish current track", options.finishCurrentTrack, listOf(true to "On", false to "Off"), enabled) {
        onChange(options.copy(finishCurrentTrack = it))
    }
    if (options.avoidSongRepeats != null) VibeChoiceOverride("Avoid repeats", options.avoidSongRepeats, listOf(true to "On", false to "Off"), enabled) {
        onChange(options.copy(avoidSongRepeats = it))
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            enabled = enabled && options.summary().size < 27,
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("+ Add setting override")
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {

            if (options.outputMode == null) DropdownMenuItem(text = { Text("Output mode") }, onClick = {
                expanded = false; onChange(options.copy(outputMode = "monologue"))
            })
            if (options.locationAwareness == null) DropdownMenuItem(text = { Text("Location awareness") }, onClick = {
                expanded = false; onChange(options.copy(locationAwareness = true))
            })
            if (options.locationPrecision == null) DropdownMenuItem(text = { Text("Location precision") }, onClick = {
                expanded = false; onChange(options.copy(locationPrecision = "approximate"))
            })
            if (options.webSearch == null) DropdownMenuItem(text = { Text("Live web search") }, onClick = {
                expanded = false; onChange(options.copy(webSearch = true))
            })
            if (options.musicSource == null) DropdownMenuItem(text = { Text("Music source") }, onClick = {
                expanded = false; onChange(options.copy(musicSource = "audius"))
            })
            if (options.soundtrackStyle == null) DropdownMenuItem(text = { Text("Soundtrack style") }, onClick = {
                expanded = false; onChange(options.copy(soundtrackStyle = "cinematic"))
            })
            if (options.preferredGenres == null) DropdownMenuItem(text = { Text("Preferred genres") }, onClick = {
                expanded = false; onChange(options.copy(preferredGenres = ""))
            })
            if (options.vocalHandling == null) DropdownMenuItem(text = { Text("Vocal handling") }, onClick = {
                expanded = false; onChange(options.copy(vocalHandling = "instrumentalOnly"))
            })
            if (options.musicVolume == null) DropdownMenuItem(text = { Text("Music volume (%)") }, onClick = {
                expanded = false; onChange(options.copy(musicVolume = 70))
            })
            if (options.duckingVolume == null) DropdownMenuItem(text = { Text("Music volume during speech (%)") }, onClick = {
                expanded = false; onChange(options.copy(duckingVolume = 20))
            })
            if (options.minimumSongIntervalSeconds == null) DropdownMenuItem(text = { Text("Minimum song interval (seconds)") }, onClick = {
                expanded = false; onChange(options.copy(minimumSongIntervalSeconds = 180))
            })
            if (options.finishCurrentTrack == null) DropdownMenuItem(text = { Text("Finish current track") }, onClick = {
                expanded = false; onChange(options.copy(finishCurrentTrack = true))
            })
            if (options.avoidSongRepeats == null) DropdownMenuItem(text = { Text("Avoid repeats") }, onClick = {
                expanded = false; onChange(options.copy(avoidSongRepeats = true))
            })

            if (options.speechSpeed == null) {
                DropdownMenuItem(
                    text = { Text("Speech speed") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(speechSpeed = 1f))
                    }
                )
            }

            if (options.speechPitch == null) {
                DropdownMenuItem(
                    text = { Text("Speech pitch") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(speechPitch = 1f))
                    }
                )
            }

            if (options.memoryCount == null) {
                DropdownMenuItem(
                    text = { Text("Context memory") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(memoryCount = 3))
                    }
                )
            }

            if (options.maxAhead == null) {
                DropdownMenuItem(
                    text = { Text("Responses loaded ahead") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(maxAhead = 0))
                    }
                )
            }

            if (options.sceneThreshold == null) {
                DropdownMenuItem(
                    text = { Text("Scene-change threshold") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(sceneThreshold = 15))
                    }
                )
            }

            if (options.maxSceneSilence == null) {
                DropdownMenuItem(
                    text = { Text("Maximum silence (seconds)") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(maxSceneSilence = 60))
                    }
                )
            }

            if (options.cameraQuality == null) {
                DropdownMenuItem(
                    text = { Text("JPEG compression") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(cameraQuality = 15))
                    }
                )
            }

            if (options.cameraResolution == null) {
                DropdownMenuItem(
                    text = { Text("Camera resolution") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(cameraResolution = "VGA"))
                    }
                )
            }

            if (options.batterySaver == null) {
                DropdownMenuItem(
                    text = { Text("Battery saver") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(batterySaver = true))
                    }
                )
            }

            if (!hasVoiceOverrides) {
                DropdownMenuItem(
                    text = { Text("Voice engine") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(aiVoice = globalAiVoice))
                    }
                )
            }

            if (effectiveAiVoice && options.aiVoiceStyle == null) {
                DropdownMenuItem(
                    text = { Text("AI voice instructions") },
                    onClick = {
                        expanded = false
                        onChange(options.copy(aiVoiceStyle = "Speak naturally."))
                    }
                )
            }

        }
    }
}


@Composable
private fun VibeNumberOverride(
    label: String,
    value: Float?,
    initial: Float,
    minimum: Float,
    maximum: Float,
    step: Float,
    enabled: Boolean,
    onChange: (Float?) -> Unit
) {
    if (value == null) return

    Text(label)

    Row {
        Text(
            if (step < 1f)
                String.format(java.util.Locale.US, "%.1f", value)
            else value.toInt().toString(),
            modifier = Modifier.weight(1f)
        )

        TextButton(
            enabled = enabled,
            onClick = { onChange(null) }
        ) {
            Text("Use global")
        }
    }

    Slider(
        value = value.coerceIn(minimum, maximum),
        onValueChange = {
            val rounded = Math.round(it / step) * step
            onChange(rounded.coerceIn(minimum, maximum))
        },
        valueRange = minimum..maximum,
        steps = (Math.round((maximum - minimum) / step) - 1)
            .coerceAtLeast(0),
        enabled = enabled
    )
}

@Composable
private fun <T : Any> VibeChoiceOverride(
    label: String,
    value: T?,
    choices: List<Pair<T, String>>,
    enabled: Boolean,
    onChange: (T?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Text(label)

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            enabled = enabled,
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (value == null) "Use global setting"
                else choices.firstOrNull { it.first == value }?.second
                    ?: value.toString()
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Use global setting") },
                onClick = {
                    expanded = false
                    onChange(null)
                }
            )

            choices.forEach { (option, title) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    onClick = {
                        expanded = false
                        onChange(option)
                    }
                )
            }
        }
    }
}
