# Arcana (working title): a Noita-style mod pack for Minecraft Java 26.3 (Fabric)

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
| `tools/generate_assets.py` | Regenerates the 5 tier models, textures, item definitions, lang file, `docs/staff_preview.png` |
| `tools/drawing_to_model.py` | Turns your front + side drawings into a 3D staff skin |
| `drawings/` | Your drawings go here (example: `crescent`) |
| `docs/DESIGN.md` | Staff rules, tiers, spells, roadmap, Noita-check list |
| `docs/PHASE1_PLAN.md` | Phase 1 goal, milestones, exit criteria |
| `tools/kanban/` | Source of the project's kanban board page (a claude.ai artifact) |
| `.claude/skills/noita-reference/` | Claude Code skill: unpacks your own Noita install's data (outside this repo) and looks up spells, perks, biomes, text |

## First steps on the PC

1. Install **JDK 25** and (optional) Blockbench. Open this folder in your editor.
2. Versions in `gradle.properties` match the `26.3` branch of FabricMC/fabric-example-mod (checked 2026-12-10):
   Loom `1.19-SNAPSHOT`, Loader `0.20.1`, Fabric API `0.169.0+26.3`, Gradle 9.8.2. To play a built jar in your own
   game, update Fabric API in its mods folder to 0.169.0 or newer (it has 0.166.2).
3. Run the engine self-test (no Minecraft needed). Expected: `engine self-test: 59 checks, 0 failures`.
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
   `/staff spells`, `/staff skin crescent`.
6. Check the **hold pose** and the **animated gem** in hand, in the inventory and on the ground.

## What has been verified

On 2026-12-03 (and again on 2026-12-08 for the per-shot casting update) the code was compiled with `javac` against the real **26.3 client jar** and **Fabric API 0.166.2+26.3**
from your Minecraft install. That caught and fixed: `displayClientMessage` (now `sendOverlayMessage`), and
`CreativeModeTabs.COMBAT` being private (now referenced by its registry key). Everything else, including `Identifier`,
`Permissions`, `Vec3`, `indirectMagic`/`hurtServer`/`igniteForSeconds`, `CustomModelData` and the Fabric event packages,
matched.

On 2026-12-10 the **Gradle/Loom build passed** on the first try (Gradle 9.8.2, Loom 1.19-SNAPSHOT, Fabric API
0.169.0+26.3, JDK 25): main and client source sets compile with no errors, `engineSelfTest` runs inside `./gradlew build`
(59 checks, 0 failures), and the jar contains the expanded `fabric.mod.json`, both entrypoints and all assets.
`./gradlew :staves:runClient` reaches the title screen in under a minute with `arcana_staves 0.1.0` loaded, its
initializer run, its resources in the resource reload, and no errors or model/texture warnings in the log (the only
warning, about an empty `staves/build/resources/client` folder, is harmless: the client side has no resources).

Still unverified (needs a game run):
- The hold pose (the "display" transforms were copied from memory of vanilla's handheld model)
- The `select` / `custom_model_data` item-definition format used for skins (written by `generate_assets.py`)
- Runtime behaviour: bolts, the `/staff` commands
- Hold-to-fire: that holding right-click repeats at the cast delay, that there is no re-equip dip on each shot, and that
  holding does not slow you down (all three were written against the 26.3 jar but never run)

## Known limits (Phase 1)

- No spell GUI yet: spells are set with `/staff`. The HUD (mana bar) is Phase 2.
- A modifier or trigger at the very end of a staff's row does not wrap around to the start of the next pass yet.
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

## Names

"Arcana", the mod id `arcana_staves` and the package `dev.arcana` are placeholders. Rename with a project-wide
search and replace (also the asset folder `assets/arcana_staves/` and `fabric.mod.json`).
