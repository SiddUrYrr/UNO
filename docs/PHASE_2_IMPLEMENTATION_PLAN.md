# Phase 2 Implementation Plan — Real Backend Integration

> **Prerequisite:** User approval of the verified protocol (`docs/ORIGINAL_PROTOCOL.md`) and a reachable server endpoint (local Node.js server or hosted `wss://` deployment).  
> **Current Status:** Documentation & architecture complete. **No Android source files have been modified yet.**

---

## Incremental Milestones

### Milestone 1 — Networking Foundation (No UI Changes)
1. Uncomment `okhttp`, `moshi-kotlin`, `ksp("moshi-kotlin-codegen")`, and `androidx-datastore-preferences` in `app/build.gradle.kts`.
2. Add `<uses-permission android:name="android.permission.INTERNET" />` to `AndroidManifest.xml` (normal install-time permission).
3. Add `app/src/debug/res/xml/network_security_config.xml` permitting cleartext `ws://` **only** for `10.0.2.2` and `localhost` during local emulator testing (release stays TLS-only).
4. Implement `network/dto/ClientMessages.kt`, `ServerMessages.kt`, `ServerModels.kt`, and `UnoDtoMapper.kt`.
5. Implement `UnoWebSocketClient.kt` (OkHttp WebSocket, `rid` ack correlation, 10s timeout, 10s OkHttp ping, 15s JSON ping, exponential backoff reconnect, `replaced`/`kicked` termination).
6. Add JVM unit tests verifying JSON serialization/deserialization against real captured frames from `jackerle/uno`.

### Milestone 2 — Repository & Session Persistence
1. Create `SessionStore.kt` backed by DataStore Preferences (`token`, `code`, `serverUrl`).
2. Create `UnoRepository` interface, `MockUnoRepository` (wrapping existing `MockGameData`), and `RemoteUnoRepository` (wrapping `UnoWebSocketClient`).
3. Create lightweight `AppContainer` to provide either `MockUnoRepository` or `RemoteUnoRepository` without adding Hilt/Dagger.
4. Keep **all existing Phase 1 Robolectric tests passing** against `MockUnoRepository`.

### Milestone 3 — ViewModel Wiring & Minimal UI Parity Additions
1. Wire `LobbyViewModel` and `GameViewModel` to consume `UnoRepository` StateFlows.
2. Add minimal **protocol-required UI controls** without redesigning existing screens:
   - Server URL field in `SettingsScreen` (or developer section) defaulting to empty/unconfigured until user provides a live endpoint.
   - Connection status banner (`Connecting…` / `Reconnecting…` / `Session replaced` / `Removed by host`).
   - `Pass` button on `GameTableScreen` shown only when `actions.canPass == true`.
   - Private `Reveal Hand` modal shown when a challenger receives a `reveal` event.
   - `Target Score` selector (`1 round / 100 / 200 / 500`) and host `Kick` / `Add Bot` actions in `LobbyScreen` (online mode).
   - Align `JoinRoomScreen` validation to 5-character room codes in online mode.
   - Distinguish online **Wild starter `chooseColor`** from inline **Wild card `play(cardId, color)`**.
   - Disable unsupported house-rule switches (`Stack +2/+4`, `Jump-In`, `7-0 Swap`) and `Play Online` quick-match button when connected to `jackerle/uno` (mark clearly as unsupported by this backend).
   - Hide or guard `+2` stacking UI when server handles `draw2` immediately.
3. Add `STARTING` (3.8s countdown) phase handling and `ROUND_END` (`nextRound` / `backToLobby`) vs `GAME_END` (`backToLobby`) distinction on `GameResultsScreen`.

### Milestone 4 — Integration Verification (Against Local `jackerle/uno`)
1. Run `node server/index.js` locally and run `npm test` on the backend to verify baseline.
2. Add OkHttp `MockWebSocket` / local server JVM integration tests verifying:
   - `create` → `join` → `ready` → `start` → `STARTING` → `PLAYING`
   - `play` regular & Wild (inline `color`)
   - `draw` (matching + `pass`, non-matching auto-pass)
   - `uno` (pre-call and post-play) & `catch` (`+2`)
   - `wild4` → `challenge` (private `reveal` only to challenger) & `accept`
   - `resume` after dropped socket and `replaced` when a second client resumes same token
   - `kick` handling and `roundEnd` / `nextRound` / `backToLobby`
3. Verify no existing Phase 1 Robolectric tests regress.
4. Only **after** live verification passes, evaluate whether to keep `MockGameData` solely for previews/tests (recommended: always keep for Compose previews and unit tests).

---

## Risk Checklist

| Risk | Mitigation |
|---|---|
| Server URL changes or uses `http://` | Validate URL scheme (`ws://` debug-only or `wss://` production) and test `GET /health` before opening socket. |
| Duplicate `create` / `play` on slow mobile networks | In-flight action lock per command while awaiting `ack`. |
| Server restart wipes in-memory sessions | Handle `SESSION_EXPIRED` gracefully: clear `SessionStore`, return to `HomeScreen`, show clear message. |
| Android background kills socket mid-lobby (`> 60s`) | Reconnect and call `resume` on `ON_START`; handle `SESSION_EXPIRED` if dropped. |
| `GameTableScreen` assumes stackable `+2`/`+4` | Gate stacking UI behind rule capability flag; `false` for `jackerle/uno`. |
