RuneLite for your friend's Old School server
=============================================

This folder starts the normal RuneLite client and points it at your friend's private
server instead of the official game. It runs on Windows. It does not touch a RuneLite
you already have: everything it downloads and saves stays in the "home" folder here.

Set up (once)
-------------
1. Install Java 21: https://adoptium.net/temurin/releases/?version=21
   (Windows x64, the .msi installer, JDK or JRE; keep "Add to PATH" ticked.)
2. Unzip this folder somewhere you can find again, for example Documents.
3. Install Tailscale (https://tailscale.com/download) and sign in with your own free
   account. Then open the device-share invitation link your friend sends you and
   accept it. Tailscale has to be connected whenever you play.
4. server-host.txt already holds the server's address: leave it alone unless your
   friend tells you the address changed. Change nothing else in this folder.

Updating to a new version
-------------------------
When your friend says there's a new version (December 2026: the server moved to a newer
game version, so the old folder can no longer log in):
1. Close RuneLite.
2. Download the new tsps-runelite-client.zip and unzip it to a new folder.
3. Move the "home" folder from your old folder into the new one. That keeps your RuneLite
   settings, plugins and layout.
4. Double-click start.cmd in the new folder. The first start downloads the new RuneLite
   and game files again, a few minutes in all.
5. Delete the old folder once it works.

Play
----
1. Double-click start.cmd. A black window opens and stays open while you play.
2. The first start downloads RuneLite and then the game files, a few minutes in all.
   Later starts take seconds.
3. First start only: the game shows Jagex's terms with Accept / Decline. That one is
   yours to answer.
4. Click "Existing User". The game shows a notice about Jagex Accounts ("The move is
   almost here"): click Login. Then type the username your friend has allowed for you,
   and a password you choose. The first time you log in with that name, the character
   is created with that password, so pick one you don't use anywhere else and remember it.
   The name has to be exactly the one your friend allowed; any other name is answered
   with "Invalid username or password".
5. To stop, close RuneLite. The black window closes by itself.

Task list and kill tracker
--------------------------
After starting, two icons in RuneLite's sidebar are this server's own:
- "Task Tracker" lists the league's tasks and ticks them off as you complete them.
- The blue circle with a white sword is the kill tracker: every monster you've killed,
  bosses first, with a search box. It needs Tailscale on, like the game.
Nothing to configure.

If it doesn't work
------------------
- "Java was not found" or "needs Java 21": do step 1 of Set up, then start again.
- "server-host.txt has no host yet": ask your friend for the address and put it on the
  last line of server-host.txt.
- The game says it can't connect, or sits on "Connecting to server": usually Tailscale
  isn't connected on your PC, the share invitation wasn't accepted, or your friend's
  server isn't running right now. Check Tailscale first, then ask them.
- "Invalid username or password": the name isn't the allowed one, or the password is
  not the one you first used. Seven or eight wrong tries in a row lock you out for
  ten minutes.
- Windows may ask whether to let Java use the network: allow it.

What this folder downloads, and from where
------------------------------------------
- RSProx's RuneLite launcher, from cdn.rsprox.net.
- RuneLite itself, from repo.runelite.net (its version list comes from
  raw.githubusercontent.com/runelite/static.runelite.net).
- The game files, from your friend's server.
RuneLite's Discord plugin is on by default and shows your game status in Discord; you
can turn it off in RuneLite's plugin list.

What is in here
---------------
rsprox\        RSProx 1.0.6 (MIT licence, rsprox\LICENSE-RSProx.txt), the tool that
               connects RuneLite to a private server
plugins\       the server's own RuneLite plugins, which start.cmd adds each time:
               "TSPS League Tasks" (the task list): Tasks Tracker (BSD 2-Clause,
               plugins\LICENSE-TasksTracker.txt) built with the server's own task list;
               "TSPS Companion": the kill tracker and a crest on prestiged skills.
               Don't also install Tasks Tracker from the Plugin Hub.
launch\        the small program start.cmd runs (source in launch\src)
config\        two small settings files for the game client
gateway-modulus.txt   the server's public login key (not a secret)
server-host.txt       the server's address
home\          created on first start: RuneLite's own files for this server

Only use this with your friend's server. Don't use it, or anything from it, on the
official game.
