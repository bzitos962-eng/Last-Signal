"""Pele da mae (64 x 80: a pele comum do jogo e, embaixo, o coque, a saia do avental e o bule)."""
import numpy as np
from PIL import Image
R = np.random.default_rng(1961); I = np.zeros((80, 64, 4), "uint8")
PELE, CAB, LA, AV, SAIA, MEIA, SAPATO = (214, 168, 138), (92, 66, 52), (128, 74, 82), (226, 216, 196), (70, 78, 100), (196, 158, 132), (74, 52, 44)


def pinta(x, y, w, h, cor, ruido=5, risca=None):
    n = R.normal(0, ruido, (h, w, 1))
    if risca: n = n + R.normal(0, risca, (1, w, 1))
    I[y:y + h, x:x + w, :3] = np.clip(np.array(cor) + n, 0, 255); I[y:y + h, x:x + w, 3] = 255


def caixa(u, v, w, h, d, cor, **k):
    pinta(u + d, v, 2 * w, d, cor, **k); pinta(u, v + d, 2 * (w + d), h, cor, **k)


def p(x, y, cor): I[y, x] = (*cor, 255)


# cabeca: cabelo castanho com fios brancos, preso atras
caixa(0, 0, 8, 8, 8, CAB, ruido=4, risca=9)
pinta(16, 0, 8, 8, PELE, 3); pinta(8, 8, 8, 8, PELE, 3)
pinta(8, 8, 8, 2, CAB, 4, 9); pinta(8, 10, 1, 2, CAB, 4); pinta(15, 10, 1, 2, CAB, 4)
for x, y in ((9, 8), (13, 8), (3, 9), (20, 10), (27, 9), (29, 12)): p(x, y, (168, 156, 148))
for x in (3, 20): pinta(x, 11, 2, 2, (200, 152, 124), 2)                       # orelhas
for x in (9, 13): p(x, 12, (238, 234, 228)); p(x + 1, 12, (78, 56, 40)); p(x, 11, (112, 80, 62)); p(x + 1, 11, (112, 80, 62)); p(x, 13, (194, 144, 118)); p(x + 1, 13, (194, 144, 118))
I[12, 13], I[12, 14] = I[12, 14].copy(), I[12, 13].copy()
for x in (11, 12): p(x, 13, (198, 148, 118))
for x in (10, 11, 12, 13): p(x, 14, (172, 92, 88))
for x in (9, 14): p(x, 14, (204, 146, 124))
# casaco de la por cima do vestido, avental na frente
caixa(16, 16, 8, 12, 4, LA, ruido=6, risca=5)
pinta(20, 20, 8, 12, LA, 6, 5); pinta(22, 20, 4, 2, PELE, 3); pinta(21, 23, 6, 9, AV, 4); pinta(22, 22, 1, 1, AV); pinta(25, 22, 1, 1, AV); pinta(20, 28, 8, 1, (198, 186, 164), 3)
for x, y in ((22, 25), (25, 26), (23, 30)): p(x, y, (176, 92, 92))
pinta(35, 28, 2, 3, AV, 4)                                                      # laco nas costas
for u, v in ((40, 16), (32, 48)):                                               # bracos finos: manga e mao
    caixa(u, v, 3, 12, 4, LA, ruido=6, risca=5); pinta(u + 7, v, 3, 4, PELE, 3); pinta(u, v + 13, 14, 3, PELE, 3); pinta(u, v + 12, 14, 1, (104, 58, 66), 3)
for u, v in ((0, 16), (16, 48)):                                                # pernas: saia, meia e sapato
    caixa(u, v, 4, 12, 4, SAIA, ruido=4, risca=4); pinta(u, v + 11, 16, 3, MEIA, 3); pinta(u, v + 14, 16, 2, SAPATO, 4); pinta(u + 8, v, 4, 4, SAPATO, 4)
caixa(0, 64, 4, 4, 3, CAB, ruido=4, risca=9)                                     # coque
caixa(16, 64, 9, 8, 5, SAIA, ruido=4, risca=6); pinta(22, 69, 7, 7, AV, 4); pinta(22, 74, 7, 1, (198, 186, 164), 3)
for x, y in ((24, 71), (27, 73)): p(x, y, (176, 92, 92))
caixa(48, 64, 3, 4, 3, (96, 104, 112), ruido=8); caixa(48, 72, 1, 1, 2, (80, 88, 96), ruido=5)
Image.fromarray(I).save("../src/main/resources/assets/lastsignal/textures/entity/mae.png")
