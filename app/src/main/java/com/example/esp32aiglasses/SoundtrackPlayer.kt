package com.example.esp32aiglasses

import android.content.Context
import android.net.Uri
import android.media.MediaPlayer
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioFocusRequest
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject

internal data class LocalTrack(val uri: String, val title: String, val instrumental: Boolean,
    val artist: String = "", val credit: String = "", val genre: String = "") {
    val displayTitle get() = if (artist.isBlank()) title else "$title — $artist"
}

// Only bundled, rights-cleared original assets are accepted. No remote stream URLs.
internal fun bundledCatalogue(context: Context): List<LocalTrack> = runCatching {
    val a = JSONArray(context.assets.open("music/catalogue.json").bufferedReader().use { it.readText() })
    List(a.length()) { i -> a.getJSONObject(i).let { j ->
        val file = j.getString("file")
        require(file.matches(Regex("[a-z0-9_]+[.]mp3")))
        LocalTrack("asset:music/$file", j.getString("title"), j.optBoolean("instrumental", true),
            j.optString("artist"), j.getString("credit"), j.optString("genre"))
    } }.filter { t -> runCatching { context.assets.openFd(t.uri.removePrefix("asset:")).use { true } }.getOrDefault(false) }
}.getOrDefault(emptyList())

internal class LocalMusicLibrary(private val context: Context) {
    private val prefs = context.getSharedPreferences("monologue_local_music", Context.MODE_PRIVATE)
    fun tracks(): List<LocalTrack> = runCatching {
        val a = JSONArray(prefs.getString("tracks", "[]") ?: "[]")
        List(a.length()) { i -> a.getJSONObject(i).let { LocalTrack(it.getString("uri"), it.getString("title"), it.optBoolean("instrumental")) } }
    }.getOrDefault(emptyList())
    fun add(uris: List<Uri>, instrumental: Boolean) {
        val tracks = tracks().associateBy { it.uri }.toMutableMap()
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val title = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null } ?: "Local track"
                tracks[uri.toString()] = LocalTrack(uri.toString(), title.substringBeforeLast('.').take(180), instrumental)
            }
        }
        write(tracks.values.take(200))
    }
    fun clear() {
        tracks().forEach { runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(it.uri), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        write(emptyList())
    }
    private fun write(tracks: Collection<LocalTrack>) {
        prefs.edit().putString("tracks", JSONArray().apply {
            tracks.forEach { put(JSONObject().put("uri", it.uri).put("title", it.title).put("instrumental", it.instrumental)) }
        }.toString()).apply()
    }
}

// Selects only from files explicitly authorised on the device. Never downloads or sends audio to the AI.
internal class SoundtrackPlayer(private val context: Context, private val config: CapabilitySettings) {
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var focusHeld = false
    private var suspendedForFocus = false
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setOnAudioFocusChangeListener { change ->
            val mp = player
            if (change == AudioManager.AUDIOFOCUS_LOSS) {
                releasePlayer(); focusHeld = false; lastAttempt = SystemClock.elapsedRealtime()
            } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                suspendedForFocus = true
                if (prepared && mp?.isPlaying == true) runCatching { mp.pause() }
            } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                suspendedForFocus = false
                if (prepared && mp != null && !(speaking && config.vocalHandling == "pauseDuringSpeech")) runCatching { applyVolume(); mp.start() }
            }
        }.build()
    private var prepared = false
    private var speaking = false
    private var pausedForSpeech = false
    private var lastSelection = -1L
    private var lastAttempt = -1L
    private var current: LocalTrack? = null
    private val recent = ArrayDeque<String>()
    private var generation = 0
    var selection: String = ""
        private set
    val isPlaying: Boolean get() = player != null
    fun candidates(): List<LocalTrack> {
        val tracks = (if (config.musicSource == "catalogue") bundledCatalogue(context) else LocalMusicLibrary(context).tracks()).filter {
            !config.speechEnabled || config.vocalHandling != "instrumentalOnly" || it.instrumental
        }
        val fresh = tracks.filter { it.uri != current?.uri && (!config.avoidSongRepeats || it.uri !in recent) }
        return (fresh.ifEmpty { tracks.filter { it.uri != current?.uri }.ifEmpty { tracks } }).take(80)
    }
    fun shouldSelect(sceneChanged: Boolean): Boolean {
        if (!config.musicEnabled || speaking) return false
        if (lastAttempt >= 0 && SystemClock.elapsedRealtime() - lastAttempt < 30_000L) return false
        if (lastSelection < 0) return true
        if (SystemClock.elapsedRealtime() - lastSelection < config.minimumSongIntervalSeconds * 1000L &&
            (config.musicSource == "recommendations" || isPlaying)) return false
        if (config.musicSource != "recommendations" && config.finishCurrentTrack && isPlaying) return false
        return sceneChanged || (config.musicSource != "recommendations" && !isPlaying)
    }
    fun markAttempt() { lastAttempt = SystemClock.elapsedRealtime() }
    fun recommend(text: String) { selection = text.take(250); lastSelection = SystemClock.elapsedRealtime() }
    fun play(track: LocalTrack, once: Boolean = false) {
        if (speaking) return
        selection = track.displayTitle
        lastSelection = SystemClock.elapsedRealtime()
        if (once) return // Capture Once records a selection without leaving ongoing playback.
        generation++
        player?.release(); player = null
        prepared = false; pausedForSpeech = false
        current = track
        recent.addLast(track.uri)
        while (recent.size > 12) recent.removeFirst()
        if (!focusHeld) {
            val granted = runCatching { audioManager?.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED }.getOrDefault(false)
            if (!granted) { selection = "Audio focus unavailable"; return }
            focusHeld = true
        }
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            if (track.uri.startsWith("asset:")) {
                context.assets.openFd(track.uri.removePrefix("asset:")).use {
                    mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            } else mp.setDataSource(context, Uri.parse(track.uri))
            mp.setOnPreparedListener {
                if (player !== mp) return@setOnPreparedListener
                prepared = true
                if (speaking && config.vocalHandling == "pauseDuringSpeech") pausedForSpeech = true
                else if (!suspendedForFocus) { applyVolume(); mp.start() }
            }
            mp.setOnCompletionListener { if (player === mp) releasePlayer() }
            mp.setOnErrorListener { _, _, _ -> if (player === mp) { releasePlayer(); selection = "Local track unavailable" }; true }
            mp.prepareAsync()
        } catch (_: Exception) { releasePlayer(); selection = "Local track unavailable" }
    }
    fun speech(active: Boolean) {
        if (speaking == active) return
        speaking = active
        val mp = player ?: return
        if (!prepared) return
        if (config.vocalHandling == "pauseDuringSpeech") {
            if (active && mp.isPlaying) { mp.pause(); pausedForSpeech = true }
            else if (!active && pausedForSpeech) { pausedForSpeech = false; if (!suspendedForFocus) { applyVolume(); mp.start() } }
        } else if (active) {
            generation++
            applyVolume()
        } else {
            val id = ++generation
            val start = config.duckingVolume.coerceAtMost(config.musicVolume)
            for (step in 1..8) handler.postDelayed({
                if (id == generation && !speaking && player === mp && prepared) {
                    val v = (start + (config.musicVolume - start) * step / 8f) / 100f
                    runCatching { mp.setVolume(v, v) }
                }
            }, step * 70L)
        }
    }
    private fun applyVolume() {
        val v = (if (speaking) config.duckingVolume.coerceAtMost(config.musicVolume) else config.musicVolume) / 100f
        player?.setVolume(v, v)
    }
    private fun releasePlayer() {
        generation++
        player?.release(); player = null; prepared = false; pausedForSpeech = false
    }
    fun close() {
        handler.removeCallbacksAndMessages(null); releasePlayer()
        if (focusHeld) runCatching { audioManager?.abandonAudioFocusRequest(focus) }
        focusHeld = false; suspendedForFocus = false
        selection = ""; lastSelection = -1L; lastAttempt = -1L; current = null; recent.clear(); speaking = false
    }
}
