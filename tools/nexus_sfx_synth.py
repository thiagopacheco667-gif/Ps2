"""Nexus2 UI sounds, v4 "Nexus Pulse": original synthesis (no samples, nothing from any console).

Minimal electronic tones: pure sines and soft FM glass, filtered air, a controlled low end and a
short stereo room built from decaying noise (convolution), so each blip sits in a little space.

Usage: python3 tools/nexus_sfx_synth.py platforms/android/app/src/main/res/raw
Then, in that folder: for f in sfx_*.wav; do ffmpeg -y -i $f -c:a libvorbis -q:a 6 ${f%.wav}.ogg && rm $f; done
"""
import numpy as np, wave, sys, os

SR = 44100
rng = np.random.default_rng(11)


def t(d): return np.arange(int(SR * d)) / SR


def n(m): return 440 * 2 ** ((m - 69) / 12)


def env(length, a, d):
    x = np.arange(length) / SR
    e = np.exp(-x / d)
    if a > 0:
        e *= np.clip(x / a, 0, 1) ** 1.5
    return e


def sine(f, dur, dec, amp=1.0, a=0.004):
    x = t(dur)
    return amp * np.sin(2 * np.pi * f * x) * env(len(x), a, dec)


def glass(f, dur, dec, amp=1.0, a=0.003, index=1.2):
    """Soft FM: a sine whose brightness fades faster than its body — a crystalline ping."""
    x = t(dur)
    mod = index * np.exp(-x / (dec * 0.35)) * np.sin(2 * np.pi * f * 3.0 * x)
    return amp * np.sin(2 * np.pi * f * x + mod) * env(len(x), a, dec)


def glide(f0, f1, dur, dec, amp=1.0, a=0.006):
    x = t(dur)
    f = f0 * (f1 / f0) ** (x / dur)
    return amp * np.sin(2 * np.pi * np.cumsum(f) / SR) * env(len(x), a, dec)


def band(sig, lo, hi):
    F = np.fft.rfft(sig)
    fr = np.fft.rfftfreq(len(sig), 1 / SR)
    F[(fr < lo) | (fr > hi)] = 0
    return np.fft.irfft(F, len(sig))


def air(dur, lo, hi, a, dec, amp=1.0, sweep=None):
    """Filtered noise. With sweep=(lo1, hi1) the band moves over the sound (a soft whoosh)."""
    m = int(SR * dur)
    w = rng.standard_normal(m)
    if sweep is None:
        y = band(w, lo, hi)
    else:
        parts = 8
        y = np.zeros(m)
        for k in range(parts):
            c = k / (parts - 1)
            b = band(w, lo + (sweep[0] - lo) * c, hi + (sweep[1] - hi) * c)
            win = np.clip(1 - np.abs(np.linspace(0, parts - 1, m) - k), 0, 1)
            y += b * win
    y /= np.abs(y).max() + 1e-9
    return amp * y * env(m, a, dec)


def mix(dur, *parts):
    out = np.zeros(int(SR * dur))
    for off, sig in parts:
        i = int(SR * off)
        j = min(len(out), i + len(sig))
        out[i:j] += sig[: j - i]
    return out


_ir_cache = {}


def room(size):
    """Stereo impulse response: decaying, darkening noise, different per side (width)."""
    if size in _ir_cache:
        return _ir_cache[size]
    length = int(SR * size)
    x = np.arange(length) / SR
    irs = []
    for seed in (3, 5):
        r = np.random.default_rng(seed).standard_normal(length)
        r = band(r, 180, 9000)
        r *= np.exp(-x / (size / 5.0))
        r[: int(SR * 0.012)] *= np.linspace(0, 1, int(SR * 0.012))  # short pre-delay
        irs.append(r / np.sqrt((r ** 2).sum()))
    _ir_cache[size] = irs
    return irs


def conv(a, b):
    m = len(a) + len(b) - 1
    size = 1 << (m - 1).bit_length()
    return np.fft.irfft(np.fft.rfft(a, size) * np.fft.rfft(b, size), size)[:m]


def space(dry, wet=0.22, size=0.8, width=0.18):
    """Dry in the middle (slightly widened), room on both sides."""
    irL, irR = room(size)
    tail = len(irL)
    d = np.concatenate([dry, np.zeros(tail)])
    lag = int(SR * 0.0006)
    dl = d
    dr = np.concatenate([np.zeros(lag), d[:-lag]]) if lag else d
    wl = np.resize(np.concatenate([conv(dry, irL), [0.0]]), len(d))
    wr = np.resize(np.concatenate([conv(dry, irR), [0.0]]), len(d))
    L = (1 - width) * d + width * dl + wet * wl
    R = (1 - width) * d + width * dr + wet * wr
    return np.stack([L, R])


def finish(st, peak_db, fade=0.03):
    mag = np.abs(st).max(axis=0)
    thr = mag.max() * 10 ** (-46 / 20)
    idx = np.nonzero(mag > thr)[0]
    st = st[:, : idx[-1] + 1] if len(idx) else st
    k = min(int(SR * fade), st.shape[1])
    st[:, -k:] *= np.linspace(1, 0, k)
    st[:, : 32] *= np.linspace(0, 1, 32)
    return st / (np.abs(st).max() + 1e-9) * 10 ** (peak_db / 20)


def save(name, st):
    p = os.path.join(sys.argv[1], name)
    d = (np.clip(st.T, -1, 1) * 32767).astype('<i2')
    with wave.open(p, 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(d.tobytes())


def out(name, dry, peak, wet=0.22, size=0.8):
    save(name, finish(space(dry, wet, size), peak))


# --- Cursor: a near-silent glass tick, two pitches so a fast walk does not machine-gun -----------
out("sfx_nav_a.wav", mix(0.12, (0, glass(n(88), 0.1, 0.022, 1.0, a=0.001, index=0.6))), -19, 0.16, 0.5)
out("sfx_nav_b.wav", mix(0.12, (0, glass(n(91), 0.1, 0.022, 1.0, a=0.001, index=0.6))), -19, 0.16, 0.5)

# --- Tab / category: a short airy swish with one clear ping on top ------------------------------
out("sfx_tab.wav", mix(0.4, (0, air(0.14, 1800, 6000, 0.03, 0.04, 0.22, sweep=(3500, 11000))),
                       (0.03, glass(n(86), 0.35, 0.09, 0.9, index=0.8))), -13, 0.26, 0.9)

# --- Select / confirm: two glass notes a fifth apart, the second brighter -----------------------
out("sfx_click.wav", mix(0.6, (0, sine(n(52), 0.12, 0.035, 0.35, a=0.002)),
                         (0, glass(n(81), 0.45, 0.10, 0.75)),
                         (0.045, glass(n(88), 0.55, 0.14, 1.0))), -10, 0.28, 1.0)

# --- Open a menu / screen: rising air into a soft glass ping ------------------------------------
out("sfx_submenu.wav", mix(0.7, (0, air(0.22, 800, 3000, 0.12, 0.06, 0.28, sweep=(2500, 9000))),
                           (0.1, glass(n(83), 0.55, 0.16, 0.9)),
                           (0.1, sine(n(59), 0.4, 0.12, 0.25, a=0.02))), -11, 0.3, 1.1)

# --- Back: the same gesture reversed, quieter, falling --------------------------------------------
out("sfx_back.wav", mix(0.55, (0, glide(n(83), n(76), 0.3, 0.09, 0.8, a=0.004)),
                        (0, air(0.16, 3000, 9000, 0.01, 0.05, 0.16, sweep=(900, 3000)))), -12, 0.24, 0.9)

# --- Toggles: up a fourth / down a fourth -----------------------------------------------------------
out("sfx_toggle_on.wav", mix(0.45, (0, glass(n(81), 0.25, 0.05, 0.7, index=0.6)),
                             (0.05, glass(n(86), 0.35, 0.09, 1.0, index=0.8))), -13, 0.22, 0.8)
out("sfx_toggle_off.wav", mix(0.45, (0, glass(n(86), 0.25, 0.05, 0.7, index=0.6)),
                              (0.05, glass(n(81), 0.3, 0.07, 0.9, index=0.5))), -14, 0.22, 0.8)

# --- Reset: a soft low pulse with a falling third on top ---------------------------------------
out("sfx_reset.wav", mix(0.8, (0, sine(n(40), 0.5, 0.12, 0.6, a=0.01)),
                         (0.02, glass(n(81), 0.4, 0.1, 0.6)), (0.09, glass(n(77), 0.5, 0.14, 0.7))), -11, 0.3, 1.1)

# --- Popups: glass dyad in / out ------------------------------------------------------------------
out("sfx_popup_open.wav", mix(0.8, (0, air(0.18, 2000, 8000, 0.06, 0.05, 0.14)),
                              (0.03, glass(n(79), 0.6, 0.2, 0.7)), (0.07, glass(n(86), 0.7, 0.24, 0.8))), -13, 0.32, 1.2)
out("sfx_popup_close.wav", mix(0.6, (0, glass(n(86), 0.4, 0.1, 0.6)), (0.05, glass(n(79), 0.5, 0.14, 0.7))), -14, 0.28, 1.0)

# --- In-game menu: a deep, short swell under one high glass note ----------------------------------
pad = [n(45), n(52), n(57), n(64)]
s = mix(1.4, *[(i * 0.02, sine(f, 1.3, 0.45, 0.45, a=0.12)) for i, f in enumerate(pad)],
        (0.12, glass(n(88), 0.9, 0.3, 0.35)), (0, air(0.5, 300, 2500, 0.2, 0.15, 0.12)))
save("sfx_menu.wav", finish(space(s, 0.35, 1.6, 0.25), -10))

# --- Wake / sleep: four glass notes up / down (a major ninth chord, spread) ------------------------
up = [n(64), n(71), n(76), n(78)]
s = mix(1.5, *[(i * 0.08, glass(f, 1.1, 0.35, 0.8)) for i, f in enumerate(up)])
save("sfx_wake.wav", finish(space(s, 0.35, 1.6, 0.25), -11))
s = mix(1.5, *[(i * 0.09, glass(f, 1.1, 0.35, 0.8)) for i, f in enumerate(reversed(up))])
save("sfx_sleep.wav", finish(space(s, 0.35, 1.6, 0.25), -12))

# --- New events -----------------------------------------------------------------------------------
# Startup: a low swell, then a slow shimmer of glass notes rising, long room. ~2.5 s.
sub = sine(n(33), 2.4, 0.9, 0.55, a=0.5) + sine(n(45), 2.4, 0.8, 0.35, a=0.45)
shimmer = [(0.35 + i * 0.16, glass(f, 1.8, 0.55, 0.55 + 0.1 * i)) for i, f in enumerate((n(64), n(71), n(76), n(83), n(88)))]
s = mix(2.6, (0, sub), (0, air(1.4, 400, 3000, 0.7, 0.4, 0.18, sweep=(2000, 10000))), *shimmer)
save("sfx_boot.wav", finish(space(s, 0.45, 2.2, 0.3), -9, fade=0.3))

# Start a game: a whoosh up into a bright open chord (no third), then silence for the game.
s = mix(1.6, (0, air(0.45, 600, 2500, 0.3, 0.12, 0.4, sweep=(3000, 12000))),
        (0.32, sine(n(45), 0.9, 0.3, 0.45, a=0.01)),
        (0.32, glass(n(69), 1.0, 0.35, 0.7)), (0.34, glass(n(76), 1.0, 0.35, 0.6)), (0.36, glass(n(81), 1.1, 0.4, 0.6)))
save("sfx_launch.wav", finish(space(s, 0.38, 1.6, 0.28), -9, fade=0.15))

# Loading done: two quick soft pings, a fourth apart.
out("sfx_loaded.wav", mix(0.6, (0, glass(n(84), 0.4, 0.1, 0.7)), (0.08, glass(n(89), 0.5, 0.14, 0.8))), -13, 0.3, 1.1)

# Notification: one airy dyad, gentle.
out("sfx_notify.wav", mix(0.9, (0, glass(n(79), 0.8, 0.26, 0.6)), (0, glass(n(86), 0.8, 0.26, 0.45)),
                          (0, air(0.2, 3000, 9000, 0.04, 0.05, 0.1))), -13, 0.34, 1.3)

# Warning / error: two low-mid tones a semitone apart (attention, not alarm), softly rounded.
out("sfx_warn.wav", mix(0.8, (0, sine(n(58), 0.35, 0.1, 0.8, a=0.006) + sine(n(70), 0.35, 0.06, 0.25, a=0.006)),
                        (0.14, sine(n(57), 0.5, 0.14, 0.85, a=0.006) + sine(n(69), 0.5, 0.08, 0.25, a=0.006))), -11, 0.24, 0.9)
print("ok")
