#!/usr/bin/env python3
"""Builds the Nexus2 PS2 front (the memory card strip of the library) as a glTF 2.0 binary.

Output: platforms/android/app/src/main/assets/models/ps2_front.glb (or the path given as argv[1])

Modelled on the original "fat" PS2 front, in its proportions, not its trade dress: two stacked tiers,
the upper one standing a little proud with the long disc-tray line, the round badge seat at its left
and the two small buttons (with their lights) at its right; a dark recess between the tiers; the
lower tier set back, carrying the two memory card openings, each above its controller port. Every
edge has a small bevel so it catches the light, and the plastic has a clear-coat, so the black reads
as moulded plastic rather than a flat card. Nodes "led1"/"led2" (own materials) are the lights the
app turns green while a card is held; "ports", "buttons" and "badge" can be hidden by name.

Units are metres; x right, y up, z towards the viewer; the lower tier's face is at z = 0.

Usage: python3 tools/nexus_ps2front_glb.py [out.glb]
"""
import io
import json
import os
import struct
import sys

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "platforms/android/app/src/main/assets/models/ps2_front.glb")

MM = 0.001
PW = 170 * MM                       # width
UP = (4 * MM, 24 * MM, 3 * MM)      # upper tier: y0, y1, how far its face stands proud
LO = (-27 * MM, 1 * MM)             # lower tier: y0, y1 (face at z = 0)
PD = 16 * MM                        # depth behind the faces
SLOT_W, SLOT_H, SLOT_D = 45 * MM, 8.6 * MM, 12 * MM
SLOTS_X = (4 * MM, 58 * MM)
SLOT_Y = -6 * MM
B = 0.8 * MM                        # bevel


class Mesh:
    def __init__(self):
        self.pos, self.nrm, self.uv, self.idx = [], [], [], []

    def quad(self, a, b, c, d, n=None, uvs=((0, 0), (1, 0), (1, 1), (0, 1))):
        if n is None:
            e1 = [b[k] - a[k] for k in range(3)]; e2 = [c[k] - a[k] for k in range(3)]
            n = (e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0])
            ln = sum(v * v for v in n) ** 0.5 or 1
            n = tuple(v / ln for v in n)
        base = len(self.pos)
        for p, t in zip((a, b, c, d), uvs):
            self.pos.append(p); self.nrm.append(n); self.uv.append(t)
        self.idx += [base, base + 1, base + 2, base, base + 2, base + 3]

    def slab(self, x0, y0, x1, y1, zb, zf, b=B, sides="TDLR"):
        """A box with its front edges bevelled by [b]: face, four bevels, and the sides asked for."""
        f = [(x0 + b, y0 + b), (x1 - b, y0 + b), (x1 - b, y1 - b), (x0 + b, y1 - b)]
        o = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
        self.quad(*[(x, y, zf) for x, y in f])
        for i in range(4):
            j = (i + 1) % 4
            self.quad((o[i][0], o[i][1], zf - b), (o[j][0], o[j][1], zf - b), (f[j][0], f[j][1], zf), (f[i][0], f[i][1], zf))
        P = lambda x, y, z: (x, y, z)
        z1 = zf - b
        if "T" in sides: self.quad(P(x0, y1, z1), P(x1, y1, z1), P(x1, y1, zb), P(x0, y1, zb))
        if "D" in sides: self.quad(P(x0, y0, zb), P(x1, y0, zb), P(x1, y0, z1), P(x0, y0, z1))
        if "R" in sides: self.quad(P(x1, y0, z1), P(x1, y0, zb), P(x1, y1, zb), P(x1, y1, z1))
        if "L" in sides: self.quad(P(x0, y0, zb), P(x0, y0, z1), P(x0, y1, z1), P(x0, y1, zb))

    def recess(self, x0, y0, x1, y1, z, depth):
        """A rectangular hole going back from the face at z: four walls and a floor."""
        o = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
        for i in range(4):
            j = (i + 1) % 4
            self.quad((o[i][0], o[i][1], z), (o[j][0], o[j][1], z), (o[j][0], o[j][1], z - depth), (o[i][0], o[i][1], z - depth))
        self.quad((x0, y0, z - depth), (x1, y0, z - depth), (x1, y1, z - depth), (x0, y1, z - depth))


def body():
    """The two tiers and the dark gap between them, the tray line and the badge seat."""
    m, dark = Mesh(), Mesh()
    x0, x1 = -PW / 2, PW / 2
    zu = UP[2]
    # Upper tier, standing proud.
    m.slab(x0, UP[0], x1, UP[1], -PD, zu, b=1.2 * MM)
    # Lower tier, set back, built round the openings (a face with holes = strips).
    holes = []
    for cx in SLOTS_X:
        holes.append((cx - SLOT_W / 2 - 3 * MM, cx + SLOT_W / 2 + 3 * MM, SLOT_Y - SLOT_H / 2 - 3 * MM, SLOT_Y + SLOT_H / 2 + 3 * MM))
    hy0, hy1 = holes[0][2], holes[0][3]
    xs = sorted({x0, x1, *[h[0] for h in holes], *[h[1] for h in holes]})
    zf = 0.0
    for i in range(len(xs) - 1):
        xa, xb = xs[i], xs[i + 1]
        if any(abs(xa - h[0]) < 1e-9 for h in holes):
            m.quad((xa, LO[0] + B, zf), (xb, LO[0] + B, zf), (xb, hy0, zf), (xa, hy0, zf))
            m.quad((xa, hy1, zf), (xb, hy1, zf), (xb, LO[1] - B, zf), (xa, LO[1] - B, zf))
        else:
            m.quad((xa, LO[0] + B, zf), (xb, LO[0] + B, zf), (xb, LO[1] - B, zf), (xa, LO[1] - B, zf))
    # Lower tier bevels (top and bottom) and its sides.
    m.quad((x0, LO[0], zf - B), (x1, LO[0], zf - B), (x1, LO[0] + B, zf), (x0, LO[0] + B, zf))
    m.quad((x0, LO[1] - B, zf), (x1, LO[1] - B, zf), (x1, LO[1], zf - B), (x0, LO[1], zf - B))
    m.quad((x0, LO[0], -PD), (x1, LO[0], -PD), (x1, LO[0], zf - B), (x0, LO[0], zf - B))
    m.quad((x1, LO[0], zf - B), (x1, LO[0], -PD), (x1, LO[1], -PD), (x1, LO[1], zf - B))
    m.quad((x0, LO[0], -PD), (x0, LO[0], zf - B), (x0, LO[1], zf - B), (x0, LO[1], -PD))
    # The gap between the tiers: a deep dark recess.
    dark.quad((x0, LO[1], -6 * MM), (x1, LO[1], -6 * MM), (x1, UP[0], -6 * MM), (x0, UP[0], -6 * MM))
    m.quad((x0, LO[1], zf - B), (x1, LO[1], zf - B), (x1, LO[1], -6 * MM), (x0, LO[1], -6 * MM))
    # The disc tray: a long panel framed by two fine grooves, across most of the upper tier.
    t0, t1, ty0, ty1 = -66 * MM, 60 * MM, 9 * MM, 19 * MM
    for gy in (ty0, ty1):
        dark.recess(t0, gy - 0.35 * MM, t1, gy + 0.35 * MM, zu, 0.8 * MM)
    dark.recess(t0 - 0.35 * MM, ty0, t0 + 0.35 * MM, ty1, zu, 0.8 * MM)
    dark.recess(t1 - 0.35 * MM, ty0, t1 + 0.35 * MM, ty1, zu, 0.8 * MM)
    return m, dark


def badge():
    """The round seat at the left of the upper tier, with a raised disc in it."""
    m = Mesh()
    import math
    cx, cy, r, zu = -75.5 * MM, 14 * MM, 4.6 * MM, UP[2]
    n = 28
    for i in range(n):
        a0, a1 = 2 * math.pi * i / n, 2 * math.pi * (i + 1) / n
        p = lambda a, rr, z: (cx + math.cos(a) * rr, cy + math.sin(a) * rr, z)
        m.quad(p(a0, r, zu + 0.25 * MM), p(a1, r, zu + 0.25 * MM), p(a1, r * 0.8, zu + 0.55 * MM), p(a0, r * 0.8, zu + 0.55 * MM))
        m.quad(p(a0, r * 0.8, zu + 0.55 * MM), p(a1, r * 0.8, zu + 0.55 * MM), (cx, cy, zu + 0.6 * MM), (cx, cy, zu + 0.6 * MM))
        m.quad(p(a0, r, zu), p(a1, r, zu), p(a1, r, zu + 0.25 * MM), p(a0, r, zu + 0.25 * MM))
    return m


def buttons():
    """The two small buttons at the right of the upper tier."""
    m = Mesh()
    zu = UP[2]
    for y0, y1 in ((15.5 * MM, 19.5 * MM), (9 * MM, 13 * MM)):
        m.slab(66 * MM, y0, 79 * MM, y1, zu, zu + 0.9 * MM, b=0.5 * MM)
    return m


def openings():
    """Each memory card opening: a bevelled bezel round a deep dark recess."""
    shell, hole = Mesh(), Mesh()
    for cx in SLOTS_X:
        x0, x1 = cx - SLOT_W / 2 - 3 * MM, cx + SLOT_W / 2 + 3 * MM
        y0, y1 = SLOT_Y - SLOT_H / 2 - 3 * MM, SLOT_Y + SLOT_H / 2 + 3 * MM
        ix0, ix1, iy0, iy1 = cx - SLOT_W / 2, cx + SLOT_W / 2, SLOT_Y - SLOT_H / 2, SLOT_Y + SLOT_H / 2
        zt, b = 1.4 * MM, 0.8 * MM
        o = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
        t = [(x0 + b, y0 + b), (x1 - b, y0 + b), (x1 - b, y1 - b), (x0 + b, y1 - b)]
        inner = [(ix0, iy0), (ix1, iy0), (ix1, iy1), (ix0, iy1)]
        for i in range(4):
            j = (i + 1) % 4
            shell.quad((o[i][0], o[i][1], 0), (o[j][0], o[j][1], 0), (t[j][0], t[j][1], zt), (t[i][0], t[i][1], zt))
            shell.quad((t[i][0], t[i][1], zt), (t[j][0], t[j][1], zt), (inner[j][0], inner[j][1], zt), (inner[i][0], inner[i][1], zt))
        hole.recess(ix0, iy0, ix1, iy1, zt, SLOT_D)
    return shell, hole


def ports():
    """A controller port under each opening: a rounded-looking frame round a dark socket."""
    shell, hole = Mesh(), Mesh()
    for cx in SLOTS_X:
        y0, y1 = -24 * MM, -15.5 * MM
        x0, x1 = cx - 17 * MM, cx + 17 * MM
        shell.slab(x0, y0, x1, y1, 0, 1.0 * MM, b=0.6 * MM, sides="")
        hole.recess(x0 + 2.2 * MM, y0 + 2 * MM, x1 - 2.2 * MM, y1 - 2 * MM, 1.0 * MM, 6 * MM)
    return shell, hole


def leds():
    """One small light per opening, in the bezel ring at its right."""
    out = []
    for cx in SLOTS_X:
        m = Mesh()
        x, y, r = cx + SLOT_W / 2 + 1.5 * MM, SLOT_Y, 0.9 * MM
        m.slab(x - r, y - r * 1.4, x + r, y + r * 1.4, 1.2 * MM, 1.6 * MM, b=0.25 * MM, sides="")
        out.append(m)
    return out


def button_leds():
    """The lights beside the two buttons (always softly lit, as on the console)."""
    m = Mesh()
    for y in (17.5 * MM, 11 * MM):
        m.slab(62 * MM, y - 0.7 * MM, 63.6 * MM, y + 0.7 * MM, UP[2], UP[2] + 0.3 * MM, b=0.2 * MM, sides="")
    return m


def prints():
    m = Mesh()
    z = 0.05 * MM

    def decal(x0, y0, x1, y1, u0, v0, u1, v1):
        m.quad((x0, y0, z), (x1, y0, z), (x1, y1, z), (x0, y1, z), (0, 0, 1), ((u0, v1), (u1, v1), (u1, v0), (u0, v0)))
    for k, cx in enumerate(SLOTS_X):
        x = cx - 17 * MM - 5 * MM
        decal(x, -22 * MM, x + 4 * MM, -18 * MM, 0.25 * k, 0.0, 0.25 * k + 0.25, 0.25)
    decal(-PW / 2 + 8 * MM, SLOT_Y - 2.2 * MM, -PW / 2 + 52 * MM, SLOT_Y + 2.2 * MM, 0.0, 0.5, 1.0, 0.6)
    return m


def atlas_png():
    S = 512
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    f = "/usr/share/fonts/truetype/liberation/"
    num = ImageFont.truetype(f + "LiberationSans-Regular.ttf", 96)
    small = ImageFont.truetype(f + "LiberationSans-Regular.ttf", 34)
    for k, t in enumerate(("1", "2")):
        w = d.textlength(t, font=num)
        d.text((k * 128 + (128 - w) / 2, 8), t, font=num, fill=(176, 180, 189, 255))
    text = "M E M O R Y   C A R D"
    w = d.textlength(text, font=small)
    d.text(((S - w) / 2, 258), text, font=small, fill=(128, 133, 144, 255))
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def build():
    shell, dark = body()
    bez, hole = openings()
    pshell, phole = ports()
    l1, l2 = leds()
    meshes = [("body", shell, 6), ("recesses", dark, 1), ("bezels", bez, 0), ("openings", hole, 1),
              ("ports", pshell, 0), ("ports_holes", phole, 1), ("badge", badge(), 5), ("buttons", buttons(), 0),
              ("button_leds", button_leds(), 7), ("led1", l1, 2), ("led2", l2, 3), ("print", prints(), 4)]
    # Owner's choices (editor GMEJAw14EH8gaXCxoTXT2K): matte plastic, stronger contrast — the body a
    # shade of graphite lighter than the bezels, ports and buttons, so the details stand out.
    plastic = {"baseColorFactor": [0.022, 0.023, 0.027, 1], "metallicFactor": 0.0, "roughnessFactor": 0.62}
    body_plastic = {"baseColorFactor": [0.034, 0.036, 0.044, 1], "metallicFactor": 0.0, "roughnessFactor": 0.62}
    coat = {"KHR_materials_clearcoat": {"clearcoatFactor": 0.0, "clearcoatRoughnessFactor": 0.3}}
    led = {"baseColorFactor": [0.05, 0.08, 0.06, 1], "metallicFactor": 0.0, "roughnessFactor": 0.3}
    materials = [
        {"name": "plastic", "pbrMetallicRoughness": plastic, "extensions": coat},
        {"name": "opening", "pbrMetallicRoughness": {"baseColorFactor": [0.003, 0.003, 0.004, 1], "metallicFactor": 0.0, "roughnessFactor": 0.95}},
        {"name": "led1", "pbrMetallicRoughness": led, "emissiveFactor": [0, 0, 0]},
        {"name": "led2", "pbrMetallicRoughness": dict(led), "emissiveFactor": [0, 0, 0]},
        {"name": "print", "alphaMode": "BLEND", "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0.0, "roughnessFactor": 0.8}},
        {"name": "badge", "pbrMetallicRoughness": {"baseColorFactor": [0.05, 0.055, 0.065, 1], "metallicFactor": 0.6, "roughnessFactor": 0.3}},
        {"name": "body", "pbrMetallicRoughness": body_plastic},
        {"name": "button_led", "pbrMetallicRoughness": {"baseColorFactor": [0.08, 0.2, 0.45, 1], "metallicFactor": 0.0, "roughnessFactor": 0.3}, "emissiveFactor": [0.05, 0.18, 0.5]},
    ]
    blob = bytearray()
    views, accessors, gl_meshes, nodes = [], [], [], []

    def add_view(data, target=None):
        while len(blob) % 4:
            blob.append(0)
        v = {"buffer": 0, "byteOffset": len(blob), "byteLength": len(data)}
        if target:
            v["target"] = target
        blob.extend(data)
        views.append(v)
        return len(views) - 1

    for name, m, mat in meshes:
        pos = b"".join(struct.pack("<3f", *p) for p in m.pos)
        nrm = b"".join(struct.pack("<3f", *n) for n in m.nrm)
        uv = b"".join(struct.pack("<2f", *t) for t in m.uv)
        idx = b"".join(struct.pack("<I", i) for i in m.idx)
        xs, ys, zs = zip(*m.pos)
        a = len(accessors)
        accessors += [
            {"bufferView": add_view(pos, 34962), "componentType": 5126, "count": len(m.pos), "type": "VEC3",
             "min": [min(xs), min(ys), min(zs)], "max": [max(xs), max(ys), max(zs)]},
            {"bufferView": add_view(nrm, 34962), "componentType": 5126, "count": len(m.nrm), "type": "VEC3"},
            {"bufferView": add_view(uv, 34962), "componentType": 5126, "count": len(m.uv), "type": "VEC2"},
            {"bufferView": add_view(idx, 34963), "componentType": 5125, "count": len(m.idx), "type": "SCALAR"},
        ]
        gl_meshes.append({"name": name, "primitives": [{"attributes": {"POSITION": a, "NORMAL": a + 1, "TEXCOORD_0": a + 2},
                                                         "indices": a + 3, "material": mat}]})
        nodes.append({"name": name, "mesh": len(gl_meshes) - 1})
    img_view = add_view(atlas_png())
    gltf = {
        "asset": {"version": "2.0", "generator": "nexus_ps2front_glb.py"},
        "extensionsUsed": ["KHR_materials_clearcoat"],
        "scene": 0, "scenes": [{"nodes": [len(nodes)]}],
        "nodes": nodes + [{"name": "ps2_front", "children": list(range(len(nodes)))}],
        "meshes": gl_meshes, "materials": materials,
        "textures": [{"source": 0, "sampler": 0}],
        "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 33071, "wrapT": 33071}],
        "images": [{"bufferView": img_view, "mimeType": "image/png"}],
        "accessors": accessors, "bufferViews": views,
        "buffers": [{"byteLength": len(blob)}],
    }
    js = json.dumps(gltf, separators=(",", ":")).encode()
    js += b" " * (-len(js) % 4)
    while len(blob) % 4:
        blob.append(0)
    out = struct.pack("<III", 0x46546C67, 2, 12 + 8 + len(js) + 8 + len(blob))
    out += struct.pack("<II", len(js), 0x4E4F534A) + js
    out += struct.pack("<II", len(blob), 0x004E4942) + bytes(blob)
    os.makedirs(os.path.dirname(OUT) or ".", exist_ok=True)
    with open(OUT, "wb") as f:
        f.write(out)
    print(OUT, len(out), "bytes")


if __name__ == "__main__":
    build()
