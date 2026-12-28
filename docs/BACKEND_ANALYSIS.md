# Backend Analysis & Compatibility Review — `jackerle/uno`

> **Source Repository:** `https://github.com/jackerle/uno` (commit `993781e6f26e7e06d4e12eb4efa4590361180251`)

---

## 1. Repository File Map

| File | Responsibility |
|---|---|
| `package.json` | ESM Node.js `>=20` project (`uno-online` v1.0.0), single runtime dependency: `ws: ^8.18.0`. Scripts: `start`, `dev`, `test`. |
| `server/index.js` | HTTP static file server (`public/`), `GET /health` endpoint, `WebSocketServer` mounted at `/ws` (`maxPayload: 4096`), token-bucket rate limiter (20/s, burst 40), 10s WS ping/pong heartbeat. |
| `server/rooms.js` | `RoomManager` (in-memory `rooms` & `sessions` Maps), `Room` lifecycle (`LOBBY → STARTING → PLAYING → ROUND_END → GAME_END`), timers, host transfer, reconnect/replace, bots, event sanitization, and `viewFor(viewerId)` snapshot builder. |
| `server/engine/cards.js` | Pure 108-card deck builder with random 10-hex-char IDs, `crypto.randomInt` Fisher–Yates shuffle, matching rules, official scoring (`0–9` face, Skip/Reverse/`+2` = 20, Wild/`+4` = 50). |
| `server/engine/game.js` | Server-authoritative round engine (`Game`): deal, starter effects, turns, Skip/Reverse/Draw Two/Wild/Wild Draw Four, +4 challenge & private reveal, draw-then-play-or-pass, UNO pre-call/catch, reshuffle, auto-timeout, mid-round leave. |
| `server/bot.js` | Server-side bot (`decideBotMove`) using the exact same validated `Game` methods as humans. |
| `public/js/core/net.js` | WebSocket client (`Connection`): `rid` request/ack map (10s timeout), 15s JSON `ping`, exponential backoff reconnect (`min(5000, 400 * 2^retry) + jitter`). |
| `public/js/main.js` | Web app bootstrap: `sessionStorage` token restore via `resume`, `state` routing, `kicked` / `replaced` handling. |
| `public/js/components/RoomLobby.js` | Calls `ready`, `settings`, `kick`, `addBot`, `start`. |
| `public/js/components/GameBoard.js` | Calls `play`, `draw`, `pass`, `uno`, `catch`, `challenge`, `accept`, `chooseColor`, `nextRound`, `backToLobby`. |
| `test/engine.test.js`, `test/multiplayer.test.js` | Unit engine tests and end-to-end WS tests (`node --test`). |

---

## 2. Authoritative Server Rules & Subtle Behaviors

1. **Wild Draw Four starter card:** Returned to deck and reshuffled (`server/engine/game.js:148-153`).
2. **Regular Wild starter card:** First player to dealer's left receives `pending: { type: 'chooseColor', playerId }` and must send `chooseColor` (`server/engine/game.js:159-164`).
3. **Wild played from hand:** Chosen color **must** be passed inline inside `play` (`server/engine/game.js:203`). There is no separate `chooseColor` step.
4. **2-player Reverse:** Acts as Skip (`server/engine/game.js:172-174,238-240`).
5. **Draw Two (`draw2`):** Immediately forces next seat to draw 2 cards and skips them — **no stacking** (`server/engine/game.js:247-253`).
6. **Wild Draw Four (`wild4`):** Sets `pending = challenge`; next seat chooses `challenge` or `accept`. Legal +4 played means challenger draws **6** and is skipped; illegal +4 means offender draws **4** and challenger takes a normal turn (`server/engine/game.js:254-260,310-336`).
7. **Final card `+2` / `+4`:** Still deals 2 or 4 cards to the next player before computing winner points (`server/engine/game.js:223-229`).
8. **Draw-then-play-or-pass:** Drawing a matching card leaves the turn open with `drawnCardId` set; player can only play that exact card or `pass` (`server/engine/game.js:201,272-278`).
9. **UNO catch window:** Closes as soon as any player other than the vulnerable player performs an action (`noteAction`, `server/engine/game.js:98-100`).
10. **Mid-round disconnect pause:** If zero humans remain connected during `PLAYING`, the turn timer pauses and stores remaining ms so reconnecting cannot reset the clock (`server/rooms.js:371-392`).

---

## 3. Compatibility Review (Android Client Readiness)

### 3.1 Player Limits
- **Server limit:** Strictly `2..8` players (`clampPlayers`, `server/rooms.js:45`).
- **Android Phase 1 match:** Already enforces `2..8` players. **Compatible.**

### 3.2 Private Player Hand Isolation & Security
- `viewFor(viewerId)` (`server/rooms.js:468-533`) sends **only** `viewerId`'s own `hand` and `drawnCardId`. Other players only expose `cardCount` and `unoCalled`.
- `sanitizeEvent` (`server/rooms.js:47-54`):
  - `reveal` is delivered **only** when `e.to === viewerId` and excluded from `log`.
  - `draw` strips the `cards` array for non-owners.
  - `pending.wasLegal` is **never** serialized in `view.game.pending` (`server/rooms.js:514`).
- `pushLog` (`server/rooms.js:458-466`) excludes `reveal` and `turn`, and strips `cards` from `draw`.
- `roundResult.standings` intentionally reveals all remaining hands at `ROUND_END` / `GAME_END` (`server/rooms.js:337`).
- Card IDs are random per round, preventing inference.
- **Finding:** Private hand isolation is **sound**.

### 3.3 Session Persistence
- Server holds `rooms` and `sessions` **purely in process memory** (`server/rooms.js:557-558`). A server restart immediately invalidates all rooms and tokens (`SESSION_EXPIRED`).
- Android client should persist `{ token, code }` in `DataStore` or `EncryptedSharedPreferences` (surviving process death), **not** just ViewModel memory. Note: `resume` succeeds only while the room has not been deleted (`roomIdleMs = 10 min`, `lobbyDropMs = 60s` when in `LOBBY`).

### 3.4 Duplicate Actions & Idempotency
- **`rid` is NOT deduplicated on the server.** It is purely echoed back in `ack` (`server/rooms.js:611-612`).
- Double-taps on `play`, `draw`, `uno`, `catch`, `challenge`, or `accept` rely on state guards (`NOT_IN_HAND`, `ALREADY_DREW`, `ALREADY_CALLED`, `CANNOT_CATCH`, `NO_PENDING`).
- **Exception:** `create` is **not** idempotent! Sending `create` twice creates two rooms and detaches the first. The Android repository must disable/guard in-flight `create` / `join` / `play` actions while awaiting `ack`.

### 3.5 Disconnection & Reconnection Handling
- Server detects dead sockets via 10s RFC 6455 `ping` frames (`server/index.js:87-96`) and closes stale sockets with `ws.terminate()`.
- **Timers (`server/rooms.js:22-30`):**
  - `lobbyDropMs`: `60_000` ms (disconnected lobby player kicked)
  - `hostTransferMs`: `30_000` ms (host role moves to another connected human)
  - `roomIdleMs`: `600_000` ms (10 min with zero connected humans deletes room)
  - `disconnectedTurnMs`: `20_000` ms (auto-plays if `turnTime === 0` and actor is offline)
- Multiple devices with same token: new socket triggers `{ t: "replaced" }` + close code `4000` on old socket (`server/rooms.js:581-585`). Android **must not** auto-reconnect after receiving `replaced` or `kicked`.

### 3.6 Game State Synchronization
- Every mutation emits a **complete personalized snapshot** (`t: "state"`) with a monotonically increasing `version` (`server/rooms.js:535-542`).
- Clients should treat `state` as authoritative (overwrite local state whenever `state.version >= currentVersion`), and use `events[]` purely for animations, toasts, and sound triggers.
- `serverNow` is included in every `state` and `pong`; clients must compute `clockOffset = serverNow - localNow` (smoothed with RTT/2 on `pong`) to render accurate `turnEndsAt` countdowns.

### 3.7 Android Background Restrictions
- Android Doze / App Standby and process backgrounding can suspend or drop idle TCP/WebSocket sockets within seconds to minutes.
- **Implications:**
  1. If the user switches apps during a lobby (`> 60s`), the server drops them (`timeout`).
  2. If the user switches apps while playing (`> 30s` as host), host role transfers to another player.
  3. On `Lifecycle.Event.ON_STOP`, gracefully disconnect or expect drop; on `ON_START`, reconnect and immediately send `resume` if a saved token exists.
  4. Do **not** hold a permanent Foreground Service just for a casual card game (poor battery UX and Google Play foreground-service policy scrutiny). Reconnect-on-resume is the right Android pattern.
- **Cleartext HTTP (`ws://`) restriction:** Android 9+ blocks cleartext `ws://` traffic by default unless either:
  - Production server uses **`wss://` (TLS)** *(recommended)*, OR
  - Debug build uses a `network_security_config.xml` explicitly allowing cleartext only for dev hosts (`10.0.2.2`, `localhost`, LAN IP).

### 3.8 UI-to-Server Gaps Requiring Small Phase 2 Decisions
1. Room code input: server uses **5-char** codes; Phase 1 `JoinRoomScreen` validates `4..8`. Narrow to `5` (or keep `4..8` defensively) when connected to this backend.
2. `GameTableScreen` currently renders a `+2` stacking overlay (`DrawPenaltyOverlay`), whereas `jackerle/uno` applies `+2` automatically with **no** stacking decision. `+4` has `challenge` / `accept` (no stacking).
3. `GameTableScreen` needs a **Pass** button when `state.actions.canPass == true` (after drawing a playable card) and a **Reveal Hand** dialog for private `reveal` events after challenging a `+4`.
4. `CreateRoomScreen` has `roomName`, `isPrivate`, `stackDrawCards`, `jumpInEnabled`, `sevenZeroSwap` — none of which exist on `jackerle/uno`. Those should either be hidden in online mode or sent only if you extend the backend later.
5. `LobbyScreen` needs `targetScore` (`0 / 100 / 200 / 500`), `Add Bot`, and host `Kick` controls to match the real server.
6. Avatar mapping: map our 8 Phase 1 `AvatarBadgeIcon` values bijectively to 8 of the server's 12 avatar strings (or expand to all 12).
