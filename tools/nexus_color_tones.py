#!/usr/bin/env python3
"""Nexus2: the "12 tons" colour rule (owner, 19/12, item 9 of the design improvements), the same function the approved
editor applies (q.js: isBlue / near / remap). Every blue or blue-grey colour literal `Color(0xAARRGGBB)` within 46 of one
of the 12 tones becomes that tone (the alpha byte is kept); neutral greys, the graphite and colours far from every tone
stay as they are.

Usage: nexus_color_tones.py FILE [--skip-between START END]...   (rewrites FILE in place; prints what changed)
Lines between a line containing START and the next line containing END are left alone (e.g. code shared with
another screen, or the memory card, which the rule leaves out).
"""
import re, sys

TONES = ['01030A', '050B1C', '0A1430', '121E3E', '1E2C50', '2E4070', '4A5E8E', '8A9BBD', '8CC0FF', 'C8DCFF', 'EAF2FF', '3C8CFF']
TR = [tuple(int(t[i:i + 2], 16) for i in (0, 2, 4)) for t in TONES]


def is_blue(r, g, b):
    mx, mn = max(r, g, b), min(r, g, b)
    if mx < 6 or mn > 248:
        return False
    if mx - mn <= 14:
        return mx > 150
    return b >= r and b + 6 >= g and b - r >= 12


def near(r, g, b):
    if not is_blue(r, g, b):
        return None
    best = min(TR, key=lambda t: (t[0] - r) ** 2 + (t[1] - g) ** 2 + (t[2] - b) ** 2)
    d = ((best[0] - r) ** 2 + (best[1] - g) ** 2 + (best[2] - b) ** 2) ** 0.5
    return best if d <= 46 else None


def main():
    path = sys.argv[1]
    skips = []
    a = sys.argv[2:]
    while a:
        assert a[0] == '--skip-between'
        skips.append((a[1], a[2])); a = a[3:]
    out, skipping, changed = [], None, 0
    for n, line in enumerate(open(path, encoding='utf8').read().split('\n'), 1):
        if skipping is None:
            for s, e in skips:
                if s in line:
                    skipping = e
        if skipping is not None:
            out.append(line)
            if skipping in line and not any(s in line for s, _ in skips if s != skipping):
                skipping = None
            continue

        def sub(m):
            nonlocal changed
            argb = m.group(1)
            r, g, b = (int(argb[i:i + 2], 16) for i in (2, 4, 6))
            t = near(r, g, b)
            if not t:
                return m.group(0)
            new = 'Color(0x' + argb[:2].upper() + ''.join(f'{x:02X}' for x in t) + ')'
            if new != m.group(0).replace('0x', '0x').upper().replace('COLOR', 'Color'):
                changed += 1
                print(f'{path}:{n}: {m.group(0)} -> {new}')
            return new
        out.append(re.sub(r'Color\(0x([0-9A-Fa-f]{8})\)', sub, line))
    open(path, 'w', encoding='utf8').write('\n'.join(out))
    print('changed', changed)


if __name__ == '__main__':
    main()
