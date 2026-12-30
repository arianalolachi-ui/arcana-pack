#!/usr/bin/env python3
"""Generates placeholder textures, block models and names for the materials mod.

Run from anywhere:  python tools/generate_material_assets.py        (needs Pillow)
Writes into materials/src/main/resources/assets/arcana_materials/. Every texture is drawn here from scratch.

Design notes
- The game picks how to draw a block from its texture's alpha. Smoke, steam and flame are fully clear or fully solid
  per pixel ("cutout"), which is much cheaper for clients than blending; only water and oil are really see-through.
- Nothing is animated: an animated texture is uploaded again every frame it changes, and the blocks move anyway.
"""
import json
import os
import random

from PIL import Image

MOD = "arcana_materials"
ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
ASSETS = os.path.join(ROOT, "materials", "src", "main", "resources", "assets", MOD)

# id: (name, base colour, how much single pixels vary, alpha, share of pixels that are clear)
MATERIALS = {
    "loose_sand": ("Loose Sand", (214, 180, 112), 16, 255, 0.0),
    "flowing_water": ("Flowing Water", (52, 116, 208), 8, 168, 0.0),
    "oil": ("Oil", (46, 36, 30), 7, 224, 0.0),
    "molten_rock": ("Molten Rock", (238, 98, 24), 22, 255, 0.0),
    "smoke": ("Smoke", (74, 74, 80), 12, 255, 0.55),
    "steam": ("Steam", (224, 232, 240), 8, 255, 0.65),
    "flame": ("Flame", (255, 158, 36), 30, 255, 0.35),
    "blood": ("Blood", (138, 12, 18), 10, 236, 0.0),
    "blight_sludge": ("Blight Sludge", (58, 128, 34), 18, 255, 0.0),
    "acid": ("Acid", (186, 232, 58), 14, 176, 0.0),
    "black_powder": ("Black Powder", (56, 54, 60), 14, 255, 0.0),
    "ooze": ("Ooze", (142, 98, 172), 12, 222, 0.0),
    "blight_gas": ("Blight Gas", (104, 176, 56), 14, 255, 0.60),
    "acid_fumes": ("Acid Fumes", (206, 224, 134), 10, 255, 0.70),
    "blighted_rock": ("Blighted Rock", (70, 80, 64), 14, 255, 0.0),
    "loose_earth": ("Loose Earth", (118, 86, 58), 18, 255, 0.0),
    "rubble": ("Rubble", (112, 110, 108), 24, 255, 0.0),
    "spirits": ("Spirits", (214, 158, 70), 7, 140, 0.0),
    "venom": ("Venom", (196, 62, 150), 14, 222, 0.0),
    "loose_coal": ("Loose Coal", (34, 33, 36), 16, 255, 0.0),
    "loose_snow": ("Loose Snow", (236, 242, 248), 7, 255, 0.0),
}

# Shown as high as their cell is full.
LIQUIDS = {"flowing_water", "oil", "molten_rock", "blood", "blight_sludge", "acid", "ooze",
           "spirits", "venom"}

# What dying of each damage type says.
DEATHS = {
    "black_powder": "%1$s stood too close to black powder",
    "acid": "%1$s was eaten away by acid",
    "molten_rock": "%1$s sank into molten rock",
    "blight": "%1$s withered from blight",
    "venom": "%1$s had too much venom on their skin",
}

# Stains: name in the readout, drop colour.
STAINS = {
    "soaked": ("Soaked", (72, 140, 232)),
    "oily": ("Oily", (92, 74, 60)),
    "bloodied": ("Bloodied", (186, 24, 30)),
    "oozy": ("Oozy", (168, 118, 200)),
    "blighted": ("Blighted", (108, 200, 58)),
    "tipsy": ("Tipsy", (226, 172, 84)),
    "envenomed": ("Envenomed", (212, 76, 164)),
}
DROP = ("....#....", "....#....", "...###...", "...###...", "..#####..", ".#######.", ".#######.", ".#######.", "..#####..")


def stain_icon(base):
    """A drop with a dark rim and a glint."""
    img = Image.new("RGBA", (9, 9))
    for y, row in enumerate(DROP):
        for x, c in enumerate(row):
            if c != "#":
                continue
            rim = any(not (0 <= x + dx < 9 and 0 <= y + dy < 9) or DROP[y + dy][x + dx] != "#"
                      for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            shade = 0.55 if rim else 1.0
            glint = 80 if (x, y) in ((3, 5), (3, 6)) else 0
            img.putpixel((x, y), tuple(clamp(v * shade + glint) for v in base) + (255,))
    return img


def clamp(v):
    return max(0, min(255, int(round(v))))


def soft_noise(rnd, cells):
    """16x16 values in -1..1 that wrap around, smooth over 16 / cells pixels."""
    grid = [[rnd.uniform(-1, 1) for _ in range(cells)] for _ in range(cells)]
    out = []
    for y in range(16):
        row = []
        for x in range(16):
            gx, gy = x * cells / 16, y * cells / 16
            x0, y0 = int(gx), int(gy)
            fx, fy = gx - x0, gy - y0
            fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
            x1, y1 = (x0 + 1) % cells, (y0 + 1) % cells
            top = grid[y0][x0] * (1 - fx) + grid[y0][x1] * fx
            low = grid[y1][x0] * (1 - fx) + grid[y1][x1] * fx
            row.append(top * (1 - fy) + low * fy)
        out.append(row)
    return out


def texture(name, base, grain, alpha, clear):
    rnd = random.Random(name)
    broad = soft_noise(rnd, 4)
    fine = soft_noise(rnd, 8)
    img = Image.new("RGBA", (16, 16))
    # Clear the pixels where the noise is lowest, so gases look like puffs instead of static.
    order = sorted(fine[y][x] + 0.35 * rnd.uniform(-1, 1) for y in range(16) for x in range(16))
    cut = order[int(clear * 256)] if clear else -9
    rnd = random.Random(name + " grain")
    for y in range(16):
        for x in range(16):
            shade = broad[y][x] * grain + rnd.uniform(-1, 1) * grain * 0.6
            r, g, b = (c + shade for c in base)
            if name == "molten_rock":  # dark crust with bright cracks
                heat = 1 - min(1.0, abs(fine[y][x]) * 2.6)
                r, g, b = 96 + 159 * heat, 30 + 150 * heat * heat, 18 + 40 * heat * heat
            elif name == "flame":  # yellow core, red edges
                heat = (broad[y][x] + 1) / 2
                r, g, b = 255, 70 + 170 * heat, 20 + 90 * heat * heat
            elif name == "blight_sludge":  # dark bubbles with a bright rim
                rim = max(0.0, 1 - abs(fine[y][x] - 0.35) * 6)
                r, g, b = r + 90 * rim, g + 100 * rim, b + 30 * rim
            elif name == "black_powder" and rnd.random() < 0.12:  # pale grains
                r, g, b = r + 46, g + 44, b + 40
            elif name == "blighted_rock" and fine[y][x] > 0.38:  # veins of sludge
                r, g, b = 86 + shade, 156 + shade, 52 + shade
            a = 0 if clear and fine[y][x] < cut else alpha
            img.putpixel((x, y), (clamp(r), clamp(g), clamp(b), a))
    return img


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


def main():
    textures = os.path.join(ASSETS, "textures", "block")
    os.makedirs(textures, exist_ok=True)
    lang = {}
    for name, (title, base, grain, alpha, clear) in MATERIALS.items():
        texture(name, base, grain, alpha, clear).save(os.path.join(textures, name + ".png"))
        model = f"{MOD}:block/{name}"
        write_json(os.path.join(ASSETS, "models", "block", name + ".json"),
                   {"parent": "minecraft:block/cube_all", "textures": {"all": model}})
        variants = {"": {"model": model}}
        if name in LIQUIDS:  # one model for each eighth of a block
            variants = {}
            for fill in range(1, 9):
                part = model if fill == 8 else f"{model}_{fill}"
                variants[f"fill={fill}"] = {"model": part}
                if fill < 8:
                    write_json(os.path.join(ASSETS, "models", "block", f"{name}_{fill}.json"),
                               {"parent": f"{MOD}:block/fill_{fill}", "textures": {"all": model}})
        write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": variants})
        write_json(os.path.join(ASSETS, "items", name + ".json"),
                   {"model": {"type": "minecraft:model", "model": model}})
        lang[f"block.{MOD}.{name}"] = title
    for fill in range(1, 8):
        faces = {side: {"texture": "#all", "cullface": side} for side in ("down", "north", "south", "west", "east")}
        faces["up"] = {"texture": "#all"}
        write_json(os.path.join(ASSETS, "models", "block", f"fill_{fill}.json"),
                   {"parent": "minecraft:block/block", "textures": {"particle": "#all"},
                    "elements": [{"from": [0, 0, 0], "to": [16, fill * 2, 16], "faces": faces}]})
    sprites = os.path.join(ASSETS, "textures", "gui", "sprites", "stain")
    os.makedirs(sprites, exist_ok=True)
    for name, (title, base) in STAINS.items():
        stain_icon(base).save(os.path.join(sprites, name + ".png"))
        lang[f"stain.{MOD}.{name}"] = title + " %s%%"
    lang[f"attribute.name.{MOD}.stain_drying"] = "Stain Drying"
    for name, text in DEATHS.items():
        lang[f"death.attack.{MOD}.{name}"] = text
        lang[f"death.attack.{MOD}.{name}.player"] = text
    write_json(os.path.join(ASSETS, "lang", "en_us.json"), lang)
    print(f"{len(MATERIALS)} materials written to {os.path.relpath(ASSETS, ROOT)}")


if __name__ == "__main__":
    main()
