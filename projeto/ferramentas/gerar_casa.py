"""A casa sozinha: abandonada, sem luz, com buracos no telhado. Porta para o sul (z maior). y=0 e o nivel do chao."""
import random
from estrutura import salvar_nbt, conectar, andar
B, r = {}, random.Random(21)
X, Y, Z = 15, 13, 14
bl = lambda n, **k: (n, tuple(sorted(k.items())))


def por(x, y, z, n, **k):
    B[x, y, z] = bl(n, **k)


for x in range(1, 14):
    for z in range(1, 14):
        for y in range(1, 12):
            por(x, y, z, "air")
PAREDE = ["dark_oak_planks"] * 4 + ["spruce_planks"] * 2 + ["stripped_dark_oak_wood"]
for x in range(2, 13):
    for z in range(2, 11):
        por(x, 0, z, r.choice(["mossy_cobblestone", "cobblestone", "mossy_cobblestone"]))
        por(x, 1, z, r.choice(["dark_oak_planks"] * 5 + ["spruce_planks", "coarse_dirt"]))
for y in range(2, 6):
    for x in range(2, 13):
        for z in range(2, 11):
            if x in (2, 12) or z in (2, 10):
                canto = x in (2, 12) and z in (2, 10)
                por(x, y, z, "dark_oak_log" if canto else r.choice(PAREDE), **({"axis": "y"} if canto else {}))
            elif x == 8 and z != 6:                                               # parede do meio, com a passagem no z = 6
                por(x, y, z, r.choice(PAREDE))
for x, y, z in ((4, 3, 10), (4, 4, 10), (10, 3, 10), (10, 4, 10), (5, 3, 2), (5, 4, 2), (2, 3, 6), (2, 4, 6), (12, 3, 5), (12, 4, 5)):
    if r.random() < .45:                                                         # quase todos os vidros ja quebraram
        por(x, y, z, "glass_pane", waterlogged="false")
    else:
        por(x, y, z, "air")
for x, y in ((3, 3), (3, 4), (5, 4), (9, 3), (11, 3), (11, 4)):
    por(x, y, 11, "dark_oak_trapdoor", facing="south", half="bottom", open="true", powered="false", waterlogged="false")
for y, h in ((2, "lower"), (3, "upper")):
    por(6, y, 10, "dark_oak_door", facing="north", half=h, hinge="left", open="true", powered="false")
por(6, 1, 11, "dark_oak_slab", type="top", waterlogged="false"); por(6, 1, 12, "cobblestone_slab", type="bottom", waterlogged="false")
FUROS = {(4, 8), (5, 8), (4, 7), (5, 7), (10, 4), (10, 5), (11, 4)}                  # telhado que caiu
for x in range(1, 14):
    for k in range(-1, 4):
        for z, f in ((2 + k, "south"), (10 - k, "north")):
            if (x, z) in FUROS or r.random() < .05:
                continue
            por(x, 6 + k, z, "dark_oak_stairs" if r.random() < .75 else "spruce_stairs", facing=f, half="bottom", shape="straight", waterlogged="false")
    if x not in (4, 5):
        por(x, 10, 6, "dark_oak_slab", type="bottom", waterlogged="false")
for x in (2, 12):
    for k in range(0, 4):
        for z in range(3 + k, 10 - k):
            por(x, 6 + k, z, r.choice(PAREDE))
for z in range(3, 10):
    por(8, 6, z, "stripped_dark_oak_log", axis="z")
# dentro: sala a esquerda, quarto a direita
por(4, 2, 5, "dark_oak_fence", waterlogged="false"); por(4, 3, 5, "dark_oak_pressure_plate", powered="false")
por(5, 2, 5, "dark_oak_stairs", facing="east", half="bottom", shape="straight", waterlogged="false")
por(3, 2, 3, "bookshelf"); por(3, 3, 3, "bookshelf"); por(4, 2, 3, "barrel", facing="up", open="true"); por(7, 2, 3, "furnace", facing="south", lit="false")
por(4, 2, 8, "dark_oak_stairs", facing="north", half="top", shape="straight", waterlogged="false"); por(5, 2, 7, "dark_oak_slab", type="bottom", waterlogged="false")
por(11, 2, 3, "gray_bed", facing="north", occupied="false", part="head"); por(11, 2, 4, "gray_bed", facing="north", occupied="false", part="foot")
for i, x in enumerate((9, 10, 11)):                                              # sete velas apagadas no quarto: uma para cada um da foto
    por(x, 2, 9, "candle", candles=str((3, 1, 3)[i]), lit="false", waterlogged="false")
por(9, 2, 3, "dark_oak_stairs", facing="south", half="bottom", shape="straight", waterlogged="false")
for p in ((3, 5, 9), (7, 5, 3), (9, 5, 9), (11, 5, 3), (3, 5, 3), (11, 7, 6), (6, 8, 6)):
    por(*p, "cobweb")
conectar(B)
for (x, y, z), (n, p) in list(B.items()):
    if n.endswith("_fence") or n == "glass_pane":
        d = dict(p)
        for a, (i, k) in {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}.items():
            v = B.get((x + i, y, z + k), ("air",))[0]
            d[a] = "true" if (v.endswith("_fence") if n != "glass_pane" else v != "air" and "trapdoor" not in v and "cobweb" not in v) else "false"
        B[x, y, z] = (n, tuple(sorted(d.items())))
cheio = {p: b for p, b in B.items() if b[0] not in ("air", "cobweb") and not b[0].endswith("_door")}
visto = andar(cheio, (X, Y, Z), (6, 2, 9), -9)
for nome, p in {"quarto": (10, 2, 6), "fora": (6, 2, 11), "sala": (6, 2, 4)}.items():
    assert p in visto, nome
salvar_nbt("../src/main/resources/data/lastsignal/structure/casa.nbt", B, (X, Y, Z))
