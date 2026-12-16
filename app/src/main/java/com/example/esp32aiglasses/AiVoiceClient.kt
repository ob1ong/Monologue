package com.example.esp32aiglasses

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONObject
import org.json.JSONArray
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.TimeUnit

internal object AiVoiceClient {

    val voices = listOf(
        "marin", "cedar", "alloy", "ash",
        "ballad", "coral", "echo", "sage",
        "shimmer", "verse"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .build()

    suspend fun speak(
        key: String,
        text: String,
        voice: String,
        instructions: String,
        speed: Float
    ): Boolean = withContext(Dispatchers.IO) {

        if (key.isBlank()) return@withContext false

        val chunks = ConcurrentLinkedQueue<ByteArray>()
        val finished = AtomicBoolean(false)
        val failed = AtomicBoolean(false)

        val minimum = AudioTrack.getMinBufferSize(
            24000,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(
                        AudioAttributes.CONTENT_TYPE_SPEECH
                    ).build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(24000)
                    .setChannelMask(
                        AudioFormat.CHANNEL_OUT_MONO
                    )
                    .setEncoding(
                        AudioFormat.ENCODING_PCM_16BIT
                    ).build()
            )
            .setBufferSizeInBytes(maxOf(minimum, 12000))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        val request = Request.Builder()
            .url(
                "wss://api.openai.com/v1/realtime" +
                "?model=gpt-realtime-2.1-mini"
            )
            .header("Authorization", "Bearer $key")
            .build()

        val socket = client.newWebSocket(
            request,
            object : WebSocketListener() {

                override fun onOpen(
                    ws: WebSocket,
                    response: Response
                ) {
                    val audio = JSONObject()
                        .put("format", JSONObject()
                            .put("type", "audio/pcm")
                            .put("rate", 24000))
                        .put("voice", voice)
                        .put("speed",
                            speed.coerceIn(0.5f, 1.5f))

                    val session = JSONObject()
                        .put("type", "realtime")
                        .put("output_modalities",
                            JSONArray().put("audio"))
                        .put("audio", JSONObject()
                            .put("output", audio))

                    ws.send(JSONObject()
                        .put("type", "session.update")
                        .put("session", session)
                        .toString())
                }

                override fun onMessage(
                    ws: WebSocket,
                    message: String
                ) {
                    try {
                        val event = JSONObject(message)

                        when (event.optString("type")) {

                            "session.updated" -> {
                                val item = JSONObject()
                                    .put("type", "message")
                                    .put("role", "user")
                                    .put("content", JSONArray()
                                        .put(JSONObject()
                                            .put("type",
                                                "input_text")
                                            .put("text", text)))

                                val response = JSONObject()
                                    .put("conversation", "none")
                                    .put("output_modalities",
                                        JSONArray().put("audio"))
                                    .put("instructions",
                                        "Read the supplied text aloud " +
                                        "without commentary or changes. " +
                                        instructions.take(1500))
                                    .put("input",
                                        JSONArray().put(item))

                                ws.send(JSONObject()
                                    .put("type", "response.create")
                                    .put("response", response)
                                    .toString())
                            }

                            "response.output_audio.delta" -> {
                                chunks.add(Base64.decode(
                                    event.getString("delta"),
                                    Base64.DEFAULT
                                ))
                            }

                            "response.done" -> {
                                if (event.optJSONObject("response")
                                        ?.optString("status")
                                    != "completed"
                                ) failed.set(true)

                                finished.set(true)
                            }

                            "error" -> failed.set(true)
                        }
                    } catch (_: Exception) {
                        failed.set(true)
                    }
                }

                override fun onFailure(
                    ws: WebSocket,
                    t: Throwable,
                    response: Response?
                ) {
                    failed.set(true)
                }

                override fun onClosed(
                    ws: WebSocket,
                    code: Int,
                    reason: String
                ) {
                    if (!finished.get()) failed.set(true)
                }
            }
        )

        var written = 0L

        try {
            withTimeoutOrNull(90000L) {
                track.play()

                while (isActive && !failed.get()) {
                    val chunk = chunks.poll()

                    if (chunk != null) {
                        var offset = 0

                        while (offset < chunk.size) {
                            ensureActive()

                            val count = track.write(
                                chunk,
                                offset,
                                chunk.size - offset,
                                AudioTrack.WRITE_NON_BLOCKING
                            )

                            if (count < 0) {
                                failed.set(true)
                                break
                            }

                            if (count == 0) delay(10)
                            else {
                                offset += count
                                written += count
                            }
                        }
                    } else if (finished.get()) {
                        break
                    } else {
                        delay(15)
                    }
                }

                if (!failed.get()) {
                    while (
                        track.playbackHeadPosition.toLong()
                        < written / 2
                    ) {
                        delay(20)
                    }
                }

                finished.get() &&
                    !failed.get() &&
                    written > 0
            } ?: false

        } finally {
            socket.cancel()
            runCatching { track.pause() }
            runCatching { track.flush() }
            track.release()
        }
    }
}
