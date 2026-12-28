# Perks

Every Noita perk, how a run hands them out, and where ours stand. The `perks` mod builds on this; board card p05.

Read from the unpacked game files on 2026-12-27 (Noita version `9dbd52ce`, `data/scripts/perks/perk.lua` and
`perk_list.lua`), and described in our own words. Noita's names and ids are here only to identify what was compared.
**Names, texts, numbers, icons and code in the game are ours** (docs/DESIGN.md section 1). "Scripts" means confirmed
from the files; "engine" means decided in the compiled game, so it needs a test in Noita.

**Goal:** every Noita perk is in the game, obtained the way it is in Noita and working the same, or listed here with
the reason it isn't.

| Step | What | State |
|---|---|---|
| 1 | Offer list, stacking, rerolls, a test altar, 16 perks | built and tested in a headless world; not yet looked at in the game |
| 2 | 8 more perks that `staves` can carry (per-staff stats, always-cast, beam, radars) | not started |
| 3 | Perks that need health and enemies (35) | waits for the bestiary |
| 4 | Perks that need materials (19) | waits for `materials` |
| 5 | Perks that need gold, levitation, the kick, rest rooms or shops (27, with B) | waits for their owners |

**Open questions:** who builds gold (rerolls are free until then) and levitation; what All-Seeing Eye should do in a
game without fog of war; what happens to perks when a player dies (kept for now).

## How a run hands out perks (scripts)

1. **Altar in a rest room.** Seven per run: six between layers, one just before the final boss. Each shows 3 perks;
   you take one and the rest vanish.
2. **Reroll machine** beside the altar. Replaces the perks still lying there, in the same spots. The price doubles
   with every reroll of the whole run. It switches off once the altar is used up.
3. **Gamble** (a perk) gives two more, taken from the front of the run's list. The other perks of that altar follow
   the normal rule.
4. **A rare walking chest** (about 1 in 20 of the fake chests found below the first layers) drops Leggy Mutation.
5. **One boss** drops Spatial Awareness. **One special room** holds Moon Radar.
6. **The perk-reset room.** A secret room whose three altars need certain materials. It takes all your perks and lays
   them out as pickups you can take back, all of them, except the one-off ones.
7. Not in a normal run: a debug menu, stream votes and an official mod with an altar at the start.

## What gets offered (scripts: `perk_get_spawn_order`, `perk_spawn_many`, `perk_reroll_perks`, `perk_pickup`)

- The run seed makes **one shuffled list** for the whole run. 103 of the 106 perks are in it.
- A perk that doesn't stack is in the list once. A stacking perk is in it up to 2 times (some up to 3), "rare" ones
  once.
- A copy is taken out if the same perk is within the 4 places before it (10 for two perks). This goes once through the
  list, from the back, so two copies can still end up a little closer.
- Altars read the list **from the front**, rerolls **from the back**, so rerolling doesn't use up later offers. Both
  start over at the end. Only if every single perk is used up does the game fall back to Leggy Mutation.
- Perks you own that can't stack further are skipped.
- A perk's own effect comes before the roll whether the others vanish, so Perk Lottery counts for its own altar.
- Taking Exploding Corpses, Oil Blood, Gas Blood or Electricity also takes the plain immunity it includes off the
  list.

## How perks change a shot (scripts: `play_action`, `draw_shot` in `gun.lua`)

- Perks that are an effect on the player (critical chance, homing) simply hold for every shot.
- The others run once for **every projectile spell played**, right after it, on the values all projectiles of the shot
  share. So in a double spell both projectiles get them twice. A trigger's payload is a shot of its own and gets them
  too. A projectile that Add Trigger fires isn't "played", so perks skip it.
- **Projectile duplication** flips one coin per shot, not per projectile or copy. It repeats the last spell in the
  hand for free; after a trigger that is the last spell of its payload, which then flies from the wand.

Ours: `engine/ShotRules` in `staves` (self-test cases c1 to c6) and `PerkShots` in `perks`. Two perks use fields that
are new on `Mods`: `knockback` and `returning`, plus `lifetimeAdd` for flat extra flight time. The coin of Echoing
Spells is tossed before the shot, by `CasterRules`, so `Shot.fire` stays a pure function.

## Co-op (ours, Noita has no co-op)

Each player keeps their own perks and picks one from the same altar. Perks that change the run (Wider Choice, Lucky
Altars, and the world-wide ones below when they come) work for both and share one maximum. A perk is skipped once
nobody can take it.

## Stacking

55 perks can be taken more than once, 51 can't. "Rare" = at most one copy in the list. "One-off" = a change made on
the spot, which the reset room can't give back.

**Hidden bonuses:** 3 rat perks give a tail and 15% speed; 3 different fungus perks give a hat and 10% less explosion
damage; 3 different ghost perks give an extra ghost and faster flight recharge; 3 spider perks change your body and
give 10% speed. "Good" perks (Saving Grace, Extra Life, More Love, Peace with Gods) count +1 and "bad" ones (Exploding
Corpses, More Blood, Vampirism, More Hatred) -1; at +3 or -3 you get a light or dark halo and 10% less fire and holy
damage.

**World-wide in Noita, not tied to the player** (so in co-op they'd apply to both): gold lifetime, blood money,
exploding gold, creature relations, peace with the gods, altar size, lottery, shop size, stronger hearts, unlimited
spells, no shuffle.

## Needs a test in Noita (engine)

How two copies combine for Faster Movement, Strong Levitation, Glass Cannon, Living on the Edge and Stainless Armour;
the base critical multiplier; how strong the homing perk is; whether fire immunity covers lava (we assume not: lava
hurts as a material, not as fire); how Invisibility ends and returns.

## All 106 perks

### A1. Step 1: in the `perks` mod (16)

| Ours | Noita perk | What ours does | Stacks |
|---|---|---|---|
| **Keen Strikes** | Critical Hit + (`CRITICAL_HIT`) | +10 points critical chance per copy | yes |
| **Seeking Spells** | Homing Shots (`PROJECTILE_HOMING`) | a fifth of the Homing spell's pull | no |
| **Returning Spells** | Boomerang Spells (`PROJECTILE_HOMING_SHOOTER`) | 2x speed, +4 damage, +8 ticks of life, pulled back to you every tick | no |
| **Forceful Spells** | Extra Knockback on Spells (`EXTRA_KNOCKBACK`) | +0.6 knockback per copy | yes, rare |
| **Steady Focus** | Concentrated Spells (`LOWER_SPREAD`) | -2.5 degrees spread, +3.5 damage, +1 tick cast delay per copy; the recoil part waits for recoil | yes, rare |
| **Ricochet** | Bouncing Spells (`BOUNCE`) | +3 bounces, +20 ticks of life | no |
| **Swift Spells** | Faster Projectiles (`FAST_PROJECTILES`) | 1.75x speed | no |
| **Echoing Spells** | Projectile duplication (`DUPLICATE_PROJECTILE`) | one coin per shot; on heads the last spell fires again once per copy, free of mana. +25% projectile damage taken per copy | yes |
| **Sightline** | Pinpointer (`LASER_AIM`) | -2 degrees spread, 1.4x speed per copy, a sight line from the staff | yes, rare |
| **Fleet Feet** | Faster Movement (`MOVEMENT_FASTER`) | +50% of normal walking speed per copy | yes |
| **Unshaken** | No More Knockback (`NO_MORE_KNOCKBACK`) | full knockback resistance, explosions included | no |
| **Fireproof** | Fire Immunity (`PROTECTION_FIRE`) | no fire damage; lava still hurts | no |
| **Blastproof** | Explosion Immunity (`PROTECTION_EXPLOSION`) | no explosion damage, spell explosions included | no |
| **Wider Choice** | Extra Perk (`EXTRA_PERK`) | +1 perk at later altars, 5 copies for the whole run | yes, max 5 |
| **Lucky Altars** | Perk Lottery (`PERKS_LOTTERY`) | halves the chance that the others vanish, 6 copies for the whole run | yes, max 6, rare |
| **Blind Bargain** | Gamble (`GAMBLE`) | the next two perks of the run's list | yes, one-off |

### A2. Step 2: can be built on `staves` (8)

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| High Mana, Low Capacity (`EXTRA_MANA`) | held staff: far more mana and charge speed, half the slots; spells that no longer fit drop out | yes, one-off | needs stats stored per staff, not per tier |
| Faster Wands (`FASTER_WANDS`) | carried staves: shorter cast delay and recharge, more mana charge | yes, one-off | per-staff stats |
| Extra Wand Capacity (`EXTRA_SLOTS`) | carried staves: 1 to 3 more slots, cap 25 | yes, one-off | per-staff stats, and a staff screen that fits 25 |
| Always Cast (`ALWAYS_CAST`) | held staff gets a random spell that fires with every shot, up to 4 | yes, one-off | needs always-cast in the engine |
| Personal Plasma Beam (`PERSONAL_LASER`) | constant short beam from the staff that hurts and digs; slower firing | yes, max 5, rare | new beam code with a dig budget |
| Angry ghost (`ANGRY_GHOST`) | a ghost follows you and, when you fire, fires the last projectile it saw nearby | yes | new companion, no enemies needed |
| Wand Radar (`WAND_RADAR`) | shows the direction of staves lying nearby | no | HUD markers |
| Item Radar (`ITEM_RADAR`) | shows the direction of items lying nearby | no | HUD markers |

### B. Needs a staff feature that doesn't exist yet (5)

Owner: Staves / the two spell chats.

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| Low Recoil (`LOW_RECOIL`) | much less recoil, slightly slower shots | no | firing recoil on the player |
| No More Shuffle (`NO_MORE_SHUFFLE`) | carried and future staves stop shuffling | no | shuffle staves |
| Unlimited Spells (`UNLIMITED_SPELLS`) | most limited-use spells become unlimited | no | spells with limited uses |
| Bombs Materialized (`ABILITY_ACTIONS_MATERIALIZED`) | bomb spells can be carried and thrown as items | no | limited-use bomb spells and an item slot for them |
| Wand Experimenter (`WAND_EXPERIMENTER`) | the first 7 shots of a found staff you haven't edited heal you | yes, rare | staves found in the world, an edit counter, player health |

### C. Needs player health and enemies (35)

Owner of the base: Noita Enemies.

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| Extra Health (`EXTRA_HP`) | 50% more max health | yes, one-off | health |
| Saving Grace (`SAVING_GRACE`) | a killing blow leaves you at 1 health if you had more | no | health |
| Extra Life (`RESPAWN`) | an extra life with 100 health, used up on death | yes, rare, one-off | health |
| Glass Cannon (`GLASS_CANNON`) | 5x damage, max health fixed at 50 | yes, max 2, rare | health (the damage half works now) |
| Living on the Edge (`LOW_HP_DAMAGE_BOOST`) | 3x damage while nearly dead | yes, rare | health |
| Teleportitis (`TELEPORTITIS`) | 20% less damage; every hit teleports you | no | health, damage |
| Melee Immunity (`PROTECTION_MELEE`) | no close-range damage | no | enemy attacks |
| Invisibility (`INVISIBILITY`) | enemies can't see you until you act, get hit or get stained | no | enemy sight |
| Enemy Radar (`RADAR_ENEMY`) | shows the direction of nearby enemies | no | enemies; same HUD as the other radars |
| Close Call (`RISKY_CRITICAL`) | 40 points more critical chance while an enemy is close | yes, max 3, rare | enemies |
| Contact Damage (`CONTACT_DAMAGE`) | standing close to an enemy hurts it, the more so the lower your health | no | enemies |
| Exploding Corpses (`EXPLODING_CORPSES`) | enemies explode on death; you're immune to explosions | no | enemies; replaces the plain explosion immunity |
| Mournful Spirit (`DEATH_GHOST`) | dying enemies leave a spirit that hurts an area | yes, rare | enemies |
| Permanent Shield (`SHIELD`) | small bubble that blocks shots and recharges; each copy adds a wider one | yes, max 5 | enemy shots |
| Projectile Repulsion Field (`PROJECTILE_REPULSION`) | pushes shots away all round, your own included; you take about 25% more projectile damage | yes, rare | enemy shots |
| Projectile Repulsion Sector (`PROJECTILE_REPULSION_SECTOR`) | pushes shots away hard, but only straight ahead | yes, rare | enemy shots; cone in 3D |
| Projectile Eater (`PROJECTILE_EATER_SECTOR`) | shots that come close behind your back are deleted, your own included | no | enemy shots; cone in 3D |
| Projectile Slower (`PROJECTILE_SLOW_FIELD`) | slows every shot near you, your own included | yes, rare | enemy shots |
| Phasing (`ORBIT`) | a shot right next to you has a 1 in 2 chance each tick to jump to your other side; you take a third more projectile and explosion damage | yes | enemy shots |
| Hungry Ghost (`HUNGRY_GHOST`) | a ghost that eats an enemy shot every few seconds and boosts your damage | yes, max 5 | enemy shots |
| Teleportitis Dodge (`TELEPORTITIS_DODGE`) | short sideways teleport when an enemy shot is close, then a cooldown | no | enemy shots |
| Revenge Explosion (`REVENGE_EXPLOSION`) | explosion when you're hurt; 25% less explosion damage | yes, rare | damage with a source |
| Revenge Tentacle (`REVENGE_TENTACLE`) | a tentacle strikes whoever hurt you; 25% less projectile damage | yes, rare | damage with a source |
| Revenge bullets (`REVENGE_BULLET`) | sends the shot that hit you back at double damage; 20% less projectile and explosion damage | yes, rare | enemy shots |
| Revenge Rats (`REVENGE_RATS`) | being hurt may spawn friendly rats | no | a rat ally |
| Plague Rats (`PLAGUE_RATS`) | dying enemies may release friendly rats; all rats like you | yes, max 5, rare | a rat ally |
| Cordyceps (`CORDYCEPS`) | fungal creatures grow from enemies killed near you | no | a fungus ally |
| Fungal Disease (`FUNGAL_DISEASE`) | spore pods and spikes burst from you while an enemy is near | yes, max 3, rare | enemies |
| Lukki Minion (`LUKKI_MINION`) | a spider-like helper that fights for you | no | an ally creature |
| Lukki Mutation (`ATTACK_FOOT`) | extra limbs that attack, let you climb walls, 25% faster | yes, max 3, rare | enemies, climbing, animated limbs; the biggest single one |
| Leggy Mutation (`LEGGY_FEET`) | same idea, other limbs; from a rare walking chest, or when the offer list runs dry | yes, rare, never offered at altars | as above, plus that chest |
| More Hatred (`GENOME_MORE_HATRED`) | creature groups fight each other more | yes | enemy factions |
| More Love (`GENOME_MORE_LOVE`) | creature groups fight each other less | yes | enemy factions |
| Worm Attractor (`WORM_ATTRACTOR`) | worms come for you | yes, rare | worms |
| Feared by Worms (`WORM_SMALLER_HOLES`) | worms flee; worms and spiders stop digging tunnels | no | worms |

### D. Needs materials (19)

Owner of the base: Noita Material Physics.

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| Breathless (`BREATH_UNDERWATER`) | no drowning, easy movement in liquids | yes, rare | our liquids (a vanilla-water version would work now) |
| Repelling Cape (`REPELLING_CAPE`) | stains wear off faster | yes, max 8, rare | stains |
| Stainless Armour (`STAINLESS_ARMOUR`) | half damage while unstained | yes, rare | stains, health |
| More Blood (`GLOBAL_GORE`) | 5x blood | yes | blood as a material, enemies |
| Vampirism (`VAMPIRISM`) | 25% less max health, but blood heals you when drunk | no | drinking, blood, health |
| Eat Your Vegetables (`FOOD_CLOCK`) | more damage the fuller you are; starving hurts | no | eating and fullness |
| Iron Stomach (`IRON_STOMACH`) | no bad effects from eating | no | eating and fullness |
| Toxic Immunity (`PROTECTION_RADIOACTIVITY`) | toxic materials can't hurt you | no | toxic materials |
| Electricity Immunity (`PROTECTION_ELECTRICITY`) | no electric damage | no | electricity |
| Electricity (`ELECTRICITY`) | you carry a charge that spreads into nearby metal and liquids, and shocks do nothing to you | no | electricity |
| Freeze Field (`FREEZE_FIELD`) | liquids near you freeze; no fire damage | no | freezing reactions |
| Gas fire (`FIRE_GAS`) | gases near you catch fire | no | gases, fire |
| Dissolve Powders (`DISSOLVE_POWDERS`) | powders near you vanish | no | powders |
| Slime Blood (`BLEED_SLIME`) | you bleed slime; slime doesn't slow you; 25% less projectile damage | yes, rare | slime, bleeding |
| Oil Blood (`BLEED_OIL`) | you bleed oil; no fire damage | no | oil, bleeding |
| Gas Blood (`BLEED_GAS`) | you bleed gas; no toxic damage; you fall slower | no | gas, bleeding |
| Spontaneous Generation (`VOMIT_RATS`) | vomit near you turns into friendly rats; comes with a flask of it | no | vomit, rat ally |
| Fungal Colony (`MOLD`) | slime near you turns into friendly fungus; comes with a flask of it | no | slime, fungus ally |
| Kills to mana (`MANA_FROM_KILLS`) | enemies dying nearby make you give off a liquid that speeds up mana | no | that liquid, enemies |

### E. Needs a basic Noita mechanic Arcana doesn't have (13)

Levitation and gold have no owner yet. The kick is with Removing Minecraft Features.

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| Strong Levitation (`HOVER_BOOST`) | fly twice as long | yes | levitation |
| Faster Levitation (`FASTER_LEVITATION`) | fly faster, fall faster | yes | levitation |
| Levitation Trail (`LEVITATION_TRAIL`) | flying leaves sparks that hurt | yes, rare | levitation, enemies |
| Rage-fueled Levitation (`ANGRY_LEVITATION`) | kills refill some flight | no | levitation, enemies |
| Never Skip Leg Day (`STRONG_KICK`) | harder kick, more push, cracks ice | yes | kick |
| Telekinetic Kick (`TELEKINESIS`) | kick becomes grab-and-throw at a distance | no | kick, loose objects |
| Summon beam stone (`MEGA_BEAM_STONE`) | gives a stone; kick it to call a huge beam from the sky | yes, one-off | kick, throwable items, bounded digging |
| Greed (`EXTRA_MONEY`) | double gold per nugget, doubles again per copy | yes | gold |
| Trick Greed (`EXTRA_MONEY_TRICK_KILL`) | the bonus for an indirect kill is twice as big (4x gold, normally 2x) | yes | gold, trick kills |
| Gold Is Forever (`GOLD_IS_FOREVER`) | nuggets never vanish | no | gold |
| Trick Blood Money (`TRICK_BLOOD_MONEY`) | indirect kills drop blood money, which heals | no | gold, trick kills, health |
| Exploding Gold (`EXPLODING_GOLD`) | nuggets explode when taken, touched by enemies or timed out; spares you | yes, max 6, rare | gold, enemies |
| Attract Gold (`ATTRACT_ITEMS`) | nuggets drift to you; each copy reaches further | yes, max 6 | gold |

### F. Needs the descent world, rest rooms or shops (9)

No owner yet (board card p03).

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| Tinker With Wands Everywhere (`EDIT_WANDS_EVERYWHERE`) | edit staves outside rest rooms | no | editing limited to rest rooms first (today it works anywhere) |
| No Wand Tinkering (`NO_WAND_EDITING`) | no editing at all; 20% chance of blood money per kill | no | rest rooms, gold, health (the lock itself works now) |
| Extra Item In Holy Mountain (`EXTRA_SHOP_ITEM`) | one more item in every later shop | yes, max 5 | shops |
| Peace with Gods (`PEACE_WITH_GODS`) | damaging a rest room no longer sends its guardian | no | rest rooms and their guardian |
| Homunculus (`HOMUNCULUS`) | every rest room you walk out of adds a small helper; each copy raises how many you can have | yes, max 10 | rest rooms, an ally creature |
| Healthy Exploration (`ADVENTURER`) | 60 health the first time you enter each area | no | areas, health |
| Stronger Hearts (`HEARTS_MORE_EXTRA_HP`) | heart pickups give more max health | yes, max 9, rare | heart pickups, health |
| Moon Radar (`MOON_RADAR`) | points to the moon | no, never offered at altars | a moon area; found in one special room |
| Spatial Awareness (`MAP`) | stand still to see where you are on the world map | no, never offered at altars | the world layout; dropped by one boss |

### G. Doesn't fit as it is (1)

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| All-Seeing Eye (`REMOVE_FOG_OF_WAR`) | you see everything, explored or not | no | Minecraft has no fog of war. Proposal: see in the dark, no light needed |
