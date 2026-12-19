# Monologue 2.4.0 — interface update

- Home: Start and Stop side by side; Capture Once remains separate.
- Persistent bottom navigation: Home, Vibe Code, History, Device, Settings.
- Help: offline expandable setup, controls, troubleshooting, and privacy guide.
- History: newest first, timestamp, capture type, copy, replay, delete and confirmed clear.
- No changes to the AI analysis, camera transport, device firmware, API key handling, or credit system.
- History remains limited to 50 entries for the lifetime of the app process, as before; it does not persist across process restarts. Replay uses Android speech, not the paid AI voice.
- The Vibe Code editor retains its existing save/activate behavior; save drafts before leaving the screen.
- GitHub Actions now builds and runs unit tests for the v2.4-interface branch.

## 2.4.1 — Vibe Code and camera testing

- Home experience selector offers Standard, saved experiences and a link to stack management.
- Settings shows the effective active Vibe override alongside the editable standard value.
- Duplicate opens an independent, renameable draft; saving the copy never overwrites the original.
- Test saved or unsaved experiences with a single capture from the rear phone camera or connected glasses, without activating the experience.
- Settings has a persistent opt-in phone camera test mode. With it enabled, the normal Home Start Monologue and Capture Once buttons and Vibe tests select the rear camera instead of the glasses, with no extra Home test button. It provides live preview and sequential single/repeating image commentary with no glasses required. It stops on close or backgrounding and requires camera permission and the existing OpenAI key. Test results are not persisted.
- CameraX 1.4.2 binds the rear camera to the visible activity. Phone tests use preview frames with automatic orientation, not glasses-specific rotation or compression. No microphone or foreground camera service is added.
- Normal glasses sessions retain their existing foreground service, power settings and queue.

### Standard-mode defaults

New installs and reset-to-defaults now use VGA (640 × 480), JPEG compression 10, capture interval 0 seconds, 15 target words, one buffered response, three-response context, and visual-change detection on. Previous explicitly saved values are retained on upgrade. Vibe settings continue to override the corresponding standard settings. Existing power preferences remain preserved by Reset to defaults. These defaults are a starting point for device testing, not benchmarked performance.

### Visual-change sensitivity

Visual-change filtering is enabled by default with a threshold of 12 (previously fixed at 20). Adjust from 5 to 30. A configurable 25-second maximum analysis gap (10–120 seconds) forces an occasional fresh analysis even in an unchanged scene when the capture queue permits. Both glasses and continuous phone testing use the same gate. Capture Once is never suppressed. Existing saved settings are respected; reset to defaults to adopt the new values. The thresholds are not hardware-benchmarked.

### Phone feature parity

The foreground phone camera session and the glasses service now share a single commentary loop. Phone sessions support response pre-buffering, context memory, stale-speech interruption, scene-change filtering and refresh, retries, configured voice and speed, response length and capture delay. Normal phone observations enter History with a phone source label; individual experience previews do not. CameraX captures JPEG stills in memory rather than low-resolution preview snapshots; configured resolution is requested and images are sized within that limit, and compression is applied. Phone image rotation/mirroring are independent from glasses orientation. ESP32 battery, sleep, Bluetooth and background features remain hardware-specific; phone mode stops on leaving the screen.

### AI Support (proposed next update)
- Help opens a separate text support chat using the configured customer OpenAI key.
- Existing Help content is also the assistant's reference guide; the website link keeps its address hidden.
- Chat uses gpt-4.1-mini, sends only support conversation text and the bundled guide, and requests no API storage. It does not send camera images, observation history, Wi-Fi credentials or diagnostics automatically.
- Support conversation is kept in memory while the activity is alive. Clear Chat requires confirmation and only affects the chat.
- Without an API key the offline guide remains available.
