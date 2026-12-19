#!/usr/bin/env python3
"""Nexus2: cuts the Memory Card screen's console pictures out of the approved editor (owner, 19/12, third stage).

The editor ("Nexus 2: editor com as 9 melhorias de design", saved in tools/nexus_visual_compare/editor-inicio.html)
draws the PS2 front of the Memory Card screen as eight pictures of 822 x 334 (the stage is 411 x 167): the console with
slot 1 empty, and seven poses of memory card 1 coming out of slot 1 (in, 20/40/60/80 %, out at 28 degrees, and out
pushed 3.5 mm back in for the "seat"). They were rendered from the app's own models with the real PS2 proportions
(302 x 79 mm) and the Início card's label, ridges and graphite.

This keeps the console picture whole and keeps only the card from each pose (the pixels that differ from the empty
console), cropped, so the app holds one big picture and seven small ones. The offsets of each crop are printed for
McFrames.kt. Usage: nexus_memcard_frames.py EDITOR.html OUT_DIR
"""
import base64, io, re, sys
import numpy as np
from PIL import Image

NAMES = ['mc_card_0', 'mc_card_1', 'mc_card_2', 'mc_card_3', 'mc_card_4', 'mc_card_5', 'mc_card_p']


def main(editor, out):
    s = open(editor, encoding='utf-8').read()
    i = s.find('function openMC')
    seg = s[s.rfind('(function(){', 0, i):i]
    m = re.search(r'const FR=\[(.*?)\],FE="(data:[^"]+)"', seg, re.S)
    frames = [Image.open(io.BytesIO(base64.b64decode(u.split(',')[1]))).convert('RGBA')
              for u in re.findall(r'"(data:image/png;base64,[^"]+)"', m.group(1))]
    empty = Image.open(io.BytesIO(base64.b64decode(m.group(2).split(',')[1]))).convert('RGBA')
    empty.save(f'{out}/mc_console.png', optimize=True)
    e = np.asarray(empty).astype(int)
    for name, f in zip(NAMES, frames):
        g = np.asarray(f).astype(int)
        mask = np.abs(g - e).max(-1) > 2
        grown = mask.copy()                      # one pixel more, for the card's soft edge
        grown[1:] |= mask[:-1]; grown[:-1] |= mask[1:]; grown[:, 1:] |= mask[:, :-1]; grown[:, :-1] |= mask[:, 1:]
        ys, xs = np.where(grown)
        x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
        sprite = g[y0:y1, x0:x1].copy()
        sprite[~grown[y0:y1, x0:x1]] = 0
        Image.fromarray(sprite.astype('uint8'), 'RGBA').save(f'{out}/{name}.png', optimize=True)
        print(f'{name}: IntOffset({x0}, {y0}), {x1 - x0} x {y1 - y0}')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
