"""Todos os sons, por sintese (nada gravado nem baixado). Uso: python gerar_sons.py pasta_wav; depois blender -b --factory-startup --python converter_sons.py -- pasta_wav pasta_ogg"""
import json, os, pathlib, sys, wave, zlib
from sintese import *
RES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/lastsignal"
S = {}


def som(f):
    S[f.__name__] = f
    return f


def marimba(f, d=.55):
    t = eixo(d)
    return tom(t, f) * np.exp(-t * 9) + .35 * tom(t, f * 3.93) * np.exp(-t * 24) + .10 * tom(t, f * 9.2) * np.exp(-t * 60)


@som
def toque(r):
    """musiquinha de celular, em tom menor, saindo de um alto-falante pequeno"""
    n = lambda k: 659.26 * 2 ** (k / 12)
    f = [(0, 0), (.16, 3), (.32, 7), (.48, 3), (.64, 8), (.96, 7), (1.28, 0), (1.44, 3), (1.60, 7), (1.76, 3), (1.92, 2), (2.24, -1)]
    return norma(eco(filtro(junta(*[(a, marimba(n(k)), .9) for a, k in f]), 420, 7000), r, .35, 5000, .10), .6, 1.3)


@som
def mensagem(r):
    return norma(eco(filtro(junta((0, marimba(987.8, .4), .8), (.11, marimba(1318.5, .5), 1)), 420, 8000), r, .3, 5000, .1), .6)


@som
def chamando(r):
    """o tom de quem espera atenderem"""
    t = eixo(1.1)
    return norma(filtro(tom(t, 425) + .015 * ruido(r, 1.1, 400, 3000)[:len(t)], 300, 3000), .4, 1, .01, .03)


@som
def clique(r):
    t = eixo(.03)
    return norma(filtro(ruido(r, .03, 900, 5200)[:len(t)] * np.exp(-t * 260) + .5 * tom(t, 1500) * np.exp(-t * 300), 500, 6000), .5, 1, .001, .01)


@som
def celular(r):
    t = eixo(.9)
    treme = np.sign(np.sin(pi2 * 27 * t)) * .3 + 1
    y = (tom(t, 168) + .6 * tom(t, 336) + .3 * tom(t, 504)) * treme * linha(t, (0, 0), (.04, 1), (.9, 1), (1, 0))
    return norma(filtro(np.tanh(y * 2) + .2 * ruido(r, .9, 200, 1500)[:len(t)], 90, 1700), .6)


@som
def bipe(r):
    t = eixo(.085)
    return norma((tom(t, 1240) + .35 * tom(t, 2480)) * np.exp(-t * 26), .6, 1.1, .002, .02)


@som
def bipe_estranho(r):
    t = eixo(.2)
    return norma(filtro((tom(t, 700 + 260 * np.sin(pi2 * 31 * t)) + .5 * tom(t, 466)) * np.exp(-t * 11), 200, 3600), .6, 2, .003, .05)


@som
def voz_miller(r):
    """voz de telefone, calma e grave, sem palavras"""
    y = np.concatenate([garganta(r, 1.5, 92), np.zeros(int(SR * .16)), garganta(r, 1.7, 88)])
    y = filtro(np.tanh(um(y) * 1.8), 330, 2500)
    return norma(um(y) + .035 * ruido(r, len(y) / SR + .01, 400, 3200)[:len(y)], .55)


@som
def voz_agua(r):
    """alguem falando por baixo da agua, devagar, com bolhas e respiracao"""
    d = 4.2
    t = eixo(d)
    v = np.concatenate([np.zeros(int(SR * .5)), garganta(r, 3.2, 74)])
    v = np.pad(v, (0, len(t) - len(v)))
    v = filtro(np.tanh(um(v) * 2), 180, 760) * (1 + .35 * np.sin(pi2 * 5.3 * t))
    agua = ruido(r, d, 90, 520)[:len(t)] * (.6 + .4 * lento(r, len(t), 2.2))
    sopro = ruido(r, d, 300, 1300)[:len(t)] * np.clip(np.sin(pi2 * t / 2.1), 0, 1) ** 2
    bolhas = np.zeros(len(t))
    for _ in range(34):
        n = eixo(r.uniform(.03, .09)); i = r.integers(0, len(t) - len(n)); f = r.uniform(260, 780)
        bolhas[i:i + len(n)] += tom(n, f * (1 + 5 * n)) * np.sin(np.pi * n / n[-1]) * r.uniform(.2, 1)
    return norma(eco(um(v) + .5 * um(agua) + .35 * um(sopro) + .4 * um(bolhas), r, 1.0, 900, .3), .6)


@som
def batidas(r):
    """tres pancadas lentas numa porta de madeira"""
    def p(f):
        t = eixo(.4)
        return (tom(t, 78 * f) * np.exp(-t * 17) + .6 * tom(t, 171 * f) * np.exp(-t * 26) + .5 * ruido(r, .4, 120, 1500)[:len(t)] * np.exp(-t * 60))
    return norma(eco(junta((0, p(1), .9), (.85, p(.97), .95), (1.7, p(.92), 1)), r, .8, 700, .22), .9, 1.6, .001)


@som
def galho(r):
    """galho seco quebrando la longe"""
    y = [(0, ruido(r, .05, 500, 4500) * np.exp(-eixo(.05) * 110), 1)]
    for _ in range(5):
        n = eixo(.03); y.append((r.uniform(.03, .32), ruido(r, .03, 700, 5000)[:len(n)] * np.exp(-n * 180), r.uniform(.2, .6)))
    return norma(eco(junta(*y), r, 1.5, 1500, .38), .8, 1.3, .001)


@som
def vento(r):
    """vento nas copas: sem apito, so o corpo grave e o farfalhar; emenda sozinho"""
    d = 27
    t = eixo(d)
    f = .5 + .5 * lento(r, len(t), .22)
    y = um(ruido(r, d, 45, 260)[:len(t)]) * (.35 + .65 * f) + .30 * um(ruido(r, d, 380, 1700)[:len(t)]) * f ** 2 * (.8 + .2 * lento(r, len(t), 5)) + .12 * tom(t, 49 + 1.2 * lento(r, len(t), .3)) * (1 - f)
    return roda(y, 5) * .6


@som
def motor(r):
    """motor velho de caminhonete, rodando; emenda sozinho"""
    d = 5
    t = eixo(d)
    giro = pi2 * 31 * t + .35 * np.cumsum(lento(r, len(t), 2)) / SR * pi2
    y = np.zeros(len(t))
    for k, a in ((.5, .5), (1, 1), (1.5, .45), (2, .7), (3, .4), (4, .3), (6, .16)):
        y += a * np.sin(giro * k + r.uniform(0, 6))
    bate = np.clip(np.sin(giro * 2), 0, 1) ** 6
    return roda(np.tanh(um(y) * 1.6) * .6 + .5 * bate * um(ruido(r, d, 200, 1900)[:len(t)]) + .16 * um(ruido(r, d, 60, 500)[:len(t)]), 1) * .5


@som
def freada(r):
    """pneu arrastando no asfalto molhado"""
    t = eixo(1.3)
    f = 880 - 210 * t + 22 * lento(r, len(t), 18)
    y = np.sin(np.cumsum(f) / SR * pi2) + .5 * np.sin(np.cumsum(f * 1.51) / SR * pi2)
    y = y * (.6 + .4 * lento(r, len(t), 40)) + 1.1 * um(ruido(r, 1.3, 600, 4200)[:len(t)])
    return norma(eco(y * linha(t, (0, 0), (.05, 1), (.9, .8), (1.3, 0)), r, .8, 2500, .15), .6)


@som
def buzina(r):
    t = eixo(.75)
    y = sum(a * np.sign(np.sin(pi2 * f * t)) for f, a in ((349, .5), (440, .5))) + .4 * tom(t, 349)
    return norma(eco(filtro(y * linha(t, (0, 0), (.03, 1), (.62, 1), (.75, 0)), 300, 3200), r, 1.2, 2200, .22), .6)


@som
def porta_carro(r):
    t = eixo(.4)
    y = tom(t, 92) * np.exp(-t * 22) + .8 * um(ruido(r, .4, 90, 900)[:len(t)]) * np.exp(-t * 30) + .25 * um(ruido(r, .4, 1500, 5000)[:len(t)]) * np.exp(-t * 70)
    return norma(eco(y, r, .4, 1200, .12), .85, 1.4, .001)


pasta = sys.argv[1]
os.makedirs(pasta, exist_ok=True)
for n, f in S.items():
    x = f(np.random.default_rng(zlib.crc32(n.encode())))
    with wave.open(f"{pasta}/{n}.wav", "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(x, -1, 1) * 32700).astype("<i2").tobytes())
    print(n, round(len(x) / SR, 2), "s")
LEG = ("toque", "celular", "mensagem", "batidas", "galho")                         # as legendas estao em gerar_textos.py
(RES / "sounds.json").write_text(json.dumps({n: {"sounds": [{"name": f"lastsignal:{n}", "stream": n == "vento"}], **({"subtitle": f"subtitles.lastsignal.{n}"} if n in LEG else {})} for n in S}, indent=1), encoding="utf-8")
