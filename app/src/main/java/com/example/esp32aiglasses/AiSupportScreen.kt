package com.example.esp32aiglasses

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

internal data class SupportMessage(val role: String, val text: String)

internal class AiSupportClient {
    private val http = OkHttpClient.Builder().callTimeout(60, TimeUnit.SECONDS).build()

    fun cancelAll() = http.dispatcher.cancelAll()

    fun answer(key: String, messages: List<SupportMessage>): String {
        val instructions = """
            You are the Monologue Android app support assistant.
            Help with setup, features, operation and troubleshooting, using the guide below.
            Give practical, concise steps. If a detail is not documented, say you are unsure.
            Do not claim to see the customer's device, account, logs or app settings.
            Never request API keys, Wi-Fi passwords or other secrets. Do not instruct users to bypass battery safety.
            Do not invent prices, links, features or actions. For more information refer to the official Monologue website:
            https://ai-monologue.netlify.app/
        """.trimIndent() + "\n\n" + monologueHelpSections.joinToString("\n\n") { (title, body) -> "$title: $body" }
        val input = JSONArray()
        messages.takeLast(12).forEach {
            input.put(JSONObject().put("role", it.role).put("content", it.text))
        }
        val body = JSONObject().put("model", "gpt-4.1-mini")
            .put("instructions", instructions).put("input", input)
            .put("store", false).put("max_output_tokens", 500)
        val request = Request.Builder().url("https://api.openai.com/v1/responses")
            .header("Authorization", "Bearer ${key.trim()}")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw OpenAiHttpException(response.code)
            val json = JSONObject(response.body?.string().orEmpty())
            val parts = mutableListOf<String>()
            val output = json.optJSONArray("output") ?: JSONArray()
            for (i in 0 until output.length()) {
                val content = output.optJSONObject(i)?.optJSONArray("content") ?: continue
                for (j in 0 until content.length()) {
                    val part = content.optJSONObject(j) ?: continue
                    if (part.optString("type") == "output_text") parts.add(part.optString("text"))
                }
            }
            parts.joinToString("\n").ifBlank { json.optString("output_text") }
                .takeIf { it.isNotBlank() } ?: error("No support response")
        }
    }
}

@Composable
internal fun AiSupportScreen(
    apiKey: String,
    messages: List<SupportMessage>,
    onMessagesChanged: (List<SupportMessage>) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val client = remember { AiSupportClient() }
    val scope = rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val listState = rememberLazyListState()
    var draft by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val suggestions = listOf(
        "Why aren't my glasses connecting?",
        "How can I improve battery life?",
        "How do experiences work?",
        "How much does Monologue cost to run?"
    )
    BackHandler { onBack() }
    DisposableEffect(client) { onDispose { client.cancelAll() } }
    LaunchedEffect(messages.size, pending) {
        val count = messages.size + if (pending != null) 1 else 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }
    fun send() {
        val question = draft.trim()
        if (question.isEmpty() || apiKey.isBlank() || pending != null) return
        val next = messages + SupportMessage("user", question)
        pending = question
        focusManager.clearFocus()
        error = ""
        draft = ""
        scope.launch {
            try {
                val answer = withContext(Dispatchers.IO) { client.answer(apiKey, next) }
                onMessagesChanged((next + SupportMessage("assistant", answer)).takeLast(50))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                draft = question
                error = when ((e as? OpenAiHttpException)?.code) {
                    401, 403 -> "Check your OpenAI API key and account permissions in Settings."
                    429 -> "OpenAI rate limit or usage quota reached. Check your account and try again."
                    else -> "Could not get a reply. Check your internet connection and try again."
                }
            } finally {
                pending = null
            }
        }
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Back") }
            Text("AI Support", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            IconButton(onClick = { confirmClear = true }, enabled = pending == null &&
                (messages.isNotEmpty() || draft.isNotBlank())) {
                Icon(painterResource(R.drawable.ic_support_trash), contentDescription = "Clear support chat")
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Text("Uses your OpenAI API key. Usage charges may apply. Chat text is sent to OpenAI; do not share passwords or API keys.",
                Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
        }
        if (apiKey.isBlank()) {
            Text("Add your OpenAI API key in Settings to use AI Support. The Help guide is available without a key.")
            OutlinedButton(onClick = onOpenSettings) { Text("Open Settings") }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (messages.isEmpty() && pending == null) {
                item { Text("How can I help you with Monologue today?") }
                item { Text("Suggested questions", style = MaterialTheme.typography.bodySmall) }
                items(suggestions) { question ->
                    OutlinedButton(onClick = { draft = question }, modifier = Modifier.fillMaxWidth()) { Text(question) }
                }
            }
            items(messages) { message -> SupportBubble(message) }
            pending?.let { question ->
                item {
                    SupportBubble(SupportMessage("user", question))
                    Text("Thinking…", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it.take(2000) },
                modifier = Modifier.weight(1f), placeholder = { Text("Ask a question…") },
                enabled = pending == null && apiKey.isNotBlank(), maxLines = 4
            )
            Button(onClick = { send() }, enabled = draft.isNotBlank() && pending == null && apiKey.isNotBlank()) {
                Text("Send")
            }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear support chat?") },
        text = { Text("This clears only the AI Support conversation.") },
        confirmButton = { TextButton(onClick = {
            onMessagesChanged(emptyList())
            draft = ""
            error = ""
            confirmClear = false
        }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
    )
}

@Composable
private fun SupportBubble(message: SupportMessage) {
    val isUser = message.role == "user"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
        Card(Modifier.fillMaxWidth(0.9f), colors = CardDefaults.cardColors(
            containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        )) {
            Text(message.text, Modifier.padding(12.dp))
        }
    }
}
