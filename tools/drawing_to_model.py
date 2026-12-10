#!/usr/bin/env python3
"""Turns a front drawing and a side drawing of a staff into a 3D item model (a "skin").

    python3 tools/drawing_to_model.py crescent          # reads drawings/crescent_front.png + crescent_side.png
    python3 tools/drawing_to_model.py --all             # every *_front.png / *_side.png pair in drawings/

How it works (a "visual hull"): a point is solid when it lies inside the silhouette of the front
drawing AND inside the silhouette of the side drawing. Colours are copied from the drawings: the
faces you would see from the front take the front drawing's colours, the faces you would see from
the side take the side drawing's. The solid is cut into axis-aligned boxes (merging neighbours that
have the same colours) and written as a vanilla item model, laid along the same up-right diagonal
as the built-in staves. No element rotations are used.

Drawing rules are in drawings/README.md. In short: staff upright with the top of the head at the top,
transparent or plain background, same pixel scale in both drawings, and pure magenta (255,0,255)
marks the animated gem.

Needs Pillow and numpy. Writes into staves/src/main/resources/assets/arcana_staves/ and docs/skins/.
"""
import argparse
import glob
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import generate_assets as ga  # noqa: E402  (shared helpers: gem texture, GUI fit, display transforms)

ROOT = ga.ROOT
ASSETS = ga.ASSETS
MOD = ga.MOD
DRAWINGS = os.path.join(ROOT, "drawings")
PREVIEWS = os.path.join(ga.DOCS, "skins")
GEM_KEY = np.array([255, 0, 255])
GEM_KEY_TOLERANCE = 12
SQRT2 = math.sqrt(2.0)
FACE_NAMES = ["south", "north", "east", "west", "up", "down"]  # same order as ga.FACES


# --------------------------------------------------------------------------- reading the drawings
def load_view(path, bg_tolerance):
    """Returns (rgb, foreground mask) for one drawing. Transparent pixels, or pixels close to the
    top-left pixel's colour, are background (so a hole inside a ring is a real hole)."""
    arr = np.array(Image.open(path).convert("RGBA"))
    rgb = arr[..., :3].astype(int)
    alpha = arr[..., 3]
    if (alpha < 250).any():
        bg = alpha < 128
    else:
        bg = np.abs(rgb - rgb[0, 0]).sum(axis=2) <= bg_tolerance
    return rgb, ~bg


def crop_rows(rgb, fg):
    rows = np.where(fg.any(axis=1))[0]
    if len(rows) == 0:
        raise SystemExit("a drawing is empty (everything looks like background)")
    return rgb[rows[0]:rows[-1] + 1], fg[rows[0]:rows[-1] + 1]


def axis_column(fg):
    """The staff's centre line: the middle of the lowest fifth of the drawing (the shaft), so a head
    that leans to one side does not shift the whole staff."""
    h = fg.shape[0]
    low = fg[max(0, h - max(1, h // 5)):]
    cols = np.where(low.any(axis=0))[0]
    return (cols[0] + cols[-1] + 1) / 2.0


def build_palette(views, max_colors):
    """views: list of (rgb, fg). Returns (palette list of RGB tuples, [index image per view]).
    Index image values: -2 background, -1 gem, >=0 palette entry."""
    gem = [(np.abs(rgb - GEM_KEY).sum(axis=2) <= GEM_KEY_TOLERANCE) & fg for rgb, fg in views]
    solid = [fg & ~g for (rgb, fg), g in zip(views, gem)]
    pixels = np.concatenate([rgb[m] for (rgb, fg), m in zip(views, solid)]) if any(m.any() for m in solid) \
        else np.zeros((0, 3), int)
    palette = []
    lookup = None
    if len(pixels):
        uniq = np.unique(pixels, axis=0)
        if len(uniq) <= max_colors:
            palette = [tuple(int(v) for v in c) for c in uniq]
            lookup = {tuple(c): i for i, c in enumerate(palette)}
        else:
            q = Image.fromarray(pixels.reshape(-1, 1, 3).astype(np.uint8)).quantize(
                colors=max_colors, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
            pal = q.getpalette()[:3 * max_colors]
            palette = [tuple(pal[i:i + 3]) for i in range(0, len(pal), 3)]
            lookup = None
            quant = np.array(q).reshape(-1)
    images = []
    offset = 0
    for (rgb, fg), g, m in zip(views, gem, solid):
        idx = np.full(fg.shape, -2, dtype=int)
        idx[g] = -1
        n = int(m.sum())
        if n:
            if lookup is not None:
                idx[m] = [lookup[tuple(int(v) for v in c)] for c in rgb[m]]
            else:
                idx[m] = quant[offset:offset + n]
            offset += n
        images.append(idx)
    return palette, images


class View:
    def __init__(self, idx, fg, length):
        self.idx = idx
        self.height = idx.shape[0]
        self.axis = axis_column(fg)
        self.scale = length / self.height  # model units per drawing pixel
        cols = np.where(fg.any(axis=0))[0]
        self.half_width = max(self.axis - cols[0], cols[-1] + 1 - self.axis) * self.scale

    def lookup(self, t, o):
        """t: 0..1 from the bottom of the staff, o: offset to the right of the centre line (model units).
        Returns the index image value, or -2 outside the drawing."""
        row = np.minimum(np.floor((1.0 - t) * self.height).astype(int), self.height - 1)
        col = np.floor(self.axis + o / self.scale).astype(int)
        ok = (t >= 0.0) & (t <= 1.0) & (col >= 0) & (col < self.idx.shape[1])
        out = np.full(t.shape, -2, dtype=int)
        out[ok] = self.idx[row[ok], col[ok]]
        return out


# --------------------------------------------------------------------------- building the solid
def voxelise(front, side, length, pitch):
    """Samples the two silhouettes on an axis-aligned grid in model space. The staff axis runs up the
    diagonal from (X0, Y0); the front drawing's right is the staff's right (down-right in the model),
    the side drawing is the staff seen from its right, so the front of the staff points LEFT there."""
    wf, ws = front.half_width, side.half_width
    lo = -wf / SQRT2 - pitch
    hi = (length + wf) / SQRT2 + pitch
    n = int(math.ceil((hi - lo) / pitch))
    zn = int(math.ceil(ws / pitch)) + 1
    zlo = 8.0 - zn * pitch
    zcount = 2 * zn
    dx = (lo + (np.arange(n) + 0.5) * pitch)[:, None, None]
    dy = (lo + (np.arange(n) + 0.5) * pitch)[None, :, None]
    zo = (zlo + (np.arange(zcount) + 0.5) * pitch - 8.0)[None, None, :]
    h = (dx + dy) / SQRT2
    u = (dx - dy) / SQRT2
    f = front.lookup(np.broadcast_to(h / length, (n, n, 1)), np.broadcast_to(u, (n, n, 1)))
    s = side.lookup(np.broadcast_to(h / length, (n, n, zcount)), np.broadcast_to(-zo, (n, n, zcount)))
    f = np.broadcast_to(f, (n, n, zcount))
    solid = (f >= -1) & (s >= -1)
    return solid, f, s, lo, zlo


def greedy_boxes(code):
    """Merges equal neighbouring cells of an int grid (-1 = empty) into boxes."""
    nx, ny, nz = code.shape
    used = np.zeros(code.shape, dtype=bool)
    boxes = []
    for z in range(nz):
        for y in range(ny):
            for x in range(nx):
                c = code[x, y, z]
                if c < 0 or used[x, y, z]:
                    continue
                x1 = x
                while x1 + 1 < nx and code[x1 + 1, y, z] == c and not used[x1 + 1, y, z]:
                    x1 += 1
                y1 = y
                while y1 + 1 < ny and (code[x:x1 + 1, y1 + 1, z] == c).all() \
                        and not used[x:x1 + 1, y1 + 1, z].any():
                    y1 += 1
                z1 = z
                while z1 + 1 < nz and (code[x:x1 + 1, y:y1 + 1, z1 + 1] == c).all() \
                        and not used[x:x1 + 1, y:y1 + 1, z1 + 1].any():
                    z1 += 1
                used[x:x1 + 1, y:y1 + 1, z:z1 + 1] = True
                boxes.append((x, y, z, x1 + 1, y1 + 1, z1 + 1, int(c)))
    return boxes


def make_boxes(front, side, length, pitch, palette_size):
    solid, f, s, lo, zlo = voxelise(front, side, length, pitch)
    base = palette_size + 1
    code = np.where(solid, (f + 1) * base + (s + 1), -1)
    return greedy_boxes(code), base, lo, zlo


# --------------------------------------------------------------------------- writing the model
def palette_texture(palette):
    g = max(1, int(math.ceil(math.sqrt(max(1, len(palette))))))
    cell = 4
    img = Image.new("RGBA", (g * cell, g * cell), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for i, c in enumerate(palette):
        x, y = (i % g) * cell, (i // g) * cell
        d.rectangle([x, y, x + cell - 1, y + cell - 1], fill=tuple(c) + (255,))
    return img, g


def face_for(desc, g):
    if desc == -1:
        return {"uv": [0, 0, 16, 16], "texture": "#gem"}
    k = 16.0 / g
    cx, cy = desc % g, desc // g
    return {"uv": [round((cx + 0.3) * k, 3), round((cy + 0.3) * k, 3),
                   round((cx + 0.7) * k, 3), round((cy + 0.7) * k, 3)], "texture": "#pal"}


def to_elements(boxes, base, lo, zlo, pitch, g):
    elements, meta = [], []
    for x0, y0, z0, x1, y1, z1, c in boxes:
        fdesc, sdesc = c // base - 1, c % base - 1
        frm = [ga.X0 + lo + x0 * pitch, ga.Y0 + lo + y0 * pitch, zlo + z0 * pitch]
        to = [ga.X0 + lo + x1 * pitch, ga.Y0 + lo + y1 * pitch, zlo + z1 * pitch]
        ff, sf = face_for(fdesc, g), face_for(sdesc, g)
        faces = {"north": ff, "south": ff, "east": sf, "west": sf, "up": sf, "down": sf}
        el = {"from": [round(v, 3) for v in frm], "to": [round(v, 3) for v in to], "faces": faces}
        if fdesc == -1 and sdesc == -1:
            el["shade"] = False
        elements.append(el)
        meta.append((fdesc, sdesc))
    return elements, meta


class Bounds:
    def __init__(self, elements):
        self.elements = elements


# --------------------------------------------------------------------------- preview
def render(elements, meta, palette, gem_rgb, yaw, pitch, S, units):
    ss = 2
    W = int(units * S * ss)
    img = Image.new("RGB", (W, W), (38, 38, 46))
    d = ImageDraw.Draw(img)
    off = (units - 16) / 2.0
    light = (-0.35, 0.8, 0.5)
    ln = math.sqrt(sum(v * v for v in light))
    light = tuple(v / ln for v in light)
    quads = []
    for el, (fdesc, sdesc) in zip(elements, meta):
        frm, to = el["from"], el["to"]
        shade = el.get("shade", True)
        for (normal, flags), name in zip(ga.FACES, FACE_NAMES):
            nz = ga.rot(normal, yaw, pitch)
            if nz[2] <= 0.001:
                continue
            desc = fdesc if name in ("north", "south") else sdesc
            rgb = tuple(min(255, int(v * 1.05)) for v in gem_rgb) if desc == -1 else palette[desc]
            pts = []
            for fx, fy, fz in flags:
                p = (to[0] if fx else frm[0], to[1] if fy else frm[1], to[2] if fz else frm[2])
                pts.append(ga.rot((p[0] - 8, p[1] - 8, p[2] - 8), yaw, pitch))
            b = (0.5 + 0.5 * max(0.0, sum(nz[i] * light[i] for i in range(3)))) if shade else 1.0
            quads.append((sum(p[2] for p in pts) / 4.0, pts, tuple(ga.clamp(v * b) for v in rgb)))
    quads.sort(key=lambda q: q[0])

    def px(p):
        return ((p[0] + 8 + off) * S * ss, (units - (p[1] + 8 + off)) * S * ss)

    for _, pts, col in quads:
        d.polygon([px(p) for p in pts], fill=col)
    x0, x1 = off * S * ss, (off + 16) * S * ss
    d.rectangle([x0, x0, x1, x1], outline=(90, 90, 110), width=2)
    return img.resize((int(units * S), int(units * S)), Image.LANCZOS)


def thumbnail(path, size):
    img = Image.open(path).convert("RGBA")
    bg = Image.new("RGBA", img.size, (38, 38, 46, 255))
    bg.alpha_composite(img)
    bg = bg.convert("RGB")
    bg.thumbnail((size, size), Image.LANCZOS)
    out = Image.new("RGB", (size, size), (38, 38, 46))
    out.paste(bg, ((size - bg.width) // 2, (size - bg.height) // 2))
    return out


def write_preview(name, front_path, side_path, elements, meta, palette, gem_rgb):
    os.makedirs(PREVIEWS, exist_ok=True)
    S, units = 11, 26
    cell = units * S
    sheet = Image.new("RGB", (cell * 4, cell + 30), (28, 28, 34))
    d = ImageDraw.Draw(sheet)
    sheet.paste(thumbnail(front_path, cell), (0, 30))
    sheet.paste(thumbnail(side_path, cell), (cell, 30))
    sheet.paste(render(elements, meta, palette, gem_rgb, 0.0, 0.0, S, units), (2 * cell, 30))
    sheet.paste(render(elements, meta, palette, gem_rgb, math.radians(-38), math.radians(14), S, units), (3 * cell, 30))
    for i, label in enumerate(["your front drawing", "your side drawing", "model, front", f"model, angled ({len(elements)} parts)"]):
        d.text((i * cell + 10, 8), label, fill=(230, 230, 240))
    path = os.path.join(PREVIEWS, f"{name}_preview.png")
    sheet.save(path)
    return path


# --------------------------------------------------------------------------- main
def convert(name, args):
    front_path = os.path.join(DRAWINGS, f"{name}_front.png")
    side_path = os.path.join(DRAWINGS, f"{name}_side.png")
    for p in (front_path, side_path):
        if not os.path.exists(p):
            raise SystemExit(f"missing {p}")
    views = [crop_rows(*load_view(p, args.bg_tolerance)) for p in (front_path, side_path)]
    hf, hs = views[0][0].shape[0], views[1][0].shape[0]
    if abs(hf - hs) / max(hf, hs) > 0.04:
        print(f"  warning: the drawings are different heights ({hf} px front, {hs} px side) after trimming; "
              f"the side drawing is stretched to match. Draw both at the same scale.")
    palette, (fidx, sidx) = build_palette(views, args.max_colors)
    front = View(fidx, views[0][1], args.length)
    side = View(sidx, views[1][1], args.length)

    pitches = [args.pitch] if args.pitch else [0.4, 0.5, 0.6, 0.75, 1.0, 1.25, 1.5]
    for pitch in pitches:
        boxes, base, lo, zlo = make_boxes(front, side, args.length, pitch, len(palette))
        if args.pitch or len(boxes) <= args.max_elements:
            break
    if not boxes:
        raise SystemExit("the two drawings do not overlap: nothing solid was found")

    tex, g = palette_texture(palette)
    elements, meta = to_elements(boxes, base, lo, zlo, pitch, g)
    uses_gem = any(m[0] == -1 or m[1] == -1 for m in meta)
    gem_rgb = tuple(int(v) for v in args.gem.split(","))

    skin = f"skin_{name}"
    tex_dir = os.path.join(ASSETS, "textures", "item")
    os.makedirs(tex_dir, exist_ok=True)
    tex.save(os.path.join(tex_dir, f"{skin}_palette.png"))
    textures = {"particle": f"{MOD}:item/{skin}_palette", "pal": f"{MOD}:item/{skin}_palette"}
    if uses_gem:
        ga.tex_gem(gem_rgb, 400).save(os.path.join(tex_dir, f"{skin}_gem.png"))
        ga.write_json(os.path.join(tex_dir, f"{skin}_gem.png.mcmeta"), {"animation": {"frametime": 5, "interpolate": True}})
        textures["gem"] = f"{MOD}:item/{skin}_gem"

    display = dict(ga.DISPLAY)
    display["gui"] = ga.gui_fit(Bounds(elements))
    ga.write_json(os.path.join(ASSETS, "models", "item", f"{skin}.json"),
                  {"textures": textures, "elements": elements, "display": display, "gui_light": "front"})
    preview = write_preview(name, front_path, side_path, elements, meta, palette, gem_rgb)

    lo3 = [min(e["from"][i] for e in elements) for i in range(3)]
    hi3 = [max(e["to"][i] for e in elements) for i in range(3)]
    print(f"{name}: {len(elements)} parts at pitch {pitch}, {len(palette)} colours{' + animated gem' if uses_gem else ''}; "
          f"bounds x[{lo3[0]:.1f},{hi3[0]:.1f}] y[{lo3[1]:.1f},{hi3[1]:.1f}] z[{lo3[2]:.1f},{hi3[2]:.1f}]")
    if min(lo3) < -16 or max(hi3) > 32:
        print("  warning: the model sticks out of the -16..32 range Minecraft allows; lower --length or draw it thinner")
    print(f"  preview: {os.path.relpath(preview, ROOT)}")
    return elements


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("name", nargs="?", help="skin name (drawings/<name>_front.png and <name>_side.png)")
    ap.add_argument("--all", action="store_true", help="convert every drawing pair in drawings/")
    ap.add_argument("--length", type=float, default=24.0, help="staff length in model units (16 = one block); default 24")
    ap.add_argument("--max-elements", type=int, default=400, help="model part budget; the grid is coarsened to fit (default 400)")
    ap.add_argument("--pitch", type=float, default=0.0, help="fixed grid size in model units (default: automatic)")
    ap.add_argument("--max-colors", type=int, default=64, help="palette size limit; more colours are merged (default 64)")
    ap.add_argument("--gem", default="90,170,255", help="colour of the animated gem as R,G,B (default 90,170,255)")
    ap.add_argument("--bg-tolerance", type=int, default=8, help="how close to the corner colour counts as background (default 8)")
    args = ap.parse_args()
    if args.all:
        names = sorted({os.path.basename(p)[:-len("_front.png")] for p in glob.glob(os.path.join(DRAWINGS, "*_front.png"))})
    elif args.name:
        names = [args.name]
    else:
        ap.error("give a skin name or --all")
    for n in names:
        convert(n, args)


if __name__ == "__main__":
    main()
