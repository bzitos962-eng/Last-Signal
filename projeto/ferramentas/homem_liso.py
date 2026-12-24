"""O homem escuro, liso (sem cubos): escultura em volume, reduzida e aberta no Blender, pintada aqui.
Uso: python homem_liso.py            (faz tudo; o caminho do Blender fica em BLENDER)
Medidas em centimetros: cima = +Y, frente = -Z, mao direita dele = +X. 100 cm = 1 bloco.
Sai: assets/lastsignal/malhas/homem.malha, textures/entity/homem.png e homem_olhos.png. Quem desenha: cliente/Malha.java e cliente/Homem.java."""
import gzip, os, pathlib, struct, subprocess, sys, tempfile
import numpy as np
try:
    from PIL import Image
    from scipy import ndimage as nd
except ModuleNotFoundError:                                          # dentro do Blender nao precisa
    pass

AQUI = pathlib.Path(__file__).resolve().parent
RES = AQUI.parent / "src/main/resources/assets/lastsignal"
BLENDER = os.environ.get("BLENDER", r"C:\Program Files\Blender Foundation\Blender 5.3\blender.exe")
TMP = pathlib.Path(os.environ.get("HOMEM_TMP", tempfile.gettempdir())) / "homem_liso"
VOX, TEX, FACES = 0.42, 2048, 35000
MIN, MAX = np.array([-72., -1., -30.]), np.array([72., 338., 30.])
v3 = lambda *a: np.array(a, float)

# ------------------------------------------------------------------ ossos: nome, pai, junta, ponta
OSSOS = [("quadril", -1, (0, 165, 0), (0, 178, 0)), ("abdomen", 0, (0, 178, 0), (0, 207, 1)), ("peito", 1, (0, 207, 1), (0, 258, 3)),
         ("pescoco", 2, (0, 262, 4), (0, 295, 3)), ("cabeca", 3, (0, 299, 2.5), (0, 326, -2)), ("mandibula", 4, (0, 305, 0), (0, 292, -11))]
D = v3(.25, -.968, 0); D /= np.linalg.norm(D)                       # os bracos ficam um pouco abertos na escultura
L = v3(-D[1], D[0], 0)                                              # para fora da mao
OMBRO, COTOV = v3(20, 255, 3), v3(20, 255, 3) + D * 64
PULSO = COTOV + D * 70
DEDOS = [(-3.0, 10.5, 30), (-1.0, 12, 36), (1.1, 11.8, 34), (3.1, 10.5, 28)]     # lado, onde nasce, comprimento
for s, n in ((1, "d"), (-1, "e")):
    e = lambda p: tuple(np.asarray(p, float) * (s, 1, 1))
    b = len(OSSOS)
    OSSOS += [("braco_" + n, 2, e(OMBRO), e(COTOV)), ("ante_" + n, b, e(COTOV), e(PULSO)), ("mao_" + n, b + 1, e(PULSO), e(PULSO + D * 11))]
    for i, (l, a, c) in enumerate(DEDOS):
        k = len(OSSOS)
        p = PULSO + D * a + L * l
        q = D + L * (l * .035); q /= np.linalg.norm(q)
        OSSOS += [(f"dedo{i}_{n}", b + 2, e(p), e(p + q * c * .45)), (f"ponta{i}_{n}", k, e(p + q * c * .45), e(p + q * c))]
    k = len(OSSOS)
    p = PULSO + D * 3.5 - L * 2.6 + v3(0, 0, 1)
    q = D * .8 - L * .6 + v3(0, 0, .25); q /= np.linalg.norm(q)
    OSSOS += [("polegar0_" + n, b + 2, e(p), e(p + q * 8)), ("polegar1_" + n, k, e(p + q * 8), e(p + q * 8 + (D * .95 - L * .3) * 9))]
    k = len(OSSOS)
    OSSOS += [("coxa_" + n, 0, e((9.5, 163, 0)), e((10.5, 88, -3))), ("canela_" + n, k, e((10.5, 88, -3)), e((11, 9, 4))), ("pe_" + n, k + 1, e((11, 9, 4)), e((13, 3, -19)))]
NOME = {o[0]: i for i, o in enumerate(OSSOS)}


# ------------------------------------------------------------------ boca e dentes: um rasgo fino que sobe nos cantos; dentes compridos demais, tortos, um por um
CORTE = lambda x: 300 + 1.7 * np.clip(np.abs(x) / 5.4, 0, 1) ** 2


def arco(a, rx=5.4, rz=6.2):
    return v3(rx * np.sin(a), CORTE(5.4 * np.sin(a)), -4.6 - rz * np.cos(a))


def _dentes():
    """raiz, ponta, largura, se e de baixo"""
    g, T = np.random.default_rng(11), []
    for cima, n in ((1, 17), (0, 15)):
        for i, a in enumerate(np.linspace(-1.22, 1.22, n)):
            a += g.uniform(-.025, .025)
            if g.random() < .07:                                                 # um ou outro caiu
                continue
            c = (3.9 if cima else 3.5) * (1 - .42 * (abs(a) / 1.22) ** 2) * g.uniform(.78, 1.12)
            if cima and abs(abs(a) - .48) < .09:
                c *= 1.28                                                        # as presas
            r = arco(a, 4.75 if cima else 4.5, 5.5 if cima else 5.2) + (0, 2.5 if cima else -2.5, 0)
            T.append((r, r + v3(g.uniform(-.22, .22), -c if cima else c, g.uniform(-.35, .2)), g.uniform(.36, .45), not cima))
    return T


DENTES = _dentes()


# ------------------------------------------------------------------ barro
def ruido(p, escala, semente=0):
    g = np.random.default_rng(semente).random((48, 48, 48)).astype(np.float32)
    return nd.map_coordinates(g, [np.mod(p[..., i] / escala, 47) for i in range(3)], order=1, mode="wrap") * 2 - 1


class Barro:
    def __init__(s):
        s.n = np.ceil((MAX - MIN) / VOX).astype(int)
        s.pele, s.pano = (np.full(s.n, 30, np.float32) for _ in range(2))

    def eixo(s, lo, hi):
        a = np.clip(((lo - MIN) / VOX).astype(int), 0, s.n - 1)
        b = np.clip(((hi - MIN) / VOX).astype(int) + 2, a + 1, s.n)
        return tuple(slice(i, j) for i, j in zip(a, b)), np.stack(np.meshgrid(*[(MIN[i] + VOX * np.arange(a[i], b[i])).astype(np.float32) for i in range(3)], indexing="ij"), -1)

    def poe(s, f, lo, hi, k, onde="pele", tira=False):
        sl, p = s.eixo(np.asarray(lo) - k - 5, np.asarray(hi) + k + 5)
        c, d = getattr(s, onde), f(p)
        a = c[sl]
        if tira:
            h = np.maximum(k - np.abs(a + d), 0) / k
            c[sl] = np.maximum(a, -d) + h * h * k / 4
        else:
            h = np.maximum(k - np.abs(a - d), 0) / k
            c[sl] = np.minimum(a, d) - h * h * k / 4

    def cap(s, a, b, r0, r1=None, k=2., **kw):                       # osso ou musculo: capsula que afina
        a, b = np.asarray(a, float), np.asarray(b, float)
        r1 = r0 if r1 is None else r1
        m, ab = max(r0, r1), (b - a).astype(np.float32)

        def f(p):
            q = p - a.astype(np.float32)
            t = np.clip(q @ ab / (ab @ ab), 0, 1)
            return np.linalg.norm(q - t[..., None] * ab, axis=-1) - (r0 + (r1 - r0) * t)
        s.poe(f, np.minimum(a, b) - m, np.maximum(a, b) + m, k, **kw)

    def linha(s, pts, raios, k=2., **kw):
        raios = np.broadcast_to(raios, len(pts))
        for i in range(len(pts) - 1):
            s.cap(pts[i], pts[i + 1], raios[i], raios[i + 1], k, **kw)

    def ovo(s, c, r, k=2., gira=None, **kw):
        c, r = np.asarray(c, np.float32), np.asarray(r, np.float32)
        M = np.eye(3, dtype=np.float32) if gira is None else gira.astype(np.float32)

        def f(p):
            q = (p - c) @ M
            a, b = np.linalg.norm(q / r, axis=-1), np.linalg.norm(q / (r * r), axis=-1)
            return a * (a - 1) / np.maximum(b, 1e-6)
        m = r.max() if gira is not None else r
        s.poe(f, c - m, c + m, k, **kw)


def rz(g):
    a = np.radians(g)
    return np.array([[np.cos(a), -np.sin(a), 0], [np.sin(a), np.cos(a), 0], [0, 0, 1]])


def esculpir():
    b = Barro()
    X = lambda s, *p: v3(s * p[0], p[1], p[2])
    # tronco: peito de gente muito magra, a pele colada nas costelas, a barriga sugada embaixo do arco delas, a bacia saltada
    b.ovo((0, 239, 3), (13.6, 28, 10.2), 3)
    b.ovo((0, 252, 3.6), (16.2, 11, 8.4), 7)
    b.ovo((0, 224, 3.4), (12.8, 18, 9.2), 5)
    b.ovo((0, 192, 3.6), (9, 27, 6.2), 9)
    b.ovo((0, 169.5, 1.2), (13.4, 11, 8.6), 7)
    b.ovo((0, 203, -8.6), (7.6, 13, 4.4), 6, tira=True)
    for s in (1, -1):
        b.ovo(X(s, 12, 196, 1), (3, 10, 6), 5, tira=True)                       # a cintura entra
        for i in range(10):                                                      # costelas: descem para a frente e sobem de novo ate o osso do peito
            y, r = 258 - i * 4.9, 12.9 + 2.3 * np.sin(np.pi * (i + 1.5) / 11)
            f = np.radians(np.linspace(-80 + max(0, i - 5) * 13, 82, 14))
            pts = [X(s, r * np.cos(t), y + 9.5 * np.sin(t) + 6 * max(0, -np.sin(t) - .62) / .38, 3 + 10.7 * np.sin(t)) for t in f]
            b.linha(pts, np.linspace(.62, .95, 14), 2.3)
        b.linha([X(s, 1.4, 229, -7.8), X(s, 4.4, 222, -7.6), X(s, 8, 213.5, -5.6), X(s, 10.8, 206, -2)], [1.1, 1, .95, .7], 2.2)   # o arco onde elas acabam
        b.ovo(X(s, 7.8, 248.5, -5.6), (6.4, 6.6, 2.5), 4, gira=rz(-16 * s))          # o que sobrou do peito
        b.linha([X(s, 13.5, 244, -4.5), X(s, 17, 251, -1.5), X(s, 19.5, 256, 1)], [1.3, 1.6, 2], 3)                            # a pele do peito ate o braco
        b.linha([X(s, 1.2, 258, -5.8), X(s, 8, 261, -7.4), X(s, 15, 261.8, -3), X(s, 20.4, 260.4, 1.6)], [1.5, 1.15, 1.25, 1.8], 1.5)   # clavicula
        b.ovo(X(s, 8.5, 265, -3.5), (5.5, 2.6, 3.4), 2.4, tira=True)               # o buraco atras dela
        b.linha([X(s, 2.5, 275, 6), X(s, 9.5, 265, 6), X(s, 19, 259.5, 3.4)], [1.7, 2.3, 2.6], 5)                              # do pescoco ao ombro
        b.linha([X(s, 4, 262, 12), X(s, 15.5, 257, 12), X(s, 8.5, 231, 14.2), X(s, 4, 262, 12)], [1.3, 1.5, 1.1, 1.3], 2.2)    # omoplata
        b.linha([X(s, 5.5, 173, -7.4), X(s, 10.8, 178.6, -5), X(s, 13.4, 178, .4), X(s, 7.5, 176.5, 7.6)], [.8, 1.1, 1.1, .9], 4)  # bacia
        b.linha([X(s, 2.5, 219, -6), X(s, 2.9, 202, -3), X(s, 2.3, 179, -3.6)], [.9, 1.3, 1], 2.6)                              # barriga
        b.linha([X(s, 9, 205, 1), X(s, 7.9, 193, 1), X(s, 9.4, 180, -.5)], [1, 1.1, 1], 3.5)
        # pescoco: tendoes esticados
        b.linha([X(s, 1.8, 257, -6), X(s, 2.9, 276, -.6), X(s, 4.3, 303, 5.6)], [.9, .85, .9], 1.2)
        b.linha([X(s, 17, 259, 5), X(s, 5.4, 266, 7), X(s, 1.8, 279, 6.5)], [2, 1.7, 1.2], 4)
        # braco
        om, co, pu, dd, ll = (v * (s, 1, 1) for v in (OMBRO, COTOV, PULSO, D, L))
        z = lambda q: v3(0, 0, q)
        b.ovo(om + (s * .6, .4, 0), (4.8, 6.2, 5), 4.5)
        b.linha([om, om + dd * 22 + z(-1), om + dd * 44, co], [3.6, 3.7, 2.5, 2.9], 3)
        b.linha([om + dd * 8 + z(3), om + dd * 30 + z(3), co + z(2.4)], [2, 2, 1.4], 2)
        b.linha([co + z(3), co + dd * 4 + z(2.8)], [2, 1.4], 1.5)
        b.linha([co, co + dd * 14 + ll * .6, co + dd * 38, pu], [2.9, 3.3, 2.1, 2.0], 2.5)
        b.linha([co - ll * 1.4 + z(-1), co + dd * 26 - ll * 1.5 + z(-1.6), pu - ll * .8 + z(-1.3)], [1.3, 1.1, .7], 1)
        b.linha([co + ll * 1.8 + z(1), co + dd * 30 + ll * 1.5 + z(1), pu + ll * 1.8 + z(1)], [1.2, 1.2, 1.4], 1.2)
        # mao
        b.linha([pu, pu + dd * 5], [2.2, 2.4], 2)
        for i, (l, a, c) in enumerate(DEDOS):
            j0, j1 = (v3(*OSSOS[NOME[f"dedo{i}_" + ("d" if s > 0 else "e")]][q]) for q in (2, 3))
            j2 = v3(*OSSOS[NOME[f"ponta{i}_" + ("d" if s > 0 else "e")]][3])
            b.linha([pu + ll * l * .45, j0], [1.35, 1.35], 1.6)
            b.linha([pu + ll * l * .4 + z(-1.2), j0 + z(-1.1)], [.5, .6], .6)                                                     # tendao nas costas da mao
            m = j1 + (j2 - j1) * .55
            b.linha([j0, j0 * .5 + j1 * .5, j1, j1 * .5 + m * .5, m, m + (j2 - m) * .45], [1.35, .95, 1.2, .82, .98, .78], .7)
            b.cap(m + (j2 - m) * .4 + z(-.25), j2 + z(.7), .62, .18, .4)                                                          # unha comprida
        n = "d" if s > 0 else "e"
        j0, j1, j2 = v3(*OSSOS[NOME["polegar0_" + n]][2]), v3(*OSSOS[NOME["polegar0_" + n]][3]), v3(*OSSOS[NOME["polegar1_" + n]][3])
        b.linha([pu + dd * 1.5 - ll, j0, j0 * .5 + j1 * .5, j1, j2 * .6 + j1 * .4], [1.6, 1.7, 1.2, 1.35, .9], 1)
        b.cap(j2 * .55 + j1 * .45, j2, .7, .2, .4)
        # perna
        q, j, t = X(s, 9.5, 163, 0), X(s, 10.5, 88, -3), X(s, 11, 9, 4)
        m = lambda u, w=0., zz=0.: (q + (j - q) * u if u <= 1 else j + (t - j) * (u - 1)) + (s * w, 0, zz)
        b.linha([q, m(.25), m(.6), m(.9), j], [6.4, 5.8, 4.3, 3.6, 4.1], 4)
        b.linha([m(.15, 2, -2), m(.6, 1, -2), j + (0, 3, -2)], [2.4, 2, 1.8], 2.5)
        b.ovo(j + (0, 0, -2), (3, 3.6, 2.6), 2)
        b.linha([j, m(1.2, 0, 1.6), m(1.5, 0, 1), t], [3.8, 4, 2.6, 2.2], 2.5)
        b.linha([j + (0, -4, -2), m(1.5, 0, -1.9), t + (0, 3, -2)], [1.5, 1.2, 1.2], 1.2)
        b.linha([m(1.6, 0, 3), t + (0, -3, 4)], [1, 1.5], 1.5)
        b.linha([t + (0, -1, 3), t + (0, -5, 5)], [2.6, 2.8], 2)
        b.linha([t, X(s, 12, 5.5, -6), X(s, 12.6, 3, -13)], [2.6, 2.7, 2.4], 3)
        for i in range(5):
            w = (i - 2) * 1.75
            b.linha([X(s, 12 + w * .6, 3.6, -7), X(s, 12.6 + w, 2, -14 + i * .7), X(s, 13 + w * 1.25, 1.2, -19.5 + i * 1.3)], [1.2, 1.15, .9 if i else 1.15], .9)
    b.linha([(0, 257, -6.6), (0, 243, -8), (0, 230, -8)], [1.35, 1.25, .8], 2)
    b.ovo((0, 190, -3.4), (.7, 1.3, 1.6), .8, tira=True)                         # umbigo
    for i in range(20):                                                          # espinha
        y = 268 - i * 5
        b.ovo((0, y, 15 - max(0, 232 - y) * .11 - max(0, y - 252) * .33), (1.5, 1.7, 2.1), 1.6)
        z = 15 - max(0, 232 - y) * .11 - max(0, y - 252) * .33
        c = 2.5 + 6.5 * np.exp(-((y - 246) / 16) ** 2) * (1 if i % 2 else .7)
        b.cap((0, y, z + .6), (.8 * np.sin(i * 2.3), y - 1.2 + c * .35, z + c), 1.25, .3, 1.2)
    b.linha([(0, 255, 5), (0, 270, 4.6), (0, 287, 4), (0, 304, 4.4)], [4.8, 3, 2.7, 3.1], 2.4)
    b.linha([(0, 260, -2.4), (0, 276, .8), (0, 292, 1.2)], [1.5, 1.6, 1.4], 1.2)   # traqueia
    b.ovo((0, 281, -.6), (1.4, 1.9, 1.5), 1)

    # cabeca: rosto de gente morta, seco: testa estreita, orbitas fundas e caidas, macas saltadas, bochecha sugada, queixo fino
    b.ovo((0, 319.5, 2.4), (8.2, 9.8, 11.2), 3)
    b.ovo((0, 315, -3), (6.9, 9.4, 8), 5)
    b.ovo((1.8, 323.5, 6), (5.6, 5, 6.6), 4)                                      # cranio um pouco torto
    b.ovo((0, 304.5, -3.7), (6.3, 9, 7.5), 3)                                    # a pele esticada em cima dos dentes
    b.ovo((0, 296.6, -3.7), (5.7, 7, 7.1), 3)
    b.ovo((0, 300, 2.4), (5.6, 10, 5), 3)
    for s in (1, -1):
        b.linha([X(s, .9, 316.4, -10.6), X(s, 3.9, 317.8, -10.1), X(s, 6.9, 315.2, -6.6)], [.6, .95, .8], 1.8)                 # sobrancelha
        b.linha([X(s, 7.6, 310.5, 1.5), X(s, 7.2, 309.4, -4.4), X(s, 5, 307.8, -8), X(s, 2.6, 306.4, -9.4)], [.9, 1.2, 1.05, .7], 2)   # maca do rosto
        b.linha([X(s, 6.9, 307, 2), X(s, 5.9, 298.5, -.6), X(s, 3.6, 292.2, -6.4), (0, 290.4, -9.4)], [1.1, 1, 1, 1.2], 2.4)      # o osso do queixo
        b.ovo(X(s, 8, 311, 3), (.8, 2.9, 1.9), 1.2)                                  # orelha murcha
    b.ovo((0, 291.4, -8.8), (2.5, 2, 1.8), 2.6)
    b.linha([(0, 315.6, -10.4), (0, 311.5, -11.6), (0, 309.6, -11.2)], [.75, .7, .5], 1.6)                                       # nariz seco
    for s in (1, -1):
        b.ovo(X(s, 3.55, 312.7, -10.8), (2.7, 3.1, 5.4), 1.3, gira=rz(20 * s), tira=True)
        b.ovo(X(s, 8.7, 302.6, -4.4), (2.5, 4.6, 4), 2.6, tira=True)                 # bochecha
        b.ovo(X(s, 9.3, 317.5, -4.6), (2, 4, 4), 2.4, tira=True)
        b.ovo(X(s, .85, 308.8, -11.8), (.6, 1.5, 2.4), .4, gira=rz(14 * s), tira=True)
        for k, (x0, x1) in enumerate(((5.7, 5.5), (4.5, 3.9), (3.1, 2.3))):          # rugas da pele puxada para a boca
            b.linha([X(s, x0, 306.6 - k * .3, -6.2 - k * 1.7), X(s, x0 + .1, 304, -6.6 - k * 1.7)], [.25, .4], .9, tira=True)
            b.linha([X(s, x1, 297.2 - k * .5, -6 - k * 1.6), X(s, x1 - .6, 293.4, -5.4 - k * 1.6)], [.4, .25], .9, tira=True)
    b.ovo((0, 300, -5.2), (4.3, 4.2, 4.9), .8, tira=True)                         # por dentro
    a = np.linspace(-1.5, 1.5, 17)
    b.linha([arco(q, 5.6, 6.6) for q in a], [max(.35, 2.15 * np.cos(q * .98) ** .6) for q in a], .5, tira=True)
    b.linha([arco(q, 4.3, 4.9) for q in a[2:-2]], [max(.6, 2.3 * np.cos(q * .95) ** .6) for q in a[2:-2]], .5, tira=True)
    for l, y in ((1, 303.5), (-1, 296.5)):                                       # gengiva
        b.linha([arco(q, 4.3, 5) * (1, 0, 1) + (0, y + 1.3 * (abs(q) / 1.3) ** 2, 0) for q in a[2:-2]], .8, .6)
    b.cap((0, 307, .4), (0, 293, .4), 4, 3.4, 1.5)                                # o fundo da garganta
    for s in (1, -1):
        for x, z, w in ((5.25, -5.6, .3), (5.5, -4.5, .42)):                         # fiapos de pele no canto do rasgo
            b.linha([X(s, x, 304.4, z), X(s, x - .25, 301.4, z - .1), X(s, x - .1, 298.4, z)], [w + .3, w, w + .3], .6)

    # calca: rasgada, larga, caida na bacia
    for s in (1, -1):
        q, j, t = X(s, 9.2, 164, 0), X(s, 10.6, 88, -2.4), X(s, 11.2, 9, 4)
        b.linha([q, q * .6 + j * .4, j + (0, 6, 0), j + (0, -20, 2), t + (0, 18, 0)], [9.2, 8.6, 6.4, 7, 6.8], 3, onde="pano")
    b.ovo((0, 166, 1), (15.4, 9, 10.2), 5, onde="pano")
    sl, p = b.eixo(MIN, MAX)
    y = p[..., 1]
    ang = np.arctan2(p[..., 2], np.abs(p[..., 0]) - 10.5)
    sig = np.sign(p[..., 0])
    dobra = np.sin(ang * 3 + y * .10 + sig) * .55 + np.sin(ang * 5 - y * .16 + 2 * sig) * .4 + ruido(p * (1, .35, 1), 6, 5) * .9
    fora = b.pano + dobra * np.clip((172 - y) / 12, 0, 1)
    barra = 38 + 9 * sig + 7 * np.sin(ang * 4 + sig) + 6 * ruido(np.stack([ang * 6, y * .04, sig * 9], -1), 1, 8)
    cos = 171.5 - .35 * np.abs(p[..., 0]) + ruido(p, 5, 3)
    casca = np.maximum(np.maximum(fora, -(fora + 1.3)), np.maximum(barra - y, y - cos))
    rasgo = np.minimum(np.sqrt((p[..., 0] - 11) ** 2 + ((y - 92) * .45) ** 2 + (p[..., 2] + 10) ** 2) - 4.6, np.sqrt((p[..., 0] + 14) ** 2 + ((y - 122) * .3) ** 2 + (p[..., 2] + 7) ** 2) - 3.6)
    casca = np.maximum(casca, -rasgo - ruido(p, 2.2, 6) * .9)
    cinto = np.maximum(np.abs(y - cos + 1.6) - 1.1, np.abs(b.pano + .2) - 1)
    b.pano = np.minimum(casca, cinto).astype(np.float32)
    # pele: rugas e veias bem de leve
    b.pele += (ruido(p, 5, 1) * .22 + ruido(p * (1, .5, 1), 1.7, 2) * .13).astype(np.float32) * np.clip(1.4 - np.abs(b.pele), 0, 1)
    return b


def superficie(c):
    """redes de superficie: um ponto por cubinho cortado, quatro pontos por aresta"""
    d = c < 0
    n = np.array(c.shape) - 1
    soma, conta = np.zeros((*n, 3), np.float32), np.zeros(n, np.uint8)
    O = [(i, j, k) for i in (0, 1) for j in (0, 1) for k in (0, 1)]
    corta = lambda o: tuple(slice(o[i], o[i] + n[i]) for i in range(3))
    for a in range(3):
        for o in O:
            if o[a]:
                continue
            q = list(o); q[a] = 1
            va, vb = c[corta(o)], c[corta(q)]
            i = np.nonzero((va < 0) != (vb < 0))
            t = va[i] / (va[i] - vb[i])
            e = np.tile(np.array(o, np.float32), (len(t), 1)); e[:, a] = t
            soma[i] += e
            conta[i] += 1
    tem = np.nonzero(conta)
    num = np.full(n, -1, np.int64); num[tem] = np.arange(len(tem[0]))
    P = (np.stack(tem, -1) + soma[tem] / conta[tem][:, None]) * VOX + MIN
    Q = []
    for a in range(3):
        u, w = (a + 1) % 3, (a + 2) % 3
        s0, s1 = [slice(None)] * 3, [slice(None)] * 3
        s0[a], s1[a] = slice(0, -1), slice(1, None)
        x = d[tuple(s0)] != d[tuple(s1)]
        i = np.argwhere(x)
        i = i[(i[:, u] > 0) & (i[:, w] > 0) & (i[:, u] < n[u]) & (i[:, w] < n[w])]
        eu, ew = np.eye(3, dtype=int)[u], np.eye(3, dtype=int)[w]
        q = np.stack([num[tuple((i - eu - ew).T)], num[tuple((i - ew).T)], num[tuple(i.T)], num[tuple((i - eu).T)]], -1)
        dentro = d[tuple(i.T)]
        q[~dentro] = q[~dentro][:, ::-1]
        Q.append(q)
    return P.astype(np.float32), np.concatenate(Q)


def reduzir():
    """dentro do Blender: menos faces e a pele aberta num plano"""
    import bpy
    a = np.load(TMP / "alto.npz")
    saida = {}
    bpy.ops.wm.read_factory_settings(use_empty=True)
    objs = []
    for nome, faces in (("pele", int(FACES * .78)), ("pano", int(FACES * .22))):
        P, Q = a[nome + "_p"], a[nome + "_q"]
        m = bpy.data.meshes.new(nome)
        m.from_pydata(P.tolist(), [], Q.tolist())
        o = bpy.data.objects.new(nome, m)
        bpy.context.collection.objects.link(o)
        bpy.context.view_layer.objects.active = o
        o.select_set(True)
        if nome == "pele":                                                       # rosto e maos ficam com mais detalhe
            g = o.vertex_groups.new(name="g")
            y, x = P[:, 1], np.abs(P[:, 0])
            fino = (y > 288) | (x > 45) & (y < 142) & (y > 70)
            g.add(np.nonzero(~fino)[0].tolist(), 1, "REPLACE")
            g.add(np.nonzero(fino)[0].tolist(), .22, "REPLACE")
        d = o.modifiers.new("d", "DECIMATE")
        d.ratio = faces / (2 * len(Q))
        if nome == "pele":
            d.vertex_group = "g"
            d.vertex_group_factor = 1
        bpy.ops.object.modifier_apply(modifier="d")
        objs.append(o)
    for o in objs:
        o.select_set(True)
    bpy.ops.object.join()
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.uv.smart_project(angle_limit=1.15, island_margin=.0015, area_weight=.3)
    bpy.ops.object.mode_set(mode="OBJECT")
    o = bpy.context.view_layer.objects.active
    o.data.calc_loop_triangles()
    t = o.data.loop_triangles
    P = np.array([v.co for v in o.data.vertices], np.float32)
    F = np.array([f.vertices for f in t]); C = np.array([f.loops for f in t])
    uv = np.array([l.uv for l in o.data.uv_layers.active.data], np.float32)
    np.savez(TMP / "baixo.npz", P=P, F=F, UV=uv[C])
    print("REDUZIDO", len(P), len(F))


def pesos(P):
    """cada ponto segue o osso mais perto e, na junta, um pouco do vizinho"""
    dist = np.empty((len(OSSOS), len(P)), np.float32)
    for i, (n, pai, a, b) in enumerate(OSSOS):
        a, b = v3(*a), v3(*b)
        t = np.clip((P - a) @ (b - a) / ((b - a) @ (b - a)), 0, 1)
        dist[i] = np.linalg.norm(P - a - t[:, None] * (b - a), axis=1)
        if n in ("peito", "quadril", "abdomen"):
            dist[i] = np.linalg.norm((P - a - t[:, None] * (b - a)) * ((.45, 1, .6) if n == "peito" else (.55, 1, .7)), axis=1)
        if n == "mandibula":
            dist[i] = 999
        if n.startswith("coxa"):                                                 # a bacia e do quadril
            dist[i] += np.clip(P[:, 1] - 152, 0, 30) * .5
        if n[-2:] in ("_d", "_e"):
            dist[i][P[:, 0] * (1 if n[-1] == "d" else -1) < 0] = 999
    o0 = dist.argmin(0)
    viz = np.zeros((len(OSSOS), len(OSSOS)), bool)
    for i, o in enumerate(OSSOS):
        if o[1] >= 0:
            viz[i, o[1]] = viz[o[1], i] = True
    d2 = np.where(viz[o0].T, dist, 9999)
    o1 = d2.argmin(0)
    r = np.arange(len(P))
    largo = np.array([1. if o[0].startswith(("dedo", "ponta", "poleg")) else 2 if o[0].startswith("mao") else 5 for o in OSSOS])
    w = .5 * np.exp(-(d2[o1, r] - dist[o0, r]) / np.minimum(largo[o0], largo[o1]))
    # a boca: o que fica abaixo do corte segue a mandibula
    corte = CORTE(P[:, 0])
    frente = np.clip((.5 - P[:, 2]) / 5, 0, 1) * (P[:, 1] > 286)
    queixo = frente * np.clip((corte - P[:, 1]) / np.where((np.abs(P[:, 0]) < 5.6) & (P[:, 2] < -4.4), .5, 3.5), 0, 1) * np.clip((P[:, 1] - 286) / 2, 0, 1)
    perto = (queixo > 0) & np.isin(o0, [NOME["cabeca"], NOME["pescoco"]])
    o0 = np.where(perto, NOME["cabeca"], o0); o1 = np.where(perto, NOME["mandibula"], o1)
    return o0, o1, np.where(perto, queixo, w)


def pintar(b):
    a = np.load(TMP / "baixo.npz")
    P, F, UV = a["P"], a["F"], a["UV"] * .975                                  # a beirada da imagem fica para os dentes
    pega = lambda c, q: nd.map_coordinates(c, ((q - MIN) / VOX).T, order=1, mode="nearest")
    tudo = np.minimum(b.pele, b.pano)

    def normal(q, h=.6, c=tudo):
        g = np.stack([pega(c, q + e) - pega(c, q - e) for e in np.eye(3) * h], -1)
        return g / np.maximum(np.linalg.norm(g, axis=1, keepdims=True), 1e-6)
    # cada ponto da imagem sabe de que lugar do corpo ele e
    onde = np.full((TEX, TEX, 3), np.nan, np.float32)
    px = UV * TEX
    for f, t in zip(F, px):
        x0, y0 = np.maximum(np.floor(t.min(0)).astype(int) - 1, 0); x1, y1 = np.minimum(np.ceil(t.max(0)).astype(int) + 2, TEX)
        X, Y = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
        e1, e2 = t[1] - t[0], t[2] - t[0]
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-9:
            continue
        u = ((X - t[0, 0]) * e2[1] - (Y - t[0, 1]) * e2[0]) / det; w = ((Y - t[0, 1]) * e1[0] - (X - t[0, 0]) * e1[1]) / det
        m = (u >= -.02) & (w >= -.02) & (u + w <= 1.02)
        if m.any():
            onde[y0:y1, x0:x1][m] = P[f[0]] + u[m][:, None] * (P[f[1]] - P[f[0]]) + w[m][:, None] * (P[f[2]] - P[f[0]])
    cheio = ~np.isnan(onde[..., 0])
    q = onde[cheio]
    n = normal(q, .5)
    q = q - n * pega(tudo, q)[:, None]                                          # encosta na escultura cheia de detalhe
    n = normal(q, .45)
    larga = normal(q, 2.6)
    ao = np.ones(len(q), np.float32)                                            # sombra dos cantos fundos
    for d, f in ((.8, .55), (1.8, .4), (3.6, .3), (6.5, .2)):
        ao -= f * np.clip(d - pega(tudo, q + n * d), 0, d) / d
    ao = np.clip(ao, 0, 1)
    pano = pega(b.pano, q) < pega(b.pele, q)
    alto = np.clip(pega(tudo, q - n * 1.6) * -1 / 1.6, 0, 1)                    # osso perto da pele: quina fina
    y = q[:, 1]
    r1, r2, r3 = ruido(q, 9, 11) * .5 + .5, ruido(q * (1, .4, 1), 2.6, 12) * .5 + .5, ruido(q, .8, 13) * .5 + .5
    base = np.array([54, 49, 48.]) * (.72 + .5 * r1 + .22 * r2)[:, None]
    veia = np.clip(1 - np.abs(ruido(q * (1, .45, 1), 5.5, 14)) * 9, 0, 1) * r1
    base = base * (1 - .3 * veia[:, None]) + np.array([4, 0, 6.]) * veia[:, None]
    base *= (.88 + .24 * r3)[:, None]
    # rosto e peito de cadaver, cinza e manchado; carne viva embaixo das costelas; sangue seco na boca e nas maos
    rosto = np.clip((y - 286) / 8, 0, 1) * np.clip((5 - q[:, 2]) / 9, 0, 1)
    morto = np.clip(rosto + .5 * np.clip((y - 176) / 45, 0, 1) * np.clip(-q[:, 2] / 8, 0, 1), 0, 1) * (.55 + .6 * r1)
    base = base * (1 - morto[:, None]) + (np.array([108, 104, 101.]) * (.62 + .45 * r2 * r3 + .12 * r1)[:, None] * (1 - .55 * veia)[:, None]) * morto[:, None]
    pu = q * (np.sign(q[:, :1]) * [1, 0, 0] + [0, 1, 1]) - PULSO
    fio = np.clip(ruido(q * (1, .12, 1), 1.5, 21) * 1.6 + .35, 0, 1)                # escorre de cima para baixo
    labio = np.clip(1.5 - (np.abs(y - CORTE(q[:, 0])) - 2) / 1.1, 0, 1) * (np.abs(q[:, 0]) < 6.4) * (q[:, 2] < -3)
    sangue = .62 * labio * (.6 + .5 * r2)
    sangue += .8 * np.clip((298 - y) / 5, 0, 1) * np.clip((y - 226) / 66, 0, 1) * np.exp(-(q[:, 0] / 5) ** 2) * (q[:, 2] < 1) * fio
    sangue += (np.abs(q[:, 0]) > 40) * np.clip((pu @ D + 22) / 30, 0, 1) * (.35 + .65 * fio)
    sangue = np.clip(sangue, 0, .92)[:, None]
    base = base * (1 - sangue) + np.array([58, 9, 7.]) * (.55 + .7 * r2)[:, None] * sangue
    tecido = np.array([25, 26, 30.]) * (.7 + .5 * r1 + .3 * (np.sin(y * 9) * .5 + .5) * r3)[:, None]
    cor = np.where(pano[:, None], tecido, base)
    cor = np.where((y < 60)[:, None], cor * (1 - .4 * np.clip((60 - y) / 60, 0, 1) * r2)[:, None] + np.array([9, 6, 3.]) * (np.clip((60 - y) / 60, 0, 1) * r2)[:, None], cor)   # terra
    luz = np.clip(.62 + .55 * (n[:, 1] * .7 - n[:, 2] * .35) + .5 * ((n - larga) @ np.array([0, .8, -.5])), .18, 1.7)
    molhado = np.clip((n @ (v3(.15, .75, -.65) / 1.0)), 0, 1) ** 9 * np.where(pano, .15, 1) * (.4 + .6 * r2)
    cor = cor * (luz * (.12 + 1.05 * ao ** 1.5))[:, None] + np.array([46, 47, 50.]) * (molhado * ao)[:, None]
    olho = np.exp(-(((np.abs(q[:, 0]) - 3.55) / 2.9) ** 2 + ((y - 312.7) / 3.3) ** 2) ** 2) * (q[:, 2] < -4)
    cor *= (1 - .93 * olho)[:, None]
    dentro = (np.hypot(q[:, 0] / 4.95, (q[:, 2] + 4.6) / 5.75) < 1) & (np.abs(y - CORTE(q[:, 0])) < 4.6) & (q[:, 2] < 0)
    funda = np.clip((q[:, 2] + 9.4) / 4, 0, 1)
    cor[dentro] = (np.array([66, 17, 15.]) * ((1 - .85 * funda) * (.5 + .5 * r2) * (.35 + .65 * ao))[:, None])[dentro]
    unha = (np.abs(q[:, 0]) > 46) & ((pu @ D) > 35)
    cor[unha] *= .55
    img = np.zeros((TEX, TEX, 3), np.float32); img[cheio] = np.clip(cor, 2, 255)
    perto = nd.distance_transform_edt(~cheio, return_distances=False, return_indices=True)
    img = img[tuple(perto)]
    k = np.linspace(0, 1, TEX)[None, :, None]                                   # a faixa dos dentes: da raiz escura a ponta amarelada
    faixa = np.array([44, 22, 14.]) * (1 - np.clip(k / .45, 0, 1)) + np.array([150, 134, 100.]) * np.clip(k / .45, 0, 1) * (1 - .22 * k)
    n0 = TEX - int(TEX * .02)
    g = np.random.default_rng(5).uniform(.62, 1.08, (TEX - n0, 1, 1))
    img[n0:] = np.repeat(faixa, TEX - n0, 0) * nd.gaussian_filter1d(g, 1.5, axis=0) * (.9 + .1 * np.sin(k * 90))
    return P, F, UV, normal(P, 1.1), img


def esfera(c, r, n=10):
    a, t = np.meshgrid(np.linspace(0, 2 * np.pi, n * 2 + 1), np.linspace(0, np.pi, n + 1))
    N = np.stack([np.sin(t) * np.cos(a), np.sin(t) * np.sin(a), -np.cos(t)], -1).reshape(-1, 3)
    k = np.arange((n + 1) * (2 * n + 1)).reshape(n + 1, -1)
    return np.asarray(c) + N * r, N, np.stack([k[:-1, :-1], k[:-1, 1:], k[1:, 1:], k[1:, :-1]], -1).reshape(-1, 4)


def salvar(P, F, UV, N, img):
    o0, o1, w = pesos(P)
    chave = np.concatenate([F.reshape(-1, 1), np.round(UV.reshape(-1, 2) * 65536)], 1)
    _, um, volta = np.unique(chave, axis=0, return_index=True, return_inverse=True)
    f, uv = F.reshape(-1)[um], UV.reshape(-1, 2)[um]
    V = [np.concatenate([P[f], N[f], uv, w[f, None], o0[f, None], o1[f, None]], 1)]
    t = volta.reshape(-1, 3)
    Q = [np.stack([t[:, 0], t[:, 1], t[:, 2], t[:, 2]], -1)]
    total = len(f)
    lados, anel = 7, ((0, 1), (.3, 1.04), (.62, .86), (.86, .5), (1, .1))          # cada dente e uma peca propria, bem lisa
    for i, (r, q, w0, baixo) in enumerate(DENTES):
        e = q - r; c = np.linalg.norm(e); e = e / c
        fora = v3(r[0], 0, (r[2] + 4.6) * .8); fora /= np.linalg.norm(fora)
        lado = np.cross(e, fora); lado /= np.linalg.norm(lado); frente = np.cross(lado, e)
        g = np.linspace(0, 2 * np.pi, lados + 1)
        p, n, u = [], [], []
        for k, l in anel:
            d = np.cos(g)[:, None] * lado * w0 + np.sin(g)[:, None] * frente * w0 * .72
            p.append(r + e * c * k + d * l - frente * (.5 * k * k))
            m = np.cos(g)[:, None] * lado + np.sin(g)[:, None] * frente + e * (.25 + .5 * k)
            n.append(m / np.linalg.norm(m, axis=1, keepdims=True))
            u.append(np.stack([np.full(lados + 1, .02 + .96 * k), np.full(lados + 1, .984 + .012 * (i % 11) / 10)], -1))
        p, n, u = map(np.concatenate, (p, n, u))
        osso = NOME["mandibula" if baixo else "cabeca"]
        k = np.arange(len(p)).reshape(len(anel), -1)
        q4 = np.stack([k[:-1, :-1], k[:-1, 1:], k[1:, 1:], k[1:, :-1]], -1).reshape(-1, 4)
        a, b_, c_ = p[q4[0, 0]], p[q4[0, 1]], p[q4[0, 2]]
        if np.cross(b_ - a, c_ - a) @ n[q4[0, 0]] < 0:
            q4 = q4[:, ::-1]
        V.append(np.concatenate([p, n, u, np.zeros((len(p), 1)), np.full((len(p), 2), osso)], 1))
        Q.append(q4 + total); total += len(p)
    corpo = sum(map(len, Q))
    for s in (1, -1):                                                            # os olhos: imagem propria, o meio e virado para a frente
        p, n, q = esfera((s * 3.45, 312.5, -7.2), .8)
        d = np.stack([.5 - n[:, 0] * .5, .5 - n[:, 1] * .5], -1)
        d[n[:, 2] > 0] = .01
        V.append(np.concatenate([p, n, d, np.zeros((len(p), 1)), np.full((len(p), 2), NOME["cabeca"])], 1))
        Q.append(q + total); total += len(p)
    V, Q = np.concatenate(V).astype(np.float32), np.concatenate(Q)
    V[:, :3] /= 100
    s = lambda t: struct.pack(">H", len(t.encode())) + t.encode()
    dados = struct.pack(">i", len(OSSOS)) + b"".join(s(o[0]) + struct.pack(">i3f3f", o[1], *(c / 100 for c in o[2]), *(c / 100 for c in o[3])) for o in OSSOS)
    dados += struct.pack(">iii", len(V), len(Q), corpo) + V.astype(">f4").tobytes() + Q.astype(">i4").tobytes()
    (RES / "malhas").mkdir(exist_ok=True)
    (RES / "malhas/homem.malha").write_bytes(gzip.compress(dados, 9))
    # UV do Blender conta de baixo para cima; aqui a linha 0 da imagem e v = 0, e o jogo tambem pensa assim
    Image.fromarray(img.astype(np.uint8)).quantize(256, dither=Image.Dither.FLOYDSTEINBERG).save(RES / "textures/entity/homem.png", optimize=True)
    y, x = np.mgrid[0:128, 0:128] / 63.5 - 1                                     # olhos so brancos, sem pupila, um pouco mais escuros na beirada
    g = np.clip(236 - 70 * np.hypot(x, y) ** 3, 0, 255)
    Image.fromarray(np.stack([g, g, g * .98], -1).astype(np.uint8)).save(RES / "textures/entity/homem_olhos.png")
    print("homem:", len(V), "pontos", len(Q), "faces", (RES / "malhas/homem.malha").stat().st_size // 1024, "KB,", (RES / "textures/entity/homem.png").stat().st_size // 1024, "KB")
    np.savez(TMP / "final.npz", V=V, Q=Q, corpo=corpo)


if __name__ == "__main__":
    if "--reduzir" in sys.argv:
        reduzir()
    else:
        TMP.mkdir(parents=True, exist_ok=True)
        b = esculpir()
        s = {}
        for n in ("pele", "pano"):
            s[n + "_p"], s[n + "_q"] = superficie(getattr(b, n))
            print(n, len(s[n + "_p"]), flush=True)
        np.savez(TMP / "alto.npz", **s)
        r = subprocess.run([BLENDER, "-b", "--factory-startup", "-P", str(pathlib.Path(__file__)), "--", "--reduzir"], capture_output=True, text=True, encoding="utf-8", errors="replace")
        print([l for l in (r.stdout + r.stderr).splitlines() if "REDUZIDO" in l or "Error" in l or "line" in l], flush=True)
        salvar(*pintar(b))
