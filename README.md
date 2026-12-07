# CarCore

CarCore turns an Android car monitor / head unit into a customizable automotive
launcher, with a local-only phone remote. No account, no cloud service and no
internet connection are needed for the launcher or the remote.

## What is implemented

- **Launcher shell** — `MainActivity` declares `CATEGORY_HOME`, runs immersive in
  landscape, keeps the screen awake and is selected via *Settings → System → Set
  as home*.
- **Home screen** — modular widgets (clock, status, shortcuts, media, weather
  slot) with a user-defined order, plus an app grid where apps can be pinned.
- **Theme engine** — data-driven `ThemeSpec`; 8 built-in themes (Dark Carbon,
  Racing, Glass, Classic, Minimal, Retro, Space, Persian) and a Custom theme with
  an accent picker. Shapes, typography, clock style, navigation style, wallpaper
  and animation scale all come from the theme.
- **Local server** — hand-written HTTP/1.1 + RFC 6455 WebSocket server on the LAN
  (`ServerSocket`, no third-party server library), served from a foreground
  service. Default port 8787.
- **Secure pairing** — 6-digit single-use code with 5 minute TTL, 5-attempt
  lockout, 256-bit session tokens stored only as SHA-256 hashes, per-device
  revocation and permission scopes (`media, navigation, apps, themes, remote,
  system`; `system` is never granted by default).
- **Command system** — every command is an enum entry with a wire name, category
  and permission scope; incoming commands are validated against the registry.
- **Phone web remote** — served from the APK assets at `/`. Three modes:
  touchpad (move, click, right click, double click, drag, scroll), keyboard
  (text + keys + modifiers) and the **44-button TV remote** rendered from
  `/api/remote-buttons` so the page can never drift from the unit.
- **Android input** — accessibility service for gestures and global actions
  (home/back/notifications), a CarCore input method for text and hardware keys,
  `AudioManager` for volume/media keys, real intents for navigation/phone/voice/
  settings.
- **Settings + diagnostics** — theme and layout editing, port/unit name, server
  automation, accessibility/IME setup shortcuts, live server state, last command
  and result, and an in-memory event log.
- **Tests** — 47 JVM tests: command registry (44 buttons), protocol codec,
  pairing (TTL, lockout, revocation, hashing), WebSocket frame codec, token
  bucket and a real end-to-end server test (HTTP pair → WebSocket auth → command
  → permission denial → revoke).

## Build

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Requires JDK 17 and Android SDK 34 (`local.properties` with `sdk.dir`). CI runs
the same two commands on every push (`.github/workflows/android.yml`).

## Using the phone remote

1. Install the APK on the head unit and set CarCore as the home app.
2. Connect the head unit and phone to the same Wi-Fi network.
3. CarCore → **Remote** → *Local server* on → **New code**. The screen shows the
   address (`http://<unit-ip>:8787`) and a 6-digit code.
4. Open that address on the phone, enter the code, pair once. The token is kept
   on the phone; later visits reconnect automatically.
5. For mouse/keyboard modes enable **CarCore Remote Input** (accessibility) and
   select **CarCore Keyboard** as the input method on the head unit. The Remote
   screen links to both settings.

## Layout

```
app/src/main/java/com/carcore/
  commands/        CommandId, permissions, registry, 44-button layout
  remote/          protocol, pairing, server (HTTP + WebSocket), input bridge
  service/         foreground server service, accessibility, input method
  theme/           ThemeSpec, ThemeCatalog, ThemeManager
  ui/              Compose launcher: home, apps, remote, settings, diagnostics
  core/            runtime wiring, app repository, network info, event log
  storage/         preferences
app/src/main/assets/remote/index.html   phone web remote
docs/PROTOCOL.md                        wire protocol reference
PROJECT_CC_STATUS.txt                   multi-agent handoff state
```

## Project CC

Every agent reads `PROJECT_CC_STATUS.txt` first and updates it before finishing.
That file is the source of truth for what is done, what was tested and what is
still missing.
