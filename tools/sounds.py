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

SUBTITLES = {k: f"subtitles.projectmagus.{k}" for k in S}


def main():
    folder = os.path.join(ASSETS, "sounds")
    os.makedirs(folder, exist_ok=True)
    for name, y in S.items():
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
    far = dict(storm_strike=64, storm_charge=40, aegis_absorb=48, void_collapse=40, kick_impact=32, wall_rise=32, soul_summon=32, storm_leap=32, dawn_burst=40, dive_impact=36, titan_erupt=30, wyrm_breath=36, wyrm_rise=28, wall_slam=28, fist_punch=28, spear_strike=40, palm_strike=24, crescent_swing=24)
    json.dump({n: {"subtitle": SUBTITLES[n], "sounds": [{"name": f"projectmagus:{n}", **({"attenuation_distance": far[n]} if n in far else {})}]} for n in S},
              open(os.path.join(ASSETS, "sounds.json"), "w"), indent="\t")
    print(len(S), "sounds")


if __name__ == "__main__":
    main()
