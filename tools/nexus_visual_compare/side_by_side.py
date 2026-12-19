#!/usr/bin/env python3
"""Nexus2: puts the editor's Início and the app's side by side with a caption over each (Pillow): the whole screen
(OUT.png) and a closer look at the console panel at the bottom (OUT-painel.png).

Usage: side_by_side.py EDITOR.png APP.png OUT.png [--print] [--crop NAME:TOP:BOTTOM]...
--print also writes both pictures to the log as base64 JPEG between ==NEXUS-IMG name== markers, so they can be read
where the artifact download is not reachable.
--crop adds a closer look at a band of the screen (TOP and BOTTOM as fractions of the height), saved as OUT-NAME.png;
without it the one close look is the console panel at the bottom (painel, 0.60 to 1).
"""
import base64, io, sys
from PIL import Image, ImageDraw, ImageFont


def font(n):
    try:
        return ImageFont.truetype('DejaVuSans.ttf', n)
    except OSError:
        return ImageFont.load_default()


def pair(a, b, w, captions=('Editor aprovado', 'App (este PR)')):
    a = a.resize((w, round(a.height * w / a.width)), Image.LANCZOS)
    b = b.resize((w, round(b.height * w / b.width)), Image.LANCZOS)
    h = max(a.height, b.height); pad, cap = 24, 56
    img = Image.new('RGB', (w * 2 + pad * 3, h + pad * 2 + cap), (5, 11, 28))
    img.paste(a, (pad, pad + cap)); img.paste(b, (pad * 2 + w, pad + cap))
    d = ImageDraw.Draw(img); f = font(26)
    d.text((pad, pad), captions[0], fill=(234, 242, 255), font=f)
    d.text((pad * 2 + w, pad), captions[1], fill=(234, 242, 255), font=f)
    return img


def main(ed, ap, out, show=False, crops=(('painel', 0.60, 1.0),)):
    a = Image.open(ed).convert('RGB'); b = Image.open(ap).convert('RGB')
    whole = pair(a, b, 640)
    whole.save(out)
    shots = [('inteiro', whole)]
    for name, t, btm in crops:
        crop = lambda im: im.crop((0, int(im.height * t), im.width, int(im.height * btm)))
        im = pair(crop(a), crop(b), 900)
        im.save(out[:-4] + '-' + name + '.png')
        shots.append((name, im))
    if show:
        for name, im in shots:
            buf = io.BytesIO(); im.save(buf, 'JPEG', quality=88)
            print(f'==NEXUS-IMG {name}=='); print(base64.b64encode(buf.getvalue()).decode()); print(f'==NEXUS-END {name}==')


if __name__ == '__main__':
    args = sys.argv[1:]
    crops = [(c.split(':')[0], float(c.split(':')[1]), float(c.split(':')[2])) for i, c in enumerate(args) if i and args[i - 1] == '--crop']
    main(args[0], args[1], args[2], '--print' in args, tuple(crops) or (('painel', 0.60, 1.0),))
