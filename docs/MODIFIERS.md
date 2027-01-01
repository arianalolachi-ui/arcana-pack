# Modifiers, multicasts and the rest: Noita's list and ours

Every modifier, multicast, utility, passive and "other" spell that is switched on in Noita's list
(`data/scripts/gun/gun_actions.lua`), compared id by id on 2026-12-30, and what stands for it here. Noita's ids are only for
finding the original again: names, texts, numbers, icons and sounds are ours. How each one works and where ours differs is in
`DESIGN.md` section 9, "Modifiers and multicasts: the list". Projectiles are in `SPELLS.md`.

**226 of 229 are in.** Left:

| Noita | Why it waits |
|---|---|
| X_RAY | lifts the fog of war, which we don't have |
| SUMMON_PORTAL | belongs to a secret place we don't have |
| SUMMON_WANDGHOST | needs a friendly ghost that fires a staff (in `SPELLS.md`, "Waiting for something else") |

## Modifiers

| Noita | Ours |
|---|---|
| SPREAD_REDUCE | Reduce Spread (`reduce_spread`) |
| HEAVY_SPREAD | Wild Aim (`heavy_spread`) |
| RECHARGE | Quick Recharge (`quick_recharge`) |
| LIFETIME | Lasting Magic (`long_life`) |
| LIFETIME_DOWN | Brief Magic (`short_life`) |
| NOLLA | Blink of Magic (`instant_end`) |
| SLOW_BUT_STEADY | Slow and Sure (`steady`) |
| EXPLOSION_REMOVE | Muffle (`no_blast`) |
| EXPLOSION_TINY | Packed Blast (`dense_blast`) |
| LASER_EMITTER_WIDER | Bigger Lens (`wider_beams`) |
| MANA_REDUCE | Add Mana (`add_mana`) |
| QUANTUM_SPLIT | Flanked (`split_off`) |
| GRAVITY | Weighted Shot (`gravity`) |
| GRAVITY_ANTI | Rising Shot (`anti_gravity`) |
| SINEWAVE | Serpent's Path (`path_weave`) |
| CHAOTIC_ARC | Drunken Path (`path_jitter`) |
| PINGPONG_PATH | There and Back (`path_ping_pong`) |
| AVOIDING_ARC | Wall-Shy Path (`path_avoid`) |
| FLOATING_ARC | Skimming Path (`path_hover`) |
| FLY_DOWNWARDS | Plunge (`path_drop`) |
| FLY_UPWARDS | Soar (`path_climb`) |
| HORIZONTAL_ARC | Level Flight (`path_level`) |
| LINE_ARC | Compass Path (`path_eighths`) |
| ORBIT_SHOT | Roundabout (`path_circle`) |
| SPIRALING_SHOT | Unwinding Path (`path_spiral`) |
| PHASING_ARC | Stutter Step (`path_blink`) |
| TRUE_ORBIT | Satellite (`path_orbit`) |
| BOUNCE | Bounce (`bounce`) |
| REMOVE_BOUNCE | Dead Stop (`no_bounce`) |
| HOMING | Lodestone (`homing_pull`) |
| ANTI_HOMING | Cold Shoulder (`homing_flee`) |
| HOMING_WAND | Treasure Sense (`homing_staff`) |
| HOMING_SHORT | Bloodhound (`homing_close`) |
| HOMING_ROTATE | Homing (`homing`) |
| HOMING_SHOOTER | Homecoming (`homing_caster`) |
| AUTOAIM | Keen Eye (`homing_aim`) |
| HOMING_ACCELERATING | Growing Hunger (`homing_harder`) |
| HOMING_CURSOR | Mind's Eye (`homing_cursor`) |
| HOMING_AREA | Sudden Arrival (`jump`) |
| PIERCING_SHOT | Piercing Shot (`piercing_shot`) |
| CLIPPING_SHOT | Wall Walker (`through_blocks`) |
| DAMAGE | Damage Plus (`damage_plus`) |
| DAMAGE_RANDOM | Gamble (`random_damage`) |
| BLOODLUST | Bloodthirst (`bloodthirst`) |
| DAMAGE_FOREVER | Pour It All In (`mana_to_damage`) |
| CRITICAL_HIT | Critical Plus (`critical_plus`) |
| AREA_DAMAGE | Stinging Air (`sting`) |
| SPELLS_TO_POWER | Devour Magic (`devour`) |
| ESSENCE_TO_POWER | The More the Merrier (`crowd_power`) |
| ZERO_DAMAGE | Hollow Shot (`harmless_shot`) |
| HEAVY_SHOT | Heavy Shot (`heavy_shot`) |
| LIGHT_SHOT | Feather Shot (`light_shot`) |
| KNOCKBACK | Shoving Shot (`knockback`) |
| RECOIL | Kickback (`recoil`) |
| RECOIL_DAMPER | Firm Footing (`no_recoil`) |
| SPEED | Speed Up (`speed_up`) |
| ACCELERATING_SHOT | Accelerating Shot (`accelerating_shot`) |
| DECELERATING_SHOT | Slowing Shot (`slowing_shot`) |
| EXPLOSIVE_PROJECTILE | Explosive Projectile (`explosive_projectile`) |
| CLUSTERMOD | Clutch of Bombs (`bomblets`) |
| WATER_TO_POISON | Water to Sludge (`water_to_sludge`) |
| BLOOD_TO_ACID | Blood to Acid (`blood_to_acid`) |
| LAVA_TO_BLOOD | Molten Rock to Blood (`molten_to_blood`) |
| LIQUID_TO_EXPLOSION | Bursting Waters (`liquid_to_blasts`) |
| TOXIC_TO_ACID | Sludge to Acid (`sludge_to_acid`) |
| STATIC_TO_SAND | Ground to Sand (`ground_to_sand`) |
| TRANSMUTATION | Strange Change (`strange_change`) |
| RANDOM_EXPLOSION | Who Knows (`surprise`) |
| NECROMANCY | Second Shift (`raise_dead`) |
| LIGHT | Lamplight (`light`) |
| ELECTRIC_CHARGE | Live Wire (`charge`) |
| MATTER_EATER | Hungry Path (`eat_ground`) |
| FREEZE | Cold Touch (`chill`) |
| HITFX_BURNING_CRITICAL_HIT | Fan the Flames (`crit_burning`) |
| HITFX_CRITICAL_WATER | Wet Nerve (`crit_wet`) |
| HITFX_CRITICAL_OIL | Slick Cut (`crit_oily`) |
| HITFX_CRITICAL_BLOOD | Smell of Blood (`crit_bloody`) |
| HITFX_TOXIC_CHARM | Sick with Love (`charm_blighted`) |
| HITFX_EXPLOSION_SLIME | Popping Ooze (`ooze_blast`) |
| HITFX_EXPLOSION_SLIME_GIGA | Bursting Ooze (`ooze_blast_great`) |
| HITFX_EXPLOSION_ALCOHOL | Strong Drink (`spirit_blast`) |
| HITFX_EXPLOSION_ALCOHOL_GIGA | Last Round (`spirit_blast_great`) |
| HITFX_PETRIFY | Turn to Stone (`petrify`) |
| ROCKET_DOWNWARDS | Rainmaker (`rain`) |
| ROCKET_OCTAGON | Starburst (`star`) |
| FIZZLE | Loose Thread (`misfire`) |
| BOUNCE_EXPLOSION | Angry Bounce (`bounce_blast`) |
| BOUNCE_SPARK | Frothy Bounce (`bounce_bubbles`) |
| BOUNCE_LASER | Mirror Light (`bounce_ray`) |
| BOUNCE_LASER_EMITTER | Glass Edge (`bounce_beams`) |
| BOUNCE_LARPA | Breeding Bounce (`bounce_copies`) |
| BOUNCE_SMALL_EXPLOSION | Crackling Bounce (`bounce_pop`) |
| BOUNCE_LIGHTNING | Charged Bounce (`bounce_zap`) |
| BOUNCE_HOLE | Hungry Bounce (`bounce_pull`) |
| FIREBALL_RAY | Fire Flinger (`throw_fire`) |
| LIGHTNING_RAY | Spark Flinger (`throw_zaps`) |
| TENTACLE_RAY | Bramble Heart (`throw_vines`) |
| LASER_EMITTER_RAY | Lighthouse (`throw_rays`) |
| FIREBALL_RAY_LINE | Fire on Both Sides (`throw_fire_sideways`) |
| FIREBALL_RAY_ENEMY | Clinging Fire (`cling_fire`) |
| LIGHTNING_RAY_ENEMY | Clinging Sparks (`cling_zaps`) |
| TENTACLE_RAY_ENEMY | Bramble Host (`cling_vines`) |
| GRAVITY_FIELD_ENEMY | Clinging Pull (`cling_pull`) |
| CURSE | Wasting Curse (`curse_wasting`) |
| CURSE_WITHER_PROJECTILE | Curse of Arrows (`curse_bolts`) |
| CURSE_WITHER_EXPLOSION | Curse of Embers (`curse_blasts`) |
| CURSE_WITHER_MELEE | Curse of Boots (`curse_kicks`) |
| CURSE_WITHER_ELECTRICITY | Curse of Storms (`curse_sparks`) |
| ORBIT_DISCS | Saw Ring (`orbit_discs`) |
| ORBIT_FIREBALLS | Ember Ring (`orbit_fire`) |
| ORBIT_NUKES | Ring of Ruin (`orbit_bombs`) |
| ORBIT_LASERS | Spokes of Light (`orbit_rays`) |
| ORBIT_LARPA | Satellites (`orbit_copies`) |
| CHAIN_SHOT | And On It Goes (`chain`) |
| ARC_ELECTRIC | Crackling Line (`line_sparks`) |
| ARC_FIRE | Burning Line (`line_fire`) |
| ARC_GUNPOWDER | Powder Line (`line_powder`) |
| ARC_POISON | Foul Line (`line_sludge`) |
| CRUMBLING_EARTH_PROJECTILE | Loose Ends (`crumble`) |
| UNSTABLE_GUNPOWDER | Firecracker (`crackers`) |
| ACID_TRAIL | Biting Trail (`trail_acid`) |
| POISON_TRAIL | Foul Trail (`trail_sludge`) |
| OIL_TRAIL | Greasy Trail (`trail_oil`) |
| WATER_TRAIL | Dripping Trail (`trail_water`) |
| GUNPOWDER_TRAIL | Powder Trail (`trail_powder`) |
| FIRE_TRAIL | Fire Trail (`fire_trail`) |
| BURN_TRAIL | Kindling (`ignite`) |
| ENERGY_SHIELD_SHOT | Spell Shield (`shielded`) |
| RANDOM_MODIFIER | Wild Change (`random_modifier`) |
| LARPA_CHAOS | Wild Offspring (`copies_anywhere`) |
| LARPA_DOWNWARDS | Falling Offspring (`copies_down`) |
| LARPA_UPWARDS | Rising Offspring (`copies_up`) |
| LARPA_CHAOS_2 | Lingering Wake (`copies_behind`) |
| LARPA_DEATH | Last Brood (`copies_at_end`) |
| COLOUR_RED | Red Sheen (`tint_red`) |
| COLOUR_ORANGE | Orange Sheen (`tint_orange`) |
| COLOUR_GREEN | Green Sheen (`tint_green`) |
| COLOUR_YELLOW | Yellow Sheen (`tint_yellow`) |
| COLOUR_PURPLE | Purple Sheen (`tint_purple`) |
| COLOUR_BLUE | Blue Sheen (`tint_blue`) |
| COLOUR_RAINBOW | Rainbow Sheen (`tint_rainbow`) |
| COLOUR_INVIS | Unseen (`tint_none`) |
| RAINBOW_TRAIL | Rainbow Trail (`trail_rainbow`) |

## Multicasts

| Noita | Ours |
|---|---|
| BURST_2 | Double Spell (`double_spell`) |
| BURST_3 | Triple Spell (`triple_spell`) |
| BURST_4 | Quadruple Spell (`quadruple_spell`) |
| BURST_8 | Eightfold Spell (`octuple_spell`) |
| BURST_X | Empty the Staff (`cast_all`) |
| SCATTER_2 | Double Scatter Spell (`double_scatter`) |
| SCATTER_3 | Triple Scatter Spell (`triple_scatter`) |
| SCATTER_4 | Quadruple Scatter Spell (`quadruple_scatter`) |
| I_SHAPE | Watch Your Back (`formation_back`) |
| Y_SHAPE | Forked Cast (`formation_fork`) |
| T_SHAPE | Crossroads (`formation_cross`) |
| W_SHAPE | Trident Cast (`formation_trident`) |
| CIRCLE_SHAPE | Ring Cast (`formation_ring`) |
| PENTAGRAM_SHAPE | Star Cast (`formation_star`) |

## Other

| Noita | Ours |
|---|---|
| OCARINA_*, KANTELE_* (13 notes) | Pipe (8 notes) and Harp (5 notes) |
| DUPLICATE | Encore (`copy_shot`) |
| RANDOM_SPELL | Wild Card (`random_spell`) |
| DRAW_RANDOM | Stray Echo (`copy_random`) |
| DRAW_RANDOM_X3 | Stubborn Echo (`copy_random_thrice`) |
| DRAW_3_RANDOM | Three Stray Echoes (`copy_three_random`) |
| ALL_SPELLS | The Last Page (`last_page`) |
| ADD_TRIGGER | Add Trigger (`add_trigger`) |
| ADD_TIMER | Add Timer (`add_timer`) |
| ADD_DEATH_TRIGGER | Add Last Word (`add_expire_trigger`) |
| ALPHA | First Echo (`copy_first`) |
| GAMMA | Last Echo (`copy_last`) |
| TAU | Twin Echo (`copy_next_two`) |
| OMEGA | Grand Echo (`copy_all`) |
| MU | Echo of Change (`copy_modifiers`) |
| PHI | Echo of Force (`copy_projectiles`) |
| SIGMA | Echo of Place (`copy_standing`) |
| ZETA | Borrowed Echo (`copy_borrowed`) |
| DIVIDE_2 | Split in Two (`split_2`) |
| DIVIDE_3 | Split in Three (`split_3`) |
| DIVIDE_4 | Split in Four (`split_4`) |
| DIVIDE_10 | Split in Ten (`split_10`) |
| IF_ENEMY | If Surrounded (`if_foes`) |
| IF_PROJECTILE | If Under Fire (`if_projectiles`) |
| IF_HP | If Wounded (`if_wounded`) |
| IF_HALF | Take Turns (`if_other_time`) |
| IF_END | Either Way (`if_end`) |
| IF_ELSE | Or Else (`if_else`) |
| CESSATION | Nowhere (`nowhere`) |

## Utility

| Noita | Ours |
|---|---|
| TEMPORARY_WALL | Passing Wall (`passing_wall`) |
| TEMPORARY_PLATFORM | Passing Step (`passing_step`) |
| LONG_DISTANCE_CAST | Far Cast (`far_cast`) |
| TELEPORT_CAST | Foe Cast (`foe_cast`) |
| SUPER_TELEPORT_CAST | Patient Cast (`patient_cast`) |
| CASTER_CAST | Close to Home (`from_caster`) |
| I_SHOT | Mirror Shot (`twin_back`) |
| Y_SHOT | Forked Shot (`twin_fork`) |
| T_SHOT | Crossing Shot (`triplet_cross`) |
| W_SHOT | Fanned Shot (`triplet_fan`) |
| QUAD_SHOT | Fourfold Shot (`quadruplet`) |
| PENTA_SHOT | Fivefold Shot (`quintuplet`) |
| HEXA_SHOT | Sixfold Shot (`sextuplet`) |
| BLOOD_MAGIC | Bloodletting (`health_to_mana`) |
| MONEY_MAGIC | Golden Argument (`gold_to_damage`) |
| BLOOD_TO_POWER | Blood Price (`health_to_damage`) |
| ALL_NUKES | All to Ruin (`turn_cataclysms`) |
| ALL_DISCS | All to Saws (`turn_saws`) |
| ALL_ROCKETS | All to Comets (`turn_comets`) |
| ALL_DEATHCROSSES | All to Graves (`turn_graves`) |
| ALL_BLACKHOLES | All to Voids (`turn_voids`) |
| ALL_ACID | All to Acid (`turn_acid`) |
| RESET | Turn the Page (`refresh`) |

## Passive

| Noita | Ours |
|---|---|
| TORCH | Staff Light (`torch`) |
| TORCH_ELECTRIC | Crackling Light (`spark_torch`) |
| ENERGY_SHIELD | Turning Ward (`ward`) |
| ENERGY_SHIELD_SECTOR | Turning Shield (`front_ward`) |
| TINY_GHOST | Loyal Wisp (`wisp`) |
