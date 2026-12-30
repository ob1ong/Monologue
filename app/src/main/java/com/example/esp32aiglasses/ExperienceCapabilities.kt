package com.example.esp32aiglasses

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.util.Locale

internal val outputModes = listOf("monologue" to "Monologue", "soundtrack" to "Soundtrack", "monologueAndSoundtrack" to "Monologue + Soundtrack")
internal val musicSources = listOf("audius" to "Audius (streaming)", "local" to "Local music library", "recommendations" to "Song recommendations")
internal val soundtrackStyles = listOf("cinematic" to "Cinematic", "cultural" to "Cultural", "personal" to "Personal", "discovery" to "Discovery")
internal val vocalModes = listOf("instrumentalOnly" to "Instrumental only", "pauseDuringSpeech" to "Pause music during speech", "allowVocals" to "Allow vocals")
internal val locationPrecisions = listOf("approximate" to "Approximate", "precise" to "Precise")

internal data class CapabilitySettings(
    val outputMode: String = "monologue",
    val locationAwareness: Boolean = false,
    val locationPrecision: String = "approximate",
    val webSearch: Boolean = false,
    val musicSource: String = "audius",
    val soundtrackStyle: String = "cinematic",
    val preferredGenres: String = "",
    val vocalHandling: String = "instrumentalOnly",
    val musicVolume: Int = 70,
    val duckingVolume: Int = 20,
    val minimumSongIntervalSeconds: Int = 180,
    val finishCurrentTrack: Boolean = true,
    val avoidSongRepeats: Boolean = true,
    val soundtrackExperimentEnabled: Boolean = false
) {
    val speechEnabled get() = !soundtrackExperimentEnabled || outputMode != "soundtrack"
    val musicEnabled get() = soundtrackExperimentEnabled && outputMode != "monologue"
    fun json() = JSONObject().apply {
        put("outputMode", outputMode); put("locationAwareness", locationAwareness)
        put("locationPrecision", locationPrecision); put("webSearch", webSearch)
        put("musicSource", musicSource); put("soundtrackStyle", soundtrackStyle)
        put("preferredGenres", preferredGenres); put("vocalHandling", vocalHandling)
        put("musicVolume", musicVolume); put("duckingVolume", duckingVolume)
        put("minimumSongIntervalSeconds", minimumSongIntervalSeconds)
        put("finishCurrentTrack", finishCurrentTrack); put("avoidSongRepeats", avoidSongRepeats)
        put("soundtrackExperimentEnabled", soundtrackExperimentEnabled)
    }
    fun save(prefs: SharedPreferences) {
        prefs.edit().putString("capabilities", json().toString()).apply()
    }
    // A code cannot enable location, web transmission or the soundtrack experiment on its own.
    fun withOverrides(o: VibeOverrides?): CapabilitySettings {
        if (o == null) return this
        return copy(
            outputMode = o.outputMode ?: outputMode,
            locationAwareness = locationAwareness && (o.locationAwareness != false),
            locationPrecision = if (locationPrecision == "precise" && o.locationPrecision != "approximate") "precise" else "approximate",
            webSearch = webSearch && (o.webSearch != false),
            musicSource = o.musicSource ?: musicSource,
            soundtrackStyle = o.soundtrackStyle ?: soundtrackStyle,
            preferredGenres = o.preferredGenres ?: preferredGenres,
            vocalHandling = o.vocalHandling ?: vocalHandling,
            musicVolume = o.musicVolume ?: musicVolume,
            duckingVolume = o.duckingVolume ?: duckingVolume,
            minimumSongIntervalSeconds = o.minimumSongIntervalSeconds ?: minimumSongIntervalSeconds,
            finishCurrentTrack = o.finishCurrentTrack ?: finishCurrentTrack,
            avoidSongRepeats = o.avoidSongRepeats ?: avoidSongRepeats
        )
    }
    companion object {
        fun load(prefs: SharedPreferences): CapabilitySettings = runCatching {
            fromJson(JSONObject(prefs.getString("capabilities", "{}") ?: "{}"))
        }.getOrDefault(CapabilitySettings())
        fun fromJson(j: JSONObject): CapabilitySettings {
            val o = VibeOverrides.parse(j)
            return CapabilitySettings(soundtrackExperimentEnabled = j.optBoolean("soundtrackExperimentEnabled", false),
                locationAwareness = o.locationAwareness ?: false,
                locationPrecision = o.locationPrecision ?: "approximate",
                webSearch = o.webSearch ?: false).withOverrides(o)
        }
    }
}

internal fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

// Only active during an explicitly enabled session. No location history is persisted.
internal class SessionLocation(private val context: Context, private val settings: CapabilitySettings) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private var latest: Location? = null
    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) { if (location.time >= (latest?.time ?: 0L)) latest = location }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Legacy listener") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }
    @Suppress("MissingPermission")
    fun start() {
        if (!settings.locationAwareness || !hasLocationPermission(context)) return
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val providers = if (settings.locationPrecision == "precise" && fine)
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        else listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        providers.forEach { provider ->
            runCatching {
                if (manager?.isProviderEnabled(provider) == true) {
                    manager.getLastKnownLocation(provider)?.let { listener.onLocationChanged(it) }
                    manager.requestLocationUpdates(provider, 60_000L, 100f, listener, Looper.getMainLooper())
                }
            }
        }
    }
    fun contextText(): String? {
        val l = latest ?: return null
        if (!hasLocationPermission(context) || SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos > 600_000_000_000L) return null
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val digits = if (settings.locationPrecision == "precise" && fine) 4 else 2
        return String.format(Locale.US, "Phone location (%s, accuracy about %.0f m): %.${digits}f, %.${digits}f. Use only as contextual information; do not claim a precise place based solely on coordinates.",
            if (digits == 2) "approximate" else "precise", maxOf(l.accuracy, if (digits == 2) 1000f else 0f), l.latitude, l.longitude)
    }
    fun close() { runCatching { manager?.removeUpdates(listener) }; latest = null }
}
