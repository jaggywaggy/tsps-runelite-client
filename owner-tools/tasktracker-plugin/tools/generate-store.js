#!/usr/bin/env node
"use strict";
/**
 * Writes the task data this build of Tasks Tracker reads (src/main/resources/net/reldo/taskstracker/store)
 * from the tsps server's own league task catalog, so the panel lists exactly the tasks the server
 * has, at the completion bits the server sends.
 *
 *   node tools/generate-store.js [path to tsps] [league type]
 *
 * Defaults: X:\Development\tsps and league 5 (Raging Echoes). It only reads the server's files
 * (server/plugins/modes/data/league-tasks.json, league-task-list.json, league-relics.json,
 * league-areas.json, leagues.json) and never writes there. Rerun it after the server's task
 * catalog changes (a task added, removed or reordered moves the bits), then rebuild the plugin.
 *
 * The files are in the layout of the plugin's public data store (osrs-reldo/task-json-store):
 *   manifest.json, task-types.json, filters.json, tasks/LEAGUE_<type>.min.json,
 *   premade-routes/manifest.json (empty: the public routes use the real game's task ids).
 *
 * How a task lines up with the server (server/plugins/modes/leaguetasks):
 *   - its place in the league's list (`index`) is its key in the client's task enum (5950) and
 *     its completion bit: varp completionVarps[index / 32], bit index % 32 (Complete.LeagueTasks);
 *   - the client reads its name, description, tier, category and area from DB row
 *     virtualRowBase + league type x 10000 + index of table 118 (Catalog.LeagueTasks), which the
 *     gateway serves in the cache (runelite-gateway ContentPatches).
 * So a task here is { dbRowId, sortId: index }, as the plugin's DBROW task types are.
 */
const fs = require("fs");
const path = require("path");

const tsps = process.argv[2] || "X:\\Development\\tsps";
const type = Number(process.argv[3] || 5);
const data = path.join(tsps, "server", "plugins", "modes", "data");
const out = path.join(__dirname, "..", "src", "main", "resources", "net", "reldo", "taskstracker", "store");

const readJson = (name) => JSON.parse(fs.readFileSync(path.join(data, name), "utf8"));
const catalog = readJson("league-tasks.json");
const list = readJson("league-task-list.json");
const league = catalog.leagues[String(type)];
if (!league) throw new Error(`league-tasks.json has no league ${type}`);
if (league.fromCache === true) {
  throw new Error(`league ${type} is the cache's own list (its rows are the cache's ids, not the server's): use the plugin's own task type for it`);
}
const info = readJson("leagues.json").leagues[String(type)] || {};
const relics = readJson("league-relics.json").leagues[String(type)];
const areas = readJson("league-areas.json").leagues[String(type)];

// The server's skill names -> RuneLite's Skill names (the plugin's skill filter and level check).
const SKILL_NAMES = { RUNECRAFTING: "RUNECRAFT" };
// Sprites of this cache (rev 242), as the plugin's public store gives them for the same interface:
// the tier icons of the Leagues VI task type and the area icons of its shared area filter.
const TIER_SPRITES = { 1: 2316, 2: 2318, 3: 2319, 4: 2320, 5: 3739 };
const AREA_SPRITES = { 0: 2275, 1: 2731, 2: 2732, 3: 2733, 6: 2734, 5: 2735, 11: 2736, 4: 2737, 8: 2738, 7: 2739, 10: 5468, 21: 5887 };
// Enum 3411 names a task's category (server/docs/leagues.md, Tasks).
const CATEGORY_ENUM = 3411;

const jsonName = `LEAGUE_${type}`;
const rowBase = list.virtualRowBase + type * 10000;
const varps = [];
for (const [first, last] of list.completionVarps) for (let id = first; id <= last; id++) varps.push(id);

const tasks = league.tasks.map((task, index) => {
  // Common.LeagueTasks: a task's index is its `position` where it has one, else its place in the list.
  const position = Number.isInteger(task.position) ? task.position : index;
  const entry = { dbRowId: rowBase + position, sortId: position };
  const skills = (task.skills || []).map((s) => ({ skill: SKILL_NAMES[s.skill] || s.skill, level: s.level }));
  if (skills.length > 0) entry.skills = skills;
  if (task.requirements) entry.wikiNotes = task.requirements;
  return entry;
});
const slots = tasks.reduce((most, task) => Math.max(most, task.sortId + 1), 0);
if (slots > varps.length * 32) throw new Error(`${slots} task bits do not fit ${varps.length} completion varps`);
if (new Set(tasks.map((t) => t.sortId)).size !== tasks.length) throw new Error("two tasks share a completion bit");

const tierNames = catalog.tiers;
const tiersUsed = [...new Set(league.tasks.map((t) => t.tier))].sort((a, b) => a - b);
const areasUsed = [...new Set(league.tasks.map((t) => t.area))];
const areaName = (id) => Object.keys(catalog.areas).find((name) => catalog.areas[name] === id) || `Area ${id}`;
for (const tier of tiersUsed) if (!TIER_SPRITES[tier]) throw new Error(`no sprite for tier ${tier}`);
for (const area of areasUsed) if (!AREA_SPRITES[area]) throw new Error(`no sprite for area ${area} (${areaName(area)})`);

const ordinal = (n) => `${n}${["th", "st", "nd", "rd"][n % 10 < 4 && Math.floor(n / 10) % 10 !== 1 ? n % 10 : 0]}`;
const taskType = {
  name: `${info.shortName || league.name} (tsps)`,
  description: `${league.name} League tasks as the tsps server has them: ${tasks.length} tasks, generated by tools/generate-store.js. A task's sortId is its key in enum ${list.taskEnum} and its completion bit; its DB row (table ${list.table}) is ${rowBase} + sortId.`,
  taskJsonName: jsonName,
  taskSourceType: "DBROW",
  isEnabled: true,
  filters: [
    {
      configKey: "leagueTier",
      valueType: "GLOBAL",
      customItems: tiersUsed.map((tier) => ({ value: tier, spriteId: TIER_SPRITES[tier], tooltip: tierNames[tier - 1] })),
    },
    { configKey: "area", valueType: "GLOBAL" },
    { configKey: "wikiSkill", valueType: "GLOBAL" },
    { configKey: "category", label: "Category", filterType: "DROPDOWN_FILTER", valueType: "PARAM_INTEGER", valueName: "category", optionLabelEnum: "category" },
  ],
  stringParamMap: { name: list.columns.name, description: list.columns.description },
  intParamMap: { tier: list.columns.difficulty, league_task_marker: list.columns.inCurrentLeague, category: list.columns.category, area: list.columns.area },
  intEnumMap: { tierPoints: list.pointsEnum },
  stringEnumMap: { category: CATEGORY_ENUM },
  tierSpriteIdMap: Object.fromEntries(tiersUsed.map((tier) => [String(tier), TIER_SPRITES[tier]])),
  taskVarps: varps,
  otherVarps: [],
  varbits: [],
  taskCompletedScriptId: 9470,
  taskPointTiers: relics ? relics.tiers.map((tier, i) => ({ varbitId: -1, label: `Tier ${i + 1}`, points: tier.cost })) : null,
  taskCompletionCountTiers: areas && Array.isArray(areas.thresholds)
    ? areas.thresholds.filter((count) => count > 0).map((count, i) => ({ varbitId: -1, label: `${ordinal(i + 1)} area`, tasks: count }))
    : null,
  dbRowEnumId: list.taskEnum,
};

const filters = [
  {
    configKey: "leagueTier", label: "Tier", filterType: "BUTTON_FILTER", valueType: "PARAM_INTEGER", valueName: "tier",
    customItems: tiersUsed.map((tier) => ({ value: tier, spriteId: TIER_SPRITES[tier], tooltip: tierNames[tier - 1] })),
  },
  {
    configKey: "area", label: "Area", filterType: "BUTTON_FILTER", valueType: "PARAM_INTEGER", valueName: "area",
    customItems: Object.keys(AREA_SPRITES).map(Number).filter((id) => areasUsed.includes(id))
      .sort((a, b) => a - b)
      .map((id) => ({ value: id, spriteId: AREA_SPRITES[id], tooltip: id === 0 ? "Global" : areaName(id) })),
  },
  { configKey: "wikiSkill", label: "Skill", filterType: "BUTTON_FILTER", valueType: "SKILL" },
];

const write = (name, value, pretty = true) => {
  const file = path.join(out, name);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, (pretty ? JSON.stringify(value, null, 2) : JSON.stringify(value)) + "\n");
};
write("manifest.json", { taskTypeMetadata: "task-types.json", filterMetadata: "filters.json" });
write("task-types.json", [taskType]);
write("filters.json", filters);
write(path.join("tasks", `${jsonName}.min.json`), tasks, false);
write(path.join("premade-routes", "manifest.json"), []);
console.log(`${taskType.name}: ${tasks.length} tasks (rows ${rowBase}..${rowBase + slots - 1}, bits 0..${slots - 1} over ${varps.length} varps) -> ${out}`);
