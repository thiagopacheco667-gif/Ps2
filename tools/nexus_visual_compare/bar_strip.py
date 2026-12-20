#!/usr/bin/env python3
"""Nexus2: the bar, editor beside app, one row per moment of the bubble's flight from the Início to Conquistas (owner
20/12, fifth stage).

Usage: bar_strip.py OUT.png EDITOR_PREFIX APP_PREFIX [--print]
Pictures are EDITOR_PREFIX_0000.png ... and APP_PREFIX_0000.png ... (see capture_editor.py --bar and
BarEditorCompareTest). --print writes the strip to the log as base64 JPEG between ==NEXUS-IMG barra== markers.
"""
import base64, io, os, sys
from PIL import Image, ImageDraw
from side_by_side import font

TIMES = [0, 192, 368, 560, 672, 1000]


def main(out, ed, ap, show=False):
    w, pad, cap, lab = 664, 12, 40, 150
    rows = []
    for t in TIMES:
        pair = []
        for pre in (ed, ap):
            f = f'{pre}_{t:04d}.png'
            im = Image.open(f).convert('RGB') if os.path.exists(f) else None
            pair.append(im.resize((w, round(im.height * w / im.width)), Image.LANCZOS) if im else None)
        rows.append(pair)
    h = max([c.height for r in rows for c in r if c] or [180])
    img = Image.new('RGB', (lab + 2 * (w + pad) + pad, cap + len(TIMES) * (h + pad) + pad), (5, 11, 28))
    d = ImageDraw.Draw(img); f = font(22)
    d.text((lab + pad, 8), 'Editor aprovado', fill=(234, 242, 255), font=f)
    d.text((lab + 2 * pad + w, 8), 'App (este PR)', fill=(234, 242, 255), font=f)
    for i, (t, pair) in enumerate(zip(TIMES, rows)):
        y = cap + pad + i * (h + pad)
        d.text((10, y + h // 2 - 10), 'parado' if t in (0, 1000) else f'{t} ms', fill=(234, 242, 255), font=f)
        for j, im in enumerate(pair):
            if im: img.paste(im, (lab + pad + j * (w + pad), y))
    img.save(out)
    if show:
        buf = io.BytesIO(); img.save(buf, 'JPEG', quality=88)
        print('==NEXUS-IMG barra=='); print(base64.b64encode(buf.getvalue()).decode()); print('==NEXUS-END barra==')


if __name__ == '__main__':
    a = sys.argv[1:]
    main(a[0], a[1], a[2], '--print' in a)
