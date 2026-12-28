# Android Networking Architecture — UNO Mobile

> **Design Goal:** Add real WebSocket networking against `jackerle/uno` while keeping **all Phase 1 screens, ViewModels, `MockGameData`, and tests intact** until live networking is verified.

---

## 1. Library Choices (Aligned with Existing `gradle/libs.versions.toml`)

| Concern | Selected Library | Status in Template | Rationale |
|---|---|---|---|
| WebSocket Transport | **OkHttp (`okhttp:4.10.0`)** | Pre-configured (commented out in `app/build.gradle.kts`) | First-class RFC 6455 WebSocket support, built-in `pingInterval`, clean TLS (`wss://`), zero Socket.IO overhead (server uses raw `ws`). |
| JSON Serialization | **Moshi (`moshi-kotlin:1.15.2` + `moshi-kotlin-codegen:1.15.2`)** | Pre-configured (commented out in `app/build.gradle.kts`) | Already present with KSP configured; avoids adding new `kotlinx-serialization` Gradle plugin. |
| Async / Streams | **Kotlin Coroutines + `StateFlow` / `SharedFlow`** | Enabled | Already drives Phase 1 ViewModels. |
| Session Persistence | **`androidx.datastore:datastore-preferences:1.1.7`** | Pre-configured (commented out) | Persist `{ token, code, serverUrl, displayName, avatarId }` across process restarts. |
| Local Mode Fallback | Existing `MockGameData` | Active | Kept untouched behind a Repository interface so Phase 1 UI previews and Robolectric tests keep passing. |

---

## 2. Layered Package Structure (Additive Only)

No existing Phase 1 packages are deleted or renamed. New code goes under `com.example.network` and `com.example.repository`:

```text
app/src/main/java/com/example/
├── network/
│   ├── UnoServerConfig.kt        # Base ws:// / wss:// URL builder (e.g. BuildConfig / settings)
│   ├── UnoWebSocketClient.kt     # OkHttp WebSocket wrapper, rid ack map, ping, backoff reconnect
│   ├── dto/
│   │   ├── ClientMessages.kt     # Outbound JSON DTOs (create, join, resume, play, draw, ...)
│   │   ├── ServerMessages.kt     # Inbound envelope DTOs (ack, pong, state, kicked, replaced)
│   │   └── ServerModels.kt       # ServerCardDto, ServerPlayerDto, ServerGameDto, ServerActionsDto, RoundResultDto
│   └── mapper/
│       └── UnoDtoMapper.kt       # Pure DTO <-> Phase 1 domain model mapping (avatar, color, value, state)
├── repository/
│   ├── UnoRepository.kt          # Interface consumed by LobbyViewModel & GameViewModel
│   ├── RemoteUnoRepository.kt    # Real OkHttp + SessionStore implementation
│   ├── MockUnoRepository.kt      # Wraps existing MockGameData for offline/preview/tests
│   └── SessionStore.kt           # DataStore wrapper for { token, roomCode, serverUrl }
└── (existing Phase 1 model/, data/, viewmodel/, ui/ preserved)
```

---

## 3. Connection State Management

```kotlin
sealed class ConnectionState {
    data object Disconnected : ConnectionState()
    data object Connecting : ConnectionState()
    data class Connected(val isReconnecting: Boolean) : ConnectionState()
    data class Reconnecting(val attempt: Int, val nextRetryMs: Long) : ConnectionState()
    data class Terminated(val reason: DisconnectReason) : ConnectionState()
}

enum class DisconnectReason {
    KICKED,
    REPLACED_ELSEWHERE,
    MANUAL_DISCONNECT,
}
```

### Reconnect Policy (Mirrors `public/js/core/net.js:65-66`)
- Exponential backoff: `min(5000L, 400L * (1 shl attempt.coerceAtMost(4))) + random(0..300)` ms.
- On socket `onOpen`:
  - Reset `attempt = 0`.
  - Start 15s application-level JSON `ping` coroutine (for `serverNow` clock offset).
  - Rely on OkHttp `pingInterval(10, TimeUnit.SECONDS)` to match the server's 10s heartbeat.
  - If `SessionStore` contains a non-null `token`, immediately send `resume`.
- **Stop reconnecting** if server sent `t == "replaced"` (code `4000`) or `t == "kicked"`.
- **Lifecycle integration:** Trigger `disconnectTemporary()` or pause auto-retry while app is stopped (`ProcessLifecycleOwner` / `ON_STOP`) and immediately `ensureConnectedAndResume()` on `ON_START`.

---

## 4. Request/Ack Correlation & Rate-Limit Safety

- `UnoWebSocketClient` keeps:
  - `private val ridCounter = AtomicInteger(0)`
  - `private val pendingAcks = ConcurrentHashMap<Int, CompletableDeferred<AckResult>>()`
- `suspend fun sendRequest(type: String, payload: Map<String, Any?>): AckResult`
  1. Checks socket is open; otherwise immediately returns `AckResult.Error("CONNECTION_LOST", ...)`.
  2. Assigns `rid = ridCounter.incrementAndGet()`, registers a `CompletableDeferred`, serializes via Moshi, sends frame.
  3. Wraps `deferred.await()` in `withTimeoutOrNull(10_000L)` (matching `public/js/core/net.js:80-83`).
  4. Removes `rid` in `finally` to prevent leaks.
  5. On socket close/failure, fails all in-flight `pendingAcks` with `CONNECTION_LOST`.
- **Duplicate action guard:** The repository exposes `isActionInFlight: StateFlow<Boolean>` or per-action mutex so double-tapping `Create`, `Join`, `Play`, or `Draw` never submits duplicate intents.

---

## 5.DTO-to-Domain Mapping (`UnoDtoMapper.kt`)

| Server DTO Value | Phase 1 Domain Model | Notes |
|---|---|---|
| `"red" / "yellow" / "green" / "blue" / "wild"` | `CardColor.RED / YELLOW / GREEN / BLUE / WILD` | Unknown string falls back safely with logged warning |
| `"0".."9"` | `CardValue.ZERO..NINE` | Direct map |
| `"skip" / "reverse" / "draw2"` | `CardValue.SKIP / REVERSE / DRAW_TWO` | Direct map |
| `"wild" / "wild4"` | `CardValue.WILD / WILD_DRAW_FOUR` | Direct map |
| `direction: 1 / -1` | `PlayDirection.CLOCKWISE / COUNTER_CLOCKWISE` | Direct map |
| `phase: "LOBBY".."GAME_END"` | New `RoomPhase` enum | Drives navigation transitions cleanly |
| `avatar: "fox".."owl"` | `AvatarBadgeIcon` + color pair | Bidirectional map between Phase 1's 8 icons and 8 server avatar IDs (or expand UI picker to all 12) |
| `pending: { type: "challenge", ... }` | `PendingPenalty.DrawFour(4, offenderName, canChallenge = true)` | Driven exclusively by server `actions.canChallenge` |
| `pending: { type: "chooseColor", ... }` | `showWildColorPicker = true` (starter Wild mode) | Distinct from local inline Wild color selection before sending `play` |
| `actions.playable: List<String>` | `playableCardIds: Set<String>` | **Server is authoritative** — do not recompute client-side in online mode |
| `unoVulnerableId` | `player.isCatchable = (player.id == unoVulnerableId && youId != unoVulnerableId)` | Driven by `actions.canCatch` |
| `reveal` event | New `RevealedHandState(offenderName, cards)` | Shown privately in a modal overlay on the challenger's device |

---

## 6. How Existing ViewModels Consume Real Server State

Both `LobbyViewModel` and `GameViewModel` keep their **existing public `StateFlow` types** (`LobbyUiState`, `GameTableUiState`) and screen signatures wherever possible:

1. **Constructor Injection via `ViewModelProvider.Factory` (or `AppContainer`):**
   - Default constructor uses `MockUnoRepository` (keeps existing Robolectric tests & Compose previews working without changing a line).
   - Online mode injects `RemoteUnoRepository`.
2. **`LobbyViewModel`:**
   - Collects `repository.roomSnapshot` (`Flow<RoomSnapshotDto>`) and maps `players`, `settings`, `code`, `hostId`, `phase` into `LobbyUiState`.
   - `createRoom()` calls `repository.createRoom(name, avatar, maxPlayers)`.
   - `tryJoinRoom()` calls `repository.joinRoom(name, avatar, code)`.
   - `toggleLocalReady()` calls `repository.setReady(!isReady)`.
   - `addDemoPlayer()` calls `repository.addBot()` in online mode (and `MockGameData` in mock mode).
   - `startGame()` calls `repository.startGame()`.
3. **`GameViewModel`:**
   - Collects `repository.roomSnapshot` + `repository.serverEvents` (`SharedFlow<ServerEventDto>`).
   - `playCard(card)`:
     - Regular card → calls `repository.play(card.id, null)`.
     - Wild / Wild+4 → opens `WildColorOverlay` locally; `selectWildColor(color)` sends **either**:
       - `repository.play(pendingWildCard.id, color)` (normal Wild played from hand), OR
       - `repository.chooseColor(color)` (when `server.actions.mustChooseColor == true` for a Wild starter card).
   - `drawCard()` → `repository.draw()`.
   - `passTurn()` → `repository.pass()` (new method added in Phase 2 implementation).
   - `callUno()` → `repository.callUno()`.
   - `catchOpponent(targetId)` → `repository.catchUno(targetId)`.
   - `challengeDrawFour()` → `repository.challenge()`.
   - `acceptDrawPenalty()` → `repository.accept()`.
   - Maps `actions.canChallenge`, `actions.canDraw`, `actions.canPass`, `actions.playable`, `actions.canCatch`, `actions.mustChooseColor` directly from server state.
4. **Error Propagation:**
   - Server `ack` errors (`{ ok: false, error: { code, message } }`) emit onto a `SharedFlow<UiError>` collected by the active screen to show a SnackBar/toast with no optimistic state corruption.
5. **Clock Synchronization:**
   - `clockOffsetMs` updated from every `pong` (`serverNow - localNow + rtt/2`) and `state.serverNow`.
   - UI computes remaining turn time from `(turnEndsAt - (System.currentTimeMillis() + clockOffsetMs))` using a lightweight 250ms ticker only while `phase == PLAYING && turnEndsAt != null`.

---

## 7. Security & Hygiene Notes

- **No hardcoded credentials or unverified production URLs:** Inject dev/prod server URL via `Settings` or `BuildConfig` / `.env` when a real deployment exists.
- **Input validation:** Validate `displayName` (`1..16` chars after trim) and `roomCode` (`5` chars from allowed alphabet) client-side before sending, while trusting server validation as final.
- **No logging of session tokens** in release builds (`HttpLoggingInterceptor` never logs raw WS `token` payloads).
- **Cleartext safety:** Use `wss://` in release builds; restrict any `ws://` cleartext exception strictly to `app/src/debug/res/xml/network_security_config.xml`.
