# Monologue 2.5.0 – development patch

Target branch: `v2.4-interface`, base commit `9ba78ce`.

## New capabilities
- Original five-tab UI and hardware protocol retained. Settings are collapsible.
- Output mode: Monologue, Soundtrack, Monologue + Soundtrack.
- Monologue Music includes three original 60-second instrumental starter recordings generated specifically for the app. No Spotify/SoundCloud content or external streaming subscription. This is a prototype library, not a catalog of independently licensed recordings.
- The AI selects from track titles and genre metadata; no recordings are uploaded. For local music the user selects files through Android's document picker and marks instrumental files explicitly.
- Combined playback lowers music before speech, restores it afterward, or pauses it when selected. The short included tracks can be replaced when a track finishes even if the scene-change timer has not elapsed.
- Song recommendations are text-only; the app does not fetch or control commercial streaming platforms.
- Optional, session-scoped GPS and web search; privacy defaults off and imports cannot enable these without the user's normal settings opt-in.
- Vibe Code generation and overrides support the new settings; the Vibe page includes JSON copy/import, and normal Settings includes an Active experience editing category.
- Capture Once records a song selection but does not leave music playing.
- History includes soundtrack selections and source links for web-researched observations.

## Rights and attribution
The included audio is original AI-generated instrumental material. No CC licence has been asserted on behalf of the owner; if subsequently sharing the files under a Creative Commons licence, make that choice explicitly. Additional third-party tracks should be added only with verified rights to both the recording and composition, including the contemplated commercial and mixed-audio use. No assets from commercial streaming platforms are bundled.

## Build and verification
Gradle/Android SDK and device verification are necessary before distribution. The patch targets the existing CI workflow and retains its signing configuration; no signed APK is included.

Manual verification:
1. Build unit tests and APK on the existing Android workflow.
2. Install as an upgrade and verify normal Monologue, Home, Capture Once, Device, History and Help.
3. In phone-camera mode choose Soundtrack and Monologue Music; show varied scenes and verify playback/selection.
4. Choose combined mode; verify instrumental selection, volume ducking, pause and stop.
5. Test local file permissions, no eligible tracks, import/export, active overrides, and resetting settings.
6. Verify approximate/precise opt-in, denial and permission revocation; verify web search and fallback on the user's actual OpenAI API account.
7. Test notification Stop and phone camera lifecycle, audio focus/incoming calls, Bluetooth audio routing, and glass sessions with the screen locked.
