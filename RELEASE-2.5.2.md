# Monologue 2.5.2 — optional Soundtrack experiment
- Settings → Experimental features → Enable Soundtrack mode (off by default for all installations/upgrades).
- When disabled, ordinary Monologue remains active regardless of a saved soundtrack preference or imported Vibe Code. No audio selection, Audius metadata/stream requests or extra AI soundtrack calls. The Home output selector and Soundtrack settings are hidden.
- When enabled, choose Soundtrack or Monologue + Soundtrack explicitly. Existing track references and preferences are retained; disabling does not delete them.
- To reduce request bursts, Audius selection attempts are spaced at least two minutes apart (including retries); longer song intervals and finish-current-track still apply. Capture Once skips the extra online recording availability recheck because no stream is started.
- The master switch is a normal Settings-only device preference, never accepted from Vibe Code. Stop the current session to change it.
- Includes 2.5.1 streaming changes; no music files or new dependencies.
