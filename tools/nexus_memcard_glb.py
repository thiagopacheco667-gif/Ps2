#!/usr/bin/env python3
"""Builds the Nexus2 PS2 memory card model (glTF 2.0 binary).

Output: platforms/android/app/src/main/assets/models/ps2_memory_card.glb

Real geometry, not a picture: a chamfered black plastic body with visible thickness, a slightly
raised label carrying the printed "PS2 / MEMORY CARD / (8MB)" (the only texture), grip ridges at
the outer end and gold contacts at the connector end. Units are metres at real size (about
42 x 58 x 7 mm); +Y is up (outer end), the connector end is at -Y, the label faces +Z.

Usage: python3 tools/nexus_memcard_glb.py
"""
import io
import json
import os
import struct

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "platforms/android/app/src/main/assets/models/ps2_memory_card.glb")

MM = 0.001
W, H, T, CH = 42 * MM, 58 * MM, 7 * MM, 6 * MM  # width, height, thickness, chamfer


class Mesh:
    def __init__(self):
        self.pos, self.nrm, self.uv, self.idx = [], [], [], []

    def quad(self, a, b, c, d, n, uvs=((0, 0), (1, 0), (1, 1), (0, 1))):
        base = len(self.pos)
        for p, t in zip((a, b, c, d), uvs):
            self.pos.append(p); self.nrm.append(n); self.uv.append(t)
        self.idx += [base, base + 1, base + 2, base, base + 2, base + 3]

    def fan(self, pts, n):
        base = len(self.pos)
        for p in pts:
            self.pos.append(p); self.nrm.append(n); self.uv.append((0, 0))
        for i in range(1, len(pts) - 1):
            self.idx += [base, base + i, base + i + 1]

    def box(self, x0, y0, z0, x1, y1, z1):
        P = lambda x, y, z: (x, y, z)
        self.quad(P(x0, y0, z1), P(x1, y0, z1), P(x1, y1, z1), P(x0, y1, z1), (0, 0, 1))
        self.quad(P(x1, y0, z0), P(x0, y0, z0), P(x0, y1, z0), P(x1, y1, z0), (0, 0, -1))
        self.quad(P(x0, y1, z1), P(x1, y1, z1), P(x1, y1, z0), P(x0, y1, z0), (0, 1, 0))
        self.quad(P(x0, y0, z0), P(x1, y0, z0), P(x1, y0, z1), P(x0, y0, z1), (0, -1, 0))
        self.quad(P(x1, y0, z1), P(x1, y0, z0), P(x1, y1, z0), P(x1, y1, z1), (1, 0, 0))
        self.quad(P(x0, y0, z0), P(x0, y0, z1), P(x0, y1, z1), P(x0, y1, z0), (-1, 0, 0))


def inset(o, d):
    """The convex outline [o] moved inwards by [d] (each edge offset, neighbours intersected)."""
    n = len(o)
    lines = []
    for i in range(n):
        (x0, y0), (x1, y1) = o[i], o[(i + 1) % n]
        dx, dy = x1 - x0, y1 - y0
        ln = (dx * dx + dy * dy) ** 0.5
        nx, ny = -dy / ln, dx / ln  # inward for a counter-clockwise outline
        lines.append(((x0 + nx * d, y0 + ny * d), (dx, dy)))
    out = []
    for i in range(n):
        (p1, d1), (p2, d2) = lines[i - 1], lines[i]
        den = d1[0] * d2[1] - d1[1] * d2[0]
        t = ((p2[0] - p1[0]) * d2[1] - (p2[1] - p1[1]) * d2[0]) / den
        out.append((p1[0] + d1[0] * t, p1[1] + d1[1] * t))
    return out


def norm(v):
    ln = sum(c * c for c in v) ** 0.5
    return tuple(c / ln for c in v)


def ring(m, a, za, b, zb, _unused=0.0):
    """Quads joining outline [a] at depth za to outline [b] at zb; normals from the geometry."""
    for i in range(len(a)):
        j = (i + 1) % len(a)
        q = [(a[i][0], a[i][1], za), (a[j][0], a[j][1], za), (b[j][0], b[j][1], zb), (b[i][0], b[i][1], zb)]
        e1 = [q[1][k] - q[0][k] for k in range(3)]
        e2 = [q[2][k] - q[0][k] for k in range(3)]
        n = norm((e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0]))
        m.quad(*q, n)


BEVEL = 0.9 * MM
GROOVE = 0.35 * MM


def body():
    """The two-shell plastic body: bevelled front and back, straight sides with the seam between."""
    m, g = Mesh(), Mesh()
    o = [(-W / 2, -H / 2), (W / 2, -H / 2), (W / 2, H / 2 - CH), (W / 2 - CH, H / 2), (-W / 2, H / 2)]
    oi = inset(o, BEVEL)
    og = inset(o, GROOVE)
    zf, zb = T / 2, -T / 2
    m.fan([(x, y, zf) for x, y in oi], (0, 0, 1))
    m.fan([(x, y, zb) for x, y in reversed(oi)], (0, 0, -1))
    # Bevels (front: from the face out to the side; back the same way round).
    ring(m, o, zf - BEVEL, oi, zf, 0.9)
    ring(m, oi, zb, o, zb + BEVEL, -0.9)
    # Sides, split by the seam where the two shells meet (a shallow dark groove).
    s = 0.3 * MM
    ring(m, o, -s, o, zf - BEVEL, 0)
    ring(m, o, zb + BEVEL, o, s, 0)
    ring(g, og, -s, og, s)
    ring(g, og, s, o, s)
    ring(g, o, -s, og, -s)
    # Grip ridges near the outer end, each a small rounded rib (two slopes and a top).
    for r in range(8):
        y = H / 2 - 8.5 * MM - r * 1.9 * MM
        x0, x1, h, w = -13 * MM, 13 * MM, 0.55 * MM, 0.55 * MM
        m.quad((x0, y - w, zf), (x1, y - w, zf), (x1, y - w / 3, zf + h), (x0, y - w / 3, zf + h), norm((0, -0.8, 0.6)))
        m.quad((x0, y - w / 3, zf + h), (x1, y - w / 3, zf + h), (x1, y + w / 3, zf + h), (x0, y + w / 3, zf + h), (0, 0, 1))
        m.quad((x0, y + w / 3, zf + h), (x1, y + w / 3, zf + h), (x1, y + w, zf), (x0, y + w, zf), norm((0, 0.8, 0.6)))
    # The connector opening at the end that goes into the console.
    m2 = Mesh()
    m2.quad((-15 * MM, -H / 2 - 0.02 * MM, -2.2 * MM), (15 * MM, -H / 2 - 0.02 * MM, -2.2 * MM),
            (15 * MM, -H / 2 - 0.02 * MM, 2.2 * MM), (-15 * MM, -H / 2 - 0.02 * MM, 2.2 * MM), (0, -1, 0))
    return m, g, m2


def label():
    """The label, slightly sunk into the shell inside a raised lip, as on the real card."""
    m, lip = Mesh(), Mesh()
    x0, x1, y0, y1 = -16 * MM, 16 * MM, -25 * MM, 5 * MM
    z = T / 2 + 0.05 * MM  # just over the shell, below its lip
    m.quad((x0, y0, z), (x1, y0, z), (x1, y1, z), (x0, y1, z), (0, 0, 1), ((0, 1), (1, 1), (1, 0), (0, 0)))
    # The lip: a thin raised frame round it, its inner walls going down to the label.
    e, h = 0.8 * MM, T / 2 + 0.4 * MM
    a = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
    outer = [(x0 - e, y0 - e), (x1 + e, y0 - e), (x1 + e, y1 + e), (x0 - e, y1 + e)]
    for i in range(4):
        j = (i + 1) % 4
        lip.quad((outer[i][0], outer[i][1], h), (outer[j][0], outer[j][1], h), (a[j][0], a[j][1], h), (a[i][0], a[i][1], h), (0, 0, 1))
        dx, dy = a[j][0] - a[i][0], a[j][1] - a[i][1]
        ln = (dx * dx + dy * dy) ** 0.5
        n = (-dy / ln, dx / ln, 0)  # inner wall faces into the recess
        lip.quad((a[i][0], a[i][1], h), (a[j][0], a[j][1], h), (a[j][0], a[j][1], z), (a[i][0], a[i][1], z), n)
        no = (dy / ln, -dx / ln, 0)
        lip.quad((outer[j][0], outer[j][1], h), (outer[i][0], outer[i][1], h), (outer[i][0], outer[i][1], T / 2), (outer[j][0], outer[j][1], T / 2), no)
    return m, lip


def pins():
    m = Mesh()
    for k in range(9):
        x = -14 * MM + k * 3.3 * MM
        m.box(x, -H / 2 - 0.05 * MM, -1.6 * MM, x + 2 * MM, -H / 2 + 0.6 * MM, 1.6 * MM)
    return m


def label_png():
    S = 512
    img = Image.new("RGB", (S, S), (24, 25, 29))
    d = ImageDraw.Draw(img)
    # A soft inner shade at the edges, as printed labels have.
    shade = Image.new("L", (S, S), 0)
    ImageDraw.Draw(shade).rectangle([0, 0, S - 1, S - 1], outline=255, width=26)
    shade = shade.filter(ImageFilter.GaussianBlur(18))
    img = Image.composite(Image.new("RGB", (S, S), (10, 10, 12)), img, shade)
    d = ImageDraw.Draw(img)
    fonts = "/usr/share/fonts/truetype/liberation/"
    big = ImageFont.truetype(fonts + "LiberationSans-BoldItalic.ttf", 150)
    mid = ImageFont.truetype(fonts + "LiberationSans-Bold.ttf", 46)
    small = ImageFont.truetype(fonts + "LiberationSans-Regular.ttf", 40)
    # A fine printed frame and the insertion arrow, as the real label has.
    d.rounded_rectangle([22, 22, S - 23, S - 23], radius=18, outline=(70, 73, 82), width=3)
    d.polygon([(S / 2 - 22, 58), (S / 2 + 22, 58), (S / 2, 30)], fill=(120, 124, 134))
    for text, font, y, col in (("PS2", big, 95, (226, 228, 234)), ("MEMORY CARD", mid, 300, (176, 180, 190)),
                               ("(8MB)", small, 370, (150, 154, 164))):
        w = d.textlength(text, font=font)
        d.text(((S - w) / 2, y), text, font=font, fill=col)
    # The print reads with its top towards the connector, as on the real card (inserted, it reads
    # the right way up from the front of the console).
    img = img.rotate(180)
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def build():
    shell, seam, slot = body()
    lab, lip = label()
    meshes = [("body", shell, 0), ("lip", lip, 0), ("label", lab, 1), ("contacts", pins(), 2), ("seam", seam, 3), ("slot", slot, 3)]
    materials = [
        {"name": "plastic", "pbrMetallicRoughness": {"baseColorFactor": [0.028, 0.029, 0.033, 1], "metallicFactor": 0.0, "roughnessFactor": 0.58}},
        {"name": "label", "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0.0, "roughnessFactor": 0.72}},
        {"name": "gold", "pbrMetallicRoughness": {"baseColorFactor": [1.0, 0.77, 0.34, 1], "metallicFactor": 1.0, "roughnessFactor": 0.35}},
        {"name": "shadow", "pbrMetallicRoughness": {"baseColorFactor": [0.004, 0.004, 0.005, 1], "metallicFactor": 0.0, "roughnessFactor": 0.9}},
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
        idx = b"".join(struct.pack("<H", i) for i in m.idx)
        xs, ys, zs = zip(*m.pos)
        a = len(accessors)
        accessors += [
            {"bufferView": add_view(pos, 34962), "componentType": 5126, "count": len(m.pos), "type": "VEC3",
             "min": [min(xs), min(ys), min(zs)], "max": [max(xs), max(ys), max(zs)]},
            {"bufferView": add_view(nrm, 34962), "componentType": 5126, "count": len(m.nrm), "type": "VEC3"},
            {"bufferView": add_view(uv, 34962), "componentType": 5126, "count": len(m.uv), "type": "VEC2"},
            {"bufferView": add_view(idx, 34963), "componentType": 5123, "count": len(m.idx), "type": "SCALAR"},
        ]
        gl_meshes.append({"name": name, "primitives": [{"attributes": {"POSITION": a, "NORMAL": a + 1, "TEXCOORD_0": a + 2},
                                                         "indices": a + 3, "material": mat}]})
        nodes.append({"name": name, "mesh": len(gl_meshes) - 1})
    img_view = add_view(label_png())
    gltf = {
        "asset": {"version": "2.0", "generator": "nexus_memcard_glb.py"},
        "scene": 0, "scenes": [{"nodes": [len(nodes)]}],
        "nodes": nodes + [{"name": "memory_card", "children": list(range(len(nodes)))}],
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
