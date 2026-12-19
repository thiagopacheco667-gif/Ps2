#!/usr/bin/env python3
"""Nexus2: photographs the approved editor's Início (the phone, 443 × 986 at 3x) with the runner's Chrome, for the
editor × app picture in each pull request (owner's request, 19/12).

The editor is the owner's approved reference, "Nexus 2: editor com as 9 melhorias de design" (editor-inicio.html, saved
here). It opens on the Início with every approved choice on. The repository is public, so the game covers, disc scans
and the video frame embedded in the editor were replaced with a plain navy tile (the art belongs to the games'
publishers); the app's picture shows its empty cases too, so the two sides compare the same thing.

Usage: capture_editor.py OUT.png [--bib]      (needs: pip install playwright; Google Chrome installed)
--bib photographs the Biblioteca instead (second stage, 19/12): the editor is switched to it the way its own "Ver a luz
de novo" button does, and the picture is taken 7.7 s later, when the entrance light is over, the lid has settled and the
slow wave over BIBLIOTECA is between two passes (it passes every 5.2 s from 4.15 s on).
"""
import pathlib, sys
from playwright.sync_api import sync_playwright

HERE = pathlib.Path(__file__).resolve().parent


def main(out, bib=False):
    with sync_playwright() as p:
        b = p.chromium.launch(channel='chrome')
        pg = b.new_page(viewport={'width': 1200, 'height': 1150}, device_scale_factor=3)
        pg.goto((HERE / 'editor-inicio.html').as_uri(), wait_until='load', timeout=120_000)
        pg.evaluate('document.fonts.ready')
        if bib:
            pg.wait_for_timeout(1_000)
            pg.evaluate("O.tela='bib';if(O.bapp!=='corrigido')O.bapp='corrigido';syncO();setMode('proposta')")
            pg.wait_for_timeout(7_700)
        else:
            # The entrance, the light over NEXUS2 and the lid's spring are over after a few seconds.
            pg.wait_for_timeout(6_000)
        pg.locator('#phone').screenshot(path=out, animations='allow')
        b.close()


if __name__ == '__main__':
    main(sys.argv[1], '--bib' in sys.argv)
