package com.example.esp32aiglasses

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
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

private fun encodePreview(bitmap: Bitmap): ByteArray {
    val longest = maxOf(bitmap.width, bitmap.height)
    val ratio = (1280f / longest).coerceAtMost(1f)
    val scaled = if (ratio < 1f) Bitmap.createScaledBitmap(
        bitmap, (bitmap.width * ratio).toInt().coerceAtLeast(1),
        (bitmap.height * ratio).toInt().coerceAtLeast(1), true
    ) else bitmap
    return try {
        ByteArrayOutputStream().use { out ->
            check(scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)) { "Could not encode camera frame" }
            out.toByteArray()
        }
    } finally {
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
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
    var previewError by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf("Ready when you are") }
    var response by remember { mutableStateOf("") }
    val busy = job != null
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission = granted
        if (!granted) message = "Camera permission is needed for phone testing."
    }

    fun stop() {
        job?.cancel()
        client.cancelAll()
        speaker.stopSpeaking()
        message = "Stopped"
    }

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stop()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            job?.cancel()
            client.cancelAll()
            speaker.shutdown()
        }
    }

    // Bind only the preview use case while the phone test is visible.
    val view = previewView
    DisposableEffect(phone, permission, view, owner) {
        var disposed = false
        var provider: ProcessCameraProvider? = null
        var preview: Preview? = null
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
                        provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, useCase)
                    } catch (e: Exception) {
                        previewError = "Could not open rear camera: ${e.message}"
                    }
                }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            disposed = true
            preview?.let { provider?.unbind(it) }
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
            val history = ArrayDeque<String>()
            var previous: IntArray? = null
            var lastAnalysisAt = SystemClock.elapsedRealtime()
            response = ""
            try {
                check(speaker.awaitReady()) { "Speech engine is not available" }
                speaker.configure(config.speechSpeed, config.speechPitch, config.voiceName)
                if (!usePhone) {
                    message = "Applying glasses settings..."
                    withContext(Dispatchers.IO) {
                        applyCameraQuality(config.captureUrl, config.cameraResolution,
                            config.cameraQuality, config.batterySaver, config.deviceAddress)
                    }
                }
                do {
                    currentCoroutineContext().ensureActive()
                    message = "Capturing image..."
                    val image = if (usePhone) {
                        val frame = withTimeoutOrNull(6000L) {
                            var bitmap: Bitmap? = null
                            while (bitmap == null) {
                                currentCoroutineContext().ensureActive()
                                val current = previewView
                                if (current?.previewStreamState?.value == PreviewView.StreamState.STREAMING) {
                                    bitmap = current.bitmap
                                }
                                if (bitmap == null) delay(100)
                            }
                            bitmap
                        } ?: error("Camera preview not ready. Allow permission and try again.")
                        withContext(Dispatchers.Default) { encodePreview(frame) }
                    } else {
                        val raw = withContext(Dispatchers.IO) { fetchImage(config.captureUrl, config.deviceAddress) }
                        withContext(Dispatchers.Default) { transformCameraImage(raw, config.imageRotation, config.imageMirror) }
                    }
                    val signature = if (repeat && (config.onlyChanged || config.discardOutdated)) {
                        withContext(Dispatchers.Default) { sceneSignature(image) }
                    } else null
                    if (signature != null) {
                        val prior = previous
                        val changed = sceneHasChanged(prior, signature, config.sceneThreshold)
                        val elapsed = SystemClock.elapsedRealtime() - lastAnalysisAt
                        if (!shouldAnalyzeScene(config.onlyChanged, changed, elapsed, config.maxSceneSilenceSeconds)) {
                            message = "Scene unchanged — waiting for change or refresh"
                            delay(config.captureInterval.coerceAtLeast(1) * 1000L)
                            continue
                        }
                        if (prior != null && changed && config.discardOutdated) history.clear()
                    }
                    message = "Analysing image..."
                    val prompt = buildAnalysisPrompt(config.prompt, config.responseWords, history.toList())
                    val text = withContext(Dispatchers.IO) {
                        client.analyzeImage(config.apiKey, prompt, image, config.responseWords)
                    }
                    currentCoroutineContext().ensureActive()
                    lastAnalysisAt = SystemClock.elapsedRealtime()
                    previous = signature
                    response = text
                    if (config.memoryCount > 0) {
                        history.addLast(text)
                        while (history.size > config.memoryCount) history.removeFirst()
                    }
                    message = "Speaking..."
                    speaker.speakQueued(text)
                    check(speaker.awaitSpeechFinished()) { "Speech timed out" }
                    if (repeat) {
                        message = "Waiting for next capture..."
                        delay(config.captureInterval * 1000L)
                    }
                } while (repeat)
                message = "Capture complete"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (currentCoroutineContext().isActive) message = "Test failed: ${e.message}"
            } finally {
                speaker.stopSpeaking()
                job = null
            }
        }
        job = task
        task.start()
    }

    LaunchedEffect(request.autoRepeat, permission, previewView, owner) {
        val repeat = request.autoRepeat
        if (repeat != null && phone && permission && previewView != null && !autoStarted && owner != null) {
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
                Text("Uses your OpenAI key. Test results are not saved or activated.",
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
                            modifier = Modifier.fillMaxWidth().height(260.dp)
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
                    (if (phone) permission && owner != null && previewError.isBlank() else request.glassesReady)
                Button(onClick = { start(false) }, enabled = canCapture, modifier = Modifier.fillMaxWidth()) {
                    Text("Capture once & speak")
                }
                if (!request.singleOnly) {
                    Button(onClick = { start(true) }, enabled = canCapture, modifier = Modifier.fillMaxWidth()) {
                        Text("Start phone Monologue")
                    }
                    Text("Repeats after each spoken response using the active experience's delay. Phone testing does not pre-buffer responses.",
                        style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = { stop() }, enabled = busy, modifier = Modifier.fillMaxWidth()) { Text(if (request.autoRepeat != null) "Stop Monologue" else "Stop test") }
                Text(message, color = MaterialTheme.colorScheme.primary)
                if (response.isNotBlank()) Card(Modifier.fillMaxWidth()) {
                    Text(response, Modifier.padding(16.dp))
                }
            }
        }
    }
}
