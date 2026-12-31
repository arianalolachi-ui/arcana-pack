#!/usr/bin/env python3
"""Generates the bestiary's textures: enemy shots, enemies, gold and its item definitions. All drawn here, by code.

Run from anywhere:  python tools/generate_bestiary_assets.py        (needs Pillow)
Writes into bestiary/src/main/resources/assets/arcana_bestiary/. The same input always gives the same pictures.
"""
import json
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


def write_json(data, *path):
    out = os.path.join(ASSETS, *path) + ".json"
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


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


def blob(dark, light, seed):
    """A drop of something nasty with bubbles in it."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5) / (6.2 + 0.7 * math.sin(math.atan2(y - 7.5, x - 7.5) * 3))
            if d <= 1.0:
                c = mix(light, dark, d * 0.8 + (x + y - 15) * 0.03)
                img.putpixel((x, y), c + (255 if d < 0.8 else 190,))
    for _ in range(5):
        img.putpixel((rnd.randint(4, 10), rnd.randint(4, 10)), mix(light, (255, 255, 255), 0.6) + (255,))
    return img


def glitterbomb():
    """A violet ball full of sparkles."""
    rnd = random.Random(8)
    img = Image.new("RGBA", (12, 12))
    for y in range(12):
        for x in range(12):
            d = math.hypot(x - 5.5, y - 5.5) / 5.4
            if d <= 1.0:
                c = mix((150, 84, 206), (58, 30, 92), d * 0.8 + (x + y - 11) * 0.04)
                if rnd.random() < 0.2:
                    c = (246, 206, 255)
                img.putpixel((x, y), c + (255,))
    return img


def wings():
    """A small dark bat with its wings out."""
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(("...#........#...", "..##..#..#..##..", ".####.####.####.", "######o##o######", "################",
                             "##.##########.##", "#...#.####.#...#", ".......##.......")):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y + 4), ((255, 208, 84) if ch == "o" else mix((70, 52, 92), (120, 70, 124), y / 9.0)) + (255,))
    return img


def shard():
    """A splinter of ice."""
    img = Image.new("RGBA", (12, 12))
    for y in range(12):
        for x in range(12):
            across, along = abs(x - y), (x + y) / 22.0
            if across <= 2.6 * math.sin(math.pi * min(1.0, along * 1.05)) and 0.04 < along < 0.97:
                img.putpixel((x, 11 - y), mix((236, 252, 255), (96, 176, 232), across / 2.6 + (x > y) * 0.3) + (255,))
    return img


def grenade():
    """An olive grenade with a red band and a pin."""
    img = Image.new("RGBA", (12, 12))
    for y in range(12):
        for x in range(12):
            d = math.hypot((x - 5.5) * 1.15, y - 6.5) / 4.9
            if d <= 1.0:
                c = (204, 62, 44) if y == 6 else mix((132, 144, 84), (44, 52, 32), d * 0.7 + (x + y - 12) * 0.05)
                img.putpixel((x, y), c + (255,))
    for x, y in ((5, 1), (6, 1), (7, 0), (8, 1), (8, 2)):
        img.putpixel((x, y), (206, 200, 176, 255))
    return img


def orb():
    """A ball of lightning: a white core with crooked arms."""
    rnd = random.Random(41)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5) / 5.2
            if d <= 1.0:
                img.putpixel((x, y), mix((255, 255, 255), (74, 116, 244), d * 1.1) + (255 if d < 0.7 else 170,))
    for i in range(7):
        a, r = i * math.pi * 2 / 7, 3.0
        while r < 8:
            a += rnd.uniform(-0.35, 0.35)
            x, y = int(round(7.5 + math.cos(a) * r)), int(round(7.5 + math.sin(a) * r))
            if 0 <= x < 16 and 0 <= y < 16:
                img.putpixel((x, y), (206, 226, 255, 255))
            r += 0.8
    return img


def boulder():
    """A cracked grey rock."""
    rnd = random.Random(52)
    img = Image.new("RGBA", (16, 16))
    edge = [rnd.uniform(5.6, 7.6) for _ in range(8)]
    for y in range(16):
        for x in range(16):
            a = (math.atan2(y - 7.5, x - 7.5) / (2 * math.pi)) % 1.0 * 8
            r = edge[int(a) % 8] + (edge[(int(a) + 1) % 8] - edge[int(a) % 8]) * (a - int(a))
            d = math.hypot(x - 7.5, y - 7.5) / r
            if d <= 1.0:
                c = mix((160, 164, 168), (62, 64, 72), 0.35 + (x + y - 15) * 0.04 + rnd.uniform(-0.12, 0.12))
                if d > 0.86 or abs((x - 5) - (y - 6) * 0.5) < 0.6 and y > 5:
                    c = mix(c, (30, 30, 36), 0.55)
                img.putpixel((x, y), c + (255,))
    return img


def seed():
    """A pink drop of light."""
    img = Image.new("RGBA", (8, 8))
    for y in range(8):
        for x in range(8):
            d = math.hypot(x - 3.5, y - 3.5) / 3.8
            if d <= 1.0:
                img.putpixel((x, y), mix((255, 236, 250), (232, 70, 170), d * 1.2) + (255 if d < 0.8 else 150,))
    return img


def ball(core, edge, size=12, seed_=61):
    """A round light with a rough rim."""
    rnd = random.Random(seed_)
    img = Image.new("RGBA", (size, size))
    mid = (size - 1) / 2
    for y in range(size):
        for x in range(size):
            d = math.hypot(x - mid, y - mid) / (mid + 0.4) + rnd.uniform(-0.1, 0.06)
            if d <= 1.0:
                img.putpixel((x, y), mix(core, edge, max(0.0, d) ** 1.4) + (255 if d < 0.8 else 170,))
    return img


def bottle(glass, fill, rag):
    """A bottle, corked or with a burning rag in its neck."""
    img = Image.new("RGBA", (12, 12))
    rows = ("....rr......", "...rRr......", "....gg......", "....gg......", "...gffg.....", "..gffffg....",
            "..gfwffg....", "..gfwffg....", "..gffffg....", "..gffffg....", "...gggg.....", "............")
    colours = {"r": rag, "R": mix(rag, (255, 255, 255), 0.5), "g": glass, "f": fill, "w": mix(fill, (255, 255, 255), 0.6)}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x + 1, y), mix(colours[ch], (0, 0, 0), 0.03 * max(0, y - 5)) + (255,))
    return img


def ring_orb():
    """The Deepwright's orb: a bright rim around the dark, like an eye that is looking at you."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d <= 7.6:
                colour = ((255, 244, 255) if d < 1.6 else (44, 14, 84) if d < 4.0 else (206, 150, 255) if d < 5.8 else (112, 60, 220))
                img.putpixel((x, y), colour + (255 if d < 6.6 else 150,))
    return img


def warning():
    """What is about to go off: broken rings, one inside the other."""
    img = Image.new("RGBA", (24, 24))
    for y in range(24):
        for x in range(24):
            dx, dy = x - 11.5, y - 11.5
            d, a = math.hypot(dx, dy), math.atan2(dy, dx)
            if d < 3:
                img.putpixel((x, y), (255, 236, 200, 255))
            elif 5 <= d < 7 and math.sin(a * 3) > -0.4:
                img.putpixel((x, y), (255, 120, 70, 230))
            elif 9 <= d < 11.6 and math.sin(a * 5 + 1) > -0.2:
                img.putpixel((x, y), (255, 64, 50, 220))
    return img


def shots():
    save(ring_orb(), "particle", "shot_orb")
    save(ball((255, 244, 255), (255, 110, 214), 8, 69), "particle", "shot_bead")
    save(ball((255, 236, 250), (226, 60, 190), 14, 70), "particle", "shot_grudge")
    save(ball((255, 226, 236), (255, 50, 130), 8, 71), "particle", "shot_wroth_bead")
    save(ball((255, 210, 230), (190, 20, 100), 16, 72), "particle", "shot_wrath")
    save(warning(), "particle", "shot_slam")
    save(ball((255, 255, 255), (96, 200, 255), 8, 67), "particle", "shot_weld")
    save(ball((255, 255, 236), (120, 240, 210), 10, 68), "particle", "shot_seeker")
    save(ball((255, 214, 204), (214, 24, 48), 10, 66), "particle", "shot_curse")
    save(bottle((70, 96, 60), (206, 120, 40), (255, 150, 40)), "particle", "shot_cocktail")
    save(bottle((196, 214, 224), (150, 92, 206), (150, 108, 66)), "particle", "shot_flask")
    save(ball((150, 156, 164), (52, 46, 50), 9, 62), "particle", "shot_shell")
    save(ball((240, 255, 244), (84, 226, 140), 8, 63), "particle", "shot_heal")
    save(ball((255, 240, 170), (255, 96, 20), 10, 64), "particle", "shot_flame")
    save(ball((250, 254, 255), (96, 176, 240), 12, 65), "particle", "shot_frost_ball")
    save(boulder(), "particle", "shot_boulder")
    save(seed(), "particle", "shot_seed")
    save(shard(), "particle", "shot_ice_shard")
    save(grenade(), "particle", "shot_grenade")
    save(orb(), "particle", "shot_storm_orb")
    save(pellet(), "particle", "shot_rifle_round")
    save(pellet(), "particle", "shot_slug")
    save(blob((24, 92, 48), (112, 226, 122), 5), "particle", "shot_sludge")
    save(blob((104, 128, 12), (222, 250, 96), 6), "particle", "shot_acid")
    save(fireball(1).resize((8, 8), Image.NEAREST), "particle", "shot_ember")
    save(bomb(), "particle", "shot_bomb")
    save(fireball(2).resize((12, 12), Image.NEAREST), "particle", "shot_flare")
    save(glitterbomb(), "particle", "shot_glitterbomb")
    save(wings(), "particle", "shot_brood")
    save(pellet(), "particle", "shot_pellet")
    for i in range(4):
        save(fireball(i), "particle", f"shot_fireball_{i}")


# -------------------------------------------------------------------------------------------------------------- enemies
class Skin:
    """A 64-wide entity texture and its glowing twin, painted box by box the way Minecraft unfolds boxes.

    Faces are named as you look at the creature from the front: "front", "back", "left" and "right" (its own left and
    right), "top" and "bottom".
    """

    LIGHT = {"top": 1.12, "front": 1.0, "left": 0.88, "right": 0.88, "back": 0.82, "bottom": 0.6}

    def __init__(self, name, height, seed, width=64):
        self.name = name
        self.img = Image.new("RGBA", (width, height))
        self.glow = Image.new("RGBA", (width, height))
        self.rnd = random.Random(seed)

    @staticmethod
    def faces(u, v, w, h, d):
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
                "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}

    def box(self, uvwhd, color, noise=10, fade=0.0, faces=None):
        """Fills a box. noise: how rough. fade: how much darker the bottom rows get."""
        for name, (fx, fy, fw, fh) in self.faces(*uvwhd).items():
            if faces and name not in faces:
                continue
            for y in range(fh):
                for x in range(fw):
                    k = self.LIGHT[name] * (1.0 - (fade * y / max(1, fh - 1) if name not in ("top", "bottom") else 0.0))
                    n = self.rnd.uniform(-noise, noise)
                    self.img.putpixel((fx + x, fy + y), tuple(max(0, min(255, int(c * k + n))) for c in color) + (255,))

    def dot(self, uvwhd, face, x, y, color, glow=False, w=1, h=1):
        fx, fy, fw, fh = self.faces(*uvwhd)[face]
        for j in range(h):
            for i in range(w):
                if 0 <= x + i < fw and 0 <= y + j < fh:
                    px = (fx + x + i, fy + y + j)
                    if color is None:
                        self.img.putpixel(px, (0, 0, 0, 0))
                        continue
                    self.img.putpixel(px, color + (255,))
                    if glow:
                        self.glow.putpixel(px, color + (255,))

    def rows(self, uvwhd, y0, y1, color, noise=8, chance=1.0, glow=False):
        """Paints rows y0..y1 (without y1) of the four sides."""
        for name in ("right", "front", "left", "back"):
            fw = self.faces(*uvwhd)[name][2]
            for y in range(y0, y1):
                for x in range(fw):
                    if self.rnd.random() < chance:
                        k = self.LIGHT[name] if not glow else 1.0
                        n = self.rnd.uniform(-noise, noise)
                        self.dot(uvwhd, name, x, y, tuple(max(0, min(255, int(c * k + n))) for c in color), glow)

    def tear(self, uvwhd, depth, seed):
        """Cuts a ragged hem into the bottom rows."""
        rnd = random.Random(seed)
        h = uvwhd[3]
        for name in ("right", "front", "left", "back"):
            fw = self.faces(*uvwhd)[name][2]
            for x in range(fw):
                n = rnd.randint(0, depth)
                self.dot(uvwhd, name, x, h - n, None, h=n)
        fx, fy, fw, fh = self.faces(*uvwhd)["bottom"]
        self.img.paste((0, 0, 0, 0), (fx, fy, fx + fw, fy + fh))

    def save(self):
        save(self.img, "entity", self.name)
        save(self.glow, "entity", self.name + "_glow")


HEAD, HAT, BODY, ARM, LEG = (0, 0, 8, 8, 8), (32, 0, 8, 8, 8), (16, 16, 8, 12, 4), (40, 16, 4, 12, 4), (0, 16, 4, 12, 4)


def shambler():
    """A corpse in rags: grey-green skin, a torn shirt, ribs showing, pale eyes."""
    s = Skin("shambler", 64, 11)
    skin, dark, shirt = (126, 134, 104), (74, 78, 62), (98, 72, 58)
    s.box(HEAD, skin, 9, 0.12)
    s.box(BODY, shirt, 9, 0.2)
    s.box(ARM, skin, 9, 0.18)
    s.box(LEG, (66, 60, 72), 8, 0.3)
    # Patchy hair, a slack jaw.
    s.rows(HEAD, 0, 2, (58, 52, 44), 8, 0.75)
    s.box(HEAD, (62, 56, 46), 9, faces=("top",))
    s.dot(HEAD, "front", 1, 3, (44, 42, 38), w=2, h=2)
    s.dot(HEAD, "front", 5, 3, (44, 42, 38), w=2, h=2)
    s.dot(HEAD, "front", 2, 4, (226, 236, 150), True)
    s.dot(HEAD, "front", 5, 4, (226, 236, 150), True)
    s.dot(HEAD, "front", 2, 6, (52, 24, 26), w=4, h=2)
    s.dot(HEAD, "front", 3, 6, (206, 198, 164))
    s.dot(HEAD, "front", 5, 7, (206, 198, 164))
    # The shirt is open over the ribs.
    for y in range(2, 9):
        s.dot(BODY, "front", 3 + y % 2, y, (150, 142, 118) if y % 2 else (70, 34, 34), w=3)
    s.rows(BODY, 10, 12, (58, 44, 36), 6)
    s.rows(ARM, 0, 3, shirt, 9)
    s.rows(ARM, 3, 4, shirt, 9, 0.5)
    s.rows(ARM, 10, 12, dark, 6)
    for y, x in ((5, 1), (6, 2), (8, 1)):
        s.dot(ARM, "front", x, y, (112, 40, 40))
    s.rows(LEG, 9, 12, skin, 8)
    s.rows(LEG, 8, 9, skin, 8, 0.5)
    rags = (0, 32, 9, 6, 5)
    s.box(rags, (88, 64, 52), 9, 0.25)
    s.tear(rags, 4, 5)
    s.save()


def skitterling():
    """A small spider thing: near-black shell with violet plates and a cluster of eyes."""
    s = Skin("skitterling", 32, 22)
    head, thorax, belly, leg = (32, 4, 8, 8, 8), (0, 0, 6, 6, 6), (0, 12, 10, 8, 12), (18, 0, 16, 2, 2)
    shell, plate = (52, 42, 62), (124, 74, 150)
    s.box(leg, (70, 54, 78), 8)
    for x in (0, 1, 7, 8, 15):
        for face in ("top", "front", "back", "bottom"):
            s.dot(leg, face, x, 0, (134, 88, 156), h=2)
    s.box(thorax, shell, 8)
    s.box(belly, shell, 9, 0.25)
    s.box(head, shell, 8, 0.2)
    for y in range(12):
        w = 2 + (y // 2) % 3 * 2
        s.dot(belly, "top", 5 - w // 2, y, tuple(c + (12 if y % 2 else -10) for c in plate), w=w)
    for y in (2, 5):
        s.dot(belly, "back", 2, y, plate, w=6)
    eye = (255, 92, 150)
    for x, y in ((1, 3), (6, 3), (3, 2), (4, 2), (2, 5), (5, 5)):
        s.dot(head, "front", x, y, eye, True)
    s.dot(head, "front", 2, 7, (214, 202, 190))
    s.dot(head, "front", 5, 7, (214, 202, 190))
    s.save()


def sapper():
    """A stubby raider under a brass helmet with a lamp, a pack of bombs on its back."""
    s = Skin("sapper", 64, 33)
    skin, coat, leather, brass = (150, 116, 92), (134, 58, 44), (92, 64, 42), (190, 146, 66)
    s.box(HEAD, skin, 8, 0.15)
    s.box(BODY, coat, 8, 0.2)
    s.box(ARM, coat, 8, 0.15)
    s.box(LEG, (70, 62, 58), 7, 0.2)
    # A black beard, small bright eyes, a soot smear.
    s.rows(HEAD, 6, 8, (44, 36, 34), 7)
    s.dot(HEAD, "front", 1, 5, (44, 36, 34), w=1, h=3)
    s.dot(HEAD, "front", 6, 5, (44, 36, 34), w=1, h=3)
    s.dot(HEAD, "front", 3, 5, (182, 128, 100), w=2)
    s.dot(HEAD, "front", 1, 4, (54, 42, 38), w=2)
    s.dot(HEAD, "front", 5, 4, (54, 42, 38), w=2)
    s.dot(HEAD, "front", 2, 4, (255, 226, 140), True)
    s.dot(HEAD, "front", 5, 4, (255, 226, 140), True)
    # Belt, bandolier, gloves, boots.
    s.rows(BODY, 9, 11, leather, 6)
    s.dot(BODY, "front", 3, 9, brass, w=2, h=2)
    for i in range(9):
        s.dot(BODY, "front", i * 8 // 9, i, leather, w=2)
    s.rows(ARM, 8, 12, leather, 7)
    s.rows(LEG, 8, 12, (50, 38, 32), 6)
    helmet, brim, pack, bomb_box = (0, 32, 9, 4, 9), (0, 45, 10, 1, 11), (40, 32, 7, 8, 4), (44, 48, 5, 5, 5)
    s.box(helmet, brass, 8, 0.25)
    s.box(brim, (150, 110, 48), 7)
    s.dot(helmet, "front", 3, 0, (110, 80, 40), w=3, h=4)
    s.dot(helmet, "front", 3, 1, (255, 240, 176), True, w=3, h=2)
    s.box(pack, leather, 8, 0.25)
    s.dot(pack, "back", 1, 1, (54, 50, 60), w=2, h=2)
    s.dot(pack, "back", 4, 1, (54, 50, 60), w=2, h=2)
    s.dot(pack, "back", 0, 4, (140, 100, 60), w=7)
    s.dot(pack, "back", 3, 4, brass, h=2)
    s.box(bomb_box, (62, 60, 72), 7, 0.3)
    s.rows(bomb_box, 2, 3, (156, 110, 64), 6)
    s.dot(bomb_box, "bottom", 2, 2, (255, 176, 60), True)
    s.save()


def scattergunner():
    """A lean raider in a long teal coat, wide black hat, scarf over the mouth, and a short thick gun."""
    s = Skin("scattergunner", 64, 44)
    skin, coat, trim, black = (142, 122, 108), (44, 86, 92), (178, 150, 92), (40, 36, 44)
    s.box(HEAD, skin, 7, 0.1)
    s.box(BODY, coat, 7, 0.2)
    s.box(ARM, coat, 7, 0.2)
    s.box(LEG, coat, 7, 0.35)
    s.rows(HEAD, 0, 3, black, 5)
    s.box(HEAD, black, 5, faces=("top",))
    s.rows(HEAD, 5, 8, (138, 44, 48), 9)
    s.dot(HEAD, "front", 1, 4, (30, 26, 30), w=2)
    s.dot(HEAD, "front", 5, 4, (30, 26, 30), w=2)
    s.dot(HEAD, "front", 2, 4, (255, 138, 52), True)
    s.dot(HEAD, "front", 5, 4, (255, 138, 52), True)
    # The coat: lapels, buttons, a belt of shells, a split below it.
    for y in range(12):
        s.dot(BODY, "front", 3, y, (30, 58, 64), w=2)
    for y in (2, 5):
        s.dot(BODY, "front", 2, y, trim)
        s.dot(BODY, "front", 5, y, trim)
    s.rows(BODY, 8, 10, (74, 52, 38), 5)
    for x in range(0, 8, 2):
        s.dot(BODY, "front", x, 8, (206, 72, 48))
        s.dot(BODY, "front", x, 9, trim)
        s.dot(BODY, "back", x, 8, (206, 72, 48))
    s.rows(ARM, 8, 9, trim, 6)
    s.rows(ARM, 9, 12, black, 5)
    s.rows(LEG, 7, 8, (30, 58, 64), 5)
    s.rows(LEG, 8, 12, black, 5)
    brim, crown, barrel, stock = (0, 32, 13, 1, 13), (0, 46, 9, 4, 9), (54, 32, 2, 14, 3), (38, 48, 3, 7, 4)
    s.box(brim, black, 5)
    s.box(crown, black, 5)
    s.rows(crown, 2, 4, (138, 44, 48), 6)
    s.box(barrel, (92, 94, 106), 8)
    for y in (3, 12):
        s.rows(barrel, y, y + 1, (52, 52, 62), 4)
    s.box(barrel, (24, 22, 28), 2, faces=("bottom",))
    s.box(stock, (112, 74, 44), 9)
    s.save()


def cinder_adept():
    """A tall caster in a charred robe. Its hem still burns, and so do its eyes."""
    s = Skin("cinder_adept", 64, 55)
    robe, char, ember, flame = (58, 44, 50), (30, 24, 28), (255, 104, 26), (255, 196, 84)
    s.box(HEAD, char, 5, 0.1)
    s.box(BODY, robe, 7, 0.15)
    s.box(ARM, robe, 7, 0.1)
    s.box(LEG, char, 5)
    # The hood is the hat layer, open at the front.
    s.box(HAT, robe, 7, 0.15)
    s.dot(HAT, "front", 1, 2, None, w=6, h=6)
    fx, fy, fw, fh = s.faces(*HAT)["bottom"]
    s.img.paste((0, 0, 0, 0), (fx, fy, fx + fw, fy + fh))
    for x, y in ((1, 3), (2, 4), (6, 3), (5, 4)):
        s.dot(HEAD, "front", x, y, flame, True)
    for x, y in ((2, 6), (3, 7), (4, 6), (5, 7)):
        s.dot(HEAD, "front", x, y, ember, True)
    # Cracks of ember down the chest, burning cuffs.
    for y, x in ((1, 3), (2, 4), (3, 4), (4, 3), (5, 3), (6, 4), (8, 4), (9, 3), (10, 3)):
        s.dot(BODY, "front", x, y, ember, True)
    s.rows(BODY, 0, 1, (120, 84, 44), 8)
    s.rows(ARM, 8, 9, ember, 14, 0.6, True)
    s.rows(ARM, 9, 12, (86, 40, 30), 9)
    skirt, mantle, horn = (0, 32, 10, 13, 7), (0, 53, 17, 4, 6), (36, 32, 2, 6, 2)
    s.box(skirt, robe, 7, 0.45)
    for name in ("right", "front", "left", "back"):
        fw = s.faces(*skirt)[name][2]
        for x in range(fw):
            top = s.rnd.randint(9, 12)
            for y in range(top, 13):
                s.dot(skirt, name, x, y, mix(ember, flame, (y - top) / 3.0), True)
    s.tear(skirt, 2, 9)
    s.box(mantle, (84, 58, 48), 8, 0.2)
    s.rows(mantle, 3, 4, (168, 108, 48), 10)
    s.box(horn, (52, 42, 44), 5)
    s.rows(horn, 0, 2, ember, 12, 1.0, True)
    s.box(horn, flame, 4, faces=("top",))
    s.save()


def bloat(name, seed, skin, vein, light, eye):
    """A floating jelly: a veined bell that glows from inside, a frilled rim, trailing tentacles."""
    s = Skin(name, 32, seed)
    bell, rim, tentacle = (0, 0, 10, 8, 10), (0, 18, 12, 2, 12), (48, 0, 2, 9, 2)
    s.box(bell, skin, 9, 0.25)
    s.box(rim, mix(skin, vein, 0.6), 8)
    s.box(tentacle, vein, 9, 0.4)
    for name_ in ("front", "right", "back", "left"):
        for _ in range(3):
            x = s.rnd.randint(1, 8)
            for y in range(s.rnd.randint(0, 2), 7):
                s.dot(bell, name_, x, y, vein)
                x += s.rnd.choice((-1, 0, 0, 1))
    for _ in range(9):
        s.dot(bell, s.rnd.choice(("top", "right", "back", "left")), s.rnd.randint(1, 8), s.rnd.randint(1, 6), light, True)
    for x in range(0, 12, 3):
        for face in ("front", "back", "left", "right"):
            s.dot(rim, face, x, 1, light, True)
    s.dot(bell, "front", 2, 3, (18, 20, 18), w=2, h=2)
    s.dot(bell, "front", 6, 3, (18, 20, 18), w=2, h=2)
    s.dot(bell, "front", 2, 3, eye, True)
    s.dot(bell, "front", 7, 3, eye, True)
    s.dot(bell, "front", 4, 6, (18, 20, 18), w=2)
    s.rows(tentacle, 7, 9, light, 10, 1.0, True)
    s.save()


def gnawer():
    """A mangy cave rat with a bald tail and red eyes."""
    s = Skin("gnawer", 32, 71)
    body, head, ear, tail, leg = (0, 0, 5, 5, 9), (28, 0, 4, 4, 5), (46, 0, 2, 2, 1), (0, 14, 1, 1, 9), (46, 4, 2, 3, 2)
    fur, bald = (92, 78, 70), (190, 132, 126)
    s.box(body, fur, 13, 0.2)
    s.box(head, fur, 12, 0.1)
    s.box(ear, bald, 7)
    s.box(tail, bald, 9)
    s.box(leg, bald, 8)
    for x, y in ((1, 2), (2, 2), (2, 3), (3, 6), (1, 7)):
        s.dot(body, "top", x, y, bald)
    s.rows(body, 4, 5, (128, 112, 100), 8, 0.7)
    s.dot(head, "front", 0, 1, (255, 70, 50), True)
    s.dot(head, "front", 3, 1, (255, 70, 50), True)
    s.dot(head, "front", 1, 2, bald, w=2)
    s.dot(head, "front", 1, 3, (238, 226, 190), w=2)
    s.save()


def duskwing(name="duskwing", seed=82, fur=(70, 52, 92), skin=(128, 66, 118), bone=(52, 36, 66), eye=(255, 208, 84)):
    """A violet bat with ragged wings. The Gloamwing is its mother: the same boxes in other colours."""
    s = Skin(name, 32, seed)
    body, head, ear, wing, tip = (0, 0, 4, 6, 4), (16, 0, 5, 4, 4), (34, 0, 2, 3, 1), (0, 12, 7, 8, 0), (16, 12, 7, 8, 0)
    s.box(body, fur, 11, 0.2)
    s.box(head, fur, 10)
    s.box(ear, skin, 7)
    s.box(wing, skin, 7, 0.15)
    s.box(tip, skin, 7, 0.15)
    for part in (wing, tip):
        for face in ("front", "back"):
            s.dot(part, face, 0, 0, bone, w=7)
            for y in range(1, 8):
                s.dot(part, face, 0 if face == "front" else 6, y, bone)
                s.dot(part, face, 3, y, bone)
            # Holes at the same place on both sides, so that you can look through.
            for x in range(7):
                n = (0, 1, 2, 1, 3, 2, 1)[x] + (1 if part is tip else 0)
                s.dot(part, face, x if face == "front" else 6 - x, 8 - n, None, h=n)
    s.dot(head, "front", 0, 1, eye, True, h=2)
    s.dot(head, "front", 4, 1, eye, True, h=2)
    s.dot(head, "front", 2, 2, skin)
    s.dot(head, "front", 1, 3, (238, 230, 214))
    s.dot(head, "front", 3, 3, (238, 230, 214))
    s.save()


def cinderfly(name="cinderfly", seed=93, shell=(44, 32, 34), ember=(255, 104, 26), flame=(255, 196, 84)):
    """A beetle-black insect whose back end is a coal, with thin smoky wings. A Kilnwasp is one in brick red."""
    s = Skin(name, 32, seed)
    abdomen, thorax, head, wing, leg = (0, 0, 5, 5, 7), (24, 0, 4, 4, 4), (40, 0, 4, 3, 3), (0, 12, 9, 0, 5), (56, 0, 1, 3, 1)
    s.box(abdomen, shell, 7)
    s.box(thorax, shell, 7)
    s.box(head, (62, 40, 36), 7)
    s.box(leg, (30, 22, 24), 4)
    for y in range(7):
        s.dot(abdomen, "top", 0, y, ember if y % 2 else shell, bool(y % 2), w=5)
        s.dot(abdomen, "bottom", 0, y, ember if y % 2 else shell, bool(y % 2), w=5)
        for face in ("left", "right"):
            s.dot(abdomen, face, y, 0, ember if y % 2 else shell, bool(y % 2), h=5)
    s.dot(abdomen, "back", 0, 0, ember, True, w=5, h=5)
    s.dot(abdomen, "back", 1, 1, flame, True, w=3, h=3)
    s.dot(head, "front", 0, 0, flame, True, w=1, h=2)
    s.dot(head, "front", 3, 0, flame, True, w=1, h=2)
    for face in ("top", "bottom"):
        for y in range(5):
            for x in range(9):
                edge = y in (0, 4) or x == 0
                vein = (x + y) % 4 == 0
                gone = (x == 0 and y in (0, 4)) or not (edge or vein or (x * 3 + y) % 2)
                s.dot(wing, face, x, y, None if gone else (150, 96, 70) if edge or vein else (206, 160, 122))
    s.save()


def scorchskull():
    """A charred skull with fire behind its eyes and on its crown."""
    s = Skin("scorchskull", 32, 104)
    skull, jaw, flame = (0, 0, 8, 7, 8), (0, 15, 6, 2, 6), (32, 0, 10, 8, 0)
    bone, char, ember, hot = (186, 170, 146), (62, 50, 48), (255, 104, 26), (255, 206, 96)
    s.box(skull, bone, 10, 0.2)
    s.box(jaw, mix(bone, char, 0.25), 9)
    for _ in range(30):
        s.dot(skull, s.rnd.choice(("top", "left", "right", "back")), s.rnd.randint(0, 7), s.rnd.randint(0, 6), char)
    s.box(skull, char, 8, faces=("bottom",))
    for x in (1, 5):
        s.dot(skull, "front", x, 2, (30, 16, 14), w=2, h=3)
        s.dot(skull, "front", x, 3, ember, True, w=2, h=2)
        s.dot(skull, "front", x + (0 if x == 5 else 1), 3, hot, True)
    s.dot(skull, "front", 3, 5, (30, 16, 14), w=2)
    for x in range(8):
        s.dot(skull, "front", x, 6, (232, 220, 190) if x % 2 else char)
    for x in range(6):
        s.dot(jaw, "front", x, 0, (232, 220, 190) if x % 2 else char)
    for face, x, y in (("top", 2, 3), ("top", 3, 4), ("top", 4, 4), ("right", 3, 2), ("right", 4, 3), ("left", 4, 1), ("left", 3, 2)):
        s.dot(skull, face, x, y, ember, True)
    tongues = [s.rnd.randint(3, 8) for _ in range(10)]
    for face in ("front", "back"):
        for x in range(10):
            h = tongues[x if face == "front" else 9 - x]
            for y in range(8 - h, 8):
                s.dot(flame, face, x, y, mix(ember, hot, (y - 8 + h) / 6.0), True)
    s.save()


def cobbling():
    """A pebble, moss on top, with two bright specks for eyes on every side: it rolls."""
    s = Skin("cobbling", 32, 341)
    stone, moss, light = (122, 120, 128), (92, 128, 74), (255, 226, 140)
    core, side, top = (0, 0, 6, 6, 6), (24, 0, 1, 4, 4), (0, 12, 4, 1, 4)
    s.box(core, stone, 14, 0.2)
    s.box(side, mix(stone, (0, 0, 0), 0.15), 12)
    s.box(top, moss, 14)
    for face in ("front", "back"):
        for x in (1, 4):
            s.dot(core, face, x, 2, light, True)
    s.save()


def fleece(name, seed_, wing=None):
    """A sheep: a cloud on dark legs with a dark face, wings on two of the three."""
    s = Skin(name, 32, seed_)
    wool, skin = (232, 226, 210), (74, 62, 60)
    body, head, leg = (0, 0, 8, 7, 10), (36, 0, 5, 5, 5), (36, 10, 2, 6, 2)
    s.box(body, wool, 16, 0.15)
    s.box(head, skin, 8)
    s.box(head, wool, 14, faces=("top", "back"))
    s.box(leg, skin, 8)
    for x in (0, 4):
        s.dot(head, "front", x, 1, (250, 244, 220))
        s.dot(head, "front", x, 2, (20, 16, 20))
    s.dot(head, "front", 1, 4, (206, 140, 140), w=3)
    if wing:
        w = 10 if name == "flitterfleece" else 7
        part = (0, 18, w, 0, 7)
        s.box(part, wing, 12)
        for face in ("top", "bottom"):
            for i in range(0, w, 3):
                s.dot(part, face, i, 0, mix(wing, (0, 0, 0), 0.35), h=7)
    s.save()


def paddler():
    """A drake: green head, white ring, grey back, yellow bill."""
    s = Skin("paddler", 32, 346)
    body, head, bill, tail, leg, foot = (0, 0, 5, 4, 8), (28, 0, 3, 6, 3), (28, 10, 3, 1, 2), (40, 0, 2, 1, 3), (40, 6, 1, 3, 1), (40, 11, 2, 0, 2)
    s.box(body, (150, 146, 140), 12, 0.2)
    s.box(body, (112, 72, 50), 10, faces=("front",))
    s.box(head, (30, 104, 72), 10)
    for face in ("front", "back", "left", "right"):
        s.dot(head, face, 0, 4, (236, 234, 226), w=3)
    for face in ("left", "right"):
        s.dot(head, face, 1, 1, (12, 12, 16))
    s.box(bill, (232, 176, 48), 8)
    s.box(tail, (44, 42, 46), 8)
    s.box(leg, (226, 130, 40), 8)
    s.box(foot, (226, 130, 40), 8)
    s.save()


def staffwraith():
    """A pale hood with nothing under it but two lights, and rags."""
    s = Skin("staffwraith", 32, 342)
    cloth, dark, light = (176, 186, 214), (22, 20, 40), (150, 240, 255)
    hood, rag = (0, 0, 6, 6, 6), (24, 0, 5, 7, 0)
    s.box(hood, cloth, 10, 0.2)
    for y in range(1, 6):
        for x in range(1, 5):
            s.dot(hood, "front", x, y, dark)
    for x in (1, 4):
        s.dot(hood, "front", x, 3, light, True)
    s.box(rag, cloth, 12, 0.35)
    s.tear(rag, 3, 7)
    s.save()


def wrightling():
    """A lantern that got up and went to work: brass lid, a blue flame behind glass, four thin arms."""
    s = Skin("wrightling", 32, 321)
    lamp, lid, knob, arm, tip = (0, 0, 6, 7, 6), (0, 13, 8, 2, 8), (32, 13, 2, 2, 2), (24, 0, 1, 5, 1), (28, 0, 1, 5, 1)
    brass, dark, blue, white = (158, 116, 54), (62, 46, 36), (74, 168, 255), (222, 246, 255)
    s.box(lamp, dark, 8)
    for face in ("front", "back", "left", "right"):
        for y in range(1, 6):
            for x in range(1, 5):
                k = math.hypot(x - 2.5, (y - 3.5) * 0.8) / 2.4
                s.dot(lamp, face, x, y, mix(white, blue, min(1.0, k)), True)
    # Two slits for eyes in front.
    for x in (1, 4):
        s.dot(lamp, "front", x, 2, (20, 26, 40), h=2)
        s.glow.putpixel((6 + x, 8), (0, 0, 0, 0))
        s.glow.putpixel((6 + x, 9), (0, 0, 0, 0))
    s.box(lid, brass, 12)
    s.box(knob, brass, 10)
    s.box(arm, brass, 14)
    s.box(tip, (112, 116, 124), 12)
    s.dot(tip, "front", 0, 4, blue, True)
    s.save()


def deepwright():
    """Old brass gone green, rivets, and behind the shutters one violet eye."""
    s = Skin("deepwright", 64, 331, 128)
    core, shell, crown = (0, 0, 14, 14, 14), (56, 0, 18, 16, 10), (80, 28, 8, 4, 8)
    upper, lower = (0, 28, 16, 8, 4), (40, 28, 16, 8, 4)
    leg, shin, link = (0, 40, 3, 15, 3), (12, 40, 2, 17, 2), (28, 40, 6, 6, 6)
    brass, verdigris, iron, dark = (150, 108, 52), (74, 132, 112), (72, 70, 78), (34, 26, 40)
    violet, pale = (166, 82, 255), (246, 224, 255)
    s.box(core, iron, 10)
    for y in range(14):
        for x in range(14):
            d = math.hypot(x - 6.5, y - 6.5)
            if d < 6.6:
                if d < 1.7:
                    s.dot(core, "front", x, y, (18, 8, 30))
                elif d < 4.6:
                    streak = 0.25 * math.sin(math.atan2(y - 6.5, x - 6.5) * 9)
                    s.dot(core, "front", x, y, mix(pale, violet, min(1.0, max(0.0, (d - 1.6) / 3 + streak))), True)
                else:
                    s.dot(core, "front", x, y, mix((226, 206, 214), (150, 70, 110), (d - 4.6) / 2.4))
    s.dot(core, "front", 4, 4, (255, 255, 255), True)
    for part in (shell, crown, upper, lower, link):
        s.box(part, brass, 12, 0.18)
        for name, (fx, fy, fw, fh) in s.faces(*part).items():
            for _ in range(fw * fh // 9):
                x, y = s.rnd.randrange(fw), s.rnd.randrange(fh)
                s.dot(part, name, x, y, mix(verdigris, brass, s.rnd.uniform(0, 0.6)), w=s.rnd.randint(1, 2))
            if fw > 6 and fh > 3:
                for x, y in ((0, 0), (fw - 1, 0), (0, fh - 1), (fw - 1, fh - 1)):
                    s.dot(part, name, x, y, (218, 178, 98))
    # Seams that shine, on the back.
    for x in (5, 12):
        s.dot(shell, "back", x, 2, violet, True, h=11)
    for x in (4, 13):
        s.dot(shell, "top", x, 1, violet, True, h=8)
    # Teeth where the shutters meet.
    for x in range(16):
        s.dot(upper, "front", x, 7, dark if x % 4 < 2 else (218, 178, 98))
        s.dot(lower, "front", x, 0, (218, 178, 98) if x % 4 < 2 else dark)
    s.box(leg, iron, 14)
    s.rows(leg, 0, 3, brass)
    s.rows(leg, 12, 15, brass)
    s.box(shin, iron, 14)
    s.rows(shin, 13, 17, (176, 180, 190))
    s.save()


def squib():
    """A big-eared little raider, all mustard rags and grin."""
    s = Skin("squib", 64, 115)
    skin, rag, belt = (128, 138, 74), (176, 128, 46), (84, 58, 40)
    ear, nose, pouch, bomb_box = (0, 32, 6, 3, 1), (16, 32, 2, 2, 3), (28, 32, 9, 4, 6), (44, 48, 5, 5, 5)
    s.box(HEAD, skin, 9, 0.12)
    s.box(BODY, rag, 10, 0.25)
    s.box(ARM, skin, 9, 0.15)
    s.box(LEG, (88, 70, 56), 8, 0.2)
    s.rows(HEAD, 0, 2, (150, 52, 62), 8)
    s.box(HEAD, (150, 52, 62), 8, faces=("top",))
    s.dot(HEAD, "front", 1, 3, (32, 30, 22), w=2, h=2)
    s.dot(HEAD, "front", 5, 3, (32, 30, 22), w=2, h=2)
    s.dot(HEAD, "front", 1, 3, (232, 140, 255), True, h=2)
    s.dot(HEAD, "front", 6, 3, (232, 140, 255), True, h=2)
    s.dot(HEAD, "front", 1, 6, (40, 26, 22), w=6)
    for x in (2, 4, 6):
        s.dot(HEAD, "front", x, 6, (236, 226, 184))
    s.rows(ARM, 0, 4, rag, 10)
    s.rows(ARM, 4, 5, rag, 10, 0.5)
    s.rows(LEG, 9, 12, skin, 8)
    s.box(ear, skin, 8)
    s.dot(ear, "front", 1, 1, (176, 120, 96), w=4)
    s.box(nose, mix(skin, (170, 90, 70), 0.4), 7)
    s.box(pouch, belt, 8)
    for x in (1, 4, 7):
        s.dot(pouch, "front", x, 1, (204, 110, 246), True, h=2)
    s.box(bomb_box, (92, 60, 122), 9, 0.2)
    s.rows(bomb_box, 2, 3, (236, 170, 255), 8, 0.7, True)
    s.save()


def rimeskull():
    """A skull frozen through, blue light in its eyes, icicles for hair."""
    s = Skin("rimeskull", 32, 126)
    skull, jaw, spike = (0, 0, 8, 7, 8), (0, 15, 6, 2, 6), (32, 0, 2, 7, 2)
    bone, ice, deep, light = (176, 206, 222), (128, 188, 226), (40, 70, 110), (190, 246, 255)
    s.box(skull, bone, 9, 0.2)
    s.box(jaw, mix(bone, ice, 0.5), 8)
    s.rows(skull, 0, 2, ice, 10, 0.8)
    s.box(skull, ice, 10, faces=("top",))
    for _ in range(16):
        s.dot(skull, s.rnd.choice(("left", "right", "back")), s.rnd.randint(0, 7), s.rnd.randint(2, 6), deep)
    for x in (1, 5):
        s.dot(skull, "front", x, 2, deep, w=2, h=3)
        s.dot(skull, "front", x, 3, (70, 170, 255), True, w=2, h=2)
        s.dot(skull, "front", x + (0 if x == 5 else 1), 3, light, True)
    s.dot(skull, "front", 3, 5, deep, w=2)
    for x in range(8):
        s.dot(skull, "front", x, 6, (238, 248, 252) if x % 2 else deep)
    for x in range(6):
        s.dot(jaw, "front", x, 0, (238, 248, 252) if x % 2 else deep)
    s.box(spike, ice, 10)
    s.rows(spike, 0, 2, (236, 252, 255), 5)
    s.save()


def longshot():
    """A gaunt raider under a grey hood with one red lens, a ragged cape and a very long rifle."""
    s = Skin("longshot", 64, 137)
    skin, cloth, dark, steel = (138, 118, 106), (108, 104, 96), (52, 48, 50), (84, 90, 104)
    s.box(HEAD, skin, 7, 0.1)
    s.box(HAT, cloth, 8, 0.15)
    s.dot(HAT, "front", 1, 2, None, w=6, h=6)
    fx, fy, fw, fh = s.faces(*HAT)["bottom"]
    s.img.paste((0, 0, 0, 0), (fx, fy, fx + fw, fy + fh))
    s.rows(HEAD, 5, 8, dark, 6)
    s.dot(HEAD, "front", 2, 4, (30, 26, 30))
    s.dot(HEAD, "front", 4, 3, dark, w=3, h=3)
    s.dot(HEAD, "front", 5, 4, (255, 48, 36), True)
    s.box(BODY, (84, 74, 62), 8, 0.2)
    s.box(ARM, cloth, 8, 0.2)
    s.box(LEG, dark, 6, 0.2)
    for i in range(12):
        s.dot(BODY, "front", 7 - i * 8 // 12, i, (150, 112, 62))
    s.rows(BODY, 9, 10, (46, 36, 32), 5)
    s.rows(ARM, 7, 12, (70, 52, 40), 7)
    barrel, scope, stock, cape = (56, 32, 2, 21, 2), (0, 32, 1, 5, 2), (38, 50, 3, 8, 3), (8, 32, 10, 17, 1)
    s.box(barrel, steel, 7)
    s.rows(barrel, 0, 8, (110, 76, 46), 8)
    s.rows(barrel, 18, 21, (44, 44, 54), 4)
    s.box(scope, dark, 5)
    s.box(scope, (255, 48, 36), 3, faces=("bottom",))
    s.box(stock, (110, 76, 46), 9)
    s.box(cape, cloth, 9, 0.35)
    s.tear(cape, 5, 14)
    s.save()


def jet_raider(name, seed, suit, metal, lens):
    """A raider in overalls and a steel cap, two fuel tanks on its back."""
    s = Skin(name, 64, seed)
    skin, dark = (152, 122, 100), (46, 42, 46)
    tank, helmet = (0, 32, 3, 9, 3), (0, 46, 9, 4, 9)
    s.box(HEAD, skin, 7, 0.12)
    s.box(BODY, suit, 8, 0.2)
    s.box(ARM, suit, 8, 0.15)
    s.box(LEG, suit, 8, 0.3)
    s.rows(HEAD, 3, 5, dark, 5)
    for x in (1, 5):
        s.dot(HEAD, "front", x, 3, lens, True, w=2, h=2)
        s.dot(HEAD, "front", x, 4, mix(lens, dark, 0.35), True, w=2)
    s.dot(HEAD, "front", 2, 6, (88, 52, 46), w=4)
    s.box(helmet, metal, 8, 0.2)
    s.rows(helmet, 3, 4, dark, 5)
    for x in (1, 6):
        s.dot(BODY, "front", x, 0, dark, h=9)
        s.dot(BODY, "back", x, 0, dark, h=9)
    s.rows(BODY, 9, 10, dark, 5)
    s.dot(BODY, "front", 3, 9, metal, w=2)
    s.rows(ARM, 9, 12, dark, 6)
    s.rows(LEG, 8, 12, dark, 6)
    s.box(tank, metal, 9, 0.15)
    s.rows(tank, 2, 3, (206, 72, 48), 6)
    s.rows(tank, 8, 9, dark, 4)
    s.box(tank, (255, 170, 60), 4, faces=("bottom",))
    return s


def rattler():
    s = jet_raider("rattler", 148, (122, 96, 48), (120, 126, 134), (255, 196, 84))
    s.box((54, 32, 2, 9, 3), (74, 76, 88), 7)
    s.rows((54, 32, 2, 9, 3), 6, 7, (40, 40, 48), 4)
    s.box((38, 48, 3, 6, 4), (92, 62, 42), 8)
    s.box((40, 32, 2, 4, 4), (150, 122, 58), 8)
    s.save()


def lobber():
    s = jet_raider("lobber", 159, (72, 90, 58), (142, 104, 62), (140, 232, 120))
    snout, bomb_box = (14, 32, 4, 3, 3), (44, 48, 5, 5, 5)
    s.box(snout, (58, 54, 56), 6)
    s.dot(snout, "front", 1, 1, (24, 22, 26), w=2)
    s.box(bomb_box, (102, 114, 66), 8, 0.3)
    s.rows(bomb_box, 2, 3, (204, 62, 44), 6)
    s.save()


def storm_adept():
    """A tall caster in midnight blue with gold at the seams, a crown of crystals and two lights around it."""
    s = Skin("storm_adept", 64, 160)
    robe, night, gold_, spark, white = (46, 54, 104), (22, 24, 44), (196, 160, 84), (120, 176, 255), (232, 244, 255)
    s.box(HEAD, night, 5, 0.1)
    s.box(BODY, robe, 8, 0.15)
    s.box(ARM, robe, 8, 0.1)
    s.box(LEG, night, 5)
    for x in (1, 5):
        s.dot(HEAD, "front", x, 3, spark, True, w=2)
        s.dot(HEAD, "front", x + (1 if x == 1 else 0), 3, white, True)
    s.rows(HEAD, 0, 1, gold_, 8)
    x = 4
    for y in range(12):
        s.dot(BODY, "front", x, y, white if y % 3 == 0 else spark, True)
        x = max(1, min(6, x + (1, 1, -1, -1, -1, 1)[y % 6]))
    s.rows(ARM, 8, 9, gold_, 8)
    s.rows(ARM, 9, 12, night, 5)
    skirt, mantle, spike, light = (0, 32, 10, 13, 7), (0, 53, 17, 4, 6), (36, 32, 2, 6, 2), (46, 32, 3, 3, 3)
    s.box(skirt, robe, 8, 0.5)
    s.rows(skirt, 10, 11, gold_, 8)
    for face in ("front", "back"):
        for x in (2, 7):
            for y in range(1, 9, 2):
                s.dot(skirt, face, x + (y // 2) % 2, y, spark, True)
    s.tear(skirt, 2, 19)
    s.box(mantle, night, 6, 0.1)
    s.rows(mantle, 3, 4, gold_, 8)
    for part, color in ((spike, spark), (light, white)):
        for face, (_, _, fw, fh) in s.faces(*part).items():
            for y in range(fh):
                for x in range(fw):
                    s.dot(part, face, x, y, mix(color, white if part is spike else spark, s.rnd.random() * 0.6), True)
    s.save()


def cragback():
    """A giant of grey rock with moss on its shoulders and one dull glow under a heavy brow."""
    s = Skin("cragback", 64, 171)
    rock, dark, moss, eye = (122, 126, 132), (68, 70, 80), (86, 112, 62), (120, 220, 255)
    brow, slab, ridge, rock_box = (0, 32, 9, 3, 3), (0, 40, 6, 5, 6), (26, 32, 8, 9, 3), (26, 46, 8, 8, 8)
    for part, fade in ((HEAD, 0.15), (BODY, 0.2), (ARM, 0.15), (LEG, 0.3), (slab, 0.2), (ridge, 0.2), (rock_box, 0.2), (brow, 0.1)):
        s.box(part, rock, 15, fade)
        for _ in range(14):
            face = s.rnd.choice(("front", "back", "left", "right"))
            fw, fh = s.faces(*part)[face][2:]
            x, y = s.rnd.randint(0, fw - 1), s.rnd.randint(0, fh - 1)
            s.dot(part, face, x, y, dark)
            s.dot(part, face, x + s.rnd.choice((0, 1)), y + 1, dark)
    for part in (slab, ridge):
        s.box(part, moss, 14, faces=("top",))
        s.rows(part, 0, 2, moss, 14, 0.7)
    s.dot(HEAD, "front", 1, 4, (24, 24, 30), w=6)
    s.dot(HEAD, "front", 2, 4, eye, True)
    s.dot(HEAD, "front", 5, 4, eye, True)
    s.dot(HEAD, "front", 2, 6, (30, 30, 36), w=4)
    for x, y in ((3, 3), (4, 4), (3, 5), (4, 6), (4, 7)):
        s.dot(BODY, "front", x, y, eye, True)
    s.save()


def thornbell():
    """A bulb with a toothed mouth inside magenta petals, on a thorny stem."""
    s = Skin("thornbell", 32, 182)
    bulb, petal, stem, leaf = (0, 0, 8, 8, 8), (0, 18, 8, 9, 0), (34, 0, 3, 10, 3), (34, 14, 4, 0, 8)
    green, dark, pink, hot = (84, 128, 62), (48, 78, 44), (196, 54, 132), (255, 150, 214)
    s.box(bulb, green, 11, 0.25)
    for face in ("front", "back", "left", "right"):
        for x in (1, 4, 6):
            for y in range(1, 8):
                s.dot(bulb, face, x, y, dark)
        s.dot(bulb, face, 2, 3, hot, True, w=1, h=2)
        s.dot(bulb, face, 5, 3, hot, True, w=1, h=2)
    s.box(bulb, (70, 20, 48), 8, faces=("top",))
    for i in range(8):
        for x, y in ((i, 0), (i, 7), (0, i), (7, i)):
            if i % 2:
                s.dot(bulb, "top", x, y, (240, 232, 200))
    s.dot(bulb, "top", 3, 3, hot, True, w=2, h=2)
    for face in ("front", "back"):
        for y in range(9):
            half = (1, 2, 3, 4, 4, 4, 4, 3, 2)[y]
            for x in range(8):
                inside = abs(x - 3.5) < half
                c = mix(pink, hot, (8 - y) / 12.0) if x not in (3, 4) else mix(pink, (90, 20, 70), 0.6)
                s.dot(petal, face, x, y, c if inside else None)
                if inside and y == 0:
                    s.dot(petal, face, x, y, hot, True)
    s.box(stem, green, 9, 0.2)
    for face, x, y in (("front", 0, 2), ("left", 2, 4), ("back", 1, 6), ("right", 1, 3), ("front", 2, 7)):
        s.dot(stem, face, x, y, (232, 220, 180))
    for face in ("top", "bottom"):
        for y in range(8):
            for x in range(4):
                edge = (y == 0 and x in (0, 3)) or (y == 7 and x in (0, 3))
                s.dot(leaf, face, x, y, None if edge else dark if x in (1, 2) and y % 3 == 0 else green)
    s.save()


def pyrebearer():
    """A swollen corpse split open over a fire: charred skin, glowing seams, flames out of its back."""
    s = Skin("pyrebearer", 64, 193)
    skin, char, ember, hot = (112, 82, 74), (48, 38, 40), (255, 104, 26), (255, 206, 96)
    hump, jaw, flame = (0, 32, 8, 7, 4), (0, 44, 6, 2, 6), (26, 32, 10, 9, 0)
    for part, fade in ((HEAD, 0.1), (BODY, 0.15), (ARM, 0.5), (LEG, 0.35), (hump, 0.1), (jaw, 0.1)):
        s.box(part, skin, 11, fade)
        for _ in range(16):
            face = s.rnd.choice(("front", "back", "left", "right"))
            fw, fh = s.faces(*part)[face][2:]
            s.dot(part, face, s.rnd.randint(0, fw - 1), s.rnd.randint(0, fh - 1), char, h=2)
    s.box(HEAD, char, 7, faces=("top",))
    for x in (1, 5):
        s.dot(HEAD, "front", x, 3, (30, 16, 14), w=2, h=2)
        s.dot(HEAD, "front", x + (0 if x == 5 else 1), 3, hot, True)
    s.dot(HEAD, "front", 1, 6, (30, 16, 14), w=6, h=2)
    s.dot(HEAD, "front", 2, 7, ember, True, w=4)
    for x in range(6):
        s.dot(jaw, "front", x, 0, (226, 214, 184) if x % 2 else ember, x % 2 == 0)
    for y in range(1, 11):
        w = (1, 2, 2, 3, 4, 4, 3, 2, 2, 1)[y - 1]
        s.dot(BODY, "front", 4 - w // 2, y, mix(ember, hot, w / 5.0), True, w=w)
        if y % 3 == 0:
            s.dot(BODY, "front", 1, y, (226, 214, 184), w=6)
    s.rows(ARM, 9, 12, ember, 14, 0.4, True)
    s.box(hump, ember, 12, faces=("top",))
    tongues = [s.rnd.randint(4, 9) for _ in range(10)]
    for face in ("front", "back"):
        for x in range(10):
            h = tongues[x if face == "front" else 9 - x]
            for y in range(9 - h, 9):
                s.dot(flame, face, x, y, mix(ember, hot, (y - 9 + h) / 7.0), True)
    s.save()


def gravegnaw():
    """The skull and spine of a big rat, with a cold violet light in it."""
    s = Skin("gravegnaw", 32, 204)
    skull, jaw, bone, rib = (0, 0, 5, 5, 8), (0, 14, 4, 1, 6), (28, 0, 2, 2, 3), (28, 6, 6, 4, 0)
    ivory, shade, light = (216, 206, 180), (112, 98, 92), (196, 130, 255)
    s.box(skull, ivory, 11, 0.2)
    s.box(jaw, ivory, 9)
    s.box(bone, ivory, 12)
    s.box(bone, shade, 6, faces=("back",))
    for face, x in (("right", 4), ("left", 2)):
        s.dot(skull, face, x, 1, (34, 22, 44), w=2, h=2)
        s.dot(skull, face, x + (1 if face == "right" else 0), 1, light, True, h=2)
        for i in range(0, 8, 2):
            s.dot(skull, face, i, 4, shade)
    s.dot(skull, "front", 0, 1, light, True)
    s.dot(skull, "front", 4, 1, light, True)
    s.dot(skull, "front", 1, 2, (34, 22, 44), w=1, h=1)
    s.dot(skull, "front", 3, 2, (34, 22, 44), w=1, h=1)
    s.dot(skull, "front", 1, 4, (250, 236, 190), w=3)
    for x, y in ((1, 2), (2, 3), (3, 6), (2, 6)):
        s.dot(skull, "top", x, y, shade)
    for face in ("front", "back"):
        for y, row in enumerate(("######", "#....#", "#....#", ".#..#.")):
            for x, ch in enumerate(row):
                s.dot(rib, face, x, y, ivory if ch == "#" else None)
    s.save()


def warcaller():
    """A raider in red and black with a steel helmet, a crest and a torn cape."""
    s = jet_raider("warcaller", 226, (126, 38, 36), (88, 84, 92), (255, 214, 90))
    crest, cape, shell = (14, 32, 1, 5, 9), (36, 32, 10, 14, 1), (44, 48, 5, 5, 5)
    gold_ = (206, 162, 72)
    s.rows((0, 46, 9, 4, 9), 2, 3, gold_, 8)
    s.box(crest, (214, 54, 40), 14, 0.35)
    s.box(cape, (92, 24, 28), 9, 0.35)
    for face in ("front", "back"):
        s.dot(cape, face, 1, 0, gold_, w=8)
        s.dot(cape, face, 4, 4, gold_, w=2, h=5)
        s.dot(cape, face, 3, 5, gold_, w=4)
    s.tear(cape, 3, 27)
    s.rows(ARM, 0, 2, gold_, 8)
    s.box(shell, (96, 98, 106), 8, 0.3)
    s.rows(shell, 2, 3, (255, 150, 50), 6)
    s.save()


def mender():
    """A small raider in pale green with a white pack, a cross on it, and a tool that glows."""
    s = Skin("mender", 64, 237)
    skin, suit, white, dark, glow = (152, 122, 100), (126, 156, 128), (222, 226, 220), (52, 56, 58), (124, 255, 176)
    helmet, pack, barrel, stock = (0, 46, 9, 4, 9), (14, 32, 8, 8, 3), (54, 32, 2, 6, 2), (38, 48, 3, 5, 4)
    s.box(HEAD, skin, 7, 0.12)
    s.box(BODY, suit, 7, 0.15)
    s.box(ARM, suit, 7, 0.1)
    s.box(LEG, dark, 6, 0.2)
    s.rows(HEAD, 3, 5, dark, 5)
    s.dot(HEAD, "front", 1, 3, glow, True, w=6)
    s.dot(HEAD, "front", 1, 5, white, w=6, h=3)
    s.box(helmet, white, 6, 0.15)
    s.box(pack, white, 6, 0.15)
    for part, face, x, y in ((helmet, "front", 3, 0), (pack, "back", 2, 2), (BODY, "front", 2, 3)):
        s.dot(part, face, x + 1, y, glow, True, w=2 if part is not helmet else 1, h=4 if part is not helmet else 3)
        s.dot(part, face, x, y + 1, glow, True, w=4 if part is not helmet else 3, h=2 if part is not helmet else 1)
    s.rows(ARM, 9, 12, white, 5)
    s.box(barrel, dark, 5)
    s.rows(barrel, 4, 6, glow, 6, glow=True)
    s.box(stock, white, 6, 0.2)
    s.save()


def treadhulk():
    """A squat tank of rusty plates: two treads, a turret, one red lamp."""
    s = Skin("treadhulk", 64, 248)
    plate, rust, dark, lamp, stripe = (108, 112, 96), (124, 78, 48), (44, 42, 44), (255, 70, 40), (214, 168, 56)
    hull, tread, turret, barrel = (0, 0, 14, 6, 16), (0, 22, 4, 7, 20), (0, 49, 8, 5, 8), (32, 49, 2, 2, 10)
    for part in (hull, turret):
        s.box(part, plate, 9, 0.2)
        for _ in range(26):
            face = s.rnd.choice(("front", "back", "left", "right", "top"))
            fw, fh = s.faces(*part)[face][2:]
            s.dot(part, face, s.rnd.randint(0, fw - 1), s.rnd.randint(0, fh - 1), rust, w=s.rnd.choice((1, 2)))
    for x in range(14):
        s.dot(hull, "front", x, 3 + (x // 2) % 2, stripe if (x // 2) % 2 else dark)
    for x in (2, 6, 10):
        s.dot(hull, "back", x, 1, dark, w=2, h=3)
    s.box(tread, dark, 7)
    for face in ("top", "bottom", "front", "back"):
        fw, fh = s.faces(*tread)[face][2:]
        for y in range(0, fh, 2):
            s.dot(tread, face, 0, y, (84, 82, 84), w=fw)
    for face in ("left", "right"):
        for x in range(1, 19, 4):
            s.dot(tread, face, x, 2, (112, 108, 104), w=3, h=3)
            s.dot(tread, face, x + 1, 3, rust)
    s.dot(turret, "front", 1, 1, dark, w=2, h=2)
    s.dot(turret, "front", 1, 1, lamp, True, w=2)
    s.dot(turret, "top", 2, 3, dark, w=4, h=4)
    s.box(barrel, dark, 6)
    s.save()


def torchframe():
    """A machine of blackened iron with a grille for a mouth, a fuel drum, and a nozzle that glows."""
    s = Skin("torchframe", 64, 259)
    iron, dark, flame, hot, red = (92, 88, 92), (40, 36, 40), (255, 112, 28), (255, 214, 110), (168, 44, 32)
    drum, aerial, nozzle, grip = (0, 32, 6, 8, 5), (46, 32, 1, 4, 1), (54, 32, 2, 8, 3), (24, 32, 5, 6, 5)
    for part, fade in ((HEAD, 0.1), (BODY, 0.2), (ARM, 0.2), (LEG, 0.3)):
        s.box(part, iron, 9, fade)
    s.rows(HEAD, 0, 1, dark, 5)
    s.dot(HEAD, "front", 1, 2, dark, w=6, h=2)
    s.dot(HEAD, "front", 2, 2, flame, True, w=4)
    s.dot(HEAD, "front", 3, 2, hot, True, w=2)
    for x in (1, 3, 5):
        s.dot(HEAD, "front", x, 5, dark, w=1, h=3)
        s.dot(HEAD, "front", x + 1, 6, flame, True)
    for x, y in ((0, 0), (7, 0), (0, 11), (7, 11)):
        s.dot(BODY, "front", x, y, (150, 146, 148))
    s.dot(BODY, "front", 2, 3, dark, w=4, h=5)
    for y in (4, 6):
        s.dot(BODY, "front", 3, y, flame, True, w=2)
    s.rows(ARM, 5, 7, dark, 5)
    s.rows(LEG, 5, 7, dark, 5)
    s.box(drum, red, 9, 0.25)
    s.rows(drum, 2, 3, (226, 192, 72), 6)
    s.rows(drum, 6, 7, dark, 5)
    s.box(aerial, dark, 4)
    s.dot(aerial, "front", 0, 0, flame, True)
    s.box(grip, dark, 6)
    s.box(nozzle, iron, 7, 0.4)
    s.rows(nozzle, 6, 8, flame, 10, glow=True)
    s.save()


def frost_adept():
    """A caster in white and pale blue under a crown of ice."""
    s = Skin("frost_adept", 64, 270)
    robe, deep, ice, white, eye = (188, 208, 224), (66, 92, 128), (128, 196, 238), (240, 250, 255), (90, 220, 255)
    skirt, mantle, spike = (0, 32, 10, 13, 7), (0, 53, 17, 4, 6), (36, 32, 2, 6, 2)
    s.box(HEAD, deep, 6, 0.15)
    s.box(BODY, robe, 7, 0.15)
    s.box(ARM, robe, 7, 0.1)
    s.box(LEG, deep, 6)
    for x in (1, 5):
        s.dot(HEAD, "front", x, 3, eye, True, w=2)
    for x, h in ((1, 2), (2, 3), (3, 4), (4, 4), (5, 3), (6, 2)):
        s.dot(HEAD, "front", x, 5, white if x % 2 else ice, h=min(h, 3))
    s.rows(BODY, 0, 1, white, 5)
    s.dot(BODY, "front", 3, 1, ice, w=2, h=11)
    s.rows(ARM, 8, 9, ice, 6)
    s.rows(ARM, 9, 12, deep, 6)
    s.box(skirt, robe, 8, 0.35)
    s.rows(skirt, 9, 10, ice, 8)
    s.rows(skirt, 10, 13, white, 8, 0.6)
    s.tear(skirt, 3, 28)
    s.box(mantle, white, 6, 0.1)
    s.rows(mantle, 3, 4, ice, 8)
    for face, (_, _, fw, fh) in s.faces(*spike).items():
        for y in range(fh):
            for x in range(fw):
                s.dot(spike, face, x, y, mix(white, ice, y / 6 + s.rnd.random() * 0.3), True)
    s.save()


def worm(name, seed_, hide, belly, maw):
    """A worm: ringed hide, a round mouth full of teeth, no eyes. Both sizes share one plan."""
    s = Skin(name, 64, seed_)
    head, ring, tail, jaw, tip = (0, 0, 14, 14, 12), (0, 26, 12, 12, 14), (0, 52, 6, 6, 6), (52, 0, 3, 6, 2), (52, 10, 2, 4, 2)
    tooth, dark = (238, 226, 196), mix(hide, (20, 10, 14), 0.6)
    for part in (head, ring, tail):
        s.box(part, hide, 9, 0.2)
        s.box(part, belly, 8, faces=("bottom",))
        for face in ("left", "right", "top", "bottom"):
            fw, fh = s.faces(*part)[face][2:]
            for i in range(2, (fh if face in ("top", "bottom") else fw), 4):
                if face in ("top", "bottom"):
                    s.dot(part, face, 0, i, dark, w=fw)
                else:
                    s.dot(part, face, i, 0, dark, h=fh)
    for y in range(14):
        for x in range(14):
            d = math.hypot(x - 6.5, y - 6.5)
            if d < 5.6:
                teeth = 3.6 < d < 5.0 and int(math.atan2(y - 6.5, x - 6.5) * 14 / math.pi) % 2 == 0
                s.dot(head, "front", x, y, tooth if teeth else mix((26, 8, 16), maw, max(0.0, 1.0 - d / 3.0)), d < 2.0)
    s.box(jaw, dark, 6)
    s.box(tip, tooth, 6)
    s.save()


def hexer():
    """A shaman in moss and hides, antlers on its hood, a green lantern in its hand."""
    s = Skin("hexer", 64, 281)
    moss, hide, bone, glow = (74, 92, 58), (104, 78, 54), (214, 202, 172), (110, 255, 120)
    robe, mantle, antler, tine, lantern = (0, 32, 10, 13, 7), (0, 53, 17, 4, 6), (36, 32, 2, 7, 2), (36, 42, 1, 4, 1), (46, 32, 4, 5, 4)
    s.box(HEAD, moss, 9, 0.2)
    s.box(BODY, hide, 9, 0.2)
    s.box(ARM, moss, 9, 0.2)
    s.box(LEG, hide, 8)
    for x, y, w, h in ((1, 2, 6, 5), (2, 7, 4, 1)):
        s.dot(HEAD, "front", x, y, bone, w=w, h=h)
    for x in (2, 5):
        s.dot(HEAD, "front", x, 3, (20, 26, 18), h=2)
        s.dot(HEAD, "front", x, 4, glow, True)
    for x in (2, 4):
        s.dot(HEAD, "front", x, 6, (60, 48, 38), h=2)
    for y in (2, 5, 8):
        s.dot(BODY, "front", 1, y, bone, w=6)
    s.rows(ARM, 9, 12, (120, 132, 96), 6)
    s.box(robe, moss, 10, 0.35)
    s.rows(robe, 8, 9, bone, 8)
    s.tear(robe, 4, 29)
    s.box(mantle, hide, 12, 0.3)
    s.rows(mantle, 3, 4, (70, 50, 36), 8)
    s.box(antler, bone, 8, 0.2)
    s.box(tine, bone, 8)
    s.box(lantern, (60, 56, 50), 6)
    for face in ("front", "back", "left", "right"):
        s.dot(lantern, face, 1, 1, glow, True, w=2, h=3)
    s.save()


def stoker():
    """A raider in a scorched hood and apron, bottles on its back and one in its hand."""
    s = Skin("stoker", 64, 292)
    skin, suit, apron, soot, fire = (152, 122, 100), (112, 74, 48), (72, 58, 52), (44, 38, 38), (255, 150, 40)
    hood, belt, pack, neck, flask = (0, 46, 9, 5, 9), (0, 32, 9, 3, 5), (28, 32, 6, 7, 3), (46, 32, 2, 3, 2), (44, 48, 3, 6, 3)
    s.box(HEAD, skin, 7, 0.12)
    s.box(BODY, suit, 8, 0.2)
    s.box(ARM, suit, 8, 0.2)
    s.box(LEG, soot, 7, 0.2)
    s.dot(BODY, "front", 1, 2, apron, w=6, h=10)
    s.dot(HEAD, "front", 0, 4, soot, w=8)
    for x in (1, 5):
        s.dot(HEAD, "front", x, 4, fire, True, w=2)
    s.dot(HEAD, "front", 1, 6, (188, 70, 40), w=6, h=2)
    s.box(hood, (170, 84, 36), 10, 0.3)
    s.rows(hood, 4, 5, soot, 6)
    s.rows(ARM, 8, 12, soot, 6)
    s.box(belt, soot, 6)
    s.dot(belt, "front", 3, 0, (206, 162, 72), w=3, h=3)
    s.box(pack, (96, 70, 44), 8, 0.2)
    s.box(neck, (92, 124, 78), 7)
    s.rows(neck, 0, 1, (196, 184, 160), 8)
    s.box(flask, (84, 116, 70), 8)
    s.rows(flask, 0, 2, fire, 10, glow=True)
    s.rows(flask, 3, 5, (206, 120, 40), 8)
    s.save()


def brewer():
    """A raider in violet with a crooked hat, stained gloves and a rack of vials."""
    s = Skin("brewer", 64, 303)
    skin, coat, dark, gold_ = (156, 130, 104), (88, 62, 116), (48, 38, 58), (206, 162, 72)
    brim, hat, rack, flask = (0, 32, 10, 1, 10), (0, 45, 6, 5, 6), (24, 45, 8, 8, 3), (48, 48, 4, 5, 4)
    s.box(HEAD, skin, 7, 0.12)
    s.box(BODY, coat, 8, 0.2)
    s.box(ARM, coat, 8, 0.15)
    s.box(LEG, dark, 7, 0.2)
    for x in (1, 5):
        s.dot(HEAD, "front", x, 3, (190, 255, 140), True, w=2, h=2)
        s.dot(HEAD, "front", x, 2, gold_, w=2)
    s.dot(HEAD, "front", 3, 3, gold_, w=2)
    s.dot(HEAD, "front", 1, 6, (206, 198, 186), w=6, h=2)
    for y in (2, 5, 8):
        s.dot(BODY, "front", 3, y, gold_, w=2)
    s.rows(ARM, 8, 12, (120, 146, 60), 14)
    s.box(brim, dark, 6)
    s.box(hat, dark, 8, 0.2)
    s.rows(hat, 4, 5, gold_, 6)
    s.box(rack, (92, 66, 44), 8, 0.2)
    for i, c in enumerate(((220, 60, 50), (90, 200, 90), (90, 140, 230), (230, 180, 60))):
        s.dot(rack, "back", i * 2, 2, c, True, h=4)
    s.box(flask, (190, 208, 218), 6)
    s.rows(flask, 2, 5, (150, 92, 206), 10, glow=True)
    s.save()


def guardian(name, seed, robe, trim, mask, light, wroth=False):
    """Who watches over the rest rooms: a floating robe, a mask with one slit, and a fan of blades behind it."""
    s = Skin(name, 64, seed)
    skirt, mantle, plate, blade, orb_ = (0, 32, 10, 13, 7), (0, 53, 17, 4, 6), (46, 32, 8, 11, 1), (36, 32, 2, 8, 1), (36, 44, 3, 3, 3)
    dark = mix(robe, (0, 0, 0), 0.5)
    s.box(HEAD, dark, 5, 0.1)
    s.box(BODY, robe, 8, 0.2)
    s.box(ARM, robe, 8, 0.15)
    s.box(LEG, dark, 5)
    for y in range(1, 11, 3):
        s.dot(BODY, "front", 3, y, trim, w=2)
        s.dot(BODY, "front", 2, y + 1, light, True)
        s.dot(BODY, "front", 5, y + 1, light, True)
    s.rows(ARM, 7, 8, trim, 8)
    s.rows(ARM, 9, 12, mask, 10)
    s.box(skirt, robe, 9, 0.6)
    for face in ("front", "back", "left", "right"):
        for x in range(1, 10, 4):
            s.dot(skirt, face, x, 0, trim, h=9)
    s.tear(skirt, 7, seed + 1)
    s.box(mantle, dark, 7, 0.1)
    s.rows(mantle, 3, 4, trim, 8)
    s.box(plate, mask, 7, 0.3)
    for y in (0, 10):
        for x in (0, 1, 6, 7):
            s.dot(plate, "front", x, y, None)
            s.dot(plate, "back", x, y, None)
    s.dot(plate, "front", 3, 2, (30, 14, 34), w=2, h=7)
    s.dot(plate, "front", 3, 3, light, True, w=2, h=5)
    if wroth:
        for i, (x, y) in enumerate(((1, 3), (2, 4), (6, 3), (5, 4), (1, 7), (6, 7), (0, 8), (7, 8))):
            s.dot(plate, "front", x, y, light, True)
    s.box(blade, trim, 10, 0.3)
    s.rows(blade, 0, 2, light, 6, glow=True)
    if wroth:
        for face, (_, _, fw, fh) in s.faces(*orb_).items():
            for y in range(fh):
                for x in range(fw):
                    s.dot(orb_, face, x, y, mix(light, (255, 255, 255), s.rnd.random() * 0.6), True)
    s.save()


def egg(name, shell, spots, mark):
    """A spawn egg in the enemy's colours."""
    rnd = random.Random(name)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            dy = (y - 8.5) / 6.6
            wide = 5.2 * math.sqrt(max(0.0, 1.0 - dy * dy)) * (1.0 + 0.16 * dy)
            d = abs(x - 7.5)
            if abs(dy) >= 1.0 or d > wide:
                continue
            c = mix(shell, (255, 255, 255), max(0.0, 0.32 - 0.05 * (x - 4) - 0.05 * (y - 3)))
            c = mix(c, (0, 0, 0), max(0.0, 0.05 * (x + y - 17)))
            if rnd.random() < 0.24:
                c = spots
            if d > wide - 1.0:
                c = mix(c, (10, 8, 12), 0.55)
            img.putpixel((x, y), c + (255,))
    for x in (5, 9):
        for i in range(2):
            img.putpixel((x + i, 8), mark + (255,))
            img.putpixel((x + i, 9), mix(mark, (0, 0, 0), 0.35) + (255,))
    save(img, "item", name + "_spawn_egg")
    write_json({"parent": "minecraft:item/generated", "textures": {"layer0": f"arcana_bestiary:item/{name}_spawn_egg"}},
               "models", "item", name + "_spawn_egg")
    write_json({"model": {"type": "minecraft:model", "model": f"arcana_bestiary:item/{name}_spawn_egg"}},
               "items", name + "_spawn_egg")


GOLD = ((168, 96, 22), (255, 226, 110), (92, 50, 12))
BLOOD = ((128, 14, 30), (255, 96, 92), (64, 6, 18))


def gold(name, lumps, metal=GOLD):
    """Shiny lumps, given as (x, y, radius)."""
    dark, bright, rim = metal
    img = Image.new("RGBA", (16, 16))
    for cx, cy, r in lumps:
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - cx, (y - cy) * 1.15)
                if d > r:
                    continue
                light = 0.55 - ((x - cx) + (y - cy)) / (2.6 * r)
                c = mix(dark, bright, light)
                if d > r - 0.9:
                    c = mix(c, rim, 0.6)
                img.putpixel((x, y), c + (255,))
        img.putpixel((int(cx - r / 3), int(cy - r / 3)), (255, 252, 224, 255))
    save(img, "item", name)
    write_json({"parent": "minecraft:item/generated", "textures": {"layer0": f"arcana_bestiary:item/{name}"}}, "models", "item", name)
    write_json({"model": {"type": "minecraft:model", "model": f"arcana_bestiary:item/{name}"}}, "items", name)


def enemies():
    shambler()
    skitterling()
    sapper()
    scattergunner()
    cinder_adept()
    bloat("blight_bloat", 61, (66, 132, 84), (34, 82, 62), (134, 240, 140), (236, 255, 190))
    bloat("caustic_bloat", 62, (150, 158, 52), (92, 96, 24), (226, 250, 96), (255, 120, 60))
    gnawer()
    duskwing()
    cinderfly()
    bloat("brood_bloat", 63, (118, 132, 58), (70, 58, 34), (214, 246, 110), (255, 214, 90))
    scorchskull()
    duskwing("gloamwing", 84, (44, 48, 72), (74, 92, 104), (26, 28, 44), (160, 255, 120))
    cinderfly("kilnwasp", 95, (118, 40, 30), (255, 150, 40), (255, 236, 150))
    squib()
    rimeskull()
    longshot()
    rattler()
    lobber()
    storm_adept()
    cragback()
    cinderfly("mirefly", 215, (46, 62, 48), (92, 150, 58), (206, 255, 130))
    thornbell()
    pyrebearer()
    gravegnaw()
    warcaller()
    mender()
    treadhulk()
    torchframe()
    frost_adept()
    worm("gritworm", 311, (196, 142, 110), (226, 190, 156), (214, 90, 90))
    worm("delveworm", 312, (142, 74, 66), (196, 142, 110), (255, 92, 60))
    worm("gorgeworm", 313, (78, 66, 104), (150, 126, 150), (255, 60, 90))
    cobbling()
    staffwraith()
    fleece("fleeceling", 343)
    fleece("flitterfleece", 344, (108, 84, 104))
    fleece("buzzfleece", 345, (178, 206, 220))
    paddler()
    wrightling()
    deepwright()
    hexer()
    stoker()
    brewer()
    guardian("keeper", 321, (36, 84, 92), (198, 164, 92), (224, 214, 190), (255, 120, 220))
    guardian("wroth_keeper", 331, (48, 20, 40), (126, 44, 58), (70, 58, 66), (255, 70, 150), True)
    egg("keeper", (36, 84, 92), (198, 164, 92), (255, 120, 220))
    egg("wroth_keeper", (48, 20, 40), (126, 44, 58), (255, 70, 150))
    egg("gritworm", (196, 142, 110), (226, 190, 156), (90, 30, 30))
    egg("delveworm", (142, 74, 66), (84, 40, 40), (238, 226, 196))
    egg("gorgeworm", (78, 66, 104), (44, 34, 64), (255, 60, 90))
    egg("cobbling", (122, 120, 128), (92, 128, 74), (255, 226, 140))
    egg("fleeceling", (232, 226, 210), (74, 62, 60), (206, 140, 140))
    egg("flitterfleece", (232, 226, 210), (108, 84, 104), (74, 62, 60))
    egg("buzzfleece", (232, 226, 210), (178, 206, 220), (74, 62, 60))
    egg("paddler", (150, 146, 140), (30, 104, 72), (232, 176, 48))
    egg("staffwraith", (176, 186, 214), (96, 104, 140), (150, 240, 255))
    egg("wrightling", (158, 116, 54), (62, 46, 36), (74, 168, 255))
    egg("hexer", (74, 92, 58), (214, 202, 172), (110, 255, 120))
    egg("stoker", (112, 74, 48), (170, 84, 36), (255, 150, 40))
    egg("brewer", (88, 62, 116), (206, 162, 72), (190, 255, 140))
    egg("warcaller", (126, 38, 36), (206, 162, 72), (255, 214, 90))
    egg("mender", (222, 226, 220), (126, 156, 128), (124, 255, 176))
    egg("treadhulk", (108, 112, 96), (124, 78, 48), (255, 70, 40))
    egg("torchframe", (92, 88, 92), (168, 44, 32), (255, 112, 28))
    egg("frost_adept", (188, 208, 224), (66, 92, 128), (90, 220, 255))
    egg("cragback", (122, 126, 132), (86, 112, 62), (120, 220, 255))
    egg("mirefly", (46, 62, 48), (92, 150, 58), (206, 255, 130))
    egg("thornbell", (84, 128, 62), (196, 54, 132), (255, 150, 214))
    egg("pyrebearer", (112, 82, 74), (48, 38, 40), (255, 206, 96))
    egg("gravegnaw", (216, 206, 180), (112, 98, 92), (196, 130, 255))
    egg("rimeskull", (176, 206, 222), (128, 188, 226), (70, 170, 255))
    egg("longshot", (108, 104, 96), (52, 48, 50), (255, 48, 36))
    egg("rattler", (122, 96, 48), (120, 126, 134), (255, 196, 84))
    egg("lobber", (72, 90, 58), (142, 104, 62), (140, 232, 120))
    egg("storm_adept", (46, 54, 104), (196, 160, 84), (232, 244, 255))
    egg("brood_bloat", (118, 132, 58), (70, 58, 34), (214, 246, 110))
    egg("scorchskull", (186, 170, 146), (62, 50, 48), (255, 104, 26))
    egg("gloamwing", (44, 48, 72), (74, 92, 104), (160, 255, 120))
    egg("kilnwasp", (118, 40, 30), (255, 150, 40), (255, 236, 150))
    egg("squib", (176, 128, 46), (150, 52, 62), (232, 140, 255))
    egg("blight_bloat", (66, 132, 84), (34, 82, 62), (134, 240, 140))
    egg("caustic_bloat", (150, 158, 52), (92, 96, 24), (226, 250, 96))
    egg("gnawer", (92, 78, 70), (190, 132, 126), (255, 70, 50))
    egg("duskwing", (70, 52, 92), (128, 66, 118), (255, 208, 84))
    egg("cinderfly", (44, 32, 34), (150, 62, 24), (255, 160, 60))
    egg("shambler", (126, 134, 104), (98, 72, 58), (226, 236, 150))
    egg("skitterling", (62, 48, 74), (134, 88, 156), (255, 92, 150))
    egg("sapper", (134, 58, 44), (190, 146, 66), (255, 226, 140))
    egg("scattergunner", (44, 86, 92), (40, 36, 44), (255, 138, 52))
    egg("cinder_adept", (52, 40, 46), (190, 70, 26), (255, 196, 84))


# ------------------------------------------------------------------------------------------------------------ being hurt
def edges(most, start, steep):
    """White that is clear in the middle and covers up to `most` in the corners. The game stretches it over the screen."""
    size = 128
    img = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            far = math.hypot((x + 0.5) / size - 0.5, (y + 0.5) / size - 0.5) / math.hypot(0.5, 0.5)
            a = max(0.0, (far - start) / (1.0 - start)) ** steep * most * 255
            # A little noise in place of the steps between two shades.
            a = int(a + random.Random(y * size + x).random())
            img.putpixel((x, y), (255, 255, 255, min(255, a)))
    return img


if __name__ == "__main__":
    save(edges(0.75, 0.15, 1.3), "misc", "hurt")
    save(edges(0.7, 0.3, 2.2), "misc", "low_health")
    shots()
    enemies()
    sizes = {"nugget": [(7.5, 11.5, 3.2)], "lump": [(5, 11, 3.6), (10.5, 11.5, 3.2), (8, 8, 3.4)],
             "heap": [(7.5, 4.5, 3.4), (4.5, 7.5, 3.8), (11, 8, 3.8), (3.5, 11.5, 3.4), (12, 11.8, 3.2), (7.8, 11, 4.2)]}
    for size, lumps in sizes.items():
        gold("gold_" + size, lumps)
        gold("blood_" + size, lumps, BLOOD)
