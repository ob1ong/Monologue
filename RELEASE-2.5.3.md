# Monologue 2.5.3 — consolidated lean experimental soundtrack
Includes 2.5 Context & Awareness, Vibe Code settings, 2.5.1 Audius streaming (no bundled audio), and 2.5.2 optional experiment, off by default.
- Audius requires the individual's public API key, entered only in normal Settings. No shared key, bearer token, additional SDK or server.
- Store the public key in device-local preferences (Android backup disabled); not sent to OpenAI or exported to Vibe Codes. Keys are not included in the repository.
- Metadata and approved-track stream resolution use the public key. The Android player receives only the HTTPS content URL, not a key header. No audio downloads or persistent music cache.
- HTTP 429 or 402 pauses new requests until Retry-After, or six hours if absent. HTTP 401 pauses for 24 hours or until the key is changed. Actual provider quota/reset rules are not assumed. Combined mode continues narration; music-only mode waits without making soundtrack calls while paused.
- Only personally owned or verified public-domain/CC0 tracks added explicitly by the user are eligible; no automatic unrestricted catalogue discovery or built-in tracks.
- Verify API key, approved recording/link resolution, stream redirect, HTTP error behavior, both output modes, and Android audio focus on a real device.
