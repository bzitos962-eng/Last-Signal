"""O Observador: modelo, textura e o codigo do desenho (Homem.java), tudo feito aqui.
Uso: python observador.py
O corpo tem 89 px de altura e e desenhado com escala 0.52 (2,9 blocos). O atlas e 256 x 256, 1 texel por px do modelo.
Cada caixa recebe um pedaco do atlas (layout de cubo comum: 2(d+w) por d+h)."""
import math, pathlib, zlib
import numpy as np
from PIL import Image, ImageDraw

RAIZ = pathlib.Path(__file__).resolve().parent.parent
RES = RAIZ / "src/main/resources/assets/lastsignal"
TEX = 256

# ------------------------------------------------------------------ esqueleto e caixas
PARTES = {}
CAIXAS = []


def parte(nome, pai, pivo):
    PARTES[nome] = {"pai": pai, "pivo": tuple(float(v) for v in pivo), "filhos": []}
    if pai:
        PARTES[pai]["filhos"].append(nome)


def cx(parte_, nome, x, y, z, w, h, d, tipo="pele", **kw):
    CAIXAS.append({"parte": parte_, "nome": nome, "min": (float(x), float(y), float(z)), "dim": (float(w), float(h), float(d)), "tipo": tipo, **kw})


def espelho(parte_base, nome, x, y, z, w, h, d, tipo="pele", **kw):
    """caixa do lado direito (x >= 0) e a copia do lado esquerdo; parte_base ganha sufixo _d / _e"""
    cx(parte_base + "_d", nome + "_d", x, y, z, w, h, d, tipo, **kw)
    cx(parte_base + "_e", nome + "_e", -(x + w), y, z, w, h, d, tipo, **kw)


parte("raiz", None, (0, 0, 0))
parte("quadril", "raiz", (0, -41, 0))
parte("abdomen", "quadril", (0, -46, 0))
parte("peito", "abdomen", (0, -54.5, 0))
parte("pescoco", "peito", (0, -71.5, 0))
parte("cabeca", "pescoco", (0, -79, -0.5))
parte("farrapos", "quadril", (0, -44, 0))

DNA = 9.5
for s, sf in ((1, "d"), (-1, "e")):
    parte("braco_" + sf, "peito", (s * DNA, -70, 0))
    parte("ante_" + sf, "braco_" + sf, (s * DNA, -53, 0))
    parte("mao_" + sf, "ante_" + sf, (s * DNA, -34, 0))
    for i, fx in enumerate((8.35, 9.15, 9.9, 10.6)):
        parte(f"dedo{i + 1}_{sf}", "mao_" + sf, (s * fx, -30.8, -0.1))
        parte(f"ponta{i + 1}_{sf}", f"dedo{i + 1}_{sf}", (s * fx, -27.7, -0.1))
    parte("polegar_" + sf, "mao_" + sf, (s * 8.05, -32.2, -0.2))
    parte("coxa_" + sf, "raiz", (s * 3.5, -40, 0))
    parte("canela_" + sf, "coxa_" + sf, (s * 3.5, -23, 0))
    parte("pe_" + sf, "canela_" + sf, (s * 3.5, -4, 0))

# --- tronco
cx("quadril", "bacia", -6, -46, -3, 12, 7, 7)
cx("quadril", "osso_quadril_d", 6, -43, -3, 1, 3, 4)
cx("quadril", "osso_quadril_e", -7, -43, -3, 1, 3, 4)
cx("abdomen", "cintura_baixa", -4, -49, -2, 8, 4, 5)
cx("abdomen", "cintura_alta", -5, -55, -3, 10, 7, 6)
cx("peito", "torax_baixo", -6, -62, -3, 12, 8, 7, tipo="pele", detalhe="torax_baixo")
cx("peito", "torax_cima", -7, -70, -4, 14, 9, 8, tipo="pele", detalhe="torax_cima")
cx("peito", "ombros", -9, -72, -2, 18, 3, 5)
cx("peito", "corcunda", -5, -71, 4, 10, 10, 2)
cx("peito", "corcova", -3, -75, 2, 6, 6, 2)
cx("peito", "esterno", -1, -68, -5, 2, 10, 1)
cx("peito", "clavicula_d", 2, -71, -5, 6, 1, 1)
cx("peito", "clavicula_e", -8, -71, -5, 6, 1, 1)

# --- pescoco e cabeca
cx("pescoco", "pescoco", -2, -79, -2, 4, 9, 4)
cx("pescoco", "pombo", -1, -76, -3, 2, 2, 1)
cx("cabeca", "cranio", -4, -89, -5, 8, 10, 9, detalhe="cranio")
cx("cabeca", "occipital", -3, -86, 4, 6, 6, 2)
cx("cabeca", "sobrancelha", -4, -86, -6, 8, 2, 1)
cx("cabeca", "olho_e", -3, -84, -5.5, 2, 2, 1)
cx("cabeca", "olho_d", 1, -84, -5.5, 2, 2, 1)
cx("cabeca", "nariz_ponte", -0.5, -84, -6, 1, 3, 1)
cx("cabeca", "nariz_ponta", -1, -81, -6, 2, 1, 1)
cx("cabeca", "macico_d", 2, -83, -6, 2, 2, 2)
cx("cabeca", "macico_e", -4, -83, -6, 2, 2, 2)
cx("cabeca", "maxila", -3, -81, -6, 6, 2, 2)
cx("cabeca", "mandibula", -3, -79, -6, 6, 2, 4)
cx("cabeca", "queixo", -2, -79, -7, 4, 2, 1)
cx("cabeca", "orelha_d", 4, -84, -1, 1, 3, 2)
cx("cabeca", "orelha_e", -5, -84, -1, 1, 3, 2)

# --- bracos
espelho("braco", "deltoide", 7.5, -73, -2, 4, 4, 4)
espelho("braco", "braco_a", 8, -70, -2, 3, 11, 4)
espelho("braco", "braco_b", 8, -59, -1, 3, 6, 3)
espelho("braco", "cotovelo", 8, -55, -2, 3, 3, 4)
espelho("ante", "antebraco_a", 8, -53, -2, 3, 9, 4)
espelho("ante", "antebraco_b", 8.5, -44, -1, 2, 9, 2)
espelho("ante", "pulso", 8.5, -36, -1, 2, 2, 2)
cx("ante_e", "faixa_braco_a", -11.5, -50, -2.5, 4, 3, 5, tipo="pano")
cx("ante_e", "faixa_braco_b", -11.5, -46, -2.5, 4, 1, 5, tipo="pano")
espelho("mao", "palma", 8, -34, -1, 3, 4, 2)

for sf, s in (("d", 1), ("e", -1)):
    for i, fx in enumerate((8.35, 9.15, 9.9, 10.6)):
        X = s * fx - 0.25
        cx(f"dedo{i + 1}_{sf}", f"dedo{i + 1}_{sf}", X, -30.9, -0.35, 0.5, 3.2, 0.5, detalhe="dedo")
        cx(f"ponta{i + 1}_{sf}", f"ponta{i + 1}_{sf}", X + 0.02 * s, -27.7, -0.3, 0.46, 2.0, 0.5, detalhe="ponta")
        cx(f"ponta{i + 1}_{sf}", f"unha{i + 1}_{sf}", X + 0.08 * s, -25.7, -0.22, 0.3, 1.5, 0.36, detalhe="ponta")
    cx(f"polegar_{sf}", f"polegar_{sf}", s * 7.55 - (0.5 if s > 0 else 0), -32.3, -0.45, 0.5, 2.2, 0.5) if s > 0 else cx(f"polegar_{sf}", f"polegar_{sf}", -8.05, -32.3, -0.45, 0.5, 2.2, 0.5)
    cx(f"polegar_{sf}", f"polegar_ponta_{sf}", (7.3 if s > 0 else -7.8), -30.2, -0.5, 0.5, 1.9, 0.5)

# --- pernas
espelho("coxa", "coxa_a", 1, -41, -3, 5, 10, 6)
espelho("coxa", "coxa_b", 1.5, -31, -2, 4, 8, 5)
espelho("coxa", "joelho", 1.5, -24, -3, 4, 2, 6)
espelho("canela", "barriga", 1.5, -23, -2, 4, 7, 6)
espelho("canela", "canela", 2, -16, -2, 3, 11, 4)
espelho("canela", "crista", 3, -16, -3, 1, 10, 1)
espelho("canela", "tornozelo", 2, -6, -2, 3, 2, 4)
cx("canela_e", "faixa_perna_a", -5.5, -16, -2.5, 4, 4, 5, tipo="pano")
cx("canela_e", "faixa_perna_b", -5.5, -11, -2.5, 4, 1, 5, tipo="pano")
espelho("pe", "calcanhar", 1.5, -4, 0, 4, 4, 4)
espelho("pe", "pe_meio", 1.5, -4, -4, 4, 3, 5)
espelho("pe", "pe_frente", 1.5, -3, -7, 4, 3, 4)
for i, (tx, tw, tz) in enumerate(((1.5, 0.6, -8.8), (2.25, 0.65, -9.2), (3.05, 0.65, -9.0), (3.85, 0.6, -8.6))):
    for sf, s in (("d", 1), ("e", -1)):
        cx(f"pe_{sf}", f"dedo_pe_{i}_{sf}", s * tx - (tw if s < 0 else 0), -1.6, tz, tw, 1.6, 1.9)

# --- farrapos na cintura (saias rasgadas, com recortes na textura)
cx("farrapos", "cinto", -7, -47, -4, 14, 4, 9, tipo="pano")
FRENTE = [(-6, -5, 2, 9), (-3, -5, 2, 6), (-1, -5, 2, 12), (2, -5, 2, 8), (5, -5, 1, 4)]
COSTAS = [(-6, 5, 2, 8), (-2, 5, 2, 4), (1, 5, 2, 11), (4, 5, 2, 7)]
for i, (x, z, w, h) in enumerate(FRENTE):
    cx("farrapos", f"trapo_frente_{i}", x, -44 - h, z, w, h, 1, tipo="pano", rasgado=True)
for i, (x, z, w, h) in enumerate(COSTAS):
    cx("farrapos", f"trapo_costas_{i}", x, -44 - h, z, w, h, 1, tipo="pano", rasgado=True)
for i, (z, w, h) in enumerate(((-3, 2, 10), (0, 2, 6), (2, 2, 8))):
    for sf, s in (("d", 1), ("e", -1)):
        x = 7 if s > 0 else -8
        cx("farrapos", f"trapo_lado_{i}_{sf}", x, -44 - h, z, 1, h, w, tipo="pano", rasgado=True)

# ------------------------------------------------------------------ atlas
def alocar():
    ordem = sorted(CAIXAS, key=lambda b: -(int(math.ceil(2 * (b["dim"][0] + b["dim"][2]))) * int(math.ceil(b["dim"][1] + b["dim"][2]))))
    x, y, linha = 1, 1, 0
    for b in ordem:
        w, h, d = b["dim"]
        W, H = int(math.ceil(2 * (w + d))), int(math.ceil(h + d))
        if x + W + 1 > TEX:
            x, y, linha = 1, y + linha + 1, 0
        b["uv"] = (x, y)
        b["bloco"] = (W, H)
        x += W + 1
        linha = max(linha, H)
    assert y + linha + 1 <= TEX, f"atlas nao cabe: y={y + linha}"


assert len({b["nome"] for b in CAIXAS}) == len(CAIXAS), "nome de caixa repetido"
assert all(b["parte"] in PARTES for b in CAIXAS), [b["parte"] for b in CAIXAS if b["parte"] not in PARTES][:5]
alocar()

PELE = np.array([37, 33, 33], float)
PANO = np.array([32, 30, 34], float)


def ruido(h, w, cx_, cy_, seed):
    rng = np.random.default_rng(seed)
    gh, gw = max(2, int(math.ceil(h / cy_)) + 2), max(2, int(math.ceil(w / cx_)) + 2)
    g = rng.normal(0, 1, (gh, gw)).astype("float32")
    ys, xs = np.linspace(0, gh - 1.001, h), np.linspace(0, gw - 1.001, w)
    y0, x0 = ys.astype(int), xs.astype(int)
    fy, fx = (ys - y0)[:, None], (xs - x0)[None, :]
    a, b, c, d = g[y0][:, x0], g[y0][:, x0 + 1], g[y0 + 1][:, x0], g[y0 + 1][:, x0 + 1]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def bloco_pele(W, H, seed, tom=1.0):
    y = np.linspace(0, 1, H)[:, None]
    lum = 1 + .20 * ruido(H, W, 5, 7, seed) + .12 * ruido(H, W, 2, 2.5, seed + 1) + .05 * ruido(H, W, 0.8, 0.8, seed + 2) + .10 * ruido(H, W, 1.2, 9, seed + 3)
    lum *= 1.10 - 0.20 * y
    cor = PELE * tom * lum[..., None]
    cor[..., 0] *= 1.04
    cor[..., 2] *= .95
    return np.concatenate([cor, np.full((H, W, 1), 255.0)], -1)


def bloco_pano(W, H, seed, tom=1.0):
    yy, xx = np.mgrid[0:H, 0:W]
    trama = .93 + .13 * (((xx + yy) % 2) == 0) + .06 * np.sin(yy * 1.7 + xx * .25)
    manchas = 1 + .20 * ruido(H, W, 5, 5, seed) + .09 * ruido(H, W, 1.4, 1.4, seed + 1)
    lum = trama * manchas * (1.06 - .12 * yy / max(1, H - 1))
    cor = PANO * tom * lum[..., None]
    cor[..., 2] *= 1.07
    return np.concatenate([cor, np.full((H, W, 1), 255.0)], -1)


def painel(b, face):
    """retangulo (u, v, w, h) de uma face dentro do atlas"""
    u, v = b["uv"]
    w, h, d = b["dim"]
    return {"d": (u + d, v, w, d), "u": (u + d + w, v, w, d), "o": (u, v + d, d, h), "n": (u + d, v + d, w, h), "l": (u + d + w, v + d, d, h), "s": (u + 2 * d + w, v + d, w, h)}[face]


def px(b, face, lx, ly, cor, a=None):
    """pinta o texel (lx, ly) do painel (coordenadas em px do modelo, float)"""
    ox, oy, fw, fh = painel(b, face)
    if lx < 0 or ly < 0 or lx >= fw - 0.001 or ly >= fh - 0.001:
        return
    X = int(math.floor(ox + lx)); Y = int(math.floor(oy + ly))
    bloco = BLOCO[b["nome"]]
    U, V = b["uv"]
    bloco[Y - V, X - U, :3] = cor
    if a is not None:
        bloco[Y - V, X - U, 3] = a


def muda(b, face, lx, ly, fator):
    ox, oy, fw, fh = painel(b, face)
    if lx < 0 or ly < 0 or lx >= fw - 0.001 or ly >= fh - 0.001:
        return
    X = int(math.floor(ox + lx)); Y = int(math.floor(oy + ly))
    bloco = BLOCO[b["nome"]]
    U, V = b["uv"]
    bloco[Y - V, X - U, :3] *= fator


def linha(b, face, x0, y0, x1, y1, cor, a=None, fator=None):
    n = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
    for i in range(n + 1):
        k = i / n
        lx, ly = x0 + (x1 - x0) * k, y0 + (y1 - y0) * k
        if fator is not None:
            muda(b, face, lx, ly, fator)
        else:
            px(b, face, lx, ly, cor, a)


ATLAS = np.zeros((TEX, TEX, 4), float)
ATLAS[..., :3] = (16, 15, 16)
ATLAS[..., 3] = 255
OLHOS = np.zeros((TEX, TEX, 4), np.uint8)
BLOCO = {}

# ---- pinta cada caixa
for i, b in enumerate(CAIXAS):
    W, H = b["bloco"]
    seed = zlib.crc32(b["nome"].encode())
    rng = np.random.default_rng(seed)
    if b["tipo"] == "pano":
        bloco = bloco_pano(W, H, seed, tom=1.0 if b.get("rasgado") else 0.96)
    else:
        bloco = bloco_pele(W, H, seed, tom=1.0)
    BLOCO[b["nome"]] = bloco

# ---- detalhes
por_nome = {b["nome"]: b for b in CAIXAS}


def cranio():
    b = por_nome["cranio"]
    bl = BLOCO["cranio"]
    w, h, d = b["dim"]
    U, V = b["uv"]
    # testa mais clara, linhas de expressao
    for ly in range(1, 4):
        for lx in range(1, 7):
            muda(b, "n", lx + .5, ly + .5, 1.10 - .03 * ly)
    for lx in (2.5, 3.5, 4.5, 5.5):                       # vinco vertical entre as sobrancelhas
        muda(b, "n", lx, 3.5, .70)
    linha(b, "n", 3.3, 3.0, 3.0, 5.0, (0, 0, 0), fator=.72)
    # orbitas fundas
    for cx0, cx1 in ((1, 3), (5, 7)):
        for ly in range(5, 8):
            for lx in range(cx0, cx1):
                px(b, "n", lx + .5, ly + .5, (6, 5, 7))
        muda(b, "n", cx0 + .2, 4.5, .62); muda(b, "n", cx1 - .2, 4.5, .62)   # canto de cima
        muda(b, "n", cx0 + .5, 7.5, .55); muda(b, "n", cx1 - .5, 7.5, .55)
    # osso da bochecha e malar
    for ly in range(7, 9):
        muda(b, "n", 0.5, ly + .5, 1.42); muda(b, "n", 7.5, ly + .5, 1.42)
        for lx in (1.5, 2.5, 5.5, 6.5):
            muda(b, "n", lx, ly + .5, .74)
    # ponte do nariz e sombra ao lado
    for ly in range(4, 8):
        muda(b, "n", 3.5, ly + .5, 1.20); muda(b, "n", 4.5, ly + .5, 1.12)
    for ly in range(6, 9):
        muda(b, "n", 2.5, ly + .5, .78); muda(b, "n", 5.5, ly + .5, .78)
    # sem boca: a pele e lisa e fundida, so uma sombra de vinco sob o nariz
    linha(b, "n", 3.2, 8.2, 3.5, 9.6, (0, 0, 0), fator=.78)
    linha(b, "n", 4.8, 8.2, 4.5, 9.6, (0, 0, 0), fator=.78)
    for lx in (2.5, 3.5, 4.5, 5.5):
        muda(b, "n", lx, 9.1, .88)
    muda(b, "n", 2.5, 8.5, .86); muda(b, "n", 5.5, 8.5, .86)
    # o resto do cranio: marcas de couro cabeludo, veias
    for face in ("u", "o", "l", "s"):
        ox, oy, fw, fh = painel(b, face)
        for _ in range(int(fw * fh / 9)):
            lx, ly = rng.uniform(0, fw - .01), rng.uniform(0, fh - .01)
            muda(b, face, lx, ly, rng.choice([.72, 1.22]))


def olhos():
    """as duas caixinhas dos olhos: na textura comum ficam palidas; na camada que brilha, acesas"""
    for nome in ("olho_e", "olho_d"):
        b = por_nome[nome]
        BLOCO[nome][..., :3] = (9, 8, 10)
        ox, oy, _, _ = painel(b, "n")
        ox, oy = int(ox), int(oy)
        U, V = b["uv"]
        for (px_, py_), escuro, claro in (((0, 0), (120, 112, 88), (236, 228, 196)), ((1, 0), (128, 120, 96), (246, 238, 204)),
                                          ((0, 1), (74, 68, 52), (150, 138, 102)), ((1, 1), (82, 76, 58), (168, 155, 116))):
            BLOCO[nome][oy + py_ - V, ox + px_ - U, :3] = escuro
            OLHOS[oy + py_, ox + px_] = (*claro, 255)


def torax():
    # costelas e claviculas
    for nome, ncost, base in (("torax_cima", 3, 3.4), ("torax_baixo", 3, 0.6)):
        b = por_nome[nome]
        w, h, d = b["dim"]
        meio = w / 2
        for k in range(ncost):
            y0 = base + k * 2.0
            for s in (-1, 1):
                for i in range(int(meio) - 2):
                    lx = meio + s * (0.8 + i)
                    ly = y0 + 0.9 * (i / (meio - 2)) ** 1.7 + 0.35 * math.sin(i * .8 + k)
                    if abs(s * lx - meio) < 0.7:
                        continue
                    muda(b, "n", lx, ly, 1.62)
                    muda(b, "n", lx, ly + 1.0, 1.34)
                    muda(b, "n", lx, ly + 2.0, .62)
        # centro afundado
        for ly in range(int(h)):
            for lx in (meio - 1.5, meio - 1.0, meio - 0.5):
                muda(b, "n", lx, ly + .5, .78 if abs(lx - (meio - 1)) < 0.6 else .9)
    bc = por_nome["torax_cima"]
    for lx in range(1, 7):
        if lx not in (6,):
            muda(bc, "n", lx, 0.6, 1.45)
            muda(bc, "n", 14 - lx - 1, 0.6, 1.45)
    # cicatriz de tres garras no lado esquerdo do peito
    for k in range(3):
        for t in range(9):
            x = 1.2 + k * 1.3 + t * 0.42
            y = 2.0 + t * 0.62
            if x < 8 and y < 8.6:
                muda(bc, "n", x, y, .52)
                muda(bc, "n", x + 0.55, y + 0.15, 1.28)
    # abdomen: linha alba, gomos e umbigo
    ba = por_nome["cintura_alta"]
    for ly in range(7):
        for lx in (4.5, 5.5):
            muda(ba, "n", lx, ly + .5, .70)
    for ly in (1.5, 3.5, 5.5):
        for s in (-1, 1):
            for i in range(1, 4):
                muda(ba, "n", 5.0 + s * i, ly, .82)
    bb = por_nome["cintura_baixa"]
    for lx in range(3, 5):
        muda(bb, "n", lx + .5, 2.5, .55)
    # costas: coluna e escápulas
    for nome in ("torax_cima", "torax_baixo"):
        b = por_nome[nome]
        w, h, d = b["dim"]
        for ly in range(int(h)):
            muda(b, "s", w / 2 - 0.5, ly + .5, .68); muda(b, "s", w / 2 + 0.5, ly + .5, .68)
            if ly % 2 == 0:
                muda(b, "s", w / 2, ly + .5, 1.36)
    # pescoco: tendoes e sombra
    bp = por_nome["pescoco"]
    for ly in range(2, 8):
        muda(bp, "n", 1.2, ly + .3, 1.32); muda(bp, "n", 2.8, ly + .3, 1.32); muda(bp, "n", 2.0, ly + .3, .72)


def outras():
    # madeixas de pele nos antebracos e pernas (tendões)
    for b in CAIXAS:
        if b["tipo"] != "pele":
            continue
        n = b["nome"]
        if n.startswith("antebraco") or n.startswith("canela") or n.startswith("coxa") or n.startswith("barriga") or n.startswith("braco"):
            w, h, d = b["dim"]
            for s in (-1, 1):
                for t in range(int(h * 2)):
                    lx = w / 2 + s * (w * 0.22) + 0.25 * math.sin(t * .7)
                    ly = t * .5
                    if 0 <= lx < w:
                        muda(b, "n", lx, ly, 1.24 if s > 0 else .78)
        if n.startswith("joelho") or n.startswith("cotovelo") or n.startswith("deltoide") or n.startswith("palma") or n.startswith("pulso") or n.startswith("sobrancelha") or n.startswith("macico") or n.startswith("nariz") or n.startswith("queixo") or n.startswith("calcanhar"):
            w, h, d = b["dim"]
            for ly in range(int(h)):
                for lx in range(int(w)):
                    if (lx + ly) % 2 == 0:
                        muda(b, "n", lx + .5, ly + .5, 1.18)
        if n.startswith("osso_quadril") or n.startswith("clavicula") or n.startswith("esterno") or n.startswith("pombo"):
            w, h, d = b["dim"]
            for ly in range(int(h)):
                for lx in range(int(w)):
                    muda(b, "n", lx + .5, ly + .5, 1.25)
        if n.startswith("cranio"):
            pass
        if n.startswith("occipital") or n.startswith("orelha"):
            for face in "nsl":
                ox, oy, fw, fh = painel(b, face)
                for _ in range(int(fw * fh / 3)):
                    muda(b, face, rng.uniform(0, fw - .01), rng.uniform(0, fh - .01), rng.choice([.68, .8, 1.18]))
        if n.startswith("dedo") and not n.startswith("dedo_pe"):
            w, h, d = b["dim"]
            for ly in range(int(h)):
                muda(b, "n", 0.25, ly + .25, 1.22)
                muda(b, "n", 0.0, ly + .25, .75)
        if n.startswith("ponta") or n.startswith("unha") or n.startswith("polegar"):
            w, h, d = b["dim"]
            ox, oy, fw, fh = painel(b, "n")
            for ly in range(int(fh)):
                for lx in range(int(fw)):
                    muda(b, "n", lx + .5, ly + .5, 1.12 + 0.03 * ly)
        if n.startswith("pe_meio") or n.startswith("pe_frente") or n.startswith("dedo_pe"):
            w, h, d = b["dim"]
            for lx in range(int(w)):
                muda(b, "n", lx + .5, 0.5, 1.25)
            for ly in range(int(h)):
                muda(b, "n", 0.3, ly + .5, .7)


def rasgar(b):
    # recorta a barra dos trapos (transparencia) e marca o fio gasto
    rng = np.random.default_rng(zlib.crc32(("rasgo" + b["nome"]).encode()))
    for face in ("o", "n", "l", "s"):
        ox, oy, fw, fh = painel(b, face)
        if fw <= 0.01 or fh < 2:
            continue
        for lx in range(int(math.ceil(fw))):
            if rng.random() < .34:
                px(b, face, lx + .1, fh - 0.5, (0, 0, 0), a=0)
            elif rng.random() < .22:
                px(b, face, lx + .1, fh - 1.5, (0, 0, 0), a=0)
            for ly in range(int(fh)):
                if rng.random() < .035 and ly > 0:
                    px(b, face, lx + .1, ly + .1, (0, 0, 0), a=0)
        for lx in range(int(math.ceil(fw))):
            for ly in (fh - 1.6, fh - 2.6):
                px(b, face, lx + .1, ly, (60, 56, 54))


cranio(); olhos(); torax(); outras()
for b in CAIXAS:
    if b.get("rasgado"):
        rasgar(b)

for b in CAIXAS:
    W, H = b["bloco"]
    u, v = b["uv"]
    arr = np.clip(BLOCO[b["nome"]], 0, 255)
    ATLAS[v:v + H, u:u + W] = arr

(RES / "textures/entity").mkdir(parents=True, exist_ok=True)
Image.fromarray(np.clip(ATLAS, 0, 255).astype("uint8"), "RGBA").save(RES / "textures/entity/observador.png")
Image.fromarray(OLHOS, "RGBA").save(RES / "textures/entity/observador_olhos.png")
print("textura ok")

# ------------------------------------------------------------------ codigo Java
def num(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s + "F"


def gera_java():
    L = []
    A = L.append
    A("package lastsignal.cliente;")
    A("")
    A("import com.mojang.blaze3d.vertex.PoseStack;")
    A("import com.mojang.math.Axis;")
    A("")
    A("import lastsignal.Coisas;")
    A("import lastsignal.LastSignal;")
    A("import lastsignal.Observador;")
    A("")
    A("import net.minecraft.client.model.geom.ModelLayerLocation;")
    A("import net.minecraft.client.model.geom.ModelPart;")
    A("import net.minecraft.client.model.geom.PartPose;")
    A("import net.minecraft.client.model.geom.builders.CubeListBuilder;")
    A("import net.minecraft.client.model.geom.builders.LayerDefinition;")
    A("import net.minecraft.client.model.geom.builders.MeshDefinition;")
    A("import net.minecraft.client.renderer.MultiBufferSource;")
    A("import net.minecraft.client.renderer.RenderType;")
    A("import net.minecraft.client.renderer.entity.EntityRenderer;")
    A("import net.minecraft.client.renderer.entity.EntityRendererProvider;")
    A("import net.minecraft.client.renderer.item.ItemProperties;")
    A("import net.minecraft.client.renderer.texture.OverlayTexture;")
    A("import net.minecraft.resources.ResourceLocation;")
    A("import net.minecraft.util.Mth;")
    A("import net.neoforged.api.distmarker.Dist;")
    A("import net.neoforged.bus.api.SubscribeEvent;")
    A("import net.neoforged.fml.common.EventBusSubscriber;")
    A("import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;")
    A("import net.neoforged.neoforge.client.event.EntityRenderersEvent;")
    A("")
    A("/** O corpo do Observador, gerado por ferramentas/observador.py: homem alto demais e esquelético, magro, de braços compridos, dedos longos, corcunda, crânio fundo e farrapos. */")
    A("public class Homem extends EntityRenderer<Observador> {")
    A("\tprivate static final ModelLayerLocation CORPO = new ModelLayerLocation(LastSignal.id(\"observador\"), \"main\");")
    A("\tprivate static final ResourceLocation PELE = LastSignal.id(\"textures/entity/observador.png\"), OLHOS = LastSignal.id(\"textures/entity/observador_olhos.png\");")
    A("\tprivate static final float ESCALA = 0.52F;")
    A("\tprivate final ModelPart raiz, quadril, abdomen, peito, pescoco, cabeca, bracoD, bracoE, anteD, anteE, maoD, maoE, polegarD, polegarE;")
    A("\tprivate final ModelPart[] dedosD = new ModelPart[4], pontasD = new ModelPart[4], dedosE = new ModelPart[4], pontasE = new ModelPart[4];")
    A("")
    A("\t@EventBusSubscriber(modid = LastSignal.ID, value = Dist.CLIENT)")
    A("\tpublic static class Registro {")
    A("\t\t@SubscribeEvent")
    A("\t\tpublic static void camadas(EntityRenderersEvent.RegisterLayerDefinitions event) {")
    A("\t\t\tevent.registerLayerDefinition(CORPO, Homem::forma);")
    A("\t\t}")
    A("")
    A("\t\t@SubscribeEvent")
    A("\t\tpublic static void desenhos(EntityRenderersEvent.RegisterRenderers event) {")
    A("\t\t\tevent.registerEntityRenderer(Coisas.OBSERVADOR.get(), Homem::new);")
    A("\t\t}")
    A("")
    A("\t\t@SubscribeEvent")
    A("\t\tpublic static void itens(FMLClientSetupEvent event) {")
    A("\t\t\tevent.enqueueWork(() -> ItemProperties.register(Coisas.DETECTOR.get(), LastSignal.id(\"sinal\"), (i, m, q, s) -> q != net.minecraft.client.Minecraft.getInstance().player ? 0 : Recebe.estado.sinal() <= 0 ? 0 : Math.max(0.2F, Recebe.estado.sinal() / 100F)));")
    A("\t\t\tevent.enqueueWork(() -> ItemProperties.register(Coisas.CELULAR.get(), LastSignal.id(\"tocando\"), (i, m, q, s) -> Recebe.estado.liga().isEmpty() ? 0 : 1));")
    A("\t\t}")
    A("\t}")
    A("")
    A("\tprivate static LayerDefinition forma() {")
    A("\t\tMeshDefinition m = new MeshDefinition();")
    A("\t\tvar r = m.getRoot();")

    def caixas(parte_):
        return [b for b in CAIXAS if b["parte"] == parte_]

    def escreve_parte(nome, var_pai, indent):
        p = PARTES[nome]
        pv = p["pivo"]
        vu = [f"r.getChild(\"{nome}\")" ] if False else None
        # codigo Java: var = pai.addOrReplaceChild(...)
        var = nome
        par = var_pai
        pivo_pai = PARTES[par]["pivo"] if par else (0, 0, 0)
        off = (pv[0] - pivo_pai[0], pv[1] - pivo_pai[1], pv[2] - pivo_pai[2])
        cb = "CubeListBuilder.create()"
        if caixas(nome):
            for b in caixas(nome):
                x, y, z = b["min"]; w, h, d = b["dim"]
                lx, ly, lz = x - pv[0], y - pv[1], z - pv[2]
                u, v = b["uv"]
                A(f"{indent}{cb}.texOffs({u}, {v}).addBox({num(lx)}, {num(ly)}, {num(lz)}, {num(w)}, {num(h)}, {num(d)})")
                if False:
                    pass
            # cada caixa e um .texOffs(...).addBox(...) no mesmo CubeListBuilder
            A(f"{indent}\t;") if False else None
        A(f"{indent}var {var} = {par}.addOrReplaceChild(\"{nome}\", {cb}, PartPose.offset({num(off[0])}, {num(off[1])}, {num(off[2])}));")
        for f in p["filhos"]:
            escreve_parte(f, var, indent)

    # gera encadeado (cada caixa vira uma linha .texOffs antes do addOrReplaceChild)
    def escreve2(nome, var_pai, indent):
        p = PARTES[nome]
        pv = p["pivo"]
        pivo_pai = PARTES[var_pai]["pivo"] if var_pai in PARTES else (0, 0, 0)
        off = (pv[0] - pivo_pai[0], pv[1] - pivo_pai[1], pv[2] - pivo_pai[2])
        bs = caixas(nome)
        if bs:
            A(f"{indent}var {nome} = {var_pai}.addOrReplaceChild(\"{nome}\", CubeListBuilder.create()")
            for b in bs:
                x, y, z = b["min"]; w, h, d = b["dim"]
                lx, ly, lz = x - pv[0], y - pv[1], z - pv[2]
                u, v = b["uv"]
                A(f"{indent}\t.texOffs({u}, {v}).addBox({num(lx)}, {num(ly)}, {num(lz)}, {num(w)}, {num(h)}, {num(d)})")
            A(f"{indent}\t, PartPose.offset({num(off[0])}, {num(off[1])}, {num(off[2])}));")
        else:
            A(f"{indent}var {nome} = {var_pai}.addOrReplaceChild(\"{nome}\", CubeListBuilder.create(), PartPose.offset({num(off[0])}, {num(off[1])}, {num(off[2])}));")
        for f in p["filhos"]:
            escreve2(f, nome, indent)

    for f in PARTES["raiz"]["filhos"]:
        escreve2(f, "r", "\t\t")
    A("\t\treturn LayerDefinition.create(m, 256, 256);")
    A("\t}")
    A("")
    A("\tprivate Homem(EntityRendererProvider.Context c) {")
    A("\t\tsuper(c);")
    A("\t\traiz = c.bakeLayer(CORPO);")
    A("\t\tquadril = raiz.getChild(\"quadril\");")
    A("\t\tabdomen = quadril.getChild(\"abdomen\");")
    A("\t\tpeito = abdomen.getChild(\"peito\");")
    A("\t\tpescoco = peito.getChild(\"pescoco\");")
    A("\t\tcabeca = pescoco.getChild(\"cabeca\");")
    A("\t\tbracoD = peito.getChild(\"braco_d\");")
    A("\t\tbracoE = peito.getChild(\"braco_e\");")
    A("\t\tanteD = bracoD.getChild(\"ante_d\");")
    A("\t\tanteE = bracoE.getChild(\"ante_e\");")
    A("\t\tmaoD = anteD.getChild(\"mao_d\");")
    A("\t\tmaoE = anteE.getChild(\"mao_e\");")
    A("\t\tpolegarD = maoD.getChild(\"polegar_d\");")
    A("\t\tpolegarE = maoE.getChild(\"polegar_e\");")
    A("\t\tfor (int i = 0; i < 4; i++) {")
    A("\t\t\tdedosD[i] = maoD.getChild(\"dedo\" + (i + 1) + \"_d\");")
    A("\t\t\tpontasD[i] = dedosD[i].getChild(\"ponta\" + (i + 1) + \"_d\");")
    A("\t\t\tdedosE[i] = maoE.getChild(\"dedo\" + (i + 1) + \"_e\");")
    A("\t\t\tpontasE[i] = dedosE[i].getChild(\"ponta\" + (i + 1) + \"_e\");")
    A("\t\t}")
    A("\t}")
    A("")
    A(open(RAIZ / "ferramentas/_homem_render.java", encoding="utf-8").read().rstrip())
    A("}")
    (RAIZ / "src/main/java/lastsignal/cliente/Homem.java").write_text("\n".join(L) + "\n", encoding="utf-8")
    print("Homem.java ok")


# ------------------------------------------------------------------ bbmodel (para abrir no Blockbench)
def bbmodel():
    els, grupos = [], {}
    for i, b in enumerate(CAIXAS):
        x, y, z = b["min"]; w, h, d = b["dim"]
        u, v = b["uv"]
        # Blockbench usa Y para cima; o modelo aqui usa Y para baixo (negativo = para cima)
        y0, y1 = -(y + h), -y
        z0, z1 = z, z + d
        faces = {}
        for face, (pu, pv, fw, fh) in (("down", painel(b, "d")), ("up", painel(b, "u")), ("west", painel(b, "o")), ("north", painel(b, "n")), ("east", painel(b, "l")), ("south", painel(b, "s"))):
            # blockbench: norte = -z (frente)
            faces[face] = {"uv": [pu, pv, pu + fw, pv + fh], "texture": 0}
        els.append({"name": b["nome"], "from": [x, y0, z0], "to": [x + w, y1, z1], "faces": faces, "type": "cube"})
        grupos.setdefault(b["parte"], []).append(len(els) - 1)
    # arvore de grupos: cada parte e um grupo; caixas ficam numa lista propria por grupo (simples: tudo na raiz por grupo)
    out = []
    for nome, idxs in grupos.items():
        grupo = {"name": nome, "origin": list(PARTES[nome]["pivo"]), "color": 0, "uuid": f"00000000-0000-0000-0000-{len(out):012d}", "export": False, "mirror_uv": False, "isOpen": False, "locked": False, "visibility": True, "autouv": 1, "children": [els[i] for i in idxs]}
        out.append(grupo)
    doc = {"meta": {"format_version": "4.10", "model_format": "free", "box_uv": True}, "name": "Observador", "description": "Gerado por ferramentas/observador.py",
           "resolution": {"width": TEX, "height": TEX}, "elements": out, "textures": [{"name": "observador.png", "source": "data:image/png;base64,", "uv_width": TEX, "uv_height": TEX, "particle": True}]}
    import json, base64
    doc["textures"][0]["source"] = "data:image/png;base64," + base64.b64encode((RES / "textures/entity/observador.png").read_bytes()).decode()
    (RAIZ / "ferramentas/observador.bbmodel").write_text(json.dumps(doc), encoding="utf-8")
    print("observador.bbmodel ok")


if __name__ == "__main__":
    gera_java()
    bbmodel()
