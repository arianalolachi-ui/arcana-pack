# Perks

Every Noita perk, how a run hands them out, and where ours stand. The `perks` mod builds on this; board card p05.

Read from the unpacked game files on 2026-12-27 (Noita version `9dbd52ce`, `data/scripts/perks/perk.lua` and
`perk_list.lua`), and described in our own words. Noita's names and ids are here only to identify what was compared.
**Names, texts, numbers, icons and code in the game are ours** (docs/DESIGN.md section 1). "Scripts" means confirmed
from the files; "engine" means decided in the compiled game, so it needs a test in Noita.

**Goal:** every Noita perk is in the game, obtained the way it is in Noita and working the same, or listed here with
the reason it isn't.

**Where it stands (2026-12-30):** 104 of the 106 are in the `perks` mod (table A). The other 2 need something the pack
doesn't have, or something that is never at an altar in Noita either: table B says what for each.

**How you get them:** the `world` mod puts an altar and a reroll stone into every rest room of the descent (`/descent new`).
Gold is one purse for everyone (2026-12-30): a nugget or kill pays into it once, by the run's perks, whoever picks it up and however many play.

Rerolls cost gold: 100, and twice as much after every reroll of the run.

**Not checked yet:** how the numbers feel in play, alone or with two people. New Horizons and Hearty Finds work through
the `world` mod (`run/RunPerks`), Quiet Heavens through its `run/Gods`, Little Helpers through one call in its `run/Runs`.

**Death:** you keep your perks while you are dead and when you are woken; the next run starts without (`docs/DESIGN.md` section 7).
Second Wind and Last Thread act before the death itself (Fabric's `ALLOW_DEATH`).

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

- The run seed makes **one shuffled list** for the whole run. 104 of the 106 perks are in it.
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

**Decided by the user on 2026-12-30:** "I think perks should be shared for both players as well, otherwise we would
have to rebalance the game". Until then each player picked their own from the same altar, so two players got two perks
per altar.

- **One pick per altar, as in Noita.** Whoever takes a perk, everyone in the run has it. The others vanish and the
  reroll stone switches off for everyone. If two people reach for different ones at the same moment, the first gets
  theirs. The chat, the notice and `/perk list` say who took what.
- **One list for the run** (`engine/PerkRun`), and one maximum per perk. For each player it only remembers what they
  have had from it: health gained, Second Winds used, one-off changes.
- **One-off changes** (Stout Heart, Brittle Fury, Full Belly, the four staff perks) come to each player exactly once.
  Whoever joins late, is dead or was away gets theirs when they are there and alive, in the order the perks were
  taken. Leaving, dying, and saving and loading lose nothing and double nothing.
- **A perk that takes others away** or resets them does so for everyone. None of ours does yet; `/perk remove` and
  `clear` do.
- **A world saved with separate perks** gets every perk that anyone had, with the most copies one player had. Nobody
  gets a one-off change again that they have already had.

**Once for each player** (78): what a perk does to a body, a shot, a staff or the space around someone. Charges are
counted for each player too: everyone has their own Second Wind.

Keen Strikes, Seeking Spells, Returning Spells, Forceful Spells, Steady Focus, Ricochet, Swift Spells, Echoing Spells,
Sightline, Brittle Fury, Desperate Power, Searing Ray, Copycat Spirit, Deep Well, Brisk Staves, Roomy Staves, Constant
Spell, Stout Heart, Last Thread, Second Wind, Startled Blink, Short Fuse, Deep Breath, Heavy Boots, Far Grasp, Long
Flight, Hasty Flight, Stinging Wake, Battle Lift, Owl Eyes, Staff Sense, Item Sense, Fleet Feet, Unshaken, Fireproof,
Blastproof, Insulated, Pocket Bombs, Iron Hide, Unseen, Foe Sense, Bold Strikes, Barbed Aura, Bursting Foes, Lashing
Grudge, Return to Sender, Arcane Bubble, Warding Aura, Warding Gaze, Guarded Back, Thick Air, Slipstream, Famished
Spirit, Sidestep, Braced Stance, First Impressions, Vengeful Vermin, Restless Spores, Weaver's Company, Many Legs,
Long Legs, Gold Lure, Shedding Cloak, Spotless Guard, Blightproof, Ooze Veins, Oil Veins, Fume Veins, Blood Drinker,
Cast-Iron Gut, Frost Step, Dustbane, Kindled Air, Harvest, Storm Within, Wormsong, Pocket Workshop, New
Horizons.

**Once for the run** (21): what a perk puts into the world or changes about it.

- the altars and the run: Wider Choice, Lucky Altars, Blind Bargain, Fuller Shelves, Hearty Finds.
- the whole world: Orderly Staves, Endless Spells, Sown Discord, Common Cause, Lasting Gold, Blood Price, Volatile
  Gold, Red Tide, Quiet Heavens.
- each nugget or kill: Golden Touch, Sly Profit, Restless Dead, Teeming Carcasses, Sprouting Dead.
- each rest room: Little Helpers.
- what drops when you take it: Skyfall Stone.

**Both** (5): Full Belly, Queasy Vermin and Ooze Garden work for each player, but their flask drops once, where the
perk was taken. Sealed Staves seals everyone's staves, and a kill leaves its red gold once. With Wormsbane worms flee from
each player, but none of them digs anywhere.

Less clear, so chosen to be closest to playing alone:

- **Spirits and the spider** (Copycat Spirit, Famished Spirit, Weaver's Company): each player has their own, since
  they belong to a body.
- **Little Helpers:** one for the group per rest room, with one limit for all. It joins a player picked by chance.
- **Staff perks:** who takes Deep Well or Constant Spell with an empty hand wastes it, as in Noita. The others didn't
  choose the moment, so theirs waits until they hold a staff. Brisk Staves and Roomy Staves wait for whoever carries
  none.
- **Restless Dead:** the ghost belongs to the player nearest to the kill.

## Stacking

55 perks can be taken more than once, 51 can't. "Rare" = at most one copy in the list. "One-off" = a change made on
the spot, which the reset room can't give back.

**Hidden bonuses:** 3 rat perks give a tail and 15% speed; 3 different fungus perks give a hat and 10% less explosion
damage; 3 different ghost perks give an extra ghost and faster flight recharge; 3 spider perks change your body and
give 10% speed. "Good" perks (Saving Grace, Extra Life, More Love, Peace with Gods) count +1 and "bad" ones (Exploding
Corpses, More Blood, Vampirism, More Hatred) -1; at +3 or -3 you get a light or dark halo and 10% less fire and holy
damage.

Ours has them all: speed for three rat or spider perks, less explosion damage for three mushroom perks, less fire damage for
either halo, a faster refill in the air for three ghost perks (`arcana_staves:levitation_refill`), and the looks: tail, hat
and halo. Perks are shared, so everyone in the run wears them. Three ghost perks also bring the Small Spirit: every 8 ticks it
shoots at the nearest enemy it sees within 20 blocks, for free. Its shot gets better at 25, 50 and 100 health lost, then starts
over with three at once (from 200) and six (from 1600). Noita sends a second ghost along that only follows; ours leaves it out,
as it does nothing.

**World-wide in Noita, not tied to the player** (so ours work once, however many play): gold lifetime, blood money,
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
  that no longer fit in the staff fall in front of you with the uses they had left (in Noita, where you stand).
- **Pocket Bombs** covers Bomb, Blast Stick, Glimmer Charge, Hallowed Bomb and Fire Keg: ours of the seven spells whose card
  Noita marks as a thing to throw (the other two are a rock and a knife). One with no uses left stays, to be refilled.
  Endless Spells covers throws too, a guess.
- **Orderly Staves and Endless Spells** change the whole world in Noita, so one of each is enough for
  every staff.
- **Hasty Flight** makes you heavier, so your jump is made stronger to match: it still has to clear a block.
- **Stinging Wake:** more copies make the sparks hurt more. Noita leaves more sparks, which would cost more every tick.
- **Far Grasp** takes over the kick altogether, so it no longer shoves creatures. It holds items, lit TNT, falling blocks,
  boats, carts and the bombs of staves; enemy bombs need a hook in `bestiary`. What you throw does no damage by itself,
  like what you kick.

Enemies and their shots:

- **Fields around you** (Warding Aura and Gaze, Guarded Back, Thick Air) act on enemy shots and on your own, as in Noita.
  Another player's shots are left alone. Guarded Back covers 40 degrees to each side of your back, more than Noita's: in
  first person you can't see what is behind you.
- **Unseen** comes back three seconds after you cast, kicked or were hurt, and not while you are wet or stained.
- **Sown Discord and Common Cause:** Noita moves the relations of all groups by 25 of 100 points per copy; ours moves the
  mood of the herds one step. Never within a herd, and players are always a target.
- **Arcane Bubble:** Noita puts a wider shield around the first; ours counts layers. **Restless Dead:** more copies make the
  ghost hurt more.
- **A trick kill** is one where no player struck the last blow. Sly Profit counts once for
  each kill.

- **Storm Within:** every 11 ticks (Noita: 32 frames) the nearest thing that conducts within 2.4 blocks (24 px) gets a small
  charge, which runs on through up to 60 blocks. Everyone in the run has it, so it hurts no player, but it does
  hurt creatures on your side. It takes Insulated off the list, as in Noita.
- **Wormsong and Wormsbane:** how far they reach is ours, Noita's compiled part decides it. With both, worms flee. Noita also
  stops its spiders from digging; ours don't dig.

Materials:

- **Blood Drinker:** crouch in blood, or drink it from a flask. A gulp is a block at most and heals by how full the blocks
  are, so a thin puddle gives little. **Harvest** speeds up your staves directly; Noita lets a liquid run out of you that
  does it.
- **Liquids that become something solid:** solids only come in whole blocks. Frost Step rounds: half a block of liquid or
  more sets, a thinner film is gone. A mushroom of Ooze Garden takes a whole block's worth of ooze, from around it.
- **Full Belly:** Noita gives a flask of porridge and has more foods. Of our liquids only blood and ooze are food there too, so
  it gives blood. Fullness adds no more damage beyond a full stomach; Noita's keeps growing, slowly. With **Blood Drinker**
  as well, blood heals and doesn't fill you (as in Noita), so ooze is all that is left to eat.
- **Cast-Iron Gut** doesn't help against drinking too much, which bursts you with any perk. A guess: Noita's compiled part
  decides it.
- **Queasy Vermin:** in Noita vomit is a liquid and any of it near you turns into rats. Ours has none yet, so what comes up is
  only drops, and only with this perk. With Cast-Iron Gut you are never sick, so no rats.
- **Kindled Air** leaves smoke and steam alone, which come from fire and would never end. **Frost Step** doesn't freeze oil
  (nor does Noita's).
- **Veins:** the last ones you took decide what you bleed. The protections of all of them stay.

Friends and a changed body:

- **Friends** are the bestiary's own creatures on the players' side. Every other herd attacks them; your spells and their
  shots pass each other; they leave no gold and set nothing off when they die. They follow you, and turn up beside you when
  lost. At most 12 rats and 8 mushrooms at a time. A green sparkle tells them from enemies.
- **Little Helpers:** one more comes when a rest room closes behind everyone, up to 2 plus one per copy, for all together.
- **Ooze Garden** starts with a full flask of ooze, as in Noita.
- **First Impressions** heals for the first seven shots a staff ever fired. A staff counts as changed from the first time its
  row is edited.
- **Skyfall Stone:** the beam comes three seconds after the kick, digs up to obsidian's hardness and spares nobody.
- **Many Legs and Long Legs:** any wall is a ladder you don't slide down; crouch to let go. They make you faster only once.

## All 106 perks

### A. In the `perks` mod (104)

| Ours | Noita perk | What ours does | Stacks |
|---|---|---|---|
| **Keen Strikes** | Critical Hit + (`CRITICAL_HIT`) | +10 points critical chance per copy | yes |
| **Seeking Spells** | Homing Shots (`PROJECTILE_HOMING`) | a gentle pull from afar, and a sharp turn close to an enemy it would just miss | no |
| **Returning Spells** | Boomerang Spells (`PROJECTILE_HOMING_SHOOTER`) | 2x speed, +4 damage, +8 ticks of life, pulled back to you every tick | no |
| **Forceful Spells** | Extra Knockback on Spells (`EXTRA_KNOCKBACK`) | +0.6 knockback per copy | yes, rare |
| **Steady Focus** | Concentrated Spells (`LOWER_SPREAD`) | -2.5 degrees spread, +3.5 damage, +1 tick cast delay and a small kick back per copy | yes, rare |
| **Ricochet** | Bouncing Spells (`BOUNCE`) | +3 bounces, +20 ticks of life | no |
| **Swift Spells** | Faster Projectiles (`FAST_PROJECTILES`) | 1.75x speed | no |
| **Echoing Spells** | Projectile duplication (`DUPLICATE_PROJECTILE`) | one coin per shot; on heads the last spell fires again once per copy, free of mana. +25% projectile damage taken per copy | yes |
| **Sightline** | Pinpointer (`LASER_AIM`) | -2 degrees spread, 1.4x speed per copy, a sight line from the staff | yes, rare |
| **Fleet Feet** | Faster Movement (`MOVEMENT_FASTER`) | +50% of normal walking speed per copy | yes |
| **Unshaken** | No More Knockback (`NO_MORE_KNOCKBACK`) | full knockback resistance, explosions included | no |
| **Fireproof** | Fire Immunity (`PROTECTION_FIRE`) | no fire damage; lava still hurts | no |
| **Blastproof** | Explosion Immunity (`PROTECTION_EXPLOSION`) | no explosion damage, spell explosions included | no |
| **Insulated** | Electricity Immunity (`PROTECTION_ELECTRICITY`) | no damage from lightning, a staff's or an enemy's, nor from shocks in metal and liquids; the blast lightning ends in still hurts | no |
| **Pocket Bombs** | Bombs Materialized (`ABILITY_ACTIONS_MATERIALIZED`) | a loose bomb spell in your hand is thrown with the use button, without staff or mana; each throw costs a use | no |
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
| **Iron Hide** | Melee Immunity (`PROTECTION_MELEE`) | blows, bites and lunges do nothing | no |
| **Unseen** | Invisibility (`INVISIBILITY`) | enemies overlook you until you cast, kick, are hurt, wet or stained | no |
| **Foe Sense** | Enemy Radar (`RADAR_ENEMY`) | red marks point to enemies within 44 blocks | no |
| **Bold Strikes** | Close Call (`RISKY_CRITICAL`) | +40 points critical chance per copy while an enemy is close | yes, max 3, rare |
| **Barbed Aura** | Contact Damage (`CONTACT_DAMAGE`) | enemies within 1.6 blocks take 8 to 30 damage twice a second, more the less health you have | no |
| **Bursting Foes** | Exploding Corpses (`EXPLODING_CORPSES`) | enemies you kill blow up (2.8 blocks, 35 damage); no explosion damage for you | no |
| **Restless Dead** | Mournful Spirit (`DEATH_GHOST`) | an enemy dying within 16 blocks leaves a ghost for 30 seconds: 6 damage per copy, twice a second | yes, rare |
| **Sown Discord** | More Hatred (`GENOME_MORE_HATRED`) | herds fight each other more | yes, everyone |
| **Common Cause** | More Love (`GENOME_MORE_LOVE`) | herds fight each other less | yes, everyone |
| **Lashing Grudge** | Revenge Tentacle (`REVENGE_TENTACLE`) | whoever hurts you within 12 blocks is lashed for 14 per copy; 25% less projectile damage per copy | yes, rare |
| **Return to Sender** | Revenge bullets (`REVENGE_BULLET`) | the shot that hit you flies back at twice its damage per copy; 20% less projectile and explosion damage per copy | yes, rare |
| **Arcane Bubble** | Permanent Shield (`SHIELD`) | one layer per copy, each a little wider: stops 20 damage of shots, then has to refill | yes, max 5 |
| **Warding Aura** | Projectile Repulsion Field (`PROJECTILE_REPULSION`) | pushes shots within 5 blocks away, your own too; +25% projectile damage taken per copy | yes, rare |
| **Warding Gaze** | Projectile Repulsion Sector (`PROJECTILE_REPULSION_SECTOR`) | 2.5 times that push, but only within 15 degrees of your look | yes, rare |
| **Guarded Back** | Projectile Eater (`PROJECTILE_EATER_SECTOR`) | shots within 2.4 blocks behind you vanish | no |
| **Thick Air** | Projectile Slower (`PROJECTILE_SLOW_FIELD`) | shots within 6.5 blocks lose 12% of their speed every tick | yes, rare |
| **Slipstream** | Phasing (`ORBIT`) | a shot about to hit jumps past you 7 times in 8; +33% projectile and explosion damage taken per copy | yes |
| **Famished Spirit** | Hungry Ghost (`HUNGRY_GHOST`) | a spirit eats a shot every 2.6 seconds; +5 damage for your spells for 5 seconds | yes, max 5 |
| **Sidestep** | Teleportitis Dodge (`TELEPORTITIS_DODGE`) | a shot about to hit moves you up to 9 blocks aside, then 2 seconds of rest | no |
| **Golden Touch** | Greed (`EXTRA_MONEY`) | gold you take is worth twice as much per copy | yes |
| **Sly Profit** | Trick Greed (`EXTRA_MONEY_TRICK_KILL`) | trick kills pay twice as much again per copy | yes |
| **Lasting Gold** | Gold Is Forever (`GOLD_IS_FOREVER`) | gold never vanishes | no, everyone |
| **Blood Price** | Trick Blood Money (`TRICK_BLOOD_MONEY`) | trick kills leave red gold, which heals | no, everyone |
| **Volatile Gold** | Exploding Gold (`EXPLODING_GOLD`) | gold blows up when taken, touched by an enemy or gone; never hurts players | yes, max 6, rare, everyone |
| **Gold Lure** | Attract Gold (`ATTRACT_ITEMS`) | gold within 7 blocks drifts to you, 2.5 more per copy | yes, max 6 |
| **Shedding Cloak** | Repelling Cape (`REPELLING_CAPE`) | stains dry off one time faster per copy | yes, max 8, rare |
| **Spotless Guard** | Stainless Armour (`STAINLESS_ARMOUR`) | half damage while no stain does anything to you | yes, rare |
| **Blightproof** | Toxic Immunity (`PROTECTION_RADIOACTIVITY`) | no damage from blight | no |
| **Ooze Veins** | Slime Blood (`BLEED_SLIME`) | you bleed ooze, three times as much; it doesn't slow you; 25% less projectile damage per copy | yes, rare |
| **Oil Veins** | Oil Blood (`BLEED_OIL`) | you bleed oil, three times as much; no fire damage | no |
| **Fume Veins** | Gas Blood (`BLEED_GAS`) | you bleed fumes that burn, three times as much; no blight damage; three quarters of the weight | no |
| **Red Tide** | More Blood (`GLOBAL_GORE`) | everything bleeds 5 times as much, up to three copies count | yes, everyone |
| **Blood Drinker** | Vampirism (`VAMPIRISM`) | blood heals 6 per full block, in eighths: crouch in it (a gulp every 8 ticks) or drink a flask; a quarter less maximum health | no |
| **Frost Step** | Freeze Field (`FREEZE_FIELD`) | liquids within 2.4 blocks freeze, lava sets, flames go out; no fire damage | no |
| **Full Belly** | Eat Your Vegetables (`FOOD_CLOCK`) | from three fifths full, up to 12 more damage per projectile; below a quarter you lose a 150th of your health a second, but never die of it; you get hungry 1.6 times faster and only blood and ooze fill you; comes with a flask of blood | no |
| **Cast-Iron Gut** | Iron Stomach (`IRON_STOMACH`) | nothing you drink poisons, burns, sickens or fuddles you | no |
| **Dustbane** | Dissolve Powders (`DISSOLVE_POWDERS`) | powders within 1.8 blocks vanish | no |
| **Kindled Air** | Gas fire (`FIRE_GAS`) | fumes and poisonous gas within 4.8 blocks catch fire | no |
| **Harvest** | Kills to mana (`MANA_FROM_KILLS`) | an enemy dying within 24 blocks: your staves refill three times faster on top for 5 seconds | no |
| **Pocket Workshop** | Tinker With Wands Everywhere (`EDIT_WANDS_EVERYWHERE`) | staves can be changed outside rest rooms | no |
| **Sealed Staves** | No Wand Tinkering (`NO_WAND_EDITING`) | staves can't be changed at all; a fifth of all kills leave red gold | no |
| **Fuller Shelves** | Extra Item In Holy Mountain (`EXTRA_SHOP_ITEM`) | one more column in every later shop | yes, max 5, everyone |
| **New Horizons** | Healthy Exploration (`ADVENTURER`) | you heal the first time you enter an area | no |
| **Hearty Finds** | Stronger Hearts (`HEARTS_MORE_EXTRA_HP`) | hearts give more maximum health | yes, max 9, rare, everyone |
| **Braced Stance** | Low Recoil (`LOW_RECOIL`) | less than half the push back of your shots; bolts fly at 0.8x speed | no |
| **First Impressions** | Wand Experimenter (`WAND_EXPERIMENTER`) | the first 7 shots of a staff you never changed heal, 28 down to 2, more on shuffling staves | yes, rare |
| **Vengeful Vermin** | Revenge Rats (`REVENGE_RATS`) | when others hurt you: chances of 1 in 3 for a friendly Gnawer that stays 13 seconds; wild Gnawers leave players alone | no |
| **Queasy Vermin** | Spontaneous Generation (`VOMIT_RATS`) | while you are sick from ooze you throw up every 1.5 seconds: chances of 1 in 3 for a friendly Gnawer, one more per rat perk; comes with a flask of ooze | no |
| **Teeming Carcasses** | Plague Rats (`PLAGUE_RATS`) | the same from enemies dying near you, chances of 1 in 2; one more chance per rat perk | yes, max 5, rare |
| **Sprouting Dead** | Cordyceps (`CORDYCEPS`) | enemies dying within 16 blocks may leave a slow, tough mushroom on your side for a minute | no |
| **Ooze Garden** | Fungal Colony (`MOLD`) | ooze within 2 blocks turns into such mushrooms; comes with a flask of ooze | no |
| **Restless Spores** | Fungal Disease (`FUNGAL_DISEASE`) | while an enemy is within 6.5 blocks: spines, and now and then a pod that bursts into 14 of them | yes, max 3, rare |
| **Weaver's Company** | Lukki Minion (`LUKKI_MINION`) | a spider that can't be hurt goes for enemies within 5 blocks of you, 5 damage every 7 ticks | no |
| **Little Helpers** | Homunculus (`HOMUNCULUS`) | after each rest room a small Bloat, Cinderfly or Scattergunner with twice your health joins you | yes, max 10 |
| **Skyfall Stone** | Summon beam stone (`MEGA_BEAM_STONE`) | a stone; kicked, it calls down a beam 7 blocks wide | yes, one-off |
| **Many Legs** | Lukki Mutation (`ATTACK_FOOT`) | 25% faster, holds on to walls, legs strike the nearest enemy for 8 per copy twice a second | yes, max 3, rare |
| **Long Legs** | Leggy Mutation (`LEGGY_FEET`) | the same; only when an altar has nothing else left. Noita's rare walking chest doesn't exist here | yes, rare, never offered |
| **Quiet Heavens** | Peace with Gods (`PEACE_WITH_GODS`) | breaking a rest room brings no guardian and none waits in later ones; those already there change sides; counts as a "good" perk | no, everyone |
| **Wormsong** | Worm Attractor (`WORM_ATTRACTOR`) | worms feel you from 32 blocks instead of 16, with more copies from 48 | yes, rare |
| **Wormsbane** | Feared by Worms (`WORM_SMALLER_HOLES`) | worms within 16 blocks flee from you and never bite; none eats tunnels any more | no |
| **Storm Within** | Electricity (`ELECTRICITY`) | twice a second you charge metal or liquid within 2.4 blocks, which shocks and holds whoever touches it; lightning and shocks do nothing to you | no |

### B. Not in the game, and why (2)

| Noita perk | What it does | What is missing |
|---|---|---|
| Moon Radar (`MOON_RADAR`) | points to the moon | never at an altar: one special room holds it, which we don't have |
| Spatial Awareness (`MAP`) | stand still to see where you are on the world map | never at an altar: one boss drops it, and we don't have that one |
