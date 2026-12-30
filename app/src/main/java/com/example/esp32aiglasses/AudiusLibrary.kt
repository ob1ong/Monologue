package com.example.esp32aiglasses

import android.content.Context
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** Only metadata is stored. The user must verify ownership or public-domain/CC0
 * status for both the composition and the exact recording before adding it. */
internal class AudiusLibrary(context: Context) {
    private val prefs = context.getSharedPreferences("monologue_audius_library", Context.MODE_PRIVATE)

    val apiKey: String get() = prefs.getString("public_api_key", "").orEmpty()
    fun saveApiKey(value: String) {
        val key = value.trim()
        require(key.isEmpty() || validKey(key)) { "Enter only your public Audius API key." }
        if (key != apiKey) prefs.edit().putString("public_api_key", key)
            .remove("blocked_until").remove("block_reason").apply()
    }

    fun blockReason(): String? {
        if (apiKey.isBlank()) return "Add your Audius API key in Settings."
        if (System.currentTimeMillis() < prefs.getLong("blocked_until", 0L))
            return prefs.getString("block_reason", "Audius requests temporarily paused.")
        return null
    }

    internal class RequestPaused(message: String) : Exception(message)

    data class TrackInfo(val id: String, val title: String, val artist: String,
        val genre: String, val cid: String, val license: String, val link: String)

    fun tracks(): List<LocalTrack> = records().map { j ->
        LocalTrack("audius:" + j.getString("id"), j.getString("title"),
            j.optBoolean("instrumental"), j.optString("artist"), j.optString("rights"),
            j.optString("genre"))
    }

    private fun records(): List<JSONObject> = runCatching {
        val array = JSONArray(prefs.getString("tracks", "[]") ?: "[]")
        List(array.length()) { array.getJSONObject(it) }.filter {
            validId(it.optString("id")) && it.optString("cid").isNotBlank() &&
                it.optString("rights").isNotBlank() && it.optString("title").isNotBlank()
        }
    }.getOrDefault(emptyList())

    // Network calls must run on Dispatchers.IO. No audio requests are made here.
    fun lookup(input: String): TrackInfo {
        val value = input.trim()
        val id = if (validId(value)) value else {
            val url = value.toHttpUrl()
            require(url.scheme == "https" && url.host == "audius.co" &&
                url.pathSegments.size == 2 && url.pathSegments.all { it.isNotBlank() }) {
                "Enter an Audius track ID or an audius.co track link."
            }
            val resolve = BASE.toHttpUrl().newBuilder().addPathSegment("resolve")
                .addQueryParameter("url", url.newBuilder().query(null).fragment(null).build().toString()).build()
            // The resolve endpoint can return metadata or redirect to a track resource.
            request(resolve.toString()).use { response ->
                if (response.code in 300..399) {
                    val path = response.header("Location")?.let { resolve.resolve(it) }?.pathSegments
                    require(path != null && path.size == 3 && path[0] == "v1" && path[1] == "tracks")
                    path[2]
                } else {
                    require(response.isSuccessful) { "Audius track lookup failed." }
                    JSONObject(response.body?.string() ?: error("Empty Audius response.")).getJSONObject("data").getString("id")
                }
            }
        }
        require(validId(id)) { "Invalid track ID." }
        val j = metadata("$BASE/tracks/$id")
        require(j.optString("id") == id && j.optBoolean("is_streamable", false) &&
            !j.optBoolean("is_stream_gated", false) && !j.optBoolean("is_unlisted", false)) {
            "Track is not publicly streamable."
        }
        val cid = j.optString("track_cid").takeUnless { it.isBlank() || it == "null" }
            ?: error("Track recording cannot be verified.")
        val title = j.getString("title").take(180)
        val artist = j.getJSONObject("user").getString("name").take(180)
        val permalink = j.optString("permalink")
        return TrackInfo(id, title, artist, listOf(j.optString("genre"), j.optString("mood"))
            .filter { it.isNotBlank() && it != "null" }.joinToString(" · ").take(180),
            cid, j.optString("license").take(120), if (permalink.startsWith("/")) "https://audius.co$permalink" else "")
    }

    fun add(track: TrackInfo, instrumental: Boolean, rights: String) {
        require(validId(track.id) && track.cid.isNotBlank() && rights in setOf("Own recording and composition", "Verified public domain / CC0"))
        val entries = records().filterNot { it.optString("id") == track.id }.toMutableList()
        require(entries.size < 200) { "Library is full." }
        entries.add(JSONObject().put("id", track.id).put("title", track.title)
            .put("artist", track.artist).put("genre", track.genre).put("cid", track.cid)
            .put("license", track.license).put("link", track.link)
            .put("instrumental", instrumental).put("rights", rights))
        write(entries)
    }

    fun remove(uri: String) = write(records().filterNot { "audius:" + it.optString("id") == uri })

    // Recheck the approved recording and then resolve a stream URL without downloading audio.
    // The public key is sent only to Audius's API, not as a header to the content host.
    fun approvedStream(track: LocalTrack): String? {
        val saved = records().firstOrNull { "audius:" + it.optString("id") == track.uri } ?: return null
        val current = lookup(saved.getString("id"))
        if (current.cid != saved.getString("cid") || current.license != saved.optString("license") ||
            current.artist != saved.optString("artist") || current.title != saved.optString("title")) return null
        val url = streamUrl(current.id).toHttpUrl().newBuilder()
            .addQueryParameter("api_key", apiKey).addQueryParameter("no_redirect", "true").build()
        request(url.toString()).use { r ->
            val location = if (r.code in 300..399) r.header("Location")?.let { url.resolve(it)?.toString() }
            else {
                require(r.isSuccessful && r.header("Content-Type").orEmpty().contains("json", ignoreCase = true)) {
                    "Audius did not return a stream reference."
                }
                val json = JSONObject(r.body?.string() ?: error("Empty Audius response."))
                val data = json.opt("data")
                when (data) {
                    is String -> data
                    is JSONObject -> data.optString("url").ifBlank { data.optString("stream_url") }
                    else -> json.optString("url").ifBlank { json.optString("stream_url") }
                }
            }
            val stream = location?.toHttpUrl() ?: error("No stream URL.")
            require(stream.scheme == "https" && stream.username.isEmpty() && stream.password.isEmpty()) {
                "Invalid stream URL."
            }
            return stream.toString()
        }
    }

    private fun request(url: String): okhttp3.Response {
        blockReason()?.let { throw RequestPaused(it) }
        val parsed = url.toHttpUrl()
        require(parsed.scheme == "https" && parsed.host == "api.audius.co")
        val key = apiKey
        val r = client.newCall(Request.Builder().url(parsed).header("Accept", "application/json")
            .header("x-api-key", key).build()).execute()
        if (r.code == 429 || r.code == 401 || r.code == 402) {
            val now = System.currentTimeMillis()
            val until = if (r.code == 429 || r.code == 402) retryUntil(r.header("Retry-After"), now)
                else now + TimeUnit.HOURS.toMillis(24)
            val message = if (r.code == 401) "Audius key rejected. Check your API key in Settings."
                else "Audius usage limit reached. Requests paused until retry is permitted."
            r.close()
            if (apiKey == key) prefs.edit().putLong("blocked_until", until).putString("block_reason", message).apply()
            throw RequestPaused(message)
        }
        return r
    }

    private fun metadata(url: String): JSONObject = request(url).use { r ->
        require(r.isSuccessful) { "Audius request failed (${r.code})." }
        JSONObject(r.body?.string() ?: error("Empty Audius response.")).getJSONObject("data")
    }

    private fun write(entries: List<JSONObject>) {
        prefs.edit().putString("tracks", JSONArray().apply { entries.forEach { put(it) } }.toString()).apply()
    }

    companion object {
        private const val BASE = "https://api.audius.co/v1"
        private val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS).callTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build()

        fun validId(id: String): Boolean = id.matches(Regex("[A-Za-z0-9]{1,32}"))

        fun streamUrl(id: String): String {
            require(validId(id))
            return "$BASE/tracks/$id/stream"
        }

        fun validKey(key: String) = key.matches(Regex("[A-Za-z0-9_-]{8,128}"))

        // Honor Retry-After (seconds or HTTP date); conservatively pause six hours if absent.
        fun retryUntil(value: String?, now: Long): Long {
            val seconds = value?.trim()?.toLongOrNull()?.takeIf { it >= 0L }
            val date = runCatching { ZonedDateTime.parse(value.orEmpty(), DateTimeFormatter.RFC_1123_DATE_TIME)
                .toInstant().toEpochMilli() }.getOrNull()
            val target = when {
                seconds != null -> now + TimeUnit.SECONDS.toMillis(seconds.coerceAtMost(2_592_000L))
                date != null -> date
                else -> now + TimeUnit.HOURS.toMillis(6)
            }
            return maxOf(now + 120_000L, target)
        }
    }
}
