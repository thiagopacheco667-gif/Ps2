"""Nexus2 UI sounds: original synthesis (no samples). Crystalline bells, air, long soft reverb."""
import numpy as np, wave, sys, os
SR = 44100
rng = np.random.default_rng(7)

def t(d): return np.arange(int(SR * d)) / SR

def env(n, a, d):  # attack seconds, exponential decay time-constant seconds
    x = np.arange(n) / SR
    e = np.exp(-x / d)
    if a > 0:
        e *= np.clip(x / a, 0, 1)
    return e

def bell(f, dur, decay, amp=1.0, a=0.002, partials=((1, 1), (2.76, .35), (5.40, .12), (8.93, .04))):
    x = t(dur); out = np.zeros_like(x)
    for m, g in partials:
        out += g * np.sin(2 * np.pi * f * m * x) * env(len(x), a, decay / (1 + 0.6 * (m - 1)))
    return amp * out

def sine(f, dur, decay, amp=1.0, a=0.003):
    x = t(dur); return amp * np.sin(2 * np.pi * f * x) * env(len(x), a, decay)

def glide(f0, f1, dur, decay, amp=1.0, a=0.004):
    x = t(dur); f = f0 * (f1 / f0) ** (x / dur)
    ph = 2 * np.pi * np.cumsum(f) / SR
    return amp * np.sin(ph) * env(len(x), a, decay)

def air(dur, lo, hi, a, decay, amp=1.0):
    n = int(SR * dur); w = rng.standard_normal(n)
    F = np.fft.rfft(w); fr = np.fft.rfftfreq(n, 1 / SR)
    F[(fr < lo) | (fr > hi)] = 0
    y = np.fft.irfft(F, n); y /= (np.abs(y).max() + 1e-9)
    return amp * y * env(n, a, decay)

def mix(dur, *parts):
    out = np.zeros(int(SR * dur))
    for off, sig in parts:
        i = int(SR * off); j = min(len(out), i + len(sig)); out[i:j] += sig[: j - i]
    return out

def reverb(x, wet=0.3, size=1.0, tail=1.2):
    x = np.concatenate([x, np.zeros(int(SR * tail))])
    combs = [int(SR * s * size) for s in (0.0297, 0.0371, 0.0411, 0.0437)]
    g = 0.80
    y = np.zeros_like(x)
    for d in combs:
        c = np.copy(x)
        for i in range(d, len(c)):
            c[i] += g * c[i - d]
        y += c
    y /= len(combs)
    for d, ga in ((int(SR * 0.005), 0.7), (int(SR * 0.0017), 0.7)):
        z = np.zeros_like(y)
        for i in range(len(y)):
            z[i] = -ga * y[i] + (y[i - d] if i >= d else 0) + ga * (z[i - d] if i >= d else 0)
        y = z
    # soft high cut on the tail
    k = np.exp(-2 * np.pi * 6000 / SR); lp = np.zeros_like(y); acc = 0.0
    for i in range(len(y)):
        acc = (1 - k) * y[i] + k * acc; lp[i] = acc
    return (1 - wet) * x + wet * lp

def finish(x, peak_db, fade=0.02):
    # trim near-silent tail, fade out, normalize
    thr = np.abs(x).max() * 10 ** (-60 / 20)
    idx = np.nonzero(np.abs(x) > thr)[0]
    x = x[: idx[-1] + 1] if len(idx) else x
    n = int(SR * fade); x[-n:] *= np.linspace(1, 0, n)
    x = x / (np.abs(x).max() + 1e-9) * 10 ** (peak_db / 20)
    return x

def save(name, x):
    p = os.path.join(sys.argv[1], name)
    d = (np.clip(x, -1, 1) * 32767).astype('<i2')
    with wave.open(p, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(d.tobytes())

E5, G5, A5, B5, C6, D6, E6, G6, A6, B6 = 659.25, 783.99, 880.0, 987.77, 1046.5, 1174.66, 1318.5, 1567.98, 1760.0, 1975.5

# Cursor ticks: tiny glass taps, two pitches alternating
for nm, f in (("sfx_nav_a.wav", E6 * 2), ("sfx_nav_b.wav", G6 * 2)):
    s = mix(0.12, (0, bell(f, 0.12, 0.025, 1.0)), (0, air(0.03, 3000, 12000, 0.0005, 0.006, 0.25)))
    save(nm, finish(reverb(s, 0.22, 0.6, 0.35), -14))
# Confirm: crystal bell + soft low body
s = mix(0.6, (0, bell(E6, 0.6, 0.18)), (0.012, bell(B6, 0.5, 0.12, 0.45)), (0, sine(110, 0.15, 0.04, 0.6)))
save("sfx_click.wav", finish(reverb(s, 0.35, 1.0, 0.9), -7))
# Enter a screen: airy swell up into a two-note chime
s = mix(0.9, (0, air(0.35, 500, 6000, 0.12, 0.10, 0.35)), (0.06, bell(B5, 0.6, 0.20, 0.8)), (0.13, bell(E6, 0.6, 0.22)))
save("sfx_submenu.wav", finish(reverb(s, 0.4, 1.1, 1.1), -8))
# Back: the same chime, falling and softer
s = mix(0.8, (0, air(0.2, 400, 4000, 0.01, 0.06, 0.25)), (0.0, bell(E6, 0.5, 0.15, 0.7)), (0.08, bell(B5, 0.6, 0.20)))
save("sfx_back.wav", finish(reverb(s, 0.38, 1.0, 1.0), -10))
# Pause menu: deep shimmering chord
chord = [220.0, 329.63, 493.88, 659.25]
s = mix(1.6, *[(i * 0.03, sine(f, 1.5, 0.55, 0.5, a=0.06)) for i, f in enumerate(chord)],
        (0.05, air(0.9, 2000, 9000, 0.25, 0.30, 0.18)), (0.12, bell(B6, 0.8, 0.3, 0.25)))
save("sfx_menu.wav", finish(reverb(s, 0.45, 1.3, 1.4), -8))
# Toggles: short glass chirp up / down
s = mix(0.4, (0, bell(B5, 0.3, 0.08, 0.7)), (0.055, bell(E6, 0.35, 0.11)))
save("sfx_toggle_on.wav", finish(reverb(s, 0.3, 0.8, 0.6), -10))
s = mix(0.4, (0, bell(E6, 0.3, 0.07, 0.7)), (0.055, bell(B5, 0.35, 0.09, 0.8)))
save("sfx_toggle_off.wav", finish(reverb(s, 0.3, 0.8, 0.6), -11))
# Reset: falling arpeggio
s = mix(0.9, *[(i * 0.06, bell(f, 0.5, 0.14, 0.8)) for i, f in enumerate((E6, B5, G5, E5))])
save("sfx_reset.wav", finish(reverb(s, 0.38, 1.0, 1.0), -9))
# Popups: glass shimmer up / down
s = mix(0.7, (0, glide(900, 1800, 0.25, 0.12, 0.5)), (0.04, air(0.3, 3000, 11000, 0.05, 0.08, 0.3)), (0.08, bell(A6, 0.4, 0.15, 0.6)))
save("sfx_popup_open.wav", finish(reverb(s, 0.4, 1.0, 0.9), -10))
s = mix(0.6, (0, glide(1700, 800, 0.22, 0.10, 0.5)), (0, air(0.2, 2000, 8000, 0.01, 0.06, 0.25)))
save("sfx_popup_close.wav", finish(reverb(s, 0.35, 0.9, 0.8), -12))
# Tab change: soft round "tok" with a little glass on top
s = mix(0.3, (0, sine(392, 0.12, 0.035, 0.8)), (0, bell(G6, 0.15, 0.035, 0.35)), (0, air(0.02, 1500, 8000, 0.0005, 0.004, 0.2)))
save("sfx_tab.wav", finish(reverb(s, 0.25, 0.7, 0.45), -11))
# Wake / sleep: long ambient chords, rising / falling
up = [(0.0, 329.63), (0.12, 493.88), (0.24, 659.25), (0.36, 987.77)]
s = mix(2.2, *[(o, sine(f, 1.6, 0.6, 0.5, a=0.05)) for o, f in up], (0.0, air(1.2, 800, 7000, 0.4, 0.4, 0.15)), (0.4, bell(E6, 0.9, 0.35, 0.3)))
save("sfx_wake.wav", finish(reverb(s, 0.5, 1.4, 1.6), -9))
down = [(0.0, 987.77), (0.14, 659.25), (0.28, 493.88), (0.42, 329.63)]
s = mix(2.2, *[(o, sine(f, 1.6, 0.6, 0.5, a=0.05)) for o, f in down], (0.0, air(1.0, 500, 5000, 0.2, 0.4, 0.12)))
save("sfx_sleep.wav", finish(reverb(s, 0.5, 1.4, 1.6), -10))
print("ok")
