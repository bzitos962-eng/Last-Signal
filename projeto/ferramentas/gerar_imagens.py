"""Modelos e imagens dos blocos, itens, do Observador e da foto de 1991. Uso: python gerar_imagens.py"""
import json, math, pathlib, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
RES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/lastsignal"
R = np.random.default_rng(7)


def grava(c, o):
    p = RES / c
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(o, separators=(",", ":")), encoding="utf-8") if isinstance(o, dict) else o.save(p)


# cada cor e um quadrado de 8 x 8 com desgaste, numa folha so
CORES = {"preto": (26, 26, 28), "grafite": (54, 56, 60), "metal": (128, 130, 130), "claro": (176, 176, 170), "laranja": (178, 92, 34), "madeira": (112, 78, 44), "madeira2": (78, 52, 30), "osso": (206, 198, 172),
         "ferrugem": (124, 66, 34), "verde": (64, 86, 62), "latao": (170, 134, 62), "vidro": (150, 190, 190), "borracha": (36, 34, 34), "vermelho": (130, 34, 30), "azul": (46, 62, 84), "couro": (92, 58, 36), "papelao": (160, 122, 78)}
BRILHO = {"luz": (255, 214, 130), "led": (120, 255, 130), "led0": (24, 42, 28), "tela": (150, 200, 130), "alerta": (255, 80, 60), "luz0": (60, 54, 44)}
folha, LUGAR = Image.new("RGB", (64, 64)), {}
for i, (n, c) in enumerate({**CORES, **BRILHO}.items()):
    a = np.array(c, float)[None, None] * (1 + (R.normal(0, .07, (8, 8, 1)) if n in CORES else np.zeros((8, 8, 1))))      # o quadrado todo: com 0 sozinho, so um ponto era pintado e o vidro do lampiao ficava preto
    if n in CORES:
        a[0] *= 1.12; a[-1] *= .8; a[:, 0] *= 1.06; a[:, -1] *= .86
        for _ in range(3):
            a[R.integers(8), R.integers(8)] *= .62
    folha.paste(Image.fromarray(np.clip(a, 0, 255).astype("uint8")), (i % 8 * 8, i // 8 * 8))
    LUGAR[n] = (i % 8 * 2, i // 8 * 2)
grava("textures/block/pecas.png", folha)


def cx(cor, x, y, z, X, Y, Z, gira=None, **faces):
    """caixa de um canto ao outro; a imagem usa so o pedaco proporcional ao tamanho de cada face"""
    d = (X - x, Y - y, Z - z)
    def f(lado):
        n = faces.get(lado, cor)
        u, v = LUGAR[n]
        a, b = {"up": (d[0], d[2]), "down": (d[0], d[2]), "north": (d[0], d[1]), "south": (d[0], d[1])}.get(lado, (d[2], d[1]))
        return {"uv": [u, v, u + max(.25, min(2, a / 4)), v + max(.25, min(2, b / 4))], "texture": "#p"}
    e = {"from": [x, y, z], "to": [X, Y, Z], "faces": {l: f(l) for l in ("north", "south", "east", "west", "up", "down")}}
    if gira:
        e["rotation"] = {"origin": gira[2], "axis": gira[0], "angle": gira[1]}
    if any(n in BRILHO and "0" not in n for n in [cor, *faces.values()]):
        e["neoforge_data"] = {"block_light": 15, "sky_light": 15}
    return e


def modelo(nome, caixas, **k):
    grava(f"models/{nome}.json", {"textures": {"p": "lastsignal:block/pecas", "particle": "lastsignal:block/pecas"}, "elements": caixas, **k})


MAO = {"thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [.375] * 3}, "gui": {"rotation": [30, 225, 0], "scale": [.8] * 3}, "ground": {"translation": [0, 3, 0], "scale": [.4] * 3},
       "fixed": {"scale": [.6] * 3}, "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [.4] * 3}}

# ---------------------------------------------------------------- blocos
for lig in (0, 1):
    l = "luz" if lig else "luz0"
    modelo("block/lampiao" + ("" if lig else "_apagado"), [cx("ferrugem", 7.5, 12, 7.5, 8.5, 16, 8.5), cx("ferrugem", 5, 11, 5, 11, 12, 11), cx("ferrugem", 6, 12, 6, 10, 13, 10), cx(l, 5.8, 5, 5.8, 10.2, 11, 10.2), cx("ferrugem", 5, 3, 5, 11, 5, 11)]
           + [cx("ferrugem", x, 5, z, x + .8, 11, z + .8) for x in (5, 10.2) for z in (5, 10.2)])
for lig in (0, 1):                                                               # lampada no fio, com o prato de esmalte
    l = "luz" if lig else "luz0"
    modelo("block/lampada" + ("" if lig else "_apagada"), [cx("preto", 6.5, 15.4, 6.5, 9.5, 16, 9.5), cx("preto", 7.7, 11, 7.7, 8.3, 15.4, 8.3), cx("grafite", 7, 9.6, 7, 9, 11.2, 9), cx("verde", 6, 9.2, 6, 10, 10, 10, down="claro"), cx("verde", 5, 8.5, 5, 11, 9.2, 11, down="claro"), cx("verde", 4, 7.9, 4, 12, 8.5, 12, down="claro"),
                                                                           cx("latao", 7.3, 7.2, 7.3, 8.7, 7.9, 8.7), cx(l, 6.8, 5.2, 6.8, 9.2, 7.3, 9.2), cx(l, 7.2, 4.7, 7.2, 8.8, 5.2, 8.8)])
base = [cx("verde", 0, 0, 2, 16, 8, 14), cx("latao", 7, 5, 1.6, 9, 8, 2)] + [cx("preto", x, 0, 1.8, x + 1, 8.1, 14.2) for x in (2, 13)]
modelo("block/caixa_equipamento", base + [cx("verde", 0, 8, 2, 16, 11, 14)] + [cx("preto", x, 8, 1.8, x + 1, 11.2, 14.2) for x in (2, 13)])
modelo("block/caixa_equipamento_aberta", base + [cx("preto", 1, 7.9, 3, 15, 8.05, 13), cx("verde", 0, 8, 13, 16, 19, 15.5)])
modelo("block/caixa_entrega", [cx("grafite", 2, 0, 3, 14, 13, 13), cx("metal", 1.5, 13, 2.5, 14.5, 15, 13.5), cx("preto", 4.5, 9.5, 2.8, 11.5, 11, 3), cx("ferrugem", 6.5, 4, 2.7, 9.5, 7, 3), cx("preto", 7.7, 4.8, 2.5, 8.3, 6.2, 2.8)])
modelo("block/pacote", [cx("papelao", 2, 0, 4, 14, 8, 12), cx("osso", 7.2, 0, 3.95, 8.8, 8.05, 12.05), cx("claro", 3, 8, 5, 6, 8.06, 7.4), cx("preto", 3.4, 8.05, 5.5, 5.6, 8.08, 5.8), cx("preto", 3.4, 8.05, 6.3, 5, 8.08, 6.6)])
# mesa posta: xicara de cafe com pires, pao no prato
modelo("block/cafe", [cx("claro", 5.4, 0, 3, 10.6, .5, 8.2), cx("claro", 6.4, .5, 4, 9.6, 3.6, 7.2), cx("preto", 6.8, 3.5, 4.4, 9.2, 3.65, 6.8), cx("claro", 9.6, 1.2, 5.2, 10.6, 2.9, 6), cx("claro", 1.5, 0, 8.5, 8, .6, 14), cx("papelao", 2.4, .6, 9.6, 7.2, 2.6, 12.8), cx("osso", 2.8, 2.6, 10, 6.8, 2.9, 12.4), cx("metal", 11.4, 0, 9, 12, .25, 14)])
GIRO = {"north": 0, "east": 90, "south": 180, "west": 270}
for n, (lig, des) in {"lampiao": ("lampiao", "lampiao_apagado"), "lampada": ("lampada", "lampada_apagada"), "caixa_equipamento": ("caixa_equipamento", "caixa_equipamento_aberta"), "caixa_entrega": ("caixa_entrega",) * 2, "pacote": ("pacote",) * 2, "cafe": ("cafe",) * 2}.items():
    grava(f"blockstates/{n}.json", {"variants": {f"facing={l},ligado={v}": {"model": f"lastsignal:block/{m}", "y": g} for l, g in GIRO.items() for v, m in (("true", lig), ("false", des))}})
t = np.array([84, 60, 40], float)[None, None] * (1 + R.normal(0, .16, (16, 16, 1)))
for _ in range(14):
    x, y = R.integers(0, 15, 2); t[y, x:x + 2] = t[y, x:x + 2] * .5
grava("textures/block/terra_remexida.png", Image.fromarray(np.clip(t, 0, 255).astype("uint8")))
grava("models/block/terra_remexida.json", {"parent": "block/cube_all", "textures": {"all": "lastsignal:block/terra_remexida"}})
grava("blockstates/terra_remexida.json", {"variants": {"": {"model": "lastsignal:block/terra_remexida"}}})

# ---------------------------------------------------------------- ferramentas em 3D (o item aponta para -z)
FRENTE = lambda r, t, s: {"firstperson_righthand": {"rotation": r, "translation": t, "scale": [s] * 3}, "firstperson_lefthand": {"rotation": r, "translation": t, "scale": [s] * 3}}
for tipo, tinta, k in [(t, c, k) for t, c in (("", "laranja"), ("_agua", "azul"), ("_sinais", "vermelho")) for k in range(6)]:      # k = quantas luzes acesas no visor
    c = [cx("grafite", 7.4, 7.4, 2, 8.6, 8.6, 15), cx(tinta, 7.2, 7.2, 9, 8.8, 8.8, 10), cx("grafite", 7.5, 7.5, -8, 8.5, 8.5, 2), cx("borracha", 7.1, 8.6, 11.5, 8.9, 11.6, 13.2, ("x", -22.5, [8, 9, 12])),
         cx("borracha", 6.4, 7, 14, 9.6, 8, 20), cx("borracha", 5.9, 7, 16, 6.6, 10, 19), cx("borracha", 9.4, 7, 16, 10.1, 10, 19),
         cx("preto", 6, 8.5, 5.6, 10, 11.2, 9, ("x", -22.5, [8, 9, 7])), cx("tela" if k else "led0", 6.5, 9.1, 8.7, 9.5, 10.8, 9.15, ("x", -22.5, [8, 9, 7]))]
    c += [cx(("alerta" if i > 3 else "led") if i < k else "led0", 6.45 + i * .64, 8.6, 9.0, 6.95 + i * .64, 9.0, 9.2, ("x", -22.5, [8, 9, 7])) for i in range(5)]
    for x, z, X, Z in ((4.5, -15, 11.5, -13.6), (4.5, -7.4, 11.5, -6), (3, -13.8, 4.5, -7.2), (11.5, -13.8, 13, -7.2)):          # bobina
        c.append(cx(tinta if x > 11 or tipo else "preto", x, 5.8, z, X, 6.9, Z))
    c += [cx("preto", 7.4, 6, -13.6, 8.6, 6.7, -7.4), cx("preto", 4.5, 6, -11, 11.5, 6.6, -10), cx("grafite", 7.2, 6.4, -11, 8.8, 8.6, -7.6)]
    modelo(f"item/detector{tipo}_{k}", c, gui_light="front", display={**MAO, "thirdperson_righthand": {"rotation": [35, 0, 0], "translation": [0, 1, -3], "scale": [.8] * 3}, "thirdperson_lefthand": {"rotation": [35, 0, 0], "translation": [0, 1, -3], "scale": [.8] * 3},
           **FRENTE([-14, 4, 0], [-1.5, 1.5, -4], .72), "gui": {"rotation": [30, 225, 0], "translation": [0, -.5, 0], "scale": [.46] * 3}, "ground": {"translation": [0, 3, 0], "scale": [.5] * 3}})
for tipo in ("", "_agua", "_sinais"): grava(f"models/item/detector{tipo}.json", {"parent": f"lastsignal:item/detector{tipo}_0", "overrides": [{"predicate": {"lastsignal:sinal": v}, "model": f"lastsignal:item/detector{tipo}_{k}"} for k, v in ((1, .01), (2, .3), (3, .5), (4, .7), (5, .9))]})
modelo("item/lanterna", [cx("preto", 6.8, 6.8, 4, 9.2, 9.2, 13), cx("grafite", 6.6, 6.6, 12.6, 9.4, 9.4, 13.6), cx("latao", 7.5, 9.1, 7, 8.5, 9.6, 8.6), cx("grafite", 6, 6, .8, 10, 10, 4), cx("luz", 6.4, 6.4, .6, 9.6, 9.6, .85)],
       display={**MAO, "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [.8] * 3}, "thirdperson_lefthand": {"translation": [0, 2, 0], "scale": [.8] * 3}, **FRENTE([4, 6, 0], [1, 2.6, -1], .8), "gui": {"rotation": [30, 225, 0], "scale": [1.1] * 3}})
modelo("item/pa", [cx("madeira", 7.4, 7.4, -2, 8.6, 8.6, 16), cx("madeira2", 5.5, 7.3, 16, 10.5, 8.7, 17.4), cx("metal", 7, 7, -4, 9, 9, -1), cx("ferrugem", 5, 7.6, -9, 11, 8.5, -4), cx("metal", 5.6, 7.6, -11, 10.4, 8.4, -9), cx("claro", 6.6, 7.7, -12, 9.4, 8.3, -11)],
       display={**MAO, "thirdperson_righthand": {"rotation": [60, 0, 0], "translation": [0, 3, -2], "scale": [.8] * 3}, **FRENTE([18, 8, 8], [0, 3, -2], .7), "gui": {"rotation": [30, 225, 0], "scale": [.52] * 3}})
def celular(nome, tela):                                                          # fino, com a tela acesa de um lado
    c = [cx("preto", 5.2, 2, 7.6, 10.8, 13.6, 8.3), cx("grafite", 5.0, 2.2, 7.7, 11.0, 13.4, 8.2), cx("grafite", 5.6, 11.2, 7.3, 7.6, 13.0, 7.6), cx("vidro", 5.9, 12.1, 7.2, 6.5, 12.7, 7.3)]
    v = {"from": [5.4, 2.3, 8.3], "to": [10.6, 13.3, 8.34], "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#t"}}, "neoforge_data": {"block_light": 15, "sky_light": 15}}
    grava(f"models/item/{nome}.json", {"textures": {"p": "lastsignal:block/pecas", "t": f"lastsignal:item/{tela}", "particle": "lastsignal:block/pecas"}, "elements": c + [v], "gui_light": "front",
          "display": {**MAO, "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [.5] * 3}, **FRENTE([-6, -14, 3], [-1.2, 3.2, -.5], .62), "gui": {"rotation": [8, -22, 0], "scale": [1.05] * 3}}, **({} if nome != "celular" else {"overrides": [{"predicate": {"lastsignal:tocando": 1}, "model": "lastsignal:item/celular_tocando"}]})})


celular("celular", "celular_tela"); celular("celular_tocando", "celular_toca")

# ---------------------------------------------------------------- achados: desenhos de 16 x 16
def icone(nome, f):
    i = Image.new("RGBA", (16, 16)); f(ImageDraw.Draw(i))
    a = np.array(i).astype(float); a[..., :3] *= 1 + R.normal(0, .08, (16, 16, 1))
    grava(f"textures/item/{nome}.png", Image.fromarray(np.clip(a, 0, 255).astype("uint8")))
    veste = {"display": {"head": {"scale": [.001] * 3}}} if nome in ("oculos_mergulho", "cilindro") else {}      # na cabeca quem aparece e o modelo de Roupa.java, e nao o icone
    grava(f"models/item/{nome}.json", {"parent": "item/generated", "textures": {"layer0": f"lastsignal:item/{nome}"}, **veste})


def moeda(d):
    d.ellipse((2, 2, 13, 13), fill=(92, 70, 30, 255)); d.ellipse((3, 3, 12, 12), fill=(164, 128, 58, 255)); d.arc((3, 3, 12, 12), 170, 290, fill=(214, 184, 104, 255))
    d.ellipse((6, 4, 9, 7), fill=(112, 84, 36, 255)); d.rectangle((5, 8, 10, 10), fill=(112, 84, 36, 255)); d.point([(4, 9), (11, 5)], fill=(70, 98, 70, 255))


def pregos(d):
    for x, y, X, Y in ((2, 12, 9, 4), (6, 13, 12, 7), (4, 5, 11, 12)):
        d.line((x, y, (x + X) // 2 + 1, (y + Y) // 2, X, Y), fill=(128, 74, 44, 255)); d.point([(X, Y), (X + 1, Y), (X, Y - 1)], fill=(166, 110, 74, 255))


def lata(d):
    d.rectangle((4, 4, 11, 13), fill=(122, 70, 42, 255)); d.ellipse((4, 2, 11, 5), fill=(66, 40, 28, 255)); d.arc((4, 2, 11, 5), 0, 360, fill=(170, 116, 78, 255)); d.rectangle((4, 7, 11, 10), fill=(142, 128, 104, 255)); d.line((6, 5, 6, 13), fill=(156, 92, 56, 255))


def ferradura(d):
    d.arc((3, 2, 12, 13), 140, 400, fill=(110, 78, 62, 255), width=3); d.point([(4, 6), (11, 6), (7, 3), (4, 10), (11, 10)], fill=(40, 28, 24, 255))


def chave(d):
    d.arc((2, 2, 8, 8), 0, 360, fill=(120, 92, 58, 255), width=2); d.line((7, 7, 13, 13), fill=(146, 112, 70, 255), width=2); d.line((11, 13, 13, 11), fill=(98, 72, 46, 255)); d.point([(9, 12), (10, 13), (3, 4), (12, 14)], fill=(98, 72, 46, 255)); d.point([(3, 3), (8, 8)], fill=(188, 152, 98, 255))


def fivela(d):
    d.rectangle((3, 4, 12, 11), outline=(150, 118, 66, 255), width=2); d.line((4, 8, 13, 8), fill=(104, 78, 44, 255)); d.point([(3, 4), (12, 4), (5, 4)], fill=(206, 172, 104, 255))


def colher(d):
    d.ellipse((2, 2, 7, 8), fill=(142, 144, 138, 255)); d.ellipse((3, 3, 6, 6), fill=(98, 100, 98, 255)); d.line((7, 7, 10, 10, 11, 13), fill=(124, 122, 114, 255), width=2); d.point([(3, 2), (4, 3)], fill=(196, 198, 190, 255))


def anzol(d):
    d.line((10, 2, 10, 9), fill=(134, 92, 66, 255)); d.arc((4, 6, 10, 13), 0, 200, fill=(134, 92, 66, 255)); d.point([(4, 8), (5, 9), (3, 9)], fill=(178, 136, 100, 255)); d.arc((9, 1, 11, 3), 0, 360, fill=(98, 66, 46, 255))


def relogio(d):
    d.rectangle((6, 0, 9, 15), fill=(56, 40, 32, 255)); d.ellipse((2, 3, 13, 12), fill=(116, 118, 112, 255)); d.ellipse((4, 4, 11, 11), fill=(196, 190, 164, 255)); d.line((8, 7, 6, 6), fill=(24, 22, 20, 255)); d.line((8, 7, 6, 9), fill=(24, 22, 20, 255)); d.line((9, 4, 11, 8), fill=(232, 236, 230, 255))


def medalhao(d, meio=False):                                                     # um olho gravado no metal
    d.ellipse((1, 1, 14, 14), fill=(52, 44, 34, 255)); d.ellipse((2, 2, 13, 13), fill=(134, 112, 62, 255)); d.arc((2, 2, 13, 13), 170, 280, fill=(206, 182, 112, 255)); d.polygon(((3, 8), (8, 4), (12, 8), (8, 11)), fill=(70, 88, 76, 255)); d.line((8, 5, 8, 10), fill=(14, 14, 12, 255))
    if meio: d.polygon(((8, 0), (6, 4), (9, 7), (7, 10), (9, 15), (15, 15), (15, 0)), fill=(0, 0, 0, 0))
    else: d.point([(6, 3), (9, 6), (7, 10), (9, 12)], fill=(38, 32, 24, 255))


def oculos(d):
    d.rectangle((1, 5, 14, 11), fill=(30, 34, 38, 255)); d.rectangle((2, 6, 6, 10), fill=(86, 132, 140, 255)); d.rectangle((9, 6, 13, 10), fill=(86, 132, 140, 255)); d.line((3, 9, 5, 7), fill=(170, 208, 212, 255)); d.line((10, 9, 12, 7), fill=(170, 208, 212, 255))
    d.point([(1, 5), (14, 5), (1, 11), (14, 11), (7, 11), (8, 11)], fill=(0, 0, 0, 0)); d.line((0, 7, 0, 9), fill=(120, 84, 44, 255)); d.line((15, 7, 15, 9), fill=(120, 84, 44, 255)); d.line((1, 5, 14, 5), fill=(58, 64, 70, 255))


def cilindro(d):
    d.rectangle((5, 4, 10, 14), fill=(168, 140, 44, 255)); d.rectangle((5, 4, 6, 14), fill=(206, 178, 74, 255)); d.rectangle((9, 5, 10, 14), fill=(112, 92, 32, 255)); d.rectangle((6, 2, 9, 3), fill=(98, 102, 102, 255)); d.line((5, 1, 11, 1), fill=(146, 150, 148, 255)); d.line((5, 8, 10, 8), fill=(54, 50, 40, 255)); d.point([(7, 11), (6, 6), (9, 12)], fill=(118, 74, 42, 255))


for n, f in (("moeda_antiga", moeda), ("pregos_tortos", pregos), ("lata_enferrujada", lata), ("ferradura", ferradura), ("chave_velha", chave), ("fivela", fivela), ("colher", colher), ("anzol", anzol), ("relogio_parado", relogio), ("metade_medalhao", lambda d: medalhao(d, True)), ("cilindro", cilindro), ("oculos_mergulho", oculos), ("medalhao", medalhao)):
    icone(n, f)

# ---------------------------------------------------------------- o homem escuro: agora e feito em homem_liso.py (malha lisa, pele e olhos)

# ---------------------------------------------------------------- pecas da tela do celular (as fotos vem de fotos_blender.py e revelar_fotos.py)
Q = 4
def liso(w, h, f, nome):
    """desenha grande e encolhe; blur = o jogo nao deixa quadriculado"""
    i = Image.new("RGBA", (w * Q, h * Q)); f(ImageDraw.Draw(i), i); grava(nome, i.resize((w, h), Image.LANCZOS))
    (RES / (nome + ".mcmeta")).write_text('{"texture": {"blur": true, "clamp": true}}')


def circulo(d, i): d.rectangle((0, 0, 256, 256), fill=(255, 255, 255, 0)); d.ellipse((0, 0, 255, 255), fill="white")
liso(64, 64, circulo, "textures/gui/celular/circulo.png")
a = np.array(Image.open(RES / "textures/gui/celular/circulo.png")); a[..., :3] = 255; grava("textures/gui/celular/circulo.png", Image.fromarray(a))


def aparelho(d, i):
    k = Q * 2; W, H = 388, 788
    d.rounded_rectangle((0, 0, W * k - 1, H * k - 1), 50 * k, fill=(58, 60, 64)); d.rounded_rectangle((2 * k, 2 * k, (W - 2) * k, (H - 2) * k), 48 * k, fill=(22, 23, 25)); d.rounded_rectangle((4 * k, 4 * k, (W - 4) * k, (H - 4) * k), 46 * k, fill=(6, 6, 7))
    d.rounded_rectangle((14 * k, 14 * k, (W - 14) * k, (H - 14) * k), 36 * k, fill=(0, 0, 0, 0)); d.rounded_rectangle((W * k // 2 - 40 * k, 24 * k, W * k // 2 + 40 * k, 42 * k), 9 * k, fill=(4, 4, 5)); d.ellipse((W * k // 2 + 20 * k, 27 * k, W * k // 2 + 32 * k, 39 * k), fill=(18, 24, 36))
    rr = random.Random(8); ox, oy = (W - 22) * k, (H - 120) * k                    # o canto trincado
    for g in (1.7, 2.1, 2.5, 2.95, 3.4, 3.9, 4.3):
        x, y, an = ox, oy, g
        for _ in range(rr.randint(3, 6)):
            c = rr.uniform(10, 26) * k; X, Y = x + math.cos(an) * c, y + math.sin(an) * c; d.line((x, y, X, Y), fill=(225, 235, 240, 120), width=Q); d.line((x + Q, y + Q, X + Q, Y + Q), fill=(0, 0, 0, 110), width=Q); x, y = X, Y; an += rr.uniform(-.45, .45)
i8 = Image.new("RGBA", (388 * 8, 788 * 8)); aparelho(ImageDraw.Draw(i8), i8); grava("textures/gui/celular/aparelho.png", i8.resize((776, 1576), Image.LANCZOS)); (RES / "textures/gui/celular/aparelho.png.mcmeta").write_text('{"texture": {"blur": true, "clamp": true}}')


def app(nome, de, ate, f):
    def g(d, i):
        n = 144 * Q; y = np.linspace(0, 1, n)[:, None, None]; c = np.repeat(np.array(de) * (1 - y) + np.array(ate) * y, n, 1).astype("uint8"); m = Image.new("L", (n, n), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, n - 1, n - 1), n * .235, fill=255)
        i.paste(Image.fromarray(c), mask=m); f(d, n / 100)
    liso(144, 144, g, f"textures/gui/celular/app_{nome}.png")


BR = (246, 248, 249)
def fone(d, k, cor=BR, x=50, y=50, t=1.0, gira=0):
    """um fone deitado em arco"""
    p = lambda a, r: (x * k + math.cos(math.radians(a + gira)) * r * k * t, y * k + math.sin(math.radians(a + gira)) * r * k * t)
    ox, oy = p(0, 0); cx0, cy0 = x * k + math.cos(math.radians(90 + gira)) * 12 * k * t, y * k + math.sin(math.radians(90 + gira)) * 12 * k * t
    q = lambda a, r: (cx0 + math.cos(math.radians(a + gira)) * r * k * t, cy0 + math.sin(math.radians(a + gira)) * r * k * t)
    d.polygon([q(a, 31) for a in range(-162, -17, 4)] + [q(a, 19) for a in range(-18, -163, -4)], fill=cor)
    for a in (-160, -20): d.polygon([q(a - 17, 34), q(a + 17, 34), q(a + 22, 14), q(a - 22, 14)], fill=cor)


def bolha(d, k): d.rounded_rectangle((21 * k, 25 * k, 79 * k, 67 * k), 13 * k, fill=BR); d.polygon([(30 * k, 60 * k), (30 * k, 80 * k), (50 * k, 64 * k)], fill=BR); [d.ellipse((x * k - 4 * k, 42 * k, x * k + 4 * k, 50 * k), fill=(44, 120, 76)) for x in (36, 50, 64)]
def carta(d, k): d.rounded_rectangle((19 * k, 29 * k, 81 * k, 72 * k), 6 * k, fill=BR); d.line([(21 * k, 33 * k), (50 * k, 55 * k), (79 * k, 33 * k)], fill=(54, 104, 158), width=int(4 * k), joint="curve")
def monte(d, k): d.rounded_rectangle((20 * k, 26 * k, 80 * k, 74 * k), 7 * k, fill=BR); d.polygon([(25 * k, 69 * k), (43 * k, 42 * k), (55 * k, 58 * k), (63 * k, 49 * k), (75 * k, 69 * k)], fill=(70, 96, 88)); d.ellipse((60 * k, 33 * k, 69 * k, 42 * k), fill=(224, 172, 84))
def predio(d, k):
    d.polygon([(20 * k, 41 * k), (50 * k, 23 * k), (80 * k, 41 * k)], fill=BR); d.rectangle((20 * k, 69 * k, 80 * k, 76 * k), fill=BR)
    for x in (27, 41, 55, 69): d.rectangle((x * k - 2 * k, 45 * k, x * k + 5 * k, 66 * k), fill=BR)
def folha_(d, k):
    d.rounded_rectangle((27 * k, 21 * k, 73 * k, 79 * k), 6 * k, fill=BR)
    for y, x in ((35, 64), (46, 64), (57, 52)): d.rounded_rectangle((36 * k, y * k, x * k, (y + 4) * k), 2 * k, fill=(168, 132, 58))
def pino(d, k):
    d.polygon([(16 * k, 34 * k), (38 * k, 27 * k), (62 * k, 34 * k), (84 * k, 27 * k), (84 * k, 72 * k), (62 * k, 79 * k), (38 * k, 72 * k), (16 * k, 79 * k)], fill=BR); d.polygon([(38 * k, 27 * k), (62 * k, 34 * k), (62 * k, 79 * k), (38 * k, 72 * k)], fill=(206, 218, 220))
    d.polygon([(39 * k, 42 * k), (61 * k, 42 * k), (50 * k, 62 * k)], fill=(206, 66, 58)); d.ellipse((37 * k, 23 * k, 63 * k, 49 * k), fill=(206, 66, 58)); d.ellipse((45 * k, 31 * k, 55 * k, 41 * k), fill=BR)
app("mapa", (92, 170, 168), (42, 104, 112), pino)
def sacola(d, k):
    d.arc((36 * k, 18 * k, 64 * k, 54 * k), 180, 360, fill=BR, width=int(5 * k)); d.polygon([(24 * k, 37 * k), (76 * k, 37 * k), (80 * k, 80 * k), (20 * k, 80 * k)], fill=BR); d.arc((37 * k, 36 * k, 63 * k, 60 * k), 0, 180, fill=(170, 92, 60), width=int(4 * k))
app("loja", (224, 138, 92), (170, 82, 52), sacola); app("telefone", (88, 178, 118), (46, 122, 76), lambda d, k: fone(d, k, t=1.0, gira=-135)); app("mensagens", (82, 172, 112), (38, 108, 68), bolha); app("email", (96, 158, 214), (44, 92, 146), carta); app("fotos", (120, 138, 132), (62, 78, 74), monte); app("banco", (62, 106, 128), (28, 58, 74), predio); app("notas", (222, 182, 98), (168, 126, 50), folha_)
liso(96, 96, lambda d, i: fone(d, 96 * Q / 100, t=1.35, gira=-135), "textures/gui/celular/fone.png"); liso(96, 96, lambda d, i: fone(d, 96 * Q / 100, y=46, t=1.35), "textures/gui/celular/fone_desliga.png")

liso(32, 32, lambda d, i: d.line([(6 * Q, 17 * Q), (13 * Q, 24 * Q), (26 * Q, 9 * Q)], fill="white", width=4 * Q, joint="curve"), "textures/gui/celular/certo.png")

# a tela que se ve no aparelho na mao
f = Image.open(RES / "textures/gui/celular/fundo.png").convert("RGB").resize((64, 135), Image.LANCZOS).crop((0, 0, 64, 128)); t = Image.fromarray(np.clip(np.array(f, float) * 1.5, 0, 255).astype("uint8")); d = ImageDraw.Draw(t)
for k in range(6):
    x, y = 8 + k % 3 * 18, 84 + k // 3 * 19; d.rounded_rectangle((x, y, x + 12, y + 12), 3, fill=((70, 150, 96), (62, 142, 92), (76, 128, 184), (98, 114, 108), (50, 86, 104), (204, 164, 84))[k])
d.rectangle((18, 18, 45, 20), fill=(240, 244, 246)); d.rectangle((22, 24, 41, 25), fill=(176, 186, 190)); grava("textures/item/celular_tela.png", t)
t = Image.fromarray(np.clip(np.array(f, float) * .8, 0, 255).astype("uint8")); d = ImageDraw.Draw(t); d.ellipse((20, 20, 43, 43), fill=(130, 108, 62)); d.rectangle((14, 52, 49, 55), fill=(244, 246, 247)); d.rectangle((20, 60, 43, 61), fill=(176, 186, 190)); d.ellipse((8, 96, 24, 112), fill=(214, 66, 60)); d.ellipse((39, 96, 55, 112), fill=(66, 186, 112)); grava("textures/item/celular_toca.png", t)
for n in ("fundo", "foto_cabana", "foto_trilha", "foto_noite"): (RES / f"textures/gui/celular/{n}.png.mcmeta").write_text('{"texture": {"blur": true, "clamp": true}}')
(RES / "textures/gui/foto_1991.png.mcmeta").write_text('{"texture": {"blur": true, "clamp": true}}')
print("imagens prontas")
f = Image.open(RES / "textures/gui/foto_1991.png").convert("RGBA").resize((58, 44), Image.LANCZOS); i = Image.new("RGBA", (64, 64)); i.paste(f, (3, 10)); i = i.rotate(8, Image.BICUBIC); a = np.array(i); a[..., 3] = np.where(a[..., 3] > 120, 255, 0); grava("textures/item/foto_1991.png", Image.fromarray(a))
grava("models/item/foto_1991.json", {"parent": "item/generated", "textures": {"layer0": "lastsignal:item/foto_1991"}})

# as fotos dos moradores (revelar_fotos.py): o porta-retrato inclinado para tras, em cima do movel, e a foto na mao
for n in ("familias", "criancas", "casal", "dono", "dono_noite"):
    n = "foto_" + n; q = Image.open(RES / f"textures/gui/celular/{n}.png").convert("RGBA")
    grava(f"textures/block/{n}.png", q.resize((64, 64), Image.LANCZOS))
    f = q.resize((58, 44), Image.LANCZOS); i = Image.new("RGBA", (64, 64)); i.paste(f, (3, 10)); i = i.rotate(-6, Image.BICUBIC); a = np.array(i); a[..., 3] = np.where(a[..., 3] > 120, 255, 0); grava(f"textures/item/{n}.png", Image.fromarray(a))
    grava(f"models/item/{n}.json", {"parent": "item/generated", "textures": {"layer0": f"lastsignal:item/{n}"}})
    deita = {"angle": 22.5, "axis": "x", "origin": [8, 0, 6.4]}
    pecas = [cx("preto", 2.4, 0, 6, 13.6, 9.2, 7), cx("papelao", 7.4, 0, 7, 8.6, 6, 7.4)] + [{"from": [3, .6, 5.95], "to": [13, 8.6, 6], "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#f"}}}]
    for c in pecas: c["rotation"] = deita
    grava(f"models/block/{n}.json", {"textures": {"p": "lastsignal:block/pecas", "particle": "lastsignal:block/pecas", "f": f"lastsignal:block/{n}"}, "elements": pecas})
    grava(f"blockstates/{n}.json", {"variants": {f"facing={l},ligado={v}": {"model": f"lastsignal:block/{n}", "y": g} for l, g in GIRO.items() for v in ("true", "false")}})

# ---------------------------------------------------------------- sino da igreja (cliente/Torre.java): bronze velho; a faixa de baixo e a madeira da travessa
def macio(q, r, escala):
    """ruido que emenda dos lados"""
    a = q.normal(0, 1, (256, 256)); f = np.fft.fft2(a); y, x = np.meshgrid(np.fft.fftfreq(256), np.fft.fftfreq(256), indexing="ij")
    b = np.real(np.fft.ifft2(f * np.exp(-((x * escala[0]) ** 2 + (y * escala[1]) ** 2)))); return b / b.std()


q = np.random.default_rng(1991)
mancha, risco, fino = macio(q, 0, (60, 60)), macio(q, 0, (14, 130)), macio(q, 0, (5, 5))
verde = np.clip(mancha * .45 + risco * .55 - .15, 0, 1)[..., None]
b = np.array([122, 92, 50], float) * (1 + .10 * fino + .12 * mancha)[..., None]
b = b * (1 - verde * .75) + np.array([74, 104, 88], float) * verde * .75
b *= (1 - .35 * np.clip(-risco - .8, 0, 1))[..., None]
for y in (34, 38, 92, 96, 112): b[y] *= .62; b[y + 1] *= 1.18
m = np.array([70, 50, 34], float) * (1 + .22 * macio(q, 0, (90, 6)) * .5 + .08 * fino)[..., None]
b[226:] = m[226:]
grava("textures/entity/sino.png", Image.fromarray(np.clip(b, 0, 255).astype("uint8")))
grava("models/block/sino.json", {"textures": {"particle": "minecraft:block/raw_copper_block"}})
grava("blockstates/sino.json", {"variants": {"": {"model": "lastsignal:block/sino"}}})
