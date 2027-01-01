# Projectile spells: Noita's list and ours

Every projectile, static projectile and utility spell in Noita (`data/scripts/gun/gun_actions.lua`, version `9dbd52ce`,
read 2026-12-28), and what stands for it here. Noita's ids are only for finding the original again: names, texts, numbers,
icons and sounds are ours. Modifiers, multicasts, and the utility spells that
work on a shot or on the row are in `MODIFIERS.md`. Commented-out spells are left out.

Ours follow the shape of the original (what is fast, slow, dear, limited, dangerous to yourself), not its numbers. Speeds are
in blocks a tick; a Noita spark bolt's 800 px/s is our 1.6.

## Done

| Noita | Ours | Since |
|---|---|---|
| LIGHT_BULLET, _TRIGGER, _TIMER, _TRIGGER_2 | Spark Bolt, with Trigger, with Timer, with Twin Trigger | batch 1 (twin) |
| BULLET, _TRIGGER, _TIMER | Magic Arrow and its versions | batch 1 (versions) |
| SLOW_BULLET, _TRIGGER, _TIMER | Arcane Orb and its versions | batch 1 (versions) |
| GRENADE, _TRIGGER | Fire Bolt, with Trigger | Phase 1 |
| RUBBER_BALL, BOMB, CHAINSAW, DIGGER, TELEPORT_PROJECTILE | Bouncing Burst, Bomb, Chainsaw, Digging Bolt, Teleport Bolt | Phase 1 |
| HEAVY_BULLET, _TRIGGER, _TIMER | Hammer Bolt and its versions | batch 1 |
| SPITTER, _TIER_2, _TIER_3 and their _TIMER | Crackle, Big Crackle, Wild Crackle, each with Timer | batch 1 |
| BUBBLESHOT, _TRIGGER | Drift Bubble, with Trigger | batch 1 |
| BOUNCY_ORB, _TIMER | Skipping Orb, with Timer | batch 1 |
| BUCKSHOT | Splinter Volley | batch 1 |
| AIR_BULLET | Gust | batch 1 |
| ARROW | Quarrel | batch 1 |
| LANCE | Sun Lance | batch 1 |
| POLLEN | Drifting Seed | batch 1 |
| DYNAMITE, GLITTER_BOMB | Blast Stick, Glimmer Charge | batch 2 |
| MINE, PIPE_BOMB and their _DEATH_TRIGGER | Pressure Crystal, Sleeping Crystal, each with End Trigger | batch 2 |
| BOMB_DETONATOR | Wake-up Call | batch 2 |
| ROCKET, _TIER_2, _TIER_3 | Comet Dart, Comet, Great Comet | batch 2 |
| GRENADE_TIER_2, _TIER_3, GRENADE_LARGE, GRENADE_ANTI, FIREBOMB | Great Fire Bolt, Vast Fire Bolt, Ember Drop, Rising Flame, Ember Flask | batch 2 |
| METEOR, NUKE, BOMB_HOLY | Falling Star, Cataclysm, Hallowed Bomb | batch 2 |
| BLACK_HOLE, _DEATH_TRIGGER, WHITE_HOLE | Hungry Void, with End Trigger, Overflowing Star | batch 3 |
| DISC_BULLET, _BIG, _BIGGER | Saw Disc, Great Saw Disc, Vast Saw Disc | batch 3 |
| EXPANDING_ORB, CURSED_ORB, SPIRAL_SHOT, GLOWING_BOLT, LANCE_HOLY, SPORE_POD | Swelling Orb, Hexed Orb, Whirling Orb, Held Light, Dawn Lance, Burr Pod | batch 3 |
| FIREBALL, ICEBALL, THUNDERBALL | Blazing Ball, Rime Ball, Storm Ball | batch 3 |
| LIGHTNING, BALL_LIGHTNING, LASER, MEGALASER | Thunder Strike, Loose Lightning, Light Ray, Great Light Ray | batch 3 |
| LUMINOUS_DRILL, LASER_LUMINOUS_DRILL, POWERDIGGER | Light Chisel, with Timer, Rock Breaker | batch 3 |
| CHAIN_BOLT, DEATH_CROSS, _BIG, FREEZING_GAZE | Leaping Bolt, Grave Mark, Great Grave Mark, Rime Gaze | batch 3 |
| HEAL_BULLET, ANTIHEAL, HOOK, SWAPPER_PROJECTILE | Mending Bolt, Bitter Mending, Grapple Bolt, Trading Bolt | batch 3 |
| TELEPORT_PROJECTILE_SHORT, _STATIC, _CLOSER | Short Hop, Way Back, Fetching Bolt | batch 3 |
| FREEZE_, REGENERATION_, ELECTROCUTION_, LEVITATION_, TELEPORTATION_FIELD | Rime Field, Mending Field, Storm Field, Lifting Field, Stray Field | batch 4 |
| VACUUM_ENTITIES, PURPLE_EXPLOSION_FIELD, CLOUD_THUNDER, METEOR_RAIN | Gathering, Violet Barrage, Thunderhead, Falling Sky | batch 4 |
| EXPLOSION, EXPLOSION_LIGHT, FIRE_BLAST, THUNDER_BLAST | Plain Burst, Pale Burst, Flame Burst, Thunder Burst | batch 4 |
| CRUMBLING_EARTH | Loose Earth | batch 4 |
| LONG_DISTANCE_CAST, SUPER_TELEPORT_CAST, TELEPORT_CAST, DELAYED_SPELL | Far Cast, Farther Cast, Foe Cast, Patient Cast | batch 4 |
| FIREWORK, MISSILE | Festival Comet, Seeking Comet | batch 5 |
| BLACK_HOLE_BIG, WHITE_HOLE_BIG | Great Hungry Void, Great Overflowing Star | batch 5 |
| INFESTATION, TENTACLE, WORM_SHOT | Skittering Swarm, Lashing Vine, Burrower | batch 5 |
| LASER_EMITTER, _FOUR, _CUTTER | Beam Lantern, Cross Lantern, Cutting Lantern | batch 5 |
| TNTBOX, TNTBOX_BIG, PROPANE_TANK | Powder Crate, Great Powder Crate, Fire Keg | batch 5 |
| WALL_HORIZONTAL, _VERTICAL, _SQUARE | Glowing Floor, Glowing Wall, Glowing Cage (not solid: they hurt; ours spare their caster, which Noita's may not: needs an in-game test) | batch 6 |
| TEMPORARY_WALL, TEMPORARY_PLATFORM | Passing Wall, Passing Step (`block/PassingBlock`, gone after 5 s) | batch 7 |
| EXPLODING_DUCKS, EXPLODING_DEER, BOMB_CART | Burst Geese, Volatile Elk, Runaway Cart (drawn as lights, no models yet) | batch 7 |
| SUMMON_HOLLOW_EGG, FISH | Hollow Shell, Stranded Fish | batch 7 |
| SLIMEBALL, ACIDSHOT, FLAMETHROWER, POISON_BLAST | Sludge Ball, Acid Ball, Flame Jet, Blight Burst | batch 8 |
| CLOUD_WATER, _OIL, _BLOOD, _ACID | Rain, Oil, Blood and Acid Cloud | batch 8 |
| MIST_RADIOACTIVE, _SLIME, _BLOOD | Blight, Ooze and Blood Mist | batch 8 |
| MATERIAL_WATER, _OIL, _BLOOD, _ACID, SOILBALL | Water, Oil, Blood and Acid Drops, Clod of Earth | batch 8 |
| CIRCLE_FIRE, _ACID, _OIL, _WATER | Ring of Fire, Acid, Oil, Water | batch 8 |
| TOUCH_WATER, _OIL, _BLOOD, _SMOKE | Turn to Water, Oil, Blood, Smoke | batch 8 |
| SEA_LAVA, _OIL, _WATER, _ACID, _ACID_GAS | Sea of Lava, Oil, Water, Acid, Fumes | batch 8 |
| VACUUM_POWDER, _LIQUID | Powder Vacuum, Liquid Vacuum | batch 8 |
| NUKE_GIGA, BOMB_HOLY_GIGA | Last Dawn, Hallowed Colossus (a blast over many ticks, `cast/HugeBlasts`) | batch 9 |
| BLACK_HOLE_GIGA, WHITE_HOLE_GIGA | Endless Hunger, Endless Overflow | batch 9 |
| DESTRUCTION, SUMMON_ROCK | Great Silence, Boulder (drawn as light, no model; not solid) | batch 9 |
| ALL_ACID, _NUKES, _DISCS, _ROCKETS, _DEATHCROSSES, _BLACKHOLES | All to Acid, Ruin, Saws, Comets, Graves, Voids (enemies' own shots too; a turned shot stays its shooter's) | modifiers |
| DARKFLAME | Dark Flame | batch 10 |
| SHIELD_FIELD, MAGIC_SHIELD, BIG_MAGIC_SHIELD | Shield Field, Circling Shields, Great Circling Shields (`engine/Guard`; the circling ones let their caster's own bolts by, which needs an in-game test in Noita) | batch 10 |
| PROJECTILE_THUNDER_FIELD, PROJECTILE_GRAVITY_FIELD | Shot Storm Field, Shot Well (bolts and enemies' shots, through `cast/OtherShots`) | batch 10 |
| MIST_ALCOHOL, ALCOHOL_BLAST, TOUCH_ALCOHOL, SEA_ALCOHOL | Spirit Mist, Spirit Burst, Turn To Spirits, Sea of Spirits | batch 11 |
| SWARM_FLY, _FIREBUG, _WASP, FRIEND_FLY | Fly Swarm, Ember Swarm, Wasp Swarm, Faithful Fly (projectiles in Noita too, not creatures: they circle whoever cast them) | batch 11 |
| TENTACLE_PORTAL, SUMMON_EGG | Vine Gate, Strange Egg (hatches one of four small enemies, on your side) | batch 11 |
| RANDOM_PROJECTILE, RANDOM_STATIC_PROJECTILE | Wild Shot, Wild Place | modifiers |
| WORM_RAIN, BERSERK_FIELD | Wormfall (`cast/HugeBlasts` opens the ground, `cast/Thralls` brings the worms), Fury Field (`cast/Conditions`; the rage of the magic liquid, from `materials`) | batch 12 |
| PEBBLE, SUMMON_WANDGHOST | Stone Friend, Armed Wraith (two friends of the bestiary's, through `cast/Thralls`) | batch 12 |
| POLYMORPH_FIELD, CHAOS_POLYMORPH_FIELD, MASS_POLYMORPH | Fleece Field, Shifting Field, Great Flock (through `cast/Thralls` to the bestiary's `combat/Polymorph`, players `health/PlayerShape`) | batch 13 |
| PROJECTILE_TRANSMUTATION_FIELD | Menagerie (bolts and enemies' shots, whoever's) | batch 13 |
| CESSATION | Nowhere; what a long one does is in DESIGN section 9, "Messages from the gods" | modifiers |

## To do, by what they need

- **Fields that need more:** BERSERK_FIELD needs a way for a creature to deal more damage with staves too.
- **Others:** CASTER_CAST only moves the shot's bolts to the caster's middle, so it belongs with the modifiers.

## Waiting for something else

- **Materials we don't have:** GLUE_SHOT, MATERIAL_CEMENT, TOUCH_GOLD.
- **Creatures we don't have:** PEBBLE (a small friendly rock creature), SUMMON_WANDGHOST (a friendly ghost with a level 3
  staff), WORM_RAIN (large worms). A spell can already make a friend: `cast/Thralls`, as Strange Egg does.
- **Changing creatures:** POLYMORPH_FIELD, CHAOS_POLYMORPH_FIELD, MASS_POLYMORPH, PROJECTILE_TRANSMUTATION_FIELD.
- X_RAY needs a map to reveal.
- **The staff engine** (the modifier chat's files): I_SHOT to HEXA_SHOT, BLOOD_MAGIC, MONEY_MAGIC, BLOOD_TO_POWER, RESET,
  RANDOM_PROJECTILE, RANDOM_STATIC_PROJECTILE. X_RAY needs a map to reveal.

## How a spell is made

`engine/Spells.java` holds the numbers. `BoltParams` is what most bolts have; `Flight` is how one flies (air drag, volleys,
piercing, push, homing). `Area` is what one does to everything around it, `Shards` what it bursts into, `Matter` what it does
with a material of the materials mod (found by block name; without that mod nothing happens). `cast/BoltLook` is its look by particle key, `ModSounds.cast` and `impact` its sound,
`CrystalColour.typeOf` its colour on the staff's crystal, `tools/generate_spell_icons.py` its icon. Trigger versions come from
`SpellDef.with`. A new spell that hurts its caster goes on the list in `SpellListSelfTest`.
