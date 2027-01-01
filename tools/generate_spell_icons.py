"""Draws the 16x16 spell icons for the staff screen (our own pixel art; nothing is copied from any game).

Writes staves/src/main/resources/assets/arcana_staves/textures/gui/sprites/spell/<spell id>.png, which Minecraft
stitches into its GUI sprite atlas as arcana_staves:spell/<id>. The staff screen draws each icon on a tile coloured
by the spell's type, and the loose spell item shows it too (item models and definitions are written here). Every icon gets a dark one-pixel outline so it reads on any tile colour.

    python tools/generate_spell_icons.py        (needs Pillow)
"""
import json
import math
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "staves/src/main/resources/assets/arcana_staves"
OUT = ASSETS / "textures/gui/sprites/spell"
PARTICLES = ROOT / "staves/src/main/resources/assets/arcana_staves/textures/particle"
# Hand-made icons dropped here (art/spell_icons/<spell id>.png) win over the generated ones.
CUSTOM = ROOT / "art/spell_icons"
N = 16
OUTLINE = (20, 16, 28, 255)


def rgb(h, a=255):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)


def canvas():
    return Image.new("RGBA", (N, N), (0, 0, 0, 0))


def put(img, pts, col):
    for x, y in pts:
        if 0 <= x < N and 0 <= y < N:
            img.putpixel((x, y), col)


def disc(img, cx, cy, r, col):
    put(img, [(x, y) for x in range(N) for y in range(N) if (x - cx) ** 2 + (y - cy) ** 2 <= r * r], col)


def line(img, x0, y0, x1, y1, col, w=1):
    steps = max(abs(x1 - x0), abs(y1 - y0), 1)
    for i in range(steps + 1):
        x = round(x0 + (x1 - x0) * i / steps)
        y = round(y0 + (y1 - y0) * i / steps)
        put(img, [(x + dx, y + dy) for dx in range(w) for dy in range(w)], col)


def outline(img):
    src = img.copy()
    for x in range(N):
        for y in range(N):
            if src.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < N and 0 <= ny < N and src.getpixel((nx, ny))[3] and src.getpixel((nx, ny)) != OUTLINE:
                    img.putpixel((x, y), OUTLINE)
                    break
    return img


# ---- shapes ----

def spark(img, ox=0, oy=0, s=1.0):
    """A jagged light-blue lightning spark."""
    pts = [(9, 1), (5, 7), (8, 7), (4, 14), (11, 6), (8, 6), (11, 1)]
    pts = [(ox + round(x * s), oy + round(y * s)) for x, y in pts]
    for a, b in zip(pts, pts[1:]):
        line(img, *a, *b, rgb(0x9BE4FF), 2)
    put(img, [(ox + round(8 * s), oy + round(5 * s))], rgb(0xFFFFFF))


def flame(img, ox=0, oy=0):
    """A teardrop flame: red outside, orange, yellow core."""
    for y in range(3, 15):
        half = {3: 0, 4: 1, 5: 1, 6: 2, 7: 2, 8: 3, 9: 4, 10: 4, 11: 5, 12: 5, 13: 4, 14: 3}[y]
        for x in range(8 - half, 9 + half):
            d = abs(x - 8) / max(half, 1)
            col = 0xFFE066 if (d < 0.4 and y > 8) else 0xFF8A1F if d < 0.75 else 0xD8361A
            put(img, [(ox + x - 1, oy + y)], rgb(col))
    put(img, [(ox + 9, oy + 1), (ox + 9, oy + 2)], rgb(0xD8361A))


def trigger_mark(img):
    """A small bright ring in the bottom-right corner: 'casts the next spell where it hits'."""
    for x, y in [(12, 11), (13, 11), (14, 12), (14, 13), (13, 14), (12, 14), (11, 13), (11, 12)]:
        put(img, [(x, y)], rgb(0xB8FF7A))
    put(img, [(12, 12), (13, 13)], rgb(0xFFFFFF))


def arrow_right(img, y, x0, x1, col, head=3):
    line(img, x0, y, x1, y, col)
    for i in range(1, head + 1):
        put(img, [(x1 - i, y - i), (x1 - i, y + i)], col)


ICONS = {}


def icon(fn):
    ICONS[fn.__name__] = fn
    return fn


@icon
def spark_bolt(img):
    spark(img)


@icon
def fire_bolt(img):
    flame(img)


@icon
def arcane_orb(img):
    disc(img, 7.5, 7.5, 6, rgb(0x5A2A8C))
    disc(img, 7.5, 7.5, 4.6, rgb(0x8E4BD6))
    disc(img, 6.5, 6.5, 2.4, rgb(0xC79BFF))
    put(img, [(5, 5), (6, 5), (5, 6)], rgb(0xFFFFFF))


@icon
def spark_bolt_trigger(img):
    spark(img, -1, 0, 0.92)
    trigger_mark(img)


@icon
def fire_bolt_trigger(img):
    flame(img, -2, -1)
    trigger_mark(img)


@icon
def speed_up(img):
    for ox in (2, 7):
        for i in range(5):
            put(img, [(ox + i, 3 + i), (ox + i, 12 - i), (ox + i + 1, 3 + i), (ox + i + 1, 12 - i)], rgb(0x7FF0E0))


@icon
def damage_plus(img):
    for x in range(3, 13):
        put(img, [(x, 7), (x, 8)], rgb(0xFF4A4A))
    for y in range(3, 13):
        put(img, [(7, y), (8, y)], rgb(0xFF4A4A))
    put(img, [(7, 4), (4, 7)], rgb(0xFFB0B0))


@icon
def heavy_shot(img):
    # a weight: a ring handle on a trapezoid block
    for x, y in [(6, 2), (7, 2), (8, 2), (9, 2), (5, 3), (10, 3), (5, 4), (10, 4)]:
        put(img, [(x, y)], rgb(0x9A9AA8))
    for y in range(5, 14):
        half = 3 + (y - 5) // 2
        for x in range(8 - half, 8 + half):
            put(img, [(x, y)], rgb(0x6E6E7E if x > 8 else 0x8C8C9C))
    put(img, [(6, 6), (6, 7)], rgb(0xD0D0DC))


@icon
def piercing_shot(img):
    line(img, 8, 1, 8, 14, rgb(0xC8A060), 1)  # the wall it goes through
    line(img, 7, 1, 7, 14, rgb(0x8A6A3A), 1)
    arrow_right(img, 8, 1, 14, rgb(0xE8E8F0), 3)


@icon
def reduce_spread(img):
    col = rgb(0xFFE070)
    line(img, 1, 2, 12, 7, col)
    line(img, 1, 13, 12, 8, col)
    line(img, 1, 8, 13, 8, rgb(0xFFFFFF))
    line(img, 1, 7, 13, 7, rgb(0xFFFFFF))


@icon
def extended_range(img):
    for x in (1, 4):
        put(img, [(x, 7), (x + 1, 7), (x, 8), (x + 1, 8)], rgb(0x7FB0FF))
    arrow_right(img, 7, 7, 14, rgb(0xCFE2FF), 4)
    arrow_right(img, 8, 7, 14, rgb(0xCFE2FF), 4)


def bolts(img, n):
    xs = {2: (4, 11), 3: (3, 8, 13)}[n]
    for x in xs:
        disc(img, x, 7.5, 2.2, rgb(0xFFE070))
        put(img, [(x - 1, 6)], rgb(0xFFFFFF))
        line(img, x, 11, x, 14, rgb(0xC89A30))


@icon
def double_spell(img):
    bolts(img, 2)


@icon
def triple_spell(img):
    bolts(img, 3)



def timer_mark(img):
    """A small clock in the bottom-right corner: 'casts the next spell a moment later'."""
    for x, y in [(12, 10), (13, 10), (14, 11), (14, 12), (14, 13), (13, 14), (12, 14), (11, 13), (11, 12), (11, 11)]:
        put(img, [(x, y)], rgb(0xFFD27A))
    put(img, [(12, 11), (12, 12), (13, 12)], rgb(0xFFFFFF))


@icon
def spark_bolt_timer(img):
    spark(img, -1, 0, 0.92)
    timer_mark(img)


@icon
def magic_arrow(img):
    line(img, 2, 13, 12, 3, rgb(0xDDEBFF), 1)
    line(img, 3, 13, 13, 3, rgb(0xFFFFFF), 1)
    put(img, [(13, 2), (12, 2), (14, 2), (13, 3), (13, 4), (11, 2)], rgb(0xFFFFFF))
    put(img, [(10, 3), (13, 6)], rgb(0xA8C8FF))
    for x, y in [(2, 11), (1, 12), (4, 14), (5, 13), (2, 14)]:
        put(img, [(x, y)], rgb(0x7FA8FF))


@icon
def bouncing_burst(img):
    col = rgb(0xC8FF5A)
    pts = [(1, 3), (5, 12), (9, 4), (12, 11)]
    for a, b in zip(pts, pts[1:]):
        line(img, *a, *b, rgb(0x6E9A2A))
    for x, y in pts[1:3]:
        put(img, [(x, y)], rgb(0xFFFFFF))
    disc(img, 12.5, 11, 2.2, col)
    put(img, [(12, 10)], rgb(0xFFFFFF))


@icon
def bomb(img):
    disc(img, 7, 9, 5, rgb(0x2E2E3A))
    disc(img, 6, 8, 3, rgb(0x4A4A5C))
    put(img, [(5, 7), (5, 6)], rgb(0x8A8AA0))
    line(img, 9, 4, 11, 2, rgb(0xB08850))
    put(img, [(12, 1), (13, 2), (12, 2)], rgb(0xFFB040))
    put(img, [(13, 1)], rgb(0xFFF0A0))


@icon
def chainsaw(img):
    for x in range(2, 14):
        put(img, [(x, 6), (x, 9)], rgb(0xB8BCC8))
        put(img, [(x, 7), (x, 8)], rgb(0x7A7E8A))
    for x in range(2, 14, 2):
        put(img, [(x, 5), (x + 1, 10)], rgb(0xFFFFFF))
    for x in range(0, 3):
        put(img, [(x, 6), (x, 7), (x, 8), (x, 9)], rgb(0xD84A2A))
    put(img, [(14, 7), (14, 8)], rgb(0xB8BCC8))


@icon
def digging_bolt(img):
    for y in range(9, 15):
        for x in range(0, 16):
            if (x + y) % 5:
                put(img, [(x, y)], rgb(0x8A6A3A if (x * 3 + y) % 7 else 0x6A4E2A))
    disc(img, 8, 10, 2.6, (0, 0, 0, 0))
    line(img, 8, 1, 8, 8, rgb(0xE8C890), 2)
    put(img, [(7, 9), (8, 9), (9, 9)], rgb(0xFFF0C0))
    for x, y in [(4, 7), (12, 6), (5, 5), (11, 8)]:
        put(img, [(x, y)], rgb(0xB08850))


@icon
def teleport_bolt(img):
    disc(img, 8, 8, 6, rgb(0x3A1A6A))
    disc(img, 8, 8, 4.6, rgb(0x6A3AC0))
    disc(img, 8, 8, 3, rgb(0x9B5CFF))
    disc(img, 8, 8, 1.5, rgb(0x1A0A30))
    put(img, [(3, 5), (12, 11), (5, 12), (11, 3)], rgb(0xE0C8FF))


@icon
def bounce(img):
    line(img, 0, 13, 15, 13, rgb(0x8A6A3A))
    pts = [(1, 2), (6, 12), (11, 4)]
    for a, b in zip(pts, pts[1:]):
        line(img, *a, *b, rgb(0xC8FF5A))
    put(img, [(6, 12)], rgb(0xFFFFFF))
    arrow_right(img, 4, 11, 14, rgb(0xC8FF5A), 2)


@icon
def homing(img):
    for x, y in [(11, 2), (12, 3), (13, 4), (13, 5), (12, 6), (11, 7), (10, 6), (9, 5), (9, 4), (10, 3)]:
        put(img, [(x, y)], rgb(0xFF6A6A))
    put(img, [(11, 4), (11, 5)], rgb(0xFFFFFF))
    pts = [(1, 14), (2, 10), (5, 8), (8, 6)]
    for a, b in zip(pts, pts[1:]):
        line(img, *a, *b, rgb(0x9BE4FF))
    put(img, [(8, 6), (9, 6)], rgb(0xFFFFFF))


@icon
def accelerating_shot(img):
    for i, col in enumerate((0x3A6A8A, 0x4F95B8, 0x6CC4E6, 0x9BE4FF)):
        x = 1 + i * 3
        line(img, x, 7, x + i, 7, rgb(col))
        line(img, x, 8, x + i, 8, rgb(col))
    for i in range(4):
        put(img, [(12 + i // 2, 4 + i), (12 + i // 2, 11 - i)], rgb(0xFFFFFF))


@icon
def explosive_projectile(img):
    pts = [(8, 1), (9, 5), (13, 3), (11, 7), (15, 8), (11, 9), (13, 13), (9, 11), (8, 15), (7, 11), (3, 13),
           (5, 9), (1, 8), (5, 7), (3, 3), (7, 5)]
    for a, b in zip(pts, pts[1:] + pts[:1]):
        line(img, *a, *b, rgb(0xFF7A2A))
    disc(img, 8, 8, 3, rgb(0xFFC040))
    disc(img, 8, 8, 1.5, rgb(0xFFF4C0))


@icon
def critical_plus(img):
    for x, y in [(8, 1), (8, 2), (8, 3), (8, 13), (8, 14), (1, 8), (2, 8), (3, 8), (13, 8), (14, 8),
                 (3, 3), (4, 4), (12, 12), (11, 11), (12, 3), (11, 4), (3, 12), (4, 11)]:
        put(img, [(x, y)], rgb(0xFFE070))
    disc(img, 8, 8, 2.6, rgb(0xFF4A4A))
    put(img, [(7, 7)], rgb(0xFFFFFF))


@icon
def fire_trail(img):
    for i, (x, y) in enumerate([(2, 12), (5, 11), (8, 10), (11, 9)]):
        put(img, [(x, y), (x, y - 1), (x + 1, y)], rgb(0xFF8A1F if i % 2 else 0xD8361A))
        put(img, [(x, y - 2)], rgb(0xFFE066))
    disc(img, 13, 6, 2, rgb(0xFFE070))
    put(img, [(13, 5)], rgb(0xFFFFFF))
    line(img, 0, 14, 15, 14, rgb(0x6A4E2A))


@icon
def add_trigger(img):
    for x in range(2, 9):
        put(img, [(x, 5), (x, 6)], rgb(0xB8FF7A))
    for y in range(2, 10):
        put(img, [(5, y), (6, y)], rgb(0xB8FF7A))
    trigger_mark(img)


@icon
def add_timer(img):
    for x in range(2, 9):
        put(img, [(x, 5), (x, 6)], rgb(0xFFD27A))
    for y in range(2, 10):
        put(img, [(5, y), (6, y)], rgb(0xFFD27A))
    timer_mark(img)


@icon
def add_mana(img):
    for y in range(3, 14):
        half = {3: 0, 4: 1, 5: 1, 6: 2, 7: 3, 8: 3, 9: 4, 10: 4, 11: 4, 12: 3, 13: 2}[y]
        for x in range(8 - half, 9 + half):
            put(img, [(x - 1, y)], rgb(0x3A7BFF if x > 8 else 0x6FA8FF))
    put(img, [(6, 8), (6, 9)], rgb(0xD8E8FF))
    for x, y in [(12, 2), (12, 3), (12, 4), (11, 3), (13, 3)]:
        put(img, [(x, y)], rgb(0xFFFFFF))


def fan(img, n):
    angles = {2: (-0.35, 0.35), 3: (-0.5, 0.0, 0.5)}[n]
    import math
    for a in angles:
        x = 2 + 11 * math.cos(a)
        y = 8 + 11 * math.sin(a)
        line(img, 2, 8, round(x * 0.85), round(y * 0.85 + 8 * 0.15), rgb(0xC89A30))
        disc(img, round(x * 0.85), round(y * 0.85 + 8 * 0.15), 1.6, rgb(0xFFE070))


@icon
def quadruple_spell(img):
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)):
        disc(img, x, y, 2.2, rgb(0xFFE070))
        put(img, [(x - 1, y - 1)], rgb(0xFFFFFF))


@icon
def double_scatter(img):
    fan(img, 2)


@icon
def triple_scatter(img):
    fan(img, 3)


# ---- more projectiles ----

def variant(name, base, *marks):
    """An icon that is another one with a mark in its bottom-right corner (a trigger, a timer...)."""
    def draw(img):
        base(img)
        for x in range(10, N):
            for y in range(9, N):
                img.putpixel((x, y), (0, 0, 0, 0))
        for mark in marks:
            mark(img)
    ICONS[name] = draw


def end_mark(img):
    """A small red cross in the bottom-right corner: 'casts the next spell where it ends'."""
    for i in range(4):
        put(img, [(11 + i, 11 + i), (14 - i, 11 + i)], rgb(0xFF8A7A))


def twin_mark(img):
    trigger_mark(img)
    put(img, [(14, 9), (15, 10)], rgb(0xB8FF7A))
    put(img, [(9, 14), (10, 15)], rgb(0xB8FF7A))


variant("spark_bolt_twin", spark_bolt, twin_mark)
variant("magic_arrow_trigger", magic_arrow, trigger_mark)
variant("magic_arrow_timer", magic_arrow, timer_mark)
variant("arcane_orb_trigger", arcane_orb, trigger_mark)
variant("arcane_orb_timer", arcane_orb, timer_mark)


@icon
def hammer_bolt(img):
    line(img, 1, 13, 6, 8, rgb(0xB8792E), 2)
    disc(img, 9.5, 5.5, 4.4, rgb(0xE59A3C))
    disc(img, 9.8, 5.2, 3, rgb(0xFFC46A))
    disc(img, 10.2, 4.6, 1.4, rgb(0xFFF3D6))


variant("hammer_bolt_trigger", hammer_bolt, trigger_mark)
variant("hammer_bolt_timer", hammer_bolt, timer_mark)


def crackles(img, sparks):
    for x, y, r in sparks:
        for d in range(1, r + 1):
            put(img, [(x + d, y), (x - d, y), (x, y + d), (x, y - d)], rgb(0xFFE84D if d < r else 0xD89A20))
        put(img, [(x, y)], rgb(0xFFFFFF))


@icon
def crackle(img):
    crackles(img, [(8, 7, 3), (4, 12, 1), (12, 3, 1)])


@icon
def big_crackle(img):
    crackles(img, [(7, 8, 4), (12, 3, 2), (3, 3, 1), (13, 12, 1)])


@icon
def wild_crackle(img):
    crackles(img, [(7, 8, 6), (12, 3, 2), (2, 2, 1), (13, 13, 2), (3, 13, 1)])


variant("crackle_timer", crackle, timer_mark)
variant("big_crackle_timer", big_crackle, timer_mark)
variant("wild_crackle_timer", wild_crackle, timer_mark)


@icon
def drift_bubble(img):
    import math
    for cx, cy, r in ((7, 8, 5), (13, 3, 1.6)):
        for i in range(48):
            a = math.tau * i / 48
            put(img, [(round(cx + r * math.cos(a)), round(cy + r * math.sin(a)))], rgb(0x7FF0E4))
    disc(img, 7, 8, 4, rgb(0x2E8C94))
    put(img, [(5, 5), (6, 5), (4, 6), (5, 6)], rgb(0xFFFFFF))


variant("drift_bubble_trigger", drift_bubble, trigger_mark)


@icon
def skipping_orb(img):
    for x, y in [(1, 8), (2, 10), (3, 12), (4, 13), (5, 12), (6, 10)]:
        put(img, [(x, y)], rgb(0x2E9A5E))
    disc(img, 9.5, 6, 4.4, rgb(0x1E8A50))
    disc(img, 9.5, 6, 3.2, rgb(0x46F09A))
    put(img, [(8, 4), (9, 4), (8, 5)], rgb(0xFFFFFF))


variant("skipping_orb_timer", skipping_orb, timer_mark)


@icon
def splinter_volley(img):
    for y1 in (2, 8, 13):
        line(img, 3, 8, 13, y1, rgb(0x9A6AC8))
        put(img, [(12, round(8 + (y1 - 8) * 0.9)), (13, y1), (14, y1)], rgb(0xFFFFFF))
    disc(img, 2.5, 8, 1.6, rgb(0xE6B8FF))


@icon
def gust(img):
    for y, x0, x1 in ((4, 3, 11), (8, 1, 13), (12, 4, 10)):
        line(img, x0, y, x1, y, rgb(0xDDE8EE))
        put(img, [(x1 + 1, y - 1), (x1 + 1, y - 2), (x1, y - 3), (x1 - 1, y - 2)], rgb(0xA8C4D2))


@icon
def quarrel(img):
    line(img, 3, 12, 11, 4, rgb(0xB08850), 1)
    put(img, [(13, 2), (12, 2), (13, 3), (12, 3), (11, 3), (12, 4), (11, 2), (13, 4)], rgb(0xC8CCD8))
    put(img, [(2, 10), (3, 11), (1, 11), (4, 13), (5, 12), (4, 14)], rgb(0xE8E8F0))


@icon
def sun_lance(img):
    line(img, 1, 14, 10, 5, rgb(0xD8A830), 2)
    line(img, 2, 13, 13, 2, rgb(0xFFF0A0), 1)
    put(img, [(14, 1), (13, 1), (14, 2), (12, 2), (13, 3), (11, 2), (13, 4)], rgb(0xFFFFFF))
    put(img, [(8, 3), (12, 7), (9, 2), (13, 6)], rgb(0xFFD860))


@icon
def drifting_seed(img):
    disc(img, 8, 11, 2.2, rgb(0x9A5A3A))
    line(img, 8, 5, 8, 9, rgb(0xE8D0C0))
    for x, y in [(8, 2), (5, 3), (11, 3), (3, 5), (13, 5), (6, 4), (10, 4), (7, 3), (9, 3)]:
        put(img, [(x, y)], rgb(0xFF9CCB))
    put(img, [(8, 1), (3, 4), (13, 4)], rgb(0xFFFFFF))


# Second batch: things that lie, fall and go off.

@icon
def blast_stick(img):
    line(img, 4, 12, 9, 7, rgb(0xA81E1E), 3)
    line(img, 4, 11, 9, 6, rgb(0xE8483A), 1)
    line(img, 10, 5, 12, 3, rgb(0xC8B088))
    put(img, [(13, 2), (13, 3), (14, 2), (12, 2), (13, 1)], rgb(0xFFE070))


@icon
def glimmer_charge(img):
    disc(img, 8, 9, 4, rgb(0x7A2E9A))
    disc(img, 8, 9, 2.8, rgb(0xE07CFF))
    for x, y in [(2, 3), (13, 3), (3, 13), (13, 13), (8, 1), (1, 8), (14, 8)]:
        put(img, [(x, y)], rgb(0xFFE6FF))
    put(img, [(7, 8), (8, 7)], rgb(0xFFFFFF))


def crystal(img, dark, mid, light):
    for y in range(3, 14):
        half = min(y - 2, 4, 14 - y)
        for x in range(8 - half, 8 + half):
            put(img, [(x, y)], rgb(light if x < 7 else mid if x < 10 else dark))
    line(img, 7, 3, 7, 12, rgb(0xFFFFFF))


@icon
def pressure_crystal(img):
    crystal(img, 0x1E7A9A, 0x3CC0E0, 0x9AF0FF)
    put(img, [(1, 14), (2, 13), (3, 14), (12, 14), (13, 13), (14, 14)], rgb(0xFF5A4A))


@icon
def sleeping_crystal(img):
    crystal(img, 0x4A2E8A, 0x7E55D0, 0xBFA0FF)
    put(img, [(12, 1), (13, 1), (14, 1), (13, 2), (12, 3), (13, 3), (14, 3)], rgb(0xFFFFFF))


variant("pressure_crystal_end", pressure_crystal, end_mark)
variant("sleeping_crystal_end", sleeping_crystal, end_mark)


@icon
def wake_up_call(img):
    disc(img, 8, 7, 3.4, rgb(0xD89A20))
    disc(img, 7.6, 6.4, 2.2, rgb(0xFFE070))
    line(img, 4, 11, 12, 11, rgb(0xD89A20))
    put(img, [(8, 13), (7, 13), (8, 2), (7, 2)], rgb(0xFFF3C0))
    for x, s in ((2, 1), (13, -1)):
        put(img, [(x, 5), (x - s, 6), (x - s, 7), (x, 8)], rgb(0xFFFFFF))


def comet_icon(name, r):
    def draw(img):
        line(img, 1, 14, 9, 6, rgb(0x9A3A1E), max(1, round(r)))
        line(img, 2, 13, 9, 6, rgb(0xFF8A3A), 1)
        disc(img, 10.5, 5, r, rgb(0xE8602A))
        disc(img, 10.8, 4.7, r * 0.6, rgb(0xFFE0A0))
    ICONS[name] = draw


comet_icon("comet_dart", 2.2)
comet_icon("comet", 3.3)
comet_icon("great_comet", 4.6)


@icon
def great_fire_bolt(img):
    disc(img, 8, 8, 5.6, rgb(0xA82A14))
    disc(img, 8, 8.5, 4.4, rgb(0xFF7A1E))
    disc(img, 8, 9, 2.4, rgb(0xFFE070))
    put(img, [(8, 1), (5, 2), (11, 2), (13, 4), (3, 4)], rgb(0xFF7A1E))


@icon
def vast_fire_bolt(img):
    great_fire_bolt(img)
    for x, y in [(1, 8), (14, 8), (2, 12), (13, 12), (8, 14), (2, 2), (13, 2)]:
        put(img, [(x, y), (x, y - 1)], rgb(0xFFB03A))


@icon
def ember_drop(img):
    line(img, 8, 1, 8, 6, rgb(0xFF9A3A))
    disc(img, 8, 10, 4, rgb(0xC83A1A))
    disc(img, 8, 10.5, 2.4, rgb(0xFFC04A))
    put(img, [(5, 2), (5, 3), (11, 3), (11, 4)], rgb(0xC83A1A))


@icon
def rising_flame(img):
    flame(img, 0, -1)
    put(img, [(2, 6), (1, 7), (3, 7), (13, 6), (12, 7), (14, 7)], rgb(0xFFFFFF))
    put(img, [(2, 7), (2, 8), (2, 9), (13, 7), (13, 8), (13, 9)], rgb(0xFFFFFF))


@icon
def ember_flask(img):
    disc(img, 8, 10, 4.4, rgb(0x7A8A9A))
    disc(img, 8, 10.4, 3.4, rgb(0xE8501E))
    disc(img, 8, 11, 1.8, rgb(0xFFD060))
    line(img, 7, 3, 7, 6, rgb(0xAFC0CC), 2)
    line(img, 6, 2, 9, 2, rgb(0x8A5A3A))


@icon
def falling_star(img):
    for d in (0, 3, 6):
        line(img, 8 + d, 1, 5 + d // 2, 7, rgb(0xFF8A3A))
    disc(img, 6, 10, 4.4, rgb(0x5A2A1E))
    disc(img, 6, 10, 3.2, rgb(0xC84A1E))
    put(img, [(5, 9), (7, 11), (4, 11), (7, 8)], rgb(0xFFD060))


@icon
def hallowed_bomb(img):
    disc(img, 8, 9, 5, rgb(0xB89A3A))
    disc(img, 8, 9, 4, rgb(0xFFF0B0))
    line(img, 8, 6, 8, 12, rgb(0xC8962A))
    line(img, 6, 8, 10, 8, rgb(0xC8962A))
    put(img, [(6, 1), (7, 1), (8, 1), (9, 1), (5, 2), (10, 2), (6, 3), (7, 3), (8, 3), (9, 3)], rgb(0xFFFFFF))


@icon
def cataclysm(img):
    line(img, 8, 8, 8, 13, rgb(0xC8602A), 3)
    disc(img, 8, 5.5, 4.6, rgb(0xA82A14))
    disc(img, 8, 5, 3.4, rgb(0xFF9A3A))
    disc(img, 8, 4.4, 1.8, rgb(0xFFF3C0))
    line(img, 3, 14, 13, 14, rgb(0xFFC04A))


# Third batch: pulls and pushes, discs, lightning, rays, and bolts that do something else on a hit.

def ring(img, cx, cy, r, col, steps=48):
    import math
    for i in range(steps):
        a = math.tau * i / steps
        put(img, [(round(cx + r * math.cos(a)), round(cy + r * math.sin(a)))], rgb(col))


def swirl(img, colour, core):
    import math
    for arm in range(3):
        for i in range(14):
            a = math.tau * arm / 3 + i * 0.22
            r = 3 + i * 0.3
            put(img, [(round(7.5 + r * math.cos(a)), round(7.5 + r * math.sin(a)))], rgb(colour))
    disc(img, 7.5, 7.5, 3, rgb(core))


@icon
def hungry_void(img):
    swirl(img, 0x8A5CFF, 0x1A0A3A)
    ring(img, 7.5, 7.5, 3.4, 0xC8A8FF)


variant("hungry_void_end", hungry_void, end_mark)


@icon
def overflowing_star(img):
    swirl(img, 0xA8C8FF, 0xFFFFFF)
    for x, y in [(7, 0), (0, 7), (15, 8), (8, 15)]:
        put(img, [(x, y)], rgb(0xFFFFFF))


def saw(img, r, teeth):
    import math
    for i in range(teeth):
        a = math.tau * i / teeth
        line(img, round(7.5 + (r - 1) * math.cos(a)), round(7.5 + (r - 1) * math.sin(a)),
             round(7.5 + (r + 1.3) * math.cos(a + 0.25)), round(7.5 + (r + 1.3) * math.sin(a + 0.25)), rgb(0xE8EEF4))
    disc(img, 7.5, 7.5, r, rgb(0x8A98A8))
    disc(img, 7.5, 7.5, r - 1.2, rgb(0xC8D4E0))
    disc(img, 7.5, 7.5, 1, rgb(0x3A4450))


@icon
def saw_disc(img):
    saw(img, 3.2, 6)


@icon
def great_saw_disc(img):
    saw(img, 4.6, 8)


@icon
def vast_saw_disc(img):
    saw(img, 5.8, 10)
    put(img, [(6, 7), (7, 6), (8, 9), (9, 8)], rgb(0xFF5A4A))


@icon
def swelling_orb(img):
    ring(img, 7.5, 7.5, 6.6, 0x2E9A86)
    ring(img, 7.5, 7.5, 4.6, 0x46C8AC)
    disc(img, 7.5, 7.5, 2.6, rgb(0x8AFFE0))


@icon
def hexed_orb(img):
    disc(img, 7.5, 8, 5, rgb(0x5A1A7A))
    disc(img, 7.5, 8, 3.8, rgb(0xB03AE0))
    line(img, 5, 8, 10, 8, rgb(0x1A0A2A), 2)
    put(img, [(7, 7), (8, 7), (7, 8), (8, 8), (7, 9), (8, 9)], rgb(0xC8FF5A))


@icon
def whirling_orb(img):
    disc(img, 7.5, 7.5, 2.6, rgb(0xD88CFF))
    for sx in (1, -1):
        for x, y in [(4, 0), (5, 1), (6, 3), (5, 5), (3, 6)]:
            put(img, [(round(7.5 + sx * x), round(7.5 + sx * y))], rgb(0xF0C8FF))


@icon
def held_light(img):
    disc(img, 7.5, 7.5, 2.4, rgb(0xFFFFFF))
    for x, y in [(7, 1), (7, 2), (7, 13), (7, 12), (1, 7), (2, 7), (13, 7), (12, 7), (3, 3), (11, 3), (3, 11), (11, 11)]:
        put(img, [(x, y)], rgb(0xFFE88A))
    ring(img, 7.5, 7.5, 3.8, 0xFFF3C0)


@icon
def dawn_lance(img):
    line(img, 1, 14, 11, 4, rgb(0xC8962A), 2)
    line(img, 2, 13, 13, 2, rgb(0xFFFFFF))
    put(img, [(14, 1), (12, 1), (14, 3), (11, 2), (13, 4), (12, 3)], rgb(0xFFF6C0))
    line(img, 3, 8, 7, 12, rgb(0xFFD860))


@icon
def burr_pod(img):
    for x, y in [(7, 1), (7, 14), (1, 7), (14, 7), (3, 3), (12, 3), (3, 12), (12, 12)]:
        line(img, 7, 7, x, y, rgb(0xFF9CCB))
    disc(img, 7.5, 7.5, 3.8, rgb(0x7A3A4A))
    disc(img, 7, 7, 2.2, rgb(0xC86A7A))


@icon
def blazing_ball(img):
    disc(img, 7.5, 8, 6, rgb(0xC83A14))
    disc(img, 7.5, 8, 4.6, rgb(0xFF9A2E))
    for x, y in [(5, 6), (6, 6), (9, 8), (10, 9), (6, 11), (9, 5)]:
        put(img, [(x, y)], rgb(0xFFE890))


@icon
def rime_ball(img):
    disc(img, 7.5, 8, 6, rgb(0x3A8AB8))
    disc(img, 7.5, 8, 4.6, rgb(0x9AE0FF))
    line(img, 7, 5, 7, 11, rgb(0xFFFFFF))
    line(img, 4, 8, 10, 8, rgb(0xFFFFFF))


@icon
def storm_ball(img):
    disc(img, 7.5, 8, 6, rgb(0x2A3A9A))
    disc(img, 7.5, 8, 4.8, rgb(0x5A7AE8))
    put(img, [(8, 4), (7, 5), (7, 6), (6, 7), (7, 7), (8, 7), (9, 7), (8, 8), (8, 9), (7, 10), (7, 11)], rgb(0xFFFFFF))


def strike(img, pts, colour):
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        line(img, x0, y0, x1, y1, rgb(colour), 2)
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        line(img, x0, y0, x1, y1, rgb(0xFFFFFF), 1)


@icon
def thunder_strike(img):
    strike(img, [(1, 13), (6, 10), (6, 7), (11, 5), (14, 1)], 0x5A8AFF)
    put(img, [(12, 7), (13, 8), (4, 6), (3, 5)], rgb(0x8CB8FF))


@icon
def loose_lightning(img):
    for x, y in ((4, 4), (11, 6), (6, 11)):
        disc(img, x, y, 2.4, rgb(0x5A8AFF))
        disc(img, x, y, 1.2, rgb(0xFFFFFF))
    put(img, [(8, 5), (7, 4), (9, 9), (8, 10), (4, 8), (5, 7), (14, 3), (13, 12), (1, 10)], rgb(0x8CB8FF))


@icon
def light_ray(img):
    line(img, 1, 14, 14, 1, rgb(0xE83A5A), 2)
    line(img, 1, 14, 14, 1, rgb(0xFFD0D8), 1)


@icon
def great_light_ray(img):
    line(img, 1, 14, 14, 1, rgb(0xC82A4A), 5)
    line(img, 1, 14, 14, 1, rgb(0xFF6A8A), 3)
    line(img, 1, 14, 14, 1, rgb(0xFFFFFF), 1)


@icon
def light_chisel(img):
    line(img, 3, 12, 6, 9, rgb(0x8A6A4A), 3)
    line(img, 7, 8, 12, 3, rgb(0xFF6A8A), 2)
    line(img, 7, 8, 13, 2, rgb(0xFFFFFF))


variant("light_chisel_timer", light_chisel, timer_mark)


@icon
def rock_breaker(img):
    disc(img, 8, 9, 5, rgb(0x6A6460))
    disc(img, 7.5, 8.5, 3.8, rgb(0x9A928A))
    for a, b in (((8, 4), (7, 7)), ((7, 7), (10, 9)), ((10, 9), (8, 13)), ((7, 7), (3, 8))):
        line(img, *a, *b, rgb(0x2A2422))
    put(img, [(2, 2), (13, 2), (14, 5), (1, 13), (14, 13)], rgb(0xC8BEB4))


@icon
def leaping_bolt(img):
    pts = [(2, 12), (5, 4), (9, 10), (13, 3)]
    for a, b in zip(pts, pts[1:]):
        line(img, *a, *b, rgb(0x4AB8E0))
    for x, y in pts:
        disc(img, x, y, 1.5, rgb(0xD8FBFF))


def mark_icon(name, w):
    def draw(img):
        line(img, 7, 2, 7, 13, rgb(0xC82A3A), w)
        line(img, 3, 6, 12, 6, rgb(0xC82A3A), w)
        line(img, 7, 3, 7, 12, rgb(0xFFB0B8), max(1, w - 2))
        line(img, 4, 6, 11, 6, rgb(0xFFB0B8), max(1, w - 2))
    ICONS[name] = draw


mark_icon("grave_mark", 2)
mark_icon("great_grave_mark", 4)


@icon
def rime_gaze(img):
    disc(img, 3.5, 7.5, 2.8, rgb(0xE8FBFF))
    disc(img, 4, 7.5, 1.2, rgb(0x2A6A9A))
    for y in (2, 5, 10, 13):
        line(img, 7, 7 + (y > 7), 14, y, rgb(0x8AD8FF))
    line(img, 7, 7, 14, 7, rgb(0xFFFFFF))


def plus(img, cx, cy, r, w, col):
    line(img, cx - r, cy, cx + r, cy, rgb(col), w)
    line(img, cx, cy - r, cx, cy + r, rgb(col), w)


@icon
def mending_bolt(img):
    line(img, 1, 14, 6, 9, rgb(0x2E9A4A), 2)
    plus(img, 9, 6, 4, 3, 0x46D868)
    plus(img, 9, 6, 3, 1, 0xE8FFE8)


@icon
def bitter_mending(img):
    line(img, 1, 14, 6, 9, rgb(0x6A8A1A), 2)
    plus(img, 9, 6, 4, 3, 0xA8D83A)
    plus(img, 9, 6, 3, 1, 0x5A1A7A)


@icon
def grapple_bolt(img):
    line(img, 1, 14, 8, 7, rgb(0xB08850))
    put(img, [(3, 13), (5, 11), (7, 9)], rgb(0xE8D0A0))
    line(img, 8, 7, 12, 3, rgb(0xC8D0D8), 2)
    put(img, [(13, 2), (13, 3), (13, 4), (13, 5), (12, 6), (11, 2), (10, 2), (9, 3), (12, 2)], rgb(0xE8EEF4))


@icon
def trading_bolt(img):
    arrow_right(img, 5, 2, 13, rgb(0xC8A8FF))
    line(img, 3, 11, 13, 11, rgb(0x7ACBFF))
    for d in range(1, 4):
        put(img, [(2 + d, 11 - d), (2 + d, 11 + d)], rgb(0x7ACBFF))


@icon
def short_hop(img):
    ring(img, 3.5, 11, 2.4, 0x7A4AE0)
    disc(img, 12, 5, 2.2, rgb(0xC8A8FF))
    for x, y in [(4, 7), (5, 5), (7, 3), (9, 3)]:
        put(img, [(x, y)], rgb(0xFFFFFF))


@icon
def way_back(img):
    import math
    for i in range(30):
        a = -0.4 + i * 0.17
        put(img, [(round(7.5 + 5 * math.cos(a)), round(8 + 5 * math.sin(a)))], rgb(0x9B5CFF))
    put(img, [(12, 3), (12, 4), (12, 5), (12, 6), (11, 6), (10, 6), (9, 6)], rgb(0xE0D0FF))
    disc(img, 7.5, 8, 1.4, rgb(0xFFFFFF))


@icon
def fetching_bolt(img):
    disc(img, 12, 4, 2, rgb(0xC8A8FF))
    line(img, 9, 7, 3, 13, rgb(0x9B5CFF), 2)
    put(img, [(2, 9), (2, 10), (2, 11), (2, 12), (2, 13), (3, 13), (4, 13), (5, 13), (6, 13)], rgb(0xFFFFFF))


# Fourth batch: fields, blasts, casting from elsewhere.

def field(name, colour, inner, inside):
    """A dome of dots with what it does inside."""
    def draw(img):
        ring(img, 7.5, 7.5, 6.8, colour, 22)
        ring(img, 7.5, 7.5, 5.4, inner, 14)
        inside(img)
    ICONS[name] = draw


def flake(img):
    for x0, y0, x1, y1 in ((7, 4, 7, 11), (4, 7, 11, 7), (5, 5, 10, 10), (10, 5, 5, 10)):
        line(img, x0, y0, x1, y1, rgb(0xE8FBFF))


def fury(img):
    for x, y in ((5, 5), (6, 6), (10, 5), (9, 6)):
        put(img, [(x, y)], rgb(0xFFF0C0))
    put(img, [(5, 7), (10, 7)], rgb(0xFFFFFF))
    line(img, 5, 10, 10, 10, rgb(0xFFF0C0))
    put(img, [(5, 11), (10, 11), (7, 9), (8, 9)], rgb(0xFFF0C0))


def small_strike(img):
    strike(img, [(9, 3), (6, 7), (9, 8), (6, 12)], 0x5A8AFF)


def rising(img):
    for x, y in ((5, 8), (9, 5)):
        line(img, x, y, x, y + 5, rgb(0xFFFFFF))
        put(img, [(x - 1, y + 1), (x + 1, y + 1)], rgb(0xFFFFFF))


def stray(img):
    disc(img, 5, 9, 1.6, rgb(0x7A4AE0))
    disc(img, 10, 5, 1.6, rgb(0xE0D0FF))
    put(img, [(7, 8), (8, 7)], rgb(0xFFFFFF))


field("rime_field", 0x7AC8F0, 0x3A7AA8, flake)
field("mending_field", 0x5AE07A, 0x2E8A46, lambda img: (plus(img, 7, 7, 3, 3, 0x46D868), plus(img, 7, 7, 2, 1, 0xE8FFE8)))
field("storm_field", 0x8CB8FF, 0x3A5AC8, small_strike)
def sheep(img, col=0xF4EEDC):
    disc(img, 7.5, 7, 2.7, rgb(col))
    put(img, [(10, 6), (11, 6), (10, 7), (11, 7), (6, 10), (9, 10), (6, 11), (9, 11)], rgb(0x4A3E3C))


def shifting(img):
    sheep(img, 0xB8F0C8)
    line(img, 4, 4, 11, 11, rgb(0xFF8AE0))
    put(img, [(4, 11), (11, 3), (12, 9), (3, 6)], rgb(0xFFE0FF))


field("fleece_field", 0xFF9AE0, 0x9A3A8A, sheep)
field("shifting_field", 0xFF9AE0, 0x3A8A6A, shifting)
field("fury_field", 0xFF5A4A, 0x8A1E1E, fury)
field("lifting_field", 0xD8F0FF, 0x8AA8C0, rising)
field("stray_field", 0x9B5CFF, 0x5A2AB8, stray)


@icon
def gathering(img):
    disc(img, 7.5, 7.5, 2.2, rgb(0xE0D0FF))
    for sx in (-1, 1):
        for sy in (-1, 1):
            x, y = 7.5 + 6 * sx, 7.5 + 6 * sy
            line(img, round(x), round(y), round(7.5 + 3 * sx), round(7.5 + 3 * sy), rgb(0x8A5CFF))
            put(img, [(round(7.5 + 3 * sx), round(7.5 + 5 * sy)), (round(7.5 + 5 * sx), round(7.5 + 3 * sy))], rgb(0x8A5CFF))


@icon
def violet_barrage(img):
    for x, y, r in ((4, 5, 2.6), (11, 4, 1.8), (10, 11, 3), (4, 12, 1.6)):
        disc(img, x, y, r, rgb(0xA83AD8))
        disc(img, x, y, r * 0.5, rgb(0xFFD8FF))


@icon
def thunderhead(img):
    for x, y, r in ((4, 5, 2.6), (8, 4, 3.2), (12, 5, 2.4)):
        disc(img, x, y, r, rgb(0x7A8AA8))
    line(img, 3, 6, 13, 6, rgb(0x5A6888), 2)
    strike(img, [(8, 8), (6, 11), (9, 11), (7, 14)], 0x5A8AFF)


@icon
def falling_sky(img):
    for x, y in ((3, 8), (8, 11), (13, 6)):
        line(img, x + 2, y - 5, x, y, rgb(0xFF9A3A))
        disc(img, x, y, 1.9, rgb(0xC84A1E))
        put(img, [(x, y)], rgb(0xFFE070))
    line(img, 1, 15, 14, 15, rgb(0x8A5A3A))


def burst(name, dark, mid, light):
    def draw(img):
        for x, y in ((7, 0), (7, 15), (0, 7), (15, 7), (2, 2), (13, 2), (2, 13), (13, 13)):
            line(img, 7, 7, x, y, rgb(mid))
        disc(img, 7.5, 7.5, 4.4, rgb(dark))
        disc(img, 7.5, 7.5, 3.2, rgb(mid))
        disc(img, 7.5, 7.5, 1.7, rgb(light))
    ICONS[name] = draw


burst("plain_burst", 0x6A5A50, 0xD8903A, 0xFFF0C0)
burst("pale_burst", 0xB8A86A, 0xFFF0B0, 0xFFFFFF)
burst("flame_burst", 0xA82A14, 0xFF7A1E, 0xFFE070)
burst("thunder_burst", 0x2A3A9A, 0x6A9AFF, 0xFFFFFF)


@icon
def loose_earth(img):
    for x, y in ((3, 2), (8, 3), (12, 2), (5, 7), (10, 8), (7, 12)):
        disc(img, x, y, 1.8, rgb(0x7A5A3A))
        put(img, [(x, y), (x - 1, y - 1)], rgb(0xC89A68))
    put(img, [(3, 5), (12, 5), (5, 10), (10, 11), (7, 15)], rgb(0xE8D0B0))


def far(name, dots):
    def draw(img):
        disc(img, 2, 12, 1.4, rgb(0x9A6AC8))
        for i in range(dots):
            put(img, [(4 + i * 7 // dots, 10 - i * 7 // dots)], rgb(0xE6B8FF))
        ring(img, 12, 3, 2.6, 0xFFFFFF, 20)
        put(img, [(12, 3)], rgb(0xE6B8FF))
    ICONS[name] = draw


far("far_cast", 3)


@icon
def farther_cast(img):
    ICONS["far_cast"](img)
    line(img, 9, 12, 13, 8, rgb(0xE6B8FF))
    put(img, [(13, 9), (13, 10), (12, 8), (11, 8)], rgb(0xE6B8FF))


@icon
def foe_cast(img):
    ring(img, 7.5, 7.5, 5.4, 0xFF5A5A)
    for a, b in (((7, 0), (7, 4)), ((7, 11), (7, 15)), ((0, 7), (4, 7)), ((11, 7), (15, 7))):
        line(img, *a, *b, rgb(0xFF9A9A))
    disc(img, 7.5, 7.5, 1.6, rgb(0xE0D0FF))


@icon
def patient_cast(img):
    line(img, 4, 2, 11, 2, rgb(0xC8A8FF))
    line(img, 4, 13, 11, 13, rgb(0xC8A8FF))
    for y in range(3, 13):
        w = abs(y - 7.5) * 0.7
        put(img, [(round(7.5 - w), y), (round(7.5 + w), y)], rgb(0x8A5CC8))
    put(img, [(7, 8), (7, 9), (7, 10), (6, 12), (7, 12), (8, 12), (7, 11), (8, 11), (6, 4), (7, 4), (8, 4), (7, 5)], rgb(0xFFE070))


# Fifth batch: what was left of the earlier groups, and crates.

@icon
def festival_comet(img):
    line(img, 2, 14, 7, 9, rgb(0xFF8A3A), 2)
    for i, (x, y) in enumerate([(8, 1), (12, 2), (14, 6), (13, 10), (4, 3), (9, 12), (5, 6)]):
        line(img, 9, 7, x, y, rgb((0xFF6A8A, 0xFFE070, 0x7CFF8C, 0x8CB8FF)[i % 4]))
        put(img, [(x, y)], rgb(0xFFFFFF))


@icon
def great_hungry_void(img):
    swirl(img, 0x8A5CFF, 0x1A0A3A)
    disc(img, 7.5, 7.5, 4.6, rgb(0x0A0418))
    ring(img, 7.5, 7.5, 5, 0xC8A8FF)


@icon
def great_overflowing_star(img):
    swirl(img, 0xA8C8FF, 0xFFFFFF)
    disc(img, 7.5, 7.5, 4.6, rgb(0xFFFFFF))
    ring(img, 7.5, 7.5, 5.4, 0x8CB8FF)


@icon
def skittering_swarm(img):
    for x, y in ((3, 4), (8, 2), (12, 6), (5, 10), (10, 12), (13, 12)):
        disc(img, x, y, 1.2, rgb(0xC86A9A))
        put(img, [(x - 2, y + 1), (x + 2, y - 1), (x - 1, y - 2)], rgb(0xFFB8DC))


@icon
def lashing_vine(img):
    pts = [(1, 13), (4, 9), (8, 10), (10, 6), (14, 2)]
    for a, b in zip(pts, pts[1:]):
        line(img, *a, *b, rgb(0x2E8A3A), 2)
        line(img, *a, *b, rgb(0x8AE87A))
    put(img, [(5, 7), (9, 12), (12, 7), (8, 6)], rgb(0xFFFFFF))


@icon
def burrower(img):
    for i, (x, y) in enumerate([(2, 12), (4, 9), (7, 8), (10, 9)]):
        disc(img, x, y, 1.6 + i * 0.3, rgb(0x9A6A5A if i % 2 else 0xC88A74))
    disc(img, 12, 6, 2.6, rgb(0xE0A890))
    put(img, [(13, 5), (14, 7), (13, 7)], rgb(0xFFFFFF))
    put(img, [(12, 5)], rgb(0x2A1410))


def lantern(name, rays):
    def draw(img):
        for x, y in rays:
            line(img, 7, 7, x, y, rgb(0xE83A5A), 2)
            line(img, 7, 7, x, y, rgb(0xFFD0D8))
        disc(img, 7.5, 7.5, 3, rgb(0xC82A4A))
        disc(img, 7.5, 7.5, 1.6, rgb(0xFFFFFF))
    ICONS[name] = draw


lantern("beam_lantern", [(15, 7)])
lantern("cross_lantern", [(15, 7), (0, 7), (7, 0), (7, 15)])


@icon
def cutting_lantern(img):
    ICONS["beam_lantern"](img)
    put(img, [(12, 3), (13, 4), (14, 2), (12, 11), (14, 12), (13, 10)], rgb(0xC89A68))


@icon
def seeking_comet(img):
    ICONS["comet_dart"](img)
    ring(img, 10.5, 5, 4.4, 0xFF5A5A, 16)


def crate(img, x0, size, wood, edge):
    for x in range(x0, x0 + size):
        for y in range(15 - size, 15):
            put(img, [(x, y)], rgb(wood))
    a, b, t = x0, x0 + size - 1, 15 - size
    for p in ((a, t, b, t), (a, 14, b, 14), (a, t, a, 14), (b, t, b, 14), (a, 14, b, t)):
        line(img, *p, rgb(edge))


@icon
def powder_crate(img):
    crate(img, 3, 9, 0xB07A40, 0x6E4420)
    put(img, [(7, 9), (7, 10), (8, 9), (8, 10)], rgb(0xFF4A3A))


@icon
def great_powder_crate(img):
    crate(img, 1, 13, 0xB07A40, 0x6E4420)
    disc(img, 7, 8, 2, rgb(0xFF4A3A))


@icon
def fire_keg(img):
    for y in range(3, 14):
        w = 4 if 5 <= y <= 11 else 3
        line(img, 7 - w, y, 7 + w, y, rgb(0xC83A2A if y not in (5, 11) else 0x8A98A8))
    disc(img, 7, 8, 1.8, rgb(0xFFB03A))
    put(img, [(7, 1), (7, 2), (8, 1)], rgb(0xFFE070))


# Sixth batch: barriers of light.

def sheet_of_light(img, ends):
    for a, b in zip(ends, ends[1:] + ends[:1]):
        line(img, *a, *b, rgb(0x2E9A66), 2)
    for a, b in zip(ends, ends[1:] + ends[:1]):
        line(img, *a, *b, rgb(0xC8FFE4))


@icon
def glowing_floor(img):
    sheet_of_light(img, [(4, 7), (15, 7), (11, 11), (0, 11)])
    put(img, [(7, 9), (4, 9), (10, 9), (3, 4), (8, 3), (12, 5)], rgb(0x6CFFB0))


@icon
def glowing_wall(img):
    sheet_of_light(img, [(5, 3), (10, 0), (10, 12), (5, 15)])
    put(img, [(7, 6), (8, 9), (7, 11), (2, 5), (13, 8), (2, 11)], rgb(0x6CFFB0))


@icon
def glowing_cage(img):
    sheet_of_light(img, [(1, 4), (10, 4), (10, 14), (1, 14)])
    sheet_of_light(img, [(10, 4), (14, 1), (14, 10), (10, 14)])
    sheet_of_light(img, [(1, 4), (5, 1), (14, 1), (10, 4)])


# Seventh batch: walls that pass, and summoned things.

def light_bricks(img, cells):
    for x, y in cells:
        for dx in range(4):
            for dy in range(4):
                edge = dx == 3 or dy == 3
                put(img, [(x + dx, y + dy)], rgb(0x7A4AC8 if edge else 0xD8B8FF))


@icon
def passing_wall(img):
    light_bricks(img, [(x, y) for x in (4, 8) for y in (0, 4, 8, 12)])


@icon
def passing_step(img):
    light_bricks(img, [(x, y) for x in (0, 4, 8, 12) for y in (8,)])
    put(img, [(7, 2), (7, 3), (7, 4), (6, 4), (8, 4), (7, 5)], rgb(0xFFFFFF))


@icon
def burst_geese(img):
    for x, y in ((1, 9), (7, 4), (9, 11)):
        disc(img, x + 1.5, y + 1.5, 1.8, rgb(0xF4F4EA))
        put(img, [(x + 3, y - 1), (x + 3, y - 2), (x + 3, y)], rgb(0xFFFFFF))
        put(img, [(x + 4, y - 2)], rgb(0xFF9A3A))
    put(img, [(3, 3), (13, 6), (5, 14)], rgb(0xFF5A3A))


@icon
def volatile_elk(img):
    for y in range(7, 11):
        line(img, 2, y, 10, y, rgb(0xB07A50))
    for x in (2, 4, 8, 10):
        line(img, x, 11, x, 14, rgb(0x8A5A38))
    line(img, 10, 7, 12, 4, rgb(0xB07A50), 2)
    line(img, 11, 3, 9, 0, rgb(0xE8D8B0))
    line(img, 13, 3, 15, 0, rgb(0xE8D8B0))
    put(img, [(12, 4)], rgb(0x2A1410))
    disc(img, 6, 8.5, 1.4, rgb(0xFFB03A))


@icon
def runaway_cart(img):
    for y in range(6, 11):
        line(img, 2, y, 12, y, rgb(0xB07A40 if y not in (6, 10) else 0x6E4420))
    for x in (4, 11):
        disc(img, x, 12.5, 1.8, rgb(0x8A98A8))
        put(img, [(x, 12)], rgb(0x2A3038))
    disc(img, 7, 4, 2, rgb(0x3A3A44))
    put(img, [(9, 2), (10, 1)], rgb(0xFFE070))


@icon
def hollow_shell(img):
    for y, w in ((2, 1), (3, 2), (4, 3), (5, 4), (6, 4), (7, 5), (8, 5), (9, 5), (10, 5), (11, 4), (12, 4), (13, 2)):
        line(img, 7 - w, y, 7 + w, y, rgb(0xFFF0D0))
    disc(img, 7, 8.5, 2.4, rgb(0x5A3A8A))
    put(img, [(7, 8), (6, 8), (8, 8), (7, 7), (7, 9)], rgb(0xE8C8FF))


@icon
def stranded_fish(img):
    for y, a, b in ((5, 5, 9), (6, 3, 11), (7, 2, 12), (8, 2, 12), (9, 3, 11), (10, 5, 9)):
        line(img, a, y, b, y, rgb(0x8AC8E0 if y < 8 else 0xD8F0F8))
    for x, y in ((13, 6), (14, 5), (14, 4), (13, 9), (14, 10), (14, 11), (13, 7), (13, 8)):
        put(img, [(x, y)], rgb(0x4A8AB0))
    put(img, [(4, 7)], rgb(0x10202A))


# Eighth batch: materials. One drawing for each thing a spell does, in the material's colours.

MATTER = {"water": (0x4A90F0, 0xC8E4FF), "oil": (0x6A4A24, 0xC09A5A), "blood": (0xB01C2C, 0xFF8088),
          "acid": (0x7AB81E, 0xE8FF8A), "sludge": (0x2E8A3E, 0x9AF0A0), "ooze": (0x9A4AC0, 0xF0B8FF),
          "earth": (0x7A5230, 0xC89A68), "smoke": (0x70707A, 0xD8D8E0), "lava": (0xD8481A, 0xFFD060),
          "fire": (0xE8601A, 0xFFE070), "fumes": (0x8AA83A, 0xD8F088)}


def little_drop(img, x, y, c, s=1):
    put(img, [(x, y - 2)], rgb(c[1]))
    disc(img, x, y, 1.2 * s, rgb(c[0]))
    put(img, [(x - 1, y)], rgb(c[1]))


def ball_of(c):
    def draw(img):
        disc(img, 8, 7, 4.4, rgb(c[0]))
        disc(img, 7, 6, 2, rgb(c[1]))
        for x, y in ((3, 12), (12, 13), (7, 14)):
            put(img, [(x, y), (x, y - 1)], rgb(c[0]))
    return draw


def cloud_of(c):
    def draw(img):
        for x, y, r in ((4, 5, 2.6), (8, 4, 3.2), (12, 5, 2.4)):
            disc(img, x, y, r, rgb(0xB8C0D0))
        for x, y in ((3, 11), (7, 13), (11, 11)):
            little_drop(img, x, y, c)
    return draw


def mist_of(c):
    def draw(img):
        for i, (x, y) in enumerate(((3, 4), (8, 2), (13, 5), (5, 9), (11, 9), (3, 13), (8, 13), (13, 13))):
            disc(img, x, y, 1.5 if i % 2 else 0.8, rgb(c[i % 2]))
    return draw


def drops_of(c):
    return lambda img: [little_drop(img, x, y, c) for x, y in ((3, 4), (8, 8), (12, 12), (12, 4), (4, 12))]


def ring_of(c):
    def draw(img):
        ring(img, 7.5, 7.5, 6, c[0])
        ring(img, 7.5, 7.5, 5, c[1], 14)
        disc(img, 7.5, 7.5, 1, rgb(0xFFFFFF))
    return draw


def turn_to(c):
    def draw(img):
        for y in range(8, 15):
            line(img, 1, y, 7, y, rgb(0x7A7A82 if y % 3 else 0x50505A))
            line(img, 8, y, 14, y, rgb(c[1] if y == 8 else c[0]))
        line(img, 3, 4, 11, 4, rgb(0xFFFFFF))
        put(img, [(10, 3), (10, 5), (9, 2), (9, 6)], rgb(0xFFFFFF))
    return draw


def sea_of(c):
    def draw(img):
        for x in range(16):
            top = 6 + (x // 2 % 4 in (1, 2))
            line(img, x, top, x, 14, rgb(c[0]))
            put(img, [(x, top), (x, top + 4)], rgb(c[1]))
    return draw


def vacuum_of(c):
    def draw(img):
        swirl(img, 0xD8E8FF, 0x8CA0C8)
        disc(img, 7.5, 7.5, 2, rgb(c[0]))
        put(img, [(2, 3), (13, 4), (12, 13), (3, 12)], rgb(c[1]))
    return draw


ICONS.update({
    "sludge_ball": ball_of(MATTER["sludge"]), "acid_ball": ball_of(MATTER["acid"]), "clod_of_earth": ball_of(MATTER["earth"]),
    "rain_cloud": cloud_of(MATTER["water"]), "oil_cloud": cloud_of(MATTER["oil"]), "blood_cloud": cloud_of(MATTER["blood"]),
    "acid_cloud": cloud_of(MATTER["acid"]), "blight_mist": mist_of(MATTER["sludge"]), "ooze_mist": mist_of(MATTER["ooze"]),
    "blood_mist": mist_of(MATTER["blood"]), "powder_vacuum": vacuum_of(MATTER["earth"]),
    "liquid_vacuum": vacuum_of(MATTER["water"]), "sea_of_fumes": sea_of(MATTER["fumes"]),
    **{f"{m}_drops": drops_of(MATTER[m]) for m in ("water", "oil", "blood", "acid")},
    **{f"ring_of_{m}": ring_of(MATTER[m]) for m in ("fire", "acid", "oil", "water")},
    **{f"turn_to_{m}": turn_to(MATTER[m]) for m in ("water", "oil", "blood", "smoke")},
    **{f"sea_of_{m}": sea_of(MATTER[m]) for m in ("lava", "oil", "water", "acid")},
})


@icon
def flame_jet(img):
    for i in range(12):
        line(img, 2 + i, 8 - i // 3, 2 + i, 8 + i // 3, rgb(0xFFE070 if i < 4 else 0xFFA030 if i < 9 else 0xE8501A))


@icon
def blight_burst(img):
    ICONS["plain_burst"](img)
    disc(img, 7.5, 7.5, 3, rgb(0x4FBF5A))
    put(img, [(6, 6), (7, 6)], rgb(0xD8FFD8))


# Ninth batch: the giants, and what changes everything in the air.

@icon
def last_dawn(img):
    for i in range(16):
        a = i * math.pi / 8
        line(img, 7, 7, round(7.5 + 7 * math.cos(a)), round(7.5 + 7 * math.sin(a)), rgb(0xFF7A2A if i % 2 else 0xFFD060))
    disc(img, 7.5, 7.5, 4.6, rgb(0xFFE8A0))
    disc(img, 7.5, 7.5, 2.8, rgb(0xFFFFFF))


@icon
def hallowed_colossus(img):
    ICONS["hallowed_bomb"](img)
    ring(img, 7.5, 7.5, 7, 0xFFE8A0)
    ring(img, 7.5, 7.5, 6, 0xFFFFFF, 12)


@icon
def endless_hunger(img):
    disc(img, 7.5, 7.5, 7.4, rgb(0x5A2AD8))
    disc(img, 7.5, 7.5, 6, rgb(0x08020F))
    swirl(img, 0x8A5CFF, 0x3A1A7A)
    disc(img, 7.5, 7.5, 2.4, rgb(0x000000))


@icon
def endless_overflow(img):
    disc(img, 7.5, 7.5, 7.4, rgb(0x8CB8FF))
    disc(img, 7.5, 7.5, 6, rgb(0xFFFFFF))
    swirl(img, 0xA8C8FF, 0xD8E8FF)


@icon
def great_silence(img):
    ring(img, 7.5, 7.5, 6.4, 0xE8E0FF)
    for x, y in ((4, 5), (9, 5)):
        line(img, x, y, x + 2, y + 2, rgb(0xFF5A7A))
        line(img, x + 2, y, x, y + 2, rgb(0xFF5A7A))
    line(img, 5, 11, 10, 11, rgb(0xFFFFFF))


@icon
def boulder(img):
    disc(img, 7.5, 8.5, 5.8, rgb(0x6A6A76))
    disc(img, 6.5, 7, 3.6, rgb(0x9A9AA6))
    put(img, [(5, 5), (6, 5), (5, 6)], rgb(0xD0D0DA))
    line(img, 9, 7, 11, 11, rgb(0x4A4A54))
    line(img, 9, 11, 7, 13, rgb(0x4A4A54))


# Tenth batch: dark fire, and what stops or bends shots.

@icon
def dark_flame(img):
    ICONS["flame_jet"](img)
    for y in range(16):
        for x in range(16):
            r, g, b, a = img.getpixel((x, y))
            if a:
                light = (r + g + b) // 3
                img.putpixel((x, y), (min(255, light // 2 + 30), light // 6, min(255, light * 3 // 4 + 40), a))


@icon
def shield_field(img):
    disc(img, 7.5, 7.5, 7, (0x7A, 0xC8, 0xFF, 90))
    ring(img, 7.5, 7.5, 7, 0x7AC8FF)
    ring(img, 7.5, 7.5, 6, 0xD8F0FF, 14)
    line(img, 1, 7, 4, 7, rgb(0xFFD060))


def circling(count, far, size):
    def draw(img):
        for i in range(count):
            a = math.tau * i / count + 0.4
            x, y = 7.5 + far * math.cos(a), 7.5 + far * math.sin(a)
            disc(img, x, y, size, rgb(0x7AC8FF))
            put(img, [(round(x), round(y))], rgb(0xFFFFFF))
        disc(img, 7.5, 7.5, 1.2, rgb(0xFFE070))
    return draw


ICONS.update({"circling_shields": circling(4, 4.6, 1.8), "great_circling_shields": circling(8, 6, 1.5)})


@icon
def shot_storm_field(img):
    ring(img, 7.5, 7.5, 7, 0xFFE070)
    for x0, y0, x1, y1, x2, y2 in ((8, 6, 11, 5, 13, 2), (6, 6, 4, 5, 2, 2), (8, 9, 9, 12, 12, 13), (6, 9, 4, 10, 3, 13)):
        line(img, x0, y0, x1, y1, rgb(0xFFF8C0))
        line(img, x1, y1, x2, y2, rgb(0xFFD040))
    disc(img, 7.5, 7.5, 1.6, rgb(0xFFFFFF))


@icon
def shot_well(img):
    disc(img, 7.5, 7.5, 3, rgb(0x2A1060))
    disc(img, 7.5, 7.5, 1.6, rgb(0x08020F))
    for x0, y0, x1, y1 in ((1, 1, 4, 4), (14, 1, 11, 4), (1, 14, 4, 11), (14, 14, 11, 11)):
        line(img, x0, y0, x1, y1, rgb(0x8A5CFF))
        put(img, [(x1, y1)], rgb(0xFFFFFF))


def staff_specks():
    """What falls off a staff's crystal (client/StaffStarParticle), white because the game tints it: a soft round speck
    with a bright heart, and a four-pointed star with a faint glow around it."""
    speck, star = Image.new("RGBA", (16, 16)), Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            dx, dy = abs(x - 7.5) / 8, abs(y - 7.5) / 8
            d = (dx * dx + dy * dy) ** 0.5
            soft = max(0.0, 1 - d)
            a = min(1.0, 0.75 * soft ** 2 + 1.1 * max(0.0, 1 - d / 0.42))
            speck.putpixel((x, y), (255, 255, 255, round(255 * a)))
            rays = max(0.0, 1 - (dx ** 0.5 + dy ** 0.5) / 1.18) * 2.6
            a = min(1.0, 0.28 * soft ** 2 + rays)
            star.putpixel((x, y), (255, 255, 255, round(255 * a)))
    return speck, star


# Eleventh batch: spirits, swarms and what comes out of things.

def recoloured(inner, colour):
    """Another icon of the same shape, in shades of one colour."""
    def draw(img):
        ICONS[inner](img)
        for y in range(16):
            for x in range(16):
                r, g, b, a = img.getpixel((x, y))
                if a:
                    k = max(r, g, b) / 255
                    c = rgb(colour)
                    img.putpixel((x, y), (int(c[0] * k), int(c[1] * k), int(c[2] * k), a))
    return draw


ICONS.update({"spirit_mist": recoloured("blood_mist", 0xFFDC90), "spirit_burst": recoloured("blight_burst", 0xFFDC90),
              "turn_to_spirits": recoloured("turn_to_oil", 0xFFDC90), "sea_of_spirits": recoloured("sea_of_water", 0xFFDC90)})


def insects(places, body, wing):
    def draw(img):
        for x, y in places:
            put(img, [(x, y), (x + 1, y), (x + 2, y)], rgb(body))
            put(img, [(x + 1, y + 1)], rgb(body))
            put(img, [(x, y - 1), (x + 2, y - 1)], rgb(wing))
    return draw


ICONS.update({"fly_swarm": insects(((2, 4), (10, 3), (4, 10), (11, 11)), 0x6A7A6A, 0xD0E0E8),
              "ember_swarm": insects(((2, 5), (10, 4), (6, 11)), 0xFF6A2A, 0xFFD060),
              "wasp_swarm": insects(((1, 3), (11, 3), (6, 7), (1, 12), (11, 12)), 0xF0C020, 0xE8F0F8)})


@icon
def faithful_fly(img):
    disc(img, 7.5, 9, 3, rgb(0x6A7A6A))
    disc(img, 7.5, 5.5, 2, rgb(0x8A9A8A))
    put(img, [(6, 5), (9, 5)], rgb(0xFF5A4A))
    for x0, x1 in ((4, 1), (11, 14)):
        line(img, x0, 8, x1, 4, rgb(0xD0E0E8))
        line(img, x0, 9, x1, 7, rgb(0xD0E0E8))


@icon
def vine_gate(img):
    ring(img, 7.5, 7.5, 5, 0x9B5CFF)
    disc(img, 7.5, 7.5, 4, rgb(0x1A0A30))
    for x0, y0, x1, y1 in ((7, 7, 2, 1), (8, 8, 14, 5), (7, 8, 5, 14)):
        line(img, x0, y0, x1, y1, rgb(0x4CC85A))
        put(img, [(x1, y1)], rgb(0xB8FFB0))


@icon
def strange_egg(img):
    disc(img, 7.5, 9, 4.8, rgb(0xE8E0C8))
    disc(img, 7.5, 6, 3.6, rgb(0xE8E0C8))
    put(img, [(6, 4), (5, 5)], rgb(0xFFFFFF))
    put(img, [(9, 6), (6, 9), (10, 10), (8, 12), (5, 11)], rgb(0x9A6AC8))


@icon
def stone_friend(img):
    disc(img, 7.5, 8.5, 5.2, rgb(0x5A5864))
    disc(img, 7.0, 8.0, 4.4, rgb(0x8A8894))
    put(img, [(5, 3), (6, 3), (7, 3), (8, 3), (9, 4), (4, 4)], rgb(0x6A9A50))
    put(img, [(5, 7), (9, 7)], rgb(0xFFE28C))
    put(img, [(6, 10), (7, 11), (8, 10)], rgb(0x3A3844))


@icon
def armed_wraith(img):
    disc(img, 6, 5.5, 3.6, rgb(0xB0BAD6))
    disc(img, 6, 6, 2.2, rgb(0x16142A))
    put(img, [(5, 6), (7, 6)], rgb(0x96F0FF))
    for x, y in ((3, 13), (5, 12), (7, 13), (9, 11)):
        line(img, x, 8, x, y, rgb(0xB0BAD6))
    line(img, 12, 14, 12, 4, rgb(0x8A5A30))
    disc(img, 12, 3, 1.5, rgb(0xFFD060))


@icon
def great_flock(img):
    for x, y in ((4, 4), (11, 5), (7, 10)):
        disc(img, x, y, 2.6, rgb(0xF4EEDC))
        put(img, [(x + 2, y - 1), (x + 3, y - 1), (x + 2, y), (x + 3, y), (x - 1, y + 3), (x + 1, y + 3)], rgb(0x4A3E3C))
    put(img, [(1, 9), (13, 11), (8, 1), (14, 1), (2, 13)], rgb(0xFF9AE0))


@icon
def menagerie(img):
    ring(img, 7.5, 7.5, 6.4, 0xB890FF)
    line(img, 1, 7, 4, 7, rgb(0xFFE070))
    disc(img, 8, 9, 2.4, rgb(0x96928C))
    put(img, [(10, 5), (10, 6), (11, 5), (11, 6), (10, 4)], rgb(0x1E6848))
    put(img, [(12, 5), (13, 5)], rgb(0xE8B030))
    put(img, [(7, 12), (9, 12)], rgb(0xE28228))


@icon
def wormfall(img):
    for x, y0, y1 in ((3, 1, 6), (8, 1, 11), (12, 1, 8)):
        for w in (0, 1):
            line(img, x + w, y0, x + w, y1, rgb(0x6A5A92 if w else 0x4E4268))
        put(img, [(x, y1 - 2), (x + 1, y1 - 2), (x, y1 - 5), (x + 1, y1 - 5)], rgb(0x967E96))
        put(img, [(x, y1 + 1), (x + 1, y1 + 1)], rgb(0xFF3C5A))
    line(img, 1, 14, 5, 14, rgb(0x8A6A48))
    line(img, 11, 14, 14, 14, rgb(0x8A6A48))


def glow_particle():
    """The soft light most bolts are drawn with (white, tinted in game): a bright core in stepped rings."""
    img = canvas()
    for r, a in ((7.6, 70), (6.2, 130), (4.6, 205), (3.0, 255)):
        disc(img, 7.5, 7.5, r, (255, 255, 255, a))
    return img
def rays(img, angles, cx=8, cy=8, r=6, start=0):
    """A shot seen from above: one dot per projectile, at its angle from straight up."""
    import math
    for a in angles:
        x, y = cx + r * math.sin(math.radians(a)), cy - r * math.cos(math.radians(a))
        line(img, cx, cy, round(x), round(y), rgb(0xC89A30))
        disc(img, round(x), round(y), 1.3, rgb(0xFFE070))
    disc(img, cx, cy, 1.2, rgb(0xFFFFFF))


def curve(img, pts, col=0x8FD8FF, head=0xFFFFFF):
    """A path through the points, brightest at its end."""
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        line(img, x0, y0, x1, y1, rgb(col))
    disc(img, pts[-1][0], pts[-1][1], 1.3, rgb(head))


def arrow_down(img, x, y0, y1, col, up=False):
    line(img, x, y0, x, y1, col)
    tip, d = (y0, 1) if up else (y1, -1)
    for i in range(1, 4):
        put(img, [(x - i, tip + d * i), (x + i, tip + d * i)], col)


def burst(img, cx, cy, r, col=0xFF8A2A, core=0xFFE070):
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        line(img, cx, cy, cx + dx * r, cy + dy * r, rgb(col))
    disc(img, cx, cy, r * 0.62, rgb(col))
    disc(img, cx, cy, r * 0.3, rgb(core))


def cross(img, col=0xE03A3A):
    line(img, 2, 2, 13, 13, rgb(col), 2)


@icon
def octuple_spell(img):
    for x in (2, 6, 10, 14):
        for y in (5, 10):
            disc(img, x - 0.5, y, 1.4, rgb(0xFFE070))


@icon
def cast_all(img):
    for x in (3, 8, 13):
        for y in (3, 8, 13):
            disc(img, x, y, 1.5, rgb(0xFFE070 if (x + y) % 2 else 0xFFB040))


@icon
def quadruple_scatter(img):
    rays(img, (-48, -16, 16, 48), 8, 13, 10)


@icon
def formation_back(img):
    rays(img, (0, 180))


@icon
def formation_fork(img):
    rays(img, (-45, 45), 8, 12, 9)


@icon
def formation_cross(img):
    rays(img, (-90, 0, 90), 8, 10)


@icon
def formation_trident(img):
    rays(img, (-25, 0, 25), 8, 13, 10)


@icon
def formation_star(img):
    rays(img, range(0, 360, 72))


@icon
def formation_ring(img):
    rays(img, range(0, 360, 60))


@icon
def heavy_spread(img):
    for (x, y) in ((2, 3), (13, 2), (14, 9), (9, 14), (2, 12)):
        line(img, 8, 8, x, y, rgb(0xFF9A50))
        put(img, [(x, y)], rgb(0xFFFFFF))


@icon
def quick_recharge(img):
    import math
    for a in range(30, 330, 6):
        put(img, [(round(8 + 5.5 * math.sin(math.radians(a))), round(8 - 5.5 * math.cos(math.radians(a))))],
            rgb(0x6FE08A))
    for i in range(4):
        put(img, [(6 - i, 1 + i), (6, 1 + i), (5, 3)], rgb(0xD8FFE0))
    disc(img, 8, 8, 1.6, rgb(0xD8FFE0))


def hourglass(img, sand):
    line(img, 4, 2, 11, 2, rgb(0xC8A060))
    line(img, 4, 13, 11, 13, rgb(0xC8A060))
    for i in range(5):
        for x in range(5 + i, 11 - i):
            put(img, [(x, 3 + i)], rgb(0xE8D8A0 if i >= 5 - sand else 0x5A6A7A))
            put(img, [(x, 12 - i)], rgb(0xE8D8A0 if i < 5 - sand else 0x5A6A7A))


@icon
def long_life(img):
    hourglass(img, 5)


@icon
def short_life(img):
    hourglass(img, 1)


@icon
def instant_end(img):
    disc(img, 4, 8, 2.2, rgb(0x8FD8FF))
    for x in (8, 11, 14):
        put(img, [(x, 8)], rgb(0x6A7A8A))
    line(img, 6, 3, 6, 13, rgb(0xE03A3A))


@icon
def gravity(img):
    line(img, 3, 14, 13, 14, rgb(0x8A6A3A))
    arrow_down(img, 8, 2, 11, rgb(0xB0A0FF))


@icon
def anti_gravity(img):
    line(img, 3, 1, 13, 1, rgb(0xFFFFFF))
    arrow_down(img, 8, 4, 13, rgb(0x9FFFD0), up=True)


@icon
def slowing_shot(img):
    for x, h in ((2, 5), (6, 4), (9, 3), (11, 2), (13, 1)):
        line(img, x, 8 - h, x, 8 + h, rgb(0x7FF0E0))


@icon
def light_shot(img):
    line(img, 2, 13, 12, 3, rgb(0xC8D8E8))  # a feather
    for i in range(6):
        line(img, 5 + i, 10 - i, 5 + i + 3, 10 - i, rgb(0xFFFFFF))
        line(img, 5 + i, 10 - i, 5 + i, 10 - i - 3, rgb(0xDCE8F4))


@icon
def knockback(img):
    line(img, 12, 2, 12, 13, rgb(0xC8A060), 2)
    arrow_right(img, 7, 1, 10, rgb(0xFFFFFF), 4)
    arrow_right(img, 8, 1, 10, rgb(0xFFC070), 4)


@icon
def recoil(img):
    disc(img, 12, 8, 2.2, rgb(0xFFE070))
    line(img, 2, 8, 8, 8, rgb(0xFFFFFF))
    for i in range(4):
        put(img, [(2 + i, 8 - i), (2 + i, 8 + i)], rgb(0xFFFFFF))


@icon
def bloodthirst(img):
    disc(img, 7.5, 10, 4, rgb(0xC01830))
    for i in range(6):
        line(img, 8 - i // 2, 2 + i, 7 + i // 2, 2 + i, rgb(0xC01830))
    put(img, [(6, 9), (6, 10), (7, 8)], rgb(0xFF8090))


@icon
def harmless_shot(img):
    import math
    for a in range(0, 360, 6):
        put(img, [(round(7.5 + 5 * math.cos(math.radians(a))), round(7.5 + 5 * math.sin(math.radians(a))))],
            rgb(0xD0DCE8))


@icon
def no_bounce(img):
    curve(img, ((1, 3), (5, 11), (9, 4), (13, 11)))
    cross(img)


@icon
def no_blast(img):
    burst(img, 8, 8, 6)
    cross(img)


@icon
def dense_blast(img):
    burst(img, 8, 8, 4, 0xFFB040, 0xFFFFFF)
    for x, y, dx, dy in ((1, 1, 1, 1), (14, 1, -1, 1), (1, 14, 1, -1), (14, 14, -1, -1)):
        line(img, x, y, x + dx * 2, y + dy * 2, rgb(0xE8E8F0))


def foe(img, x, y, col=0xE03A3A):
    """A foe: a small red head with two eyes."""
    disc(img, x, y, 2.2, rgb(col))
    put(img, [(x - 1, y), (x + 1, y)], rgb(0xFFFFFF))


def ring_points(cx, cy, r0, r1, a0, a1, step=20):
    import math
    n = max(2, abs(a1 - a0) // step)
    return [(round(cx + (r0 + (r1 - r0) * i / n) * math.cos(math.radians(a0 + (a1 - a0) * i / n))),
             round(cy + (r0 + (r1 - r0) * i / n) * math.sin(math.radians(a0 + (a1 - a0) * i / n)))) for i in range(n + 1)]


@icon
def add_expire_trigger(img):
    add_trigger(img)
    disc(img, 12, 12, 2.4, rgb(0xE03A3A))
    put(img, [(12, 12)], rgb(0xFFFFFF))


@icon
def path_weave(img):
    curve(img, ((1, 8), (3, 4), (5, 4), (8, 11), (10, 11), (13, 6)))


@icon
def path_jitter(img):
    curve(img, ((1, 12), (4, 7), (5, 11), (8, 3), (9, 9), (12, 8), (13, 3)))


@icon
def path_ping_pong(img):
    line(img, 1, 4, 13, 4, rgb(0x8FD8FF))
    line(img, 13, 4, 13, 8, rgb(0x8FD8FF))
    line(img, 13, 8, 3, 8, rgb(0x8FD8FF))
    line(img, 3, 8, 3, 12, rgb(0x8FD8FF))
    curve(img, ((3, 12), (11, 12)))


@icon
def path_avoid(img):
    line(img, 2, 14, 13, 14, rgb(0x8A8A96), 1)
    line(img, 2, 13, 13, 13, rgb(0x6E6E7E), 1)
    curve(img, ((1, 3), (5, 8), (9, 8), (13, 3)))


@icon
def path_hover(img):
    line(img, 1, 14, 5, 13, rgb(0x5AA040))
    line(img, 5, 13, 9, 11, rgb(0x5AA040))
    line(img, 9, 11, 14, 12, rgb(0x5AA040))
    curve(img, ((1, 9), (5, 8), (9, 6), (13, 7)))


@icon
def path_drop(img):
    curve(img, ((1, 3), (8, 3), (8, 13)))


@icon
def path_climb(img):
    curve(img, ((1, 12), (8, 12), (8, 2)))


@icon
def path_level(img):
    line(img, 1, 11, 14, 11, rgb(0x6A7A8A))
    curve(img, ((1, 7), (13, 7)))


@icon
def path_eighths(img):
    curve(img, ((1, 13), (5, 9), (9, 9), (13, 5)))


@icon
def path_circle(img):
    curve(img, ring_points(7.5, 7.5, 5, 5, 60, 380))


@icon
def path_spiral(img):
    curve(img, ring_points(7.5, 8, 0.5, 6.5, 0, 620))


@icon
def path_blink(img):
    for x in (1, 6, 11):
        line(img, x, 8, x + 2, 8, rgb(0xC79BFF))
    disc(img, 13, 8, 1.3, rgb(0xFFFFFF))
    line(img, 9, 3, 9, 13, rgb(0x8A8A96))


@icon
def path_orbit(img):
    curve(img, ring_points(7.5, 7.5, 6, 6, -60, 240))
    disc(img, 7.5, 7.5, 2, rgb(0xFFE070))


@icon
def homing_close(img):
    curve(img, ((1, 13), (7, 13), (9, 9)))
    foe(img, 11, 5)


@icon
def homing_pull(img):
    for x in (3, 4, 11, 12):  # a magnet, its ends towards what it draws in
        for y in range(6, 13):
            put(img, [(x, y)], rgb(0xE8E8F0 if y > 10 else 0xD04848))
    for x in range(4, 12):
        for y in (4, 5):
            put(img, [(x, y)], rgb(0xD04848))
    disc(img, 7, 12, 1.4, rgb(0x8AD8FF))


@icon
def homing_harder(img):
    foe(img, 12, 4)
    for x, y, r in ((2, 13, 0.6), (5, 11, 1.0), (8, 8, 1.6)):
        disc(img, x, y, r, rgb(0xFF9A50))


@icon
def homing_aim(img):
    curve(img, ((1, 14), (8, 7)))
    foe(img, 12, 4)
    line(img, 7, 1, 8, 1, rgb(0xFFFFFF))
    line(img, 14, 8, 14, 9, rgb(0xFFFFFF))


@icon
def homing_cursor(img):
    line(img, 11, 1, 11, 9, rgb(0xFFFFFF))
    line(img, 7, 5, 15, 5, rgb(0xFFFFFF))
    curve(img, ((1, 13), (6, 12), (9, 8)))


@icon
def homing_flee(img):
    foe(img, 12, 4)
    curve(img, ((4, 2), (5, 7), (2, 13)))


@icon
def homing_caster(img):
    curve(img, ((3, 12), (9, 13), (13, 9), (11, 4), (5, 3)), 0x6FE08A)


def fork_mark(img, col=0x6FE08A):
    """A road that splits: what every "if" has in common."""
    line(img, 7, 14, 7, 9, rgb(col), 2)
    line(img, 7, 9, 2, 4, rgb(col), 1)
    line(img, 8, 9, 13, 4, rgb(0x6A7A8A), 1)


def echo(img, x, y, col=0xC79BFF):
    """A bright dot with two fading copies."""
    disc(img, x + 5, y, 2.2, rgb(0x5A3A8C))
    disc(img, x + 2, y, 2.2, rgb(0x8E4BD6))
    disc(img, x - 1, y, 2.2, rgb(col))
    put(img, [(x - 2, y - 1)], rgb(0xFFFFFF))


@icon
def if_foes(img):
    fork_mark(img)
    foe(img, 8, 3)


@icon
def if_projectiles(img):
    fork_mark(img)
    for x, y in ((6, 2), (9, 1), (8, 5)):
        disc(img, x, y, 1.2, rgb(0xFFE070))


@icon
def if_wounded(img):
    fork_mark(img)
    disc(img, 6, 3, 1.6, rgb(0xE03A3A))
    disc(img, 9, 3, 1.6, rgb(0xE03A3A))
    put(img, [(6, 5), (7, 5), (8, 5), (9, 5), (7, 6), (8, 6)], rgb(0xE03A3A))


@icon
def if_other_time(img):
    fork_mark(img)
    disc(img, 6, 3, 1.6, rgb(0xFFFFFF))
    disc(img, 10, 3, 1.6, rgb(0x5A6A7A))


@icon
def if_else(img):
    line(img, 7, 14, 7, 9, rgb(0x6A7A8A), 2)
    line(img, 7, 9, 2, 4, rgb(0x6A7A8A), 1)
    line(img, 8, 9, 13, 4, rgb(0x6FE08A), 2)


@icon
def if_end(img):
    line(img, 2, 12, 7, 7, rgb(0x6FE08A), 1)
    line(img, 13, 12, 8, 7, rgb(0x6FE08A), 1)
    line(img, 7, 7, 7, 2, rgb(0x6FE08A), 2)


@icon
def copy_first(img):
    echo(img, 6, 6)
    line(img, 2, 12, 2, 14, rgb(0xFFFFFF))
    line(img, 4, 13, 13, 13, rgb(0x6A7A8A))


@icon
def copy_last(img):
    echo(img, 6, 6)
    line(img, 2, 13, 11, 13, rgb(0x6A7A8A))
    line(img, 13, 12, 13, 14, rgb(0xFFFFFF))


@icon
def copy_next_two(img):
    echo(img, 6, 4)
    echo(img, 6, 11)


@icon
def copy_all(img):
    for y in (3, 8, 13):
        echo(img, 3, y)
        disc(img, 13, y, 1.4, rgb(0xC79BFF))


@icon
def copy_modifiers(img):
    echo(img, 6, 11, 0x7FA0FF)
    line(img, 8, 1, 8, 7, rgb(0x7FA0FF), 2)
    line(img, 5, 4, 12, 4, rgb(0x7FA0FF), 2)


@icon
def copy_projectiles(img):
    echo(img, 6, 11, 0xFF9A50)
    arrow_right(img, 4, 2, 13, rgb(0xFF9A50), 3)


@icon
def copy_standing(img):
    echo(img, 6, 11, 0x6FE08A)
    line(img, 3, 6, 12, 6, rgb(0x6FE08A))
    disc(img, 7, 3, 2.0, rgb(0x6FE08A))


@icon
def random_standing(img):
    die(img, 1, 1, FIVE)
    line(img, 3, 14, 14, 14, rgb(0x6FE08A))
    disc(img, 10, 10, 2.6, rgb(0x6FE08A))


@icon
def copy_borrowed(img):
    line(img, 2, 14, 10, 6, rgb(0x8A6A3A), 2)
    disc(img, 11, 4, 2.4, rgb(0xC79BFF))
    put(img, [(3, 3), (3, 5), (5, 3), (5, 5), (4, 4)], rgb(0xFFFFFF))


@icon
def copy_shot(img):
    curve(img, ring_points(7, 8, 5, 5, -50, 250), 0xC79BFF)
    disc(img, 7, 8, 1.8, rgb(0xFFE070))


def split(img, n):
    for i in range(n):
        y = round(8 + (i - (n - 1) / 2) * 11 / max(1, n - 1))
        line(img, 5, 8, 12, y, rgb(0xC89A30))
        disc(img, 13, y, 1.1, rgb(0xFFE070))
    disc(img, 3, 8, 2.2, rgb(0xFFFFFF))


@icon
def split_2(img):
    split(img, 2)


@icon
def split_3(img):
    split(img, 3)


@icon
def split_4(img):
    split(img, 4)


@icon
def split_10(img):
    split(img, 7)


@icon
def refresh(img):
    for x in (2, 7, 12):
        for y in (12, 13):
            line(img, x, y, x + 2, y, rgb(0xC79BFF))
    line(img, 13, 9, 13, 4, rgb(0x6FE08A))
    line(img, 13, 4, 3, 4, rgb(0x6FE08A))
    arrow_down(img, 3, 4, 9, rgb(0xD8FFE0))


def die(img, x, y, pips, col=0xFFFFFF):
    """A die, 7 wide, with its top left corner at x, y: what every random spell has in common."""
    for i in range(7):
        line(img, x, y + i, x + 6, y + i, rgb(col))
    put(img, [(x + 1 + 2 * px, y + 1 + 2 * py) for px, py in pips], rgb(0x2A2036))


FIVE = ((0, 0), (2, 0), (1, 1), (0, 2), (2, 2))
THREE = ((0, 0), (1, 1), (2, 2))


@icon
def random_spell(img):
    die(img, 4, 4, FIVE)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        put(img, [(x, y)], rgb(0xC79BFF))


@icon
def random_projectile(img):
    die(img, 1, 5, FIVE)
    arrow_right(img, 8, 9, 14, rgb(0xFF9A50), 3)


@icon
def random_modifier(img):
    die(img, 1, 5, FIVE)
    line(img, 12, 5, 12, 11, rgb(0x7FA0FF), 2)
    line(img, 9, 8, 15, 8, rgb(0x7FA0FF), 2)


@icon
def copy_random(img):
    die(img, 1, 1, THREE)
    echo(img, 7, 12)


@icon
def copy_random_thrice(img):
    die(img, 1, 1, THREE)
    echo(img, 7, 12)
    echo(img, 11, 7)
    echo(img, 11, 3)


@icon
def copy_three_random(img):
    die(img, 1, 1, THREE)
    for x, y, col in ((11, 4, 0xC79BFF), (4, 12, 0x8FD8FF), (11, 12, 0xFFB050)):
        disc(img, x, y, 2.2, rgb(col))


def shots(img, angles, r=6):
    """Projectiles leaving one point; 0 points right, where the caster aims."""
    import math
    for a in angles:
        x, y = 7.5 + r * math.cos(math.radians(a)), 7.5 - r * math.sin(math.radians(a))
        line(img, 7, 7, round(x), round(y), rgb(0xC89A30))
        disc(img, round(x), round(y), 1.4, rgb(0xFFE070))
    disc(img, 7, 7, 1.8, rgb(0xFF9A50))


@icon
def twin_back(img):
    shots(img, (0, 180))


@icon
def twin_fork(img):
    shots(img, (45, -45))


@icon
def triplet_cross(img):
    shots(img, (0, 90, -90))


@icon
def triplet_fan(img):
    shots(img, (0, 35, -35))


@icon
def quadruplet(img):
    shots(img, (0, 90, 180, 270))


@icon
def quintuplet(img):
    shots(img, range(0, 360, 72))


@icon
def sextuplet(img):
    shots(img, range(0, 360, 60))


def drop(img, x, y, col=0xE03A3A):
    """A drop of blood, 5 wide."""
    disc(img, x, y, 2.4, rgb(col))
    put(img, [(x, y - 3), (x, y - 4)], rgb(col))
    put(img, [(x - 1, y)], rgb(0xFFFFFF))


@icon
def random_damage(img):
    die(img, 1, 7, THREE)
    burst(img, 11, 4, 3)


@icon
def mana_to_damage(img):
    disc(img, 4, 11, 3.0, rgb(0x4A8AFF))
    put(img, [(3, 10)], rgb(0xFFFFFF))
    burst(img, 11, 4, 3)


@icon
def health_to_damage(img):
    drop(img, 4, 11)
    burst(img, 11, 4, 3)


@icon
def gold_to_damage(img):
    disc(img, 4, 11, 3.0, rgb(0xE0A020))
    disc(img, 4, 11, 1.4, rgb(0xFFE88A))
    burst(img, 11, 4, 3)


@icon
def health_to_mana(img):
    drop(img, 4, 6)
    line(img, 6, 9, 8, 10, rgb(0xFFFFFF))
    disc(img, 11, 11, 3.0, rgb(0x4A8AFF))
    put(img, [(10, 10)], rgb(0xFFFFFF))


def bounce_mark(img, fn):
    """A path that bounces off the ground, with what happens there."""
    line(img, 1, 14, 14, 14, rgb(0x6A7A8A))
    line(img, 1, 5, 6, 12, rgb(0xC8FF5A))
    line(img, 8, 12, 13, 5, rgb(0xC8FF5A))
    fn()


def travel(img, y=8, col=0x8FD8FF):
    """A projectile on its way to the right."""
    line(img, 1, y, 10, y, rgb(col))
    disc(img, 12, y, 1.8, rgb(0xFFFFFF))


@icon
def bounce_blast(img):
    bounce_mark(img, lambda: burst(img, 7, 11, 4))


@icon
def bounce_pop(img):
    bounce_mark(img, lambda: burst(img, 7, 12, 2, 0xFFE070, 0xFFFFFF))


@icon
def bounce_bubbles(img):
    bounce_mark(img, lambda: [disc(img, x, y, 1.5, rgb(0x7FF0E4)) for x, y in ((5, 9), (9, 8), (7, 5))])


@icon
def bounce_copies(img):
    bounce_mark(img, lambda: [disc(img, x, y, 1.6, rgb(0xC79BFF)) for x, y in ((4, 11), (10, 11), (5, 7), (9, 7))])


@icon
def bounce_zap(img):
    bounce_mark(img, lambda: [line(img, 7, 11, 5, 8, rgb(0x7FD8FF)), line(img, 5, 8, 8, 7, rgb(0x7FD8FF)),
                              line(img, 8, 7, 6, 3, rgb(0xFFFFFF))])


@icon
def throw_fire(img):
    travel(img)
    for x, y in ((3, 3), (7, 2), (5, 13), (10, 12)):
        disc(img, x, y, 1.5, rgb(0xFF8A2A))


@icon
def throw_zaps(img):
    travel(img)
    for x0, y0, x1, y1 in ((3, 7, 2, 2), (7, 7, 8, 1), (4, 9, 5, 14), (8, 9, 10, 13)):
        line(img, x0, y0, x1, y1, rgb(0xB39CFF))


@icon
def throw_fire_sideways(img):
    travel(img)
    for x in (3, 7):
        line(img, x, 6, x, 3, rgb(0xFF8A2A))
        line(img, x, 10, x, 13, rgb(0xFF8A2A))
        disc(img, x, 2, 1.2, rgb(0xFFE070))
        disc(img, x, 14, 1.2, rgb(0xFFE070))


@icon
def copies_anywhere(img):
    travel(img)
    for x, y in ((3, 3), (8, 2), (4, 13), (9, 12)):
        disc(img, x, y, 1.5, rgb(0xC79BFF))


@icon
def copies_down(img):
    travel(img, 3)
    for x in (2, 6, 10):
        arrow_down(img, x, 6, 13, rgb(0xC79BFF))


@icon
def copies_up(img):
    travel(img, 13)
    for x in (2, 6, 10):
        arrow_down(img, x, 3, 10, rgb(0xC79BFF), up=True)


@icon
def copies_behind(img):
    travel(img)
    for x in (2, 5, 8):
        disc(img, x, 8, 1.4, rgb(0xC79BFF))


@icon
def copies_at_end(img):
    import math
    for i in range(8):
        a = math.radians(45 * i)
        disc(img, round(7.5 + 5.5 * math.cos(a)), round(7.5 + 5.5 * math.sin(a)), 1.3, rgb(0xC79BFF))
    disc(img, 7, 7, 2.0, rgb(0xFFFFFF))


@icon
def rain(img):
    curve(img, [(1, 6), (4, 2), (8, 2), (11, 5)])
    for x in (5, 8, 11, 14):
        line(img, x, 9, x - 1, 13, rgb(0xFFE070))


@icon
def star(img):
    import math
    for i in range(8):
        a = math.radians(45 * i)
        line(img, 7, 7, round(7.5 + 6 * math.cos(a)), round(7.5 + 6 * math.sin(a)), rgb(0xFFE070))
    disc(img, 7, 7, 2.0, rgb(0xFFFFFF))


@icon
def bomblets(img):
    for x, y in ((4, 11), (11, 11), (7, 6)):
        disc(img, x, y, 2.4, rgb(0x3A3A46))
        put(img, [(x + 1, y - 3)], rgb(0xFFB040))
        put(img, [(x - 1, y - 1)], rgb(0xFFFFFF))


@icon
def chain(img):
    for i, (x, y) in enumerate(((2, 12), (5, 9), (8, 6), (12, 3))):
        disc(img, x, y, 1.2 + 0.35 * i, rgb((0x5A3A8C, 0x8E4BD6, 0xC79BFF, 0xFFFFFF)[i]))
    line(img, 2, 14, 13, 14, rgb(0x6A7A8A))


@icon
def split_off(img):
    curve(img, [(1, 8), (13, 8)])
    curve(img, [(3, 8), (11, 3)], 0xC79BFF, 0xC79BFF)
    curve(img, [(3, 8), (11, 13)], 0xC79BFF, 0xC79BFF)


@icon
def sting(img):
    for (x0, y0), (x1, y1) in zip(ring_points(7, 7, 6, 6, 0, 360), ring_points(7, 7, 6, 6, 0, 360)[1:]):
        line(img, x0, y0, x1, y1, rgb(0xD07CFF))
    disc(img, 7, 7, 1.8, rgb(0xFFFFFF))
    put(img, [(4, 6), (10, 5), (6, 11), (10, 10)], rgb(0xE03A3A))


@icon
def devour(img):
    disc(img, 7, 7, 3.0, rgb(0x5A1A7A))
    disc(img, 7, 7, 1.4, rgb(0xFF6AC8))
    for x, y in ((1, 1), (13, 2), (2, 13), (13, 13)):
        disc(img, x, y, 1.0, rgb(0xFFE070))
        line(img, x, y, (x + 7) // 2, (y + 7) // 2, rgb(0xC89A30))


@icon
def through_blocks(img):
    for x in range(6, 10):
        line(img, x, 1, x, 14, rgb(0x7A7A86 if x % 2 else 0x5A5A66))
    line(img, 1, 8, 12, 8, rgb(0x8FD8FF))
    arrow_right(img, 8, 10, 14, rgb(0xFFFFFF), 3)


@icon
def chill(img):
    for x0, y0, x1, y1 in ((7, 1, 7, 13), (2, 4, 12, 10), (12, 4, 2, 10)):
        line(img, x0, y0, x1, y1, rgb(0xA8E8FF))
    disc(img, 7, 7, 1.4, rgb(0xFFFFFF))


@icon
def bounce_pull(img):
    bounce_mark(img, lambda: (disc(img, 7, 10, 3.0, rgb(0x5A1A7A)), disc(img, 7, 10, 1.3, rgb(0xFF6AC8))))


def orbiters(img, col, r=1.8):
    """Four things around a projectile."""
    for (x0, y0), (x1, y1) in zip(ring_points(7, 7, 5, 5, 0, 360), ring_points(7, 7, 5, 5, 0, 360)[1:]):
        line(img, x0, y0, x1, y1, rgb(0x5A6A7A))
    disc(img, 7, 7, 1.6, rgb(0x8FD8FF))
    for x, y in ((7, 2), (12, 7), (7, 12), (2, 7)):
        disc(img, x, y, r, rgb(col))


@icon
def orbit_discs(img):
    orbiters(img, 0xD8DCE4)


@icon
def orbit_fire(img):
    orbiters(img, 0xFF8A2A)


@icon
def orbit_bombs(img):
    orbiters(img, 0x3A3A46, 2.4)
    put(img, [(8, 0), (13, 4), (8, 9), (3, 4)], rgb(0xFFB040))


@icon
def orbit_copies(img):
    orbiters(img, 0xC79BFF)


@icon
def cling_fire(img):
    foe(img, 7, 8)
    for x0, y0, x1, y1 in ((4, 5, 1, 2), (10, 5, 13, 2), (4, 11, 1, 14), (10, 11, 13, 14)):
        line(img, x0, y0, x1, y1, rgb(0xFF8A2A))
        put(img, [(x1, y1)], rgb(0xFFE070))


@icon
def cling_zaps(img):
    foe(img, 7, 8)
    for x0, y0, x1, y1, x2, y2 in ((4, 6, 3, 3, 1, 2), (10, 6, 11, 3, 13, 2), (4, 11, 2, 12, 2, 14), (10, 11, 12, 12, 12, 14)):
        line(img, x0, y0, x1, y1, rgb(0xB39CFF))
        line(img, x1, y1, x2, y2, rgb(0xFFFFFF))


@icon
def cling_pull(img):
    disc(img, 7, 8, 4.4, rgb(0x5A1A7A))
    foe(img, 7, 8)
    for x, y in ((1, 2), (13, 2), (1, 14), (13, 14)):
        line(img, x, y, (x + 7) // 2, (y + 8) // 2, rgb(0xFF6AC8))


@icon
def send_away(img):
    disc(img, 3, 11, 2.2, rgb(0x5A3A8C))
    line(img, 5, 9, 9, 5, rgb(0x9B5CFF))
    foe(img, 11, 3)


@icon
def jump(img):
    disc(img, 2, 8, 1.6, rgb(0x8FD8FF))
    put(img, [(5, 8), (7, 8)], rgb(0x9B5CFF))
    for (x0, y0), (x1, y1) in zip(ring_points(10, 8, 4, 4, 0, 360), ring_points(10, 8, 4, 4, 0, 360)[1:]):
        line(img, x0, y0, x1, y1, rgb(0x9B5CFF))
    foe(img, 10, 8)


@icon
def surprise(img):
    die(img, 4, 7, FIVE)
    burst(img, 7, 3, 3)


@icon
def ignite(img):
    foe(img, 7, 11)
    flame(img, 0, -3)


def crit_mark(img, col, core):
    """A hit on a creature covered in something."""
    disc(img, 6, 9, 4.4, rgb(col))
    foe(img, 6, 9, core)
    for x0, y0, x1, y1 in ((11, 1, 11, 7), (8, 4, 14, 4), (9, 2, 13, 6), (13, 2, 9, 6)):
        line(img, x0, y0, x1, y1, rgb(0xFFFFFF))


@icon
def crit_burning(img):
    crit_mark(img, 0xFF8A2A, 0xB02A1A)


@icon
def crit_wet(img):
    crit_mark(img, 0x4A8AFF, 0x2A4AA0)


@icon
def crit_oily(img):
    crit_mark(img, 0x4A3A2A, 0x8A6A3A)


@icon
def crit_bloody(img):
    crit_mark(img, 0xB01A2A, 0x6A0A1A)


def hexed(img, fn):
    """A creature under a curse of some sort."""
    foe(img, 5, 9, 0x8A3AB0)
    for x, y in ((1, 5), (9, 5), (1, 13), (9, 13)):
        put(img, [(x, y)], rgb(0xD07AFF))
    fn()


@icon
def curse_wasting(img):
    hexed(img, lambda: (drop(img, 12, 4, 0x7ACB3A), put(img, [(12, 10), (12, 13)], rgb(0x7ACB3A))))


@icon
def curse_bolts(img):
    hexed(img, lambda: (line(img, 14, 1, 9, 6, rgb(0x8FD8FF)), disc(img, 13, 2, 1.4, rgb(0xFFFFFF))))


@icon
def curse_blasts(img):
    hexed(img, lambda: burst(img, 12, 4, 3))


@icon
def curse_kicks(img):
    hexed(img, lambda: (line(img, 11, 1, 11, 6, rgb(0x9A6A3A), 2), line(img, 11, 6, 14, 6, rgb(0x6A4420), 2)))


@icon
def curse_sparks(img):
    hexed(img, lambda: (line(img, 13, 0, 10, 4, rgb(0xFFE070)), line(img, 10, 4, 13, 4, rgb(0xFFE070)),
                        line(img, 13, 4, 10, 8, rgb(0xFFFFFF))))


@icon
def petrify(img):
    disc(img, 7, 9, 5.0, rgb(0x6A6E78))
    foe(img, 7, 9, 0xB8BCC6)
    line(img, 3, 5, 6, 9, rgb(0x3A3E48))
    line(img, 6, 9, 4, 13, rgb(0x3A3E48))


@icon
def misfire(img):
    line(img, 1, 11, 6, 8, rgb(0x8FD8FF))
    line(img, 9, 7, 11, 5, rgb(0x5A6A7A))
    put(img, [(8, 9), (12, 8), (13, 4)], rgb(0xFF8A2A))
    disc(img, 7, 7, 1.4, rgb(0xFFE070))


@icon
def from_caster(img):
    disc(img, 4, 4, 2.0, rgb(0xFFD9B0))
    line(img, 4, 7, 4, 12, rgb(0x4A8AFF), 3)
    line(img, 7, 9, 13, 9, rgb(0x8FD8FF))
    line(img, 11, 7, 13, 9, rgb(0x8FD8FF))
    line(img, 11, 11, 13, 9, rgb(0x8FD8FF))


def becomes(img, fn):
    """Three projectiles turn into one kind of thing."""
    for x, y in ((2, 2), (6, 1), (1, 6)):
        disc(img, x, y, 1.0, rgb(0x8FD8FF))
    line(img, 4, 4, 6, 6, rgb(0xFFFFFF))
    fn()


@icon
def turn_cataclysms(img):
    becomes(img, lambda: burst(img, 10, 10, 5))


@icon
def turn_saws(img):
    becomes(img, lambda: (disc(img, 10, 10, 4.2, rgb(0xD8DCE4)), disc(img, 10, 10, 1.3, rgb(0x4A4E5A))))


@icon
def turn_comets(img):
    becomes(img, lambda: (disc(img, 11, 11, 2.6, rgb(0xFF8AD0)), line(img, 6, 13, 9, 11, rgb(0xFFD0F0)),
                          line(img, 12, 6, 11, 8, rgb(0xFFD0F0))))


@icon
def turn_graves(img):
    becomes(img, lambda: (line(img, 10, 5, 10, 14, rgb(0xFF5A5A), 2), line(img, 7, 8, 14, 8, rgb(0xFF5A5A), 2)))


@icon
def turn_voids(img):
    becomes(img, lambda: (disc(img, 10, 10, 4.2, rgb(0x8A4AD0)), disc(img, 10, 10, 2.8, rgb(0x100818))))


def leaves(img, col, light):
    """A projectile that drips something."""
    disc(img, 12, 4, 1.8, rgb(0x8FD8FF))
    line(img, 2, 8, 10, 5, rgb(col), 2)
    for x, y in ((3, 11), (6, 13), (9, 10)):
        disc(img, x, y, 1.2, rgb(col))
        put(img, [(x, y)], rgb(light))


def lines(img, col, light):
    """Two projectiles with something running between them."""
    pts = [(3, 3), (5, 7), (8, 6), (9, 10), (12, 12)]
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        line(img, x0, y0, x1, y1, rgb(col), 2)
    put(img, pts[1:-1], rgb(light))
    for x, y in (pts[0], pts[-1]):
        disc(img, x, y, 1.8, rgb(0x8FD8FF))


def changes(img, a, b):
    """One material becomes another."""
    disc(img, 4, 10, 3.0, rgb(a))
    disc(img, 11, 10, 3.0, rgb(b))
    line(img, 4, 3, 11, 3, rgb(0xFFFFFF))
    line(img, 9, 1, 11, 3, rgb(0xFFFFFF))
    line(img, 9, 5, 11, 3, rgb(0xFFFFFF))


WATER, OIL, ACID, SLUDGE, POWDER = (0x3A7AFF, 0xA8D0FF), (0x3A2A1E, 0x9A7A4A), (0x7AFF5A, 0xE8FFD0), (0x4A8A2A, 0xB0E060), \
    (0x4A4A52, 0x9A9AA4)
for _name, _cols in (("trail_water", WATER), ("trail_oil", OIL), ("trail_acid", ACID), ("trail_sludge", SLUDGE),
                     ("trail_powder", POWDER)):
    ICONS[_name] = lambda img, c=_cols: leaves(img, *c)
for _name, _cols in (("line_fire", (0xFF6A1A, 0xFFE070)), ("line_sparks", (0x9A7AFF, 0xFFFFFF)), ("line_powder", POWDER),
                     ("line_sludge", SLUDGE)):
    ICONS[_name] = lambda img, c=_cols: lines(img, *c)
for _name, _cols in (("water_to_sludge", (0x3A7AFF, 0x6AAA3A)), ("blood_to_acid", (0xB01A2A, 0x7AFF5A)),
                     ("molten_to_blood", (0xFF7A1A, 0xB01A2A)), ("sludge_to_acid", (0x4A8A2A, 0x9AFF6A)),
                     ("ground_to_sand", (0x7A7E88, 0xE8D08A)), ("strange_change", (0x8FD8FF, 0xFF6AC8))):
    ICONS[_name] = lambda img, c=_cols: changes(img, *c)


@icon
def liquid_to_blasts(img):
    disc(img, 4, 11, 3.0, rgb(0x3A7AFF))
    burst(img, 10, 6, 4)


@icon
def eat_ground(img):
    disc(img, 7, 8, 5.6, rgb(0x7A5A3A))
    line(img, 1, 8, 13, 8, rgb(0x1A1210), 3)
    disc(img, 11, 8, 1.8, rgb(0xFF6AC8))


@icon
def crumble(img):
    for x, y in ((3, 3), (8, 2), (12, 5), (5, 8), (10, 10), (4, 13)):
        disc(img, x, y, 1.6, rgb(0x8A6A4A))
        put(img, [(x, y)], rgb(0xC09A6A))


def pops(img, r, col=0x9A5AD0):
    burst(img, 9, 6, r)
    foe(img, 5, 10, col)


@icon
def ooze_blast(img):
    pops(img, 3)


@icon
def ooze_blast_great(img):
    pops(img, 5)


@icon
def spirit_blast(img):
    pops(img, 3, 0xD8903A)


@icon
def spirit_blast_great(img):
    pops(img, 5, 0xD8903A)


@icon
def turn_acid(img):
    becomes(img, lambda: (disc(img, 10, 10, 4.0, rgb(0x5AD03A)), disc(img, 9, 9, 1.4, rgb(0xE8FFD0))))


def sheen(img, cols):
    """A projectile with a coloured trail."""
    for i in range(9):
        c = cols[i * len(cols) // 9]
        line(img, 1 + i, 12 - i, 2 + i, 11 - i, rgb(c), 2)
    disc(img, 11, 3, 2.2, rgb(cols[-1]))
    put(img, [(11, 2), (12, 3)], rgb(0xFFFFFF))


RAINBOW = (0xFF3A3A, 0xFF9A2A, 0xFFEC4A, 0x4AFF6A, 0x4A8AFF, 0xB84AFF)
for _name, _col in zip(("red", "orange", "yellow", "green", "blue", "purple"), RAINBOW):
    ICONS["tint_" + _name] = lambda img, c=_col: sheen(img, (c,))
ICONS["tint_rainbow"] = lambda img: sheen(img, RAINBOW)


@icon
def tint_none(img):
    for i in range(0, 9, 3):
        put(img, [(2 + i, 12 - i)], rgb(0x6A7A8A))
    for (x0, y0), (x1, y1) in list(zip(ring_points(11, 3, 2.6, 2.6, 0, 360), ring_points(11, 3, 2.6, 2.6, 0, 360)[1:]))[::2]:
        line(img, x0, y0, x1, y1, rgb(0x9AAABA))


@icon
def trail_rainbow(img):
    for i, c in enumerate(RAINBOW):
        line(img, 1, 4 + i, 10, 4 + i, rgb(c))
    disc(img, 12, 7, 2.2, rgb(0xFFFFFF))


@icon
def charge(img):
    disc(img, 7, 8, 3.0, rgb(0x8FD8FF))
    for x0, y0, x1, y1, x2, y2 in ((7, 4, 5, 2, 8, 0), (11, 8, 13, 6, 14, 9), (7, 12, 9, 13, 6, 15), (3, 8, 1, 10, 0, 7)):
        line(img, x0, y0, x1, y1, rgb(0xFFE070))
        line(img, x1, y1, x2, y2, rgb(0xFFFFFF))


@icon
def crowd_power(img):
    for x, y in ((3, 11), (7, 13), (11, 11)):
        foe(img, x, y)
    disc(img, 7, 4, 2.6, rgb(0x8FD8FF))
    for x in (3, 7, 11):
        put(img, [(x, 8)], rgb(0xFFE070))


@icon
def bounce_ray(img):
    bounce_mark(img, lambda: line(img, 7, 11, 13, 3, rgb(0xFF6A8A), 2))


@icon
def throw_rays(img):
    for x, y in ((1, 2), (13, 1), (14, 9), (2, 13), (9, 14)):
        line(img, 7, 7, x, y, rgb(0xFF6A8A))
    disc(img, 7, 7, 2.0, rgb(0xFFFFFF))


@icon
def orbit_rays(img):
    line(img, 7, 0, 7, 14, rgb(0xFF6A8A))
    line(img, 0, 7, 14, 7, rgb(0xFF6A8A))
    line(img, 10, 1, 13, 4, rgb(0x5A6A7A))
    disc(img, 7, 7, 2.0, rgb(0xFFFFFF))


@icon
def shielded(img):
    disc(img, 4, 8, 2.0, rgb(0x8FD8FF))
    pts = ring_points(3, 8, 7, 7, -55, 55)
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        line(img, x0, y0, x1, y1, rgb(0x4AA8FF), 2)
    disc(img, 13, 3, 1.2, rgb(0xE03A3A))


@icon
def steady(img):
    disc(img, 7, 8, 5.4, rgb(0x3A4450))
    disc(img, 7, 8, 4.4, rgb(0xE8ECF0))
    line(img, 7, 8, 7, 5, rgb(0x2A3038))
    line(img, 7, 8, 10, 8, rgb(0xE03A3A))
    line(img, 6, 1, 9, 1, rgb(0x3A4450), 2)


@icon
def homing_staff(img):
    line(img, 9, 14, 13, 4, rgb(0xB07A50), 2)
    disc(img, 13, 3, 1.8, rgb(0x8FD8FF))
    for (x0, y0), (x1, y1) in (((1, 3), (4, 3)), ((4, 3), (7, 6)), ((7, 6), (9, 9))):
        line(img, x0, y0, x1, y1, rgb(0xFFE070))
    put(img, [(8, 7), (9, 7), (9, 8), (7, 9), (8, 9)], rgb(0xFFFFFF))


@icon
def bounce_beams(img):
    bounce_mark(img, lambda: (line(img, 0, 8, 15, 8, rgb(0xFF5A7A), 2), line(img, 0, 8, 15, 8, rgb(0xFFE0E8))))


def vines(img, cx, cy):
    for pts in (((0, -2), (2, -4), (1, -6)), ((2, 0), (4, 2), (6, 1)), ((0, 2), (-2, 4), (-1, 6)), ((-2, 0), (-4, -2), (-6, -1))):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            line(img, cx + x0, cy + y0, cx + x1, cy + y1, rgb(0x4FBF5A), 2)
        put(img, [(cx + pts[-1][0], cy + pts[-1][1])], rgb(0xC8FF8A))


@icon
def throw_vines(img):
    vines(img, 7, 7)
    disc(img, 7, 7, 2.0, rgb(0x8FD8FF))


@icon
def cling_vines(img):
    vines(img, 7, 7)
    foe(img, 7, 7)


@icon
def wider_beams(img):
    for x in range(4, 15):
        h = 1 + (x - 4) // 3
        line(img, x, 7 - h, x, 7 + h, rgb(0xFF6A8A))
    line(img, 4, 7, 14, 7, rgb(0xFFE0E8))
    disc(img, 3, 7, 2.6, rgb(0x9ACAE0))


@icon
def light(img):
    for x, y in ((7, 0), (7, 14), (0, 7), (14, 7), (2, 2), (12, 2), (2, 12), (12, 12)):
        line(img, 7 + (x - 7) * 5 // 7, 7 + (y - 7) * 5 // 7, x, y, rgb(0xFFE070))
    disc(img, 7, 7, 3.2, rgb(0xFFF6C0))


def held(img, col, light):
    """A staff with something at its tip."""
    line(img, 2, 14, 8, 6, rgb(0xB07A50), 2)
    disc(img, 9, 5, 3.0, rgb(col))
    disc(img, 9, 5, 1.4, rgb(light))


@icon
def torch(img):
    held(img, 0xFF9A3C, 0xFFF0A0)
    put(img, [(9, 0), (8, 1), (10, 1)], rgb(0xFFE070))


@icon
def spark_torch(img):
    held(img, 0xB89AFF, 0xFFFFFF)
    for x0, y0, x1, y1 in ((12, 3, 14, 1), (12, 7, 14, 9), (6, 2, 4, 0)):
        line(img, x0, y0, x1, y1, rgb(0xFFE84D))


def arc(img, cx, cy, r, a0, a1, col):
    pts = ring_points(cx, cy, r, r, a0, a1)
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        line(img, x0, y0, x1, y1, rgb(col), 2)


@icon
def ward(img):
    arc(img, 7, 7, 6, 0, 360, 0x4AA8FF)
    line(img, 5, 11, 9, 4, rgb(0xB07A50), 2)
    put(img, [(9, 3), (10, 3)], rgb(0xFFFFFF))


@icon
def front_ward(img):
    arc(img, 6, 7, 7, -80, 80, 0x4AA8FF)
    line(img, 3, 11, 7, 4, rgb(0xB07A50), 2)
    put(img, [(7, 3), (8, 3)], rgb(0xFFFFFF))


@icon
def wisp(img):
    disc(img, 8, 6, 4.0, rgb(0xD8F4FF))
    line(img, 6, 10, 3, 14, rgb(0x9AC8E0), 2)
    put(img, [(7, 5), (10, 5)], rgb(0x2A3A50))


NOTES = {"c": 0, "d": 1, "e": 2, "f": 3, "g": 4, "a": 5, "b": 6, "high_c": 7}


def note(img, kind, step):
    """A note on its line, higher the higher it sounds, over a pipe or a harp."""
    col = 0x9AE07A if kind == "pipe" else 0xFFC46A
    if kind == "pipe":
        line(img, 1, 14, 14, 14, rgb(0xB07A50), 2)
        put(img, [(x, 14) for x in range(4, 14, 3)], rgb(0x3A2A1A))
    else:
        line(img, 1, 4, 1, 14, rgb(0xB07A50), 2)
        line(img, 1, 14, 7, 14, rgb(0xB07A50), 2)
        for x in (3, 5):
            line(img, x, 6 + x // 2, x, 13, rgb(0xF0E0C0))
    y = 11 - step
    disc(img, 9, y, 1.8, rgb(col))
    line(img, 11, y, 11, max(0, y - 5), rgb(col))
    line(img, 11, max(0, y - 5), 13, max(0, y - 5) + 2, rgb(col))


for _kind, _notes in (("pipe", NOTES), ("harp", ("d", "e", "g", "a", "high_c"))):
    for _note in _notes:
        ICONS[f"{_kind}_{_note}"] = lambda img, k=_kind, n=NOTES[_note]: note(img, k, n)


@icon
def nowhere(img):
    for i, (x, y) in enumerate(ring_points(7, 7, 6, 6, 0, 340)):
        if i % 2 == 0:
            put(img, [(x, y)], rgb(0x9B5CFF))
    for x, y in ((7, 3), (7, 4), (6, 6), (8, 6), (7, 8), (6, 11), (8, 11)):
        put(img, [(x, y)], rgb(0x5A6A7A))


@icon
def last_page(img):
    for y in range(1, 15):
        line(img, 3, y, 12 - (1 if y % 3 == 0 else 0), y, rgb(0xE8DCC0))
    for y in (3, 5):
        line(img, 5, y, 10, y, rgb(0x6A5A4A))
    disc(img, 7, 10, 3.0, rgb(0xE03A3A))
    disc(img, 7, 10, 1.4, rgb(0xFFE070))


@icon
def no_recoil(img):
    line(img, 2, 14, 13, 14, rgb(0x6A7A8A))
    line(img, 5, 3, 5, 10, rgb(0xB07A50), 3)
    line(img, 5, 11, 10, 11, rgb(0xB07A50), 3)
    line(img, 11, 3, 14, 6, rgb(0xE03A3A))
    line(img, 14, 3, 11, 6, rgb(0xE03A3A))


@icon
def crackers(img):
    for x, y, r in ((3, 10, 1.6), (7, 5, 2.2), (11, 10, 1.8), (13, 3, 1.2), (7, 13, 1.2)):
        disc(img, x, y, r, rgb(0xFF9A3C))
        put(img, [(x, y)], rgb(0xFFF6C0))


@icon
def charm_blighted(img):
    foe(img, 7, 10, 0x6FBF4A)
    disc(img, 5, 3, 1.6, rgb(0xFF5A8A))
    disc(img, 9, 3, 1.6, rgb(0xFF5A8A))
    for y, w in ((4, 4), (5, 3), (6, 1)):
        line(img, 7 - w, y, 7 + w, y, rgb(0xFF5A8A))


@icon
def raise_dead(img):
    line(img, 1, 14, 14, 14, rgb(0x6A4A32))
    line(img, 1, 13, 14, 13, rgb(0x8A6242))
    foe(img, 7, 8, 0x9FE8D8)
    for x in (3, 12):
        line(img, x, 11, x, 7, rgb(0x4FD0B8))
        put(img, [(x, 6)], rgb(0xD8FFF4))


def write_items():
    """The loose spell item shows the icon of the spell it is."""
    def write(path, data):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")
    spells = sorted(p.stem for p in OUT.glob("*.png"))
    for spell in spells:
        write(ASSETS / f"models/item/spell/{spell}.json",
              {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcana_staves:spell/{spell}"}})
    model = lambda s: {"type": "minecraft:model", "model": f"arcana_staves:item/spell/{s}"}
    write(ASSETS / "items/spell.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:component", "component": "arcana_staves:spell",
        "cases": [{"when": s, "model": model(s)} for s in spells], "fallback": model("spark_bolt")}})
    # Item models can only use pictures of the item atlas; the icons are in the GUI's.
    write(ASSETS.parent / "minecraft/atlases/items.json",
          {"sources": [{"type": "minecraft:directory", "source": "gui/sprites/spell", "prefix": "spell/"}]})


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    glow_particle().save(PARTICLES / "glow.png")
    for name, img in zip(("staff_speck", "staff_star"), staff_specks()):
        img.save(PARTICLES / f"{name}.png")
    custom = {p.stem: p for p in CUSTOM.glob("*.png")} if CUSTOM.is_dir() else {}
    for name, fn in ICONS.items():
        if name in custom:
            continue
        img = canvas()
        fn(img)
        outline(img).save(OUT / f"{name}.png")
    for name, path in custom.items():
        img = Image.open(path).convert("RGBA")
        if img.size != (N, N):
            img = img.resize((N, N), Image.NEAREST)
        img.save(OUT / f"{name}.png")
        if name not in ICONS:
            print(f"note: {path.name} matches no known spell id (kept anyway)")
    write_items()
    print(f"wrote {len(ICONS) - len(set(custom) & set(ICONS))} generated and {len(custom)} hand-made icons to {OUT}")


if __name__ == "__main__":
    main()
