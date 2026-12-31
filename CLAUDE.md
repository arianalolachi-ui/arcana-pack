# Arcana: a Noita-style mod pack for Minecraft

Fabric mods for Minecraft Java 26.4 that turn the game into a 3D, co-op take on Noita: wand-like staves with a
spell row, then falling-sand materials, a seeded descent world, enemies, perks and shops. Names (`Arcana`,
`arcana_staves`, `dev.arcana`) are placeholders.

## Read first

- `docs/DESIGN.md`: the design. Section 1 (fidelity policy), 3 (staff rules), 7 (map/materials plan), 9 (what has
  been checked against the real Noita, and what is still open).
- `docs/SPELLS.md`: which of Noita's projectile spells we have, which are next, and how to add one.
- `docs/PHASE1_PLAN.md`: the current phase, its milestones and exit criteria.
- `README.md`: how to build, run and test; what has and hasn't been verified.
- Kanban board: claude.ai artifact `8583713b-6002-4728-8d1a-89ce52ae1ee7` (link at the top of
  `docs/PHASE1_PLAN.md`). Cards live in its database, collection `cards`, one document per card with fields
  `title, notes, col (backlog|next|doing|done), area (staves|materials|world|bestiary|perks|research|infra|art),
  phase (1-3), ms (M0-M6 or ""), who (you|claude|together), hot, order`. When you finish or start a task, update its
  card with the artifacts db tools. Page source: `tools/kanban/index.html`.

## Layout

| Path | What |
|---|---|
| `staves/` | Mod 1: staff + spell engine. `engine/` is pure Java (no Minecraft types); `cast/`, `component/`, `item/`, `registry/`, `command/` are the Minecraft glue; `src/client/` is client-only |
| `materials/` | Mod 4 (prototype, M5): falling-sand materials. `sim/` is pure Java (no Minecraft types), `world/` connects it to chunks; `src/gametest/` holds checks on real chunks |
| `staves/src/test/.../EngineSelfTest.java` | Engine self-test (plain `main`, no JUnit) |
| `staves/src/gametest/` | In-world tests of the terrain rules and the kick (`rules/`), run by `runLoadCheck`; not in the jar |
| `bestiary/` | Mod 2: enemies and player health. `engine/` is pure Java (enemy and health rules); `health/` puts player health in the game; `vanilla/` keeps every Minecraft mob out of the world; `src/gametest/` tests both in a real world; `src/client/` is the health bar |
| `perks/` | Mod 3: perks, a test altar and rerolls (needs `staves`). `engine/` is pure Java; the full list and build plan are in `docs/PERKS.md` |
| `world/` | Mod 4: the descent, a seeded dimension of cave layers with rest rooms and shops (needs `staves`, `perks`, `bestiary`). `engine/` is pure Java (layout, stock, tables); `gen/` makes chunks from it, `run/` is the current run, `rest/` what can be taken |
| `gamecheck/` | Plays scripted scenarios in a real client and saves screenshots, nobody at the keyboard. Steps and how to write one: `gamecheck/README.md` |
| `tools/` | Python asset generators (models, textures, item definitions, skins from drawings) |
| `drawings/` | Front/side drawings that become staff skins |
| `art/staves/` | Editable Blender sources of the staff meshes (`*.blend`), built by `tools/blender/build_staves.py` |
| `.claude/skills/noita-reference/` | Skill + scripts to unpack and query Noita's game files on this PC |

New mods are new Gradle subprojects: add `include '<name>'` to `settings.gradle`, mirror `staves/build.gradle`.

## Commands

```
# Engine self-test without Gradle (fast; expected: "78 checks, 0 failures" or more)
javac -d <tmp> staves/src/main/java/dev/arcana/staves/engine/*.java staves/src/test/java/dev/arcana/staves/engine/EngineSelfTest.java
java -cp <tmp> dev.arcana.staves.engine.EngineSelfTest

./gradlew :staves:engineSelfTest     # same, through Gradle
./gradlew :staves:rulesSelfTest      # levitation rules (staves/rules/Flight)
./gradlew :staves:build              # builds the mod jar (JDK 25)
./gradlew :staves:runLoadCheck       # headless server makes a world with the mod, runs the in-world rule tests (src/gametest), exits
./gradlew :bestiary:runLoadCheck     # same for the bestiary (loads staves too); add --parallel to run both at once
./gradlew :perks:perkSelfTest        # perk rules self-test; :perks:runLoadCheck tests altars and effects in a world
./gradlew :materials:simSelfTest     # material simulation self-test
./gradlew :materials:runLoadCheck    # same as the staves one, plus in-world checks; -Parcana.measure runs all box sizes
./gradlew :world:worldSelfTest       # run layout, shop and spawn rules; :world:runLoadCheck plays a run in a headless world
./gradlew :staves:runClient          # dev client; in a world press K for the dev test menu (or /give, /staff ...)
./gradlew :gamecheck:runClientCheck -Pscenario=pack   # plays gamecheck/scenarios/pack.txt in a real client, saves screenshots
python tools/generate_assets.py      # regenerate tier models/textures/item definitions (needs Pillow, numpy)
python tools/generate_world_assets.py   # the descent's block textures, models and names; run again when there are new spells
python tools/generate_sounds.py      # regenerate the synthesized spell sounds (needs numpy, soundfile)
blender -b --factory-startup -P tools/blender/build_staves.py   # rebuild staff meshes (OBJ + texture + .blend)
```

Use a temp folder outside the repo for `javac` output.

## Rules

0. **"Is this in Noita?"** Start every feature and every open question there (the user's rule for the whole project). If
   the answer is no, the user wants it removed: `docs/DESIGN.md` sections 1 and 11.
1. **Design-faithful, asset-original.** Match Noita's structure and rules; never copy its art, sounds, text, code or
   data. Our names, numbers, textures and models are our own. Two exceptions (the user's decisions, 2026-12-30):
   enemies and bosses show Noita's own Finnish names, and the few pop-ups about the gods (a damaged rest room, its
   guardian, and the rest listed in DESIGN section 9) use Noita's exact wording. Both are typed in by hand; never copy its translation file.
   For the world (the user's rule, 2026-12-30): "Make the world as 1:1 as noita's world as possible", in layout,
   structure and how things work.
2. **Never put Noita files in this repo** (the repo is public, and Noita's Modding Agreement forbids redistributing
   its content). The unpacked game data lives in `%USERPROFILE%\Noita Reference`, outside the repo.
3. To check how Noita does something, use the **`noita-reference` skill**. Write findings in your own words in
   `docs/DESIGN.md` section 9, with the source file, the date, and whether it still needs an in-game test.
4. Keep `engine/` and `sim/` free of Minecraft imports and keep the self-tests green; add a check for every rule change.
5. The Minecraft glue was written against 26.3 Mojang names and ported to 26.4 on 2026-12-12 (Loom non-remapping). When something is verified in a
   real build or game run, move it from "Still unverified" to "What has been verified" in `README.md`.
6. Bolts are simulated, not entities; per-tick work must stay bounded (bolt cap, active regions, tick budgets).
   Performance target: two players on a mid-range gaming laptop.

## Environment notes

- This PC (set up 2026-12-27): Windows 11, 32 GB RAM, repo at `C:\Arcana` on **NTFS**. JDK 25 (Temurin, `JAVA_HOME` set),
  Python 3.12 with Pillow, numpy and soundfile, Git, `gh`, Blender 5.3.1. The first full `:staves:build` +
  `:staves:runLoadCheck`, downloads included, took about 70 s.
- The dev build targets Minecraft 26.4 with Fabric API 0.169.3+26.4 (`gradle.properties`). To play a built jar, the
  user's own game needs that same Minecraft and Fabric API version.
- Noita is installed and its data unpacked to `%USERPROFILE%\Noita Reference` (2026-12-27), so the `noita-reference`
  skill works on this PC. The Minecraft launcher is not installed; the dev client (`runClient`) doesn't need it.
- If a shell can't find `java` or `gh`, it started before they were installed: restart the Claude app, or use
  `C:\Program Files\GitHub CLI\gh.exe` and set `JAVA_HOME` to the JDK folder under `C:\Program Files\Eclipse Adoptium\`.
- Blender is not on PATH: use `C:\Program Files\Blender Foundation\Blender 5.3\blender.exe`.
- `./gradlew build` builds the jar and runs the engine self-test; CI (`.github/workflows/build.yml`) runs the same.
- `D:` is an **exFAT** drive: keep the repo, the unpacked Noita data, caches and Minecraft worlds on `C:` (exFAT is slow
  and wasteful with many small files).
- The dev client's game folder (worlds, options, logs) is the default `staves/run`, which is fine on NTFS. To move it, set
  `arcana.runDir=<absolute path>` in your personal `~/.gradle/gradle.properties` (never in this repo);
  `staves/build.gradle` picks it up. It is not set on this PC.
