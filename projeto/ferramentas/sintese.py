"""Pecas para fazer sons por sintese."""
import numpy as np

SR, pi2 = 44100, 2 * np.pi
eixo = lambda d: np.arange(int(SR * d)) / SR


def linha(t, *pts):
    x, k = t / t[-1], np.array(pts, float)
    i = np.clip(np.searchsorted(k[:, 0], x, "right") - 1, 0, len(k) - 2)
    u = np.clip((x - k[i, 0]) / (k[i + 1, 0] - k[i, 0]), 0, 1)
    u = u * u * (3 - 2 * u)
    return k[i, 1] + (k[i + 1, 1] - k[i, 1]) * u


def lento(r, n, hz):
    m = max(4, int(n / SR * hz) + 3)
    return np.interp(np.linspace(0, m - 1, n), np.arange(m), r.uniform(-1, 1, m))


def filtro(x, baixo=0, alto=20000, ordem=4):
    f = np.fft.rfftfreq(len(x), 1 / SR)
    g = 1 / np.sqrt(1 + (f / alto) ** (2 * ordem))
    if baixo:
        g = g / np.sqrt(1 + (baixo / np.maximum(f, .01)) ** (2 * ordem))
    return np.fft.irfft(np.fft.rfft(x) * g, len(x))


def ruido(r, d, baixo, alto, ordem=2):
    return filtro(r.normal(0, 1, int(SR * d)), baixo, alto, ordem)


def eco(x, r, dur, alto, mistura):
    n = int(SR * dur)
    k = filtro(r.normal(0, 1, n) * np.exp(-6.2 * np.arange(n) / n), 25, alto, 2)
    N = 1 << int(np.ceil(np.log2(len(x) + n)))
    y = np.fft.irfft(np.fft.rfft(x, N) * np.fft.rfft(k, N), N)[:len(x) + n]
    y *= np.sqrt(np.mean(x ** 2)) / (np.sqrt(np.mean(y[:len(x)] ** 2)) + 1e-9)
    return np.concatenate([x, np.zeros(n)]) * (1 - mistura) + y * mistura


def um(x):
    return x / (np.max(np.abs(x)) + 1e-9)


def norma(x, pico=.88, forca=1.2, sobe=.01, desce=.3):
    x = np.tanh(um(x) * forca)
    n, m = int(SR * sobe), min(len(x) // 3, int(SR * desce))
    x[:n] *= np.linspace(0, 1, n)
    x[-m:] *= np.linspace(1, 0, m) ** 1.5
    return um(x) * pico


def junta(*partes):
    y = np.zeros(max(int(a * SR) + len(x) for a, x, _ in partes))
    for a, x, v in partes:
        y[int(a * SR):int(a * SR) + len(x)] += um(x) * v
    return y


def tom(t, f, fase=0):
    return np.sin(pi2 * np.cumsum(np.broadcast_to(f, t.shape)) / SR + fase)


def metal(r, d, base, cai=3.0, parciais=(1, 1.52, 2.31, 3.17, 4.05, 5.43, 6.8)):
    """chapa de metal batida"""
    t = eixo(d)
    return sum(tom(t, base * p * r.uniform(.985, 1.015)) * np.exp(-t * cai * (1 + .45 * i)) / (1 + .5 * i) for i, p in enumerate(parciais))


def roda(x, volta):
    """emenda o fim no comeco"""
    n = int(SR * volta)
    a = np.linspace(0, 1, n)
    y = x[:-n].copy()
    y[:n] = y[:n] * np.sqrt(a) + x[-n:] * np.sqrt(1 - a)
    return um(y)


def garganta(r, d, f0):
    """voz de radio sem palavras: silabas com vogais trocando"""
    t = eixo(d)
    f = f0 * (1 + .09 * lento(r, len(t), 3) + .02 * lento(r, len(t), 12))
    fase = pi2 * np.cumsum(f) / SR
    f1, f2 = 520 + 230 * lento(r, len(t), 4.5), 1350 + 600 * lento(r, len(t), 4)
    y = sum(np.sin(k * fase) * (np.exp(-((f * k - f1) / 130) ** 2) + .7 * np.exp(-((f * k - f2) / 220) ** 2) + .03) for k in range(1, 28))
    silaba = np.clip(.45 + 1.1 * lento(r, len(t), 7), 0, 1)
    return y * silaba * linha(t, (0, 0), (.06, 1), (.85, 1), (1, 0))
