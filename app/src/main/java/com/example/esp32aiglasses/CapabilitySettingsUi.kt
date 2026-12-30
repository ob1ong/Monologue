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
    val context = LocalContext.current
    val library = remember(context) { LocalMusicLibrary(context) }
    var tracks by remember { mutableStateOf(library.tracks()) }
    val catalogue = remember(context) { bundledCatalogue(context) }
    val instrumentalPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        library.add(it, true); tracks = library.tracks()
    }
    val generalPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        library.add(it, false); tracks = library.tracks()
    }
    SettingsChoice("Output mode", value.outputMode, outputModes, enabled) { onChange(value.copy(outputMode = it)) }
    SettingsChoice("Music source", value.musicSource, musicSources, enabled) { onChange(value.copy(musicSource = it)) }
    when (value.musicSource) {
        "catalogue" -> {
            Text("${catalogue.size} included original instrumental tracks. No additional music subscription.", style = MaterialTheme.typography.bodySmall)
            catalogue.forEach { Text("${it.displayTitle} · ${it.credit}", style = MaterialTheme.typography.bodySmall) }
        }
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
    Text("Capture Once records one track choice without starting persistent playback.", style = MaterialTheme.typography.bodySmall)
}
