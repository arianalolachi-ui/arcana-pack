# Projectile spells: Noita's list and ours

Every projectile, static projectile and utility spell in Noita (`data/scripts/gun/gun_actions.lua`, version `9dbd52ce`,
read 2026-12-28), and what stands for it here. Noita's ids are only for finding the original again: names, texts, numbers,
icons and sounds are ours. Modifiers and multicasts are not in this list. Commented-out spells are left out.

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

## To do, by what they need

- **Things that go off, the rest:** FIREBALL, ICEBALL, THUNDERBALL, FIREWORK. NUKE_GIGA and BOMB_HOLY_GIGA wait for a way to
  spread a blast over several ticks: ours stop at a radius of 7 blocks.
- **An effect around a moving bolt:** BLACK_HOLE (and _DEATH_TRIGGER, big, giga), WHITE_HOLE (big, giga), DISC_BULLET 1 to 3,
  EXPANDING_ORB, CURSED_ORB, INFESTATION, SPIRAL_SHOT, GLOWING_BOLT, LANCE_HOLY, DARKFLAME, SPORE_POD, TENTACLE, WORM_SHOT.
- **Beams and lightning:** LIGHTNING, BALL_LIGHTNING, LASER, MEGALASER, LASER_EMITTER (four, cutter), LUMINOUS_DRILL,
  POWERDIGGER, CHAIN_BOLT, DEATH_CROSS (and big), FREEZING_GAZE.
- **Something else on a hit:** HEAL_BULLET, ANTIHEAL, HOOK, SWAPPER, TELEPORT_PROJECTILE_SHORT, _STATIC, _CLOSER.
- **Fields that stay where they are cast:** SHIELD, FREEZE, REGENERATION, ELECTROCUTION, LEVITATION, TELEPORTATION, BERSERK
  fields, VACUUM_ENTITIES, PROJECTILE_THUNDER and _GRAVITY fields, PURPLE_EXPLOSION_FIELD, MAGIC_SHIELD (and big), CLOUD_THUNDER.
- **Blasts and walls at the cast point:** EXPLOSION, EXPLOSION_LIGHT, FIRE_BLAST, THUNDER_BLAST, WALL_HORIZONTAL, _VERTICAL,
  _SQUARE, TEMPORARY_WALL, TEMPORARY_PLATFORM, CRUMBLING_EARTH, DESTRUCTION, METEOR_RAIN.
- **Casting from elsewhere:** LONG_DISTANCE_CAST, TELEPORT_CAST, SUPER_TELEPORT_CAST, DELAYED_SPELL, CASTER_CAST.
- **Summoned objects:** SUMMON_ROCK, TNTBOX (and big), PROPANE_TANK, BOMB_CART, SUMMON_EGG (and hollow), PEBBLE, MISSILE,
  EXPLODING_DEER, EXPLODING_DUCKS, FISH.

## Waiting for something else

- **The materials mod:** SLIMEBALL, ACIDSHOT, GLUE_SHOT, FLAMETHROWER, all MIST_ and CLOUD_ spells of a liquid, POISON_BLAST,
  ALCOHOL_BLAST, VACUUM_POWDER, VACUUM_LIQUID, ALL_ACID and other spells that make a material.
- **Enemies of ours as friends:** SWARM_FLY, _FIREBUG, _WASP, FRIEND_FLY, SUMMON_WANDGHOST, TENTACLE_PORTAL, WORM_RAIN.
- **Changing creatures:** POLYMORPH_FIELD, CHAOS_POLYMORPH_FIELD, MASS_POLYMORPH, PROJECTILE_TRANSMUTATION_FIELD.
- **The staff engine** (the modifier chat's files): I_SHOT to HEXA_SHOT, BLOOD_MAGIC, MONEY_MAGIC, BLOOD_TO_POWER, RESET,
  RANDOM_PROJECTILE, RANDOM_STATIC_PROJECTILE, the ALL_ spells. X_RAY needs a map to reveal.

## How a spell is made

`engine/Spells.java` holds the numbers. `BoltParams` is what most bolts have; `Flight` is how one flies (air drag, volleys,
piercing, push, homing). `cast/BoltLook` is its look by particle key, `ModSounds.cast` and `impact` its sound,
`CrystalColour.typeOf` its colour on the staff's crystal, `tools/generate_spell_icons.py` its icon. Trigger versions come from
`SpellDef.with`. A new spell that hurts its caster goes on the list in `SpellListSelfTest`.
