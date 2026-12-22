"""Luxe's sounds, synthesised: eight moments in four materials (David chose "acciaio", 2026-12-22).
Usage: python3 chimes.py <wav dir>; build.sh then encodes the chosen family into both apps."""
import sys, wave
import numpy as np

SR = 48000
rng = np.random.default_rng(7)
D5, F5, FS5, A5, D6, FS6, A6 = 587.33, 698.46, 739.99, 880.0, 1174.66, 1479.98, 1760.0

# moment -> [(at s, note Hz, strength)]: the same tune in every family, only the material changes
MOMENTS = {
    'ghiera': [(0, A5, .5)],
    'passo': [(0, A5, .75), (.10, D6, 1)],
    'partito': [(0, D5, 1), (.015, A5, .5)],
    'finito': [(0, FS5, .8), (.01, A5, .7), (.17, D6, 1), (.18, D5, .5)],
    'connessa': [(0, D5, .7), (.075, A5, .85), (.15, D6, 1)],
    'stabile': [(0, D6, 1), (.06, FS6, .8)],
    'persa': [(0, A5, .9), (.16, F5, .8)],
    'pronta': [(0, D5, .75), (.11, FS5, .8), (.22, A5, .85), (.36, D6, 1), (.37, A5, .5)],
}

def t(n): return np.arange(int(n * SR)) / SR

def modes(f, parts, length, attack):
    """Damped modes: (ratio, amplitude, decay s)."""
    x = t(length); y = np.zeros_like(x)
    for r, a, d in parts:
        if f * r < 15000:
            y += a * np.sin(2 * np.pi * f * r * x) * np.exp(-x / d)
    return y * np.minimum(1, x / attack)

def knock(length, lo, hi, d):
    """The strike: a short noise between lo and hi Hz."""
    n = int(length * SR); s = np.fft.rfft(rng.standard_normal(n)); f = np.fft.rfftfreq(n, 1 / SR)
    y = np.fft.irfft(s * np.exp(-((np.log(np.maximum(f, 1)) - np.log(np.sqrt(lo * hi))) / np.log(hi / lo)) ** 2 * 4), n)
    return y / np.abs(y).max() * np.exp(-t(length)[:n] / d)

def add(a, b, at=0.0):
    i = int(at * SR); out = np.zeros(max(len(a), i + len(b))); out[:len(a)] += a; out[i:i + len(b)] += b
    return out

def porcellana(f, short):
    k = .3 if short else 1
    f *= 2 if f < 1200 else 1
    y = modes(f, [(1, 1, .16 * k), (1.007, .5, .2 * k), (2.63, .26, .07 * k), (4.4, .06, .03 * k)], .9, .0008)
    return add(y, .25 * knock(.03, 2500, 8000, .004))

def acciaio(f, short, moment):
    k = {'ghiera': .12, 'passo': .5, 'stabile': .45}.get(moment, 1)
    x = t(2.4)
    y = modes(f, [(1, 1, .55 * k), (2.0, .16, .3 * k), (4.0, .2, .16 * k), (9.9, .03, .03 * k)], 2.4, .004)
    return y * (1 + .12 * np.sin(2 * np.pi * 5.2 * x))

def goccia(f, short):
    x = t(.5); d = .02 if short else .075
    sweep = f * (1 - .42 * np.exp(-x / .022))
    y = np.sin(2 * np.pi * np.cumsum(sweep) / SR) * np.exp(-x / d) * np.minimum(1, x / .003)
    if not short:  # the small drop that bounces
        y = add(y, .22 * np.sin(2 * np.pi * np.cumsum(sweep * 1.5) / SR) * np.exp(-x / .03) * np.minimum(1, x / .003), .055)
    return y

def legno(f, short):
    k = .3 if short else 1
    y = modes(f, [(1, 1, .17 * k), (3.93, .22, .035 * k), (9.3, .06, .012 * k)], .9, .0015)
    return add(y, .18 * knock(.03, 500, 2200, .006))

FAMILIES = {'porcellana': (porcellana, .10, .16), 'acciaio': (acciaio, .14, .35),
            'goccia': (goccia, .30, .30), 'legno': (legno, .10, .14)}

def room(y, wet, d):
    """A small room: a filtered noise tail with no bass."""
    n = int(d * 5 * SR); x = np.arange(n) / SR
    ir = rng.standard_normal(n) * np.exp(-x / d); m = len(y) + n
    f = np.fft.rfftfreq(m, 1 / SR)
    shape = 1 / (1 + (f / 3500) ** 2) * (f / 400) ** 2 / (1 + (f / 400) ** 2)
    w = np.fft.irfft(np.fft.rfft(y, m) * np.fft.rfft(ir, m) * shape, m)
    return np.pad(y, (0, n)) + wet * w / np.abs(w).max() * np.abs(y).max()

def aweight(y):
    f = np.fft.rfftfreq(len(y), 1 / SR); f2 = f ** 2
    a = 1.2589 * 12194 ** 2 * f2 ** 2 / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194 ** 2))
    return np.fft.irfft(np.fft.rfft(y) * a, len(y))

def loudness(y):
    """Perceived level: the loudest 100 ms, A-weighted."""
    p = np.concatenate([[0], np.cumsum(aweight(y) ** 2)]); w = min(int(.1 * SR), len(y))
    return 10 * np.log10((p[w:] - p[:-w]).max() / w + 1e-12)

def render(fam, moment):
    make, wet, d = FAMILIES[fam]; y = np.zeros(1)
    for at, f, a in MOMENTS[moment]:
        y = add(y, a * make(f, moment == 'ghiera', *([moment] if fam == 'acciaio' else [])), at)
    if moment == 'persa':  # switched off: no treble
        s = np.fft.rfft(y); y = np.fft.irfft(s / (1 + (np.fft.rfftfreq(len(y), 1 / SR) / 1400) ** 2), len(y))
    y = room(y, wet if moment != 'ghiera' else wet * .3, d)
    y *= 10 ** (((-30 if moment == 'ghiera' else -17) - loudness(y)) / 20)
    y *= min(1, .84 / np.abs(y).max())
    keep = np.nonzero(np.abs(y) > 10 ** (-56 / 20))[0][-1] + 1
    y = y[:keep]; n = min(int(.03 * SR), keep); y[-n:] *= np.linspace(1, 0, n)
    return y

if __name__ == '__main__':
    for fam in FAMILIES:
        for m in MOMENTS:
            y = render(fam, m)
            with wave.open(f'{sys.argv[1]}/{fam}_{m}.wav', 'wb') as w:
                w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((y * 32767).astype('<i2').tobytes())
            s = np.abs(np.fft.rfft(y)) ** 2; f = np.fft.rfftfreq(len(y), 1 / SR)
            print(f'{fam:11}{m:9} {len(y)/SR:4.2f}s peak {np.abs(y).max():.2f} loud {loudness(y):6.1f} centroid {(s*f).sum()/s.sum():5.0f} <200Hz {10*np.log10(s[f<200].sum()/s.sum()+1e-12):6.1f}dB')
