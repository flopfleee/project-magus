"""Synthesises every sound effect from scratch. Run from the project root: python tools/sounds.py (needs numpy, scipy, ffmpeg)"""
import json, os, subprocess, tempfile, wave
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/projectmagus")
SR = 44100
rng = np.random.default_rng(7)


def T(seconds):
    return np.arange(int(seconds * SR)) / SR


def noise(seconds):
    return rng.standard_normal(int(seconds * SR))


def band(x, lo, hi, order=3):
    if lo and hi:
        return sosfilt(butter(order, [lo, min(hi, 20000)], "bandpass", fs=SR, output="sos"), x)
    return sosfilt(butter(order, lo or hi, "highpass" if lo else "lowpass", fs=SR, output="sos"), x)


def sweep(x, start, end, width=0.6, curve=1.0):
    """A band-pass whose centre glides, done in short overlapping blocks."""
    block, hop = 2048, 1024
    window = np.hanning(block)
    y = np.zeros(len(x) + block)
    padded = np.concatenate([x, np.zeros(block)])
    freqs = np.fft.rfftfreq(block, 1 / SR) + 1
    for i in range(0, len(x), hop):
        t = (i / len(x)) ** curve
        centre = start * (end / start) ** t
        shape = np.exp(-(np.log2(freqs / centre) / width) ** 2)
        y[i:i + block] += np.fft.irfft(np.fft.rfft(padded[i:i + block] * window) * shape, block)
    y = y[:len(x)]
    return y / (np.sqrt(np.mean(y ** 2)) + 1e-9) * 0.3


def tone(freq, seconds, shape="sine", vibrato=0, rate=5):
    t = T(seconds)
    f = np.full(len(t), float(freq)) if np.isscalar(freq) else np.interp(t, np.linspace(0, seconds, len(freq)), freq)
    f = f * (1 + vibrato * np.sin(2 * np.pi * rate * t))
    phase = 2 * np.pi * np.cumsum(f) / SR
    if shape == "saw":
        return 2 * ((phase / (2 * np.pi)) % 1) - 1
    if shape == "square":
        return np.sign(np.sin(phase))
    return np.sin(phase)


def env(x, attack=0.005, decay=None, hold=0, power=1.0):
    n = len(x)
    a = min(int(attack * SR), n)
    e = np.ones(n)
    if a:
        e[:a] = np.linspace(0, 1, a)
    if decay:
        s = a + int(hold * SR)
        if s < n:
            e[s:] *= np.exp(-np.arange(n - s) / SR / decay * 3) ** power
    tail = min(int(0.02 * SR), n)
    e[-tail:] *= np.linspace(1, 0, tail)
    return x * e


def swell(x, peak):
    n = len(x)
    p = int(peak * n)
    return x * np.concatenate([np.linspace(0, 1, p) ** 1.8, np.linspace(1, 0, n - p) ** 1.4])


def mix(*parts):
    """parts: (signal, start seconds, gain)"""
    n = max(int(start * SR) + len(s) for s, start, _ in parts)
    y = np.zeros(n)
    for s, start, gain in parts:
        i = int(start * SR)
        y[i:i + len(s)] += s * gain
    return y


def reverb(x, seconds=1.0, wet=0.35, bright=5000):
    ir = noise(seconds) * np.exp(-T(seconds) * 6 / seconds)
    ir = band(ir, None, bright)
    ir /= np.sqrt(np.sum(ir ** 2))
    tail = fftconvolve(x, ir)
    dry = np.concatenate([x, np.zeros(len(tail) - len(x))])
    return dry * (1 - wet * 0.4) + tail * wet


def drive(x, amount):
    return np.tanh(x * amount) / np.tanh(amount)


def modes(freqs, seconds, decay, detune=0.0, falloff=0.8):
    """Struck metal, glass or bone: a stack of ringing partials."""
    y = 0
    for i, f in enumerate(freqs):
        y = y + env(tone(f * (1 + rng.uniform(-detune, detune)), seconds), 0.001, decay / (1 + i * 0.35)) * falloff ** i
    return y


def click(freq, seconds=0.03):
    return env(band(noise(seconds), freq * 0.7, freq * 1.4), 0.0005, seconds)


def moan(pitches, seconds, formant=(500, 900, 2400)):
    """A breathy, wordless voice."""
    src = tone(pitches, seconds, "saw", 0.02, 5.5) * 0.6 + noise(seconds) * 0.25
    return sum(band(src, f * 0.88, f * 1.14, 2) * g for f, g in zip(formant, (1, 0.7, 0.3)))


def crackle(seconds, density, lo=1500, hi=9000):
    y = np.zeros(int(seconds * SR))
    for _ in range(int(seconds * density)):
        i = rng.integers(0, max(1, len(y) - 900))
        k = rng.integers(60, 900)
        y[i:i + k] += rng.standard_normal(k) * np.exp(-np.arange(k) / k * 5) * rng.uniform(0.2, 1)
    return band(y, lo, hi)


def _bed(seconds):
    """A far-off fire, for hours at a time: no notes, no swells and nothing that comes round again. Made whole in the frequency domain, so the end runs straight into the start."""
    r = np.random.default_rng(41)
    n = int(seconds * SR)
    f = np.fft.rfftfreq(n, 1 / SR) + 1e-6
    shape = np.exp(-(np.log2(f / 150) / 1.1) ** 2) + 0.16 * np.exp(-(np.log2(f / 700) / 0.9) ** 2)
    y = np.fft.irfft(shape * np.exp(2j * np.pi * r.random(len(f))), n)
    y /= np.sqrt(np.mean(y ** 2))
    for _ in range(int(seconds * 5)):
        k = int(r.integers(80, 500))
        at = (int(r.integers(0, n)) + np.arange(k)) % n
        y[at] += np.convolve(r.standard_normal(k), np.ones(7) / 7, "same") * np.exp(-np.arange(k) / k * 5) * r.uniform(0.3, 1.6)
    return y


def boom(start, end, seconds, decay):
    t = T(seconds)
    f = end + (start - end) * np.exp(-t * 22)
    return env(np.sin(2 * np.pi * np.cumsum(f) / SR), 0.002, decay)


def bones(seconds, count, spread=1.0, lo=500, hi=1900):
    y = np.zeros(int((seconds + 0.2) * SR))
    for k in range(count):
        at = int(min(1, rng.random() ** spread) * seconds * SR)
        f = rng.uniform(lo, hi)
        hit = modes([f, f * 2.41, f * 4.1], 0.1, 0.06, 0.02) * rng.uniform(0.25, 1) + click(f * 2, 0.03)[:int(0.03 * SR)].sum() * 0
        y[at:at + len(hit)] += hit[:len(y) - at]
    return y


S = {}

S["soul_summon"] = reverb(mix(
    (swell(moan([110, 146, 220, 262], 1.3), 0.8), 0, 0.9), (swell(moan([164, 196, 311, 349], 1.2, (650, 1100, 2700)), 0.85), 0.08, 0.7),
    (swell(sweep(noise(1.3), 250, 2600), 0.85), 0, 0.9), (env(tone([55, 82], 1.3), 0.4, 1.2), 0, 0.5)), 1.4, 0.55)
S["soul_release"] = reverb(mix((swell(sweep(noise(0.45), 2800, 500), 0.2), 0, 1.0), (swell(moan([620, 480, 300], 0.45, (800, 1500, 2900)), 0.2), 0, 1.0)), 0.8, 0.45)
S["soul_hit"] = reverb(mix((env(sweep(noise(0.3), 1800, 300), 0.002, 0.25), 0, 1), (env(moan([520, 240], 0.35), 0.002, 0.3), 0, 1), (boom(180, 70, 0.25, 0.2), 0, 0.7)), 0.7, 0.4)
S["wall_rise"] = reverb(mix((boom(120, 38, 0.8, 0.7), 0, 1.3), (env(band(noise(0.7), 60, 420), 0.01, 0.6), 0, 1.6), (bones(0.35, 34), 0.02, 0.55),
                            (env(drive(tone([70, 52], 0.6, "saw"), 3), 0.02, 0.5), 0, 0.25), (swell(moan([82, 74], 0.7, (300, 600, 1300)), 0.3), 0.05, 0.5)), 0.9, 0.28)
S["wall_bite"] = mix((modes([760, 1830, 3120], 0.14, 0.09), 0, 0.9), (click(2600, 0.02), 0, 1.2), (modes([690, 1610], 0.12, 0.07), 0.055, 0.5),
                     (env(sweep(noise(0.25), 1500, 300), 0.003, 0.2), 0.01, 0.6), (boom(170, 80, 0.15, 0.12), 0, 0.6))
S["wall_crumble"] = reverb(mix((bones(0.9, 60, 1.6), 0, 0.6), (env(band(noise(1.0), 80, 700), 0.005, 0.8), 0, 1.0), (boom(95, 40, 0.5, 0.4), 0, 0.7)), 0.7, 0.25)
S["storm_leap"] = reverb(mix((boom(150, 42, 0.6, 0.45), 0, 1.2), (swell(sweep(noise(0.8), 300, 3400), 0.25), 0, 1.3), (crackle(0.6, 70), 0, 0.5)), 0.8, 0.25)
S["storm_charge"] = reverb(mix((swell(drive(tone([48, 62, 96], 1.7, "saw", 0.01, 13), 2.5), 0.9), 0, 0.3), (swell(crackle(1.7, 85), 0.9), 0, 1.1),
                               (swell(band(noise(1.7), 30, 160), 0.8), 0, 2.2), (swell(tone([220, 880], 1.7, "sine", 0.03, 21), 0.95), 0, 0.12)), 1.0, 0.3)
crack = env(noise(0.09), 0.0004, 0.07)
S["storm_strike"] = reverb(mix((crack, 0, 1.7), (env(band(noise(0.2), 900, 9000), 0.001, 0.15), 0.03, 1.4), (crackle(0.7, 120), 0.02, 1.1), (boom(140, 28, 1.6, 1.3), 0.01, 1.7),
                               (env(band(noise(2.4), 25, 300), 0.02, 2.0), 0.03, 3.0), (env(band(noise(1.6), 40, 140), 0.3, 1.2), 0.5, 2.0)), 2.0, 0.4, 2600)
S["aegis_raise"] = reverb(mix((modes([392, 587, 784, 1176, 1568], 0.9, 0.7, 0.002), 0, 0.5), (swell(sweep(noise(0.45), 500, 5000), 0.5), 0, 0.6), (modes([196, 294], 0.8, 0.6), 0, 0.6), (click(3000, 0.02), 0, 0.5)), 1.2, 0.45)
S["aegis_absorb"] = reverb(mix((modes([98, 147, 233, 392, 622, 1010], 2.0, 1.6, 0.004, 0.86), 0, 1.0), (boom(110, 45, 0.7, 0.5), 0, 1.0), (crackle(0.9, 90, 2500, 11000), 0.02, 0.6),
                               (swell(tone([300, 1250], 1.0, "sine", 0.01, 9), 0.9), 0.15, 0.22)), 1.8, 0.45)
S["rift_open"] = reverb(mix((swell(sweep(noise(0.75), 4200, 180, 0.4), 0.6), 0, 1.1), (swell(tone([90, 60, 140], 0.75, "saw", 0.05, 17), 0.7), 0, 0.22), (swell(tone([1400, 500, 1900], 0.7, "sine", 0.04, 23), 0.6), 0, 0.14)), 1.0, 0.5)
S["rift_step"] = reverb(mix((env(sweep(noise(0.35), 300, 5200, 0.5), 0.004, 0.28), 0, 1.2), (boom(240, 50, 0.3, 0.22), 0, 1.0), (click(1200, 0.03), 0, 0.8), (env(tone([1800, 260], 0.25), 0.002, 0.2), 0, 0.25)), 0.7, 0.35)
S["kick_impact"] = reverb(mix((boom(190, 36, 0.7, 0.42), 0, 1.8), (env(band(noise(0.12), 200, 2600), 0.0005, 0.09), 0, 1.7), (click(3400, 0.015), 0, 1.1), (env(drive(band(noise(0.5), 40, 260), 2), 0.002, 0.4), 0.01, 1.2),
                              (env(sweep(noise(0.6), 3000, 250), 0.01, 0.5), 0.03, 0.7)), 0.9, 0.25)
S["mirror_raise"] = reverb(mix((swell(tone([330, 660], 0.35, "saw", 0.01, 30), 0.4), 0, 0.12), (env(sweep(noise(0.35), 900, 4200), 0.01, 0.3), 0, 0.8), (modes([880, 1320], 0.4, 0.3), 0.03, 0.3)), 0.6, 0.35)
S["mirror_parry"] = reverb(mix((modes([1047, 1571, 2637, 3951, 5274], 1.2, 0.8, 0.003), 0, 0.8), (click(5200, 0.02), 0, 1.2), (boom(220, 90, 0.25, 0.18), 0, 0.8), (modes([523, 784], 1.0, 0.7), 0, 0.4)), 1.1, 0.4)


def rattle(seconds, count, base):
    y = np.zeros(int((seconds + 0.4) * SR))
    for i in range(count):
        f = base * rng.uniform(0.85, 1.35)
        link = modes([f, f * 1.52, f * 2.77, f * 4.2], 0.25, 0.13, 0.01) * rng.uniform(0.4, 1)
        at = int((i + rng.random() * 0.7) / count * seconds * SR)
        y[at:at + len(link)] += link[:len(y) - at]
    return y


S["chain_cast"] = reverb(mix((rattle(0.55, 16, 1100), 0, 0.5), (swell(sweep(noise(0.5), 700, 3200), 0.4), 0, 0.7), (env(drive(tone([110, 82], 0.5, "saw"), 2), 0.05, 0.4), 0, 0.15)), 0.7, 0.25)
S["chain_bind"] = reverb(mix((rattle(0.22, 9, 820), 0, 0.7), (modes([210, 430, 910, 1510], 0.8, 0.5), 0.03, 0.8), (boom(150, 60, 0.35, 0.25), 0.02, 1.1), (click(2100, 0.03), 0.02, 1)), 0.7, 0.28)
S["lash_crack"] = reverb(mix((swell(sweep(noise(0.22), 500, 3800), 0.9), 0, 0.8), (env(noise(0.05), 0.0003, 0.03), 0.17, 0.9), (env(band(noise(0.5), 300, 5000), 0.002, 0.35), 0.18, 1.2), (crackle(0.6, 50, 900, 6000), 0.18, 0.7), (boom(260, 80, 0.2, 0.12), 0.17, 0.8)), 0.8, 0.28)
S["gale_burst"] = reverb(mix((swell(sweep(noise(0.32), 250, 900), 0.95), 0, 0.8), (env(sweep(noise(0.95), 2600, 260, 0.9), 0.01, 0.75), 0.28, 2.0), (boom(95, 38, 0.5, 0.35), 0.28, 1.2), (env(band(noise(0.8), 3000, 9000), 0.01, 0.5), 0.28, 0.25)), 0.7, 0.2)
S["frost_creep"] = reverb(mix((bones(1.0, 46, 0.8, 2200, 6200), 0, 0.35), (crackle(1.1, 70, 3000, 14000), 0.1, 0.8), (swell(sweep(noise(1.1), 600, 5200, 0.5), 0.6), 0, 0.6), (boom(120, 50, 0.4, 0.3), 0.58, 0.9)), 0.9, 0.35, 9000)
S["frost_shatter"] = reverb(mix((modes([2093, 3136, 4699, 6271, 7902], 0.6, 0.35, 0.02), 0, 0.5), (bones(0.35, 28, 1.7, 2600, 8200), 0, 0.5), (env(band(noise(0.2), 2500, 12000), 0.0005, 0.13), 0, 1.0), (boom(200, 80, 0.2, 0.14), 0, 0.8)), 0.8, 0.35, 10000)
hum = tone(48, 2.2, "saw", 0.01, 3) * 0.4 + tone(48.7, 2.2, "saw", 0.01, 2.3) * 0.4 + tone(97, 2.2, "sine", 0.02, 4)
S["void_hum"] = reverb(mix((swell(band(hum, 30, 700), 0.35), 0, 1.0), (swell(sweep(noise(2.0), 200, 90, 0.5), 0.4), 0, 0.7), (swell(tone([620, 310], 2.0, "sine", 0.05, 7), 0.4), 0, 0.09)), 1.3, 0.45)
S["void_collapse"] = reverb(mix((swell(sweep(noise(0.45), 200, 5000), 0.97), 0, 1.0), (swell(tone([60, 420], 0.45, "saw", 0.02, 19), 0.97), 0, 0.2), (boom(130, 26, 1.3, 1.0), 0.45, 1.9), (env(band(noise(0.8), 60, 1200), 0.001, 0.5), 0.45, 1.5)), 1.5, 0.4, 3500)
S["blink"] = reverb(mix((env(sweep(noise(0.22), 5600, 900, 0.5), 0.002, 0.18), 0, 1.0), (env(tone([1500, 420], 0.16), 0.002, 0.13), 0, 0.3), (env(tone([500, 1700], 0.14), 0.01, 0.12), 0.08, 0.18)), 0.5, 0.35)
S["fizzle"] = mix((env(sweep(noise(0.25), 1400, 260), 0.004, 0.2), 0, 0.8), (env(tone([210, 120], 0.2, "square"), 0.005, 0.15), 0, 0.12))
S["learn"] = reverb(mix(*[(modes([f, f * 2, f * 3.01], 1.2, 0.8, 0.001), i * 0.11, 0.5) for i, f in enumerate((392, 494, 587, 784, 988))], (swell(sweep(noise(1.2), 900, 6000), 0.5), 0, 0.25)), 1.6, 0.5, 8000)

S["wall_slam"] = reverb(mix((boom(150, 34, 0.7, 0.4), 0, 1.7), (env(band(noise(0.16), 180, 2200), 0.0005, 0.12), 0, 1.7), (bones(0.5, 26, 1.8, 180, 900), 0.02, 0.5), (env(band(noise(0.7), 70, 600), 0.004, 0.5), 0.02, 1.1)), 0.7, 0.22)
S["chain_hurl"] = reverb(mix((swell(sweep(noise(0.42), 260, 2600), 0.6), 0, 1.4), (rattle(0.4, 14, 950), 0, 0.55), (boom(180, 60, 0.3, 0.2), 0.16, 0.9)), 0.7, 0.25)
S["titan_rumble"] = reverb(mix((swell(band(noise(0.9), 28, 150), 0.85), 0, 3.0), (swell(bones(0.85, 60, 0.6, 120, 520), 0.9), 0, 0.5), (swell(drive(tone([36, 58], 0.9, "saw"), 3), 0.9), 0, 0.3)), 0.6, 0.2, 2500)
S["titan_erupt"] = reverb(mix((boom(135, 30, 1.0, 0.65), 0, 1.9), (env(band(noise(0.9), 60, 900), 0.002, 0.65), 0, 1.7), (bones(0.7, 60, 1.7, 140, 900), 0, 0.6), (click(900, 0.04), 0, 1.2)), 0.9, 0.25)
S["dive_fall"] = reverb(mix((swell(sweep(noise(0.75), 2600, 420, 0.5), 0.8), 0, 1.2), (swell(tone([900, 240], 0.75, "sine", 0.02, 14), 0.8), 0, 0.18), (swell(band(noise(0.75), 60, 300), 0.9), 0, 1.4)), 0.7, 0.3)
S["dive_impact"] = reverb(mix((boom(170, 27, 1.3, 0.9), 0, 2.0), (env(band(noise(0.14), 150, 3000), 0.0005, 0.1), 0, 1.7), (env(sweep(noise(1.0), 1800, 160), 0.003, 0.8), 0.01, 1.1), (crackle(0.9, 60, 700, 5000), 0.05, 0.6), (bones(0.7, 40, 1.8, 150, 800), 0.03, 0.4)), 1.3, 0.32, 3500)
S["blade_summon"] = reverb(mix(*[(modes([f, f * 1.5, f * 2.76, f * 4.1], 0.7, 0.45, 0.002), i * 0.07, 0.32) for i, f in enumerate((880, 988, 1175, 1319, 1568))], (swell(sweep(noise(0.7), 2500, 7000, 0.4), 0.6), 0, 0.35)), 1.1, 0.45, 9000)
S["blade_throw"] = reverb(mix((env(sweep(noise(0.24), 6800, 1700, 0.45), 0.002, 0.18), 0, 1.0), (modes([2300, 3450, 5100], 0.3, 0.16, 0.004), 0, 0.3)), 0.45, 0.25, 9000)
S["blade_hit"] = reverb(mix((modes([1650, 2750, 4300, 6100], 0.4, 0.2, 0.01), 0, 0.7), (env(band(noise(0.08), 1500, 9000), 0.0004, 0.05), 0, 1.3), (boom(210, 90, 0.15, 0.1), 0, 0.7)), 0.5, 0.25, 9000)
S["fist_form"] = reverb(mix((swell(tone([110, 220, 440], 0.75, "saw", 0.006, 9), 0.92), 0, 0.16), (swell(tone([165, 330, 660], 0.75, "sine", 0.01, 7), 0.92), 0, 0.4), (swell(sweep(noise(0.75), 400, 3600, 0.5), 0.9), 0, 0.8)), 0.8, 0.4)
S["fist_punch"] = reverb(mix((boom(210, 40, 0.6, 0.4), 0, 1.6), (env(sweep(noise(0.6), 2400, 300, 0.7), 0.004, 0.45), 0, 1.4), (modes([220, 330, 554, 880], 0.9, 0.55, 0.003), 0, 0.5)), 0.9, 0.35)
S["dawn_burst"] = reverb(mix((boom(120, 36, 1.0, 0.7), 0.05, 1.4), (modes([262, 392, 523, 784, 1047, 1568], 2.0, 1.5, 0.001, 0.9), 0.05, 0.55), (env(sweep(noise(1.2), 6000, 700, 0.9), 0.006, 0.9), 0.05, 1.3),
                               (sum(env(tone(f, 1.6, "sine", 0.004, 5), 0.05, 1.3) for f in (523, 659, 784, 1047)), 0.05, 0.2), (click(2600, 0.03), 0.05, 1)), 2.0, 0.5, 9000)
S["double_veil"] = reverb(mix((swell(sweep(noise(0.6), 900, 3800, 0.6), 0.3), 0, 0.9), (swell(moan([392, 330], 0.6, (900, 1700, 3000)), 0.4), 0, 0.5), (env(tone([1300, 700], 0.3), 0.01, 0.25), 0, 0.14)), 0.9, 0.5)
S["double_burst"] = reverb(mix((modes([1760, 2637, 3520, 5274, 7040], 0.8, 0.4, 0.02), 0, 0.5), (bones(0.5, 46, 1.7, 2400, 7600), 0, 0.45), (env(band(noise(0.25), 1800, 11000), 0.0005, 0.16), 0, 1.0), (boom(190, 60, 0.35, 0.22), 0, 1.0)), 0.9, 0.35, 10000)
tick_ = click(3200, 0.02)
S["stasis_open"] = reverb(mix((swell(tone([700, 90], 1.3, "sine", 0.01, 6), 0.15), 0, 0.5), (swell(sweep(noise(1.3), 3000, 200, 0.5), 0.2), 0, 0.8), *[(tick_, 0.06 + 0.035 * k * (1 + k * 0.16), 0.9 - k * 0.05) for k in range(9)], (modes([330, 495, 742], 1.3, 0.9, 0.002), 0, 0.3)), 1.4, 0.45)
growl = lambda sec, lo, hi: band(drive(tone([lo, hi, lo], sec, "saw", 0.09, 27) + 0.6 * tone([lo * 1.51, hi * 1.49, lo * 1.5], sec, "saw", 0.07, 19), 3), 50, 1500)
S["wyrm_rise"] = reverb(mix((swell(growl(1.0, 52, 88), 0.8), 0, 0.7), (swell(sweep(noise(1.0), 260, 1500, 0.8), 0.9), 0, 0.9), (swell(crackle(1.0, 40, 800, 5000), 0.9), 0, 0.5)), 1.1, 0.35, 3500)
fire = band(noise(1.9), 90, 3200) * (0.75 + 0.25 * band(noise(1.9), None, 14) * 12)
S["wyrm_breath"] = reverb(mix((env(growl(1.9, 74, 58), 0.01, 1.7, 0.6), 0, 0.75), (env(fire, 0.03, 1.2, 1.0), 0, 1.2), (env(crackle(1.8, 70, 900, 7000), 0.05, 1.5), 0.05, 0.5), (boom(120, 44, 0.6, 0.4), 0, 1.1)), 1.0, 0.25, 4000)

S["crescent_swing"] = reverb(mix((swell(sweep(noise(0.5), 380, 3400, 0.5), 0.55), 0, 1.3), (env(modes([1240, 1870, 2950], 0.6, 0.35, 0.004), 0.05), 0.14, 0.3), (swell(tone([180, 90], 0.45, "saw", 0.02, 11), 0.5), 0, 0.14)), 0.8, 0.35, 7000)
S["crescent_hit"] = reverb(mix((env(band(noise(0.12), 900, 8000), 0.0004, 0.08), 0, 1.5), (modes([1400, 2300, 3650], 0.35, 0.16, 0.01), 0, 0.5), (boom(170, 52, 0.35, 0.22), 0, 1.3), (env(sweep(noise(0.3), 3200, 500), 0.002, 0.22), 0.02, 0.7)), 0.5, 0.2)
S["spear_form"] = reverb(mix((swell(crackle(0.5, 110, 1800, 11000), 0.9), 0, 0.9), (swell(tone([440, 990], 0.5, "saw", 0.008, 16), 0.92), 0, 0.13), (swell(modes([880, 1320, 1760], 0.5, 0.5, 0.003), 0.8), 0, 0.4)), 0.6, 0.35, 10000)
S["spear_throw"] = reverb(mix((env(sweep(noise(0.4), 7600, 900, 0.5), 0.001, 0.3), 0, 1.4), (env(tone([1700, 340], 0.3, "saw"), 0.001, 0.2), 0, 0.2), (crackle(0.35, 120, 2000, 11000), 0, 0.6), (boom(200, 70, 0.25, 0.16), 0, 0.9)), 0.8, 0.3, 9000)
S["spear_strike"] = reverb(mix((env(band(noise(0.1), 900, 12000), 0.0002, 0.06), 0, 1.9), (boom(190, 38, 0.8, 0.5), 0, 1.6), (env(crackle(0.9, 130, 1200, 10000), 0.001, 0.7), 0.01, 1.0), (modes([660, 990, 1485, 2200], 1.2, 0.8, 0.002), 0, 0.35)), 1.2, 0.35, 8000)
S["palm_charge"] = reverb(mix((swell(moan([220, 330], 0.42, (600, 1200, 2800)), 0.9), 0, 0.6), (swell(sweep(noise(0.42), 500, 2400, 0.5), 0.9), 0, 0.6), (swell(tone([392, 588], 0.42, "sine", 0.01, 8), 0.9), 0, 0.25)), 0.8, 0.45)
S["palm_strike"] = reverb(mix((boom(230, 46, 0.5, 0.3), 0, 1.6), (env(band(noise(0.06), 300, 4000), 0.0004, 0.04), 0, 1.5), (env(moan([520, 180], 1.0, (700, 1500, 2900)), 0.02, 0.8), 0.04, 0.7), (modes([523, 784, 1175], 1.3, 0.9, 0.003), 0.03, 0.4), (env(sweep(noise(0.8), 600, 4200, 0.6), 0.05, 0.6), 0.04, 0.5)), 1.3, 0.5)
S["grave_stir"] = reverb(mix((swell(bones(0.6, 34, 0.7, 130, 700), 0.8), 0, 0.6), (swell(band(noise(0.6), 60, 420), 0.8), 0, 1.6), (swell(moan([74, 88], 0.6, (260, 520, 1100)), 0.8), 0, 0.5)), 0.8, 0.3, 2500)
S["grave_grab"] = reverb(mix((bones(0.5, 44, 1.6, 420, 2600), 0, 0.8), (boom(140, 48, 0.45, 0.3), 0, 1.4), (env(band(noise(0.35), 90, 1300), 0.002, 0.25), 0, 1.3), (env(moan([98, 66], 0.9, (300, 640, 1300)), 0.03, 0.8), 0.03, 0.6)), 0.9, 0.3, 3500)


def caw(pitch, seconds=0.22):
    return env(band(drive(tone([pitch * 0.9, pitch * 1.15, pitch * 0.7], seconds, "saw", 0.05, 62), 4) + 0.4 * noise(seconds), 700, 4200), 0.012, seconds)


def flaps(count, seconds):
    return mix(*[(env(band(noise(0.07), 180, 1700), 0.012, 0.05), rng.uniform(0, seconds), rng.uniform(0.4, 1)) for _ in range(count)])


S["raven_burst"] = reverb(mix((flaps(26, 0.6), 0, 1.3), (caw(560), 0.03, 0.4), (caw(640), 0.19, 0.32), (caw(500), 0.36, 0.25), (env(sweep(noise(0.5), 1400, 300), 0.004, 0.4), 0, 0.9)), 0.9, 0.35, 6000)
S["raven_return"] = reverb(mix((flaps(16, 0.35), 0, 1.2), (caw(590), 0.05, 0.3), (swell(sweep(noise(0.4), 300, 1500), 0.85), 0, 0.8)), 0.7, 0.3, 6000)
back_ = reverb(mix((modes([740, 1110, 1665], 0.9, 0.6, 0.002), 0, 0.6), *[(tick_, 0.08 * k, 0.8) for k in range(8)], (env(sweep(noise(0.9), 3600, 400, 0.6), 0.004, 0.7), 0, 0.7)), 0.7, 0.4)
S["rewind"] = mix((back_[:int(1.1 * SR)][::-1].copy(), 0, 1.0), (env(modes([1480, 2220], 0.5, 0.3), 0.001, 0.3), 1.05, 0.4))

# ---- the second half of the book: each spell has a casting sound and a landing sound
S["phoenix_rise"] = reverb(mix((swell(sweep(noise(0.6), 240, 3000, 0.7), 0.4), 0, 1.3), (env(tone([420, 1500], 0.5, "saw", 0.03, 18), 0.03, 0.4), 0.05, 0.12), (flaps(9, 0.45), 0.08, 1.2), (crackle(0.6, 70), 0, 0.5)), 0.9, 0.3)
S["phoenix_rise_hit"] = reverb(mix((boom(180, 50, 0.5, 0.3), 0, 1.5), (env(tone([1200, 2300, 1700], 0.6, "saw", 0.04, 22), 0.01, 0.5), 0, 0.16), (env(band(noise(0.5), 200, 5000), 0.002, 0.35), 0, 1.1)), 0.8, 0.3)
hum_ = lambda f, sec, rate: tone(f, sec, "sine") * (0.55 + 0.45 * np.sin(2 * np.pi * rate * T(sec)))
S["moon_chakram"] = reverb(mix((env(hum_(740, 0.8, 19), 0.03, 0.7), 0, 0.4), (env(hum_(1110, 0.8, 19), 0.03, 0.6), 0, 0.25), (swell(sweep(noise(0.6), 900, 4200, 0.4), 0.3), 0, 0.8)), 0.9, 0.4, 9000)
S["moon_chakram_hit"] = reverb(mix((modes([1480, 2217, 3330, 4440], 0.7, 0.4, 0.004), 0, 0.6), (env(band(noise(0.1), 1800, 11000), 0.0004, 0.07), 0, 1.2)), 0.7, 0.35, 10000)
gurgle = lambda sec, n: mix(*[(env(tone([rng.uniform(260, 500), rng.uniform(600, 1100)], 0.07), 0.01, 0.05), rng.uniform(0, sec), rng.uniform(0.2, 0.7)) for _ in range(n)])
S["tidebreaker"] = reverb(mix((swell(band(noise(1.1), 120, 2600), 0.45), 0, 1.5), (swell(sweep(noise(1.1), 300, 5200, 0.6), 0.6), 0, 0.7), (gurgle(0.9, 26), 0, 0.5), (boom(90, 40, 0.7, 0.5), 0.1, 0.9)), 1.0, 0.3, 6000)
S["tidebreaker_hit"] = reverb(mix((env(band(noise(0.8), 200, 7000), 0.003, 0.5), 0, 1.4), (gurgle(0.6, 18), 0.05, 0.6)), 0.8, 0.3)
S["will_o_wisps"] = reverb(mix(*[(env(modes([f, f * 1.5], 0.6, 0.4, 0.003), 0.01), 0.13 * i, 0.5) for i, f in enumerate((880, 1175, 988))], (swell(moan([660, 550], 0.8, (900, 1800, 3000)), 0.4), 0, 0.25)), 1.2, 0.55, 9000)
S["will_o_wisps_hit"] = reverb(mix((env(tone([900, 2600], 0.09), 0.001, 0.09), 0, 0.5), (env(band(noise(0.3), 700, 9000), 0.0006, 0.18), 0.04, 1.5), (boom(210, 70, 0.35, 0.22), 0.04, 1.2), (modes([1318, 1976], 0.6, 0.4, 0.004), 0.04, 0.3)), 0.7, 0.35)
grind = lambda sec: band(noise(sec), 90, 900) * (0.5 + 0.5 * np.abs(band(noise(sec), None, 30) * 14))
S["stone_form"] = reverb(mix((env(grind(0.6), 0.004, 0.45), 0, 1.6), (bones(0.35, 26, 1.2, 180, 900), 0, 0.7), (boom(110, 42, 0.5, 0.35), 0.12, 1.4)), 0.7, 0.25, 2500)
S["stone_form_hit"] = reverb(mix((modes([310, 497, 733], 0.3, 0.12, 0.02), 0, 0.8), (env(band(noise(0.1), 500, 5000), 0.0004, 0.06), 0, 1.3), (bones(0.2, 10, 1.5, 400, 1600), 0.03, 0.5)), 0.5, 0.25)
S["orbit_wards"] = reverb(mix(*[(modes([f, f * 2.01, f * 3.02], 0.7, 0.45, 0.002), 0.11 * i, 0.45) for i, f in enumerate((392, 494, 587))], (swell(sweep(noise(0.6), 500, 2600, 0.4), 0.5), 0, 0.6)), 1.0, 0.4)
S["orbit_wards_hit"] = reverb(mix((modes([660, 1320, 2093, 3140], 0.5, 0.25, 0.012), 0, 0.6), (bones(0.3, 24, 1.6, 1800, 6400), 0.01, 0.4), (env(band(noise(0.15), 1200, 9000), 0.0004, 0.1), 0, 1.0)), 0.7, 0.35)
S["golden_thread"] = reverb(mix((env(sweep(noise(0.35), 1800, 7000, 0.35), 0.002, 0.3), 0, 1.0), (env(tone([500, 1650], 0.3), 0.004, 0.28), 0, 0.25)), 0.6, 0.3, 10000)
S["golden_thread_hit"] = reverb(mix((modes([523, 1046, 1569, 2092], 0.8, 0.5, 0.001), 0, 0.6), (env(sweep(noise(0.4), 500, 2400), 0.05, 0.3), 0.03, 0.7)), 0.8, 0.35)
S["trading_places"] = reverb(mix((swell(sweep(noise(0.28), 3200, 500, 0.6), 0.9), 0, 0.9), (swell(tone([240, 480], 0.28), 0.95), 0, 0.2)), 0.3, 0.2)
clap_ = mix(*[(env(band(noise(0.05), 700, 4500), 0.0003, 0.025), 0.009 * i, g) for i, g in enumerate((0.7, 1.0, 1.4))])
S["trading_places_hit"] = reverb(mix((clap_, 0, 2.2), (env(tone([1400, 350], 0.25), 0.002, 0.2), 0.03, 0.35), (env(tone([350, 1400], 0.25), 0.002, 0.2), 0.03, 0.35)), 1.3, 0.5, 7000)
S["hush"] = reverb(mix((swell(sweep(noise(0.75), 6500, 3000, 0.5), 0.5), 0, 0.9), (swell(tone([110, 82], 0.75), 0.7), 0, 0.3)), 0.5, 0.3, 9000)
S["hush_hit"] = mix((env(sweep(noise(0.9), 3800, 90, 0.8, 0.5), 0.003, 0.8), 0, 1.2), (env(tone([420, 46], 0.9), 0.003, 0.8), 0, 0.9), (env(tone([2800, 2790], 1.5), 0.5, 1.0), 0.35, 0.05))
S["thorn_circle"] = reverb(mix((swell(crackle(0.9, 90, 500, 4200), 0.7), 0, 1.0), (swell(grind(0.9), 0.7), 0, 0.7), (swell(tone([70, 130], 0.9, "saw", 0.05, 13), 0.8), 0, 0.12)), 0.6, 0.25, 3500)
S["thorn_circle_hit"] = reverb(mix((bones(0.4, 30, 1.5, 700, 3200), 0, 0.8), (env(sweep(noise(0.35), 900, 4800, 0.5), 0.003, 0.26), 0, 1.1), (env(crackle(0.4, 120, 900, 7000), 0.001, 0.3), 0, 0.8)), 0.6, 0.25)
S["damocles"] = reverb(mix((swell(modes([1318, 1980, 2637, 3960], 0.9, 1.2, 0.002), 0.4), 0, 0.5), (env(sweep(noise(0.5), 1500, 6500, 0.4), 0.01, 0.4), 0, 0.7), (click(4200, 0.03), 0.5, 1.0)), 1.2, 0.5, 10000)
S["damocles_hit"] = reverb(mix((modes([262, 523, 831, 1245, 1890, 2790], 1.4, 0.9, 0.004), 0, 0.7), (boom(170, 40, 0.6, 0.4), 0, 1.7), (env(band(noise(0.12), 900, 10000), 0.0003, 0.07), 0, 1.5), (bones(0.4, 20, 1.6, 300, 1500), 0.03, 0.4)), 1.1, 0.35, 8000)
S["thousand_hands"] = reverb(mix((swell(moan([165, 196, 247], 0.6, (450, 800, 2300)), 0.85), 0, 0.7), (swell(sweep(noise(0.6), 400, 1500), 0.85), 0, 0.6), (modes([196, 392, 588], 1.0, 0.8, 0.002), 0, 0.4)), 1.0, 0.4)
S["thousand_hands_hit"] = reverb(mix((env(band(noise(0.06), 300, 3200), 0.0004, 0.04), 0, 1.7), (boom(210, 80, 0.18, 0.1), 0, 1.4), (env(sweep(noise(0.12), 1500, 700), 0.01, 0.08), 0, 0.5)), 0.4, 0.25)
S["counterspell"] = reverb(mix((env(tone([1760, 1320], 0.18, "square"), 0.001, 0.12), 0, 0.16), (click(2400, 0.03), 0, 1.2), (click(3600, 0.03), 0.06, 1.0), (env(sweep(noise(0.25), 5000, 1500, 0.4), 0.002, 0.18), 0, 0.7)), 0.5, 0.3)
S["counterspell_hit"] = reverb(mix((modes([880, 1108, 1661, 2489], 0.4, 0.2, 0.02), 0, 0.5), (env(tone([1400, 120], 0.7, "saw"), 0.002, 0.6), 0.03, 0.2), (bones(0.6, 40, 0.8, 1500, 6000), 0.04, 0.35), (env(sweep(noise(0.7), 6000, 260, 0.6), 0.003, 0.55), 0.02, 0.9)), 1.0, 0.45)
S["shadow_swim"] = reverb(mix((env(sweep(noise(0.6), 1100, 110, 0.7), 0.01, 0.5), 0, 1.3), (gurgle(0.4, 8), 0.05, 0.3), (env(tone([190, 48], 0.6), 0.01, 0.5), 0, 0.8)), 0.7, 0.35, 2200)
S["shadow_swim_hit"] = reverb(mix((env(sweep(noise(0.5), 120, 1500, 0.7), 0.01, 0.35), 0, 1.3), (env(tone([48, 260], 0.4), 0.005, 0.32), 0, 0.9), (gurgle(0.3, 9), 0.02, 0.3)), 0.7, 0.35, 3000)
thud = boom(95, 46, 0.25, 0.14)
S["echo_of_pain"] = reverb(mix((thud, 0, 1.3), (thud, 0.2, 0.9), (swell(moan([294, 277], 0.7, (600, 1100, 2600)), 0.4), 0, 0.5), (modes([233, 349, 466], 0.9, 0.7, 0.002), 0, 0.3)), 1.2, 0.5)
_e = mix((env(band(noise(0.1), 500, 6000), 0.0005, 0.06), 0, 1.3), (thud, 0, 1.4), (modes([466, 698], 0.4, 0.25), 0, 0.3))
S["echo_of_pain_hit"] = reverb(mix((_e, 0, 0.35), (_e, 0.14, 0.6), (_e, 0.28, 1.2)), 1.3, 0.45)
S["sympathy"] = reverb(mix((thud, 0, 0.9), (thud, 0.3, 0.9), (env(modes([330, 415, 495, 660], 1.3, 1.0, 0.001), 0.03), 0, 0.5), (env(modes([332, 417, 498], 1.2, 1.0, 0.001), 0.03), 0.15, 0.4)), 1.3, 0.5)
S["sympathy_hit"] = reverb(mix((modes([495, 742, 990], 0.5, 0.3), 0, 0.5), (thud, 0, 1.0)), 0.8, 0.4)
S["upside_down"] = reverb(mix((swell(tone([60, 95], 0.8, "saw", 0.02, 7), 0.8), 0, 0.3), (swell(sweep(noise(0.8), 180, 900, 0.7), 0.8), 0, 1.0), (bones(0.7, 18, 0.7, 300, 1200), 0, 0.4)), 0.8, 0.35, 3000)
S["upside_down_hit"] = reverb(mix((env(tone([70, 640], 1.0, "sine", 0.02, 9), 0.01, 0.9), 0, 0.8), (env(sweep(noise(1.0), 200, 3800, 0.7), 0.02, 0.8), 0, 0.9), (boom(60, 34, 0.7, 0.5), 0, 1.4)), 1.2, 0.45)
pluck = lambda f: env(tone(f, 0.4, "saw"), 0.001, 0.22)
S["puppet_strings"] = reverb(mix(*[(band(pluck(f), 200, 5000), 0.09 * i, 0.4) for i, f in enumerate((587, 554, 440, 415, 294))]), 1.1, 0.45)
S["puppet_strings_hit"] = reverb(mix((band(pluck(294), 150, 4000), 0, 0.8), (band(pluck(415), 150, 4000), 0, 0.6), (env(sweep(noise(0.25), 2500, 7000, 0.3), 0.002, 0.18), 0, 0.8), (bones(0.3, 8, 1, 500, 1400), 0.05, 0.6)), 0.8, 0.35)
S["sanctuary"] = reverb(mix((swell(moan([392, 392], 0.8, (700, 1200, 2800)), 0.8), 0, 0.4), (swell(moan([523, 523], 0.8, (700, 1200, 2800)), 0.8), 0, 0.3)), 1.4, 0.6)
S["sanctuary_hit"] = reverb(mix((modes([262, 524, 786, 1310], 2.0, 1.6, 0.001), 0, 0.7), *[(env(moan([f, f], 1.8, (700, 1250, 2900)), 0.25, 1.3), 0, 0.28) for f in (262, 330, 392, 523)]), 2.0, 0.55, 7000)
snarl = lambda sec, f: band(drive(tone([f, f * 1.25, f * 0.9], sec, "saw", 0.1, 34) + 0.5 * noise(sec), 3), 130, 2600)
S["shadow_hounds"] = reverb(mix((swell(snarl(0.8, 84), 0.6), 0, 0.7), (swell(snarl(0.7, 97), 0.6), 0.2, 0.6), (swell(sweep(noise(0.9), 200, 900), 0.7), 0, 0.6)), 0.9, 0.35, 3500)
S["shadow_hounds_hit"] = reverb(mix((env(snarl(0.3, 150), 0.004, 0.24), 0, 1.0), (click(900, 0.04), 0.07, 1.6), (click(1300, 0.03), 0.1, 1.2)), 0.5, 0.25, 5000)
S["doorways"] = reverb(mix((crackle(1.0, 190, 2500, 11000), 0, 0.9), (env(hum_(330, 1.0, 11), 0.1, 0.9), 0, 0.3), (swell(sweep(noise(1.0), 700, 2600, 0.4), 0.5), 0, 0.7)), 0.9, 0.35, 10000)
S["doorways_hit"] = reverb(mix((env(sweep(noise(0.4), 4000, 500, 0.6), 0.004, 0.32), 0, 1.2), (env(crackle(0.4, 150, 2500, 11000), 0.001, 0.3), 0, 0.8), (env(tone([700, 260], 0.3), 0.004, 0.25), 0, 0.4)), 0.7, 0.35)
S["starfall"] = reverb(mix(*[(env(tone([f * 2, f], 0.7), 0.01, 0.6), 0.1 * i, 0.2) for i, f in enumerate((1568, 1319, 1760, 1175, 1480, 988))], (swell(sweep(noise(1.1), 5000, 900, 0.5), 0.4), 0, 0.5)), 1.6, 0.55, 11000)
S["starfall_hit"] = reverb(mix((modes([1175, 1760, 2349, 3520], 0.6, 0.35, 0.004), 0, 0.4), (boom(190, 58, 0.35, 0.22), 0, 1.3), (env(band(noise(0.2), 900, 9000), 0.0005, 0.12), 0, 1.1)), 0.7, 0.35, 10000)
S["unmaking"] = reverb(mix((swell(tone([220, 880], 1.2, "sine", 0.003, 30), 0.97), 0, 0.4), (swell(tone([223, 893], 1.2), 0.97), 0, 0.4), (swell(sweep(noise(1.2), 400, 9000, 0.4), 0.97), 0, 0.8)), 0.4, 0.2, 12000)
S["unmaking_hit"] = reverb(mix((env(band(noise(1.3), 60, 12000), 0.0004, 0.8), 0, 1.4), (boom(130, 28, 1.3, 0.9), 0, 1.8), (env(tone([3200, 90], 1.1, "saw"), 0.001, 0.8), 0, 0.2), (modes([1046, 1568, 2093, 3136], 1.6, 1.3, 0.001), 0.05, 0.35)), 1.8, 0.45, 11000)
S["inner_sanctum"] = reverb(mix((swell(tone([55, 110], 1.0, "saw", 0.01, 5), 0.9), 0, 0.3), (swell(moan([110, 165], 1.0, (400, 750, 2200)), 0.9), 0, 0.7), (swell(sweep(noise(1.0), 200, 3000, 0.6), 0.95), 0, 0.8)), 1.0, 0.4)
S["inner_sanctum_hit"] = reverb(mix((modes([65, 131, 196, 311, 466, 622], 2.6, 2.2, 0.003), 0, 0.9), (boom(80, 26, 1.4, 1.1), 0, 1.7), (env(sweep(noise(1.6), 5000, 150, 0.7), 0.004, 1.3), 0, 0.8), (env(moan([131, 131], 2.2, (450, 900, 2400)), 0.2, 1.8), 0, 0.5)), 2.4, 0.55, 6000)

# ---- spells that use something up
roar = lambda sec: band(noise(sec), 80, 2400) * (0.7 + 0.3 * np.sin(2 * np.pi * 23 * T(sec)))
_tick = lambda f: mix((modes([f, f * 1.51, f * 2.3], 0.25, 0.1, 0.01), 0, 0.7), (click(f * 2, 0.02), 0, 1.0))
# Whoosh into the hand, a gulp, six clicks up the spine, a rising whine, and then nothing at all for a moment.
S["fire_eater"] = mix((swell(mix((roar(0.5), 0, 1), (crackle(0.5, 120), 0, 0.6)), 0.6), 0, 0.8), (env(crackle(0.7, 90), 0.02, 0.6), 0.35, 0.5),
                      (env(tone([190, 70], 0.2), 0.006, 0.17), 0.95, 1.2), (gurgle(0.14, 4), 0.96, 0.5),
                      *[(_tick(420 + 95 * i), 1.3 + 0.1 * i, 0.4 + 0.07 * i) for i in range(6)],
                      (swell(tone([90, 1250], 0.82, "saw", 0.004, 28), 0.97), 1.17, 0.22), (swell(sweep(noise(0.82), 300, 7500, 0.4), 0.97), 1.17, 0.7))
_burn = 1.5
S["fire_eater_hit"] = reverb(mix((env(band(noise(0.7), 50, 11000), 0.0004, 0.4), 0, 1.8), (boom(150, 26, 1.1, 0.8), 0, 2.2), (env(roar(_burn), 0.02, 1.3), 0, 1.4),
                                 (env(tone([1500, 1180], _burn, "saw", 0.012, 31), 0.01, 1.2), 0, 0.22), (env(tone([752, 590], _burn, "square", 0.012, 31), 0.01, 1.2), 0, 0.12), (env(crackle(_burn, 200, 2000, 11000), 0.02, 1.2), 0, 0.6)), 1.3, 0.35, 10000)
S["salt_circle"] = mix((env(band(noise(0.55), 3500, 12000) * (0.6 + 0.4 * np.abs(np.sin(2 * np.pi * 14 * T(0.55)))), 0.03, 0.45), 0, 1.0), (crackle(0.5, 260, 4000, 12000), 0, 0.5))
S["salt_circle_hit"] = reverb(mix((modes([1976, 2637, 3951], 0.5, 0.3, 0.002), 0, 0.5), (env(band(noise(0.2), 2500, 11000), 0.0005, 0.13), 0, 1.1), (boom(180, 80, 0.25, 0.15), 0, 0.9)), 0.8, 0.4, 11000)
_pop = mix((env(tone([240, 720], 0.05), 0.001, 0.045), 0, 1.4), (click(900, 0.04), 0, 1.4))
S["bottled_spell"] = reverb(mix((_pop, 0, 1.2), (swell(hum_(520, 0.5, 7), 0.4), 0.05, 0.25)), 0.5, 0.35)
S["bottled_spell_hit"] = reverb(mix((swell(sweep(noise(0.32), 700, 6500, 0.4), 0.9), 0, 1.3), (swell(tone([200, 1500], 0.32), 0.92), 0, 0.5), (_pop, 0.32, 1.6), (modes([1245, 1868, 2794], 0.7, 0.45, 0.003), 0.34, 0.5), (gurgle(0.5, 9), 0.4, 0.4)), 0.8, 0.4)
S["true_name"] = reverb(mix((swell(moan([196, 185, 208, 175], 0.9, (420, 1500, 2600)), 0.8), 0, 0.9), (swell(band(noise(0.9), 2500, 8000), 0.7), 0, 0.25), (env(band(noise(0.12), 1500, 7000), 0.004, 0.09), 0.05, 0.5)), 0.8, 0.4)
S["true_name_hit"] = reverb(mix((env(moan([98, 98], 1.1, (560, 950, 2500)), 0.006, 0.8), 0, 1.4), (env(moan([147, 146], 1.1, (560, 950, 2500)), 0.006, 0.7), 0, 0.8), (boom(110, 36, 0.8, 0.55), 0, 1.8), (modes([196, 294, 588], 1.3, 0.9, 0.002), 0, 0.4)), 1.8, 0.5, 5000)
S["last_candle"] = reverb(mix((env(band(noise(0.25), 1800, 9000), 0.004, 0.16), 0, 1.1), (env(roar(0.5), 0.05, 0.35), 0.1, 0.5), (modes([523, 784, 1046], 1.0, 0.8, 0.001), 0.25, 0.4)), 1.0, 0.45)
S["last_candle_hit"] = reverb(mix((env(sweep(noise(0.4), 4500, 600, 0.6), 0.004, 0.3), 0, 1.2), (gurgle(0.3, 7), 0.05, 0.5), (modes([392, 523], 0.7, 0.5, 0.002), 0, 0.4)), 0.8, 0.4)
S["wings_of_wax"] = reverb(mix((flaps(6, 0.3), 0, 0.8), (swell(sweep(noise(0.35), 900, 3800, 0.5), 0.8), 0, 0.8)), 0.4, 0.25)
S["wings_of_wax_hit"] = reverb(mix((flaps(2, 0.34), 0, 1.8), (env(sweep(noise(0.6), 260, 1900, 0.7), 0.02, 0.45), 0, 1.3), (boom(100, 55, 0.35, 0.22), 0, 0.9)), 0.8, 0.3, 5000)
_ring = lambda f, sec: modes([f, f * 1.48, f * 2.31, f * 3.1], sec, sec * 0.7, 0.003)
S["bad_penny"] = reverb(mix((_ring(3100, 0.6), 0, 0.7), (click(3000, 0.02), 0, 1.0), (env(_ring(3150, 0.4) * (0.5 + 0.5 * np.sin(2 * np.pi * 26 * T(0.4))), 0.01, 0.35), 0.03, 0.4), (env(sweep(noise(0.15), 2000, 8000, 0.4), 0.002, 0.1), 0.34, 1.0)), 0.5, 0.3, 12000)
S["bad_penny_hit"] = reverb(mix((_ring(2600, 0.8), 0, 0.8), (env(band(noise(0.06), 1500, 12000), 0.0003, 0.03), 0, 1.4), (env(tone([5200, 2400], 0.2), 0.001, 0.14), 0, 0.2)), 0.7, 0.35, 12000)
S["spilt_ink"] = mix((gurgle(0.4, 16), 0, 0.9), (env(band(noise(0.3), 200, 1600), 0.01, 0.22), 0.1, 1.0), (env(tone([260, 90], 0.15), 0.003, 0.12), 0.3, 0.9))
S["spilt_ink_hit"] = reverb(mix((env(band(noise(0.45), 250, 5200), 0.001, 0.24), 0, 1.6), (gurgle(0.5, 18), 0.02, 0.7), (boom(150, 60, 0.25, 0.14), 0, 1.2)), 0.5, 0.25, 4500)

S["living_flame"] = mix((swell(roar(0.9), 0.95), 0, 0.9), (swell(crackle(0.9, 160), 0.9), 0, 0.7), (swell(tone([60, 240], 0.9, "saw", 0.01, 9), 0.95), 0, 0.3), (thud, 0.1, 0.9), (thud, 0.42, 1.0), (thud, 0.68, 1.2))
S["living_flame_hit"] = reverb(mix((boom(150, 28, 1.2, 0.8), 0, 2.2), (env(roar(1.6), 0.004, 1.2), 0, 1.6), (env(tone([420, 1500, 900], 1.2, "saw", 0.03, 15), 0.02, 0.9), 0, 0.14), (env(crackle(1.6, 170), 0.01, 1.3), 0, 0.7)), 1.3, 0.35, 9000)
S["lights_out"] = reverb(mix((swell(band(noise(0.9), 60, 600), 0.95), 0, 1.2), (swell(moan([140, 117], 0.9, (420, 800, 2200)), 0.9), 0, 0.5), *[(env(tone([2400, 2380], 0.05, "square"), 0.001, 0.04), t, 0.12) for t in (0.12, 0.2, 0.42, 0.47, 0.7)]), 1.0, 0.45, 5000)
S["lights_out_hit"] = reverb(mix((click(1800, 0.05), 0, 1.6), (env(sweep(noise(1.4), 5000, 60, 0.9, 0.4), 0.002, 1.1), 0.02, 1.4), (env(tone([300, 32], 1.4), 0.003, 1.2), 0.02, 1.4), (env(moan([98, 92], 1.6, (380, 700, 2000)), 0.2, 1.2), 0.1, 0.5)), 1.9, 0.55, 3500)
_ratchet = [(env(modes([1500 - 60 * i, 2300 - 70 * i], 0.12, 0.05, 0.004), 0.0006), 0.07 * i, 0.5) for i in range(11)]
S["stolen_hour"] = reverb(mix(*_ratchet, (swell(tone([880, 220], 0.9, "sine", 0.004, 12), 0.8), 0, 0.25), (swell(sweep(noise(0.9), 6000, 700, 0.4), 0.7), 0, 0.5)), 0.7, 0.35, 10000)
S["stolen_hour_hit"] = reverb(mix((modes([392, 587, 880, 1319, 1760], 2.2, 1.6, 0.002), 0, 0.9), (boom(100, 40, 0.8, 0.5), 0, 1.4), *[(env(modes([2100, 3150], 0.1, 0.05), 0.0005), 0.25 + 0.14 * i, 0.45) for i in range(8)], (env(sweep(noise(1.2), 300, 5000, 0.5), 0.02, 0.9), 0, 0.6)), 1.6, 0.45, 10000)
_flick = lambda: env(band(noise(0.045), 1600, 9000), 0.0006, 0.028)
S["full_deck"] = mix(*[(_flick(), 0.032 * i, rng.uniform(0.5, 1.0)) for i in range(24)], (env(band(noise(0.2), 700, 4000), 0.01, 0.1), 0.74, 0.8))
S["full_deck_hit"] = reverb(mix(*[(_flick(), 0.022 * i, rng.uniform(0.6, 1.1)) for i in range(21)], (env(sweep(noise(0.6), 800, 5200, 0.5), 0.01, 0.45), 0, 1.0), (modes([659, 988, 1319], 0.9, 0.6, 0.001), 0.1, 0.35)), 0.8, 0.35, 11000)
_push = 3.6
_grind = lambda sec: drive(band(noise(sec), 120, 3200) * (0.6 + 0.4 * np.sin(2 * np.pi * 31 * T(sec))), 1.6)
S["clash"] = mix((boom(170, 34, 0.9, 0.6), 0, 2.0), (env(band(noise(0.4), 300, 11000), 0.0004, 0.2), 0, 1.4), (swell(_grind(_push), 0.92), 0.05, 0.8), (swell(tone([70, 190], _push, "saw", 0.02, 17), 0.95), 0, 0.3), (swell(tone([420, 1180], _push, "saw", 0.01, 27), 0.97), 0, 0.12), (swell(crackle(_push, 150, 1500, 11000), 0.9), 0.05, 0.6))
S["clash_win"] = reverb(mix((boom(190, 24, 1.5, 1.0), 0, 2.4), (env(band(noise(1.4), 50, 11000), 0.0004, 0.7), 0, 1.7), (env(tone([1700, 90], 0.9, "saw"), 0.001, 0.6), 0, 0.22), (bones(1.0, 50, 1.0, 150, 1400), 0.08, 0.6)), 1.8, 0.4, 9000)

# ---- Mythics and the ritual
choir = lambda fs, sec, v=(500, 950, 2500): mix(*[(moan([f, f * 1.004], sec, v), 0, 1 / len(fs) ** 0.5) for f in fs])
S["worldsplitter"] = reverb(mix((swell(tone([55, 220], 1.5, "saw", 0.01, 6), 0.9), 0, 0.3), (swell(choir([147, 220, 294, 440], 1.5), 0.9), 0, 0.5), (swell(sweep(noise(1.5), 400, 7000, 0.5), 0.95), 0, 0.7), (modes([880, 1320, 2640], 1.5, 1.4, 0.001), 0.1, 0.25)), 1.4, 0.45, 9000)
S["worldsplitter_hit"] = reverb(mix((boom(150, 24, 1.8, 1.2), 0, 2.2), (env(band(noise(1.6), 50, 9000), 0.0005, 0.9), 0, 1.5), (modes([196, 392, 587, 1174, 2349], 2.2, 1.6, 0.002), 0, 0.5), (bones(1.2, 60, 1.0, 120, 1200), 0.08, 0.7), (env(sweep(noise(0.3), 9000, 800, 0.4), 0.001, 0.2), 0, 1.0)), 2.0, 0.4, 9000)
horn = lambda f, sec: band(drive(tone([f * 0.97, f, f], sec, "saw", 0.006, 5) + 0.4 * tone([f * 1.5, f * 1.5], sec, "saw", 0.006, 5), 2.2), 90, 1700)
S["wild_hunt"] = reverb(mix((swell(horn(147, 0.55), 0.3), 0, 0.6), (swell(horn(196, 1.1), 0.35), 0.42, 0.9), (swell(sweep(noise(1.4), 200, 900), 0.8), 0, 0.5)), 2.2, 0.55, 4000)
gallop = mix(*[(env(band(noise(0.07), 90, 1400), 0.001, 0.05), 0.31 * k + o, g) for k in range(3) for o, g in ((0, 1.2), (0.09, 0.9), (0.17, 1.4))])
S["wild_hunt_hit"] = reverb(mix((gallop, 0, 1.1), (boom(140, 50, 0.4, 0.25), 0, 1.5), (env(modes([1320, 2210], 0.4, 0.2, 0.01), 0.002), 0, 0.3), (env(moan([420, 260], 0.6, (700, 1300, 2700)), 0.03, 0.5), 0, 0.4)), 1.0, 0.35, 5000)
toll = lambda f, sec, d: modes([f, f * 2.0, f * 2.4, f * 3.0, f * 4.5, f * 5.33, f * 6.7], sec, d, 0.0015)
S["death_knell"] = reverb(mix((swell(toll(110, 1.0, 1.4), 0.9), 0, 0.5), (crackle(0.8, 30, 200, 1500), 0.1, 0.3), (swell(choir([82, 123], 1.0, (380, 700, 2100)), 0.9), 0, 0.6)), 1.6, 0.5, 4000)
S["death_knell_hit"] = reverb(mix((toll(98, 3.0, 2.4), 0, 1.4), (boom(70, 38, 0.9, 0.6), 0, 1.5), (env(band(noise(0.08), 300, 4000), 0.0005, 0.04), 0, 1.0)), 2.6, 0.5, 5000)
S["colossus"] = reverb(mix((swell(tone([38, 62], 1.3, "saw", 0.01, 4), 0.85), 0, 0.45), (swell(grind(1.3), 0.8), 0, 1.4), (swell(choir([62, 93, 124], 1.3, (350, 650, 2000)), 0.85), 0, 1.0), (boom(60, 30, 0.8, 0.5), 0.95, 1.6)), 1.4, 0.4, 3000)
S["colossus_hit"] = reverb(mix((boom(120, 26, 1.1, 0.8), 0, 2.2), (env(grind(0.8), 0.001, 0.5), 0, 1.6), (bones(0.7, 36, 1.2, 150, 1400), 0.03, 0.6)), 1.0, 0.3, 3500)
S["standstill"] = reverb(mix(*[(click(2600 if k % 2 else 1900, 0.03), 1.15 * (1 - (1 - k / 11) ** 0.6), 0.9) for k in range(11)], (swell(crackle(1.1, 400, 3000, 11000), 0.6), 0, 0.35), (swell(tone([440, 220], 1.1), 0.7), 0, 0.2)), 0.8, 0.35, 10000)
S["standstill_hit"] = mix((boom(90, 24, 1.0, 0.7), 0, 1.6), (env(sweep(noise(1.2), 6000, 70, 0.7, 0.4), 0.002, 1.0), 0, 1.3), (env(tone([330, 30], 1.2, "saw"), 0.002, 1.0), 0, 0.3), (click(1400, 0.05), 0, 1.6), (click(1400, 0.05), 1.7, 0.5))
S["heavenfall"] = reverb(mix((swell(tone([33, 70], 1.7, "saw", 0.02, 5), 0.92), 0, 0.5), (swell(grind(1.7), 0.92), 0, 1.0), (swell(choir([98, 147, 196], 1.7, (420, 800, 2300)), 0.9), 0, 0.7), *[(env(crackle(0.16, 220, 900, 8000), 0.0005, 0.09), 1.6 * (1 - (1 - k / 9) ** 1.7), 0.5 + 0.09 * k) for k in range(9)], (boom(120, 26, 1.2, 0.8), 1.58, 2.4), (env(band(noise(0.8), 300, 9000), 0.0005, 0.35), 1.58, 1.4)), 2.2, 0.5, 6000)
S["heavenfall_hit"] = reverb(mix((swell(sweep(noise(0.35), 2600, 300, 0.6), 0.97), 0, 0.7), (boom(140, 23, 1.8, 1.2), 0.3, 2.4), (env(band(noise(1.8), 40, 7000), 0.0005, 0.8), 0.3, 1.5), (env(grind(1.4), 0.002, 0.9), 0.32, 1.1), (bones(1.4, 70, 1.1, 110, 1300), 0.42, 0.7)), 1.8, 0.42, 4500)
S["ritual_chant"] = reverb(mix((swell(choir([73, 110, 147], 2.6, (400, 800, 2300)), 0.3), 0, 1.0), (swell(choir([82, 123, 165], 2.4, (520, 900, 2400)), 0.4), 1.6, 0.8), (swell(tone([37, 55], 3.6), 0.4), 0, 0.5), (thud, 0.4, 1.2), (thud, 1.6, 1.2), (thud, 2.8, 1.3)), 2.6, 0.55, 5000)
S["ritual_offering"] = reverb(mix((env(sweep(noise(0.9), 300, 5000, 0.5), 0.02, 0.7), 0, 1.0), (modes([294, 588, 882, 1470], 1.5, 1.1, 0.002), 0, 0.6), (boom(110, 45, 0.6, 0.4), 0.02, 1.2)), 1.6, 0.5)
S["ritual_warning"] = reverb(mix((swell(tone([130, 520], 1.15, "saw", 0.03, 15), 0.95), 0, 0.3), (swell(crackle(1.15, 200, 800, 7000), 0.95), 0, 0.8), (swell(sweep(noise(1.15), 300, 4500, 0.5), 0.95), 0, 0.7)), 0.4, 0.25)
S["ritual_binding"] = reverb(mix((swell(choir([110, 165, 220, 330], 3.8), 0.9), 0, 1.0), (swell(tone([45, 180], 3.8, "saw", 0.01, 6), 0.92), 0, 0.35), (swell(sweep(noise(3.8), 150, 8000, 0.5), 0.95), 0, 0.9), *[(thud, 3.6 * (1 - (1 - k / 14) ** 0.55), 1.1) for k in range(14)]), 1.0, 0.45, 9000)
S["ritual_done"] = reverb(mix((boom(130, 24, 2.0, 1.4), 0, 2.2), (env(band(noise(1.5), 60, 11000), 0.0005, 0.7), 0, 1.4), (modes([131, 262, 392, 523, 784, 1046, 1568], 3.4, 2.8, 0.0015), 0.02, 0.9), (env(choir([262, 330, 392, 523], 3.0, (700, 1250, 2900)), 0.1, 2.4), 0.05, 0.8)), 3.0, 0.5, 9000)
S["ritual_fail"] = reverb(mix((boom(140, 26, 1.4, 1.0), 0, 2.0), (env(tone([620, 40], 1.4, "saw", 0.04, 13), 0.003, 1.1), 0, 0.35), (env(sweep(noise(1.4), 7000, 120, 0.6), 0.002, 1.0), 0, 1.2), (bones(1.0, 50, 0.9, 600, 5000), 0.03, 0.5)), 1.8, 0.45, 6000)

S["strike_swing"] = mix((env(sweep(noise(0.22), 900, 3800, 0.6), 0.02, 0.18), 0, 1.0), (env(tone([420, 240], 0.2), 0.01, 0.15), 0, 0.15))
S["strike_hit"] = reverb(mix((boom(230, 70, 0.22, 0.13), 0, 1.6), (env(band(noise(0.15), 700, 6000), 0.0005, 0.07), 0, 1.3), (modes([660, 990, 1485], 0.35, 0.2, 0.004), 0, 0.3)), 0.3, 0.2)
S["strike_heavy"] = reverb(mix((boom(190, 42, 0.5, 0.32), 0, 1.9), (env(band(noise(0.3), 400, 8000), 0.0005, 0.14), 0, 1.4), (modes([330, 495, 742, 1485], 0.8, 0.5, 0.003), 0, 0.45)), 0.7, 0.32)
S["strike_guard"] = reverb(mix((modes([520, 1130, 1870, 2950], 0.5, 0.28, 0.006), 0, 0.9), (boom(260, 110, 0.15, 0.08), 0, 1.0), (env(band(noise(0.08), 2000, 9000), 0.0005, 0.04), 0, 0.8)), 0.4, 0.25)
S["breaker"] = reverb(mix((swell(sweep(noise(0.16), 400, 7000, 0.5), 0.95), 0, 0.8), (boom(170, 28, 1.2, 0.8), 0.14, 2.1), (env(band(noise(0.9), 120, 11000), 0.0005, 0.45), 0.14, 1.4), (modes([294, 440, 587, 880, 1175], 1.6, 1.2, 0.002), 0.14, 0.8)), 1.3, 0.4, 9000)

# ---- Noctharoth. Everything about it is too low, too long, or more than one voice.
throat = lambda f, sec: drive(mix(*[(moan([f * k, f * k * 0.82, f * k * 0.6], sec, (260 * k ** 0.3, 620, 1900)), 0, g) for k, g in ((1, 1), (1.02, 0.9), (1.5, 0.6), (2.03, 0.5), (0.5, 0.9))]), 2.4)
S["god_rise"] = reverb(mix((swell(grind(3.2), 0.75), 0, 1.3), (swell(tone([22, 48], 3.2, "saw", 0.02, 3), 0.85), 0, 0.7), (swell(choir([55, 58, 82], 3.2, (300, 560, 1800)), 0.8), 0, 1.0), (swell(sweep(noise(3.2), 90, 700, 0.6), 0.9), 0, 0.7), (boom(70, 20, 1.6, 1.1), 2.6, 2.2)), 3.0, 0.55, 3000)
S["god_roar"] = reverb(mix((env(throat(74, 2.8), 0.12, 2.6), 0, 1.5), (env(tone([31, 24], 2.8, "saw", 0.03, 9), 0.05, 2.4), 0, 0.9), (env(band(noise(2.4), 60, 2600), 0.05, 1.7), 0, 1.0), (boom(90, 20, 1.8, 1.3), 0, 2.0), (env(moan([620, 380], 2.2, (900, 1700, 3300)), 0.2, 1.6), 0.15, 0.35)), 3.0, 0.5, 4500)
S["god_whisper"] = reverb(mix(*[(swell(band(noise(d), f, f * 2.3) * (0.55 + 0.45 * np.sin(2 * np.pi * r * T(d) + f)), 0.4), o, 0.7) for f, d, r, o in ((900, 1.1, 9, 0), (1500, 0.9, 13, 0.35), (700, 1.4, 7, 0.6), (2100, 0.8, 11, 1.1))], (swell(choir([49, 52], 2.4, (300, 600, 1700)), 0.5), 0, 0.8)), 2.6, 0.6, 5000)
S["god_limb"] = reverb(mix((boom(130, 34, 0.7, 0.45), 0, 1.9), (env(sweep(noise(0.6), 300, 1800, 0.5), 0.01, 0.4), 0, 1.0), (env(tone([90, 210, 120], 0.6, "saw", 0.08, 21), 0.01, 0.4), 0, 0.35), (bones(0.5, 26, 0.8, 120, 900), 0.02, 0.6)), 0.8, 0.3, 3000)
S["god_gaze"] = reverb(mix((swell(tone([60, 480], 1.7, "saw", 0.01, 17), 0.97), 0, 0.35), (swell(choir([233, 247, 349], 1.7, (700, 1200, 2700)), 0.96), 0, 0.8), (env(tone([41, 40], 4.2, "saw", 0.02, 11), 0.05, 5), 1.7, 0.8), (env(band(noise(4.2), 200, 5200), 0.03, 5), 1.7, 0.7), (env(tone([247, 233], 4.2, "square", 0.03, 23), 0.03, 5), 1.7, 0.12), (boom(110, 26, 1.0, 0.7), 1.68, 1.8)), 1.8, 0.4, 7000)
S["god_inhale"] = reverb(mix((swell(sweep(noise(3.3), 2600, 160, 0.7), 0.95), 0, 1.6), (swell(tone([120, 28], 3.3, "saw", 0.03, 6), 0.95), 0, 0.5), (swell(throat(52, 3.3), 0.95), 0, 0.7)), 1.6, 0.45, 5000)
S["god_snap"] = reverb(mix((boom(150, 24, 1.2, 0.8), 0, 2.4), (bones(0.9, 90, 1.2, 300, 3000), 0, 1.1), (env(band(noise(0.25), 300, 9000), 0.0005, 0.1), 0, 1.8), (env(throat(60, 0.9), 0.01, 0.6), 0.05, 0.6)), 1.6, 0.4, 6000)
S["god_devour"] = reverb(mix((swell(sweep(noise(0.7), 5000, 60, 0.7), 0.95), 0, 1.0), (boom(80, 17, 2.4, 1.8), 0.45, 2.6), (env(choir([37, 55, 58, 110], 2.6, (280, 520, 1700)), 0.02, 2.2), 0.45, 1.3), (env(band(noise(2.2), 25, 900), 0.002, 1.5), 0.45, 1.5)), 3.4, 0.6, 2600)
S["god_hurt"] = reverb(mix((env(throat(118, 1.6), 0.02, 1.2), 0, 1.4), (boom(170, 30, 1.0, 0.7), 0, 1.8), (bones(1.0, 40, 1.1, 200, 2200), 0.02, 0.7), (modes([392, 523, 784, 1175], 1.6, 1.2, 0.004), 0, 0.5)), 2.0, 0.45, 6000)
S["god_death"] = reverb(mix((env(throat(96, 5.0), 0.1, 6), 0, 1.2), (swell(tone([28, 180], 5.2, "saw", 0.02, 7), 0.98), 0, 0.5), (swell(choir([110, 165, 220, 277, 330], 5.2), 0.97), 0, 1.1), (swell(sweep(noise(5.2), 100, 9000, 0.6), 0.98), 0, 1.0), (boom(140, 18, 3.0, 2.2), 5.2, 3.0), (env(band(noise(2.6), 40, 12000), 0.0005, 1.4), 5.2, 1.8), (modes([262, 330, 392, 523, 659, 784, 1046, 1318, 1568], 4.4, 3.6, 0.0015), 5.22, 1.1)), 4.0, 0.5, 9000)

# ---- And its own spells. All of them are something ordinary, happening backwards or underneath.
backwards = lambda x: x[::-1].copy()
S["dark_cast"] = reverb(mix((backwards(env(choir([110, 117, 165], 1.1, (340, 700, 2000)), 0.01, 0.8)), 0, 1.0), (swell(tone([44, 70], 1.1, "saw", 0.02, 7), 0.9), 0, 0.5), (boom(90, 30, 0.7, 0.4), 0.95, 1.5)), 1.6, 0.5, 3500)
S["dark_rend"] = reverb(mix((env(sweep(noise(0.9), 9000, 250, 0.45), 0.001, 0.5), 0, 1.5), (env(tone([900, 60], 0.8, "saw", 0.05, 31), 0.001, 0.45), 0, 0.5), (crackle(0.8, 160, 600, 7000), 0.03, 0.8), (boom(130, 28, 0.9, 0.6), 0.02, 1.8)), 1.4, 0.4, 7000)
S["dark_stitch"] = reverb(mix((env(tone([2600, 900], 0.35), 0.001, 0.22), 0, 0.5), (click(3200, 0.03), 0.3, 1.6), (boom(200, 60, 0.35, 0.2), 0.3, 1.6), (env(modes([1480, 2217, 3320], 0.9, 0.7, 0.01), 0.001), 0.3, 0.4), (env(tone([180, 140], 0.7, "saw", 0.06, 26), 0.01, 0.5), 0.34, 0.35)), 1.0, 0.4, 8000)
S["dark_shut"] = reverb(mix((backwards(env(band(noise(0.5), 80, 3000), 0.001, 0.3)), 0, 1.2), (boom(120, 22, 1.4, 1.0), 0.48, 2.5), (env(choir([55, 82], 1.4, (300, 560, 1700)), 0.01, 1.0), 0.48, 0.9)), 1.8, 0.45, 3000)
S["dark_stars"] = reverb(mix(*[(modes([f, f * 1.5, f * 2.02], 0.9, 0.8, 0.004), 0.13 * i, 0.45) for i, f in enumerate((523, 494, 370, 349, 262))], (swell(tone([60, 190], 1.4, "saw", 0.01, 9), 0.95), 0.1, 0.35)), 2.0, 0.55, 9000)
S["dark_shade"] = reverb(mix((backwards(env(moan([210, 330], 1.0, (500, 1000, 2600)), 0.02, 0.8)), 0, 1.0), (swell(band(noise(1.0), 700, 2600) * (0.5 + 0.5 * np.sin(2 * np.pi * 11 * T(1.0))), 0.6), 0, 0.7), (boom(80, 40, 0.5, 0.3), 0.9, 1.0)), 1.6, 0.55, 4500)
S["dark_bolt"] = reverb(mix((env(tone([760, 130], 0.4, "saw", 0.04, 25), 0.002, 0.25), 0, 0.5), (env(sweep(noise(0.4), 3800, 500, 0.5), 0.002, 0.25), 0, 1.0), (boom(210, 60, 0.3, 0.16), 0, 1.0)), 0.7, 0.35, 6000)
S["dark_sink"] = reverb(mix((env(sweep(noise(1.4), 1500, 70, 0.6), 0.02, 1.1), 0, 1.2), (env(tone([170, 26], 1.4, "saw", 0.03, 5), 0.01, 1.1), 0, 0.6), *[(env(tone([240 + 90 * k, 90], 0.14), 0.004, 0.09), 0.2 + 0.13 * k, 0.5) for k in range(6)]), 1.4, 0.45, 2600)
S["dark_veil"] = reverb(mix((backwards(env(band(noise(1.5), 200, 6000), 0.001, 1.0)), 0, 1.0), (swell(choir([98, 147, 233], 2.2, (420, 780, 2300)), 0.6), 0.2, 1.0), (env(tone([52, 50], 2.2, "saw", 0.02, 4), 0.2, 2), 0.2, 0.5)), 2.0, 0.55, 4500)
S["dark_eye"] = reverb(mix((swell(choir([311, 330, 466], 2.0, (800, 1300, 3000)), 0.97), 0, 0.9), (swell(tone([80, 900], 2.0, "saw", 0.01, 21), 0.98), 0, 0.3), *[(boom(100, 45, 0.22, 0.12), 2.0 * (1 - (1 - k / 11) ** 0.6), 0.8 + 0.07 * k) for k in range(11)]), 1.2, 0.45, 8000)
S["dark_eye_open"] = reverb(mix((boom(170, 24, 1.4, 1.0), 0, 2.2), (env(modes([622, 933, 1244, 1865, 2489], 2.0, 1.7, 0.012), 0.001), 0, 0.9), (env(moan([700, 820], 1.5, (1100, 1900, 3600)), 0.005, 1.1), 0, 0.8), (env(band(noise(1.0), 400, 11000), 0.0005, 0.4), 0, 1.1)), 2.4, 0.5, 11000)
S["dark_sun"] = reverb(mix((swell(tone([24, 66], 4.6, "saw", 0.02, 4), 0.97), 0, 0.9), (swell(grind(4.6), 0.96), 0, 1.1), (swell(choir([65, 98, 131, 139], 4.6, (330, 640, 2000)), 0.95), 0, 1.0), (swell(sweep(noise(4.6), 80, 2400, 0.6), 0.98), 0, 0.8)), 2.4, 0.5, 4000)
S["dark_sun_land"] = reverb(mix((boom(150, 16, 3.2, 2.4), 0, 3.0), (env(band(noise(2.8), 25, 7000), 0.0005, 1.5), 0, 1.9), (env(grind(2.4), 0.002, 1.7), 0.03, 1.4), (bones(2.2, 90, 1.2, 80, 1400), 0.1, 0.9), (env(choir([41, 62, 65], 2.8, (280, 520, 1600)), 0.02, 2.2), 0, 1.2)), 3.4, 0.55, 4000)



S["hell_chant"] = reverb(mix((swell(choir([55, 58, 82], 3.4, (360, 700, 2100)), 0.35), 0, 1.3), (swell(choir([49, 65, 69], 3.0, (420, 760, 2200)), 0.4), 2.2, 1.1), (swell(tone([27, 41], 5.0, "saw", 0.01, 3), 0.5), 0, 0.35), (boom(70, 24, 1.4, 1.0), 0.1, 2.0), (boom(64, 22, 1.4, 1.0), 2.4, 2.0), (swell(roar(4.5), 0.6), 0, 0.35)), 2.8, 0.55, 3500)
S["hell_whisper"] = reverb(mix(*[(env(band(noise(0.22), 1200 + 500 * (i % 3), 7000), 0.03, 0.16), 0.15 * i, rng.uniform(0.4, 0.9)) for i in range(6)], (swell(moan([82, 78], 1.1, (380, 720, 2200)), 0.6), 0, 0.5)), 1.0, 0.5, 6000)
S["hell_claim"] = reverb(mix((boom(120, 20, 1.8, 1.2), 0, 2.6), (env(moan([62, 58, 87], 1.8, (420, 800, 2300)), 0.02, 1.4), 0, 1.4), (env(roar(1.6), 0.01, 1.2), 0, 0.9), (modes([98, 147, 156, 233], 2.4, 1.8, 0.004), 0.05, 0.5)), 2.2, 0.5, 4500)
S["blood_draw"] = mix((env(sweep(noise(0.4), 5200, 1800, 0.4), 0.002, 0.2), 0, 1.0), *[(env(band(noise(0.06), 300, 1500), 0.001, 0.05), 0.3 + 0.13 * i + rng.uniform(0, 0.05), rng.uniform(0.6, 1.2)) for i in range(6)])
_tear = lambda: mix((env(sweep(noise(0.5), 700, 5200, 0.7, 0.6), 0.004, 0.34), 0, 1.2), (crackle(0.4, 160, 800, 5000), 0, 0.7))
S["flay"] = mix((swell(sweep(noise(0.75), 300, 1500, 0.6), 0.9), 0, 0.8), (swell(moan([110, 104], 0.75, (500, 900, 2400)), 0.9), 0, 0.5))
S["flay_hit"] = reverb(mix((_tear(), 0, 1.4), (env(moan([330, 262, 196], 1.2, (700, 1200, 2700)), 0.02, 0.9), 0.08, 0.9), (boom(130, 40, 0.6, 0.4), 0, 1.4)), 1.4, 0.45)
_heart = lambda: mix((boom(90, 42, 0.2, 0.12), 0, 1.0), (boom(76, 36, 0.24, 0.14), 0.17, 0.8))
S["blood_puppet"] = mix((_heart(), 0, 1.6), (_heart(), 0.42, 2.0), (swell(sweep(noise(0.8), 200, 900, 0.6), 0.9), 0, 0.6), (band(pluck(220), 150, 3000), 0.6, 0.6))
S["blood_puppet_hit"] = reverb(mix((env(band(noise(0.5), 200, 1600), 0.002, 0.3), 0, 1.4), (bones(0.5, 9, 1, 500, 1500), 0, 0.8), (boom(140, 34, 0.7, 0.45), 0, 1.8), (band(pluck(147), 120, 3000), 0, 0.9)), 0.9, 0.3)
S["black_mass"] = reverb(mix((swell(choir([65, 69, 98], 1.1, (380, 740, 2200)), 0.8), 0, 1.0), (swell(tone([33, 49], 1.1, "saw", 0.01, 3), 0.8), 0, 0.4)), 1.5, 0.5, 3500)
S["black_mass_hit"] = reverb(mix((boom(80, 24, 1.3, 0.9), 0, 2.2), (env(moan([73, 69, 110], 1.6, (360, 700, 2100)), 0.05, 1.3), 0, 1.1), (bones(1.0, 12, 1, 400, 1400), 0.2, 0.7), (modes([82, 131, 139], 2.0, 1.5, 0.004), 0, 0.5)), 1.9, 0.5, 4000)
S["devour"] = mix((env(roar(0.8), 0.03, 0.6), 0, 1.0), (swell(sweep(noise(0.8), 4000, 400, 0.6), 0.5), 0, 1.0), (env(moan([92, 70], 0.8, (700, 1100, 2400)), 0.02, 0.6), 0, 0.8))
S["devour_hit"] = reverb(mix((click(900, 0.05), 0, 1.6), (bones(0.35, 8, 1, 300, 1100), 0, 1.4), (boom(150, 36, 0.6, 0.35), 0, 2.0), (env(band(noise(0.4), 120, 900), 0.02, 0.3), 0.12, 1.2)), 0.6, 0.25)
S["last_rites"] = reverb(mix((swell(choir([98, 147, 196], 1.5, (400, 850, 2400)), 0.6), 0, 0.9), *[(env(band(noise(0.1), 1500, 6000), 0.004, 0.08), 0.2 * i, 0.5) for i in range(5)]), 1.6, 0.5, 5000)
S["last_rites_hit"] = reverb(mix((modes([110, 165, 262, 277, 440, 660], 3.2, 2.4, 0.003), 0, 1.5), (modes([110, 165, 262, 277], 2.4, 1.9, 0.003), 0.55, 1.0), (boom(90, 34, 0.9, 0.6), 0, 1.3)), 2.6, 0.5, 5500)


_clank = lambda n, s, lo=420, hi=1500: mix(*[(modes([rng.uniform(lo, hi) * k for k in (1, 1.52, 2.77, 4.1)], 0.3, 0.14, 0.02), rng.uniform(0, s) if i else 0, rng.uniform(0.25, 0.9)) for i in range(n)])
S["hell_drag"] = reverb(mix((boom(90, 22, 1.6, 1.2), 0, 2.2), (swell(choir([49, 52, 73, 78], 4.0, (380, 740, 2200)), 0.85), 0, 1.2), (swell(grind(4.0), 0.9), 0, 0.9), *[(env(moan([rng.uniform(70, 150), rng.uniform(50, 90)], 0.9, (500, 950, 2500)), 0.05, 0.7), 0.3 + 0.42 * i, 0.6) for i in range(8)], (_clank(30, 3.4), 0.3, 0.35), (boom(70, 18, 1.2, 0.9), 3.9, 2.6)), 2.0, 0.5, 4000)
S["souls_free"] = reverb(mix(*[(swell(moan([f, f * 1.5, f * 1.34], 1.5, (700, 1250, 2900)), 0.35), 0.13 * i, 0.7) for i, f in enumerate([196, 262, 233, 311, 392, 349])], (swell(choir([262, 392, 523], 2.4, (700, 1200, 3000)), 0.4), 0.1, 0.8), (env(sweep(noise(1.6), 700, 6000, 0.6), 0.02, 1.0), 0, 0.5)), 2.4, 0.55, 6500)
S["totem_laugh"] = reverb(mix(*[(env(moan([150 - 8 * i, 104 - 6 * i], 0.16, (620, 1080, 2500)), 0.01, 0.1), 0.15 * i, 1 - 0.1 * i) for i in range(6)], (boom(80, 40, 0.4, 0.3), 0, 0.8)), 1.0, 0.45, 4500)
S["totem_break"] = reverb(mix((boom(130, 26, 1.1, 0.7), 0, 2.4), (bones(1.1, 46, 1.6, 260, 1300), 0, 1.5), (env(band(noise(0.9), 120, 6000), 0.0005, 0.35), 0, 1.5), (env(grind(1.0), 0.002, 0.7), 0.02, 0.8)), 1.4, 0.4, 5000)
S["duke_roar"] = reverb(mix((env(roar(2.4), 0.05, 2.0), 0, 1.4), (env(moan([98, 74, 62], 2.4, (440, 820, 2300)), 0.04, 2.0), 0, 1.6), (env(tone([66, 41], 2.4, "saw", 0.03, 9), 0.03, 2.0), 0, 0.7), (boom(100, 26, 1.0, 0.8), 0, 1.6)), 2.0, 0.45, 4500)
S["duke_laugh"] = reverb(mix(*[(env(moan([92 - 4 * i, 64 - 3 * i], 0.3, (430, 820, 2200)), 0.012, 0.2), 0.27 * i, 1.1 - 0.12 * i) for i in range(6)], *[(env(tone([46, 38], 0.3, "saw", 0.02, 8), 0.01, 0.2), 0.27 * i, 0.5) for i in range(6)]), 1.8, 0.5, 3800)
S["duke_hurt"] = reverb(mix((env(moan([120, 88, 55], 1.5, (520, 940, 2400)), 0.01, 1.2), 0, 1.5), (boom(150, 28, 0.9, 0.6), 0.25, 2.2), (_clank(14, 0.6, 200, 900), 0.22, 0.9)), 1.5, 0.45, 4500)
S["duke_death"] = reverb(mix((env(moan([147, 110, 73, 41], 3.4, (520, 940, 2500)), 0.02, 2.8), 0, 1.5), (swell(choir([147, 196, 294, 392], 3.4, (700, 1200, 2900)), 0.7), 0.3, 1.0), (bones(2.4, 60, 0.9, 250, 1200), 0.4, 1.0), (boom(110, 18, 2.4, 1.8), 1.7, 2.8), (env(sweep(noise(2.0), 300, 7000, 0.7), 0.02, 1.4), 1.7, 1.0)), 2.8, 0.5, 5500)
S["duke_heart"] = reverb(mix(*[(mix((boom(84, 38, 0.3, 0.18), 0, 1.6), (boom(68, 32, 0.34, 0.2), 0.2, 1.3)), 0.62 * i, 0.7 + 0.15 * i) for i in range(5)], (swell(tone([41, 62], 3.2, "saw", 0.01, 4), 0.9), 0, 0.3)), 1.0, 0.35, 3000)
S["duke_step"] = reverb(mix((boom(88, 34, 0.4, 0.22), 0, 2.0), (_clank(5, 0.16, 300, 1100), 0.02, 0.45), (env(band(noise(0.2), 100, 1400), 0.001, 0.1), 0, 0.8)), 0.7, 0.3, 4000)
S["duke_sword"] = reverb(mix((env(sweep(noise(0.6), 320, 2400, 0.55, 0.6), 0.05, 0.34), 0, 1.6), (env(tone([90, 190, 80], 0.6, "saw", 0.02, 9), 0.05, 0.35), 0, 0.5), (modes([311, 466, 740, 1180], 0.8, 0.5, 0.01), 0.12, 0.45)), 0.8, 0.3, 6000)
S["duke_split"] = reverb(mix((boom(160, 24, 1.1, 0.7), 0, 2.8), (env(grind(1.3), 0.002, 0.9), 0.02, 1.3), (bones(0.9, 26, 1.4, 300, 1300), 0.02, 0.9), (env(sweep(noise(1.1), 900, 200, 0.7), 0.01, 0.8), 0.05, 1.0), (modes([196, 294, 466], 1.2, 0.8, 0.01), 0, 0.7)), 1.3, 0.4, 4500)
S["duke_chain"] = reverb(mix((_clank(26, 0.75), 0, 1.3), (env(sweep(noise(0.7), 1800, 700, 0.6), 0.02, 0.45), 0, 0.5), (boom(110, 50, 0.3, 0.16), 0, 0.9)), 0.9, 0.35, 7000)
S["duke_fire"] = reverb(mix((swell(sweep(noise(2.6), 200, 1300, 0.9), 0.5), 0, 1.7), (swell(crackle(2.6, 90, 900, 6000), 0.5), 0, 0.9), (swell(tone([38, 52, 34], 2.6, "saw", 0.03, 6), 0.5), 0, 0.5)), 1.2, 0.35, 5000)
S["duke_rock"] = reverb(mix((boom(150, 30, 0.9, 0.55), 0, 2.6), (env(band(noise(0.8), 90, 5000), 0.0005, 0.4), 0, 1.6), (crackle(0.9, 120, 700, 5000), 0.05, 0.8)), 1.0, 0.35, 5000)
S["duke_floor"] = reverb(mix((boom(130, 15, 3.0, 2.2), 0, 2.8), (env(grind(3.4), 0.01, 2.8), 0, 1.6), (bones(3.0, 120, 0.8, 120, 900), 0.1, 1.3), *[(boom(rng.uniform(70, 120), 24, 0.8, 0.5), 0.35 + 0.3 * i, 1.4) for i in range(8)]), 2.2, 0.45, 3800)
S["soul_tear"] = reverb(mix((_tear(), 0, 1.3), (env(moan([392, 262, 523], 1.5, (800, 1400, 3000)), 0.01, 1.2), 0.05, 1.0), (backwards(env(band(noise(0.9), 400, 8000), 0.001, 0.6)), 0, 0.8), (boom(120, 32, 0.8, 0.5), 0.05, 1.5)), 1.9, 0.5, 6000)


S["demon_shriek"] = reverb(mix((env(moan([420, 760, 610, 330], 1.0, (900, 1700, 3400)), 0.02, 0.8), 0, 1.3), (env(tone([380, 690, 300], 0.9, "saw", 0.09, 31), 0.02, 0.6), 0, 0.45), (env(sweep(noise(0.9), 1200, 4200, 0.6), 0.02, 0.6), 0, 0.8), (env(moan([260, 480, 210], 1.1, (700, 1300, 2900)), 0.05, 0.8), 0.14, 0.8)), 1.2, 0.45, 6500)


# The light: open fifths, glass and breath. Nothing with a growl in it.
_choir = lambda chord, sec: choir(chord, sec, (620, 1150, 2900))
_glass = lambda root, sec: modes([root, root * 1.5, root * 2, root * 3, root * 4.02], sec, sec * 0.7, 0.002)
S["vow_sworn"] = reverb(mix((env(_glass(392, 2.6), 0.002), 0, 1.0), (env(_glass(587, 2.4), 0.002), 0.16, 0.8), (env(_glass(784, 2.2), 0.002), 0.32, 0.7), (swell(_choir([196, 294, 392, 587], 2.8), 0.4), 0, 1.0)), 2.6, 0.55, 9000)
S["vow_break"] = reverb(mix((env(band(noise(0.5), 1800, 11000), 0.0005, 0.28), 0, 1.3), *[(env(_glass(rng.uniform(500, 1900), 0.5), 0.001), rng.uniform(0, 0.35), rng.uniform(0.3, 0.7)) for i in range(12)], (env(_choir([207, 220, 311], 1.4), 0.01, 1.1), 0, 0.8), (boom(120, 40, 0.8, 0.5), 0, 1.5)), 1.8, 0.5, 8000)
S["vow_bell"] = reverb(modes([1175, 2350, 3170, 4710], 1.6, 1.2, 0.002), 1.5, 0.5, 9000)
S["dawn_choir"] = reverb(mix((swell(_choir([196, 294, 392], 3.6), 0.35), 0, 1.0), (swell(_choir([220, 330, 440], 3.0), 0.5), 1.9, 1.0), (swell(_choir([247, 370, 494, 740], 2.8), 0.6), 3.9, 1.1), (swell(band(noise(6.4), 3000, 9000), 0.7), 0, 0.12)), 3.0, 0.6, 9000)
S["heaven_call"] = reverb(mix((swell(tone([294, 295, 441], 2.6, "saw", 0.006, 5), 0.3), 0, 0.5), (swell(tone([392, 394, 588], 3.0, "saw", 0.006, 5), 0.3), 1.3, 0.55), (swell(_choir([294, 441, 588, 882], 4.4), 0.5), 0.3, 1.0)), 3.4, 0.6, 8000)
S["chalk"] = mix(*[(env(band(noise(0.24), 2200, 9500), 0.02, 0.18), 0.17 * i, rng.uniform(0.6, 1.1)) for i in range(5)], (click(1800, 0.03), 0, 0.5))
# The Kiln. Air, coal, and a great deal of iron.
_ring = lambda root, sec: modes([root, root * 1.47, root * 2.09, root * 2.56, root * 3.9, root * 5.1], sec, sec * 0.6, 0.0015)
S["forge_take"] = mix((_ring(1240, 0.25), 0, 0.5), (env(band(noise(0.12), 900, 5000), 0.001, 0.05), 0, 0.9), (boom(210, 90, 0.14, 0.08), 0, 0.8))
S["forge_light"] = reverb(mix((env(sweep(noise(1.1), 240, 2200, 0.7), 0.06, 0.8), 0, 1.5), (env(crackle(1.1, 90, 900, 6000), 0.02, 0.9), 0.1, 0.8), (boom(90, 38, 0.6, 0.35), 0, 1.4)), 0.7, 0.25, 5000)
S["forge_bellows"] = mix((swell(sweep(noise(0.75), 260, 900, 0.7), 0.35), 0, 1.5), (env(band(noise(0.22), 140, 700), 0.01, 0.14), 0, 0.9), (swell(crackle(0.7, 60, 1200, 6000), 0.5), 0.15, 0.5), (click(300, 0.05), 0.62, 0.5))
S["forge_sand"] = mix(*[(env(band(noise(0.16), 900, 6000), 0.01, 0.1), 0.12 * i, rng.uniform(0.6, 1)) for i in range(4)], (boom(150, 70, 0.16, 0.1), 0.48, 1.1))
S["forge_pour"] = mix((swell(band(noise(0.6), 300, 2400), 0.4), 0, 1.0), (swell(crackle(0.6, 70, 700, 5000), 0.5), 0, 0.7), (swell(tone([82, 78], 0.6, "saw", 0.03, 9), 0.5), 0, 0.3))
S["forge_break"] = mix((bones(0.5, 20, 1.2, 300, 1600), 0, 1.1), (env(band(noise(0.4), 400, 5000), 0.002, 0.22), 0, 1.0), (_ring(700, 0.5), 0.12, 0.4))
S["forge_hearth"] = mix((swell(sweep(noise(0.7), 200, 800, 0.6), 0.5), 0, 0.9), (crackle(0.7, 80, 900, 6000), 0, 0.7))
S["forge_clang"] = reverb(mix((_ring(830, 1.3), 0, 1.3), (_ring(1660, 0.7), 0.004, 0.5), (env(band(noise(0.08), 1500, 9000), 0.0005, 0.03), 0, 1.3), (boom(190, 70, 0.22, 0.12), 0, 1.5)), 0.8, 0.28, 9500)
S["forge_quench"] = reverb(mix((env(band(noise(2.2), 2200, 11000), 0.01, 1.5), 0, 1.5), (env(band(noise(1.0), 300, 1400), 0.02, 0.6), 0, 0.9), (_ring(620, 0.9), 0.02, 0.35), (env(crackle(1.6, 140, 500, 3000), 0.05, 1.2), 0.1, 0.5)), 0.9, 0.25, 9000)
S["kiln_open"] = reverb(mix((swell(sweep(noise(2.6), 120, 1900, 0.8), 0.75), 0, 1.7), (swell(tone([49, 73, 98], 2.6, "saw", 0.01, 4), 0.8), 0, 0.5), (boom(120, 26, 1.2, 0.8), 2.1, 2.4), (swell(crackle(2.4, 110, 800, 6000), 0.7), 0.1, 0.8)), 1.4, 0.35, 5500)
S["hound_growl"] = mix((env(roar(0.7), 0.03, 0.5), 0, 0.9), (env(tone([92, 120, 84], 0.7, "saw", 0.04, 22), 0.02, 0.5), 0, 0.6), (crackle(0.6, 50, 1000, 5000), 0, 0.4))
S["metal_groan"] = reverb(mix((env(tone([58, 71, 52], 1.4, "saw", 0.05, 7), 0.06, 1.0), 0, 0.7), (swell(sweep(tone([390, 380, 402], 1.3, "saw", 0.02, 13), 400, 1300, 0.5), 0.5), 0, 0.4), (_ring(240, 1.0), 0, 0.5)), 0.9, 0.35, 4500)
S["metal_hurt"] = mix((_ring(520, 0.4), 0, 0.9), (env(band(noise(0.15), 700, 6000), 0.0005, 0.07), 0, 1.1), (boom(160, 70, 0.16, 0.08), 0, 1.0))
S["first_step"] = reverb(mix((boom(95, 34, 0.6, 0.3), 0, 2.4), (_ring(210, 0.5), 0.01, 0.35), (env(bones(0.5, 7, 1.0, 200, 1400), 0.002, 0.3), 0.02, 0.6)), 0.6, 0.25, 3000)
S["first_slam"] = reverb(mix((boom(130, 24, 1.6, 0.9), 0, 3.0), (_ring(165, 1.4), 0.004, 0.7), (_ring(392, 0.9), 0.006, 0.4), (env(band(noise(0.7), 200, 3500), 0.002, 0.3), 0, 1.3), (env(bones(1.4, 26, 1.3, 180, 1800), 0.005, 1.0), 0.06, 0.9)), 1.6, 0.4, 4200)
S["first_groan"] = reverb(mix((swell(tone([58, 71, 52, 44], 2.4, "saw", 0.04, 3.2), 0.35), 0, 0.8), (swell(tone([117, 139, 104, 90], 2.4, "saw", 0.05, 4.1), 0.4), 0, 0.35), (swell(band(noise(2.4), 90, 620), 0.4), 0, 1.0), (_ring(174, 2.0), 0.05, 0.25)), 1.8, 0.45, 2600)
S["first_crack"] = reverb(mix((env(band(noise(0.12), 900, 9000), 0.0005, 0.05), 0, 2.0), (_ring(540, 1.6), 0.002, 0.9), (_ring(811, 1.1), 0.01, 0.5), (boom(170, 40, 0.8, 0.4), 0.02, 2.0), (env(bones(1.6, 34, 1.4, 400, 3600), 0.005, 1.2), 0.08, 1.0), (_ring(300, 1.5), 0.42, 0.6)), 1.5, 0.35, 7000)
S["first_core"] = reverb(mix((swell(sweep(noise(1.8), 160, 1400, 0.8), 0.55), 0, 1.5), (boom(80, 26, 2.0, 1.2), 0.75, 2.6), (env(crackle(2.2, 110, 500, 5000), 0.05, 1.8), 0.6, 0.9)), 1.8, 0.4, 4000)
S["first_death"] = reverb(mix((swell(tone([62, 58, 47, 36], 4.0, "saw", 0.03, 2.4), 0.2), 0, 0.8), (_ring(261, 3.2), 0.9, 0.5), (_ring(196, 3.6), 1.7, 0.6), (env(bones(3.6, 40, 1.6, 140, 1500), 0.3, 3.0), 0.7, 0.9), (boom(100, 22, 2.6, 1.6), 2.5, 2.4)), 2.8, 0.5, 3600)
S["tank_dump"] = reverb(mix((_ring(330, 0.5), 0, 0.8), (env(band(noise(0.1), 700, 5000), 0.001, 0.06), 0, 0.9), (swell(band(noise(1.5), 200, 2600), 0.55), 0.2, 1.7), (boom(120, 50, 0.6, 0.3), 0.85, 1.8)), 0.8, 0.3, 6000)
S["vent_blow"] = reverb(mix((boom(110, 30, 1.0, 0.6), 0, 2.2), (env(sweep(noise(1.9), 300, 1900, 0.8), 0.02, 1.5), 0, 1.8), (env(crackle(1.8, 120, 700, 5200), 0.02, 1.4), 0.02, 0.8)), 1.0, 0.3, 5200)
S["cinder_chant"] = reverb(mix((moan([150, 172, 160], 0.8, (420, 1100, 2400)), 0, 0.9), (swell(crackle(0.8, 50, 900, 5000), 0.6), 0, 0.35)), 0.5, 0.25, 3800)
S["cinder_bolt"] = mix((env(sweep(noise(0.6), 1800, 420, 0.8), 0.006, 0.4), 0, 1.6), (boom(190, 70, 0.3, 0.16), 0, 1.1), (env(crackle(0.5, 90, 1200, 6000), 0.01, 0.35), 0.03, 0.6))
S["cinder_burst"] = mix((boom(160, 46, 0.5, 0.24), 0, 1.6), (env(band(noise(0.5), 400, 4200), 0.002, 0.25), 0, 1.3), (env(crackle(0.7, 120, 900, 7000), 0.005, 0.5), 0.02, 0.9))
S["cinder_hurt"] = mix((moan([240, 190], 0.32, (600, 1300, 2600)), 0, 1.0), (env(crackle(0.25, 80, 900, 5000), 0.004, 0.2), 0, 0.5))
S["cinder_death"] = reverb(mix((moan([210, 170, 110], 1.0, (520, 1100, 2300)), 0, 1.0), (env(band(noise(1.4), 1800, 8000), 0.05, 1.0), 0.35, 0.7)), 0.8, 0.3, 4200)
S["volcano_rumble"] = reverb(mix((swell(band(noise(3.4), 24, 110), 0.45), 0, 2.6), (swell(tone([31, 27, 34], 3.4, "sine", 0.02, 3), 0.5), 0, 1.0), (swell(bones(3.4, 14, 1.6, 90, 700), 0.5), 0, 0.7)), 2.0, 0.4, 1800)
S["volcano_erupt"] = reverb(mix((boom(95, 22, 3.0, 2.2), 0, 3.0), (env(band(noise(4.6), 30, 900), 0.01, 3.4), 0, 2.0), (env(band(noise(2.2), 700, 5000), 0.004, 0.9), 0, 0.8), (env(bones(4.0, 40, 1.4, 120, 1500), 0.02, 3.0), 0.15, 0.9)), 3.2, 0.5, 4200)
S["lava_bomb"] = mix((swell(sweep(noise(1.5), 2600, 380, 0.35), 0.75), 0, 1.0), (swell(crackle(1.5, 60, 700, 5000), 0.8), 0, 0.4))
S["bomb_land"] = reverb(mix((boom(130, 30, 0.9, 0.6), 0, 2.4), (env(band(noise(0.7), 200, 5000), 0.001, 0.35), 0, 1.3), (env(bones(0.9, 50, 0.9, 300, 2600), 0.002, 0.6), 0.03, 0.8), (env(crackle(1.1, 90, 900, 6000), 0.01, 0.8), 0.06, 0.5)), 1.3, 0.35, 5000)
S["kiln_air"] = _bed(48)
S["michael_swing"] = reverb(mix((env(sweep(noise(0.5), 600, 5200, 0.5, 0.6), 0.04, 0.26), 0, 1.5), (env(_glass(880, 0.7), 0.01), 0.1, 0.35)), 0.8, 0.3, 9000)
S["michael_clang"] = reverb(mix((modes([523, 880, 1318, 2093, 3322], 1.4, 0.9, 0.001), 0, 1.3), (env(band(noise(0.2), 1500, 9000), 0.0005, 0.07), 0, 1.4), (boom(170, 60, 0.35, 0.2), 0, 1.6)), 1.2, 0.4, 9500)
S["michael_wings"] = reverb(mix((env(flaps(3, 0.9), 0.02), 0, 1.5), (env(sweep(noise(1.0), 250, 1700, 0.6), 0.08, 0.6), 0, 1.1), (boom(90, 36, 0.6, 0.35), 0.05, 1.5)), 1.3, 0.35, 6000)
S["michael_speaks"] = reverb(mix((swell(_choir([147, 220, 294, 440], 1.8), 0.4), 0, 1.2), (env(_glass(587, 1.6), 0.01), 0, 0.5), (swell(tone([73, 110], 1.8, "saw", 0.004, 5), 0.4), 0, 0.25)), 2.4, 0.55, 8000)
S["michael_spear"] = reverb(mix((env(sweep(noise(0.3), 7000, 1400, 0.5), 0.002, 0.2), 0, 1.1), (boom(190, 44, 0.5, 0.3), 0.03, 2.0), (env(_glass(988, 0.9), 0.001), 0.03, 0.9)), 1.0, 0.4, 9000)
S["michael_beam"] = reverb(mix((swell(tone([147, 148, 220, 294], 3.4, "saw", 0.004, 6), 0.2), 0, 0.6), (swell(_choir([294, 440, 587, 880], 3.4), 0.25), 0, 0.9), (swell(band(noise(3.4), 1500, 8000), 0.2), 0, 0.5)), 1.8, 0.45, 9000)
S["michael_land"] = reverb(mix((boom(150, 24, 1.3, 0.8), 0, 2.8), (env(band(noise(0.7), 300, 9000), 0.0005, 0.35), 0, 1.4), (env(_choir([196, 294, 392, 587], 2.0), 0.01, 1.5), 0, 1.0), (modes([392, 587, 880, 1318], 1.6, 1.1, 0.002), 0.02, 0.7)), 2.0, 0.45, 8000)
S["michael_yield"] = reverb(mix((modes([392, 784, 1175, 1568], 2.6, 1.9, 0.002), 0.5, 0.9), (_clank(6, 0.3, 500, 1700), 0.3, 0.4), (swell(_choir([196, 247, 294, 392, 494], 4.2), 0.55), 0.6, 1.1)), 3.0, 0.55, 8500)
S["city_break"] = reverb(mix((bones(1.4, 50, 1.2, 300, 2200), 0, 1.2), (boom(110, 24, 1.3, 0.9), 0, 2.2), *[(env(_glass(rng.uniform(500, 1600), 0.7), 0.001), rng.uniform(0, 0.7), rng.uniform(0.15, 0.4)) for i in range(8)]), 1.6, 0.4, 6500)
S["lance_of_dawn"] = mix((swell(sweep(noise(0.55), 900, 6500, 0.5), 0.9), 0, 0.7), (swell(tone([392, 588], 0.55, "saw", 0.004, 6), 0.9), 0, 0.35), (env(_glass(1175, 0.6), 0.002), 0.3, 0.6))
S["lance_of_dawn_hit"] = reverb(mix((boom(180, 42, 0.7, 0.4), 0, 2.2), (env(_glass(784, 1.0), 0.001), 0, 1.0), (env(band(noise(0.4), 1200, 9000), 0.0005, 0.22), 0, 1.2)), 1.2, 0.4)
S["hand_of_grace"] = swell(_choir([294, 441, 588], 0.6), 0.8)
S["hand_of_grace_hit"] = reverb(mix((env(_choir([294, 441, 588, 882], 1.6), 0.03, 1.2), 0, 1.1), (env(sweep(noise(0.7), 5200, 900, 0.5), 0.02, 0.5), 0, 0.5), (env(_glass(882, 1.4), 0.002), 0.1, 0.7)), 1.8, 0.5, 8000)
S["stand_fast"] = mix((env(flaps(4, 0.5), 0.01), 0, 0.9), (swell(tone([196, 294], 0.5, "saw", 0.005, 5), 0.8), 0, 0.35))
S["stand_fast_hit"] = reverb(mix((boom(130, 36, 0.9, 0.5), 0, 2.2), (env(flaps(6, 0.9), 0.01), 0.08, 0.8), (env(_choir([147, 220, 294], 1.4), 0.02, 1.0), 0, 1.0), (env(_glass(588, 1.2), 0.002), 0, 0.6)), 1.5, 0.45)
S["silent_prayer"] = swell(band(noise(0.5), 400, 2600), 0.9) * 0.6
S["silent_prayer_hit"] = reverb(mix((env(_glass(440, 2.0), 0.02), 0, 0.9), (env(sweep(noise(0.9), 7000, 300, 0.6), 0.005, 0.7), 0, 0.7), (boom(70, 30, 0.9, 0.6), 0, 1.2)), 2.2, 0.55, 6000)
S["open_hands"] = reverb(mix((env(flaps(14, 1.1), 0.05), 0, 1.0), (swell(_choir([392, 588, 784], 1.0), 0.7), 0, 0.7)), 1.2, 0.4)
S["open_hands_hit"] = mix((env(flaps(2, 0.2), 0.002), 0, 0.9), (env(_glass(1568, 0.4), 0.001), 0, 0.6), (boom(200, 70, 0.2, 0.12), 0, 1.0))
S["archangels_sword"] = reverb(mix((swell(sweep(noise(0.95), 250, 3800, 0.6), 0.92), 0, 1.0), (swell(tone([147, 220, 294], 0.95, "saw", 0.005, 4), 0.9), 0, 0.5), (swell(_choir([147, 220, 294, 441], 0.95), 0.9), 0, 0.9)), 1.2, 0.4)
S["archangels_sword_hit"] = reverb(mix((env(sweep(noise(0.8), 6500, 300, 0.7), 0.002, 0.5), 0, 1.8), (boom(150, 28, 1.3, 0.8), 0.04, 2.6), (env(_choir([147, 220, 294, 588], 1.8), 0.005, 1.3), 0, 1.2), (env(crackle(1.0, 120, 900, 6000), 0.01, 0.8), 0.05, 0.6)), 1.9, 0.5, 8000)


# The Gloaming. Nothing in the bed repeats, and nothing in it has a note: only air, and leaves.
def _night(seconds):
    """Made the same way as the Kiln's, out of softer stuff: the end runs straight into the start, and nothing in it comes and goes."""
    r = np.random.default_rng(31)
    n = int(seconds * SR)
    f = np.fft.rfftfreq(n, 1 / SR) + 1e-6
    shape = np.exp(-(np.log2(f / 210) / 1.0) ** 2) + 0.2 * np.exp(-(np.log2(f / 2600) / 0.8) ** 2)
    y = np.fft.irfft(shape * np.exp(2j * np.pi * r.random(len(f))), n)
    return y / np.sqrt(np.mean(y ** 2))


def _string(freq, seconds=0.9, dull=0.5):
    return env(modes([freq, freq * 2.003, freq * 3.01, freq * 4.03], seconds, seconds * 0.6, 0.001, dull), 0.001)


S["gloam_air"] = _night(52)
S["gloam_open"] = reverb(mix((swell(tone([66, 88, 74], 2.4, "saw", 0.03, 2), 0.6), 0, 0.3), (env(bones(2.0, 12, 1.4, 160, 700), 0.05, 1.6), 0.1, 0.9), (swell(sweep(noise(2.6), 260, 2600, 0.7), 0.8), 0, 1.2), (swell(_choir([220, 262, 330], 2.2), 0.8), 0.3, 0.6)), 1.8, 0.45, 5200)
S["hunt_horn"] = reverb(mix((swell(tone([146, 196, 196, 194], 2.6, "saw", 0.004, 5), 0.35), 0, 0.9), (swell(tone([293, 392, 392, 388], 2.6, "saw", 0.005, 5), 0.35), 0, 0.3), (swell(band(noise(2.6), 200, 900), 0.3), 0, 0.35)), 3.0, 0.65, 2200)
S["hooves"] = mix(*[(boom(rng.uniform(120, 160), 50, 0.16, 0.08), 0.13 * i + (0.05 if i % 3 == 2 else 0), rng.uniform(1.0, 1.6)) for i in range(9)], (env(crackle(1.2, 30, 300, 2600), 0.02, 1.0), 0, 0.4))
S["stag_snort"] = mix((env(band(noise(0.5), 300, 2200), 0.01, 0.2), 0, 1.6), (moan([190, 150], 0.45, (480, 900, 2000)), 0.04, 0.6), (env(band(noise(0.2), 500, 3000), 0.01, 0.1), 0.34, 0.8))
S["dusk_growl"] = mix((env(roar(0.8), 0.06, 0.6), 0, 0.7), (env(tone([128, 150, 118], 0.8, "saw", 0.05, 26), 0.05, 0.6), 0, 0.5))
S["dusk_hurt"] = mix((env(tone([520, 760, 420], 0.3, "saw", 0.02, 9), 0.01, 0.2), 0, 0.45), (env(band(noise(0.25), 500, 3000), 0.005, 0.15), 0, 0.5))
S["nightmare_scream"] = reverb(mix((env(moan([540, 820, 690, 380], 1.1, (900, 1600, 3100)), 0.02, 0.9), 0, 1.0), (env(moan([548, 790, 712, 360], 1.1, (800, 1500, 2900))[::-1], 0.02, 0.9), 0.02, 0.5), (swell(band(noise(1.1), 1500, 7000), 0.2), 0, 0.5)), 1.0, 0.45, 5200)
S["nightmare_hurt"] = reverb(mix((env(moan([420, 300], 0.35, (700, 1400, 2800))[::-1], 0.01, 0.3), 0, 1.0), (env(band(noise(0.3), 600, 4000), 0.01, 0.2), 0, 0.4)), 0.6, 0.4, 4000)
S["moth_wings"] = mix(*[(env(band(noise(0.14), 120, 900), 0.03, 0.06), 0.11 * i, rng.uniform(0.9, 1.3)) for i in range(8)], (swell(crackle(0.9, 60, 4000, 10000), 0.5), 0.1, 0.25))
S["hush_whisper"] = reverb(mix((swell(band(noise(0.2), 2600, 7000), 0.3), 0, 0.9), (swell(band(noise(0.16), 1200, 3800), 0.5), 0.24, 0.7), (swell(band(noise(0.45), 3200, 9000), 0.3), 0.42, 1.0)), 0.7, 0.35, 7000)
S["hush_hurt"] = mix((env(band(noise(0.3), 900, 4200), 0.03, 0.16), 0, 1.0), (moan([260, 220], 0.26, (600, 1400, 2700)), 0.02, 0.6))
S["net_land"] = mix((env(band(noise(0.35), 300, 2400), 0.004, 0.16), 0, 1.3), (boom(120, 60, 0.2, 0.1), 0.02, 1.0), (env(bones(0.4, 9, 0.8, 500, 1800), 0.01, 0.3), 0.03, 0.5))
S["moonbeam"] = reverb(mix((env(_glass(740, 1.2), 0.002), 0, 0.8), (env(_glass(1109, 1.0), 0.002), 0.03, 0.4), (env(sweep(noise(0.5), 6000, 900, 0.5), 0.004, 0.3), 0, 0.9), (boom(140, 50, 0.4, 0.2), 0, 1.0)), 1.2, 0.4, 8000)
S["dusk_arrow"] = mix((_string(118, 0.35, 0.7), 0, 1.0), (env(sweep(noise(0.4), 900, 4200, 0.5), 0.005, 0.25), 0.01, 1.2))
S["dusk_arrow_hit"] = mix((env(band(noise(0.12), 400, 3600), 0.0008, 0.05), 0, 1.5), (boom(210, 90, 0.14, 0.07), 0, 1.3), (env(tone([160, 150], 0.3, "saw", 0.06, 34), 0.002, 0.15), 0.01, 0.25))
S["track_found"] = mix((env(band(noise(0.16), 300, 1800), 0.01, 0.08), 0, 1.0), (env(_glass(523, 0.7), 0.01), 0.05, 0.3))
S["loom_string"] = mix(*[(_string(196 * 2 ** (i / 12), 0.7, 0.6), 0.07 * k, 0.7) for k, i in enumerate((0, 3, 7, 10, 12))])
S["loom_shuttle"] = mix((env(sweep(noise(0.22), 1400, 3400, 0.5), 0.02, 0.14), 0, 1.0), (bones(0.12, 2, 0.5, 700, 1500), 0.19, 1.3), (boom(170, 90, 0.12, 0.06), 0.2, 0.9))
S["lantern_lit"] = reverb(mix((env(band(noise(0.3), 800, 6000), 0.01, 0.16), 0, 0.8), (env(_glass(587, 1.6), 0.01), 0.06, 0.8), (env(_glass(880, 1.4), 0.01), 0.16, 0.5), (swell(sweep(noise(0.7), 300, 1800, 0.6), 0.3), 0, 0.7)), 1.4, 0.4, 8000)
S["vayle_hum"] = reverb(mix((swell(moan([330, 392, 349], 1.3, (380, 820, 2400)), 0.45), 0, 1.0), (swell(moan([331, 393, 350], 1.3, (400, 900, 2500)), 0.5), 0.03, 0.5)), 1.5, 0.45, 4200)
S["vayle_lullaby"] = reverb(mix(*[(swell(moan([f, f * 1.005], 0.95, (560, 1050, 2700)), 0.35), 0.72 * i, 1.0) for i, f in enumerate((392, 330, 349, 294))], (swell(_choir([147, 196, 220], 3.4), 0.5), 0, 0.5)), 2.2, 0.5, 5200)
S["vayle_hurt"] = reverb(mix((env(moan([700, 620, 440], 1.1, (880, 1500, 3000)), 0.02, 0.9), 0, 1.0), (env(_glass(466, 1.6), 0.002), 0, 0.5), (boom(110, 40, 0.7, 0.4), 0, 1.3)), 1.8, 0.5, 5600)
S["vayle_gone"] = reverb(mix((swell(_choir([196, 294, 392, 494], 4.2), 0.3), 0, 1.0), (swell(sweep(noise(4.0), 500, 6000, 0.8), 0.6), 0, 0.5), *[(env(_glass(f, 1.8), 0.004), 0.5 + 0.35 * i, 0.45) for i, f in enumerate((587, 740, 880, 1175))]), 3.0, 0.55, 8500)
S["dream_pop"] = reverb(mix((env(_glass(988, 0.5), 0.001), 0, 0.7), (env(sweep(noise(0.3), 900, 5200, 0.6), 0.002, 0.16), 0, 1.2), (boom(240, 90, 0.16, 0.08), 0, 1.0)), 0.8, 0.35, 8000)
S["thorns_rise"] = mix((boom(130, 46, 0.4, 0.2), 0, 1.6), (env(bones(0.6, 22, 0.9, 260, 1900), 0.004, 0.4), 0, 1.3), (env(band(noise(0.35), 300, 2600), 0.004, 0.2), 0, 0.9))



# Large, slow, and a long way up.
def _whale(notes, seconds, rough=0.0):
    """One breath of something with a great deal of chest."""
    a = tone(notes, seconds, "sine", 0.006, 3.1) + 0.45 * tone([2 * n for n in notes], seconds, "sine", 0.008, 3.1) + 0.2 * tone([3.01 * n for n in notes], seconds, "sine", 0.01, 2.7)
    return a + rough * tone([n / 2 for n in notes], seconds, "saw", 0.03, 17)


S["whale_song"] = reverb(mix((swell(_whale([92, 118, 176, 158, 150], 3.2), 0.5), 0, 1.0), (swell(_whale([228, 262, 208, 156], 2.4), 0.35), 2.9, 0.75), (swell(_whale([118, 88, 70], 2.6, 0.06), 0.3), 4.9, 0.9), (swell(_choir([156, 233], 4.0), 0.5), 1.6, 0.18)), 4.0, 0.7, 2600)
S["whale_creak"] = reverb(mix((env(_whale([66, 92, 58], 1.3, 0.7), 0.08, 1.2), 0, 1.0), (env(bones(1.1, 12, 1.2, 90, 500), 0.05, 1.0), 0.05, 0.8)), 1.8, 0.5, 2400)
S["whale_dive"] = reverb(mix((swell(_whale([210, 150, 88, 52], 1.7, 0.35), 0.35), 0, 1.0), (swell(sweep(noise(1.9), 1600, 160, 0.9), 0.55), 0, 1.7), (boom(70, 30, 1.0, 0.6), 0.9, 1.4)), 1.6, 0.4, 3400)
S["whale_hurt"] = reverb(mix((env(_whale([180, 230, 130], 0.7, 0.4), 0.02, 0.6), 0, 1.0), (boom(90, 40, 0.4, 0.2), 0, 1.0)), 1.2, 0.45, 2800)
S["whale_gone"] = reverb(mix((swell(_whale([150, 170, 110, 70, 44], 4.6, 0.08), 0.25), 0, 1.0), (swell(_choir([110, 165, 220, 330], 4.6), 0.6), 0.4, 0.5), *[(env(_glass(f, 1.6), 0.004), 1.6 + 0.32 * i, 0.3) for i, f in enumerate((1175, 880, 988, 740, 587, 440))]), 3.6, 0.6, 6000)

# The Crossing, which is mostly paper, coins, and people talking in the next street.
def _paper(seconds, density, hi=8000):
    return env(crackle(seconds, density, 1800, hi) + 0.6 * band(noise(seconds), 2200, hi) * (0.4 + 0.6 * np.abs(np.sin(np.linspace(0, 19 * seconds, T(seconds).size if hasattr(T(seconds), "size") else int(SR * seconds))))), 0.02, seconds * 0.7)


def _coin(f, seconds=0.5):
    return env(modes([f, f * 1.47, f * 2.09, f * 2.56, f * 3.4], seconds, seconds * 0.5, 0.002, 0.8), 0.0008)


def _chain(seconds, count):
    return mix(*[(env(modes([rng.uniform(900, 2600), rng.uniform(2600, 5200)], 0.18, 0.06, 0.004, 0.9), 0.001), seconds * (i + rng.random()) / count, rng.uniform(0.4, 1.0)) for i in range(count)])


def _street(seconds):
    """A market, from a street away. It goes round without a join, and nothing in it ever happens twice in the same place."""
    n = int(SR * seconds)
    y = band(np.concatenate([noise(seconds)]), 180, 900, 2)[:n] * 0.5
    for _ in range(70):
        f, at = rng.uniform(110, 260), int(rng.uniform(0, n))
        w = swell(moan([f, f * rng.uniform(0.85, 1.2), f], rng.uniform(0.3, 0.8), (rng.uniform(420, 700), rng.uniform(900, 1500), 2400)), 0.4) * rng.uniform(0.05, 0.16)
        y[(at + np.arange(len(w))) % n] += w
    for _ in range(9):
        w = _coin(rng.uniform(1900, 3000), 0.4) * 0.05
        y[(int(rng.uniform(0, n)) + np.arange(len(w))) % n] += w
    cut = int(SR * 2)
    y[:cut] = y[:cut] * np.linspace(0, 1, cut) ** 0.5 + y[-cut:] * np.linspace(1, 0, cut) ** 0.5
    y = band(y[:-cut], 120, 2600, 2)
    return y / np.sqrt(np.mean(y ** 2))


S["crossing_air"] = _street(47)
S["crossing_open"] = reverb(mix((swell(sweep(noise(2.4), 200, 2400, 0.7), 0.8), 0, 1.0), (swell(_choir([196, 247, 294], 2.2), 0.7), 0.2, 0.5), *[(_coin(f, 0.9), 0.5 + 0.34 * i, 0.3) for i, f in enumerate((1175, 1319, 1568, 1760))]), 1.6, 0.45, 6000)
S["door_step"] = reverb(mix((env(tone([110, 150, 96], 0.45, "saw", 0.05, 21), 0.03, 0.3), 0, 0.3), (env(sweep(noise(0.5), 400, 2600, 0.6), 0.05, 0.35), 0.08, 1.1), (boom(150, 60, 0.3, 0.15), 0.34, 1.4), (bones(0.1, 2, 0.4, 500, 1200), 0.35, 0.8)), 0.8, 0.35, 5000)
S["penny"] = mix((_coin(2400, 0.5), 0, 1.0), (_coin(2850, 0.4), 0.07, 0.6), (_coin(2200, 0.3), 0.15, 0.35))
S["card_flip"] = mix((env(band(noise(0.09), 1400, 7000), 0.004, 0.05), 0, 1.0), (env(band(noise(0.05), 700, 4200), 0.001, 0.025), 0.07, 1.5))
S["paper"] = reverb(mix((_paper(0.9, 130), 0, 1.0), (env(sweep(noise(0.7), 900, 4800, 0.6), 0.1, 0.4), 0, 0.7)), 0.7, 0.3, 7000)
S["market_murmur"] = mix((swell(moan([176, 196, 160], 0.34, (520, 1200, 2500)), 0.4), 0, 1.0), (swell(moan([165, 148], 0.24, (430, 1000, 2400)), 0.4), 0.36, 0.9))
S["footpad_snicker"] = mix(*[(env(moan([330 - 18 * i, 290 - 18 * i], 0.1, (700, 1700, 2900)), 0.01, 0.07), 0.11 * i, 1.0 - 0.12 * i) for i in range(5)], (env(band(noise(0.6), 2400, 7000), 0.02, 0.4), 0, 0.25))
S["footpad_hurt"] = mix((env(moan([310, 240], 0.28, (640, 1400, 2800)), 0.008, 0.2), 0, 1.0), (env(band(noise(0.2), 400, 2600), 0.004, 0.1), 0, 0.7))
S["troll_grumble"] = reverb(mix((swell(moan([82, 96, 74], 0.9, (300, 700, 1900)), 0.3), 0, 1.0), (env(tone([60, 72, 54], 0.9, "saw", 0.05, 13), 0.05, 0.7), 0, 0.45), (env(bones(0.7, 7, 0.9, 120, 480), 0.02, 0.6), 0.05, 0.5)), 0.8, 0.3, 2600)
S["chain_rattle"] = reverb(mix((_chain(0.7, 20), 0, 1.0), (env(band(noise(0.5), 300, 1800), 0.01, 0.3), 0, 0.5)), 0.7, 0.3, 7000)
S["seal_slam"] = reverb(mix((boom(120, 34, 0.6, 0.3), 0, 1.9), (env(band(noise(0.3), 200, 3200), 0.0008, 0.12), 0, 1.3), (env(modes([310, 470, 840], 0.5, 0.2, 0.004, 0.7), 0.001), 0, 0.5), (_paper(0.5, 60), 0.05, 0.35)), 0.9, 0.35, 4200)
S["quill_scratch"] = mix(*[(env(band(noise(rng.uniform(0.07, 0.16)), 2200, 9000), 0.01, 0.07), 0.13 * i, rng.uniform(0.6, 1.1)) for i in range(7)])
S["quill_hit"] = mix((env(band(noise(0.1), 700, 5200), 0.0008, 0.04), 0, 1.4), (boom(240, 110, 0.12, 0.06), 0, 1.1))
S["collector_reach"] = reverb(mix((swell(sweep(noise(1.7), 300, 3400, 0.5), 0.85), 0, 1.0), (swell(moan([148, 156, 196], 1.7, (420, 1000, 2600)), 0.85), 0, 0.7), *[(env(band(noise(0.08), 2400, 8000), 0.01, 0.05), 0.12 * i, 0.5) for i in range(12)]), 1.0, 0.35, 5200)
S["collector_swing"] = mix((env(sweep(noise(0.5), 500, 3800, 0.5), 0.08, 0.3), 0, 1.5), (env(modes([1240, 2110, 3320], 0.6, 0.25, 0.003, 0.7), 0.01), 0.06, 0.4), (_paper(0.4, 70), 0.05, 0.4))
S["collector_hurt"] = reverb(mix((env(moan([262, 232, 174], 1.0, (560, 1150, 2500)), 0.02, 0.8), 0, 1.0), (_paper(1.1, 170), 0, 1.0), (boom(120, 46, 0.5, 0.25), 0, 1.0)), 1.1, 0.4, 5200)
S["collector_gone"] = reverb(mix((_paper(2.6, 260), 0, 0.9), (swell(_choir([196, 247, 294, 392], 3.6), 0.5), 0.2, 0.9), *[(_coin(f, 1.0), 0.6 + 0.16 * i, 0.3) for i, f in enumerate((1568, 1760, 1976, 2349, 2637, 3136))], (swell(sweep(noise(3.0), 500, 5600, 0.8), 0.6), 0, 0.5)), 2.6, 0.5, 8000)
S["clock_tick"] = mix((env(modes([1800, 3150, 4700], 0.12, 0.03, 0.001, 0.8), 0.0006), 0, 1.0), (env(modes([1250, 2400], 0.12, 0.035, 0.001, 0.8), 0.0006), 0.09, 0.8))

# The Long Hour. Rain that has got about half-way, and one very large clock that nobody is allowed to hear twice.
def _rain(seconds):
    n = int(SR * seconds)
    y = band(noise(seconds), 300, 1500, 2)[:n] * 0.28
    for _ in range(46):
        f = rng.choice([392, 440, 523, 587, 659, 784]) * rng.choice([1, 2])
        w = swell(tone([f, f], rng.uniform(1.6, 3.4), "sine", 0.02, 5), 0.5) * rng.uniform(0.02, 0.07)
        y[(int(rng.uniform(0, n)) + np.arange(len(w))) % n] += w
    cut = int(SR * 2)
    y[:cut] = y[:cut] * np.linspace(0, 1, cut) ** 0.5 + y[-cut:] * np.linspace(1, 0, cut) ** 0.5
    y = band(y[:-cut], 140, 3000, 2)
    return y / np.sqrt(np.mean(y ** 2))


def _strike(f, seconds):
    return env(modes([f, f * 2.0, f * 2.4, f * 3.0, f * 4.5, f * 5.3], seconds, seconds * 0.45, 0.003, 0.72), 0.001)


S["hour_air"] = _rain(41)
S["hour_open"] = reverb(mix((_strike(147, 2.6), 0, 1.0), (swell(sweep(noise(2.4), 3200, 260, 0.7), 0.8), 0.2, 0.9), *[(S["clock_tick"], 0.22 * i + 0.012 * i * i, 0.4) for i in range(8)]), 1.8, 0.5, 5200)
S["hour_start"] = reverb(mix(*[(S["clock_tick"], 0.42 * (1 - 0.8 ** i), 0.5 + 0.08 * i) for i in range(7)], (env(sweep(noise(0.9), 260, 4200, 0.6), 0.3, 0.5), 0, 1.0), (env(tone([98, 196], 0.9, "saw", 0.04, 5), 0.25, 0.5), 0, 0.25)), 0.9, 0.35, 7000)
S["hour_stop"] = reverb(mix(*[(S["clock_tick"], 0.05 + 0.09 * i * i, 0.9 - 0.15 * i) for i in range(4)], (env(sweep(noise(1.0), 4200, 200, 0.6), 0.02, 0.7), 0, 1.1), (boom(160, 48, 0.6, 0.3), 0.1, 0.9)), 1.2, 0.45, 5000)
S["clock_strike"] = reverb(mix((_strike(98, 4.5), 0, 1.0), (boom(90, 40, 0.8, 0.5), 0, 1.2), (env(band(noise(0.06), 800, 5000), 0.0008, 0.03), 0, 0.9)), 2.8, 0.5, 4200)
S["numeral"] = reverb(mix((_strike(196, 1.1), 0, 0.9), (boom(170, 60, 0.35, 0.16), 0, 1.5), (env(band(noise(0.25), 400, 4600), 0.0008, 0.1), 0, 1.0)), 0.9, 0.35, 5200)
S["echo_sigh"] = reverb(mix((swell(moan([220, 208, 196], 0.9, (460, 1150, 2600)), 0.5), 0, 0.9), (swell(moan([220, 208, 196], 0.9, (460, 1150, 2600)), 0.5), 0.3, 0.45), (swell(band(noise(1.1), 1400, 6200), 0.5), 0, 0.35)), 1.4, 0.5, 6000)
S["hourguard_hurt"] = reverb(mix((env(modes([410, 905, 1480, 2270], 0.4, 0.13, 0.004, 0.75), 0.001), 0, 1.0), (env(band(noise(0.16), 300, 3600), 0.001, 0.07), 0, 1.1)), 0.5, 0.25, 6000)
S["maul_swing"] = mix((env(sweep(noise(0.8), 120, 1500, 0.5), 0.25, 0.4), 0, 1.6), (env(tone([52, 84, 60], 0.8, "saw", 0.03, 7), 0.25, 0.4), 0, 0.5))
S["maul_land"] = reverb(mix((boom(96, 26, 1.0, 0.45), 0, 2.2), (env(band(noise(0.5), 90, 2600), 0.0008, 0.2), 0, 1.4), (env(modes([138, 311, 520, 870], 1.4, 0.5, 0.004, 0.7), 0.001), 0, 0.8), (env(bones(0.9, 14, 0.7, 300, 1800), 0.02, 0.6), 0.08, 0.6)), 1.4, 0.4, 3800)
S["king_sigh"] = reverb(mix((swell(moan([131, 123, 110], 2.0, (420, 900, 2400)), 0.35), 0, 1.0), (swell(_choir([131, 165, 196], 2.4), 0.5), 0, 0.5)), 2.0, 0.5, 4200)
S["king_wind"] = reverb(mix((swell(sweep(noise(2.6), 5200, 400, 0.6), 0.8), 0, 0.9), *[(S["clock_tick"][::-1], 0.14 * i, 0.3 + 0.03 * i) for i in range(16)], (swell(_choir([294, 247, 196], 2.6), 0.8), 0, 0.7)), 1.4, 0.45, 6000)
S["king_hurt"] = reverb(mix((env(moan([165, 139, 110], 1.3, (480, 1000, 2400)), 0.02, 1.0), 0, 1.0), (_strike(110, 1.8), 0, 0.5), (env(band(noise(0.4), 300, 3000), 0.001, 0.2), 0, 0.7)), 1.4, 0.45, 4600)
S["gate_opens"] = reverb(mix((boom(54, 24, 2.6, 1.6), 0, 1.8), (env(tone([41, 46, 38], 4.0, "saw", 0.05, 9), 0.6, 2.4), 0, 0.6), (swell(sweep(noise(4.2), 160, 2600, 0.7), 0.6), 0, 0.9), (swell(_choir([110, 165, 220, 277], 4.4), 0.6), 0.4, 0.8)), 3.2, 0.55, 3600)

# And the end of it.
S["risen_wake"] = reverb(mix((swell(moan([55, 62, 73, 65], 3.6, (260, 700, 2000)), 0.6), 0, 1.0), (swell(_choir([110, 131, 165, 220], 4.0), 0.7), 0.4, 0.9), (boom(60, 24, 1.8, 0.9), 0, 1.4)), 3.0, 0.55, 3600)
S["risen_claw"] = reverb(mix((env(sweep(noise(0.5), 3800, 300, 0.5), 0.004, 0.3), 0, 1.6), (env(tone([180, 60], 0.5, "saw", 0.05, 11), 0.004, 0.3), 0, 0.7), (boom(140, 40, 0.5, 0.25), 0, 1.2)), 0.9, 0.4, 5200)
S["risen_split"] = reverb(mix(*[(swell(moan([70 + 9 * i, 64 + 9 * i], 1.3, (300 + 40 * i, 800, 2200)), 0.3), 0.06 * i, 0.6) for i in range(7)], (env(sweep(noise(1.2), 300, 5200, 0.6), 0.2, 0.7), 0, 0.8)), 2.0, 0.5, 4600)
S["star_land"] = reverb(mix((boom(130, 38, 0.5, 0.24), 0, 1.7), (env(modes([1568, 2349, 3136, 4699], 0.8, 0.25, 0.003, 0.7), 0.001), 0, 0.5), (env(band(noise(0.3), 400, 5200), 0.0008, 0.12), 0, 1.0)), 0.9, 0.4, 7000)
S["world_turn"] = reverb(mix((swell(tone([48, 96, 40], 2.4, "saw", 0.06, 5), 0.6), 0, 0.7), (swell(sweep(noise(2.4), 160, 3200, 0.6), 0.6), 0, 1.1), (swell(_choir([147, 139, 131], 2.4), 0.6), 0, 0.6)), 1.8, 0.5, 4200)
S["lights_off"] = reverb(mix((boom(80, 20, 2.4, 1.2), 0, 2.0), *[(env(tone([880 / (1 + 0.16 * i)] * 2, 0.5, "sine", 0.02, 5), 0.004, 0.2), 0.11 * i, 0.5 - 0.035 * i) for i in range(12)], (env(sweep(noise(2.2), 4200, 90, 0.6), 0.02, 1.4), 0, 0.9)), 2.6, 0.55, 3800)
S["lights_on"] = reverb(mix(*[(_strike(f, 2.4), 0.13 * i, 0.42) for i, f in enumerate((392, 494, 587, 784, 988, 1175))], (swell(_choir([196, 294, 392, 494], 3.4), 0.6), 0.2, 0.9)), 2.8, 0.55, 8000)
S["risen_gone"] = reverb(mix((swell(_choir([131, 196, 247, 294, 392], 5.0), 0.5), 0, 1.0), (swell(moan([73, 82, 98], 2.8, (300, 760, 2100)), 0.4), 0.1, 0.6), *[(_strike(f, 1.8), 0.7 + 0.3 * i, 0.2) for i, f in enumerate((784, 988, 1175, 1568, 1976))]), 3.4, 0.6, 6800)

# Sounds that go on all the time, and how loud they are on average.
BEDS = {"kiln_air": 0.022, "gloam_air": 0.022, "crossing_air": 0.02, "hour_air": 0.018}
SUBTITLES = {k: f"subtitles.projectmagus.{k}" for k in S}


def main():
    folder = os.path.join(ASSETS, "sounds")
    os.makedirs(folder, exist_ok=True)
    for name, y in S.items():
        if name in BEDS:
            y = y * BEDS[name]  # already goes round, and is meant to be quiet
        else:
            y = band(y, 25, None, 2)
            fade = int(0.03 * SR)
            y[-fade:] *= np.linspace(1, 0, fade)
            peak = np.max(np.abs(y))
            y = drive(y / peak * 1.25, 1.1)
            y = y / np.max(np.abs(y)) * 0.92
        with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as f:
            path = f.name
        with wave.open(path, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes((y * 32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", path, "-c:a", "libvorbis", "-q:a", "5", os.path.join(folder, name + ".ogg")], check=True)
        os.unlink(path)
    # Big sounds carry further than the default 16 blocks.
    far = dict(risen_wake=128, risen_claw=64, risen_split=96, star_land=48, world_turn=96, lights_off=160, lights_on=128, risen_gone=160, hour_open=32, hour_start=40, hour_stop=40, clock_strike=200, numeral=56, maul_swing=40, maul_land=80, king_sigh=96, king_wind=96, king_hurt=96, gate_opens=160, echo_sigh=24, crossing_open=32, seal_slam=56, chain_rattle=32, collector_reach=64, collector_swing=48, collector_hurt=96, collector_gone=128, troll_grumble=32, quill_scratch=40, paper=40, whale_song=200, whale_creak=120, whale_dive=120, whale_hurt=96, whale_gone=200, hunt_horn=240, hooves=56, nightmare_scream=32, dusk_growl=32, gloam_open=32, vayle_hum=64, vayle_lullaby=80, vayle_hurt=96, vayle_gone=128, thorns_rise=32, lantern_lit=40, first_step=48, first_slam=80, first_groan=96, first_crack=80, first_core=96, first_death=128, tank_dump=56, vent_blow=56, volcano_rumble=160, volcano_erupt=300, lava_bomb=32, bomb_land=48, forge_clang=32, kiln_open=32, michael_speaks=64, michael_wings=64, michael_spear=48, michael_beam=96, michael_land=96, michael_yield=96, michael_clang=48, michael_swing=40, city_break=64, vow_break=32, heaven_call=64, dawn_choir=32, stand_fast_hit=32, archangels_sword_hit=40, storm_strike=64, storm_charge=40, aegis_absorb=48, void_collapse=40, kick_impact=32, wall_rise=32, soul_summon=32, storm_leap=32, dawn_burst=40, dive_impact=36, titan_erupt=30, wyrm_breath=36, wyrm_rise=28, wall_slam=28, fist_punch=28, spear_strike=40, palm_strike=24, crescent_swing=24, unmaking=48, unmaking_hit=64, inner_sanctum=32, inner_sanctum_hit=48, starfall=32, starfall_hit=32, damocles_hit=32, sanctuary_hit=32, tidebreaker=24, upside_down_hit=28, shadow_hounds=28, trading_places_hit=28, clash=80, clash_win=96, hell_chant=160, hell_claim=80, hell_whisper=28, hell_drag=48, souls_free=64, totem_laugh=40, totem_break=64, duke_roar=128, duke_laugh=96, duke_hurt=80, duke_death=128, duke_heart=64, duke_step=40, duke_sword=48, duke_split=72, duke_chain=56, duke_fire=64, duke_rock=56, duke_floor=128, soul_tear=64, demon_shriek=40, flay_hit=40, blood_puppet_hit=36, black_mass=32, black_mass_hit=48, devour=32, devour_hit=32, last_rites=36, last_rites_hit=64, living_flame=40, living_flame_hit=72, lights_out=40, lights_out_hit=64, stolen_hour=40, stolen_hour_hit=64, full_deck=32, full_deck_hit=40, fire_eater=48, fire_eater_hit=80, true_name_hit=40, salt_circle_hit=28, bottled_spell_hit=28, wings_of_wax_hit=28, bad_penny_hit=28, worldsplitter=40, worldsplitter_hit=72, wild_hunt=96, wild_hunt_hit=32, death_knell=40, death_knell_hit=72, colossus=48, colossus_hit=48, standstill=40, standstill_hit=48, heavenfall=64, heavenfall_hit=96, ritual_chant=48, ritual_offering=32, ritual_binding=48, ritual_done=96, ritual_fail=48, strike_heavy=24, breaker=40, god_rise=96, god_roar=128, god_whisper=48, god_limb=40, god_gaze=80, god_inhale=80, god_snap=80, god_devour=128, god_hurt=96, god_death=160, **{f'dark_{n}': r for n, r in dict(cast=64, rend=64, stitch=40, shut=48, stars=56, shade=40, bolt=32, sink=64, veil=64, eye=96, eye_open=96, sun=128, sun_land=160).items()})
    json.dump({n: {"subtitle": SUBTITLES[n], "sounds": [{"name": f"projectmagus:{n}", **({"attenuation_distance": far[n]} if n in far else {})}]} for n in S},
              open(os.path.join(ASSETS, "sounds.json"), "w"), indent="\t")
    print(len(S), "sounds")


if __name__ == "__main__":
    main()
