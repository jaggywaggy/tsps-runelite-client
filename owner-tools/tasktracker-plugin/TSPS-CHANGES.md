# Tasks Tracker, built for the tsps server

This folder is the RuneLite Plugin Hub plugin **Tasks Tracker** by Reldo.net
(<https://github.com/osrs-reldo/tasks-tracker-plugin>, commit `fc12beb288c063c0848e7379c71a3766862f25aa`,
3 November 2026; BSD 2-Clause, `LICENSE`, kept as is and packed into the jar as `META-INF/LICENSE`),
with the few changes below so it lists the tsps server's Raging Echoes tasks and ticks them off
from what the server sends. It shows in RuneLite as **TSPS League Tasks**. For the local tsps
server only; never submit it to the Plugin Hub.

## Why not the Plugin Hub's own copy

The Hub works in this RuneLite and its Tasks Tracker installs, but it downloads its task lists
from GitHub (`osrs-reldo/task-json-store`), which today holds Combat Achievements and Leagues VI
only (the Raging Echoes list is gone), and a list there names the real game's rows. The tsps
server sends Raging Echoes as its own rows (350000 + position) at its own completion bits, so a
list has to come from the server's catalog. Nothing else in the plugin needed changing: it
already reads league tasks the way this cache stores them (DB table 118 through
`client.getDBTableField`, completion from the task varps).

## How it lines up with the server

| | tsps server | this plugin |
| --- | --- | --- |
| The list | `league-tasks.json`, league 5: 1,589 tasks; a task's place in the list is its index | `store/tasks/LEAGUE_5.min.json`: `{ dbRowId: 350000 + index, sortId: index }` |
| Name, description, tier, category, area | DB rows 350000 + index of table 118 (columns 0, 1, 32, 35, 36), served in the cache by the gateway (`ContentPatches`, from `/api/league-content`) | `TaskFromDbRow.loadData`: `client.getDBTableField(dbRowId, column, 0)` with the same columns (`task-types.json`) |
| Tier points | enum 2671 (10/30/80/200/400), served by the gateway | `intEnumMap.tierPoints` 2671 |
| Completion | `Complete.LeagueTasks.js`: varp `completionVarps[index / 32]`, bit `index % 32`, over 2616-2631, 2808-2835, 3339-3342, 4036-4049; every varp at login, the changed one as a task completes; the gateway passes varps through (`VarpMirror`) | `TasksTrackerPlugin.processTaskStatus`: `taskVarps[sortId / 32]`, bit `sortId % 32`, the same 62 varps; all tasks on the first tick after login, then on each varp change (flushed every 7 s) |

No server change is needed.

## The changes (each marked `tsps build` in the source)

- `tools/generate-store.js` (new): writes `src/main/resources/net/reldo/taskstracker/store/` from
  the server's files. Rerun after the server's task catalog changes, then build.
- `data/jsondatastore/reader/ClasspathDataStoreReader.java` (new) and the binding in
  `TasksTrackerPlugin.configure`: the task data is read from the jar, not from GitHub. The plugin
  downloads nothing. (`HttpDataStoreReader` is still there, unused.)
- `TasksTrackerPlugin`: plugin name `TSPS League Tasks` and settings group `tsps-league-tasks`
  (was `Tasks Tracker` / `tasks-tracker`), so nothing is shared with the Hub plugin's saved data.
  The class name is unchanged, so RuneLite's on/off switch (`runelite.taskstrackerplugin`) is
  shared with the Hub's Tasks Tracker: don't install that one beside this.
- `TasksTrackerConfig.taskTypeJsonName`: default `LEAGUE_5` (was `COMBAT`); `TaskService.setTaskType`
  falls back to the first bundled type when the saved one is unknown.
- `TaskType.loadTaskTypeDataAsync`: waits for the login screen before reading sprites, enums and
  rows (with no download in the way it could otherwise run while the cache is still loading).
- `build.gradle`: RuneLite 1.13.7, Gradle 8.11 wrapper (JDK 21), jar `tsps-tasktracker-1.0.jar`
  with the licence inside; the Gradle 6 checkstyle pin removed.
- `src/test/java/net/reldo/taskstracker/TspsStoreTest.java` (new): the bundled data loads through
  the plugin's readers, matches the server's catalog, and the plugin's completion check reads
  the server's varp values as complete.

Not there: premade routes (the public ones use the real game's task ids) and the wiki's
completion percentages.

## Build

```
cd X:\Development\tsps-runelite\tasktracker-plugin
node tools/generate-store.js        (only after the server's task catalog changed)
gradlew.bat --no-daemon build
```

`..\start-runelite.ps1` copies `build/libs/tsps-tasktracker-1.0.jar` to
`home/.rlcustom/sideloaded-plugins/tsps-tasktracker.jar` at every start (`-NoTaskTracker` leaves it
out). `friend-bundle/` holds what the friend's client folder needs (its `README.txt`).
