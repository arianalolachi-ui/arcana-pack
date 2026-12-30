"""Builds the five tier staves as smooth meshes in Blender, saves an editable .blend per staff and exports the OBJ
and texture the mod draws (client/mesh/MeshStaffRenderer).

Run (Blender 5.x, no window):
    blender -b --factory-startup -P tools/blender/build_staves.py
or for one staff (a tier, or a skin such as skin_vaelen):
    blender -b --factory-startup -P tools/blender/build_staves.py -- celestial

Conventions the mod relies on (also for staves you model by hand in Blender):
  * 1 Blender unit = 1 block. The staff stands upright on the origin along +Z, its crystal centred on the Z axis at
    CRYSTAL_HEIGHT (cast/StaffGeometry and the crystal sparkle assume that height).
  * Flat details (frames, rings, prongs) are modelled in the X/Z plane: that face is what the inventory icon shows.
  * Material names: "glow..." is drawn full-bright; a name containing "crystal" also spins slowly and bobs in game.
  * Export: OBJ, Y up, -Z forward, with UVs, normals and materials, triangulated, into
    staves/src/main/resources/assets/arcana_staves/meshes/<id>.obj; the texture goes next to the item textures.
  * Budget: at most MAX_TRIS triangles per staff (drawn every frame for every visible staff).

All shapes, colours and textures here are our own.
"""
import math
import os
import random
import sys

import bmesh
import bpy
from mathutils import Matrix, Vector

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "staves", "src", "main", "resources", "assets", "arcana_staves")
MESH_DIR = os.path.join(ASSETS, "meshes")
TEX_DIR = os.path.join(ASSETS, "textures", "item", "mesh")
BLEND_DIR = os.path.join(ROOT, "art", "staves")

CRYSTAL_HEIGHT = 0.99  # MeshStaffRenderer.CRYSTAL_HEIGHT
MAX_TRIS = 4000
SKIN_MAX_TRIS = 9000   # skins are one-offs with more detail (carved bark); still small for a modern GPU
TEX = 32               # texture height; one 8-pixel colour column per palette entry, each a gradient from bottom
                       # to top; the bottom row is white, for the crystal glints (MeshStaffRenderer)
COLUMN_W = 16           # pixels around for a plain colour column (room for its surface detail)
TIER_TEX_H = 128        # tier textures' height; the bottom TEX_H/32 rows stay white for the crystal glints
# Every column gets a surface by default, so nothing comes out looking like smooth plastic (see surface()).
# Column name -> kind; columns not listed get "matte". "glass" stays clean for the crystal's shimmer.
SURFACE = {"body": "wood", "trim": "metal", "stone": "stone", "moss": "moss", "tassel": "cloth",
           "crystal": "glass", "gem": "glass", "leaf": "none", "petal": "none", "silver": "silver"}
# Per staff overrides of SURFACE: polished metals get a mirror-like band across them instead of a flat colour.
# "clean metal" is "metal" without its single bright pixels: on the master's halo, close to the eye, they look like faults.
TIER_SURFACE = {"master": {"trim": "clean metal"}, "archmage": {"trim": "clean metal"},
                "celestial": {"body": "titanium", "trim": "gold", "silver": "silver", "ring": "blued", "ring_bare": "blued", "hollow": "gold", "orbit": "gold",
                              "orbit_silver": "silver"}}
# The three orbit rings: their metal's stripes are half as strong. On so thin a bar the strong ones are narrower than a
# pixel along the edge, and a pixel there showed the light stripe or the dark one by chance: a broken, dotted outline.
SOFT_STRIPES = {"orbit", "orbit_silver", "ring", "ring_bare"}
METALS = ("gold", "silver", "titanium", "blued")


def surface_kind(tier, column):
    return TIER_SURFACE.get(tier, {}).get(column) or SURFACE.get(column, "matte")
PATTERN_W = {"BARK": 64, "LEAF": 16, "PETAL": 16}  # pattern columns that need more pixels around (default COLUMN_W)
CRACK_DEPTH = 0.23        # how far bark's darkest cracks sink below its ridges, as a fraction of the branch's radius
BARK_REPEAT = 0.32        # blocks of shaft per bark texture repeat (mirrored, so there's no seam)
SKIN_TEX_H = 256          # skins' texture height: sharp bark (the bottom TEX_H/32 rows stay white for glints)
BARK_IMAGE = os.path.join(BLEND_DIR, "textures", "bark.png")  # 64 x 256 photo bark, CC BY-NC 3.0 (see bark.LICENSE.txt); procedural if missing

# Our own palettes, one per staff: a list of colour stops per column (bottom of a part to its top), sRGB 0-255.
# The column order is the texture's left-to-right order.
PALETTES = {
    "apprentice": {"body": ((74, 47, 28), (150, 103, 62)), "trim": ((60, 44, 34), (128, 98, 72)),
                   "crystal": ((40, 90, 200), (150, 205, 255)), "gem": ((40, 90, 200), (150, 205, 255))},
    "adept": {"body": ((52, 40, 34), (112, 88, 70)), "trim": ((88, 92, 100), (200, 206, 214)),
              "crystal": ((24, 140, 80), (140, 255, 180)), "gem": ((24, 140, 80), (140, 255, 180))},
    "master": {"body": ((40, 28, 36), (96, 70, 84)), "trim": ((150, 108, 30), (255, 220, 120)),
               "crystal": ((110, 40, 190), (225, 160, 255)), "gem": ((110, 40, 190), (225, 160, 255))},
    "archmage": {"body": ((34, 38, 56), (84, 94, 130)), "trim": ((92, 120, 150), (200, 225, 245)),
                 "crystal": ((190, 40, 30), (255, 170, 120)), "gem": ((190, 40, 30), (255, 170, 120))},
    # Metals: a titanium hilt, gold fittings, and three rings: gold, soft blue titanium ("ring") and silver. The blue is
    # as light as the gold and silver, with a colour strength halfway between them, so that no ring stands out.
    # The game tints "ring_bare", the same metal without colour, to match the crystal (engine/CrystalColour.metalRamp).
    "celestial": {"body": ((92, 100, 114), (196, 204, 218)), "trim": ((150, 108, 30), (255, 224, 130)),
                  "silver": ((150, 156, 168), (250, 252, 255)),
                  "crystal": ((40, 170, 200), (200, 255, 255)), "gem": ((120, 200, 255), (240, 250, 255)),
                  "ring": ((80, 101, 145), (136, 168, 220), (213, 235, 255)),
                  "ring_bare": ((190, 190, 192), (225, 225, 228), (255, 255, 255)),
                  "hollow": ((34, 23, 8), (84, 58, 18), (190, 146, 62)),  # gold in shadow: inside the crystal's socket
                  "orbit": ((150, 108, 30), (255, 224, 130)), "orbit_silver": ((150, 156, 168), (250, 252, 255))},
    # Skin for a friend's character (stone, bark and antlers, moss, white flowers, pale-blue cloth, gold trim, green
    # energy seams). The crystal fades from water blue at the bottom through gold to white at the tip.
    "skin_vaelen": {"body": "BARK", "trim": ((150, 108, 40), (245, 212, 122)),
                    "crystal": ((70, 140, 228), (120, 182, 240), (236, 186, 78), (250, 214, 128),
                                (255, 253, 246)),
                    "gem": ((40, 170, 110), (150, 255, 190)), "stone": ((150, 140, 120), (215, 206, 182)),
                    "leaf": "LEAF", "petal": "PETAL",
                    "tassel": "TASSEL"},
}

# material name -> (texture column, smooth shading)
MATERIALS = {
    "body": ("body", True),
    "trim": ("trim", True),
    "glow_crystal": ("crystal", False),
    "glow_gem": ("gem", False),
    "setting": ("trim", False),     # flat-sided metal settings for small crystals
    "joint": ("trim", True),       # rounded metal where the bars of a frame meet
    "glow_glass": ("gem", False),   # small crystals, see-through (MeshStaffRenderer: "glass")
    "stone": ("stone", False),
    "moss": ("moss", False),
    "leaf": ("leaf", True),
    "petal": ("petal", True),
    # Glowing flowers (Staff.flowers): petals, heart and stamens.
    "glow_petal": ("petal", True),
    "glow_heart": ("leaf", True),
    "glow_stamen": ("trim", True),
    "tassel": ("tassel", True),  # MeshStaffRenderer swings these with cloth physics (client/TasselPhysics)
    "silver": ("silver", True),
    # "orbit" parts float around the crystal and turn about its centre in game (MeshStaffRenderer, ObjMesh), as the
    # player sees them: "orbit_left" top right to bottom left, "orbit_right" top left to bottom right,
    # "orbit_tumble" top to bottom.
    "rim": ("trim", False),       # the flat rim of a socket, and its inside
    "hollow": ("hollow", False),
    "orbit_left_gold": ("orbit", True),
    "orbit_left_setting": ("trim", False),  # flat-sided gold settings on that ring
    "orbit_right_tint": ("ring", True),  # takes the crystal's colours in game (MeshStaffRenderer: "tint")
    "orbit_tumble_silver": ("orbit_silver", True),
    "glow_orbit_left_glass": ("gem", False),  # its small crystals, see-through (MeshStaffRenderer: "glass")
}


# --------------------------------------------------------------------------- mesh building
class Staff:
    """Collects parts into one mesh: vertices, faces, a material and a UV rule per face."""

    def __init__(self):
        self.verts = []
        self.faces = []
        self.face_mat = []
        self.part_of_face = []
        self.parts = []  # (material, z_min, z_max) per part, for the UV gradient
        self.part_uvs = []  # per part: None, or (across, along) fractions per vertex for a 2D pattern column
        self.flowers = []  # (heart, reach of its light) per glowing flower: the game adds a halo and motes
        self.part_along = {}  # part -> fraction per vertex along its colour gradient, where that isn't by height

    def part_verts(self, part):
        """Vertex indices of one part."""
        start = self.part_uvs[part][0]
        end = self.part_uvs[part + 1][0] if part + 1 < len(self.part_uvs) else len(self.verts)
        return range(start, end)

    def add(self, verts, faces, material, uvs=None, along=None):
        """Adds one part; `material` is one name, or a list with one per face."""
        base = len(self.verts)
        part = len(self.parts)
        zs = [v.z for v in verts]
        per_face = [material] * len(faces) if isinstance(material, str) else material
        self.parts.append((per_face[0], min(zs), max(zs)))
        self.part_uvs.append((base, uvs))
        if along is not None:
            self.part_along[part] = along
        self.verts.extend(Vector(v) for v in verts)
        for f, m in zip(faces, per_face):
            self.faces.append(tuple(base + i for i in f))
            self.face_mat.append(m)
            self.part_of_face.append(part)


def frames_along(path, closed=False):
    """Parallel-transport frames (normal, binormal) along a polyline, so swept tubes don't twist."""
    n = len(path)
    tangents = []
    for i in range(n):
        if closed:
            t = path[(i + 1) % n] - path[(i - 1) % n]
        else:
            t = path[min(i + 1, n - 1)] - path[max(i - 1, 0)]
        tangents.append(t.normalized())
    ref = Vector((0, 0, 1)) if abs(tangents[0].z) < 0.9 else Vector((1, 0, 0))
    nrm = tangents[0].cross(ref).normalized()
    out = []
    for i in range(n):
        if i:
            axis = tangents[i - 1].cross(tangents[i])
            if axis.length > 1e-8:
                nrm = Matrix.Rotation(tangents[i - 1].angle(tangents[i]), 3, axis.normalized()) @ nrm
        out.append((nrm.copy(), tangents[i].cross(nrm).normalized()))
    return out


def bark_columns(height, along, half, width=1.0):
    """Where to put a ring's points across the bark (0..`width`, `half` + 1 of them) so the model's edges run along its
    cracks: by turns in the darkest spot nearby and on the highest ridge."""
    out = [0.0]
    for k in range(1, half):
        sign = 1 if k % 2 else -1
        out.append(min(((k + j / 20) / half * width for j in range(-8, 9)),
                       key=lambda x: sign * height(x, along)))
    return out + [width]


def bark_sink(height, across, along):
    """How far the bark sinks at a spot, as a fraction of the branch's radius: most where the picture is darkest."""
    return CRACK_DEPTH * (1.0 - height(across, along)) ** 1.3


def tube(staff, path, radii, sides, material, closed=False, hand=None, bark=None,
         bark_width=1.0, along=None, around_at=None):
    """A tube swept along a path, radius per point; open tubes get flat end caps. For branches in left and right pairs,
    `hand` (1 right, -1 left) makes the left one, texture included, the mirror image of the right one. It also spreads
    a pattern such as bark over every side: without it, an odd number of sides leaves one with a stretched strip.
    `bark` (from bark_height; needs an even number of sides) sinks the bark's dark cracks into the surface;
    `bark_width` is how much of the bark's width goes around it: less on thin branches, so their cracks are no finer
    than the pole's. `along`, a fraction per point of the path, is its place along the colour gradient, where that isn't
    by height; `around_at`, a fraction per side, where each corner lies across the surface pattern."""
    gradient_at = along
    path = [Vector(p) for p in path]
    if isinstance(radii, (int, float)):
        radii = [radii] * len(path)
    frames = frames_along(path, closed)
    if hand == -1:
        frames = [(-nm, bn) for nm, bn in frames]
    half = sides // 2
    verts, faces, uvs = [], [], []
    run = 0.0
    for idx, (p, r, (nm, bn)) in enumerate(zip(path, radii, frames)):
        if idx:
            run += (p - path[idx - 1]).length
        along = run / BARK_REPEAT % 2.0
        along = along if along <= 1.0 else 2.0 - along      # mirrored repeat: no seam along the length
        if bark:
            columns = bark_columns(bark, along, half, bark_width)
        for s in range(sides):
            a = 2 * math.pi * s / sides
            if bark:
                around = columns[min(s, sides - s)]
                a = math.pi * (around / bark_width if s <= half else 2.0 - around / bark_width)
                sunk = r * (1.0 - bark_sink(bark, around, along))
                verts.append(p + sunk * (math.cos(a) * nm + math.sin(a) * bn))
                uvs.append((around, along))
                continue
            verts.append(p + r * (math.cos(a) * nm + math.sin(a) * bn))
            if around_at:
                around = around_at[s]
            elif hand:  # out over half the sides and back over the rest
                around = s / half if s <= half else (sides - s) / (sides - half)
            else:
                around = 1.0 - abs(2.0 * s / sides - 1.0)
            uvs.append((around, along))  # mirrored around: no seam either
    rings = len(path)
    for i in range(rings if closed else rings - 1):
        j = (i + 1) % rings
        for s in range(sides):
            s2 = (s + 1) % sides
            faces.append((i * sides + s, i * sides + s2, j * sides + s2, j * sides + s))
    if not closed:
        faces.append(tuple(reversed(range(sides))))
        faces.append(tuple(range((rings - 1) * sides, rings * sides)))
    staff.add(verts, faces, material, uvs, [a for a in gradient_at for _ in range(sides)] if gradient_at else None)


def lathe(staff, profile, sides, material, x=0.0, y=0.0):
    """A round piece along +Z from (radius, z) pairs."""
    tube(staff, [(x, y, z) for _, z in profile], [r for r, _ in profile], sides, material)


def socketed(staff, profile, sides, material, mouth, tip):
    """A round piece like `lathe`, with a pointed six-sided socket sunk into its top: `mouth` is the (radius, z) of the
    socket's corners, `tip` the z of its bottom. One closed solid: outside, flat rim, socket walls."""
    verts = [p for r, z in profile for p in polygon(sides, r, z)] + polygon(6, *mouth, 0.5) + [(0, 0, tip)]
    verts = [Vector(v) for v in verts]
    last, hexagon = (len(profile) - 1) * sides, len(profile) * sides
    faces = [(i * sides + s, i * sides + (s + 1) % sides, (i + 1) * sides + (s + 1) % sides, (i + 1) * sides + s)
             for i in range(len(profile) - 1) for s in range(sides)]
    faces.append(tuple(reversed(range(sides))))
    mats = [material] * len(faces)
    i, j = 0, -1  # walk around the rim, joining the round edge to the six corners by the shorter diagonal each time
    while i < sides or j < 5:
        ahead_out, ahead_in = (i + 1) / sides - (j + 0.5) / 6, (j + 1.5) / 6 - i / sides
        if i < sides and (j == 5 or abs(ahead_out) <= abs(ahead_in)):
            faces.append((last + i, last + (i + 1) % sides, hexagon + j % 6))
            i += 1
        else:
            faces.append((last + i % sides, hexagon + (j + 1) % 6, hexagon + j % 6))
            j += 1
        mats.append("rim")
    faces += [(hexagon + s, hexagon + (s + 1) % 6, hexagon + 6) for s in range(6)]
    mats += ["hollow"] * 6
    uvs = [(1.0 - abs(2.0 * s / sides - 1.0), 0) for _ in profile for s in range(sides)]
    uvs += [(0.15 + 0.7 * (s % 2), 0) for s in range(6)] + [(0.5, 0)]
    staff.add(verts, faces, mats, uvs)


def ring(staff, centre, radius, thickness, material, normal=(0, 1, 0), segments=32, sides=8, even=False):
    """A torus around `centre`, in the plane facing `normal`. With `even` the texture runs evenly along both halves from
    the lowest point to the highest (by height, as elsewhere, a big ring's top and bottom would stretch it), and the metal's
    dark line lies just behind the ring's edge as seen from the front, not on it, where it showed in some pixels only."""
    nrm = Vector(normal).normalized()
    a = nrm.orthogonal().normalized()
    b = nrm.cross(a).normalized()
    c = Vector(centre)
    path = [c + radius * (math.cos(2 * math.pi * k / segments) * a + math.sin(2 * math.pi * k / segments) * b)
            for k in range(segments)]
    up = Vector((a.z, b.z))  # which way is up, in the ring's plane
    around = [0.0, 0.25, 0.34, 0.75, 1.0, 0.75, 0.34, 0.25] if even else None  # by side; 0 is the front, so sides is 8
    along = [math.acos(max(-1.0, min(1.0, -(p - c).z / (radius * up.length)))) / math.pi for p in path] if even else None
    tube(staff, path, thickness, sides, material, closed=True, along=along, around_at=around)


def bezier(p0, p1, p2, steps):
    p0, p1, p2 = Vector(p0), Vector(p1), Vector(p2)
    return [(1 - t) ** 2 * p0 + 2 * (1 - t) * t * p1 + t * t * p2 for t in (i / steps for i in range(steps + 1))]


def prong(staff, p0, p1, p2, r0, r1, material, steps=10, sides=7, hand=None, bark=None, bark_width=1.0):
    """A curved horn tapering from r0 to r1 (`hand`, `bark`, `bark_width`: see tube)."""
    path = bezier(p0, p1, p2, steps)
    tube(staff, path, [r0 + (r1 - r0) * i / steps for i in range(steps + 1)], sides, material, hand=hand, bark=bark,
         bark_width=bark_width)


def crystal(staff, centre, radius, top, bottom, sides, material, band=0.25, twist=0.0):
    """A faceted gem: a point, a band of two rings, a point. Flat-shaded through its material."""
    c = Vector(centre)
    verts = [c + Vector((0, 0, -bottom))]
    for k, (z, scale) in enumerate(((-band * radius, 1.0), (band * radius, 0.92))):
        for s in range(sides):
            a = 2 * math.pi * (s + 0.5 * k) / sides + twist
            verts.append(c + Vector((scale * radius * math.cos(a), scale * radius * math.sin(a), z)))
    verts.append(c + Vector((0, 0, top)))
    faces = []
    lo, hi, top_i = 1, 1 + sides, 1 + 2 * sides
    for s in range(sides):
        s2 = (s + 1) % sides
        faces.append((0, lo + s2, lo + s))
        faces.append((lo + s, lo + s2, hi + s))
        faces.append((lo + s2, hi + s2, hi + s))
        faces.append((hi + s, hi + s2, top_i))
    staff.add(verts, faces, material)


def sliced(verts, faces, cuts):
    """Cuts flat faces along level planes (z values). The game colours a crystal by height at its corners
    (MeshStaffRenderer), so long facets need corners along their length to show the whole gradient; the facets stay
    flat, so the cuts don't show."""
    verts = [Vector(v) for v in verts]
    for z in cuts:
        crossing, out = {}, []
        def at(i, j):
            key = (min(i, j), max(i, j))
            if key not in crossing:
                a, b = verts[key[0]], verts[key[1]]
                crossing[key] = len(verts)
                verts.append(a + (b - a) * ((z - a.z) / (b.z - a.z)))
            return crossing[key]
        for f in faces:
            side = [0 if abs(verts[i].z - z) < 1e-6 else 1 if verts[i].z > z else -1 for i in f]
            if min(side) >= 0 or max(side) <= 0:
                out.append(tuple(f))
                continue
            for keep in (1, -1):
                part = []
                for k, i in enumerate(f):
                    j, sj = f[(k + 1) % len(f)], side[(k + 1) % len(f)]
                    if side[k] in (keep, 0):
                        part.append(i)
                    if side[k] * sj < 0:
                        part.append(at(i, j))
                out.append(tuple(part))
        faces = out
    return verts, faces


def levels(lo, hi, n):
    """n - 1 evenly spaced heights between lo and hi, for sliced()."""
    return [lo + (hi - lo) * k / n for k in range(1, n)]


def gem(staff, centre, shapes, cuts, material="glow_crystal"):
    """A crystal made of one or more closed shapes, (vertices, faces) around the origin, sliced at `cuts`. Its
    outline is centred on the axis, where the game spins it."""
    verts, faces = [], []
    xs, ys = ([p[k] for v, _ in shapes for p in v] for k in (0, 1))
    centre = Vector(centre) - Vector(((min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2, 0))
    for v, f in shapes:
        v, f = sliced(v, f, cuts)
        faces += [tuple(len(verts) + i for i in face) for face in f]
        verts += [centre + p for p in v]
    staff.add(verts, faces, material)


def stacked(rows, bottom=None, top=None):
    """A closed shape from rows of corners (same count, lowest first), ending in a point where one is given and in a
    flat face where not. Neighbouring rows are joined by triangles, so uneven rows still give flat facets."""
    n = len(rows[0])
    verts = [Vector(p) for row in rows for p in row]
    faces = []
    for r in range(len(rows) - 1):
        for s in range(n):
            a, b, c, d = r * n + s, r * n + (s + 1) % n, (r + 1) * n + (s + 1) % n, (r + 1) * n + s
            normal = (verts[b] - verts[a]).cross(verts[d] - verts[a])
            flat = normal.length > 1e-12 and abs((verts[c] - verts[a]).dot(normal.normalized())) < 1e-6
            faces += [(a, b, c, d)] if flat else [(a, b, c), (a, c, d)]
    last = (len(rows) - 1) * n
    if bottom is None:
        faces.append(tuple(reversed(range(n))))
    else:
        verts.append(Vector(bottom))
        faces += [(len(verts) - 1, (s + 1) % n, s) for s in range(n)]
    if top is None:
        faces.append(tuple(range(last, last + n)))
    else:
        verts.append(Vector(top))
        faces += [(last + s, last + (s + 1) % n, len(verts) - 1) for s in range(n)]
    return verts, faces


def polygon(n, radius, z, turn=0.0):
    """n corners around the axis; `turn` in corner steps (0.5 = halfway to the next corner)."""
    return [(radius * math.cos(2 * math.pi * (s + turn) / n), radius * math.sin(2 * math.pi * (s + turn) / n), z)
            for s in range(n)]


# One crystal shape per tier, plainest to finest; all centred on the staff's axis at CRYSTAL_HEIGHT.
def rough_shard():
    """Apprentice: a raw, uneven chunk, as it came out of the rock."""
    angles = [math.radians(a) for a in (8, 74, 140, 214, 292)]
    low = zip(angles, (0.031, 0.026, 0.032, 0.025, 0.030), (-0.028, -0.016, -0.032, -0.020, -0.026))
    high = zip(angles, (0.034, 0.037, 0.030, 0.036, 0.029), (0.034, 0.016, 0.030, 0.008, 0.026))
    rows = [[(r * math.cos(a), r * math.sin(a), z) for a, r, z in row] for row in (low, high)]
    return [stacked(rows, bottom=(-0.006, 0.005, -0.058), top=(0.012, -0.007, 0.076))]


def quartz_point():
    """Adept: a clean six-sided quartz column with a point at each end."""
    return [stacked([polygon(6, 0.031, -0.012), polygon(6, 0.031, 0.044)], bottom=(0, 0, -0.035), top=(0, 0, 0.086))]


def cut_jewel():
    """Master: a jeweller's cut: a flat top, a wide sparkling belt and a deep point."""
    return [stacked([polygon(8, 0.034, -0.032, 0.5), polygon(8, 0.058, 0.004), polygon(8, 0.058, 0.012),
                     polygon(8, 0.043, 0.034, 0.5), polygon(8, 0.030, 0.044)], bottom=(0, 0, -0.072))]


def ring_gem(staff, centre, angle, material, setting, surface=0.222, width=1.0, length=1.0, foot=(0.0090, 0.0062)):
    """A small four-sided crystal on the outside of an upright ring or frame around `centre`, pointing straight out
    from it at `angle`. It stands on a flared setting that grows out of the metal, whose outside is `surface` from the
    centre, so the crystal never enters it. The setting's `foot` (half its size along and across the ring) is narrow
    across: on a round bar a wide one's corners would come out of the bar's front and back as thin spikes. The colour runs
    from the crystal's foot to its tip, whichever way it points."""
    out = Vector((math.cos(angle), 0, math.sin(angle)))
    along, across = Vector((-math.sin(angle), 0, math.cos(angle))), Vector((0, 1, 0))
    def square(reach, long, wide):  # corners along and across the ring, `reach` from its centre
        return [Vector(centre) + out * reach + d * width for d in (along * long, across * wide, -along * long, -across * wide)]
    sides = [(s, (s + 1) % 4, 4 + (s + 1) % 4, 4 + s) for s in range(4)]
    staff.add(square(surface - 0.007, *foot) + square(surface + 0.0055 * length, 0.0110, 0.0110), sides + [(4, 5, 6, 7)],
              setting)
    # The foot rests a hair above the setting.
    base, widest, tip = surface + 0.0055 * length + 0.0002, surface + 0.0155 * length, surface + 0.0470 * length
    staff.add(square(base, 0.0075, 0.0075) + square(widest, 0.0125, 0.0125) + [Vector(centre) + out * tip],
              sides + [(4 + s, 4 + (s + 1) % 4, 8) for s in range(4)], material,
              along=[0.0] * 4 + [(widest - base) / (tip - base)] * 4 + [1.0])


def spike(base, tip, radius, sides=5, shoulder=0.62):
    """A slim crystal from base to tip: a point, an almost straight body that widens a little, a long point."""
    base, tip = Vector(base), Vector(tip)
    d = (tip - base)
    u = d.normalized().orthogonal().normalized()
    w = d.normalized().cross(u)
    ring_at = lambda k, r: [base + d * k + r * (math.cos(2 * math.pi * s / sides) * u + math.sin(2 * math.pi * s / sides) * w)
                            for s in range(sides)]
    return stacked([ring_at(0.14, radius * 0.72), ring_at(shoulder, radius)], bottom=base, top=tip)


def crystal_cluster():
    """Archmage: a tall spike with smaller ones bursting out around its foot."""
    out = [spike((0, 0, -0.074), (0, 0, 0.112), 0.020, sides=6)]
    for k in range(6):
        a = 2 * math.pi * k / 6 + 0.2
        c, s = math.cos(a), math.sin(a)
        reach, rise = ((0.048, 0.040), (0.044, 0.010), (0.047, 0.026))[k % 3]  # opposite pairs match: it spins true
        out.append(spike((c * 0.004, s * 0.004, -0.048), (c * reach, s * reach, rise), 0.0125))
    return out


def long_star():
    """Celestial: a six-pointed star around the axis, drawn out into a long spike above and below."""
    points, notches = polygon(6, 0.070, 0.0), polygon(6, 0.027, 0.0, 0.5)
    verts, faces = points + notches, []
    for tip, shoulder in ((0.120, 0.030), (-0.100, -0.026)):
        ring_, apex = len(verts), len(verts) + 6
        verts += polygon(6, 0.021, shoulder, 0.5) + [(0, 0, tip)]
        for k in range(6):
            p = (k - 1) % 6  # the notch and shoulder before point k; k is the one after it
            faces += [(6 + p, k, ring_ + p), (k, 6 + k, ring_ + k), (ring_ + p, k, ring_ + k), (ring_ + p, ring_ + k, apex)]
    return [(verts, faces)]


def shaft(staff, top, r_bottom, r_top, material="body", bulges=(), sides=12, steps=24):
    """Tapered shaft from 0 to `top`, with optional (z, extra radius, width) bulges such as knots or wraps."""
    profile = []
    for i in range(steps + 1):
        z = top * i / steps
        r = r_bottom + (r_top - r_bottom) * i / steps
        for bz, extra, width in bulges:
            r += extra * math.exp(-((z - bz) / width) ** 2)
        profile.append((r, z))
    lathe(staff, profile, sides, material)


# --------------------------------------------------------------------------- the five tiers (our own designs)
H = CRYSTAL_HEIGHT


def build_apprentice(s):
    shaft(s, 0.90, 0.017, 0.015, bulges=((0.28, 0.004, 0.03), (0.55, 0.003, 0.025), (0.82, 0.002, 0.02)))
    lathe(s, [(0.003, -0.02), (0.015, -0.005), (0.019, 0.03), (0.015, 0.05)], 10, "trim")  # butt cap
    for z in (0.30, 0.36):
        ring(s, (0, 0, z), 0.019, 0.005, "trim", normal=(0, 0, 1), segments=16, sides=6)  # leather wrap
    # Three twigs grow from the top and curl up around the crystal.
    for k in range(3):
        a = 2 * math.pi * k / 3 + 0.3
        d = Vector((math.cos(a), math.sin(a), 0))
        prong(s, (0, 0, 0.86), d * 0.085 + Vector((0, 0, 0.95)), d * 0.04 + Vector((0, 0, 1.10)), 0.014, 0.005, "body")
    gem(s, (0, 0, H), rough_shard(), levels(-0.058, 0.076, 9))


def build_adept(s):
    shaft(s, 0.88, 0.017, 0.015)
    lathe(s, [(0.003, -0.03), (0.017, -0.01), (0.022, 0.03), (0.016, 0.05)], 12, "trim")
    for z in (0.25, 0.42, 0.62):
        ring(s, (0, 0, z), 0.018, 0.006, "trim", normal=(0, 0, 1), segments=16, sides=6)
    lathe(s, [(0.015, 0.84), (0.040, 0.88), (0.038, 0.92), (0.016, 0.94)], 14, "trim")  # collar
    for k in range(4):
        a = math.pi / 4 + k * math.pi / 2
        d = Vector((math.cos(a), math.sin(a), 0))
        prong(s, d * 0.035 + Vector((0, 0, 0.92)), d * 0.11 + Vector((0, 0, 0.98)), d * 0.035 + Vector((0, 0, 1.08)),
              0.014, 0.005, "trim")
    gem(s, (0, 0, H), quartz_point(), levels(-0.035, 0.086, 9))
    for sx in (-1, 1):
        crystal(s, (sx * 0.06, 0, 0.88), 0.012, 0.016, 0.016, 4, "glow_gem")


def build_master(s):
    shaft(s, 0.86, 0.017, 0.015, bulges=((0.35, 0.003, 0.05),))
    lathe(s, [(0.003, -0.04), (0.018, -0.015), (0.024, 0.02), (0.016, 0.05)], 14, "trim")
    for z in (0.40, 0.46, 0.52):
        ring(s, (0, 0, z), 0.018, 0.005, "trim", normal=(0, 0, 1), segments=16, sides=6)
    lathe(s, [(0.015, 0.82), (0.045, 0.86), (0.036, 0.89), (0.015, 0.90)], 16, "trim")
    ring(s, (0, 0, H), 0.105, 0.013, "trim", normal=(0, 1, 0), segments=36)  # halo around the crystal
    for sx in (-1, 1):  # arms from the collar up to the halo
        prong(s, (sx * 0.02, 0, 0.88), (sx * 0.09, 0, 0.88), (sx * 0.095, 0, 0.94), 0.012, 0.010, "trim")
    lathe(s, [(0.012, H + 0.10), (0.016, H + 0.125), (0.003, H + 0.20)], 8, "trim")  # spire on the halo
    gem(s, (0, 0, H), cut_jewel(), levels(-0.072, 0.044, 8))
    for angle in (0, math.pi):  # a small crystal on either side of the halo, pointing outward
        ring_gem(s, (0, 0, H), angle, "glow_glass", "setting", surface=0.118, width=0.95, length=0.85)


def build_archmage(s):
    shaft(s, 0.84, 0.018, 0.016)
    lathe(s, [(0.004, -0.05), (0.018, -0.03), (0.026, 0.01), (0.017, 0.04)], 14, "trim")
    crystal(s, (0, 0, -0.015), 0.016, 0.016, 0.03, 6, "glow_gem")  # pommel gem
    lathe(s, [(0.016, 0.58), (0.026, 0.61), (0.026, 0.66), (0.016, 0.69)], 14, "trim")
    lathe(s, [(0.015, 0.80), (0.048, 0.85), (0.040, 0.89), (0.016, 0.90)], 16, "trim")
    # A pointed diamond frame around the crystal, with swept wings below it.
    top, left, bottom, right = (0, 0, H + 0.16), (-0.10, 0, H), (0, 0, 0.88), (0.10, 0, H)
    for a, b in ((bottom, left), (left, top), (top, right), (right, bottom)):
        tube(s, [Vector(a), Vector(b)], 0.011, 8, "trim")
    for sx in (-1, 1):
        prong(s, (sx * 0.025, 0, 0.86), (sx * 0.17, 0, 0.86), (sx * 0.16, 0, 1.02), 0.016, 0.004, "trim")
        # A collar closes the frame's side corner, where the two bars' ends leave a gap. The small crystal on it points
        # outward (and is short: the wing's tip curves in close beside it).
        collar = ((0.0865, 0.0095), (0.0935, 0.0142), (0.1035, 0.0150), (0.1110, 0.0122), (0.1145, 0.0085))
        tube(s, [(sx * x, 0, H) for x, _ in collar], [r for _, r in collar], 12, "joint")
        ring_gem(s, (0, 0, H), 0 if sx > 0 else math.pi, "glow_glass", "setting", surface=0.1145, width=0.85,
                 length=0.70, foot=(0.0062, 0.0062))  # it stands on the collar's end, which is as narrow both ways
    gem(s, (0, 0, H), crystal_cluster(), levels(-0.074, 0.112, 10))


def build_celestial(s):
    """Polished metals: a slim titanium hilt with gold fittings and silver bands, and above it, floating free, three
    rings that each turn a different way around the crystal: an outer gold ring with six crystals top right to bottom
    left, a ring of soft blue titanium just inside it top left to bottom right, and a tilted silver ring top to bottom. Turning
    on different axes they sweep out nested spheres, so each sits inside the last with a gap and they never pass
    through each other."""
    top = 0.635  # low enough that the outer ring clears the petals when it swings past them at the bottom of its bob
    shaft(s, top - 0.036, 0.016, 0.014, steps=14)  # ends below the socket; it is straight, so it needs few bands
    lathe(s, [(0.004, -0.06), (0.018, -0.035), (0.028, 0.0), (0.018, 0.04)], 16, "trim")   # butt cap
    crystal(s, (0, 0, -0.03), 0.018, 0.018, 0.04, 8, "glow_gem")                           # pommel gem
    for z in (0.22, 0.44):
        lathe(s, [(0.015, z - 0.025), (0.025, z), (0.015, z + 0.025)], 14, "silver")
    # The head, with a socket the crystal's lower spike would fit if it came down: the spike's own shape (long_star:
    # 0.021 wide where it is 0.074 long), a hair larger all round.
    depth = 0.0625
    socketed(s, [(0.014, top - 0.05), (0.032, top), (0.030, top + 0.028), (0.0245, top + 0.040)], 18, "trim",
             (depth * 0.021 / 0.074, top + 0.039), top + 0.039 - depth)
    for k in range(4):  # slender petals reaching up toward the crystal
        a = math.pi / 4 + 2 * math.pi * k / 4
        d = Vector((math.cos(a), math.sin(a), 0))
        prong(s, d * 0.024 + Vector((0, 0, top + 0.03)), d * 0.065 + Vector((0, 0, top + 0.05)),
              d * 0.05 + Vector((0, 0, top + 0.105)), 0.006, 0.0015, "trim", steps=8, sides=6)
    gem(s, (0, 0, H), long_star(), (-0.075, -0.050, 0.060, 0.090))  # few cuts: the rings use most of the budget
    # The floating rings (they bob 0.017 up and down in game, MeshStaffRenderer).
    ring(s, (0, 0, H), 0.21, 0.012, "orbit_left_gold", normal=(0, 1, 0), segments=48, even=True)
    ring(s, (0, 0, H), 0.178, 0.008, "orbit_right_tint", normal=(math.sin(0.12), math.cos(0.12), 0), segments=48,
         even=True)
    ring(s, (0, 0, H), 0.152, 0.008, "orbit_tumble_silver", normal=(math.sin(1.0), math.cos(1.0), 0.35),
         segments=48, even=True)
    for k in range(6):  # small crystals around the outside of the gold ring, pointing outward and turning with it
        ring_gem(s, (0, 0, H), 2 * math.pi * k / 6 + math.pi / 6, "glow_orbit_left_glass", "orbit_left_setting")


# --------------------------------------------------------------------------- skins (friends' requests, our own models)
def octa(staff, centre, axis, length, width, thickness, material, back=0.0, side=None):
    """A flattened, pointed leaf shape (8 triangles) from `centre` along `axis`: petals, plates."""
    c, d = Vector(centre), Vector(axis).normalized()
    s = (Vector(side) if side is not None else d.orthogonal()).normalized()
    s = (s - d * s.dot(d)).normalized()
    n = d.cross(s).normalized()
    mid = c + d * (length * 0.45)
    verts = [c - d * back, mid + s * width, mid + n * thickness, mid - s * width, mid - n * thickness, c + d * length]
    faces = [(0, 1, 2), (0, 2, 3), (0, 3, 4), (0, 4, 1), (5, 2, 1), (5, 3, 2), (5, 4, 3), (5, 1, 4)]
    staff.add(verts, faces, material)


def blade(staff, base, direction, up, length, width, material, profile, curl=0.35, droop=0.25, stations=4):
    """A thin curved blade (leaf or petal): folded slightly along its midrib, edges curling toward `up`, drooping
    along its length. Its UVs run across (0 left edge, 0.5 midrib, 1 right edge) and along (0 base, 1 tip) for a
    pattern column. `profile(t)` is the half-width at t (0..1), as a fraction of `width`."""
    b, d, u = Vector(base), Vector(direction).normalized(), Vector(up).normalized()
    u = (u - d * u.dot(d)).normalized()
    side = d.cross(u).normalized()
    thick = width * 0.08
    verts, faces, uvs = [], [], []
    for i in range(stations + 1):
        tt = i / stations
        c = b + d * (length * tt) - u * (droop * length * tt * tt)
        w = width * profile(tt)
        lift = u * (curl * w)
        verts += [c - side * w + lift, c + u * thick, c + side * w + lift, c - u * thick]
        uvs += [(0.0, tt), (0.5, tt), (1.0, tt), (0.5, tt)]
    for i in range(stations):
        o, q = 4 * i, 4 * (i + 1)
        for k in range(4):
            k2 = (k + 1) % 4
            faces.append((o + k, o + k2, q + k2, q + k))
    faces.append((3, 2, 1, 0))
    last = 4 * stations
    faces.append((last, last + 1, last + 2, last + 3))
    staff.add(verts, faces, material, uvs)


def leaf_profile(t):
    return 0.12 + 0.88 * math.sin(math.pi * min(1.0, t * 1.05)) ** 0.9 * (1.0 - 0.15 * t)


def petal_profile(t):
    return (0.30 + 0.70 * math.sin(math.pi * (0.12 + 0.70 * t))) * (1.0 - t ** 5 * 0.85)


def leaves(staff, centre, normal, size, count=4, turn=0.0):
    """A small sprig of leaves fanning out from `centre`, roughly facing `normal`."""
    nrm = Vector(normal).normalized()
    a = nrm.orthogonal().normalized()
    b = nrm.cross(a).normalized()
    c = Vector(centre)
    for k in range(count):
        ang = turn + 2 * math.pi * k / count + 0.35 * math.sin(k * 2.3)
        d = (math.cos(ang) * a + math.sin(ang) * b + nrm * 0.45).normalized()
        blade(staff, c, d, nrm, size * (0.85 + 0.3 * ((k * 37) % 7) / 7), size * 0.38, "leaf", leaf_profile,
              curl=0.30, droop=0.22)


def flower(staff, centre, normal, size, turn=0.0):
    """A small white five-petal flower facing `normal`: cupped, rounded petals, a domed centre and gold stamens. It
    glows: always bright, with a halo and motes added by the game (FlowerGlow)."""
    nrm = Vector(normal).normalized()
    a = nrm.orthogonal().normalized()
    b = nrm.cross(a).normalized()
    c = Vector(centre)
    for k in range(5):
        ang = turn + 2 * math.pi * k / 5
        d = math.cos(ang) * a + math.sin(ang) * b
        blade(staff, c + d * size * 0.08, (d + nrm * 0.35).normalized(), nrm, size, size * 0.46, "glow_petal",
              petal_profile, curl=0.45, droop=-0.10)
    octa(staff, c + nrm * size * 0.02, nrm, size * 0.22, size * 0.20, size * 0.20, "glow_heart", back=size * 0.10)
    staff.flowers.append((c + nrm * size * 0.35, size * 3.6))
    for k in range(5):
        ang = turn + 2 * math.pi * (k + 0.5) / 5
        d = math.cos(ang) * a + math.sin(ang) * b
        tip = c + nrm * size * 0.30 + d * size * 0.12
        octa(staff, tip, (d * 0.4 + nrm).normalized(), size * 0.10, size * 0.05, size * 0.05, "glow_stamen",
             back=size * 0.18)


def blob(staff, centre, radius, material, squash=0.65, sides=5, rings=4, seed=0):
    """A lumpy little mound (moss tufts)."""
    rnd = random.Random(seed)
    c = Vector(centre)
    profile = []
    for i in range(rings + 1):
        ang = math.pi * i / rings
        r = max(0.002, radius * math.sin(ang) * (0.85 + 0.3 * rnd.random()))
        profile.append((r, c.z - radius * squash * math.cos(ang)))
    lathe(staff, profile, sides, material, x=c.x, y=c.y)


def ribbon(staff, path, widths, thickness, material, side=(1, 0, 0), pattern=False):
    """A flat strip of cloth along a path, its face in the plane of `side` (closed, so it has a back)."""
    path = [Vector(p) for p in path]
    sd = Vector(side).normalized()
    verts, faces = [], []
    for i, (p, w) in enumerate(zip(path, widths)):
        tng = (path[min(i + 1, len(path) - 1)] - path[max(i - 1, 0)]).normalized()
        s = (sd - tng * sd.dot(tng)).normalized()
        n = tng.cross(s).normalized()
        w = max(w, 0.001)
        verts += [p - s * w + n * thickness, p + s * w + n * thickness, p + s * w - n * thickness,
                  p - s * w - n * thickness]
    for i in range(len(path) - 1):
        o, q = 4 * i, 4 * (i + 1)
        for k in range(4):
            k2 = (k + 1) % 4
            faces.append((o + k, o + k2, q + k2, q + k))
    faces.append((3, 2, 1, 0))
    last = 4 * (len(path) - 1)
    faces.append((last, last + 1, last + 2, last + 3))
    uvs = None
    if pattern:  # across the width, and along from the far end (0) to the start (1)
        n = len(path) - 1
        uvs = [(a, 1.0 - i / n) for i in range(len(path)) for a in (0.0, 1.0, 1.0, 0.0)]
    staff.add(verts, faces, material, uvs)


# The Vaelen crystal: radius, height above and below its centre, sides, band (see crystal()).
VAELEN_GEM = (0.062, 0.13, 0.10, 8, 0.3)


def stone_cup(s, top):
    """The stone cup on top of the shaft, centred on the axis, with a socket cut in its top in the shape of the
    crystal's lower half (same facets and slope), so the crystal would sit in it exactly; the crystal floats above."""
    radius, _, below, sides, band = VAELEN_GEM
    rim_z = top + 0.035
    open_r = 0.040                                    # the socket's opening
    slope = (below - band * radius) / radius          # depth per unit of radius on the crystal's lower facets
    depth = open_r * slope
    profile = [(0.018, top - 0.03), (0.040, top - 0.005), (0.054, top + 0.02), (0.056, rim_z)]
    out_n = sides * 2
    verts, faces = [], []
    for r_, z in profile:
        for k in range(out_n):
            a = 2 * math.pi * k / out_n
            verts.append(Vector((r_ * math.cos(a), r_ * math.sin(a), z)))
    for i in range(len(profile) - 1):
        for k in range(out_n):
            k2 = (k + 1) % out_n
            faces.append((i * out_n + k, i * out_n + k2, (i + 1) * out_n + k2, (i + 1) * out_n + k))
    faces.append(tuple(reversed(range(out_n))))      # bottom
    rim = (len(profile) - 1) * out_n                  # first vertex of the top outer ring
    hole = len(verts)
    for j in range(sides):                            # socket rim, lined up with the crystal's lower ring
        a = 2 * math.pi * j / sides
        verts.append(Vector((open_r * math.cos(a), open_r * math.sin(a), rim_z)))
    bottom = len(verts)
    verts.append(Vector((0, 0, rim_z - depth)))
    for j in range(sides):
        j2 = (j + 1) % sides
        o0, o1, o2 = rim + 2 * j, rim + 2 * j + 1, rim + (2 * j + 2) % out_n
        faces.append((hole + j, o0, o1))              # the flat top between the rim and the socket
        faces.append((hole + j, o1, hole + j2))
        faces.append((hole + j2, o1, o2))
        faces.append((hole + j, hole + j2, bottom))   # the socket's facets
    s.add(verts, faces, "stone")


def build_vaelen(s):
    """Living stone and wood: a gnarled bark shaft wrapped in roots, stone plates, green energy seams, a pale-blue
    banner, antlers cradling the crystal, moss and small white flowers."""
    top = 0.86

    def centre_at(z):  # the shaft wanders a little, like a branch, and comes back to the axis under the crystal
        settle = max(0.0, min(1.0, (top - z) / 0.18))
        settle = settle * settle * (3 - 2 * settle)
        return Vector((0.010 * math.sin(z * 9.0) * settle, 0.008 * math.sin(z * 6.5 + 1.0) * settle, z))

    def radius_at(z):
        r = 0.020 - 0.004 * z / top
        for bz, extra, width in ((0.20, 0.004, 0.03), (0.47, 0.004, 0.03), (0.66, 0.003, 0.025)):
            r += extra * math.exp(-((z - bz) / width) ** 2)
        return 0.90 * r

    # The shaft: an uneven, lumpy cross-section with a couple of knots, so light catches it like a real branch.
    knots = ((0.40, 1.2, 0.0050), (0.62, 4.0, 0.0040), (0.15, 2.6, 0.0036))
    sides, rings = 28, 60
    height = bark_height(PATTERN_W["BARK"], SKIN_TEX_H)
    verts, faces, uvs = [], [], []
    for i in range(rings + 1):
        z = top * i / rings
        c = centre_at(z)
        along = (z / BARK_REPEAT) % 2.0
        along = along if along <= 1.0 else 2.0 - along
        columns = bark_columns(height, along, sides // 2)
        for k in range(sides):
            across = columns[min(k, sides - k)]
            a = math.pi * (across if k <= sides // 2 else 2.0 - across)
            carve = radius_at(z) * bark_sink(height, across, along)
            lump = 0.07 * math.sin(3 * a + 4.0 * z) + 0.05 * math.sin(5 * a - 9.0 * z + 1.0) \
                + 0.03 * math.sin(2 * a + 13.0 * z + 2.0)
            rr = radius_at(z) * (1.0 + lump) - carve * min(1.0, z / 0.03, (top - z) / 0.03)
            for kz, ka, kr in knots:
                da = math.atan2(math.sin(a - ka), math.cos(a - ka))
                rr += kr * math.exp(-((z - kz) / 0.028) ** 2 - (da / 0.55) ** 2)
            verts.append(c + Vector((rr * math.cos(a), rr * math.sin(a), 0)))
            uvs.append((across, along))
    for i in range(rings):
        for k in range(sides):
            k2 = (k + 1) % sides
            faces.append((i * sides + k, i * sides + k2, (i + 1) * sides + k2, (i + 1) * sides + k))
    faces.append(tuple(reversed(range(sides))))
    faces.append(tuple(range(rings * sides, (rings + 1) * sides)))
    s.add(verts, faces, "body", uvs)

    # Two roots spiral up the shaft.
    for phase in (0.0, math.pi):
        pts, radii = [], []
        for i in range(24):
            f = i / 23
            z = 0.06 + 0.64 * f
            ang = phase + 2 * math.pi * 1.6 * f
            rr = radius_at(z) + 0.0025
            pts.append(centre_at(z) + Vector((rr * math.cos(ang), rr * math.sin(ang), 0)))
            radii.append(0.005 * (1.0 - 0.6 * f))
        tube(s, pts, radii, 6, "body", bark=height, bark_width=0.35)

    # Green energy seams in the bark.
    for ang0 in (0.9, 0.9 + math.pi):
        pts = []
        for i in range(14):
            f = i / 13
            z = 0.14 + 0.50 * f
            ang = ang0 + 0.35 * math.sin(f * 11.0)
            rr = radius_at(z) + 0.0015
            pts.append(centre_at(z) + Vector((rr * math.cos(ang), rr * math.sin(ang), 0)))
        tube(s, pts, 0.0018, 4, "glow_gem")

    # Stone foot and two stone plates.
    crystal(s, (0, 0, 0.015), 0.032, 0.04, 0.04, 5, "stone", band=0.45, twist=0.3)
    for z, ang in ((0.33, 0.3), (0.56, 3.6)):
        c = centre_at(z)
        out = Vector((math.cos(ang), math.sin(ang), 0))
        octa(s, c + out * (radius_at(z) - 0.003) - Vector((0, 0, 0.03)), (0, 0, 1), 0.06, 0.015, 0.008, "stone",
             side=out.cross(Vector((0, 0, 1))))

    # Gold bands and a stone cup at the top.
    for z in (0.26, 0.76):
        c = centre_at(z)
        ring(s, c, radius_at(z) + 0.002, 0.0045, "trim", normal=(0, 0, 1), segments=12, sides=5)
    stone_cup(s, top)
    # Two little branches under the crystal, each with a cloth tassel hanging from its tip. The tassels hang
    # straight down here (their rest pose); in game they swing (material "tassel": MeshStaffRenderer).
    for sx in (-1, 1):
        root = centre_at(0.79)
        prong(s, (root.x + sx * 0.006, root.y, 0.79), (sx * 0.075, 0, 0.785), (sx * 0.112, 0, 0.83), 0.010, 0.004,
              "body", steps=8, sides=10, hand=sx, bark=height, bark_width=0.7)
        leaves(s, (sx * 0.112, 0, 0.830), (sx * 0.5, -0.3, 1.0), 0.018, count=3, turn=0.4 * sx)
        hang = Vector((sx * 0.112, 0.0, 0.815))
        steps = 12
        path = [hang - Vector((0, 0, 0.32 * k / steps)) for k in range(steps + 1)]
        widths = [0.011, 0.017, 0.019, 0.019, 0.019, 0.019, 0.019, 0.018, 0.017, 0.014, 0.009, 0.004, 0.0]
        ribbon(s, path, widths, 0.0018, "tassel", side=(1, 0, 0), pattern=True)
        octa(s, hang + Vector((0, 0, -0.004)), (0, 0, 1), 0.016, 0.007, 0.007, "trim", back=0.006)  # gold bead

    # Antlers: two big ones in the X/Z plane with a tine each, two small ones leaning back (behind the crystal).
    # They grow out of the cup: their flat ends are deep in its stone, below the socket, and they leave it almost level
    # before they rise, which keeps them well clear of the crystal.
    for sx in (-1, 1):
        prong(s, (sx * 0.035, 0, top + 0.010), (sx * 0.165, 0, top + 0.015), (sx * 0.12, 0, H + 0.13), 0.015, 0.004,
              "body", steps=14, sides=10, hand=sx, bark=height, bark_width=0.85)
        prong(s, (sx * 0.129, 0, H - 0.02), (sx * 0.19, 0, H + 0.01), (sx * 0.21, 0, H + 0.08), 0.008, 0.002,
              "body", steps=6, sides=8, hand=sx, bark=height, bark_width=0.6)
    for sx in (-1, 1):
        prong(s, (sx * 0.021, 0.026, top + 0.007), (sx * 0.085, 0.106, top + 0.025), (sx * 0.07, 0.11, H + 0.05),
              0.010, 0.003, "body", steps=8, sides=8, hand=sx, bark=height, bark_width=0.6)

    def on_pole(degrees, z):  # a spot on the shaft's surface, and the way it faces
        out = Vector((math.cos(math.radians(degrees)), math.sin(math.radians(degrees)), 0))
        return centre_at(z) + out * (radius_at(z) - 0.001), out

    # Sprigs of leaves on the cup, the shaft and a branch.
    for k, ((x, y, z), out, size) in enumerate((((0.054, 0.016, top + 0.026), (0.054, 0.016, 0), 0.030),
                                                ((-0.052, -0.020, top + 0.026), (-0.052, -0.020, 0), 0.028),
                                                ((0.008, 0.058, top + 0.022), (0.008, 0.058, 0), 0.026),
                                                (*on_pole(19, 0.60), 0.026), (*on_pole(211, 0.37), 0.024),
                                                ((0.028, -0.009, 0.788), (0.028, -0.022, 0), 0.024))):
        leaves(s, (x, y, z), Vector(out).normalized() + Vector((0, 0, 0.6)), size, count=4, turn=k * 1.3)

    # Small white flowers scattered like on his shoulders and antlers.
    for c, n, size, turn in (((0.060, -0.016, top + 0.040), (0.7, -0.5, 0.5), 0.022, 0.2),
                             ((-0.058, -0.026, top + 0.038), (-0.7, -0.5, 0.5), 0.020, 1.1),
                             ((0.150, -0.006, H + 0.02), (0.5, -0.6, 0.6), 0.018, 0.5),
                             ((-0.128, -0.006, H + 0.10), (-0.4, -0.6, 0.7), 0.016, 2.0),
                             (on_pole(-45, 0.615)[0], (0.5, -0.8, 0.3), 0.018, 0.9),
                             (on_pole(225, 0.385)[0], (-0.5, -0.8, 0.3), 0.016, 1.7),
                             ((0.036, -0.009, 0.797), (0.4, -0.8, 0.4), 0.015, 0.4)):
        flower(s, c, n, size, turn)

    crystal(s, (0, 0, H), VAELEN_GEM[0], VAELEN_GEM[1], VAELEN_GEM[2], VAELEN_GEM[3], "glow_crystal", band=VAELEN_GEM[4])


BUILDERS = {
    "apprentice": build_apprentice,
    "adept": build_adept,
    "master": build_master,
    "archmage": build_archmage,
    "celestial": build_celestial,
    "skin_vaelen": build_vaelen,
}


# --------------------------------------------------------------------------- texture, materials, objects
def gradient(stops, t):
    """Colour at t (0..1) along evenly spaced stops."""
    f = t * (len(stops) - 1)
    k = min(int(f), len(stops) - 2)
    a, b = stops[k], stops[k + 1]
    return [a[ch] + (b[ch] - a[ch]) * (f - k) for ch in range(3)]


def smooth(e0, e1, x):
    k = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return k * k * (3 - 2 * k)


def tassel_colour(across, along):
    """Cloth like the friend's arm tassels: cream with a pale-blue middle panel fading out to the edges, a thin gold
    edge, and a gold pointed tip (along = 0 is the tip, 1 the top)."""
    cream, blue, gold = (238, 232, 214), (150, 196, 236), (226, 182, 82)
    centre = 1.0 - smooth(0.16, 0.32, abs(across - 0.5))
    col = [cream[c] + (blue[c] - cream[c]) * centre * (0.75 + 0.25 * along) for c in range(3)]
    edge = smooth(0.40, 0.47, abs(across - 0.5))
    tip = 1.0 - smooth(0.12, 0.22, along)
    g = max(edge * 0.8, tip)
    return [col[c] + (gold[c] - col[c]) * g for c in range(3)]


def column_width(spec):
    return PATTERN_W.get(spec, COLUMN_W) if isinstance(spec, str) else COLUMN_W


def column_layout(pal):
    """Left edge (pixels) of each column, and the texture width."""
    starts, x = [], 0
    for c in pal:
        starts.append(x)
        x += column_width(pal[c])
    return starts, x


def bark_from_image(w, h):
    """The bark picture (BARK_IMAGE) as rows of RGB 0-255, bottom row first, resampled to w x h; None if absent."""
    if not os.path.exists(BARK_IMAGE):
        return None
    src = bpy.data.images.load(BARK_IMAGE, check_existing=True)
    sw, sh = src.size
    pix = list(src.pixels)
    out = []
    for y in range(h):
        sy = min(sh - 1, int((y + 0.5) * sh / h))
        row = []
        for x in range(w):
            sx = min(sw - 1, int((x + 0.5) * sw / w))
            i = (sy * sw + sx) * 4
            row.append([pix[i] * 255.0, pix[i + 1] * 255.0, pix[i + 2] * 255.0])
        out.append(row)
    bpy.data.images.remove(src)
    return out


def bark_height(w, h):
    """The bark as a height map (0 = deepest crack, 1 = highest ridge), from its brightness, softened a little so
    the carved surface stays smooth. Returns a sampler f(across, along) for the shaft's UV fractions."""
    rows = bark_from_image(w, h) or bark_pixels(w, h, 7)
    lum = [[0.30 * c[0] + 0.55 * c[1] + 0.15 * c[2] for c in row] for row in rows]
    # Box blur: 1 pixel across, 3 along (cracks run lengthwise).
    soft = [[sum(lum[min(h - 1, max(0, y + dy))][min(w - 1, max(0, x + dx))]
                 for dy in range(-3, 4) for dx in range(-1, 2)) / 21.0 for x in range(w)] for y in range(h)]
    flat = sorted(v for row in soft for v in row)
    lo, hi = flat[len(flat) // 50], flat[-len(flat) // 50]
    norm = [[max(0.0, min(1.0, (v - lo) / (hi - lo))) for v in row] for row in soft]

    def sample(across, along):
        # Same mapping as the patterned UVs in to_object, so carving and texture line up.
        x = (0.03 + 0.94 * across) * w - 0.5
        y = (0.04 + 0.92 * along) * h - 0.5
        x0, y0 = int(math.floor(x)), int(math.floor(y))
        fx, fy = x - x0, y - y0
        def at(xx, yy):
            return norm[min(h - 1, max(0, yy))][min(w - 1, max(0, xx))]
        top = at(x0, y0) * (1 - fx) + at(x0 + 1, y0) * fx
        bot = at(x0, y0 + 1) * (1 - fx) + at(x0 + 1, y0 + 1) * fx
        return top * (1 - fy) + bot * fy
    return sample


def bark_pixels(w, h, seed):
    """Our own bark: long, gently wandering vertical fissures between lighter ridges, with vertical grain streaks
    and fine colour noise. Rows run bottom to top; the UVs mirror the wraps, so there are no seams."""
    rnd = random.Random(seed)
    deep, dark, ridge, light = (38, 26, 17), (70, 50, 32), (108, 80, 51), (140, 108, 70)
    fissures = [(x0 + rnd.uniform(-0.8, 0.8), rnd.uniform(0.5, 1.1), rnd.uniform(0, 6.3), rnd.uniform(0.7, 1.0))
                for x0 in [i * w / 5 + 2.4 for i in range(5)]]
    streak = [1.0 + (rnd.random() - 0.5) * 0.22 for _ in range(w)]   # grain: each column a little lighter/darker
    out = []
    for y in range(h):
        row = []
        for x in range(w):
            d = 9.0
            for fx, amp, ph, width in fissures:
                cx = fx + amp * math.sin(y * 2 * math.pi / h + ph)   # one slow wander per repeat
                d = min(d, abs(x - cx) / width)
            if d < 0.75:
                base = deep
            elif d < 1.5:
                base = dark
            else:
                k = min(1.0, (d - 1.5) / 2.0)
                base = [ridge[c] + (light[c] - ridge[c]) * k for c in range(3)]
            n = streak[x] * (1.0 + (rnd.random() - 0.5) * 0.08)
            row.append([min(255.0, base[c] * n) for c in range(3)])
        out.append(row)
    return out


def leaf_colour(across, along):
    """A leaf: darker green at the stem, lighter toward the tip, a pale midrib, side veins and a darker rim."""
    side = abs(across - 0.5) * 2.0                     # 0 on the midrib, 1 at the edge
    base = gradient(((44, 86, 34), (70, 122, 46), (104, 156, 66)), along)
    vein = (side * 0.9 - along * 1.1 + 2.0) * 4.0 % 1.0
    k = 1.0
    if side < 0.12:
        k = 1.35                                       # midrib
    elif vein < 0.14:
        k = 1.15                                       # side veins, angled toward the tip
    if side > 0.85:
        k *= 0.78                                      # rim
    return [min(255.0, c * k) for c in base]


def petal_colour(across, along):
    """A white petal: a yellow-green blush at its base, faint veins along it, a creamy edge."""
    side = abs(across - 0.5) * 2.0
    white, blush, cream = (250, 250, 244), (214, 226, 150), (238, 232, 214)
    col = [blush[c] + (white[c] - blush[c]) * smooth(0.05, 0.35, along) for c in range(3)]
    if abs(math.sin(across * math.pi * 7.0)) > 0.93 and along > 0.15:
        col = [c * 0.94 for c in col]                  # faint veins
    edge = smooth(0.75, 1.0, side) * 0.6
    return [col[c] + (cream[c] - col[c]) * edge for c in range(3)]


def _hash(ix, iy, seed):
    h = (ix * 374761393 + iy * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def vnoise(x, y, seed, wrap_x=None):
    """Smooth value noise in about 0..1 (cells of size 1); wraps across at wrap_x cells if given."""
    x0, y0 = math.floor(x), math.floor(y)
    fx, fy = x - x0, y - y0
    sx, sy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    def at(ix, iy):
        return _hash(ix % wrap_x if wrap_x else ix, iy, seed)
    top = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * sx
    bot = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * sx
    return top + (bot - top) * sy


def surface(kind, col, across, along, px, py, w, h, soft=False):
    """Default surface detail painted over a column's colour so no material looks like smooth plastic.
    across/along are 0..1 in the column, px/py its pixel, w/h the column's pixel size; `soft` halves a
    metal's stripes around their mean, so the colour stays the same."""
    if kind in ("glass", "none"):
        return col
    a, v = across * 6.0, along * h / 16.0                 # noise space: ~6 cells around, a cell per 16 px along
    if kind == "wood":                                    # grain: long streaks along the staff, a few dark lines
        streak = vnoise(a * 2.5, v * 0.25, 11, wrap_x=15)
        line = abs(math.sin((across * 9.0 + 0.8 * vnoise(a, v * 0.3, 12, wrap_x=6)) * math.pi))
        k = 0.84 + 0.26 * streak - 0.14 * (line > 0.93) + 0.06 * (_hash(px, py, 13) - 0.5)
    elif kind in ("metal", "clean metal"):                # brushed: fine streaks, tarnished patches, sparkle
        brush = _hash(px, py // 6, 21)
        tarnish = vnoise(a * 0.8, v * 0.6, 22, wrap_x=5)
        k = 0.90 + 0.10 * brush - 0.16 * max(0.0, 0.55 - tarnish)
        if kind == "metal":
            k += 0.18 * (_hash(px, py, 23) > 0.985)
    elif kind == "stone":                                 # mottled, speckled, with small pits
        mottle = vnoise(a * 1.2, v * 1.2, 31, wrap_x=7)
        k = 0.82 + 0.24 * mottle + 0.14 * (_hash(px, py, 32) - 0.5) - 0.18 * (_hash(px, py, 33) > 0.95)
    elif kind == "moss":                                  # fuzzy, uneven greens
        k = 0.78 + 0.30 * vnoise(a * 2.0, v * 2.0, 41, wrap_x=12) + 0.20 * (_hash(px, py, 42) - 0.5)
    elif kind == "cloth":                                 # woven threads, a soft fold shading and fibre noise
        weave = 1.0 if (px // 1 + py // 2) % 2 == 0 else 0.0
        thread = 0.5 + 0.5 * math.sin(px * math.pi)       # light thread, dark gap
        fold = vnoise(a * 0.7, v * 0.5, 51, wrap_x=4)
        k = 0.86 + 0.06 * weave + 0.05 * thread + 0.12 * fold + 0.05 * (_hash(px, py, 52) - 0.5)
    elif kind in METALS:
        # Polished metal: a bright reflected band and a softer second one across the part, a dark core line
        # between them (like a horizon reflected in a rod), and fine brushing along it. No single bright pixels: on the
        # rings, close to the eye, they look like faults.
        g = lambda c, w: math.exp(-((across - c) / w) ** 2)
        refl = 0.58 + 0.62 * g(0.27, 0.09) + 0.28 * g(0.72, 0.07) - 0.22 * g(0.50, 0.07) - 0.12 * g(0.0, 0.10)
        brush = _hash(px, py // 8, 71)
        contrast = {"gold": 1.0, "silver": 1.25, "titanium": 0.85, "blued": 0.95}[kind]
        if soft:
            refl = 0.676 + 0.5 * (refl - 0.676)  # 0.676: the mean of the line above
        k = (1.0 + (refl - 1.0) * contrast) * (0.95 + 0.07 * brush)
    else:                                                 # matte: gentle mottling and grain
        k = 0.90 + 0.14 * vnoise(a, v, 61, wrap_x=6) + 0.06 * (_hash(px, py, 62) - 0.5)
    return [max(0.0, min(255.0, c * k)) for c in col]


def make_texture(tier):
    """A small gradient texture: one 8-pixel column per palette entry, its first stop at the bottom."""
    name = f"{tier}_staff" if not tier.startswith("skin_") else tier
    pal = PALETTES[tier]
    starts, w = column_layout(pal)
    columns = list(pal)
    th = SKIN_TEX_H if tier.startswith("skin_") else TIER_TEX_H
    img = bpy.data.images.get(name) or bpy.data.images.new(name, w, th, alpha=True)
    rnd = random.Random(sum(map(ord, tier)))
    bark = bark_from_image(PATTERN_W["BARK"], th) or bark_pixels(PATTERN_W["BARK"], th, sum(map(ord, tier)))
    px = [0.0] * (w * th * 4)
    owner = []
    for k, c in enumerate(columns):
        owner += [k] * column_width(pal[c])
    for y in range(th):  # Blender rows run bottom to top
        t = y / (th - 1)
        for x in range(w):
            k = owner[x]
            spec = pal[columns[k]]
            lx = x - starts[k]
            if spec == "TASSEL":
                col = tassel_colour((lx + 0.5) / column_width(spec), t)
            elif spec == "LEAF":
                col = leaf_colour((lx + 0.5) / column_width(spec), t)
            elif spec == "PETAL":
                col = petal_colour((lx + 0.5) / column_width(spec), t)
            elif spec == "BARK":
                col = bark[y][lx]
            else:
                col = gradient(spec, t)
            if spec != "BARK":
                kind = surface_kind(tier, columns[k])
                if kind in METALS:
                    col = gradient(spec, 0.35 + 0.45 * t)  # metal: little dark-to-light fade, the band does the work
                col = surface(kind, col, (lx + 0.5) / column_width(spec), t, lx, y, column_width(spec), th,
                              columns[k] in SOFT_STRIPES)
            jitter = 1.0 + (rnd.random() - 0.5) * 0.04
            i = (y * w + x) * 4
            for ch in range(3):
                px[i + ch] = min(1.0, col[ch] / 255.0 * jitter)
            if y < th // TEX:
                px[i:i + 3] = [1.0, 1.0, 1.0]  # highlight row: crystal glints sample this white (no UV uses it)
            px[i + 3] = 1.0
    img.pixels = px
    os.makedirs(TEX_DIR, exist_ok=True)
    img.filepath_raw = os.path.join(TEX_DIR, name + ".png")
    img.file_format = "PNG"
    img.save()
    return img


def make_material(name, img):
    mat = bpy.data.materials.get(name) or bpy.data.materials.new(name)
    mat.use_nodes = True
    nodes, links = mat.node_tree.nodes, mat.node_tree.links
    nodes.clear()
    out = nodes.new("ShaderNodeOutputMaterial")
    tex = nodes.new("ShaderNodeTexImage")
    tex.image = img
    tex.interpolation = "Closest"
    if name.startswith("glow"):
        shader = nodes.new("ShaderNodeEmission")
        links.new(tex.outputs["Color"], shader.inputs["Color"])
        links.new(shader.outputs[0], out.inputs["Surface"])
    else:
        shader = nodes.new("ShaderNodeBsdfPrincipled")
        links.new(tex.outputs["Color"], shader.inputs["Base Color"])
        links.new(shader.outputs[0], out.inputs["Surface"])
    return mat


def to_object(tier, staff, img):
    pal = PALETTES[tier]
    columns = list(pal)
    starts, tex_w = column_layout(pal)
    mesh = bpy.data.meshes.new(img.name)
    mesh.from_pydata([tuple(v) for v in staff.verts], [], staff.faces)
    mesh.update()
    names = [n for n in MATERIALS if n in set(staff.face_mat)]
    for n in names:
        mesh.materials.append(make_material(n, img))
    uv = mesh.uv_layers.new(name="UVMap")
    part_centre = {}
    for poly, mat, part in zip(mesh.polygons, staff.face_mat, staff.part_of_face):
        poly.material_index = names.index(mat)
        column, smooth = MATERIALS[mat]
        poly.use_smooth = smooth
        _, z0, z1 = staff.parts[part]
        first, uvs = staff.part_uvs[part]
        k = columns.index(column)
        cw = column_width(pal[column])
        u = (starts[k] + 0.5 * cw) / tex_w
        patterned = isinstance(pal[column], str) and uvs is not None
        detailed = surface_kind(tier, column) not in ("glass", "none")
        centre = part_centre.get(part)
        if centre is None and detailed and uvs is None:
            pv = [mesh.vertices[i].co for i in staff.part_verts(part)]
            centre = part_centre[part] = (sum(c.x for c in pv) / len(pv), sum(c.y for c in pv) / len(pv))
        for li in poly.loop_indices:
            vi = mesh.loops[li].vertex_index
            if patterned:
                across, along = uvs[vi - first]
                uv.data[li].uv = ((starts[k] + (0.03 + 0.94 * across) * cw) / tex_w, 0.04 + 0.92 * along)
                continue
            co = mesh.vertices[vi].co
            if part in staff.part_along:
                v = 0.08 + 0.84 * staff.part_along[part][vi - first]
            else:
                v = 0.08 + 0.84 * ((co.z - z0) / (z1 - z0) if z1 > z0 else 0.5)
            if detailed:
                # Spread the surface around the part (mirrored, so there's no seam), from its own UVs if it has
                # them, else from the angle around its centre.
                if uvs is not None:
                    across = uvs[vi - first][0]
                else:
                    ang = math.atan2(co.y - centre[1], co.x - centre[0]) / (2 * math.pi) + 0.5
                    across = 1.0 - abs(2.0 * ang - 1.0)
                uv.data[li].uv = ((starts[k] + (0.06 + 0.88 * across) * cw) / tex_w, v)
            else:
                uv.data[li].uv = (u, v)
    # Make every part's faces point outwards.
    bm = bmesh.new()
    bm.from_mesh(mesh)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(img.name, mesh)
    bpy.context.scene.collection.objects.link(obj)
    return obj


def triangles(obj):
    return sum(len(p.vertices) - 2 for p in obj.data.polygons)


def build(tier):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    staff = Staff()
    BUILDERS[tier](staff)
    img = make_texture(tier)
    obj = to_object(tier, staff, img)
    name = img.name
    tris = triangles(obj)
    budget = SKIN_MAX_TRIS if tier.startswith("skin_") else MAX_TRIS
    if tris > budget:
        raise RuntimeError(f"{tier}: {tris} triangles, over the budget of {budget}")
    os.makedirs(MESH_DIR, exist_ok=True)
    obj_path = os.path.join(MESH_DIR, f"{name}.obj")
    bpy.ops.wm.obj_export(filepath=obj_path, export_selected_objects=False, export_uv=True, export_normals=True,
                          export_materials=True, export_triangulated_mesh=True, apply_modifiers=True,
                          forward_axis="NEGATIVE_Z", up_axis="Y")
    mtl = obj_path[:-4] + ".mtl"
    if os.path.exists(mtl):
        os.remove(mtl)  # the mod reads material names from the OBJ only
    pal = PALETTES[tier]
    notes = ""
    if "ring_bare" in pal:  # tells the game where the colourless metal is (ObjMesh.tintU)
        starts, width = column_layout(pal)
        columns = list(pal)
        shift = (starts[columns.index("ring_bare")] - starts[columns.index("ring")]) / width
        notes += f"# tint_u {shift:.6f}\n"
    for heart, reach in staff.flowers:  # where its flowers glow (ObjMesh.flowers), in the file's axes
        notes += f"# flower {heart.x:.5f} {heart.z:.5f} {-heart.y:.5f} {reach:.5f}\n"
    if notes:
        with open(obj_path, encoding="utf-8", newline="") as f:
            obj = f.read()
        with open(obj_path, "w", encoding="utf-8", newline="") as f:
            f.write(notes + obj)
    os.makedirs(BLEND_DIR, exist_ok=True)
    bpy.ops.wm.save_as_mainfile(filepath=os.path.join(BLEND_DIR, f"{name}.blend"), relative_remap=True,
                                compress=True)
    print(f"{tier:10s} {tris:5d} triangles -> {os.path.relpath(obj_path, ROOT)}")


def main():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    for tier in (argv or list(BUILDERS)):
        build(tier)


main()
