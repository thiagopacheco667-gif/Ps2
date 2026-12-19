#!/usr/bin/env python3
"""Nexus2: photographs the approved editor's Início (the phone, 443 × 986 at 3x) with the runner's Chrome, for the
editor × app picture in each pull request (owner's request, 19/12).

The editor is the owner's approved reference, "Nexus 2: editor com as 9 melhorias de design" (editor-inicio.html, saved
here). It opens on the Início with every approved choice on. The repository is public, so the game covers, disc scans
and the video frame embedded in the editor were replaced with a plain navy tile (the art belongs to the games'
publishers); the app's picture shows its empty cases too, so the two sides compare the same thing.

Usage: capture_editor.py OUT.png [--bib | --mc | --mcfly]      (needs: pip install playwright; Google Chrome installed)
--bib photographs the Biblioteca instead (second stage, 19/12): the editor is switched to it the way its own "Ver a luz
de novo" button does, and the picture is taken 7.7 s later, when the entrance light is over, the lid has settled and the
slow wave over BIBLIOTECA is between two passes (it passes every 5.2 s from 4.15 s on).
--mc photographs the Memory Card screen (third stage, 19/12), opened the way a tap on MC1 opens it, 1.6 s later (the
card has seated, the panel and the guide line are up).
--mcfly photographs the opening flight at 150, 300 and 450 ms into OUT_0150.png and so on: the page's clock is frozen
and every animation is stopped at that moment, so the pictures fall on the editor's exact times.
"""
import pathlib, sys
from playwright.sync_api import sync_playwright

HERE = pathlib.Path(__file__).resolve().parent


OPEN_MC1 = ("openMC(document.querySelector('#phone .slotb[data-n=\"1\"] .mcg')"
            " || document.querySelector('#phone .slotb[data-n=\"1\"] .mcin'))")


def memcard(out):
    with sync_playwright() as p:
        b = p.chromium.launch(channel='chrome')
        pg = b.new_page(viewport={'width': 1200, 'height': 1150}, device_scale_factor=3)
        pg.goto((HERE / 'editor-inicio.html').as_uri(), wait_until='load', timeout=120_000)
        pg.evaluate('document.fonts.ready')
        pg.wait_for_timeout(6_000)
        pg.evaluate(OPEN_MC1)
        pg.wait_for_timeout(1_600)
        pg.locator('#mcscr').screenshot(path=out, animations='allow')
        b.close()


def memcard_flight(out):
    stem = out[:-4]
    with sync_playwright() as p:
        b = p.chromium.launch(channel='chrome')
        for ms in (150, 300, 450):
            pg = b.new_page(viewport={'width': 1200, 'height': 1150}, device_scale_factor=3)
            pg.clock.install()
            pg.goto((HERE / 'editor-inicio.html').as_uri(), wait_until='load', timeout=120_000)
            pg.evaluate('document.fonts.ready')
            pg.clock.run_for(6_000)
            pg.wait_for_timeout(1_500)
            # Every animation started from now on remembers the page's (frozen) time when it began.
            pg.evaluate("() => { const o = Element.prototype.animate; Element.prototype.animate = function (k, t) {"
                        " const a = o.call(this, k, t); a.__t0 = Date.now(); return a } }")
            pg.evaluate(OPEN_MC1)
            pg.clock.run_for(ms)
            pg.evaluate("() => { const now = Date.now(); document.getAnimations().forEach(a => { a.pause();"
                        " if (a.__t0 != null) a.currentTime = now - a.__t0 }) }")
            pg.locator('#holder').screenshot(path=f'{stem}_{ms:04d}.png', animations='allow')
            pg.close()
        b.close()


def main(out, bib=False):
    with sync_playwright() as p:
        b = p.chromium.launch(channel='chrome')
        pg = b.new_page(viewport={'width': 1200, 'height': 1150}, device_scale_factor=3)
        pg.goto((HERE / 'editor-inicio.html').as_uri(), wait_until='load', timeout=120_000)
        pg.evaluate('document.fonts.ready')
        if bib:
            pg.wait_for_timeout(1_000)
            pg.evaluate("document.getElementById('reentb').click()")
            pg.wait_for_timeout(7_700)
        else:
            # The entrance, the light over NEXUS2 and the lid's spring are over after a few seconds.
            pg.wait_for_timeout(6_000)
        pg.locator('#phone').screenshot(path=out, animations='allow')
        b.close()


if __name__ == '__main__':
    if '--mc' in sys.argv:
        memcard(sys.argv[1])
    elif '--mcfly' in sys.argv:
        memcard_flight(sys.argv[1])
    else:
        main(sys.argv[1], '--bib' in sys.argv)
