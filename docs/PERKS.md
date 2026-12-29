# Perks

Every Noita perk, how a run hands them out, and where ours stand. The `perks` mod builds on this; board card p05.

Read from the unpacked game files on 2026-12-27 (Noita version `9dbd52ce`, `data/scripts/perks/perk.lua` and
`perk_list.lua`), and described in our own words. Noita's names and ids are here only to identify what was compared.
**Names, texts, numbers, icons and code in the game are ours** (docs/DESIGN.md section 1). "Scripts" means confirmed
from the files; "engine" means decided in the compiled game, so it needs a test in Noita.

**Goal:** every Noita perk is in the game, obtained the way it is in Noita and working the same, or listed here with
the reason it isn't.

**Where it stands (2026-12-28):** 41 of the 106 are in the `perks` mod. The other 65 wait for something the pack doesn't
have yet:

| Perks | Wait for | Where |
|---|---|---|
| 41 | nothing: in the mod | table A |
| 3 | recoil, bombs as items, staves found in the world | table B |
| 28 | enemies, or a way to reach enemy shots (which exist) | table C |
| 18 | materials as part of the game (so far a prototype) | table D |
| 7 | one throwable stone; the six about gold can be built now (`bestiary`: `gold/`, `api/Gold`) | table E |
| 9 | more of the descent world; two can be built now | table F |

**How you get them:** the `world` mod puts an altar and a reroll stone into every rest room of the descent (`/descent new`).

**Next:** Healthy Exploration and Stronger Hearts can be built on the rest rooms and their hearts; both add to what the
`world` mod saves for a run. The enemy shots are in the game (`bestiary`, `combat/Shots`), so the perks that push, slow, eat or return them
can start as soon as Noita Enemies offers a hook for it. Rerolls cost gold since 2026-12-28 (`PerkAltars.payWith`, filled in by the world mod).

**Open questions:** what happens to perks when a player dies (kept for now).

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

How two copies combine for Faster Movement, Glass Cannon, Living on the Edge and Stainless Armour (Strong Levitation
doubles each time: the kill script of Rage-fueled Levitation spells it out);
the base critical multiplier; how strong the homing perk is; whether fire immunity covers lava (we assume not: lava
hurts as a material, not as fire); how Invisibility ends and returns.

## Our choices

Where Noita's way doesn't carry over as it is, or its scripts leave something open (2026-12-28):

- **Health numbers** are the pack's points: 100 without perks (docs/DESIGN.md section 3b).
- **Second Wind** wakes you where you fell. `/kill` and falling out of the world are not cheated, by Last Thread neither.
- **Copies of Brittle Fury and Desperate Power multiply** (5x, then 25x). A guess: Noita's compiled part decides it.
- **Short Fuse** never goes off by your own doing, so a bomb of yours can't chain with it.
- **Deep Well and Constant Spell** work on the staff in your hand, and are wasted on an empty one, as in Noita. Spells
  that no longer fit are gone: there are no loose spells in the game yet that could drop.
- **Orderly Staves and Endless Spells** change the whole world in Noita, so they hold for both players and one of each is
  enough.
- **Hasty Flight** makes you heavier, so your jump is made stronger to match: it still has to clear a block.
- **Stinging Wake:** more copies make the sparks hurt more. Noita leaves more sparks, which would cost more every tick.
- **Far Grasp** takes over the kick altogether, so it no longer shoves creatures. It holds items, lit TNT, falling blocks,
  boats, carts and the bombs of staves; enemy bombs need a hook in `bestiary`. What you throw does no damage by itself,
  like what you kick.

## All 106 perks

### A. In the `perks` mod (41)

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
| **Stout Heart** | Extra Health (`EXTRA_HP`) | +half of the maximum you have at that moment | yes, up to 3 listed, one-off |
| **Last Thread** | Saving Grace (`SAVING_GRACE`) | a killing blow leaves you at 1 health if you had more | no |
| **Second Wind** | Extra Life (`RESPAWN`) | you get up again where you fell, with 100 health; the icon stays, darkened | yes, rare, one-off |
| **Brittle Fury** | Glass Cannon (`GLASS_CANNON`) | 5x damage, wider blasts, never more than 50 health | yes, max 2, rare |
| **Desperate Power** | Living on the Edge (`LOW_HP_DAMAGE_BOOST`) | 3x damage below 25 health or a quarter of your maximum | yes, rare |
| **Startled Blink** | Teleportitis (`TELEPORTITIS`) | 20% less damage; a hit moves you 8 to 24 blocks away, at most twice a second | no |
| **Short Fuse** | Revenge Explosion (`REVENGE_EXPLOSION`) | hurt by anything but yourself, you blow up (4 blocks) and take nothing from it; 25% less explosion damage per copy | yes, rare |
| **Deep Breath** | Breathless (`BREATH_UNDERWATER`) | no drowning, water hardly slows you. Our own liquids follow with the materials | yes, rare |
| **Owl Eyes** | All-Seeing Eye (`REMOVE_FOG_OF_WAR`) | you see in the dark. Minecraft has no fog of war to lift | no |
| **Staff Sense** | Wand Radar (`WAND_RADAR`) | blue marks around the crosshair point to staves within 55 blocks | no |
| **Item Sense** | Item Radar (`ITEM_RADAR`) | yellow marks point to other items within 44 blocks | no |
| **Copycat Spirit** | Angry ghost (`ANGRY_GHOST`) | a spirit beside you repeats a spell of your last shot, plain and for free, whenever you cast. Enemy shots it saw come later | yes |
| **Searing Ray** | Personal Plasma Beam (`PERSONAL_LASER`) | a ray of 6 blocks out of the staff: 6 damage every 4 ticks, cuts blocks up to deepslate one at a time; +3 ticks cast delay | yes, max 5, rare |
| **Deep Well** | High Mana, Low Capacity (`EXTRA_MANA`) | staff in hand: +100 to 500 mana, 2 to 3.5x mana charge (at most +250), half the slots | yes, one-off |
| **Brisk Staves** | Faster Wands (`FASTER_WANDS`) | carried staves: cast delay and recharge -20% and 1 or 2 ticks more, +25 mana a second | yes, one-off |
| **Roomy Staves** | Extra Wand Capacity (`EXTRA_SLOTS`) | carried staves: 1 to 3 more slots, up to 26 | yes, one-off |
| **Constant Spell** | Always Cast (`ALWAYS_CAST`) | staff in hand: one more always-cast spell, up to 4. Half the time one of five good modifiers, else mostly any modifier | yes, one-off |
| **Orderly Staves** | No More Shuffle (`NO_MORE_SHUFFLE`) | every staff anyone in the run carries stops shuffling, for good | no |
| **Endless Spells** | Unlimited Spells (`UNLIMITED_SPELLS`) | limited spells don't run out, for everyone, except those marked as always limited | no |
| **Long Flight** | Strong Levitation (`HOVER_BOOST`) | twice the flight time per copy: 3, 6, 12 seconds | yes |
| **Hasty Flight** | Faster Levitation (`FASTER_LEVITATION`) | 1.6x rising speed and 1.4x gravity per copy (gravity at most 1.7x) | yes |
| **Stinging Wake** | Levitation Trail (`LEVITATION_TRAIL`) | flying leaves a spark every 3 ticks that hangs for 4 seconds and does 4 damage per copy to the first creature in it | yes, rare |
| **Battle Lift** | Rage-fueled Levitation (`ANGRY_LEVITATION`) | an enemy that dies within 27 blocks gives a second of flight back, whoever killed it | no |
| **Heavy Boots** | Never Skip Leg Day (`STRONG_KICK`) | +15 kick damage and 1.7x shove per copy. Cracking ice waits for the materials | yes |
| **Far Grasp** | Telekinetic Kick (`TELEKINESIS`) | the kick picks up the loose thing you look at, up to 12 blocks away, and holds it; the next kick throws it. Heavy Boots throw harder | no |

### B. Needs a staff feature that doesn't exist yet (3)

Owner: Staves / the two spell chats.

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| Low Recoil (`LOW_RECOIL`) | much less recoil, slightly slower shots | no | firing recoil on the player |
| Bombs Materialized (`ABILITY_ACTIONS_MATERIALIZED`) | bomb spells can be carried and thrown as items | no | limited-use bomb spells and an item slot for them |
| Wand Experimenter (`WAND_EXPERIMENTER`) | the first 7 shots of a found staff you haven't edited heal you | yes, rare | staves found in the world, an edit counter, player health |

### C. Needs enemies (28)

Owner of the base: Noita Enemies.

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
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

### D. Needs materials (18)

Owner of the base: Noita Material Physics.

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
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

### E. Needs gold, or things to kick (7)

Owner of the gold: Noita Enemies.

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| Summon beam stone (`MEGA_BEAM_STONE`) | gives a stone; kick it to call a huge beam from the sky | yes, one-off | kick, throwable items, bounded digging |
| Greed (`EXTRA_MONEY`) | double gold per nugget, doubles again per copy | yes | gold |
| Trick Greed (`EXTRA_MONEY_TRICK_KILL`) | the bonus for an indirect kill is twice as big (4x gold, normally 2x) | yes | gold, trick kills |
| Gold Is Forever (`GOLD_IS_FOREVER`) | nuggets never vanish | no | gold |
| Trick Blood Money (`TRICK_BLOOD_MONEY`) | indirect kills drop blood money, which heals | no | gold, trick kills, health |
| Exploding Gold (`EXPLODING_GOLD`) | nuggets explode when taken, touched by enemies or timed out; spares you | yes, max 6, rare | gold, enemies |
| Attract Gold (`ATTRACT_ITEMS`) | nuggets drift to you; each copy reaches further | yes, max 6 | gold |

### F. Needs the descent world, rest rooms or shops (9)

Owner of the base: Noita World.

| Noita perk | What it does | Stacks | Needs / notes |
|---|---|---|---|
| Tinker With Wands Everywhere (`EDIT_WANDS_EVERYWHERE`) | edit staves outside rest rooms | no | editing limited to rest rooms first (today it works anywhere) |
| No Wand Tinkering (`NO_WAND_EDITING`) | no editing at all; 20% chance of blood money per kill | no | rest rooms, gold, health (the lock itself works now) |
| Extra Item In Holy Mountain (`EXTRA_SHOP_ITEM`) | one more item in every later shop | yes, max 5 | shops |
| Peace with Gods (`PEACE_WITH_GODS`) | damaging a rest room no longer sends its guardian | no | rest rooms and their guardian |
| Homunculus (`HOMUNCULUS`) | every rest room you walk out of adds a small helper; each copy raises how many you can have | yes, max 10 | rest rooms, an ally creature |
| Healthy Exploration (`ADVENTURER`) | 60 health the first time you enter each area | no | **ready to build:** the `world` side is done (`run/RunPerks`): it works as soon as there is a perk with the id `healthy_exploration` |
| Stronger Hearts (`HEARTS_MORE_EXTRA_HP`) | heart pickups give more max health | yes, max 9, rare | **ready to build:** the `world` side is done (`run/RunPerks`): it works as soon as there is a perk with the id `stronger_hearts`. Only for hearts found in the caves, as in Noita |
| Moon Radar (`MOON_RADAR`) | points to the moon | no, never offered at altars | a moon area; found in one special room |
| Spatial Awareness (`MAP`) | stand still to see where you are on the world map | no, never offered at altars | the world layout; dropped by one boss |
