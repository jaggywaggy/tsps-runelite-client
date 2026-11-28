#!/usr/bin/env node
"use strict";
/**
 * Writes the plugin's button list (src/main/resources/net/tsps/testpanel/test-panel.json) from the
 * tsps server's own test panel, so the RuneLite panel shows the same sections, rows and commands.
 *
 *   node tools/generate-buttons.js [path to tsps] [league type]
 *
 * Defaults: X:\Development\tsps and the league in server/data/definitions/world.local.json
 * (pluginConfig "league:type"), else 5 (Raging Echoes).
 *
 * The server builds its panel per player (TestPanel.EchoBosses.js, sectionsFor): this script builds
 * the same rows for a league character, from the same data files, without the per-player labels
 * (kills, "picked", current tier). It only reads the server's files and never writes there.
 * Two differences, because the plugin cannot read the running server:
 *   - item and area names come from ItemIdentifiers.ts comments and league-areas.json keys
 *     (the server reads the cache), and ::areas is sent with the area key, which it also accepts;
 *   - the crop circle's "go to it" row teleports to wherever the circle is now, which only the
 *     server knows: the plugin has "say where it is" (::cropcircle) instead.
 * Rerun it after the server's test panel or league data change, then rebuild the plugin.
 */
const fs = require("fs");
const path = require("path");

const tsps = process.argv[2] || "X:\\Development\\tsps";
const server = path.join(tsps, "server");
const modes = path.join(server, "plugins", "modes");
const out = path.join(__dirname, "..", "src", "main", "resources", "net", "tsps", "testpanel", "test-panel.json");

const readJson = (file) => JSON.parse(fs.readFileSync(file, "utf8"));
const read = (file) => fs.readFileSync(file, "utf8");

function leagueType() {
  if (process.argv[3]) return Number(process.argv[3]);
  for (const name of ["world.local.json", "world.json"]) {
    const file = path.join(server, "data", "definitions", name);
    if (!fs.existsSync(file)) continue;
    const type = readJson(file)?.pluginConfig?.["league:type"];
    if (Number.isInteger(type)) return type;
  }
  return 5;
}

/** ItemIdentifiers.ts: `public static NAME = 123; // Display name` -> { NAME: { id, name } }. */
function itemIdentifiers() {
  const items = {};
  const text = read(path.join(server, "src", "main", "typescript", "elvarg", "util", "ItemIdentifiers.ts"));
  for (const match of text.matchAll(/public static (\w+)\s*=\s*(\d+);\s*(?:\/\/\s*(.*))?/g)) {
    items[match[1]] = { id: Number(match[2]), name: (match[3] || "").trim() };
  }
  return items;
}

/** The test panel's own constants (entrances, final waves), read from its source. */
function panelConstants() {
  const text = read(path.join(modes, "echobosses", "TestPanel.EchoBosses.js"));
  const tile = (name) => {
    const match = text.match(new RegExp(`const ${name} = \\[(\\d+),\\s*(\\d+),\\s*(\\d+)\\]`));
    if (!match) throw new Error(`TestPanel.EchoBosses.js has no ${name}`);
    return match.slice(1, 4).map(Number);
  };
  const number = (name) => {
    const match = text.match(new RegExp(`const ${name} = (\\d+);`));
    if (!match) throw new Error(`TestPanel.EchoBosses.js has no ${name}`);
    return Number(match[1]);
  };
  return {
    fightCaves: tile("FIGHT_CAVES_ENTRANCE"), inferno: tile("INFERNO_ENTRANCE"),
    fightCavesWave: number("FIGHT_CAVES_FINAL_WAVE"), infernoWave: number("INFERNO_FINAL_WAVE"),
    masteryTiers: number("MASTERY_TIERS"), masteryChallenges: number("MASTERY_CHALLENGES"),
  };
}

/** Progress.EchoBosses.js NAMES and Commands.EchoBosses.js ENTRANCES' `needs`, read from source. */
function bossNames() {
  const text = read(path.join(modes, "echobosses", "Progress.EchoBosses.js"));
  const block = text.match(/const NAMES = \{([\s\S]*?)\};/);
  const names = {};
  if (block) for (const m of block[1].matchAll(/"?([\w-]+)"?\s*:\s*"([^"]+)"/g)) names[m[1]] = m[2];
  return names;
}

function bossNeeds() {
  const text = read(path.join(modes, "echobosses", "Commands.EchoBosses.js"));
  const needs = {};
  for (const m of text.matchAll(/^\s*"?([\w-]+)"?: \{ tile:[^\n]*?needs: "([^"]+)"/gm)) needs[m[1]] = m[2];
  // A needs on the entry's second line (corrupted-hunllef).
  for (const m of text.matchAll(/^\s*"?([\w-]+)"?: \{ tile:[^\n]*\n\s*needs: "([^"]+)"/gm)) needs[m[1]] = m[2];
  return needs;
}

const row = (label, run, extra = {}) => ({ label, commands: [].concat(run), ...extra });
const titleCase = (key) => key.split(/[_\s-]+/).map((w) => w[0].toUpperCase() + w.slice(1)).join(" ");

function build() {
  const league = leagueType();
  const items = itemIdentifiers();
  const itemName = (key) => items[key]?.name || titleCase(String(key).toLowerCase());
  const itemId = (key) => {
    if (!items[key]) throw new Error(`ItemIdentifiers has no ${key}`);
    return items[key].id;
  };
  const constants = panelConstants();
  const orbData = readJson(path.join(modes, "data", "league-echo-orbs.json"));
  const uniques = readJson(path.join(modes, "data", "league-echo-uniques.json"))[String(league)] || {};
  const relics = readJson(path.join(modes, "data", "league-relics.json")).leagues?.[String(league)];
  const areas = readJson(path.join(modes, "data", "league-areas.json"));
  const names = bossNames();
  const needs = bossNeeds();

  // Commands.EchoBosses.js bossesOf: the orb data's bosses for this league, in its order.
  const bosses = orbData.leagues.includes(league)
    ? Object.entries(orbData.orbs).filter(([, orb]) => !orb.leagues || orb.leagues.includes(league)).map(([boss]) => boss)
    : [];
  const sections = [];
  const section = (title, rows) => { if (rows.length) sections.push({ title, buttons: rows }); };

  // Echo bosses
  const bossRows = bosses.length ? [row("List the bosses and kills in chat", "echo")] : [];
  for (const boss of bosses) {
    const name = (names[boss] ?? boss).replace(/ \(Echo\)$/, "");
    bossRows.push(row(`Go: ${name}`, `echo ${boss}`, { detail: needs[boss] ? `needs ${needs[boss]}` : undefined, terms: boss }));
    bossRows.push(row(`Orb: ${name}`, `item ${itemId(orbData.orbs[boss].item)} 1`, { terms: `${boss} orb` }));
  }
  if (bosses.length) bossRows.push(row("Orbs: every one", "echo orbs"));
  section("Echo bosses", bossRows);

  // Echo items
  const itemRows = [];
  for (const boss of bosses) {
    for (const entry of uniques[boss] ?? []) {
      itemRows.push(row(`Give: ${itemName(entry.item)}`, `item ${itemId(entry.item)} 1`, { terms: boss }));
    }
  }
  section("Echo items", itemRows.length ? [row("Give all Echo items", "echo items"), ...itemRows] : []);

  // Character
  const characterRows = [
    row("Max stats", "master"),
    row("League unlock: points for every relic tier, every area", "leagueunlock"),
    row("Unlock all areas", "areas all"),
  ];
  for (const id of areas.leagues?.[String(league)]?.areas ?? []) {
    const key = areas.areas[id]?.key;
    if (key) characterRows.push(row(`Area: ${titleCase(key)}`, `areas ${key.replace(/_/g, " ")}`));
  }
  section("Character", characterRows);

  // Relics
  const tiers = relics?.tiers ?? [];
  if (tiers.length) {
    const relicRows = [
      row("ALL relics active + every relic item spawned", "allrelics"),
      row("Spawn every relic item again", "allrelics items"),
      row("All relics off: back to my own picks", "allrelics off"),
      row("List my relics in chat", "relic"),
    ];
    tiers.forEach((tier, index) => {
      tier.relics.forEach((relic, slotIndex) => {
        relicRows.push(row(`Tier ${index + 1}: ${relic.name}`, `relic ${index + 1} ${slotIndex + 1}`,
          { terms: `relic t${index + 1} ${tier.cost | 0} points` }));
      });
    });
    relicRows.push(row("Reset relics: every tier can be chosen again", "relic reset"));
    section("Relics", relicRows);
  }

  // Masteries
  const masteryRows = [row("Show my masteries and points in chat", "mastery")];
  for (const style of ["melee", "ranged", "magic"]) {
    for (let tier = 1; tier <= constants.masteryTiers; tier++) {
      masteryRows.push(row(`${titleCase(style)} tier ${tier}`, `mastery ${style} ${tier}`, { terms: "mastery" }));
    }
  }
  for (let challenge = 1; challenge <= constants.masteryChallenges; challenge++) {
    masteryRows.push(row(`Mastery point: challenge ${challenge}`, `mastery point ${challenge}`, { terms: "mastery" }));
  }
  section("Masteries", masteryRows);

  // Jump to
  const tele = ([x, y, z]) => `tele ${x} ${y} ${z}`;
  section("Jump to", [
    row(`Fight Caves: next run starts at wave ${constants.fightCavesWave}, go to the entrance`,
      [`fightcavewave ${constants.fightCavesWave}`, tele(constants.fightCaves)], { terms: "jad tzhaar" }),
    row(`Inferno: next run starts at wave ${constants.infernoWave}, go to the entrance`,
      [`infernowave ${constants.infernoWave}`, tele(constants.inferno)], { terms: "zuk tzhaar" }),
    row("Crop circle: say where it is", "cropcircle", { terms: "puro impling" }),
    row("Crop circle: move it to its next field", "cropcircle next", { terms: "puro impling" }),
    row("Gauntlet lobby", "gauntlet", { terms: "hunllef" }),
    row("Colosseum lobby", "colosseum", { terms: "sol heredit" }),
  ]);

  return {
    $comment: "Generated by tools/generate-buttons.js from the tsps server's test panel "
      + "(server/plugins/modes/echobosses/TestPanel.EchoBosses.js); do not edit by hand, rerun the script.",
    league,
    sections,
  };
}

const data = build();
fs.mkdirSync(path.dirname(out), { recursive: true });
fs.writeFileSync(out, JSON.stringify(data, null, 2) + "\n");
const count = data.sections.reduce((sum, s) => sum + s.buttons.length, 0);
console.log(`Wrote ${out}: league ${data.league}, ${data.sections.length} sections, ${count} buttons.`);
