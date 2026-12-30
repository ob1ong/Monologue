package com.example.esp32aiglasses

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

@Composable
internal fun ObservationHistory(
    observations: List<ObservationEntry>,
    running: Boolean,
    onCopy: (ObservationEntry) -> Unit,
    onReplay: (ObservationEntry) -> Unit,
    onDelete: (ObservationEntry) -> Unit,
    onClear: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    Text("Latest 50 observations • stored during this app process",
        style = MaterialTheme.typography.bodySmall)
    if (observations.isEmpty()) {
        Text("Nothing yet. Start Monologue or use Capture Once to see your observations here.")
    }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    observations.asReversed().forEach { entry ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(dateFormat.format(Date(entry.capturedAt)) + " • " +
                    (if (entry.captureOnce) "Capture Once" else "Monologue") + " • " + entry.source,
                    style = MaterialTheme.typography.bodySmall)
                if (entry.text.isNotBlank()) Text(entry.text)
                if (entry.soundtrack.isNotBlank()) Text("Soundtrack: ${entry.soundtrack}", style = MaterialTheme.typography.bodyMedium)
                if (entry.locationUsed) Text("Location context used", style = MaterialTheme.typography.bodySmall)
                entry.sources.forEach { source ->
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url))) } }) {
                        Text("Source: ${source.title}")
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onReplay(entry) }, enabled = !running && entry.text.isNotBlank()) { Text("Replay") }
                    TextButton(onClick = { onCopy(entry) }) { Text("Copy") }
                    TextButton(onClick = { onDelete(entry) }) { Text("Delete") }
                }
            }
        }
    }
    if (observations.isNotEmpty()) {
        Text("Replay uses the configured voice engine when Monologue is stopped.",
            style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Clear history", color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear observation history?") },
        text = { Text("This removes the displayed history, not the current session's AI context.") },
        confirmButton = { TextButton(onClick = { onClear(); confirmClear = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
    )
}

internal val monologueHelpSections = listOf(
        "Getting started" to "In Settings, enter and save your OpenAI API key. In Device, find your glasses, select them, and set up Wi-Fi. Return Home when the camera address is ready. Allow Android's Bluetooth and notification permissions when asked.",
        "Start, stop and capture once" to "Start Monologue repeatedly captures and analyses images, then speaks the responses. Stop Monologue ends the session. Capture Once analyses a single image and stops after the response. Glasses sessions can continue while the screen is off via a foreground notification. Phone sessions stop when the app is backgrounded.",
        "Custom prompts and Vibe Code" to "Use the custom prompt on Home for extra instructions. In Vibe Code, describe an experience, generate or refine it, save it and activate it. Active experiences override capture interval, response length and scene-change setting; Settings displays their effective values. Switch modes directly from Home or stack experiences in Vibe Code. Duplicate creates a new editable copy. Test an experience before saving or activating it.",
        "Phone camera test" to "Enable Use phone camera (test mode) in Settings. Start Monologue, Capture Once and experience tests then use the rear phone camera instead of glasses. Allow camera permission and keep the test screen open. Stop or close to end the test. Switch the setting off to return to glasses. Phone sessions use the same response buffer, memory, scene filtering, voice and retry behaviour as glasses. The requested resolution and JPEG compression apply to actual phone still captures. Phone image rotation and mirror have independent defaults. Normal phone responses appear in History; Vibe Code draft tests remain private to the test dialog. No images are stored.",
        "Soundtrack" to "Enable Soundtrack in Settings → Experimental features, then select an output mode on Home. Audius streams verified tracks you add in Settings; no music files are bundled. You can also authorise local music files or request song recommendations. Combined mode defaults to instrumental music, and the player lowers volume during speech. Capture Once selects a track without leaving music playing.",
        "Context and awareness" to "Location and web search are off by default. Enable them explicitly in Settings. Location data may be sent to OpenAI during a session and web search may incur additional API charges. Vibe Codes cannot grant permission or enable these capabilities without your opt-in.",
        "History and replay" to "History shows the latest 50 observations in reverse chronological order while the app process is alive. Copy, replay using Android speech, or delete an observation. Clearing this display does not erase the active session's AI context.",
        "Visual-change sensitivity" to "Only respond to visual changes is on by default. Change the threshold in Settings: lower values are more sensitive; higher values ignore smaller differences. Threshold 12 and a 25-second refresh are starting defaults. The refresh requests an analysis even in a static scene, when the capture queue allows. Capture Once always analyses its image. Vibe Code can override whether filtering is enabled, while the global sensitivity and refresh apply to every mode.",
        "Voice and capture settings" to "Settings controls Android or natural AI speech, voice speed, pitch, capture interval, response length and context memory. Stop Monologue before changing session settings; changes apply when the next session starts.",
        "Glasses and power" to "Use Device to pair, configure Wi-Fi, reconnect, rename or sleep your glasses. Camera resolution, quality, rotation and battery saver are in Settings. Battery runtime is an estimate, not measured remaining charge.",
        "Troubleshooting" to "If the glasses are offline, press BOOT or RESET to wake them, check Bluetooth permissions and use Device to reconnect. If Wi-Fi is not ready, check the network name and password. If analysis fails, check internet access and your saved API key. Lower camera resolution if image capture is unreliable.",
        "Privacy and API costs" to "Monologue sends camera images and relevant instructions to OpenAI using your key; natural AI speech and Vibe Code also use the API. Charges depend on your OpenAI usage and selected features. The app does not record microphone audio. Capture only where appropriate and respect others' privacy."
    )

@Composable
internal fun MonologueHelp(onOpenSupport: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("AI Support", style = MaterialTheme.typography.titleLarge)
            Text("Ask questions and troubleshoot issues with Monologue.")
            Text("Uses your OpenAI API key. Usage charges may apply.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onOpenSupport, modifier = Modifier.fillMaxWidth()) {
                Text("Open AI Support")
            }
        }
    }
    monologueHelpSections.forEachIndexed { index, (title, body) ->
        var expanded by rememberSaveable(index) { mutableStateOf(false) }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                        Text(if (expanded) "−" else "+")
                    }
                }
                if (expanded) Text(body, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }
    }
    TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ai-monologue.netlify.app/"))) }
    }) { Text("Monologue Website") }
    Text("Monologue 2.5.0", style = MaterialTheme.typography.bodySmall)
}
