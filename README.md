# RuneLite client for the private server

This starts the normal RuneLite client and points it at one private Old School server
(a friend's, run from his PC) instead of the official game. Windows only. It does not touch
a RuneLite you already have: everything it downloads and saves stays in a `home` folder
inside this one.

Only use this with that server. Never use it, or anything from it, on the official game.

## What you need

- **Java 21** (or newer): <https://adoptium.net/temurin/releases/?version=21>
  (Windows x64, the `.msi` installer, JDK or JRE; keep "Add to PATH" ticked).
- **Tailscale**, which is how your PC reaches the server (see below).
- Nothing else. No build step, no git needed.

## Get it

Either:

- **Download the zip** (easiest): open this repository's
  [Releases](../../releases/latest), download `tsps-runelite-client.zip`, and unzip it
  somewhere you can find again, for example Documents.
- **Or clone**: `git clone https://github.com/jaggywaggy/tsps-runelite-client.git`

Both give the same ready-to-run folder, with the server's address already filled in
(`server-host.txt`).

## Connect to the server's network (once)

1. Install Tailscale (<https://tailscale.com/download>) and sign in with your own free
   account.
2. Accept the device-share invitation link the server's owner sends you.
3. Make sure Tailscale is connected whenever you play.

## Updating to a new version

When the owner says there's a new version (December 2026: the server moved to a newer game
version, so the old folder can no longer log in):

1. Close RuneLite.
2. Download the new `tsps-runelite-client.zip` from [Releases](../../releases/latest) and unzip
   it to a new folder.
3. Move the `home` folder from your old folder into the new one. That keeps your RuneLite
   settings, plugins and layout.
4. Double-click `start.cmd` in the new folder. The first start downloads the new RuneLite and
   game files again, a few minutes in all.
5. Delete the old folder once it works.

## Play

1. Double-click `start.cmd`. A black window opens and stays open while you play.
2. The first start downloads RuneLite and then the game files, a few minutes in all. Later
   starts take seconds.
3. First start only: the game shows Jagex's terms with Accept / Decline. That one is yours
   to answer.
4. Click **Existing User**. The game shows a notice about Jagex Accounts ("The move is
   almost here"): click **Login**.
5. Log in with the username the owner told you, and a password you choose. The first login
   with that name creates the character with that password, so pick one you don't use
   anywhere else and remember it. The name has to be exactly the one you were given; any
   other name is answered with "Invalid username or password".
6. To stop, close RuneLite. The black window closes by itself.

## Task list and kill tracker

After starting, open the **Task Tracker** icon in RuneLite's sidebar. It lists the league's
tasks and ticks them off as you complete them. Nothing to configure. (It is "TSPS League
Tasks" in RuneLite's plugin list, on by default.)

The **blue circle with a white sword** in the sidebar is the kill tracker: every monster
you've killed, bosses first, with a search box. It also draws a crest on skills you've
prestiged. It reads the server over Tailscale, so keep Tailscale on, like for the game. (It
is "TSPS Companion" in RuneLite's plugin list.)

## What works in RuneLite, and what doesn't

Works: login, the map, walking, NPCs and other players, interfaces, banks, shops, trade,
combat and sailing. RuneLite's own plugins run as usual; Plugin Hub plugins have to be
installed again in this copy.

Doesn't: the server's own panels (`::test`, `::teleports`, `::commands` and similar) don't
open in RuneLite, because they are not part of the official game files: type the commands
instead. Features of the server's browser client (quest helper, voice, custom items) are
missing; custom items show as their base item. Two players on one boat isn't done.

RuneLite's Discord plugin is on by default and shows your game status in Discord; you can
turn it off in RuneLite's plugin list.

## If it doesn't work

- **"Java was not found" / "needs Java 21"**: install Java 21 (above), then start again.
- **Cannot connect, or it sits on "Connecting to server"**: usually Tailscale is not
  connected on your PC, the share invitation was not accepted, or the owner's server is
  not running. Check Tailscale first, then ask the owner.
- **The address changed**: the owner will tell you. Open `server-host.txt` in Notepad,
  replace the last line with the new address, save, start again. (Or download the newest
  release.)
- **"Invalid username or password"**: the name isn't the one you were given, or the
  password isn't the one you first used. Seven or eight wrong tries in a row lock you out
  for ten minutes.
- Windows may ask whether to let Java use the network: allow it.

## What it downloads, and from where

- RSProx's RuneLite launcher, from `cdn.rsprox.net`.
- RuneLite itself, from `repo.runelite.net` (its version list comes from
  `raw.githubusercontent.com/runelite/static.runelite.net`).
- The game files, from the server.

## What is in here

| Path | What it is |
| --- | --- |
| `start.cmd` | what you run |
| `server-host.txt` | the server's address |
| `gateway-modulus.txt` | the server's public login key (not a secret) |
| `config/` | two small settings files for the game client |
| `launch/` | the small program `start.cmd` runs (`classes/`, source in `src/`) |
| `plugins/` | the server's RuneLite plugins, which `start.cmd` copies into `home/` at each start: the task list, "TSPS League Tasks" (`tsps-tasktracker.jar`: the Plugin Hub's Tasks Tracker, <https://github.com/osrs-reldo/tasks-tracker-plugin>, BSD 2-Clause, `plugins/LICENSE-TasksTracker.txt`, built with the server's own task list), and the kill tracker and prestige crest, "TSPS Companion" (`tsps-companion.jar`) |
| `rsprox/` | RSProx 1.0.6 (MIT licence, `rsprox/LICENSE-RSProx.txt`), the tool that connects RuneLite to a private server |
| `home/` | created on first start: RuneLite's own files for this server (not in git) |
| `owner-tools/` | **not needed to play**: see below |

## Building it yourself (optional)

You don't need any of this to play.

- The launcher: `launch/src/FriendLaunch.java`, compiled with
  `javac -cp "rsprox/lib/*" -d launch/classes launch/src/FriendLaunch.java` (JDK 21).
- `owner-tools/` holds the owner's own launcher (`start-runelite.ps1`,
  `launch/src/TspsLaunch.java`), the source of his test-panel RuneLite plugin
  (`testpanel-plugin/`) and of the task list plugin (`tasktracker-plugin/`), each built with
  its Gradle wrapper. They expect the server project
  beside them and are for running the server's side; `owner-tools/README.md` explains them.
- The server itself is a separate private repository,
  <https://github.com/jaggywaggy/tsps-raging-echoes> (you need to be invited to it). Its
  `SOLO-NOTES.md` explains how to build and run the server and its RuneLite gateway.
