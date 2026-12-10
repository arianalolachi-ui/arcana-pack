# Where things live in Noita's data

Paths are relative to the reference folder (`%USERPROFILE%\Noita Reference`). Checked against Noita version hash
`9dbd52ce` (December 2026). Descriptions are our own summaries; read the files for the details.

The game is a C++ engine (entities with components, pixel physics) driven by **Lua scripts** and **XML**. Lua holds
most game rules; physics, rendering and component behaviour are in the engine and only their settings are visible.

## Engine reference (start here when a name is unknown)

| File | What |
|---|---|
| `tools_modding/component_documentation.txt` | Every entity component and its fields (types and defaults) |
| `tools_modding/lua_api_documentation.txt` (`.html`) | Every Lua API function the engine exposes |
| `tools_modding/lua_debugging.txt` | How the dev build runs and debugs Lua |
| `mods/example`, `mods/nightmare`, `mods/starting_loadouts`, `mods/daily_practice` | Official example mods (how hooks and appends work) |
| `data/magic_numbers.xml` | Global tuning constants and design switches |
| `data/translations/common.csv` | All game text; column `en` is English. Keys look like `$action_bomb` |
| `data/schemas/` | XML schemas for entity files |

## Wands and spells (staves module)

| Path | What |
|---|---|
| `data/scripts/gun/gun.lua` | **The casting loop.** Deck / hand / discarded piles, drawing, mana per spell, reload. Key functions: `_start_shot`, `_draw_actions_for_shot`, `draw_actions`, `draw_action`, `play_action`, `_handle_reload`, `move_discarded_to_deck`, `order_deck`, `add_projectile_trigger_*` (trigger/timer/death payloads) |
| `data/scripts/gun/gun_actions.lua` | **Every spell**: id, type, mana, max uses, spawn levels and chances, price, and an `action` function that edits the shot state (`c.fire_rate_wait`, `c.spread_degrees`, `current_reload_time`, draws more spells...) |
| `data/scripts/gun/gun_enums.lua` | Spell type constants (`ACTION_TYPE_PROJECTILE` ... `ACTION_TYPE_PASSIVE`) |
| `data/scripts/gun/gunaction_generated.lua`, `gunshoteffects_generated.lua`, `gun_generated.lua` | Default values of the per-spell config, per-shot state (`c`) and wand config (engine-generated) |
| `data/scripts/gun/gun_extra_modifiers.lua` | Modifiers applied from outside the deck (perks, always-on effects) |
| `data/scripts/gun/procedural/gun_procedural.lua` | **Random wand generation**: `generate_gun(cost, level)`, `get_gun_data`, `apply_random_variable` (how a wand's budget is spent on stats), `wand_add_random_cards` |
| `data/scripts/gun/procedural/wand_level_XX(_better).lua`, `wand_unshuffle_XX.lua` | Wand drops per depth level (they call the generator with a cost and level) |
| `data/scripts/gun/procedural/wands.lua` | Wand sprite table, each with the stat ranges it suits |
| `data/scripts/gun/procedural/starting_wand.lua`, `starting_bomb_wand.lua` | The two starting wands |
| `data/entities/projectiles/deck/*.xml` | The projectile entity each spell spawns (`ProjectileComponent`: speed, damage, lifetime, explosion) |
| `data/entities/base_wand.xml` | Wand entity template (`AbilityComponent` holds the wand's stats) |

Spell types: PROJECTILE, STATIC_PROJECTILE (fields/clouds), MODIFIER, DRAW_MANY (multicast and formations), MATERIAL,
OTHER (deck manipulation, e.g. divide/duplicate), UTILITY (teleports, summon, etc.), PASSIVE (works while held).
`$Q spells --type X` lists each group.

## Perks, shops and the Holy Mountain (perks module)

| Path | What |
|---|---|
| `data/scripts/perks/perk_list.lua` | **Every perk**: id, text keys, stackable flags, enemy use, and the `func` run on pickup |
| `data/scripts/perks/perk.lua` | Spawning and pickup: `perk_get_spawn_order`, `perk_spawn_many`, `perk_pickup`, `perk_reroll_perks` |
| `data/scripts/perks/*.lua` (others) | Scripts for individual perk effects |
| `data/scripts/biomes/temple_altar*.lua`, `temple_shared.lua`, `temple_wall*.lua` | The Holy Mountain between biomes: perk altar, shop, healing, and what happens when the player damages it |
| `data/scripts/items/generate_shop_item.lua` | Shop stock: `generate_shop_item` (spells), `generate_shop_wand`; prices by depth |
| `data/scripts/perks/perk_reroll.lua` | Reroll machine |

## World: biomes, layout, secrets (world module)

| Path | What |
|---|---|
| `data/biome/_biomes_all.xml` | Maps each colour of the biome map to a biome file, and the map's vertical offset |
| `data/biome_impl/biome_map.png` | **The world layout**: 70 x 48 cells of 512 x 512 px. `$Q biomes` prints the stack with depths |
| `data/scripts/biome_map.lua` | Loads the map (mods can replace it); `biome_map_newgame_plus.lua` for NG+ |
| `data/biome/<biome>.xml` | Per-biome terrain settings: materials, wang tiles, background, limits, fog, music |
| `data/scripts/biomes/<biome>.lua` | **Per-biome spawn tables**: `g_small_enemies`, `g_big_enemies`, `g_unique_enemy`, `g_items`, `g_props`, `g_structures`... with probabilities and spawn functions |
| `data/biome_impl/<biome>/` and `data/wang_tiles/` | Herringbone wang tile sheets (room shapes) and hand-made pixel scenes |
| `data/biome/_pixel_scenes.xml` | Fixed, hand-placed scenes (secret rooms, landmarks) and where they go |
| `data/biome_impl/biome_modifiers/`, `data/scripts/biome_modifiers.lua` | Random per-run biome variants (e.g. wet, frozen, foggy) |
| `data/scripts/biomes/orbrooms/`, `data/scripts/items/orb_*.lua` | Orb rooms and orb pickup |
| `data/scripts/magic/` | Secrets and world magic: `fungal_shift.lua`, `moon_altar.lua`, `dark_moon_altar.lua`, `kantele.lua`, `ocarina.lua`, `null_room/`, `greed_curse/` |
| `data/scripts/newgame_plus.lua` | What changes in New Game+ |
| `data/scripts/persistent_flags.lua` | Unlock flags that persist between runs |

Main-column biome stack (from `$Q biomes`, version above; English names from `common.csv`): surface hills and the
mountain entrance; Mines (`coalmine`), Holy Mountain (HM), Coal Pits (`excavationsite`), HM, Snowy Depths
(`snowcave`), HM, Hiisi Base (`snowcastle`), HM, Underground Jungle (`rainforest`, fungal caverns beside it), HM,
The Vault (`vault`), HM, Temple of the Art (`crypt`), the last HM wall, then lava, a solid wall and `the_end` at the
bottom. Boss rooms and side areas (desert, lake, forest, tower...) are off the main column: use `$Q biomes --grid`.

## Creatures (bestiary module)

| Path | What |
|---|---|
| `data/entities/animals/*.xml` | Every enemy (~190): health (`DamageModelComponent`), AI (`AnimalAIComponent`), attacks, drops |
| `data/entities/animals/boss_*/` | Bosses: each a folder with the boss entity, its attack projectiles and scripts |
| `data/entities/base_enemy_basic.xml`, `base_enemy_flying.xml`, `base_humanoid.xml` | Shared enemy templates |
| `data/scripts/animals/` | Enemy behaviour scripts |
| `data/genome_relations.csv` | Faction relations (who attacks whom) |
| `data/scripts/biomes/<biome>.lua` | Which enemies spawn where (see World) |

## Materials and alchemy (materials module)

| Path | What |
|---|---|
| `data/materials.xml` | **Every material** (`CellData` / `CellDataChild`: liquid, powder, gas, solid, fire, burnable, density, etc.) and **every reaction** (`<Reaction>`: inputs, outputs, probability). About 290 materials, 330 reactions |
| `data/materials_gfx/` | Material textures (art: never copy) |
| `data/scripts/magic/fungal_shift.lua` | Fungal shift (material swaps) |
| `data/scripts/items/potion*.lua` | Flasks and what they can contain |
| `data/scripts/status_effects/` | Status effects from materials (wet, oiled, on fire, polymorph...) |

## Player and items

| Path | What |
|---|---|
| `data/entities/player_base.xml`, `player.xml` | Player entity: health, flying, inventory, kick |
| `data/global/player_stats.xml` | Player stat defaults |
| `data/scripts/items/` | Item scripts: hearts, chests, flasks, gold, spell refresh, runestones |
| `data/scripts/item_spawnlists.lua` | Random item and chest loot tables |
