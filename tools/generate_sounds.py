"""Synthesize the staves' spell sounds (our own; nothing sampled or copied).

Every sound is built from scratch with numpy: sine tones, pitch sweeps, filtered noise and crackles. Each spell
family gets a cast sound and an impact sound, like Noita's per-projectile sound groups (docs/DESIGN.md section 9);
Each sound has VARIANTS takes with different random seeds, so repeats don't
sound identical (Minecraft also picks a random take and we vary the pitch when playing).

Writes mono 44.1 kHz Ogg Vorbis files (mono, so Minecraft places them in 3D) to
staves/src/main/resources/assets/arcana_staves/sounds/spell/ and the matching sounds.json.

Needs numpy and soundfile (pip install soundfile). Run from the repo root:  python tools/generate_sounds.py
"""
import json
import zlib
import pathlib

import numpy as np
import soundfile as sf

RATE = 44100
VARIANTS = 3
ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "staves/src/main/resources/assets/arcana_staves"
OUT = ASSETS / "sounds/spell"


# ---- building blocks ----

def t_axis(seconds):
    return np.arange(int(RATE * seconds)) / RATE


def sweep(f0, f1, seconds, curve=1.0):
    """Sine whose pitch glides from f0 to f1 (curve > 1 drops fast first)."""
    t = t_axis(seconds)
    k = (t / seconds) ** curve
    freq = f0 + (f1 - f0) * k
    return np.sin(2 * np.pi * np.cumsum(freq) / RATE)


def tone(freq, seconds, phase=0.0):
    return np.sin(2 * np.pi * freq * t_axis(seconds) + phase)


def envelope(n, attack, release, shape=2.0):
    """Fast attack, then a curved fade to silence."""
    a = max(1, int(RATE * attack))
    env = np.ones(n)
    env[:a] = np.linspace(0, 1, a)
    r = min(n - a, int(RATE * release))
    env[n - r:] *= np.linspace(1, 0, r) ** shape
    return env


def decay(n, seconds):
    return np.exp(-np.arange(n) / (RATE * seconds))


def lowpass(x, cutoff):
    """One-pole low-pass; cutoff may be a number or an array (a sweep)."""
    cutoff = np.broadcast_to(np.asarray(cutoff, dtype=float), x.shape)
    a = 1.0 - np.exp(-2 * np.pi * cutoff / RATE)
    y = np.empty_like(x)
    acc = 0.0
    for i in range(len(x)):
        acc += a[i] * (x[i] - acc)
        y[i] = acc
    return y


def highpass(x, cutoff):
    return x - lowpass(x, cutoff)


def crackle(n, rng, rate_per_s, length_ms=(0.4, 2.0), level=1.0):
    """Sparse little clicks: electric or burning crackle."""
    out = np.zeros(n)
    count = rng.poisson(rate_per_s * n / RATE)
    for _ in range(count):
        start = rng.integers(0, n)
        ln = int(RATE * rng.uniform(*length_ms) / 1000)
        seg = rng.standard_normal(ln) * np.exp(-np.arange(ln) / max(1, ln / 4))
        end = min(n, start + ln)
        out[start:end] += seg[:end - start] * rng.uniform(0.3, 1.0) * level
    return out


def fit(*parts):
    n = max(len(p) for p in parts)
    return [np.pad(p, (0, n - len(p))) for p in parts]


def finish(x, peak=0.85):
    x = x - np.mean(x)
    fade = min(len(x), int(RATE * 0.004))
    x[-fade:] *= np.linspace(1, 0, fade)
    m = np.max(np.abs(x))
    return x if m == 0 else x * (peak / m)


# ---- the sounds ----

def bandpass(x, low, high):
    return highpass(lowpass(x, high), low)


def crackle_natural(n, rng, density, bright=True):
    """Irregular clicks with a few loud ones among many faint ones, like real crackling (sparks or embers)."""
    out = np.zeros(n)
    count = rng.poisson(density * n / RATE)
    for _ in range(count):
        start = rng.integers(0, n)
        ln = int(RATE * rng.uniform(0.15, 0.9 if bright else 2.5) / 1000) + 2
        seg = rng.standard_normal(ln) * np.exp(-np.arange(ln) / max(1.0, ln / 3))
        level = rng.pareto(2.2) * 0.25          # mostly faint, now and then a loud pop
        end = min(n, start + ln)
        out[start:end] += seg[:end - start] * min(level, 1.5)
    return out


def spark_cast(rng):
    """A light electric crackle: a short flurry of sharp, dry clicks over a faint hiss. No tones."""
    d = 0.24
    n = int(RATE * d)
    env = envelope(n, 0.003, 0.16, 1.8)
    crk = bandpass(crackle_natural(n, rng, 900), 1800, 9000)
    hiss = bandpass(rng.standard_normal(n), 3500, 9000) * 0.06
    return finish((crk + hiss) * env, 0.7)


def spark_impact(rng):
    """The bolt discharging: a denser, brief crackle that dies away quickly."""
    d = 0.3
    n = int(RATE * d)
    crk = bandpass(crackle_natural(n, rng, 1400), 1500, 9000) * decay(n, 0.07)
    snap = bandpass(rng.standard_normal(n), 2000, 8000) * decay(n, 0.006) * 0.6
    return finish(crk + snap, 0.75)


def fire_cast(rng):
    """A soft burning whoosh (air catching fire) with a few embers popping. No tones."""
    d = 0.42
    n = int(RATE * d)
    shape = np.sin(np.linspace(0, np.pi, n)) ** 1.3 * np.linspace(1.0, 0.7, n)
    roar = lowpass(rng.standard_normal(n), np.linspace(500, 1400, n)) * shape
    rumble = lowpass(rng.standard_normal(n), 180) * shape * 1.8
    pops = bandpass(crackle_natural(n, rng, 90, bright=False), 600, 5000) * shape
    return finish(roar * 1.4 + rumble + pops * 0.9, 0.7)


def fire_impact(rng):
    """Flames flaring on a surface: a short muffled flare, then crackling embers that die down."""
    d = 0.6
    n = int(RATE * d)
    flare = lowpass(rng.standard_normal(n), np.linspace(1600, 300, n)) * decay(n, 0.08)
    body = lowpass(rng.standard_normal(n), 220) * decay(n, 0.12) * 1.5
    embers = bandpass(crackle_natural(n, rng, 160, bright=False), 700, 6000) * decay(n, 0.25)
    return finish(flare * 1.3 + body + embers * 1.1, 0.75)


def arcane_cast(rng):
    """A deep, soft pulse of energy: a low whump with a short airy push behind it. No tones."""
    d = 0.5
    n = int(RATE * d)
    swell = np.minimum(1.0, np.arange(n) / (RATE * 0.025)) * decay(n, 0.13)
    whump = lowpass(lowpass(rng.standard_normal(n), 140), 140) * swell * 4.0
    body = lowpass(rng.standard_normal(n), np.linspace(900, 250, n)) * swell * 0.8
    air = bandpass(rng.standard_normal(n), 1500, 6000) * envelope(n, 0.01, 0.4, 2.0) * decay(n, 0.12) * 0.12
    return finish(whump + body + air, 0.8)


def arcane_impact(rng):
    """A muffled thud, then the leftover energy fizzling away."""
    d = 0.65
    n = int(RATE * d)
    thud = lowpass(lowpass(rng.standard_normal(n), 120), 120) * decay(n, 0.07) * 4.0
    knock = lowpass(rng.standard_normal(n), 1200) * decay(n, 0.02) * 0.8
    fizzle = bandpass(rng.standard_normal(n) + crackle_natural(n, rng, 400) * 0.6, 2500, 9000)
    fizzle *= np.clip((np.arange(n) - RATE * 0.04) / (RATE * 0.03), 0, 1) * decay(n, 0.18) * 0.22
    return finish(thud + knock + fizzle, 0.8)


def air_cast(rng):
    """A short puff of air: a breath of noise that opens and closes. No tones."""
    d = 0.3
    n = int(RATE * d)
    puff = np.sin(np.linspace(0, np.pi, n)) ** 1.6 * np.linspace(1.0, 0.6, n)
    air = highpass(lowpass(rng.standard_normal(n), np.linspace(2600, 700, n)), 180)
    return finish(air * puff, 0.65)


def air_impact(rng):
    """The puff spreading out on a surface: a soft pat and a breath that thins away."""
    d = 0.35
    n = int(RATE * d)
    pat = lowpass(rng.standard_normal(n), 500) * decay(n, 0.025) * 2.0
    breath = bandpass(rng.standard_normal(n), 700, 4000) * decay(n, 0.09) * 0.5
    return finish(pat + breath, 0.65)


def thunder_cast(rng):
    """A sharp electric snap with a short low rumble under it. No tones."""
    d = 0.55
    n = int(RATE * d)
    snap = crackle_natural(n, rng, 260) * decay(n, 0.05) * 1.6
    rumble = lowpass(rng.standard_normal(n), np.linspace(420, 90, n)) * decay(n, 0.16) * 3.0
    return finish(snap + rumble * envelope(n, 0.004, 0.25), 0.8)


def thunder_impact(rng):
    """A clap close by, then the rumble rolling off in two or three waves."""
    d = 0.9
    n = int(RATE * d)
    clap = highpass(rng.standard_normal(n), 900) * decay(n, 0.03) * 1.2
    waves = 0.6 + 0.4 * np.sin(2 * np.pi * rng.uniform(4.0, 6.0) * t_axis(d) + rng.uniform(0, 6.28))[:n]
    roll = lowpass(rng.standard_normal(n), np.linspace(300, 60, n)) * decay(n, 0.3) * waves * 4.0
    return finish(clap + roll * envelope(n, 0.003, 0.4), 0.85)


def void_cast(rng):
    """Air drawn in: a dark breath that swells and stops short, over a sinking hum."""
    d = 0.8
    n = int(RATE * d)
    swell = np.linspace(0, 1, n) ** 2 * envelope(n, 0.01, 0.08)
    breath = lowpass(rng.standard_normal(n), np.linspace(250, 1100, n)) * swell * 2.0
    hum = sweep(95 * rng.uniform(0.95, 1.05), 38, d) * envelope(n, 0.05, 0.3) * 0.6
    return finish(breath + hum, 0.8)


def void_impact(rng):
    """The hole closing: a deep soft drop and a little dust."""
    d = 0.6
    n = int(RATE * d)
    drop = sweep(120, 30, d, 0.5) * decay(n, 0.14)
    dust = bandpass(rng.standard_normal(n), 300, 1800) * decay(n, 0.1) * 0.35
    return finish(drop + dust, 0.8)


def frost_cast(rng):
    """A cold breath with a few glassy ticks in it."""
    d = 0.45
    n = int(RATE * d)
    breath = highpass(lowpass(rng.standard_normal(n), 5200), 1500) * np.sin(np.linspace(0, np.pi, n)) ** 1.4 * 0.5
    return finish(breath + glass(n, rng, 5, 0.3), 0.6)


def frost_impact(rng):
    """Thin ice breaking: a brittle handful of glassy ticks."""
    n = int(RATE * 0.5)
    crack = highpass(rng.standard_normal(n), 2500) * decay(n, 0.02) * 0.6
    return finish(crack + glass(n, rng, 14, 0.22), 0.65)


def glass(n, rng, count, spread):
    """Small high pings at random moments in the first {spread} seconds."""
    out = np.zeros(n)
    for _ in range(count):
        at = int(RATE * rng.uniform(0, spread))
        m = min(n - at, int(RATE * 0.09))
        f = rng.uniform(2600, 6200)
        out[at:at + m] += np.sin(2 * np.pi * f * np.arange(m) / RATE) * decay(m, 0.016) * rng.uniform(0.2, 0.7)
    return out


def mend_cast(rng):
    """Two soft, warm bell notes rising."""
    return finish(bells(rng, (523.0, 784.0), 0.07, 0.55), 0.5)


def mend_impact(rng):
    """Three of them, slower to fade: something is whole again."""
    return finish(bells(rng, (523.0, 659.0, 988.0), 0.06, 0.8), 0.55)


def bells(rng, notes, step, d):
    n = int(RATE * d)
    out = np.zeros(n)
    tune = rng.uniform(0.985, 1.015)
    for i, f in enumerate(notes):
        at = int(RATE * step * i)
        m = n - at
        t = np.arange(m) / RATE
        note = np.sin(2 * np.pi * f * tune * t) + 0.25 * np.sin(2 * np.pi * f * tune * 2.76 * t) * decay(m, 0.05)
        out[at:] += note * envelope(m, 0.006, d * 0.6) * decay(m, 0.18)
    return out


def staff_swing(rng):
    """A soft, airy swish: band-limited noise that rises and falls, for the staff's swing (played quietly)."""
    d = 0.28
    n = int(RATE * d)
    noise = rng.standard_normal(n)
    sweep_hz = 500 + 1700 * np.sin(np.linspace(0, np.pi, n)) ** 2 * rng.uniform(0.85, 1.15)
    air = highpass(lowpass(noise, sweep_hz), 250)
    return finish(air * np.sin(np.linspace(0, np.pi, n)) ** 2.2, 0.6)


SOUNDS = {
    "spark_cast": spark_cast,
    "spark_impact": spark_impact,
    "fire_cast": fire_cast,
    "fire_impact": fire_impact,
    "arcane_cast": arcane_cast,
    "arcane_impact": arcane_impact,
    "air_cast": air_cast,
    "air_impact": air_impact,
    "thunder_cast": thunder_cast,
    "thunder_impact": thunder_impact,
    "void_cast": void_cast,
    "void_impact": void_impact,
    "frost_cast": frost_cast,
    "frost_impact": frost_impact,
    "mend_cast": mend_cast,
    "mend_impact": mend_impact,
    "staff_swing": staff_swing,
}


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    events = {}
    for name, make in SOUNDS.items():
        files = []
        for v in range(VARIANTS):
            rng = np.random.default_rng(zlib.crc32(name.encode()) * 10 + v)
            audio = make(rng).astype(np.float32)
            path = OUT / f"{name}_{v}.ogg"
            sf.write(path, audio, RATE, format="OGG", subtype="VORBIS")
            files.append(f"arcana_staves:spell/{name}_{v}")
        events[f"spell.{name}"] = {"subtitle": f"subtitles.arcana_staves.spell.{name}", "sounds": files}
        print(f"{name}: {VARIANTS} takes")
    (ASSETS / "sounds.json").write_text(json.dumps(events, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
