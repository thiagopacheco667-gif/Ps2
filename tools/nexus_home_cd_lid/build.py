#!/usr/bin/env python3
"""Nexus2: rasterises the Home's CD tray, hinge and glass lid from the approved editor's SVG layers (owner, 18/12; the
editor "Nexus 2: editor com as 9 melhorias de design", layers LIDL from estrutura5.py) into the app's drawables.

editor_layers.json = [cavity under the disc, disc edge + hole over the disc, hinge + 26 lid frames (0°…50°, every 2°)].
Every picture is cut to the same box (x −4…104, y −10…108 in units of the 99-unit tray) at 3 px per unit and saved as
WebP in res/drawable-nodpi/home_cd_*.webp. HomeCdLid.kt draws them in that box.

Needs the system librsvg and cairo (ctypes) and Pillow. Run from the repository root:
    python3 tools/nexus_home_cd_lid/build.py
"""
import ctypes as C, io, json, os, re

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'platforms', 'android', 'app', 'src', 'main', 'res', 'drawable-nodpi')
S = 3                                   # px per editor unit
BOX = (-4, -10, 108, 118)               # x, y, w, h in tray units (the SVG viewBox starts at −14, −52)

rs = C.CDLL('librsvg-2.so.2'); ca = C.CDLL('libcairo.so.2'); go = C.CDLL('libgobject-2.0.so.0')
rs.rsvg_handle_new_from_data.restype = C.c_void_p; rs.rsvg_handle_new_from_data.argtypes = [C.c_char_p, C.c_size_t, C.c_void_p]
ca.cairo_image_surface_create.restype = C.c_void_p; ca.cairo_image_surface_create.argtypes = [C.c_int, C.c_int, C.c_int]
ca.cairo_create.restype = C.c_void_p; ca.cairo_create.argtypes = [C.c_void_p]
class Rect(C.Structure): _fields_ = [('x', C.c_double), ('y', C.c_double), ('w', C.c_double), ('h', C.c_double)]
rs.rsvg_handle_render_document.argtypes = [C.c_void_p, C.c_void_p, C.POINTER(Rect), C.c_void_p]
ca.cairo_surface_write_to_png.argtypes = [C.c_void_p, C.c_char_p]
ca.cairo_destroy.argtypes = [C.c_void_p]; ca.cairo_surface_destroy.argtypes = [C.c_void_p]; go.g_object_unref.argtypes = [C.c_void_p]


def render(svg: str, path: str):
    svg = re.sub(r'style="[^"]*"', '', svg, count=1)
    if 'xmlns=' not in svg:
        svg = svg.replace('<svg ', '<svg xmlns="http://www.w3.org/2000/svg" ', 1)
    b = svg.encode()
    h = rs.rsvg_handle_new_from_data(b, len(b), None)
    s = ca.cairo_image_surface_create(0, 127 * S, 165 * S); cr = ca.cairo_create(s)
    rs.rsvg_handle_render_document(h, cr, C.byref(Rect(0, 0, 127 * S, 165 * S)), None)
    ca.cairo_surface_write_to_png(s, path.encode()); ca.cairo_destroy(cr); ca.cairo_surface_destroy(s); go.g_object_unref(h)


def main():
    from PIL import Image
    L = json.load(open(os.path.join(HERE, 'editor_layers.json')))
    fr = re.findall(r'<svg class="[^"]*".*?</svg>', L[2], re.S)
    parts = [('under', L[0]), ('over', L[1]), ('hinge', fr[0])] + [(f'f{i:02d}', f) for i, f in enumerate(fr[1:])]
    x0, y0 = (BOX[0] + 14) * S, (BOX[1] + 52) * S
    crop = (x0, y0, x0 + BOX[2] * S, y0 + BOX[3] * S)
    tmp = os.path.join(HERE, '_tmp.png')
    for name, svg in parts:
        render(svg, tmp)
        Image.open(tmp).crop(crop).save(os.path.join(OUT, f'home_cd_{name}.webp'), 'WEBP', quality=92, alpha_quality=100, method=6)
    os.remove(tmp)
    print('ok', len(parts))


if __name__ == '__main__':
    main()
