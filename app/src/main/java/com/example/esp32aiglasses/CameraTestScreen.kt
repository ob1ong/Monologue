package com.example.esp32aiglasses

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.ImageFormat
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class CameraTestRequest(
    val config: SessionConfig,
    val name: String,
    val singleOnly: Boolean,
    val usePhone: Boolean,
    val glassesReady: Boolean,
    val autoRepeat: Boolean? = null
)

private fun Context.cameraActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.cameraActivity()
    else -> null
}

private data class PhoneFrame(val bytes: ByteArray, val rotation: Int)

internal fun phoneResolution(name: String): Size = when (name) {
    "VGA" -> Size(640, 480)
    "SVGA" -> Size(800, 600)
    "XGA" -> Size(1024, 768)
    "SXGA" -> Size(1280, 1024)
    "UXGA" -> Size(1600, 1200)
    else -> Size(320, 240)
}

// Capture JPEG in memory. CameraX supplies the sensor-to-upright rotation.
private suspend fun capturePhoneFrame(capture: ImageCapture, context: Context): PhoneFrame =
    suspendCancellableCoroutine { continuation ->
        capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                try {
                    if (!continuation.isActive) return
                    check(image.format == ImageFormat.JPEG) { "Phone camera did not return JPEG" }
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)
                    continuation.resume(PhoneFrame(bytes, image.imageInfo.rotationDegrees))
                } catch (e: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                } finally {
                    image.close()
                }
            }

            override fun onError(exception: ImageCaptureException) {
                if (continuation.isActive) continuation.resumeWithException(exception)
            }
        })
    }

private fun encodePhoneFrame(frame: PhoneFrame, config: SessionConfig): ByteArray {
    val original = BitmapFactory.decodeByteArray(frame.bytes, 0, frame.bytes.size) ?: error("Invalid camera JPEG")
    val matrix = Matrix().apply {
        postRotate((frame.rotation + config.imageRotation).toFloat())
        if (config.imageMirror) postScale(-1f, 1f)
    }
    var transformed: Bitmap? = null
    var resized: Bitmap? = null
    try {
        val upright = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
        transformed = upright
        val target = phoneResolution(config.cameraResolution)
        val maxWidth = if (upright.width >= upright.height) target.width else target.height
        val maxHeight = if (upright.width >= upright.height) target.height else target.width
        val scale = minOf(1f, maxWidth.toFloat() / upright.width, maxHeight.toFloat() / upright.height)
        val outputImage = if (scale < 1f) Bitmap.createScaledBitmap(
            upright, (upright.width * scale).toInt().coerceAtLeast(1),
            (upright.height * scale).toInt().coerceAtLeast(1), true
        ) else upright
        resized = outputImage
        return ByteArrayOutputStream().use { out ->
            check(outputImage.compress(Bitmap.CompressFormat.JPEG, 100 - config.cameraQuality.coerceIn(10, 40), out)) {
                "Could not encode phone camera image"
            }
            out.toByteArray()
        }
    } finally {
        if (resized != null && resized !== transformed && resized !== original) resized.recycle()
        if (transformed != null && transformed !== original) transformed.recycle()
        original.recycle()
    }
}

@Composable
internal fun CameraTestDialog(request: CameraTestRequest, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val owner = remember(context) { context.cameraActivity() }
    val config = request.config
    val scope = rememberCoroutineScope()
    val client = remember { OpenAiClient() }
    val speaker = remember { QueueingTtsHelper(context.applicationContext) }
    val phone = request.usePhone
    var autoStarted by remember { mutableStateOf(false) }
    var permission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var previewError by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf("Ready when you are") }
    var response by remember { mutableStateOf("") }
    var resultSources by remember { mutableStateOf<List<WebSource>>(emptyList()) }
    var currentSpeech by remember { mutableStateOf("") }
    val music = remember(config) { SoundtrackPlayer(context, config.capabilities) }
    val normalSession = request.autoRepeat != null
    val busy = job != null
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission = granted
        if (!granted) message = "Camera permission is needed for phone testing."
    }

    fun stop() {
        job?.cancel()
        client.cancelAll()
        speaker.stopSpeaking()
        music.close()
        if (normalSession) MonologueService.currentTrack.value = ""
        message = "Stopped"
    }

    DisposableEffect(owner) {
        speaker.setOnCurrentSpeechChanged {
            currentSpeech = it
            music.speech(it.isNotBlank())
            if (normalSession) MonologueService.currentSpeech.value = it
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stop()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            job?.cancel()
            client.cancelAll()
            music.close()
            speaker.shutdown()
            if (normalSession) MonologueService.currentSpeech.value = ""
        }
    }

    // Preview and still capture are bound only while the phone session is visible.
    val view = previewView
    DisposableEffect(phone, permission, view, owner) {
        var disposed = false
        var provider: ProcessCameraProvider? = null
        var preview: Preview? = null
        var stillCapture: ImageCapture? = null
        if (phone && permission && view != null && owner != null) {
            previewError = ""
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (!disposed) {
                    try {
                        provider = future.get()
                        val useCase = Preview.Builder().build()
                        preview = useCase
                        useCase.setSurfaceProvider(view.surfaceProvider)
                        val still = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .setTargetResolution(phoneResolution(config.cameraResolution))
                            .setJpegQuality(95)
                            .setOutputFormat(ImageCapture.OUTPUT_FORMAT_JPEG)
                            .build()
                        stillCapture = still
                        provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, useCase, still)
                        imageCapture = still
                    } catch (e: Exception) {
                        previewError = "Could not open rear camera: ${e.message}"
                    }
                }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            disposed = true
            preview?.let { provider?.unbind(it) }
            stillCapture?.let { provider?.unbind(it) }
            if (imageCapture === stillCapture) imageCapture = null
        }
    }

    fun start(repeat: Boolean) {
        if (job != null) return
        if (config.apiKey.isBlank()) {
            message = "Save your OpenAI API key in Settings first."
            return
        }
        if (phone && (!permission || owner == null)) {
            message = "Phone camera permission is required."
            return
        }
        if (!phone && !request.glassesReady) {
            message = "Connect the glasses in Device first."
            return
        }
        if (owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) != true) return
        val usePhone = phone
        val task = scope.launch(start = CoroutineStart.LAZY) {
            response = ""
            resultSources = emptyList()
            if (normalSession) {
                MonologueService.lastResponse.value = ""
                MonologueService.lastSources.value = emptyList()
                MonologueService.currentSpeech.value = ""
            }
            try {
                if (config.capabilities.speechEnabled) {
                    check(speaker.awaitReady()) { "Speech engine is not available" }
                    speaker.configure(config)
                }
                if (!usePhone) {
                    message = "Applying glasses settings..."
                    withContext(Dispatchers.IO) {
                        applyCameraQuality(config.captureUrl, config.cameraResolution,
                            config.cameraQuality, config.batterySaver, config.deviceAddress)
                    }
                }
                runCommentaryLoop(
                    config.copy(captureOnce = !repeat),
                    speaker, client, context, music,
                    captureImage = {
                        if (usePhone) {
                            val still = withTimeoutOrNull(6000L) {
                                while (imageCapture == null) delay(100)
                                imageCapture
                            } ?: error("Phone camera not ready")
                            val frame = withTimeoutOrNull(15000L) {
                                capturePhoneFrame(still, context)
                            } ?: error("Phone image capture timed out")
                            withContext(Dispatchers.Default) { encodePhoneFrame(frame, config) }
                        } else {
                            val raw = withContext(Dispatchers.IO) { fetchImage(config.captureUrl, config.deviceAddress) }
                            withContext(Dispatchers.Default) { transformCameraImage(raw, config.imageRotation, config.imageMirror) }
                        }
                    },
                    onStatus = { message = it },
                    onObservation = { result ->
                        resultSources = result.sources
                        response = listOf(result.text, result.soundtrack).filter { it.isNotBlank() }.joinToString("\n")
                        if (normalSession) {
                            if (result.text.isNotBlank()) { MonologueService.lastResponse.value = result.text; MonologueService.lastSources.value = result.sources }
                            if (result.soundtrack.isNotBlank()) MonologueService.currentTrack.value = result.soundtrack
                            MonologueService.observations.value = (MonologueService.observations.value +
                                ObservationEntry(result.text, !repeat, source = if (usePhone) "Phone" else "Glasses",
                                    sources = result.sources, soundtrack = result.soundtrack, locationUsed = result.locationUsed)).takeLast(50)
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (currentCoroutineContext().isActive) message = "Test failed: ${e.message}"
            } finally {
                speaker.stopSpeaking()
                music.close()
                if (normalSession) MonologueService.currentTrack.value = ""
                job = null
            }
        }
        job = task
        task.start()
    }

    LaunchedEffect(request.autoRepeat, permission, imageCapture, owner) {
        val repeat = request.autoRepeat
        if (repeat != null && phone && permission && imageCapture != null && !autoStarted && owner != null) {
            while (!owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) delay(100)
            autoStarted = true
            start(repeat)
        }
    }

    Dialog(onDismissRequest = { stop(); onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (request.autoRepeat != null) "Phone Monologue" else "Test experience",
                        style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = { stop(); onDismiss() }) { Text("Close") }
                }
                Text(request.name, style = MaterialTheme.typography.titleMedium)
                Text(if (normalSession) "Uses your OpenAI key. Observations appear in History."
                    else "Uses your OpenAI key. Draft test results are not saved or activated.",
                    style = MaterialTheme.typography.bodySmall)
                Text(if (phone) "Source: phone rear camera" else "Source: AI glasses")
                if (!phone && !request.glassesReady) {
                    Text("Glasses offline. Connect them in Device or enable phone camera test mode in Settings.",
                        color = MaterialTheme.colorScheme.error)
                }
                if (phone) {
                    if (!permission) {
                        Button(onClick = { requestPermission.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.fillMaxWidth()) { Text("Allow phone camera") }
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    scaleType = PreviewView.ScaleType.FIT_CENTER
                                    previewView = this
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(260.dp),
                            update = { it.keepScreenOn = busy }
                        )
                        if (previewError.isNotBlank()) Text(previewError, color = MaterialTheme.colorScheme.error)
                    }
                    Text("Rear camera · screen must remain open. No microphone or image storage.",
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("One image will be captured from the connected glasses.")
                }
                if (config.apiKey.isBlank()) Text("Save your API key in Settings first.", color = MaterialTheme.colorScheme.error)
                val canCapture = !busy && config.apiKey.isNotBlank() &&
                    (if (phone) permission && owner != null && imageCapture != null && previewError.isBlank() else request.glassesReady)
                Button(onClick = { start(false) }, enabled = canCapture, modifier = Modifier.fillMaxWidth()) {
                    Text("Capture once & speak")
                }
                if (!request.singleOnly) {
                    Button(onClick = { start(true) }, enabled = canCapture, modifier = Modifier.fillMaxWidth()) {
                        Text("Start phone Monologue")
                    }
                    Text("Capture delay: ${config.captureInterval}s · responses ahead: ${config.maxAhead} · ${config.cameraResolution}",
                        style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = { stop() }, enabled = busy || currentSpeech.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(if (request.autoRepeat != null) "Stop Monologue" else "Stop test") }
                Text(message, color = MaterialTheme.colorScheme.primary)
                Text(if (currentSpeech.isBlank()) "Currently speaking: nothing yet" else "Currently speaking: $currentSpeech",
                    style = MaterialTheme.typography.bodyMedium)
                if (response.isNotBlank()) Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Last response", style = MaterialTheme.typography.titleSmall)
                        Text(response)
                        resultSources.forEach { source ->
                            TextButton(onClick = { runCatching {
                                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(source.url)))
                            } }) { Text("Source: ${source.title}") }
                        }
                    }
                }
                if (response.isNotBlank() && !busy) {
                    TextButton(onClick = {
                        scope.launch {
                            if (speaker.awaitReady()) {
                                speaker.configure(config)
                                speaker.stopSpeaking()
                                speaker.speakQueued(response)
                            }
                        }
                    }) { Text("Replay last response") }
                }
            }
        }
    }
}
