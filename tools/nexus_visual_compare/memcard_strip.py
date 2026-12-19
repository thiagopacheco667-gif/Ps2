#!/usr/bin/env python3
"""Nexus2: the Memory Card screen's opening flight, editor above and app below, one column per moment (owner 19/12,
third stage). Moments the editor picture lacks (it is photographed at 150, 300 and 450 ms and settled) stay empty.

Usage: memcard_strip.py OUT.png EDITOR_PREFIX APP_PREFIX [--print]
Pictures are EDITOR_PREFIX_0150.png ... and APP_PREFIX_0150.png ...; the settled ones are EDITOR_PREFIX_1600.png and
APP_PREFIX_1600.png. --print writes the strip to the log as base64 JPEG between ==NEXUS-IMG voo== markers.
"""
import base64, io, os, sys
from PIL import Image, ImageDraw
from side_by_side import font

TIMES = [0, 150, 300, 450, 600, 700, 900, 1600]


def main(out, ed, ap, show=False):
    w, pad, cap, lab = 220, 12, 34, 150
    cells = {}
    for row, pre in (('Editor', ed), ('App', ap)):
        for t in TIMES:
            f = f'{pre}_{t:04d}.png'
            if os.path.exists(f):
                im = Image.open(f).convert('RGB')
                cells[row, t] = im.resize((w, round(im.height * w / im.width)), Image.LANCZOS)
    h = max([c.height for c in cells.values()] or [480])
    img = Image.new('RGB', (lab + len(TIMES) * (w + pad) + pad, cap + 2 * (h + pad) + pad), (5, 11, 28))
    d = ImageDraw.Draw(img); f = font(20)
    for i, t in enumerate(TIMES):
        d.text((lab + pad + i * (w + pad), 6), 'parado' if t == 1600 else f'{t} ms', fill=(234, 242, 255), font=f)
    for r, row in enumerate(('Editor', 'App')):
        y = cap + pad + r * (h + pad)
        d.text((10, y + h // 2), row, fill=(234, 242, 255), font=f)
        for i, t in enumerate(TIMES):
            if (row, t) in cells:
                img.paste(cells[row, t], (lab + pad + i * (w + pad), y))
    img.save(out)
    if show:
        buf = io.BytesIO(); img.save(buf, 'JPEG', quality=86)
        print('==NEXUS-IMG voo=='); print(base64.b64encode(buf.getvalue()).decode()); print('==NEXUS-END voo==')


if __name__ == '__main__':
    a = sys.argv[1:]
    main(a[0], a[1], a[2], '--print' in a)
