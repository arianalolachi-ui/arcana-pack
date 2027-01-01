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
    "rime_rock": "Rime Rock", "rime_snow": "Packed Drift", "rime_ice": "Deep Ice",
    "hold_rock": "Hold Rock", "hold_plate": "Riveted Plate", "hold_panel": "Hold Panel", "hold_lamp": "Hold Lamp",
    "wild_soil": "Rootwild Soil", "wild_moss": "Thick Moss", "wild_bloom": "Glowbloom", "wild_trunk": "Rootwild Trunk",
    "works_rock": "Works Rock", "works_brass": "Brass Plating", "works_vat": "Vat Glass",
    "hall_stone": "Hall Stone", "hall_brick": "Hall Brick", "hall_gilt": "Gilded Band", "hall_lamp": "Hall Lamp",
    "kiln_rock": "Ember Rock", "kiln_stone": "Causeway Stone", "athanor": "Athanor", "work_gold": "Gold of the Work",
    "beam": "Timber Prop", "lamp": "Digger's Lamp", "pedestal": "Staff Pedestal",
    "brick": "Rest Room Brick", "tile": "Rest Room Tile", "rest_lamp": "Rest Room Lamp", "portal": "Way Down",
    "waking_stone": "Waking Stone", "cursed": "Cursed Rock",
    "loose_brick": "Loose Brick", "gold_glyph": "Golden Glyphs", "green_glyph": "Green Glyphs", "chain": "Lamp Chain",
    "vine": "Hanging Vine", "staff_statue": "Statue with a Staff", "globe_statue": "Statue with a Globe", "silt": "Pool Silt", "crystal_stand": "Crystal Stand",
    "worm_crystal": "Worm Crystal",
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


# Five signs of our own, 3 wide and 7 high.
SIGNS = ["#.#.#.###.#..#.#.#.##", ".#.###.#..#.#.##.#.#.", "####.#..#.#..##.#.###", "#..#..##.#.##.#..####", ".#.#.##.#.#..#.###.#."]


def glyphs(colours):
    """A band of glowing signs between two lines."""
    def fn(x, y):
        sign = SIGNS[(x // 5 * 2 + 1) % len(SIGNS)]
        lit = y in (1, 14) or (4 <= y <= 10 and x < 15 and 1 <= x % 5 <= 3 and sign[(y - 4) * 3 + x % 5 - 1] == "#")
        return ramp(colours, 0.4 + 0.6 * rnd(x, y, 151)) if lit else ramp(["#1f2733", "#334052"], rnd(x, y, 152))
    return fn


def loose_brick(x, y):
    """The room's bricks, pale and cracked."""
    if abs((x * 3 + y * 5 + 4 * int(rnd(x // 3, y // 3, 153) * 3)) % 23) < 2:
        return rgb("#2b2a2c")
    return bricks(154, ["#6d6a62", "#8f8a7c", "#ada692"], ["#3a3833", "#4a4841"])(x, y)


def crystal(x, y):
    return ramp(["#1d5f9e", "#3fa9f0", "#a8e4ff", "#ffffff"], 0.65 * ((x + 2 * y) % 9) / 8 + 0.35 * rnd(x, y, 155))


def metal(x, y):
    return ramp(["#3b414d", "#5d6675", "#8a94a6"], 0.6 * (1 - y / 15) + 0.4 * rnd(x, y, 156))


def statue_stone(x, y):
    return ramp(["#5b625f", "#7d8580", "#9ea69d"], 0.6 * rnd(x // 2, y // 3, 157) + 0.4 * rnd(x, y, 158))


def statue_shade(x, y):
    """Where no light gets in: under the hood, between the steps of the plinth."""
    return ramp(["#23282a", "#343b3d"], rnd(x, y, 159))


def statue_smooth(x, y):
    """What they hold is polished, with a worn inlay."""
    if y % 8 == 3:
        return ramp(["#4c7f86", "#79b8b6"], rnd(x, y, 160))
    return ramp(["#8f9a98", "#b7c1bb"], 0.5 * rnd(x // 3, y // 3, 161) + 0.5 * rnd(x, y, 162))


def statue_globe(x, y):
    """Pale and polished, with lands of a world nobody knows."""
    if rnd(x // 3, y // 2, 163) + 0.5 * rnd(x, y, 164) > 0.85:
        return ramp(["#4c8f8c", "#86cfc4"], rnd(x, y, 165))
    return ramp(["#b9c2bb", "#e6ebe0"], rnd(x // 2, y // 2, 166))


def rest_lamp(x, y):
    d = abs(x - 7.5) + abs(y - 7.5)
    if x in (0, 15) or y in (0, 15):
        return ramp(["#8a6a2f", "#d3ab58"], rnd(x, y, 61))
    return ramp(["#ffffff", "#c9fff2", "#6fd9c8", "#2f7f86"], d / 15 + 0.08 * rnd(x, y, 62))


def waking_side(x, y):
    """Dark stone with a pale line running up to the flame."""
    if abs(x - 7.5) < 1 and y % 5 != 4:
        return ramp(["#3fb6d6", "#c4f6ff"], 1 - y / 15)
    return ramp(["#262c3d", "#3a4358", "#525d76"], 0.75 * rnd(x // 2, y // 2, 81) + 0.25 * rnd(x, y, 82))


def waking_flame(x, y):
    d = math.hypot(x - 7.5, (y - 9) * 0.8)
    return ramp(["#ffffff", "#b9f4ff", "#4ec3e8", "#1f6fa8"], min(1, d / 9 + 0.15 * rnd(x, y, 83)))


def pedestal_side(x, y):
    if y < 3 or y > 12:
        return ramp(["#6a6f80", "#9aa1b5"], rnd(x, y, 71))
    if x in (0, 1, 14, 15):
        return rgb("#2a2d38")
    return ramp(["#474b5a", "#646a7d"], rnd(x, y, 72)) if (abs(x - 7.5) + abs(y - 7.5) > 3) else ramp(["#6fe3d2", "#c9fff2"], rnd(x, y, 73))


def pedestal_top(x, y):
    d = math.hypot(x - 7.5, y - 7.5)
    return ramp(["#6fe3d2", "#c9fff2"], rnd(x, y, 74)) if 4.2 < d < 5.6 else ramp(["#5a5f70", "#9097ab"], rnd(x, y, 75))


def plate(seed, colours, rivet):
    """A metal plate with a lit edge and a rivet in each corner."""
    def fn(x, y):
        if (x in (2, 13)) and (y in (2, 13)):
            return rgb(rivet)
        if x == 15 or y == 15:
            return rgb(colours[0])
        if x == 0 or y == 0:
            return rgb(colours[-1])
        return ramp(colours[1:-1], 0.6 * smooth(x, y, seed, 2) + 0.4 * rnd(x, y // 4, seed + 1))
    return fn


def panel(x, y):
    """Three lit slits in a plate."""
    if 3 <= x <= 12 and y in (4, 5, 8, 9, 12, 13):
        return ramp(["#ff9d3c", "#ffd58a"], rnd(x, y, 104))
    return plate(103, ["#1d2126", "#3a424b", "#4a545f", "#6d7986"], "#8b98a6")(x, y)


def cage_lamp(frame, glow, seed):
    def fn(x, y):
        if x % 5 == 0 or y in (0, 15):
            return ramp(frame, rnd(x, y, seed))
        return ramp(glow, abs(y - 7.5) / 8 + 0.1 * rnd(x, y, seed + 1))
    return fn


def bloom(x, y):
    """Four petalled flowers on moss."""
    fx, fy = x % 8 - 3.5, y % 8 - 3.5
    d = math.hypot(fx, fy)
    if d < 1.2:
        return rgb("#fff4b8")
    if d < 1.6 + 1.7 * abs(math.cos(2 * math.atan2(fy, fx))):
        return ramp(["#c94fd0", "#f39cf0"], rnd(x, y, 113))
    return ramp(["#1f4a34", "#2f6b43"], rnd(x, y, 114))


def trunk(x, y):
    grain = abs(math.sin((x + 1.5 * math.sin(y * math.pi / 8)) * math.pi / 4))
    return ramp(["#2b2119", "#4c3a29", "#6b523a", "#4f6b35"], 0.6 * grain + 0.4 * rnd(x, y // 2, 115))


def vat(x, y):
    """Glowing liquid behind a brass frame, with bubbles."""
    if x in (0, 15) or y in (0, 15):
        return ramp(["#6b4a1f", "#a97a35"], rnd(x, y, 121))
    if rnd(x // 2, y // 2, 122) > 0.9:
        return rgb("#f0ffc0")
    return ramp(["#3f7d1e", "#7cc92f", "#b8f25a"], smooth(x, y, 123, 4))


def gilt(x, y):
    """A gold key pattern on dark stone."""
    line = y in (2, 13) or (4 <= y <= 11 and x % 8 in (1, 6) and not (y > 9 and x % 8 == 6)) or (y in (4, 11) and 1 <= x % 8 <= 6)
    if line:
        return ramp(["#a87a2c", "#e8c264"], rnd(x, y, 131))
    return ramp(["#231d2c", "#322a3e"], rnd(x, y, 132))


def athanor(x, y):
    """The machine: a gold case around a round window with a fire in it."""
    d = math.hypot(x - 7.5, y - 7.5)
    if d < 4.6:
        return ramp(["#ffffff", "#aef6ff", "#3fb0e8", "#2a4a9a"], d / 5 + 0.15 * rnd(x, y, 141))
    if d < 6 or x in (0, 15) or y in (0, 15):
        return ramp(["#8a5f1c", "#e8c264", "#fff0b0"], rnd(x, y, 142))
    return ramp(["#2a2233", "#453a52"], rnd(x, y, 143))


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
        "cursed": paint(seam(17, rock(18, ["#120b10", "#23151c", "#33202a"], 0.3), ["#5a1020", "#a81c30", "#e8404c"])),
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
        "rime_rock": paint(layered(11, ["#4b5a6e", "#64768c", "#8496a8"])),
        "rime_snow": paint(rock(12, ["#b9cbdc", "#d9e6f0", "#f6fbff"], 0.4)),
        "rime_ice": paint(seam(13, rock(14, ["#5fa3cf", "#86c4e6", "#b4e2f5"], 0.15, 2), ["#cdeefb", "#ffffff"])),
        "hold_rock": paint(rock(15, ["#2a2f36", "#3b424b", "#505963"], 0.4)),
        "hold_plate": paint(plate(16, ["#23282e", "#48525c", "#5a6671", "#87949f"], "#a8b5c0")),
        "hold_panel": paint(panel),
        "hold_lamp": paint(cage_lamp(["#2a2e34", "#566069"], ["#ffffff", "#ffe3b0", "#ff9d3c"], 17)),
        "wild_soil": paint(rock(18, ["#33281d", "#4a3a27", "#5d4b30", "#49562c"], 0.45)),
        "wild_moss": paint(rock(19, ["#24502f", "#3a7a3d", "#62a04a"], 0.55)),
        "wild_bloom": paint(bloom),
        "wild_trunk": paint(trunk),
        "works_rock": paint(rock(20, ["#2b2a22", "#3e3b2c", "#544e37"], 0.35)),
        "works_brass": paint(plate(21, ["#4a3216", "#8a6430", "#a97d3e", "#d9ad62"], "#f0cc86")),
        "works_vat": paint(vat),
        "hall_stone": paint(rock(22, ["#1b1723", "#2a2434", "#3a3247"], 0.3, 2)),
        "hall_brick": paint(bricks(23, ["#3a3148", "#4b405c", "#5f5273"], ["#17131f", "#221c2c"], 16, 8)),
        "hall_gilt": paint(gilt),
        "hall_lamp": paint(cage_lamp(["#7a5a22", "#d9ad50"], ["#fff6ff", "#d9b0ff", "#8a5fd0"], 24)),
        "kiln_rock": paint(seam(25, rock(26, ["#1a1312", "#2b201d", "#3d2e28"], 0.35), ["#3a1c14", "#5e2a18"])),
        "kiln_stone": paint(bricks(27, ["#4e4a45", "#69635b", "#857d72"], ["#262220", "#332e2a"], 16, 8)),
        "athanor": paint(athanor),
        "work_gold": paint(bricks(28, ["#d99a2b", "#f4c44e", "#ffe89a"], ["#a86c18", "#c98a24"], 16, 8)),
        "beam": paint(beam), "beam_end": paint(beam_end),
        "lamp": paint(lamp),
        "pedestal_side": paint(pedestal_side), "pedestal_top": paint(pedestal_top),
        "brick": paint(bricks(10, ["#3c4a5c", "#566a80", "#7088a0"], ["#1d2530", "#2a3441"])),
        "tile": paint(tile),
        "rest_lamp": paint(rest_lamp),
        "portal": portal_frames(),
        "loose_brick": paint(loose_brick),
        "gold_glyph": paint(glyphs(["#d99a2b", "#ffe07a"])), "green_glyph": paint(glyphs(["#6fbf4a", "#d2ffa0"])),
        "chain": hanging("""
            ......kk........
            .....k..k.......
            .....k..k.......
            ......kk........
            .......k........
            ......kk........""", {"k": "#8a94a6"}),
        "vine": hanging("""
            .......g........
            ......gG........
            ....GGg.........
            .......g.GG.....
            ........gG......
            .......g........
            .....Gg.........
            ....GG.g........""", {"g": "#3c6b35", "G": "#62a04a"}),
        "statue": paint(statue_stone), "statue_shade": paint(statue_shade), "statue_smooth": paint(statue_smooth),
        "statue_globe": paint(statue_globe),
        "silt": paint(rock(159, ["#3a3426", "#51492f", "#665b3b"], 0.4)),
        "crystal_stand": paint(metal), "worm_crystal": paint(crystal),
        "waking_stone": paint(waking_side), "waking_flame": paint(waking_flame),
    }


def hanging(art, ink):
    """A thin strip, repeated down the tile."""
    rows = [row.strip() for row in art.strip().split("\n")]
    img = Image.new("RGBA", (N, N))
    for y in range(N):
        for x, ch in enumerate(rows[y % len(rows)]):
            if ch != ".":
                img.putpixel((x, y), rgb(ink[ch]) + (255,))
    return img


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
ITEMS["quintessence"] = """
................
.......kk.......
......kwwk......
......kwck......
.....kwccBk.....
.kkkkkwccBkkkkk.
.kyyYkwccBkyyYk.
..kyykccbBkyYk..
...kykcwbBkYk...
....kkcbbBkk....
...kyykbBkyYk...
...kyYykkyYYk...
..kyYYkkkkyYYk..
..kYYk....kYYk..
...kk......kk...
................"""
INK = {"k": "#1b1e2b", "r": "#e0483f", "R": "#96283a", "w": "#ffffff", "y": "#ffe07a", "Y": "#c08a34",
       "c": "#8df0ea", "b": "#3fb0c8", "B": "#25668c"}


def drawn(art):
    img = Image.new("RGBA", (N, N))
    for y, row in enumerate(art.strip("\n").split("\n")):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), rgb(INK[ch]) + (255,))
    return img


def box(low, high, tex, **more):
    return {"from": low, "to": high, **more,
            "faces": {d: {"texture": tex} for d in ("up", "down", "north", "south", "east", "west")}}


def ball(middle, radius, tex):
    """As round as a stack of boxes gets, each layer a cross of three."""
    cuts = [(-1, -0.8, 0.55), (-0.8, -0.45, 0.85), (-0.45, 0.45, 1), (0.45, 0.8, 0.85), (0.8, 1, 0.55)]
    out = []
    for low, high, wide in cuts:
        for x, z in ((wide, wide * 0.45), (wide * 0.8, wide * 0.8), (wide * 0.45, wide)):
            out.append(([round(middle[0] - x * radius, 2), round(middle[1] + low * radius, 2), round(middle[2] - z * radius, 2)],
                        [round(middle[0] + x * radius, 2), round(middle[1] + high * radius, 2), round(middle[2] + z * radius, 2)], tex))
    return out


def statue(kind):
    """
    Two hooded figures of our own, three blocks high, looking north: one with a forked staff like the players', one who carries
    a globe. Boxes of (from, to, texture), in sixteenths of a block above the foot of the plinth.
    """
    stone, shade, smooth = "#stone", "#shade", "#smooth"
    low = 1 if kind == "globe" else 0  # Bowed over what they carry.
    boxes = [([0, 0, 0], [16, 3, 16], stone), ([1, 3, 1], [15, 4, 15], shade), ([0.5, 4, 0.5], [15.5, 6, 15.5], stone),
             # The robe, wider at its foot, with folds, and the cloak behind it.
             ([3, 6, 4], [13, 10, 15], stone), ([4, 10, 5], [12, 32, 14], stone), ([3.5, 10, 9], [12.5, 30, 15], stone),
             ([5, 6, 3.4], [6.2, 28, 5], stone), ([7.4, 6, 3], [8.6, 28, 5], stone), ([9.8, 6, 3.4], [11, 28, 5], stone),
             ([3, 28, 6], [13, 33, 14], stone), ([3.2, 20, 2.7], [12.8, 21.5, 15.3], smooth),
             # The hood: open in front, and nobody to be seen in it.
             ([4, 33 - low, 9 - low], [12, 44 - low, 14 - low], stone), ([4, 33 - low, 4.5 - low], [5.3, 44 - low, 9 - low], stone),
             ([10.7, 33 - low, 4.5 - low], [12, 44 - low, 9 - low], stone), ([5.3, 33 - low, 6.5 - low], [10.7, 43 - low, 9 - low], shade),
             ([4, 43 - low, 3.5 - low], [12, 45.5 - low, 13 - low], stone), ([5.3, 45.5 - low, 5 - low], [10.7, 47.5 - low, 12 - low], stone),
             ([4.6, 31.5 - low, 4.6 - low], [11.4, 34 - low, 9 - low], stone)]
    if kind == "staff":
        boxes += [([12.4, 6, 1.4], [13.8, 41, 2.8], smooth), ([11, 40, 1.2], [15.2, 41.5, 3], smooth),
                  ([10.6, 41, 1.4], [12, 47, 2.8], smooth), ([14.2, 41, 1.4], [15.6, 47, 2.8], smooth),
                  ([12.2, 42.5, 1.2], [14, 46, 3], stone),
                  # One arm to the staff, one across the chest.
                  ([11.5, 26, 5], [14.5, 32, 11], stone), ([11.6, 25, 1.8], [14.4, 28.5, 7], stone), ([11.8, 26, 0.6], [14.4, 28, 3.6], stone),
                  ([1.5, 25, 5], [4.5, 32, 11], stone), ([2, 23.5, 2.6], [4.8, 27, 7], stone), ([3.6, 24.5, 2.4], [9, 27, 4.4], stone)]
    else:
        boxes += [([1.5, 25, 4.5], [4.5, 32, 11], stone), ([11.5, 25, 4.5], [14.5, 32, 11], stone),
                  ([2.4, 22.5, 0.6], [5, 26, 7], stone), ([11, 22.5, 0.6], [13.6, 26, 7], stone),
                  ([4.4, 22.5, 0.4], [11.6, 24, 4.4], stone),
                  *ball([8, 28, 1], 4.4, "#globe")]
    return boxes


def cut(boxes, bottom):
    """What of the boxes is in the 16 above this height, with the picture running on over the cuts."""
    out = []
    for low, high, tex in boxes:
        y0, y1 = max(low[1], bottom), min(high[1], bottom + 16)
        if y0 >= y1:
            continue
        x0, z0, x1, z1 = low[0], low[2], high[0], high[2]
        y0, y1 = y0 - bottom, y1 - bottom
        uv = {"up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0], "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0],
              "south": [x0, 16 - y1, x1, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}
        for side, (u0, v0, u1, v1) in uv.items():  # What stands out in front of the block has to stay on its own picture.
            by_u, by_v = (max(0, -u0) - max(0, u1 - 16)), (max(0, -v0) - max(0, v1 - 16))
            uv[side] = [u0 + by_u, v0 + by_v, u1 + by_u, v1 + by_v]
        hidden = {"up"} if high[1] > bottom + 16 else set()
        hidden |= {"down"} if low[1] < bottom else set()
        out.append({"from": [x0, y0, z0], "to": [x1, y1, z1],
                    "faces": {side: {"uv": [round(v, 2) for v in uv[side]], "texture": tex} for side in uv if side not in hidden}})
    return out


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
        elif name == "waking_stone":
            model = {"parent": "minecraft:block/block",
                     "textures": {"stone": t + name, "flame": t + "waking_flame", "particle": t + name},
                     "elements": [box([1, 0, 1], [15, 3, 15], "#stone"), box([4, 3, 4], [12, 9, 12], "#stone"),
                                  box([2, 9, 2], [14, 11, 14], "#stone"),
                                  box([5, 11, 5], [11, 16, 11], "#flame", shade=False, light_emission=15)]}
        elif name in ("chain", "vine"):
            model = {"parent": "minecraft:block/cross", "textures": {"cross": t + name}}
        elif name in ("staff_statue", "globe_statue"):
            boxes = statue(name.split("_")[0])
            skins = {"stone": t + "statue", "shade": t + "statue_shade", "smooth": t + "statue_smooth",
                     "globe": t + "statue_globe", "particle": t + "statue"}
            for part in range(3):
                write_json(ASSETS / f"models/block/{name}_{part}.json",
                           {"parent": "minecraft:block/block", "textures": skins, "elements": cut(boxes, 16 * part)})
            # In the hand and in the menus all of it, at a third of the size.
            model = {"parent": "minecraft:block/block", "textures": skins, "elements": [
                box([round(5.33 + low[0] / 3, 2), round(low[1] / 3, 2), round(5.33 + low[2] / 3, 2)],
                    [round(5.33 + high[0] / 3, 2), round(high[1] / 3, 2), round(5.33 + high[2] / 3, 2)], tex)
                for low, high, tex in boxes]}
        elif name == "crystal_stand":
            model = {"parent": "minecraft:block/block", "textures": {"all": t + name, "particle": t + name},
                     "elements": [box([1, 0, 1], [15, 5, 15], "#all"), box([5, 5, 5], [11, 13, 11], "#all"),
                                  box([3, 13, 3], [13, 16, 13], "#all")]}
        elif name == "worm_crystal":
            model = {"parent": "minecraft:block/block", "textures": {"all": t + name, "particle": t + name},
                     "elements": [box([6, 0, 6], [10, 3, 10], "#all", shade=False, light_emission=15),
                                  box([4, 3, 4], [12, 12, 12], "#all", shade=False, light_emission=15),
                                  box([6, 12, 6], [10, 16, 10], "#all", shade=False, light_emission=15)]}
        else:
            model = {"parent": "minecraft:block/cube_all", "textures": {"all": t + name}}
        write_json(ASSETS / f"models/block/{name}.json", model)
        variants = {"": {"model": t + name}}
        if name in ("staff_statue", "globe_statue"):  # The models look north.
            variants = {f"facing={side},part={part}": {"model": f"{t}{name}_{part}", **({"y": y} if y else {})}
                        for side, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)) for part in range(3)}
        write_json(ASSETS / f"blockstates/{name}.json", {"variants": variants})
        write_json(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": t + name}})
    (ASSETS / "textures/item").mkdir(parents=True, exist_ok=True)
    for name, art in ITEMS.items():
        images[name] = drawn(art)
        images[name].save(ASSETS / f"textures/item/{name}.png")
        write_json(ASSETS / f"models/item/{name}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcana_world:item/{name}"}})
        write_json(ASSETS / f"items/{name}.json",
                   {"model": {"type": "minecraft:model", "model": f"arcana_world:item/{name}"}})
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
    "death.attack.arcana_world.cursed_rock": "%1$s was eaten by cursed rock",
    "death.attack.arcana_world.cursed_rock.player": "%1$s was eaten by cursed rock",
    "item.arcana_world.life_heart": "Heart of the Room",
    "item.arcana_world.spell_font": "Spell Font",
    "item.arcana_world.quintessence": "The Quintessence",
    "entity.arcana_world.pickup": "Find",
    "biome.arcana_world.descent": "The Descent",
}

if __name__ == "__main__":
    main()
