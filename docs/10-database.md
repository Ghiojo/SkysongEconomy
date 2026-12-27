# Database

The plugin stores everything in MySQL (InnoDB), over plain JDBC. Tables are created on start-up by
`data/database/DatabaseSchema.createTables`, which also adds columns added after a table first shipped
(`ADDED_COLUMNS`) and makes columns optional when that changed later (`RELAXED_COLUMNS`). It never drops anything:
the old `import_slots` and `economy_businesses` tables are no longer used or created, and their rows are left alone.

## How data moves

- **Load once.** Each service calls its repository's `loadAll()` on start-up, on the main thread, and keeps
  everything in memory.
- **Write through, in the background.** Every change calls `save` or `delete` right away. In the business and node
  systems these are `Async...Repository` wrappers that queue the JDBC call on the feature's `BackgroundWriter`
  thread, in order. On shutdown the writer gets up to 10 seconds to finish.
- **Exceptions.** The price database (`PriceLedgerRepository`) and good types (`GoodTypeRepository`) write on the main
  thread, synchronously.
- **Connections.** Three `ConnectionProvider`s (main, business, nodes), each holding one connection that is reopened
  when MySQL closes it.
- **Cascades.** Child rows of a business use `ON DELETE CASCADE`, so deleting the business row removes them.
  Nodes deliberately have no foreign key to businesses: a deleted business makes its nodes unowned instead.

Times are stored as epoch milliseconds (`BIGINT`), money as `DECIMAL(19, 4)`, characters as `player_uuid` +
`profile`.

## Tables

| Table | Holds | Repository | Key columns |
| --- | --- | --- | --- |
| `price_ledger` | Base value of each item | `PriceLedgerRepository` | `materialId` (PK), `expression`, `cost` (value at the last change) |
| `good_types` | Good type tags | `GoodTypeRepository` | `goodType`, `materialId` |
| `businesses` | Every business | `SqlBusinessRepository` | `id` (PK), `display_name`, `type_id`, `tier`, `owner_uuid`/`owner_profile` (NULL for server-owned), `world`/`x`/`y`/`z` (NULL without a block), `shift_message` |
| `business_workers` | Hires | `SqlBusinessRepository` | (`business_id`, `player_uuid`, `profile`), `hired_at` |
| `business_skill_picks` | Picks (a skill can repeat) | `SqlBusinessRepository` | `id` (auto), `business_id`, `skill_id`, `picked_at` |
| `business_access_groups` | Saved access groups | `SqlAccessRepository` | (`business_id`, `group_id`), `position` (order), `permissions` (comma list), `training_price` |
| `business_access_members` | Members of custom groups | `SqlAccessRepository` | (`business_id`, `group_id`, `player_uuid`, `profile`) |
| `business_vaults` | Vault balances | `SqlVaultRepository` | `business_id` (PK), `balance` |
| `gathering_tokens` | Token balances | `SqlTokenRepository` | (`player_uuid`, `profile`), `balance` |
| `business_ledgers` | Selected ledgers | `SqlLedgerSelectionRepository` | (`business_id`, `ledger_id`), `selected_at` |
| `business_deliveries` | Ordered imports until collected | `SqlDeliveryRepository` | `id` (UUID), `business_id`, `ledger_id`, `import_id`, `delivery_time_id`, `items` (`id:amount;...`), orderer, `price`, `ordered_at`, `arrives_at`, `pier_id` (NULL without a pier; added later), `tags` (`a,b`; added later) |
| `piers` | Piers plugins created (`source` = the plugin), and changes made to piers from `piers.yml` (`source` = `config`, `name` NULL) | `SqlPierRepository` | `id` (PK), `source`, `name`, `icon`, `description` (JSON), `open`, `data` (JSON), `loss_chance` (NULL keeps the file's), `created_at` |
| `pier_loss_modifiers` | Loss modifiers set through the API or `/skyeco pier modifier` | `SqlPierRepository` | (`pier_id`, `modifier_id`) PK, `amount`, `percent`, `tag` (NULL = every shipment), `set_at` |
| `price_modifiers` | Price modifiers | `SqlModifierRepository` | `id` (`m1`...), `type`, `target` (e.g. `ledger:smugglers`), `applies_to` (`imports`, `exports`, `both` or `claims`), `percent` (the amount), `kind` (`percent` or `flat`; added later, existing rows are `percent`), `display_name`, `expires_at` (NULL = never), `created_by`, `created_at` |
| `business_shifts` | Shifts from start until pay is retrieved | `SqlShiftRepository` | `id`, `business_id`, character, `started_at`, `required_seconds`, `worked_seconds`, `money`, `tokens`, `vault_cut`, `finished_at` (NULL while running) |
| `business_training` | Running training sessions only | `SqlTrainingRepository` | `id`, `business_id`, character, `started_at`, `required_seconds`, `worked_seconds`, `price` |
| `nodes` | Every node | `SqlNodeRepository` | `id` (PK), `kind` (`random`/`farm`), `source` (table or type id), `tier`, `owner_kind` (public/unowned/business), `owner_business`, `display_name`, block position, `modifiers_enabled` (calendar modifiers apply; added later, default true) |
| `node_plantings` | What is planted in each farm node | `SqlPlantingRepository` | `node_id` (PK, FK to nodes), `resource_id`, `farm_type`, `business_id`, planter, `items` (serialised stacks, `MEDIUMBLOB`) |
| `node_primer_returns` | Primers waiting for an offline planter | `SqlPrimerReturnRepository` | `id`, `player_uuid`, `items` |
| `business_module_targets` | Which NPCs an owner chose for a module benefit that goes to a number of NPCs | `SqlModuleTargetRepository` | (`business_id`, `pick_order`, `effect`, `npc_uuid`) PK: `pick_order` is the module pick's, `effect` is the effect's place in the module's list from 0; `business_id` FK, rows go with the business; `chosen_at` |
| `business_modules` | Which modules each business picked | `SqlModulePickRepository` | (`business_id`, `pick_order`) PK: `pick_order` counts up within a business, higher is newer; `business_id` FK, rows go with the business; `skill`, `module_id`, `picked_at` |
| `business_npc_applied` | What the plugin changed on each business NPC's SkysongStats sheet, to undo exactly that | `SqlNpcAppliedRepository` | (`npc_uuid`, `kind`, `target`): `kind` `stat` with `modifier_id` and `amount`, or `kind` `proficiency` with `tier_before` and `tier_applied`. Rows go with the `business_npcs` row |
| `npc_upkeep` | Every NPC with an upkeep, and NPCs whose upkeep staff took away by hand | `SqlUpkeepRepository` | `npc_uuid` (PK), `profile` (NULL when set to none by hand), `set_by_hand`, `state` (`MAINTAINED`/`UNMAINTAINED`), `next_due`, `changed_at` |
| `npc_upkeep_stock` | What is in each NPC's Upkeep chest | `SqlUpkeepStockRepository` | `npc_uuid` (PK), `items` (serialised stacks, `MEDIUMBLOB`) |
| `claim_prices` | SkysongClaims Claims' asking prices, before modifiers | `SqlClaimPriceRepository` | `claim_id` (PK, lower case), `expression` (a price expression), `set_by`, `set_at` |
| `claim_sales` | Every Claim bought, as `ClaimPurchaseEvent` reported it | `SqlClaimSaleRepository` | `id` (PK, counts up), `claim_id` (indexed), `claim_type`, `buyer_uuid`, `buyer_profile`, `asking_price`, `modifier_total`, `paid`, `modifiers` (JSON list of each `AppliedModifier`), `seller` (JSON of the `Seller`, NULL for a server sale), `seller_paid_later`, `sold_at` |
| `claim_listings` | Claims on sale for their owners rather than the server | `SqlClaimListingRepository` | `claim_id` (PK), `listed_by_uuid`, `listed_by_profile`, `listed_at` |
| `claim_payouts` | Sellers' shares that couldn't be paid at once, paid when they join | `SqlClaimPayoutRepository` | `sale_id` + `account_uuid` (PK), `claim_id`, `amount`, `sold_at` |
| `economy_journal` | The economy journal: one row per movement of money or goods, never updated | `SqlJournalRepository` (writes batched by `AsyncJournalRepository`) | `sequence` (PK), `record_id`, `kind`, `subject_id`, `recorded_at`, `ic_year`/`ic_period`/`ic_day`/`ic_day_of_year`/`ic_week`/`ic_festival` (NULL without SkysongCalendar; `ic_week` NULL on festival days), actor, business id and name, `pier_id`, `node_id`, `claim_id`, `tags` (`,a,b,`), `trade`/`money`/`items`/`details` (JSON). See [Economy journal](17-economy-journal.md) |
| `business_npcs` | Which SkysongNPCs belong to which business | `SqlBusinessNpcRepository` | `npc_uuid` (PK, the SkysongNPCs id), `business_id` (FK, rows go with the business), `source` (the slot it fills, e.g. `skill:martial`), `created_at` |
| `business_benches` | Which SkysongCrafting benches belong to which business (a bench to at most one) | `SqlBenchRepository` | (`world`, `x`, `y`, `z`) PK, the bench's block; `business_id` (FK, rows go with the business, indexed), `assigned_by` (a player's or plugin's name), `assigned_at` |

## Editing data by hand

Stop the server first: everything is cached in memory and the next change would overwrite your edit. Keep the
formats above (for example a delivery's `items` text, or a modifier's `target`). Rows that don't make sense on load
are handled where possible: two businesses (or nodes) on one block make the second lose its block, a planting whose
node is gone gives the primer back, and a broken price database entry is skipped with a warning.

## Adding a table

1. Add its `CREATE TABLE IF NOT EXISTS` to `DatabaseSchema.TABLES` (after any table it references).
2. To add a column to an existing table, add it to `ADDED_COLUMNS` as well, so servers that already have the table
   get it.
3. Write a repository interface in the feature package, a `Sql...Repository` in `data/database`, and an
   `Async...Repository` wrapper, and wire them in the feature's bootstrap with the feature's `BackgroundWriter`.
