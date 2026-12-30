# Monologue 2.5.1 — lean soundtrack
Target: v2.4-interface, base 96e27a5.
- Remove all three bundled MP3s and their catalogue (no music assets shipped).
- Add Audius streaming for explicitly approved personal uploads or verified public-domain/CC0 recordings and compositions. No arbitrary catalogue playback or audio downloads. Uses existing OkHttp for metadata and Android MediaPlayer for streaming; no new dependencies or app server. Read-only public API calls require no bearer token.
- Settings > Soundtrack > Audius: check a track link/ID, verify rights, label instrumental if appropriate, then add. User-approved track references only are saved; the app checks recording fingerprint and availability before playback. No tracks are preapproved; add a few varied tracks to enable context-based selection. Vibe codes cannot approve tracks. Old catalogue settings migrate to Audius.
- Context-based track selection, speech ducking/pausing, and local/recommendation sources remain.
- API and playback need network access; unavailable tracks do not prevent narration. No claims of offline playback.
- Verify on device: add eligible track, choose soundtrack, observe automatic selection, change scene, combined instrumental mode and pause/duck, Stop, screen-off session, no-network failure, removal, migration and Capture Once. Verify APK contains no music assets.
