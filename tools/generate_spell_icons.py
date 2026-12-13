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
