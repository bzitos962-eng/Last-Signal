"""As fotos do jogo, tiradas de uma cena 3D (Cycles).
blender -b --factory-startup --python fotos_blender.py -- pasta_saida foto largura amostras     foto = antiga | dia | trilha | noite, e as dos moradores: familias | criancas | casal | dono | dono_noite
E a capa do menu: capa (a mata de noite) | capa_homem (a mesma, com ele) | capa_frente (so os pinheiros de perto, fundo transparente); depois gerar_capa.py pasta_saida
Depois: python revelar_fotos.py pasta_saida"""
import bpy, math, random, sys
import numpy as np
from mathutils import Vector, Matrix
SAI, QUAL, LARG, AMOS = sys.argv[sys.argv.index("--") + 1:][:4]
LARG, AMOS = int(LARG), int(AMOS)
bpy.ops.wm.read_factory_settings(use_empty=True)
C, D = bpy.context, bpy.data
S = C.scene
R, N = random.Random(5), np.random.default_rng(5)
VELHAS = ("familias", "criancas", "casal", "dono")
ANTIGA, NOITE, TRILHA = QUAL == "antiga" or QUAL in VELHAS, QUAL in ("noite", "dono_noite", "capa", "capa_homem", "capa_frente"), QUAL in ("trilha", "criancas")
NEVOA = {"antiga": ((.50, .50, .48), 120), "dia": ((.40, .45, .47), 85), "trilha": ((.40, .45, .47), 50), "noite": ((.006, .009, .014), 40), "criancas": ((.50, .50, .48), 60), "dono_noite": ((.006, .009, .014), 30), **{q: ((.030, .046, .060), 34) for q in ("capa", "capa_homem", "capa_frente")}}.get(QUAL, ((.50, .50, .48), 100))


# ------------------------------------------------------------ materiais: todos somem na nevoa conforme a distancia
def material(nome, cor, cor2=None, escala=(6, 6, 6), rug=.85, relevo=.3, brilho=None, atributo=False, transl=0):
    m = D.materials.new(nome); m.use_nodes = True
    t = m.node_tree; n, l = t.nodes, t.links; n.clear()
    p = n.new("ShaderNodeBsdfPrincipled"); p.inputs["Roughness"].default_value = rug; p.inputs["Specular IOR Level"].default_value = .25
    geo = n.new("ShaderNodeTexCoord"); mp = n.new("ShaderNodeMapping"); mp.inputs["Scale"].default_value = escala; l.new(geo.outputs["Object"], mp.inputs[0])
    ru = n.new("ShaderNodeTexNoise"); ru.inputs["Scale"].default_value = 1; ru.inputs["Detail"].default_value = 9; ru.inputs["Roughness"].default_value = .65; l.new(mp.outputs[0], ru.inputs["Vector"])
    r = n.new("ShaderNodeValToRGB"); r.color_ramp.elements[0].position = .32; r.color_ramp.elements[1].position = .7
    r.color_ramp.elements[0].color = (*(cor2 or [c * .45 for c in cor]), 1); r.color_ramp.elements[1].color = (*cor, 1); l.new(ru.outputs[0], r.inputs[0])
    fim = r.outputs[0]
    if atributo:                                                                   # cada tabua com o seu tom
        a = n.new("ShaderNodeAttribute"); a.attribute_name = "tom"
        mx = n.new("ShaderNodeVectorMath"); mx.operation = "MULTIPLY"; l.new(fim, mx.inputs[0]); l.new(a.outputs["Color"], mx.inputs[1]); fim = mx.outputs[0]
    l.new(fim, p.inputs["Base Color"])
    if relevo:
        b = n.new("ShaderNodeBump"); b.inputs["Strength"].default_value = relevo; b.inputs["Distance"].default_value = .03; l.new(ru.outputs[0], b.inputs["Height"]); l.new(b.outputs[0], p.inputs["Normal"])
    sai = p.outputs[0]
    if transl:
        tr = n.new("ShaderNodeBsdfTranslucent"); l.new(fim, tr.inputs[0]); ms = n.new("ShaderNodeMixShader"); ms.inputs[0].default_value = transl; l.new(sai, ms.inputs[1]); l.new(tr.outputs[0], ms.inputs[2]); sai = ms.outputs[0]
    if brilho:
        e = n.new("ShaderNodeEmission"); e.inputs[0].default_value = (*brilho[0], 1); e.inputs[1].default_value = brilho[1]; sai = e.outputs[0]
    cam = n.new("ShaderNodeCameraData"); luz = n.new("ShaderNodeLightPath")
    cx = n.new("ShaderNodeMath"); cx.operation = "DIVIDE"; l.new(cam.outputs["View Distance"], cx.inputs[0]); cx.inputs[1].default_value = -NEVOA[1]
    ex = n.new("ShaderNodeMath"); ex.operation = "EXPONENT"; l.new(cx.outputs[0], ex.inputs[0])
    um = n.new("ShaderNodeMath"); um.operation = "SUBTRACT"; um.inputs[0].default_value = 1; l.new(ex.outputs[0], um.inputs[1])
    so = n.new("ShaderNodeMath"); so.operation = "MULTIPLY"; l.new(um.outputs[0], so.inputs[0]); l.new(luz.outputs["Is Camera Ray"], so.inputs[1])
    ne = n.new("ShaderNodeEmission"); ne.inputs[0].default_value = (*NEVOA[0], 1)
    mi = n.new("ShaderNodeMixShader"); l.new(so.outputs[0], mi.inputs[0]); l.new(sai, mi.inputs[1]); l.new(ne.outputs[0], mi.inputs[2])
    o = n.new("ShaderNodeOutputMaterial"); l.new(mi.outputs[0], o.inputs[0])
    return m


M = {"tabua": material("tabua", (.20, .145, .10), (.075, .055, .042), (1.2, 14, 14), atributo=True, relevo=.6), "poste": material("poste", (.17, .12, .085), (.06, .045, .035), (14, 14, 1.2), atributo=True, relevo=.6),
     "telha": material("telha", (.17, .045, .035), (.065, .03, .028), (5, 5, 5), atributo=True, relevo=.5), "pedra": material("pedra", (.22, .21, .20), (.08, .08, .078), (4, 4, 4), relevo=.8, atributo=True),
     "vidro": material("vidro", (.02, .024, .028), rug=.08, relevo=0, brilho=((1, .52, .18), 5.5) if NOITE else None), "casca": material("casca", (.115, .075, .055), (.03, .02, .016), (9, 9, 1.6), relevo=1),
     "agulha": material("agulha", (.032, .058, .028), (.012, .022, .012), (1, 1, 1), rug=.6, relevo=0, transl=.25), "galho": material("galho", (.09, .065, .05), relevo=0),
     "chao": material("chao", (.085, .062, .038), (.03, .024, .016), (.8, .8, .8), relevo=.7), "capim": material("capim", (.16, .14, .062), (.06, .068, .026), (.5, .5, .5), relevo=0, transl=.35, atributo=True),
     "pele": material("pele", (.52, .36, .28), (.42, .27, .21), (3, 3, 3), rug=.6, relevo=.05), "cabelo": material("cabelo", (.035, .026, .02), (.012, .01, .008), (30, 30, 8), relevo=.8), "grisalho": material("grisalho", (.34, .33, .32), (.15, .145, .14), (30, 30, 8), relevo=.8),
     "escuro": material("escuro", (.007, .007, .008), (.003, .003, .003), (4, 4, 4), rug=.95), "palido": material("palido", (.075, .066, .06), (.03, .026, .024), (4, 4, 4), rug=.8), "olho": material("olho", (.9, .88, .7), brilho=((.95, .9, .72), .9)),
     "pupila": material("pupila", (.01, .008, .007), rug=.2, relevo=0)}
for i, c in enumerate(((.055, .06, .075), (.14, .105, .075), (.20, .19, .165), (.10, .03, .028), (.065, .075, .055), (.24, .20, .15), (.035, .034, .036))):
    M[f"pano{i}"] = material(f"pano{i}", c, [x * .55 for x in c], (7, 7, 3), rug=.95, relevo=.35)


def malha(nome, v, f, mat, tom=None):
    m = D.meshes.new(nome); m.from_pydata([tuple(map(float, p)) for p in v], [], f) if isinstance(f, list) else None
    if not isinstance(f, list):
        k = f.shape[1]; m.vertices.add(len(v)); m.vertices.foreach_set("co", np.asarray(v, "f4").ravel()); m.loops.add(f.size); m.loops.foreach_set("vertex_index", f.astype("i4").ravel())
        m.polygons.add(len(f)); m.polygons.foreach_set("loop_start", np.arange(0, f.size, k, dtype="i4")); m.update(calc_edges=True)
    m.materials.append(M[mat])
    if tom is not None:
        a = m.attributes.new("tom", "FLOAT_COLOR", "POINT"); c = np.ones((len(v), 4), "f4"); c[:, :3] = np.asarray(tom, "f4").reshape(-1, 1) if np.ndim(tom) == 1 else tom; a.data.foreach_set("color", c.ravel())
    o = D.objects.new(nome, m); S.collection.objects.link(o)
    return o


class Caixas:
    """muitas tabuas numa malha so, cada uma um pouco torta e de um tom"""
    def __init__(s): s.v, s.f, s.t = [], [], []
    def por(s, c, t, giro=(0, 0, 0), torto=.004, tom=None):
        m = Matrix.Translation(c) @ (Matrix.Rotation(giro[2] + R.gauss(0, torto), 4, "Z") @ Matrix.Rotation(giro[1] + R.gauss(0, torto), 4, "Y") @ Matrix.Rotation(giro[0] + R.gauss(0, torto), 4, "X"))
        i, k = len(s.v), tom or R.uniform(.55, 1.35)
        s.v += [m @ Vector((x * t[0] / 2, y * t[1] / 2, z * t[2] / 2)) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]
        s.t += [k] * 8
        s.f += [tuple(i + q for q in f) for f in ((0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3))]
    def fim(s, nome, mat, chanfro=.006):
        o = malha(nome, s.v, s.f, mat, np.array(s.t)); b = o.modifiers.new("b", "BEVEL"); b.width = chanfro; b.segments = 2
        return o


# ------------------------------------------------------------ a cabana: 9 m de frente, varanda, telhado vermelho gasto
def altura(x, y):
    return .10 * math.sin(x * .35 + 1) * math.cos(y * .28) + .05 * math.sin(x * 1.3 + y * .9) + max(0, y - 9) * .035 + max(0, abs(x) - 9) * .03


def cabana():
    t, p, tl, pd, vd = Caixas(), Caixas(), Caixas(), Caixas(), Caixas()
    W, F, H, B = 9.0, 6.4, 2.75, .55                                               # largura, fundo, parede, altura do piso
    jan = [(-2.75, 1.15), (2.75, 1.15)]
    fila = 0
    z = B
    while z < B + H:                                                              # tabuas deitadas, cortadas nas janelas e na porta
        h = R.uniform(.165, .20)
        cortes = [(-W / 2, W / 2)]
        for cx, l, z0, z1 in [(a, b, B + .95, B + 2.15) for a, b in jan] + [(0, 1.0, B, B + 2.1)]:
            if z + h / 2 > z0 and z + h / 2 < z1:
                cortes = [q for a, b in cortes for q in ((a, min(b, cx - l / 2)), (max(a, cx + l / 2), b)) if q[1] - q[0] > .05]
        for a, b in cortes:
            meio = R.uniform(a + .6, b - .6) if b - a > 3 else b
            for q, w in ((a, meio), (meio, b)):
                if w - q > .04:
                    t.por(((q + w) / 2, R.gauss(0, .006), z + h / 2), (w - q - .008, .035, h - .008))
        for s in (-1, 1):
            t.por((s * W / 2, F / 2, z + h / 2), (F, .035, h - .008), (0, 0, math.pi / 2))
        z += h; fila += 1
    for cx, l in jan:
        z0, z1 = B + .95, B + 2.15
        vd.por((cx, .09, (z0 + z1) / 2), (l, .01, z1 - z0))
        for x in (cx - l / 2, cx, cx + l / 2): p.por((x, -.03, (z0 + z1) / 2), (.07 if x != cx else .04, .08, z1 - z0 + .1))
        for q in (z0, (z0 + z1) / 2, z1): p.por((cx, -.03, q), (l + .14, .08 if q != z0 else .16, .07 if q != (z0 + z1) / 2 else .035))
        for s in (-1, 1):                                                         # venezianas, uma caindo
            torta = .10 if cx > 0 and s > 0 else 0
            for k in range(3): t.por((cx + s * (l / 2 + .10 + k * .15), -.06, (z0 + z1) / 2 - torta * k * .2), (.14, .03, z1 - z0 + .06), (0, torta, 0), tom=.62)
            for q in (.2, 1.0): t.por((cx + s * (l / 2 + .25), -.085, z0 + q), (.42, .02, .08), (0, torta, 0), tom=.5)
    for k in range(6): t.por((-.42 + k * .167, .05, B + 1.02), (.16, .035, 2.04), tom=.5)                     # porta
    for q in (.35, 1.65): t.por((0, .02, B + q), (.94, .03, .11), tom=.42)
    for x in (-.55, .55): p.por((x, -.02, B + 1.06), (.11, .07, 2.14))
    p.por((0, -.02, B + 2.14), (1.22, .07, .11))
    for x in (-W / 2, W / 2): p.por((x, 0, B + H / 2), (.2, .2, H))
    top, cum, av = B + H, B + H + 2.35, .55
    for k in range(14):                                                           # oitoes
        zz = top + k * .18; m = F / 2 * (1 - (k + .5) / 13.6)
        if m > 0:
            for s in (-1, 1): t.por((s * W / 2, F / 2, zz + .09), (m * 2, .035, .172), (0, 0, math.pi / 2))
    inc = math.atan2(cum - top, F / 2); comp = math.hypot(cum - top, F / 2) + av
    for lado in (0, 1):                                                           # telhas de madeira
        n = int(comp / .24)
        for i in range(n):
            x = -W / 2 - .45
            while x < W / 2 + .45:
                w = R.uniform(.16, .30); d = comp - (i + .5) * .24
                if R.random() > .012:
                    y = F / 2 - d * math.cos(inc) * (1 if lado == 0 else -1)
                    tl.por((x + w / 2, y, cum - d * math.sin(inc) + .05 + .012 * R.random() + .05 * math.sin(x * .6) * .6), (w - .01, .38, .02), ((inc + .05) * (1 if lado == 0 else -1), 0, 0), .014, R.uniform(.5, 1.5) if R.random() > .06 else .3)
                x += w
    tl.por((0, F / 2, cum + .10), (W + .9, .26, .05), tom=.7)
    P = 2.3                                                                       # varanda
    for i in range(int(P / .15)): t.por((0, -.08 - i * .15, B - .03), (W, .142, .045), tom=R.uniform(.7, 1.3))
    for x in (-W / 2 + .1, -1.45, 1.45, W / 2 - .1):
        p.por((x, -P + .12, B + 1.2), (.14, .14, 2.4)); p.por((x, -P + .12, B / 2), (.2, .2, B + .3), tom=.6)
    p.por((0, -P + .12, B + 2.4), (W + .1, .13, .18))
    for a, b in ((-W / 2 + .1, -1.45), (1.45, W / 2 - .1)):
        for q in (.45, .85): p.por(((a + b) / 2, -P + .12, B + q), (b - a, .05, .09), (0, R.gauss(0, .01), 0))
    pi = math.atan2(.62, P + .3)
    for i in range(12):
        x = -W / 2 - .35
        while x < W / 2 + .35:
            w = R.uniform(.16, .30); d = (i + .5) * .235
            tl.por((x + w / 2, -d * math.cos(pi) + .05, top + .28 - d * math.sin(pi) - .02), (w - .01, .36, .02), (pi + .05, 0, 0), .014, R.uniform(.5, 1.4)); x += w
    for i in range(3): t.por((0, -P - .18 - i * .28, B - .16 - i * .17), (1.7, .3, .05), tom=.9)
    for i in range(130): pd.por((R.uniform(-W / 2, W / 2), R.choice((-.02, F)), R.uniform(-.1, B - .1)), [R.uniform(.2, .42) for _ in range(3)], [R.random() for _ in range(3)], .3)
    for k in range(330):                                                          # chamine de pedra
        a = R.random() * 4; l = [(-.5, a - .5), (.5, a - 1.5), (a - 2.5, -.4), (a - 3.5, .4)][int(a)] if a >= 0 else 0
        pd.por((W / 2 + .5 + l[0] * .9, F / 2 + l[1], R.uniform(0, cum + .85)), (R.uniform(.2, .38), R.uniform(.2, .38), R.uniform(.13, .24)), (0, 0, R.uniform(-.2, .2)), .06)
    pd.por((W / 2 + .5, F / 2, (cum + .7) / 2), (.8, .7, cum + .7), tom=.4)
    for i in range(46): p.por((-W / 2 + .45 + (i % 12) * .17 + (i // 12 % 2) * .08, -.35, B + .08 + i // 12 * .15), (.15, .5, .15), (0, R.uniform(0, 1.5), 0), tom=R.uniform(.7, 1.5))
    for i in range(7): p.por((-W / 2 + 7.7 + (i % 2) * .02, -.5, B + .1 + i * .02), (.02, .02, .02))
    t.fim("tabuas", "tabua"); p.fim("postes", "poste"); tl.fim("telhas", "telha"); pd.fim("pedras", "pedra", .05); vd.fim("vidros", "vidro", .001)
    d = Caixas(); d.por((0, F / 2, B + 1.3), (W - .2, F - .2, 2.5), torto=0); d.fim("dentro", "escuro")
    if NOITE:
        for cx, _ in jan:
            l = D.lights.new("j", "AREA"); l.energy = 55; l.color = (1, .55, .22); l.size = 1.1; o = D.objects.new("j", l); o.location = (cx, -.2, B + 1.55); o.rotation_euler = (math.radians(-78), 0, 0); S.collection.objects.link(o)


# ------------------------------------------------------------ pinheiros com galhos e agulhas
def pinheiro(sem, alt, nu):
    r = np.random.default_rng(sem); V, F, GV, GF = [], [], [], []
    nz = 26; a = np.linspace(0, 2 * np.pi, 13)[:-1]; k = np.linspace(0, 1, nz); raio = .31 * (1 - k) ** .8 + .02 + .16 * np.exp(-k * 38)
    tort = np.cumsum(r.normal(0, .03, (nz, 2)), 0)
    v = np.stack([(raio[:, None] * (1 + r.normal(0, .06, (nz, 12)))) * np.cos(a) + tort[:, :1], raio[:, None] * np.sin(a) + tort[:, 1:], np.repeat(k[:, None] * alt, 12, 1)], -1).reshape(-1, 3)
    f = np.array([[i * 12 + j, i * 12 + (j + 1) % 12, i * 12 + 12 + (j + 1) % 12, i * 12 + 12 + j] for i in range(nz - 1) for j in range(12)])
    tronco = malha("tronco", v, f, "casca"); tronco.data.shade_smooth()
    z = alt * nu * .45
    def tubo(p, q, g):
        i = len(GV) * 3; d = q - p; s = np.cross(d, [0, 0, 1.]); s /= np.linalg.norm(s) + 1e-9; u = np.array([0, 0, 1.])
        GV.append(np.array([p + s * g, p - s * g * .5 + u * g, p - s * g * .5 - u * g])); GV.append(np.array([q + s * g * .3, q - s * g * .2 + u * g * .3, q - s * g * .2 - u * g * .3]))
        GF.extend([[i, i + 1, i + 4, i + 3], [i + 1, i + 2, i + 5, i + 4], [i + 2, i, i + 3, i + 5]])
    while z < alt - .2:
        q = z / alt; vivo = q > nu; c = (min(1, (1 - q) / (1 - nu) * 1.05) ** .8) * 3.1 + .15 if vivo else r.uniform(.3, 1.3)
        eixo = np.array([np.interp(q, k, tort[:, 0]), np.interp(q, k, tort[:, 1]), z])
        for _ in range(int(r.integers(4, 7)) if vivo else int(r.integers(0, 3))):
            an, L = r.uniform(0, 2 * np.pi), c * r.uniform(.65, 1.1); d = np.array([np.cos(an), np.sin(an), 0]); lado = np.array([-d[1], d[0], 0])
            cai = r.uniform(.12, .42) if vivo else r.uniform(-.1, .3)
            pt = lambda s: eixo + d * L * s + np.array([0, 0, -cai * L * s + .28 * L * s ** 2.2])
            ps = [pt(s) for s in np.linspace(0, 1, 5)]
            for u, w in zip(ps, ps[1:]): tubo(u, w, .012 + .014 * L / 3)
            if not vivo: continue
            n = int(L * 15) + 3; s = r.uniform(.12, 1, n); sg = r.choice([-1, 1], n)
            base = np.stack([pt(x) for x in s]); tl = (.62 * (1 - s) + .16) * L * .42 * r.uniform(.6, 1.2, n)
            dt = d * .75 + sg[:, None] * lado * r.uniform(.6, 1.1, (n, 1)) + np.array([0, 0, 1.]) * r.uniform(-.38, .06, (n, 1)); dt /= np.linalg.norm(dt, axis=1)[:, None]
            m = 15; h = (np.arange(m) + r.random((n, m))) / m                     # agulhas ao longo do raminho
            b = base[:, None] + dt[:, None] * (tl[:, None] * h)[..., None]
            per = np.cross(dt, [0, 0, 1.]); per /= np.linalg.norm(per, axis=1)[:, None]
            nd = dt[:, None] * .8 + per[:, None] * r.choice([-1, 1], (n, m))[..., None] * r.uniform(.5, 1, (n, m, 1)) + np.array([0, 0, 1.]) * r.normal(0, .35, (n, m, 1))
            tam = r.uniform(.085, .16, (n, m, 1)); lar = np.cross(nd, r.normal(0, 1, (n, m, 3))); lar /= np.linalg.norm(lar, axis=-1, keepdims=True); lar = lar * .0095
            V.append(np.stack([b - lar, b + lar, b + nd * tam], 2).reshape(-1, 3))
        z += r.uniform(.22, .42) * (1 if vivo else 1.6)
    v = np.concatenate(V); ag = malha("agulhas", v, np.arange(len(v)).reshape(-1, 3), "agulha")
    gl = malha("galhos", np.concatenate(GV), np.array(GF), "galho")
    for o in (tronco, ag, gl): S.collection.objects.unlink(o)
    return [o.data for o in (tronco, ag, gl)]


def plantar(tipo, x, y, esc=1.0):
    for m in tipo:
        o = D.objects.new("p", m); o.location = (x, y, altura(x, y) - .1); o.scale = (esc, esc, esc * R.uniform(.94, 1.06)); o.rotation_euler = (R.gauss(0, .012), R.gauss(0, .012), R.random() * 6.3); S.collection.objects.link(o)


def chao():
    n = 260; xs = np.linspace(-60, 60, n); ys = np.linspace(-34, 86, n); X, Y = np.meshgrid(xs, ys); Z = np.vectorize(altura)(X, Y) + N.normal(0, .018, X.shape)
    i = np.arange(n * n).reshape(n, n); f = np.stack([i[:-1, :-1], i[:-1, 1:], i[1:, 1:], i[1:, :-1]], -1).reshape(-1, 4)
    malha("chao", np.stack([X, Y, Z], -1).reshape(-1, 3), f, "chao").data.shade_smooth()
    q = 330000 if not TRILHA else 260000                                          # capim: mais junto perto da camera
    y = -22 + 46 * N.random(q) ** 1.5; x = N.normal(0, 1, q) * (5 + (y + 22) * .5)
    fora = ~((np.abs(x) < 4.6) & (y > -2.5) & (y < 6.5))
    if TRILHA: fora &= np.abs(x - 1.1 * np.sin(y * .16)) > 1.0 + .5 * N.random(q)
    else: fora &= (N.random(q) < .30) | (np.abs(x - .3) > 1.1) | (y > -2)
    x, y = x[fora], y[fora]; q = len(x); z = np.vectorize(altura)(x, y)
    mancha = .5 + .5 * np.sin(x * .9 + 2 * np.sin(y * .7)) * np.cos(y * .8 + x * .3)
    h = (.07 + .30 * mancha ** 2 * N.random(q) + .10 * N.random(q)) * (.55 if ANTIGA else 1); an = N.random(q) * 6.28; w = .004 + .004 * N.random(q)
    d = np.stack([np.cos(an), np.sin(an), 0 * an], -1); e = np.stack([-d[:, 1], d[:, 0], 0 * an], -1); c = np.stack([x, y, z - .01], -1); cv = (h * N.uniform(.1, .8, q))[:, None]; up = np.array([0, 0, 1.])
    v = np.stack([c - e * w[:, None], c + e * w[:, None], c + d * cv * .35 + up * h[:, None] * .6 + e * w[:, None] * .7, c + d * cv * .35 + up * h[:, None] * .6 - e * w[:, None] * .7, c + d * cv + up * h[:, None]], 1).reshape(-1, 3)
    b = np.arange(q)[:, None] * 5; tom = np.repeat(np.stack([N.uniform(.6, 1.5, q), N.uniform(.7, 1.3, q), N.uniform(.6, 1.2, q)], -1), 5, 0)
    malha("capim", v, np.concatenate([b + [0, 1, 2], b + [0, 2, 3], b + [3, 2, 4]]), "capim", tom)
    g = Caixas()                                                                  # gravetos e folhas caidas
    for _ in range(900):
        a, b2 = R.gauss(0, 9), R.uniform(-20, 14); g.por((a, b2, altura(a, b2) + .01), (R.uniform(.08, .7), .012, .012), (0, 0, R.random() * 6.3), .1)
    g.fim("gravetos", "poste", .001)


# ------------------------------------------------------------ gente: volumes fundidos e alisados
def fundir(pecas, mat, voxel=.018, alisa=6, rugas=0):
    v, f = [], []
    for tipo, *a in pecas:
        if tipo == "bola":                                                        # centro, raios
            c, r = a; nu, nv = 20, 14; b = len(v)
            for i in range(nv + 1):
                for j in range(nu):
                    p, t = math.pi * i / nv, 2 * math.pi * j / nu; v.append((c[0] + r[0] * math.sin(p) * math.cos(t), c[1] + r[1] * math.sin(p) * math.sin(t), c[2] + r[2] * math.cos(p)))
            f += [(b + i * nu + j, b + i * nu + (j + 1) % nu, b + i * nu + nu + (j + 1) % nu, b + i * nu + nu + j) for i in range(nv) for j in range(nu)]
        else:                                                                     # cano: pontos (x, y, z, largura, fundo)
            nu = 18; b = len(v)
            for x, y, z, l, p in a[0]: v += [(x + l * math.cos(2 * math.pi * j / nu), y + p * math.sin(2 * math.pi * j / nu), z) for j in range(nu)]
            k = len(a[0]); f += [(b + i * nu + j, b + i * nu + (j + 1) % nu, b + i * nu + nu + (j + 1) % nu, b + i * nu + nu + j) for i in range(k - 1) for j in range(nu)]
            f += [tuple(b + j for j in range(nu)), tuple(b + (k - 1) * nu + j for j in range(nu))]
    o = malha("corpo", v, f, mat)
    m = o.modifiers.new("r", "REMESH"); m.mode = "VOXEL"; m.voxel_size = voxel; m.use_smooth_shade = True
    m = o.modifiers.new("s", "SMOOTH"); m.iterations = alisa; m.factor = .5
    if rugas:
        t = D.textures.new("r", "CLOUDS"); t.noise_scale = .16; m = o.modifiers.new("d", "DISPLACE"); m.texture = t; m.strength = rugas; m.texture_coords = "GLOBAL"
    return o


PELES = ((.80, .60, .47), (.62, .43, .31), (.86, .68, .56), (.72, .52, .40))
PX = []                                                                          # quantas ja foram feitas


def skin(pano, calca, cabelo, saia, chapeu, barba, borrada):
    """uma skin de 64 x 64, no mesmo desenho das do jogo, pintada ponto por ponto"""
    n = len(PX); r = np.random.default_rng(70 + n); PX.append(n); I = np.zeros((64, 64, 4)); srgb = lambda c: np.array(c) ** (1 / 2.2)
    panos = ((.055, .06, .075), (.14, .105, .075), (.20, .19, .165), (.10, .03, .028), (.065, .075, .055), (.24, .20, .15), (.035, .034, .036))
    c1, c2, pe = srgb(panos[int(pano[-1])]), srgb(panos[int(calca[-1])]), np.array(PELES[n % 4])
    ca = {"cabelo": ((.20, .13, .09), (.32, .21, .12), (.12, .10, .09))[n % 3], "grisalho": (.62, .61, .59)}[cabelo]; ca = np.array(ca); bota = np.array((.17, .12, .09))
    def tinta(u, v, w, h, cor, v_=.05):
        q = np.asarray(cor)[None, None] * (1 + r.uniform(-v_, v_, (h, w, 1))); I[v:v + h, u:u + w, :3] = np.clip(q, 0, 1); I[v:v + h, u:u + w, 3] = 1
    def caixa(u, v, w, h, d, cor, v_=.05): tinta(u + d, v, 2 * w, d, cor, v_); tinta(u, v + d, 2 * w + 2 * d, h, cor, v_)
    # cabeca: 8 x 8 x 8 em (0, 0); a frente fica em (8, 8)
    caixa(0, 0, 8, 8, 8, pe, .03); tinta(8, 0, 8, 8, ca, .12); tinta(0, 8, 32, 2, ca, .12); tinta(24, 8, 8, 8 if saia else 6, ca, .12); tinta(0, 10, 5, 5 if saia else 2, ca, .12); tinta(19, 10, 5, 5 if saia else 2, ca, .12)
    tinta(8, 10, 1, 4 if saia else 1, ca, .12); tinta(15, 10, 1, 4 if saia else 1, ca, .12)
    if n % 2: tinta(9, 10, 3, 1, ca, .12)
    if not borrada:
        olho = ((.22, .33, .45), (.20, .13, .08), (.23, .34, .22))[n % 3]
        for u, w in ((9, 10), (14, 13)): tinta(u, 12, 1, 1, (.93, .93, .92), 0); tinta(w, 12, 1, 1, olho, 0)
        for u in (9, 13): tinta(u, 11, 2, 1, ca * .8, .05)
        tinta(11, 13, 2, 1, pe * .84, .02); tinta(10, 14, 4, 1, (.60, .32, .28) if saia else pe * .66, .03)
        if barba: tinta(8, 14, 8, 2, ca, .12); tinta(9, 13, 2, 1, ca, .1); tinta(13, 13, 2, 1, ca, .1); tinta(11, 14, 2, 1, pe * .6, .02); tinta(5, 13, 3, 3, ca, .12); tinta(16, 13, 3, 3, ca, .12)
    else: tinta(9, 11, 6, 4, pe * .82, .10)
    if chapeu: caixa(32, 0, 8, 2, 8, (.36, .27, .18), .08); tinta(32, 10, 32, 1, (.15, .11, .09), .05); tinta(32, 8, 32, 2, (.36, .27, .18), .08); I[0:8, 48:56] = 0
    # tronco (16, 16), braco direito (40, 16), braco esquerdo (32, 48), perna direita (0, 16), perna esquerda (16, 48)
    caixa(16, 16, 8, 12, 4, c1); caixa(40, 16, 4, 12, 4, c1); caixa(32, 48, 4, 12, 4, c1); caixa(0, 16, 4, 12, 4, c2); caixa(16, 48, 4, 12, 4, c2)
    for u, v in ((40, 16), (32, 48)): tinta(u, v + 13, 16, 3, pe, .03); tinta(u + 8, v, 4, 4, pe, .03); tinta(u, v + 12, 16, 1, c1 * .75)
    for u, v in ((0, 16), (16, 48)):
        if saia: tinta(u, v + 4, 16, 7, c1 * .93); tinta(u, v + 11, 16, 3, pe * .95, .03); tinta(u, v + 14, 16, 2, bota)
        else: tinta(u, v + 13, 16, 3, bota, .1)
        tinta(u + 8, v, 4, 4, bota)
    if saia: tinta(20, 26, 8, 1, c2 * .8); tinta(16, 26, 24, 1, c2 * .8); tinta(22, 20, 4, 1, (.86, .82, .74)); tinta(23, 21, 2, 1, (.86, .82, .74))
    elif n % 3 == 0:                                                              # suspensorio
        for u in (21, 26, 33, 38): tinta(u, 20, 1, 11, c2 * .7)
        tinta(16, 31, 24, 1, (.16, .10, .07))
    else: tinta(23, 20, 2, 1, pe, .03); tinta(24, 21, 1, 10, c1 * .72); tinta(16, 31, 24, 1, (.16, .10, .07)); tinta(23, 31, 2, 1, (.72, .60, .32))
    im = D.images.new(f"skin{n}", 64, 64, alpha=True); im.pixels.foreach_set(I[::-1].astype(np.float32).ravel()); im.update(); im.pack()
    m = material(f"skin{n}", (.5, .5, .5), rug=.9, relevo=0); t = m.node_tree; k = t.nodes.new("ShaderNodeTexImage"); k.image = im; k.interpolation = "Closest"; t.links.new(k.outputs[0], t.nodes["Principled BSDF"].inputs["Base Color"])
    t.links.new(k.outputs[1], t.nodes["Principled BSDF"].inputs["Alpha"]); return m


def bloco(u, v, w, h, d, junta, de, mat, pai, giro=(0, 0, 0), cresce=0.):
    """uma peca do personagem: de = canto de baixo, da direita e da frente, em pontos, a partir da junta"""
    x0, y0, z0 = (q - cresce for q in de); x1, y1, z1 = de[0] + w + cresce, de[1] + d + cresce, de[2] + h + cresce
    V = [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]
    F = [((4, 5, 1, 0), (u + d, v + d, w, h)), ((7, 4, 0, 3), (u, v + d, d, h)), ((5, 6, 2, 1), (u + d + w, v + d, d, h)), ((6, 7, 3, 2), (u + 2 * d + w, v + d, w, h)), ((7, 6, 5, 4), (u + d, v, w, d)), ((0, 1, 2, 3), (u + d + w, v, w, d))]
    m = D.meshes.new("bloco"); m.from_pydata(V, [], [f for f, _ in F]); m.materials.append(mat); uv = m.uv_layers.new()
    for i, (_, (a, b, c, e)) in enumerate(F):
        for j, (p, q) in enumerate(((a, b), (a + c, b), (a + c, b + e), (a, b + e))): uv.data[i * 4 + j].uv = (p / 64, 1 - q / 64)
    o = D.objects.new("bloco", m); S.collection.objects.link(o); o.parent = pai; o.location = junta; o.rotation_euler = giro; return o


ESPACO = {"familias": 1.24, "casal": 1.65, "antiga": 1.36, "criancas": 1.12}.get(QUAL, 1)      # um personagem e mais largo que uma pessoa


def pessoa(x, y, alt, pano, calca, cabelo="cabelo", saia=False, gira=0., chapeu=False, larg=1., barba=False, borrada=False, maos="lado"):
    """um personagem de Minecraft, com a sua skin; crianca tem a cabeca maior, como no jogo"""
    x *= ESPACO; mat = skin(pano, calca, cabelo, saia, chapeu, barba, borrada); n = len(PX); crianca = alt < 1.45
    pai = D.objects.new("pessoa", None); S.collection.objects.link(pai); k = alt / (35 if crianca else 32); pai.location = (x, y, altura(x, y)); pai.scale = (k, k, k); pai.rotation_euler = (0, 0, gira)
    g = math.radians; b = {"frente": (-34, 16), "tras": (22, 5), "lado": (3, 4)}[maos]
    c = bloco(0, 0, 8, 8, 8, (0, 0, 24), (-4, -4, 0), mat, pai, (g((-3, 2, 4)[n % 3]), 0, g((-9, 6, 0, 12)[n % 4]))); c.scale = (1.4 if crianca else 1,) * 3
    if chapeu: h = bloco(32, 0, 8, 8, 8, (0, 0, 24), (-4, -4, 0), mat, pai, c.rotation_euler, .5); h.scale = c.scale
    if chapeu:                                                                     # a aba, um bloco fino
        a = bloco(40, 0, 6, 1, 6, (0, 0, 24), (-6.5, -6.5, 5.6), mat, pai, c.rotation_euler); a.data.vertices.foreach_set("co", np.array([(sx * 6.5, sy * 6.5, z) for z in (5.4, 6.0) for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1))], np.float32).ravel()); a.data.uv_layers[0].data.foreach_set("uv", np.tile(np.array([(41, 1), (46, 1), (46, 6), (41, 6)]) / 64 * (1, -1) + (0, 1), (6, 1)).astype(np.float32).ravel())
    bloco(16, 16, 8, 12, 4, (0, 0, 12), (-4, -2, 0), mat, pai)
    bloco(40, 16, 4, 12, 4, (-5, 0, 22), (-3, -2, -10), mat, pai, (g(b[0]), g(b[1] * .5), g(b[1]))); bloco(32, 48, 4, 12, 4, (5, 0, 22), (-1, -2, -10), mat, pai, (g(b[0]), g(-b[1] * .5), g(-b[1])))
    bloco(0, 16, 4, 12, 4, (-2, 0, 12), (-2, -2, -12), mat, pai, (g(2), 0, 0)); bloco(16, 48, 4, 12, 4, (2, 0, 12), (-2, -2, -12), mat, pai, (g(-2), 0, 0))
    return pai


def homem(x, y, alt=2.75, gira=0., inclina=0., esc=0):
    """alto demais, fino demais, bracos ate o joelho; quase tudo some no preto"""
    os = [fundir([("cano", [(0, .01, .84, .12, .085), (0, 0, 1.1, .115, .08), (0, .015, 1.36, .165, .085), (0, .015, 1.45, .10, .06), (0, .0, 1.50, .04, .042), (0, -.02, 1.60, .038, .04)])] + [("cano", [(s * .175, -.05, .44, .018, .02), (s * .20, .0, .86, .026, .028), (s * .185, .015, 1.15, .029, .032), (s * .165, .015, 1.36, .042, .045), (s * .12, .01, 1.43, .035, .035)]) for s in (-1, 1)]
                   + [("cano", [(s * .07, 0, .02, .04, .05), (s * .072, .01, .45, .044, .048), (s * .06, 0, .88, .062, .07)]) for s in (-1, 1)], "escuro", .010, 4, .016),
          fundir([("bola", (0, -.015, 1.675), (.062, .078, .108)), ("bola", (0, -.045, 1.60), (.036, .042, .046)), ("bola", (0, -.082, 1.71), (.045, .012, .012))], "palido", .006, 3),
          fundir([("bola", (0, .012, 1.695), (.069, .08, .102))], "escuro", .008, 3)]
    for s in (-1, 1):
        os.append(fundir([("bola", (s * .025, -.083, 1.682), (.017, .012, .013))], "escuro", .004, 1)); os.append(fundir([("bola", (s * .025, -.0945, 1.682), (.0045, .003, .0045))], "olho", .0014, 0))
        os += [fundir([("cano", [(s * (.158 + i * .011), -.06, .20 + abs(i - 1) * .02, .0045, .005), (s * (.163 + i * .008), -.055, .33, .007, .007), (s * (.168 + i * .005), -.05, .46, .008, .008)]) for i in range(4)], "palido", .004, 1)]
    pai = D.objects.new("homem", None); S.collection.objects.link(pai); k = alt / 1.8; pai.location = (x, y, altura(x, y)); pai.scale = (k * .86, k * .86, k); pai.rotation_euler = (0, inclina, gira)
    for o in os: o.parent = pai


# ------------------------------------------------------------ montar
TIPOS = [pinheiro(10 + i, a, nu) for i, (a, nu) in enumerate(((19, .30), (23, .42), (16, .20), (26, .50)))]
CAPA = QUAL.startswith("capa")
if QUAL != "capa_frente": chao(); cabana() if not TRILHA else None
feitos = []
def livre(x, y, d): return all(math.hypot(x - a, y - b) > d for a, b in feitos)
if QUAL == "capa_frente":
    for x, y, k in ((-8.15, -14.6, 1.1), (.15, -14.2, 1)): plantar(TIPOS[3], x, y, k)
elif TRILHA:
    for _ in range(5000):
        x, y = R.uniform(-34, 34), R.uniform(-15, 70)
        if abs(x - 1.1 * math.sin(y * .16)) > 1.9 and livre(x, y, 2.3) and math.hypot(x, y + 14) > 5.5 and not (0 < x < 5.5 and -8 < y < 8): feitos.append((x, y)); plantar(R.choice(TIPOS), x, y, R.uniform(.8, 1.1))
    feitos.append((3.9, 5.2)); plantar(TIPOS[3], 3.9, 5.2, 1.15); homem(3.50, 5.9, 2.6, -.12, -.05) if QUAL == "trilha" else homem(1.95, .6, 2.9, -.12, -.05)
else:
    for _ in range(5000):
        x, y = R.uniform(-46, 46), R.uniform(-13, 70)
        if not (abs(x) < 7.6 and y < 10.5) and not (y < 6 and abs(x) < 8.5 + (y + 13) * .16) and livre(x, y, 2.5): feitos.append((x, y)); plantar(R.choice(TIPOS), x, y, R.uniform(.8, 1.12))
cam = D.cameras.new("c"); co = D.objects.new("c", cam); S.collection.objects.link(co); S.camera = co
def mirar(de, para, mm):
    co.location = de; co.rotation_euler = (Vector(para) - Vector(de)).to_track_quat("-Z", "Y").to_euler(); cam.lens = mm; cam.dof.use_dof = True; cam.dof.focus_distance = (Vector(para) - Vector(de)).length; cam.dof.aperture_fstop = 5.6
def subir(o, z): o.location.z = z
if CAPA:                                                                          # a cabana acesa de um lado, ele do outro, e o meio livre para os botoes
    mirar((-3.2, -21.5, 1.7), (-6.4, 0, 3.9), 29)
    if QUAL == "capa_homem": homem(-10.9, -5.6, 4.4, .42, .02)
elif QUAL == "familias":                                                             # quase a vila toda, num domingo; la atras, entre as arvores, mais alguem
    mirar((3.2, -17.5, 1.75), (.1, -4, 1.75), 38)
    y = -7.2
    for i, (x, a, p, c, k) in enumerate(((-3.0, 1.74, "pano4", "pano6", {}), (-2.2, 1.62, "pano5", "pano3", dict(saia=True, maos="frente")), (-1.4, 1.80, "pano0", "pano1", dict(chapeu=True, barba=True, maos="tras")), (-.6, 1.60, "pano2", "pano0", dict(cabelo="grisalho", saia=True)),
                                         (.25, 1.78, "pano6", "pano6", dict(larg=1.08)), (1.05, 1.66, "pano3", "pano1", dict(saia=True, maos="frente")), (1.85, 1.72, "pano1", "pano4", dict(cabelo="grisalho", barba=True, maos="tras")), (2.65, 1.70, "pano0", "pano4", {}))):
        pessoa(x, y + .12 * (i % 3), a, p, c, gira=.12 - .03 * i + .15, **k)
    for x, a, p in ((-1.8, 1.22, "pano2"), (-.95, 1.05, "pano3"), (.65, 1.30, "pano5"), (1.45, 1.12, "pano4")): pessoa(x, y - .85, a, p, "pano6", gira=.16, larg=.86)
    homem(-6.6, 1.2, 2.9, .3, .03)
elif QUAL == "criancas":                                                           # tres criancas na trilha; o homem e o da montagem, atras do pinheiro
    mirar((-.2, -12.6, 1.25), (.55, 0, 1.55), 36)
    pessoa(-.75, -7.6, 1.28, "pano3", "pano6", gira=.10, larg=.86); pessoa(-.05, -8.0, 1.08, "pano5", "pano0", saia=True, gira=-.02, larg=.86, maos="frente"); pessoa(.66, -7.5, 1.36, "pano2", "pano1", gira=-.14, larg=.86, maos="tras")
elif QUAL == "casal":
    mirar((.9, -9.6, 1.62), (.15, 0, .95), 42)
    pessoa(-.27, -4.6, 1.76, "pano0", "pano6", "grisalho", gira=.12, barba=True, maos="tras"); pessoa(.38, -4.66, 1.60, "pano5", "pano3", "grisalho", saia=True, gira=.02, maos="frente")
elif QUAL == "dono":                                                               # sozinho na varanda
    mirar((4.2, -11.8, 1.6), (.1, -.5, 1.95), 38)
    subir(pessoa(.15, -1.95, 1.77, "pano4", "pano6", gira=.30, chapeu=True, barba=True, larg=1.04), .57)
elif QUAL == "dono_noite":                                                         # ele mesmo, de noite, com o clarao da maquina; na varanda tem mais alguem
    mirar((.2, -12.6, 1.6), (.35, 0, 1.75), 38)
    pessoa(-.62, -9.3, 1.77, "pano4", "pano6", gira=.12, chapeu=True, barba=True, larg=1.04); homem(2.15, -3.3, 2.85, -.15, -.03)
    l = D.lights.new("clarao", "POINT"); l.energy = 420; l.shadow_soft_size = .05; l.color = (1, .96, .9); o = D.objects.new("clarao", l); o.location = (.55, -12.5, 1.85); S.collection.objects.link(o)
elif ANTIGA:
    mirar((-.7, -20.5, 1.62), (.45, 0, 2.3), 45)
    y = -6.4
    pessoa(-1.95, y, 1.78, "pano0", "pano6", gira=.08, chapeu=True, barba=True, maos="tras"); pessoa(-1.25, y + .15, 1.63, "pano5", "pano3", saia=True, gira=.05, maos="frente"); pessoa(-.62, y - .35, 1.18, "pano2", "pano4", larg=.86)
    pessoa(.0, y + .1, 1.82, "pano4", "pano1", gira=-.03, larg=1.08); pessoa(.68, y + .05, 1.70, "pano6", "pano6", borrada=True, maos="frente"); pessoa(1.33, y + .1, 1.60, "pano2", "pano0", "grisalho", saia=True, gira=-.1, maos="frente"); pessoa(2.02, y, 1.74, "pano1", "pano4", "grisalho", gira=-.12, barba=True)
    plantar(TIPOS[3], 5.55, -2.6, 1.1); homem(5.27, -1.95, 2.85, -.18, -.05)
elif QUAL == "dia": mirar((-6.2, -15.2, 1.75), (.3, 0, 2.2), 31)
elif TRILHA: mirar((-.3, -13, 1.6), (.75, 4, 2.15), 33)
else:
    mirar((5.6, -19.5, 1.9), (.2, 0, 2.1), 42)
    for x, y in ((3.7, -16.3), (7.7, -15.4), (6.1, -11), (1.5, -13.4)): plantar(TIPOS[1], x, y, 1)
w = D.worlds.new("w"); S.world = w; w.use_nodes = True; fundo = w.node_tree.nodes["Background"]; fundo.inputs[0].default_value = (*NEVOA[0], 1); fundo.inputs[1].default_value = 1.0 if not NOITE else 1.6
sol = D.lights.new("s", "SUN"); sol.energy = {"dia": .5, "trilha": .45, "noite": .022, "capa": .06, "capa_homem": .06, "capa_frente": .03, "dono_noite": .012}.get(QUAL, 1.7); sol.angle = .35 if ANTIGA else .9; sol.color = (.55, .7, 1) if NOITE else (1, .95, .86); so = D.objects.new("s", sol); so.rotation_euler = (math.radians(48), 0, math.radians(-38)); S.collection.objects.link(so)
S.render.engine = "CYCLES"; c = S.cycles; c.samples = AMOS; c.use_adaptive_sampling = True; c.adaptive_threshold = .03; c.use_denoising = True; c.max_bounces = 5; c.diffuse_bounces = 3; c.transparent_max_bounces = 4; c.caustics_reflective = c.caustics_refractive = False
S.view_settings.view_transform = "AgX"; S.view_settings.exposure = {"dia": .7, "trilha": .8, "noite": .7, "capa": .8, "capa_homem": .8, "capa_frente": .8, "dono_noite": .6}.get(QUAL, .75)
S.render.threads_mode, S.render.threads = "FIXED", 3
S.render.resolution_x, S.render.resolution_y, S.render.resolution_percentage = LARG, LARG * 9 // 16 if CAPA else LARG * 3 // 4, 100
if QUAL == "capa_frente": S.render.film_transparent = True; cam.dof.aperture_fstop = 1.2
S.render.image_settings.file_format = "PNG"; S.render.filepath = f"{SAI}/{QUAL}.png"
if QUAL == "capa":                                                                 # sem ele: so o pedaco onde ele fica
    r = S.render; r.use_border, r.border_min_x, r.border_max_x, r.border_min_y, r.border_max_y = True, .14, .36, .14, .66
if QUAL == "capa_homem":                                                           # onde ficam os olhos, para pintar
    from bpy_extras.object_utils import world_to_camera_view as tela
    C.view_layer.update(); h = D.objects["homem"].matrix_world
    print("OLHOS", *[round(c, 5) for s in (-1, 1) for c in tela(S, co, h @ Vector((s * .025, -.0975, 1.682)))[:2]]); print("JANELAS", *[round(c, 5) for x in (-2.75, 2.75) for q in (-1, 1) for c in tela(S, co, Vector((x + q * .58, .05, 2.1 + q * .6)))[:2]])
bpy.ops.render.render(write_still=True)
print("FOTO", QUAL)
