# Arcana: a Noita-style mod pack for Minecraft

Fabric mods for Minecraft Java 26.4 that turn the game into a 3D, co-op take on Noita: wand-like staves with a
spell row, then falling-sand materials, a seeded descent world, enemies, perks and shops. Names (`Arcana`,
`arcana_staves`, `dev.arcana`) are placeholders.

## Read first

- `docs/DESIGN.md`: the design. Section 1 (fidelity policy), 3 (staff rules), 7 (map/materials plan), 9 (what has
  been checked against the real Noita, and what is still open).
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
| `materials/` | Mod 2 (prototype, M5): falling-sand materials. `sim/` is pure Java (no Minecraft types), `world/` connects it to chunks; `src/gametest/` holds checks on real chunks |
| `staves/src/test/.../EngineSelfTest.java` | Engine self-test (plain `main`, no JUnit) |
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
./gradlew :staves:build              # builds the mod jar (JDK 25)
./gradlew :staves:runLoadCheck       # headless server makes a world with the mod and exits (catches load crashes)
./gradlew :materials:simSelfTest     # material simulation self-test
./gradlew :materials:runLoadCheck    # same as the staves one, plus in-world checks; -Parcana.measure runs all box sizes
./gradlew :staves:runClient          # dev client; in a world press K for the dev test menu (or /give, /staff ...)
python tools/generate_assets.py      # regenerate tier models/textures/item definitions (needs Pillow, numpy)
python tools/generate_sounds.py      # regenerate the synthesized spell sounds (needs numpy, soundfile)
blender -b --factory-startup -P tools/blender/build_staves.py   # rebuild staff meshes (OBJ + texture + .blend)
```

Use a temp folder outside the repo for `javac` output.

## Rules

1. **Design-faithful, asset-original.** Match Noita's structure and rules; never copy its art, sounds, text, code or
   data. Our names, numbers, textures and models are our own.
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

- Windows 11, JDK 25, Python 3 with Pillow. Noita (Steam) is installed. The dev build targets Minecraft 26.4 with
  Fabric API 0.169.3+26.4 (`gradle.properties`); the user's own game was on 26.3 and needs 26.4 + that Fabric API to
  play a built jar.
- `gh` is installed and signed in but may not be on PATH in Claude's shells: use `C:\Program Files\GitHub CLI\gh.exe`.
- `./gradlew build` builds the jar and runs the engine self-test; CI (`.github/workflows/build.yml`) runs the same.
- This folder is on an **exFAT** drive with 1 MB clusters: every small file costs 1 MB of disk. Keep bulky
  many-file outputs (unpacked data, caches) on `C:`; `build/` and `run/` here will look much bigger than they are.
- The dev client's game folder (worlds, options, logs) can live outside the repo: set `arcana.runDir=<absolute path>`
  in your personal `~/.gradle/gradle.properties` (never in this repo); `staves/build.gradle` picks it up. On this PC it
  points to a folder on `C:`, because Minecraft creates and deletes a test folder in `saves/` on every keystroke of a
  new world's name, which took ~375 ms per key on the exFAT drive.
