#!/usr/bin/env python3
"""Nexus2: puts the editor's Início and the app's side by side with a caption over each (Pillow): the whole screen
(OUT.png) and a closer look at the console panel at the bottom (OUT-painel.png).

Usage: side_by_side.py EDITOR.png APP.png OUT.png [--print]
--print also writes both pictures to the log as base64 JPEG between ==NEXUS-IMG name== markers, so they can be read
where the artifact download is not reachable.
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


def main(ed, ap, out, show=False):
    a = Image.open(ed).convert('RGB'); b = Image.open(ap).convert('RGB')
    whole = pair(a, b, 640)
    whole.save(out)
    # The console panel: the lower 40 % of each screen.
    crop = lambda im: im.crop((0, int(im.height * 0.60), im.width, im.height))
    panel = pair(crop(a), crop(b), 900)
    po = out[:-4] + '-painel.png'
    panel.save(po)
    if show:
        for name, im in (('inteiro', whole), ('painel', panel)):
            buf = io.BytesIO(); im.save(buf, 'JPEG', quality=88)
            print(f'==NEXUS-IMG {name}=='); print(base64.b64encode(buf.getvalue()).decode()); print(f'==NEXUS-END {name}==')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2], sys.argv[3], '--print' in sys.argv)
