# Outlands-Food

Food spoilage plugin for Minecraft servers (Paper / Purpur 1.21.11, Java 21).
Food spoils in **real time**: in inventories, in chests, while the player is offline and while the server is down.

| | |
|---|---|
| Version | 0.1.0 |
| Platform | Paper API 1.21.11 (works on Purpur too), Paper API only, no NMS |
| Java | 21 |
| Soft-depend | `Nexo`, `Shopkeepers` |
| Command | `/outlands-food`, no aliases |

Sections 1-7 are for server administrators, [For developers](#for-developers) is for contributors.

---

## 1. What the plugin does

Every food listed in a profile goes through spoilage stages. The stage is computed lazily from one formula, with no per-item ticking:

```
age      = rate × (now − anchor)        // rate is always 1.0 for now
progress = age / lifetime               // 0 … 100%
stage    = the first one whose progress < until
progress ≥ 100%  →  the stack turns into a rot item
```

Default stages (`stages.yml`, preset `default`):

| id | Lore line | Stage ends at | Hunger bar | Saturation | Effect when eaten |
|---|---|---|---|---|---|
| `fresh` | Fresh | 8.3% of lifetime | 100% | 100% | none |
| `stale` | Stale | 75% | 100% | 100% | none |
| `old` | Old | 91.7% | 50% | 50% | none |
| `spoiled` | Spoiled | 100% | 10% | 10% | Hunger I, 3 minutes, 100% chance |
| (100%) | rot item | | inedible | | |

Example for bread (`lifetime: 24h`): fresh for about 2 h, stale until 18 h, old until 22 h, spoiled until 24 h, then rot.

What else the plugin does:

| Mechanic | Behaviour |
|---|---|
| Mark | The item stores its profile, the `anchor` moment and `rate` (plugin PDC). Food without a mark counts as fresh at the moment it is first touched |
| Batches | `anchor` is rounded **down** to the `batch` grid (30 min by default). Food of one batch stacks; rounding always makes food older, so moving items around never rejuvenates them |
| Display | One line at the end of the lore with the stage name. The item's own lore (Nexo items included) is left alone |
| Eating | Nutrition, saturation and effects come from the stage: the plugin writes them into the item's `food` and `consumable` components. Base values always come from the item's prototype (vanilla or Nexo), so multipliers never compound |
| Rot | At 100% the stack turns into the rot item of its group, **1 to 1**. If the rot exceeds the max stack size of its item, the rest goes to the inventory, and drops nearby when there is no room. Rot is inedible |
| Rot: `empty_into` | Right-click with a rot item: take 1, give the item named in `empty_into` (a bowl of rot gives a bowl) |
| Rot: composter | Right-click a composter: take 1, raise the level with chance `compost_chance`. If `empty_into` is set, give that item back |
| Cooking | Furnace, smoker, blast furnace, campfire: the result gets the source's spoilage **rolled back by one stage**, keeping the relative position inside the stage. A source on the first stage (`fresh`) is not rolled back. If the furnace result slot already holds the same food of another batch, both sides get the older mark |
| Crafting | Crafting table and Nexo recipes: the result's spoilage equals the **average** of the edible ingredients (one per slot). Inedible ingredients are ignored; with no edible ingredients the result is fresh |

When the plugin inspects items: pickup, click and drag in an inventory, opening a container, hotbar slot change, player join, an attempt to eat, and periodically (`settings.scan_interval`, 60 s by default) over online players' inventories and the container they have open. Players are spread across ticks, never all handled in one.

Inventories that are handled: the player inventory and vanilla containers (container blocks, double chests, entities with an inventory: minecart, chest boat, donkey and so on). **Not handled**: windows of other plugins, the trade window and the 2×2 crafting grid. That is why the Shopkeepers editor and trade window stay "clean".

Food that **does not spoil** (it has no profile by default): golden and enchanted apples, golden carrot, chorus fruit, dried kelp, honey bottle, rotten flesh, spider eye, poisonous potato, milk bucket (not food).

---

## 2. Installation

1. Put `Outlands-Food-0.1.0.jar` into `plugins/`. [Building it](#build) requires our Shopkeepers fork, which is not published yet, so there is no downloadable jar for now.
2. You need Paper (or Purpur) **1.21.11** and **Java 21**. Nexo and Shopkeepers are optional: the plugin loads without them.
3. Start the server. **If `plugins/Outlands-Food/config.yml` does not exist**, the plugin copies all default files from the jar:

   ```
   plugins/Outlands-Food/
   ├── config.yml
   ├── stages.yml
   ├── rot_groups.yml
   ├── messages.yml
   └── profiles/   meat.yml  fish.yml  produce.yml  baked.yml  soups.yml
   ```

   After that the files are never overwritten. One exception: if `config.yml` exists but `messages.yml` does not (the server was updated from a version without it), only `messages.yml` is copied.
4. Permissions: `outlands-food.reload`, `.info`, `.set`, `op` by default ([commands](#4-commands-and-permissions)).

### How to check that everything loaded

In the console (lines are prefixed with `[Outlands-Food]`):

| Line | Meaning |
|---|---|
| `Nexo found: nexo: items are recognised` | Nexo was found, `nexo:` items are recognised |
| `Outlands-Food 0.1.0 enabled: 32 profiles, scan every 1200 ticks` | the plugin is enabled; 32 profiles from the default configs; 1200 ticks = 60 s |
| `Nexo items loaded: configs checked again, N profiles` | Nexo loaded its items (and after every `/nexo reload`): the configs were read again and `nexo:` ids were checked for real |
| `profiles/meat.yml [beef]: ...` | a config problem: `file [entry id]: what is wrong`. ERROR = the entry was not loaded, WARN = loaded, but have a look |
| `N config error(s): the entries above were not loaded, everything else works` | error summary |
| `Cannot load the configs, no food will spoil: ...` | loading the configs failed as a whole, the plugin runs without profiles |
| `Rot item 'nexo:...' cannot be created yet, using minecraft:rotten_flesh instead.` | the rot item does not exist, a substitute is used ([Nexo](#5-nexo)) |
| `messages.yml lacks [...]: the shipped text is used` | your `messages.yml` is missing keys |

Quick in-game check: take bread and run `/outlands-food info` (profile `bread`, stage, percent). If the item is not food from a profile, you get "The held item is not perishable food".

---

## 3. Configuration

All files are YAML, UTF-8. Duplicate keys in one file are an error (the standard loader would silently keep the last one). An unknown key gives a warning (this catches typos).

| File | What |
|---|---|
| `config.yml` | general settings and debug mode |
| `stages.yml` | stage presets: thresholds, names, multipliers, effects |
| `rot_groups.yml` | rot groups |
| `profiles/*.yml` | food profiles: any number of files, read in file name order |
| `messages.yml` | command texts, English keys and texts, MiniMessage |

### Value formats

| What | Format | Examples |
|---|---|---|
| Duration | number + unit `d` `h` `m` `s`, each unit once, any order, unit required, greater than zero | `30m` `12h` `2d` `1h30m` `60s` |
| Percent | number with or without `%`, 0 to 100, precision **0.1%** (more than one decimal is rounded to tenths with a console warning) | `8.3%` `8.3` `75` |
| Item | `minecraft:<id>` or `nexo:<id>` | `minecraft:bread` `nexo:dumplings` |

### `config.yml`

```yaml
settings:
  batch: 30m            # rounding step for freshness batches (same batch = stackable)
  scan_interval: 60s    # how often online players' inventories are re-checked

debug:
  time_scale: 1.0       # TEST SERVERS ONLY: speeds up spoilage. Warns on startup if not 1.0
  log_level: info       # info | debug

shopkeepers:
  refuse_stages: [spoiled]   # shops do not take food of these stages; [] = any stage
```

| Key | Meaning |
|---|---|
| `settings.batch` | batch step: the smaller it is, the more precise the spoilage, but the less often food stacks. A profile can override it with its own `batch` |
| `settings.scan_interval` | how often the inventories of online players are re-checked. Rounded up to whole ticks |
| `debug.time_scale` | time acceleration, see [test mode](#7-limitations-and-test-mode) |
| `shopkeepers.refuse_stages` | stage ids (from `stages.yml`) whose food a Shopkeepers shop does **not accept** in a trade, `spoiled` by default. Rot that has not yet been converted to an item is always refused while the list is not empty. `[]` = accept anything. An id that no preset has gives a warning (the default value has none). Picked up by `reload` |
| `debug.log_level` | `debug` also logs marks, stage changes, rate recalculation and rot conversions (lines with `[debug]`) |

A bad field is replaced by its default with an error in the log, the rest is read. No `config.yml`: a warning and the defaults.

### `stages.yml`

```yaml
presets:
  default:
    - id: fresh
      until: 8.3%
      display: "<!italic><green>Fresh"
      food: 1.0
      saturation: 1.0
    # ... stale, old: see the file
    - id: spoiled
      until: 100%
      display: "<!italic><red>Spoiled"
      food: 0.1
      saturation: 0.1
      effects:
        - type: hunger
          level: 1
          duration: 3m
          probability: 1.0
```

The full file with all four stages is installed on first start.

| Stage field | Required | Meaning |
|---|:-:|---|
| `id` | yes | stage id, unique within the preset |
| `until` | yes | the stage lasts until this percent of the lifetime. Thresholds strictly increase, the last one is 100% |
| `display` | yes | lore line, MiniMessage. `<!italic>` turns italics off |
| `food`, `saturation` | yes | multipliers of the item's base nutrition and saturation. `nutrition = max(0, round(base × food))` |
| `effects` | no | effects on eating, **added** to the item's own effects (raw chicken and pufferfish keep theirs). `type`: `hunger` or `minecraft:hunger`, `level: 1` = effect I, `duration`, `probability` 0.0-1.0 (1.0 if omitted; with 0 the effect is dropped) |

The effect type is checked against the game registry: a typo rejects the **whole preset**, and with it every profile that refers to it.

Add your own preset to the same `presets:`:

```yaml
presets:
  long_lived:           # example: three stages, no hunger effect
    - id: fresh
      until: 50%
      display: "<!italic><green>Fresh"
      food: 1.0
      saturation: 1.0
    - id: old
      until: 90%
      display: "<!italic><gold>Old"
      food: 0.5
      saturation: 0.5
    - id: spoiled
      until: 100%
      display: "<!italic><red>Spoiled"
      food: 0.1
      saturation: 0.1
```

> The plugin recognises its own lore lines by the **text of the stage names in the current `stages.yml`**. If you rename a `display` (change the text, not the color), items already handed out keep the old line in their lore as a foreign line and a new one is added. Change the names before food is given to players. The plugin cannot remove the old line afterwards (it does not recognise it); only recreating the item helps.

### `rot_groups.yml`

```yaml
groups:
  rotten_bowl:            # soups and stews -> a bowl of rot
    item: "nexo:rotten_bowl"
    empty_into: "minecraft:bowl"
    compostable: true
    compost_chance: 0.65
  rotten_produce:         # fruits and vegetables -> rotten produce
    item: "nexo:rotten_produce"
    compostable: true
    compost_chance: 0.65
  rotten_scraps:          # bread, baked goods, meat, fish -> rotten scraps
    item: "nexo:rotten_scraps"
    compostable: true
    compost_chance: 0.65
```

| Field | Required | Meaning |
|---|:-:|---|
| `item` | yes | the rot item. It must exist (for `nexo:` see [Nexo](#5-nexo)) |
| `empty_into` | no | right-click: take 1, give this item |
| `compostable` | no (default `false`) | can be put into a composter by hand |
| `compost_chance` | yes if `compostable: true` | chance 0.0-1.0 to raise the composter level |

`compost_chance: 0.65` and the lifetimes in the default profiles are starting values and meant to be tuned. Add new groups to this file yourself.

### `profiles/*.yml`

Entry schema (a profile id is unique across all files):

```yaml
<profile_id>:
  items: ["minecraft:...", "nexo:..."]   # one item key belongs to ONE profile
  lifetime: 24h                          # fresh -> 100% spoiled
  stages: default                        # preset id from stages.yml
  rot: rotten_scraps                     # group id from rot_groups.yml
  batch: 30m                             # optional, overrides settings.batch
```

The default profiles (32 of them) live in `profiles/`, split across files so that different admins can edit different files without Git conflicts:

| File | Profiles (lifetime) |
|---|---|
| `meat.yml` | raw meat (beef, pork, chicken, mutton, rabbit) 12 h; cooked 24 h |
| `fish.yml` | cod, salmon, tropical fish, pufferfish 8 h; cooked cod and salmon 16 h |
| `produce.yml` | apple, carrot, beetroot 72 h; potato 96 h; baked potato 24 h; melon slice 12 h; berries 36 h |
| `baked.yml` | bread, pumpkin pie, cake 24 h; cookie 48 h |
| `soups.yml` | mushroom stew, rabbit stew, beetroot soup, suspicious stew 12 h |

Each entry fits on one line: `beef: { items: ["minecraft:beef"], lifetime: 12h, stages: default, rot: rotten_scraps }`.

An example of your own file `profiles/custom.yml` (the `nexo:dumplings` ids are made up, use your own):

```yaml
# Own foods. Nexo ids are checked after Nexo has loaded its items.
dumplings:
  items: ["nexo:dumplings", "nexo:dumplings_fried"]
  lifetime: 36h
  stages: default
  rot: rotten_bowl
  batch: 15m
```

Notes:

- A Nexo item gets a profile only by its **direct** key `nexo:<id>`. Without a profile it does **not** spoil as its base material (a Nexo item built on `bread` does not rot as bread).
- `minecraft:cake` (the item) has no food component in vanilla 1.21: the cake gets a mark and a lore line, but its nutrition is not scaled (there is nothing to scale). The plugin also leaves the separate effects component of suspicious stew alone.
- A duplicate profile id, or an item key in two profiles: the first wins (files go by name, entries by order inside a file), the second is rejected with an error that names the owner of the key.

### Load-time checks

| What is wrong | Result |
|---|---|
| `until` thresholds do not increase, or the last one is not 100% | the preset is not loaded |
| A profile refers to a missing preset or rot group | the profile is not loaded, the log names the file and entry id |
| An item in a profile or rot group does not exist | the entry is not loaded |
| A required rot group failed to load | **all** profiles of that group are not loaded |
| No `stages.yml` or `rot_groups.yml` | error, no profiles load |
| No `profiles/` folder | warning, no food spoils |
| Invalid YAML | the file is not loaded |

An error in one entry does not break the other entries.

### What `/outlands-food reload` does

- Re-reads **all** configs and `messages.yml`, restarts the periodic scan with the new `scan_interval`, picks up the new `batch` and `time_scale`.
- Replaces the config as a whole. A profile that fails to load after an edit is no longer processed (the mark and lore line on items already handed out stay).
- **Does not rewrite stacks that already show their stage.** If you change `food`/`saturation`/`effects`, items get the new values when they change stage (up to 3 times in an item's life). The same goes for items in chests and with offline players. There is no forced pass over all items.
- Result: "Profiles: N, warnings: M" or, on errors, "errors: K, see the console".
- Any sender with the permission can run it, the console included.

---

## 4. Commands and permissions

The root is `/outlands-food`, **no aliases**. Commands are registered through Paper's Brigadier API. Permissions are `outlands-food.<command>`, `op` by default. A subcommand the sender has no permission for is hidden from tab completion and unavailable.

| Command | Permission | Action |
|---|---|---|
| `reload` | `outlands-food.reload` | re-read all configs ([what it does](#what-outlands-food-reload-does)) |
| `info` | `outlands-food.info` | profile, stage, percent, `rate`, `anchor` of the held item |
| `set <stage\|percent>` | `outlands-food.set` | set the spoilage of the held item |

`info` and `set` act on the item in the main hand and work only for players (from the console: "this command works on the held item").

### `info`

- Marked food: profile, stage, percent, `rate`, `anchor`.
- Unmarked food: profile, first stage and a note "no mark: the food counts as fresh, a mark is added on the first inspection". **Nothing is written.**
- Corrupt mark: the same plus "the mark is corrupt, a new (fresh) one is written on the first inspection".
- Mark of a newer plugin version: profile and `data_version`, "cannot be read".
- Not food from a profile: "The held item is not perishable food".

### `set <stage|percent>`

- Argument: a stage id of the item's profile (= the **start** of the stage, case-insensitive) or a percent 0-100 (`8.3`, `8.3%`, a comma is accepted, precision 0.1%). A stage id wins over a percent with the same text.
- **Round down to the batch:** the age is rounded to the profile's batch towards "older". The actual result can be older than requested by up to one batch. The reply shows the actual percent and the requested value.
- **`set 100%`** is allowed: a rot mark is written, and the stack turns into rot **on the next inspection** (within `scan_interval` at the latest, or on a hotbar slot change or right-click). Until then the old lore line is shown.
- `set` also overwrites a rot mark: `set 0%` "revives" a stack that has not been converted yet.
- Invalid argument: a message with the list of the profile's stages.
- Tab completion for `set <Tab>`: stage ids of the held item's profile, then `0%`, `50%`, `100%`. If the held item is not food, there are no suggestions. `reload` and `info` take no arguments.

### Texts (`messages.yml`)

Keys: `reload.{success,with_errors}`, `info.{marked,unmarked,corrupt,unreadable,rotten_stage}`, `set.{done,done_rotten}`, `shopkeepers.refused`, `errors.{no_permission,player_only,not_food,bad_argument}`. The format is MiniMessage; a value can be a string or a list of lines. Words in angle brackets that are not colors (`<profile>`, `<percent>`, `<stage>`) are filled in by the plugin: keep the names, you may move or drop them. A key missing from your file is taken from the jar (a warning is logged). Player and admin input inside placeholders is not parsed as MiniMessage.

```yaml
reload:
  success: "<green>Configs reloaded. Profiles: <white><profiles></white>, warnings: <white><warnings></white>."
```

---

## 5. Nexo

How an item is identified: if Nexo is installed and `NexoItems.idFromItem(item)` is not empty, the key is `nexo:<id>`; otherwise `minecraft:<material>`. **No fallback**: a Nexo item without a profile has no base-material profile.

| Situation | Behaviour |
|---|---|
| Nexo is not installed | `nexo:` keys in configs are accepted without an existence check and match nothing. The plugin loads without Nexo classes |
| Nexo is installed | After `NexoItemsLoadedEvent` (and after every `/nexo reload`) the configs are read again and `nexo:` ids are checked against the Nexo registry. A missing id in a profile = the entry is not loaded, ERROR in the log. Exception: the rot item (see below), for which it is a WARNING |
| Base food values of a Nexo item | from the prototype `NexoItems.itemFromId(id).build()`: the values of the Nexo item itself, not of its base material. If the prototype has no `food` component, the item is marked but its nutrition is left alone |

### Rot items

`rot_groups.yml` ships with `nexo:rotten_bowl`, `nexo:rotten_produce` and `nexo:rotten_scraps`. **Create these items in Nexo yourself, as inedible items.** The ids are placeholders and can be changed in `rot_groups.yml`.

If a `nexo:rotten_*` item is missing in Nexo, it is a WARNING in the log (`rot_groups.yml [group]`): the group and its profiles stay loaded and the rot is replaced by `minecraft:rotten_flesh` (inedible, a warning once per key). A typo in a **vanilla** key (`minecraft:rotten_fleshh`) is still an ERROR: the group and its profiles are not loaded. To test `empty_into` and the composter without any Nexo items, set `item: "minecraft:rotten_flesh"` in `rot_groups.yml`.

The substitute is not recognised as the group's rot: a `rotten_flesh` substitute has no `empty_into` and no composting, and a `rotten_bowl` without a Nexo item loses the bowl.

### Nexo item updates

Nexo's item update mechanism (`NexoItems.updateItem`, update callbacks) may overwrite our PDC, lore or food components on join, pickup and `/nexo reload`. Expected consequences:

- if only the lore is wiped, the plugin restores the line on the next inspection;
- if the PDC is wiped, the mark is lost and the food starts spoiling again as fresh.

If you see the second case on your server, exclude the marked items from Nexo's update.

---

## 6. Shopkeepers

- The Shopkeepers trade window and editor are **left alone** by the plugin (foreign GUIs and trade windows are excluded, see [section 1](#1-what-the-plugin-does)).
- **Trade templates are cleaned automatically.** Shopkeepers hands item comparison to vanilla trading, which requires every component of the template to match exactly. A template with a mark (batch time, rate, stage in `custom_data`, lore line) would match only food of the same batch and stage. The plugin therefore strips its marks from all items that Shopkeepers stores (through `UpdateItemEvent`): when a shop editor is closed and its templates hold a mark, and once at server start (for old templates). The log says "Shopkeepers: marks removed from N stored item(s)". There is no manual command for this.
- **Stage filter** (`shopkeepers.refuse_stages`, `spoiled` by default): on a Shopkeepers trade event the plugin cancels the trade if the player hands over food of a refused stage, and sends the player `shopkeepers.refused` from `messages.yml`. The stage is computed at trade time (not from the mark in the item). Only the items handed over by the **player** are checked.
- **Food in the chest of a player shop** (selling and trading shops; needs a Shopkeepers build that has `StockItemPolicy`): the plugin registers a `StockItemPolicy`. A stack in the chest counts as stock when it is the same item as the trade template (our mark and our lore line do not count) and its stage is not in `refuse_stages` (and not 100%). Stock goes out "oldest first": by the mark's anchor, unmarked stacks last. The buyer receives a copy of the oldest matching stack (with its mark and age), the amount comes from the recipe; there is one price per item, from the template.
- The Shopkeepers integration compiles against a Shopkeepers API jar (path in `build.gradle.kts`); at runtime the plugin works without Shopkeepers.

---

## 7. Limitations and test mode

### Known limitations

- Lore of food **inside bundles and shulker boxes** is updated only when they are interacted with.
- A placed cake (the block) is not tracked, only the cake item spoils.
- A composter fed by a hopper does not accept rot items (by hand only, right-click).
- Food in containers that nobody has opened has no mark and counts as fresh at the moment it is first touched.
- Spoiled food gives Hunger with a 100% chance by default (configurable per stage via `probability`).
- Cauldron-style cooking with several ingredients and heating is not part of Food, only the public API ([`averageWithRollback`](#public-java-api)).
- Refrigerators, smoking, salting and freezing are provided for in the data model (`rate`, `PreservationProvider`, the `frozen_age` key) but not implemented; `rate` is always 1.0.
- A mark of a newer plugin version is not overwritten: the item is ignored.
- A corrupt mark is recreated as fresh, the age is lost.

### `debug.time_scale`

Time acceleration **for test servers only**: `time_scale: 60.0` turns an hour of spoilage into a minute. With a value other than 1.0 the plugin warns at startup and on every `reload`. The value must be a number greater than 0.

Do not change it on a production server: the mark stores time already multiplied by the scale. After a change (including a return to 1.0) the spoilage of **all** already marked items shifts: a mark "from the future" reads as fresh food, a mark from the past as long-spoiled. Items marked on a test server with another scale must be re-created after the scale changes.

---

# For developers

Outlands-Food is written so that more than one person can work on it: English code and comments, plain names, changes via GitHub.

## Build

> **Note:** building requires our Shopkeepers fork, which will be published later. Until then `./gradlew build` fails on a clean checkout (the Shopkeepers API jar is missing), and so does CI. Prebuilt jars are not provided yet either.

JDK 21 is required (the Gradle toolchain resolves it through the foojay plugin; the system `java` on some machines is older, so point `JAVA_HOME` at a JDK 21).

```bash
export JAVA_HOME="/path/to/jdk-21"   # needed only if the default java is not 21
./gradlew build                      # compile, test, build build/libs/Outlands-Food-<version>.jar
./gradlew test                       # tests only
```

| What | Version (see `build.gradle.kts`) |
|---|---|
| Paper API | `io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT` (`compileOnly`) |
| Nexo API | `com.nexomc:nexo:1.28.0` from `https://repo.nexomc.com/releases/` (`compileOnly`, non-transitive) |
| Shopkeepers API | `ShopkeepersAPI-2.28.1.jar` of our Shopkeepers fork (adds `StockItemPolicy`), taken from a local path in `build.gradle.kts` (`compileOnly`). **The fork is not published yet, so the project cannot be built from a clean checkout until it is** |
| Tests | JUnit `org.junit.jupiter:junit-jupiter:6.1.3` |
| Gradle plugins | `xyz.jpenilla.run-paper` 3.1.0, foojay toolchain resolver 1.0.0 |

`plugin.yml` gets the project version injected at `processResources`. The descriptor is a plain `plugin.yml` (not `paper-plugin.yml`); the `/outlands-food` command is registered in code through Paper's Brigadier lifecycle API, permissions are declared in `plugin.yml`.

## Tests

JUnit 5, no server needed: `YamlConfiguration` works without one, `Material` does not. Everything with a decision in it is kept free of Bukkit so it can be tested: `core` (`SpoilMath`, planners, PDC codec behind a `TagStore` interface), `config` (parsers, validation), `command` (argument parsing, completions, info, messages). Thin Bukkit glue (`listener`, parts of `service`) needs a running server to be exercised.

`DefaultConfigsTest` loads the files shipped in `src/main/resources/` and checks every vanilla item id against the real `Material` constants by reflection.

## Local server

```bash
./gradlew runServer     # Paper 1.21.11 test server in run/ (git-ignored)
```

On the first start the server stops until `run/eula.txt` has `eula=true`. **Accepting the Minecraft EULA is a decision for the person running the server**; do not script it. For manual testing set `debug.time_scale` (see section 7) in `run/plugins/Outlands-Food/config.yml`.

## CI

`.github/workflows/build.yml` runs on every push, pull request and manually: Temurin 21, `./gradlew build`, then uploads the plugin jar (`plugin-jar`) and the test reports (`test-reports`, also on failure) as artifacts.

## Package layout

Root package `ru.outlands.food`:

```
ru.outlands.food
├── OutlandsFoodPlugin      wiring, config/messages load, reload, scan task, service registration
├── api/                    OutlandsFoodApi, InspectResult, StageInfo: the ONLY public surface
├── config/                 ConfigLoader, readers, DurationParser, PercentParser, item/effect checkers,
│   └── model/              Settings, StagePreset, Stage, StageEffect, RotGroup, Profile, ItemKey (no Bukkit)
├── core/                   SpoilMath, SpoilCurve, SpoilClock, PdcCodec, SpoilData, ItemIdentity, planners (no Bukkit)
├── service/                SpoilService (inspect), InspectPlanner, DisplayRenderer, FoodComponentApplier,
│                           RotService, CookingService, CraftingService, OutlandsFoodApiImpl
├── preservation/           PreservationProvider, ConstantPreservationProvider (always 1.0)
├── listener/               Tagging, Consume, Cooking, Crafting, RotInteraction, FoodLevelFallback
├── task/                   PeriodicScanTask, ScanSchedule
├── integration/            NexoSupport, NexoLoadedListener, NexoIdResolver, Shopkeepers support, stock policy
└── command/                FoodCommand (Brigadier), CommandActions, Messages, SetArgument, Completions, ...
```

Validation lives in the model constructors and the readers (there is no separate `validation` package).

Design rules worth knowing before changing code:

- **One clock.** `SpoilClock` is the one place where `debug.time_scale` is applied; every `now` given to `SpoilMath` comes from it.
- **Prototype, never the stack.** Base nutrition comes from the item's prototype (vanilla default or the Nexo item), so repeated writes never compound.
- **Round towards older.** Every new `anchor` is rounded down to the batch, never up.
- **Paper's Data Component API is experimental.** Food components are touched only in `FoodComponentApplier` (and `RotService.makeInedible`); lore is read and written through the `LORE` component, not `ItemMeta`.
- **Nexo isolation.** Only `NexoSupport`, `NexoLoadedListener` and `NexoItemKeyFactory` import Nexo classes, so the plugin loads on a server without Nexo.
- **Preservation.** Cold storage, smoking and salting will plug in through `PreservationProvider`; `rate` is already stored on every mark and `settle` keeps the age unchanged when it changes.

PDC keys (namespace of the plugin): `data_version` (int, 1), `profile`, `anchor` (long, epoch ms rounded to the batch), `rate` (double, 1.0), `shown_stage`; `frozen_age` is reserved and never written.

## Public Java API

`ru.outlands.food.api.OutlandsFoodApi` is the only integration point for other plugins. Obtain it from Bukkit's `ServicesManager`; declare `softdepend: [Outlands-Food]` (or `depend`) in your `plugin.yml` so the service exists when your plugin enables. There is no Maven publication: compile against the built jar (`compileOnly(files("libs/Outlands-Food-0.1.0.jar"))`).

```java
RegisteredServiceProvider<OutlandsFoodApi> provider =
        getServer().getServicesManager().getRegistration(OutlandsFoodApi.class);
if (provider == null) {
    return; // Outlands-Food is not installed
}
OutlandsFoodApi food = provider.getProvider();

// A cooking station gives its result the freshness of the ingredients, rolled back one stage:
List<ItemStack> ingredients = List.of(beef, carrot);
ItemStack result = new ItemStack(Material.COOKED_BEEF);
boolean marked = food.averageWithRollback(ingredients, result); // false: not perishable, or average is already rotten
food.getProgress(result).ifPresent(p -> getLogger().info("result is at " + p / 10.0 + "%"));
```

The registered instance survives `/outlands-food reload`.

**Contract**

| Rule | Detail |
|---|---|
| Thread | main thread only |
| Progress | `int` **permille** of the lifetime: `0` fresh, `500` half way, `1000` and above rotten (8.3% = `83`). Stage thresholds use the same unit |
| Mutation | **in place**: methods that change an item change the stack you pass and return what happened, never a copy. Pass the live stack of the slot, or put it back yourself |
| Not food | `null`, empty or without a profile: queries return `false` / empty `Optional` / empty `OptionalInt`, mutators return `false`; nothing is touched or thrown. Only an invalid argument value throws `IllegalArgumentException` |
| Rate | new marks get the rate of "no particular place" (1.0 today); the plugin corrects a stack in a place with another rate at its next inspection without changing the age |
| Rounding | the age of every mark written is rounded to the profile's batch **towards older**: never fresher than requested, up to one batch older |

| Method | What it does |
|---|---|
| `boolean isPerishable(ItemStack)` | the item has a profile (read-only; rotten food is still perishable; a Nexo item without a profile is not) |
| `OptionalInt getProgress(ItemStack)` | current progress; unmarked food is `0`; empty if not perishable or the mark is of a newer plugin version. Read-only |
| `Optional<StageInfo> getStage(ItemStack)` | stage worked out from the progress (`id`, `index`, `startPermille`, `endPermille`); empty if not perishable, unreadable or already rotten. Read-only |
| `boolean setProgress(ItemStack, int permille)` | writes mark, lore line and food components; `0..1000` else `IllegalArgumentException`; `1000` writes a rotten mark, converted to rot by the plugin at its next inspection; overwrites an existing mark |
| `InspectResult inspect(ItemStack, Inventory place)` | what the plugin does on pickup or click: mark, rate correction, stage, lore and components. `IGNORED`, `UNCHANGED`, `CHANGED`, `ROTTEN`; **does not convert** rotten food (no slot to put the rot into) |
| `int averageProgress(List<ItemStack>)` | average over perishable stacks, each counted once, rounded down; `0` if none. Read-only |
| `boolean applyCookRollback(ItemStack source, ItemStack result)` | result gets the source's progress rolled back one stage, same relative position; marks an unmarked source; `false` and untouched result if source or result is not perishable or the source is rotten. No furnace-output merge |
| `boolean averageWithRollback(List<ItemStack>, ItemStack result)` | average followed by rollback, the average read as a share of the **result's** lifetime and thresholds; `false` if the result is not perishable or the average is already `1000`+ |

## Contributing

One change per pull request, `./gradlew build` green before pushing (CI runs the same). Config files in `src/main/resources/` use English keys and comments; player-facing texts are English MiniMessage. If you add a config example to this README, make sure it loads: copy it into a plugin folder or a test and check that `ConfigLoader` reports no issues.
