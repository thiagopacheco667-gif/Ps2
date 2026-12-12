#!/usr/bin/env python3
"""Builds the Nexus2 PS2 front (the memory card strip of the library) as a glTF 2.0 binary.

Output: platforms/android/app/src/main/assets/models/ps2_front.glb

Real depth, not a picture: a black console front with deep horizontal grooves, a smooth band that
holds the two memory card openings (each a bezel round a dark recess the card goes into), the slot
numbers and a discreet "MEMORY CARD" print, and a small light under each opening ("led1", "led2",
own materials so the app can light one). Units are metres; x right, y up, z towards the viewer;
the front face is at z = 0 and the console goes back into -z.

Usage: python3 tools/nexus_ps2front_glb.py
"""
import io
import json
import os
import struct

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "platforms/android/app/src/main/assets/models/ps2_front.glb")

MM = 0.001
PW, PH, PD = 170 * MM, 44 * MM, 14 * MM  # panel width, height, depth
SLOT_W, SLOT_H, SLOT_D = 45 * MM, 8.6 * MM, 12 * MM
SLOTS_X = (4 * MM, 58 * MM)  # centres of the two openings
SLOT_Y = -2 * MM
BAND = (-12 * MM, 12 * MM)  # the smooth band (y range) that carries the openings


class Mesh:
    def __init__(self):
        self.pos, self.nrm, self.uv, self.idx = [], [], [], []

    def quad(self, a, b, c, d, n, uvs=((0, 0), (1, 0), (1, 1), (0, 1))):
        base = len(self.pos)
        for p, t in zip((a, b, c, d), uvs):
            self.pos.append(p); self.nrm.append(n); self.uv.append(t)
        self.idx += [base, base + 1, base + 2, base, base + 2, base + 3]

    def box(self, x0, y0, z0, x1, y1, z1, faces="FBTDRL"):
        P = lambda x, y, z: (x, y, z)
        if "F" in faces: self.quad(P(x0, y0, z1), P(x1, y0, z1), P(x1, y1, z1), P(x0, y1, z1), (0, 0, 1))
        if "B" in faces: self.quad(P(x1, y0, z0), P(x0, y0, z0), P(x0, y1, z0), P(x1, y1, z0), (0, 0, -1))
        if "T" in faces: self.quad(P(x0, y1, z1), P(x1, y1, z1), P(x1, y1, z0), P(x0, y1, z0), (0, 1, 0))
        if "D" in faces: self.quad(P(x0, y0, z0), P(x1, y0, z0), P(x1, y0, z1), P(x0, y0, z1), (0, -1, 0))
        if "R" in faces: self.quad(P(x1, y0, z1), P(x1, y0, z0), P(x1, y1, z0), P(x1, y1, z1), (1, 0, 0))
        if "L" in faces: self.quad(P(x0, y0, z0), P(x0, y0, z1), P(x0, y1, z1), P(x0, y1, z0), (-1, 0, 0))


def grooved(m, y0, y1, pitch=3.2 * MM, depth=1.1 * MM, gap=1.0 * MM):
    """Horizontal ribs from y0 to y1: flat rib faces at z=0, grooves sunk by [depth]."""
    y = y0
    x0, x1 = -PW / 2, PW / 2
    while y < y1 - 1e-6:
        top = min(y + pitch - gap, y1)
        m.quad((x0, y, 0), (x1, y, 0), (x1, top, 0), (x0, top, 0), (0, 0, 1))  # rib face
        if top < y1:
            g1 = min(top + gap, y1)
            # groove: floor and its two walls
            m.quad((x0, top, -depth), (x1, top, -depth), (x1, g1, -depth), (x0, g1, -depth), (0, 0, 1))
            m.quad((x0, top, 0), (x0, top, -depth), (x1, top, -depth), (x1, top, 0), (0, -1, 0))
            m.quad((x1, g1, 0), (x1, g1, -depth), (x0, g1, -depth), (x0, g1, 0), (0, 1, 0))
        y = top + gap


def panel():
    m = Mesh()
    grooved(m, -PH / 2, BAND[0])
    grooved(m, BAND[1], PH / 2)
    # The smooth band, with two rectangular holes for the openings (built as strips round them).
    b0, b1 = BAND
    xs = sorted([-PW / 2, PW / 2] + [c - SLOT_W / 2 - 3 * MM for c in SLOTS_X] + [c + SLOT_W / 2 + 3 * MM for c in SLOTS_X])
    holes = [(c - SLOT_W / 2 - 3 * MM, c + SLOT_W / 2 + 3 * MM) for c in SLOTS_X]
    hy0, hy1 = SLOT_Y - SLOT_H / 2 - 3 * MM, SLOT_Y + SLOT_H / 2 + 3 * MM
    for i in range(len(xs) - 1):
        xa, xb = xs[i], xs[i + 1]
        if any(abs(xa - h[0]) < 1e-9 and abs(xb - h[1]) < 1e-9 for h in holes):
            m.quad((xa, b0, 0), (xb, b0, 0), (xb, hy0, 0), (xa, hy0, 0), (0, 0, 1))
            m.quad((xa, hy1, 0), (xb, hy1, 0), (xb, b1, 0), (xa, b1, 0), (0, 0, 1))
        else:
            m.quad((xa, b0, 0), (xb, b0, 0), (xb, b1, 0), (xa, b1, 0), (0, 0, 1))
    # Top, bottom and the two ends of the console body.
    m.box(-PW / 2, -PH / 2, -PD, PW / 2, PH / 2, 0, faces="TDRL")
    return m


def bezels():
    """Each opening: a raised rounded-looking bezel (bevelled box) round a deep dark recess."""
    shell, hole = Mesh(), Mesh()
    for cx in SLOTS_X:
        x0, x1 = cx - SLOT_W / 2 - 3 * MM, cx + SLOT_W / 2 + 3 * MM
        y0, y1 = SLOT_Y - SLOT_H / 2 - 3 * MM, SLOT_Y + SLOT_H / 2 + 3 * MM
        ix0, ix1, iy0, iy1 = cx - SLOT_W / 2, cx + SLOT_W / 2, SLOT_Y - SLOT_H / 2, SLOT_Y + SLOT_H / 2
        zt, b = 1.4 * MM, 0.8 * MM  # bezel height above the face, bevel
        # Bevelled outer edge (four slopes) and flat top ring.
        o = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
        t = [(x0 + b, y0 + b), (x1 - b, y0 + b), (x1 - b, y1 - b), (x0 + b, y1 - b)]
        inner = [(ix0, iy0), (ix1, iy0), (ix1, iy1), (ix0, iy1)]
        k = 0.5 ** 0.5
        ns = [(0, -k, k), (k, 0, k), (0, k, k), (-k, 0, k)]
        for i in range(4):
            j = (i + 1) % 4
            shell.quad((o[i][0], o[i][1], 0), (o[j][0], o[j][1], 0), (t[j][0], t[j][1], zt), (t[i][0], t[i][1], zt), ns[i])
            shell.quad((t[i][0], t[i][1], zt), (t[j][0], t[j][1], zt), (inner[j][0], inner[j][1], zt), (inner[i][0], inner[i][1], zt), (0, 0, 1))
            # Inner walls going down into the console (dark).
            dx, dy = inner[j][0] - inner[i][0], inner[j][1] - inner[i][1]
            ln = (dx * dx + dy * dy) ** 0.5
            n = (-dy / ln, dx / ln, 0)
            hole.quad((inner[i][0], inner[i][1], zt), (inner[j][0], inner[j][1], zt), (inner[j][0], inner[j][1], -SLOT_D), (inner[i][0], inner[i][1], -SLOT_D), n)
        hole.quad((ix0, iy0, -SLOT_D), (ix1, iy0, -SLOT_D), (ix1, iy1, -SLOT_D), (ix0, iy1, -SLOT_D), (0, 0, 1))
    return shell, hole


def leds():
    out = []
    for cx in SLOTS_X:
        m = Mesh()
        # Above the opening, at its right (below it the card would hide it from above).
        r, y, x = 1.3 * MM, SLOT_Y + SLOT_H / 2 + 5.6 * MM, cx + SLOT_W / 2 - 1.5 * MM
        m.box(x - r, y - r * 0.6, -0.2 * MM, x + r, y + r * 0.6, 0.35 * MM)
        out.append(m)
    return out


def prints():
    """The printed bits: '1' and '2' over the openings and 'MEMORY CARD' at the left, as a decal."""
    m = Mesh()
    z = 0.05 * MM
    # One decal per label, each mapping its part of the texture atlas.
    def decal(x0, y0, x1, y1, u0, v0, u1, v1):
        m.quad((x0, y0, z), (x1, y0, z), (x1, y1, z), (x0, y1, z), (0, 0, 1), ((u0, v1), (u1, v1), (u1, v0), (u0, v0)))
    for k, cx in enumerate(SLOTS_X):
        x = cx - SLOT_W / 2 - 1 * MM
        y = SLOT_Y + SLOT_H / 2 + 3.6 * MM
        decal(x, y, x + 4 * MM, y + 4 * MM, 0.25 * k, 0.0, 0.25 * k + 0.25, 0.25)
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
    shell, hole = bezels()
    l1, l2 = leds()
    meshes = [("panel", panel(), 0), ("bezels", shell, 0), ("openings", hole, 1),
              ("led1", l1, 2), ("led2", l2, 3), ("print", prints(), 4)]
    plastic = {"baseColorFactor": [0.035, 0.036, 0.04, 1], "metallicFactor": 0.0, "roughnessFactor": 0.5}
    led = {"baseColorFactor": [0.05, 0.08, 0.06, 1], "metallicFactor": 0.0, "roughnessFactor": 0.3}
    materials = [
        {"name": "plastic", "pbrMetallicRoughness": plastic},
        {"name": "opening", "pbrMetallicRoughness": {"baseColorFactor": [0.003, 0.003, 0.004, 1], "metallicFactor": 0.0, "roughnessFactor": 0.95}},
        {"name": "led1", "pbrMetallicRoughness": led, "emissiveFactor": [0, 0, 0]},
        {"name": "led2", "pbrMetallicRoughness": dict(led), "emissiveFactor": [0, 0, 0]},
        {"name": "print", "alphaMode": "BLEND", "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0.0, "roughnessFactor": 0.8}},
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
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "wb") as f:
        f.write(out)
    print(OUT, len(out), "bytes")


if __name__ == "__main__":
    build()
