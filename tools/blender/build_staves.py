"""Builds the five tier staves as smooth meshes in Blender, saves an editable .blend per staff and exports the OBJ
and texture the mod draws (client/mesh/MeshStaffRenderer).

Run (Blender 5.x, no window):
    blender -b --factory-startup -P tools/blender/build_staves.py
or for one tier:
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
MAX_TRIS = 3000
TEX = 32               # texture size; four 8-pixel colour columns, each a dark-to-light gradient;
                       # the bottom row is white, for the crystal glints (MeshStaffRenderer)
COLUMNS = ("body", "trim", "crystal", "gem")

# Our own tier palettes: (dark, light) per column, sRGB 0-255.
PALETTES = {
    "apprentice": {"body": ((74, 47, 28), (150, 103, 62)), "trim": ((60, 44, 34), (128, 98, 72)),
                   "crystal": ((40, 90, 200), (150, 205, 255)), "gem": ((40, 90, 200), (150, 205, 255))},
    "adept": {"body": ((52, 40, 34), (112, 88, 70)), "trim": ((88, 92, 100), (200, 206, 214)),
              "crystal": ((24, 140, 80), (140, 255, 180)), "gem": ((24, 140, 80), (140, 255, 180))},
    "master": {"body": ((40, 28, 36), (96, 70, 84)), "trim": ((150, 108, 30), (255, 220, 120)),
               "crystal": ((110, 40, 190), (225, 160, 255)), "gem": ((110, 40, 190), (225, 160, 255))},
    "archmage": {"body": ((34, 38, 56), (84, 94, 130)), "trim": ((92, 120, 150), (200, 225, 245)),
                 "crystal": ((190, 40, 30), (255, 170, 120)), "gem": ((190, 40, 30), (255, 170, 120))},
    "celestial": {"body": ((236, 232, 220), (255, 255, 250)), "trim": ((170, 128, 40), (255, 228, 140)),
                  "crystal": ((40, 170, 200), (200, 255, 255)), "gem": ((120, 200, 255), (240, 250, 255))},
}

# material name -> (texture column, smooth shading)
MATERIALS = {
    "body": ("body", True),
    "trim": ("trim", True),
    "glow_crystal": ("crystal", False),
    "glow_gem": ("gem", False),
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

    def add(self, verts, faces, material):
        base = len(self.verts)
        part = len(self.parts)
        zs = [v.z for v in verts]
        self.parts.append((material, min(zs), max(zs)))
        self.verts.extend(Vector(v) for v in verts)
        for f in faces:
            self.faces.append(tuple(base + i for i in f))
            self.face_mat.append(material)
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


def tube(staff, path, radii, sides, material, closed=False):
    """A tube swept along a path, radius per point; open tubes get flat end caps."""
    path = [Vector(p) for p in path]
    if isinstance(radii, (int, float)):
        radii = [radii] * len(path)
    frames = frames_along(path, closed)
    verts, faces = [], []
    for p, r, (nm, bn) in zip(path, radii, frames):
        for s in range(sides):
            a = 2 * math.pi * s / sides
            verts.append(p + r * (math.cos(a) * nm + math.sin(a) * bn))
    rings = len(path)
    for i in range(rings if closed else rings - 1):
        j = (i + 1) % rings
        for s in range(sides):
            s2 = (s + 1) % sides
            faces.append((i * sides + s, i * sides + s2, j * sides + s2, j * sides + s))
    if not closed:
        faces.append(tuple(reversed(range(sides))))
        faces.append(tuple(range((rings - 1) * sides, rings * sides)))
    staff.add(verts, faces, material)


def lathe(staff, profile, sides, material, x=0.0, y=0.0):
    """A round piece along +Z from (radius, z) pairs."""
    tube(staff, [(x, y, z) for _, z in profile], [r for r, _ in profile], sides, material)


def ring(staff, centre, radius, thickness, material, normal=(0, 1, 0), segments=32, sides=8):
    """A torus around `centre`, in the plane facing `normal`."""
    nrm = Vector(normal).normalized()
    a = nrm.orthogonal().normalized()
    b = nrm.cross(a).normalized()
    c = Vector(centre)
    path = [c + radius * (math.cos(2 * math.pi * k / segments) * a + math.sin(2 * math.pi * k / segments) * b)
            for k in range(segments)]
    tube(staff, path, thickness, sides, material, closed=True)


def bezier(p0, p1, p2, steps):
    p0, p1, p2 = Vector(p0), Vector(p1), Vector(p2)
    return [(1 - t) ** 2 * p0 + 2 * (1 - t) * t * p1 + t * t * p2 for t in (i / steps for i in range(steps + 1))]


def prong(staff, p0, p1, p2, r0, r1, material, steps=10, sides=7):
    """A curved horn tapering from r0 to r1."""
    path = bezier(p0, p1, p2, steps)
    tube(staff, path, [r0 + (r1 - r0) * i / steps for i in range(steps + 1)], sides, material)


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
    shaft(s, 0.90, 0.034, 0.030, bulges=((0.28, 0.008, 0.03), (0.55, 0.006, 0.025), (0.82, 0.004, 0.02)))
    lathe(s, [(0.004, -0.02), (0.030, -0.005), (0.036, 0.03), (0.030, 0.05)], 10, "trim")  # butt cap
    for z in (0.30, 0.36):
        ring(s, (0, 0, z), 0.036, 0.008, "trim", normal=(0, 0, 1), segments=16, sides=6)  # leather wrap
    # Three twigs grow from the top and curl up around the crystal.
    for k in range(3):
        a = 2 * math.pi * k / 3 + 0.3
        d = Vector((math.cos(a), math.sin(a), 0))
        prong(s, (0, 0, 0.86), d * 0.085 + Vector((0, 0, 0.95)), d * 0.04 + Vector((0, 0, 1.10)), 0.022, 0.006, "body")
    crystal(s, (0, 0, H), 0.042, 0.075, 0.06, 6, "glow_crystal")


def build_adept(s):
    shaft(s, 0.88, 0.033, 0.031)
    lathe(s, [(0.004, -0.03), (0.034, -0.01), (0.040, 0.03), (0.032, 0.05)], 12, "trim")
    for z in (0.25, 0.42, 0.62):
        ring(s, (0, 0, z), 0.034, 0.009, "trim", normal=(0, 0, 1), segments=16, sides=6)
    lathe(s, [(0.031, 0.84), (0.055, 0.88), (0.050, 0.92), (0.030, 0.94)], 14, "trim")  # collar
    for k in range(4):
        a = math.pi / 4 + k * math.pi / 2
        d = Vector((math.cos(a), math.sin(a), 0))
        prong(s, d * 0.035 + Vector((0, 0, 0.92)), d * 0.11 + Vector((0, 0, 0.98)), d * 0.035 + Vector((0, 0, 1.08)),
              0.014, 0.005, "trim")
    crystal(s, (0, 0, H), 0.048, 0.085, 0.065, 6, "glow_crystal")
    for sx in (-1, 1):
        crystal(s, (sx * 0.06, 0, 0.88), 0.012, 0.016, 0.016, 4, "glow_gem")


def build_master(s):
    shaft(s, 0.86, 0.034, 0.031, bulges=((0.35, 0.006, 0.05),))
    lathe(s, [(0.004, -0.04), (0.036, -0.015), (0.044, 0.02), (0.033, 0.05)], 14, "trim")
    for z in (0.40, 0.46, 0.52):
        ring(s, (0, 0, z), 0.035, 0.007, "trim", normal=(0, 0, 1), segments=16, sides=6)
    lathe(s, [(0.031, 0.82), (0.060, 0.86), (0.045, 0.89), (0.030, 0.90)], 16, "trim")
    ring(s, (0, 0, H), 0.105, 0.013, "trim", normal=(0, 1, 0), segments=36)  # halo around the crystal
    for sx in (-1, 1):  # arms from the collar up to the halo
        prong(s, (sx * 0.03, 0, 0.88), (sx * 0.09, 0, 0.88), (sx * 0.095, 0, 0.94), 0.012, 0.010, "trim")
    lathe(s, [(0.012, H + 0.10), (0.016, H + 0.125), (0.003, H + 0.20)], 8, "trim")  # spire on the halo
    crystal(s, (0, 0, H), 0.055, 0.09, 0.075, 8, "glow_crystal")
    for sx in (-1, 1):
        crystal(s, (sx * 0.105, 0, H), 0.016, 0.02, 0.02, 4, "glow_gem")


def build_archmage(s):
    shaft(s, 0.84, 0.035, 0.032)
    lathe(s, [(0.006, -0.05), (0.034, -0.03), (0.046, 0.01), (0.034, 0.04)], 14, "trim")
    crystal(s, (0, 0, -0.015), 0.022, 0.02, 0.04, 6, "glow_gem")  # pommel gem
    lathe(s, [(0.032, 0.58), (0.046, 0.61), (0.046, 0.66), (0.032, 0.69)], 14, "trim")
    lathe(s, [(0.031, 0.80), (0.064, 0.85), (0.052, 0.89), (0.030, 0.90)], 16, "trim")
    # A pointed diamond frame around the crystal, with swept wings below it.
    top, left, bottom, right = (0, 0, H + 0.16), (-0.10, 0, H), (0, 0, 0.88), (0.10, 0, H)
    for a, b in ((bottom, left), (left, top), (top, right), (right, bottom)):
        tube(s, [Vector(a), Vector(b)], 0.011, 8, "trim")
    for sx in (-1, 1):
        prong(s, (sx * 0.04, 0, 0.86), (sx * 0.17, 0, 0.86), (sx * 0.16, 0, 1.02), 0.016, 0.004, "trim")
        crystal(s, (sx * 0.10, 0, H), 0.014, 0.018, 0.018, 4, "glow_gem")
    crystal(s, (0, 0, H), 0.05, 0.11, 0.08, 6, "glow_crystal", band=0.35)


def build_celestial(s):
    shaft(s, 0.82, 0.034, 0.031)
    lathe(s, [(0.006, -0.06), (0.036, -0.035), (0.050, 0.0), (0.035, 0.04)], 16, "trim")
    crystal(s, (0, 0, -0.03), 0.026, 0.024, 0.05, 8, "glow_gem")
    for z in (0.30, 0.55):
        lathe(s, [(0.032, z - 0.03), (0.045, z), (0.032, z + 0.03)], 14, "trim")
    lathe(s, [(0.031, 0.76), (0.070, 0.82), (0.058, 0.86), (0.032, 0.88)], 18, "trim")
    for k in range(3):  # petals cupping the crystal
        a = math.pi / 2 + 2 * math.pi * k / 3
        d = Vector((math.cos(a), math.sin(a), 0))
        prong(s, d * 0.04 + Vector((0, 0, 0.86)), d * 0.13 + Vector((0, 0, 0.88)), d * 0.07 + Vector((0, 0, 0.98)),
              0.018, 0.004, "trim")
    ring(s, (0, 0, H), 0.14, 0.012, "trim", normal=(0, 1, 0), segments=40)                  # main ring
    ring(s, (0, 0, H), 0.125, 0.008, "trim", normal=(math.sin(1.0), math.cos(1.0), 0.35), segments=40)  # orbit
    crystal(s, (0, 0, H), 0.06, 0.12, 0.10, 8, "glow_crystal", band=0.3)
    for k in range(6):  # small stars on the main ring
        a = 2 * math.pi * k / 6 + math.pi / 6
        crystal(s, (0.14 * math.cos(a), 0, H + 0.14 * math.sin(a)), 0.016, 0.022, 0.022, 4, "glow_gem")


BUILDERS = {
    "apprentice": build_apprentice,
    "adept": build_adept,
    "master": build_master,
    "archmage": build_archmage,
    "celestial": build_celestial,
}


# --------------------------------------------------------------------------- texture, materials, objects
def make_texture(tier):
    """A small gradient texture: one 8-pixel column per colour group, dark at the bottom to light at the top."""
    name = f"{tier}_staff"
    img = bpy.data.images.get(name) or bpy.data.images.new(name, TEX, TEX, alpha=True)
    rnd = random.Random(hash(tier) & 0xFFFF)
    pal = PALETTES[tier]
    px = [0.0] * (TEX * TEX * 4)
    width = TEX // len(COLUMNS)
    for y in range(TEX):  # Blender rows run bottom to top
        t = y / (TEX - 1)
        for x in range(TEX):
            dark, light = pal[COLUMNS[min(x // width, len(COLUMNS) - 1)]]
            jitter = 1.0 + (rnd.random() - 0.5) * 0.06
            i = (y * TEX + x) * 4
            for ch in range(3):
                px[i + ch] = min(1.0, (dark[ch] + (light[ch] - dark[ch]) * t) / 255.0 * jitter)
            if y == 0:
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
    mesh = bpy.data.meshes.new(f"{tier}_staff")
    mesh.from_pydata([tuple(v) for v in staff.verts], [], staff.faces)
    mesh.update()
    names = list(MATERIALS)
    for n in names:
        mesh.materials.append(make_material(n, img))
    uv = mesh.uv_layers.new(name="UVMap")
    width = 1.0 / len(COLUMNS)
    for poly, mat, part in zip(mesh.polygons, staff.face_mat, staff.part_of_face):
        poly.material_index = names.index(mat)
        column, smooth = MATERIALS[mat]
        poly.use_smooth = smooth
        _, z0, z1 = staff.parts[part]
        u = (COLUMNS.index(column) + 0.5) * width
        for li in poly.loop_indices:
            z = mesh.vertices[mesh.loops[li].vertex_index].co.z
            v = 0.08 + 0.84 * ((z - z0) / (z1 - z0) if z1 > z0 else 0.5)
            uv.data[li].uv = (u, v)
    # Make every part's faces point outwards.
    bm = bmesh.new()
    bm.from_mesh(mesh)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(f"{tier}_staff", mesh)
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
    tris = triangles(obj)
    if tris > MAX_TRIS:
        raise RuntimeError(f"{tier}: {tris} triangles, over the budget of {MAX_TRIS}")
    os.makedirs(MESH_DIR, exist_ok=True)
    obj_path = os.path.join(MESH_DIR, f"{tier}_staff.obj")
    bpy.ops.wm.obj_export(filepath=obj_path, export_selected_objects=False, export_uv=True, export_normals=True,
                          export_materials=True, export_triangulated_mesh=True, apply_modifiers=True,
                          forward_axis="NEGATIVE_Z", up_axis="Y")
    mtl = obj_path[:-4] + ".mtl"
    if os.path.exists(mtl):
        os.remove(mtl)  # the mod reads material names from the OBJ only
    os.makedirs(BLEND_DIR, exist_ok=True)
    bpy.ops.wm.save_as_mainfile(filepath=os.path.join(BLEND_DIR, f"{tier}_staff.blend"), relative_remap=True,
                                compress=True)
    print(f"{tier:10s} {tris:5d} triangles -> {os.path.relpath(obj_path, ROOT)}")


def main():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    for tier in (argv or list(BUILDERS)):
        build(tier)


main()
