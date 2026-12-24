"""A textura dos oculos e do cilindro vestidos (cliente/Roupa.java). 8 pixels por unidade do modelo, folha de 64 x 64 unidades."""
import numpy as np
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter
E = 8; g = np.random.default_rng(3); im = Image.new("RGBA", (64 * E, 64 * E)); d = ImageDraw.Draw(im)
def r(x, y, w, h, c): d.rectangle([x * E, y * E, (x + w) * E - 1, (y + h) * E - 1], fill=c)
def caixa(u, v, w, h, p, c): r(u + p, v, 2 * w, p, c); r(u, v + p, 2 * (w + p), h, c)     # as seis faces de uma vez
BOR, ACO, AMA = (30, 32, 34, 255), (120, 124, 126, 255), (176, 134, 30, 255)
# oculos: a tira em volta da cabeca e a mascara
r(0, 8, 32, 2, BOR); [r(x, 8.9, .5, .2, (56, 58, 60, 255)) for x in range(32)]
caixa(32, 0, 8, 4, 2, BOR)
fx, fy = 34, 2                                                                  # frente da mascara
d.rounded_rectangle([(fx + .3) * E, (fy + .3) * E, (fx + 7.7) * E, (fy + 3.7) * E], 10, fill=ACO)
for x in (.7, 4.25):
    d.rounded_rectangle([(fx + x) * E, (fy + .7) * E, (fx + x + 3.05) * E, (fy + 3.3) * E], 7, fill=(38, 74, 84, 255))
    d.polygon([((fx + x + .5) * E, (fy + 2.9) * E), ((fx + x + 1.7) * E, (fy + .9) * E), ((fx + x + 2.2) * E, (fy + .9) * E), ((fx + x + 1) * E, (fy + 2.9) * E)], fill=(96, 146, 154, 255))
# cilindro
caixa(0, 12, 4, 10, 4, AMA)
for x in range(16): r(x, 16, 1, 10, tuple(int(c * (.78 + .26 * np.sin((x % 4 + .5) / 4 * np.pi))) for c in AMA[:3]) + (255,))      # redondo na luz
r(0, 17.5, 16, .8, BOR); r(0, 23.5, 16, .8, BOR); r(0, 20, 16, 1.2, (196, 190, 172, 255))
caixa(16, 12, 3, 1, 3, (150, 112, 26, 255)); caixa(28, 12, 1, 2, 1, ACO); caixa(32, 12, 3, 1, 1, (120, 30, 26, 255))
caixa(0, 30, 1, 1, 7, BOR); caixa(16, 30, 1, 5, 1, BOR); caixa(20, 30, 2, 2, 1, ACO)
[r(16, 31 + k * .5, 4, .2, (52, 54, 56, 255)) for k in range(10)]
# correias por cima do peito e das costas
u, v = 0, 40
for f in (u + 4, u + 16):
    for x in (1, 6): r(f + x, v + 4, 1, 9, BOR)
r(u, v + 12.4, 24, 1, BOR); r(u + 7.4, v + 12.2, 1.2, 1.4, ACO)
for x in (1, 6): r(u + 4 + x, v, 1, 4, BOR)
a = np.asarray(im).astype(np.float32).copy(); cheio = a[..., 3] > 0
suja = np.asarray(Image.fromarray((g.random((64, 64)) * 255).astype(np.uint8)).resize((512, 512), 3).filter(ImageFilter.GaussianBlur(5))).astype(np.float32) / 255
a[..., :3] *= (.72 + .5 * suja + .10 * g.random((512, 512)))[..., None]
m = np.clip((suja - .60) * 6, 0, .6)[..., None] * (a[..., :1] > 90); a[..., :3] = a[..., :3] * (1 - m) + np.array([72, 44, 26]) * m      # ferrugem
Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).save(Path(__file__).parent.parent / "src/main/resources/assets/lastsignal/textures/entity/mergulho.png", optimize=True)
