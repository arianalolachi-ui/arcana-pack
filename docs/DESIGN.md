# Arcana: design notes

A set of Fabric mods that turns Minecraft Java into a 3D take on Noita, for two players (co-op), on a
mid-range gaming laptop. Names ("Arcana", `arcana_staves`, `dev.arcana`) are
placeholders and can be renamed with a search-and-replace.

## 1. Fidelity policy

- **Design-faithful, asset-original.** Match Noita's *structure*: biome order, enemy roster by depth, secrets,
  bosses, perk/spell/shop flow. Do **not** copy its art, sounds, text, or data files. Names, textures and models
  are our own, except that enemies and bosses show Noita's own Finnish names, and the few pop-ups about the
  gods use its exact wording (your decisions, 2026-12-30).
- **The world** (your rule, 2026-12-30): "Make the world as 1:1 as noita's world as possible": layout, order, proportions, what
  stands where and how it works. Where 3D or co-op forces a difference, take the closest thing and say why.
- **"Is this in Noita?"** (your rule, 2026-12-27, for the whole project). Every feature and every open question starts
  there. If the answer is no, it goes: Minecraft features that Noita has no counterpart for are removed (section 11).
- Where this document says "as in Noita", the behaviour must be **checked against the real game** (you own
  it). The list of things to check is in section 9.

## 2. Target version

- Minecraft Java **26.4** ("Deep Freeze", released 2026-12-08), Fabric Loader 0.20.1, Fabric API 0.169.3+26.4,
  Java 25, Loom `1.19-SNAPSHOT`, Gradle 9.8.2 (non-remapping, Mojang names). These match the `26.4` branch of
  FabricMC/fabric-example-mod (checked 2026-12-12); compare again before bumping.
- **Ported from 26.3 on 2026-12-12.** What changed for us: `SharedSuggestionProvider` became
  `commands.suggestions.SuggestionContext`; `RenderPipelines.GUI_TEXTURED` became `GuiPipeline.TEXTURED`;
  `Screen.extractRenderState` and Fabric's `HudElement` lost their mouse/partial-tick arguments (read them from the
  `GuiGraphicsExtractor`: `mouseX()`, `mouseY()`, `partialTicks()`, `deltaTracker()`). The three client mixin targets
  were unchanged. 26.4 runs on **Vulkan** by default (shaders: section 8).

## 3. Staff rules (Phase 1, implemented)

A staff fires **one shot per trigger pull**, like a Noita wand. A tap fires one shot. Holding right-click keeps
pulling the trigger, one shot every time the wait is over. The staff remembers its place in the row between shots.

1. A shot draws the next spell from the row (normally 1). A **projectile** fires. A **modifier** draws one more spell
   and applies to it. A **multicast** draws N more, all in the same shot. A **"with trigger"** projectile draws one
   payload that is fired where the bolt hits. Modifiers affect every projectile of the shot they are drawn in, also
   those drawn before them; the next shot starts clean. A payload is a shot of its own, so modifiers don't cross into
   it or out of it.
2. The staff then sits at the next spell. Pull again (or keep holding) and that spell is next. Empty slots are skipped.
3. Each spell costs its **mana** when it is drawn, and adds its **cast-delay** delta to the staff's base cast delay
   (never below 0). The cast delay of spells in a payload doesn't count; their mana and recharge do. The wait before
   the next shot is that delay (at least one tick, so a staff never fires twice in one tick).
4. When a shot draws the last spell (or wraps, rule 10) the staff **recharges**: the wait becomes `max(cast delay, recharge)` and the staff
   goes back to the first spell. Recharge changes from spells (a spell can add or remove recharge time) are summed over
   the whole pass and applied here, then reset. **Assumption:** the longer of cast delay and recharge wins (section 9).
5. A spell that cannot be afforded is **skipped** (the action bar says "out of mana") and the next spell in the row
   takes its place in the same shot. If nothing left in the row is affordable the shot fires nothing and the staff
   recharges. This matches Noita (section 9).
6. Mana lives on the staff, regenerates over time, and is stored lazily as `(mana, mana_tick)` in the item
   component. It is recomputed from the game clock when needed. The position in the row, the collected recharge and
   the next allowed fire time are stored in the same component, one small write per shot.
7. **Shuffle** staves draw the row in a random order, a new one after every recharge. Within a pass the order stays. A
   wrap (rule 10) brings the used spells back shuffled as well. Only the seed of the order is saved, so the server and
   the client's aim preview work it out alike. The screen and HUD don't mark the next spell of a shuffle staff.
8. Changing the spell row (the staff screen on I, or `/staff set`, `remove`, `clear`) sends the staff back to its
   first spell. The screen sends the whole new row to the server, which checks it (staff in hand, slot count, known
   spells, and that each one is where the screen says) before saving.
9. A shot draws as many spells as the staff's **spells per cast** says. Every tier has 1; a staff with stats of its own
   (below) can have more. If the row runs out during the shot's own draw, it fires what it got and recharges.
10. **Wrap-around.** When a modifier, multicast or trigger needs another spell and the row has run out, it draws from
    the start of the row instead: the spells used earlier in this pass (and any skipped for mana), in slot order,
    each paying its mana again. Spells already in the current shot are not available, so a spell never draws itself
    (a lone modifier fires nothing). A wrap ends the pass: the staff recharges after that shot even if it left spells
    undrawn. Two fine points match Noita: the shot's own draw never wraps (only draws that spells ask for do), and
    after a spell is skipped for mana, the search for a replacement stops at the end of the row instead of wrapping.

11. **Always cast.** A staff can have up to 4 spells that are part of it (`arcana_staves:always_cast` on the item). Every
    shot plays them first: a modifier among them changes the whole shot, a projectile flies along with it, and their
    cast delay and recharge changes count. They take no slot, cost no mana (Add Mana does give its mana) and never run
    out. While they play, a draw of a single spell draws nothing: an always-cast modifier powers up the shot's own spell
    instead of taking one more, an always-cast trigger has no payload, and only a multicast draws from the row. A staff
    with nothing else on it fires them and recharges after every shot. They can't be moved or removed in the staff screen.

12. **Limited uses.** A spell can have a number of uses (`SpellDef.uses(n)`; the Bomb has 4). It loses one each time it
    is cast, payloads included, if the shot played any projectile; utility spells lose one in any case. Skipped for mana
    costs none. The projectile an Add Trigger fires loses one too. A spell without uses left stays in its slot, dark,
    and counts as an empty slot until it is refilled. The count is saved per slot on the staff (`StaffData.usesLeft`), goes
    along when the spell is moved, and is shown in the screen and the HUD. `StaffStack.refreshSpells` gives all uses
    back, for the spell refresher of a rest room later; `/staff refill` does it now. A perk can make them unlimited
    (`ShotRules.unlimitedUses`), except spells marked `alwaysLimited()`.

### Stats of one staff

As in Noita, the numbers belong to the staff, not to its kind: `StaffStats` in the engine, saved on the item as the
component `arcana_staves:staff_stats`. A staff without it uses its tier's, so older staves keep working. Always read
them with `StaffStack.stats(stack)` and change them with `StaffStack.setStats(stack, stats)`, which also takes out the
spells that no longer fit and returns them.

| Stat | Meaning |
|---|---|
| Slots | 1 to 26. Noita clamps found wands to 2 to 26 |
| Mana, charge | as before |
| Cast delay, recharge | may be below zero, as Noita's cast delay may: it makes up for slow spells. The wait itself never is |
| Spread | may be below zero: it cancels spread that spells add |
| Spells per cast | rule 9 |
| Shuffle | rule 7 |
| Speed | multiplies the speed of what the shot fires, payloads excepted. Noita rolls it per wand and shows it nowhere; so do we |

`/staff stat <stat> <value>` changes one number of the staff in your hand, `/staff stat default` goes back to the tier's.

### Staffs found in the world

`engine/StaffGenerator` makes them from a seed and a depth level (1 to 7), Noita's way (section 9) with our own numbers.
The same seed and level give the same staff. In the game: `StaffStack.found(seed, level, inOrder)`; to try one,
`/staff find <level> [ordered | seed <number>]` or the K menu. Shops and cave pedestals of the descent use it.

1. **Budget:** the level gives points, a little luck included. One staff in twenty is **rare**: far more points, a
   purple name, and always a spell it casts with every shot. Others have such a spell now and then.
2. **Spending:** recharge, cast delay and spread first, in a random order; then slots; then casting in order and several
   spells per cast, again in a random order. A poor value gives points back, a good one costs them, and nothing is
   bought that can't be paid. What is left goes into more slots. So staffs of one depth are good at different things.
3. **Shuffle:** most staffs shuffle at the top, under half deep down. Casting in order costs more the more slots
   there are, and big staffs can't buy it. Some come in order for free, more often deeper; a shop can ask for that.
4. **Mana** isn't bought. It grows with the level; some staffs are slow chargers (big pool, slow), some fast ones.
5. **Spells:** half to all of the slots but one. Half of the staffs are put together with a plan (perhaps a multicast,
   mostly a modifier, then one kind of projectile), the others at random. The last spell is always a projectile the
   staff has the mana for, so none comes useless; that guarantee is ours. Which spells turn up how deep:
   `engine/SpellDepth`, from what a spell is worth, so new spells need no entry. Shop prices use the same worth.
6. **Look:** the tier whose stats are closest. Noita picks its wand pictures by the stats too.

### Loose spells

A spell is one thing that is in one place: on a staff, or loose among what its owner carries (`arcana_staves:spell`,
`component/SpellStack`). It keeps the uses it has left wherever it goes. A player has room for 16 loose spells
(`SpellStock`); they are ordinary items, in the upper inventory before the hotbar. The staff screen shows them below the
row and moves them on and off the staff; a spell dropped onto another one changes places with it. A change is worked out
in full first (`engine/RowChange`) and then happens as a whole or not at all: without room, a spell can't come off, but it
can still be swapped. In Creative, and wherever `SpellStock.ownedOnly` doesn't say otherwise, every spell is free and the
screen shows the full list instead.

### Creatures with staffs

`CastManager.tryFire(mob, staff, origin, target)` lets a creature fire a staff it carries, by the same rules as a player:
the staff's own mana, waits, modifiers and uses. Perks don't count for it. Its bolts, blasts and areas hurt players, and
a teleport bolt moves it. Players still spare each other. Its bolts pass whom `CasterRules.sparing` names (its own herd),
its blasts pass nobody. Which enemies pick staffs up, fight with them and drop them: section 3b.

### Tiers (placeholders, not Noita values)

| Tier | Slots | Mana | Regen/s | Cast delay | Recharge | Spread |
|---|---|---|---|---|---|---|
| Apprentice | 3 | 60 | 12 | 12 t | 40 t | 5° |
| Adept | 4 | 100 | 20 | 10 t | 30 t | 4° |
| Master | 6 | 160 | 35 | 8 t | 22 t | 3° |
| Archmage | 8 | 260 | 60 | 6 t | 16 t | 2° |
| Celestial | 12 | 450 | 110 | 4 t | 10 t | 0° |

Staffs are never crafted: as in Noita they are found, bought or carried by enemies.

### Spells (placeholders)

| id | Kind | Mana | Notes |
|---|---|---|---|
| spark_bolt | projectile | 5 | fast, light damage |
| fire_bolt | projectile | 12 | +3 delay, ignites for 4 s, slight gravity |
| arcane_orb | projectile | 30 | +6 delay, heavy |
| spark_bolt_trigger | trigger | 10 | spark bolt that casts the next spell on hit |
| fire_bolt_trigger | trigger | 20 | fire bolt that casts the next spell on hit |
| speed_up | modifier | 3 | −2 delay, ×2 speed |
| damage_plus | modifier | 5 | +2 delay, +3 damage |
| heavy_shot | modifier | 7 | +3 delay, +5 damage, ×0.6 speed |
| piercing_shot | modifier | 8 | +2 delay, +2 pierce |
| reduce_spread | modifier | 1 | −1 delay, −6° spread |
| extended_range | modifier | 1 | +1 delay, ×2 lifetime |
| double_spell | multicast | 2 | +2 delay, draws 2 |
| triple_spell | multicast | 5 | +4 delay, draws 3 |

The later spells are in `engine/Spells.java` only, each with its numbers and a line of text; section 10 says where they
come from and what is still missing.

Later kinds already in the engine's enum: area effects, utility, summoning.

## 3a. Engine and Minecraft glue

- `engine/` is **pure Java** with no Minecraft types: spell definitions, `Shot` (one trigger pull), `WandState`, tier table. It has a
  self-test (78 checks) that runs without Minecraft: see README.
- **Bolts are not entities.** `cast/Bolt` is simulated each server tick (block clip + entity sweep) and drawn with
  vanilla particles. No entity registration, no custom renderer, nothing for Minecraft's rendering changes to
  break, and nothing but particles to sync to clients.
- `CastManager.tryFire` takes one shot for a player's staff and turns the result into bolts; it also steps every live
  bolt each tick. There is no per-player session state: the staff item holds its own position and wait. Hard cap:
  300 bolts.
- `StaffItem` starts "using" the staff on right-click (fires the first shot) and fires again from `onUseTick` while the
  button is held. It uses the infinite use duration, the `NONE` use animation and a `USE_EFFECTS` component so holding
  does not slow or stop sprinting, and it turns off the re-equip dip that would otherwise play on every shot.
- `/staff` commands stand in for the spell-arranging screen until Phase 2 (a GUI).

## 3b. Enemies, player health and gold (in the game)

`bestiary/` has its own pure-Java `engine/` with a self-test (`./gradlew :bestiary:engineSelfTest`). The
shape follows Noita (section 9); the numbers are ours and wait for play-testing.

- **One health scale** (`Health`, `Resistances`): a player has 100, and staff damage is already on the same scale (a
  Spark Bolt's 3 kills each enemy in about as many hits as in Noita). Vanilla damage to a player counts x5
  (`PlayerRules`). No fall damage for anyone, no natural regeneration, no immunity after a hit; players take 40% of
  explosion damage.
- **Player health in the game** (`health/PlayerHealth`, `health/HitRules`, three mixins; in-world tests in
  `PlayerHealthGameTest`):
  - The base value of the max-health attribute, 100 instead of 20, marks a player as being on these rules. It is saved
    and sent to the client by the game itself. Whatever raises the maximum later (hearts, perks) adds an attribute
    modifier and leaves the base alone.
  - A hit's number is in our points if its damage type belongs to a mod, or a player or one of our enemies dealt it
    (staff, kick). Everything
    else is Minecraft's and counts x5, and so does Minecraft's healing (`player.heal`); to heal in our points, set the
    health. `/damage` and potions are Minecraft's.
  - Every hit of our own lands, on players and on enemies, so all bolts of a burst count. Minecraft's own damage keeps
    the game's half second of protection: fire, lava and cactus hurt every tick and rely on it.
  - No hunger either (section 9): the food level stays full, so players can always sprint.
  - Burning goes on for 2 s after leaving the flames, not Minecraft's 8 s, which would take 40 points
    (`PlayerRules.BURNING_TIME`). Noita's burning is about as short.
  - The bar (`client/HealthHud`) is in the top right corner like Noita's, above the staff's mana, with the number next
    to it. A hit's loss stays pale for a moment, and the frame blinks red at 33 or less. Hearts and food are hidden.
  - **Off switch for tests:** `/gamerule arcana_bestiary:player_health false` gives Minecraft's health, hunger and
    fall damage back in that world. Players keep the same share of their health when it changes.
  - *Being hurt* (your question of 2026-12-30: is the tilting camera intended? No, that was Minecraft's). Noita has no tilt. In its
    `shaders/post_final.frag` (read 2026-12-30) a hit mixes red into the picture, more the farther from the middle, and low health adds an
    orange-red glow that is nearly all in the corners. How strong and how long is decided in the engine, so `engine/HurtLook` has
    our own numbers: a hit of 30 points or more shows fully and is gone in half a second; the glow starts at 33 health, where the bar
    begins to blink, and grows until none is left. That limit is a fixed number of points in Noita too (`UI_LOW_HP_THRESHOLD` in
    `magic_numbers.xml`, 2026-12-31; that the glow goes by the same number is a guess, the engine decides), not a share of the maximum:
    a player who is a sheep sees the glow even when whole. Becoming a sheep or oneself again is no hit and shows no red. Pictures of our own (`tools/generate_bestiary_assets.py`).
  - *The tilt* is Minecraft's option "Damage Tilt". `client/HurtScreen` sets it to 0 once, at the first start with the mod, unless the player had already changed it (a file in
    `config/arcana_bestiary` remembers that), so whoever wants it can turn it on again. The sway of walking stays.
  - Not done: absorption (golden apples) is not scaled or shown.
  - A staff's own blast has a damage type of its own that counts as an explosion (`arcana_staves:spell_blast`), so a Bomb
    at its centre takes 17 from the player who threw it.
- **Stat blocks** (`EnemyType`, `EnemyStats`, `Attack`, `EnemyShot`): health, speed, resistances, head damage, sight,
  flee chance, and attacks with range, wind-up, busy time and cooldown.
- **Behaviour** (`Brain`), one tick at a time: idle, notice, chase, attack, flee. It uses the first attack that is ready
  and in range, a blow before a lunge or shot. Stepping back during the wind-up dodges a blow; a shot goes off anyway.
  Shooters keep walking closer between shots. It looks around only every 10 ticks, so each enemy costs at most two
  line-of-sight checks a second.
- **Enemy shots** (`combat/`, rules in `EnemyShot`), built like a staff's bolts: simulated on the server, not entities,
  at most 200 in the air, one block ray and one entity search each per tick. One small packet per player per tick
  lists the shots within 64 blocks, and the client draws them moving smoothly (`client/ShotParticles`).
  - A bomb is lobbed at the ground just short of your feet, bounces, rolls a little and goes off after 1.2 s; until then it touches nobody. Pellets fly straight and
    glance off a surface once if they come in at 25 degrees or less. A fireball is lobbed and bursts on anything, water
    included, or when its time is up. All three follow the settings in Noita's shot files.
  - They pass members of the shooter's own **herd** (`Herd`) and hit everyone else; explosions hurt everyone, except
    that a fireball's spares whoever threw it. Noita's shots work the same way (`friendly_fire`,
    `explosion_dont_damage_shooter` in `component_documentation.txt`).
  - Explosions use Minecraft's own (blocks, push, picture) with our damage and our list of what breaks: a bomb digs up
    to deepslate, a fireball only earth, sand and the like. `/gamerule mob_griefing false` keeps blocks whole.
  - The four damage types (`arcana_bestiary:enemy_blow`, `enemy_shot`, `enemy_fire`, `enemy_blast`) are the same on
    every difficulty and go through armour. `EnemyDamage.FromShot` tells other mods which shot it was.
- **Our guesses, because Noita decides them in its compiled engine:** how long an enemy runs away (2 to 4 s) and
  remembers a target it can't see (5 s); that fleeing cancels an attack being wound up; that stepping back dodges
  a blow; that the alert pause comes before the chase; and walking speeds. Noita's settings suggest all five move at less than half the player's speed;
  ours are somewhat faster, since a player in 3D gets away more easily.
- **Also a guess:** blast damage falls off evenly from the centre to nothing at the edge, measured to the nearest point
  of the body.
- **One entity class for all** (`entity/ArcanaEnemy`): the brain decides, the class walks, hits and shoots. None of
  Minecraft's goals, loot or experience. Water, resistances and head hits (the top quarter of the body) follow the stat
  block. Twelve kinds fly (`entity/FlyControl`): they steer straight along their path, hover without one, and drop dead.
  Spawn eggs and `/bestiary spawn` make them; in the descent its own table does (`world/engine/EnemyTable`).
- **The second five** come from Noita's first two biomes (section 9). Bloats spit slow blobs: poison that splashes and
  leaves sludge, or acid that leaves acid (blocks of the materials mod, put there by name; without it nothing is left).
  A Cinderfly's ember leaves a flame. All of that needs `/gamerule mob_griefing`.
- **The third five** are the bigger things of the same two biomes. A Brood Bloat has no shot: it drifts up, splits into
  three Blight Bloats when a hit takes it to 8 health, and bursts into acid when it dies (`engine/Brood`,
  `combat/Hatchlings`). A Scorchskull drops flames as it flies and sets alight whoever it touches. A Gloamwing spits
  Duskwings; no more hatch with six around, a limit of ours for the frame rate. A Kilnwasp's flare hurts on contact and
  its burst only burns. A Squib's glitterbomb is a weaker bomb on a shorter fuse, and can be kicked.
- **The fourth five** come from Noita's next two biomes, snow caves and the raiders' base. A Rimeskull's splinters leave
  you nearly stuck for a second, and each hit on it sends twelve more out in a ring. A Longshot fires one heavy bullet
  from up to 48 blocks; a red line shows where it aims, and lags a little behind someone who runs. Rattlers and Lobbers
  have jetpacks (`EnemyType.jets`): they fly wherever they go and come down to stand. (`entity/AirNavigation`
  sees to it that they arrive.) A Lobber's grenade hurts whoever
  it hits and skips off walls; it has no blast to speak of. A Storm Adept's orb goes off three blocks wide, its caster
  included. Noita has lightning and ice as kinds of damage of their own; ours count as projectile and explosion for now.
- **The fifth five** give every layer of the descent something of its own. A Cragback (snow caves) throws rocks in an
  arc; it hardly feels bombs and never burns or runs. Mireflies (jungle) come in swarms and dash. A Thornbell (jungle)
  never moves: it lets ten seeds go in every direction, and each then turns towards you a little (`EnemyShot.turnDeg`).
  A Pyrebearer (the works) throws fireballs and leaps; like Noita's, it can pick up a staff. Gravegnaws (the halls)
  hunt in packs, through the air. The last four have the health Noita gives them in the one biome they live in.
- **The sixth five** are the rest of the raiders' camp and two that go with it. A Warcaller throws two shells at a time,
  and a Lobber appears beside it at the first scratch and for every fifth of its health it loses (`Brood.calls`); no more
  come with six Lobbers around, a limit of ours. A Mender has no weapon: it goes to whichever raider or Mender is hurt and
  shoots health at them, 5 points at a time, and at you if you step in the way. A Treadhulk's gun comes round slowly and
  then doesn't stop; close to it, it drops grenades. A Torchframe's flames reach under five blocks and set you alight.
  Around a Frost Adept water turns to ice, lava to stone, and fires go out (not with `mob_griefing false`). The materials
  mod's water, blood, sludge, acid, ooze and venom freeze too, oil and spirits don't, as in Noita; there each has an ice of its
  own colour, ours is all plain ice. A thin film becomes a whole block only as often as it is full, so that freezing and
  thawing makes no water out of nothing (`entity/Frost`).
- **The seventh five** were still missing from the first two layers. Worms don't think like the others
  (`entity/Burrowing`, rules in `engine/Burrow`): they feel anyone within 16 blocks through any wall, swim through the
  ground with a turn they can't tighten, and fly like a thrown stone where there is none. A Gritworm leaves no trace, a
  Delveworm a tunnel you can walk through. Blocks harder than 6 turn them away, so rest rooms (30) and the wall between
  worlds are safe; without `mob_griefing` nothing is eaten. Only the head can be hit. A Hexer's curse starts slowly and
  bounces, and a cloud then rains on whoever it hit for ten seconds (`combat/RainClouds`): that puts fires out and wets the
  ground with the materials mod's water. A Stoker throws bottles of fire. A Brewer's flask spills one of eleven materials,
  picked when it breaks.
- **Names (your decision, 2026-12-30).** In the game, enemies and bosses show the name the Noita creature they are modelled
  on shows there, also on spawn eggs, the boss bar and in death messages. Where a feeble version shows the ordinary name in
  Noita, so does ours. Everything else (ids, classes, commands, scenarios and the text of this document) uses our internal
  names. A new enemy needs its name in `EnemyType` and in the lang file.

  | Shown in the game | Our id | Noita file |
  |---|---|---|
  | Hurtta | `shambler` | `zombie_weak` |
  | Hämis | `skitterling` | `longleg` |
  | Tappurahiisi | `sapper` | `miner_weak` |
  | Haulikkohiisi | `scattergunner` | `shotgunner_weak` |
  | Stendari | `cinder_adept` | `firemage_weak` |
  | Limanuljaska | `blight_bloat` | `slimeshooter_weak` |
  | Happonuljaska | `caustic_bloat` | `acidshooter_weak` |
  | Rotta | `gnawer` | `rat` |
  | Lepakko | `duskwing` | `bat` |
  | Pikkutulikärpänen | `cinderfly` | `firebug` |
  | Heikko äitinuljaska | `brood_bloat` | `giantshooter_weak` |
  | Liekkiö | `scorchskull` | `fireskull` |
  | Suurlepakko | `gloamwing` | `bigbat` |
  | Suurtulikärpänen | `kilnwasp` | `bigfirebug` |
  | Sähikäismenninkäinen | `squib` | `goblin_bomb` |
  | Jäätiö | `rimeskull` | `iceskull` |
  | Snipuhiisi | `longshot` | `sniper` |
  | Rynkkyhiisi | `rattler` | `scavenger_smg` |
  | Kranuhiisi | `lobber` | `scavenger_grenade` |
  | Ukko | `storm_adept` | `thundermage` |
  | Hiidenkivi | `cragback` | `giant` |
  | Amppari | `mirefly` | `fly` |
  | Plasmakukka | `thornbell` | `shooterflower` |
  | Mätänevä ruumis | `pyrebearer` | `bigzombie` |
  | Kallorotta | `gravegnaw` | `skullrat` |
  | Toimari | `warcaller` | `scavenger_leader` |
  | Parantajahiisi | `mender` | `scavenger_heal` |
  | KK-Tankki | `treadhulk` | `tank` |
  | Liekkari | `torchframe` | `flamer` |
  | Pakkasukko | `frost_adept` | `icemage` |
  | Pikkumato | `gritworm` | `worm_tiny` |
  | Mato | `delveworm` | `worm` |
  | Märkiäinen | `hexer` | `shaman` |
  | Tulihiisi | `stoker` | `miner_fire` |
  | Puistokemisti | `brewer` | `alchemist` |
  | Kolmisilmän apuri | `wrightling` | `boss_centipede_minion` |
  | Kolmisilmä | `deepwright` | `boss_centipede` |
  | Stevari | `keeper` | `necromancer_shop` |
  | Skoude | `wroth_keeper` | `necromancer_super` |
  | Lukki Minion | `weaver` (perks) | `lukki_minion` |
  | Sappitatti | `sprout` (perks) | `misc/perks/fungus` |
  | Copycat Spirit | `copycat_spirit` (perks) | `angry_ghost`: no name of its own in Noita, so ours stays |
  | Famished Spirit | `famished_spirit` (perks) | `hungry_ghost`: the same |

- **The boss at the bottom: the Deepwright** (`entity/Deepwright`; what it does in `engine/BossMind`, what it stands in
  `engine/BossRules`; for the hall around it `api/BossFight`). It follows Noita's last boss (section 9). It hangs over the
  thing everyone came for, works on it and can't be hurt, until that is taken. Then it does one thing after another at random: rings of
  orbs that no wall stops, a fountain of fire whose lumps split where they land, a helper (the Wrightling, a flying lantern
  with a torch that reaches three blocks), or it just comes closer. It goes to the middle of its hall for the first two and is behind a
  shield then. Closer than 4 blocks it leaves a blow behind that goes off after 27 ticks; past 44 blocks it follows; past 81 it
  digs itself out for good. In its last tenth its shutters break off and it only rushes and sprays. After the last hit it goes home and
  comes apart for two seconds. 1,210 health; shots do 30%, blasts 20%, fire 10%, blows and kicks double.
  - *A world with one direction more:* Noita's rings are flat, like everything there. Ours lie in the plane that holds the
    boss, you, and the horizon beside you, so a jump or a step down helps as well as a gap.
  - *Strength:* a number for what Noita's orbs add (health, resistances, more orbs, homing sparks from 2). Nothing gives
    any yet, so every fight is the plain one, with a shield that bursts after 12 shots. From 1 on the shield holds and
    sends an orb back for every shot.
  - *Minecraft's limit:* no entity can have more than 1,024 health. So it has 1,000 shares of its real health, and
    every hit is counted in shares (`Deepwright.health`).
  - *Left out:* turning players into something else (Noita: from 11 orbs), sparks that can be shot down, music of its own,
    the shaking screen.
- **The guardians of the rest rooms** (`entity/Guarding`, rules in `engine/Shield` and `engine/Chase`; for World
  `api/Guardians`: send, pacify, clear, and an event when one dies). Who damages a rest room gets the Keeper, and once three
  of those have been killed the Wroth Keeper. World decides when, where and which; here is what comes (section 9). Three
  seconds of whirling light, which nothing hurts, then it is there. Both fly, throw big orbs that bend towards you, and
  fire quick beads up close (within 4.5 blocks, 8 for the stronger one). Their shields stop shots from outside until they are worn
  down; blows, blasts and shots from within go through.
  - *The Wroth Keeper* has two shields and its orbs end in twelve splinters. Once it has seen you within 17 blocks (or you
    are within 5.5) it comes straight at you through everything, faster the further you are, and eats the blocks within 4.4
    blocks of it, but no unbreakable ones and none that hold something; `mob_griefing false` stops the eating.
  - *Numbers:* 600 and 900 health, 240 and 360 gold. A full shield stops 17 points of damage and one shot of any size; an empty
    one can stop something again after half a second, a quarter for the stronger one. That is our reading of the engine's description, not measured in Noita.
  - *A friend's shield* lets players' shots through. Pacified ones fight for the players.
- **Enemies with staffs** (`combat/Staffs`, filled in by `compat/StavesHooks`; `EnemyStaffGameTest`). Whoever has hands
  and a trade (Sapper, Scattergunner, Cinder and Storm Adept, Longshot, Rattler, Lobber, Pyrebearer, Warcaller, Torchframe, Frost
  Adept) takes a staff that lies in its
  way, holds it, and fires it in place of its own shot, with its own timing and the staff's mana and waits. One that has
  nothing left to cast is only carried. They leave it when they die, and drop it when kicked; then they need 3 s before
  they can pick one up again, a number of ours. Staffs lying in the descent count too (`EnemyHooks.addStaffPlace`), those
  for sale don't. `mob_griefing false` stops it. Whatever our enemies cause is the same on every difficulty.
- **Gold** (`gold/`, rules in `GoldRules`): every kill drops its worth, whoever made it; nuggets lie for 15 s and blink
  for the last 3; whoever touches one picks it up.
  **One shared purse** (your decision, 2026-12-30): "One shared purse. All gold goes into one purse that either of you can
  spend." A nugget counts once, everyone's display changes at that moment, and a price is paid whole or not at all, so two who buy in the
  same tick can't spend the same gold. It is saved with the world (`gold/PurseData`, rules in `engine/SharedPurse`), so joining, leaving,
  dying and being woken don't change it. A new run empties it once, and the end screens show what is in it. Players from an older
  world, where each had their own, bring that along once, when they first join; after a new run has started it is dropped. Perks about
  gold count once for each nugget or kill, by the run's one list of perks, and not once per player. Other mods use `api/Gold` (`get`, `add`, `spend`, `clear`).
- **How tough enemies are** (your decision, 2026-12-30): "Normal, host can raise. Starts at normal health; the host can turn it up for
  a world, bosses included." And then: "make sure the boss and regular enemy health types are separate options". `health/EnemyHealth`, rules in `engine/Toughness`; Noita has no such setting, as it has no second player.
  - *Two settings:* "Enemy health" and "Boss health", each 1x to 3x in quarters, 1x at first, saved with the world. Neither touches the other. The number of players never changes it.
  - *Who is a boss:* one flag on the kind, `EnemyType.boss()`; the Deepwright, who isn't in that list, says so itself. His helpers and
    the two guardians of the rest rooms are ordinary enemies: in Noita's files Kolmisilmä has the tag `boss`, Stevari and Skoude have
    only `necromancer_shop`, and the helper `boss_centipede_minion` (`entities/animals`, checked 2026-12-30).
  - *Who may change them:* the owner of an opened world, with cheats on or off, and nobody else there; on a server its operators. The others see it.
    The pause menu has a button for it, and there are the commands `/enemyhealth` and `/bosshealth`. Everyone is told when one changes.
  - *How:* nobody's health is raised. Each point of damage, and of healing, counts for that much less. So it holds at once
    for those already there, who keep their share of health; gold, calls for help, splitting and the boss's last tenth go by the
    same numbers as ever; and Minecraft's limit of 1,024 health doesn't matter. The same way the Delveworm of the last
    layer now really stands its 3,000, of which it had only 1,024 before.
  - *Not for friends:* whoever is on the players' side for good has normal health. Someone charmed for a while keeps what they had.
  - *Not covered:* a healing liquid from the materials mod gives an enemy the same share as at 1x, so three times the points at 3x.
- **Not in yet:** eating corpses, and corpses that stay.

## 3c. Levitation (in the game)

Hold jump to fly, as in Noita (section 9). The rules are plain Java in `staves/`, `rules/Flight`, with a self-test (33
checks, `./gradlew :staves:rulesSelfTest`); `rules/Levitation` puts them in the game.

- **Charge:** 3 seconds of rising. On the ground it fills in half a second; in the air it waits 0.65 s and then gives
  back 0.4 s each second, only while jump is let go. Every press costs at least 0.15 s, so tapping doesn't stretch it.
- **Speed:** 10 blocks a second up, reached in about a third of a second, also out of a long fall. In flight you steer
  as fast as you sprint. A full charge takes you about 31 blocks up. Minecraft's own jump stays, because it is as high as
  Noita's; a normal press is longer than a tick, so it already flies a little and goes 2 to 3 blocks up.
- **Where not:** in water and lava, on ladders, riding, gliding, and in Creative and Spectator, which keep their own
  flight.
- **Bar:** orange, under the health bar (`client/FlightHud`), red below a quarter. Sparks fall from the feet, and other
  players see them too.
- **Co-op:** a player's own client moves them, as always in Minecraft. The server keeps its own count from the jump key,
  corrects the client's, and stops the game from kicking people for floating only while that count says they fly.
- **For perks:** two player attributes, `arcana_staves:levitation_time` (seconds) and `arcana_staves:levitation_speed`
  (blocks a second), changed with attribute modifiers like walking speed; `Levitation.refill` gives charge back and
  `Levitation.isRising` tells who is flying. `/attribute @s arcana_staves:levitation_time base set 0` turns it off.
- **Our guesses, because Noita decides them in its compiled engine:** how fast the speed builds up, that nothing comes
  back while the key is held, and what exactly a tap costs.
- **Not in yet:** a sound while flying. Noita has a soft loop.

## 4. Staff models and skins

- Built-in tier models: axis-aligned boxes laid on the up-right diagonal (same orientation as vanilla tools), no
  element rotations, 25 to 47 parts each. Higher tiers add parts and an **animated gem** (vertical strip +
  `.png.mcmeta`). Specks of light in the crystal's colour fall off every tier's crystal, now and then a star.
- **Skins** are extra models drawn by you: a front and a side picture become a 3D model
  (`tools/drawing_to_model.py`, see `drawings/README.md`). A skin changes looks only. It is chosen with
  `/staff skin <name>` (stored as `custom_model_data`) and matched in the staff's item definition.
- The converter intersects the two silhouettes, so it reproduces exactly what both pictures show. It cannot invent
  hidden detail. A skin is capped at 400 parts.
- The hold pose ("display" transforms) was copied from memory of vanilla's handheld model. Check in game, adjust in
  Blockbench if needed.

## 5. Performance (mid-range gaming laptop)

- Light by design: no entities for bolts, particles scale with travel distance, a staff drops one speck every 2 ticks (about 13 in the air),
  bolt cap, no per-tick item edits, modest model part counts.
- Give Minecraft about 4 to 6 GB of heap (the launcher's JVM arguments) and leave the rest to the OS and shader pack.
  This is a suggestion, to be confirmed by profiling.
- The expensive parts later will be the **world** (section 7) and **materials physics**, not the staves. Budget
  them from the start: active region only, chunk-sized work slices per tick, and a profiler run per phase.

## 6. Pack roadmap

| Module | Purpose | Notes |
|---|---|---|
| `core` (later) | shared helpers, config, networking | split out when a second mod needs it |
| `staves` | staff and spell engine, 3D models, skins | Phase 1 done (uncompiled glue) |
| `materials` | liquids, gases, fire, destructible terrain | falling-sand style, see 7 |
| `world` | "Descent": the seeded, Noita-like dimension | all seven layers, rest rooms and shops built, see 7 |
| `bestiary` | enemies and bosses | start with reskinned vanilla mobs, then custom |
| `perks` | perks, shops, altars, progression per run | |

Co-op is plain Minecraft multiplayer (LAN or a small server). Bolts never hurt players unless
`FRIENDLY_FIRE` is turned on.

### Staves phases

1. **Done:** engine, tiers, projectile/modifier/multicast/trigger spells, commands, models, skins.
2. HUD (mana and cooldown bar via `HudElementRegistry`), spell-arranging GUI, spell items you find or buy.
3. Area, utility and summon spells. Shuffle staves. Always-cast spells.

## 7. The Noita map in Minecraft: how hard, and the plan

- **Biome stack and per-run seeds: feasible.** A custom dimension with a fixed vertical order of biomes whose
  contents (rooms, hazards, loot, secrets, enemy placement) are randomised from the run seed. Shared by both
  players because the server holds the seed. Per-run means a new world/dimension per run, started with a command.
- **Enemies, easter eggs and bosses: feasible**, as content work. Start by reskinning vanilla mobs with new
  behaviour, then add custom entities and models.
- **The hard part: falling-sand physics** (every pixel a material: sand, water, oil, lava, gas, fire,
  explosions that dig). Minecraft's blocks are 1 m cubes, so this means a cellular automaton over blocks in an
  **active region around players**, with a strict per-tick budget. It will not match Noita's pixel-level feel.
  **Do an early vertical-slice prototype** before committing: one cave with sand and water in a 3D box, measure
  ticks per second with two players. If it holds, the rest of the plan stands.
- Terrain should be generated as a 2.5D-friendly world (wide caves, limited depth) so the "side-on" Noita
  layout stays readable in 3D.

### Materials prototype: measurement (M5)

**Proposal: go** (go / adjust / rethink, by the rules in `PHASE1_PLAN.md` M5), with the limits as they are: 2 ms and
4,096 block writes per tick, radius 48, rooms about 16 deep. The rule for "go" is a server tick under 25 ms with two
players; the biggest box costs about 1 ms on average and stayed under 4 ms, with one player (the worst single tick of any box was 14 ms). What two players and a
normal play session do to the frame rate still has to be seen (M6); if it drops, `/arcana sim writes 2048` halves the
work for clients and only makes the biggest spills slower.

In the real game, 2026-12-28, dev PC: `./gradlew :gamecheck:runClientCheck -Pscenario=materials_boxes`, whole pack loaded, one
player, four runs of each box, all at rest at the end. Other Gradle builds may have been running on the PC.

| Box | Seconds | Server tick ms avg / p95 / max | Sim ms avg / p95 / max | World ms avg / p95 / max | Writes/tick avg / max | Packets/tick avg / max | Speed |
|---|---|---|---|---|---|---|---|
| layers 24, run 1 | 5 | 0.82 / 1.17 / 1.99 | 0.12 / 0.42 / 0.50 | 0.07 / 0.19 / 0.87 | 381 / 2784 | 1.5 / 4 | 100% |
| layers 24, run 2 | 4 | 1.07 / 1.87 / 2.76 | 0.16 / 0.48 / 0.72 | 0.09 / 0.25 / 1.59 | 420 / 2747 | 1.6 / 8 | 100% |
| layers 24, run 3 | 5 | 1.23 / 2.23 / 4.97 | 0.18 / 0.78 / 1.53 | 0.13 / 0.51 / 2.23 | 368 / 2807 | 1.4 / 4 | 100% |
| layers 48, run 1 | 9 | 0.92 / 1.79 / 2.53 | 0.31 / 1.05 / 1.62 | 0.07 / 0.17 / 0.27 | 1363 / 4112 | 5.1 / 20 | 93% |
| layers 48, run 2 | 8 | 1.08 / 2.10 / 2.56 | 0.36 / 1.16 / 1.44 | 0.08 / 0.19 / 0.47 | 1526 / 4117 | 5.7 / 20 | 92% |
| layers 48, run 3 | 8 | 1.57 / 2.73 / 3.91 | 0.40 / 1.31 / 1.59 | 0.12 / 0.28 / 0.67 | 1552 / 4120 | 5.7 / 20 | 91% |
| layers 64, run 1 | 14 | 0.94 / 1.84 / 2.56 | 0.39 / 1.18 / 1.97 | 0.07 / 0.16 / 0.21 | 2045 / 4124 | 7.5 / 23 | 75% |
| layers 64, run 2 | 13 | 1.05 / 1.90 / 2.87 | 0.44 / 1.26 / 2.04 | 0.08 / 0.17 / 0.33 | 2157 / 4124 | 8.0 / 24 | 74% |
| layers 64, run 3 | 13 | 1.15 / 2.11 / 2.90 | 0.42 / 1.29 / 2.04 | 0.10 / 0.23 / 0.70 | 2090 / 4124 | 7.7 / 27 | 74% |
| layers 24, run 4 | 4 | 1.67 / 3.06 / 5.94 | 0.24 / 0.77 / 1.83 | 0.16 / 0.60 / 2.21 | 434 / 2829 | 1.6 / 4 | 100% |
| layers 48, run 4 | 9 | 1.82 / 3.66 / 14.02 | 0.50 / 1.74 / 2.08 | 0.14 / 0.38 / 2.80 | 1490 / 4115 | 5.4 / 19 | 92% |
| layers 64, run 4 | 14 | 1.24 / 2.73 / 3.87 | 0.47 / 1.40 / 2.02 | 0.10 / 0.23 / 0.38 | 2015 / 4126 | 7.5 / 24 | 75% |

Run 4 is from 2026-12-29, with fill levels in. Run 3 is from later the same day, with stains, bleeding and loose ground in, and with the enemies, the descent and more
spells in the pack: the materials cost the same as before, the rest of the tick a little more.

The frame rate is left out: the scripted client runs its ticks in step with the test, so its number means nothing.

Server side only, measured 2026-12-27 on the dev PC with the headless load check (`-Parcana.measure`): one fake player,
nothing else going on, default limits (2 ms and 4,096 block writes per tick), rooms 16 deep. "Speed" is how much of full
speed the materials kept; the limits slow them down, not the server.

| Box | Sim ms avg / p95 / max | World ms avg / p95 / max | Writes/tick avg / max | Speed |
|---|---|---|---|---|
| layers 24 | 0.23 / 0.67 / 4.50 | 0.09 / 0.36 / 0.57 | 357 / 2801 | 100% |
| layers 48 | 0.34 / 1.13 / 1.49 | 0.06 / 0.19 / 0.89 | 1496 / 4119 | 92% |
| layers 64 | 0.40 / 1.24 / 2.01 | 0.06 / 0.16 / 0.29 | 2071 / 4127 | 75% |
| water 64 | 0.41 / 1.27 / 2.44 | 0.02 / 0.05 / 0.67 | 454 / 4114 | 99% |
| fire 64 | 0.18 / 1.26 / 1.97 | 0.03 / 0.14 / 0.94 | 664 / 4106 | 98% |
| lava 64 | 0.43 / 1.44 / 2.01 | 0.03 / 0.09 / 0.45 | 529 / 4106 | 99% |
| layers 64 cube | 0.63 / 2.00 / 2.45 | 0.12 / 0.18 / 4.51 | 3846 / 4127 | 16% |

With fill levels, measured again the same way on 2026-12-29 (30 s each). Water stays awake about twice as long, because it
goes on levelling out; everything stays within the limits:

| Box | Sim ms avg / p95 / max | World ms avg / p95 / max | Writes/tick avg / max | Speed |
|---|---|---|---|---|
| layers 24 | 0.03 / 0.16 / 1.34 | 0.02 / 0.07 / 0.96 | 60 / 2793 | 100% |
| layers 48 | 0.28 / 1.09 / 16.62 | 0.06 / 0.20 / 1.33 | 583 / 4109 | 97% |
| layers 64 | 0.38 / 1.45 / 2.82 | 0.07 / 0.20 / 2.38 | 1035 / 4126 | 88% |
| water 64 | 0.87 / 1.94 / 17.11 | 0.06 / 0.12 / 3.80 | 449 / 4115 | 99% |
| fire 64 | 0.39 / 1.37 / 3.48 | 0.09 / 0.22 / 4.77 | 1058 / 4107 | 98% |
| lava 64 | 0.78 / 2.03 / 11.80 | 0.14 / 0.17 / 41.31 | 554 / 4113 | 98% |
| layers 64 cube | 0.80 / 2.02 / 6.17 | 0.16 / 0.28 / 6.01 | 3843 / 4127 | 14% |
| water 64 cube | 1.74 / 2.39 / 28.30 | 0.19 / 0.41 / 9.10 | 1589 / 4121 | 45% |

So the write cap, not the simulation, is what slows big scenes. Full cubes gave single slow ticks (up to 134 ms) in one
run out of two; in the second run the only slow tick inside a run was a garbage collection pause (13 ms).

**Still not answered:** what thousands of changed blocks per tick do to a client's frame rate in normal play, and what two
real players cost.

How to measure that by hand (new Creative superflat world, windowed, same render distance every time):

1. `/arcana testbox 24`, then 48 and 64; stay close, keep looking at the box, wait for the result row.
2. The same at 48 with `sand`, `water`, `fire` and `lava`, and `/arcana testbox 64 layers cube` as the stress test.
3. If the frame rate drops, repeat the worst one with `/arcana sim writes 2048`; if it doesn't, with `8192`.
4. All of step 1 again with a second player in the world, standing next to you.
5. Copy the rows from `arcana-materials-results.md` in the game folder to the table above.

Keep in mind when judging: nothing gives off light; blocks that aren't full cubes (slabs, plants) count as walls.

### Materials and stains as built (2026-12-28, `materials/`)

What Noita does is in section 9; this is ours. Twenty-one materials, with the pairs that react in one table
(`sim/Reaction`): each pair has a chance and what both sides become, as in Noita's material file.

| Ours | In Noita | What it does here |
|---|---|---|
| Blood | blood | puts out fire, cools molten rock; stains |
| Blight Sludge | toxic sludge | puts out fire; water slowly turns it into water; molten rock makes Blighted Rock and Blight Gas of it |
| Acid | acid | eats full blocks of the world, sand, powder, rock and wet things, leaving Acid Fumes; not glass, containers, unbreakable blocks, oil or molten rock. A block of it eats a few blocks, then it's gone |
| Acid Fumes | flammable gas | harmless, but burns |
| Black Powder | gunpowder | always catches; goes off cell by cell, hurts and pushes who is within 2.5 blocks, cracks a little of the ground |
| Ooze | slime | thick and slow; puts out fire and goes with it; water washes it away |
| Spirits | whiskey (`alcohol`) | burns off fast; dissolves ooze; goes to the head |
| Venom | poison | puts out fire; turns blood to ooze; molten rock makes the same of it as of sludge |
| Loose Coal | coal | catches slowly, and embers creep through a heap of it for long |
| Loose Snow | snow | lies on water; fire melts it to water and goes out |

**Fill levels** (2026-12-29, `sim/Cells`, block property `fill`). A cell of a liquid holds one to eight eighths of a
block. Liquid tops up the same liquid below it, then shares with emptier cells beside it until they differ by an eighth
at most: pools end flat, and one block on open floor is a puddle an eighth high. There is no pressure, as in Noita, so
it doesn't rise on the other side of a wall. Reactions go by how much there is: a thin film of acid or molten rock does
only its share of what a full block would, and every second block acid eats costs it an eighth, so a level pool of it eats
about as much as a heap: five to seven blocks for each of its own. `ModBlocks.cell(state)` says how full a block is.

**Touching materials** (`sim/Contact`, points a second for a body at least half in it; players have 100): acid 30, molten rock
20 and it sets you alight, Blight Gas 6, Blighted Rock 5, sludge in your clothes 2.5. Damage types
`arcana_materials:acid`, `molten_rock`, `blight`, `black_powder`; the last counts as an explosion.

**Stains** (`sim/Stains`; `world/StainEffects` is what other mods use). Every creature has them, not only players. They
count from 20% cover on, wash each other off, drop off in 15 s on the move and 45 s standing still, and fire dries them.

| Stain | From | Effect |
|---|---|---|
| Soaked | water | can't burn |
| Oily | oil | slides; once alight, burns until the oil is gone |
| Bloodied | blood | can't burn; 5% more critical hits (**not connected yet**: `staves` has to add `BLOODIED_CRIT_CHANCE`) |
| Oozy | ooze | can't burn; up to 35% slower on foot |
| Blighted | sludge | can't burn; loses health |
| Tipsy | spirits | the view sways; burns off in no time |
| Envenomed | venom | can't burn; loses health twice as fast as from sludge |

Whoever burns also lights the oil, powder or fumes they walk through. The icons are on the right (`client/StainHud`).
`/arcana stain <stain> [percent]` and `/arcana stain clean` are for trying it.

**For perks:** `StainEffects.of(creature).any()` (is anyone stained: Stainless Armour), attribute
`arcana_materials:stain_drying` (Repelling Cape), damage type `arcana_materials:blight` (Toxic Immunity),
`StainEffects.splash` and `clean`.

**Bleeding** (`world/Bleeding`). A hurt creature drops what it bleeds: mostly drops that fade, a little of it real
(drops of one to three eighths, about one and a half blocks over the whole life of a body as big as yours, half as much again when it dies), and it
stains whoever is within 1.5 blocks. What a kind bleeds is an entity type tag, `arcana_materials:bleeds/<block>`: blood for
players and four of the first five enemies, molten rock for the Cinder Adept. What is in its veins doesn't hurt a
creature from outside either, and cooled rock that would smother someone breaks instead (our own rule; what Noita does
with a creature caught in cooling lava is not checked). Fire, poison and the like draw no blood (damage type tag `draws_no_blood`).
`Bleeding.change` is for perks such as Slime Blood.

**Loose ground** (`world/Loose`). Holds for every explosion and every block a spell breaks, whichever mod it comes from.
- Of the ground a blast breaks, 15% (at most 96 blocks) flies off and lands loose: Loose Earth from soft ground, Rubble
  from stone, Loose Sand from sand, nothing from wood, glass and lamps. Of what a digging bolt breaks, 4% stays.
- Blasts destroy no liquid: two in five blocks of it splash away, the rest stays. Half of a powder is gone.
- What burns catches fire in a blast. `Loose.light` does the same for a fire bolt; no spell calls it yet.

**Pools:** `Pools.pour(level, at, Material.WATER, 60)` pours a liquid out at a free block. It runs down to the lowest
ground near there and fills the hollow layer by layer, flat and lying still from the start. It returns how many blocks it
used, 0 on open ground. It works while chunks are being made as well. To try it: `/arcana pool <liquid> [blocks]`.

**Placing and spraying:** `Spray.place(level, at, material, blocks)` puts down a ball of a material, `Spray.spray(level,
from, way, spread, reach, material, blocks)` throws it along a direction. For spells, flasks and the like. Block tags
`arcana_materials:liquids`, `powders` and `gases` say what is what.

**Flasks** (2026-12-29, `flask/`, rules in `sim/Flask` and `sim/Stomach`). Used as in Noita:
- **Fill:** held in a liquid, or lying in one, a flask takes it in by itself, up to ten blocks. Different liquids share
  it, react in it, and come out in the proportion they are in.
- **Attack button:** sprays, six blocks far; a full flask lasts four seconds. Creatures in the stream get stained.
- **Use button:** throws it. It breaks where it lands, and everything in it is there.
- **Sneak and use:** drinks, five eighths of a block a gulp. In Noita that is a click in the inventory; we have no
  such screen while playing. A stomach holds seven and a half flasks and empties by itself; more than that hurts.
  Acid, venom, sludge and oil poison, oil and ooze make sick, spirits make drunk, molten rock burns from the inside.
- **For other mods:** `FlaskItem.full(material)`, `FlaskItem.found(random)` (what lies about in the world),
  `Drinking.onDrink(...)` (a perk that heals with blood), `Flasks.shatter`. By command:
  `/give @s arcana_materials:flask[arcana_materials:contents={oil:80}]`.
- **Left out for now:** explosions of what reacts inside, leaking when shot, flasks breaking in molten rock.

Measured again with 35 materials (2026-12-30, real client, one player, box of layers 24/48/64 wide): server ticks 0.75, 0.96
and 1.09 ms on average, 3.2 ms at worst. The limits hold.

**Pouches** (2026-12-30, the same item class) are flasks for powders: fifteen blocks, whole blocks only, twice as quick to
fill and to empty. Stand on or in loose powder with one in the hand and it fills. The use button tosses it; it lands
whole. Nothing reacts in one and nobody eats from it. `FlaskItem.found` gives a pouch once in fourteen, two thirds full.

**Magic liquids** (2026-12-30, rules in `sim/Power`, `sim/Stain`, `sim/Stomach`, `sim/Reaction`; effects in
`world/Powers`). A stain works for as long as it covers a fifth of you, a drink for some seconds a gulp. The kinds and
what they do are Noita's (section 9); names, looks and numbers are ours:

| Liquid | On the skin, or drunk | For an enemy | Runs off |
|---|---|---|---|
| Skipwater | lands 6 to 24 blocks away, every 7 s on average | the same | fast |
| Wrathbrew | deals twice the damage | also, and turns on its friends now and then | normal |
| Kindred Dew | nothing | fights for the players | only washes off |
| Veilwater | no enemy goes for you, unless you wear another stain too. Drunk: only sick | the same | normal |
| Muddlebrew | all directions are swapped | staggers, and changes sides now and then | fast |
| Quickwater | walks 80% faster | the same | normal |
| Featherwater | rises 75% faster | nothing | normal |
| Galewater | both of the two before | the first | slow |
| Wardglaze | nothing hurts. Drunk: only sick | the same | fast |
| Glimmerwater | all staffs charge four times as fast | nothing | fast |
| Mending Balm | 3 points of health a second | the same | fast |
| Wanebrew | takes half as much damage again | the same | normal |

- **With each other:** muddlebrew + wrathbrew = kindred dew; quickwater + featherwater = galewater; muddlebrew + Copper
  Dust = featherwater; glimmerwater turns water into itself; veilwater thins out to water; skipwater goes up in flames
  with glimmerwater or muddlebrew; wanebrew spoils wrathbrew, featherwater, glimmerwater and wardglaze, and feeds on acid
  fumes; quickwater, featherwater, galewater and wanebrew burn off ooze. Molten rock cools on most and boils the rest away.
- **Cleansing Salt**, a powder, turns every liquid that isn't clean into water, magic, blood, oil and acid included, and
  is not used up. On mending balm and molten rock it turns into black powder.
- **Found flasks** (`Flask.found`): Noita's odds. Three in four are magic, nine kinds all as likely; of those 3 in 1000
  are wanebrew and 1 in 2000 mending balm. Galewater only comes from mixing. Of the pouches, three in four hold copper
  dust or cleansing salt, the rest sand, loose earth, snow, coal or black powder.
- **For other mods:** `Powers.has(creature, Power.VEIL)`, `StainEffects.splash(creature, Stain.WARDED, 1.0)`.
- **Left out, as we lack what it needs:** both liquids that turn you into another creature (there is nothing to turn
  into), the one that calls worms, unstable gunpowder, liquid fire, freezing liquid, steady teleportation (it only
  comes from mixing), and the pouches' silver, gold, brass, bone and fungus.

**Electricity** (2026-12-30, rules in `sim/Current` and `sim/Contact`, `world/Shocks`). A discharge that meets metal or a
liquid runs on through it from block to block, in threads that branch now and then, until its energy is spent: 240 blocks
for a stroke of lightning, 60 for something that only carries a charge. So a beam or a wire carries it far, and in a wide
pool it stays around where it went in. For a third of a second each block it went through is dangerous: 5 points, and
whoever it is can't move for two thirds of a second. After that they can be hurt again but not held for one and a half
seconds, so there is a way out. It spares nobody: not its caster, not their friends, only what nothing can hurt.
- **What conducts:** all our liquids but oil, Copper Dust, Minecraft's water, and the blocks in the tag
  `arcana_materials:conducts` (Minecraft's metal blocks, and the metal of the descent's layers).
- **What starts it:** the staffs' lightning (Thunder Strike, Loose Lightning, Thunderhead, Thunder Burst, Storm Field, the
  zaps some modifiers throw), any bolt with an electric charge, the sparking torch if you stand in water, the Storm
  Adept's orbs, and the Storm Adept itself in whatever it stands in, which does nothing to it. Plain spark bolts don't.
- **For other mods:** `Shocks.near(level, at, radius, energy, whose)` for something charged that is here,
  `Shocks.along(level, from, to, energy, whose)` for something that flew, `Shocks.shock(level, creature, whose)` for one
  creature. Damage type `arcana_materials:shock`: whoever is safe from that isn't held either. To try it: `/arcana spark`.
- **Bounded:** at most 24 discharges at a time in a dimension, 480 blocks a tick between them (800 with new ones), and none
  starts where one is running. Measured on 2026-12-30 with two players in a pool 41 by 40, both giving off discharges all the
  time: 0.24 ms a tick, 4 ms in the worst one; the whole server 1.7 ms a tick, 2.9 in 95 of 100.

**Swimming** (2026-12-30, rules in `sim/Swim`, `world/Swimming`). As in Noita every liquid slows alike, thick or thin: from
two fifths of the body under, wading is 85% as fast as walking and swimming 40% as fast as flying; a puddle slows
nobody. Whoever does nothing rises and floats with their head out, whoever sneaks dives. Mages hover, other enemies sink and walk
along the bottom, so that they can still find their way. A liquid that runs off carries whoever is in it, the steeper the
faster, up to about two and a half blocks a second when afloat (seen in the game: 2.5 blocks in four seconds on a gentle one); a level pool carries nobody. It also breaks a fall.
Levitation works in it, only slower. **Ours alone:** against an edge you get out without jumping, as in Minecraft's water,
unless you stand in the shallows (one block deep, for a player).
A player's own game works it out for them, from the blocks alone. For other mods: `Swimming.share(creature)`, how much of
someone is under, on both sides.

**Cold** (2026-12-30, rules in `sim/Material.frozen`/`thawed` and `sim/Reaction`, `world/Cold`). Water, blood, sludge, acid, venom and ooze
freeze, each to its own ice, which melts back into what it was; molten rock turns to rock for good and flames go out.
Oil, strong drink and magic liquids never freeze. Fire melts ice (a flame a block) and molten rock melts it and then cools in the
water. Clear ice, that of plain water, also melts by itself where air touches it, within a minute or two, on Minecraft's random
ticks, so it costs the simulation nothing; the others wait for heat. Ice is slippery; frozen sludge and acid still hurt to
touch. A film of water makes a block of ice only as often as it is full, so freezing makes no water. **Rimeblood**, what the
Rimeskull bleeds, freezes the water it touches, hurts, and boils off into cold mist. What makes cold: the Rime Field, bolts
and blasts of frost, frost balls and ice shards of enemies, and what the Frost
Adept has around it, which still makes Minecraft's ice of everything (`bestiary`, `entity/Frost`); that melts
like ours. **Ours alone:** where a
creature stands the liquid stays liquid, as a whole block of ice around someone would wall them in; ice and water leave each other alone
(in Noita both melting and freezing over happen there, slowly). For other mods: `Cold.around(level, at, radius)`, up to 8
blocks; it looks at 12,000 blocks and changes 768 a tick at most.

**Glue, cement and gold** (2026-12-30, rules in `sim/Reaction.building`). *Glue* hardly runs, carries no electricity, holds whoever
has any of it on them (about a third of walking, half a hop; levitating too), and burns fast, much of it to blight gas. *Wet
cement* is thick and stays in a heap, and sets only where it lies: at the air, in water, which it uses up, against what has set already, and at once in fire.
A heap takes a few seconds, a flat face about fifteen; sealed in it keeps. Of a thin film a block remains as often as it was full, so there is
never more than was poured. *Gold dust* is the heaviest powder, conducts, and goes into the purse of the player who touches it, 10 a block.
Acid eats cement and gold, molten rock bakes cement to rock. **Ours alone:** glue and cement don't cling to ceilings, and
the worth of gold dust. For spells, by block name as always: `glue`, `wet_cement` (a splash each), `gold_dust` (`Matter.How.TURN`).

**Not in yet:** drowning, corpses, liquid fire, vapour over spirits and
venom.

### The descent as built (2026-12-28, `world/`)

- **Shape:** a dimension of its own (`arcana_world:descent`). From the top: a starting gully with a cave mouth, then
  seven layers, each followed by a rest room, and the bottom of the run (below). Order and sizes never change; the caves,
  what is in them and the shops come from the run's seed. Each run is 160 by 64 blocks, so it reads from the side. The
  rim can't be broken. All rooms of a layer hang together, so nobody has to dig. The dimension is 1152 blocks high.
- **The layers** (`engine/LayerStyle`, enemies in `engine/EnemyTable`), each 40 blocks high for every cell it has in Noita:

  | Layer | In Noita | Height | Look and shape | Who is there |
  |---|---|---|---|---|
  | The Old Diggings | mines | 80 | brown earth, timber props | shamblers, some of everything |
  | The Cinder Pits | coal pits | 80 | dark beds of rock, coal, embers | vermin, bats, fire insects; more gunners and adepts |
  | The Rime Caverns | snowy depths | 120 | snow and lit ice, tall caves, wide falls | rodents in packs, raiders with guns and grenades, ice skulls, a snow giant, casters; few empty places |
  | The Raiders' Hold | the base | 80 | plated square rooms close together | raiders of every kind in groups, nearly everywhere |
  | The Rootwild | jungle | 120 | moss, trunks, glowing flowers; the most open | a third is empty, then flies, thorn flowers and bloats |
  | The Brass Works | vault | 120 | brass rooms with glowing vats | shamblers and their burning kin, acid bloats, casters, raiders |
  | The Silent Halls | temple | 160 | long dark halls, gilded; rock too hard for Digging Bolt | casters, bats, rodents alive and dead, burning skulls; no raiders |

- **Where you are** is shown when you enter another area (`engine/Area`); all rest rooms count as one, as in Noita.
- **Arriving in a layer** you face the way the cave goes on furthest (`Runs.lookAround`).
- **Hearts in the caves:** one or two in most layers. They add 20 to your maximum health and don't heal; each player gets
  their own. The heart of a rest room adds 8 and heals to full.
- **Runs:** a new Minecraft world starts its first run by itself, later ones start from the screen at the end of a run
  ("Starting and joining" below). For testing `/descent new` starts one at any time. A run begins for everyone online: empty hands, two starting staffs (spark bolts and
  bombs), full health, new perks. No new Minecraft world is needed for it; the first run uses the world's own seed.
- **Where runs lie** (`engine/Descent`): each has a strip of the dimension to itself, 1,024 blocks from the next along z.
  Along x lie its parallel worlds, 192 blocks from one to the next: the main one is number 0, those to the left count
  down from -1, those to the right up from 1. The main one has the run's own seed, the others one mixed from it and their
  number. See "Parallel worlds" below.
- **Way down:** two glowing pools near the bottom of a layer take whoever steps in to the rest room.
- **Rest room:** laid out as Noita's, see "Rest rooms" below. The heart and the font work once for
  each player. The room is made when the first player arrives. Once somebody has left and nobody is in it or above it,
  the way out falls shut and what was left is gone.
- **A staff's spells** can only be changed in rest rooms while in the descent (`rest/StaffEditing`); in other dimensions,
  where we test, anywhere. Staffs themselves are picked up, dropped and swapped anywhere, as in Noita.
- **Shop:** a coin decides between ten spells and five staffs; one offer is at half price; deeper shops ask more. Same
  seed, same shop. You pay with the gold that kills drop (`bestiary`, `api/Gold`), for perk rerolls too; every run
  starts with none.
- **Layers:** spots get enemies or a staff on a pedestal when a player first comes within 40 blocks, each once in a run,
  fuller towards the bottom of a layer. Tables: `engine/EnemyTable`.
- **Staffs lying around** are taken with the use key; with full hands they change places with what you hold.
- **Flasks** (2026-12-29) stand on pedestals like staffs, full of a random liquid (`FlaskItem.found`): about five in the first
  layer, four in the third, one or two in the others and hardly any in the second (`LayerPlan.FLASK_CHANCE`).
- **Raiders' leaders and helpers, and the Frost Adept** (2026-12-29): Treadhulks from the third layer to the sixth but not
  in the Rootwild, Warcallers in layers 3 to 5, Menders in 4 to 6, Torchframes in 5 and 6, Frost Adepts only in the third. All rare.
- **Tougher further down** (2026-12-30): every enemy gets the health its kind has in its layer (`bestiary`, `engine/Depth`).
- **Spells** you buy are loose spells of the staves mod, 16 at most; with no room left the shop keeps the spell and the
  gold stays yours. In the descent the staff screen only offers spells you own; in other dimensions, where we test, all.
- **Staffs** come from the staves mod's generator (section 3) by depth.
- **Not built:** see "What still differs from Noita's world" below.

### Rest rooms (2026-12-30; `engine/RestRoom`, `rest/`, `run/Gods`, `run/WormCrystals`)

One block is ten of Noita's pixels; the room is 100 blocks long and 22 wide. What Noita has is in section 9.

- **From left to right:** the ruined end with a dip, where you arrive; two deep pools with a pedestal between them; on it the
  heart, the Waking Stone and the spell font; the shop, a step lower, spells in two rows, the second on the wall above the
  first; a slope down to the domed room with the perk altar; its two ledges, the reroll stone on the right one; the way up,
  nine blocks, to a ledge on top of the wall; behind it the shaft, 22 blocks down, into the next layer.
- **The way up** works for everyone: a full flight carries 30 blocks and comes back within half a second on the ground.
- **The water** is the materials mod's: it puts out fire, washes stains off and fills flasks.
- **The worm crystal** stands in a closed chamber under the shop, behind loose bricks that a digging spell opens from the second
  pool. It reaches 58 blocks (`WormCrystals.near`). Broken, it says so if a player is within 24 blocks. While it is
  whole, worms turn away from it (`WormHooks.addHaven`). That they eat the bricks once it is gone isn't built: blocks that hard still stop them.
- **What breaks the building:** Light Chisel, Last Dawn and Hallowed Colossus (block tag `hard_rock`), acid, and the Wroth
  Keeper. The altar, the reroll stone, the Waking Stone, the pedestal and the bottom three layers of blocks hold
  against everything, so nobody skips a layer or loses what the room is for.
- **The gods watch** a shell of bricks deep in the walls (`RestRoom.watched`), whoever breaks it, until the room has closed.
  In 2D Noita needs only lines above, below and at the ends; the front and back walls are ours. As there, the
  passage up to the ledge isn't watched. Every watched brick is looked at twice a second while someone is near.
  - The first damage of a run: "You have angered the Gods", a roar, a shaking screen, and a guardian above the altar at once.
  - From then on one waits above the altar of every rest room. Damaging another room brings the message but no second one.
  - The shake is `Shake` in the staves mod: the picture jumps up, down and sideways for about a second and never leans. Every
    explosion shakes too, by its size and distance (`ScreenShake`), and the two giant blasts. Strengths are on Noita's scale: 150 for
    the gods, 50 when they are enraged, up to 60 for blasts. How long one lasts is in Noita's engine, so that is our choice.
    Minecraft's option "Distortion Effects" turns it down or off.
  - Once per rest room. After three dead Keepers the harsher message, and the Wroth Keeper comes instead. At the third death and
    each later one "The Gods are enraged". The Wroth Keeper's own death isn't counted.
  - With Peace with Gods (perk id `peace_with_gods`, `Gods.PEACE`; ours is called Quiet Heavens): the mild message, nobody comes, nobody waits,
    and those that are here change sides.
  - All of it is saved with the run and gone with the next.
- **Statues:** two hooded figures of our own, three blocks high, one with a staff near the entrance, one with a globe before the
  exit. Each looks into the room. They break as one piece. Noita's third, green one belongs to its curse of greed, which we don't have.
- **A run saved before this** has the old rooms in its land and can't go on: the first player to join starts a new one
  (`RunState.isOutdated`).
- **Not as in Noita:** the Waking Stone (Noita has a place there where its second player comes back), the room closes only when the last player
  has left, so nobody is hurt by the collapse, and enemies are thrown out of it. Rubble lies in fixed places.

### What still differs from Noita's world (2026-12-30)

Biggest first. Small: one step. Medium: several steps, one chat. Large: a task of its own, usually with other chats.

| # | In Noita | With us | Work |
|---|---|---|---|
| 1 | **Areas beside the main way.** Left and right of the seven layers lie more than a dozen others, each with its own look, enemies and loot: a lake of lava, fungus caves, a spiders' lair, frozen and sandy caves, a power plant, a wizards' den, a cave of wands... You can walk past rest rooms through some of them | none: every layer ends in a wall, behind it the parallel world | Large, area by area. Needs wider worlds (2) first |
| 2 | **Width.** A layer is 5 to 11 map cells wide, 200 to over 400 blocks at our scale | 160 blocks for all, the lower ones a third of what they should be | Medium: sizes and distances are in one place, but memory, time to make chunks and the distance between parallel worlds must be measured again |
| 3 | **The surface.** A mountain with a hall inside, trees and weather; a lake to the left, snow behind it; a desert with a pyramid to the right; islands in the sky | a gully with a cave mouth | Large. A mountain with the hall alone: medium |
| 4 | **Orbs, the other endings, New Game+.** Eleven orbs in far corners give spells and health, make the boss stronger and decide how a run can end | one ending, no orbs | Large. **Waits for your decision** which endings we want |
| 5 | **Hand-made places in the layers:** tanks, laboratories, altars, bunk rooms, puzzles, cave-ins, statues, traps, shops with a few things | rooms of one kind per layer, with props of the layer's blocks | Large in all, but in small pieces: each kind of place is small once the first is in |
| 6 | **Materials in the caves:** water, oil, sludge, acid, molten rock, gunpowder, coal, snow and gas nearly everywhere; most fights are fought with them | the bottom's lava, the rest rooms' water and flasks | Medium: `Pools.pour` is there; which layer gets what, and what it costs in play, with the Materials chat |
| 7 | **Chests.** Where a heart can be, a chest is a little likelier than a heart: gold, flasks, spells, staffs, bombs; rarely a great chest, or one that bites | hearts only | Medium; the biting one belongs to the bestiary |
| 8 | **Bosses to the side,** about ten, most in side areas, with things only they drop | only the one at the bottom | Large each; mostly the bestiary, after 1 |
| 9 | **Secrets:** rooms closed in rock, essences, an alchemist's laboratory, musical boxes, a tower of ten floors, eyes that open the way to other places | none | Large in all; most depend on 1 and 3 |
| 10 | **Areas with a twist.** In each run one area in ten (the mines one in five) is different: damp, hot, frozen, overgrown, low gravity, full of holes, haunted, with veins of gold... | always the same | Medium; damp, hot and holes are small once 6 is in |
| 11 | **Stealing:** goods that get out of the shop's area, by whatever means, cost nothing any more (`stealable` of `ItemCostComponent`) | goods can't be moved without paying | Small to medium: needs something that moves them |
| 12 | **The pool under a way down** is a liquid; without it the way down stops working | always works | Small, but a run could get stuck; to be decided |
| 13 | **The rest room when you leave** falls in bit by bit, its lights go out, and whoever stays is hurt | it closes at once behind the last one | Small. Hurting who stays doesn't fit two players |
| 14 | **Enemies get into rest rooms** if they find the way (to be looked at in the game) | thrown out | Small |
| 15 | **Fish in the pools,** one for each orb found; the picture of a staff's shot in the workshop | none | Small; the fish wait for 4 |
| 16 | **The last hall** holds trophies for special feats | empty but for the machine | Small, after 4 |

**A suggestion for the order:** 6 and 7 change every minute of play and need nothing else; then 2, then the first areas of 1.

### The bottom and the end of a won run (2026-12-30; `engine/Bottom`, `run/Ending`)

What Noita does there is in section 9.

- **The Ember Causeway:** the last rest room's shaft drops you about 50 blocks onto a bridge over a lake of lava. It rises to
  a roofed platform with lava lying on the roof. The Deepwright (`bestiary`, `api/BossFight`) hangs there asleep and can't be
  hurt; the Quintessence stands on a plinth below it.
- **Taking the Quintessence** wakes the boss. Two holes open in the roof, through which the lava pours down, and a piece of
  the bridge falls, so the way back is hard.
- **The Quintessence can't be lost.** When whoever carries it dies, leaves or throws it away, it turns up again behind the
  plinth, or in the last chamber if everyone alive is there. Noita has one player and doesn't need this.
- **Beating the boss** opens a pool in the middle of the platform after three seconds (`PORTAL_TICKS`). It leads to the
  **Last Chamber**, a long hall below the lava. A thousand gold lies there, which counts on the last screen.
- **Winning:** carry the Quintessence up the steps to within three blocks of the machine there, the Athanor. Gold spreads
  from it over the whole hall for four and a half seconds, then the run is won for everyone in it, the dead too. The screen is
  the one for a lost run in gold, headed "The Work is complete" (`client/RunOverScreen`), with the same numbers and buttons.
- **Everyone dying in the fight** loses the run as anywhere else. The Waking Stone of the seventh rest room is out of reach
  once that has closed; whoever dies then is told so.
- **Not built:** Noita's other endings and its harder second round, which start by carrying the item back up; that needs a
  decision first (section 9). Nor the trophies for special feats in the last hall.

### Starting and joining (2026-12-30; `run/Runs.join`)

- **A new world** puts its first player straight into a run, as Noita's "New game" does. No command, no operator rights.
- **Joining for the first time** while a run is on: you start with the usual two staffs, at the last rest room the others
  reached, or at the start if they haven't reached one.
- **Leaving and coming back:** you are where you left, with what you had. If you left in a rest room that has closed since,
  you come back behind it.
- **The next run** starts with "New run" on the screen at the end; anyone can press it.
- `-Darcana.autostart=false` keeps new worlds out of a run; our headless tests and most scenarios use it.
- **Is this in Noita?** Starting is. Joining isn't, because Noita has one player.

### Death in the descent (2026-12-29, decided by you; `run/Fallen`)

- **One dies:** they stay dead, keep staffs, perks and gold, and see through the eyes of a living player. They can't do
  anything or leave that view. Second Wind and Last Thread are asked first.
- **Waking Stone:** one in every rest room, on the pedestal between the pools. The use key on it brings back every dead player
  who is online, for nothing and as often as needed. They stand beside it with half of their maximum health
  (`Fallen.WOKEN_HEALTH`). It burns high while somebody is dead.
- **Nobody alive:** a second later the run is over for everyone, also when the last living player leaves the game, and
  at once when you play alone. A screen says "Every player has perished" and shows how deep you got, the time, enemies
  killed and gold, as Noita's does (`engine/Tally`, `client/RunOverScreen`).
  - **New run:** either player can press it; it starts for everyone online.
  - **Quit to menu:** Minecraft's own way out. The host takes the world with them, so both are disconnected; when the
    other player quits, the host stays.
- **Coming back:** the dead are still dead after leaving and joining again. A world opened with only dead players in it
  waits two minutes for someone alive before the run ends. Who joins when the run is over sees the screen as well; who
  joins after a new run has begun starts it too.
- **To Minecraft** the dead are spectators, so there is no death screen, no respawn and nothing on the ground. Outside the
  descent, where we only test, death is still Minecraft's.
- **Is this in Noita?** The end is. Being woken isn't, because Noita has one player.

### Parallel worlds (2026-12-29; `engine/Descent`, `run/Curse`, `run/Runs`)

- **What they are:** the same layers in the same order, left and right of the main world, without end. Each has caves,
  finds, enemies, shops and perks' places of its own from the run's seed. The name shown on entering an area says which
  one you are in ("one world west"). Enemies, finds and rest rooms are kept track of per world.
- **The wall:** 32 blocks of cursed rock between two worlds, plus the 4 blocks of rim on either side, from the bottom to
  the top of the dimension, as in Noita. The front and back of a run keep their unbreakable rim, as high. An invisible lid
  43 blocks above the start keeps anyone from levitating over them. Inside the wall and up to 2 blocks from it
  everything alive loses 5 health every half second (`Curse.DAMAGE`), whatever it wears. Walking through takes about ten
  seconds, so about the 100 health a new player has. Enemies are only hurt within 32 blocks of a player.
- **Getting through:** only Light Chisel digs it (`Effect.DIG_HARD` and the block tag `arcana_staves:hard_rock` in the
  staves mod). Digging Bolt, Rock Breaker and explosions don't. In Noita its biggest nuke does as well; ours doesn't.
- **Ways down lead to the main world,** as in Noita: a pool in a parallel world ends in the main world's rest room. The
  rest room beside it exists, with its own shop, heart, font and altar, and is reached by climbing its way out from the
  layer below. It is made for the first who comes in, and closes when everyone in that world has gone below it.
  The main world's waits for the players of all worlds.
- **Loaded:** only what is within view distance of a player. That is not always one world: with 10 chunks of view, the
  wall and the near edge of the neighbouring world are loaded too, and enemies you left there stay as long as you are
  near. Layouts of worlds with nobody close to them are forgotten and made again from the seed when needed.
- **Not built:** what differs by world in Noita besides the contents: parallel bosses and their rewards (we have no
  boss there: the hall below their seventh layer is built, but empty).

**What they cost** (2026-12-29, `./gradlew :world:runLoadCheck -Parcana.measure`; the server alone, on this 18-thread PC,
view and simulation distance 10, staying in the third layer unless noted). A tick has 50 ms.

| Situation | Tick, average | 99 % below | Chunks | Memory in use |
|---|---|---|---|---|
| nobody in the descent | 1.0 ms | 4.5 ms | 0 | 305 MB |
| one player | 1.6 ms | 6.5 ms | 2,209 | 392 MB |
| two players in one world | 1.5 ms | 2.5 ms | 2,209 | 394 MB |
| two players, five worlds apart | 2.5 ms | 8.8 ms | 4,418 | 533 MB |
| one player crossing ten worlds, 20 blocks a second | 1.9 ms | 7.7 ms | 1,349 | 377 MB |
| ten worlds west | 1.6 ms | 2.8 ms | 2,209 | 431 MB |
| back in the main world, half a minute later | 1.5 ms | 2.2 ms | 2,209 | 360 MB |

- Worlds passed through leave nothing behind that grows. Two players far apart cost twice the chunks and about 140 MB more.
- On the way through ten worlds the slowest of 1,919 ticks took 28 ms, so none was late.
- **Jumping** far away is what stalls: 1.2 to 1.4 s for the one tick after a jump to land nobody has visited, 0.14 s to
  visited land. In play that is the start of a run; a way down stays among chunks that are already there, or goes back
  to the main world, whose land was made when the run began. When a player leaves, putting away the chunks around them
  took 0.14 to 0.5 s once.
- Not measured: a laptop, a client drawing it, and two real clients. Runs differ by some tenths of a millisecond.

## 8. Shaders

- **Iris** loads OptiFine-style shader packs and has builds for 26.1, 26.2 and 26.3, on the **OpenGL** backend.
  It does **not** support Vulkan.
- **26.4 makes Vulkan the default** graphics API. So on 26.4, either switch the Graphics API setting back to OpenGL
  to keep using Iris, or use a Vulkan-capable option. **Aperture** is a Vulkan-capable shader mod still in development (discussed on the Iris Shaders Discord); **Vitrail** and
  **Vulcade** are experimental. **We moved to 26.4 on 2026-12-12 (your call)**: for Iris shaders, set the Graphics
  API option to OpenGL.
- A mid-range laptop GPU runs a good shader pack, but heavier packs cost frame rate; pick a mid-weight pack. Laptop
  cooling and RAM are the limits to watch. Shader choice is independent of our mods: they use only vanilla particles and blocks/items.

## 9. Checked against the real Noita (your install, 2026-12-03)

Read from the game's casting script and its modding documentation, in my own words. Nothing from Noita's files is
copied into the mod: these are rules, and all names, numbers, art and text here are our own.

**Confirmed, and the engine now matches:**
- **Mana is checked per spell as it is drawn**, and each spell (modifiers and multicasts too) pays its own cost.
  An unaffordable spell is **skipped** (put aside until the next reload) and the next spell is tried in its place.
  It does not use up the slot. (Fixed in this version.) A spell with no cost set defaults to 10.
- **Modifiers draw one more spell** after themselves; multicasts draw N. Both feed the same shot.
- **Trigger payloads are a new shot with fresh modifiers.** If the deck is empty when a payload is drawn, the
  payload wraps around to the start of the deck.
- **Spell sounds** (checked 2026-12-13 in the spark and fire bolt projectile files). Each projectile type has its own
  sound group (an `AudioComponent` with an event root in a compiled sound bank); the engine plays events from it
  when the projectile is created and when it hits or dies. The audio itself is in the bank and was not opened. Ours
  copies only the structure: a cast and an impact sound per spell family, synthesized from scratch by
  `tools/generate_sounds.py` (`registry/ModSounds`). Which events Noita plays exactly (flight loops?) still needs an
  in-game listen.
- **Where a trigger's payload goes** (checked 2026-12-13, `add_projectile_trigger_hit_world` in
  `data/scripts/gun/gun.lua`, and the spark/fire bolt projectile files). The scripts only say that the payload is a
  fresh shot drawn when the bolt is made; where it appears and which way it flies are decided in the compiled engine.
  We assume it starts where the bolt hit and keeps the bolt's direction. Both bolts die on any collision and never
  bounce, so a payload released at a wall hits the same wall at once. Still needs an in-game test (add it to the
  timing bench mod). Ours: `cast/Bolt.firePayload`; a flash, a burst in the payload's colour and a chime mark the
  release, so the payload stays visible even when it dies at once.
- **Wrap-around, in detail** (re-read 2026-12-12, `draw_action`, `draw_actions`, `_handle_reload` in
  `data/scripts/gun/gun.lua`; confirmed from the scripts, still worth one look in game). Every draw that a spell asks
  for (modifier, multicast, trigger payload) allows a refill; the shot's own first draw does not. When such a draw
  finds the deck empty, the discard pile (cards used earlier in the pass, plus any skipped for mana) goes back into
  the deck in slot order, and the wand is flagged to reload. Cards in the current shot's hand are not in the discard
  pile yet, so they can't be drawn again. At the end of the shot the flag forces a reload even though the deck now
  has cards in it, and those cards are gathered back up. After a card is skipped for mana, the loop that looks for a
  replacement only runs while the deck has cards, so it never triggers a refill itself. Engine: section 3 rule 10,
  self-test cases j and z1 to z9.
- **Shuffle** (2026-12-28, `order_deck` in `data/scripts/gun/gun.lua`; confirmed from the scripts). The deck is shuffled
  before a wand's first shot, at every recharge, and whenever a draw refills it in the middle of a shot; every order is
  equally likely. A wand that doesn't shuffle is put back in slot order at the same moments. Engine: `Loadout.order`.
- **Always cast** (2026-12-28, `_play_permanent_card`, `draw_actions` and `move_hand_to_discarded` in `gun.lua`,
  `AddGunActionPermanent` in `procedural/gun_action_utils.lua`; confirmed from the scripts). As in section 3 rule 11,
  which copies it; the special rule about single draws is in the script in so many words. Wands from the generator have
  one at most, the perk adds up to four. *Inferred, because the compiled engine makes the call:* that they play before
  the wand's own draw, and that a wand with nothing else recharges after each shot.
- **Limited uses** (2026-12-28, `draw_action`, `move_hand_to_discarded` in `gun.lua`; `max_uses` and `never_unlimited`
  in `gun_actions.lua`; `UNLIMITED_SPELLS` in `perk_list.lua`; `scripts/items/spell_refresh.lua`; confirmed from the
  scripts). As in section 3 rule 12. A used-up card leaves the deck for as long as the wand stays in hand; after picking
  the wand up again it is in the deck but skipped. We always treat it as an empty slot, which differs in one case only: such
  a card at the end of the row can't cost you a click that fires nothing. The refresher and the perk act on all wands you carry.
- **Recharge is summed over the whole pass:** each spell can add or remove recharge time, and the total is applied when
  the deck runs out. The default extra per drawn spell is 0.
- Wand stats in the game: mana max, mana charge speed, recharge (reload) time, cast delay, deck capacity, spells per
  cast, shuffle flag, spread. Our staves have the same set.

- **Materials and reactions** (2026-12-28, `data/materials.xml`; confirmed from the file).
  - A reaction is a pair (sometimes three) of materials or tags, a chance, and what each side becomes. By weight, heaviest
    first: powders, molten rock, slime, blood, water, toxic sludge, acid, oil. Ours keeps that order.
  - **Acid** eats everything tagged as corrodible: earth, rock, wood, metal, ice, water, blood, slime, powders. Not
    glass, oil or molten rock. The eaten side becomes a flammable gas, and acid in the open turns into that gas by itself.
  - **Toxic sludge** becomes water where it touches water. With molten rock it makes a toxic rock and a toxic gas.
  - **Slime** and fire use each other up; water washes it away; molten rock turns it into a solid slime (ours: rock).
  - **Blood** cools molten rock like water does. **Molten rock** melts sand and is used up doing so, half for half.
  - **Gunpowder** comes in kinds: one mostly burns, others explode cell by cell. Ours is one powder that does a bit of both.
  - A pixel there is a whole block here, so our chances per look are far lower. That is by eye, not from the file.
- **What materials do to the player** (2026-12-28, `materials_that_damage` in `data/entities/player_base.xml`; confirmed). Per
  touched pixel acid is the worst, molten rock next, toxic gas and toxic rock a fifth of acid. Toxic sludge itself is
  not in the list: only the stain hurts. Fewer than four pixels do nothing.
- **Bleeding** (2026-12-28, `DamageModelComponent` in `component_documentation.txt`, `base_enemy_basic.xml`, `zombie.xml`,
  `firemage.xml`, `player_base.xml`; confirmed). Every creature names the material it bleeds, one for the spray of a hit,
  and how much. The usual blood is a kind that fades by itself; zombies mix real blood in, the player's spray is real.
  Robots bleed oil, slimes slime, the fire mage lava (and less of it). How much comes out per hit is in the compiled
  engine: our amounts are guesses.
- **Blasts and digging** (2026-12-28, the explosion settings in `data/entities/projectiles/*.xml`; confirmed that they are
  set, what the engine makes of them is not). A blast makes a hole up to a hardness limit, but the hole leaves liquids
  alone. Bombs fill part of it with fire (chance 40 for the bomb, 10 to 30 for smaller ones); digging spells don't, and
  throw up to 7 bits of what they dug. Ours follows that, except that bombs only light what burns: the explosion hook
  can't tell which spell it came from. How far loose matter flies needs an in-game look.
- **Flasks** (2026-12-29, `data/entities/items/pickup/potion.xml`, `data/scripts/items/potion*.lua`,
  `component_documentation.txt`; confirmed from the files, except where noted). A flask holds a thousand cells, takes in up
  to five a frame of any liquid it touches, in the hand and on the ground, and mixes them; what is inside reacts, and
  such reactions can explode. In the hand it sprays; thrown it breaks when it hits hard enough, and spills all of it. Lava
  hurts one lying in it. One found in the world holds one of twelve magic liquids three times out of four, else a plain
  one. The run starts with one of water; after the first death it can be something else.
- **Magic liquids** (2026-12-30, `potion.lua`, `status_list.lua`, `effect_*.xml`, `materials.xml`; confirmed from the files,
  except where noted). Each gives one effect, the same worn as drunk, for a set time after the last drop. Protection and
  invisibility only work on the skin; drunk they give food poisoning. Invisibility is spoiled by any other stain. Charm
  never shakes off, the light ones shake off slowly, teleportation, confusion, protection and healing fast. Unstable
  teleportation throws you to a random place every now and then. Which pairs react is listed in section 7, as far as we
  have both sides. A purifying powder makes water of nearly every liquid. Of the found flasks three in four are magic,
  twelve kinds all as likely; healing 1 in 2000 and weakness 1 in 400 of those. Pools of them only stand in the tanks
  of the first layer. **In the compiled engine, so ours are guesses that need an in-game look:** how much harder berserk
  hits, how much weakness adds, how fast healing and mana go, how confusion changes the controls, and how it and
  berserk change whom an enemy goes for.
- **Electricity** (2026-12-30, `materials.xml`, `component_documentation.txt`, `electricity*.xml`, `effect_electrocution.xml`,
  `lightning.xml`, `thundermage.xml` and `.lua`, `perks/electricity.xml`, `gun_actions.lua`; settings confirmed from the
  files, how they act is in the compiled engine). Electricity is a thing of its own that wanders through cells that
  conduct, 32 a frame, until its energy is spent: 1000 cells, 250 or 50 by kind; it can split. Every metal conducts, wet
  wood and the teleporting liquids too; oil, liquid fire and glue are marked as not conducting. Water and the rest have no
  mark; **we take it that a liquid conducts unless marked**. Whoever is electrocuted can't move for 40 frames. Sources:
  lightning; the electric charge modifier, which charges what the shot passes through; thunder mages, whose bodies
  charge what they stand in every tenth frame; the thunder stone, the electric torch and the Electricity perk, which charge
  conductors within 24, 4 and 24 px about twice a second. The perk protects its owner from electricity, and takes the
  place of the plain protection perk. **To test in game:** the damage of a shock, whether one can be held
  without end (there is a trace of a pause in the engine), and whether it sets fire to what touches the water.
- **Bodies in liquids** (2026-12-30, `component_documentation.txt`: `CharacterPlatformingComponent` and
  `CharacterDataComponent`; `player_base.xml` and the animals; numbers from the files, how they come together is in the
  engine). In a liquid the speed is multiplied by 0.95 each frame, sideways by another 0.9, whichever liquid it is; a
  material's thickness is only about how it flows. A liquid carries 1.2 times the player's weight when they do nothing, 0.7
  when they press down, 0.9 when up. For mages it is 1, for machines, soldiers and the like 0.8. How strongly a
  running liquid takes a body along is one number, 9, the same for all. There is air in the lungs for some seconds, and
  not breathing hurts. **To test in game:** how fast one really wades and swims, and how far a stream carries.
- **Freezing and thawing** (2026-12-30, `materials.xml`, `freeze_field.xml`, `material_converter_freeze.xml`, `effect_frozen.xml`,
  `player_base.xml`; confirmed from the files). Cold turns every kind of water to one ice, and blood, toxic sludge, acid, poison and slime
  each to their own; lava becomes rock and doesn't turn back; fire goes out. A field of frost does so within 72 pixels, a little every
  frame. Ice melts slowly in air (chance 1), faster by fire (40, snow 80) and lava (60); the special ices only by fire (90) and
  lava (80), each to its own liquid. Water makes icy water of ice, and icy water freezes over again next to ice and air. Ice has
  almost no friction. The blood of ice creatures freezes water it touches (90), stays as it is, boils off in air (20) and hurts, as its vapour
  does; so do the ices of sludge and acid. A frozen creature can't move for two seconds. Oil, alcohol and magic liquids name no ice.
  **To test in game:** how fast a frozen pool really thaws.
- **Glue, cement and the golden touch** (2026-12-30, `materials.xml`, `glue_shot.xml`, `glue.xml` and the four `glue_*.lua`,
  `material_cement.xml`, `touch_gold.xml`, `gun_actions.lua`, `player_base.xml`; confirmed from the files). Glue the material is a
  heavy liquid that hardly flows, clings to ceilings, is as sticky as anything can be, doesn't conduct and burns to poisonous gas. The
  glue *shot* (25 mana, two bounces) does its work without it: where it ends it leaves two anchors, one on the nearest creature
  within 40 pixels, the other on a second creature if there is one, else on the nearest wall. They pull each other together, and tear when
  they are 100 pixels apart, a distance that shrinks to 50 with age; all is over after 500 frames, and there are never more than ten
  close by. Cement is a very thick liquid that sets no sooner than 300 frames old, at air or at set concrete, 600 in water,
  which it uses up, 50 at fire; with lava it makes rock. Its spell costs no mana and drops one grain a shot, with nearly no
  wait. The golden touch (300 mana, one use) turns everything within 10 and then 30 pixels to gold, any material at all, for four frames;
  **creatures with health in it die and turn to gold too**. Gold is a heavy powder, conducts, and the player takes
  up what lies near them. **To test in game:** what a grain of gold is worth, and whether the touch kills its caster.
- **Powder pouches** (2026-12-30, `powder_stash.xml`, `powder_stash.lua`, `item_spawnlists.lua`). Five for every 65 flasks.
  One has room for half as much again as a flask but is found with a flask's worth, takes in powder twice as fast, doesn't
  break when thrown, only when shot, and can't be drunk from. Three in four hold one of seven rarer powders (metals,
  bone, purifying powder, fungus), the rest sand, soil, snow, salt, coal, gunpowder or fungus soil. **Different in
  ours:** they can't be shot to pieces.
- **Drinking** (2026-12-29, `player_base.xml` and the ingestion settings in `materials.xml` and `status_list.lua`). A stomach
  holds 7,500 cells; after ten seconds one goes every five frames; each cell too many hurts a little. Each material names
  the effects it has when swallowed and how strongly: alcohol makes drunk in stages, acid poisons most, then poison, toxic
  sludge and oil; slime and oil give food poisoning; lava burns from the inside; blood only does something with the
  vampire perk. **To test in game:** how long each lasts for a given amount, and how fast one drinks.
- **What the first layers are made of** (2026-12-29, `coalmine.lua`, `coalmine.xml`, `excavationsite.xml`). Their tanks and
  puddles hold oil, water, toxic sludge and alcohol most, then sand, blood, gunpowder, and now and then lava, poison
  and slime; their walls soil, coal, gold and fungus, with snow from the second layer on.
- **Stains** (2026-12-28, `status_list.lua`, `data/entities/misc/effect_*.xml`, the stain settings in `materials.xml`,
  the in-game descriptions). Wet, bloody, slimy and toxic clothes stop fire; oil makes you slippery and burn better
  (the list marks oil as stopping fire as well, its description says the opposite; ours follows the description);
  blood adds 5 points of critical chance; slime slows; sludge drains health and is washed off by liquids. Sludge and
  oil count from 20% cover on. Stains drop off by moving, and catching fire shakes water off.
  **Decided in the compiled engine, so our numbers are guesses and need an in-game look:** how much slower slime makes
  you, how slippery oil is, how fast sludge drains health, and how fast stains drop.

**Your decision (2026-12-08): Noita's way.** One pull fires one shot, holding repeats, and the staff remembers its
place. This is what the engine and item now do (section 3).

**Still open (the Lua does not settle these; the game engine does):**
- [ ] Cast delay vs recharge at the end of a pass: the engine keeps two separate "next usable" timers, which suggests
  **the longer one wins** (what we do), but test it in game: a wand with long cast delay and no recharge, and the reverse.
  *Test bench ready 2026-12-12:* a throwaway local mod, `Noita/mods/arcana_timing_bench` (our own Lua, not in this
  repo, never published), drops two wands with two plain bolts each: A (cast delay 90 frames, recharge 60) and B
  (60, 90). It prints the frame gap between shots. About 90 after the last shot for both means "longer wins"; about
  150 means "they add". Enable it in Noita's Mods menu, start a new run, fire each wand.
- [x] **How wand stats scale with depth (shape only, 2026-12-12, `gun_procedural.lua`, `get_gun_data` and
  `apply_random_variable`; confirmed from the scripts).** Mana max and mana charge grow roughly linearly with the wand
  level, and a wand can roll a "slow charger" (much more mana, much slower charge) or a "fast charger" (the reverse).
  Every other stat is bought from one **point budget** that grows with level: shorter recharge, shorter cast delay,
  tighter spread, more slots, no shuffle and more spells per cast each spend points, in a random order, so wands at
  the same depth trade stats against each other (a big-capacity wand tends to be slow, and so on). Slots are clamped
  to a small range, and unshuffled wands pay a lot for each slot. **Check against our tiers:** our five fixed tiers
  improve every stat at once, which is fine for Phase 1 test staves; their mana-to-charge ratio (about 4 to 5 seconds
  to refill) is in the same range as Noita's. For staves found in the world (Phase 3), use the budget idea, with our
  own numbers: a level-based budget spent on stats in a random order, plus the slow/fast charger variants. **Done
  2026-12-28:** section 3, "Staffs found in the world".
- [x] **The rest of the wand generator (2026-12-28, `generate_gun`, `get_gun_data`, `apply_random_variable` and
  `wand_add_random_cards` in `gun_procedural.lua`; confirmed from the scripts).** Recharge, cast delay, spread and speed
  are settled first in a random order, then slots, then shuffle and spells per cast; each is limited by what the budget
  still allows, and speed is free. Leftover points become slots, at twice the price if the wand doesn't shuffle. A wand
  with a very long recharge gets more spells per cast. The chance to be unshuffled for free grows with the level. A few
  are rare: much more budget, always a permanently attached spell, and a light in the world. Attached spells are mostly
  modifiers. Half of the wands get a planned row (multicast, modifier, one projectile repeated), the rest a random mix
  whose projectile changes more often deeper down. Which spells come at which level is listed spell by spell. A second
  script (`gun_procedural_better.lua`) has tighter ranges for some places; we have no counterpart. Not built: the light
  of rare ones (ours have the purple name).
- [x] **Loose spells (2026-12-29, `Inventory2Component` in `data/entities/player_base.xml`; `ItemComponent` and
  `ItemActionComponent` in `component_documentation.txt`; `scripts/items/spell_refresh.lua`; confirmed from the files).**
  The player has one row of 16 places for spells, apart from the ten quick places for wands and items. The uses left
  belong to the spell itself, so they go with it. The refresher works on the whole player, not on the held wand; that this
  includes loose spells follows from the name of the engine call and needs an in-game look.
- [x] **Enemies with wands (2026-12-28, `ItemPickUpperComponent` in `data/entities/animals/*.xml`, its entry in
  `component_documentation.txt`, `wand_ghost.lua`; confirmed from the scripts and the component's own notes).** Most
  two-legged enemies (miners, gunners, the scavenger family, mages, some robots) can pick up a wand that lies about, and
  drop what they hold when they die. One ghost is made with a level 3 wand in its grip, takes no other, and can't have it
  kicked out of its hands; all others can. How they aim and how often they fire is in the engine and needs an in-game
  look, as does whether limited spells run out for them (with us they do).
- [x] **Starting wands (2026-12-28, `starting_wand.lua`, `starting_bomb_wand.lua`; confirmed from the scripts).** A run
  starts with two: a small unshuffled one with a few of one plain projectile and slightly random stats, and one with a
  single slot holding a bomb. Not built yet: the descent starts with what you carry.
- [ ] Exact starting and regeneration numbers for each wand level (we use placeholder tiers; see the budget note
  above for the approach).
- [x] **Biome order (read from the game's biome map, 2026-12-10, `noita-reference` skill: `noita_query.py biomes`).**
  The world is a fixed grid of biome cells (each 512 px square); in a normal run the layout does not change per seed
  (New Game+ builds its own). Down the main shaft: surface and mountain entrance, then seven themed layers, each
  followed by a rest room (the Holy Mountain: perks, shop, healing; the last one is a closing wall): mines, coal
  pits, snowy depths, a fortified base, underground jungle (fungal caves beside it), a vault, a temple, then
  lava and the end at the bottom. Side areas sit off the
  shaft to the left and right. What changes per seed is inside each cell (rooms from tile sheets, enemies, loot)
  plus random per-run biome variants. For our Descent: a fixed stack of themed layers with a rest room between each.
- [x] **The five lower layers, hearts in the caves, area names (read 2026-12-28 with the `noita-reference` skill;
  `data/scripts/biomes/snowcave.lua`, `snowcastle.lua`, `rainforest.lua`, `vault.lua`, `crypt.lua`, their files in
  `data/biome/`, `data/scripts/biome_scripts.lua` `spawn_heart`, `data/scripts/items/heart.lua` and
  `heart_fullhp_temple.lua`, `data/scripts/perks/adventurer.lua`; from the scripts).**
  - Heights in map cells from the top: 2, 2, 3, 2, 3, 3, 4.
  - Who lives where: in the snowy depths a third of the ordinary places are rats, the rest mostly gunmen and a few
    lightning mages, and hardly a place is empty. The base belongs to gunmen in mixed squads with a leader or a healer,
    almost without empty places. In the jungle nearly a third (big places: two fifths) stays empty; else flies, spiders,
    poisonous plants and gunmen. The vault mixes big zombies, acid creatures, robots, mages and one large squad. The
    temple has no gunmen: skulls, ghosts, tentacles and many kinds of mages.
  - Enemies are not made tougher by depth. Deeper layers have worse kinds, and now and then a variant with more health.
  - Staffs lying around: about level 1, 2, 2, 3, 4 to 5, 5, 6 from the first layer to the last, with a chance of a better
    or an unshuffled one.
  - Rock gets harder in the vault and the temple.
  - A marked place in a layer holds a heart in roughly three of ten cases and a chest in four. Such a heart adds much more
    maximum health than the one in a rest room (2.5 times), but doesn't heal.
  - The perk for stronger hearts only counts for hearts in the caves, not in rest rooms. The first copy doubles them,
    further ones add a quarter each up to four times.
  - The perk that heals in new areas heals once for each area name, and only areas you are in while you have it are used up.
    All rest rooms have the same name.
- [x] **The kick (read 2026-12-27; `KickComponent` in `tools_modding/component_documentation.txt`, the reset values in
  `data/scripts/perks/perk_list.lua` under `STRONG_KICK`, `kick_pos` in `data/entities/player_base.xml`; the hit itself
  is in the compiled engine).** The kick has its own key and works with a wand in hand. It reaches only a few pixels
  around the foot and does about 1 of the player's 100 health: it is for shoving, not killing. Creatures are nudged a
  little and loose physics objects are thrown; a fused bomb is such an object. A creature that carries a wand drops it
  when kicked, unless it is marked immune (`is_immune_to_kicks`). Some objects react to being kicked (`script_kick`:
  runestones, dice, music machines and so on). It doesn't dig; a perk adds damage, force and ice cracking, and another
  turns the kick into telekinesis. Still needs an in-game look: how often you can kick, and whether a kicked creature
  always drops its wand. Ours: `rules/Kick`, section 11.
- [x] **What is guaranteed and what is random in a layer** (read 2026-12-28, version `9dbd52ce`;
  `data/scripts/biomes/coalmine.lua`, `excavationsite.lua`, `data/scripts/director_helpers.lua`; confirmed from the
  scripts). Room pieces have marked places, each with a job: small enemies, big enemies, items, lamps, props. Each place
  rolls on a weighted table of its layer, seeded by its position, so a seed always gives the same result. The tables have
  empty entries, more of them in the coal pits than in the mines. How often a place is used at all rises with the depth
  inside the layer: small enemies are scarce at the top and soon everywhere, big ones start further down. They appear
  when the camera comes near. Nothing is guaranteed, wands included: they lie on small altars, in the mines only at a
  small part of the item places. The mines have a few hand-made weak wands, the coal pits generated ones one level up.
  Ours: `engine/LayerPlan`, `engine/EnemyTable`, `run/Spawner`. Still open: fixed scenes and biome variants.
- [x] **The way down and the rest room** (read 2026-12-28; `spawn_portal` in `data/scripts/biome_scripts.lua`,
  `data/entities/buildings/teleport_liquid_powered.xml`, `data/scripts/biomes/temple_altar*.lua`, `temple_shared.lua`,
  `data/entities/buildings/workshop*.xml` and their scripts; confirmed from the scripts). Near the bottom of a layer a
  portal hangs over a pool of teleporting liquid and stops working when the liquid is gone. You enter the rest room on
  the left. First comes a heart that heals fully and raises the maximum a little, and beside it a spell refresher, which
  gives limited spells their uses back and nothing else; both are picked up by touch. Then the shop, the perk altar and
  the reroll machine, and the exit on the right. Wands can be changed only inside the workshop area, unless you have the
  perk for it; the surface has none. When you leave, the exit collapses and the workshop is gone. Damaging the
  building angers the gods, who send a guardian. Needs an in-game look: how the collapse looks and how far it reaches.
- [x] **The shape of a rest room, its walls and its crystal** (read 2026-12-30; the three pictures `altar_left`, `altar`,
  `altar_right` in `data/biome_impl/temple/`, `data/scripts/biomes/temple_altar*.lua`, `workshop_exit.lua`,
  `workshop_collapse.lua`, `physics_worm_deflector_crystal.xml`, `materials.xml`; from the files).
  - Three map cells wide. You land in a dip in a half-ruined end with a statue and hanging plants. Then two deep pools of water with a
    tall pedestal between them; on it the heart, the place where a second player comes back, and the spell refresher. The shop has the
    highest ceiling, two rows of goods and hanging lamps. A slope leads down to a domed room with the perk altar on a low
    step, small ledges on both sides, the reroll machine above the right one. At the far right a narrow way up, over the top of a
    wall, and a long shaft down. It opens into the caves of the next layer; there is no liquid in it.
  - Loose, weaker bricks fill a way from the second pool to a small closed chamber with the crystal. While whole it turns worms away
    within a bit more than one map cell. Fire and acid break it too. It bursts harmlessly, and the message comes only if a player is
    near.
  - Under some rest rooms hangs a capsule belonging to the layer below; not looked into.
  - The bricks are as hard as cursed rock: only the strongest digging and the two giant blasts get through. Unlike cursed rock they
    are also eaten by black holes, matter eaters and worms, and dissolved by acid.
  - The watched lines lie a little above and below the building, at its left end, and in the wall under the ledge. They
    ask for brick, so whatever takes a brick away counts. With Peace with Gods each line that breaks says so again; ours says it once.
  - Going over the ledge sets off the collapse: shaking, falling pieces around the way out, the altar's glow goes dark, and
    whoever is still in the room is hurt for about twenty seconds. The lines are taken away at that moment.
  - In the fish pool swim as many fish as orbs were found. Rubble lies at a marked place about once in four times.
- [x] **What a marked place for a heart holds** (`spawn_heart` in `data/scripts/biome_scripts.lua`, read again 2026-12-30): three times in ten a
  heart, four in ten a chest, else nothing. Chests: `data/scripts/items/chest_random.lua`.
- [x] **Areas with a twist** (`data/scripts/biome_modifiers.lua`, read 2026-12-30): each area of a run has a small chance, a bit higher in
  the first two, for one of about twenty changes, the same for the whole run.
- [x] **Messages from the gods** (read 2026-12-30). From `temple_check_for_leaks.lua`, `temple_shared.lua`,
  `temple_altar.lua`, `necromancer_shop_*.lua` and the `temple_areacheck_*.xml` entities: lines of brickwork around a
  rest room are watched; when one is broken, by anyone, the message for a damaged rest room comes, once per rest room.
  The first time in a run a guardian comes at once, above the perk altar, and from then on one waits in every later rest
  room too. With three guardians dead a message says so, the stronger guardian comes from then on, and damage gives
  the harsher message. With Peace with Gods there is a mild message and no guardian. A rest room that has collapsed is no
  longer watched. The angry and the harsher message also come when all perks are removed from a polymorphed player
  (`null_room/check.lua`). The other five are shown by the game program itself, so their triggers are from
  noita.wiki.gg (Messages from the Gods, Cessation, Guide: Infinite Lifetime Spells), not from the files: *impressed*,
  the first shot whose lifetime was made infinite (spells that last forever by nature don't count); *afraid*, the first
  hit of more than a million damage, dealt or taken; *curious*, the first time a player's health is below zero while
  alive (needs an overflow of health); *cannot find you* and after a longer time *looking for you*, while a player has
  ceased to exist through the Cessation spell (the wiki states this order in words). Any creature's endless shot counts
  for *impressed*, says the page about the messages. Ours: `rules/GodMessages`, with `rules/BigMessage` for the line on
  everybody's screen; *impressed* and *afraid* come once per run, a guess, since the wiki only says "the first time".
  - **Endless shots** (`engine/Lifetime`): a lifetime of exactly -1 never runs out, anything else below 1 is over at
    once. Most flying shots last 7 frames more or less than their number, so one Reduce Lifetime on a 40-frame bolt hits
    -1 about once in 15 casts; ours rolls the same way, but only for bolts cut short, since it shows nowhere else. Ours
    alone: 60 endless bolts at most, the oldest goes first, and one 160 blocks from every player ends.
  - **Cessation** is our Nowhere (20 frames, 7 ticks). The player is an empty creature meanwhile (`nibbana.xml`): no
    body, controls or health, so ours can't move, cast or kick, and enemies forget them. Lifetime modifiers change how
    long; below 1 there is no way back in Noita and only a new run helps. Ours gives such a player up after 20 seconds:
    in a run they fall as if they had died, outside one they come back.
  - **Not found out:** how long until the two Cessation messages. No file or wiki page says; ours are 5 and 10 seconds
    (`cast/Absence`), our own numbers. Needs a stopwatch in Noita.
  - ***Curious* is left out:** Minecraft keeps health between 0 and the maximum and never lets it overflow, so nobody
    can be alive below zero.
- [x] **What you start with** (read 2026-12-28; `data/scripts/gun/procedural/starting_wand.lua`,
  `starting_bomb_wand.lua`): a small wand that casts in order with a few plain bolts, and a second one with a bomb-like
  spell. Which spells they are varies a little.
- [x] **Picking things up (read 2026-12-28; `ItemComponent` in `tools_modding/component_documentation.txt`, the items in
  `data/entities/items/pickup/`, the messages `itempickup_*` in `data/translations/common.csv`).** Every item has a
  switch for being taken by touch. Gold nuggets, hearts and the spell refresher have it on; everything else, wands
  included, shows a line with the key to press, from about 14 px or 1.6 of our blocks away. If there is no room, the
  line offers to swap with something you carry, or says to make space first. Ours takes from further away, 4.5 blocks,
  because you aim at the item. Not checked: which item Noita swaps out when several could go.
- [x] **Levitation (read 2026-12-28; `CharacterDataComponent` and `CharacterPlatformingComponent` in
  `data/entities/player_base.xml`, their notes in `tools_modding/component_documentation.txt`, the perks
  `HOVER_BOOST`, `FASTER_LEVITATION` and `ANGRY_LEVITATION` in `data/scripts/perks/`; the movement itself is in the
  compiled engine).** Reference values, not ours; 9 px is one of our blocks (first-biome enemies, below).
  - The player flies for 3 seconds on a full charge. It refills 6 seconds' worth per second on the ground, so in half a
    second, and only 0.4 per second in the air, after a wait of 38 frames (0.63 s). A short press uses up at least 8
    frames' worth. The notes say both are there to stop people from flying by tapping.
  - Top speed upward is 95 px a second, the same as the start of a jump, so holding the key simply carries the jump on.
    That is about 10.5 blocks a second and 31 blocks on one charge. A plain jump comes out at about 13 px or 1.4 blocks;
    Minecraft's is 1.25. Sideways it is 52 px a second in flight against 57 running.
  - Strong Levitation doubles the time and Faster Levitation makes you rise 75% faster and fall faster. A kill with Rage-fueled
    Levitation gives 1.2 seconds back. Three ghost-type perks together speed up the refill in the air by 15%.
  - Sparks and smoke shoot down from the feet, with a looping sound, and the bar at the top right is orange.
  - Still needs an in-game look: how fast the speed builds up out of a fall, whether the charge comes back while the
    key is still held, and flying in water. Ours: section 3c.
- [x] **First-biome enemies (2026-12-27, Noita version `9dbd52ce`; confirmed from the files unless marked).** Read from
  `data/scripts/biomes/coalmine.lua` (spawn tables), `data/entities/animals/*.xml`, the shared bases
  `base_enemy_basic.xml` and `base_humanoid.xml`, the shots in `data/entities/projectiles/`, and
  `component_documentation.txt`. The files store health and damage divided by 25; the numbers here are as the game
  shows them (the player has 100). About 9 px is one of our blocks, since the player is 16 px tall. These are
  reference values, not ours.

  | Ours (Noita file) | Health | Attack | Behaviour |
  |---|---|---|---|
  | Shambler (`zombie_weak`) | 5 | melee 5 to 10, no ranged attack | also lunges from about 5 blocks, at most every 2 s; 35% chance to flee when hurt |
  | Skitterling (`longleg`) | about 3 | melee 5 to 10, and the same lunge | fastest of the five; **always** flees when hurt; comes in ones to threes, or a swarm of 5 to 10 |
  | Sapper (`miner_weak`) | 11 | throws TNT (1 s fuse, digs) at most every 1.7 s; melee 10 to 18 | slowest of the five; takes a fifth of explosion damage; 40% flee chance |
  | Scattergunner (`shotgunner_weak`) | 9 | 3 or 4 pellets of about 7 each, at most every 1.7 s; melee 10 to 18 | shoots out to about 20 blocks with **no minimum range**; head hits do 2.5x; 40% flee chance |
  | Cinder Adept (`firemage_weak`) | 80 | lobbed fireball at most every 1.3 s: small direct fire damage, then a blast that leaves fire; melee 10 to 18 | immune to fire, takes 40% of explosion damage, hurt by water, mud and snow; 30% flee chance |

  - **Two of our earlier assumptions were wrong.** The fire mage does **not** teleport: nothing in its files does that.
    A different caster (`wizard_tele`), listed from the snowy depths on, blinks at random. And nothing makes the
    shotgunner keep its distance (the engine has a "hide from prey" switch, and it is off); it backs off only by fleeing
    when hurt. Whether the engine spaces shooters out anyway needs an in-game test.
  - **Wind-ups** (animation frame of the hit times frame length): melee 0.15 to 0.3 s, fireball about 0.3 s, TNT throw
    about 0.5 s, shotgun about 0.6 s. The harder the hit, the longer the warning.
  - **Noticing:** they look for targets every half second, need a clear line of sight, and see about 28 to 44 blocks
    sideways. They see to both sides, so there is no sneaking up from behind; the shotgunner alone misses what is more
    than 60 degrees above or below it. The zombie, miner and shotgunner have a short "alert" animation (0.2 to 0.5 s);
    the other two have none.
  - **Being hurt:** someone who hurts them is attacked back unless the flee roll comes up. Nothing in the files gives
    a moment of immunity after a hit, for them or the player, so every pellet of a volley counts. Vanilla Minecraft does give one.
  - **Factions:** Sappers and Scattergunners share a faction (`orcs`) that is hostile to zombies in one direction only.
    The table (`genome_relations.csv`) doesn't say which side starts it: needs an in-game test.
  - **Spawns:** each spot rolls a weighted list. Small spots: Shambler 40%, Sapper 20%, Skitterling 16%, Scattergunner
    8%, a slime that spits toxic blobs 8%, nothing 8%. The fire mage is only in the separate "big" list (12% of rolls,
    against 41% for nothing), and with 7 to 30 times the health of the others it plays as a mini-boss. That list also
    holds two bigger acid spitters, a burning skull, and a rare shaman and worm, the last two without a version of ours yet.
  - **Player rules:** 100 health, no fall damage, and nothing in the player's files heals over time. Nor does the
    player starve: a stomach only punishes eating too much, and the one script that hurts a hungry player belongs to a
    perk (`scripts/perks/food_clock.lua`). The interface warns at 33 health (`UI_LOW_HP_THRESHOLD` in
    `magic_numbers.xml`) by flashing the bar and reddening the screen edges (`shaders/post_final.frag`). The player takes
    only 35% of explosion damage, so TNT and fireball blasts (50 on paper) do at most about 18. How damage falls off
    with distance is in the engine: needs an in-game test.
  - Every kill drops gold: 10, or more for enemies above 25 health (30 for the fire mage).
- [x] **Gold** (2026-12-28, `data/scripts/items/drop_money.lua`, `gold_pickup.lua`,
  `data/entities/items/pickup/goldnugget*.xml`; confirmed from the scripts). A kill is worth 10 for every full 25 points
  of the creature's most health, and at least 10. Up to five nuggets of 10 fall first, the rest in the biggest sizes that
  fit (up to 200000). They vanish after 15 s and are taken by touching them. A tag can keep a creature from dropping any.
  Perks can make gold last, double it, or pay in healing blood money for indirect kills: not built.
- [x] **More enemies of the first two biomes** (2026-12-28, `coalmine.lua`, `excavationsite.lua`,
  `data/entities/animals/*.xml`, `base_enemy_flying.xml`, `genome_relations.csv`; from the files unless marked).

  | Ours (Noita file) | Health | Attack | Behaviour |
  |---|---|---|---|
  | Blight Bloat (`slimeshooter_weak`) | 7.5 | slow poison blob, about 6 and a splash of 7.5, little more than half a second apart | flies; first biome, rarer in the second |
  | Caustic Bloat (`acidshooter_weak`) | 10 | slow acid blob, 6, leaves acid; stays in the attack for over a second | flies; in the "big" lists |
  | Gnawer (`rat`) | 5 | bite 5 to 10 | fast; ones to fours in the second biome |
  | Duskwing (`bat`) | 12.5 | dash 6, bite | flies; twos to fives in the second biome |
  | Cinderfly (`firebug`) | 5 | small fire shot 5, dash 6 | flies; fire-coloured blood, hurt by water; ones to fours in the second biome |

  A dash comes at most every 2 s. Slimes and bats get on, `orcs` go for rats, and rats go for bats and flies. **Needs an
  in-game test:** the bite of the four flyers (their files leave it to the engine's default, 10 to 15), how fast they
  fly, and whether shooters that fly keep a distance. Ours come right up to you. Five more, added the same day:

  | Ours (Noita file) | Health | Attack | Behaviour |
  |---|---|---|---|
  | Brood Bloat (`giantshooter_weak`, `giantshooter_death.lua`) | 50 | none of its own; bursts when it dies (75, 30 px, acid) | flies; three small spitters fly out when a hit takes it below 7.5 |
  | Scorchskull (`fireskull`) | 35 | dash 6 | flies, sheds real fire, hurt by water like the fire mage |
  | Gloamwing (`bigbat`) | 87.5 | dash 12.5; every 4 s a bat that comes alive where it hits | flies |
  | Kilnwasp (`bigfirebug`) | 25 | fireball 5 + 7.5 fire, its burst does no damage; dash 6 | flies, reaches further than the small one |
  | Squib (`goblin_bomb`) | 25 | bomb 25 within 16 px on a fuse of under a second, one every 5 s; blow 10 to 17 | runs fast, flees from 70 % of hits |

  The first two are rare in both biomes, the other three live in the second. `fire` and `rat` hate each other. **Needs an
  in-game test:** whether the big spitter's burst kills its own young when one hit finishes it (ours spares them), and
  whether the skull's blood, an unstable gunpowder, blows up in its own fire (ours doesn't). Still without a version of
  ours from these biomes: the drone, the mine layer, the
  spirit, and the mages of the big spots. Frogs live in the side cave of the first biome and in the fungus caves.
- [x] **Who picks up wands** (2026-12-29, `ItemPickUpperComponent` in `data/entities/animals/*.xml`,
  `base_wand_ghost.xml`, `base_apparition.xml`, `component_documentation.txt`; from the files). Miners, shotgunners, all
  the raiders with jetpacks, snipers, mages and wizards, shamans, robots with hands, phantoms and a few big ones. Not
  zombies, not the little bomb thrower, no animals. They take only wands a player could take, and drop them when they
  die or are kicked. Only the wand ghosts start with one; no kick takes it from them. **Needs an in-game test:** how
  soon one picks its wand up again, and whether it still uses its own attack while it holds one (ours doesn't).
- [x] **Enemies of the third and fourth biomes, first part** (2026-12-29, `snowcave.lua`, `snowcastle.lua`,
  `data/entities/animals/*.xml` and their projectiles, `iceskull_damage.lua`; from the files unless marked).

  | Ours (Noita file) | Health | Attack | Behaviour |
  |---|---|---|---|
  | Rimeskull (`iceskull`) | 37.5 | slow ice shot, 7.5 + 7.5, freezes for under a second, every 0.7 s; dash | flies; when someone hurts it, twelve of its shots in a circle, at most every 10 frames; at war with fire, flies, rats and slimes |
  | Longshot (`sniper`) | 45 | very fast bullet, 25 + 10, every 1.7 s from up to 800 px, with a laser sight | flees from 70 % of hits |
  | Rattler (`scavenger_smg`) | 25 | small bullets, 4 + 10 in a tiny burst, 2.5 a second | jetpack; tries to land before it shoots; always flees when hurt |
  | Lobber (`scavenger_grenade`) | 25 | grenade that hurts on contact, 32, skips four times, its blast does no damage; every 2 s | jetpack; flees from 40 % of hits |
  | Storm Adept (`thundermage`) | 125 | ball of lightning: 37 on contact, 45 and more within 50 px, digs, spares nobody; every 2.3 s | half damage from explosions; lightning heals it |

  Three of the numbers are lower in ours (Rattler, Rimeskull, Storm Adept). `ice` and `orcs` tolerate each other.
  Still without a version of ours from these two biomes: the rocket tanks, the raiders' coward, the
  glue thrower, laser and shield drones, thunder skull, the big worm, and the rare wizards.
- [x] **One or two enemies for each of the deeper biomes** (2026-12-29, `snowcave.lua`, `rainforest.lua`, `vault.lua`,
  `crypt.lua`, `data/entities/animals/*.xml`, the biome versions beside them, `pebble_spawn.lua`; from the files).

  | Ours (Noita file) | Health | Attack | Behaviour |
  |---|---|---|---|
  | Cragback (`giant`) | 150 | throws a stone every 1.7 s, in a slight arc; 10 to 17 up close | slow, never flees; a fifth of the damage from explosions, none from fire, healed by ice; at war with most, not with ice or flowers |
  | Mirefly (`rainforest/fly`) | 75 | 10 to 15, dashes from 90 px | fast flyer, one to a handful together |
  | Thornbell (`rainforest/shooterflower`) | 250 | ten small orbs in random directions every 1.7 s, 3 each, one bounce, turning towards you | rooted; only the player and bosses are its enemies |
  | Pyrebearer (`vault/bigzombie`) | 250 | fireball every 0.7 s, dash, 15 to 20 up close | walks; flees from 35 % of hits; picks things up |
  | Gravegnaw (`crypt/skullrat`) | 330 | 15 to 20, dash | flies; three or four together; only the player and bosses are its enemies |

  **Different in ours:** Noita's stone does nothing by itself; where it lands it gets up as a small living rock that
  flings itself at you. Ours just hits, for 30. The living rock is still to do.
- [x] **Deeper means tougher** (2026-12-29, `data/entities/animals/<biome>/*.xml` and which of them each
  `data/scripts/biomes/*.lua` spawns; confirmed from the files). There is no formula: nothing grows by itself with depth, but
  some biomes spawn their own version of an enemy, and the first one a feeble version of what it shares with the second
  (gunman 9 and 22, pickaxe miner 11 and 25, fire mage 80 and 125, acid creature 10 and 25). Many
  enemies have a version per biome with more health: Longshot 45, 90 in the jungle, 155 in the vault; Rattler and Lobber
  25 and 50 in the jungle; Cinder Adept 125 and 375 in the vault; Storm Adept 125, 375 in the vault, 425 in the crypt;
  Caustic Bloat 25, 100, 150. The jungle's gunmen and medics are tougher than the vault's, which are back at 25 and 18. A
  second run of the same game does multiply all health, by 7 to 25; ours has no such run yet.
  Ours: `Depth.health(kind, layer)`, a table of the same steps in our numbers. Whoever puts an enemy into a layer calls
  `enemy.fromLayer(layer)`; its gold and whoever it calls or bears follow from that. The stats of an `EnemyType` are
  those of the first layer, or of the biome it lives in if it has only one.
- [x] **The raiders' leader, medic and tank, the flamethrower machine, the ice mage** (2026-12-29,
  `data/entities/animals/*.xml` and their projectiles, `leader_damage.lua`, `genome_relations.csv`; from the files).

  | Ours (Noita file) | Health | Attack | Behaviour |
  |---|---|---|---|
  | Warcaller (`scavenger_leader`) | 100, 200 in the jungle, 300 in the vault | two grenades every 0.8 s, 12.5 on contact and 12.5 in the blast | jetpack; a grenade raider appears for every fifth of its health, starting with the first hit; flees from 60 % |
  | Mender (`scavenger_heal`) | 17.5, 50 in the jungle | heals 5 a shot, every half second | jetpack; aims at friends; always flees when hurt; a herd of its own that only rats dislike |
  | Treadhulk (`tank`) | 112.5, 337 in the vault | machine gun, a bullet every 3 frames, 3.75 + 10; grenades below 40 px | slow turning aim; half damage from projectiles, a tenth from fire; never flees |
  | Torchframe (`flamer`) | 50, 100 in the jungle, 150 in the vault | flames every other frame from 10 to 70 px, 11 + 12 | flies; machines and ice are at war |
  | Frost Adept (`icemage`) | 125 | ice ball, 9 + 50 and frozen for a moment, every 2.3 s | freezes liquids and puts out fires within 72 px; weak to fire, a third of the damage from explosions, healed by ice |

  **Different in ours:** the gun and the flames do far less a second (about 20 points; the files add up to several
  times that). The Mender leaves staffs alone, as it would fire them at its friends. **Needs an in-game test:** whom the
  medic counts as a friend besides raiders, and whether its shot also heals the player.
- [x] **Worms, the shaman, the two bottle throwers** (2026-12-29, `data/entities/animals/worm*.xml`, `shaman.xml`,
  `miner_fire.xml`, `alchemist.xml`, their projectiles, `potion_aggressive.lua`, `effect_curse_cloud_01.xml`,
  `genome_relations.csv`, `WormComponent` in `tools_modding/component_documentation.txt`; from the files).

  | Ours (Noita file) | Health | Attack | Behaviour |
  |---|---|---|---|
  | Gritworm (`worm_tiny`) | 75 | bite, 7.5 | through the ground at 3 px a frame when it hunts; only stains it; up to three together in the snowy depths |
  | Delveworm (`worm`) | 500, 3000 in the temple | bite, 25 | 4 px a frame, eats a tunnel of 6 px radius; rare in the mines and the snowy depths |
  | Gorgeworm (`worm_big`, built 2026-12-30) | 3500 | bite, 25 | 5 px a frame, turns even more slowly, eats 10 px; one place in twenty of the larger ones in the snowy depths |
  | Hexer (`shaman`) | 125 | two cursed orbs every 2.5 s, 15 each, speeding up, two bounces | the hit gets a rain cloud for 10 s; flees at 35 %; herd of the mages |
  | Stoker (`miner_fire`) | 50 | a bottle of fire every 2 s, blast 62 | takes 0.4 of explosions and 0.2 of fire; no melee |
  | Brewer (`alchemist`) | 75 | a flask every 1.3 s with one of 14 liquids, good or bad | hardly ever flees; no melee |

  Worms look for someone in a box of 256 px every two seconds, walls or not, and give up after four seconds near them without
  a bite. Drills do 0.4 of their damage to them; holy mountains have a crystal that turns them away. Nearly every herd is
  at war with them except slimes, robots, spiders and bats.
  Ours obey the crystal of a rest room as well, and two perks change whom they come for (`bestiary/api/WormHooks`).
  **Different in ours:** worms are about half as fast; no drill resistance (we have no such kind of damage); bottles and
  flasks don't stop being thrown when 15 lie around. Minecraft lets nothing have more than 1024 health; the bestiary lifts
  that, and before 2026-12-30 the temple's Delveworm had only those 1024. **Needs an in-game test:** whether a worm's body
  can be hit, or only its head (the engine decides; ours: the head).
- [x] **Polymorph** (2026-12-30, `effect_polymorph*.xml`, `polymorph_field.xml`, `chaos_polymorph_field.xml`,
  `mass_polymorph.lua`, `projectile_transmutation.lua`, `sheep*.xml`, `duck.xml`, `genome_relations.csv`,
  `null_room/check.lua`, the game's documentation for modders; what the engine decides is from the pages on noita.wiki.gg
  about the spells, the liquid and the sheep, marked *wiki*).
  - *What it is:* an effect of 600 frames (1200 from the unstable liquid). The engine packs up the whole creature, puts
    another in its place with that one's own health, and unpacks it when the time is up. Whoever is changed can't be changed
    again (*wiki*).
  - *Into what:* a sheep, 2.5 health and very slow; sheep with a bat's wings (7.5) and a fly's (5) exist as well, and the
    wiki sees them come from the mass spell. The chaotic kind makes nearly any creature. None of the sheep, nor the duck
    (2.5), can hurt anyone or leaves gold; a chaotic shape leaves what its kind leaves.
  - *Who eats them:* the herd of the helpless is liked by spiders, flowers, ghosts, healers and the player's friends;
    hiisi don't care; everyone else hunts them.
  - *The spells:* both fields reach 28 px and spare whoever cast them (*wiki*; the files say no friendly fire). The mass
    spell turns everyone within 200 px into sheep at once, its caster too. Bosses, the guardians of the holy mountain and a
    few mages are immune. The transmutation field (48 px) makes a duck or one of the three sheep of any shot, without its
    blast.
  - *A player:* is a sheep with a sheep's health, can't attack or use a wand (*wiki*), and dies if the sheep dies: there is a
    line for it on the death screen. The perks altar's room notices: taking its perks away from someone polymorphed angers
    the gods.

  **Built for players too** (`health/PlayerShape`): it is the same player underneath, so staffs, spells, gold and perks stay;
  health, size and speed are the sheep's, a walking sheep can't levitate, and nothing can be cast, kicked, used or picked up
  with a key. The health they had is back afterwards. Enemies treat them as what they look like: raiders let a sheep be.

  **Different in ours:** 200 ticks; no line of its own on the death screen; there are never more than 24 animals from shots near each other (then the shot is just
  gone). **Needs an in-game test:** whether a player has the health
  from before again (ours: yes); whether an enemy killed as a sheep pays its own gold (ours: no); whether an enemy comes
  back as hurt as it was (ours: yes); how often a sheep has wings (ours: one in five).
- [x] **Worm rain, berserk field and the two friends that spells call** (2026-12-30, `gun_actions.lua`, `worm_rain.xml`,
  `worm_rain.lua`, `remove_ground.xml`, `berserk_field.xml`, `effect_berserk.xml`, `pebble_player*.xml`,
  `wand_ghost_player.xml`, `base_wand_ghost.xml`, `wand_ghost.lua`; from the files).
  - *Worm rain* works for 400 frames. All ground within 256 px goes at once, and every 40 frames one of the biggest worms
    comes from 160 to 300 px above, up to 200 px to the side: ten in all, and they are nobody's friends.
  - *Berserk field* (28 px) gives the same effect as the liquid, for 720 frames after leaving it.
  - *Pebble:* the shot becomes a flying stone of the player's herd with 2.5 health, which throws itself at foes. Blows and
    fire do nothing to it.
  - *Wand ghost:* of the player's herd, 37.5 health, with a wand of the third level. It can't be kicked out of its hold,
    is dropped when the ghost dies, and fires at whoever is within 50 px. A ghost without a wand dies at once.

  **Different in ours:** the pit is 14 blocks wide each way, not 28, and there are never more than 12 of these worms near
  each other; the stone does 4 damage a hit (in Noita its weight does it, by the physics); the ghost takes shocks in full,
  not a tenth, as we have no such kind of damage. **Needs an in-game test:** whether the worms leave again (ours stay).
- [ ] Enemy rosters of the biomes after that (jungle, vault, crypt: read, one or two each built), bosses and where they
  sit.
- [ ] Secrets/easter eggs worth recreating (as original content).
- [x] **Perk rules** (2026-12-27, `data/scripts/perks/perk.lua`, `perk_list.lua` and `play_action` in `gun.lua`;
  confirmed from the scripts). All 106 perks, how altars, rerolls and stacking work, how perks change a shot, and what
  still needs a test in Noita: **`docs/PERKS.md`**. In short: one shuffled list per run, read from the front by altars
  and from the back by rerolls; three to choose from, the rest vanish; perks that change shots run once per projectile
  played, on values the whole shot shares.
- [x] **Staff, flight and kick perks** (2026-12-28, `perk_list.lua` and the scripts it names in `data/scripts/perks/`;
  confirmed from the scripts unless noted). The high-mana and always-cast perks change only the wand in hand, and do
  nothing if you hold none; the faster-wands and extra-slots perks change every wand you carry. All four are permanent.
  An always-cast perk picks from six good modifiers half of the time, otherwise nearly always some modifier. The
  no-shuffle and unlimited-spells perks belong to the world, not the player. Strong Levitation doubles the flight time
  with every copy. Rage-fueled Levitation counts any death of an enemy that has been near you, whoever killed it.
  Levitation Trail leaves a hanging spark 20 times a second for 5 seconds. Telekinetic Kick switches the kick off and
  puts a grab in its place; a stronger kick makes it throw harder. *Compiled engine, so still a guess:* how it picks
  what to grab and how it holds it. What ours do: `docs/PERKS.md`, table A and "Our choices".
- [x] **Perks about enemies, gold, materials and helpers** (2026-12-28 and 29, `perk_list.lua`, the scripts it names in
  `data/scripts/perks/` and their entities in `data/entities/misc/perks/`; confirmed from the scripts unless noted). The
  two relation perks move how all creature groups feel about each other by a fixed step for the whole world. Ghosts of
  dead enemies, retaliation and the shot-eating ghost each run on their own timer. Rat perks add up: every one is another
  throw of the dice each time, and with one of them wild rats turn friendly. The mushroom perks work the same way. The
  helper perk counts how often you walk out of a rest room. The extra legs make you faster only the first time; the
  second kind is never in the shuffled list and shows up only once that has nothing left, or from a rare chest. A staff's
  healing first shots stop for good once you edit it. Changed blood comes with the protection that belongs to it.
  The fullness perk (2026-12-29, also `data/scripts/projectiles/food_clock.lua`) adds damage in step with how far you are
  above three fifths full, only counts food, empties the stomach sooner and hurts when it is nearly empty, short of killing.
  Vomit near you becomes rats with the rat perk about eating. Blood heals its drinker by the amount and doesn't fill them.
  *Compiled engine, so still a guess:* whether the strong-stomach perk also saves you from
  overeating, how climbing with legs feels, and when an invisible player is noticed.
- [x] **Parallel worlds** (read 2026-12-29; `data/biome_impl/biome_map.png`, `data/scripts/biomes/solid_wall_tower.lua`,
  `data/entities/misc/rock_curse.xml`, `data/materials.xml`, `data/entities/buildings/teleport_liquid_powered.xml`,
  `data/scripts/biome_scripts.lua`; from the files). The map repeats to both sides, and `GetParallelWorldPosition` counts
  0 for the main world, down to the west and up to the east; area names say west or east. The outermost column of the map
  on either side is cursed rock at every height, so two of them lie between two worlds. That rock has the highest
  durability there is: of the digging spells only the luminous drill gets through, and the biggest nuke; black holes and
  matter eaters skip it. An invisible curse in each piece of it hurts everything mortal nearby several times a second;
  walking through costs more than the health one starts with. A way down has a fixed place as its target, so from a
  parallel world it leads to the main world's Holy Mountain. The parallel ones exist too, with shops of their own; perks
  come from the one list of the run. Besides that, some bosses have another version there (`parallel_check`,
  `parallel_tentacles`) and give other rewards. **Needs an in-game test:** how fast the curse really kills. Ours: section 7.
- [x] **Potions lying about** (read 2026-12-29; `spawn_potion_altar` and `spawn_potions` in `data/scripts/biome_scripts.lua`,
  `data/scripts/item_spawnlists.lua`, `data/scripts/wang_scripts.csv`, markers counted in `data/wang_tiles/*.png`; from the
  files). They stand on small altars at places marked in the level tiles. A third of those places get an altar. About seven
  times in ten it holds a potion, otherwise something else: powder, eggs, stones with powers, a broken wand, an orb. The
  tiles of the mines have by far the most such places, the snowy depths come next, the coal pits have almost none. Deep
  down a potion is now and then a creature in disguise. **Different in ours:** every altar has a flask, as we have none of
  the other things; no disguised ones.
- [x] **Where the raiders' leader, medic, tank, flamethrower machine and ice mage live** (read 2026-12-29; enemy tables in
  `data/scripts/biomes/*.lua`; from the files). Each has a small share of its tables. Leader: snowy depths, base, jungle,
  and rarely with raiders in the crypt. Medic: base, jungle, vault, there up to three together. Tank: snowy depths, base,
  vault. Flamethrower machine: jungle, vault. Ice mage: of the main biomes only the snowy depths. Ours follow this,
  without the crypt.
- [x] **The bottom of a run and its ending** (read 2026-12-30; `data/biome_impl/spliced/boss_arena`,
  `data/scripts/biomes/boss_arena.lua`, `boss_victoryroom.lua`, `sampo_pickup.lua`, `boss_centipede_update.lua`,
  `teleport_ending_victory_delay.xml`, `ending/sampo_start_ending_sequence.lua`, `rewards/spawn_rewards.lua`; from the files).
  Below the last Holy Mountain a long bridge crosses a sea of lava to a roofed platform with more lava on the roof. The boss
  sleeps above the item the run is about. Picking that up wakes it and loosens parts of the ceiling and the bridge. Some
  seconds after its death a portal opens below the middle of the arena. It leads to a separate hall with a machine on a mound
  and rewards: trophies for special feats, otherwise gold. With the item at the machine everything turns to gold, you too,
  and the last screen says the game is completed. **The choice:** the item can be carried back up to the mountain
  instead. There the number of orbs you found decides which other ending you get, and with some orbs a harder new round
  (New Game Plus) starts. **Ours:** only the normal ending; we have no orbs. **Needs an in-game test:** how the
  item is set off at the machine (that is in the engine; ours goes by nearness), and whether parallel worlds have the boss.
- [x] **The last boss** (read 2026-12-30; `data/entities/animals/boss_centipede/`, mostly `boss_centipede_update.lua`, and
  `data/scripts/biomes/boss_arena.lua`, `boss_victoryroom.lua`; from the files). *Where:* in an arena under the last Holy
  Mountain, at its middle, five blocks above the item the run is about. Until someone takes that item it is busy with it and nothing
  hurts it; being shot doesn't wake it. Taking the item does, and parts of the ceiling and of the bridge come loose.
  *Health:* grows with the orbs found in the run and with each New Game+, ever faster: on our scale about 1,200 with none,
  1,700 with one, 2,800 with three. *Resistances:* blows count double, shots about a third, blasts a fifth, fire, ice and
  lightning a tenth; from 3, 5 and 11 orbs on it gets harder still. *What it does:* one phase after another at random: following,
  rings of slow orbs that pass walls (one more round after the first), a fan of fireballs that split on landing (two more rounds), a helper with
  a short, fast gun (three around it at most, one more per orb), homing orbs from 2 orbs on, orbs that transform from 11 on. It returns to the middle for rings and
  fire and has a shield up: without orbs one that wears down, with any one that swallows shots and makes them its own. Nearer
  than 4 blocks it charges a blast that kills, seen well before; it follows whoever is past 44 blocks, and past 81 it takes
  them to have left, and from then on eats its way through the ground. Every sixth phase it clears lava, acid, sludge and poison around it.
  *The end:* at a tenth of its health its face breaks off and it only rushes, sprays and blasts. At zero it goes to the
  middle and comes apart for two seconds. A portal then opens under the middle and leads to the room where the item is set down, which
  completes the run; with enough orbs another place on the surface does, for more. What lies there as a reward depends on how the run was played.
  **Needs an in-game test:** how fast it really follows, and how much its first shield takes.
- [x] **The guardians of the Holy Mountain** (read 2026-12-30; `data/entities/animals/necromancer_shop.xml`,
  `necromancer_super.xml`, their projectiles `orb_pink*`, `data/scripts/biomes/temple_altar.lua`,
  `temple_check_for_leaks.lua`; from the files). Damage to the building brings a whirl of light for three seconds and then
  one of two creatures, chosen at that moment: the ordinary one until three of those have died in the run, from then on the
  stronger one, whose own death counts for nothing. Damage done while nobody can be sent there is remembered for the next Holy
  Mountain. With the perk for peace nobody comes, and those already there change sides. Neither leaves anything but gold.
  *The ordinary one* flies, has a shield with a radius of 32 px that recovers in 2.5 s, throws a big homing orb with a wide
  blast every 40 frames, and small ones twice as fast within 40 px. Blasts do a fifth. *The stronger one* has half as much health
  again, takes 40% from shots, can't be frozen, transformed or pushed, and has two shields that recover in about a second. Its big
  orbs come in pairs, stray widely and end in twelve splinters; up close it fires almost nine a second. Once a player has been
  near it in plain sight it flies straight at them through everything, faster the further they are, and dissolves all
  material within 40 px. The ordinary one also lives in the crypt, but only from the second New Game+ on.
  **Needs an in-game test:** how much a shield really stops, and how the stronger one's flight feels.
- [x] **Shop rules** (read 2026-12-28; `spawn_all_shopitems` in `data/scripts/biomes/temple_altar.lua`,
  `data/scripts/items/generate_shop_item.lua`; confirmed from the scripts). A coin flip decides whether a shop sells
  spells (two rows) or wands (one row). It has five columns, more with a perk. In one random column an item is on sale at
  half price. A spell costs part of its own listed price plus an extra that grows with the square of the depth, rounded.
  A wand costs a base plus an amount that grows ever faster with depth, give or take a bit; its level follows the depth,
  and half of the wands never shuffle. Goods can be stolen. Ours: `engine/Stock`, `engine/Prices`, own numbers.

## 10. Known gaps (Phase 1)

- The mod **builds with Gradle/Loom** (2026-12-10, Fabric API 0.169.0+26.3) and the engine passes its checks
  inside the build (78 since wrap-around, 2026-12-12). It has **not** been played in game yet (Phase 1, M2).
- Not checked in game: that holding right-click really repeats at the cast delay (client use state, `onUseTick`), that
  the re-equip dip is gone, and that the held staff does not slow or stop sprinting.
- Hold-pose transforms and the `custom_model_data` item-definition format are unverified in game.

- **Second spell batch (2026-12-13, from `data/scripts/gun/gun_actions.lua`, confirmed from the scripts; numbers are
  ours).** Add Trigger / Add Timer (`ADD_TRIGGER`, `ADD_TIMER`): look ahead past modifiers to the next projectile,
  apply those modifiers to it and fire it as a trigger/timer version whose payload is the spell after it. Ours works
  the same way since 2026-12-27, see the check below. Scatter spells (`SCATTER_2`...) are multicasts that
  also add spread. Add Mana (`MANA_REDUCE`) is a modifier with negative mana cost and a little cast delay. Chainsaw
  (`CHAINSAW`) sets the shot's cast delay to zero (the wand's own delay included, confirmed
  2026-12-27) and digs. Critical Plus (`CRITICAL_HIT`) adds 15% crit chance; we use a 5x crit multiplier (community
  knowledge, not found in the scripts; needs a check). Bounce adds bounces; Explosive Projectile adds explosion
  radius and slows the shot; Accelerating Shot starts slow and speeds up.
- **Modifier rules checked again (2026-12-27, confirmed from the scripts unless noted).**
  - *Chainsaw* (`_start_shot` in `gun.lua`, `CHAINSAW` in `gun_actions.lua`): a shot starts from a copy of the wand's
    own values, cast delay included, and the chainsaw sets that to zero. It also shortens the recharge a little and
    adds some spread. Ours does all three (self-test n6; the amounts are ours).
  - *Add Trigger / Add Timer* (`ADD_TRIGGER`): the cards it skips to are moved aside, not drawn, so neither the
    projectile nor the modifiers before it cost mana, and the projectile's own cast delay is not added. A multicast in
    between is skipped without effect. The added trigger replaces the projectile's own. If no castable spell is left
    after the projectile, it fires as a plain one, with its own cast delay. It never wraps to find a projectile. Ours
    does the same (`Shot.fireNextWith`, self-test n1 to n5 and o1 to o6).
  - *Explosions and the caster* (`explosion_dont_damage_shooter`, off by default, set per projectile): the bomb and the
    firebolt hurt whoever cast them; the spark bolt, magic arrow, energy orb, bouncing burst, chainsaw, digging bolt
    and teleport bolt don't. Explosive Projectile doesn't touch the flag, so an explosive spark bolt should spare its
    caster (inferred; needs an in-game test). Ours has the same setting per spell (`BoltParams.blastHurtsCaster`): on
    for Bomb and both Fire Bolts, off for the rest. A blast that spares its caster doesn't push them either (our choice).
  - *Critical hits:* the scripts and entity files hold no base multiplier (it is in the compiled engine), so our 5x
    still needs an in-game test.
  - *Hit trigger on a bouncing bolt:* whether each bounce releases the payload is decided in the engine; needs an
    in-game test. Ours releases it only where the bolt finally stops, and not at all if it times out first.
- **Modifiers and multicasts: the list (2026-12-28, `gun_actions.lua` and `scripts/projectiles/`; numbers and names are
  ours).** Noita has 160 modifiers and 14 multicasts; many of the rest of the row spells below are typed "other".
  - *Batch 1, done:* eight at once, the whole rest of the row (30 uses), a wide scatter of four; six formations; wild
    spread, shorter recharge, longer, shorter and almost no lifetime, gravity down and up, slowing down, light and fast,
    knockback, recoil, more damage that can hit its caster, no damage, no bounce, no blast, a small dense blast.
    Formations: Noita sets the angle after drawing, so the outer of two decides; how the engine spreads the shots over
    the angle is inferred from the spells' names and icons. Its shapes lie in the 2D plane; ours lie level, to your left
    and right (`cast/Aim`).
  - *Batch 2, done:* paths (`Path`, `cast/BoltPath`): weaving, jittering, back and forth, wall-avoiding, hovering,
    turning down or up, level, locked to eighths, circling, spiralling, blinking through walls, orbiting the caster;
    homing kinds: away from foes, short but strong, aim once at launch, speeding up, back to the caster, along your aim;
    trigger on expiry (`ADD_DEATH_TRIGGER`: wherever the projectile ends). Two of Noita's entity files are swapped: its
    orbiting arc flies in circles and its spiral arc winds outward; ours do what their text says. Sideways turns are
    level here, and the spiral always winds the same way (Noita picks a side at random), so that the aim line is right.
    "Rotate towards foes" is what our plain Homing already does.
    *Seen in the client 2026-12-28* (`modifiers`, `modifier_paths` scenarios): formations, gravity, kickback, most paths,
    Growing Hunger, Keen Eye and Bloodhound hit, Cold Shoulder turns away. From `modifier_row` and `modifier_power`: the
    requirements, a split, the refresh, formations of the next projectile, random spells, and the price in health, mana
    and gold. Still to look at: jitter, wall-avoiding, the dense blast, and the copies one by one (self-test only).
  - *Batch 3, done: spells that work on the row* (`RowEffect`, `RowSpells`, type "Other"). Requirements: many foes (8
    within 12 blocks), many projectiles (12 within 10), below 30% health, every other time; otherwise, end. Copies:
    first, last, next two, all, all modifiers, all projectiles, all standing ones, a random one from another staff, the whole cast again.
    Splits in 2, 3, 4 and 10. Staff refresh. The rules are in the class comment of `RowSpells`; worth knowing:
    - A requirement without an end skips just one spell. Its last draw may wrap to a spell it skipped.
    - A copied modifier draws, and the next spell can be that modifier itself, which then counts twice.
    - A refresh doesn't stop the draws of its shot (an earlier note here said so): they go on from the full row, but can
      no longer wrap. Limited spells cast before it in the same shot keep their use.
    - Ours: "every other time" is kept per staff (Noita has one for the whole world), and one shot casts at most 600
      spells, copies included. The aim line doesn't know nearby bolts or random picks, so it leaves those out.
  - *Batch 4, done: chance, more of the next, power for a price.* Any spell, projectile, standing spell or modifier; a random spell
    of the row once, three times, or three of them (for one use each). The next projectile 2 to 6 times over in a
    formation: only if it comes straight after, each extra one for its mana, and without a payload. A gamble on damage;
    damage from the staff's mana, the caster's health or a twentieth of their gold; mana from health. Health is paid, not hit: no armour or perk
    protects from it, and it never takes the last point. Random spells and the gamble are left out of the aim line.
  - *Batch 5, done: what a projectile does besides flying and hitting* (`Extra`, carried out by `BoltExtras`). At each
    bounce: a blast, a small one, bubbles, four copies, sparks (only the last one added counts). On its way: throws fire
    or sparks, sheds copies (all round, down, up, left hanging), hurts what is near. Once: takes in the caster's other
    projectiles, splits off two copies, falls apart when falling or slow. At its end: 8 copies, 8 little bombs, goes on
    5 times. Also passing through blocks, and chill. As in Noita what comes out is a plain copy, without the shot's
    modifiers or a trigger. Ours: "eight around" means the corners of a cube, a chain that ends on a wall goes on away
    from it, and one projectile brings forth at most 60 others.
  - *Batch 6, done:* four discs, fireballs, bombs or copies circling the projectile; fire, sparks or a pull that clings to
    what it hits (10 seconds, one of a kind per creature; the creature itself is spared,
    also from being thrown about); a pull at each bounce; sends
    away what it hits; jumps to a foe within 3 blocks; some other dangerous spell at the end; sets alight; always
    critical on burning, wet, oily or bloody creatures (stains come from the materials mod through `Conditions`).
    Checked in a world by `ModifierGameTest`, with batch 5.
  - *Batch 7, done:* curses (5 seconds; wasting adds up, the others give a quarter more damage from projectiles, blasts,
    kicks or lightning, `cast/Curses`); turn to stone (kills below 40% health); faster but one in ten goes out; cast from
    where the caster stands; every projectile in the air becomes a Cataclysm, a saw, a comet, a grave mark or a void
    (within 48 blocks, whoever cast it, without its blast or payload; `Area.Kind.TURN`). Checked by `ModifierGameTest`.
  - **Every hit counts in full** (2026-12-29; `invincibility_frames` in `component_documentation.txt`: 0 for all creatures
    but a few ghosts). Minecraft lets a creature that was just hit ignore weaker hits for half a second, so of three
    bolts at once two did nothing. Hits and blasts of staffs now lift that for creatures (`SpellDamage.hit`), not for
    players. Areas that hurt at intervals still go by Minecraft's rule.
  - *Batch 8, done: materials* (`cast/MatterExtras`). Trails of water, oil, acid, sludge and black powder, which also cover
    what they hit; lines of fire, lightning, powder or sludge between projectiles that have the same one (within 8
    blocks, for 2 seconds); changes of what it passes (water to sludge, blood to acid, molten rock to blood, sludge to
    acid, any liquid to blasts, ground to sand, all to something random); a shot that eats the ground; ground that falls
    where it ends; creatures covered in ooze explode; every projectile in the air becomes acid. Checked by
    `SpellMatterGameTests` in the materials mod. Without that mod only the lines of fire and lightning do something.
  - *Batch 9, done:* eight colours (one of them unseen; as in Noita they cost nothing and cast a little faster) and a
    rainbow trail; a charge that leaps to the next creature; stronger for every foe around (a sixteenth of their health,
    each foe once in 2 seconds, at most 40); light rays at bounces, all round and as four spokes; a shield that turns away
    five shots at its front (enemies' own through the hook `cast/OtherShots`); a staff that recharges in exactly 1.5 seconds,
    set when it is played, so that what comes later still counts. What Noita's electric charge does beyond its damage is in
    the engine: the leap is ours and needs an in-game look.
  - *Batch 10, done:* homing to staffs that lie about (item entities; other places through `BoltPath.STAFFS`); vines all
    round and out of who is hit; two short beams at a bounce; wider beams (lanterns only, as in Noita); a lamp
    (`cast/Glow`, a light block that travels along); the five passive spells (`Passive`, `cast/Passives`): two lights, of
    which one shocks, a ward all round and one in front (five shots, one back every 2 seconds; ours), and a wisp whose
    shots get stronger with the health its holder has lost. Played, a passive passes the turn on. Eight pipe and five
    harp notes, which do nothing but sound.
  - *Batch 11, done:* a moment out of this world (a third of a second, longer with a longer lifetime; unseen and
    unhurt, then 10 seconds of waiting), and the spell that ends everything (`cast/Finale`): 14 scenes of 5 seconds as in
    Noita, but each made of our own spells. Noita turns creatures into others in scene 7 and enemies into its shop
    guardians in scene 10; here those are storm balls and enemies healed in full. Noita only gives it to who has found
    everything; here it never turns up by chance (`SpellDepth.turnsUp`), and nothing gives it yet.
  - *Batch 12, done:* no kick (never less than none: it can't push you forward), and powder that crackles where it ends.
    With this every modifier, multicast and "other" spell of Noita's that is switched on in its list is here, but for
    those under "left out".
  - *Batches 6 to 13 seen in the client 2026-12-29* (scenarios `modifier_clings`, `_matter`, `_light`, `_passives`,
    `_finale`, `_thralls`), each as described above. A creature knocked out of Minecraft's own water is dry at once; only the
    pack's water stains.
  - *Compared id by id 2026-12-30* (`docs/MODIFIERS.md`), which turned up three gaps, now closed. Noita has two plain
    homings (`homing.xml`, `homing_rotate.xml`): one only turns the projectile (our Homing), the other brakes it and pulls
    it to the foe, so slow ones speed up and it also comes back to a foe behind it (Lodestone). Creatures covered in
    spirits explode too (Strong Drink, Last Round), as those in ooze do. And "All to ..." turns enemies' own shots as well
    (`all_nukes.lua` takes everything tagged as a projectile); what comes out stays its shooter's and can hurt you.
  - *Left out:* X-ray (Noita's lifts its fog of war, which we don't have), and Noita's portal spell, which belongs to a secret place we don't have.
  - *Batch 13, done:* the two that need enemies on the player's side (hook `cast/Thralls`). Charm: a blighted enemy
    fights for you for a minute (`effect_charm_short.xml`: 3600 frames), then it is an enemy again, and it is worth its gold
    all the while. Raising: Noita marks who is hit for 200 frames, and a body that dies in that time floats up as a harmless
    helper that draws enemies; ours gets up as what it was, with 40% of its health, for a minute, at most 8 at a time
    (`entity/Risen`, checked by `EnemyStaffGameTest`).
- [ ] **One set of values per shot (2026-12-27, `draw_shot` in `gun.lua`).** The engine now works this way (self-test
  p2 to p4). The scripts show both rules, but the last step is in the compiled engine, so look at each once in game:
  - The modifiers of a shot are handed over once, after all its spells are drawn, so they apply to every projectile in
    the shot, also those drawn before the modifier.
  - A trigger's payload is a shot with values of its own, cast delay included, so the cast delay of payload spells (and
    a chainsaw's reset) doesn't reach the wand. Recharge is one shared value, so payload spells do change it.

  *Test wands ready 2026-12-27:* a throwaway local mod, `Noita/mods/arcana_shot_tests` (our own Lua, not in this repo,
  never published), replaces the starting wands with four and prints the cast delay after each shot. Turn it on in
  Noita's Mods menu and start a new run.
  1. Double Spell, Magic Arrow, Bounce, Spark Bolt, Magic Arrow, at a wall. The arrow of the first shot bounces: as we
     have it. It stops, like the second shot's: a modifier reaches only what is drawn after it.
  2. Spark Bolt with Trigger, Explosive Projectile, Spark Bolt, Spark Bolt. About 13 frames after the first shot: as we
     have it. About 56: payload cast delay does count.
  3. Explosive Projectile, Spark Bolt, Spark Bolt. About 53 frames after the first shot, to compare with 2. Fired at
     your own feet it also shows whether an explosive spark bolt spares its caster, as we have it.
  4. Bounce, Spark Bolt with Trigger, Magic Arrow, at a wall. Shows whether the payload is released at the first
     bounce, at every bounce, or only where the bolt ends, as we have it.

## 11. Minecraft features taken out

The test is section 1's question: is this in Noita? The terrain rules live in `staves/` under `rules/` for now, and move
to `core` or `world` when those exist; removing the mobs lives in `bestiary/` under `vanilla/`. The server rules have
in-world tests (`src/gametest` in each mod, run by `./gradlew :staves:runLoadCheck` and `:bestiary:runLoadCheck`).

| Minecraft feature | Now | Code |
|---|---|---|
| Blocks drop themselves, ores drop experience | A destroyed block drops nothing, however it breaks. Containers still spill what was in them, shulker boxes included | `rules/NoBlockDrops`, `mixin/BlockExperienceMixin` |
| Digging by hand and with tools | Nobody breaks blocks by hand outside Creative, whatever they hold: only spells dig | `rules/NoHandDigging` |
| Punching | A kick (section 9): F with anything in hand, or left click with anything but a staff in hand, so nothing you hold hits. Weak damage; shoves creatures, loose items, lit bombs, TNT, falling blocks, boats and carts; a creature carrying a staff drops it; breaks no blocks; other players are not kicked unless `FRIENDLY_FIRE` is on | `rules/Kick`, `client/KickControls`, `client/KickAnimation` |
| Swapping items with the off-hand on F | F kicks. The swap comes back only if you give one of the two its own key | `client/KickControls` |
| Outline on every block you look at | Only blocks in the tag `arcana_staves:interactable` (chests, barrels, ender chests, shulker boxes). An item on the ground glows while you aim at it within 4.5 blocks | `client/InteractHighlight` |
| All mobs: monsters, animals, villagers, bosses | None gets into a world, whatever makes it: natural spawns, new chunks, spawners, structures, spawn eggs, breeding. Mobs saved in an older world are gone for good once their chunk loads with the mod. Only mob types registered under `minecraft:` are stopped, so our enemies need types of their own; a reskin that keeps the vanilla type would be stopped too. `/summon` still works (it needs command rights), for the dev menu's practice target | `bestiary`: `vanilla/NoMinecraftMobs` |
| Killing the Ender Dragon to leave the End | There is no dragon, so the fight counts as won when you arrive: the way home is open and there is no boss bar. The End itself has no place in Noita either; that is for `world` | `bestiary`: `mixin/EnderDragonFightMixin` |
| Hearts, hunger, healing by itself, fall damage | 100 health in a bar and none of the other three (section 3b). `/gamerule arcana_bestiary:player_health false` brings them back for tests | `bestiary`: `health/`, `client/HealthHud` |
| Only jumping, and falling to your death | Hold jump to levitate (section 3c); no fall damage (section 3b) | `rules/Levitation`, `rules/Flight`, `client/FlightHud` |
| Crafting, smelting, brewing, enchanting, repairing | Minecraft's recipes match nothing, and right-clicking a workbench, furnace, anvil, enchanting table, brewing stand or beacon does nothing, so the staff in your hand casts instead. Recipes and blocks of our own mods work | `rules/MinecraftFeatures`, block tag `arcana_staves:minecraft_only`, `mixin/MinecraftRecipesMixin`, `mixin/MinecraftBlocksMixin` |
| Sleeping, and beds and respawn anchors as the place you come back to | They do nothing. You come back at the world's start | the same tag |
| Coming back after death, with your items on the ground | Not in the descent: you stay dead until a friend wakes you, and with nobody alive the run is over (section 7) | `world`: `run/Fallen` |
| Experience | No orbs, no bar or level above the hotbar | `rules/MinecraftFeatures`, client `NoExperienceBarMixin` |
| Advancements, recipe unlocks, the hints to find and punch a tree | Not earned, not shown. Advancements of our own would work. The hints for moving and looking stay | `mixin/MinecraftAdvancementsMixin`, `client/NoTreeHints` |
| Placing blocks, lighting fires, tilling, bone meal | In survival Minecraft's items do nothing to a block. Creative builds as before; blocks and items of our own mods, and what our mods place, are not touched | `rules/MinecraftFeatures`, `mixin/MinecraftItemUseMixin`, `mixin/MinecraftBlockPlaceMixin` |
| Loot: ore, food, seeds, blocks, tools, weapons, armour | Minecraft's loot tables give nothing of Minecraft's, wherever they are used, so its chests are empty. What a mod adds to them stays, and so do loot tables of our own mods, what already lies in a chest, and what spills from a broken container | `rules/NoMinecraftItems` |
| Buckets, boats, and using tools, weapons and armour with a right click; gliding with elytra | They do nothing in survival; a bucket doesn't fill or empty a cauldron either. Food, potions and books work. Carrying liquids comes with the flasks of `materials` | `rules/NoMinecraftItems`, `mixin/MinecraftItemUseMixin`, `mixin/MinecraftBlocksMixin` |
| Changing a staff anywhere | In the descent only in rest rooms | `world`: `rest/StaffEditing`, `mixin/SetStaffSpellsMixin` |
| Picking items up by walking over them | The use key takes the item you aim at, within 4.5 blocks; it glows, and a line says what it is. With no room left it changes places with what is in your hand; a loose spell stays where it is when you carry 16. Walking over it does nothing, except for items in the tag `arcana_staves:touch_pickup` (empty now; gold nuggets and hearts are not items here and always come by touch). A staff on the ground never vanishes. Creative keeps Minecraft's way. Staffs and spells of the descent work the same (section 7) | `rules/PickUp`, `mixin/NoTouchPickupMixin`, `client/PickUpControls`, `client/InteractHighlight`; `world`: `rest/Pickup` |

From crafting to loot, mining and hitting with tools, and picking up by touch, there is one switch: `/gamerule arcana_staves:minecraft_features true`
brings them all back.

### What Minecraft still has: "Is this in Noita?"

Gone through on 2026-12-28, against the game files. **Nothing here has been changed**; what was a plain
"no" has moved to the table above. The first table needs a decision
from you or belongs to a mod that isn't built yet; the second is in Noita as well and stays.

| Still in survival | Is this in Noita? | Suggestion |
|---|---|---|
| 36 inventory slots, 9 in the hotbar, the off-hand | Different: 4 wands, 4 items, and a row of 16 for spells | Needs a design; belongs with the staff screen |
| Coming back after death, with your items on the ground | No. Death ends the run; only the Extra Life perk brings you back | Your call, for two players: the run ends for both, or a friend can bring you back |
| 36 inventory slots, 9 in the hotbar, the off-hand | Different: 4 wands, 4 items, and a row of 16 for spells | At most 16 loose spells, kept out of the hotbar and shown as a row in the staff screen (section 3). The rest needs a design |
| The crafting grid and recipe book button in the inventory | No | Both are still drawn but do nothing. Goes with the inventory design |
| Sprinting and sneaking | Partly: one running speed in the player's file; the engine also knows a run button, not checked what it does | Always run at one speed. Try it in Noita first |
| Fishing, farming, bees, composters | No. Grass, fungi and vines do grow there | Goes by itself: without mobs, crafting and block drops there is little left of it. `world` won't place any |
| Villages, trading posts, bells, strongholds, the Nether and the End | No. Noita has places of its own, joined by portals | `world` replaces the whole map |
| Redstone, rails, pistons, dispensers | Partly: pressure plates, mine carts and electricity | `world` places only what it needs |
| Bar that points to other players, names above heads, death messages | Noita has one player | Keep: useful for two |
| Statistics page | Yes, but about runs, kills, spells and perks | Later, as a page of our own |

| Still in survival | Is this in Noita? |
|---|---|
| Rain, thunder, day and night | Yes: rain, fog, wind and lightning on the surface, and a day that passes |
| Eating, without hunger | Yes: you can eat and drink materials, and eating too much hurts. Food still does what Minecraft says; its own rules come with `materials` |
| Potions and splash potions | Yes, as flasks of liquid; real ones come with `materials` |
| Drowning, burning, lava, freezing, poison | Yes. You can hold your breath for 7 seconds there; Minecraft gives 15 |
| TNT, chests, mine carts, books, note blocks | Yes: explosives, chests, mine carts, tablets and books, instruments |
