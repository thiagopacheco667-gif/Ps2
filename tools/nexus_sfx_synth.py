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

def n(m): return 440 * 2 ** ((m - 69) / 12)

def kalimba(f, amp=1.0, dec=0.35):  # metal tine: fundamental + bright 5.4x overtone that dies fast
    d = dec * 1.6
    return mix(d, (0, sine(f, d, dec, amp, a=0.001)), (0, sine(f * 5.4, d, dec / 9, amp * 0.35, a=0.0005)),
               (0, air(0.004, 3000, 10000, 0.0002, 0.0012, amp * 0.25)))

def marimba(f, amp=1.0, dec=0.18):  # wooden bar: fundamental + 4x overtone, round attack
    d = dec * 1.6
    return mix(d, (0, sine(f, d, dec, amp, a=0.002)), (0, sine(f * 3.98, d, dec / 4, amp * 0.3, a=0.001)),
               (0, sine(f * 9.9, d, dec / 12, amp * 0.08, a=0.0005)))

def out(name, s, peak, wet=0.14):
    save(name, finish(reverb(s, wet, 0.6, 0.35), peak))

# Cursor: tiny wooden ticks, two pitches
out("sfx_nav_a.wav", marimba(n(91), 1.0, 0.03), -16, 0.08)
out("sfx_nav_b.wav", marimba(n(94), 1.0, 0.03), -16, 0.08)
# Tab: one round kalimba pluck (A5)
out("sfx_tab.wav", kalimba(n(81), 1.0, 0.16), -10)
# Enter a screen: two quick notes up (E5 -> B5) + light air
out("sfx_submenu.wav", mix(0.5, (0, kalimba(n(76), 0.8, 0.14)), (0.06, kalimba(n(83), 1.0, 0.2)),
                           (0, air(0.12, 1500, 7000, 0.06, 0.03, 0.12))), -9)
# Back: two quick wooden notes down (B4 -> E4)
out("sfx_back.wav", mix(0.45, (0, marimba(n(71), 0.9, 0.12)), (0.06, marimba(n(64), 1.0, 0.16))), -9)
# Confirm: bright pluck chord (C6 + E6) on a soft thump
out("sfx_click.wav", mix(0.5, (0, sine(130, 0.1, 0.03, 0.7)), (0, kalimba(n(84), 1.0, 0.2)),
                         (0.025, kalimba(n(88), 0.7, 0.22))), -7, 0.2)
# Toggles: rising / falling pair of ticks
out("sfx_toggle_on.wav", mix(0.35, (0, marimba(n(79), 0.8, 0.06)), (0.045, kalimba(n(86), 1.0, 0.12))), -10)
out("sfx_toggle_off.wav", mix(0.35, (0, marimba(n(86), 0.8, 0.06)), (0.045, marimba(n(79), 1.0, 0.1))), -11)
# Reset: three wooden notes falling
out("sfx_reset.wav", mix(0.6, *[(i * 0.06, marimba(n(m), 0.9, 0.12)) for i, m in enumerate((84, 79, 76))]), -9)
# Popups: soft open (fifth up) / close (fifth down)
out("sfx_popup_open.wav", mix(0.5, (0, kalimba(n(76), 0.7, 0.15)), (0.05, kalimba(n(83), 0.9, 0.25)),
                              (0, air(0.15, 2000, 9000, 0.05, 0.04, 0.12))), -11, 0.25)
out("sfx_popup_close.wav", mix(0.4, (0, kalimba(n(83), 0.7, 0.1)), (0.05, kalimba(n(76), 0.8, 0.14))), -12)
# Pause menu: deep warm chord (matches the music)
chord = [87.31, 130.81, 207.65, 261.63, 311.13]
s = mix(1.6, *[(i * 0.025, sine(f, 1.5, 0.6, 0.5, a=0.08)) for i, f in enumerate(chord)], (0.1, kalimba(n(76), 0.25, 0.5)))
save("sfx_menu.wav", finish(reverb(s, 0.45, 1.3, 1.4), -8))
# Wake / sleep: kalimba arpeggios
s = mix(1.4, *[(i * 0.09, kalimba(n(m), 0.9, 0.35)) for i, m in enumerate((64, 71, 76, 83))])
save("sfx_wake.wav", finish(reverb(s, 0.35, 1.1, 1.0), -9))
s = mix(1.4, *[(i * 0.11, kalimba(n(m), 0.9, 0.35)) for i, m in enumerate((83, 76, 71, 64))])
save("sfx_sleep.wav", finish(reverb(s, 0.35, 1.1, 1.0), -10))
print("ok")
