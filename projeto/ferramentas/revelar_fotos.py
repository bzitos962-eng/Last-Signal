"""Transforma as imagens do Blender em fotos: papel velho de 1991 e fotos de celular. Uso: python revelar_fotos.py pasta_das_imagens"""
import pathlib, random, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy.ndimage import gaussian_filter as borra
RES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/lastsignal/textures/gui/celular"
RES.mkdir(parents=True, exist_ok=True)
P, r, N = pathlib.Path(sys.argv[1]), random.Random(3), np.random.default_rng(3)
le = lambda n, w, h: np.array(Image.open(P / f"{n}.png").convert("RGB").resize((w, h), Image.LANCZOS), float) / 255


def niveis(a, lo, hi, g=1.0):
    q = a.mean(-1); b, c = np.percentile(q, lo), np.percentile(q, hi)
    return np.clip((a - b) / (c - b), 0, 1) ** g


def curva(x): return x * x * (3 - 2 * x)


def bordas(h, w, k): 
    y, x = np.mgrid[0:h, 0:w]
    return 1 - k * np.clip(np.hypot((x - w / 2) / w, (y - h / 2) / h) * 1.5 - .3, 0, 1) ** 1.5


# ---------------------------------------------------------------- 1991: papel guardado na terra por trinta anos
W, H = 1120, 840


def clipe(im, onde, torto):
    """a foto fica presa por um clipe num cartao velho, que aparece so em cima"""
    w, h = im.size; faixa = 58; c = np.ones((h + faixa, w, 3)) * [.60, .49, .33]; v = borra(N.normal(0, 1, c.shape[:2]), .9); c += (v / v.std() * .018)[..., None]; v = borra(N.normal(0, 1, c.shape[:2]), 30); c *= (1 - .10 * np.clip(v / v.std(), 0, 2))[..., None]
    c[:faixa] *= (.55 + .45 * np.clip((faixa - np.arange(faixa)) / 22, 0, 1))[:, None, None] ** .7; c[:6] *= .8
    q = Image.fromarray((np.clip(c, 0, 1) * 255).astype("uint8")); q.paste(im, (0, faixa)); E = 3; x = int(w * onde); a, b = 66, 270                              # largura e altura do clipe
    def arco(cx, cy, r, de, ate): return [(cx + r * np.cos(t), cy + r * np.sin(t)) for t in np.linspace(np.radians(de), np.radians(ate), 24)]
    r1, r2 = a / 2, a / 2 - 9
    frente = [(a - 18, faixa + 24)] + arco(r2, b - r2, r2, 0, 180) + [(0, r1)] + arco(r1, r1 + 9, r1, 180, 360) + [(a, faixa + 2)]                                   # a volta comprida, por cima da foto; o resto passa para tras
    vira = lambda p, dx=0, dy=0: [(float((x + dx + (u - r1) * np.cos(torto) - (y - faixa) * np.sin(torto)) * E), float((dy + faixa + (u - r1) * np.sin(torto) + (y - faixa) * np.cos(torto)) * E)) for u, y in p]
    T = (w * E, 330 * E); s = Image.new("L", T, 0); ImageDraw.Draw(s).line(vira(frente, 7, 8), fill=165, width=10 * E, joint="curve"); s = s.resize((w, 330), Image.LANCZOS).filter(ImageFilter.GaussianBlur(4)); q.paste((26, 18, 10), (0, 0), s)
    for dx, dy, larg, cor in ((0, 0, 11, (66, 62, 58)), (-.8, -.8, 8, (146, 143, 138)), (-1.8, -1.6, 3, (232, 230, 224))):
        s = Image.new("L", T, 0); ImageDraw.Draw(s).line(vira(frente, dx, dy), fill=255, width=int(larg * E), joint="curve"); q.paste(cor, (0, 0), s.resize((w, 330), Image.LANCZOS))
    k = ImageDraw.Draw(q, "RGBA")
    for _ in range(9): u, y = r.choice(vira(frente)); k.ellipse((u / E - 4, y / E - 3, u / E + 3, y / E + 4), fill=(118, 62, 28, 120))                  # ferrugem
    return q


def papel_velho(nome, sai, data, tam=(1024, 768), claro=.80, dobra_em=.535, canto=.06, preso=.80, virado=.05):
    a = le(nome, W, H)
    a = np.stack([borra(a[..., i], 1.25) for i in range(3)], -1)                      # lente barata, foco mais ou menos
    a = niveis(a, .5, 99.7, claro); a = a * .72 + curva(a) * .28
    luz = a.mean(-1)
    a = a + .22 * np.stack([borra(np.clip(luz - .6, 0, 1), 14)] * 3, -1)              # o claro vaza
    cinza = a.mean(-1, keepdims=True); a = cinza + (a - cinza) * .34                  # a cor quase sumiu
    a = np.stack([.13 + .80 * a[..., 0], .095 + .745 * a[..., 1], .07 + .585 * a[..., 2]], -1)  # e o que sobrou virou marrom
    g = borra(N.normal(0, 1, (H, W)), .75); g /= g.std(); a += g[..., None] * .026 * (1.2 - luz[..., None])
    a *= bordas(H, W, .5)[..., None]
    manchas = borra(N.normal(0, 1, (H, W)), 60); manchas = np.clip(manchas / manchas.std() - .9, 0, 1); a = a * (1 - .20 * manchas[..., None]) + np.array([.42, .30, .16]) * .20 * manchas[..., None]
    m = 42
    F = Image.new("RGB", (W + 2 * m, H + m + 68), (0, 0, 0)); fw, fh = F.size
    papel = np.ones((fh, fw, 3)) * [.80, .745, .62]
    papel[m:m + H, m:m + W] = np.clip(a, 0, 1)
    veio = borra(N.normal(0, 1, (fh, fw)), 1.1); papel += (veio / veio.std() * .010)[..., None]
    sujo = borra(N.normal(0, 1, (fh, fw)), 42); papel *= (1 - .10 * np.clip(sujo / sujo.std(), 0, 2.2))[..., None]
    y, x = np.mgrid[0:fh, 0:fw]; beira = np.minimum.reduce([x, y, fw - 1 - x, fh - 1 - y]); papel *= (1 - .32 * np.exp(-beira / 16.0))[..., None]
    agua = np.hypot((x - fw * canto) / 1.25, y - fh * 1.0) + 26 * borra(N.normal(0, 1, (fh, fw)), 34) / .0083 * .08       # marca de agua no canto
    papel *= (1 - .24 * np.exp(-((agua - 250) / 5) ** 2) - .10 * (agua < 250))[..., None]
    dobra = lambda d, f: f * np.exp(-(d / 1.3) ** 2)                                   # vincos: uma dobra no meio e um canto
    torto = borra(N.normal(0, 1, (fh, 1)), (22, 0)) * 26
    for d in ((x - fw * dobra_em) + torto, (x + y * .92 - fw * .15)): papel += (dobra(d, .26) - dobra(d - 3.2, .20))[..., None]
    im = Image.fromarray((np.clip(papel, 0, 1) * 255).astype("uint8")); d = ImageDraw.Draw(im, "RGBA")
    for _ in range(34):                                                               # riscos finos
        px, py, an, c = r.randint(0, fw), r.randint(0, fh), r.uniform(-.5, .5) + r.choice((0, 1.57)), r.randint(14, 150); pts = [(px, py)]
        for _ in range(6): an += r.gauss(0, .10); px += np.cos(an) * c / 6; py += np.sin(an) * c / 6; pts.append((px, py))
        d.line(pts, fill=(228, 216, 188, r.randint(50, 150)), width=1)
    for _ in range(240):
        px, py, q = r.randint(0, fw), r.randint(0, fh), r.choice((1, 1, 1, 2, 3)); d.ellipse((px, py, px + q, py + q), fill=r.choice(((232, 222, 196, 190), (52, 38, 24, 160))))
    t = Image.new("L", im.size, 0); ImageDraw.Draw(t).text((fw - 330, fh - 62), data, font=ImageFont.truetype("C:/Windows/Fonts/segoepr.ttf", 34), fill=175); t = t.rotate(1.6, center=(fw - 200, fh - 42))
    im.paste((44, 42, 66), mask=t.filter(ImageFilter.GaussianBlur(.7)))
    clipe(im, preso, virado).resize(tam, Image.LANCZOS).save(sai)


# ---------------------------------------------------------------- fotos tiradas com um celular
def digital(n, w, h, cor, grao, g=1.0, luz=(.3, 99.8)):
    a = niveis(le(n, w, h), *luz, g); a = a * .55 + curva(a) * .45
    c = a.mean(-1, keepdims=True); a = np.clip(c + (a - c) * cor, 0, 1)
    ru = borra(N.normal(0, 1, (h, w, 3)), (.7, .7, 0)); a += ru / ru.std() * grao * (1.15 - c)
    f = np.stack([a[..., 0], a[..., 1], a[..., 2]], -1) * bordas(h, w, .35)[..., None]
    return Image.fromarray((np.clip(f, 0, 1) * 255).astype("uint8"))


if (P / "antiga.png").exists():
    papel_velho("antiga", RES.parent / "foto_1991.png", "14 / 06 / 1991")
if (P / "dia.png").exists():
    dia, trilha = digital("dia", 800, 600, 1.25, .012), digital("trilha", 800, 600, 1.2, .014)
    dia.save(RES / "foto_cabana.png"); trilha.save(RES / "foto_trilha.png")
    digital("noite", 800, 600, .9, .035, .62, (0, 99.6)).save(RES / "foto_noite.png")
    q = trilha.crop((90, 0, 374, 600)).resize((360, 760), Image.LANCZOS)             # fundo de tela do celular
    q = np.array(q, float) * np.linspace(.62, .38, 760)[:, None, None]
    Image.fromarray(np.clip(q, 0, 255).astype("uint8")).save(RES / "fundo.png")
for i, (n, data, *como) in enumerate((("familias", "02 / 09 / 1990", .80, .71, .95, .13, -.04), ("criancas", "11 / 04 / 1991", .80, .33, .04, .84, .06), ("casal", "23 / 12 / 1988", 1.05, .62, .90, .30, .03), ("dono", "07 / 05 / 1989", .80, .57, .50, .78, -.06), ("dono_noite", "13 / 06 / 1991", .68, .44, .97, .22, .07))):
    if (P / f"{n}.png").exists():
        r, N = random.Random(40 + i), np.random.default_rng(40 + i)                  # cada uma com os seus riscos e as suas manchas
        papel_velho(n, RES / f"foto_{n}.png", data, (800, 600), *como)
        (RES / f"foto_{n}.png.mcmeta").write_text('{"texture": {"blur": true, "clamp": true}}')
print("fotos reveladas")
