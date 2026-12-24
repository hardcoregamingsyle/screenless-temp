"""Makes every sound in the game from nothing: no samples, no downloads. Run: python design/make_sounds.py

Moss's world is wood, marimba, kalimba and bells. The Feed's bosses are buzz, glitch and static.
Everything tuned sits in one scale (C major pentatonic), so any two sounds played together still fit,
and hits can climb in pitch without ever going sour.

Writes 32 kHz mono 16-bit WAV files into shared/res/raw/, used by both the phone app and the laptop app.
"""
import pathlib
import sys
import wave

import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

SR = 32000
OUT = pathlib.Path(__file__).resolve().parent.parent / "shared" / "res" / "raw"
rng = np.random.default_rng(7)

NOTE = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def hz(name):
    """'A4' -> 440.0"""
    return 440.0 * 2 ** ((NOTE[name[0]] + 12 * (int(name[1:]) + 1) - 69) / 12)


def t(sec):
    return np.arange(int(SR * sec)) / SR


def env(n, attack=0.002, decay=0.2, power=1.0):
    """Quick attack, then an exponential fall that reaches -60 dB after `decay` seconds."""
    x = np.arange(n) / SR
    a = np.clip(x / max(attack, 1e-4), 0, 1)
    return a * np.exp(-6.9 * (x / decay) ** power)


def sweep(f0, f1, sec, curve=1.0):
    """A sine that slides from f0 to f1."""
    x = np.linspace(0, 1, int(SR * sec)) ** curve
    return np.sin(2 * np.pi * np.cumsum(f0 * (f1 / f0) ** x) / SR)


def noise(sec):
    return rng.uniform(-1, 1, int(SR * sec))


def band(x, lo=None, hi=None, order=2):
    ny = SR / 2
    if lo and hi:
        s = butter(order, [lo / ny, min(hi / ny, 0.99)], "band", output="sos")
    elif lo:
        s = butter(order, lo / ny, "high", output="sos")
    else:
        s = butter(order, min(hi / ny, 0.99), "low", output="sos")
    return sosfilt(s, x)


def sweep_noise(sec, f0, f1, width=1.6, steps=24):
    """Noise whose colour slides from f0 to f1: wind, whooshes, tearing."""
    n = int(SR * sec)
    src, out = noise(sec), np.zeros(n)
    hop = n / steps
    pos = np.arange(n)
    for i in range(steps + 1):
        f = f0 * (f1 / f0) ** (i / steps)
        w = np.clip(1 - np.abs(pos - i * hop) / hop, 0, 1)
        if w.any():
            out += band(src, max(40, f / width), f * width) * w
    return out


def mix(*parts):
    """Each part is (start seconds, samples, gain)."""
    n = max(int(s * SR) + len(x) for s, x, _ in parts)
    out = np.zeros(n)
    for s, x, g in parts:
        i = int(s * SR)
        out[i:i + len(x)] += x * g
    return out


def room(x, size=0.5, wet=0.2, tone=5000):
    """A small, warm echo so nothing sounds pasted on."""
    n = int(SR * size)
    ir = band(noise(size) * np.exp(-6.9 * np.arange(n) / n), 200, tone)
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    tail = fftconvolve(x, ir)
    dry = np.pad(x, (0, len(tail) - len(x)))
    return dry * (1 - wet * 0.4) + tail * wet


def drive(x, amount):
    return np.tanh(x * amount) / np.tanh(amount)


# ---- instruments ----

def marimba(note, sec=0.5):
    f = hz(note) if isinstance(note, str) else note
    x = t(sec)
    return (np.sin(2 * np.pi * f * x) * env(len(x), 0.001, sec * 0.9)
            + 0.35 * np.sin(2 * np.pi * f * 3.93 * x) * env(len(x), 0.001, sec * 0.25)
            + 0.12 * np.sin(2 * np.pi * f * 9.2 * x) * env(len(x), 0.0005, 0.04)
            + 0.10 * band(noise(sec), 1500, 6000) * env(len(x), 0.0005, 0.02))


def kalimba(note, sec=0.8):
    f = hz(note) if isinstance(note, str) else note
    x = t(sec)
    return (np.sin(2 * np.pi * f * x + 0.25 * np.sin(2 * np.pi * 5.5 * x)) * env(len(x), 0.002, sec)
            + 0.22 * np.sin(2 * np.pi * f * 5.42 * x) * env(len(x), 0.001, 0.12)
            + 0.10 * np.sin(2 * np.pi * f * 2 * x) * env(len(x), 0.002, sec * 0.5))


def bell(note, sec=1.2):
    f = hz(note) if isinstance(note, str) else note
    x = t(sec)
    out = np.zeros(len(x))
    for ratio, g, d in ((1, 1, 1), (2.0, .55, .7), (2.76, .3, .45), (5.4, .16, .25), (8.93, .06, .12)):
        if f * ratio < SR * 0.45:
            out += g * np.sin(2 * np.pi * f * ratio * x) * env(len(x), 0.002, sec * d)
    return out


def pad(notes, sec, attack=0.25):
    """A soft choir-like chord."""
    x = t(sec)
    out = np.zeros(len(x))
    for n in notes:
        for det in (-0.004, 0.0, 0.0045):
            f = hz(n) * (1 + det)
            for h, g in ((1, 1), (2, .32), (3, .14), (4, .06)):
                out += g * np.sin(2 * np.pi * f * h * x + rng.uniform(0, 6.28))
    a = np.clip(x / attack, 0, 1) ** 1.5
    r = np.clip((sec - x) / (sec * 0.45), 0, 1) ** 1.3
    return out * a * r / (len(notes) * 3)


def thump(f0=150, f1=45, sec=0.28):
    return sweep(f0, f1, sec, 0.5) * env(int(SR * sec), 0.001, sec)


def glitch(f, sec, crush=6, rate=24):
    """The Feed's voice: a harsh stepped buzz."""
    x = t(sec)
    step = np.repeat(rng.choice([0.5, 0.75, 1, 1, 1.5, 2], int(sec * rate) + 1), int(SR / rate) + 1)[:len(x)]
    saw = 2 * ((np.cumsum(f * step) / SR) % 1) - 1
    return np.round(saw * crush) / crush


def sparkle(sec, n=14, lo=6, hi=8):
    """Scattered tiny bells."""
    parts = []
    for i in range(n):
        note = rng.choice(list("CDEGA")) + str(rng.integers(lo, hi))
        parts.append((sec * (i / n) * rng.uniform(0.8, 1.0), bell(note, 0.35), 0.25 * rng.uniform(0.5, 1)))
    return mix(*parts)


def run(notes, gap, inst, gain=1.0, start=0.0):
    return [(start + i * gap, inst(n), gain) for i, n in enumerate(notes)]


# ---- the sounds: name -> (samples, loudness 0..1) ----

def build():
    s = {}

    # touch
    s["tap"] = (mix((0, marimba("C6", 0.07), .7), (0, band(noise(.03), 1800, 7000) * env(int(SR * .03), .0005, .02), .5)), .30)
    s["tick"] = (kalimba("G6", 0.09), .28)
    s["pop"] = (sweep(320, 1150, .085, .6) * env(int(SR * .085), .002, .085), .42)
    s["swish"] = (sweep_noise(.22, 700, 3800) * np.sin(np.pi * np.linspace(0, 1, int(SR * .22))) ** 1.5, .30)
    s["moss"] = (room(mix(
        (0, sweep(330, 520, .13, .7) * env(int(SR * .13), .015, .16), 1),
        (.12, sweep(480, 720, .16, .6) * env(int(SR * .16), .015, .2), .9)), .25, .12), .48)
    s["nope"] = (mix((0, marimba("E4", .2), 1), (.09, marimba("C4", .25), 1)), .42)

    # sending Moss out
    n = int(SR * 1.5)
    ramp = np.linspace(0, 1, n)
    s["charge"] = (mix(
        (0, sweep(130.8, 523.3, 1.5, 1.4) * ramp ** 1.2, .55),
        (0, sweep(196, 784, 1.5, 1.4) * ramp ** 1.6, .35),
        (0, sweep_noise(1.5, 300, 5200) * ramp ** 2.2, .5),
        *[(1.5 * (1 - (1 - i / 13) ** 1.7), kalimba(k, .2), .25 + .03 * i)
          for i, k in enumerate(["C4", "E4", "G4", "A4", "C5", "D5", "E5", "G5", "A5", "C6", "D6", "E6", "G6"])]), .55)
    s["launch"] = (room(mix(
        (0, thump(190, 42, .4), 1.1),
        (0, sweep_noise(.75, 5200, 380) * env(int(SR * .75), .004, .7), .9),
        *run(["C5", "E5", "G5", "C6", "E6", "G6"], .055, lambda k: kalimba(k, .6), .5, .05)), .7, .25), .85)
    s["away"] = (room(mix((0, kalimba("E5", .7), .8), (.16, kalimba("G5", .7), .7), (.34, kalimba("C6", 1.0), .6)), .9, .35), .40)

    # the raid
    s["hit"] = (mix(
        (0, thump(210, 60, .16), 1.0),
        (0, band(noise(.09), 500, 5200) * env(int(SR * .09), .0005, .06), .8),
        (.004, marimba("C5", .32), .75)), .72)
    s["crit"] = (room(mix(
        (0, thump(240, 38, .34), 1.3),
        (0, band(noise(.18), 350, 7500) * env(int(SR * .18), .0005, .12), 1.0),
        (.01, bell("C6", .9), .5), (.01, bell("G6", .8), .35), (.06, sparkle(.4, 8), .5)), .5, .18), .88)
    growl = drive(band(glitch(62, .85, 5, 18), None, 2600) + .5 * glitch(93, .85, 4, 30), 2.2)
    s["roar"] = (room(growl * np.sin(np.pi * np.linspace(0, 1, len(growl)) ** .6) ** 1.2, .4, .15), .62)
    fall = glitch(330, 1.0, 4, 30) * np.linspace(1, .2, int(SR * 1.0))
    s["ko"] = (room(mix(
        (0, drive(band(fall, None, 5000), 1.8) * np.linspace(1, 0, len(fall)), .5),
        (0, sweep(420, 40, .95, .8) * np.linspace(1, .3, int(SR * .95)), .55),
        (.92, thump(170, 30, .7), 1.6),
        (.92, band(noise(.8), 60, 4200) * env(int(SR * .8), .001, .6), .8),
        (1.12, pad(["C4", "E4", "G4", "C5"], 2.0, .05), 1.1),
        *run(["C5", "E5", "G5", "C6", "E6", "G6", "C7"], .075, lambda k: bell(k, 1.0), .34, 1.12),
        (1.6, sparkle(1.1, 18), .5)), .9, .25), .95)

    # crates
    s["drop"] = (mix(
        (0, thump(140, 48, .3), 1.2),
        (0, band(noise(.12), 200, 2200) * env(int(SR * .12), .0005, .09), .9),
        (.13, thump(120, 60, .12), .45), (.13, band(noise(.05), 300, 2500) * env(int(SR * .05), .0005, .04), .4)), .78)
    crack = np.concatenate([band(noise(.012), 1200, 9000) * g for g in (1, .3, .8, .2, .6, .5, .15, .4)])
    s["crack"] = (mix((0, crack, .8), (0, marimba("G4", .18), .7), (.01, thump(170, 80, .1), .6)), .62)
    s["upgrade"] = (room(mix(
        (0, sweep_noise(.28, 900, 6500) * np.linspace(0, 1, int(SR * .28)) ** 1.5, .5),
        (.1, bell("G5", .8), .55), (.2, bell("C6", 1.0), .65), (.22, sparkle(.5, 9), .45), (.2, thump(130, 60, .2), .6)), .6, .22), .72)
    s["burst"] = (room(mix(
        (0, thump(200, 36, .5), 1.4),
        (0, sweep_noise(.6, 6500, 500) * env(int(SR * .6), .002, .5), 1.0),
        (.03, pad(["C5", "G5", "E5"], .9, .02), .8), (.05, sparkle(.8, 14), .6)), .7, .25), .90)

    # packs and cards
    tear = sweep_noise(.55, 1300, 5200, 2.2) * (0.55 + 0.45 * np.sign(np.sin(2 * np.pi * np.cumsum(np.linspace(28, 95, int(SR * .55))) / SR)))
    s["rip"] = (mix((0, tear * np.linspace(.35, 1, len(tear)), .9), (.5, thump(210, 40, .4), 1.3),
                    (.5, band(noise(.3), 400, 8000) * env(int(SR * .3), .001, .25), .9)), .85)
    s["flip"] = (mix((0, sweep_noise(.14, 900, 4600) * np.sin(np.pi * np.linspace(0, 1, int(SR * .14))), .7),
                     (.11, marimba("G4", .1), .6)), .42)
    s["common"] = (room(kalimba("C5", .6), .4, .15), .48)
    s["rare"] = (room(mix(*run(["C5", "E5", "G5"], .07, lambda k: kalimba(k, .9), .75)), .6, .22), .62)
    s["epic"] = (room(mix(
        (0, thump(160, 45, .35), .9), (0, pad(["A3", "E4", "A4", "C5"], 1.6, .04), .9),
        *run(["A4", "C5", "E5", "A5", "C6", "E6"], .065, lambda k: bell(k, 1.1), .42),
        (.35, sparkle(.8, 12), .5)), .9, .28), .82)
    s["mythic"] = (room(mix(
        (0, thump(110, 26, 1.1), 1.7),
        (0, sweep_noise(1.0, 7000, 300) * env(int(SR * 1.0), .002, .8), .8),
        (0, pad(["C3", "G3", "C4", "E4"], 3.0, .03), 1.2), (.55, pad(["F4", "A4", "C5"], 2.4, .3), .8),
        (1.1, pad(["G4", "C5", "E5", "G5"], 2.4, .35), 1.0),
        *run(["C5", "E5", "G5", "C6", "E6", "G6", "C7"], .09, lambda k: bell(k, 1.5), .4, .06),
        *run(["C6", "D6", "E6", "G6", "A6", "C7"], .08, lambda k: bell(k, 1.4), .3, 1.1),
        (.5, sparkle(2.2, 34), .55)), 1.3, .32), 1.0)
    beats, at = [], 0.0
    for gap in (.46, .40, .33, .27, .21):
        beats += [(at, thump(95, 42, .2), 1.0), (at + gap * .32, thump(80, 38, .16), .6)]
        at += gap
    s["suspense"] = (mix(*beats, (0, sweep(110, 440, 1.75, 2.2) * np.linspace(0, 1, int(SR * 1.75)) ** 2.4, .35),
                         (0, sweep_noise(1.75, 400, 6000) * np.linspace(0, 1, int(SR * 1.75)) ** 3, .45)), .74)

    # rewards and moments
    s["gem"] = (mix((0, bell("E6", .45), .8), (.05, bell("A6", .55), .8)), .42)
    s["win"] = (room(mix(*run(["C5", "E5", "G5", "C6"], .085, lambda k: marimba(k, .5), .8), (.26, bell("C6", .8), .4)), .5, .2), .66)
    s["flame"] = (room(mix(
        (0, sweep_noise(.9, 260, 2600) * env(int(SR * .9), .12, .9), 1.2),
        (.12, pad(["F4", "A4", "C5"], 1.3, .1), .8), (.62, pad(["C4", "G4", "E5", "C5"], 1.6, .08), 1.0),
        *run(["F5", "A5", "C6"], .08, lambda k: bell(k, .9), .35, .15), *run(["G5", "C6", "E6"], .08, lambda k: bell(k, 1.1), .4, .64)), .8, .25), .80)
    s["grow"] = (room(mix(*run(["C4", "D4", "E4", "G4", "A4", "C5", "D5", "E5", "G5", "A5", "C6", "D6", "E6", "G6", "C7"], .055,
                               lambda k: kalimba(k, 1.1), .42), (.8, pad(["C4", "E4", "G4", "C5"], 1.8, .15), .8)), 1.0, .3), .72)
    s["slip"] = (room(mix((0, marimba("A4", .4), .8), (.15, marimba("G4", .4), .8), (.32, marimba("E4", .7), .9),
                          (0, band(glitch(110, .3, 4, 20), None, 1800) * np.linspace(1, 0, int(SR * .3)), .25)), .5, .2), .58)
    s["dream"] = (room(mix((0, pad(["F3", "A3", "C4", "E4"], 3.0, .6), 1.0),
                           *run(["C5", "A5", "G5", "E5", "C5"], .34, lambda k: kalimba(k, 1.4), .4, .3)), 1.2, .4), .50)
    s["code"] = (room(mix(*run(["G4", "C5", "G5"], .1, lambda k: bell(k, .8), .5), (.3, sparkle(.4, 6), .4)), .5, .2), .60)

    # eggs, pets and the big throw. New sounds go last, so the ones above keep coming out exactly the same.
    s["chirp"] = (mix(
        (0, sweep(1050, 1750, .07, .7) * env(int(SR * .07), .006, .09), .9),
        (.09, sweep(1250, 2300, .10, .6) * env(int(SR * .10), .006, .13), 1.0)), .34)
    shell = np.concatenate([band(noise(.014), 1500, 9500) * g for g in (1, .5, .9, .3, .7, .2, .5, .3, .2, .1)])
    s["hatch"] = (room(mix(
        (0, shell, .9), (0, thump(220, 50, .3), 1.1),
        (.04, sweep_noise(.5, 5600, 700) * env(int(SR * .5), .002, .4), .6),
        *run(["G4", "C5", "E5", "G5", "C6", "E6"], .06, lambda k: kalimba(k, 1.0), .55, .10),
        (.42, pad(["C4", "G4", "C5", "E5"], 1.7, .06), 1.0), (.42, bell("G6", 1.2), .4), (.5, sparkle(.9, 16), .5)), .9, .26), .88)
    n = int(SR * 2.0)
    up = np.linspace(0, 1, n)
    pulse = .6 + .4 * np.sin(2 * np.pi * np.cumsum(3 + 11 * up ** 1.6) / SR)
    s["evolve"] = (room(mix(
        (0, sweep(196, 784, 2.0, 1.5) * pulse * up ** .8, .5), (0, sweep(294, 1175, 2.0, 1.5) * pulse * up ** 1.3, .35),
        (0, sweep_noise(2.0, 500, 7000) * up ** 2.4, .45),
        *[(2.0 * (1 - (1 - i / 16) ** 1.6), bell(k, .5), .16 + .02 * i)
          for i, k in enumerate(["G4", "A4", "C5", "D5", "E5", "G5", "A5", "C6", "D6", "E6", "G6", "A6", "C7", "D7", "E7", "G7"])]), .6, .22), .66)
    s["perfect"] = (room(mix(
        (0, thump(260, 40, .4), 1.2), (0, band(noise(.2), 500, 8500) * env(int(SR * .2), .0005, .14), .8),
        *run(["E6", "G6", "C7", "E7"], .045, lambda k: bell(k, 1.1), .5), (.05, pad(["C5", "E5", "G5"], 1.0, .02), .7),
        (.12, sparkle(.7, 14), .55)), .7, .24), .92)
    s["whoosh"] = (room(mix(
        (0, sweep_noise(1.6, 320, 4200, 1.9) * np.sin(np.pi * np.linspace(0, 1, int(SR * 1.6)) ** .7) ** 1.4, 1.0),
        (.2, sweep(110, 330, 1.3, 1.2) * np.sin(np.pi * np.linspace(0, 1, int(SR * 1.3))) ** 1.5, .25)), .7, .25), .52)
    return s


def finish(x, level):
    """Trim silence, fade the ends so nothing clicks, and set the loudness."""
    x = band(x, 28)
    loud = np.nonzero(np.abs(x) > np.abs(x).max() * 0.0015)[0]
    x = x[: loud[-1] + 1].copy()
    k = min(len(x) // 4, int(SR * 0.012))
    x[-k:] *= np.linspace(1, 0, k)
    j = int(SR * 0.0008)
    x[:j] *= np.linspace(0, 1, j)
    return x / np.abs(x).max() * level * 0.92


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    total = 0
    for name, (x, level) in build().items():
        y = finish(x, level)
        assert np.isfinite(y).all() and np.abs(y).max() <= 0.93, name
        data = (y * 32767).astype("<i2").tobytes()
        with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(data)
        total += len(data)
        rms = np.sqrt(np.mean(y ** 2))
        print(f"{name:10s} {len(y) / SR:5.2f} s  peak {np.abs(y).max():.2f}  rms {20 * np.log10(rms):6.1f} dB")
    print(f"{total / 1024:.0f} KB in {OUT}")


if __name__ == "__main__":
    sys.exit(main())
