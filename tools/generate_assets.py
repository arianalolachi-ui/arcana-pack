#!/usr/bin/env python3
"""Generates the 3D staff item models, placeholder textures, item definitions and lang file.

Run from anywhere:  python3 tools/generate_assets.py        (needs Pillow)
Writes into staves/src/main/resources/assets/arcana_staves/ and docs/staff_preview.png.

Design notes
- Each staff is a stack of axis-aligned boxes laid out along the model's up-right diagonal, the
  same orientation vanilla tools use, so the vanilla "handheld" hold pose lines up with it.
  No element rotations are used (fewer ways for the hold pose to come out wrong).
- Textures are tiny procedural placeholders. The gem texture is a vertical strip, animated by a
  .png.mcmeta file. Swap in hand-painted textures any time; keep the file names.
- The display transforms are copied from memory of vanilla's handheld model. Compare with the
  vanilla assets in the game jar and adjust in Blockbench if the hold pose looks off.
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw, ImageFont

MOD = "arcana_staves"
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, ".."))
ASSETS = os.path.join(ROOT, "staves", "src", "main", "resources", "assets", MOD)
DOCS = os.path.join(ROOT, "docs")
FRAMES = 8

# id, display name, wood, metal, gem colours, GUI scale (bigger heads shrink a little to fit the slot)
TIERS = [
    dict(id="apprentice", name="Apprentice Staff", wood=(112, 76, 46), metal=(160, 110, 70), gem=(70, 140, 235), gui=1.0),
    dict(id="adept", name="Adept Staff", wood=(72, 52, 38), metal=(176, 178, 190), gem=(70, 215, 130), gui=1.0),
    dict(id="master", name="Master Staff", wood=(52, 42, 60), metal=(232, 190, 64), gem=(176, 96, 245), gui=0.95),
    dict(id="archmage", name="Archmage Staff", wood=(34, 28, 48), metal=(150, 190, 230), gem=(255, 96, 64), gui=0.9),
    dict(id="celestial", name="Celestial Staff", wood=(236, 226, 200), metal=(244, 208, 96), gem=(120, 255, 245), gui=0.82),
]

DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
}


# --------------------------------------------------------------------------- textures
def clamp(v):
    return max(0, min(255, int(v)))


def tex_wood(base, seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    col = [rnd.randint(-14, 14) for _ in range(16)]
    for y in range(16):
        for x in range(16):
            n = col[x] + rnd.randint(-5, 5)
            if (y + x // 3) % 7 == 0:
                n -= 10
            img.putpixel((x, y), tuple(clamp(c + n) for c in base) + (255,))
    return img


def tex_metal(base, seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = 18 - 36 * (y / 15.0) + rnd.randint(-6, 6)
            if (x + y) % 9 < 2:
                n += 14
            img.putpixel((x, y), tuple(clamp(c + n) for c in base) + (255,))
    return img


def tex_gem(base, seed):
    """Vertical strip of FRAMES 16x16 frames: faceted gem with a pulse and a sweeping glint."""
    img = Image.new("RGBA", (16, 16 * FRAMES))
    for f in range(FRAMES):
        phase = f / FRAMES * 2 * math.pi
        pulse = 0.84 + 0.16 * math.sin(phase)
        glint_pos = (f / FRAMES) * 32.0
        for y in range(16):
            for x in range(16):
                d = max(abs(x - 7.5), abs(y - 7.5))
                facet = 1.0 - d / 11.0
                line = 0.16 if (x == y or x + y == 15) else 0.0
                glint = max(0.0, 1.0 - abs((x + y) - glint_pos) / 3.0) * 0.55
                k = (0.55 + 0.45 * facet) * pulse
                rgb = []
                for c in base:
                    v = c * k + 255 * (glint + line)
                    rgb.append(clamp(v))
                img.putpixel((x, 16 * f + y), tuple(rgb) + (255,))
    return img


# --------------------------------------------------------------------------- geometry
X0 = Y0 = 2.2


def c(k, s=0.0):
    """Centre point at k steps up the staff's diagonal and s steps sideways (up-left is positive)."""
    return (X0 + k - s, Y0 + k + s)


SLIM = 0.8      # cross-section scale for every staff piece (1.0 = the original, bulkier look)
SLIM_MAX = 5.0  # pieces at least this long along an axis keep that length (frame bars)


class Model:
    def __init__(self):
        self.elements = []

    def box(self, center, size, z=(7.0, 9.0), tex="shaft", shade=True):
        cx, cy = center
        sx, sy = (size, size) if isinstance(size, (int, float)) else size
        # Slimmer staves: thin every cross-section (sizes under SLIM_MAX, and depth) around its own centre. Long
        # pieces such as frame bars keep their length, so the layout and the gem's position don't change.
        sx = sx * SLIM if sx < SLIM_MAX else sx
        sy = sy * SLIM if sy < SLIM_MAX else sy
        z = (8 - (8 - z[0]) * SLIM, 8 + (z[1] - 8) * SLIM)
        frm = [cx - sx / 2, cy - sy / 2, z[0]]
        to = [cx + sx / 2, cy + sy / 2, z[1]]
        self.elements.append(self._element(frm, to, tex, shade, len(self.elements)))

    @staticmethod
    def _element(frm, to, tex, shade, idx):
        dx, dy, dz = (to[i] - frm[i] for i in range(3))

        def uv(w, h):
            if tex == "gem":
                return [0, 0, 16, 16]
            w = min(max(w, 0.5), 16.0)
            h = min(max(h, 0.5), 16.0)
            u0 = (idx * 5) % max(1, int(16 - w))
            v0 = (idx * 3) % max(1, int(16 - h))
            return [u0, v0, round(u0 + w, 2), round(v0 + h, 2)]

        t = "#" + tex
        faces = {
            "north": {"uv": uv(dx, dy), "texture": t},
            "south": {"uv": uv(dx, dy), "texture": t},
            "east": {"uv": uv(dz, dy), "texture": t},
            "west": {"uv": uv(dz, dy), "texture": t},
            "up": {"uv": uv(dx, dz), "texture": t},
            "down": {"uv": uv(dx, dz), "texture": t},
        }
        el = {"from": [round(v, 3) for v in frm], "to": [round(v, 3) for v in to], "faces": faces}
        if not shade:
            el["shade"] = False
        return el


GEM_K = 11.2  # staff-axis position of every tier's gem centre


def base(m, wraps):
    for k in range(0, 10):
        m.box(c(k), 2.0, tex="shaft")
    m.box(c(0), 3.0, z=(6.5, 9.5), tex="metal")  # butt cap
    for k in (2.5, 3.5, 6.0, 7.0):
        m.box(c(k), 2.8, z=(6.6, 9.4), tex=wraps)  # grip wraps
    m.box(c(9.6), 3.4, z=(6.3, 9.7), tex="metal")  # collar


def prongs(m, profile, size, z, tex):
    for k, s in profile:
        for sg in (1, -1):
            m.box(c(k, sg * s), size, z=z, tex=tex)


def frame(m, centre, r, t, z, tex):
    gx, gy = centre
    m.box((gx, gy + r), (2 * r + t, t), z=z, tex=tex)
    m.box((gx, gy - r), (2 * r + t, t), z=z, tex=tex)
    m.box((gx - r, gy), (t, 2 * r - t), z=z, tex=tex)
    m.box((gx + r, gy), (t, 2 * r - t), z=z, tex=tex)


def build_apprentice(m):
    base(m, "shaft")
    prongs(m, [(10.4, 1.8), (11.4, 2.0), (12.4, 2.1), (13.2, 2.0)], 1.4, (7.3, 8.7), "shaft")
    m.box(c(GEM_K), 2.6, z=(6.7, 9.3), tex="gem", shade=False)


def build_adept(m):
    base(m, "metal")
    m.box(c(10.6), 3.8, z=(6.2, 9.8), tex="metal")
    prongs(m, [(10.8, 1.9), (11.8, 2.5), (12.8, 2.7), (13.6, 2.3)], 1.5, (7.25, 8.75), "metal")
    m.box(c(GEM_K), 3.0, z=(6.5, 9.5), tex="gem", shade=False)
    for sg in (1, -1):
        m.box(c(10.4, sg * 3.3), 1.1, z=(7.45, 8.55), tex="gem", shade=False)


def build_master(m):
    base(m, "metal")
    m.box(c(10.6), 3.8, z=(6.2, 9.8), tex="metal")
    prongs(m, [(10.2, 1.9), (11.2, 2.6), (12.2, 3.0), (13.0, 3.0), (13.8, 2.5)], 1.6, (7.2, 8.8), "metal")
    m.box(c(GEM_K), 3.4, z=(6.3, 9.7), tex="gem", shade=False)
    m.box(c(14.0), 1.3, z=(7.35, 8.65), tex="metal")
    m.box(c(14.7), 0.9, z=(7.55, 8.45), tex="metal")
    for sg in (1, -1):
        m.box(c(10.0, sg * 4.2), 1.3, z=(7.35, 8.65), tex="gem", shade=False)
        m.box(c(13.6, sg * 4.0), 1.0, z=(7.5, 8.5), tex="gem", shade=False)


def build_archmage(m):
    base(m, "metal")
    m.box(c(10.6), 3.8, z=(6.2, 9.8), tex="metal")
    m.box(c(8.6), 3.2, z=(6.4, 9.6), tex="metal")
    prongs(m, [(9.8, 2.0), (10.8, 2.8), (11.8, 3.3), (12.8, 3.4), (13.6, 3.0)], 1.7, (7.15, 8.85), "metal")
    g = c(GEM_K)
    m.box(g, 3.8, z=(6.1, 9.9), tex="gem", shade=False)
    frame(m, g, 2.6, 0.9, (7.3, 8.7), "metal")
    for dx in (-1, 1):
        for dy in (-1, 1):
            m.box((g[0] + dx * 3.7, g[1] + dy * 3.7), 1.1, z=(7.45, 8.55), tex="gem", shade=False)
    m.box(c(0.5, 0), 1.8, z=(7.1, 8.9), tex="gem", shade=False)  # pommel gem


def build_celestial(m):
    base(m, "metal")
    m.box(c(10.6), 4.0, z=(6.1, 9.9), tex="metal")
    m.box(c(8.4), 3.4, z=(6.3, 9.7), tex="metal")
    m.box(c(2.0), 3.2, z=(6.4, 9.6), tex="metal")
    prongs(m, [(9.4, 2.2), (10.4, 3.2), (11.4, 4.0), (12.4, 4.4), (13.2, 4.2), (14.0, 3.6)], 1.9, (7.05, 8.95), "metal")
    g = c(GEM_K)
    m.box(g, 4.4, z=(5.8, 10.2), tex="gem", shade=False)
    frame(m, g, 3.0, 0.9, (7.25, 8.75), "metal")
    frame(m, g, 4.2, 0.7, (7.4, 8.6), "metal")
    for i in range(6):
        a = math.radians(60 * i + 30)
        zc = 8 + (1.4 if i % 2 else -1.4)
        m.box((g[0] + 5.0 * math.cos(a), g[1] + 5.0 * math.sin(a)), 1.2, z=(zc - 0.6, zc + 0.6), tex="gem", shade=False)
    m.box(c(0.5, 0), 2.2, z=(6.9, 9.1), tex="gem", shade=False)


BUILDERS = [build_apprentice, build_adept, build_master, build_archmage, build_celestial]


# --------------------------------------------------------------------------- files
def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def gui_fit(model, target=15.0):
    """GUI transform that centres the model's x/y bounds in the slot and shrinks it to fit."""
    lo_x = min(e["from"][0] for e in model.elements)
    hi_x = max(e["to"][0] for e in model.elements)
    lo_y = min(e["from"][1] for e in model.elements)
    hi_y = max(e["to"][1] for e in model.elements)
    s = round(min(1.0, target / max(hi_x - lo_x, hi_y - lo_y)), 3)
    tx = round(8 - (lo_x + hi_x) / 2, 3)
    ty = round(8 - (lo_y + hi_y) / 2, 3)
    return {"rotation": [0, 0, 0], "translation": [tx, ty, 0], "scale": [s, s, s]}


FACE_NUDGE = 0.05  # pixels; far too small to see, enough to keep faces off each other's plane


def separate_faces(m):
    """Stop z-fighting (flashing): when two overlapping pieces have a face on the same plane facing the same way,
    push the later piece's face outward a hair. Repeats until no such pair is left."""
    def overlaps(a, b, ax):
        return all(min(a["to"][k], b["to"][k]) - max(a["from"][k], b["from"][k]) > 1e-6 for k in range(3) if k != ax)

    els = m.elements
    for _ in range(50):
        moved = False
        for j, b in enumerate(els):
            for a in els[:j]:
                for ax in range(3):
                    if not overlaps(a, b, ax):
                        continue
                    if abs(a["from"][ax] - b["from"][ax]) < 1e-6:
                        b["from"][ax] = round(b["from"][ax] - FACE_NUDGE, 3)
                        moved = True
                    if abs(a["to"][ax] - b["to"][ax]) < 1e-6:
                        b["to"][ax] = round(b["to"][ax] + FACE_NUDGE, 3)
                        moved = True
        if not moved:
            return
    raise RuntimeError("separate_faces did not settle")


def build_all():
    models = []
    for tier, builder in zip(TIERS, BUILDERS):
        m = Model()
        builder(m)
        separate_faces(m)
        models.append(m)
    return models


def skin_names():
    """Names of the skins made by tools/drawing_to_model.py (models/item/skin_<name>.json)."""
    skins_dir = os.path.join(ASSETS, "models", "item")
    if not os.path.isdir(skins_dir):
        return []
    return sorted(f[len("skin_"):-len(".json")] for f in os.listdir(skins_dir)
                  if f.startswith("skin_") and f.endswith(".json"))


def mesh_skin_names():
    """Names of the Blender skins (tools/blender/build_staves.py: meshes/skin_<name>.obj)."""
    mesh_dir = os.path.join(ASSETS, "meshes")
    if not os.path.isdir(mesh_dir):
        return []
    return sorted(f[len("skin_"):-len(".obj")] for f in os.listdir(mesh_dir)
                  if f.startswith("skin_") and f.endswith(".obj"))


def item_definition(item):
    """Item definition for a staff. With skins present, the staff shows a skin when its
    custom_model_data string matches the skin name (set with /staff skin <name>); otherwise
    the tier's own model. UNVERIFIED against 26.3: the select / custom_model_data format is the
    one introduced in 1.21.4."""
    default = {"type": "minecraft:model", "model": f"{MOD}:item/{item}"}
    if os.path.exists(os.path.join(ASSETS, "meshes", f"{item}.obj")):
        # Drawn from the Blender mesh (tools/blender/build_staves.py, client/mesh/MeshStaffRenderer); the box model
        # stays as the base for hold transforms, the inventory fit and the break particles.
        default = {"type": "minecraft:special", "base": f"{MOD}:item/{item}",
                   "model": {"type": f"{MOD}:mesh", "mesh": f"{MOD}:{item}",
                             "texture": f"{MOD}:textures/item/mesh/{item}.png"}}
    cases = [{"when": name, "model": {"type": "minecraft:model", "model": f"{MOD}:item/skin_{name}"}}
             for name in skin_names()]
    # Blender skins keep the tier's box model as the base (hold transforms, inventory fit).
    cases += [{"when": name, "model": {"type": "minecraft:special", "base": f"{MOD}:item/{item}",
                                       "model": {"type": f"{MOD}:mesh", "mesh": f"{MOD}:skin_{name}",
                                                 "texture": f"{MOD}:textures/item/mesh/skin_{name}.png"}}}
              for name in mesh_skin_names()]
    if not cases:
        return {"model": default}
    return {"model": {
        "type": "minecraft:select",
        "property": "minecraft:custom_model_data",
        "cases": cases,
        "fallback": default,
    }}


def write_assets(models):
    lang = {}
    for i, (tier, m) in enumerate(zip(TIERS, models)):
        tid = tier["id"]
        item = tid + "_staff"
        tex_dir = os.path.join(ASSETS, "textures", "item")
        os.makedirs(tex_dir, exist_ok=True)
        tex_wood(tier["wood"], 100 + i).save(os.path.join(tex_dir, f"{tid}_shaft.png"))
        tex_metal(tier["metal"], 200 + i).save(os.path.join(tex_dir, f"{tid}_metal.png"))
        tex_gem(tier["gem"], 300 + i).save(os.path.join(tex_dir, f"{tid}_gem.png"))
        write_json(os.path.join(tex_dir, f"{tid}_gem.png.mcmeta"),
                   {"animation": {"frametime": 5, "interpolate": True}})

        display = dict(DISPLAY)
        display["gui"] = gui_fit(m)
        model = {
            "textures": {
                "particle": f"{MOD}:item/{tid}_shaft",
                "shaft": f"{MOD}:item/{tid}_shaft",
                "metal": f"{MOD}:item/{tid}_metal",
                "gem": f"{MOD}:item/{tid}_gem",
            },
            "elements": m.elements,
            "display": display,
            "gui_light": "front",
        }
        write_json(os.path.join(ASSETS, "models", "item", f"{item}.json"), model)
        write_json(os.path.join(ASSETS, "items", f"{item}.json"), item_definition(item))
        lang[f"item.{MOD}.{item}"] = tier["name"]
    # Merge, don't replace: the lang file also holds keys written by hand (key bindings, messages).
    lang_path = os.path.join(ASSETS, "lang", "en_us.json")
    if os.path.exists(lang_path):
        with open(lang_path, encoding="utf-8") as f:
            existing = json.load(f)
        existing.update(lang)
        lang = existing
    write_json(lang_path, lang)


# --------------------------------------------------------------------------- preview
FACES = [
    ((0, 0, 1), [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)]),
    ((0, 0, -1), [(1, 0, 0), (0, 0, 0), (0, 1, 0), (1, 1, 0)]),
    ((1, 0, 0), [(1, 0, 1), (1, 0, 0), (1, 1, 0), (1, 1, 1)]),
    ((-1, 0, 0), [(0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)]),
    ((0, 1, 0), [(0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)]),
    ((0, -1, 0), [(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)]),
]


def rot(v, yaw, pitch):
    x, y, z = v
    cy, sy = math.cos(yaw), math.sin(yaw)
    x, z = x * cy + z * sy, -x * sy + z * cy
    cp, sp = math.cos(pitch), math.sin(pitch)
    y, z = y * cp - z * sp, y * sp + z * cp
    return x, y, z


def avg_color(img, boost=1.0):
    r, g, b = img.convert("RGB").resize((1, 1), Image.BOX).getpixel((0, 0))
    return tuple(clamp(v * boost) for v in (r, g, b))


def render_model(tier, model, yaw, pitch, S, size_units, draw_box=True):
    ss = 3
    W = int(size_units * S * ss)
    img = Image.new("RGB", (W, W), (38, 38, 46))
    d = ImageDraw.Draw(img)
    off = (size_units - 16) / 2.0
    tex_dir = os.path.join(ASSETS, "textures", "item")
    colors = {
        "shaft": avg_color(Image.open(os.path.join(tex_dir, f"{tier['id']}_shaft.png"))),
        "metal": avg_color(Image.open(os.path.join(tex_dir, f"{tier['id']}_metal.png"))),
        "gem": tuple(clamp(v * 1.05) for v in tier["gem"]),
    }
    tex_of = {}
    quads = []
    light = (-0.35, 0.8, 0.5)
    ln = math.sqrt(sum(v * v for v in light))
    light = tuple(v / ln for v in light)
    for el in model.elements:
        frm, to = el["from"], el["to"]
        tex = el["faces"]["north"]["texture"][1:]
        shade = el.get("shade", True)
        for normal, flags in FACES:
            nz = rot(normal, yaw, pitch)
            if nz[2] <= 0.001:
                continue
            pts = []
            for fx, fy, fz in flags:
                p = (to[0] if fx else frm[0], to[1] if fy else frm[1], to[2] if fz else frm[2])
                pts.append(rot((p[0] - 8, p[1] - 8, p[2] - 8), yaw, pitch))
            depth = sum(p[2] for p in pts) / 4.0
            b = (0.5 + 0.5 * max(0.0, sum(nz[i] * light[i] for i in range(3)))) if shade else 1.0
            col = tuple(clamp(v * b) for v in colors[tex])
            quads.append((depth, pts, col))
    quads.sort(key=lambda q: q[0])

    def px(p):
        return ((p[0] + 8 + off) * S * ss, (size_units - (p[1] + 8 + off)) * S * ss)

    for depth, pts, col in quads:
        poly = [px(p) for p in pts]
        outline = tuple(clamp(v * 0.55) for v in col)
        d.polygon(poly, fill=col, outline=outline)
    if draw_box:
        x0, y0 = off * S * ss, off * S * ss
        x1, y1 = (off + 16) * S * ss, (off + 16) * S * ss
        d.rectangle([x0, y0, x1, y1], outline=(90, 90, 110), width=2)
    return img.resize((int(size_units * S), int(size_units * S)), Image.LANCZOS)


def write_preview(models):
    os.makedirs(DOCS, exist_ok=True)
    S, units = 11, 26
    cell = units * S
    label_h = 30
    sheet = Image.new("RGB", (cell * len(TIERS), cell * 2 + label_h), (28, 28, 34))
    d = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 18)
    except OSError:
        font = ImageFont.load_default()
    for i, (tier, m) in enumerate(zip(TIERS, models)):
        front = render_model(tier, m, 0.0, 0.0, S, units)
        angled = render_model(tier, m, math.radians(-38), math.radians(14), S, units)
        sheet.paste(front, (i * cell, label_h))
        sheet.paste(angled, (i * cell, label_h + cell))
        d.text((i * cell + 10, 5), f"{tier['name']}  ({len(m.elements)} parts)", fill=(230, 230, 240), font=font)
    sheet.save(os.path.join(DOCS, "staff_preview.png"))


def main():
    models = build_all()
    write_assets(models)
    write_preview(models)
    for tier, m in zip(TIERS, models):
        lo = [min(e["from"][i] for e in m.elements) for i in range(3)]
        hi = [max(e["to"][i] for e in m.elements) for i in range(3)]
        print(f"{tier['id']:10s} parts={len(m.elements):3d} bounds x[{lo[0]:.1f},{hi[0]:.1f}] y[{lo[1]:.1f},{hi[1]:.1f}] z[{lo[2]:.1f},{hi[2]:.1f}]")


if __name__ == "__main__":
    main()
