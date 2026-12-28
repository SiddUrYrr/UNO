# Original Backend Protocol — `jackerle/uno`

> **Source Repository:** `https://github.com/jackerle/uno`  
> **Inspected Commit:** `993781e6f26e7e06d4e12eb4efa4590361180251` (`master`, 2026-10-04)  
> **Verification Status:** Verified directly from cloned repository source files. No protocol fields, message names, or payloads have been invented.

---

## 1. Transport & Endpoint

| Property | Value | Source |
|---|---|---|
| Transport | **Raw WebSocket** via Node.js `ws` package (`^8.18.0`) — **NOT Socket.IO** | `package.json`, `server/index.js:7,59` |
| WebSocket Path | `/ws` (`ws://<host>:<port>/ws` or `wss://<host>/ws`) | `server/index.js:59`, `public/js/core/net.js:24-25` |
| Default Server Port | `process.env.PORT \|\| 3000` | `server/index.js:104` |
| Max Frame Payload | `4096` bytes (`4 * 1024`) | `server/index.js:59` |
| Data Format | UTF-8 JSON objects; client messages MUST have string field `t` | `server/index.js:75-79` |
| HTTP Health Check | `GET /health` → `200 OK` JSON `{ "ok": true, "rooms": <number> }` | `server/index.js:52-55` |
| Static Fallback | SPA served from `public/`; invite link query param `/?room=<CODE>` | `server/index.js:25-47`, `public/js/main.js:18-22` |

### Rate Limiting & Heartbeat

- **Per-socket token bucket (`server/index.js:63,66-71`):** Sustained **20 msg/s**, burst **40**. Excess messages are **silently dropped** (no error `ack` is sent).
- **WebSocket protocol Ping/Pong (`server/index.js:62-64,87-96`):** Server sends a standard RFC 6455 `ping` frame every **10,000 ms**. If no `pong` arrives before the next interval, the server calls `ws.terminate()`. (OkHttp WebSocket answers RFC 6455 `ping` frames automatically when configured with `pingInterval` or default pong handling.)
- **Application-level JSON Ping/Pong (`public/js/core/net.js:34,70-73`, `server/rooms.js:615-616`):** Web client sends `{ "t": "ping", "clientTime": <float ms> }` every **15,000 ms** for clock offset estimation.

---

## 2. Connection Handshake & Message Framing

There is **no HTTP auth handshake, query-string token, or WebSocket subprotocol**. Clients connect directly to `/ws`.

- **Client-to-server request envelope (`public/js/core/net.js:76-86`, `server/rooms.js:610-612`):**
  Every intent message includes `t` (type string) and optionally `rid` (client-generated integer request ID echoed back in `ack`).
- **Server-to-client acknowledgement (`server/rooms.js:612,671-673`):**
  ```json
  { "t": "ack", "rid": 1, "ok": true }
  ```
  Error shape:
  ```json
  { "t": "ack", "rid": 2, "ok": false, "error": { "code": "NOT_YOUR_TURN", "message": "It is not your turn" } }
  ```
- **Client request timeout in web client (`public/js/core/net.js:80-83`):** `10,000 ms` (client synthesizes `{ ok: false, error: { code: "TIMEOUT", ... } }`).
- **Note on invalid JSON / missing `t` (`server/index.js:73-79`):** Silently ignored; no `ack` is returned.

---

## 3. Player Identification & Session Tokens

- **Source:** `server/rooms.js:88-96,558,647-656`
- When a human player executes `create` or `join`, the server generates:
  - `playerId`: `randomBytes(6).toString('hex')` (12 hex characters)
  - `token`: `randomBytes(24).toString('base64url')` (32 URL-safe chars)
- Bots receive `token: null` and are not placed in `manager.sessions`.
- **Name sanitization (`server/rooms.js:34-42`):** Strips control chars, `<`, `>`, collapses whitespace, trims, slices to **16 characters**. Blank name throws `NAME_REQUIRED`.
- **Avatar allowlist (`server/rooms.js:16,44`):**
  `["fox", "panda", "tiger", "lion", "frog", "octopus", "unicorn", "dragon", "alien", "robot", "penguin", "owl"]`.
  Unknown values are silently replaced with a random valid avatar.
- **No accounts / passwords / JWT / OAuth** exist in the backend.

---

## 4. Card, Color & Room Value Formats

- **Source:** `server/engine/cards.js:5-7,28-48`, `server/rooms.js:18-20,45`
- **Card colors:** `"red" | "yellow" | "green" | "blue" | "wild"`
  - Valid chosen colors (for Wild / Wild+4 / `chooseColor`): `"red" | "yellow" | "green" | "blue"`
- **Card values:** `"0" | "1" | "2" | "3" | "4" | "5" | "6" | "7" | "8" | "9" | "skip" | "reverse" | "draw2" | "wild" | "wild4"`
- **Card object:**
  ```json
  { "id": "a3f90c12bd", "color": "red", "value": "draw2" }
  ```
  `id` is `randomBytes(5).toString('hex')` per deck, unique within a round, revealing nothing about card identity (`server/engine/cards.js:12-25`).
- **Room code:** **5 characters** from alphabet `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (excludes `I`, `O`, `0`, `1`). Generated in `server/rooms.js:20,565-571`.
- **Allowed `maxPlayers`:** Integer clamped to `2..8` (default `4`).
- **Allowed `turnTime` (seconds):** `[0, 15, 30, 45, 60]` (`0` = timer off).
- **Allowed `targetScore`:** `[0, 100, 200, 500]` (`0` = single round).
- **Phases (`server/rooms.js:8-14`):** `"LOBBY" | "STARTING" | "PLAYING" | "ROUND_END" | "GAME_END"`

---

## 5. Client-to-Server Messages (Verified)

All verified handlers in `server/rooms.js:614-669` (`RoomManager.handle`), `server/rooms.js:197-263` (`Room.handle`), and `server/rooms.js:266-283` (`Room.gameAction`).

### 5.1 Utility & Session

#### `ping`
- **Source:** `server/rooms.js:615-616`, `public/js/core/net.js:70-73`
```json
{ "t": "ping", "clientTime": 14231.5 }
```
- **Response:** `{ "t": "pong", "rid": null, "serverNow": 1798389236945, "clientTime": 14231.5 }` (echoes `rid` if sent).

#### `create`
- **Source:** `server/rooms.js:618-627`, `public/js/main.js:38`
```json
{ "t": "create", "rid": 1, "name": "Aarav", "avatar": "fox", "maxPlayers": 6 }
```
- Detaches any previous room on this socket first (`server/rooms.js:620`).
- **Ack response:**
```json
{ "t": "ack", "rid": 1, "ok": true, "code": "K7M2P", "playerId": "9f1c2e4a8b0d", "token": "AbCdEf..." }
```
- Also broadcasts `state` with event `{ "type": "joined", "playerId": "9f1c2e4a8b0d" }`.

#### `join`
- **Source:** `server/rooms.js:629-645`, `public/js/main.js:44`
```json
{ "t": "join", "rid": 2, "name": "Maya", "avatar": "panda", "code": "K7M2P" }
```
- `code` is uppercased and stripped of non-alphanumeric chars.
- Only allowed when `room.phase === "LOBBY"` and `!room.isFull` (unless socket is already in that room, in which case it returns the existing credentials).
- **Ack response:** Same shape as `create` (`code`, `playerId`, `token`).

#### `resume`
- **Source:** `server/rooms.js:647-656`, `public/js/main.js:86`
```json
{ "t": "resume", "rid": 3, "token": "AbCdEf..." }
```
- Rebinds the new socket to the existing player seat. If an older socket is still bound to that player, the server sends `{ "t": "replaced" }` to the old socket and closes it with code `4000` (`server/rooms.js:580-589`).
- **Ack response:** `{ "t": "ack", "rid": 3, "ok": true, "code": "K7M2P", "playerId": "...", "token": "..." }`
- Broadcasts `state` with event `{ "type": "reconnected", "playerId": "..." }`.

#### `leave`
- **Source:** `server/rooms.js:658-660`, `public/js/main.js:55`
```json
{ "t": "leave", "rid": 4 }
```
- Removes player from room, deletes session token, returns their hand cards to the bottom of the draw pile if mid-round (`server/engine/game.js:369-397`).

---

### 5.2 Lobby & Match Control

#### `ready`
- **Source:** `server/rooms.js:198-201`, `public/js/components/RoomLobby.js:151`
```json
{ "t": "ready", "rid": 5, "ready": true }
```
- Lobby only. Host is always forced `ready = true` (`server/rooms.js:200`).

#### `settings` *(Host only, Lobby only)*
- **Source:** `server/rooms.js:203-222`, `public/js/components/RoomLobby.js:135-141`
- Partial update; any combination of fields may be passed:
```json
{ "t": "settings", "rid": 6, "maxPlayers": 6, "turnTime": 30, "targetScore": 200 }
```

#### `kick` *(Host only)*
- **Source:** `server/rooms.js:224-229`, `public/js/components/RoomLobby.js:110`
```json
{ "t": "kick", "rid": 7, "playerId": "3d8a1f2c9e01" }
```
- Sends `{ "t": "kicked" }` to the removed player's socket and broadcasts `playerLeft` (`reason: "kicked"`).

#### `addBot` *(Host only, Lobby only)*
- **Source:** `server/rooms.js:231-236`, `public/js/components/RoomLobby.js:123`
```json
{ "t": "addBot", "rid": 8 }
```
- Note: No `removeBot` message exists; host removes a bot using `kick` with the bot's `playerId`.

#### `start` *(Host only, Lobby only)*
- **Source:** `server/rooms.js:238-248`, `public/js/components/RoomLobby.js:148`
```json
{ "t": "start", "rid": 9 }
```
- Requires `players.size >= 2` and all non-host players `ready === true`.
- Resets scores to `0`, enters `STARTING` for `3,800 ms`, then transitions to `PLAYING` and broadcasts `{ "type": "go" }` (`server/rooms.js:294-318`).

#### `nextRound` *(Host only, `ROUND_END` only)*
- **Source:** `server/rooms.js:250-254`, `public/js/components/GameBoard.js:59`
```json
{ "t": "nextRound", "rid": 10 }
```
- Starts the next round; if `< 2` players remain, returns to `LOBBY`.

#### `backToLobby` *(Host only, `ROUND_END` or `GAME_END`)*
- **Source:** `server/rooms.js:256-259`, `public/js/components/GameBoard.js:60`
```json
{ "t": "backToLobby", "rid": 11 }
```

---

### 5.3 Gameplay Actions (`PHASE.PLAYING` only)

All validated in `server/rooms.js:266-283` and `server/engine/game.js`.

#### `play`
- **Source:** `server/rooms.js:268`, `server/engine/game.js:194-264`, `public/js/components/GameBoard.js:640`
- Regular card:
```json
{ "t": "play", "rid": 12, "cardId": "a3f90c12bd" }
```
- Wild or Wild Draw Four (**color MUST be included inline**):
```json
{ "t": "play", "rid": 13, "cardId": "77ab019e4f", "color": "blue" }
```

#### `draw`
- **Source:** `server/rooms.js:269`, `server/engine/game.js:266-279`, `public/js/components/GameBoard.js:578`
```json
{ "t": "draw", "rid": 14 }
```
- Draws 1 card. If it matches the discard pile, `drawnCardId` is set so the player may `play` that card or `pass`. Otherwise the server auto-passes to the next seat.

#### `pass`
- **Source:** `server/rooms.js:270`, `server/engine/game.js:281-287`, `public/js/components/GameBoard.js:169`
```json
{ "t": "pass", "rid": 15 }
```
- Valid only when `drawnCardId` is set (after drawing a playable card).

#### `uno`
- **Source:** `server/rooms.js:271`, `server/engine/game.js:289-298`, `public/js/components/GameBoard.js:590`
```json
{ "t": "uno", "rid": 16 }
```
- Allowed either when holding **1 card** OR as a **pre-call** holding **2 cards** on your turn with at least 1 playable card and no pending action.

#### `catch`
- **Source:** `server/rooms.js:272`, `server/engine/game.js:300-308`, `public/js/components/GameBoard.js:600`
```json
{ "t": "catch", "rid": 17, "targetId": "9f1c2e4a8b0d" }
```
- Catches `unoVulnerableId` for `+2` penalty cards. Window closes when another player takes an action (`noteAction`, `server/engine/game.js:98-100`).

#### `challenge`
- **Source:** `server/rooms.js:273`, `server/engine/game.js:310-327`, `public/js/components/GameBoard.js:55`
```json
{ "t": "challenge", "rid": 18 }
```
- Valid only when `pending.type === "challenge"` and `pending.playerId === youId`.
- Server sends a **private `reveal` event** containing the offender's hand **only to the challenger** (`server/rooms.js:48`, `server/engine/game.js:316`).
- If illegal (`!wasLegal`): offender draws 4; challenger keeps turn (`turnKey++`).
- If legal (`wasLegal`): challenger draws **6** and is skipped.

#### `accept`
- **Source:** `server/rooms.js:274`, `server/engine/game.js:329-336`, `public/js/components/GameBoard.js:56`
```json
{ "t": "accept", "rid": 19 }
```
- Declines the +4 challenge; target draws 4 cards and is skipped.

#### `chooseColor`
- **Source:** `server/rooms.js:275`, `server/engine/game.js:338-345`, `public/js/components/GameBoard.js:489`
```json
{ "t": "chooseColor", "rid": 20, "color": "green" }
```
- **Only** used when the **starter card** flipped at round start is a `wild` card (`pending.type === "chooseColor"`). Playing a Wild card from hand uses `color` inline inside `play`.

---

## 6. Server-to-Client Messages (Verified)

| Message `t` | Source | Description |
|---|---|---|
| `ack` | `server/rooms.js:612` | Request acknowledgement (`rid`, `ok`, optional payload or `error`) |
| `pong` | `server/rooms.js:616` | Reply to `ping` (`rid`, `serverNow`, `clientTime`) |
| `state` | `server/rooms.js:540` | Full personalized snapshot (`state`) + sanitized `events` array |
| `kicked` | `server/rooms.js:111` | Sent immediately before detaching a kicked player |
| `replaced` | `server/rooms.js:582` | Sent to old socket when same session token resumes elsewhere (closed with code `4000`) |

### Example `state` Message (During `PLAYING`)
Derived directly from `Room.viewFor(viewerId)` (`server/rooms.js:468-533`):

```json
{
  "t": "state",
  "state": {
    "code": "K7M2P",
    "phase": "PLAYING",
    "hostId": "9f1c2e4a8b0d",
    "youId": "9f1c2e4a8b0d",
    "settings": { "maxPlayers": 4, "turnTime": 30, "targetScore": 200 },
    "round": 1,
    "serverNow": 1798389236945,
    "startsAt": null,
    "version": 14,
    "players": [
      {
        "id": "9f1c2e4a8b0d",
        "name": "Aarav",
        "avatar": "fox",
        "isBot": false,
        "connected": true,
        "ready": true,
        "isHost": true,
        "score": 0,
        "cardCount": 6,
        "unoCalled": false
      },
      {
        "id": "3d8a1f2c9e01",
        "name": "Maya",
        "avatar": "panda",
        "isBot": false,
        "connected": true,
        "ready": true,
        "isHost": false,
        "score": 0,
        "cardCount": 4,
        "unoCalled": false
      }
    ],
    "log": [
      { "type": "play", "playerId": "3d8a1f2c9e01", "card": { "id": "b1c2d3e4f5", "color": "red", "value": "5" }, "color": "red", "at": 1798389234000 }
    ],
    "roundResult": null,
    "game": {
      "order": ["9f1c2e4a8b0d", "3d8a1f2c9e01"],
      "currentPlayerId": "9f1c2e4a8b0d",
      "direction": 1,
      "currentColor": "red",
      "topCard": { "id": "b1c2d3e4f5", "color": "red", "value": "5" },
      "discardTail": [{ "id": "b1c2d3e4f5", "color": "red", "value": "5" }],
      "discardCount": 3,
      "drawCount": 95,
      "pending": null,
      "unoVulnerableId": null,
      "turnEndsAt": 1798389266945,
      "turnDuration": 30000,
      "drawnCardId": null,
      "winnerId": null
    },
    "hand": [
      { "id": "a3f90c12bd", "color": "red", "value": "draw2" }
    ],
    "actions": {
      "isMyTurn": true,
      "playable": ["a3f90c12bd"],
      "canDraw": true,
      "canPass": false,
      "canCallUno": false,
      "canChallenge": false,
      "mustChooseColor": false,
      "canCatch": false
    }
  },
  "events": [
    { "type": "play", "playerId": "3d8a1f2c9e01", "card": { "id": "b1c2d3e4f5", "color": "red", "value": "5" }, "color": "red" },
    { "type": "turn", "playerId": "9f1c2e4a8b0d" }
  ]
}
```

### Example `roundResult` (When `phase` is `ROUND_END` or `GAME_END`)
Source: `server/rooms.js:328-341`.

```json
{
  "winnerId": "9f1c2e4a8b0d",
  "winnerName": "Aarav",
  "points": 70,
  "reason": "empty_hand",
  "targetScore": 200,
  "gameOver": false,
  "standings": [
    { "id": "9f1c2e4a8b0d", "name": "Aarav", "avatar": "fox", "score": 70, "cards": [], "handPoints": 0 },
    { "id": "3d8a1f2c9e01", "name": "Maya", "avatar": "panda", "score": 0, "cards": [{ "id": "aa11bb22cc", "color": "wild", "value": "wild" }, { "id": "dd33ee44ff", "color": "blue", "value": "skip" }], "handPoints": 70 }
  ]
}
```
`reason` values verified in `server/engine/game.js:227,383`: `"empty_hand"` | `"forfeit"`.

### Example `events[]` Types (Verified)

| `event.type` | Fields | Privacy / Source |
|---|---|---|
| `joined` | `playerId?` (`undefined` for `addBot`) | Public · `server/rooms.js:236,625,643` |
| `playerLeft` | `playerId`, `name`, `reason` (`"left"\|"kicked"\|"timeout"`) | Public · `server/rooms.js:114` |
| `disconnected` | `playerId` | Public · `server/rooms.js:175` |
| `reconnected` | `playerId` | Public · `server/rooms.js:182` |
| `host` | `playerId` | Public · `server/rooms.js:160` |
| `lobby` | *(none)* | Public · `server/rooms.js:356` |
| `roundStart` | `round` | Public · `server/rooms.js:306` |
| `deal` | `dealerId`, `handSize`, `starter` | Public · `server/engine/game.js:155` |
| `go` | *(none)* | Public · `server/rooms.js:315` |
| `turn` | `playerId` | Public (not logged) · `server/engine/game.js:84`, `server/rooms.js:461` |
| `play` | `playerId`, `card`, `color` | Public · `server/engine/game.js:214` |
| `draw` | `playerId`, `count`, `reason`, `cards?` | `cards` **stripped** for non-owner (`server/rooms.js:49-52`) |
| `pass` | `playerId` | Public · `server/engine/game.js:276,285` |
| `skip` | `playerId` | Public · `server/engine/game.js:168,173,184,234,239,250,324,334` |
| `reverse` | `direction` (`1` or `-1`) | Public · `server/engine/game.js:177,243` |
| `uno` | `playerId` | Public · `server/engine/game.js:297` |
| `caught` | `playerId`, `by` | Public · `server/engine/game.js:306` |
| `wild4Pending` | `playerId`, `offenderId` | Public · `server/engine/game.js:258` |
| `challenge` | `playerId`, `offenderId`, `success` | Public · `server/engine/game.js:318,322` |
| `reveal` | `to`, `playerId`, `cards` | **Private:** only sent when `e.to === viewerId` (`server/rooms.js:48`), not logged |
| `color` | `playerId`, `color` | Public · `server/engine/game.js:344` |
| `reshuffle` | `count` | Public · `server/engine/game.js:119` |
| `timeout` | `playerId` | Public · `server/engine/game.js:360` |
| `left` | `playerId` | Public · `server/engine/game.js:379` |
| `roundEnd` | `winnerId`, `points`, `reason` | Public · `server/engine/game.js:412` |

`draw.reason` values verified in `server/engine/game.js`: `"draw"`, `"draw2"`, `"wild4"`, `"uno_penalty"`, `"challenge_penalty"`, `"challenge_failed"`.

---

## 7. Server Error Codes (Verified)

All error codes thrown across `server/rooms.js` and `server/engine/game.js`:

- **Session / Room:** `NAME_REQUIRED`, `ROOM_NOT_FOUND`, `ROOM_FULL`, `GAME_STARTED`, `NOT_IN_ROOM`, `SESSION_EXPIRED`, `NOT_HOST`, `NOT_ENOUGH_PLAYERS`, `NOT_READY`, `NOT_STARTED`, `NOT_PLAYING`, `BAD_REQUEST`, `SERVER_ERROR`
- **Engine:** `NOT_IN_GAME`, `ROUND_OVER`, `NOT_YOUR_TURN`, `PENDING_ACTION`, `NOT_IN_HAND`, `MUST_PLAY_DRAWN`, `INVALID_MOVE`, `COLOR_REQUIRED`, `ALREADY_DREW`, `CANNOT_PASS`, `CANNOT_UNO`, `ALREADY_CALLED`, `CANNOT_CATCH`, `NO_PENDING`

---

## 8. Unsupported / Unverified Features Relative to Phase 1 UI

| Feature in Phase 1 Android UI | Backend Support in `jackerle/uno` |
|---|---|
| Public room browser / matchmaking (`Play Online`) | **Not supported** — no room listing endpoint or quick-match queue |
| Room name string | **Not supported** — rooms only have 5-char `code` |
| Private / Public room toggle | **Not supported** |
| Stack `+2` / `+4` house rule | **Not supported** — `+2` draws & skips immediately; `+4` goes to `challenge`/`accept` |
| Jump-In house rule | **Not supported** |
| 7-0 Swap house rule | **Not supported** |
| Offline local Play with Bots | **Not supported** as offline engine (server has online `addBot` inside a room lobby) |
| Deployed public server URL | **Unverified / not present** in repository (runs locally on `PORT \|\| 3000`) |
| Persistent database / accounts / stats | **Not supported** — 100% in-memory `Map` state |
