# RuneLite for the local tsps server

Local tooling (never pushed) that starts RuneLite against the tsps server in `X:\Development\tsps`.
It uses the route tsps itself maintains:

```
RuneLite 1.13.7 (rev 242 client) -- RSProx 1.0.5 (127.0.0.1:43701) -- runelite-gateway (43595) -- tsps (WebSocket 43594)
```

RuneLite itself is unmodified. RSProx patches the client at launch (its own RSA key and the
local jav_config), the gateway translates the OSRS protocol into tsps's WebSocket protocol.
No RuneLite fork was needed.

## Start

`X:\Development\tsps\start-runelite.cmd` (calls `start-runelite.ps1` here). It starts the tsps
server and the gateway in their own windows if they aren't running, writes the RSProx target
from the gateway's key, and launches RuneLite. `-Gui` opens the RSProx window instead (target
`tsps`, client RuneLite, Launch). `-NoLaunch` only checks the setup. `-NoTestPanel` starts RuneLite without the TSPS Test Panel plugin.

## What is here

| Path | What |
| --- | --- |
| `start-runelite.ps1` | the start script |
| `launch/src/TspsLaunch.java` | starts RSProx without its window and launches one RuneLite session, as the RSProx GUI's Launch button does; exits when RuneLite closes |
| `rsprox/` | RSProx 1.0.5 jars (`lib/`, not committed) with their `bootstrap.json` hashes and MIT licence |
| `home/` | `user.home` for RSProx and RuneLite (`home/.runelite`, `home/.rsprox`): the normal `%USERPROFILE%\.runelite` is never used. The client RSProx patches keeps its settings, profiles, cache and side-loaded plugins in `home/.rlcustom`; the RuneLite launcher's jars and logs are in `home/.runelite`. Not committed |
| `testpanel-plugin/` | the TSPS Test Panel RuneLite plugin (below); its `build/` is not committed |
| `verify/` | verification tools only, never needed to play: `HiddenRun.cs` (runs a command on a hidden Windows desktop), `VerifyAgent.java` (logs game state and saves screenshots from inside the client), `verify-run.sh`, and a JDK copy without its sound library (`jdk-silent`, not committed) |

## TSPS Test Panel plugin

`testpanel-plugin/` is a small RuneLite plugin that brings the server's developer test panel
(`::test`, Ctrl+. in the browser client) into RuneLite. The server's panel is a custom interface
the official cache doesn't have, so it can't open in RuneLite; this one is a RuneLite sidebar
panel with the same sections and buttons (Echo bosses, Echo items, Character, Relics, Masteries,
Jump to) and a search box.

- `Ctrl+.` (with the game focused, or in the panel's search box) opens and closes the panel;
  `Ctrl+Shift+.` sends `::test menu` (the server's chatbox menus). Both keys, and the gap between
  the two commands of a jump button (600 ms), are in the plugin's RuneLite settings.
- A button sends its command(s) as the player, as if typed: the plugin runs the client's own
  chat-send script (`ScriptID.CHAT_SEND`, 5517, public chat) on the client thread with packets
  allowed, as RuneLite's `ChatInputManager` does. The gateway passes `::` public chat to tsps,
  whose chat path runs it as a command, so rank checks and replies are the typed ones. Nothing is
  sent while logged out. Sending chat from a plugin is against the RuneLite Plugin Hub's rules and
  Jagex's third-party client rules: this plugin is for the local tsps server only and must never
  be submitted to the Hub or used on the official game.
- Not shown: the server panel's per-player labels (kills, "picked", current tier). The crop
  circle's "go to it" button needs the circle's current spot, which only the server knows: the
  plugin has "say where it is" (`::cropcircle`) instead.

How it is loaded: RSProx launches RuneLite with `--developer-mode` and its patched client accepts
that without `-ea`, so RuneLite side-loads every jar in `home/.rlcustom/sideloaded-plugins`, once,
at start (`PluginManager.loadSideLoadPlugins`). `start-runelite.ps1` copies
`testpanel-plugin/build/libs/tsps-testpanel-1.0.jar` there as `tsps-testpanel.jar` at every start
(`-NoTestPanel` removes it). A RuneLite that is already running doesn't pick it up: close it and
start again. The plugin is listed in RuneLite's plugin list as "TSPS Test Panel".

Build (JDK 21, Gradle wrapper; downloads RuneLite 1.13.7 from repo.runelite.net the first time):

```
cd X:\Development\tsps-runelite\testpanel-plugin
gradlew.bat --no-daemon build
```

The buttons come from `src/main/resources/net/tsps/testpanel/test-panel.json`, generated from the
server's `plugins/modes/echobosses/TestPanel.EchoBosses.js` and the league data it reads (only
reads the server's files). After those change: `node tools/generate-buttons.js` (optional
arguments: the tsps folder, the league type; default the league in `world.local.json`), then build
again and restart RuneLite.

## Downloads

- RSProx 1.0.5 jars: from `cdn.rsprox.net` (copied from `X:\Development\research\rsprox\tool`, sha256 checked against `bootstrap.json`).
- On first launch RSProx fetches its RuneLite launcher from `cdn.rsprox.net` (signature checked), the rev-242 RuneLite bootstrap from `raw.githubusercontent.com/runelite/static.runelite.net` (commit 44526f62), and RuneLite fetches its jars from `repo.runelite.net`. All land in `home/`.

## Licences

RSProx is MIT (`rsprox/LICENSE-RSProx.txt`). RuneLite is BSD-2 and is downloaded unmodified.
