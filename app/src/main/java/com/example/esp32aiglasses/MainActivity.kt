package com.example.esp32aiglasses

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale
import kotlin.math.roundToInt

private val AppDarkColors = darkColorScheme(
    background = Color(0xFF0B1220),
    surface = Color(0xFF172844),
    primary = Color(0xFF60A5FA),
    onPrimary = Color.Black,
    secondary = Color.White,
    onSecondary = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFBBC5D5),
    outlineVariant = Color(0xFF394250)
)


enum class AppAppearance(
    val label: String,
    val background: Color,
    val surface: Color,
    val accent: Color
) {
    BLUE("Monologue Blue",
        Color(0xFF0B1220), Color(0xFF172844), Color(0xFF60A5FA)),
    MONOCHROME("Monochrome",
        Color(0xFF111111), Color(0xFF262626), Color(0xFFD4D4D4)),
    AMOLED("AMOLED Black",
        Color(0xFF000000), Color(0xFF151515), Color(0xFFE5E5E5)),
    SAGE("Sage Green",
        Color(0xFF141C18), Color(0xFF283930), Color(0xFF8CAA93)),
    PURPLE("Midnight Purple",
        Color(0xFF15101F), Color(0xFF2B203B), Color(0xFFB39ADC)),
    CRIMSON("Crimson",
        Color(0xFF1B1114), Color(0xFF382126), Color(0xFFF08A98)),
    LIGHT("Light",
        Color(0xFFF5F5F5), Color(0xFFFFFFFF), Color(0xFF343434))
}

private fun appearanceColors(theme: AppAppearance): ColorScheme {
    if (theme == AppAppearance.BLUE) return AppDarkColors

    return if (theme == AppAppearance.LIGHT) {
        lightColorScheme(
            background = theme.background,
            surface = theme.surface,
            primary = theme.accent,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE0E0E0),
            onPrimaryContainer = Color(0xFF202020),
            secondary = Color(0xFF555555),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE5E5E5),
            onSecondaryContainer = Color(0xFF202020),
            tertiary = Color(0xFF555555),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE5E5E5),
            onTertiaryContainer = Color(0xFF202020),
            onBackground = Color(0xFF171717),
            onSurface = Color(0xFF171717),
            surfaceVariant = Color(0xFFEBEBEB),
            onSurfaceVariant = Color(0xFF555555),
            outline = Color(0xFF767676),
            outlineVariant = Color(0xFFD1D1D1),
            surfaceTint = theme.accent
        )
    } else {
        darkColorScheme(
            background = theme.background,
            surface = theme.surface,
            primary = theme.accent,
            onPrimary = Color.Black,
            primaryContainer = theme.surface,
            onPrimaryContainer = theme.accent,
            secondary = theme.accent,
            onSecondary = Color.Black,
            secondaryContainer = theme.surface,
            onSecondaryContainer = Color.White,
            tertiary = theme.accent,
            onTertiary = Color.Black,
            tertiaryContainer = theme.surface,
            onTertiaryContainer = Color.White,
            onBackground = Color.White,
            onSurface = Color.White,
            surfaceVariant = theme.surface,
            onSurfaceVariant = Color(0xFFBBBBBB),
            outline = Color(0xFF777777),
            outlineVariant = Color(0xFF444444),
            surfaceTint = theme.accent
        )
    }
}

@Composable
private fun AppearanceSwatches(theme: AppAppearance) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(theme.background, theme.surface, theme.accent).forEach { color ->
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(color, RoundedCornerShape(5.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(5.dp)
                    )
            )
        }
    }
}

@Composable
private fun AppearanceSetting(
    appearance: AppAppearance,
    onChange: (AppAppearance) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Text(
        "Appearance",
        style = MaterialTheme.typography.titleMedium
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    appearance.label,
                    modifier = Modifier.weight(1f)
                )
                AppearanceSwatches(appearance)
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            AppAppearance.values().forEach { theme ->
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(12.dp)
                        ) {
                            AppearanceSwatches(theme)
                            Text(
                                if (theme == appearance)
                                    theme.label + " (selected)"
                                else theme.label
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onChange(theme)
                    }
                )
            }
        }
    }
}

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNeededPermissions()

        setContent {
            val appearancePrefs = remember {
                getSharedPreferences(
                    "monologue_appearance", Context.MODE_PRIVATE
                )
            }

            var appearance by remember {
                mutableStateOf(
                    AppAppearance.values().firstOrNull {
                        it.name == appearancePrefs.getString("theme", "BLUE")
                    } ?: AppAppearance.BLUE
                )
            }

            val colors = remember(appearance) {
                appearanceColors(appearance)
            }

            androidx.compose.runtime.SideEffect {
                window.statusBarColor = appearance.background.toArgb()
                window.navigationBarColor = appearance.surface.toArgb()
                androidx.core.view.WindowCompat
                    .getInsetsController(window, window.decorView)
                    .apply {
                        isAppearanceLightStatusBars =
                            appearance == AppAppearance.LIGHT
                        isAppearanceLightNavigationBars =
                            appearance == AppAppearance.LIGHT
                    }
            }

            MaterialTheme(colorScheme = colors) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppScreen(
                        appearance = appearance,
                        onAppearanceChange = {
                            appearance = it
                            appearancePrefs.edit()
                                .putString("theme", it.name)
                                .apply()
                        }
                    )
                }
            }
        }
    }

    @Suppress("InlinedApi")
    private fun requestNeededPermissions() {
        val perms = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = perms.filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}

private enum class MonologuePage(val title: String, val tab: String) {
    HOME("monologue.", "Home"),
    VIBE("Vibe Code", "Vibe Code"),
    HISTORY("Observation history", "History"),
    DEVICE("Device setup", "Device"),
    SETTINGS("Settings", "Settings"),
    HELP("Help", "Help")
}

@Composable
fun AppScreen(
    appearance: AppAppearance = AppAppearance.BLUE,
    onAppearanceChange: (AppAppearance) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val bleManager = remember { MonologueService.ble(context.applicationContext) }
    val voicePreview = remember { QueueingTtsHelper(context.applicationContext) }
    val homeScrollState = rememberScrollState()
    val settingsScrollState = rememberScrollState()
    val deviceScrollState = rememberScrollState()
    val vibeScrollState = rememberScrollState()
    val historyScrollState = rememberScrollState()
    val helpScrollState = rememberScrollState()
    var pageName by rememberSaveable { mutableStateOf(MonologuePage.HOME.name) }
    var previousPageName by rememberSaveable { mutableStateOf(MonologuePage.HOME.name) }
    val page = MonologuePage.valueOf(pageName)
    val showSettings = page == MonologuePage.SETTINGS
    val showVibe = page == MonologuePage.VIBE
    val showDevice = page == MonologuePage.DEVICE

    val keyStore = remember { SecureKeyStore(context) }
    val vibeStore = remember { VibeStore(context) }
    var apiKey by remember { mutableStateOf(keyStore.load()) }
    var showAiSupport by rememberSaveable { mutableStateOf(false) }
    var supportMessages by remember { mutableStateOf<List<SupportMessage>>(emptyList()) }
    var keyStatus by remember { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }
    var activeVibe by remember { mutableStateOf(vibeStore.active()) }
    var modeMenuOpen by remember { mutableStateOf(false) }
    var cameraTest by remember { mutableStateOf<CameraTestRequest?>(null) }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPassword by remember { mutableStateOf("") }
    var captureUrl by MonologueService.captureUrl
    val devicePrefs = remember { context.getSharedPreferences("monologue_device", Context.MODE_PRIVATE) }
    var selectedAddress by remember { mutableStateOf(devicePrefs.getString("address", "").orEmpty()) }
    var selectedName by remember { mutableStateOf(devicePrefs.getString("name", "").orEmpty()) }
    var renameText by remember { mutableStateOf("") }
    var renameDialog by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<BleManager.Glasses>?>(null) }
    var idleMinutes by remember { mutableStateOf(devicePrefs.getInt("idle", 15)) }
    var autoReconnect by remember { mutableStateOf(true) }
    var idleMenu by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("monologue_settings", Context.MODE_PRIVATE) }
    var capabilities by remember { mutableStateOf(CapabilitySettings.load(prefs)) }
    val effectiveCapabilities = capabilities.withOverrides(activeVibe?.overrides)
    var vibeImportText by remember { mutableStateOf("") }
    var vibeImportOpen by remember { mutableStateOf(false) }
    var vibeImportRevision by remember { mutableStateOf(0) }
    var vibeTransferMessage by remember { mutableStateOf("") }

    // Home, Settings and the active experience share one effective configuration.
    // Updating a field in normal Settings also updates existing overrides of that field.
    fun updateCapabilities(next: CapabilitySettings) {
        val prior = effectiveCapabilities.json()
        val updated = next.json()
        val globals = capabilities.json()
        val changedKeys = updated.keys().asSequence().filter { prior.opt(it) != updated.opt(it) }.toList()
        changedKeys.forEach { globals.put(it, updated.get(it)) }
        capabilities = CapabilitySettings.fromJson(globals)
        capabilities.save(prefs)
        vibeStore.activeModes().forEach { mode ->
            val overrides = mode.overrides.json()
            val keys = changedKeys.filter { overrides.has(it) }
            if (keys.isNotEmpty()) {
                keys.forEach { overrides.put(it, updated.get(it)) }
                vibeStore.save(mode.copy(overrides = VibeOverrides.parse(overrides)))
            }
        }
        activeVibe = vibeStore.active()
    }

    var phoneCameraMode by remember { mutableStateOf(prefs.getBoolean("phone_camera_test_mode", false)) }
    var prompt by remember { mutableStateOf(prefs.getString("prompt", "").orEmpty()) }
    var promptExperienceId by remember {
        mutableStateOf(prefs.getString("prompt_experience_id", "").orEmpty())
    }

    fun clearExperiencePrompt() {
        prompt = ""
        promptExperienceId = ""
        prefs.edit()
            .remove("prompt")
            .remove("prompt_experience_id")
            .apply()
    }

    fun applyExperiencePrompt(mode: VibeExperience) {
        prompt = mode.prompt
        promptExperienceId = mode.id
        prefs.edit()
            .putString("prompt", prompt)
            .putString("prompt_experience_id", promptExperienceId)
            .apply()
    }
    var captureInterval by remember { mutableStateOf(prefs.getInt("interval", MonologueDefaults.CAPTURE_INTERVAL).coerceIn(0, 60)) }
    var responseWords by remember { mutableStateOf(prefs.getInt("words", MonologueDefaults.RESPONSE_WORDS).coerceIn(10, 100)) }
    var maxAhead by remember { mutableStateOf(prefs.getInt("ahead", MonologueDefaults.MAX_AHEAD).coerceIn(0, 5)) }
    var speechSpeed by remember { mutableStateOf(prefs.getFloat("speed", 1f).coerceIn(0.5f, 2f)) }
    var speechPitch by remember { mutableStateOf(prefs.getFloat("pitch", 1f).coerceIn(0.5f, 2f)) }
    var memoryCount by remember { mutableStateOf(prefs.getInt("memory", MonologueDefaults.MEMORY_COUNT).coerceIn(0, 10)) }
    var onlyChanged by remember { mutableStateOf(prefs.getBoolean("only_changed", MonologueDefaults.ONLY_CHANGED)) }
    var sceneThreshold by remember { mutableStateOf(prefs.getInt("scene_threshold", MonologueDefaults.SCENE_THRESHOLD).coerceIn(5, 30)) }
    var maxSceneSilence by remember { mutableStateOf(prefs.getInt("max_scene_silence", MonologueDefaults.MAX_SCENE_SILENCE_SECONDS).coerceIn(10, 120)) }
    var voiceName by remember { mutableStateOf(prefs.getString("voice", "").orEmpty()) }
    var voices by remember { mutableStateOf(emptyList<String>()) }
    var voiceMenuOpen by remember { mutableStateOf(false) }

    var aiVoice by remember {
        mutableStateOf(prefs.getBoolean("ai_voice_enabled", false))
    }
    var aiVoiceName by remember {
        mutableStateOf(prefs.getString("ai_voice_name", "marin") ?: "marin")
    }
    var aiVoiceStyle by remember {
        mutableStateOf(prefs.getString(
            "ai_voice_style", "Speak calmly and naturally."
        ).orEmpty())
    }
    var aiFallback by remember {
        mutableStateOf(prefs.getBoolean("ai_voice_fallback", true))
    }
    var aiMenu by remember { mutableStateOf(false) }

    var rotationMenuOpen by remember { mutableStateOf(false) }
    var imageRotation by remember { mutableStateOf(prefs.getInt("image_rotation", 90)) }
    var phoneRotation by remember { mutableStateOf(prefs.getInt("phone_image_rotation", 0)) }
    var phoneMirror by remember { mutableStateOf(prefs.getBoolean("phone_image_mirror", false)) }
    val cameraResolutions = listOf("QVGA", "VGA", "SVGA", "XGA", "SXGA", "UXGA")
    val cameraDimensions = listOf("320 × 240", "640 × 480", "800 × 600", "1024 × 768", "1280 × 1024", "1600 × 1200")
    var cameraResolution by remember { mutableStateOf(prefs.getString("camera_resolution", MonologueDefaults.CAMERA_RESOLUTION)?.takeIf { it in cameraResolutions } ?: MonologueDefaults.CAMERA_RESOLUTION) }
    var cameraQuality by remember { mutableStateOf(prefs.getInt("camera_quality", MonologueDefaults.CAMERA_QUALITY).coerceIn(10, 40)) }
    var batterySaver by remember { mutableStateOf(prefs.getBoolean("battery_saver", false)) }
    var batteryCapacity by remember { mutableStateOf(prefs.getInt("battery_capacity", 3000).coerceIn(500, 10000)) }
    var cameraMenuOpen by remember { mutableStateOf(false) }
    var imageMirror by remember { mutableStateOf(prefs.getBoolean("image_mirror", true)) }
    var status by remember { mutableStateOf("Not connected") }
    var connectionBusy by remember { mutableStateOf(false) }
    var connectionJob by remember { mutableStateOf<Job?>(null) }
    var cancellingConnection by remember { mutableStateOf(false) }
    val bleConnected by bleManager.connected.collectAsState()
    val running by MonologueService.running
    val lastResponse by MonologueService.lastResponse
    val currentSpokenText by MonologueService.currentSpeech

    suspend fun findCamera(command: String): String {
        bleManager.clearStatusMessages()
        bleManager.sendCommand(command)
        repeat(30) {
            val reply = withTimeoutOrNull(1000L) { bleManager.waitForStatusMessage() }
                ?: bleManager.readStatusValue()
            if (reply.startsWith("WIFI_CONNECTED:") || reply.startsWith("WIFI_IP:")) {
                val url = if (reply.startsWith("WIFI_IP:")) "http://${reply.substringAfter(':').trim()}/capture"
                    else reply.substringAfter(':').trim()
                withContext(Dispatchers.IO) { verifyGlasses(url, selectedAddress) }
                return url
            }
            if (reply in listOf("WIFI_FAILED", "WIFI_NOT_SET", "WIFI_SAVED_NOT_CONNECTED")) {
                return ""
            }
        }
        return ""
    }

    suspend fun connectSelected() {
        captureUrl = ""
        bleManager.connectGlasses(selectedAddress)
        bleManager.clearStatusMessages()
        bleManager.sendCommand("IDLE:$idleMinutes")
        withTimeoutOrNull(3000) {
            while (bleManager.waitForStatusMessage() !in listOf("IDLE_OK", "IDLE_FAILED")) {}
        }
        captureUrl = findCamera("WIFI_STATUS")
        status = if (captureUrl.isNotBlank()) "Connected to $selectedName" else "Connected. Set up Wi-Fi."
    }

    LaunchedEffect(bleConnected) {
        if (!bleConnected && !running) captureUrl = ""
    }

    LaunchedEffect(selectedAddress, autoReconnect, phoneCameraMode) {
        if (phoneCameraMode || selectedAddress.isBlank() || !autoReconnect) return@LaunchedEffect
        while (true) {
            delay(3000)
            if (!running && !connectionBusy && !bleConnected && devices == null) {
                connectionBusy = true
                try {
                    val found = bleManager.scanGlasses(3500).firstOrNull { it.address == selectedAddress }
                    if (found != null) {
                        connectSelected()
                    } else {
                        status = "Glasses offline. Press BOOT or RESET to switch on."
                    }
                } catch (e: Exception) {
                    if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                    runCatching { bleManager.disconnect() }
                    status = "Glasses offline. Press BOOT or RESET to switch on."
                } finally { connectionBusy = false }
            }
        }
    }

    fun cancelConnection() {
        if (cancellingConnection) return

        val pending = connectionJob
        autoReconnect = false
        cancellingConnection = true
        status = "Cancelling connection..."

        scope.launch {
            try {
                pending?.cancel()
                pending?.join()
                runCatching { bleManager.disconnect() }
                captureUrl = ""
            } finally {
                connectionJob = null
                connectionBusy = false
                cancellingConnection = false
                status = "Connection cancelled"
            }
        }
    }

    fun sessionConfig(mode: VibeExperience?, captureOnce: Boolean): SessionConfig =
        SessionConfig(
            apiKey.trim(), captureUrl,
            when {
                mode == null -> prompt
                promptExperienceId == mode.id ->
                    mode.copy(prompt = prompt).instructions()
                promptExperienceId.isNotBlank() ->
                    mode.instructions()
                else -> listOfNotNull(
                    mode.instructions(),
                    prompt.takeIf { it.isNotBlank() }
                ).joinToString("\n\n")
            },
            mode?.interval ?: captureInterval, mode?.words ?: responseWords,
            mode?.overrides?.maxAhead ?: maxAhead,
            mode?.overrides?.speechSpeed ?: speechSpeed,
            mode?.overrides?.speechPitch ?: speechPitch,
            mode?.overrides?.memoryCount ?: memoryCount,
            mode?.onlyChanged ?: onlyChanged,
            mode?.overrides?.voiceName ?: voiceName,
            if (phoneCameraMode) phoneRotation else imageRotation,
            if (phoneCameraMode) phoneMirror else imageMirror,
            mode?.overrides?.cameraResolution ?: cameraResolution,
            mode?.overrides?.cameraQuality ?: cameraQuality,
            captureOnce,
            mode?.overrides?.batterySaver ?: batterySaver,
            selectedAddress,
            sceneThreshold = mode?.overrides?.sceneThreshold ?: sceneThreshold,
            maxSceneSilenceSeconds = mode?.overrides?.maxSceneSilence ?: maxSceneSilence,
            aiVoiceOptions = SessionVoiceOptions(
                enabled = mode?.overrides?.aiVoice ?: aiVoice,
                name = mode?.overrides?.aiVoiceName ?: aiVoiceName,
                style = mode?.overrides?.aiVoiceStyle ?: aiVoiceStyle,
                fallback = mode?.overrides?.aiFallback ?: aiFallback
            ),
            capabilities = capabilities.withOverrides(mode?.overrides)
        )

    fun openTest(mode: VibeExperience?, singleOnly: Boolean, autoRepeat: Boolean? = null) {
        if (running) return
        voicePreview.stopSpeaking()
        cameraTest = CameraTestRequest(
            sessionConfig(mode, singleOnly), mode?.name ?: "Standard",
            singleOnly, phoneCameraMode, bleConnected && captureUrl.isNotBlank() &&
                selectedAddress.isNotBlank() && !connectionBusy, autoRepeat
        )
    }

    fun navigate(target: MonologuePage) {
        if (target == page) return
        if (target == MonologuePage.HELP) previousPageName = page.name
        renameDialog = false
        idleMenu = false
        voiceMenuOpen = false
        rotationMenuOpen = false
        cameraMenuOpen = false
        aiMenu = false
        modeMenuOpen = false
        confirmReset = false
        pageName = target.name
    }

    BackHandler(enabled = page != MonologuePage.HOME) {
        navigate(if (page == MonologuePage.HELP) MonologuePage.valueOf(previousPageName) else MonologuePage.HOME)
    }
    val sessionStatus by MonologueService.status
    DisposableEffect(Unit) {
        voicePreview.setOnReady { voices = voicePreview.availableVoiceNames() }
        onDispose { voicePreview.shutdown() }
    }

    if (showAiSupport && page == MonologuePage.HELP) {
        AiSupportScreen(
            apiKey = apiKey,
            messages = supportMessages,
            onMessagesChanged = { supportMessages = it },
            onBack = { showAiSupport = false },
            onOpenSettings = {
                showAiSupport = false
                navigate(MonologuePage.SETTINGS)
            }
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(page.title, modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            if (page == MonologuePage.HELP) {
                TextButton(onClick = { navigate(MonologuePage.valueOf(previousPageName)) }) { Text("Back") }
            } else {
                IconButton(onClick = { navigate(MonologuePage.HELP) }) {
                    Text("?", style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { contentDescription = "Help" })
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(when (page) {
                    MonologuePage.HOME -> homeScrollState
                    MonologuePage.VIBE -> vibeScrollState
                    MonologuePage.HISTORY -> historyScrollState
                    MonologuePage.DEVICE -> deviceScrollState
                    MonologuePage.SETTINGS -> settingsScrollState
                    MonologuePage.HELP -> helpScrollState
                })
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        if (page == MonologuePage.HOME) {
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { modeMenuOpen = true },
                    enabled = !running,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Experience: ${activeVibe?.name ?: "Standard"}  ▾")
                }
                DropdownMenu(expanded = modeMenuOpen, onDismissRequest = { modeMenuOpen = false }) {
                    DropdownMenuItem(text = { Text("Standard") }, onClick = {
                        vibeStore.activate(null)
                        activeVibe = null
                        clearExperiencePrompt()
                        modeMenuOpen = false
                    })
                    vibeStore.all().forEach { mode ->
                        DropdownMenuItem(text = { Text(mode.name) }, onClick = {
                            vibeStore.activate(mode.id)
                            activeVibe = vibeStore.active()
                            activeVibe?.let {
                                applyExperiencePrompt(it)
                            }
                            modeMenuOpen = false
                        })
                    }
                }
            }
        }

        if (page == MonologuePage.HELP) {
            MonologueHelp(onOpenSupport = { showAiSupport = true })
        } else if (page == MonologuePage.HISTORY) {
            val observations by MonologueService.observations
            ObservationHistory(
                observations = observations,
                running = running,
                onCopy = { entry ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Monologue observation", entry.text))
                },
                onReplay = { entry ->
                    scope.launch {
                        if (voicePreview.awaitReady() && !MonologueService.running.value) {
                            voicePreview.configure(speechSpeed, speechPitch, voiceName)
                            voicePreview.stopSpeaking()
                            voicePreview.speakQueued(entry.text)
                        }
                    }
                },
                onDelete = { entry ->
                    MonologueService.observations.value = MonologueService.observations.value.filterNot { it.id == entry.id }
                },
                onClear = { MonologueService.observations.value = emptyList() }
            )
        } else if (showVibe) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !running, modifier = Modifier.weight(1f), onClick = {
                    val current = sessionConfig(activeVibe, false)
                    val overrides = effectiveCapabilities.json().apply {
                        remove("soundtrackExperimentEnabled") // Device-level opt-in is not exportable.
                        put("speechSpeed", current.speechSpeed); put("speechPitch", current.speechPitch)
                        put("memoryCount", current.memoryCount); put("maxAhead", current.maxAhead)
                        put("sceneThreshold", current.sceneThreshold); put("maxSceneSilence", current.maxSceneSilenceSeconds)
                        put("cameraQuality", current.cameraQuality); put("cameraResolution", current.cameraResolution)
                        put("batterySaver", current.batterySaver); put("voiceName", current.voiceName)
                        current.aiVoiceOptions?.let {
                            put("aiVoice", it.enabled); put("aiVoiceName", it.name)
                            put("aiVoiceStyle", it.style); put("aiFallback", it.fallback)
                        }
                    }
                    val copy = VibeExperience(java.util.UUID.randomUUID().toString(),
                        activeVibe?.name ?: "My Monologue settings",
                        prompt.ifBlank { activeVibe?.prompt ?: "Provide natural commentary about my surroundings." },
                        current.captureInterval, current.responseWords, current.onlyChanged,
                        activeVibe?.controls ?: emptyList(), VibeOverrides.parse(overrides))
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val safeJson = copy.json().toString(2).let { raw ->
                        raw.replace(Regex("sk-[A-Za-z0-9_-]{8,}"), "[redacted]").let { text ->
                            if (apiKey.isNotBlank()) text.replace(apiKey, "[redacted]") else text
                        }
                    }
                    clipboard.setPrimaryClip(ClipData.newPlainText("Monologue Vibe Code", safeJson))
                    vibeTransferMessage = "Current configuration copied. Credentials and local music files excluded."
                }) { Text("Copy Vibe Code") }
                OutlinedButton(enabled = !running, modifier = Modifier.weight(1f), onClick = { vibeImportOpen = !vibeImportOpen }) { Text("Import code") }
            }
            if (vibeImportOpen) {
                OutlinedTextField(value = vibeImportText, onValueChange = { vibeImportText = it.take(100000) },
                    label = { Text("Paste Vibe Code JSON") }, modifier = Modifier.fillMaxWidth())
                Button(enabled = !running && vibeImportText.isNotBlank(), onClick = {
                    vibeTransferMessage = runCatching {
                        val j = org.json.JSONObject(vibeImportText)
                        if (!j.has("name")) j.put("name", "Imported experience")
                        if (!j.has("prompt")) j.put("prompt", prompt.ifBlank { "Provide natural commentary about my surroundings." })
                        if (!j.has("interval")) j.put("interval", sessionConfig(activeVibe, false).captureInterval)
                        if (!j.has("words")) j.put("words", sessionConfig(activeVibe, false).responseWords)
                        if (!j.has("onlyChanged")) j.put("onlyChanged", sessionConfig(activeVibe, false).onlyChanged)
                        val incoming = j.optJSONObject("overrides") ?: org.json.JSONObject()
                        val merged = activeVibe?.overrides?.json() ?: org.json.JSONObject()
                        incoming.keys().asSequence().forEach { key ->
                            if (incoming.isNull(key)) merged.remove(key) else merged.put(key, incoming.get(key))
                        }
                        j.put("overrides", merged)
                        val mode = VibeExperience.parse(j).copy(id = java.util.UUID.randomUUID().toString())
                        val unknown = incoming.keys().asSequence().count { !incoming.isNull(it) && !mode.overrides.json().has(it) }
                        vibeStore.save(mode)
                        vibeStore.activate(mode.id)
                        activeVibe = vibeStore.active()
                        applyExperiencePrompt(mode)
                        vibeImportText = ""; vibeImportOpen = false; vibeImportRevision++
                        "Imported and activated; location and search require explicit opt-in in Settings." + if (unknown > 0) " Ignored $unknown unsupported or invalid overrides." else ""
                    }.getOrElse { "Import could not be completed: ${it.message}" }
                }, modifier = Modifier.fillMaxWidth()) { Text("Import and activate") }
            }
            if (vibeTransferMessage.isNotBlank()) Text(vibeTransferMessage, style = MaterialTheme.typography.bodySmall)
            androidx.compose.runtime.key(vibeImportRevision) { VibeCodeScreen(
                apiKey, vibeStore, running,
                androidVoices = voices,
                globalAiVoice = aiVoice,
                globalAiFallback = aiFallback,
                onTest = { mode -> openTest(mode, singleOnly = true) },
                onRecommendedPrompt = { applyExperiencePrompt(it) },
                onResetPrompt = { clearExperiencePrompt() },
                onActivate = { mode ->
                    val previous = activeVibe
                    activeVibe = mode
                    if (mode != null &&
                        (previous?.id != mode.id || previous?.prompt != mode.prompt) &&
                        (promptExperienceId != mode.id || mode.id == "active_stack")
                    ) {
                        applyExperiencePrompt(mode)
                    }
                }
            ) }
        } else if (showDevice) {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (selectedAddress.isBlank()) "No glasses selected" else selectedName, style = MaterialTheme.typography.titleLarge)
                    if (selectedAddress.isNotBlank()) Text(selectedAddress, style = MaterialTheme.typography.bodySmall)
                    val connectionText = when {
                        connectionBusy -> "Connecting / configuring..."
                        bleConnected && captureUrl.isNotBlank() -> "Connected — camera ready"
                        bleConnected -> "Bluetooth connected — Wi-Fi setup required"
                        else -> "Offline — press BOOT or RESET"
                    }
                    Text(connectionText, color = if (bleConnected && captureUrl.isNotBlank()) (if (appearance == AppAppearance.LIGHT) Color(0xFF16733B) else Color(0xFF4ADE80)) else MaterialTheme.colorScheme.onSurface)
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(onClick = {
                autoReconnect = false
                connectionBusy = true
                connectionJob = scope.launch {
                    try {
                        devices = bleManager.scanGlasses()
                        status = if (devices.isNullOrEmpty()) "No glasses found. Press BOOT or RESET." else "Select your glasses"
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        status = "Scan failed: ${e.message}"
                    } finally { connectionBusy = false; connectionJob = null; autoReconnect = true }
                }
            }, enabled = !running && !connectionBusy, modifier = Modifier.fillMaxWidth(), colors = whiteButtonColors()) {
                Text(if (selectedAddress.isBlank()) "Find glasses" else "Switch glasses")
            }
            devices?.let { available ->
                available.forEach { device ->
                    OutlinedButton(onClick = {
                        devices = null
                        autoReconnect = false
                        bleManager.disconnect()
                        captureUrl = ""
                        selectedAddress = device.address
                        selectedName = device.name
                        devicePrefs.edit().putString("address", selectedAddress).putString("name", selectedName).apply()
                        connectionBusy = true
                        connectionJob = scope.launch {
                            try { connectSelected() }
                            catch (e: Exception) {
                                if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                                status = "Connection failed: ${e.message}"
                            } finally { connectionBusy = false; connectionJob = null; autoReconnect = true }
                        }
                    }, enabled = !connectionBusy && !running, modifier = Modifier.fillMaxWidth()) {
                        Text("${device.name} · ${device.address.takeLast(8)} · ${device.rssi} dBm")
                    }
                }
                TextButton(onClick = { devices = null }) { Text("Close") }
            }
            if (selectedAddress.isNotBlank()) {
                if (!bleConnected && !autoReconnect) OutlinedButton(onClick = { autoReconnect = true }, enabled = !connectionBusy, modifier = Modifier.fillMaxWidth()) { Text("Reconnect") }
                OutlinedButton(onClick = { renameText = selectedName; renameDialog = true },
                    enabled = bleConnected && !running && !connectionBusy, modifier = Modifier.fillMaxWidth()) { Text("Rename glasses") }
                OutlinedButton(onClick = {
                    autoReconnect = false
                    bleManager.disconnect()
                    captureUrl = ""
                    selectedAddress = ""; selectedName = ""
                    devicePrefs.edit().remove("address").remove("name").apply()
                    status = "Glasses forgotten"
                }, enabled = !running && !connectionBusy, modifier = Modifier.fillMaxWidth()) { Text("Forget glasses") }
            }
            if (renameDialog) AlertDialog(
                onDismissRequest = { renameDialog = false },
                title = { Text("Rename glasses") },
                text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true, label = { Text("Name (up to 24 bytes)") }) },
                confirmButton = { TextButton(enabled = renameText.isNotBlank() && renameText.trim().toByteArray().size <= 24, onClick = {
                    renameDialog = false
                    connectionBusy = true
                    connectionJob = scope.launch {
                        try {
                            bleManager.clearStatusMessages()
                            bleManager.sendCommand("NAME:${renameText.trim()}")
                            val reply = withTimeout(4000) {
                                var msg = bleManager.waitForStatusMessage()
                                while (msg !in listOf("NAME_OK", "NAME_FAILED")) msg = bleManager.waitForStatusMessage()
                                msg
                            }
                            if (reply != "NAME_OK") error("Name not saved")
                            selectedName = renameText.trim()
                            devicePrefs.edit().putString("name", selectedName).apply()
                            status = "Name saved"
                        } catch (e: Exception) {
                            if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                            status = "Rename failed: ${e.message}"
                        } finally { connectionBusy = false; connectionJob = null }
                    }
                }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { renameDialog = false }) { Text("Cancel") } }
            )
            if (connectionBusy && connectionJob != null) TextButton(onClick = { cancelConnection() }) { Text("Cancel connection") }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Wi-Fi", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = wifiSsid,
                onValueChange = { wifiSsid = it },
                label = { Text("Wi-Fi SSID", color = MaterialTheme.colorScheme.onSurface) },
                modifier = Modifier.fillMaxWidth(),
                colors = darkTextFieldColors()
            )

            OutlinedTextField(
                value = wifiPassword,
                onValueChange = { wifiPassword = it },
                label = { Text("Wi-Fi Password", color = MaterialTheme.colorScheme.onSurface) },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                colors = darkTextFieldColors()
            )
            Button(
                onClick = {
                    connectionBusy = true
                    connectionJob = scope.launch {
                        try {
                            if (wifiSsid.isBlank()) {
                                status = "Enter Wi-Fi SSID"
                                return@launch
                            }

                            connectionBusy = true
                            captureUrl = ""
                            bleManager.clearStatusMessages()
                            delay(300)

                            status = "Sending Wi-Fi to ESP32..."
                            bleManager.sendCommand("SET_WIFI:${wifiSsid}|${wifiPassword}")

                            // The initial SET_WIFI request was already sent above.
                            captureUrl = awaitCameraUrl(bleManager, selectedAddress)
                            status = if (captureUrl.isNotBlank()) "Camera ready" else "Wi-Fi setup failed or timed out"
                        } catch (e: Exception) {
                            if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                            status = "Wi-Fi setup failed: ${e.message}"
                        } finally { if (!cancellingConnection) { connectionBusy = false; connectionJob = null } }
                    }
                },
                enabled = bleConnected && !running && !connectionBusy,
                modifier = Modifier.fillMaxWidth(),
                colors = whiteButtonColors()
            ) {
                Text("Set Up Glasses Wi-Fi")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Press either BOOT or RESET to wake the glasses.", style = MaterialTheme.typography.bodySmall)

            Button(
                onClick = {
                    connectionBusy = true
                    connectionJob = scope.launch {
                        try {
                            bleManager.clearStatusMessages()
                            MonologueService.stop(context)
                            bleManager.sendCommand("SLEEP")
                            captureUrl = ""
                            val ack = withTimeoutOrNull(4000L) {
                                var reply = bleManager.waitForStatusMessage()
                                while (reply != "SLEEPING" && reply != "SLEEP_FAILED") {
                                    reply = bleManager.waitForStatusMessage()
                                }
                                reply
                            }
                            status = if (ack == "SLEEPING") "Sleep acknowledged; press BOOT or RESET to wake"
                                else "Sleep not confirmed; check glasses"
                            bleManager.disconnect()
                        } catch (e: Exception) {
                            if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                            status = "Sleep failed: ${e.message}"
                        } finally { if (!cancellingConnection) { connectionBusy = false; connectionJob = null } }
                    }
                },
                enabled = bleConnected && !running && !connectionBusy,
                modifier = Modifier.fillMaxWidth(),
                colors = whiteButtonColors()
            ) {
                Text("Sleep Glasses")
            }

            Button(
                onClick = {
                    MonologueService.stop(context)
                    bleManager.disconnect()
                    captureUrl = ""
                    autoReconnect = false
                    status = "Disconnected"
                },
                enabled = !connectionBusy,
                modifier = Modifier.fillMaxWidth(),
                colors = whiteButtonColors()
            ) {
                Text("Disconnect")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = if (captureUrl.isBlank()) {
                    "Capture URL: not available yet"
                } else {
                    "Capture URL: $captureUrl"
                },
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium
            )


        } else if (showSettings) {
            SettingsCategory("Appearance") {
                AppearanceSetting(
                appearance = appearance,
                onChange = onAppearanceChange
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )
            }
            SettingsCategory("Capture and speech") {

            activeVibe?.let { mode ->
                val overrides = mode.overrides.summary()
                if (overrides.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "Active overrides: ${mode.name}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            overrides.forEach {
                                Text(it, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                "Edit active overrides in the Active experience category. Global defaults are below.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            Text("Stop the session to change these settings.", style = MaterialTheme.typography.bodySmall)
            activeVibe?.let { VibeOverride("Capture interval", "${it.interval}s", "${captureInterval}s", it.name) }
            IntegerSetting("Capture interval (seconds after each cycle)", captureInterval, 0, 60, 1, !running) {
                captureInterval = it; prefs.edit().putInt("interval", it).apply()
            }
            activeVibe?.let { VibeOverride("Response length", "${it.words} words", "${responseWords} words", it.name) }
            IntegerSetting("Response length (target words)", responseWords, 10, 100, 5, !running) {
                responseWords = it; prefs.edit().putInt("words", it).apply()
            }
            IntegerSetting("Responses loaded in advance", maxAhead, 0, 5, 1, !running) {
                maxAhead = it; prefs.edit().putInt("ahead", it).apply()
            }
            Text("0 waits for speech to finish; higher values buffer upcoming responses.", style = MaterialTheme.typography.bodySmall)
Text("Voice engine", style = MaterialTheme.typography.titleMedium)

            ToggleSetting("Natural AI voice", aiVoice, !running) {
                voicePreview.stopSpeaking()
                aiVoice = it
                prefs.edit().putBoolean("ai_voice_enabled", it).apply()
            }

            if (aiVoice) {
                Text(
                    "AI-generated speech. Additional OpenAI API charges apply.",
                    style = MaterialTheme.typography.bodySmall
                )

                Button(
                    onClick = { aiMenu = true },
                    enabled = !running,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("AI voice: $aiVoiceName") }

                DropdownMenu(
                    expanded = aiMenu,
                    onDismissRequest = { aiMenu = false }
                ) {
                    AiVoiceClient.voices.forEach { name ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = {
                                aiVoiceName = name
                                prefs.edit().putString("ai_voice_name", name).apply()
                                aiMenu = false
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = aiVoiceStyle,
                    onValueChange = {
                        aiVoiceStyle = it.take(1500)
                        prefs.edit().putString("ai_voice_style", aiVoiceStyle).apply()
                    },
                    enabled = !running,
                    label = { Text("Voice instructions") },
                    modifier = Modifier.fillMaxWidth()
                )

                ToggleSetting("Android voice fallback", aiFallback, !running) {
                    aiFallback = it
                    prefs.edit().putBoolean("ai_voice_fallback", it).apply()
                }

                Text(
                    "Save your API key before previewing. Pitch applies to Android speech only.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedButton(
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        if (voicePreview.awaitReady()) {
                            voicePreview.stopSpeaking()
                            voicePreview.configure(speechSpeed, speechPitch, voiceName)
                            voicePreview.speakQueued(
                                "Hello. This is Monologue. Your world, with a different perspective."
                            )
                        }
                    }
                }
            ) { Text("Preview voice") }

            TextButton(
                onClick = { voicePreview.stopSpeaking() }
            ) { Text("Stop preview") }

            Text("Speech speed: ${String.format(Locale.US, "%.1f", speechSpeed)}x")
            Slider(value = speechSpeed, onValueChange = {
                speechSpeed = it; prefs.edit().putFloat("speed", it).apply()
            }, valueRange = 0.5f..2f, steps = 14, enabled = !running)
            Text("Speech pitch: ${String.format(Locale.US, "%.1f", speechPitch)}x")
            Slider(value = speechPitch, onValueChange = {
                speechPitch = it; prefs.edit().putFloat("pitch", it).apply()
            }, valueRange = 0.5f..2f, steps = 14, enabled = !running)
            Button(onClick = { voiceMenuOpen = true }, enabled = !running && voices.isNotEmpty(), modifier = Modifier.fillMaxWidth(), colors = whiteButtonColors()) {
                Text(if (voiceName.isBlank()) "Voice: system default" else "Voice: $voiceName")
            }
            DropdownMenu(expanded = voiceMenuOpen, onDismissRequest = { voiceMenuOpen = false }) {
                (listOf("") + voices).forEach { name ->
                    DropdownMenuItem(text = { Text(name.ifBlank { "System default" }) }, onClick = {
                        voiceName = name; prefs.edit().putString("voice", name).apply(); voiceMenuOpen = false
                    })
                }
            }
            activeVibe?.let {
                VibeOverride("Only visual changes", if (it.onlyChanged) "On" else "Off",
                    if (onlyChanged) "On" else "Off", it.name)
            }
            ToggleSetting("Only respond to visual changes", onlyChanged, !running) {
                onlyChanged = it; prefs.edit().putBoolean("only_changed", it).apply()
            }
            IntegerSetting("Visual-change threshold (lower = more sensitive)", sceneThreshold, 5, 30, 1, !running) {
                sceneThreshold = it; prefs.edit().putInt("scene_threshold", it).apply()
            }
            Text("12 is a balanced starting point. Lower values detect smaller changes but may react to camera noise.", style = MaterialTheme.typography.bodySmall)
            IntegerSetting("Maximum time between analyses (seconds)", maxSceneSilence, 10, 120, 5, !running) {
                maxSceneSilence = it; prefs.edit().putInt("max_scene_silence", it).apply()
            }
            Text("When visual-change detection is on, force another analysis after this time even if the scene is unchanged, as soon as the response queue allows.", style = MaterialTheme.typography.bodySmall)
            Text("Experimental image-change detection; lighting and head motion can trigger it. Checks occur when a capture is permitted by the queue.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = prompt, onValueChange = { prompt = it; prefs.edit().putString("prompt", it).apply() },
                    enabled = !running, label = { Text("Custom prompt") }, modifier = Modifier.fillMaxWidth())

            }
            SettingsCategory("Memory") {
                IntegerSetting("Context memory (previous responses)", memoryCount, 0, 10, 1, !running) {
                memoryCount = it; prefs.edit().putInt("memory", it).apply()
            }
            }
            SettingsCategory("Context & Awareness") {
                ContextSettings(effectiveCapabilities, !running, ::updateCapabilities)
            }
            SettingsCategory("Experimental features") {
                ToggleSetting("Enable Soundtrack mode", capabilities.soundtrackExperimentEnabled, !running) {
                    updateCapabilities(effectiveCapabilities.copy(soundtrackExperimentEnabled = it))
                }
                Text("Off by default. When off, Monologue works normally and makes no soundtrack or Audius requests. Stop the session before changing this setting.", style = MaterialTheme.typography.bodySmall)
            }
            if (capabilities.soundtrackExperimentEnabled) {
                SettingsCategory("Soundtrack") {
                    SoundtrackSettings(effectiveCapabilities, !running, ::updateCapabilities)
                }
            }
            SettingsCategory("Camera") {

            ToggleSetting("Use phone camera (test mode)", phoneCameraMode, !running) {
                phoneCameraMode = it
                prefs.edit().putBoolean("phone_camera_test_mode", it).apply()
            }
            Text(if (phoneCameraMode)
                "Start Monologue, Capture Once and Vibe Code tests now use the phone's rear camera. Keep the test screen open."
                else "Monologue uses your connected AI glasses. Switch on to test without glasses.",
                style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
Text(if (phoneCameraMode) "Phone image orientation" else "Glasses image orientation", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { rotationMenuOpen = true }, enabled = !running, modifier = Modifier.fillMaxWidth(), colors = whiteButtonColors()) {
                Text("Image rotation: ${if (phoneCameraMode) phoneRotation else imageRotation} degrees")
            }
            DropdownMenu(expanded = rotationMenuOpen, onDismissRequest = { rotationMenuOpen = false }) {
                listOf(0, 90, 180, 270).forEach { angle ->
                    DropdownMenuItem(
                        text = { Text("$angle degrees") },
                        onClick = {
                            if (phoneCameraMode) {
                                phoneRotation = angle
                                prefs.edit().putInt("phone_image_rotation", angle).apply()
                            } else {
                                imageRotation = angle
                                prefs.edit().putInt("image_rotation", angle).apply()
                            }
                            rotationMenuOpen = false
                        }
                    )
                }
            }
            ToggleSetting("Mirror image horizontally", if (phoneCameraMode) phoneMirror else imageMirror, !running) {
                if (phoneCameraMode) {
                    phoneMirror = it
                    prefs.edit().putBoolean("phone_image_mirror", it).apply()
                } else {
                    imageMirror = it
                    prefs.edit().putBoolean("image_mirror", it).apply()
                }
            }
            Text(
                if (phoneCameraMode) "Phone rotation is corrected automatically; these settings apply an additional rotation or mirror to the image sent to AI. The live preview stays upright."
                else "Default settings (90 degrees rotation and mirroring enabled) are intended for the standard MONOLOGUE hardware setup. Adjust as needed for alternative camera mounting orientations.",
                style = MaterialTheme.typography.bodySmall
            )
            Text("Camera quality", style = MaterialTheme.typography.titleMedium)
            Text("Camera resolution")
            Button(onClick = { cameraMenuOpen = true }, enabled = !running,
                modifier = Modifier.fillMaxWidth(), colors = whiteButtonColors()) {
                Text("$cameraResolution — ${cameraDimensions[cameraResolutions.indexOf(cameraResolution)]}")
            }
            DropdownMenu(expanded = cameraMenuOpen, onDismissRequest = { cameraMenuOpen = false }) {
                cameraResolutions.forEachIndexed { index, resolution ->
                    DropdownMenuItem(text = { Text("$resolution — ${cameraDimensions[index]}") }, onClick = {
                        cameraResolution = resolution
                        prefs.edit().putString("camera_resolution", resolution).apply()
                        cameraMenuOpen = false
                    })
                }
            }
            IntegerSetting("Camera JPEG compression", cameraQuality, 10, 40, 1, !running) {
                cameraQuality = it; prefs.edit().putInt("camera_quality", it).apply()
            }
            Text("10 = higher image quality, larger files; 40 = lower image quality, smaller files and potentially longer battery life.", style = MaterialTheme.typography.bodySmall)
            Text(if (phoneCameraMode) "Phone camera uses the requested resolution or closest available sensor size, then scales to fit. JPEG compression applies to the submitted image."
                else "Higher resolutions require compatible hardware. Settings apply at session start.", style = MaterialTheme.typography.bodySmall)
            }
            SettingsCategory("Power management") {
                Text("Glasses power mode", style = MaterialTheme.typography.titleMedium)
            if (phoneCameraMode) Text("The following power settings apply to the ESP32 glasses only, not the phone.", style = MaterialTheme.typography.bodySmall)
            ToggleSetting("Battery saver mode", batterySaver, !running) {
                batterySaver = it; prefs.edit().putBoolean("battery_saver", it).apply()
            }
            Text("Battery saver reduces Wi-Fi power. Applies at the next session start; no reset required.", style = MaterialTheme.typography.bodySmall)
            val estimate = estimateBatteryRuntime(
                batteryCapacity,
                activeVibe?.overrides?.cameraResolution ?: cameraResolution,
                activeVibe?.overrides?.cameraQuality ?: cameraQuality,
                activeVibe?.interval ?: captureInterval, activeVibe?.words ?: responseWords,
                activeVibe?.overrides?.speechSpeed ?: speechSpeed,
                activeVibe?.overrides?.maxAhead ?: maxAhead,
                false, activeVibe?.overrides?.batterySaver ?: batterySaver
            )
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (activeVibe?.overrides?.batterySaver ?: batterySaver) "Battery saver estimate" else "Normal mode estimate", style = MaterialTheme.typography.titleMedium)
                    Text(String.format(Locale.US, "%.1f–%.1f hours", estimate.first, estimate.second), style = MaterialTheme.typography.headlineSmall)
                    Text("Estimated runtime from full charge at $batteryCapacity mAh", style = MaterialTheme.typography.bodySmall)
                    Text("Illustrative connected-use estimate, not measured battery life. Excludes deep sleep and phone battery.", style = MaterialTheme.typography.bodySmall)
                }
            }
            IntegerSetting("Battery capacity (mAh)", batteryCapacity, 500, 10000, 250, !running) {
                batteryCapacity = it; prefs.edit().putInt("battery_capacity", it).apply()
            }
            Text("Automatically sleep after inactivity")
            OutlinedButton(onClick = { idleMenu = true }, enabled = !running && !connectionBusy, modifier = Modifier.fillMaxWidth()) {
                Text(if (idleMinutes == 0) "Never" else "$idleMinutes minutes")
            }
            DropdownMenu(expanded = idleMenu, onDismissRequest = { idleMenu = false }) {
                listOf(0, 5, 15, 30, 60).forEach { minutes ->
                    DropdownMenuItem(text = { Text(if (minutes == 0) "Never" else "$minutes minutes") }, onClick = {
                        idleMenu = false
                        idleMinutes = minutes
                        devicePrefs.edit().putInt("idle", minutes).apply()
                        if (bleConnected) {
                            connectionBusy = true
                            connectionJob = scope.launch {
                                try {
                                    bleManager.clearStatusMessages()
                                    bleManager.sendCommand("IDLE:$minutes")
                                    val reply = withTimeout(4000) {
                                        var msg = bleManager.waitForStatusMessage()
                                        while (msg !in listOf("IDLE_OK", "IDLE_FAILED")) msg = bleManager.waitForStatusMessage()
                                        msg
                                    }
                                    status = if (reply == "IDLE_OK") "Automatic sleep updated" else "Glasses rejected timeout"
                                } catch (e: Exception) {
                                    if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                                    status = "Timeout update failed: ${e.message}"
                                } finally { connectionBusy = false; connectionJob = null }
                            }
                        }
                    })
                }
            }
            }
            SettingsCategory("OpenAI") {

            OutlinedTextField(
                value = apiKey,
                onValueChange = {
                    apiKey = it
                    keyStatus = ""
                },
                enabled = !running,
                label = { Text("OpenAI API key") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Button(
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    keyStatus = runCatching {
                        keyStore.save(apiKey)
                        if (apiKey.isBlank()) "API key removed"
                        else "API key saved securely"
                    }.getOrElse { "Could not save API key" }
                }
            ) { Text("Save API key") }

            if (keyStatus.isNotBlank()) Text(keyStatus)

            Text("Shared by Monologue, Capture Once and Vibe Code.")

            TextButton(onClick = {
                runCatching {
                    context.startActivity(Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://platform.openai.com/api-keys")
                    ))
                }
            }) { Text("Get an OpenAI API key") }
            }
            if (activeVibe != null) SettingsCategory("Active experience") {
                Text("Edit an active experience without leaving Settings. Stacked experiences are edited individually.", style = MaterialTheme.typography.bodySmall)
                vibeStore.activeModes().forEach { mode ->
                    androidx.compose.runtime.key(mode.id) {
                        Text(mode.name, style = MaterialTheme.typography.titleMedium)
                        fun save(updated: VibeExperience) {
                            vibeStore.save(updated)
                            activeVibe = vibeStore.active()
                            if (updated.prompt != mode.prompt) activeVibe?.let { applyExperiencePrompt(it) }
                        }
                        OutlinedTextField(value = mode.name, onValueChange = { if (it.isNotBlank()) save(mode.copy(name = it.take(60))) },
                            label = { Text("Experience name") }, enabled = !running, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = mode.prompt, onValueChange = { if (it.isNotBlank()) save(mode.copy(prompt = it.take(48000))) },
                            label = { Text("Experience prompt") }, enabled = !running, modifier = Modifier.fillMaxWidth())
                        IntegerSetting("Capture interval", mode.interval, 0, 60, 1, !running) { save(mode.copy(interval = it)) }
                        IntegerSetting("Response length", mode.words, 10, 100, 1, !running) { save(mode.copy(words = it)) }
                        ToggleSetting("Only visual changes", mode.onlyChanged, !running) { save(mode.copy(onlyChanged = it)) }
                        ExperienceOverrideEditor(mode.overrides, voices, aiVoice, aiFallback, !running) { save(mode.copy(overrides = it)) }
                        mode.controls.forEachIndexed { index, control ->
                            fun setControl(value: Int) {
                                val updated = mode.controls.toMutableList()
                                updated[index] = control.copy(value = value)
                                save(mode.copy(controls = updated))
                            }
                            if (control.type == "toggle") ToggleSetting(control.label, control.value == 1, !running) { setControl(if (it) 1 else 0) }
                            else IntegerSetting(control.label, control.value, 0, 10, 1, !running) { setControl(it) }
                            Text(control.effect, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = { confirmReset = true },
                enabled = !running,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Reset to defaults") }

            if (confirmReset) AlertDialog(
                onDismissRequest = { confirmReset = false },
                title = { Text("Restore defaults?") },
                text = {
                    Text("Your API key, saved experiences and device power settings will be retained.")
                },
                confirmButton = {
                    TextButton(onClick = {
                captureInterval = MonologueDefaults.CAPTURE_INTERVAL; responseWords = MonologueDefaults.RESPONSE_WORDS; maxAhead = MonologueDefaults.MAX_AHEAD; memoryCount = MonologueDefaults.MEMORY_COUNT
                speechSpeed = 1f; speechPitch = 1f; voiceName = ""; prompt = ""; promptExperienceId = ""
                aiVoice = false; aiVoiceName = "marin"
                aiVoiceStyle = "Speak calmly and naturally."
                aiFallback = true
                onlyChanged = MonologueDefaults.ONLY_CHANGED
                sceneThreshold = MonologueDefaults.SCENE_THRESHOLD; maxSceneSilence = MonologueDefaults.MAX_SCENE_SILENCE_SECONDS
                imageRotation = 90; imageMirror = true
                phoneRotation = 0; phoneMirror = false
                cameraResolution = MonologueDefaults.CAMERA_RESOLUTION; cameraQuality = MonologueDefaults.CAMERA_QUALITY
                phoneCameraMode = false
                capabilities = CapabilitySettings()
                prefs.edit().clear()
                    .putInt("battery_capacity", batteryCapacity)
                    .putBoolean("battery_saver", batterySaver)
                    .apply()
                vibeStore.activate(null)
                activeVibe = null
                confirmReset = false
                    }) { Text("Reset") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        confirmReset = false
                    }) { Text("Cancel") }
                }
            )

        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        if (running) "Monologue active"
                        else "Ready when you are",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(if (phoneCameraMode) "Phone camera test mode" else sessionStatus)
                    val (connectionLabel, connectionColor) = when {
                        phoneCameraMode ->
                            "Phone camera selected — no glasses needed" to MaterialTheme.colorScheme.primary
                        connectionBusy ->
                            "Connecting / configuring glasses..." to (if (appearance == AppAppearance.LIGHT) Color(0xFF986500) else Color(0xFFEAB54F))
                        status.startsWith("Sleep acknowledged") ->
                            "Glasses sleeping" to (if (appearance == AppAppearance.LIGHT) Color(0xFF626262) else Color(0xFF9CA3AF))
                        bleConnected && captureUrl.isNotBlank() ->
                            "Bluetooth connected - camera address ready" to (if (appearance == AppAppearance.LIGHT) Color(0xFF16733B) else Color(0xFF4ADE80))
                        bleConnected ->
                            "Bluetooth connected - Wi-Fi setup required" to (if (appearance == AppAppearance.LIGHT) Color(0xFF986500) else Color(0xFFEAB54F))
                        else ->
                            "Glasses offline – press BOOT or RESET" to (if (appearance == AppAppearance.LIGHT) Color(0xFFB42318) else Color(0xFFF87171))
                    }
                    Text(
                        text = "● $connectionLabel",
                        color = connectionColor,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it; prefs.edit().putString("prompt", it).apply() },
                enabled = !running,
                placeholder = { Text("Optional custom instructions") },
                label = { Text("Custom prompt", color = MaterialTheme.colorScheme.onSurface) },
                modifier = Modifier.fillMaxWidth(),
                colors = darkTextFieldColors(),
                keyboardOptions = KeyboardOptions.Default
            )

            if (effectiveCapabilities.soundtrackExperimentEnabled) {
                SettingsChoice("Output mode", effectiveCapabilities.outputMode, outputModes, !running) {
                    updateCapabilities(effectiveCapabilities.copy(outputMode = it))
                }
            }
            if (effectiveCapabilities.musicEnabled) {
                val currentTrack by MonologueService.currentTrack
                if (currentTrack.isNotBlank()) Text((if (effectiveCapabilities.musicSource == "recommendations") "Suggested track: " else "Soundtrack: ") + currentTrack, style = MaterialTheme.typography.bodyMedium)
            }

            fun startSession(captureOnce: Boolean) {
                if (running || (!phoneCameraMode && connectionBusy)) return
                if (apiKey.isBlank()) {
                    status = "Enter API key first"
                    return
                }
                if (phoneCameraMode) {
                    status = "Phone camera selected"
                    openTest(activeVibe, singleOnly = captureOnce, autoRepeat = !captureOnce)
                    return
                }
                if (captureUrl.isBlank() || selectedAddress.isBlank() || !bleConnected) {
                    status = "Connect your glasses first"
                    return
                }
                try {
                    voicePreview.stopSpeaking()
                    MonologueService.start(context, sessionConfig(activeVibe, captureOnce))
                    status = "Session requested"
                } catch (e: Exception) {
                    status = "Start failed: ${e.message}"
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { startSession(false) },
                    enabled = !running && (phoneCameraMode || !connectionBusy),
                    modifier = Modifier.weight(1f),
                    colors = whiteButtonColors(),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    Text("Start Monologue", textAlign = TextAlign.Center)
                }
                Button(
                    onClick = {
                        MonologueService.stop(context)
                        status = "Stopped"
                    },
                    enabled = running,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB83B45), contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    Text("Stop Monologue", textAlign = TextAlign.Center)
                }
            }

            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Button(
                onClick = { startSession(true) },
                enabled = !running && (phoneCameraMode || !connectionBusy),
                modifier = Modifier.fillMaxWidth(),
                colors = whiteButtonColors()
            ) {
                Text("Capture Once")
            }

            Text(
                text = if (currentSpokenText.isBlank()) {
                    "Currently speaking: nothing yet"
                } else {
                    "Currently speaking: $currentSpokenText"
                },
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )

            val lastSources by MonologueService.lastSources
            lastSources.forEach { source ->
                TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url))) } }) {
                    Text("Source: ${source.title}")
                }
            }
            Text(
                text = if (lastResponse.isBlank()) {
                    "Last response: nothing yet"
                } else {
                    "Last response: $lastResponse"
                },
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            )

            if (lastResponse.isNotBlank()) {
                OutlinedButton(
                    enabled = !running,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            if (voicePreview.awaitReady()) {
                                voicePreview.configure(
                                    speechSpeed,
                                    speechPitch,
                                    voiceName
                                )
                                voicePreview.stopSpeaking()
                                voicePreview.speakQueued(lastResponse)
                            }
                        }
                    }
                ) { Text("Replay last response") }
            }

            if (status.startsWith("Enter API key") || status.startsWith("Connect your glasses") ||
                status.startsWith("Start failed")) {
                Text(status, color = MaterialTheme.colorScheme.error)
            }
        }
        }

        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            listOf(
                MonologuePage.HOME to R.drawable.nav_home,
                MonologuePage.VIBE to R.drawable.nav_vibe,
                MonologuePage.HISTORY to R.drawable.nav_history,
                MonologuePage.DEVICE to R.drawable.nav_device,
                MonologuePage.SETTINGS to R.drawable.nav_settings
            ).forEach { (target, icon) ->
                NavigationBarItem(
                    selected = page == target,
                    onClick = { navigate(target) },
                    icon = { Icon(painterResource(icon), contentDescription = null) },
                    label = { Text(target.tab, fontSize = 11.sp, maxLines = 1) },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
    cameraTest?.let { request ->
        CameraTestDialog(request, onDismiss = { cameraTest = null })
    }
}

@Composable
private fun VibeOverride(label: String, effective: String, standard: String, mode: String) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(10.dp)) {
            Text("Vibe override · $label: $effective", color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleSmall)
            Text("$mode · Standard: $standard (editable for use when no experience is active)",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun IntegerSetting(label: String, value: Int, min: Int, max: Int, step: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Text("$label: $value")
    Slider(value = value.toFloat(), onValueChange = { onChange((min + ((it - min) / step).roundToInt() * step).coerceIn(min, max)) },
        valueRange = min.toFloat()..max.toFloat(), steps = (max - min) / step - 1, enabled = enabled)
}

@Composable
private fun ToggleSetting(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun darkTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedBorderColor = MaterialTheme.colorScheme.onSurface,
    unfocusedBorderColor = MaterialTheme.colorScheme.onSurface,
    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface
)

@Composable
private fun whiteButtonColors() = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary
)
