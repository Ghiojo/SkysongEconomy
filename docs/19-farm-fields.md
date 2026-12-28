# Farm node fields

A farm node can have a **field**: a WorldGuard region that shows what is planted in the node. While a primer is
planted, the field's floor changes and schematics, single blocks, CraftEngine furniture and animals appear on it; when
the primer is taken out or given back, everything goes and the floor is exactly as staff built it.

Fields are **purely visual**. Harvesting, boosters and yields stay in the node block's menu.

```
node (farm) --has--> field (WorldGuard region + base blocks)
planted resource --field: <look>--> look file --> pieces, ground, animals --> drawn in the field
```

Fields need **WorldGuard**. **WorldEdit** (saving schematics from a selection), **CraftEngine** (custom blocks and
furniture) and **SkysongCalendar** (seasonal looks) are optional. Code: `nodes/field/**` (Bukkit-free and tested),
`nodes/field/server`, `integration/{worldguard,worldedit,craftengine}`, `listeners/Field*`, `bootstrap/FieldFeature`.

## Setting one up

1. Build the floor and make a WorldGuard region around it (`//wand`, `/rg define north_field`).
2. `/skyeco node field set <node> north_field dirt,coarse_dirt` or with a named set: `... #soil`.
3. `/skyeco node field show <node>` marks the usable blocks with particles; orange is the edge.
4. Give the farm resource a look: add `field: wheat` to `nodes/farm/resources/<id>.yml` and write
   `nodes/fields/looks/wheat.yml`. `/skyeco node reload`.
5. `/skyeco node field preview <node> <resource>` draws it without planting. Tune, `reload`, preview again.

## Which blocks are used

A **usable block** (cell) is a base block inside the region with free space directly above it. Only cells are built
on, and only the space above cells is used.

- The region can be any shape; blocks of other types inside it (paths, fence posts, a well) are never touched and
  nothing is placed over them.
- "Free space" is what `empty-blocks` in the settings lists (default `air`).
- A piece is placed only when **every** block it needs is free and every column of its footprint stands on a cell at
  the same height. A piece that doesn't fit, also in height, is not placed at all; it is never cut short.
- Two fields can't share a usable block.

## Files

All under `plugins/SkysongEconomy/nodes/fields/`. `/skyeco node reload` reads them again.

| File | What |
| --- | --- |
| `settings.yml` | Switch, base block sets, empty blocks, limits, animation, protection, animal checks. Every key is commented in the file |
| `looks/<id>.yml` | What a field shows for a resource |
| `schematics/<id>.yml` | A saved piece. Plain text, written by `node schematic save`, editable by hand |

Blocks are written the same way everywhere: `dirt`, `wheat[age=7]`, `ce:default:rich_soil`,
`ce:default:palm_log[axis=y]`.

### A look

```yaml
# nodes/fields/looks/sheep.yml
ground:                                 # what the floor turns into; leave out to keep the base blocks
  - {block: grass_block, weight: 7}
  - {block: coarse_dirt, weight: 3}

features:                               # counted pieces, placed first, in this order
  - schematic: shelter
    count: 1
    where: corner                       # edge | corner | center | anywhere
  - schematic: [trough_a, trough_b]     # a list picks one per copy
    count: {per-animals: 4, max: 3}     # or {per-cells: 50, min: 1, max: 4}
    where: edge
    gap: 0                              # empty cells kept around each copy

fill:                                   # packed over the rest of the floor
  order: scattered                      # rows | scattered
  pieces:
    - {block: short_grass, density: 30, walkable: true}
    - {schematic: haystack, density: 6}
    - {furniture: "default:bucket", density: 2, size: {x: 1, y: 1, z: 1}}

animals:
  - entity: sheep
    count: {per-cells: 12, min: 2, max: 16}
    movement: wander                    # wander | still
    baby-chance: 20
    silent: false

seasonal:                               # optional, needs SkysongCalendar
  - when: {seasons: ["Vinse'er"]}
    look: sheep-winter
```

- **`density`** is the share of the floor a fill piece should cover, in percent. Densities that add up to 100 pack
  the field as tightly as the shapes allow.
- A piece is one of `schematic`, `block` or `furniture`. `rotate: false` stops a piece being turned; pieces with
  CraftEngine blocks are not turned unless you write `rotate: true`.
- `walkable: true` lets animals stand on the cells of a piece (short grass, flowers).
- A plain crop needs no schematic: `fill: {pieces: [{block: "wheat[age=7]", density: 100}]}`.

### Seasonal looks

`seasonal:` lists other looks to show at given times of the IC year, so winter wheat can look dead. `when:` is
written exactly like a calendar modifier's (`seasons`, `dates`, `festival`; see [Nodes](07-nodes.md)). The first entry
that is on today wins; when none is, the look itself is shown.

- A seasonal look is a whole look file with its own ground, pieces and animals. Its own `seasonal:` is not followed.
- Fields change at the start of an IC day, on a calendar reload and on `node reload`. The planting's arrangement is
  reused, so a seasonal look with the same shapes and densities keeps every piece on its cell.
- A field in unloaded chunks changes when someone comes near.
- A node with calendar modifiers off (`node setmodifiers <id> off`) ignores seasons.
- Without SkysongCalendar `seasonal:` is ignored, with one console note.

### A schematic

Select a box with the WorldEdit wand and run `/skyeco node schematic save <id>`. The lowest layer of the selection
sits on top of the ground. Air is not saved. CraftEngine blocks are saved by their own id and CraftEngine furniture
with its id, variant, exact position and facing.

```yaml
size: {x: 3, y: 1, z: 1}
footprint: columns            # columns: only columns that hold something | box: the whole selection
blocks:
  - {at: [0, 0, 0], block: "spruce_trapdoor[facing=west,open=true]"}
  - {at: [2, 0, 0], block: "ce:default:feed_box"}
furniture:
  - {at: [1.5, 1.0, 0.5], yaw: 90, id: "default:salt_lick", variant: ground}
```

Save with `box` when a furniture model is wider than its block, so the whole selection is reserved.

## Commands

All under `/skyeco node`, with the `skysongeconomy.nodes` permission.

| Command | What it does |
| --- | --- |
| `field set <node> <region> <blocks\|#set> [world]` | Declares the field. Refused when the region is missing, too large, has no usable block or overlaps another field |
| `field unset <node>` | Takes the field away (clearing it first). The region stays in WorldGuard |
| `field info <node>` | Region, base blocks, usable blocks, what is drawn, animals in the world |
| `field show <node>` | Marks the usable blocks with particles for a few seconds |
| `field preview <node> <resource\|#clear>` | Draws a resource's look without planting. Only on an empty farm. Goes on `#clear`, planting, reload and restart |
| `field refresh <node\|#all>` | Draws again from the files as they are now. Fields keep what they show when files change, so use this after editing a look |
| `schematic save <id> [box] [replace]` | Saves your WorldEdit selection |
| `schematic list` / `paste <id>` / `delete <id>` | Lists; pastes the blocks at your feet (ordinary blocks, no furniture); deletes |

## How it stays correct

- **Journal.** Before the first block changes, everything the planting will place is saved in one database row
  (`node_field_plantings`): each block with what was there before, the furniture, the animals and the cells they may
  walk on. Clearing reads only that row, so editing or deleting a look never breaks a planted field.
- **Only its own blocks.** Clearing puts a block back only where the field's block still stands (in any state: a
  crop that grew is still the field's). A block someone replaced is left alone and counted in a console note.
- **Crashes.** A field caught mid-fill or mid-clear is finished at the next start.
- **Protection.** Field blocks don't grow, spread, fade, burn, flow or get trampled, and players can't break or use
  them (`protection.players-may-break`). Staff with `skysongeconomy.nodes` can.
- **Animals** are not saved with their chunk. They are spawned when the chunk loads and can't be hurt, bred, leashed
  or ridden. Each check (`animals.border-check-ticks`) an animal standing off the walkable cells is put back; the
  border is the usable floor, not the region.
- **Furniture** is placed when the field has finished filling and removed first when it empties. It is found again by
  position and id.

## Other plugins

| Plugin | Note |
| --- | --- |
| WorldGuard | Required for fields. If a region denies `mob-spawning`, plugin spawns are cancelled unless `mobs.block-plugin-spawning: false` is set in WorldGuard's config; staff online are told once per field |
| WorldEdit | Only for `schematic save` |
| CraftEngine | Its blocks load after start: fields are drawn once it has announced them, and files are read again on each CraftEngine reload. CraftEngine crops that grow by themselves stay the field's blocks. Furniture a look names that CraftEngine doesn't have is reported when planted |
| SkysongCalendar | Only for seasonal looks |

Compiled against WorldGuard 7.0.17 and WorldEdit 7.3.18 (the last built for Java 21; the API used is unchanged in
newer ones) and CraftEngine 26.12.1.

## Events and storage

`api/nodes/FarmFieldPopulatedEvent` and `FarmFieldClearedEvent` fire when a field has finished filling or emptying,
with a `FarmFieldInfo`. Tables: `node_fields` (one row per field) and `node_field_plantings` (one row per drawn
field, with the compressed journal).

## Cost

An idle field costs nothing. Scanning and planning run once per planting, capped by `limits`. Placing is spread over
ticks (`animation.pieces-per-tick`). Protection is a per-chunk lookup. Animals cost one lookup per animal per check.
