# Phase 1: first playable slice

**Board:** [Arcana board](https://claude.ai/artifact/HVEdPd3juZotSWq9QKF6RL) (claude.ai artifact, private to the
owner; page source in `tools/kanban/index.html`, cards stored in the artifact's database).
**Written:** 2026-12-10. **Starting point:** staff engine done and self-tested (59 checks); Minecraft glue written
and compiled with `javac` against the 26.3 jar, but never built with Gradle or run in game; materials, world,
bestiary and perks not started.

## Goal

By the end of Phase 1, two players can join one world, each hold a staff, arrange spells with `/staff`, see their
mana, and fire Noita-style spell rows that behave as `docs/DESIGN.md` section 3 says, **verified in game**. We also
know, with measured numbers, whether falling-sand materials are feasible in Minecraft blocks. That answer decides how
the rest of the pack (materials, world) is built.

Phase 1 is about **proving the core**, not adding content. The spell-arranging GUI, spell items, the Descent world,
enemies, perks and shops are Phase 2 or later.

## Exit criteria (all must be true)

1. `./gradlew build` passes locally and in GitHub Actions, including the engine self-test.
2. Every item on the in-game checklist (M2) is ticked, or has a card on the board with a decision.
3. The engine implements payload wrap-around, and the self-test covers it.
4. The cast-delay vs recharge question is settled by a test in Noita and recorded in DESIGN section 9.
5. A mana/cooldown HUD shows the held staff's state, correctly, for both players.
6. The materials prototype has been measured with 1 and 2 players, and a **go / adjust / rethink** decision is
   recorded in DESIGN section 7 with the numbers.
7. README "What has been verified" is up to date.

## Milestones

Sizes: S (an evening), M (a few sessions), L (a week of sessions). "You" = needs the game or a decision from you;
"Claude" = code and docs.

### M0. Project setup (done 2026-12-10)

- [x] Workspace: `CLAUDE.md`, `.gitignore` with guards against committing Noita files.
- [x] `noita-reference` skill: unpacks `data.wak` to `%USERPROFILE%\Noita Reference`, looks up spells, perks,
      translations and the biome map.
- [x] Kanban board.
- [x] Public GitHub repo: https://github.com/arianalolachi-ui/arcana-pack

### M1. Build and boot (Claude, S–M). Blocks everything in game

1. [x] Versions now match the example mod's `26.3` branch: Fabric API 0.166.2 → 0.169.0, Gradle 9.6.0 → 9.8.2,
   configuration cache on (2026-12-10).
2. [x] `./gradlew build` is green. The glue compiled with no changes.
3. [x] `engineSelfTest` runs as part of `check`; the empty JUnit `test` task no longer fails the build.
4. [x] GitHub Actions workflow (`.github/workflows/build.yml`): JDK 25, Gradle cache, `./gradlew build`, uploads the
   jar.
5. [x] `fabric.mod.json` description fixed; `gradlew` executable in git.
6. [x] `runClient` reaches the title screen with the mod loaded and a clean log (2026-12-10).

**Done when** CI is green and `runClient` reaches the title screen with the mod listed.

### M2. In-game verification (You test, Claude fixes, M)

In a creative test world, with `/give @s arcana_staves:apprentice_staff`:

- [ ] `/staff set`, `remove`, `clear`, `info`, `reset`, `spells`, `refill`, `skin` all work and give clear messages.
- [ ] Tap = exactly one shot; the staff moves to the next spell.
- [ ] Hold = repeats at the cast delay; after the last spell it waits for the recharge, then starts over.
- [ ] Modifier applies only to its shot; double/triple spell fire together; trigger bolt casts its payload where it
      hits.
- [ ] Out of mana: the unaffordable spell is skipped with an "out of mana" message; mana regenerates over time,
      also while the staff is in a chest or another slot.
- [ ] No re-equip dip on each shot; holding does not slow walking or stop sprinting.
- [ ] Hold pose looks right in first and third person; animated gem animates in hand, in inventory and on the ground.
- [ ] `/staff skin <name>` switches the model (needs a skin made from drawings); the other tiers still look right.
- [ ] 300-bolt cap: spam triple spell with a full row; no lag spike or errors in the log.
- [ ] Fire bolt ignites; bolts don't hurt the caster or other players with friendly fire off.

Each failure becomes a card. Expect fixes in `StaffItem` (use/hold), the item definitions (`select` /
`custom_model_data`), and the display transforms.

### M3. Engine parity with Noita (Claude + You, M)

1. [x] **Payload wrap-around** (confirmed rule, DESIGN 9): when a modifier or trigger at the end of the row needs one
   more spell, it takes it from the start of the row instead of doing nothing. Add self-test cases for modifier-last,
   trigger-last and multicast-last. *Done 2026-12-12: DESIGN 3 rule 10; self-test cases j and z1 to z9 (78 checks).*
2. **Cast delay vs recharge.** The Lua doesn't decide this; the engine does. Test it in Noita with a small local
   test-bench mod (in `Noita/mods/`, never published, never in this repo) that hands you two wands: long cast delay +
   short recharge, and the reverse. Time the gap after the last spell. Record the result in DESIGN 9 and change
   `WandState` if the answer is "they add".
   *2026-12-12: bench mod written (`Noita/mods/arcana_timing_bench`, local only); waiting on your test, see DESIGN 9.*
3. ~~Record the **biome order** in DESIGN 9.~~ Done 2026-12-10 with `noita_query.py biomes`.
4. [x] Use the skill to collect, for later phases, the *shape* of wand stats by depth (`gun_procedural.lua`) and the
   spell spawn levels. Use it to sanity-check our tier table, not to copy numbers.
   *Done 2026-12-12 for wand stats (DESIGN 9: the point-budget shape); spell spawn levels wait for Phase 3 loot.*

### M4. Staff HUD (Claude, S–M)

- Mana bar for the held staff, plus a cast-delay/recharge indicator and the next slot to fire, drawn with Fabric's
  `HudElementRegistry` from the synced item component.
- Recompute mana on the client from `(mana, mana_tick)` and the game time, so the bar moves smoothly without
  per-tick item writes.
- **Done when** the bar matches `/staff info` during tap, hold, out-of-mana and recharge, for both players.
- *2026-12-12: built (`client/StaffHud.java`): mana bar with number, cast-delay/recharge bar, slot row with the next
  spell outlined, top right. Needs your in-game check against `/staff info`, and a two-player check.*

### M5. Materials feasibility prototype (Claude builds, You test, L). The go/no-go

The riskiest assumption in the whole pack (DESIGN 7). Build the smallest thing that answers it. The design below is
built to be cheap from the start (updated 2026-12-12): Minecraft's own block updates are what's slow, not the
simulation math, so most of the work never touches them.

**Status 2026-12-28:** built, checked, and measured in the real client with one player: proposal **go** (DESIGN 7). Open:
two players and the frame rate in normal play. Different from the list below: seven materials instead of two; the arena is
`/arcana testbox`; the budget is a time limit (2 ms) plus a cap on block writes (4,096), because writes turned out to
cost more than cells; liquids move as whole blocks, **without fill levels** until after the first measurement.

1. New Gradle subproject `materials` (`arcana_materials`), same layout as `staves`.
2. Two test materials as our own blocks: a **powder** (falls, piles at an angle) and a **liquid** (falls, spreads
   sideways, sinks under powder). Not vanilla sand/water: vanilla falling blocks are entities and vanilla fluids have
   their own tick rules.
3. **Simulate in our own grid, not in the world.** A compact material grid (one byte per block) for each active
   16x16x16 section, server side. The automaton runs on the grid; changed cells are written to the world once per
   tick, straight into the chunk section, with one batched section-update packet per changed section. No
   per-block `setBlock` (that costs neighbour updates, lighting, heightmaps and a packet each).
4. **Only moving cells cost anything.** Settled cells sleep and wake when a neighbour changes. Each section keeps a
   small dirty box around its awake cells (Noita's approach); sections with none are skipped.
5. **Fixed budget per tick.** A cap on cell updates per tick, round-robin over awake sections, so a big spill slows
   the material, never the server. The cap adapts: it shrinks when tick time (MSPT) rises, and grows back.
6. **Update rate by material.** Powders every tick, liquids every 2, gases (later) every 4. Liquids store a fill
   level (0-8) in the grid instead of moving whole blocks, with a capped sideways spread.
7. **Client cost.** Changes are batched per section, and a busy section is re-sent at most every 2 ticks, so clients
   don't re-mesh the same section every tick. Test materials neither emit nor block light (light updates are very
   expensive); fine detail (dust, splashes) comes from particles, not blocks.
8. **Shallow world.** The test arena is wide and tall but only 8-16 blocks deep (the 2.5D layout of DESIGN 7):
   about a tenth of the cells of a full 3D cave, and closer to Noita's side-on view.
9. Test arena: `/arcana testcave <size>` builds a closed box with pockets of powder and liquid and a floor you can
   blow holes in with a test spell. The hole is carved in one batch; only a few blocks become falling debris.
10. **Debug readout** (dev only): awake cells, cell updates and ms per tick, sections and packets sent per tick.
11. Measure: MSPT with `/tick query` and the spark profiler, plus the readout, for 1 and 2 players, at 2-3 arena
    sizes. Put the numbers in a table in DESIGN 7.
12. Decide:
   - **Go**: block-based materials hold 20 TPS with headroom (target MSPT under 25 ms with 2 players).
   - **Adjust**: holds only with a smaller radius, a lower update rate or fewer active cells; write the limits down.
   - **Rethink**: neither works; write up the alternative (a sub-block simulation layer with its own renderer)
     for Phase 2.
   - In reserve if the numbers are close: run sections on worker threads in four checkerboard passes so neighbours
     never clash (Noita's scheme), applying results on the server thread. Measure single-threaded first.

### M6. Co-op smoke test (You + a friend, S)

`./gradlew :staves:runServer` (or a LAN world) with two clients: both cast; both see each other's bolts and
particles; friendly fire off works; the HUD is right for both; the M5 arena measured with two players.

## Order

```
M0 (done) ─► M1 ─► M2 ─┬─► M3 ─┐
               │       └─► M4 ─┼─► M6 ─► Phase 1 review
               └─► M5 ─────────┘
```

M5 needs only M1 (a working build), so it can run in parallel with M2–M4.

## Risks

| Risk | What we do |
|---|---|
| Loom `1.19-SNAPSHOT` or Minecraft names break the build | Check the example mod's branch for our version first (26.4 since 2026-12-12); pin a release Loom if one exists |
| Hold-to-fire behaves differently on a real client (use state resets, server/client tick mismatch) | Fall back to a client-sent "trigger held" packet, server-side fire timer |
| Falling-sand cost is too high | That is what M5 is for; the plan has "adjust" and "rethink" exits |
| Accidental copying from Noita | Reference lives outside the repo; `.gitignore` guards; rules in `CLAUDE.md` and the skill |
| exFAT drive (1 MB clusters) makes `build/`, `run/` and `.git` use far more disk than their size | Fine for now (600 GB free); move the repo to an NTFS drive if it becomes a problem |

## Phase 2 preview (not in scope)

Spell-arranging GUI and spell items you find or buy; first Descent dimension slice (biome stack, Holy Mountain
rooms); materials module proper (if M5 says go); first enemies (reskinned vanilla mobs); recipes for staff tiers.
