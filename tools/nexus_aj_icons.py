#!/usr/bin/env python3
"""Nexus2: turns the stroke icons of the approved editor's Configurações (the P table in the editor's Ajustes script,
tools/nexus_visual_compare/editor-inicio.html) into Android vector drawables, res/drawable/ic_aj_<name>.xml, so the app
draws the very same lines (owner 20/12, fourth stage). 24 × 24 viewport, stroke 1.6, round caps, tinted at use.

Usage: python tools/nexus_aj_icons.py
"""
import pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent
EDITOR = ROOT / 'tools/nexus_visual_compare/editor-inicio.html'
OUT = ROOT / 'platforms/android/app/src/main/res/drawable'


def num(v):
    return f'{float(v):g}'


def circle(a):
    cx, cy, r = float(a['cx']), float(a['cy']), float(a['r'])
    return f'M{num(cx - r)},{num(cy)} a{num(r)},{num(r)} 0 1,0 {num(2 * r)},0 a{num(r)},{num(r)} 0 1,0 {num(-2 * r)},0 Z'


def rect(a):
    x, y, w, h = (float(a[k]) for k in ('x', 'y', 'width', 'height'))
    r = float(a.get('rx', 0))
    if r <= 0:
        return f'M{num(x)},{num(y)} h{num(w)} v{num(h)} h{num(-w)} Z'
    return (f'M{num(x + r)},{num(y)} h{num(w - 2 * r)} a{num(r)},{num(r)} 0 0,1 {num(r)},{num(r)} v{num(h - 2 * r)} '
            f'a{num(r)},{num(r)} 0 0,1 {num(-r)},{num(r)} h{num(-(w - 2 * r))} a{num(r)},{num(r)} 0 0,1 {num(-r)},{num(-r)} '
            f'v{num(-(h - 2 * r))} a{num(r)},{num(r)} 0 0,1 {num(r)},{num(-r)} Z')


def elements(svg):
    for tag, attrs in re.findall(r'<(path|circle|rect)\s([^>]*?)/?>', svg):
        a = dict(re.findall(r'([\w-]+)="([^"]*)"', attrs))
        d = a['d'] if tag == 'path' else circle(a) if tag == 'circle' else rect(a)
        filled = a.get('fill') == 'currentColor'
        stroked = a.get('stroke') != 'none'
        yield d, filled, stroked


def vector(svg):
    out = []
    for d, filled, stroked in elements(svg):
        p = [f'        android:pathData="{d}"']
        if filled:
            p.append('        android:fillColor="#FFFFFFFF"')
        else:
            p.append('        android:fillColor="#00000000"')
        if stroked:
            p += ['        android:strokeColor="#FFFFFFFF"', '        android:strokeWidth="1.6"',
                  '        android:strokeLineCap="round"', '        android:strokeLineJoin="round"']
        out.append('    <path\n' + '\n'.join(p) + ' />')
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- Nexus2: icon of the approved editor\'s Configurações (tools/nexus_aj_icons.py; 24dp, tinted at use). -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="24dp"\n    android:height="24dp"\n'
            '    android:viewportWidth="24"\n    android:viewportHeight="24">\n' + '\n'.join(out) + '\n</vector>\n')


def main():
    html = EDITOR.read_text(encoding='utf8')
    js = re.search(r'id="ajjs">\n(.*?)\n</script>', html, re.S).group(1)
    table = re.search(r'const P=\{(.*?)\};', js, re.S).group(1)
    n = 0
    for name, svg in re.findall(r"(\w+):'([^']*)'", table):
        (OUT / f'ic_aj_{name.lower()}.xml').write_text(vector(svg), encoding='utf8')
        n += 1
    print(n, 'icons')


if __name__ == '__main__':
    main()
