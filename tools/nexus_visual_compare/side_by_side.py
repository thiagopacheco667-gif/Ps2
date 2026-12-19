#!/usr/bin/env python3
"""Nexus2: puts the editor's Início and the app's side by side with a caption under each (Pillow).

Usage: side_by_side.py EDITOR.png APP.png OUT.png
"""
import sys
from PIL import Image, ImageDraw, ImageFont

W = 640


def fit(path):
    im = Image.open(path).convert('RGB')
    return im.resize((W, round(im.height * W / im.width)), Image.LANCZOS)


def main(ed, ap, out):
    a, b = fit(ed), fit(ap)
    h = max(a.height, b.height)
    pad, cap = 24, 56
    img = Image.new('RGB', (W * 2 + pad * 3, h + pad * 2 + cap), (5, 11, 28))
    img.paste(a, (pad, pad + cap)); img.paste(b, (pad * 2 + W, pad + cap))
    d = ImageDraw.Draw(img)
    try:
        f = ImageFont.truetype('DejaVuSans.ttf', 26)
    except OSError:
        f = ImageFont.load_default()
    d.text((pad, pad), 'Editor aprovado', fill=(234, 242, 255), font=f)
    d.text((pad * 2 + W, pad), 'App (este PR)', fill=(234, 242, 255), font=f)
    img.save(out)


if __name__ == '__main__':
    main(*sys.argv[1:4])
