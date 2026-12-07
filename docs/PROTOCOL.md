# CarCore local protocol (v1)

CarCore exposes one local server on the head unit. Everything below runs over the
LAN: no cloud service, no account and no internet connection is involved.

- Default port: **8787** (configurable in Settings → Remote server).
- Transport: HTTP/1.1 for discovery and pairing, one WebSocket per phone for
  input and results.
- Encoding: JSON objects, UTF-8.
- Version: `PROTOCOL_VERSION = 1`. Breaking changes bump this number; wire names
  in `CommandId` are stable identifiers.

## HTTP endpoints

| Method | Path                  | Auth        | Purpose |
|--------|-----------------------|-------------|---------|
| GET    | `/`                   | none        | Phone web remote (the page served from the APK assets). |
| GET    | `/api/info`           | none        | `{name, protocol, pairingOpen, pairedDevices, remotePath}`. |
| POST   | `/api/pair`           | pairing code| `{code, deviceName, deviceId?}` → `{token, deviceId, deviceName, permissions}`. |
| GET    | `/api/status`         | Bearer token| `{unitName, protocol, clients, pairedDevices, theme, uptimeMs}`. |
| GET    | `/api/remote-buttons` | none        | `{columns, count, permissions, buttons[]}`; `count` is always 44. |

Errors always use `{ "type": "error", "code": "...", "message": "..." }` with an
appropriate HTTP status (400, 401, 403, 404, 429).

## WebSocket

`GET /ws` with `Upgrade: websocket`. Messages are text frames, maximum 128 KiB.
A client may send at most ~60 messages per burst (token bucket, refills at 30/s);
excess messages are dropped without a reply. Idle connections are closed after
90 seconds; send `ping` to keep the session alive.

### Authenticate first

```json
{"type":"hello","token":"<64 hex chars>","deviceId":"dev_..."}
```
Reply:
```json
{"type":"ready","protocol":1,"unitName":"CARCORE","deviceId":"...","deviceName":"...",
 "permissions":["media","navigation","apps","themes","remote"],"theme":"dark_carbon"}
```

A phone can also pair over the socket:
```json
{"type":"pair","code":"424242","deviceName":"Mahan's Phone"}
```
→ `{"type":"paired", "token":"...", ...}`.

Unauthenticated sessions may only `hello`, `pair` and `ping`. Any other message
gets `{"type":"error","code":"unauthorized", ...}`.

Server closes with code `4001` (unknown/revoked session) or `4003` (device
removed while connected).

### Commands

```json
{"type":"command","id":"r1","command":"VOL_UP"}
```
Every command must exist in the command registry and the paired device must hold
the command's permission scope. Reply:
```json
{"type":"result","id":"r1","command":"VOL_UP","status":"ok"}
```
`status` is `ok`, `denied`, `unsupported` or `failed`; `message` explains the
non-`ok` cases (for example missing accessibility or keyboard service).

Permission scopes: `media`, `navigation`, `apps`, `themes`, `remote`, `system`.
Paired devices get everything except `system`; `system` (which gates `POWER`) must
be granted explicitly on the head unit and is revoked by unpairing.

### Mouse (touchpad / keyboard mode 1)

```json
{"type":"mouse","action":"move","dx":0.12,"dy":-0.4}
{"type":"mouse","action":"click"}
{"type":"mouse","action":"right_click"}
{"type":"mouse","action":"double_click"}
{"type":"mouse","action":"scroll","amount":-1}
{"type":"mouse","action":"drag","dx":0.2,"dy":0.1}
```
`dx`/`dy` are relative movement in fractions of the screen edge per step. Mouse
and keyboard messages require the `remote` scope and the CarCore accessibility
service to be enabled.

### Keyboard

```json
{"type":"keyboard","text":"hello"}
{"type":"keyboard","key":"ENTER","modifiers":["CTRL"]}
```
Keys: `ENTER, BACKSPACE, TAB, ESCAPE, DELETE, SPACE, HOME, END, PAGE_UP,
PAGE_DOWN, ARROW_UP, ARROW_DOWN, ARROW_LEFT, ARROW_RIGHT`. Modifiers: `SHIFT,
CTRL, ALT`. Keyboard input requires the CarCore input method to be selected on the
head unit.

### Keep-alive and status

```json
{"type":"ping","t":1733123456789}  →  {"type":"pong","t":1733123456789}
{"type":"status","id":"s1"}      →  {"type":"status","id":"s1","server":{...}}
```

## TV remote

The 44 button definitions live in `TvRemoteLayout.BUTTONS` and are served to the
web remote by `/api/remote-buttons`, so the page cannot drift from the unit.
Each button has `id`, `command`, `glyph`, `label`, `span` and `scope`.

## Security notes

- Pairing codes are 6 digits, valid for 5 minutes, single use, with at most 5
  wrong attempts per minute before a one minute lockout.
- Session tokens are 256-bit random values; only their SHA-256 hash is stored.
- Every command is validated against the registry and the device permissions.
- Every connection is independent; revoking a device closes its session.
