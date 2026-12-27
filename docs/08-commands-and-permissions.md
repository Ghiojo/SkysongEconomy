# Commands and permissions

Everything is under `/skyeco` (aliases: `/skysongeconomy`, `/seconomy`, `/seco`, `/skye`). It was `/se` until CMI took that name. Every command tab-completes
its arguments.

Notation: `<required>`, `[optional]`, `a|b` means one of them. `<player> [profile]` names a character: the player
(online, or offline but known to the server) and one of their SkysongStats profiles; without the profile, the
character they are playing now.

## How the tree works

`commands/SkysongEconomyCommand` is the Bukkit executor. It hands every call to a root `CommandGroup` named after
`SkysongEconomyCommand.NAME` (`skyeco`), the one place the code names the command.
A `CommandGroup` checks its children's permissions, prints usage when the word is missing or unknown, and completes
child names (only the ones the sender may use). A group's own permission applies to everything under it, and each
child may add a stricter one.

| Group | Class | Group permission |
| --- | --- | --- |
| `/skyeco ledger` | `commands/ledger/LedgerCommand` | `skysongeconomy.ledger` |
| `/skyeco good` | `commands/good/GoodCommand` | `skysongeconomy.good` |
| `/skyeco business` | `commands/business/BusinessCommand` | `skysongeconomy.business` |
| `/skyeco tokens` | `commands/tokens/TokensCommand` | `skysongeconomy.tokens` |
| `/skyeco modifier` | `commands/modifier/ModifierCommand` | `skysongeconomy.modifiers` |
| `/skyeco node` | `commands/node/NodeCommand` | `skysongeconomy.nodes` |

`business`, `tokens` and `modifier` only exist while the business system is on; `node` only while nodes are on.

## `/skyeco ledger`: the price database

| Command | Extra permission | Does |
| --- | --- | --- |
| `view [materialId]` | | An item's base value and its expression; the held item without an id |
| `list` | | Every base value |
| `add [materialId] <expression>` | `skysongeconomy.ledger.add` | Sets a base value |
| `remove [materialId]` | `skysongeconomy.ledger.remove` | Removes one, unless another item uses it |

## `/skyeco good`: good types

| Command | Extra permission | Does |
| --- | --- | --- |
| `add [materialId] <goodType>` | `skysongeconomy.good.manage` | Tags an item (the held item without an id) |
| `remove [materialId] <goodType>` | `skysongeconomy.good.manage` | Removes the tag |

## `/skyeco business`

"Owner or staff" commands check that the sender's active character owns the business, or that they have
`skysongeconomy.business.admin`.

| Command | Who | Does |
| --- | --- | --- |
| `create <id> <type> <owner\|#server> [profile]` | staff | Turns the looked-at block into a tier 1 business |
| `delete <id> [confirm]` | staff | Without `confirm`, explains; with it, deletes (see [Businesses](05-businesses.md#deleting-a-business)) |
| `settier <id> <tier>` | staff | 1 to 5; lowering removes the newest hires, picks and NPCs that no longer fit |
| `setowner <id> <player\|#server> [profile]` | staff | Gives the business to a character or to the server |
| `clearpick <id> <number>` | staff | Frees one skill pick, numbered from 1 (oldest); names the NPCs removed with their slots |
| `npcsync <id>` | staff | Brings every NPC of the business in line with what it is owed now and lists what changed. It happens by itself when a business changes; use it after changing an NPC by hand in SkysongNPCs. Only with SkysongNPCs |
| `npcaccess <id> [list\|group] [allow\|deny <action>]` | owner, staff, or a group with `edit-npc-access` | What each access group may do with the business's NPCs. Alone or with `list` it lists every group, with a group it shows that group, and `allow`/`deny` change it. `<action>` is a SkysongNPCs action (`info`, `inventory-view`, `teleport`, ...) or one of its presets (`customer`, ...). Only with SkysongNPCs |
| `modules <id>` | owner or staff | Lists the business's module picks skill by skill, numbered within each skill |
| `clearmodule <id> <skill> <number>` | staff | Frees one module pick; `<number>` is the module's number within that skill in `modules` |
| `dismissnpc <id> <npc>` | staff | Removes one of the business's NPCs for good and frees its slot; `<npc>` is its number in `npcs`, or its id. Only with SkysongNPCs |
| `list` | staff | Every business |
| `move <id>` | owner or staff | Moves it to the looked-at block (also places a broken one) |
| `rename <id> <name...>` | owner or staff | Display name, up to 48 characters |
| `shiftmessage <id> <message...\|reset>` | owner or staff | Text for `ShiftStartEvent`; `{character}`, `{player}`, `{business}` |
| `hire <id> <player> [profile]` | owner or staff | Hires a character |
| `fire <id> <player> [profile]` | owner or staff | Removes a worker |
| `group <id> list` | owner or staff | Access groups, members, permissions, prices |
| `group <id> create\|delete <group>` | owner or staff | Custom groups |
| `group <id> allow\|deny <group> <permission>` | owner or staff | `train`, `order-imports`, `sell-exports`, `tend-farms`, `manage-npcs`, `edit-npc-access` |
| `group <id> price <group> <amount>` | owner or staff | Training price |
| `group <id> add\|remove <group> <player> [profile]` | owner or staff | Members of custom groups |
| `vault <id> [collect]` | owner or staff | Shows the vault; `collect` pays it out |
| `npcs <id>` | owner or staff | NPC slots by source, and each NPC with its number and what it is waiting for. Only with SkysongNPCs |
| `info <id>` | anyone with the group permission | Type, tier, owner, workers, picks, block, number of crafting benches |
| `bench assign <id>` | `skysongeconomy.business.bench` | Ties the looked-at SkysongCrafting bench to the business; a bench of another business moves. Only with SkysongCrafting |
| `bench unassign` | `skysongeconomy.business.bench` | Unties the looked-at bench from its business |
| `bench info` | `skysongeconomy.business.bench` | The looked-at bench's type, business, who tied it and when, and the business's craft yield bonuses as they stand (SkysongCrafting 1.2.0+) |
| `bench list <id>` | `skysongeconomy.business.bench` | The business's benches: type, block, who and when (also from the console) |
| `bench reloadyields` | `skysongeconomy.business.bench` | Reads `businesses/craft-yields.yml` again; warnings go to the console (also from the console; SkysongCrafting 1.2.0+) |

## `/skyeco tokens`: Gathering Tokens

| Command | Permission | Does |
| --- | --- | --- |
| `balance` | `skysongeconomy.tokens` | Your active character's tokens |
| `balance <player> [profile]` | `skysongeconomy.tokens.admin` | Someone else's |
| `add <player> <amount> [profile]` | `skysongeconomy.tokens.admin` | Adds (amount above 0) |
| `remove <player> <amount> [profile]` | `skysongeconomy.tokens.admin` | Removes; refused below 0 |
| `set <player> <amount> [profile]` | `skysongeconomy.tokens.admin` | Sets (0 or more) |

## `/skyeco modifier`: price modifiers

| Command | Permission |
| --- | --- |
| `list [target]` | `skysongeconomy.modifiers` |
| `add <type> <target> <amount> [for:<time>] [on:imports\|exports\|both\|claims] [name...]` | `skysongeconomy.modifiers.edit` |
| `set <type> <target> <amount> [for:<time>] [on:...] [name...]` | `skysongeconomy.modifiers.edit` |
| `remove <id>` | `skysongeconomy.modifiers.edit` |

Targets: `global`, `business:<id>`, `ledger:<id>`, `good-type:<type>`, `item:<material_id>`. Details in
[Prices](04-prices.md#price-modifiers-se-modifier).

## `/skyeco node`: gathering nodes (all staff)

| Command | Does |
| --- | --- |
| `create <id> <random\|farm> <table or type>` | Turns the looked-at block into a tier 1 node |
| `remove <id> [confirm]` | Deletes it (primers go back) |
| `move <id>` | Moves it to the looked-at block |
| `settier <id> <tier>` | Highest tier players can gather at |
| `setowner <id> <business\|#public>` | Gives it to a business, or makes a random node public |
| `settable <id> <table or type>` | Switches its random table or farm type |
| `rename <id> <name...\|#reset>` | Its own name (MiniMessage), or back to the table's |
| `setmodifiers <id> <on\|off>` | Whether [calendar modifiers](07-nodes.md#calendar-modifiers-nodesmodifiersidyml) apply to it |
| `info [id]` | Details; without an id, the node you look at |
| `list [business]` | Every node, or a business's |
| `odds <table> <tier> [when]` | Cost, level, each item's odds, average value; with `when` (`today`, a season, a day like `Rana 10`, `festival`) the calendar modifiers on then are counted |
| `modifiers [id]` | Today's IC date and the calendar modifiers on, or the ones on one node (needs SkysongCalendar) |
| `reload` | Reads the node files again |

## `/skyeco upkeep`: NPC upkeep (all staff)

Commands without an id act on the NPC you look at, within 8 blocks. See [NPC upkeep](14-npc-upkeep.md).

| Command | Does |
| --- | --- |
| `list [unmaintained]` | Every NPC with an upkeep: profile, state, next cycle |
| `info` | The NPC's profile and where it came from, state, cost per cycle, next cycle, cycles the stock covers |
| `set <profile\|none\|template>` | Gives it a profile by hand, takes its upkeep away, or lets its template decide |
| `mark <maintained\|unmaintained>` | Sets its state; maintained restarts the timer |

## `/skyeco claim`: SkysongClaims Claims

Only there when SkysongClaims is installed. Claim ids are SkysongClaims' (`rose_house`). Prices are price expressions,
usually a plain number. See [Claims](15-claims.md).

| Command | Permission | What it does |
| --- | --- | --- |
| `price set <claim> <price>` | `skysongeconomy.claims.admin` | Sets a Claim's asking price. A Claim on sale stays on sale at it |
| `price clear <claim>` | `skysongeconomy.claims.admin` | Removes it; a Claim the server was selling goes off sale |
| `price view <claim>` | `skysongeconomy.claims.admin` | The price, its expression and who set it |
| `sell <claim> [price]` | `skysongeconomy.claims.sell` | An owner puts their whole Claim on sale at the price they ask (required). Staff (`skysongeconomy.claims.admin`) put an unowned Claim on sale for the server, at the price given or the saved one |
| `unsell <claim>` | `skysongeconomy.claims.sell` | Any owner takes their Claim off sale, whoever listed it; staff can for any Claim. The price stays saved |
| `list` | `skysongeconomy.claims.admin` | Every Claim SkysongEconomy has on sale, with its price |
| `buy [claim]` | `skysongeconomy.claims.buy` | Shows what the Claim (named, or the one you stand in) costs and buys it when you confirm. The Buy button on a Claim sign does the same |

## `/skyeco pier`: receiving piers (all staff)

Permission `skysongeconomy.piers.admin`. See [Import piers](16-import-piers.md).

| Command | What it does |
| --- | --- |
| `list` | Every pier, open or closed, with its loss chance for untagged cargo and where it comes from |
| `info <pier>` | State, source, base and final chance, every loss modifier, every data value |
| `open <pier>` / `close <pier>` | Lets new orders pick it, or stops them. Shipments on their way still arrive |
| `chance <pier> <percent>` | Sets the base loss chance, 0 to 100 |
| `modifier set <pier> <modifier> <amount> [tag]` | Adds or replaces a loss modifier: `+5` points, `+10%` a tenth of the chance; with a tag, only for that cargo |
| `modifier remove <pier> <modifier>` | Removes one set by a command or plugin (one from `piers.yml` can only be replaced) |
| `reload` | Reads `piers.yml` again; changes made by commands and plugins stay |

## `/skyeco history`: the economy journal (staff)

Permission `skysongeconomy.history`. Only there while the [economy journal](17-economy-journal.md) is on.

| Command | What it does |
| --- | --- |
| `/skyeco history [page]` | The newest records, ten a page: real time, IC date, kind, who, business, items and money |
| `/skyeco history business <id> [page]` | Only that business's records |
| `/skyeco history pier <id> [page]` | Only imports to that pier |
| `/skyeco history player <name> [page]` | Records the player did, or paid or received money in (their characters' records too) |
| `/skyeco history kind <kind> [page]` | Only one record kind, such as `import-ordered` or `claim-bought` (tab completes) |

## `/skyeco wiki publish`: wiki prices (staff)

Permission `skysongeconomy.wiki.publish`. Publishes the [wiki prices](18-wiki-prices.md) to GitHub now, without
waiting for the minute after the last price change, and says how it went. With publishing off in `wiki-prices.yml`
it says so.

## Permissions

All are declared in `src/main/resources/plugin.yml`.

| Permission | Default | Allows |
| --- | --- | --- |
| `skysongeconomy.good` | everyone | The `/skyeco good` group |
| `skysongeconomy.good.manage` | op | `/skyeco good add` and `remove` |
| `skysongeconomy.ledger` | op | `/skyeco ledger view` and `list` |
| `skysongeconomy.ledger.add` | op | `/skyeco ledger add` |
| `skysongeconomy.ledger.remove` | op | `/skyeco ledger remove` |
| `skysongeconomy.business` | everyone | `/skyeco business`; owners can manage only their own businesses |
| `skysongeconomy.business.admin` | op | Every business command on every business; staff options in business menus |
| `skysongeconomy.business.bench` | op | `/skyeco business bench`: tying SkysongCrafting benches to businesses |
| `skysongeconomy.business.break` | op | Breaking business blocks (the business keeps its data until moved) |
| `skysongeconomy.tokens` | everyone | `/skyeco tokens balance` for yourself |
| `skysongeconomy.tokens.admin` | op | Seeing and changing anyone's tokens |
| `skysongeconomy.modifiers` | op | `/skyeco modifier list` |
| `skysongeconomy.modifiers.edit` | op | `/skyeco modifier add`, `set`, `remove` |
| `skysongeconomy.nodes` | op | Every `/skyeco node` command, and breaking node blocks |
| `skysongeconomy.nodes.tend-bypass` | op | Plant and take out primers at every farm node, whatever its owner and groups allow |
| `skysongeconomy.upkeep.admin` | op | Every `/skyeco upkeep` command |
| `skysongeconomy.claims.admin` | op | `/skyeco claim price` and `list`, and `sell`/`unsell` on any Claim for the server |
| `skysongeconomy.claims.buy` | everyone | `/skyeco claim buy` and the Buy button on Claim signs |
| `skysongeconomy.claims.sell` | everyone | `/skyeco claim sell` and `unsell` on your own Claims, and the Sell button on Claim signs |
| `skysongeconomy.piers.admin` | op | Every `/skyeco pier` command |
| `skysongeconomy.history` | op | `/skyeco history` |
| `skysongeconomy.wiki.publish` | op | `/skyeco wiki publish` |
| `skysongeconomy.*` | op | All of the above |

Players use most features through menus, not commands: right-click a business block or a node. Those menus check
the rules themselves (owner, member, access groups), not permissions, except that `skysongeconomy.business.admin`
marks a viewer as staff in business menus.

## Adding a command

1. Write a class implementing `SubCommand` (or extending the feature's base, such as `BusinessSubCommand`, which
   checks the argument count and turns a `BusinessException` into its message).
2. Register it in the feature's group (`BusinessCommand`, `NodeCommand`, ...), or return a new group from the
   feature's bootstrap so `SkysongEconomy.registerCommands` adds it under `/skyeco`.
3. Put every text it sends in `messages.yml`.
4. If it needs a new permission, declare it in `plugin.yml` and add it to `skysongeconomy.*`.
