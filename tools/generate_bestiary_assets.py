#!/usr/bin/env python3
"""Generates the bestiary's textures: enemy shots, enemies, gold and its item definitions. All drawn here, by code.

Run from anywhere:  python tools/generate_bestiary_assets.py        (needs Pillow)
Writes into bestiary/src/main/resources/assets/arcana_bestiary/. The same input always gives the same pictures.
"""
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.normpath(os.path.join(HERE, "..", "bestiary", "src", "main", "resources", "assets", "arcana_bestiary"))


def save(img, *path):
    out = os.path.join(ASSETS, "textures", *path) + ".png"
    os.makedirs(os.path.dirname(out), exist_ok=True)
    img.save(out)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))


# ---------------------------------------------------------------------------------------------------------------- shots
def bomb():
    """A round iron bomb with a rope band and a lit fuse."""
    img = Image.new("RGBA", (16, 16))
    cx, cy, r = 7.0, 9.0, 5.6
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - cx - 0.5, y + 0.5 - cy - 0.5)
            if d > r:
                continue
            light = (-(x - cx) - (y - cy)) / (2 * r)
            c = mix((38, 36, 46), (104, 102, 122), light + 0.35)
            if abs((x - cx) - (y - cy)) < 1.5:
                c = mix((112, 74, 40), (178, 128, 74), light + 0.4)
            if d > r - 1:
                c = mix(c, (14, 12, 18), 0.6)
            img.putpixel((x, y), c + (255,))
    for x, y, c in ((10, 4, (150, 120, 80)), (11, 3, (150, 120, 80)), (12, 2, (255, 214, 96)), (13, 1, (255, 140, 40)),
                    (12, 1, (255, 240, 180)), (13, 2, (255, 170, 60))):
        img.putpixel((x, y), c + (255,))
    return img


def pellet():
    """A hot little ball: white in the middle, orange at the rim."""
    img = Image.new("RGBA", (8, 8))
    for y in range(8):
        for x in range(8):
            d = math.hypot(x - 3.5, y - 3.5) / 3.8
            if d <= 1.0:
                c = mix((255, 252, 230), (255, 150, 40), d * 1.2)
                img.putpixel((x, y), c + (255 if d < 0.8 else 150,))
    return img


def fireball(frame, frames=4):
    """A ball of fire whose edge flickers from frame to frame."""
    rnd = random.Random(70 + frame)
    bumps = [rnd.uniform(0.72, 1.0) for _ in range(9)]
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            a = (math.atan2(dy, dx) / (2 * math.pi) + frame / frames) % 1.0 * 9
            i = int(a) % 9
            edge = bumps[i] + (bumps[(i + 1) % 9] - bumps[i]) * (a - int(a))
            d = math.hypot(dx, dy) / (7.6 * edge)
            if d > 1.0:
                continue
            c = mix((255, 250, 200), (255, 176, 40), d * 1.7) if d < 0.6 else mix((255, 150, 30), (196, 40, 16), (d - 0.6) * 2.5)
            img.putpixel((x, y), c + (255 if d < 0.85 else 170,))
    return img


def shots():
    save(bomb(), "particle", "shot_bomb")
    save(pellet(), "particle", "shot_pellet")
    for i in range(4):
        save(fireball(i), "particle", f"shot_fireball_{i}")


if __name__ == "__main__":
    shots()
