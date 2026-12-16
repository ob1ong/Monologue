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

internal data class VibeExperience(
    val id: String,
    val name: String,
    val prompt: String,
    val interval: Int,
    val words: Int,
    val onlyChanged: Boolean,
    val controls: List<VibeControl>
) {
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
            require(prompt.isNotEmpty() && prompt.length <= 6000)

            val a = j.optJSONArray("controls") ?: JSONArray()
            require(a.length() <= 8)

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
                controls
            )
        }
    }
}

internal class VibeStore(context: Context) {
    private val prefs = context.getSharedPreferences(
        "monologue_vibe", Context.MODE_PRIVATE
    )

    fun all(): List<VibeExperience> = runCatching {
        val a = JSONArray(
            prefs.getString("experiences", "[]") ?: "[]"
        )

        (0 until a.length()).mapNotNull {
            runCatching {
                VibeExperience.parse(a.getJSONObject(it))
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    fun active(): VibeExperience? =
        all().firstOrNull {
            it.id == prefs.getString("active", "")
        }

    fun activate(id: String?) {
        prefs.edit().putString("active", id ?: "").apply()
    }

    fun save(mode: VibeExperience) {
        val modes = all().filterNot {
            it.id == mode.id
        } + mode

        require(modes.size <= 50) {
            "Maximum 50 saved experiences"
        }

        val array = JSONArray()
        modes.forEach { array.put(it.json()) }

        prefs.edit().putString(
            "experiences", array.toString()
        ).apply()
    }

    fun delete(id: String) {
        if (active()?.id == id) activate(null)

        val array = JSONArray()

        all().filterNot { it.id == id }.forEach {
            array.put(it.json())
        }

        prefs.edit().putString(
            "experiences", array.toString()
        ).apply()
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
        previous: VibeExperience? = null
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

            Custom controls influence the vision prompt.
            Do not claim to implement arbitrary executable code,
            internet search, GPS, microphone or unavailable sensors.

            Required JSON:
            {
              "name": "Experience name",
              "prompt": "Detailed vision instructions",
              "interval": 5,
              "words": 25,
              "onlyChanged": true,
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
            .put("input", input)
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
                error("OpenAI HTTP ${response.code}")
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
    onActivate: (VibeExperience?) -> Unit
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
    var previousId by remember {
        mutableStateOf(store.active()?.id)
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
                        apiKey, request, draft
                    )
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

                Text(mode.prompt)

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
                    enabled = !running && !busy,
                    onClick = {
                        try {
                            previousId = store.active()?.id
                            store.save(mode)
                            store.activate(mode.id)
                            onActivate(mode)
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

    saved.forEach { mode ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    mode.name,
                    style = MaterialTheme.typography.titleMedium
                )

                Row {
                    TextButton(
                        enabled = !running && !busy,
                        onClick = {
                            previousId = store.active()?.id
                            store.activate(mode.id)
                            onActivate(mode)
                            message = "${mode.name} activated"
                        }
                    ) { Text("Activate") }

                    TextButton(
                        enabled = !busy,
                        onClick = { draft = mode }
                    ) { Text("Edit") }

                    TextButton(
                        enabled = !running && !busy,
                        onClick = {
                            store.delete(mode.id)
                            saved = store.all()
                            onActivate(store.active())
                        }
                    ) { Text("Delete") }
                }
            }
        }
    }

    OutlinedButton(
        modifier = Modifier.fillMaxWidth(),
        enabled = !running && !busy,
        onClick = {
            val old = store.all().firstOrNull {
                it.id == previousId
            }
            previousId = store.active()?.id
            store.activate(old?.id)
            onActivate(old)
            message = "Previous experience restored"
        }
    ) { Text("Undo activation") }

    OutlinedButton(
        modifier = Modifier.fillMaxWidth(),
        enabled = !running && !busy,
        onClick = {
            previousId = store.active()?.id
            store.activate(null)
            onActivate(null)
            message = "Standard experience restored"
        }
    ) { Text("Reset to standard experience") }

    Text(
        "Saved experiences and API key are retained.",
        style = MaterialTheme.typography.bodySmall
    )
}
