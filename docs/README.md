# SkysongEconomy documentation

This folder explains every part of the SkysongEconomy plugin: what each feature does in game, how it is
configured, and how the code behind it is organised. It is written so that someone who has never seen the
code can maintain and extend it.

The documentation describes the code on `master` as of 2026-11-24 (after the economy journal PRs #76 to #89, version
1.1), which includes node boosters, calendar node modifiers (SkysongCalendar), business NPCs, business modules, NPC
upkeep, SkysongClaims, import piers, the public API events and the economy journal.

## Reading order

If you are new to the code, read these in order:

1. [Architecture](01-architecture.md): how the plugin starts, the packages, and the patterns every feature follows.
2. [Setup and dependencies](02-setup-and-dependencies.md): the plugins it needs, the data folder, building and testing.
3. Then the feature you want to work on.

## Features

| Document | What it covers |
| --- | --- |
| [Currency and money](03-currency-and-money.md) | Architite coins, Gringotts, how money is paid and taken |
| [Prices](04-prices.md) | The price database (`/skyeco ledger`), price expressions, good types (`/skyeco good`), price modifiers (`/skyeco modifier`) |
| [Businesses](05-businesses.md) | Business types, tiers, owners (including `#server`), workers, skill picks, access groups, the vault, shifts, training, Gathering Tokens, the business menu, business NPCs (slots, what an NPC receives, who may use them), modules and their effects, crafting benches and craft yield bonuses |
| [Economy and Logistics](06-economy-and-logistics.md) | Trade ledgers, imports and deliveries, exports, slots |
| [Import piers](16-import-piers.md) | Receiving piers, choosing one per import, loss chance and loss modifiers, tags, the Piers API and shipment events, `/skyeco pier` |
| [Nodes](07-nodes.md) | Random nodes, farm nodes, loot groups, primers, harvest costs, boosters, calendar modifiers (seasons, dates, festival), `/skyeco node` |
| [Claims](15-claims.md) | SkysongClaims Claims: connecting to SkysongClaims (prices, sales and sign prices are being built) |
| [NPC upkeep](14-npc-upkeep.md) | Items NPCs eat every cycle, the Upkeep chest, Unmaintained (name line, sheet line, menu, item trait), the crafting repair, `/skyeco upkeep` |
| [Economy journal](17-economy-journal.md) | The record of every movement of money and goods: record kinds, where the money goes, IC weeks, `journal.yml`, `EconomyRecordedEvent` |
| [Wiki prices](18-wiki-prices.md) | Publishing every base value as JSON files to GitHub for the wiki: the files, when and how it publishes, `wiki-prices.yml`, the token, `/skyeco wiki publish` |
| [Farm fields](19-farm-fields.md) | A WorldGuard region that shows what is planted in a farm node: looks, schematics, animals, CraftEngine blocks and furniture, seasonal looks, `/skyeco node field` and `schematic` |

## Reference

| Document | What it covers |
| --- | --- |
| [Commands and permissions](08-commands-and-permissions.md) | Every `/skyeco` command and every permission node |
| [Configuration reference](09-configuration-reference.md) | Every config file and folder, key by key |
| [Database](10-database.md) | Every table, and how data is loaded and saved |
| [Events, API and integrations](11-events-and-api.md) | Bukkit events, what other plugins can call, PlaceholderAPI, CMI, SkysongStats, SkysongNPCs, SkysongCalendar, SkysongItems |
| [Messages and menus](12-messages-and-menus.md) | `messages.yml`, `menus.yml`, the menu framework and its input slots |
| [Testing, known gaps and how-tos](13-testing-and-maintenance.md) | Unit tests, what isn't tested, known follow-ups, recipes for common changes |

## Words used throughout

| Word | Meaning |
| --- | --- |
| Player account | A Minecraft account (a UUID). Money and downtime belong to the account. |
| Character | One SkysongStats profile of a player account (`CharacterRef` = player UUID + profile name). Businesses, workers, Gathering Tokens and skills belong to characters. |
| Active character | The profile the player is playing right now. Commands that take `<player>` without `[profile]` use it. |
| Material id | The id of a Skysong item, stored in the item's `material_id` tag. Prices, ledgers and loot all name items by material id. |
| Staff | Anyone with the admin permission of the feature, for example `skysongeconomy.business.admin`. |
| Downtime | SkysongStats' activity resource. Spending it uses the pool the player picked with `/downtime preference`. |
| Gathering Tokens / Harvest Tokens | The same balance: whole-number tokens per character, earned from Gathering shifts and spent at nodes. Code calls them Gathering Tokens; node texts call them Harvest Tokens. |
| E&L | Economy and Logistics: imports and exports through trade ledgers. |
| Business NPC | An NPC of the SkysongNPCs plugin that fills one of a business's NPC slots. A skill in `businesses/npcs.yml` or a module gives the slots. |
| Module | A premade specialisation a business picks, one file in `modules/`. A skill in `businesses/modules.yml` gives the picks. |
| Level (of a skill) | How many of its skill picks a business spent on that skill. Amounts in config can follow it, or the tier. |
| Pier | A receiving pier: where an import is unloaded. Each has a loss chance that a shipment collected there is lost (seized). |
| Upkeep | Items an NPC registered for it eats every cycle from its Upkeep chest. One that misses a cycle is Unmaintained until its item is repaired by crafting or staff mark it maintained. |
| Refusal | A player action the rules don't allow. The code throws a `RefusedException` naming the `messages.yml` key that explains why. |
