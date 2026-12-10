#!/usr/bin/env python3
"""Look things up in the unpacked Noita reference (made by unpack_noita.py).

    python -I noita_query.py where                       # print the reference folder and its version
    python -I noita_query.py spell LIGHT_BULLET          # one spell's definition + English name/description
    python -I noita_query.py spell "spark bolt"          # same, found by English name
    python -I noita_query.py spells [--type MODIFIER]    # table: id, type, mana, uses, spawn levels, name
    python -I noita_query.py perk CRITICAL_HIT           # one perk's definition + English text
    python -I noita_query.py perks                       # table of all perks
    python -I noita_query.py text '$action_bomb'         # translation key -> English
    python -I noita_query.py text --search "teleport"    # English text -> matching keys
    python -I noita_query.py biomes [--grid]             # biome stack down the main column (and the full map)

Output is for reading and paraphrasing only. Do not paste it into project files (see SKILL.md, "Rules").
"""
import argparse
import csv
import os
import re
import sys
from pathlib import Path

REF = Path(os.environ.get("NOITA_REF", Path.home() / "Noita Reference"))
DATA = REF / "data"
GUN_ACTIONS = DATA / "scripts/gun/gun_actions.lua"
PERK_LIST = DATA / "scripts/perks/perk_list.lua"
COMMON_CSV = DATA / "translations/common.csv"
BIOMES_ALL = DATA / "biome/_biomes_all.xml"

sys.stdout.reconfigure(encoding="utf-8", errors="replace")


def need(path: Path):
    if not path.exists():
        sys.exit(f"Missing {path}. Run unpack_noita.py first (or set NOITA_REF).")


# ---------- translations ----------
_text = None


def texts():
    global _text
    if _text is None:
        need(COMMON_CSV)
        _text = {}
        with open(COMMON_CSV, encoding="utf-8", newline="") as f:
            for row in csv.reader(f):
                if len(row) > 1 and row[0]:
                    _text[row[0]] = row[1]
    return _text


def tr(key: str | None) -> str:
    if not key:
        return ""
    return texts().get(key.lstrip("$"), key)


# ---------- Lua table blocks (spells, perks) ----------
def lua_blocks(path: Path):
    """Yield (id, block_text) for each top-level `{ id = "..." ... }` entry in a Lua list file."""
    need(path)
    lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
    id_re = re.compile(r'^\s*id\s*=\s*"([^"]+)"')
    for i, line in enumerate(lines):
        m = id_re.match(line)
        if not m:
            continue
        start = i
        while start > 0 and lines[start].strip() != "{":
            start -= 1
        depth, end = 0, start
        for end in range(start, len(lines)):
            code = lines[end].split("--", 1)[0]
            depth += code.count("{") - code.count("}")
            if depth <= 0 and end > start:
                break
        block = "\n".join(lines[start:end + 1])
        if block.lstrip().startswith("{") and not lines[start - 1].lstrip().startswith("--[["):
            yield m.group(1), block


def field(block: str, name: str) -> str:
    m = re.search(rf'^\s*{name}\s*=\s*("?)([^",\n]*)\1', block, re.M)
    return m.group(2).strip() if m else ""


def find_block(path: Path, query: str, name_field: str):
    q = query.strip().lower()
    by_id, by_name = None, []
    for bid, block in lua_blocks(path):
        if bid.lower() == q:
            by_id = (bid, block)
            break
        if q in tr(field(block, name_field)).lower():
            by_name.append((bid, block))
    if by_id:
        return [by_id]
    return by_name


def cmd_one(path: Path, query: str, name_field: str, desc_field: str, kind: str):
    hits = find_block(path, query, name_field)
    if not hits:
        sys.exit(f"No {kind} matches {query!r}.")
    if len(hits) > 1:
        print(f"{len(hits)} {kind}s match {query!r}; showing the first. Others: "
              + ", ".join(h[0] for h in hits[1:]))
    bid, block = hits[0]
    print(f"{kind} {bid}: {tr(field(block, name_field))}")
    print(f"  {tr(field(block, desc_field))}")
    print(f"  (from {path.relative_to(REF).as_posix()})\n")
    print(block)


def cmd_spells(type_filter: str | None):
    rows = []
    for bid, block in lua_blocks(GUN_ACTIONS):
        t = field(block, "type").replace("ACTION_TYPE_", "")
        if type_filter and type_filter.upper() not in t:
            continue
        rows.append((bid, t, field(block, "mana") or "-", field(block, "max_uses") or "-",
                     field(block, "spawn_level") or "-", tr(field(block, "name"))))
    print(f"{'id':32} {'type':18} {'mana':>5} {'uses':>5}  {'spawn levels':18} name")
    for r in rows:
        print(f"{r[0]:32} {r[1]:18} {r[2]:>5} {r[3]:>5}  {r[4]:18} {r[5]}")
    print(f"\n{len(rows)} spells")


def cmd_perks():
    rows = [(bid, field(b, "stackable").replace("STACKABLE_", "") or "-", tr(field(b, "ui_name")))
            for bid, b in lua_blocks(PERK_LIST)]
    print(f"{'id':32} {'stackable':10} name")
    for r in rows:
        print(f"{r[0]:32} {r[1]:10} {r[2]}")
    print(f"\n{len(rows)} perks")


def cmd_text(key: str | None, search: str | None):
    if search:
        s = search.lower()
        for k, v in texts().items():
            if s in v.lower():
                print(f"{k:45} {v[:120]}")
    elif key:
        print(tr(key))


# ---------- biome map ----------
def cmd_biomes(show_grid: bool):
    need(BIOMES_ALL)
    try:
        from PIL import Image
    except ImportError:
        sys.exit("The biomes command needs Pillow: pip install pillow")
    xml = BIOMES_ALL.read_text(encoding="utf-8", errors="replace")
    image_rel = re.search(r'biome_image_map="([^"]+)"', xml).group(1)
    offset_y = int(re.search(r'biome_offset_y="(\d+)"', xml).group(1))
    colors = {}
    for m in re.finditer(r"<Biome\b(.*?)>", xml, re.S):
        attrs = dict(re.findall(r'(\w+)="([^"]*)"', m.group(1)))
        if "color" in attrs and "biome_filename" in attrs:
            colors[attrs["color"].lower()[-6:]] = Path(attrs["biome_filename"]).stem
    img = Image.open(REF / image_rel).convert("RGB")
    w, h = img.size

    def name_at(x, y):
        r, g, b = img.getpixel((x, y))
        return colors.get(f"{r:02x}{g:02x}{b:02x}", f"?{r:02x}{g:02x}{b:02x}")

    cx = w // 2
    print(f"Biome map {image_rel}: {w} x {h} cells, each 512 x 512 world pixels. "
          f"Row {offset_y} is world y = 0; column {cx} is world x = 0.\n")
    print("Main column, top to bottom (row: biome; side columns in brackets when they differ):")
    prev = None
    for y in range(h):
        mid = name_at(cx, y)
        sides = {name_at(cx - 1, y), name_at(cx + 1, y)} - {mid}
        line = f"{mid}" + (f"  [{', '.join(sorted(sides))}]" if sides else "")
        if line != prev:
            print(f"  row {y:2} (depth {(y - offset_y) * 512:>6}): {line}")
            prev = line
    if show_grid:
        names = sorted({name_at(x, y) for x in range(w) for y in range(h)})
        sym = "".join(chr(c) for c in list(range(65, 91)) + list(range(97, 123)) + list(range(48, 58)))
        code = {n: sym[i % len(sym)] for i, n in enumerate(names)}
        print("\nFull map:")
        for y in range(h):
            print(f"  {y:2} " + "".join(code[name_at(x, y)] for x in range(w)))
        print("\nLegend: " + ", ".join(f"{code[n]}={n}" for n in names))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    sub.add_parser("where")
    p = sub.add_parser("spell"); p.add_argument("query")
    p = sub.add_parser("spells"); p.add_argument("--type", help="e.g. PROJECTILE, MODIFIER, DRAW_MANY, UTILITY")
    p = sub.add_parser("perk"); p.add_argument("query")
    sub.add_parser("perks")
    p = sub.add_parser("text"); p.add_argument("key", nargs="?"); p.add_argument("--search")
    p = sub.add_parser("biomes"); p.add_argument("--grid", action="store_true")
    a = ap.parse_args()

    if a.cmd == "where":
        m = REF / "MANIFEST.txt"
        print(f"Reference: {REF}")
        print(m.read_text(encoding="utf-8") if m.is_file() else "Not unpacked yet: run unpack_noita.py")
    elif a.cmd == "spell":
        cmd_one(GUN_ACTIONS, a.query, "name", "description", "spell")
    elif a.cmd == "spells":
        cmd_spells(a.type)
    elif a.cmd == "perk":
        cmd_one(PERK_LIST, a.query, "ui_name", "ui_description", "perk")
    elif a.cmd == "perks":
        cmd_perks()
    elif a.cmd == "text":
        cmd_text(a.key, a.search)
    elif a.cmd == "biomes":
        cmd_biomes(a.grid)


if __name__ == "__main__":
    main()
