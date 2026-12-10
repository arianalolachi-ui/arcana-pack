---
name: noita-reference
description: Look up how Noita actually works (spells and wand casting, wand generation, perks, biomes and their order, enemies and bosses, materials and reactions, shops, alchemy, secrets) by reading the unpacked game files on this PC, so the Arcana mods can match Noita's design. Use whenever a task says "as in Noita", "check against Noita", "how does Noita do X", touches staff/spell rules, tiers, perks, biome layout, enemies or materials, or settles an item in docs/DESIGN.md section 9. Also use to (re)unpack the game data after a Noita update.
---

# Noita reference

Noita is not a Unity game, so Unity tools such as AssetRipper do not apply. Its scripts, entity XML, materials and
images are packed in `data/data.wak`, a simple archive that `scripts/unpack_noita.py` extracts. It only reads the
install; it does not run the game or change anything in its folder.

## Rules (read first)

The pack's policy is **design-faithful, asset-original** (`docs/DESIGN.md` section 1), and Noita's Modding Agreement
forbids redistributing a substantial part of its code, content or assets. So:

1. **Never copy Noita files, code, text, sprites or sounds into this repo**, not even "temporarily" or in a test.
   The reference folder lives outside the repo on purpose. Do not add it to the repo, a gist or an artifact.
2. **Read, then describe the rule in your own words.** Quote at most a function name or a short identifier
   (for example `draw_actions`, `ACTION_TYPE_MODIFIER`, `LIGHT_BULLET`) so the finding can be found again.
3. **Numbers are a reference, not a copy target.** Our tiers, spells and costs are our own. Use Noita's values to
   learn the *shape* (what scales with depth, which stat trades against which), then pick our own numbers.
4. Our names are our own: Noita's spell/perk/biome names can be used in notes to identify what we compared against,
   never as names of our items, blocks, mobs or text in game.
5. **Record findings** in `docs/DESIGN.md` section 9: the rule in plain words, the file and function it came from,
   and the date. Mark whether it is *confirmed from the scripts* or *still needs an in-game test* (some rules live
   in the compiled engine, not in Lua).

## Setup and status

The reference folder is `%USERPROFILE%\Noita Reference` (override with the `NOITA_REF` environment variable).
Scripts are in this skill's `scripts/` folder; always run Python with `-I`.

```
python -I .claude/skills/noita-reference/scripts/unpack_noita.py --check   # is the reference there and current?
python -I .claude/skills/noita-reference/scripts/unpack_noita.py           # (re)unpack; auto-finds Noita via Steam
```

`--check` compares the game's `_version_hash.txt` with the one recorded at unpack time. Re-unpack after a Noita
update. Keep the folder off exFAT drives (1 MB per small file turns 70 MB into 15 GB).

## Fast lookups

```
Q="python -I .claude/skills/noita-reference/scripts/noita_query.py"
$Q spell LIGHT_BULLET          # spell definition + English name/description (also by name: $Q spell "spark bolt")
$Q spells --type MODIFIER      # table of spells: PROJECTILE, STATIC_PROJECTILE, MODIFIER, DRAW_MANY, MATERIAL,
                               #   OTHER, UTILITY, PASSIVE
$Q perk CRITICAL_HIT           # one perk;  $Q perks  for the table
$Q text '$action_bomb'         # translation key -> English;  $Q text --search "teleport"  for the reverse
$Q biomes [--grid]             # the biome stack down the main column, with depths (and the whole map)
```

For anything else, search the reference folder directly with Grep/Glob (path
`C:\Users\<you>\Noita Reference\data`) and read the files. `references/map.md` says where each system lives.

## How to answer "how does Noita do X"

1. `--check` the reference; unpack if missing or out of date.
2. Find the file with `references/map.md`, then Grep for the identifier (spell id, perk id, component name).
3. Read the logic. For engine components (`*Component` in entity XML), look up their fields in
   `tools_modding/component_documentation.txt`; for Lua API calls (`EntityGetComponent`, `GameGetFrameNum`...) see
   `tools_modding/lua_api_documentation.txt`.
4. Explain the rule in your own words, say how sure you are (scripts vs. engine), and point out how it maps to our
   code (`staves/src/main/java/dev/arcana/staves/engine/` for casting).
5. If it settles or changes a design question, update `docs/DESIGN.md` section 9 (and the engine and its self-test
   if the rule changes behaviour).
