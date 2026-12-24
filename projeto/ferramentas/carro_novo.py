"""O carro de quem joga: jipao antigo de viagem, com cabine de verdade (cabe um personagem sentado), porta que abre e vidros.
Uso: python carro_novo.py [previa]      Abre o Blender sozinho, modela, pinta a imagem e grava malhas/carro.malha e malhas/carro_vidro.malha.
Aqui dentro: x = direita, y = frente, z = cima, em blocos. No jogo: (x, z, -y)."""
import gzip, math, os, pathlib, struct, subprocess, sys
import numpy as np
AQUI = pathlib.Path(__file__).resolve().parent
RES = AQUI.parent / "src/main/resources/assets/lastsignal"
TMP = pathlib.Path(os.environ.get("TEMP", "/tmp")) / "carro_novo"
BLENDER = r"C:/Program Files/Blender Foundation/Blender 5.3/blender.exe"
EIXOS, RAIO, LADO = (1.62, -1.45), .50, .90                                   # rodas: y dos eixos, raio, x do meio
DOBRA = (-.99, .86, 1.05)                                                     # onde a porta gira
OSSOS = [("corpo", -1, (0, 0, .6)), ("porta", 0, DOBRA)] + [(f"roda{i}", 0, (x * LADO, y, RAIO)) for i, (x, y) in enumerate((x, y) for x in (-1, 1) for y in EIXOS)]


def gravar():
    TMP.mkdir(exist_ok=True)
    r = subprocess.run([BLENDER, "-b", "--factory-startup", "-P", str(pathlib.Path(__file__).resolve()), "--", "modelar"] + sys.argv[1:], capture_output=True, text=True, encoding="utf-8", errors="replace")
    print("\n".join(l for l in (r.stdout + r.stderr).splitlines() if l.startswith("==") or "Error" in l or "line " in l))
    from PIL import Image
    for nome in ("carro", "carro_vidro"):
        a = np.load(TMP / f"{nome}.npz"); P, N, UV, osso, luz = a["P"], a["N"], a["UV"], a["osso"], a["luz"]          # tudo por canto: 3 por face
        P, N = P[:, [0, 2, 1]] * (1, 1, -1), N[:, [0, 2, 1]] * (1, 1, -1)
        V = np.concatenate([P, N, UV * (1, -1) + (0, 1), np.zeros((len(P), 1)), osso[:, None], osso[:, None]], 1).astype(np.float32)
        _, um, volta = np.unique(np.round(V * 8192), axis=0, return_index=True, return_inverse=True); t = volta.reshape(-1, 3); V = V[um]
        t = t[np.argsort(luz, kind="stable")]; Q = np.concatenate([t, t[:, 2:]], 1); corpo = len(Q) - int(luz.sum())
        s = lambda x: struct.pack(">H", len(x)) + x.encode(); g = lambda p: (p[0], p[2], -p[1])
        d = struct.pack(">i", len(OSSOS)) + b"".join(s(o[0]) + struct.pack(">i6f", o[1], *g(o[2]), *g(o[2])) for o in OSSOS) + struct.pack(">iii", len(V), len(Q), corpo) + V.astype(">f4").tobytes() + Q.astype(">i4").tobytes()
        (RES / f"malhas/{nome}.malha").write_bytes(gzip.compress(d, 9)); print(nome, len(V), "pontos", len(Q), "faces", len(gzip.compress(d)) // 1024, "KB")
    Image.open(TMP / "carro.png").convert("RGB").quantize(256, dither=Image.Dither.FLOYDSTEINBERG).save(RES / "textures/entity/carro.png", optimize=True)
    v = Image.new("RGBA", (64, 64)); q = np.zeros((64, 64, 4), np.uint8); q[..., :3] = (126, 146, 150)
    y, x = np.mgrid[0:64, 0:64]; q[..., 3] = 62 + 26 * (np.abs(x - y * .7 - 10) < 6) + 18 * (np.abs(x - y * .7 - 24) < 2.5) + np.clip(np.hypot((x - 32) / 32, (y - 32) / 32) - .75, 0, 1) * 150      # reflexo e poeira nos cantos
    Image.fromarray(q).save(RES / "textures/entity/carro_vidro.png")


if "modelar" not in sys.argv:
    gravar(); sys.exit()

import bpy, bmesh
from mathutils import Vector, Matrix
bpy.ops.wm.read_factory_settings(use_empty=True)
C, D = bpy.context, bpy.data
S = C.scene


# ------------------------------------------------------------ tintas: tudo vira luz propria, para gravar numa imagem so
def material(nome, cor, tipo="fosco", ferrugem=0., barro=1., faixa=False):
    m = D.materials.new(nome); m.use_nodes = True; n, l = m.node_tree.nodes, m.node_tree.links; n.clear()
    def no(t, **k):
        o = n.new("ShaderNode" + t)
        for a, b in k.items(): setattr(o, a, b)
        return o
    def conta(op, a, b=0., c=0.):
        o = no("Math", operation=op)
        for i, v in enumerate((a, b, c)):
            if isinstance(v, (int, float)): o.inputs[i].default_value = v
            else: l.new(v, o.inputs[i])
        return o.outputs[0]
    def entre(v, a, b): return conta("SMOOTHSTEP", 0) if False else rampa(v, a, b)
    def rampa(v, a, b):
        o = no("MapRange", interpolation_type="SMOOTHSTEP"); l.new(v, o.inputs[0]); o.inputs[1].default_value, o.inputs[2].default_value = a, b; return o.outputs[0]
    def mistura(a, b, f):
        o = no("Mix", data_type="RGBA"); q = [i for i in o.inputs if i.type == "RGBA"]
        for s, v in zip(q, (a, b)):
            if isinstance(v, tuple): s.default_value = (*v, 1)
            else: l.new(v, s)
        if isinstance(f, (int, float)): o.inputs[0].default_value = f
        else: l.new(f, o.inputs[0])
        return [s for s in o.outputs if s.type == "RGBA"][0]
    geo = no("NewGeometry"); p = no("SeparateXYZ"); l.new(geo.outputs["Position"], p.inputs[0]); nn = no("SeparateXYZ"); l.new(geo.outputs["Normal"], nn.inputs[0])
    def ruido(e, s=0, d=6):
        mp = no("Mapping"); mp.inputs["Location"].default_value = (s, s * 2, 3); l.new(geo.outputs["Position"], mp.inputs[0])
        o = no("TexNoise"); l.new(mp.outputs[0], o.inputs["Vector"]); o.inputs["Scale"].default_value = e; o.inputs["Detail"].default_value = d; o.inputs["Roughness"].default_value = .62; return o.outputs[0]
    x, y, z = conta("ABSOLUTE", p.outputs[0]), p.outputs[1], p.outputs[2]
    r1, r2 = ruido(1.7, 1), ruido(9, 5)
    c = cor
    if faixa:                                                                    # teto e faixa do lado, cor de creme
        creme = (.62, .52, .36)
        f1 = rampa(z, 2.135, 2.14); f2 = conta("MULTIPLY", conta("MULTIPLY", rampa(z, 1.045, 1.05), conta("SUBTRACT", 1, rampa(z, 1.165, 1.17))), rampa(x, .86, .87))
        fino = conta("MULTIPLY", conta("MULTIPLY", rampa(z, 1.00, 1.003), conta("SUBTRACT", 1, rampa(z, 1.018, 1.021))), rampa(x, .86, .87))
        c = mistura(cor, creme, conta("MAXIMUM", conta("MAXIMUM", f1, f2), fino))
    if tipo == "cromo":
        ra = no("ValToRGB"); e = ra.color_ramp.elements; e[0].position, e[1].position = 0, 1
        e[0].color, e[1].color = (.05, .05, .05, 1), (.50, .56, .60, 1)
        for q, v in ((.36, (.12, .115, .11)), (.45, (.20, .195, .19)), (.52, (.52, .53, .53)), (.70, (.85, .87, .88))): k = e.new(q); k.color = (*v, 1)
        l.new(conta("ADD", conta("MULTIPLY", conta("ADD", nn.outputs[2], conta("MULTIPLY", conta("SUBTRACT", r2, .5), .25)), .5), .5), ra.inputs[0]); c = ra.outputs[0]
    c = mistura(c, (0, 0, 0), conta("MULTIPLY", conta("SUBTRACT", .62, r1), .55))
    if tipo == "lata":                                                            # um pouco do ceu na lataria, e a pintura queimada de sol em cima
        c = mistura(c, (.62, .66, .68), conta("MULTIPLY", conta("POWER", conta("MAXIMUM", nn.outputs[2], 0), 2), conta("MULTIPLY", r1, .16)))
        c = mistura(c, (.36, .30, .25), conta("MULTIPLY", rampa(ruido(38, 9, 3), .69, .72), .55))           # lascas
    if ferrugem:
        q = conta("ADD", ruido(3.4, 13, 10), conta("MULTIPLY", rampa(z, 1.0, .45), .10)); f = rampa(q, .66 - ferrugem, .70 - ferrugem)
        c = mistura(c, mistura((.085, .030, .012), (.20, .080, .028), r2), conta("MULTIPLY", f, .9))
    if barro:
        f = conta("MULTIPLY", rampa(z, .98, .42), conta("ADD", .25, conta("MULTIPLY", r2, 1.1))); c = mistura(c, (.115, .078, .048), conta("MULTIPLY", conta("MINIMUM", f, 1), .85 * barro))
        c = mistura(c, (.20, .16, .115), conta("MULTIPLY", rampa(r1, .5, .8), .22 * barro))                    # poeira
    ao = no("AmbientOcclusion"); ao.samples = 12; ao.inputs["Distance"].default_value = .34
    sombra = conta("ADD", .10, conta("MULTIPLY", conta("POWER", ao.outputs["AO"], 1.5), conta("ADD", .84, conta("MULTIPLY", nn.outputs[2], .16))))
    c = mistura((0, 0, 0), c, sombra)
    e = no("Emission"); l.new(c, e.inputs[0]); o = no("OutputMaterial"); l.new(e.outputs[0], o.inputs[0])
    if tipo == "luz": l.new(mistura(cor, tuple(v * .80 for v in cor), rampa(ruido(14, 3, 1), .35, .7)), e.inputs[0])
    m.diffuse_color = (*cor, 1); return m


M = {"lata": material("lata", (.30, .022, .016), "lata", .025, faixa=True), "cromo": material("cromo", (.6, .6, .6), "cromo", .02, .7), "preto": material("preto", (.022, .022, .024)), "borracha": material("borracha", (.016, .016, .016), barro=1.3),
     "couro": material("couro", (.21, .098, .045), barro=0), "dentro": material("dentro", (.050, .040, .033), barro=0), "painel": material("painel", (.030, .026, .024), barro=0), "aro": material("aro", (.56, .47, .32), "lata", .03), "ferro": material("ferro", (.045, .045, .048), "fosco", .06),
     "mala": material("mala", (.20, .095, .035), barro=.4), "manta": material("manta", (.075, .095, .055), barro=.5), "palha": material("palha", (.50, .40, .23), barro=.3), "placa": material("placa", (.62, .60, .52), barro=.4), "letra": material("letra", (.02, .03, .08), barro=0),
     "ambar": material("ambar", (.80, .27, .02), barro=.3), "farol": material("farol", (1, .90, .66), "luz"), "lanterna": material("lanterna", (.72, .012, .008), "luz"), "marcador": material("marcador", (.75, .72, .60), barro=0), "amarelo": material("amarelo", (.80, .52, .04), barro=.4)}
TODOS = []


def peca(nome, v, f, mat, osso=0, chanfro=0, seg=2, liso=35, guarda=True):
    m = D.meshes.new(nome); m.from_pydata([tuple(map(float, q)) for q in v], [], f); m.materials.append(M[mat]); o = D.objects.new(nome, m); C.collection.objects.link(o)
    b = bmesh.new(); b.from_mesh(m); bmesh.ops.recalc_face_normals(b, faces=b.faces); b.to_mesh(m); b.free()
    o["osso"], o["liso"] = osso, liso
    if chanfro:
        d = o.modifiers.new("c", "BEVEL"); d.width, d.segments, d.limit_method, d.angle_limit = chanfro, seg, "ANGLE", math.radians(28); aplica(o)
    if guarda: TODOS.append(o)
    return o


def aplica(o):
    C.view_layer.objects.active = o
    for d in list(o.modifiers): bpy.ops.object.modifier_apply(modifier=d.name)


def corta(o, com, op="DIFFERENCE", some=True):
    d = o.modifiers.new("b", "BOOLEAN"); d.operation, d.object, d.solver, d.material_mode = op, com, "EXACT", "TRANSFER"; aplica(o)
    if some: D.objects.remove(com)
    return o


def redondo(pts, r, n=4):
    """arredonda as quinas de um desenho plano"""
    s = []; pts = [Vector(p) for p in pts]
    for i, p in enumerate(pts):
        a, b = pts[i - 1] - p, pts[(i + 1) % len(pts)] - p; q = min(r, a.length * .45, b.length * .45); a, b = p + a.normalized() * q, p + b.normalized() * q
        s += [tuple(a * (1 - t) ** 2 + p * 2 * t * (1 - t) + b * t * t) for t in (k / n for k in range(n + 1))]
    return s


def prisma(nome, pts, eixo, a, b, mat, r=0., **k):
    """desenho plano esticado: eixo x = pontos (y, z); y = (x, z); z = (x, y)"""
    if r: pts = redondo(pts, r)
    n = len(pts); por = {"x": lambda p, t: (t, p[0], p[1]), "y": lambda p, t: (p[0], t, p[1]), "z": lambda p, t: (p[0], p[1], t)}[eixo]
    return peca(nome, [por(p, a) for p in pts] + [por(p, b) for p in pts], [tuple(range(n)), tuple(range(n, 2 * n))] + [(i, (i + 1) % n, n + (i + 1) % n, n + i) for i in range(n)], mat, **k)


def caixa(c, t, mat, ch=.015, gira=None, **k):
    v = [Vector((x * t[0] / 2, y * t[1] / 2, z * t[2] / 2)) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]
    if gira: v = [Matrix.Rotation(math.radians(gira[1]), 3, gira[0]) @ q for q in v]
    return peca("caixa", [q + Vector(c) for q in v], [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)], mat, chanfro=ch, seg=1 if ch < .02 else 2, **k)


def torno(c, eixo, perfil, mat, n=20, tampa=True, meia=False, **k):
    """gira o perfil (ao longo do eixo, raio) em volta do eixo"""
    e = Vector(eixo).normalized(); u = e.orthogonal().normalized(); w = e.cross(u); v = []; f = []
    for a, r in perfil: v += [Vector(c) + e * a + (u * math.cos(t) + w * math.sin(t)) * r for t in (2 * math.pi * i / n for i in range(n))]
    for j in range(len(perfil) - 1): f += [(j * n + i, j * n + (i + 1) % n, j * n + n + (i + 1) % n, j * n + n + i) for i in range(n)]
    for j in (0, len(perfil) - 1):
        if tampa and perfil[j][1] > 1e-4: f.append(tuple(j * n + i for i in range(n)))
    if meia: f = [q for q in f if max(v[i][2] for i in q) > .60]
    return peca("torno", v, f, mat, **k)


def tubo(pts, r, mat, n=8, fecha=False, **k):
    pts = [Vector(p) for p in pts]; v, f, m = [], [], len(pts); lado = None
    for i, p in enumerate(pts):
        a = pts[i - 1] if i or fecha else p; b = pts[(i + 1) % m] if i < m - 1 or fecha else p; t = (b - a).normalized()
        lado = t.orthogonal().normalized() if lado is None else (lado - t * lado.dot(t)).normalized(); w = t.cross(lado)
        v += [p + (lado * math.cos(q) + w * math.sin(q)) * r for q in (2 * math.pi * j / n for j in range(n))]
    for i in range(m if fecha else m - 1): f += [(i * n + j, i * n + (j + 1) % n, (i + 1) % m * n + (j + 1) % n, (i + 1) % m * n + j) for j in range(n)]
    if not fecha: f += [tuple(range(n)), tuple((m - 1) * n + j for j in range(n))]
    return peca("tubo", v, f, mat, liso=60, **k)


def curva(pts, r=.08, n=4):
    """linha com as quinas redondas"""
    pts = [Vector(p) for p in pts]; s = [pts[0]]
    for a, p, b in zip(pts, pts[1:], pts[2:]):
        q = min(r, (a - p).length * .45, (b - p).length * .45); u, w = p + (a - p).normalized() * q, p + (b - p).normalized() * q
        s += [u * (1 - t) ** 2 + p * 2 * t * (1 - t) + w * t * t for t in (k / n for k in range(n + 1))]
    return s + [pts[-1]]


espelho = lambda p: [(-a, b) for a, b in reversed(p)]
def bruto(nome, perfil, corte, planta, mat):
    """o encontro de tres desenhos: de lado (y, z), de frente (x, z) e de cima (x, y)"""
    o = prisma(nome, perfil, "x", -1.3, 1.3, mat, .05, guarda=False)
    corta(o, prisma("q", corte + espelho(corte), "y", -3, 3, mat, guarda=False), "INTERSECT")
    if planta: corta(o, prisma("q", planta + espelho(planta), "z", 0, 3, mat, .10, guarda=False), "INTERSECT")
    return o


# ------------------------------------------------------------ lataria
corpo = bruto("corpo", [(2.46, .62), (2.55, .74), (2.56, 1.20), (2.46, 1.325), (1.02, 1.425), (-2.50, 1.425), (-2.57, 1.30), (-2.58, .72), (-2.48, .60)], [(.88, .50), (.97, .68), (.995, .98), (.995, 1.18), (.955, 1.36), (.90, 1.50)], [(1.2, -2.35), (1.2, 1.2), (.985, 2.05), (.93, 2.60), (.80, 2.70), (.80, 3)][:0] or [(1.0, -2.70), (1.0, 1.30), (.965, 2.62)], "lata")
alto = bruto("alto", [(1.03, 1.36), (.64, 2.15), (.50, 2.245), (-2.28, 2.285), (-2.42, 2.22), (-2.555, 1.36)], [(.945, 1.34), (.815, 2.11), (.74, 2.245), (.40, 2.29), (0, 2.30)], None, "lata")
corta(corpo, alto, "UNION")
d = corpo.modifiers.new("c", "BEVEL"); d.width, d.segments, d.limit_method, d.angle_limit = .022, 2, "ANGLE", math.radians(24); aplica(corpo)
oco = prisma("oco", [(.93, .67), (.93, 1.36), (.54, 2.13), (.45, 2.175), (-2.25, 2.21), (-2.35, 2.15), (-2.49, 1.36), (-2.49, .67)], "x", -1.3, 1.3, "dentro", guarda=False)
q = [(.885, .60), (.885, 1.36), (.755, 2.09), (.68, 2.18), (.38, 2.215)]; corta(oco, prisma("q", q + espelho(q), "y", -3, 3, "dentro", guarda=False), "INTERSECT"); corta(corpo, oco)
for y in EIXOS:
    for x in (-1, 1): corta(corpo, torno((x * .52, y, RAIO), (x, 0, 0), [(0, .60), (.9, .60)], "preto", 28, guarda=False))
corta(corpo, prisma("grade", [(-.80, .84), (.80, .84), (.80, 1.20), (-.80, 1.20)], "y", 2.50, 2.9, "preto", .05, guarda=False))
JANELA = [(.805, 1.475), (.505, 2.075), (-.27, 2.09), (-.27, 1.475)]; ATRAS = [(-.43, 1.475), (-.43, 2.092), (-2.24, 2.115), (-2.36, 1.475)]
FRENTE = [(-.80, 1.475), (.80, 1.475), (.70, 2.09), (-.70, 2.09)]; FUNDO = [(-.76, 1.50), (.76, 1.50), (.67, 2.09), (-.67, 2.09)]
for p in (JANELA, ATRAS): corta(corpo, prisma("j", p, "x", -1.4, 1.4, "borracha", .05, guarda=False))
corta(corpo, prisma("j", FRENTE, "y", .30, 1.6, "borracha", .06, guarda=False)); corta(corpo, prisma("j", FUNDO, "y", -3, -2.2, "borracha", .06, guarda=False))
for x in (-1, 1):                                                               # os vaos do capo
    corta(corpo, prisma("v", [(x * .765 - .006, 1.09), (x * .765 + .006, 1.09), (x * .735 + .006, 2.50), (x * .735 - .006, 2.50)], "z", 1.28, 1.6, "preto", guarda=False))
corta(corpo, caixa((0, 1.09, 1.42), (1.53, .012, .10), "preto", 0, guarda=False))
VAO = [(.87, .70), (.87, 1.42), (.548, 2.128), (-.345, 2.142), (-.345, .70)]; MENOR = [(.862, .708), (.862, 1.418), (.543, 2.12), (-.337, 2.134), (-.337, .708)]
for x in (-1, 1):
    a, b = sorted((x * .70, x * 1.4))
    folha = corpo.copy(); folha.data = corpo.data.copy(); C.collection.objects.link(folha); folha["osso"] = 1 if x < 0 else 0; folha["liso"] = 35
    corta(folha, prisma("p", MENOR, "x", a, b, "dentro", .03, guarda=False), "INTERSECT"); TODOS.append(folha)
    corta(corpo, prisma("p", VAO, "x", a, b, "preto", .03, guarda=False))
TODOS.append(corpo)
prisma("ressalto", [(-.30, 1.18), (.30, 1.18), (.24, 2.36), (-.24, 2.36)], "z", 1.30, 1.42, "lata", .06, chanfro=.02).data.transform(Matrix.Translation((0, 0, 1.40)) @ Matrix.Rotation(-.069, 4, "X") @ Matrix.Translation((0, 0, -1.40)) @ Matrix.Translation((0, 0, .09)))
# caixas de roda por dentro, e as abas pretas
for x in (-1, 1):
    for y in EIXOS:
        torno((x * .50, y, RAIO), (x, 0, 0), [(0, .01), (0, .625), (.40, .625)], "dentro", 24, tampa=False, meia=True, liso=50)
        n, v, f = 18, [], []
        for i in range(n + 1):
            a = math.radians(-14 + 208 * i / n)
            for rr, xx in ((.585, .90), (.585, 1.075), (.635, 1.085), (.675, 1.055), (.695, .96), (.695, .90)): v.append((x * xx, y + rr * math.cos(a), RAIO + rr * math.sin(a)))
        for i in range(n): f += [(i * 6 + j, i * 6 + (j + 1) % 6, i * 6 + 6 + (j + 1) % 6, i * 6 + 6 + j) for j in range(6)]
        peca("aba", v, f + [tuple(range(6)), tuple(n * 6 + j for j in range(6))], "preto", liso=40)
    tubo(curva([(x * .92, .92, .62), (x * 1.06, .80, .56), (x * 1.06, -.72, .56), (x * .92, -.84, .62)], .1), .035, "ferro")
    for y in (.5, -.45): tubo([(x * .84, y, .62), (x * 1.06, y, .56)], .022, "ferro", 6)
caixa((0, 0, .60), (1.72, 4.7, .10), "preto", 0)                                 # assoalho por baixo
# ------------------------------------------------------------ frente
caixa((0, 2.545, 1.205), (1.64, .05, .028), "cromo"); caixa((0, 2.545, .838), (1.64, .05, .028), "cromo")
for x in (-1, 1): caixa((x * .81, 2.545, 1.02), (.028, .05, .36), "cromo")
for i in range(9): caixa(((i - 4) * .082, 2.535, 1.02), (.026, .045, .33), "cromo", .008)
caixa((0, 2.55, 1.02), (.76, .03, .030), "cromo", .008)
for x in (-1, 1):
    torno((x * .595, 2.50, 1.02), (0, 1, 0), [(0, .16), (.05, .166), (.075, .155), (.075, .137), (.03, .128)], "cromo", 24, liso=50)
    torno((x * .595, 2.52, 1.02), (0, 1, 0), [(0, .130), (.022, .125), (.042, .085), (.052, .001)], "farol", 24, liso=80)["luz"] = 1
    caixa((x * .80, 2.60, .94 - .22), (.17, .03, .055), "ambar", .01)
    caixa((x * .972, 2.22, 1.10), (.03, .10, .05), "ambar", .01)
def parachoque(y, s):
    c = [(-1.02, y - s * .30), (-1.02, y - s * .04), (-.90, y + s * .05), (0, y + s * .08), (.90, y + s * .05), (1.02, y - s * .04), (1.02, y - s * .30)]
    m = len(c); v = []; f = []
    for a, b in c:
        for dd, z in ((0, .61), (.035, .635), (.035, .775), (0, .80), (-.05, .80), (-.05, .61)):
            fora = Vector((a * .25 if abs(a) > 1 else a * .1, s)).normalized() if abs(a) < 1 else Vector((math.copysign(1, a), 0)); v.append((a + fora.x * dd, b + fora.y * dd, z))
    for i in range(m - 1): f += [(i * 6 + j, i * 6 + (j + 1) % 6, i * 6 + 6 + (j + 1) % 6, i * 6 + 6 + j) for j in range(6)]
    peca("parachoque", v, f + [tuple(range(6)), tuple((m - 1) * 6 + j for j in range(6))], "cromo", liso=30)
parachoque(2.62, 1); parachoque(-2.64, -1)
for x in (-1, 1):                                                               # quebra-mato, com dois farois de milha
    tubo(curva([(x * .46, 2.62, .60), (x * .46, 2.80, .66), (x * .46, 2.80, 1.16), (x * .40, 2.76, 1.24), (0, 2.76, 1.24)], .1), .030, "ferro")
    torno((x * .25, 2.80, .985), (0, 1, 0), [(-.05, .05), (-.02, .085), (.04, .092), (.055, .085)], "ferro", 16, liso=50); torno((x * .25, 2.85, .985), (0, 1, 0), [(0, .083), (.012, .06), (.016, .001)], "amarelo", 16, liso=80)
tubo([(-.46, 2.80, .90), (.46, 2.80, .90)], .025, "ferro")
def placa(y, s, z, x=0):
    caixa((x, y, z), (.46, .018, .155), "placa", .008)
    t = D.curves.new("t", "FONT"); t.body, t.size, t.align_x, t.align_y, t.extrude, t.resolution_u = "LSG-1991", .115, "CENTER", "CENTER", .003, 1; o = D.objects.new("t", t); C.collection.objects.link(o)
    o.matrix_world = Matrix.Translation((x, y + s * .010, z)) @ Matrix.Rotation(math.pi if s > 0 else 0, 4, "Z") @ Matrix.Rotation(math.pi / 2, 4, "X"); C.view_layer.update()
    m = D.meshes.new_from_object(o); m.transform(o.matrix_world); D.objects.remove(o); m.materials.clear(); m.materials.append(M["letra"]); q = D.objects.new("letras", m); C.collection.objects.link(q); q["osso"], q["liso"] = 0, 20; TODOS.append(q)
placa(2.745, 1, .705); placa(-2.765, -1, .705, -.45)
# ------------------------------------------------------------ lados e traseira
for x, o in ((-1, 1), (1, 0)):
    caixa((x * 1.012, -.20, 1.245), (.03, .17, .035), "cromo", .010, osso=o); caixa((x * 1.0, -.20, 1.245), (.012, .21, .07), "preto", .004, osso=o)
    tubo([(x * .93, .74, 1.46), (x * 1.10, .78, 1.52)], .014, "cromo", 6, osso=o); caixa((x * 1.17, .79, 1.57), (.21, .055, .16), "cromo", .022, osso=o); caixa((x * 1.17, .760, 1.57), (.175, .006, .125), "marcador", 0, osso=o)
    for z in (.95, 1.28): torno((x * 1.004, .885, z - .04), (0, 0, 1), [(0, .016), (.08, .016)], "preto", 8)
    for z, t in ((1.02, .15), (1.17, .12)): caixa((x * .84, -2.578, z), (.15, .035, t), "lanterna" if z < 1.1 else "ambar", .012)["luz"] = int(z < 1.1)
    caixa((x * .84, -2.565, 1.08), (.18, .03, .32), "cromo", .010)
    prisma("lameiro", [(-2.09, .12), (-2.07, .12), (-2.07, .66), (-2.09, .66)], "x", *sorted((x * .76, x * 1.05)), "borracha")
torno((.985, -1.95, 1.22), (1, 0, 0), [(0, .075), (.012, .07), (.016, .001)], "cromo", 16)
caixa((0, -2.585, 1.12), (.012, .02, .70), "preto", 0); caixa((.10, -2.60, 1.35), (.17, .03, .03), "cromo", .008)
tubo([(.62, -2.2, .50), (.62, -2.74, .47)], .032, "ferro")
for x in (-.36, .34): tubo([(x, .985, 1.45), (x + .16, .90, 1.60), (x + .30, .70, 2.0)], .009, "preto", 5)
tubo([(.86, 1.22, 1.38), (.88, 1.14, 2.35)], .006, "cromo", 5)
# ------------------------------------------------------------ rodas
def pneu(c, e, osso, estepe=False):
    e = Vector(e); torno(c, e, [(-.13, .29), (-.155, .33), (-.165, .42), (-.135, .478), (-.10, .487), (.10, .487), (.135, .478), (.165, .42), (.155, .33), (.13, .29)], "borracha", 28, tampa=False, liso=40, osso=osso)
    u = e.orthogonal().normalized(); w = e.cross(u)
    for i in range(22):                                                         # os gomos
        for s in (-1, 1):
            a = 2 * math.pi * (i + .5 * (s > 0)) / 22; d = u * math.cos(a) + w * math.sin(a); t = e.cross(d); m = Matrix((e, t, d)).transposed()
            v = [m @ Vector((s * .082 + px * .068, py * (.040 if pz else .046), .478 + pz * .024)) + Vector(c) for px in (-1, 1) for py in (-1, 1) for pz in (0, 1)]
            peca("gomo", v, [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (1, 5, 7, 3)], "borracha", osso=osso)
    torno(c, e, [(-.13, .05), (-.13, .30), (.125, .305), (.135, .295), (.115, .275), (.075, .262), (.055, .20), (.075, .13), (.08, .001)], "aro", 24, liso=30, osso=osso)
    for i in range(8): a = 2 * math.pi * i / 8; torno(Vector(c) + e * .058 + (u * math.cos(a) + w * math.sin(a)) * .225, e, [(0, .024), (.004, .001)], "preto", 8, osso=osso)
    torno(c, e, [(.05, .085), (.115, .080), (.135, .055), (.138, .001)], "cromo", 16, liso=50, osso=osso)
    for i in range(6): a = 2 * math.pi * i / 6 + .3; torno(Vector(c) + e * .064 + (u * math.cos(a) + w * math.sin(a)) * .125, e, [(0, .014), (.022, .012), (.024, .001)], "cromo", 6, osso=osso)
for i, (x, y) in enumerate((x, y) for x in (-1, 1) for y in EIXOS): pneu((x * LADO, y, RAIO), (x, 0, 0), 2 + i)
pneu((.22, -2.79, 1.14), (0, -1, 0), 0); caixa((.22, -2.62, 1.14), (.20, .12, .20), "ferro")
# ------------------------------------------------------------ bagageiro: mala, manta enrolada e quatro farois
Z = 2.42
tubo(curva([(-.72, .30, Z), (.72, .30, Z), (.72, -2.15, Z), (-.72, -2.15, Z), (-.72, .30, Z)], .1), .020, "ferro"); tubo(curva([(-.72, .30, Z + .11), (.72, .30, Z + .11), (.72, -2.15, Z + .11), (-.72, -2.15, Z + .11), (-.72, .30, Z + .11)], .1), .016, "ferro", 6)
for i in range(7): tubo([(-.72, .1 - i * .36, Z), (.72, .1 - i * .36, Z)], .013, "ferro", 6)
for x in (-1, 1):
    for y in (.15, -.62, -1.40, -2.10): tubo([(x * .72, y, 2.23), (x * .72, y, Z + .11)], .015, "ferro", 6)
for i in range(4):
    x = (i - 1.5) * .34; torno((x, .36, Z + .06), (0, 1, 0), [(-.06, .04), (-.03, .088), (.035, .098), (.05, .092)], "ferro", 16, liso=50); torno((x, .405, Z + .06), (0, 1, 0), [(0, .090), (.012, .06), (.016, .001)], "marcador" if i in (1, 2) else "amarelo", 16, liso=80)
caixa((-.22, -.72, Z + .16), (.84, .56, .26), "mala", .03); caixa((-.22, -.72, Z + .16), (.86, .575, .018), "ferro", 0)
for x in (-.48, .04): caixa((x, -.72, Z + .16), (.05, .58, .28), "couro", .008)
torno((-.62, -1.30, Z + .13), (1, 0, 0), [(0, .02), (0, .12), (.03, .135), (1.10, .135), (1.13, .12), (1.13, .02)], "manta", 16, liso=50)
for x in (-.38, .24): torno((x, -1.30, Z + .13), (1, 0, 0), [(0, .13), (0, .142), (.05, .142), (.05, .13)], "couro", 16)
caixa((.45, -.62, Z + .13), (.36, .62, .20), "palha", .02); caixa((.12, -1.78, Z + .14), (.30, .40, .22), "manta", .02); torno((.12, -1.78, Z + .25), (0, 0, 1), [(0, .04), (.05, .04)], "ferro", 10)
# ------------------------------------------------------------ dentro
for x in (-.41, .41):
    caixa((x, .02, .735), (.50, .52, .15), "couro", .04); caixa((x, -.27, 1.05), (.50, .13, .62), "couro", .05, ("X", 8)); caixa((x, -.33, 1.44), (.26, .09, .16), "couro", .03, ("X", 8))
    for i in range(4): caixa((x + (i - 1.5) * .115, .02, .812), (.012, .44, .012), "dentro", 0)
caixa((0, -1.10, .75), (.98, .50, .16), "couro", .04); caixa((0, -1.40, 1.06), (.98, .14, .60), "couro", .05, ("X", 8))
prisma("painel", [(.92, 1.02), (.92, 1.40), (.80, 1.42), (.70, 1.36), (.68, 1.20), (.78, 1.04)], "x", -.865, .865, "painel", .04, chanfro=.012)
for x, r in ((-.52, .062), (-.36, .062), (-.24, .034)): torno((x, .705, 1.285), (0, -1, 0), [(0, r), (.012, r), (.014, r * .85)], "cromo", 16); torno((x, .69, 1.285), (0, -1, 0), [(0, r * .85), (.003, .001)], "marcador", 16)
caixa((.10, .695, 1.27), (.26, .03, .085), "cromo", .008); caixa((.10, .678, 1.27), (.22, .01, .05), "preto", 0); caixa((.52, .695, 1.24), (.40, .02, .14), "dentro", .01)
eixo = Vector((0, -.86, .50)).normalized(); c = Vector((-.41, .46, 1.20)); u = Vector((1, 0, 0)); w = eixo.cross(u)
tubo([c + (u * math.cos(a) + w * math.sin(a)) * .185 for a in (2 * math.pi * i / 24 for i in range(24))], .015, "preto", 8, True)
for a in (90, 205, 335): tubo([c, c + (u * math.cos(math.radians(a)) + w * math.sin(math.radians(a))) * .185], .012, "cromo", 6)
torno(c - eixo * .02, eixo, [(0, .05), (.035, .045), (.045, .001)], "preto", 14); tubo([c, (-.41, .80, 1.02)], .022, "preto")
tubo([(0, .34, .66), (0, .30, 1.0)], .012, "cromo", 6); torno((0, .30, 1.0), (0, 0, 1), [(-.03, .01), (0, .034), (.03, .01)], "preto", 10, liso=80); caixa((0, .10, .70), (.18, .8, .10), "painel", .02)
caixa((0, .40, 2.06), (.24, .03, .08), "preto", .01)
caixa((.30, -2.0, .80), (.70, .60, .24), "manta", .03); caixa((-.45, -2.02, .78), (.44, .62, .22), "palha", .02)

# ------------------------------------------------------------ juntar, abrir a pele, pintar
def liga(o):
    m = o.data; m.shade_smooth(); m.set_sharp_from_angle(angle=math.radians(o["liso"]))
    for n, v in (("osso", o["osso"]), ("luz", o.get("luz", 0))): m.attributes.new(n, "INT", "FACE").data.foreach_set("value", np.full(len(m.polygons), v, np.int32))
for o in TODOS: liga(o)
bpy.ops.object.select_all(action="DESELECT")
for o in TODOS: o.select_set(True)
C.view_layer.objects.active = corpo; bpy.ops.object.join(); tudo = C.view_layer.objects.active; m = tudo.data
d = tudo.modifiers.new("t", "TRIANGULATE"); d.keep_custom_normals = True; aplica(tudo)
bpy.ops.object.mode_set(mode="EDIT"); bpy.ops.mesh.select_all(action="SELECT"); bpy.ops.uv.smart_project(angle_limit=1.15, island_margin=.0015, area_weight=.2); bpy.ops.object.mode_set(mode="OBJECT")
print("== faces", len(m.polygons), "tamanho", [round(v, 2) for v in tudo.dimensions])
S.render.engine = "CYCLES"; S.cycles.samples = 8 if "previa" in sys.argv else 20; S.cycles.use_denoising = False; S.render.threads_mode, S.render.threads = "FIXED", 7; S.view_settings.view_transform = "Standard"
im = D.images.new("pele", 2048, 2048)
for q in m.materials: k = q.node_tree.nodes.new("ShaderNodeTexImage"); k.image = im; q.node_tree.nodes.active = k
S.render.bake.margin = 6; bpy.ops.object.bake(type="EMIT"); im.filepath_raw = str(TMP / "carro.png"); im.file_format = "PNG"; im.save()


def solta(nome, m):
    n = len(m.loops); vi = np.empty(n, int); m.loops.foreach_get("vertex_index", vi); P = np.empty(len(m.vertices) * 3); m.vertices.foreach_get("co", P)
    N = np.array([q.vector[:] for q in m.corner_normals]); U = np.empty(n * 2); m.uv_layers.active.data.foreach_get("uv", U); a = {}
    for k in ("osso", "luz"): a[k] = np.empty(len(m.polygons), np.int32); m.attributes[k].data.foreach_get("value", a[k])
    np.savez(TMP / f"{nome}.npz", P=P.reshape(-1, 3)[vi], N=N, UV=U.reshape(-1, 2), osso=np.repeat(a["osso"], 3), luz=a["luz"])
solta("carro", m)
v, t, uv, os_ = [], [], [], []
lado = lambda x, z: x * (.945 - (z - 1.34) * .169 - .035)
def vidro(p, osso):
    b = len(v); v.extend(p); t.extend([(b, b + 1, b + 2), (b, b + 2, b + 3)]); os_.extend([osso] * 2); uv.extend([(0, 0), (1, 0), (1, 1), (0, 0), (1, 1), (0, 1)])
for x in (-1, 1):
    for p, osso in ((JANELA, int(x < 0)), (ATRAS, 0)): p = [(a + (.02 if a > -.3 and i < 2 and p is JANELA else 0), b) for i, (a, b) in enumerate(p)]; vidro([(lado(x, b), a, b) for a, b in p], osso)
vidro([(a, 1.03 - (b - 1.36) * .4937 - .035, b) for a, b in FRENTE], 0); vidro([(a, -2.555 + (b - 1.36) * .157 + .03, b) for a, b in FUNDO], 0)
g = D.meshes.new("vidro"); g.from_pydata(v, [], t); g.uv_layers.new().data.foreach_set("uv", np.array(uv).ravel())
for n, w_ in (("osso", os_), ("luz", [0] * len(t))): g.attributes.new(n, "INT", "FACE").data.foreach_set("value", np.array(w_, np.int32))
solta("carro_vidro", g)

# ------------------------------------------------------------ provas, com um personagem do tamanho certo
def boneco(x, y, z, sentado):
    e = .9375 / 16; r = []
    for c, t, cor in (((0, 0, 28), (8, 8, 8), (.45, .28, .18)), ((0, 0, 18), (8, 4, 12), (.05, .35, .40)), ((-6, 0, 18), (4, 4, 12), (.05, .35, .40)), ((6, 0, 18), (4, 4, 12), (.05, .35, .40))) + ((((-2, 6, 12), (4, 12, 4), (.08, .08, .25)), ((2, 6, 12), (4, 12, 4), (.08, .08, .25))) if sentado else (((-2, 0, 6), (4, 4, 12), (.08, .08, .25)), ((2, 0, 6), (4, 4, 12), (.08, .08, .25)))):
        mm = D.materials.new("b"); mm.use_nodes = True; mm.node_tree.nodes["Principled BSDF"].inputs[0].default_value = (*cor, 1); bpy.ops.mesh.primitive_cube_add(size=1, location=(x + c[0] * e, y + c[1] * e, z + c[2] * e)); o = C.object; o.scale = [q * e for q in t]; o.data.materials.append(mm)
if "previa" in sys.argv:
    q = D.materials.new("f"); q.use_nodes = True; nt = q.node_tree; k = nt.nodes.new("ShaderNodeTexImage"); k.image = im; nt.links.new(k.outputs[0], nt.nodes["Principled BSDF"].inputs[0]); m.materials.clear(); m.materials.append(q)
    boneco(-.41 / 1.0, .0, .22, True); boneco(-1.9, .3, 0, False)
    bpy.ops.mesh.primitive_plane_add(size=60); f = D.materials.new("c"); f.use_nodes = True; f.node_tree.nodes["Principled BSDF"].inputs[0].default_value = (.16, .14, .12, 1); C.object.data.materials.append(f)
    w = D.worlds.new("w"); S.world = w; w.use_nodes = True; w.node_tree.nodes["Background"].inputs[0].default_value = (.7, .75, .8, 1); w.node_tree.nodes["Background"].inputs[1].default_value = .9
    s = D.lights.new("s", "SUN"); s.energy = 2; o = D.objects.new("s", s); o.rotation_euler = (.7, .2, .6); C.collection.objects.link(o)
    cam = D.cameras.new("c"); cam.lens = 38; co = D.objects.new("c", cam); C.collection.objects.link(co); S.camera = co; S.render.resolution_x, S.render.resolution_y = 860, 500; S.cycles.samples = 14; S.cycles.use_denoising = True
    for i, p in enumerate(((-4.6, 5.0, 1.9), (-6.2, .2, 1.6), (-4.4, -5.2, 2.6), (1.6, 6.2, 1.4))):
        co.location = p; co.rotation_euler = (Vector((-.2, 0, 1.15)) - Vector(p)).to_track_quat("-Z", "Y").to_euler(); S.render.filepath = str(TMP / f"p{i}.png"); bpy.ops.render.render(write_still=True)
print("== pronto")
