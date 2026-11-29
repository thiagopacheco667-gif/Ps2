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

def click(amp=1.0, lo=2500, hi=9000):  # 3 ms tactile transient
    return air(0.004, lo, hi, 0.0002, 0.0012, amp)

def pop(f0, f1, dur, amp=1.0):  # bubble: fast pitch drop + round body
    return glide(f0, f1, dur, dur / 3, amp, a=0.001)

# Cursor: tiny soft bubble pops, two pitches (tactile, short, no long tail)
for nm, (a, b) in (("sfx_nav_a.wav", (1400, 900)), ("sfx_nav_b.wav", (1600, 1000))):
    s = mix(0.08, (0, click(0.35)), (0, pop(a, b, 0.05, 1.0)))
    save(nm, finish(reverb(s, 0.12, 0.5, 0.15), -15))
# Tab: woody mallet "tok" (wood block: two inharmonic modes)
s = mix(0.2, (0, click(0.5, 1500, 6000)), (0, bell(520, 0.16, 0.03, 1.0, partials=((1, 1), (2.32, .5), (4.25, .2)))), (0, sine(140, 0.08, 0.02, 0.5)))
save("sfx_tab.wav", finish(reverb(s, 0.15, 0.6, 0.25), -11))
# Confirm: firm press + bright glass bell (satisfying "clack-ting")
s = mix(0.5, (0, click(0.9, 2000, 10000)), (0, sine(160, 0.1, 0.025, 1.0)), (0.008, bell(E6, 0.45, 0.10, 0.8)), (0.02, bell(B6, 0.35, 0.07, 0.35)))
save("sfx_click.wav", finish(reverb(s, 0.25, 0.9, 0.6), -7))
# Enter screen: quick swoosh up + soft chime
s = mix(0.7, (0, air(0.18, 600, 5000, 0.12, 0.04, 0.4)), (0, glide(300, 900, 0.18, 0.1, 0.35)), (0.15, bell(E6, 0.5, 0.15, 0.7)))
save("sfx_submenu.wav", finish(reverb(s, 0.3, 1.0, 0.8), -9))
# Back: muffled reverse "thup" falling (feels like stepping back)
s = mix(0.4, (0, click(0.4, 800, 4000)), (0, glide(700, 220, 0.14, 0.06, 1.0)), (0, air(0.12, 300, 2000, 0.005, 0.04, 0.3)))
save("sfx_back.wav", finish(reverb(s, 0.2, 0.8, 0.4), -10))
# Pause menu: deep warm chord swell (matches the dark music)
chord = [87.31, 130.81, 207.65, 261.63, 311.13]
s = mix(1.6, *[(i * 0.025, sine(f, 1.5, 0.6, 0.5, a=0.08)) for i, f in enumerate(chord)], (0.1, bell(E5, 0.8, 0.3, 0.2)))
save("sfx_menu.wav", finish(reverb(s, 0.45, 1.3, 1.4), -8))
# Toggles: switch "clack" + up/down pop
s = mix(0.3, (0, click(0.7)), (0.005, pop(700, 1400, 0.07)), (0.04, bell(B5, 0.2, 0.05, 0.4)))
save("sfx_toggle_on.wav", finish(reverb(s, 0.18, 0.7, 0.3), -10))
s = mix(0.3, (0, click(0.6)), (0.005, pop(1100, 500, 0.07)))
save("sfx_toggle_off.wav", finish(reverb(s, 0.18, 0.7, 0.3), -11))
# Reset: three falling wood taps
s = mix(0.6, *[(i * 0.07, bell(f, 0.2, 0.04, 0.8, partials=((1, 1), (2.32, .4)))) for i, f in enumerate((660, 520, 390))])
save("sfx_reset.wav", finish(reverb(s, 0.25, 0.8, 0.5), -9))
# Popups: soft glass open (rising) / close (falling)
s = mix(0.6, (0, click(0.3)), (0, glide(500, 1000, 0.15, 0.08, 0.5)), (0.06, bell(A6 / 2, 0.4, 0.12, 0.6)))
save("sfx_popup_open.wav", finish(reverb(s, 0.3, 0.9, 0.6), -11))
s = mix(0.4, (0, click(0.3)), (0, glide(900, 400, 0.12, 0.06, 0.5)))
save("sfx_popup_close.wav", finish(reverb(s, 0.25, 0.8, 0.4), -12))
# Wake / sleep: slow warm chords
up = [(0.0, 130.81), (0.15, 207.65), (0.3, 261.63), (0.45, 311.13)]
s = mix(2.2, *[(o, sine(f, 1.6, 0.7, 0.5, a=0.06)) for o, f in up], (0.5, bell(E5, 0.9, 0.35, 0.25)))
save("sfx_wake.wav", finish(reverb(s, 0.5, 1.4, 1.6), -9))
down = list(reversed([(0.0, 311.13), (0.15, 261.63), (0.3, 207.65), (0.45, 130.81)]))
down = [(i * 0.15, f) for i, (_, f) in enumerate(reversed(down))]
s = mix(2.2, *[(o, sine(f, 1.6, 0.7, 0.5, a=0.06)) for o, f in down])
save("sfx_sleep.wav", finish(reverb(s, 0.5, 1.4, 1.6), -10))
print("ok")
