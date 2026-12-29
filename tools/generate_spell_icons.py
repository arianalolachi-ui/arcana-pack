"""Draws the 16x16 spell icons for the staff screen (our own pixel art; nothing is copied from any game).

Writes staves/src/main/resources/assets/arcana_staves/textures/gui/sprites/spell/<spell id>.png, which Minecraft
stitches into its GUI sprite atlas as arcana_staves:spell/<id>. The staff screen draws each icon on a tile coloured
by the spell's type. Every icon gets a dark one-pixel outline so it reads on any tile colour.

    python tools/generate_spell_icons.py        (needs Pillow)
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "staves/src/main/resources/assets/arcana_staves/textures/gui/sprites/spell"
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
def health_to_mana(img):
    drop(img, 4, 6)
    line(img, 6, 9, 8, 10, rgb(0xFFFFFF))
    disc(img, 11, 11, 3.0, rgb(0x4A8AFF))
    put(img, [(10, 10)], rgb(0xFFFFFF))


def main():
    OUT.mkdir(parents=True, exist_ok=True)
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
    print(f"wrote {len(ICONS) - len(set(custom) & set(ICONS))} generated and {len(custom)} hand-made icons to {OUT}")


if __name__ == "__main__":
    main()
