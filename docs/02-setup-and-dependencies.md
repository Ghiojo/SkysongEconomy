# Setup and dependencies

## Plugins the server needs

| Plugin | Required? | What SkysongEconomy uses it for | Code that touches it |
| --- | --- | --- | --- |
| Gringotts 3.0.1 | Yes (`depend`) | Money: balances, paying, charging, formatting amounts. The Architite coins are registered as its denominations. | `integration/gringotts/GringottsWallet`, `currency/ArchititeCurrency` |
| Skysong_Items (1.8.0 on the server) | Yes (`depend`) | Loading its saved items by their load id, reading the `material_id` tag and other item tags, registering the `node_primer` tag. Only the public API in `org.skysongdev.skysongitems.api` is used. | `items/*`, `listeners/NodeItemTags` |
| SkysongStats | Yes (`depend`) | Characters (profiles), skills and skill levels, XP, proficiency training, downtime. | `integration/skysongstats/SkysongStatsAdapter` (the only class that calls its API) |
| SkysongNPCs (API 0.23.0 or newer; 0.24.0 for the upkeep sheet line) | Optional (`softdepend`) | Business NPCs, NPC upkeep, and letting NPC access name business groups as `economy:<business>/<group>`. Without it the console says "SkysongNPCs is not installed: business NPCs are off" and everything else works. An older SkysongNPCs is refused with a console error that names the API it has. | `integration/skysongnpcs/SkysongNpcsAdapter` (the only class that calls its API), `integration/skysongnpcs/BusinessGroupProvider` |
| Citizens 2.0.43 | Optional (`softdepend`) | NPC upkeep only: finding the NPC a player looks at, where an NPC stands, and its body for the Unmaintained line under its name. SkysongNPCs needs it anyway. | `integration/citizens/CitizensNpcs`, `integration/citizens/UpkeepNameLines` |
| SkysongClaims (API 1.0.0 or newer) | Optional (`softdepend`) | Pricing, selling and buying its Claims, and the price on line 4 of Claim signs. Without it the console says "SkysongClaims is not installed: Claim sales are off" and everything else works. An older SkysongClaims is refused with a console error that names the API it has. | `integration/skysongclaims/SkysongClaimsAdapter` (the only class that calls its API) |
| SkysongCalendar (API 1.0.0 or newer) | Optional (`softdepend`) | The IC date, seasons and months for [calendar node modifiers](07-nodes.md#calendar-modifiers-nodesmodifiersidyml), and redrawing node nameplates at each new IC day. Without it the console says "SkysongCalendar is not installed: nothing changes with the IC date", `nodes/modifiers` isn't read, and everything else works. An older one is refused with a console error. | `integration/skysongcalendar/SkysongCalendarAdapter` (the only class that calls its API), `CalendarDayListener`, `bootstrap/CalendarConnection` |
| SkysongCrafting (1.0.0 or newer; 1.2.0 or newer for craft yield bonuses) | Optional (`softdepend`) | Tying crafting benches to businesses, and [craft yield bonuses](05-businesses.md#craft-yield-bonuses) on them (API 1.2.0: recipe and output tags, `CraftYieldEvent`, `CraftRollEvent`). Without it the console says "SkysongCrafting is not installed: benches can't be tied to businesses"; saved links stay and can be untied. With an older one the console says "Craft yield bonuses are off: they need SkysongCrafting API 1.2.0 or newer" and benches still work. | `integration/skysongcrafting/SkysongCraftingBenches`, `WorkstationRemovalListener`, `CraftYieldListener`, `bootstrap/BenchFeature` |
| PlaceholderAPI | Optional (`softdepend`) | `%skysongeconomy_tokens%` placeholders. | `integration/placeholderapi/TokenExpansion` |
| CMI | Optional (`softdepend`) | Whether a player is AFK, so shift and training time stops. Called by reflection because CMI has no Maven artifact. | `integration/cmi/CmiAfkCheck` |

The server runs Paper 1.21.11. The plugin also needs a MySQL database.

## Building

The project builds with Gradle (wrapper included): `./gradlew build` produces the jar in `build/libs/`, and
`./gradlew test` runs the unit tests. `./gradlew runServer` starts a local Paper 1.21 test server with the
plugin (from the `run-paper` Gradle plugin).

Dependencies in `build.gradle` are all `compileOnly`, because the plugins above provide them at runtime:

- `io.papermc.paper:paper-api:1.21-R0.1-SNAPSHOT` from repo.papermc.io
- `libs/gringotts-3.0.1.jar` (a local jar, kept in the repository)
- `com.github.Ghiojo:Skysong-Special-Items:1.3.0` (API 1.16.0), `com.github.Ghiojo:SkysongStats:1.4.0` and
  `com.github.Ghiojo:SkysongNPCs:1.2.0` (API 0.25.0) from JitPack. SkysongNPCs 1.2.0 itself needs Skysong_Items
  built from tag 1.3.0 or newer, and so does NPC upkeep (its item mark is kept through transforms).
  `com.github.Ghiojo:SkysongClaims:1.0.0` (API 1.0.0; JitPack publishes its `api` module under the repository's
  name) and `com.github.Ghiojo:SkysongCalendar:1.0.0` (API 1.0.0) and `com.github.Ghiojo:SkysongCrafting:1.2.0` are also from JitPack. Ghiojo repositories are always `com.github.Ghiojo:<RepoName>:<tag>`, with no `:api` module.
- `me.clip:placeholderapi:2.11.6` from repo.extendedclip.com

Tests use JUnit 5 and SnakeYAML only.

## The data folder

Everything lives in `plugins/SkysongEconomy/`. Files marked "copied" are written from the jar the first time
the plugin needs them and never overwritten after, so your edits are kept. Delete a file to get the default back.

```
plugins/SkysongEconomy/
├── config.yml                      copied   MySQL connection
├── messages.yml                    copied   every player-facing text
├── menus.yml                       copied   shared menu button icons
├── prices.yml                      copied   how many decimals prices keep
├── economy-and-logistics.yml       copied   E&L skills, slots, delivery times, ledger fine
├── architite_coins/                copied   the three coin item templates
│   ├── architite_pinch.yml
│   ├── architite_pouch.yml
│   └── architite_pound.yml
├── items/                          optional fallback item templates, see below
│   └── <material_id>.yml
├── ledgers/                        example  one trade ledger per file
│   └── smugglers.yml                        only created when the folder doesn't exist
├── businesses/
│   ├── types.yml                   copied
│   ├── tiers.yml                   copied
│   ├── access.yml                  copied
│   ├── shifts.yml                  copied
│   ├── training.yml                copied
│   ├── npcs.yml                    copied   business NPC slots (only read with SkysongNPCs installed)
│   ├── modules.yml                 copied   which skills give module picks, and their pools
│   └── block.yml                   copied   business nameplate
├── modules/
│   └── sworn_oath.yml              copied   example module; add one file per module
└── nodes/
    ├── settings.yml                copied
    ├── groups/<id>.yml             yours    loot groups
    ├── random/<id>.yml             yours    random node tables
    └── farm/
        ├── resources/<id>.yml      yours    farm resources (what a primer grows)
        └── types/<id>.yml          yours    farm types (which resources a farm node takes)
```

- **Items come from Skysong_Items.** Every `item:` in a ledger, loot, primer or upkeep file is written the way
  Skysong_Items loads an item: the id `/si loaditem` takes, which is the saved item's file under `GeneratedItems/`
  without `.yml`, folder included, such as `charcoal` or `material/charcoal`. The plugin loads it with
  `ItemTemplates.create(id)` of the public API (`items/SavedSkysongItemFactory`). Nothing is copied into this
  plugin's folder.
  - Prices, good types, public events and the check of what a player holds (a primer, an export, upkeep stock) go
    by the item's `material_id` tag, so the plugin reads that tag from the saved item when it reads the file
    (`items/SavedItemIds`). An item without the tag is known by its load id and can be handed out, but has no price
    and cannot be recognised in a player's hands.
  - Two saved items with the same material id count as the same item: the first one a file names is the one
    handed out, and the console says so.
  - An unknown id is refused when the file is read: the entry is skipped with a console warning.
- **`items/`** is an optional fallback and can stay empty: a `<material_id>.yml` template here (Skysong_Items
  template format) is used only for an id that Skysong_Items has no saved item for. The folder is
  `PluginPaths.items()`.
- The node folders have no bundled examples. Until you create files there, no random table or farm type exists
  and `/skyeco node create` has nothing to use. See [Nodes](07-nodes.md) for each file's format.
- Every key of every file is described in the [Configuration reference](09-configuration-reference.md).

## What needs a restart, and what reloads

| Change | How to apply it |
| --- | --- |
| `nodes/groups`, `nodes/random`, `nodes/farm/resources`, `nodes/farm/types` | `/skyeco node reload` |
| `nodes/settings.yml` | Restart |
| Anything in `businesses/`, `economy-and-logistics.yml`, `ledgers/` | Restart |
| `messages.yml`, `menus.yml`, `prices.yml`, `config.yml` | Restart |
| Items saved in Skysong_Items (and `items/` templates) | Read when an item is made, so changes to a saved item show at once; but ledgers and node files only accept an item if it existed when they were read, so reload or restart after saving a new one |

## Database connections

The plugin opens three MySQL connections, all from `config.yml`: one for the price database and good types
(main), one for the business system and one for the nodes system. Each is opened lazily and reopened if MySQL
closed it (`ConnectionProvider`). Tables are created on start-up; see [Database](10-database.md).

If the database can't be reached at start-up, the plugin logs a SEVERE error and keeps running with nothing
loaded; repositories reconnect on their next query.

## When a feature turns itself off

A feature that can't read its config logs one SEVERE line saying which file and key is wrong, then stays off
while the rest of the plugin runs:

- "Businesses are disabled until this is fixed: ..." means one of `businesses/types.yml`, `tiers.yml`,
  `access.yml`, `shifts.yml`, `training.yml` or `economy-and-logistics.yml` is broken. No `/skyeco business`,
  `/skyeco tokens` or `/skyeco modifier` commands exist then, and nodes are off too.
- "Nodes are disabled until this is fixed: ..." means `nodes/settings.yml` is broken.
- "Business NPC slots are off until this is fixed: ..." means `businesses/npcs.yml` is broken. Existing NPCs
  stay as they are; the NPCs button and the `npcs` and `dismissnpc` commands are missing until it is fixed.
- "Business modules are off until this is fixed: ..." means `businesses/modules.yml` is broken. Picked modules
  stay saved; the Modules button and the `modules` and `clearmodule` commands are missing until it is fixed. A
  broken file in `modules/` only skips that module, with a warning.
- "NPC upkeep is off until this is fixed: ..." means `npc-upkeep.yml` is broken. Saved upkeeps and stock stay
  in the database; the Upkeep button, the item trait sync, the name and sheet lines and `/skyeco upkeep` are missing
  until it is fixed. Without SkysongNPCs or Citizens, upkeep is off with an info line instead.
- Smaller files fall back instead of disabling anything: a broken `prices.yml` keeps 1 decimal, a broken
  `menus.yml` uses default icons, a broken `businesses/block.yml` turns business nameplates off, and a broken
  `messages.yml` uses the bundled texts.
