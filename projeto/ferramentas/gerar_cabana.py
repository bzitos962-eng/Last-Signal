"""A cabana: madeira velha, telhado vermelho, venezianas e varanda. Porta para o norte (z menor). y=0 e o nivel do chao."""
import random
from estrutura import salvar_nbt, conectar, andar
B, r = {}, random.Random(9)
X, Y, Z = 17, 14, 16
bl = lambda n, **k: (n, tuple(sorted(k.items())))


def por(x, y, z, n, **k):
    B[x, y, z] = bl(n, **k)


for x in range(1, 16):                                                           # tira o mato do caminho
    for z in range(1, 14):
        for y in range(1, 13):
            por(x, y, z, "air")
for x in range(2, 15):
    for z in range(1, 13):
        por(x, 0, z, r.choice(["cobblestone", "cobblestone", "mossy_cobblestone"]))
        por(x, 1, z, "dark_oak_planks" if z >= 4 else r.choice(["spruce_planks"] * 4 + ["stripped_spruce_wood"]))
for x in (7, 8, 9):
    por(x, 1, 0, "spruce_stairs", facing="south", half="bottom", shape="straight", waterlogged="false")
JAN = {4, 5, 11, 12}
for y in range(2, 6):
    for x in range(2, 15):
        for z in range(4, 13):
            if x not in (2, 14) and z not in (4, 12):
                continue
            canto = (x in (2, 14) and z in (4, 8, 12)) or (z in (4, 12) and x in (2, 7, 9, 14)) and not (z == 12 and x in (7, 9))
            if canto or z == 12 and x == 8:
                por(x, y, z, "spruce_log", axis="y")
            else:
                por(x, y, z, r.choice(["spruce_planks"] * 5 + ["dark_oak_planks"] * 2 + ["stripped_dark_oak_wood"]))
for z in (4, 12):                                                                # janelas e venezianas
    for x in JAN:
        for y in (3, 4):
            por(x, y, z, "glass_pane", waterlogged="false")
    fora, f = (3, "north") if z == 4 else (13, "south")
    for x, y in [(3, 3), (3, 4), (6, 3), (6, 4), (10, 3), (10, 4), (13, 3), (13, 4)]:
        if (x, y, z) != (6, 3, 12):                                              # uma ja caiu
            por(x, y, fora, "spruce_trapdoor", facing=f, half="bottom", open="true", powered="false", waterlogged="false")
for x in (2, 14):
    for z in (6, 10):
        for y in (3, 4):
            por(x, y, z, "glass_pane", waterlogged="false")
for y, h in ((2, "lower"), (3, "upper")):
    por(8, y, 4, "spruce_door", facing="south", half=h, hinge="left", open="false", powered="false")
# telhado
for x in range(1, 16):
    for k in range(-1, 4):                                                        # k = 0 em cima da parede
        for z, f in ((4 + k, "south"), (12 - k, "north")):
            velho = r.random()
            por(x, 6 + k, z, "dark_oak_stairs" if velho < .07 else "mangrove_stairs" if velho < .2 else "red_nether_brick_stairs", facing=f, half="bottom", shape="straight", waterlogged="false")
    por(x, 10, 8, "red_nether_brick_slab", type="bottom", waterlogged="false")
    por(x, 9, 8, "red_nether_bricks")
    por(x, 5, 2, "red_nether_brick_slab", type="bottom", waterlogged="false")     # tres blocos livres embaixo
    por(x, 5, 1, "red_nether_brick_slab" if r.random() > .12 else "dark_oak_slab", type="bottom", waterlogged="false")
for x in (2, 14):                                                                # oitao
    for k in range(0, 4):
        for z in range(5 + k, 12 - k):
            por(x, 6 + k, z, "spruce_log" if z == 8 else r.choice(["spruce_planks", "spruce_planks", "dark_oak_planks"]), **({"axis": "y"} if z == 8 else {}))
for x in (5, 11):                                                                # vigas
    for z in range(5, 12):
        por(x, 6, z, "stripped_dark_oak_log", axis="z")
for x in (2, 6, 10, 14):                                                         # postes da varanda
    for y in (2, 3, 4):
        por(x, y, 1, "spruce_fence", waterlogged="false")
for x in (3, 4, 5, 11, 12, 13):
    por(x, 2, 1, "spruce_fence", waterlogged="false")
# dentro
LAMP = lambda x, y, z: por(x, y, z, "lastsignal:lampada", ligado="true", facing="north")
LAMP(5, 5, 8); LAMP(11, 5, 8); LAMP(10, 4, 3)
por(10, 5, 3, "red_nether_brick_stairs", facing="south", half="bottom", shape="straight", waterlogged="false")
por(3, 2, 10, "red_bed", facing="south", occupied="false", part="foot"); por(3, 2, 11, "red_bed", facing="south", occupied="false", part="head")
por(4, 2, 11, "barrel", facing="up", open="false")
por(4, 3, 11, "candle", candles="2", lit="true", waterlogged="false")
for x, n in ((7, "barrel"), (8, "spruce_slab"), (9, "barrel")):
    por(x, 2, 11, n, **({"facing": "north", "open": "false"} if n == "barrel" else {"type": "top", "waterlogged": "false"}))
por(9, 3, 11, "candle", candles="1", lit="true", waterlogged="false")
por(8, 2, 10, "dark_oak_stairs", facing="north", half="bottom", shape="straight", waterlogged="false")
por(12, 2, 5, "lastsignal:caixa_equipamento", ligado="true", facing="south")
por(12, 2, 3, "lastsignal:caixa_entrega", ligado="true", facing="north")
for y in range(1, 13):                                                           # fogao e chamine
    for z in ((8, 9) if y < 6 else (8,)):
        por(13, y, z, r.choice(["cobblestone", "cobblestone", "andesite", "mossy_cobblestone"]))
por(13, 2, 8, "furnace", facing="west", lit="false"); por(13, 13, 8, "cobblestone_wall", up="true", north="none", south="none", east="none", west="none", waterlogged="false")
por(12, 2, 11, "crafting_table"); por(13, 2, 11, "bookshelf"); por(13, 3, 11, "bookshelf"); por(3, 2, 5, "barrel", facing="up", open="false"); por(3, 3, 5, "barrel", facing="north", open="false")
por(4, 2, 5, "composter", level="0")
for x in range(6, 11):
    for z in (7, 8):
        por(x, 2, z, "brown_carpet")
por(8, 2, 8, "air"); por(8, 2, 7, "air")
for p in ((3, 5, 11), (13, 5, 5), (4, 7, 7), (12, 8, 8)):
    por(*p, "cobweb")
for z in range(6, 10):                                                           # lenha
    for y in (1, 2):
        if (z, y) != (9, 2):
            por(15, y, z, "spruce_log", axis="x")
conectar(B)
for (x, y, z), (n, p) in list(B.items()):                                        # nao prende a cerca no ar
    if n.endswith("_fence"):
        B[x, y, z] = (n, tuple((a, "true" if a in ("north", "south", "east", "west") and B.get((x + {"east": 1, "west": -1}.get(a, 0), y, z + {"south": 1, "north": -1}.get(a, 0)), ("air",))[0].endswith("_fence") else "false") for a, b in p))
    if n == "glass_pane":
        d = dict(p)
        for a, (i, k) in {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}.items():
            v = B.get((x + i, y, z + k), ("air",))[0]
            d[a] = "true" if v not in ("air",) and "trapdoor" not in v and "bed" not in v else "false"
        B[x, y, z] = (n, tuple(sorted(d.items())))
cheio = {p: b for p, b in B.items() if b[0] != "air"}
visto = andar(cheio, (X, Y, Z), (8, 2, 8), -9)
for nome, p in {"mesa": (7, 2, 10), "equipamento": (12, 2, 6), "entrega": (11, 2, 3), "fora": (8, 2, 2)}.items():
    assert p in visto, nome
salvar_nbt("../src/main/resources/data/lastsignal/structure/cabana.nbt", B, (X, Y, Z))
