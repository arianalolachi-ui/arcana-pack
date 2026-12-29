#!/usr/bin/env python3
"""Draws the blocks of the world mod and writes their models, block states and names.

    python tools/generate_world_assets.py            # needs Pillow
    python tools/generate_world_assets.py --sheet out.png   # also an enlarged overview

Everything is drawn here from noise and simple shapes. The looks are our own: never draw them after Noita's materials
or backgrounds (docs/DESIGN.md section 1).
"""
import argparse
import json
import math
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "world/src/main/resources/assets/arcana_world"
N = 16

NAMES = {
    "dense": "Dense Rock", "turf": "Gully Turf", "soil": "Gully Soil",
    "dig_earth": "Diggings Earth", "dig_stone": "Diggings Stone", "dig_seam": "Glimmer Seam",
    "pit_stone": "Pit Stone", "pit_coal": "Pit Coal", "pit_ember": "Ember Seam",
    "beam": "Timber Prop", "lamp": "Digger's Lamp", "pedestal": "Staff Pedestal",
    "brick": "Rest Room Brick", "tile": "Rest Room Tile", "rest_lamp": "Rest Room Lamp", "portal": "Way Down",
}


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def rnd(x, y, seed):
    h = (x * 374761393 + y * 668265263 + seed * 2246822519) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535


def smooth(x, y, seed, cells):
    """Noise that repeats at the edge of the tile."""
    fx, fy = x * cells / N, y * cells / N
    x0, y0 = int(fx), int(fy)
    tx, ty = fx - x0, fy - y0
    tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
    c = [[rnd((x0 + i) % cells, (y0 + j) % cells, seed) for i in (0, 1)] for j in (0, 1)]
    return (c[0][0] * (1 - tx) + c[0][1] * tx) * (1 - ty) + (c[1][0] * (1 - tx) + c[1][1] * tx) * ty


def paint(fn):
    img = Image.new("RGBA", (N, N))
    for y in range(N):
        for x in range(N):
            c = fn(x, y)
            img.putpixel((x, y), tuple(max(0, min(255, round(v))) for v in c) + (255,))
    return img


def ramp(colours, t):
    t = max(0, min(0.9999, t)) * (len(colours) - 1)
    i = int(t)
    a, b = rgb(colours[i]), rgb(colours[i + 1])
    # A few flat steps rather than a smooth fade: it reads as drawn, not blurred.
    f = round((t - i) * 3) / 3
    return tuple(p + (q - p) * f for p, q in zip(a, b))


def rock(seed, colours, grain=0.35, cells=4):
    return lambda x, y: ramp(colours, smooth(x, y, seed, cells) * (1 - grain) + rnd(x, y, seed + 9) * grain)


def layered(seed, colours):
    """Rock in thin tilted beds."""
    def fn(x, y):
        bed = math.sin((y + 1.6 * math.sin(x * math.pi / 8)) * math.pi / 4) * 0.5 + 0.5
        return ramp(colours, 0.55 * bed + 0.45 * rnd(x, y, seed))
    return fn


def seam(seed, base, glow):
    def fn(x, y):
        d = abs(smooth(x, y, seed, 4) - 0.5)
        if d < 0.05:
            return ramp(glow, 1 - d / 0.05)
        return base(x, y)
    return fn


def beam(x, y):
    edge = x in (0, 15)
    grain = smooth(x * 3 % 16, y, 31, 4) * 0.6 + rnd(x, y // 3, 32) * 0.4
    c = ramp(["#3f2a1b", "#6d4a2c", "#8a6238"], grain * (0.5 if edge else 1))
    return ramp(["#2b2d33", "#5b606b", "#7d8391"], rnd(x, y, 33)) if y in (3, 4) else c


def beam_end(x, y):
    d = max(abs(x - 7.5), abs(y - 7.5))
    return ramp(["#4a311f", "#7b5531", "#9a7143"], (d % 3) / 3 * 0.8 + 0.2 * rnd(x, y, 34))


def lamp(x, y):
    frame = x in (0, 1, 14, 15) or y in (0, 1, 14, 15) or (x in (7, 8) and y in (2, 13))
    if frame:
        return ramp(["#2a2420", "#54483b"], rnd(x, y, 41))
    d = math.hypot(x - 7.5, y - 7.5) / 8
    return ramp(["#fff3c4", "#ffc65a", "#c9702a"], d + 0.12 * rnd(x, y, 42))


def bricks(seed, colours, mortar, w=8, h=4):
    def fn(x, y):
        row = y // h
        bx = (x + (w // 2 if row % 2 else 0)) % N
        if y % h == h - 1 or bx % w == w - 1:
            return ramp(mortar, rnd(x, y, seed + 1))
        lit = 0.25 if y % h == 0 else 0
        return ramp(colours, 0.25 + lit + 0.3 * rnd(bx // w, row, seed) + 0.2 * rnd(x, y, seed + 2))
    return fn


def tile(x, y):
    if x % 8 == 7 or y % 8 == 7:
        return rgb("#22313a")
    diamond = abs(x % 8 - 3) + abs(y % 8 - 3)
    if diamond == 2:
        return ramp(["#b98d3f", "#e2be6a"], rnd(x, y, 52))
    return ramp(["#3d5a66", "#54798a"], rnd(x, y, 51))


def rest_lamp(x, y):
    d = abs(x - 7.5) + abs(y - 7.5)
    if x in (0, 15) or y in (0, 15):
        return ramp(["#8a6a2f", "#d3ab58"], rnd(x, y, 61))
    return ramp(["#ffffff", "#c9fff2", "#6fd9c8", "#2f7f86"], d / 15 + 0.08 * rnd(x, y, 62))


def pedestal_side(x, y):
    if y < 3 or y > 12:
        return ramp(["#6a6f80", "#9aa1b5"], rnd(x, y, 71))
    if x in (0, 1, 14, 15):
        return rgb("#2a2d38")
    return ramp(["#474b5a", "#646a7d"], rnd(x, y, 72)) if (abs(x - 7.5) + abs(y - 7.5) > 3) else ramp(["#6fe3d2", "#c9fff2"], rnd(x, y, 73))


def pedestal_top(x, y):
    d = math.hypot(x - 7.5, y - 7.5)
    return ramp(["#6fe3d2", "#c9fff2"], rnd(x, y, 74)) if 4.2 < d < 5.6 else ramp(["#5a5f70", "#9097ab"], rnd(x, y, 75))


def turf_side(soil):
    def fn(x, y):
        return ramp(["#3f5a2c", "#6d8c3e"], rnd(x, y, 81)) if y < 3 + 2 * rnd(x, 0, 82) else soil(x, y)
    return fn


def portal_frames():
    """Rings running inwards, 8 frames in one strip."""
    strip = Image.new("RGBA", (N, N * 8))
    for f in range(8):
        def fn(x, y, f=f):
            wave = math.sin(x * math.pi / 8 + f * math.pi / 4) + math.sin(y * math.pi / 8 - f * math.pi / 4)
            return ramp(["#0d3b4a", "#18808a", "#4fe0c8", "#d8fff4"], wave * 0.22 + 0.45 + 0.12 * rnd(x, y, 90 + f))
        strip.paste(paint(fn), (0, N * f))
    return strip


def textures():
    earth = rock(1, ["#3b2a20", "#5a4030", "#745540", "#8a6a4e"])
    dstone = rock(2, ["#4a4540", "#6a6259", "#857b6e"], 0.3)
    pit = layered(3, ["#23252d", "#353946", "#484e5e"])
    coal = rock(4, ["#121318", "#1e2028", "#343845"], 0.55)
    soil = rock(5, ["#4b3524", "#6a4d33", "#80603f"], 0.5)
    return {
        "dense": paint(rock(6, ["#0f1016", "#191b24", "#272a37"], 0.25)),
        "turf_top": paint(rock(7, ["#3f5a2c", "#567437", "#76944a"], 0.6)),
        "turf_side": paint(turf_side(soil)),
        "soil": paint(soil),
        "dig_earth": paint(earth),
        "dig_stone": paint(dstone),
        "dig_seam": paint(seam(8, dstone, ["#7a6a3a", "#c9a94a", "#fff0b0"])),
        "pit_stone": paint(pit),
        "pit_coal": paint(coal),
        "pit_ember": paint(seam(9, coal, ["#7a2a18", "#e0602a", "#ffd27a"])),
        "beam": paint(beam), "beam_end": paint(beam_end),
        "lamp": paint(lamp),
        "pedestal_side": paint(pedestal_side), "pedestal_top": paint(pedestal_top),
        "brick": paint(bricks(10, ["#3c4a5c", "#566a80", "#7088a0"], ["#1d2530", "#2a3441"])),
        "tile": paint(tile),
        "rest_lamp": paint(rest_lamp),
        "portal": portal_frames(),
    }


ITEMS = {
    # Our own shapes: a faceted heart in a gold band, and a tilted drop with a spark in it.
    "life_heart": """
................
................
...kkk....kkk...
..krrrk..krrRk..
.krwrrrkkrrrrRk.
.krwrrrrrrrrrRk.
.krrrrrrrrrrRRk.
.kyyyyyyyyyyyyk.
..kYYYYYYYYYYk..
...krrrrrrRRk...
....krrrrRRk....
.....krrRRk.....
......kRRk......
.......kk.......
................
................""",
    "spell_font": """
................
.......kk.......
......kcck......
......kcBk......
.....kccbBk.....
.....kcbbBk.....
....kcwcbbBk....
....kcwbbbBk....
...kcwcbybbBk...
...kccbywybBk...
...kcbbbybbBk...
...kcbbbbbbBk...
....kbbbbBBk....
.....kBBBBk.....
......kkkk......
................""",
}
INK = {"k": "#1b1e2b", "r": "#e0483f", "R": "#96283a", "w": "#ffffff", "y": "#ffe07a", "Y": "#c08a34",
       "c": "#8df0ea", "b": "#3fb0c8", "B": "#25668c"}


def drawn(art):
    img = Image.new("RGBA", (N, N))
    for y, row in enumerate(art.strip("\n").split("\n")):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), rgb(INK[ch]) + (255,))
    return img


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def main():
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("--sheet", help="also save an enlarged overview here")
    opts = args.parse_args()
    out = ASSETS / "textures/block"
    out.mkdir(parents=True, exist_ok=True)
    images = textures()
    for name, img in images.items():
        img.save(out / f"{name}.png")
    write_json(out / "portal.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})

    t = "arcana_world:block/"
    for name in NAMES:
        if name == "turf":
            model = {"parent": "minecraft:block/cube_bottom_top",
                     "textures": {"top": t + "turf_top", "side": t + "turf_side", "bottom": t + "soil"}}
        elif name == "beam":
            model = {"parent": "minecraft:block/cube_column", "textures": {"end": t + "beam_end", "side": t + "beam"}}
        elif name == "pedestal":
            model = {"parent": "minecraft:block/cube_column",
                     "textures": {"end": t + "pedestal_top", "side": t + "pedestal_side"}}
        elif name == "portal":
            face = {"texture": "#all"}
            model = {"parent": "minecraft:block/block", "textures": {"all": t + "portal", "particle": t + "portal"},
                     "elements": [{"from": [0, 0, 0], "to": [16, 12, 16], "shade": False,
                                   "faces": {d: dict(face) for d in ("up", "down", "north", "south", "east", "west")}}]}
        else:
            model = {"parent": "minecraft:block/cube_all", "textures": {"all": t + name}}
        write_json(ASSETS / f"models/block/{name}.json", model)
        write_json(ASSETS / f"blockstates/{name}.json", {"variants": {"": {"model": t + name}}})
        write_json(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": t + name}})
    (ASSETS / "textures/item").mkdir(parents=True, exist_ok=True)
    for name, art in ITEMS.items():
        images[name] = drawn(art)
        images[name].save(ASSETS / f"textures/item/{name}.png")
        write_json(ASSETS / f"models/item/{name}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcana_world:item/{name}"}})
        write_json(ASSETS / f"items/{name}.json",
                   {"model": {"type": "minecraft:model", "model": f"arcana_world:item/{name}"}})
    # Spell items show the icons of the staves mod: run this again when it has new spells.
    write_json(ASSETS.parent / "minecraft/atlases/items.json",
               {"sources": [{"type": "minecraft:directory", "source": "gui/sprites/spell", "prefix": "spell/"}]})
    icons = ROOT / "staves/src/main/resources/assets/arcana_staves/textures/gui/sprites/spell"
    spells = sorted(p.stem for p in icons.glob("*.png"))
    for spell in spells:
        write_json(ASSETS / f"models/item/spell/{spell}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcana_staves:spell/{spell}"}})
    model = lambda name: {"type": "minecraft:model", "model": f"arcana_world:item/{name}"}
    write_json(ASSETS / "items/spell.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:component", "component": "arcana_world:spell",
        "cases": [{"when": s, "model": model(f"spell/{s}")} for s in spells], "fallback": model("spell_font")}})
    lang = {f"block.arcana_world.{k}": v for k, v in NAMES.items()}
    lang.update(EXTRA_NAMES)
    write_json(ASSETS / "lang/en_us.json", lang)
    if opts.sheet:
        # Each texture as a 3 by 3 wall, to see how it tiles.
        sheet = Image.new("RGBA", (7 * 200, -(-len(images) // 7) * 200), (120, 130, 140, 255))
        for i, img in enumerate(images.values()):
            tile3 = Image.new("RGBA", (48, 48))
            for j in range(9):
                tile3.paste(img.crop((0, 0, 16, 16)), (j % 3 * 16, j // 3 * 16))
            sheet.paste(tile3.resize((192, 192), Image.NEAREST), (i % 7 * 200 + 4, i // 7 * 200 + 4))
        sheet.save(opts.sheet)
    print(f"{len(images)} textures for {len(NAMES)} blocks written to {ASSETS.relative_to(ROOT)}")


# Names of things that aren't blocks.
EXTRA_NAMES = {
    "item.arcana_world.life_heart": "Heart of the Room",
    "item.arcana_world.spell": "Spell",
    "item.arcana_world.spell_font": "Spell Font",
    "entity.arcana_world.pickup": "Find",
    "biome.arcana_world.descent": "The Descent",
}

if __name__ == "__main__":
    main()
