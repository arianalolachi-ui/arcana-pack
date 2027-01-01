# Arcana (working title): a Noita-style mod pack for Minecraft Java 26.4 (Fabric)

Full design: `docs/DESIGN.md`. Current phase and milestones: `docs/PHASE1_PLAN.md`. Drawing your own staves:
`drawings/README.md`. Working with Claude Code: `CLAUDE.md`.

This is a fan project. It is not affiliated with Nolla Games or Mojang, and it contains no files from Noita: the
mods are inspired by Noita's design, with all names, art and numbers our own.

## What is in this folder

| Path | What |
|---|---|
| `staves/` | The first mod: spell/staff engine, items, commands, 3D models |
| `staves/src/main/java/.../engine/` | Pure-Java staff engine. **Compiled and tested.** |
| `staves/src/main/java/.../{cast,component,item,registry,command}` | Minecraft glue. **Written, never compiled.** |
| `bestiary/` | The second mod: thirty-five enemies, two guardians of the rest rooms and the boss at the bottom, the gold they drop, and player health. It also keeps every Minecraft mob out of the world |
| `perks/` | The perks mod, needs `staves`: perks, a test altar and rerolls. Rules in `engine/` (pure Java, self-tested) |
| `world/` | The descent: a seeded dimension of cave layers with rest rooms and shops. Needs the other three mods |
| `tools/generate_perk_assets.py` | Draws the perk icons and the altar blocks |
| `materials/` | A mod in the works: falling-sand materials as blocks (milestone M5) |
| `tools/generate_material_assets.py` | Regenerates the materials' placeholder textures, models and names |
| `tools/generate_assets.py` | Regenerates the 5 tier models, textures, item definitions, lang file, `docs/staff_preview.png` |
| `tools/drawing_to_model.py` | Turns your front + side drawings into a 3D staff skin |
| `drawings/` | Your drawings go here |
| `docs/SPELLS.md` | Noita's projectile spells and ours: done, to do, waiting |
| `docs/DESIGN.md` | Staff rules, tiers, spells, roadmap, Noita-check list |
| `docs/PHASE1_PLAN.md` | Phase 1 goal, milestones, exit criteria |
| `docs/PERKS.md` | Every Noita perk, how a run offers them, and where ours stand |
| `tools/kanban/` | Source of the project's kanban board page (a claude.ai artifact) |
| `.claude/skills/noita-reference/` | Claude Code skill: unpacks your own Noita install's data (outside this repo) and looks up spells, perks, biomes, text |

## First steps on the PC

1. Install **JDK 25** and (optional) Blockbench. Open this folder in your editor.
2. Versions in `gradle.properties` match the `26.4` branch of FabricMC/fabric-example-mod (checked 2026-12-12):
   Loom `1.19-SNAPSHOT`, Loader `0.20.1`, Fabric API `0.169.3+26.4`, Gradle 9.8.2. To play a built jar in your own
   game, it needs Minecraft 26.4 and Fabric API 0.169.3+26.4 in its mods folder.
3. Run the engine self-test (no Minecraft needed). Expected: `engine self-test: 291 checks, 0 failures` or more.
   ```
   javac -d /tmp/arcana-out staves/src/main/java/dev/arcana/staves/engine/*.java staves/src/test/java/dev/arcana/staves/engine/EngineSelfTest.java
   java -cp /tmp/arcana-out dev.arcana.staves.engine.EngineSelfTest
   ```
   (or `./gradlew :staves:engineSelfTest`)
4. `./gradlew build`. Builds `staves/build/libs/arcana-staves-<version>.jar` and runs the engine self-test.
   GitHub Actions runs the same build on every push.
5. `./gradlew :staves:runClient`, make a world, then:
   ```
   /give @s arcana_staves:apprentice_staff
   /staff set 1 spark_bolt
   /staff set 2 double_spell
   /staff set 3 fire_bolt
   /staff refill
   ```
   Tap right-click: one shot per tap, the staff moves to the next spell. Hold right-click: it keeps firing, one shot per
   cast delay, then recharges after the last spell. Also try `/staff info` (shows the next slot), `/staff reset`,
   `/staff spells`. `/staff find 3` gives a random staff as found at depth 3 (1 to 7).
6. Check the **hold pose** and the **animated gem** in hand, in the inventory and on the ground.

### Staff screen and cast swing

Hold a staff and press **I** for the staff screen. Its stats (slots, mana, mana charge, cast delay, recharge,
spread) are on the left, its row of spell slots on the right, and spells to put on it below. Click a spell and then a
slot, or drag it on. Click a slot to pick its spell up (drop it on another slot to move or swap it, anywhere else to take
it off), and right-click a slot to empty it. Changes save at once and send the staff back to its first slot.

On a run in the descent the spells below are the ones you own, 16 at most: bought, or taken off a staff. They keep the
uses they have left. In Creative, and outside the descent, every spell is there for free, with a tab for each kind, a
search box and a scroll bar (mouse wheel or drag).

Each cast swings the staff, cycling through three swings: top right to bottom left, left to right, then bottom
left to top right. A smooth white line follows the staff's crystal. Other players see the same swing and line.

### Terrain rules and the kick

Minecraft features that Noita doesn't have are being taken out (`docs/DESIGN.md` section 11). So far: destroyed blocks
drop nothing (containers still spill), nobody digs by hand outside Creative, and only containers show an outline. **Items on
the ground** are taken with the use key (right click): the one you aim at glows. With a full inventory it changes places
with what you hold. Hitting is replaced by a **kick**: press **F** with anything in hand, or
left click with anything but a staff. It barely hurts, but it shoves creatures, loose items and lit bombs away. F no longer
swaps items with the off-hand; to get the swap back, give it or the kick another key under Controls.

Minecraft's own **crafting, workbenches, furnaces, enchanting, beds, experience and advancements** are off as well. In
survival nobody **places or mines blocks** by hand, **buckets, boats, tools and armour** do nothing, and **Minecraft's
chests are empty**; Creative builds as before. To have all of it back in a world: `/gamerule arcana_staves:minecraft_features true`. What Minecraft still has, and whether it is
in Noita, is listed in `docs/DESIGN.md` section 11.

### Levitation

Hold **jump** to fly, as in Noita. The orange bar under your health is the charge: 3 seconds, refilled in half a second
on the ground and slowly in the air once you let go. There is no fall damage. Creative keeps Minecraft's own flight.

### No Minecraft mobs

The `bestiary` mod keeps every Minecraft mob out: monsters, animals, villagers and bosses. **Opening an older world with
it removes the mobs saved there for good**, pets and villagers included, so use a copy of a world you care about. Only
`/summon` still makes them. `./gradlew :staves:runClient` starts without the bestiary; `./gradlew :bestiary:runClient`
starts all three mods.

### Player health

With the `bestiary` mod a player has 100 health, shown as a bar in the top right corner instead of hearts. Falling does
nothing, there is no hunger, and nothing heals by itself. Minecraft's own damage and healing count five times over. To
get Minecraft's health back in a world, for a test: `/gamerule arcana_bestiary:player_health false`.

### Enemies and gold

Thirty-five enemies: Shambler, Skitterling, Sapper, Scattergunner, Cinder Adept, Blight Bloat, Caustic Bloat, Gnawer,
Duskwing, Cinderfly, Brood Bloat, Scorchskull, Gloamwing, Kilnwasp, Squib, Rimeskull, Longshot,
Rattler, Lobber, Storm Adept, Cragback, Mirefly, Thornbell, Pyrebearer, Gravegnaw,
Warcaller, Mender, Treadhulk, Torchframe, Frost Adept, Gritworm,
Delveworm, Hexer, Stoker and Brewer. All of them live in the
descent, each in the layers it has in Noita. To meet them elsewhere use their spawn eggs in Creative, or
`/bestiary spawn <enemy|all> [count]` in Survival (they leave Creative players alone); `/bestiary clear` takes them away. A bomb at your
feet can be kicked back. Water kills what burns, and a shot to the head hurts a Scattergunner most.

Raiders and adepts pick up a staff that lies in their way and fire it at you. Kill or kick them to get it back.

Enemies and bosses show their Noita names in the game (the table is in `docs/DESIGN.md` 3b); commands use our ids, and so does this page.
The boss of the last hall is the Deepwright (shown as Kolmisilmä). It waits at the bottom of the descent (`/descent bottom`); to meet it elsewhere, use `/bestiary boss` (it hangs there asleep) and
`/bestiary boss wake`; `/bestiary boss 3` makes it a harder one. Shots barely scratch it: kick it, stay out of the red rings,
and don't count on walls against its orbs. `/bestiary boss does rings` (or `fountain`, `helper`, `seekers`, `slam`, `rage`) makes it do that next.

**With more health for enemies:** the host opens the pause menu, then "Enemy health...", and picks 1x to 3x for this world,
for enemies and for bosses separately. `/enemyhealth 1.5` and `/bosshealth 1.5` do the same; without a number they show it to anyone. It works without cheats; guests can only look.

The two guardians of the rest rooms are the Keeper (shown as Stevari) and the Wroth Keeper (Skoude). Damage a rest room to meet
them, or use `/bestiary guardian` and `/bestiary guardian enraged`. Single shots end on their shields; fire many in a row, or get
inside. No wall keeps the second one away.

A kill drops gold that lies for 15 seconds. Walk over it to take it; the count is next to your health. All players share
one purse: whoever picks gold up, everyone can spend it on shops and perk rerolls. A new run starts with none. For tests: `/bestiary gold <amount>` and `/bestiary drop <amount>`.

### Dev test menu

In the dev client (`runClient` only; players never get it), press **K** in a world to open a menu of labeled buttons
that run the test commands for you: give any staff tier, load a ready-made test row into the held staff (with what to
expect in each button's tooltip), staff info, refill, back to slot 1, clear, Creative mode, and spawn or remove a
target. Each button sends normal commands as you, then closes the menu so the results show in chat. The world needs
commands allowed (a Creative world has them on). Rebind it under Controls, "Arcana (dev)". To add a test, add a
button to `columns()` in `staves/src/client/java/dev/arcana/staves/client/dev/DevTestScreen.java`. To get the menu in
a normal install, start the game with `-Darcana.devtools=true`.

The dev client keeps its worlds, options and logs in `staves/run` unless you set `arcana.runDir` (an absolute path)
in your personal `~/.gradle/gradle.properties`. Put it on a fast drive: Minecraft touches the `saves` folder on every
keystroke while you name a new world.

Each time you join a world in the dev client you are also handed a **Test Staff (all spells)**: a Celestial staff in
hotbar slot 1, selected, holding every projectile spell (triggers included) in the order they are registered, with
no modifiers or multicasts. The previous one is removed first. Code: `staves/src/main/java/dev/arcana/staves/dev/DevTestStaff.java`.

### Trying perks

`./gradlew :perks:runClient` starts the dev client with the staves and perks mods. In a world with commands allowed:

```
/perk altar             an altar with three perks in front of you, and a reroll stone beside it
/perk give ricochet     take a perk without an altar (Tab lists them, /perk all explains them)
/perk list, remove <perk>, clear, reroll, upcoming, newrun
```
Point at a perk to read what it does, right-click to take it, for everyone in the run; the others vanish. Right-click the reroll stone for other
perks (it costs gold: 100, then double each time; `/bestiary gold 1000` gives you some). Your perks show at the top left,
and what you just got is spelled out for a few seconds. All 104 are listed in `docs/PERKS.md`, table A. If you swapped the staff's mouse buttons so
that left click casts, put the staff away to take a perk: right-click only aims then.

`./gradlew :perks:perkSelfTest` checks the perk rules, `./gradlew :perks:runLoadCheck` altars and effects in a headless
world.

### Materials prototype

`./gradlew :materials:runClient` starts a client with only the materials mod. Make a **new** Creative world for it.
Thirty-five blocks (Natural Blocks tab): Loose Sand, Flowing Water, Oil, Molten Rock, Smoke, Steam, Flame, Blood, Blight
Sludge, Acid, Black Powder, Ooze, Blight Gas, Acid Fumes, Blighted Rock, Loose Earth, Rubble, Spirits, Venom, Loose Coal, Loose Snow, twelve magic liquids, Copper Dust and Cleansing Salt. What the newer ones do, and the stains they
leave on you, is in `docs/DESIGN.md` section 7. Sand piles up and
sinks through liquids, oil floats on water and burns, molten rock turns water to steam and cools to blackstone, and
steam rains back down. Liquids fill a block by eighths, so pools end flat and a single block becomes a puddle.

**Flasks** (Tools tab): stand in a liquid with one in your hand and it fills. The attack button sprays, the use button
throws it, sneaking and holding the use button drinks. The tooltip says what is in it. A **Pouch** does the same with powders: stand on some to fill it, attack to pour, use to
toss. The magic liquids, what they do and what they make together: `docs/DESIGN.md` section 7.

| Command | What |
|---|---|
| `/arcana testbox [size] [layers\|sand\|water\|fire\|lava\|powder\|acid] [depth\|cube]` | Builds a glass room in front of you (default 24, layers, 16 deep), starts it after 2 s and measures it for up to 30 s |
| `/arcana testbox remove` | Clears the room away |
| `/arcana blob <material> [radius]` | A ball of material above the spot you look at |
| `/arcana stain <stain> [percent]`, `/arcana stain clean` | Splashes you: `soaked`, `oily`, `bloodied`, `oozy`, `blighted`, `tipsy`, `envenomed`, and the magic ones: `flickering`, `enraged`, `charmed`, `veiled`, `muddled`, `quickened`, `featherlight`, `galeborne`, `warded`, `glimmering`, `mending`, `waning` |
| `/arcana pool <liquid> [blocks]` | Pours a liquid into the hollow you look at |
| `/arcana spark [ticks]` | A discharge into the nearest water or metal, or one every tick around you for so long |
| `/arcana sim hud` | Readout: tick and simulation time, cells, writes, packets, FPS |
| `/arcana sim stats [reset]` | The same as numbers in chat |
| `/arcana sim budget <ms>`, `writes <blocks>`, `radius <blocks>` | Limits per tick (2 ms, 4096, 48 by default; a restart resets them) |
| `/arcana sim adaptive on\|off` | Whether the limits shrink when server ticks get slow |
| `/arcana sim pause`, `clear` | Stop or carry on; remove all materials around you |

A test box prints its result as a table row and adds it to `arcana-materials-results.md` in the game folder. How to
measure for M5: section 7 of `docs/DESIGN.md`.

### The descent

`./gradlew :world:runClient` starts the dev client with all mods. **Make a new world: that puts you straight into a run.** Others
only have to join; no commands and no operator rights are needed. Whoever joins later starts at the last rest room the others
reached, and whoever leaves comes back where they were. The commands below are for testing and need commands allowed.

Worlds made before 2026-12-30 don't fit any more, because the descent has become deeper: make a new one. A run saved before the
new rest rooms can't go on either: the next player to join starts a new run by themself.

```
/descent new            start another run with everyone who is online; takes everything they carry
/descent join           back to the current run, at the last rest room anyone reached
/descent info           its seed and progress
/descent wake           for testing: brings the dead back, as the Waking Stone in every rest room does
/descent world 1        for testing: the same layer in a parallel world; -1 is the first to the left, 0 the main one
/descent bottom         for testing: onto the bridge below the seventh layer
/descent find mender    for testing: to where this enemy waits, in the main world or one to the right
/descent layer 1       for testing: to the top of a layer (1 to 7); also staff, flask, heart, enemy, portal (its way down), rest
/descent rest 1 shop    for testing: to a part of the first rest room: pools, pedestal, stone, altar, perks, reroll, foot, ledge, shaft, chamber
```
Follow the lamps into the cave mouth, and step into a glowing pool at the bottom of a layer to reach the rest room. Its way out is the
narrow way up behind the perk altar: fly up to the ledge and drop down the shaft. Breaking its walls angers the gods.
Staffs on pedestals and goods in the shop are taken with the use key (right-click); point at one to read what it is. Shops take the gold that enemies drop
(`/bestiary gold 500` for testing). Only a staff's spells are tied to rest rooms: staffs can be dropped and swapped anywhere.

Whoever dies stays dead and watches a living player until somebody uses the Waking Stone of a rest room. When nobody is
alive the run is over: the screen then offers a new run or the way back to the menu.

Below the seventh layer the Deepwright (shown as Kolmisilmä) sleeps over the Quintessence. Take it, beat the boss, step into the pool that opens and
carry the Quintessence to the machine in the last chamber: that wins the run for everyone.

`./gradlew :world:worldSelfTest` checks layouts, shops and spawn tables; `./gradlew :world:runLoadCheck` plays a run from
top to bottom in a headless world.

## What has been verified

On 2026-12-03 (and again on 2026-12-08 for the per-shot casting update) the code was compiled with `javac` against the real **26.3 client jar** and **Fabric API 0.166.2+26.3**
from your Minecraft install. That caught and fixed: `displayClientMessage` (now `sendOverlayMessage`), and
`CreativeModeTabs.COMBAT` being private (now referenced by its registry key). Everything else, including `Identifier`,
`Permissions`, `Vec3`, `indirectMagic`/`hurtServer`/`igniteForSeconds`, `CustomModelData` and the Fabric event packages,
matched.

On 2026-12-10 the **Gradle/Loom build passed** on the first try (Gradle 9.8.2, Loom 1.19-SNAPSHOT, Fabric API
0.169.0+26.3, JDK 25): main and client source sets compile with no errors, `engineSelfTest` runs inside `./gradlew build`
(59 checks then, 0 failures), and the jar contains the expanded `fabric.mod.json`, both entrypoints and all assets.
`./gradlew :staves:runClient` reaches the title screen in under a minute with `arcana_staves 0.1.0` loaded, its
initializer run, its resources in the resource reload, and no errors or model/texture warnings in the log (the only
warning, about an empty `staves/build/resources/client` folder, is harmless: the client side has no resources).

On 2026-12-12 a dev-client run (driven through computer use) checked: the staff screen opens with I, shows the
staff's stats, the spell icons and the tooltips, and places spells by click-then-click (after fixing 26.3's mouse
button numbers: SDL numbering, left = 1, right = 3). Casting swings the staff (the diagonal and the sweep were seen),
the sparkle trail follows the arc, and spark bolts fly with the blue glow and kill a slime. The world loaded with no
errors in the log.

On 2026-12-12 the project moved to **Minecraft 26.4**: `./gradlew build` passes (self-test 78/0) and the dev client
reaches the title screen on the Vulkan backend with the mod loaded and no errors from it. The three client mixins'
target methods were checked against the 26.4 jar. Everything seen in game before that date was seen on 26.3.
26.4 refuses Brigadier's plain argument types, suggestion lambdas and permission lambdas in commands (only when a
world loads), so `/staff` now uses `IntegerArgument`, `StringArgument`, `SuggestionProviders.serverOnly` and
`Commands.hasPermission`. `./gradlew :staves:runLoadCheck` starts Fabric's headless game-test server, which creates a
world with the mod and exits: run it after any change to commands, registration or join handlers.

On 2026-12-28 the game check's pictures (`gamecheck/scenarios/swing.txt`, `wand_rules.txt`) showed: the swing's white
line ends on the crystal for all five tiers and the Vaelen skin, in first and third person, and with the Vaelen skin also
left-handed and from the front (`docs/swing-line.jpg`; a second player watching was not tried); and shuffle, always-cast
spells and use counts in the staff screen and the HUD.
The same day `found_staffs.txt` showed staffs from the generator (`/staff find`): their stats, spells and always-cast
spells in the screen and the HUD, the purple name of rare ones, one shot of each, and a second one going into the
inventory. `staff_screen.txt` showed the spell list with 148 spells: tabs by kind, search, the scroll bar dragged and
the list at its end, tooltips that hide no spell, at GUI scales 1 to 3 and in the smallest window (320 x 240).
The engine self-test has 371 checks, `:staves:runLoadCheck` 51 in-world tests (a husk firing a staff at a player among them).

On 2026-12-29 the celestial staff's rings were looked at up close in the game, from the front and the side and in the
hand: no spikes beside the small crystals, no odd bright pixels, and the dotted dark line along the edge mostly gone (two
thirds fewer stray pixels along the rings' edges, measured on the drawn model). Hidden back faces were not the cause:
drawn or not, the pictures are the same. Also in the game (`staff_stars.txt`): what falls off a staff's crystal, tiny
specks with now and then a star, twinkling, day and night, in first and third person.
The same day, in the descent (`own_spells.txt`, together with the `world` mod's part): the staff screen with only one's own
spells, a spell bought in a rest room, dragged onto the staff, one swapped for another that kept its one use left, one
taken off, all of it the same after closing and opening the screen, and the changed staff fired.
The engine self-test has 450 checks, `:staves:runLoadCheck` 86 in-world tests.

On 2026-12-13 the user checked in game: the staff mouse controls (`client/StaffControls`, `CastPayload`): right click
casts, holding left click shows the predicted path (`client/AimPreview`) and letting go casts, and the `[swap]` label
in the staff screen (I) swaps the buttons (saved in `config/arcana_staves-client.json`); the HUD's gold casting
highlight and dotted next-spell outline; and the flash, burst and chime where a trigger releases its payload.

On 2026-12-27 the terrain rules and the kick passed in-world tests on the headless server (`src/gametest`, 10 tests, run
by `./gradlew :staves:runLoadCheck`; the drop, digging and experience tests were seen to fail with those rules switched
off): no items or experience from blocks broken, mined or crushed; chests, barrels and shulker boxes spill their
contents; an empty hand breaks blocks only in Creative; a kick throws loose items and bombs, nudges and barely hurts a
creature, makes it drop its staff, and breaks no blocks.

The same day, removing the Minecraft mobs passed 5 in-world tests (`bestiary/src/gametest`, run by
`./gradlew :bestiary:runLoadCheck`; each part was seen to fail its test when switched off): every Minecraft mob type is
turned away for every spawn reason except a command; no biome lists one; a mob type of our own, an armour stand and lit
TNT get in; the dev menu's husk can be summoned and is let in again; the End's way home is open without a dragon.

Also on 2026-12-27, player health passed 9 in-world tests (`:bestiary:runLoadCheck`; the rules were also broken on
purpose in nine ways, and a test failed each time): 100 health on joining and after dying; cactus and explosion damage, a
staff's own blast included; three staff hits in one tick all count, on a player and on an enemy, without touching the
protection against fire and cactus; no fall damage; no healing on a full stomach, an empty one or Peaceful; potions;
`/kill`; and the game rule that switches it all off and on.

The **descent** (`world`) has a layout self-test over many seeds (`:world:worldSelfTest`) and one long in-world test with
two players (`:world:runLoadCheck`): a run from the start through a rest room, buying and rerolling with gold, hearts,
enemies by the table and none in a rest room, the way closing; and since 2026-12-29 death: Second Wind first, watching and
not getting away from it, being woken again and again, leaving and coming back dead, both dead, a new run, and the last
living player leaving; and parallel worlds: contents of their own, the wall that hurts and what digs it, the ways down to the
main world, a rest room reached from below, and worlds being forgotten. With `-Parcana.measure` it measures what they cost
instead (numbers in `docs/DESIGN.md` section 7). **Seen in the running game on 2026-12-29** (scenario `world`): the gully, all seven layers with
their enemies and staffs, a heart in the caves, the rest room with shop, altar and way out, taking a staff, stepping into
the pool, being too poor for a spell, buying it and finding it in the staff screen; and (scenario `death`, with a second
player nobody plays) waking a friend at the stone, watching one while dead, being woken, the end screen and its New run.
The host's Quit to menu (scenario `quit`)
asks Minecraft for the menu and closes and saves the world; the menu itself can't be seen in a scripted game. Parallel worlds
(scenario `parallel`): the wall from above and beside it, being hurt by it, digging in with Light Chisel, layers on both sides,
a way down to the main rest room and the rest room next door. Taking a flask in the third layer (scenario `world`).
The **new rest rooms** (scenario `rest_room`, 2026-12-30): the ruined end, the pools and that they put out a fire, getting out of one, the
pedestal, both rows of the shop, the slope, the domed room, the reroll stone, flying up to the ledge, the drop, and the worm
crystal whole and broken. **Angry gods** (scenario `angry_gods`): the first message with its shaking screen, the Keeper coming, one waiting in the next
room, the third death, the Wroth Keeper, the harsher message. The **shaking picture** (scenario `shake`, 2026-12-30): four pictures in a row, and by the log up to 1.5 degrees off, gone after
a second, leaning less than 0.02 degrees also when looking down; nothing at "Distortion Effects" 0. The in-world test goes through every trigger and what must not
be one: things inside the room, its own closing, a closed room, a second brick, damage at peace, and saving.
The Warcaller, Mender, Treadhulk, Torchframe and Frost Adept where they wait (scenario `descent_enemies`, 2026-12-30).
Not tried in the game: putting a bought spell on a staff there. Never tried: two real clients in one run.

The **perks mod** (104 perks on 2026-12-31, `docs/PERKS.md`) has 149 self-test checks (`:perks:perkSelfTest`) and 62
in-world tests (`:perks:runLoadCheck`): altars, rerolls, saving a run; one pick for two players, also in the same tick,
joining late, being dead when a perk is taken, gifts and ghosts coming once, worlds from when perks were separate; protections, health,
Last Thread, Second Wind and dying for good; Startled Blink, Short Fuse, Heavy Boots, Searing Ray and the Copycat Spirit;
all staff perks; flight time, speed and weight, Battle Lift and Stinging Wake;
Far Grasp with an item and with a bomb; the perks about gold, enemies, their shots, stains and materials; friendly rats,
mushrooms and helpers; holding on to walls; the beam of the Skyfall Stone; bombs thrown
by hand; lightning that does nothing to the Insulated; blood, ice and mushrooms out of thin and full puddles; what a
player with the stomach perks feels and brings up; worms that come from farther or flee and dig nothing; the Small Spirit and the
faster refill of three ghost perks.

**Seen in the running game on 2026-12-28** (screenshots of a real client in a flat world, `:gamecheck:runClientCheck`, scenarios
`pack` and `staffs`): the pack starts with all three mods; the health bar above the staff's bars, with no hearts or food;
mana bar, delay bar and slot row with the next spell outlined; the staff screen (I) with its stats and all spells; two
spells of a row firing at the cast delay; the perk altar with its three floating icons, and the reroll stone; all five
tiers in the hand with their crystals and colours, the celestial rings turning, the Vaelen skin with its flowers and
tassels, also from outside; the aim line; the kick with the leg in first person. Pictures can't show how motion, sound or
strength feel, so those stay on the list below. The same day the scenario `materials`: sand in a heap, pools of water, oil
and molten rock, oil burning away with smoke, water turning molten rock to blackstone and steam, the readout, and test
boxes of 24, 48 and 64 sorting themselves into sand, water and oil in 5 to 14 seconds.

**Stains, bleeding, blasts and pools, seen the same day** (scenarios `stains` and `matter`): the icons under the staff's
bars, water washing sludge off, an oily player burning and losing health, a soaked one unhurt in flames; pools lying flat
in their hollows, TNT splashing water without destroying it; a Shambler's blood and a Cinder Adept's molten rock on the
floor. `:materials:runLoadCheck` has 9 in-world tests for these and the simulation, the self-test 137 checks.

**Fill levels and flasks, seen on 2026-12-29** (scenarios `liquids` and `flasks`): pools and troughs level and flat, a single
block spreading to a thin puddle; a flask filling in a pool, spraying, breaking on a Shambler, and drunk from. The world
tests, 21 by now, passed ten times in a row that day; the self-test has 373 checks.

**Magic liquids and pouches, seen on 2026-12-30** (scenario `magic`): all twelve and both powders; stains and drinks in the
readout; walking backwards when muddled; two liquids mixing in a flask; a Shambler in Kindred Dew killing another; sand poured
from a pouch and taken in again; glimmerwater taking over water; Skipwater throwing the player about. The world tests, 29 by
now, passed ten times in a row; the self-test has 529 checks. Not looked at in a client: rage, weakness, ward, veil, mana
and healing, which the world tests or the self-test cover.

**Electricity, swimming, cold, glue, cement and gold, seen on 2026-12-30 and 31** (scenarios `electric`, `swim`, `cold` and
`build`): husks in a pool shocked and held, and two players giving off discharges in a large pool (numbers in DESIGN section 7);
wading slower than walking, floating with the head out, diving, climbing out without jumping, a stream taking the
player along; a Rime Field freezing part of a pool, the six ices, five of them melted by fire, rimeblood freezing the skin of a pool,
molten rock on that; a crawl through glue, cement setting to a slab, gold dust going into the purse. The
world tests, 58 by now, passed ten times in a row; the self-test has 943 checks. Not looked at in a client: clear ice melting by itself,
drinking rimeblood, frost shots of enemies, glue on fire.

On 2026-12-27 the **materials prototype** was built for 26.4 and checked without a client: `./gradlew build` passes
(simulation self-test 68/0), and `./gradlew :materials:runLoadCheck` passes on real chunks: placed sand falls and
wakes when its floor is dug out, molten rock and water make blackstone, chunks that leave and come back carry on,
heightmaps are right after things settle, no sand is lost, grid and world agree, the write cap holds, and a (fake)
player gets the section packets, for all five test boxes. Every `/arcana` command runs without errors.

**Levitation, seen in the running game on 2026-12-28** (scenario `levitation`, heights read from the server): 9 blocks up
after one second, 31 on a full charge, 54 with twice the time; 5.3 blocks a second forward; full health after each
landing; the bar draining, empty and full again; sparks at the feet; no bar in Creative. The server's count has 6
in-world tests (`:staves:runLoadCheck`). Not tried yet: two players on one server, and a slow connection.

**Perks, seen in the running game on 2026-12-28** (scenarios `perks_altar`, `perks_body`,
`perks_staves_flight`, `perks_shots`, `perks_rest_room`): the altar, its texts, taking a perk and rerolling, also at the
altar of a descent rest room; the icons and notices; the health perks, Short Fuse, Searing Ray, Copycat Spirits, radars,
Owl Eyes, Startled Blink and Deep Breath; the staff screen before and after the staff perks, shuffle included; Long and
Hasty Flight, the sparks of Stinging Wake, Battle Lift filling the flight bar; Far Grasp holding and throwing a staff
and a bomb; Returning Spells, Ricochet and Echoing Spells in flight. Measured: two Fleet Feet run 8.6 blocks a second
instead of 4.3; a spark shoves a husk 4.1 blocks with Forceful Spells, 2.0 without; a kick with two Heavy Boots kills it.

**More perks, seen on 2026-12-29** (scenarios `perks_gold`, `perks_foes`, `perks_matter`, `perks_descent`): gold doubled by
Golden Touch and drawn in by Gold Lure, red gold healing, Volatile Gold's craters, a reroll for 100 gold with the next at
200; Foe Sense's marks; a Scattergunner that takes 28 health from a player without perks takes none through three Arcane
Bubbles or two of each Warding perk, and kills itself on Return to Sender and Lashing Grudge; Bursting Foes and Restless
Dead; Frost Step over water, Dustbane in a sand heap, Kindled Air in poisonous gas; all changed veins and Red Tide; Blood
Drinker (10 health to 22); a shop with ten columns, staves changed outside a rest room, and not at all with Sealed Staves.
Seeking Spells now hits the husk it used to miss.
The same day, scenario `perks_allies`: the spider's company; rats, mushrooms and spores fighting shamblers, with a green
sparkle on the friends; extra legs that strike, hold on to a wall 5 blocks up and let go when you crouch; a first shot that
heals 20 health to 48; the Skyfall Stone, its warning and a beam that cuts through a stone roof. Scenario `perks_bombs`: a
bomb thrown by hand (4 uses to 3), and nothing without the perk; Deep Well halving a staff's row.
On 2026-12-29 and 30, scenario `perks_belly`: Blood Drinker heals 0.75 in the thinnest puddle and 6 in a full block; the
flasks that Full Belly and Queasy Vermin come with; ooze drunk, and rats that come up and fight a shambler. In `perks_allies`,
mushrooms out of a pool of ooze that has spread thin. Not seen in the game: what Full Belly adds to a shot, starving, and
Cast-Iron Gut; only tests cover those.
**Shared perks, seen in two connected games on 2026-12-30** (scenarios `perks_two_host` and `perks_two_guest`): the host takes a
perk, then the guest takes one by hand; each time the altar is empty for both, both have the icon, and the other's notice
says who took it. Stout Heart takes both to 150 health; the guest's Second Wind is used up and the host's isn't. One Skyfall
Stone and one flask drop.
**Quiet Heavens, seen on 2026-12-30** (scenario `perks_peace`): a guardian that is already there changes sides when the perk is
taken and leaves the player alone; in the next rest room nobody waits, and a broken wall brings the mild message and no guardian.
**Wormsong, seen on 2026-12-30** (scenario `perks_worms`): a worm too far off to notice the player stays away without the perk, and
with it digs through the rock to the player and bites. With Wormsbane nothing came through the rock; that worms turn away from
the player shows only in the in-world tests.
**Storm Within, seen on 2026-12-31** (scenario `perks_storm`): a strip of iron carries the charge to an enemy five blocks past the
player until it dies; a pool out of reach does nothing until the player stands in it, then it shocks the enemy in it, not the player.
**Looks of perk families, seen on 2026-12-30** (scenario `perks_looks`): the tail, the mushroom hat and the light halo on yourself
and on a second player, a dark halo, all gone when the perks are; with three ghost perks the Small Spirit flies along and an enemy
nine blocks away dies. Not looked at: the faster refill in the air, and the looks in two connected games.

**Minecraft features taken out, seen the same day** (scenario `minecraft_features`): no experience bar; a right click on
a crafting table casts the staff in your hand; the bar, the crafting screen and recipe messages back with the game rule;
an outline on a shulker box and none on concrete; the glow around a staff on the ground. Recipes, furnaces, anvils, beds,
orbs, advancements, placing, mining, gear in loot and gliding, each off and most of them back with the rule, have in-world
tests (`:staves:runLoadCheck`). A log that isn't placed and an axe that breaks nothing were seen too.

**Picking up with the use key, seen the same day** (scenario `pick_up`): the glow and the line under the crosshair,
walking over a staff without taking it, taking it with the key held and no shot fired, swapping with a full inventory,
other items. 10 in-world tests check the server's side.

On 2026-12-29 the same was seen with the staff's mouse buttons swapped (scenario `pick_up_swapped`): the press that takes
a staff neither aims nor casts, and the next one aims again. Two players reaching for the same item, swapping it and
sharing a pile were tested with stand-in players on the server only: one gets it, nothing is lost or doubled. Also seen
that day (scenario `minecraft_items`): a bucket and a boat that do nothing, a sword in hand that only kicks (a husk kept
19 of 20 health), an empty chest at a village smith's, and the bucket and the loot back with the game rule. The boat, the
sword and gear with the rule on are in-world tests.

**Enemies and gold, seen the same day** (scenarios `enemies`, `critters`, `gold`): how all ten look, by day and with
their glow at night; a Shambler's lunge, Skitterlings biting, a Sapper's bomb and its blast, a Scattergunner's volley, a
Cinder Adept's fireball, a Blight Bloat's spit, a Caustic Bloat's acid eating the ground, Cinderflies setting it alight;
the health bar above the staff's bars and its pale part after a hit; nuggets falling, lying, filling the count when
walked over, and the bigger pieces of a bigger sum. 41 in-world tests (`:bestiary:runLoadCheck`) cover the rest: every
kind finds and hurts a player, flyers stay up and drop when killed, gold vanishes after 15 s, and paying is all or
nothing.

**Enemies 11 to 15 and enemies with staffs, seen 2026-12-29** (scenarios `brood`, `enemy_staffs`): a Brood Bloat splitting
into three young, its burst and acid; a Sapper, a Scattergunner and a Cinder Adept holding staffs; a Scattergunner picking
one up and hurting the player with it; the staff lying there after its owner died.

**Enemies 16 to 25, seen the same day** (scenarios `deeper`, `deepest`): how all ten look, by day and with their glow at
night; a Rimeskull's splinters and the frost they leave on the screen; a Longshot's red line and its bullet; a Rattler and a
Lobber with their jets lit, and a grenade; a Storm Adept's orb and its blast; a Cragback's rock breaking on the player; a
Thornbell's seeds spreading and some finding the player; a Pyrebearer's fireball and the fire it leaves. Mireflies and
Gravegnaws flying up, and the health they take (`bites`; the dash carries them out of view); a hurt Rattler taking off on
its jetpack, fleeing through the air and landing.

**Enemies 26 to 30, seen the same day** (scenario `raiders`): how all five look, by day, at night and three from behind; a
Warcaller's shells, and the Lobber that comes when it is hurt; a Mender healing a Warcaller; a Treadhulk's gun; a
Torchframe's flames; a Frost Adept's ice ball, the frost on the screen, and a pool freezing under it.

**Enemies 31 to 35, seen 2026-12-30** (scenario `worms`): how all five look; a Delveworm eating its way out of a hill to the
player, its bite and the tunnel it leaves, and one hunting a Shambler along the ground; a Gritworm coming out of the same
hill without leaving a hole; a Hexer's curses and the rain cloud over the player; a Stoker's bottle and its fire; a Brewer's
flasks of slime, fire, blood and water.

**The bottom of a run and winning, seen 2026-12-30** (scenario `whole_run`): the bridge, the platform and the sleeping boss;
taking the Quintessence, the boss waking, lava pouring through the roof and the gap in the bridge; the pool, the last chamber
and its gold; the hall turning to gold, the golden last screen and "New run". The scenario brings the boss down with a command,
so the fight itself has not been played. The in-world tests play one run through all seven ways down to the win.

**The Deepwright, seen 2026-12-30** (scenario `boss`, on open ground): at work and awake; its shield, a staff's fire ending on it; rings of
orbs; the fountain and how its lumps split; its helper; the homing sparks; the red rings of its blow and the blast; its last tenth
without shutters; its end. Scenario `boss_two`, with a second player who dies: its rings with both there, then it goes for the other one.
14 in-world tests cover the rest: a whole fight of two from waking it to its end, one falling on the way; that it waits at home when both
have fallen and goes for whoever is back; asleep nothing hurts it, what blows and shots take, that the shield bursts, or holds and
sends orbs back, that orbs pass bedrock, that it digs after whoever runs but not through obsidian, that lava goes, that its end is announced once, that a saved fight goes on.

**The guardians of the rest rooms, seen 2026-12-30** (scenario `guardian`, on open ground): the whirl they come out of, how both look,
their shields by day and at night, the Keeper's orbs and their blasts, and the Wroth Keeper breaking through a brick wall. Five
in-world tests cover the rest: nothing hurts them while they arrive; a shield stops one shot, but not many or one from inside; the
way through obsidian but not bedrock; the twelve splinters; that their end is told once and pays; saving, and pacifying.

- Batches 12 and 13 of the spells (2026-12-30, `bolts12`, `bolts13`, `flock_two_host`): Stone Friend, Armed Wraith with its
  staff, Fury Field, the pit of Wormfall and its worm; the four animals; Great Flock on enemies and back; Shifting Field;
  shots turned into animals in Menagerie. In two connected games each player sees the other as a sheep, without hands and
  with a sheep's health, and both are back after 200 ticks with the health they had. In-world tests
  cover the rest: Wormfall's ten worms, one every 13 ticks from 18 to 33 blocks up, all the way down; the dead hunt a player who is
  a sheep and raiders don't; who leaves as a sheep comes back as one; and a sheep's death in a run, woken as oneself.

**One purse for two, seen 2026-12-30** (scenario `gold_shared`): a second player picks up 200 and the first one's count shows it at once;
it stays the same in another dimension. In-world tests with two players: a nugget counts once, two who pay in the same tick, joining,
leaving and dying, old purses added together once, the sum on the end screens, and a new run at 0.

**Being hurt, seen 2026-12-30** (scenario `hurt`): red edges at a small and a big hit, gone after a moment; the glow in the corners at 25 and at 5
health; the horizon stays level. Becoming a sheep shows no red, a hit on the sheep does (scenario `hurt_sheep`, 2026-12-31). Minecraft's camera tilt is turned off once; to have it back: Options, Accessibility, Damage Tilt.

**The two health settings, seen 2026-12-30** (scenario `enemy_health`): the button in the pause menu, the screen, 2x for bosses only
picked with its slider, the message to everyone, and the host changing it by chat without operator rights while a guest can't. In-world tests: neither setting touches the other;
half the share at 2x for one already there, its healing, friends; a Delveworm, a Wroth Keeper, a Wrightling and the Deepwright at 3x, with the same gold.

Still unverified (needs a game run):
- The two health settings: what a guest's screen looks like, an operator on a real server, and which value feels right for two.
- The shared purse on two real computers.
- The descent: the fight with the Deepwright with real staffs, and how hard a whole run is; two real clients in one run
  (the second player in our tests and scenarios is a stand-in).
- "The Gods are very impressed with you" on the screen, and an endless shot in play (both pass as in-world tests; the other
  three messages and a long Nowhere were seen in the scenario `gods`).
- The guardians: a whole fight played by a person, alone and with two; whether shields and orbs are fair.
- Rest rooms: digging through their walls by hand, acid on them, and the mild message on screen (it passes as an in-world test).
- The Deepwright: a whole fight played by a person, and whether it is too hard or too easy; two real players on two computers; its digging, how long its orbs stay fair.
- Materials: the frame rate in normal play with many changing sections, two players, walking through materials
- Enemies 16 to 35 met in a run, and how the tougher ones of the deep layers play.
- The health bar's red blink at 33 or less, and hearts and food coming back when the game rule is off.
- Enemies: a kicked bomb and headshots with a real staff bolt (both pass only as in-world tests); how hard they are to
  play against; many at once; how they find their way in real caves; two players.
- Materials: the frame rate in normal play with many changing sections, two players, walking through materials; how
  slippery oil and how slow ooze feels, and whether bleeding and rubble are too much in a real fight
- No Minecraft mobs in a normal, generated world (2026-12-27): the tests run in a flat test world. Also
  `./gradlew :bestiary:runClient`, which has not been started yet.
- The rest of the kick (2026-12-27): left click kicks too, with no crack animation and no off-hand
  swap on F (`client/KickControls`); the leg in third person (`client/KickAnimation`). How strong the kick feels is
  untuned.
- Hints for new players stopping before "find a tree" (`client/NoTreeHints`, 2026-12-28).
- How perks feel to play, alone and shared by two: all their numbers are first guesses. Not seen in a real game: joining a
  run late and rerolling with two players (tests cover both). How much Swift
  Spells gains was not measured. What Stinging Wake does to an enemy has only been tested headless.
- The Vaelen skin (`/staff skin vaelen` on any tier, any capitals; mesh from `tools/blender/build_staves.py --
  skin_vaelen`, about 9k triangles): bark from `art/staves/textures/bark.png` with the cracks carved into the
  shaft, a diamond socket in the stone cup, blue-to-gold-to-white glass crystal, leaf sprigs and detailed flowers,
  and two tassels bent by cloth physics (`client/TasselPhysics`,
  bent in `client/mesh/MeshStaffRenderer`). The physics assumes the staff is upright and faces where the player
  faces; directions may need flipping once seen.
- Spell sounds (`registry/ModSounds`, made by `tools/generate_sounds.py`): a cast sound per spell family in each
  shot, an impact sound per hit; a trigger's payload plays its own cast sound where it is released; at most 8 start per tick.
- The quiet swish of each swing.
- The dev test staff given on join; spark bolts drawn as small lightning on each client (`SparkArcPayload` +
  `client/SparkArcs`); the held-staff sparkle placed at the crystal (`client/StaffAmbient`); the slimmer staff models
  (`SLIM` in `tools/generate_assets.py`)
- Staves drawn from Blender meshes (`client/mesh/MeshStaffRenderer`, a `minecraft:special` item model type
  `arcana_staves:mesh`): smooth lighting, glowing crystals that slowly spin and bob, in hand, third person, inventory
  and on the ground. The client loads them without errors; not yet seen in game. Bolts now leave from the crystal
  (`cast/StaffGeometry`) and head for the crosshair target
- Refused pulls: pressing right-click while the staff waits (cast delay or recharge), or a pull where every spell
  is skipped for lack of mana, shows a red reason line where the mana line goes and plays a quiet click for that
  player only; staves no longer dip out of view on each right-click (client mixin `HandsItemUsedMixin`)
- The hold pose (the "display" transforms were copied from memory of vanilla's handheld model)
- The `select` / `custom_model_data` item-definition format used for skins (written by `generate_assets.py`)
- Runtime behaviour: bolts, the `/staff` commands
- The dev test menu (K): compiles against 26.3 and is in the jar, not opened in game yet
- The swing angles and trail size are first guesses to tune by eye
- Hold-to-fire: that holding right-click repeats at the cast delay, that there is no re-equip dip on each shot, and that
  holding does not slow you down (all three were written against the 26.3 jar but never run)

- Second batch of spells (2026-12-13), engine rules self-tested, in-game behaviour not yet: Magic Arrow,
  Bouncing Burst, Bomb, Chainsaw, Digging Bolt, Teleport Bolt, Spark Bolt with Timer; modifiers Bounce, Homing,
  Accelerating Shot, Explosive Projectile, Critical Plus, Fire Trail, Add Trigger, Add Timer, Add Mana; multicasts
  Quadruple Spell, Double/Triple Scatter Spell. Explosions and digging break blocks. Explosions of Bomb and
  Fire Bolt (with Explosive Projectile) hurt and push back their caster, other spells' don't (as in Noita, 2026-12-27).
- Tassel physics now simulated in world axes and turned into the staff's drawn frame each frame (any hold angle).
- Celestial staff redesign: titanium hilt, gold fittings and silver bands with polished-metal texture detail, and
  three rings (gold, soft blue titanium, silver) that float and turn around the crystal. All staff hilts are about half as
  thick.
- Celestial rings, each turning its own way about the crystal's centre (2026-12-27), as a right-handed player sees
  them in first person: the outer gold ring (r0.21, with the six crystals) top right to bottom left, the second
  ring just inside it (blue titanium, now r0.178) top left to bottom right, the silver ring (now r0.152) top to bottom. The jerk is
  fixed: the renderer wrapped the crystal's angle at 360° and then scaled it for the rings, which made them snap once
  per turn. The staff's head sits 0.025 blocks lower, because the outer ring now swings past the petals and cut into
  them at the bottom of its bob. Measured on the built mesh with the renderer's maths over the full motion: at most
  0.004 blocks of movement per frame, and nothing touches (closest: the second ring and the silver ring, 0.010
  blocks; the outer ring and the petals, 0.016). In the left hand the player sees the back of
  the staff, where the rings move upward instead (outer: bottom right to top left). Not yet seen in game.
- A crystal shape for each tier (2026-12-27, `tools/blender/build_staves.py`; picture: `docs/staff_crystals.png`, a
  Blender render of the built meshes, not a game screenshot): apprentice a rough shard, adept a six-sided quartz
  point, master a cut jewel, archmage a cluster of spikes, celestial a long six-pointed star. The Vaelen skin keeps
  its own. Measured over a full turn and bob, each clears its staff head (closest: adept, 0.003 blocks) and the
  celestial one clears the rings by 0.019. Triangles: 1,652 / 2,124 / 2,638 / 2,180 / 3,774 (limit 4,000).
- The celestial staff's six ring crystals (2026-12-27, `ring_gem` in `tools/blender/build_staves.py`; before and after:
  `docs/celestial_ring_crystals.png`, a Blender render): each points straight out from the ring's centre and stands in
  a small gold setting on the outside of the ring; before, all six stood upright and were sunk into the ring. No
  crystal face enters the metal, and over a full turn and bob they clear the petals by 0.018 blocks and the second
  ring by 0.029.
- The celestial staff's six ring crystals are see-through glass like the main crystals (2026-12-27; materials named
  `glass` in `MeshStaffRenderer`), 50 to 80% opaque, with the same light band and glints. Checked by running the
  renderer's own code outside the game: they go out in the see-through pass, stay seated in their settings, and
  everything else on all six meshes is drawn exactly as before.
- The Vaelen skin's bark (2026-12-27; `docs/vaelen_branches.png`, `docs/vaelen_bark.png`, Blender renders): no more
  striped strips on the branches and antlers, a pole 10% slimmer, dark cracks sunk into the branches, antlers and roots
  as well as the pole, and the flowers and leaves on the pole and branch touching the wood. The antlers grow out of the
  stone bowl without a gap (`docs/vaelen_antlers.png`). 8,978 triangles (limit 9,000).
- The Vaelen skin's flowers glow (2026-12-27; `client/mesh/FlowerGlow`; `docs/vaelen_staff.png`, a Blender render with the
  game's own mote positions): always bright, a faint halo, and 8 tiny motes each that drift out from the heart and fade
  at the halo's edge. No particles and no light on the blocks around; nothing beyond 32 blocks or in inventory icons.
  Size, strength and pace are first guesses.
- The small side crystals on the master's halo and the archmage's frame (2026-12-27; `docs/side_crystals.png`, a Blender
  render) point outward from small metal settings and are see-through, like the celestial ring's. Before, they stood
  upright inside the metal. The archmage's sit on a collar that closes the gap between the frame's bars. Measured: no
  crystal face enters the metal, and the archmage's clear its wings by 0.008 blocks.
- The celestial staff's gold head has a six-sided socket the crystal's lower spike would fit (2026-12-27, `socketed` in
  `tools/blender/build_staves.py`; `docs/celestial_socket.png`, a Blender render). Measured on the mesh: lowered into it,
  the crystal has an even gap of 0.0007 blocks all round and touches nothing. The crystal still floats in game.
- The celestial staff's second ring in soft blue titanium (2026-12-27, the `ring` colours in
  `tools/blender/build_staves.py`), so the three rings are three metals. It is as light as the gold and silver rings
  (CIELAB lightness 51, 51 and 52 measured on the texture), with a colour strength between theirs (19; gold 36,
  silver 2), so that it doesn't stand out. Colours tried: `docs/celestial_ring_colours.png` and, for the shade of
  blue, `docs/celestial_ring_blues.png` (number 2 is on the staff); both are Blender renders.
- The same ring takes the crystal's colours when the row has coloured spells (2026-12-27; material `tint`,
  `CrystalColour.metalRamp`): the crystal's gradient from bottom to top, in calmer metal shades of each spell type that
  sit with the gold and silver. Fire and digging keep more of the difference between their two ends, spark and arcane a
  little more. Without a coloured spell it keeps the soft blue. Pictures (Blender renders):
  `docs/celestial_ring_crystal_colours.png` (the options) and `docs/celestial_ring_final.png` (as built). Checked by
  running the old and new renderer code outside the game: only this ring is drawn differently, on all six meshes.
- Crystal colours from the spell row (2026-12-27; `engine/CrystalColour`, remembered per row by
  `client/mesh/CrystalRamps`): a gradient of the row's three most common spell types, the most common at the bottom,
  each filling its share of the crystal's height. A row with no coloured spell (empty, or only modifiers and
  multicasts) shows the tier's own colour. The falling stars match; the inventory icon should follow when the row
  changes. Skins such as Vaelen keep their own crystal colours. The rule is covered by the self-test; the look isn't
  checked in game.

## Known limits (Phase 1)

- Outside the descent the staff screen offers every spell for free, for testing.
- All spell and tier numbers are placeholders.

## Verify against the real Noita (you own it)

See section 9 of `docs/DESIGN.md`. The ones that change the engine: whether cast delay and recharge add or take the
longer, what happens when mana runs out, and how modifiers and triggers combine.

## Drawing staves

Put `<name>_front.png` and `<name>_side.png` in `drawings/` (rules in `drawings/README.md`), then:
```
python3 tools/drawing_to_model.py <name>      # needs Pillow and numpy
python3 tools/generate_assets.py              # adds every skin to the staff item definitions
```

## Porting to 26.4

The engine is unaffected. Expect renamed methods in the glue. 26.4 makes Vulkan the default graphics API,
and Iris does not support Vulkan, so set Graphics API to OpenGL if you use Iris shaders. See `docs/DESIGN.md`, section 8.

## Credits

- Bark texture of the Vaelen staff skin: adapted from the photo "Pine bark.jpg" by **Fir0002/Flagstaffotos**
  (https://commons.wikimedia.org/wiki/File:Pine_bark.jpg), licensed CC BY-NC 3.0. The adapted textures
  (`art/staves/textures/bark.png` and `textures/item/mesh/skin_vaelen.png` in the mod) keep that licence:
  non-commercial use only. See `art/staves/textures/bark.LICENSE.txt`.

## Names

"Arcana", the mod id `arcana_staves` and the package `dev.arcana` are placeholders. Rename with a project-wide
search and replace (also the asset folder `assets/arcana_staves/` and `fabric.mod.json`).
