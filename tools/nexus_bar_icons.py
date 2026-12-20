#!/usr/bin/env python3
"""Nexus2: the bar's icons from the approved editor (9 melhorias, item 7, 19/12: "ícones da barra novos, traço 1,6"):
Início = console, Jogos = três estojos numa prateleira, Conquistas = troféu, Sistema = controle. The paths are copied
from the editor's q7 (IC); in the bar they are drawn with a 1.6 stroke, inside the bubble with 1.9 (the editor's #nav2b
svg). Writes res/drawable/ic_nx_bar_*.xml and ic_nx_bar_*_b.xml."""
import pathlib
OUT = pathlib.Path(__file__).resolve().parent.parent / 'platforms/android/app/src/main/res/drawable'
IC = {
    'home': ['M3.5 9h17a1 1 0 0 1 1 1v6.5a1 1 0 0 1-1 1h-17a1 1 0 0 1-1-1V10a1 1 0 0 1 1-1z', 'M6 13.25h7.5', 'M17.6 13.25h.01', 'M5 17.5v1.5M19 17.5v1.5'],
    'games': ['M4.6 7h3.6v11.5H4.6zM10.2 4.5h3.6v14h-3.6zM15.8 7h3.6v11.5h-3.6z', 'M2.8 20.5h18.4', 'M11.1 6.6h1.8'],
    'trophy': ['M8 4.5h8V9a4 4 0 0 1-8 0z', 'M8 6.5H5.6a2.4 2.4 0 0 0 2.7 3.6M16 6.5h2.4a2.4 2.4 0 0 1-2.7 3.6', 'M12 13v3.4', 'M9.2 16.4h5.6l.7 3.1H8.5z'],
    'system': ['M7.6 8.2h8.8c2.5 0 3.9 2.1 4.4 5.1.5 3-.4 5.2-2.2 5.2-1.3 0-2-1.1-2.9-2.4H8.3c-.9 1.3-1.6 2.4-2.9 2.4-1.8 0-2.7-2.2-2.2-5.2.5-3 1.9-5.1 4.4-5.1z', 'M7.6 11.4v3M6.1 12.9h3', 'M15.9 12.1h.01M17.7 13.8h.01'],
}
for name, paths in IC.items():
    for suffix, width in (('', '1.6'), ('_b', '1.9')):
        body = ''.join(f'''    <path
        android:pathData="{d}"
        android:strokeColor="#FFFFFFFF"
        android:strokeWidth="{width}"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:fillColor="#00000000" />
''' for d in paths)
        (OUT / f'ic_nx_bar_{name}{suffix}.xml').write_text(f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Nexus2 bar icon from the approved editor (tools/nexus_bar_icons.py; 24dp, tinted at use). -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
{body}</vector>
''')
print('ok')
