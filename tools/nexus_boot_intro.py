"""Nexus2 boot intro: renders res/raw/boot_intro.mp4 (video + original synthesized sound).

Everything is drawn here from scratch — no footage, no samples. The logo is the app's own
mark, redrawn from res/drawable/nexus_logo.xml (same hexagon and N paths, same gradients),
so the intro never drifts from the icon.

Sequence (~6.5 s, 30 fps, 720x1600): black → a blue line on the horizon → particles and
translucent hexagons drifting toward the viewer, a light growing in the centre → the logo
forms from converging particles → a wave of light crosses it → "NEXUS2" (metal, the 2 in the
brand gradient) → settle → fade to black.

Usage: python3 tools/nexus_boot_intro.py <work dir> <output mp4>
"""
import math, os, subprocess, sys, wave
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

# Phone-shaped (9:20), so the intro fills an upright screen instead of a square in the middle.
W, H = 720, 1600
DY = (H - 720) // 2  # the scene was composed on 720x720; everything sits this much lower
FPS = 30
DUR = 6.5
N_FRAMES = int(DUR * FPS)
SR = 44100
ROOT = os.path.dirname(os.path.abspath(__file__))
FONT = os.path.join(ROOT, "..", "platforms/android/app/src/main/res/font/inter_bold.otf")
rng = np.random.default_rng(2)

VIOLET = np.array([0x82, 0x57, 0xFF]) / 255
BLUE = np.array([0x35, 0xA8, 0xFF]) / 255
CYAN = np.array([0x8F, 0xD3, 0xFF]) / 255
LILAC = np.array([0xB3, 0x9C, 0xFF]) / 255

def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)

# ---------------------------------------------------------------------------------------------
# The logo, from nexus_logo.xml (viewport 108). Rendered once at 2x and kept as RGB + alpha.
LOGO_SCALE = 4.6                # 108 viewport units -> ~500 px box; hexagon ~230 px wide
LOGO_CX, LOGO_CY = 360, 300 + DY

def grad_img(size, p0, p1, c0, c1):
    w, h = size
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    d = np.array(p1, np.float32) - np.array(p0, np.float32)
    t = ((xx - p0[0]) * d[0] + (yy - p0[1]) * d[1]) / (d @ d)
    t = np.clip(t, 0, 1)[..., None]
    return c0 * (1 - t) + c1 * t

def render_logo():
    ss = 2
    s = LOGO_SCALE * ss
    size = int(108 * s)
    def pt(x, y): return (x * s, y * s)
    hexpts = [pt(54, 25), pt(79, 39.5), pt(79, 68.5), pt(54, 83), pt(29, 68.5), pt(29, 39.5)]
    m1 = Image.new("L", (size, size), 0)
    d1 = ImageDraw.Draw(m1)
    d1.line(hexpts + [hexpts[0], hexpts[1]], fill=255, width=int(4.5 * s), joint="curve")
    m2 = Image.new("L", (size, size), 0)
    d2 = ImageDraw.Draw(m2)
    npts = [pt(43, 66), pt(43, 42), pt(65, 66), pt(65, 42)]
    d2.line(npts, fill=255, width=int(6 * s), joint="curve")
    r = 3 * s
    for p in (npts[0], npts[-1]):
        d2.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=255)
    a1 = np.asarray(m1, np.float32)[..., None] / 255
    a2 = np.asarray(m2, np.float32)[..., None] / 255
    g1 = grad_img((size, size), pt(29, 25), pt(79, 83), VIOLET, BLUE)
    g2 = grad_img((size, size), pt(43, 42), pt(65, 66), LILAC, CYAN)
    rgb = g1 * a1 * (1 - a2) + g2 * a2
    alpha = np.clip(a1 + a2, 0, 1)
    img = Image.fromarray((np.concatenate([rgb, alpha], -1) * 255).astype(np.uint8), "RGBA")
    img = img.resize((size // ss, size // ss), Image.LANCZOS)
    arr = np.asarray(img, np.float32) / 255
    return arr[..., :3], arr[..., 3:]

LOGO_RGB, LOGO_A = render_logo()
LS = LOGO_RGB.shape[0]
LX0, LY0 = LOGO_CX - LS // 2, LOGO_CY - LS // 2

# Points on the logo strokes, where the converging particles land.
ys, xs = np.nonzero(LOGO_A[..., 0] > 0.6)
pick = rng.choice(len(xs), 420, replace=False)
TARGETS = np.stack([xs[pick] + LX0, ys[pick] + LY0], 1).astype(np.float32)
TARGET_COL = LOGO_RGB[ys[pick], xs[pick]]

# ---------------------------------------------------------------------------------------------
# The wordmark: NEXUS in light metal, the 2 in the brand gradient.
def render_word():
    font = ImageFont.truetype(FONT, 58)
    spacing = 14
    letters = list("NEXUS2")
    widths = [font.getbbox(c)[2] - font.getbbox(c)[0] for c in letters]
    total = sum(widths) + spacing * (len(letters) - 1)
    hgt = 80
    mask_metal = Image.new("L", (total + 20, hgt), 0)
    mask_two = Image.new("L", (total + 20, hgt), 0)
    x = 10
    for c, w in zip(letters, widths):
        target = mask_two if c == "2" else mask_metal
        ImageDraw.Draw(target).text((x - font.getbbox(c)[0], 6), c, font=font, fill=255)
        x += w + spacing
    mm = np.asarray(mask_metal, np.float32)[..., None] / 255
    m2 = np.asarray(mask_two, np.float32)[..., None] / 255
    hh, ww = mm.shape[:2]
    yy = np.linspace(0, 1, hh)[:, None, None]
    # Brushed metal: light at the top, a dimmer band under the middle, cool tint.
    metal = (0.93 - 0.30 * np.exp(-((yy - 0.62) / 0.16) ** 2) + 0.05 * (yy < 0.35)) * np.array([0.94, 0.96, 1.0])
    metal = np.broadcast_to(metal, (hh, ww, 3))
    two = grad_img((ww, hh), (ww - 60, 10), (ww, hh - 10), VIOLET, BLUE)
    rgb = metal * mm + two * m2
    return rgb, np.clip(mm + m2, 0, 1)

WORD_RGB, WORD_A = render_word()
WH, WW = WORD_RGB.shape[:2]
WX0, WY0 = 360 - WW // 2, 478 + DY

# ---------------------------------------------------------------------------------------------
# Particles drifting toward the viewer (3D, perspective).
NP = 420
P = np.stack([rng.uniform(-1.6, 1.6, NP), rng.uniform(-3.0, 2.6, NP), rng.uniform(0.6, 4.0, NP)], 1)
P_SPEED = rng.uniform(0.25, 0.55, NP)
P_COL = np.where(rng.random(NP)[:, None] < 0.5, BLUE, np.where(rng.random(NP)[:, None] < 0.5, VIOLET, CYAN))
# Converging particles: start scattered, end on the logo.
C_START = np.stack([rng.uniform(0, W, len(TARGETS)), rng.uniform(80, H - 80, len(TARGETS))], 1).astype(np.float32)
C_DELAY = rng.uniform(0, 0.45, len(TARGETS))

_sprites = {}
def sprite(r):
    r = max(1, int(round(r)))
    if r not in _sprites:
        k = np.arange(-2 * r, 2 * r + 1)
        g = np.exp(-(k[:, None] ** 2 + k[None, :] ** 2) / (0.5 * r * r))
        _sprites[r] = g.astype(np.float32)
    return _sprites[r]

def splat(canvas, x, y, r, col, a):
    s = sprite(r)
    k = s.shape[0] // 2
    xi, yi = int(x), int(y)
    x0, y0, x1, y1 = xi - k, yi - k, xi + k + 1, yi + k + 1
    if x1 <= 0 or y1 <= 0 or x0 >= W or y0 >= H:
        return
    sx0, sy0 = max(0, -x0), max(0, -y0)
    sx1, sy1 = s.shape[1] - max(0, x1 - W), s.shape[0] - max(0, y1 - H)
    canvas[max(0, y0):min(H, y1), max(0, x0):min(W, x1)] += s[sy0:sy1, sx0:sx1, None] * col * a

YY, XX = np.mgrid[0:H, 0:W].astype(np.float32)

def hexagon(cx, cy, r, rot, tilt):
    pts = []
    for i in range(6):
        ang = rot + math.pi / 6 + i * math.pi / 3
        pts.append((cx + r * math.cos(ang), cy + r * math.sin(ang) * tilt))
    return pts

def frame(i):
    t = i / FPS
    c = np.zeros((H, W, 3), np.float32)

    # Central light, growing from ~1 s, strongest as the logo forms, easing off after.
    glow_amt = smooth(0.9, 3.0, t) * (1 - 0.45 * smooth(4.2, 5.6, t))
    if glow_amt > 0:
        d2 = ((XX - LOGO_CX) / 260) ** 2 + ((YY - (LOGO_CY + 40)) / 230) ** 2
        c += np.exp(-d2)[..., None] * (BLUE * 0.30 + VIOLET * 0.16) * glow_amt

    # Horizon line: appears first, widens, then sinks into the floor glow.
    line_a = smooth(0.15, 1.0, t) * (1 - 0.75 * smooth(3.4, 4.6, t))
    if line_a > 0:
        half = 40 + 330 * smooth(0.2, 1.6, t)
        hy = 452 + DY
        vx = np.clip(1 - (np.abs(XX - 360) / half) ** 2, 0, 1)
        core = np.exp(-((YY - hy) / 1.6) ** 2) * vx ** 1.5
        halo = np.exp(-((YY - hy) / 18) ** 2) * vx ** 2
        floor = np.exp(-((YY - hy - 30) / 60) ** 2) * (vx ** 3) * (YY > hy)
        c += core[..., None] * np.array([0.75, 0.9, 1.0]) * line_a
        c += halo[..., None] * BLUE * 0.55 * line_a
        c += floor[..., None] * BLUE * 0.22 * line_a
        # Bright spot in the middle of the line, like a lens flare's core.
        spot = np.exp(-(((XX - 360) / 70) ** 2 + ((YY - hy) / 6) ** 2))
        c += spot[..., None] * np.array([0.7, 0.85, 1.0]) * 0.8 * line_a

    # Translucent hexagons in perspective, slowly turning.
    hex_a = smooth(1.0, 2.2, t) * (1 - smooth(4.4, 5.8, t))
    if hex_a > 0:
        layer = Image.new("RGB", (W, H), 0)
        d = ImageDraw.Draw(layer)
        for k, (r, sp, tilt, col, wdt) in enumerate((
            (330, 0.05, 0.34, VIOLET, 2), (250, -0.07, 0.30, BLUE, 2), (420, 0.03, 0.38, CYAN, 1), (180, 0.09, 0.28, VIOLET, 1))):
            cy = 452 + DY - 6 * k
            rr = r * (0.85 + 0.15 * smooth(1.0, 4.0, t))
            pts = hexagon(360, cy, rr, t * sp + k, tilt)
            d.line(pts + [pts[0]], fill=tuple(int(v * 255) for v in col), width=wdt)
        c += np.asarray(layer, np.float32) / 255 * 0.22 * hex_a

    # Drifting particles.
    pa = smooth(0.9, 2.0, t) * (1 - smooth(4.8, 6.0, t))
    if pa > 0:
        z = P[:, 2] - P_SPEED * max(0, t - 0.9)
        z = np.where(z < 0.35, z + 3.6, z)
        f = 330
        px = 360 + P[:, 0] / z * f
        py = 420 + DY + P[:, 1] / z * f
        for j in range(NP):
            r = 1.4 + 2.2 / z[j]
            a = pa * min(1.0, 1.6 / z[j]) * 0.55
            splat(c, px[j], py[j], r, P_COL[j], a)

    # Converging particles forming the logo (2.2 – 3.6 s).
    if 2.1 < t < 3.9:
        for j in range(len(TARGETS)):
            u = smooth(2.2 + C_DELAY[j], 3.3 + C_DELAY[j] * 0.4, t)
            if u <= 0:
                continue
            x = C_START[j, 0] + (TARGETS[j, 0] - C_START[j, 0]) * u
            y = C_START[j, 1] + (TARGETS[j, 1] - C_START[j, 1]) * u
            a = math.sin(math.pi * min(1, u)) * 0.9 + (0.4 if u >= 1 else 0)
            a *= 1 - smooth(3.3, 3.9, t)
            splat(c, x, y, 1.6, TARGET_COL[j] * 1.2 + 0.15, a)

    # The logo: revealed from the bottom up as the particles land, then the light wave.
    la = smooth(2.7, 3.6, t)
    if la > 0:
        reveal = smooth(2.7, 3.5, t)
        cut = LY0 + LS * (1 - reveal)
        rows = np.arange(LS)[:, None, None] + LY0
        edge = np.clip((rows - cut) / 40 + 0.5, 0, 1)
        a = LOGO_A * edge * la
        rgb = LOGO_RGB * (0.7 + 0.3 * smooth(3.2, 4.0, t))
        # Light wave: a diagonal band crossing the mark (3.7 – 4.4 s).
        wv = smooth(3.7, 4.4, t)
        if 0 < wv < 1:
            yy, xx = np.mgrid[0:LS, 0:LS].astype(np.float32)
            pos = -0.3 + 1.6 * wv
            band = np.exp(-(((xx + yy) / (2 * LS) - pos) / 0.06) ** 2)[..., None]
            rgb = rgb + band * 0.9
        reg = c[LY0:LY0 + LS, LX0:LX0 + LS]
        c[LY0:LY0 + LS, LX0:LX0 + LS] = reg * (1 - a) + rgb * a
        # Bloom around the strokes.
        bl = Image.fromarray((np.clip(LOGO_RGB * LOGO_A, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(14))
        bloom = np.asarray(bl, np.float32) / 255
        c[LY0:LY0 + LS, LX0:LX0 + LS] += bloom * 0.40 * la * (1 + 0.6 * math.sin(math.pi * wv))
        # Faint reflection under the mark, on the floor.
        refl_a = 0.10 * la * (1 - smooth(5.2, 6.2, t))
        hgt = LS // 2
        fy0 = LY0 + LS - 40
        if refl_a > 0 and fy0 + hgt < H:
            flip = (LOGO_RGB * LOGO_A)[::-1][:hgt]
            fade = np.linspace(1, 0, hgt)[:, None, None] ** 2
            c[fy0:fy0 + hgt, LX0:LX0 + LS] += flip * fade * refl_a

    # NEXUS2 under the symbol (4.0 – 4.9 s), rising a little as it appears.
    wa = smooth(4.0, 4.9, t)
    if wa > 0:
        dy = int(10 * (1 - wa))
        y0 = WY0 + dy
        rgb = WORD_RGB.copy()
        # A slow glint sliding across the metal.
        g = smooth(4.5, 5.6, t)
        if 0 < g < 1:
            xx = np.arange(WW)[None, :, None] / WW
            rgb = rgb + np.exp(-((xx - (-0.2 + 1.4 * g)) / 0.05) ** 2) * 0.35
        reg = c[y0:y0 + WH, WX0:WX0 + WW]
        a = WORD_A * wa
        c[y0:y0 + WH, WX0:WX0 + WW] = reg * (1 - a) + rgb * a

    # Fade out to black, then the app.
    c *= 1 - smooth(5.7, 6.45, t)
    # A whisper of dither so the dark gradients do not band after encoding.
    c += rng.normal(0, 0.006, (H, W, 1)).astype(np.float32)
    return (np.clip(c, 0, 1) * 255).astype(np.uint8)

# ---------------------------------------------------------------------------------------------
# Sound: a low swell, air, energy as the logo forms, a soft chime at the reveal.
def tt(d): return np.arange(int(SR * d)) / SR

def env(n, a, d):
    x = np.arange(n) / SR
    e = np.exp(-x / d)
    if a > 0:
        e *= np.clip(x / a, 0, 1) ** 1.5
    return e

def glass(f, dur, dec, amp=1.0, a=0.003, index=1.0):
    x = tt(dur)
    mod = index * np.exp(-x / (dec * 0.35)) * np.sin(2 * np.pi * f * 3.0 * x)
    return amp * np.sin(2 * np.pi * f * x + mod) * env(len(x), a, dec)

def band(sig, lo, hi):
    F = np.fft.rfft(sig)
    fr = np.fft.rfftfreq(len(sig), 1 / SR)
    F[(fr < lo) | (fr > hi)] = 0
    return np.fft.irfft(F, len(sig))

def note(m): return 440 * 2 ** ((m - 69) / 12)

def place(out, off, sig):
    i = int(SR * off)
    j = min(len(out), i + len(sig))
    out[i:j] += sig[: j - i]

def audio():
    n = int(SR * DUR)
    x = np.arange(n) / SR
    out = np.zeros(n)
    # Sub: two low sines swelling from silence, falling away at the end.
    sub_env = smooth(0.0, 2.2, x) * (1 - smooth(4.6, 6.4, x))
    out += (0.55 * np.sin(2 * np.pi * note(33) * x) + 0.30 * np.sin(2 * np.pi * note(40) * x)) * sub_env
    # Air: filtered noise whose band climbs while the space forms.
    noise = rng.standard_normal(n)
    low = band(noise, 300, 1800)
    high = band(noise, 2500, 9000)
    low /= np.abs(low).max(); high /= np.abs(high).max()
    rise = smooth(0.8, 3.0, x)
    out += (low * (1 - rise) + high * rise) * 0.09 * smooth(0.6, 1.8, x) * (1 - smooth(3.6, 4.6, x))
    # Energy: soft glass flickers climbing as the particles converge.
    for k in range(9):
        place(out, 2.2 + k * 0.13, glass(note(64 + k * 2), 0.6, 0.12, 0.10 + 0.02 * k, index=0.6))
    # Reveal: a low hit and an open chord, long and gentle.
    place(out, 3.62, np.sin(2 * np.pi * note(33) * tt(1.2)) * env(int(SR * 1.2), 0.01, 0.35) * 0.6)
    for m, a in ((69, 0.45), (76, 0.38), (81, 0.34), (88, 0.22)):
        place(out, 3.65 + (m - 69) * 0.004, glass(note(m), 2.6, 0.9, a, index=0.8))
    # Wordmark: one quiet high note.
    place(out, 4.25, glass(note(93), 1.6, 0.5, 0.12, index=0.5))
    # Room: stereo convolution with decaying noise.
    irs = []
    L = int(SR * 2.2)
    xi = np.arange(L) / SR
    for seed in (3, 5):
        r = np.random.default_rng(seed).standard_normal(L)
        r = band(r, 180, 8000) * np.exp(-xi / 0.45)
        irs.append(r / np.sqrt((r ** 2).sum()))
    def conv(a, b):
        m = len(a) + len(b) - 1
        sz = 1 << (m - 1).bit_length()
        return np.fft.irfft(np.fft.rfft(a, sz) * np.fft.rfft(b, sz), sz)[:len(a)]
    st = np.stack([out + 0.35 * conv(out, irs[0]), out + 0.35 * conv(out, irs[1])])
    st *= (1 - smooth(5.9, 6.5, x))
    st /= np.abs(st).max() + 1e-9
    st *= 10 ** (-3 / 20)
    return st

def main():
    work, dst = sys.argv[1], sys.argv[2]
    os.makedirs(work, exist_ok=True)
    for i in range(N_FRAMES):
        Image.fromarray(frame(i)).save(os.path.join(work, f"f{i:04d}.png"), compress_level=1)
    st = audio()
    with wave.open(os.path.join(work, "a.wav"), "wb") as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((st.T * 32767).astype("<i2").tobytes())
    subprocess.run([
        "ffmpeg", "-v", "error", "-y", "-framerate", str(FPS), "-i", os.path.join(work, "f%04d.png"),
        "-i", os.path.join(work, "a.wav"), "-c:v", "libx264", "-preset", "slow", "-crf", "23",
        "-tune", "grain", "-pix_fmt", "yuv420p", "-profile:v", "high", "-level", "4.0",
        "-c:a", "aac", "-b:a", "96k", "-movflags", "+faststart", "-shortest", dst,
    ], check=True)
    print("ok", os.path.getsize(dst))

if __name__ == "__main__":
    main()
