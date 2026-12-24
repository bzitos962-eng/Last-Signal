"""A capa do menu, a partir das tres cenas de fotos_blender.py (capa, capa_homem, capa_frente).
Uso: python gerar_capa.py pasta_das_cenas"""
import sys, re, pathlib
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
CENAS = pathlib.Path(sys.argv[1]); SAI = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/lastsignal/textures/gui/capa"; SAI.mkdir(parents=True, exist_ok=True)
LETRA = pathlib.Path.home() / ".claude/skills/game-ui-ux/assets/fonts/special-elite-400.woff2"          # Special Elite, licenca Apache 2.0
MACIO = '{"texture":{"blur":true}}'
R = np.random.default_rng(8)


def grava(nome, i):
    i.save(SAI / f"{nome}.png", optimize=True); (SAI / f"{nome}.png.mcmeta").write_text(MACIO)


com = np.asarray(Image.open(CENAS / "capa_homem.png").convert("RGB")).astype(float); sem = np.asarray(Image.open(CENAS / "capa.png").convert("RGB")).astype(float)
A, L = com.shape[:2]
x0, x1, y0, y1 = int(.14 * L) + 2, int(.36 * L) - 2, int(.34 * A) + 2, int(.86 * A) - 2                   # o pedaco que foi feito duas vezes
m = np.zeros((A, L)); m[y0 + 14:y1 - 14, x0 + 14:x1 - 14] = 1; m = np.asarray(Image.fromarray((m * 255).astype("uint8")).filter(ImageFilter.GaussianBlur(5))) / 255.; m[:y0] = m[y1:] = 0; m[:, :x0] = m[:, x1:] = 0
fundo = com * (1 - m[..., None]) + sem * m[..., None]
grava("fundo", Image.fromarray(np.clip(fundo + R.normal(0, .8, com.shape), 0, 255).astype("uint8")))      # um grao fininho, para a nevoa nao ficar em faixas
olhos = [float(v) for v in re.search(r"OLHOS (.+)", (CENAS / "capa_homem.txt").read_text(errors="replace")).group(1).split()]
print("olhos", olhos, "janelas", re.search(r"JANELAS (.+)", (CENAS / "capa_homem.txt").read_text(errors="replace")).group(1))
com = np.clip(com - .7 * np.clip(sem - com, 0, 60), 4, 255)                                                    # ele um pouco mais escuro que a mata
h = Image.fromarray(com.astype("uint8")); d = ImageDraw.Draw(h)
px = [(olhos[i] * L, (1 - olhos[i + 1]) * A) for i in (0, 2)]
cor = tuple(int(v) for v in np.median(com[int(px[0][1]) - 9:int(px[0][1]) - 5, int(px[0][0]):int(px[1][0]) + 1].reshape(-1, 3), 0))
for x, y in px: d.ellipse((x - 3, y - 3, x + 3, y + 3), fill=cor)                                         # os olhos sao pintados pelo jogo, para poder piscar
h = h.convert("RGBA"); h.putalpha(Image.fromarray((m * 255).astype("uint8"))); grava("homem", h.crop((x0, y0, x1, y1))); print("homem em", x0, y0, x1 - x0, y1 - y0)
grava("frente", Image.open(CENAS / "capa_frente.png").convert("RGBA").filter(ImageFilter.GaussianBlur(1.5)))
# nevoa que emenda dos lados: varias ondas de ruido somadas
f = np.zeros((256, 1024))
for k in (2, 4, 8, 16, 32):
    r = R.random((k, k * 4)); g = np.asarray(Image.fromarray(np.tile(r, (3, 3)).astype("f4")).resize((3072, 768), Image.BICUBIC))[256:512, 1024:2048]; f += g / k ** .9
f = (f - f.min()) / (f.max() - f.min()); f = np.clip((f - .3) / .6, 0, 1) ** 1.3 * np.sin(np.linspace(0, np.pi, 256))[:, None] ** 1.2
grava("nevoa", Image.fromarray(np.dstack([np.full(f.shape, 66), np.full(f.shape, 86), np.full(f.shape, 98), f * 255]).astype("uint8"), "RGBA"))


def titulo(nome, em_cima, embaixo):
    """letra de maquina de escrever, com falhas de tinta"""
    W, H = 1024, 256; i = Image.new("L", (W, H)); d = ImageDraw.Draw(i)
    def linha(t, tam, y, solto):
        q = ImageFont.truetype(str(LETRA), tam); w = sum(q.getlength(c) + solto for c in t) - solto; x = (W - w) / 2
        for c in t: d.text((x, y), c, font=q, fill=255, anchor="ls"); x += q.getlength(c) + solto
        return w
    w = linha(em_cima, 134, 140, 4); linha(embaixo, 46, 214, 11)
    a = np.asarray(i) / 255.; falha = np.asarray(Image.fromarray(R.random((H // 3, W // 3)).astype("f4")).resize((W, H), Image.BICUBIC)); mancha = np.asarray(Image.fromarray(R.random((8, 30)).astype("f4")).resize((W, H), Image.BICUBIC))
    a = a * np.clip(1.15 - 1.5 * np.clip(falha * .55 + mancha * .6 - .62, 0, 1), .25, 1)
    s = np.asarray(Image.fromarray((np.asarray(i))).filter(ImageFilter.GaussianBlur(9))) / 255.             # sombra para ler em cima da mata
    t = a + s * .85 * (1 - a); c = np.array((226, 224, 212.))[None, None] * (a / np.maximum(t, 1e-4))[..., None]
    grava(nome, Image.fromarray(np.dstack([c, t * 255]).clip(0, 255).astype("uint8"), "RGBA"))


titulo("titulo_pt", "ÚLTIMO SINAL", "SOMBRA NA MATA"); titulo("titulo_en", "LAST SIGNAL", "SHADOW IN THE WOODS")
print("capa pronta")
