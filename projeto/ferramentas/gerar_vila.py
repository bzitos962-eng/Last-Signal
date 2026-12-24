"""A vila velha: rua, seis casas, igreja com torre e cemiterio. Um arquivo so. As contas usam o lugar no mundo; y = 0 e o nivel do chao."""
import random
from estrutura import salvar_nbt, conectar, andar
X0, Z0, X, Y, Z = 92, -94, 80, 30, 62
B, r = {}, random.Random(9)
bl = lambda n, **k: (n, tuple(sorted(k.items())))


def por(x, y, z, n, **k): B[x - X0, y, z - Z0] = bl(n, **k)
def ar(x0, y0, z0, x1, y1, z1):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1): por(x, y, z, "air")
def escada(x, y, z, f, n="dark_oak_stairs", half="bottom"): por(x, y, z, n, facing=f, half=half, shape="straight", waterlogged="false")
def laje(x, y, z, n="dark_oak_slab", tipo="bottom"): por(x, y, z, n, type=tipo, waterlogged="false")
def porta(x, z, f, aberta="false", dobra="left"):
    for y, h in ((1, "lower"), (2, "upper")): por(x, y, z, "lastsignal:porta_casa", facing=f, half=h, hinge=dobra, open=aberta, powered="false")
def lampiao(x, y, z): por(x, y, z, "lastsignal:lampiao", ligado="false", lado="north")


def casa(x0, z0, w, d, frente, ruina, paredes, mesa=True):
    """frente = lado da porta (north ou south); ruina de 0 a 1"""
    x1, z1, alto = x0 + w - 1, z0 + d - 1, 4
    ar(x0 - 1, 1, z0 - 1, x1 + 1, 9, z1 + 1)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            por(x, 0, z, r.choice(["dark_oak_planks"] * 5 + ["spruce_planks", "coarse_dirt"]))
            borda, canto = x in (x0, x1) or z in (z0, z1), x in (x0, x1) and z in (z0, z1)
            for y in range(1, alto + 1):
                if canto: por(x, y, z, "stripped_dark_oak_log" if ruina < .5 else "dark_oak_log", axis="y")
                elif borda and (y == 1 or r.random() > ruina * (y - 1) * .3): por(x, y, z, "mossy_cobblestone" if y == 1 and r.random() < .6 else "cobblestone" if y == 1 else r.choice(paredes))
    meio = (x0 + x1) // 2
    zf, zt = (z1, z0) if frente == "south" else (z0, z1)
    for x in (x0 + 2, x1 - 2):                                                    # janelas
        for z in (zf, zt):
            if x != meio:
                por(x, 2, z, *(("glass_pane",) if r.random() < .55 else ("air",)))
    por(x0, 2, (z0 + z1) // 2, "glass_pane"); por(x1, 2, (z0 + z1) // 2, "air")
    porta(meio, zf, {"south": "north", "north": "south"}[frente])
    por(meio, 3, zf, "dark_oak_planks")
    n = (d + 2) // 2                                                              # telhado de duas aguas
    for x in range(x0 - 1, x1 + 2):
        for k in range(n):
            for z, f in ((z0 - 1 + k, "south"), (z1 + 1 - k, "north")):
                if z == (z1 + 1 - k) and z <= z0 - 1 + k and f == "north" and z == z0 - 1 + k: continue
                if r.random() > ruina * .45: escada(x, alto + k + (0 if k else 0), z, f, "dark_oak_stairs" if r.random() < .8 else "spruce_stairs")
        if (d + 2) % 2 and r.random() > ruina * .4: laje(x, alto + n, z0 - 1 + n)
    for x in (x0, x1):
        for k in range(1, n):
            for z in range(z0 + k - 0, z1 - k + 1):
                if r.random() > ruina * .5 and (x - X0, alto + k, z - Z0) not in {p for p, b in B.items() if "stairs" in b[0]}: por(x, alto + k, z, r.choice(paredes))
    if mesa:                                                                      # a mesa ainda esta posta
        mz = (z0 + z1) // 2 + (-1 if frente == "south" else 1)
        for x in (x0 + 2, x0 + 3):
            por(x, 1, mz, "dark_oak_fence", waterlogged="false"); por(x, 2, mz, "dark_oak_pressure_plate" if x == x0 + 2 else "candle", **({"powered": "false"} if x == x0 + 2 else {"candles": "2", "lit": "false", "waterlogged": "false"}))
        escada(x0 + 1, 1, mz, "west"); escada(x0 + 4, 1, mz, "east")
        f = "north" if frente == "south" else "south"
        por(x1 - 1, 1, zt + (1 if frente == "south" else -1), "white_bed", facing=f, occupied="false", part="head"); por(x1 - 1, 1, zt + (2 if frente == "south" else -2), "white_bed", facing=f, occupied="false", part="foot")
        por(x1 - 2, 1, zt + (1 if frente == "south" else -1), r.choice(["bookshelf", "crafting_table"])); por(x0 + 1, 1, zt + (1 if frente == "south" else -1), "barrel", facing="up", open=r.choice(["true", "false"]))
    for p in ((x0 + 1, 4, z0 + 1), (x1 - 1, 4, z1 - 1), (x1 - 1, 3, z0 + 1)):
        por(*p, "cobweb")
    return meio, zf


AZUL = ["spruce_planks"] * 5 + ["stripped_spruce_wood"]
ESCURA = ["dark_oak_planks"] * 5 + ["spruce_planks"]
PORTAS = [casa(103, -79, 9, 8, "south", .12, AZUL), casa(117, -81, 10, 9, "south", .3, ESCURA), casa(132, -79, 9, 8, "south", .05, AZUL),
          casa(101, -57, 9, 8, "north", .25, ESCURA), casa(115, -57, 10, 9, "north", .1, AZUL), casa(131, -57, 9, 8, "north", .8, ["dark_oak_planks", "coal_block", "stripped_dark_oak_wood"], False)]

# rua de terra batida, poco e postes apagados
for x in range(100, 146):
    for z in range(-67, -60):
        if abs(z + 64) + r.random() * 2 < 3.6: por(x, 0, z, r.choice(["gravel", "coarse_dirt", "coarse_dirt", "podzol", "mossy_cobblestone"])); por(x, 1, z, "air"); por(x, 2, z, "air")
for mx, mz in PORTAS:
    for z in range(min(mz, -64), max(mz, -64) + 1):
        if z != mz and abs(z - mz) < 5: por(mx, 0, z, "gravel"); por(mx, 1, z, "air"); por(mx, 2, z, "air")
for x in range(124, 127):
    for z in range(-65, -62):
        for y in (1, 2, 3, 4): por(x, y, z, "air")
        if (x, z) == (125, -64):
            por(x, 0, z, "air"); por(x, 3, z, "chain", axis="y", waterlogged="false")
            for y in (2,): por(x, y, z, "chain", axis="y", waterlogged="false")
        else: por(x, 1, z, "mossy_cobblestone_wall", up="true", north="none", south="none", east="none", west="none", waterlogged="false") if (x in (124, 126) and z in (-65, -63)) else por(x, 1, z, "mossy_cobblestone")
        laje(x, 4, z)
for x in (124, 126):
    for y in (2, 3): por(x, y, -65 if x == 124 else -63, "dark_oak_fence", waterlogged="false")
LAMPIOES = [(108, -68), (122, -60), (138, -68), (112, -60), (142, -60)]
for x, z in LAMPIOES:
    por(x, 1, z, "dark_oak_fence", waterlogged="false"); por(x, 2, z, "dark_oak_fence", waterlogged="false"); lampiao(x, 3, z)

# igreja: nave no sentido do x, torre na frente
PEDRA = ["stone_bricks"] * 4 + ["mossy_stone_bricks"] * 2 + ["cracked_stone_bricks"] * 2
x0, x1, z0, z1 = 146, 164, -69, -59
ar(x0 - 1, 1, z0 - 1, x1 + 1, 13, z1 + 1)
for x in range(x0, x1 + 1):
    for z in range(z0, z1 + 1):
        por(x, 0, z, "polished_andesite" if z == -64 else r.choice(["dark_oak_planks"] * 6 + ["coarse_dirt"]))
        for y in range(1, 7):
            if x in (x0, x1) or z in (z0, z1): por(x, y, z, r.choice(PEDRA))
for x in range(150, 163, 3):                                                      # janelas altas e contrafortes
    for z, f in ((z0, -1), (z1, 1)):
        for y in (3, 4, 5): por(x, y, z, *(("red_stained_glass_pane",) if r.random() < .6 else ("air",)))
        if x < 162:
            for y in (1, 2, 3): por(x + 1, y, z + f, r.choice(PEDRA))
            escada(x + 1, 4, z + f, "south" if f < 0 else "north", "stone_brick_stairs")
for x in range(x0, x1 + 2):
    for k in range(6):
        for z, f in ((z0 - 1 + k, "south"), (z1 + 1 - k, "north")):
            if r.random() > .06: escada(x, 6 + k, z, f)
    laje(x, 12, -64)
for x in (x0, x1):
    for k in range(1, 6):
        for z in range(z0 + k, z1 - k + 1): por(x, 6 + k, z, r.choice(PEDRA))
for y in (4, 5, 6): por(x1, y, -64, "red_stained_glass_pane")
for x in range(145, 150):                                                         # torre
    for z in range(-66, -61):
        borda = x in (145, 149) or z in (-66, -62)
        por(x, 0, z, "polished_andesite")
        for y in range(1, 19):
            canto = x in (145, 149) and z in (-66, -62)
            vao = 14 <= y <= 16 and borda and not canto
            por(x, y, z, r.choice(PEDRA) if borda and not vao else "dark_oak_planks" if y == 12 else "air")
        for k in range(3):
            if max(abs(x - 147), abs(z + 64)) == 2 - k: por(x, 19 + 2 * k, z, "dark_oak_planks"); por(x, 20 + 2 * k, z, "dark_oak_planks")
por(147, 25, -64, "dark_oak_fence", waterlogged="false"); por(147, 26, -64, "iron_bars", waterlogged="false")
for x in range(145, 150):                                                         # a torre aberta e o sino grande (Sino.java), pendurado na viga
    for z in range(-66, -61):
        if not (x in (145, 149) and z in (-66, -62)):
            for y in range(13, 18): por(x, y, z, "air")
            if x not in (145, 149) and z not in (-66, -62): por(x, 18, z, "dark_oak_planks")
por(147, 16, -64, "lastsignal:sino")
for y in (1, 2, 3):
    por(149, y, -64, "air")
    for z in (-65, -63): por(149, y, z, "air")
porta(145, -64, "east")
for x in range(152, 159, 2):                                                      # bancos virados para o altar; um caiu
    for z in (-67, -66, -65, -63, -62, -61):
        if (x, z) not in ((156, -62), (156, -61)): escada(x, 1, z, "west", "spruce_stairs")
laje(157, 1, -61, "spruce_slab")
for z in range(-68, -59):
    for x in (161, 162, 163): por(x, 0, z, "polished_andesite"); laje(x, 1, z, "stone_brick_slab") if x > 161 else None
por(161, 1, -64, "lectern", facing="west", has_book="true", powered="false")
for i, z in enumerate((-67, -66, -65, -64, -63, -62, -61)):                       # sete velas
    por(163, 1, z, "stone_bricks"); por(163, 2, z, "candle", candles="1", lit="false", waterlogged="false")
for p in ((151, 5, -68), (163, 5, -60), (150, 6, -60), (163, 6, -68), (148, 11, -63)): por(*p, "cobweb")

# cemiterio ao norte da igreja
for x in range(146, 161):
    for z in range(-86, -72):
        for y in (1, 2, 3): por(x, y, z, "air")
        borda = x in (146, 160) or z in (-86, -73)
        if borda and not (z == -73 and x in (147, 148)):
            por(x, 1, z, "mossy_cobblestone" if r.random() < .7 else "cobblestone"); por(x, 2, z, "iron_bars", waterlogged="false") if r.random() < .85 else None
        elif r.random() < .3: por(x, 1, z, "short_grass")
for z in (-84, -79):
    for x in (149, 152, 155, 158):
        dono = (x, z) == (158, -84)
        por(x, 1, z, "polished_blackstone" if dono else r.choice(["mossy_cobblestone", "stone_bricks", "cobblestone"]))
        if dono: por(x, 2, z, "polished_blackstone")
        elif r.random() < .7: laje(x, 2, z, "stone_brick_slab")
        for k in (1, 2): por(x, 0, z + k, "coarse_dirt"); por(x, 1, z + k, "air")
por(148, 1, -82, "dead_bush")

conectar(B)
cheio = {p: b for p, b in B.items() if b[0] not in ("air", "cobweb", "short_grass", "dead_bush") and "porta" not in b[0] and "candle" not in b[0]}
for x in range(X):
    for z in range(Z): cheio.setdefault((x, 0, z), bl("dirt"))
visto = andar(cheio, (X, Y, Z), (100 - X0, 1, -64 - Z0), -9)
alvo = {"altar": (160, 1, -64), "cova": (158, 1, -81), "porta do cemiterio": (147, 1, -73), **{f"casa {i}": (x, 1, z + (-2 if z > -64 and False else (2 if z > -64 else -2))) for i, (x, z) in enumerate(PORTAS)}}
for n, (x, y, z) in alvo.items(): assert (x - X0, y, z - Z0) in visto, n
print("portas", PORTAS)
salvar_nbt("../src/main/resources/data/lastsignal/structure/vila.nbt", B, (X, Y, Z))
