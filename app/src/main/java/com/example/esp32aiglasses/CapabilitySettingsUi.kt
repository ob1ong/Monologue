package com.example.esp32aiglasses

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

@Composable
internal fun SettingsCategory(title: String, content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(if (expanded) "−" else "+")
                }
            }
            if (expanded) content()
        }
    }
}

@Composable
internal fun SettingsChoice(label: String, value: String, choices: List<Pair<String, String>>,
    enabled: Boolean, onChange: (String) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Text(label)
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { menuOpen = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(choices.firstOrNull { it.first == value }?.second ?: value)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            choices.forEach { (key, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { menuOpen = false; onChange(key) })
            }
        }
    }
}

@Composable
internal fun ContextSettings(value: CapabilitySettings, enabled: Boolean, onChange: (CapabilitySettings) -> Unit) {
    val context = LocalContext.current
    var permissionMessage by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionMessage = if (hasLocationPermission(context)) "Location permission granted" else "Location permission not granted; commentary works without location."
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Location awareness", Modifier.weight(1f))
        Switch(checked = value.locationAwareness, enabled = enabled, onCheckedChange = {
            onChange(value.copy(locationAwareness = it))
            if (it && !hasLocationPermission(context)) permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
        })
    }
    Text("When enabled, location context is sent with observations to OpenAI. No location trail is saved.", style = MaterialTheme.typography.bodySmall)
    if (value.locationAwareness) {
        SettingsChoice("Location precision", value.locationPrecision, locationPrecisions, enabled) {
            onChange(value.copy(locationPrecision = it))
            if (it == "precise") permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
        }
        if (!hasLocationPermission(context)) OutlinedButton(onClick = {
            permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
        }, enabled = enabled) { Text("Grant location permission") }
    }
    if (permissionMessage.isNotBlank()) Text(permissionMessage, style = MaterialTheme.typography.bodySmall)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Live web search", Modifier.weight(1f))
        Switch(checked = value.webSearch, enabled = enabled, onCheckedChange = { onChange(value.copy(webSearch = it)) })
    }
    Text("Search only when helpful. Additional API charges may apply.", style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun SoundtrackSettings(value: CapabilitySettings, enabled: Boolean, onChange: (CapabilitySettings) -> Unit) {
    if (!value.soundtrackExperimentEnabled) return
    val context = LocalContext.current
    val library = remember(context) { LocalMusicLibrary(context) }
    var tracks by remember { mutableStateOf(library.tracks()) }
    val instrumentalPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        library.add(it, true); tracks = library.tracks()
    }
    val generalPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        library.add(it, false); tracks = library.tracks()
    }
    SettingsChoice("Output mode", value.outputMode, outputModes, enabled) { onChange(value.copy(outputMode = it)) }
    SettingsChoice("Music source", value.musicSource, musicSources, enabled) { onChange(value.copy(musicSource = it)) }
    when (value.musicSource) {
        "audius" -> AudiusSettings(enabled)
        "local" -> {
            Text("${tracks.size} authorised local files · ${tracks.count { it.instrumental }} marked instrumental", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { instrumentalPicker.launch(arrayOf("audio/*")) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Add instrumental files") }
            OutlinedButton(onClick = { generalPicker.launch(arrayOf("audio/*")) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Add other music files") }
            if (tracks.isNotEmpty()) TextButton(onClick = { library.clear(); tracks = emptyList() }, enabled = enabled) { Text("Clear selected files") }
            Text("Mark only lyric-free files as instrumental. File labels, not audio, are used for AI selection.", style = MaterialTheme.typography.bodySmall)
        }
        else -> Text("Suggests songs only. Does not control streaming services.", style = MaterialTheme.typography.bodySmall)
    }
    SettingsChoice("Selection style", value.soundtrackStyle, soundtrackStyles, enabled) { onChange(value.copy(soundtrackStyle = it)) }
    OutlinedTextField(value = value.preferredGenres, onValueChange = { onChange(value.copy(preferredGenres = it.take(250))) },
        enabled = enabled, label = { Text("Preferred genres") }, modifier = Modifier.fillMaxWidth())
    SettingsChoice("Vocal handling", value.vocalHandling, vocalModes, enabled) { onChange(value.copy(vocalHandling = it)) }
    Text("Music volume: ${value.musicVolume}%")
    Slider(value = value.musicVolume.toFloat(), onValueChange = { onChange(value.copy(musicVolume = it.toInt())) },
        valueRange = 0f..100f, enabled = enabled)
    Text("Music volume during speech: ${value.duckingVolume}%")
    Slider(value = value.duckingVolume.toFloat(), onValueChange = { onChange(value.copy(duckingVolume = it.toInt())) },
        valueRange = 0f..100f, enabled = enabled)
    Text("Minimum song interval: ${value.minimumSongIntervalSeconds / 60}m ${value.minimumSongIntervalSeconds % 60}s")
    Slider(value = value.minimumSongIntervalSeconds.toFloat(), onValueChange = {
        onChange(value.copy(minimumSongIntervalSeconds = (it.toInt() / 30 * 30).coerceIn(30, 1800)))
    }, valueRange = 30f..1800f, steps = 58, enabled = enabled)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Finish current track", Modifier.weight(1f))
        Switch(checked = value.finishCurrentTrack, enabled = enabled, onCheckedChange = { onChange(value.copy(finishCurrentTrack = it)) })
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Avoid recently played songs", Modifier.weight(1f))
        Switch(checked = value.avoidSongRepeats, enabled = enabled, onCheckedChange = { onChange(value.copy(avoidSongRepeats = it)) })
    }
    Text("Capture Once records one track choice without starting persistent playback. Audius selection attempts are at least two minutes apart.", style = MaterialTheme.typography.bodySmall)
}


@Composable
private fun AudiusSettings(enabled: Boolean) {
    val context = LocalContext.current
    val library = remember(context) { AudiusLibrary(context) }
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf(library.tracks()) }
    var keyInput by remember { mutableStateOf(library.apiKey) }
    var savedKey by remember { mutableStateOf(library.apiKey) }
    var input by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<AudiusLibrary.TrackInfo?>(null) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var instrumental by remember { mutableStateOf(false) }
    var rights by remember { mutableStateOf("") }
    Text("Use your own free Audius public API key. Do not enter a bearer token or API secret.", style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(value = keyInput, onValueChange = { keyInput = it.take(128) },
        enabled = enabled && !loading, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        label = { Text("Audius public API key") }, modifier = Modifier.fillMaxWidth())
    OutlinedButton(onClick = {
        try {
            library.saveApiKey(keyInput)
            savedKey = library.apiKey; preview = null
            status = if (savedKey.isBlank()) "API key removed." else "API key saved."
        } catch (_: Exception) { status = "Invalid public API key format." }
    }, enabled = enabled && !loading && keyInput.trim() != savedKey, modifier = Modifier.fillMaxWidth()) { Text("Save API key") }
    library.blockReason()?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    Text("Get a free key at api.audius.co/plans. The key stays on this device and is not included in Vibe Codes.", style = MaterialTheme.typography.bodySmall)
    Text("Streams over Wi-Fi or mobile data. No music is included or downloaded for offline use.", style = MaterialTheme.typography.bodySmall)
    Text("${tracks.size} approved tracks · ${tracks.count { it.instrumental }} instrumental", style = MaterialTheme.typography.bodySmall)
    Text("Add your own recordings or tracks you've verified are public domain / CC0, including the composition. Free listening alone is not permission.", style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(value = input, onValueChange = { input = it.take(500); preview = null; status = "" },
        enabled = enabled && !loading, label = { Text("Audius track link or ID") }, singleLine = true,
        modifier = Modifier.fillMaxWidth())
    OutlinedButton(onClick = {
        val link = input
        loading = true; preview = null; rights = ""; instrumental = false; status = ""
        scope.launch {
            try {
                preview = withContext(Dispatchers.IO) { library.lookup(link) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AudiusLibrary.RequestPaused) {
                status = e.message.orEmpty()
            } catch (_: Exception) {
                status = "Could not load a publicly streamable track. Check the link and connection."
            } finally { loading = false }
        }
    }, enabled = enabled && !loading && input.isNotBlank() && keyInput.trim() == savedKey && library.blockReason() == null, modifier = Modifier.fillMaxWidth()) {
        Text(if (loading) "Checking track..." else "Check track")
    }
    preview?.let { track ->
        Text("${track.title} — ${track.artist}", style = MaterialTheme.typography.titleSmall)
        Text("Audius license label: ${track.license.ifBlank { "Not specified" }}. Verify separately.", style = MaterialTheme.typography.bodySmall)
        SettingsChoice("Rights confirmation", rights, listOf("" to "Choose after verifying",
            "Own recording and composition" to "I own the recording and composition",
            "Verified public domain / CC0" to "Both recording and composition are public domain / CC0"), enabled) { rights = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("No lyrics / instrumental", Modifier.weight(1f))
            Switch(checked = instrumental, onCheckedChange = { instrumental = it }, enabled = enabled)
        }
        Button(onClick = {
            try {
                library.add(track, instrumental, rights)
                tracks = library.tracks(); preview = null; input = ""; status = "Track added."
            } catch (_: Exception) { status = "Could not add track (library limit: 200)." }
        }, enabled = enabled && rights.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Add to approved library") }
    }
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
    tracks.forEach { track ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(track.displayTitle)
                Text(if (track.instrumental) "Instrumental" else "Other music", style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { library.remove(track.uri); tracks = library.tracks() }, enabled = enabled) { Text("Remove") }
        }
    }
}
