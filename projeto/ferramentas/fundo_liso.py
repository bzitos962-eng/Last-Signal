"""O que mora no fundo da lagoa, em pedacos: a mao, o olho dentro do poco e o vulto que passa por baixo. Usa o barro de homem_liso.py.
Uso: python fundo_liso.py [mao olho vulto]      100 = um bloco; cima = +Y, frente = -Z."""
import gzip, os, pathlib, struct, subprocess, sys
import numpy as np
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import homem_liso as h
from homem_liso import RES, BLENDER, TMP, v3, Barro, superficie, esfera
try:
    from PIL import Image
    from scipy import ndimage as nd
except ModuleNotFoundError:
    pass


def ruido(p, e, s=0):                                                # longe do zero, onde o ruido tem emenda
    return h.ruido(np.asarray(p) + 9000, e, s)


def campo(vox, lo, hi):
    h.VOX, h.MIN, h.MAX = vox, v3(*lo), v3(*hi)
    b = Barro()
    b.pele[:] = 900
    return b


def reduzir():
    import bpy
    a = np.load(TMP / "fundo_alto.npz")
    bpy.ops.wm.read_factory_settings(use_empty=True)
    objs = []
    for i in range(int(a["n"])):
        P, Q = a[f"p{i}"], a[f"q{i}"]
        m = bpy.data.meshes.new(f"m{i}"); m.from_pydata(P.tolist(), [], Q.tolist())
        g = m.attributes.new("parte", "INT", "POINT"); g.data.foreach_set("value", np.full(len(P), i, np.int32))
        o = bpy.data.objects.new(f"m{i}", m); bpy.context.collection.objects.link(o)
        bpy.context.view_layer.objects.active = o; o.select_set(True)
        d = o.modifiers.new("d", "DECIMATE"); d.ratio = min(1, float(a["faces"][i]) / (2 * len(Q)))
        bpy.ops.object.modifier_apply(modifier="d"); objs.append(o)
    for o in objs: o.select_set(True)
    if len(objs) > 1: bpy.ops.object.join()
    bpy.ops.object.mode_set(mode="EDIT"); bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.uv.smart_project(angle_limit=1.15, island_margin=.002, area_weight=.3)
    bpy.ops.object.mode_set(mode="OBJECT")
    m = bpy.context.view_layer.objects.active.data
    m.calc_loop_triangles(); t = m.loop_triangles
    uv = np.array([l.uv for l in m.uv_layers.active.data], np.float32)
    np.savez(TMP / "fundo_baixo.npz", P=np.array([v.co for v in m.vertices], np.float32), F=np.array([f.vertices for f in t]), UV=uv[np.array([f.loops for f in t])], parte=np.array([v.value for v in m.attributes["parte"].data]))
    print("REDUZIDO", len(m.vertices), len(t))


def abrir(campos, faces):
    """volume -> malha pequena com a pele aberta num plano"""
    TMP.mkdir(parents=True, exist_ok=True)
    s = {"n": len(campos), "faces": np.array(faces)}
    for i, c in enumerate(campos): s[f"p{i}"], s[f"q{i}"] = superficie(c)
    np.savez(TMP / "fundo_alto.npz", **s)
    r = subprocess.run([BLENDER, "-b", "--factory-startup", "-P", str(pathlib.Path(__file__).resolve()), "--", "--reduzir"], capture_output=True, text=True, encoding="utf-8", errors="replace")
    print([l for l in (r.stdout + r.stderr).splitlines() if "REDUZIDO" in l or "Error" in l], flush=True)
    a = np.load(TMP / "fundo_baixo.npz")
    return a["P"], a["F"], a["UV"], a["parte"]


def pele(P, F, UV, parte, campos, tinta, tex):
    """de cada ponto da imagem para um lugar do corpo; tinta(q, n, r1, r2, r3) diz a cor. A luz dos sulcos ja vai na imagem"""
    onde = np.full((tex, tex, 3), np.nan, np.float32); qual = np.zeros((tex, tex), int)
    for f, t in zip(F, UV * tex):
        x0, y0 = np.maximum(np.floor(t.min(0)).astype(int) - 1, 0); x1, y1 = np.minimum(np.ceil(t.max(0)).astype(int) + 2, tex)
        X, Y = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
        a, b = t[1] - t[0], t[2] - t[0]; det = a[0] * b[1] - a[1] * b[0]
        if abs(det) < 1e-9: continue
        u = ((X - t[0, 0]) * b[1] - (Y - t[0, 1]) * b[0]) / det; w = ((Y - t[0, 1]) * a[0] - (X - t[0, 0]) * a[1]) / det
        m = (u >= -.02) & (w >= -.02) & (u + w <= 1.02)
        if m.any():
            onde[y0:y1, x0:x1][m] = P[f[0]] + u[m][:, None] * (P[f[1]] - P[f[0]]) + w[m][:, None] * (P[f[2]] - P[f[0]]); qual[y0:y1, x0:x1][m] = parte[f[0]]
    cheio = ~np.isnan(onde[..., 0]); q, k = onde[cheio], qual[cheio]
    V = h.VOX
    def pega(p, kk):
        r = np.empty(len(p), np.float32)
        for i, c in enumerate(campos):
            s = kk == i
            if s.any(): r[s] = nd.map_coordinates(c, ((p[s] - h.MIN) / V).T, order=1, mode="nearest")
        return r
    def normal(p, kk, d):
        g = np.stack([pega(p + e, kk) - pega(p - e, kk) for e in np.eye(3) * d], -1)
        return g / np.maximum(np.linalg.norm(g, axis=1, keepdims=True), 1e-6)
    n = normal(q, k, V * 1.2); larga = normal(q, k, V * 7)
    ao = np.ones(len(q), np.float32)
    for d, f in ((2, .5), (5, .4), (11, .3), (20, .2)): ao -= f * np.clip(d * V - pega(q + n * d * V, k), 0, d * V) / (d * V)
    ao = np.clip(ao, 0, 1)
    cor = tinta(q, k, n) * (np.clip(.80 + .22 * n[:, 1] + .5 * ((n - larga) @ v3(0, .7, -.6)), .3, 1.5) * (.16 + .95 * ao ** 1.4))[:, None]
    img = np.zeros((tex, tex, 3), np.float32); img[cheio] = np.clip(cor, 2, 255)
    img = img[tuple(nd.distance_transform_edt(~cheio, return_distances=False, return_indices=True))]
    return img.astype(np.uint8), normal(P, parte, V * 2)


def grava(nome, ossos, P, F, UV, N, o0, o1, w, bola=None, acesas=0, solto=None):
    if bola is None and UV.ndim == 2:
        V, Q = np.concatenate([P, N, UV, w[:, None], o0[:, None], o1[:, None]], 1), F
    else:
        chave = np.concatenate([F.reshape(-1, 1), np.round(UV.reshape(-1, 2) * 65536)], 1)
        _, um, volta = np.unique(chave, axis=0, return_index=True, return_inverse=True)
        f, uv = F.reshape(-1)[um], UV.reshape(-1, 2)[um]; t = volta.reshape(-1, 3)
        V, Q = np.concatenate([P[f], N[f], uv, w[f, None], o0[f, None], o1[f, None]], 1), np.stack([t[:, 0], t[:, 1], t[:, 2], t[:, 2]], -1)
    corpo = len(Q) - acesas                                                       # as ultimas faces brilham no escuro
    if solto:                                                                     # pecas a mais, com a mesma pele
        V2, Q2 = solto
        Q = np.concatenate([Q, Q2 + len(V)]); V = np.concatenate([V, V2]); corpo = len(Q)
    for bola in bola if isinstance(bola, list) else [bola] if bola else []:
        p, n, q = esfera(bola[0], bola[1], 24 if bola[1] > 100 else 10)
        d = np.stack([.5 - n[:, 0] * .5, .5 - n[:, 1] * .5], -1); d[n[:, 2] > 0] = .01
        Q = np.concatenate([Q, q + len(V)]); V = np.concatenate([V, np.concatenate([p, n, d, np.zeros((len(p), 1)), np.full((len(p), 2), bola[2])], 1)])
    V = V.astype(np.float32); V[:, :3] /= 100
    s = lambda t: struct.pack(">H", len(t.encode())) + t.encode()
    dados = struct.pack(">i", len(ossos)) + b"".join(s(o[0]) + struct.pack(">i3f3f", o[1], *(c / 100 for c in o[2]), *(c / 100 for c in o[3])) for o in ossos)
    dados += struct.pack(">iii", len(V), len(Q), corpo) + V.astype(">f4").tobytes() + Q.astype(">i4").tobytes()
    (RES / f"malhas/{nome}.malha").write_bytes(gzip.compress(dados, 9))
    print(nome, len(V), "pontos", len(Q), "faces", len(gzip.compress(dados, 9)) // 1024, "KB", flush=True)


def imagem(nome, img, cores=200):
    Image.fromarray(img).quantize(cores, dither=Image.Dither.FLOYDSTEINBERG).save(RES / f"textures/entity/{nome}.png", optimize=True)


def carne(q, claro, mancha, veia, e=1.):
    """pele de quem ficou muito tempo na agua"""
    r1, r2, r3 = ruido(q, 95 * e, 11) * .5 + .5, ruido(q, 26 * e, 12) * .5 + .5, ruido(q, 7 * e, 13) * .5 + .5
    c = np.array(claro) * (.72 + .3 * r2 + .16 * r3)[:, None]
    m = np.clip((r1 - .45) * 2.4, 0, 1) * (.5 + .5 * r2)
    c = c * (1 - m)[:, None] + np.array(mancha) * m[:, None]
    v = np.clip(1 - np.abs(ruido(q, 62 * e, 14)) * 13, 0, 1) * np.clip(r2 * 1.4, 0, 1) * .6
    return c * (1 - v)[:, None] + np.array(veia) * v[:, None]


def mao():
    """comprida demais, com uma junta a mais em cada dedo; sai do poco e se agarra na beirada"""
    PUL, NO = v3(0, 40, 150), v3(0, 135, -90)
    ossos = [("braco", -1, (0, -900, 230), tuple(PUL)), ("mao", 0, tuple(PUL), tuple(NO))]
    dedos = []
    for i, (x, abre, c) in enumerate(((-118, -.34, .90), (-42, -.10, 1.08), (38, .10, 1.12), (112, .32, .96))):
        base = v3(x * .9, 128 - abs(x) * .16, -95 + abs(x) * .22)
        d = [v3(abre, .34, -.94), v3(abre * .9, .02, -1), v3(abre * .5, -.72, -.70), v3(abre * .2, -.97, -.22)]
        pts = [base]
        for u, l in zip(d, (175, 150, 125, 95)): pts.append(pts[-1] + u / np.linalg.norm(u) * l * c)
        dedos.append(pts)
        for k in range(4): ossos.append((f"d{i}_{k}", 1 if k == 0 else len(ossos) - 1, tuple(pts[k]), tuple(pts[k + 1])))
    pol = [v3(-92, 70, 95), v3(-215, 95, 0), v3(-285, 62, -110), v3(-300, -40, -165)]
    for k in range(3): ossos.append((f"p_{k}", 1 if k == 0 else len(ossos) - 1, tuple(pol[k]), tuple(pol[k + 1])))
    b = campo(4., (-430, -930, -760), (430, 330, 400))
    b.linha([(0, -920, 232), (0, -500, 215), (0, -120, 185), PUL], [92, 82, 60, 52], 30)
    for x, z in ((-24, 6), (22, -8)): b.linha([(x * 1.8, -900, 170 + z), (x, -300, 140 + z), (x * .8, 20, 105)], [20, 16, 9], 22)     # tendoes
    b.ovo((0, 82, 35), (118, 44, 128), 40)
    for i, pts in enumerate(dedos):
        b.cap(PUL * .7 + pts[0] * .3 + (0, 22, 0), pts[0], 22, 31, 26)
        b.linha(pts, [31, 26, 23, 18, 8], 12)
        for k in (0, 1, 2, 3): b.ovo(pts[k] + (0, 5, 0), (35 - 3.6 * k, 32 - 3.2 * k, 34 - 3 * k), 14)
        u = (pts[4] - pts[3]) / np.linalg.norm(pts[4] - pts[3])
        b.cap(pts[4] - u * 34 + (0, 3, -9), pts[4] + u * 46 + (0, 0, -4), 11, 2.5, 5)                              # unha comprida
        if i < 3:                                                                 # pele entre os dedos
            a, z = pts, dedos[i + 1]
            for t in np.linspace(.0, .75, 7): b.cap(a[0] + (a[1] - a[0]) * t, z[0] + (z[1] - z[0]) * t, 7, 7, 12)
    b.linha(pol, [44, 34, 25, 9], 22)
    for k in (1, 2): b.ovo(pol[k], (39 - 5 * k, 38 - 5 * k, 38 - 5 * k), 14)
    sl, p = b.eixo(h.MIN, h.MAX)
    perto = np.clip(1.4 - np.abs(b.pele) / 14, 0, 1)
    b.pele += ((ruido(p, 34, 1) * 4.5 + ruido(p, 13, 2) * 3) * perto).astype(np.float32)
    for pts in dedos + [pol]:                                                     # rugas em volta das juntas
        for k in range(1, len(pts) - 1):
            u = pts[k + 1] - pts[k - 1]; u = u / np.linalg.norm(u)
            s = (p - pts[k]) @ u.astype(np.float32); d2 = np.linalg.norm(p - pts[k], axis=-1)
            b.pele += (np.sin(s * .55) * 1.5 * np.exp(-(d2 / 44) ** 4) * perto).astype(np.float32)
    P, F, UV, parte = abrir([b.pele], [15000])
    pontas = np.array([(q[4], q[4] - q[3]) for q in dedos]); pontas[:, 1] /= np.linalg.norm(pontas[:, 1], axis=1, keepdims=True)

    def tinta(q, k, n):
        c = carne(q, (168, 172, 160), (92, 104, 98), (54, 60, 74))
        for f, u in pontas:
            t = (q - f) @ u; d = np.linalg.norm(q - f - t[:, None] * u, axis=1); m = np.clip((t + 26) / 12, 0, 1) * (d < 40) * (t < 60)
            c = c * (1 - m)[:, None] + np.array([38, 34, 28.]) * (m * (.6 + .6 * ruido(q * (1, .2, 1), 6, 3)))[:, None]
        no = np.zeros(len(q))
        for pts in dedos:
            for j in pts[:4]: no = np.maximum(no, np.exp(-(np.linalg.norm(q - j, axis=1) / 38) ** 2))
        c = c * (1 - .35 * no)[:, None] + np.array([74, 44, 48.]) * (.35 * no)[:, None]
        return c * np.clip(1.05 + q[:, 1] / 1500, .45, 1)[:, None]
    img, N = pele(P, F, UV, parte, [b.pele], tinta, 2048)
    dist = np.empty((len(ossos), len(P)))
    for i, (_, _, a, z) in enumerate(ossos):
        a, z = v3(*a), v3(*z); t = np.clip((P - a) @ (z - a) / ((z - a) @ (z - a)), 0, 1); dist[i] = np.linalg.norm(P - a - t[:, None] * (z - a), axis=1)
    dist[1] *= .6
    o0 = dist.argmin(0); viz = np.zeros((len(ossos),) * 2, bool)
    for i, o in enumerate(ossos):
        if o[1] >= 0: viz[i, o[1]] = viz[o[1], i] = True
    d2 = np.where(viz[o0].T, dist, 9e9); o1 = d2.argmin(0); r = np.arange(len(P))
    w = .5 * np.exp(-(d2[o1, r] - dist[o0, r]) / 16)
    imagem("fundo_mao", img); grava("fundo_mao", ossos, P, F, UV, N, o0, o1, w)


def olho():
    """a carne em volta, duas palpebras e o globo; olha para a frente (-Z). No jogo fica deitado dentro do poco"""
    C, R = v3(0, 0, 40), 212.
    b = campo(7., (-760, -760, -330), (760, 760, 460))
    b.ovo((0, 0, 190), (735, 735, 300), 60)
    b.ovo((0, 0, 60), (400, 330, 262), 90)
    for a, r, g in ((.5, 420, 60), (1.3, 500, 44), (2.2, 430, 70), (3.4, 470, 52), (4.3, 520, 48), (5.4, 440, 66), (.05, 560, 40), (2.9, 590, 36)):
        b.ovo((np.cos(a) * r, np.sin(a) * r, 20), (g * 1.7, g * 1.5, g), 60)      # caroços
    sl, p = b.eixo(h.MIN, h.MAX)
    raio = np.hypot(p[..., 0] / 1.22, p[..., 1])
    perto = np.clip(1.5 - np.abs(b.pele) / 40, 0, 1)
    ang = np.arctan2(p[..., 1], p[..., 0])
    b.pele += ((np.sin(raio * .115 + ruido(p, 120, 3) * 2.4) * 9 * np.exp(-((raio - 330) / 120) ** 2) + ruido(p, 85, 1) * 13 + ruido(p, 30, 2) * 6) * perto).astype(np.float32)
    b.ovo(C + (0, 0, -30), (R * 1.36, R * 1.10, R * 1.5), 26, tira=True)
    d = np.linalg.norm(p - C.astype(np.float32), axis=-1)
    rugas = np.sin(p[..., 1] * .16 + ruido(p, 70, 6) * 2) * 2.5 + ruido(p, 24, 7) * 3
    casca = np.maximum(d - 246 - rugas, 220 - d)
    cima = np.maximum(casca, np.maximum(-p[..., 1] + 5 * np.cos(p[..., 0] / 60), p[..., 2] - 150))
    baixo = np.maximum(casca, np.maximum(p[..., 1] + 5 * np.cos(p[..., 0] / 60) + 2, p[..., 2] - 150))
    campos = [b.pele, cima.astype(np.float32), baixo.astype(np.float32)]
    P, F, UV, parte = abrir(campos, [9000, 3200, 3200]); UV = UV * .975

    def tinta(q, k, n):
        c = carne(q, (120, 126, 112), (52, 60, 54), (70, 34, 40), 1.6)
        beira = np.where(k > 0, np.exp(-np.abs(q[:, 1]) / 26), np.exp(-np.clip(np.linalg.norm(q[:, :2] / (1.36, 1.1), axis=1) - R, 0, 999) / 60) * .7)
        c = c * (1 - .7 * beira)[:, None] + np.array([104, 40, 42.]) * (.7 * beira)[:, None]
        return c * np.clip(1.25 - np.linalg.norm(q[:, :2], axis=1) / 900, .2, 1)[:, None]
    img, N = pele(P, F, UV, parte, campos, tinta, 2048)
    ossos = [("carne", -1, (0, 0, 190), (0, 0, 300)), ("cima", 0, tuple(C), (0, 200, 40)), ("baixo", 0, tuple(C), (0, -200, 40)), ("globo", 0, tuple(C), (0, 0, -170))]
    # espinhos na beirada das palpebras, como dentes: uma fileira encaixa na outra
    g, V, Q, total = np.random.default_rng(4), [], [], 0
    for osso, s in ((1, 1), (2, -1)):
        for i, a in enumerate(np.linspace(-1.12, 1.12, 15)):
            a += g.uniform(-.03, .03) + (.04 if s < 0 else 0)
            fora = v3(np.sin(a), 0, -np.cos(a)); r = C + fora * 232 + (0, s * 9, 0)
            c, w0 = g.uniform(62, 108) * (1 - .35 * abs(a)), g.uniform(8, 12)
            e = fora * .80 - v3(0, s * .60, 0) + g.uniform(-.12, .12, 3); e /= np.linalg.norm(e)
            lado = np.cross(e, v3(0, 1, 0)); lado /= np.linalg.norm(lado); cima_ = np.cross(lado, e)
            t = np.linspace(0, 2 * np.pi, 8)
            for k, l in ((-.15, 1.5), (.2, 1), (.6, .62), (1, .05)):
                n = np.cos(t)[:, None] * lado + np.sin(t)[:, None] * cima_
                p_ = r + e * c * k + n * w0 * l + v3(0, s * 16 * k * k, 0)
                V.append(np.concatenate([p_, n, np.stack([np.full(8, .03 + .94 * max(k, 0)), np.full(8, .99)], -1), np.zeros((8, 1)), np.full((8, 2), osso)], 1))
            k = np.arange(32).reshape(4, 8) + total; q4 = np.stack([k[:-1, :-1], k[:-1, 1:], k[1:, 1:], k[1:, :-1]], -1).reshape(-1, 4)
            Q += [q4, q4[:, ::-1]]; total += 32
    # olhos menores, afundados na carne em volta: cada um com o seu osso, para virar sozinho
    bolas = [(C, R, 3)]
    pega = lambda q: float(nd.map_coordinates(b.pele, ((q - h.MIN) / h.VOX)[:, None], order=1)[0])
    for i, (a, r, t) in enumerate(((.35, 415, 40), (.95, 385, 54), (1.55, 400, 34), (2.25, 390, 48), (2.85, 430, 38), (3.6, 410, 52), (4.2, 380, 36), (4.85, 395, 56), (5.6, 420, 42), (.62, 520, 30), (2.6, 530, 32), (5.2, 520, 34), (3.95, 525, 28))):
        q = v3(np.cos(a) * r, np.sin(a) * r, -320)
        while q[2] < 200 and pega(q) > 0: q[2] += 4
        c = q + (0, 0, t * .42)
        ossos.append((f"olho{i}", 0, tuple(c), tuple(c + (0, 0, -t))))
        bolas.append((c, t, len(ossos) - 1))
    img[int(2048 * .98):] = (np.array([70, 34, 26.]) * (1 - np.linspace(0, 1, 2048)) [:, None] ** 2 + np.array([148, 136, 108.]) * (np.linspace(0, 1, 2048)[:, None] ** .7)).astype(np.uint8)
    imagem("fundo_olho", img); grava("fundo_olho", ossos, P, F, UV, N, parte, parte, np.zeros(len(P)), bolas, solto=(np.concatenate(V), np.concatenate(Q)))
    n = 1024; y, x = np.mgrid[0:n, 0:n] / (n / 2 - .5) - 1; r, a = np.hypot(x, y), np.arctan2(y, x)      # o globo visto de frente
    def f(e, s):                                                                  # ruido em imagem, sem emenda
        i = nd.gaussian_filter(np.random.default_rng(int(s)).normal(size=(n, n)).astype(np.float32), e * 1.75, mode="wrap"); return i / i.std() * .36
    c = np.array([172, 164, 146.]) * (.84 + .14 * f(30, 1) + .08 * f(6, 2))[..., None]
    suja = np.clip((f(24, 21) + .15) * 1.6, 0, 1) * np.clip((r - .4) * 2, 0, 1); c = c * (1 - .5 * suja)[..., None] + np.array([96, 74, 40.]) * (.5 * suja)[..., None]
    for e, s_, larg, q in ((21, 3, 8, .95), (10, 4, 9, .75), (5, 9, 9, .5)):                              # veias grossas, medias e finas, estouradas
        v = np.clip(1 - np.abs(f(e, s_) + .4 * f(e / 3, s_ + 30)) * larg, 0, 1) * np.clip((r - .36) * 3, 0, 1) * q
        c = c * (1 - v)[..., None] + np.array([104, 8, 10.]) * v[..., None]
    hem = np.clip((f(20, 41) - .28) * 5, 0, 1) * np.clip((r - .42) * 5, 0, 1); c = c * (1 - .8 * hem)[..., None] + np.array([88, 4, 6.]) * (.8 * hem)[..., None]      # sangue pisado
    fio = .5 + .5 * np.sin(a * 70 + f(9, 5) * 6) * (.5 + .5 * f(14, 6))
    iris = np.array([186, 176, 150.]) * (.22 + .85 * fio * np.clip((r - .12) * 2.6, .12, 1))[..., None] + np.array([90, 10, 4.]) * np.clip(1 - np.abs(r - .20) / .09, 0, 1)[..., None]
    lim = .43 + .022 * f(8, 7) + .012 * np.sin(a * 23)
    m = np.clip((lim - r) / .03, 0, 1)[..., None]; c = c * (1 - m) + iris * m
    c *= (1 - .93 * np.exp(-((r - lim) / .04) ** 2))[..., None]
    torto = f(13, 8) * .035 + f(4, 18) * .012
    pup = np.minimum.reduce([np.hypot((x - px_) / rx, (y - py_) / ry) for px_, py_, rx, ry in ((0, 0, .15, .20), (-.05, -.17, .09, .15), (.06, .18, .085, .14))]) + torto * 4      # tres pupilas que se rasgaram numa so
    risco = np.clip(1 - np.abs(np.sin(a * 5.5 + f(20, 28) * 3)) * 9, 0, 1) * (r < lim * .92) * (r > .1)
    pup = np.clip((1.02 - pup) / .08, 0, 1); pup = np.maximum(pup, risco * .85)[..., None]; c = c * (1 - pup) + 2 * pup
    c *= np.clip(1.18 - .8 * r ** 3, .16, 1)[..., None]
    g = np.exp(-(((x + .17) / .045) ** 2 + ((y + .20) / .03) ** 2)); c += 130 * g[..., None]
    imagem("fundo_globo", np.clip(c, 0, 255).astype(np.uint8))


def vulto():
    """o corpo comprido que sai do poco, da a volta na lagoa e mergulha de novo: cabeca de osso, bracos finos para tras, espinhos e cauda rasgada"""
    L0, L1, nb = -1500., 1700., 26
    b = campo(9., (-470, -330, L0 - 60), (470, 400, L1 + 60))
    zs = np.array([-1210, -1060, -900, -700, -450, -150, 200, 550, 900, 1200, 1450, 1640.])
    rs = np.array([84, 92, 138, 176, 178, 158, 132, 106, 80, 54, 30, 10.])
    raio = lambda z: np.interp(z, zs, rs)
    b.linha([(0, 0, z) for z in zs], list(rs), 40)
    b.ovo((0, 26, -1255), (104, 84, 165), 50)                                     # cranio e focinho
    b.linha([(0, 22, -1300), (0, 6, -1400), (0, -4, -1490)], [82, 54, 34], 34)
    b.linha([(0, -52, -1150), (0, -112, -1270), (0, -138, -1380), (0, -138, -1470)], [52, 40, 27, 17], 22)    # queixo caido
    for x in (-1, 1):
        b.ovo((x * 72, 88, -1290), (30, 20, 74), 22)                               # osso por cima do olho
        b.ovo((x * 88, 40, -1318), (36, 31, 42), 14, tira=True)
        b.ovo((x * 72, 40, -1312), (23, 23, 25), 3)
        for k in range(9):                                                         # dentes finos, um para cada lado
            z = -1482 + k * 24; w = np.interp(z, [-1490, -1300], [22, 62])
            b.cap((x * w, -12 - k * .8, z), (x * w * 1.02, -58 - (k % 3) * 12, z - 9), 7, 2.5, 4)
            if k < 7: b.cap((x * w * .62, -128, z + 12), (x * w * .72, -88 + (k % 2) * 9, z + 2), 6, 2.5, 4)
        ombro = [(x * 118, -58, -840), (x * 262, -92, -640), (x * 250, -110, -280), (x * 214, -112, -60)]
        b.linha(ombro, [58, 33, 25, 19], 34); b.ovo(ombro[1], (40, 38, 44), 18)
        for k, (u, v) in enumerate(((52, 26), (20, -4), (-16, -20), (-44, 6))):    # dedos soltos na agua
            b.linha([ombro[3], (x * (214 + u), -112 + v, 40), (x * (212 + u * 1.5), -118 + v * 1.8, 150), (x * (206 + u * 1.7), -128 + v * 2.2, 250 - 14 * k)], [15, 13, 10, 3], 9)
    q = np.linspace(-1040, 1500, 44); alto = 105 * np.sin(np.pi * np.clip((q + 1140) / 2800, 0, 1)) ** .7 * (1 + .28 * np.sin(np.arange(44) * 2.4))
    ponta = [v3(0, raio(z) * .9 + a, z + 62) for z, a in zip(q, alto)]
    for i, z in enumerate(q):                                                      # espinhos, com a pele rasgada no meio
        b.cap((0, raio(z) * .72, z - 8), ponta[i], 15, 4, 16)
        if i + 1 < len(q) and i % 7 != 3:
            for t in np.linspace(.12, .62, 5):
                a, c = v3(0, raio(z) * .8, z) * (1 - t) + ponta[i] * t, v3(0, raio(q[i + 1]) * .8, q[i + 1]) * (1 - t) + ponta[i + 1] * t
                b.cap(a, c, 7, 7, 14)
    for k, g in enumerate(np.linspace(-1.15, 1.15, 11)):                           # cauda em leque
        c = 300 * (1 - .35 * (k % 2)); d = v3(0, np.sin(g), np.cos(g)); a = v3(0, 0, 1330 + 14 * k)
        fim = a + d * c; fim[2] = min(fim[2], L1)
        b.cap(a, fim, 12, 5, 16)
        if k:
            for t in np.linspace(.15, .7, 7): b.cap(antes[0] * (1 - t) + antes[1] * t, a * (1 - t) + fim * t, 6.5, 6.5, 12)
        antes = (a, fim)
    sl, p = b.eixo(h.MIN, h.MAX)
    x, y, z = p[..., 0], p[..., 1], p[..., 2]; perto = np.clip(1.4 - np.abs(b.pele) / 24, 0, 1); ang = np.arctan2(np.abs(x), -y)
    costela = np.sin((z + 95 * np.cos(ang)) * 2 * np.pi / 86) * np.clip((ang - .5) * 2, 0, 1) * np.clip((2.7 - ang) * 2, 0, 1) * np.exp(-((z + 430) / 420) ** 4)
    guelra = np.clip(np.sin((z + 40 * np.cos(ang)) * 2 * np.pi / 40), 0, 1) ** 3 * np.exp(-((z + 1010) / 80) ** 4) * np.exp(-((ang - 1.5) / .7) ** 4)
    b.pele += ((-costela * 9 + guelra * 17 + ruido(p, 110, 1) * 11 + ruido(p, 38, 2) * 6) * perto).astype(np.float32)
    P, F, UV, parte = abrir([b.pele], [17000])

    def tinta(q, k, n):
        c = carne(q, (128, 136, 124), (42, 52, 50), (34, 40, 46), 1.7)
        c = c * np.clip(.80 - q[:, 1] / 420, .42, 1.25)[:, None]                  # costas escuras, barriga clara
        osso = np.clip((-1080 - q[:, 2]) / 160, 0, 1); c = c * (1 - .5 * osso)[:, None] + np.array([166, 162, 142.]) * (.5 * osso * (.75 + .25 * ruido(q, 30, 5)))[:, None]
        for x in (-1, 1):
            m = np.clip((27 - np.linalg.norm(q - (x * 72, 40, -1312), axis=1)) / 3, 0, 1); c = c * (1 - m)[:, None] + 235. * m[:, None]
            f = np.exp(-(np.linalg.norm(q - (x * 84, 40, -1318), axis=1) / 46) ** 4) * (1 - m); c = c * (1 - .75 * f)[:, None]
        boca = np.exp(-((q[:, 1] + 78) / 40) ** 2) * np.clip((-1120 - q[:, 2]) / 60, 0, 1) * (np.abs(q[:, 0]) < 40); return c * (1 - .7 * boca)[:, None]
    img, N = pele(P, F, UV, parte, [b.pele], tinta, 2048)
    passo = (L1 - L0) / nb
    ossos = [(f"v{i}", i - 1, (0, 0, L0 + passo * (i + .5)), (0, 0, L0 + passo * (i + 1.5))) for i in range(nb)]
    t = np.clip((P[:, 2] - L0) / passo - .5, 0, nb - 1.001); o0 = t.astype(int)
    imagem("fundo_vulto", img); grava("fundo_vulto", ossos, P, F, UV, N, o0, np.minimum(o0 + 1, nb - 1), t - o0)


def carro():
    """caminhonete velha, azul desbotada: lataria, quatro rodas, a porta de quem dirige e as lampadas (que brilham)"""
    b = campo(1.9, (-112, -4, -282), (112, 190, 282))
    f3 = lambda *a: np.array(a, np.float32)
    def caixa(c, m, r, k=2., onde=None, tira=False):
        c, m = f3(*c), f3(*m)
        def f(p):
            q = np.abs(p - c) - (m - r)
            return np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - r
        (onde or b).poe(f, c - m, c + m, k, tira=tira)
    def roda_(x, z, r, m, k=2., onde=None, tira=False):                       # cilindro deitado, com a quina redonda
        def f(p):
            q = np.stack([np.hypot(p[..., 1] - 37, p[..., 2] - z) - r + 4, np.abs(p[..., 0] - x) - m + 4], -1)
            return np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - 4
        (onde or b).poe(f, f3(x - m, 37 - r, z - r), f3(x + m, 37 + r, z + r), k, tira=tira)
    EIXO = (-158, 150)
    caixa((0, 70, 0), (91, 26, 246), 12)
    caixa((0, 97, -160), (84, 15, 84), 13, 12)
    for x in (-1, 1): caixa((x * 78, 92, -160), (14, 15, 84), 11, 6)            # para-lamas
    caixa((0, 99, 148), (90, 19, 98), 7, 5)
    def cabine(p):
        x, y, z = np.abs(p[..., 0]), p[..., 1], p[..., 2]
        q = np.stack([x - 80 + (y - 100) * .15, (-88 + (y - 100) * .60 - z) * .86, (z - 42 + (y - 100) * .10), y - 172, 92 - y], -1)
        return np.linalg.norm(np.maximum(q + 9, 0), axis=-1) + np.minimum((q + 9).max(-1), 0) - 9
    b.poe(cabine, f3(-84, 88, -92), f3(84, 176, 46), 7)
    caixa((0, 118, 148), (79, 30, 88), 4, 3, tira=True)                         # caçamba
    for z in EIXO:
        for x in (-1, 1):
            roda_(x * 88, z, 53, 13, 5)
            roda_(x * 84, z, 46, 34, 3, tira=True)
    caixa((0, 112, -164), (44, 5, 76), 4, 7)                                    # o vinco do capo
    caixa((0, 83, -251), (79, 14, 10), 5, 2, tira=True)                          # o vao da grade e dos farois
    m = Barro(); m.pele[:] = 900                                                 # o que e cromado: grade, aros, para-choques
    for z in (-1, 1):
        caixa((0, 53, z * 259), (88, 9, 5), 4, 2, m)
        for x in (-1, 1):
            m.linha([(x * 84, 53, z * 259), (x * 93, 53, z * 254), (x * 95, 53, z * 236)], 7, 3)
            caixa((x * 38, 56, z * 264), (4.5, 13, 5), 4, 1.5, m)
        caixa((0, 53, z * 264), (22, 8, 2.5), 1.5, 1, m)                         # a placa
    m.linha([(-80, 68, -247), (80, 68, -247), (80, 98, -247), (-80, 98, -247), (-80, 68, -247)], 3, 1)
    for i in range(4): m.cap((-46, 74 + i * 6, -245), (46, 74 + i * 6, -245), 1.9, k=.5)
    caixa((0, 83, -246), (3.5, 14, 3.5), 2, 1, m)
    for x in (-1, 1):
        caixa((x * 47, 83, -246), (2.2, 14, 3), 1.5, 1, m)
        m.poe(lambda p, x=x: np.hypot(np.hypot(p[..., 0] - x * 64, p[..., 1] - 83) - 13, p[..., 2] + 247) - 2.8, f3(x * 64 - 16, 67, -250), f3(x * 64 + 16, 99, -244), 1)
    m.cap((0, 117, -238), (0, 117.5, -110), 1.6, k=.5)
    for x in (-1, 1):
        b.cap((x * 80, 116, -66), (x * 96, 122, -68), 2, k=1); caixa((x * 100, 124, -68), (8, 11, 3), 3, 1)
        pass
    b.cap((-84, 100, 60), (-84, 100, 20), .1, k=.1)
    sl, p = b.eixo(h.MIN, h.MAX)
    b.pele = np.maximum(b.pele, 47 - p[..., 1]).astype(np.float32)               # as abas dos pneus nao descem ate o chao
    PORTA = lambda q, g: np.stack([60 + q[..., 0] + g, -74 - q[..., 2] + g, q[..., 2] - 20 + g, 56 - q[..., 1] + g, q[..., 1] - 165 + g], -1).max(-1)
    porta = np.maximum(b.pele, PORTA(p, 1.3)); corpo = np.maximum(b.pele, -PORTA(p, -1.)); corpo = np.maximum(corpo, -np.maximum(b.pele + 6, np.stack([20 + p[..., 0], -66 - p[..., 2], p[..., 2] - 14, 62 - p[..., 1], p[..., 1] - 158], -1).max(-1)))
    porta = np.maximum(porta, -(b.pele + 9))
    campos = [corpo.astype(np.float32), porta.astype(np.float32)]
    for x in (-1, 1):
        for z in EIXO:
            c = Barro(); c.pele[:] = 900
            roda_(x * 80, z, 37, 12, 1, c); roda_(x * 92, z, 22, 7, 2, c, True); c.ovo((x * 86, 37, z), (6, 9, 9), 3)
            for a in np.arange(6) * np.pi / 3: c.ovo((x * 87, 37 + 15 * np.sin(a), z + 15 * np.cos(a)), (2, 2.4, 2.4), .5)
            campos.append(c.pele)
    l = Barro(); l.pele[:] = 900
    for x in (-1, 1):
        l.ovo((x * 64, 83, -243), (12, 12, 7), 1)
        caixa((x * 84, 96, 246), (6, 13, 4), 3, 1, l)
    campos += [l.pele, m.pele]
    P, F, UV, parte = abrir(campos, [11000, 1500, 700, 700, 700, 700, 600, 6000])
    vidro = lambda q: (q[:, 1] > 108) & (q[:, 1] < 160)

    def tinta(q, k, n):
        r1, r2, r3 = ruido(q, 60, 1) * .5 + .5, ruido(q, 17, 2) * .5 + .5, ruido(q, 5, 3) * .5 + .5
        x, y, z = np.abs(q[:, 0]), q[:, 1], q[:, 2]
        c = np.array([62, 86, 98.]) * (.78 + .28 * r1 + .12 * r3)[:, None]
        def mistura(m, cor):
            nonlocal c
            m = np.clip(m, 0, 1)[:, None]; c = c * (1 - m) + np.asarray(cor, float) * m
        mistura(np.exp(-((y - 84) / 7) ** 2) * (x > 84) * .8, (168, 162, 144))  # faixa clara
        fer = np.clip((r2 * .6 + r1 * .5 + np.clip((66 - y) / 60, 0, 1) * .45 - .72) * 6, 0, 1); mistura(fer, np.array([92, 48, 24.]) * 1)
        mistura(np.clip((62 - y) / 34, 0, 1) * (.35 + .6 * r2), (74, 62, 46))    # barro
        mistura((z < -238) & (x < 79) & (y > 69) & (y < 97), (16, 16, 17)); mistura((z < -90) & (z > -243) & (y > 100) & (np.abs(x - 63) < 1.1), (12, 14, 16))
        lado, fr, tr = (np.abs(n[:, 0]) > .7), n[:, 2] < -.35, (n[:, 2] > .7) & (z < 60)
        ja = vidro(q) & (z > -92) & (z < 50)
        jl = ja & lado & (z > -58 + (y - 108) * .55) & (z < 30) & (np.abs(z - 24) > 0) ; jf = ja & fr & (x < 70 - (y - 100) * .13); jt = ja & tr & (x < 62)
        refl = np.clip(.4 + .6 * np.sin((q[:, 0] + z) * .045 + y * .06), 0, 1) ** 3
        beira = lambda m: m
        for m in (jl, jf, jt): mistura(m, (10, 13, 15)); mistura(m * refl * .35, (58, 70, 78))
        mistura((np.abs(z + 74) < 1.3) * (x > 74) * (y < 166) * (y > 56) + (np.abs(z - 20) < 1.3) * (x > 74) * (y < 166) * (y > 56), (8, 8, 8))
        mistura((x > 84) & (np.abs(y - 100) < 2.2) & (z > 2) & (z < 15), (150, 150, 146))                        # maçaneta
        mistura((k == 0) & (q[:, 0] < -8) & (q[:, 0] > -79) & (z > -72) & (z < 18) & (y > 58) & (y < 163) & (np.abs(n[:, 2]) + np.abs(n[:, 0]) > .5) & (n[:, 2] > -.9), (9, 9, 10))
        mistura((k == 0) & (y > 80) & (x < 80) & (z > 58) & (n[:, 1] > .6) & (y < 100), (70, 58, 46))
        rd = (k > 1) & (k < 6); zz = np.where(z < 0, z + 158, z - 150); raio = np.hypot(y - 37, zz)
        pneu = np.array([24, 23, 22.]) * (.8 + .3 * r3)[:, None] + np.array([30, 24, 16.]) * r2[:, None]; aro = np.array([132, 130, 122.]) * (.6 + .4 * r2)[:, None]
        c = np.where(rd[:, None], np.where((raio < 23)[:, None], aro, pneu), c)
        c = np.where((k == 6)[:, None], np.where((z < 0)[:, None], [255, 236, 190.], [200, 22, 14.]), c)
        cromo = np.array([176, 178, 176.]) * (.72 + .3 * r1 + .1 * r3)[:, None]; cromo = cromo * (1 - .55 * np.clip((r2 - .66) * 6, 0, 1))[:, None] + np.array([96, 52, 26.]) * (.55 * np.clip((r2 - .66) * 6, 0, 1))[:, None]
        placa = (x < 20.5) & (np.abs(y - 53) < 6.8) & (np.abs(z) > 265)
        letra = placa & (x < 17) & (np.abs(y - 52) < 4) & (np.mod(q[:, 0] + 18, 5.2) > 1.3) & ((np.abs(np.mod(y * 1.7 + np.floor((q[:, 0] + 18) / 5.2) * 2.3, 4.4) - 2) < 1.2) | (np.mod(q[:, 0] + 18, 5.2) < 2.6))
        cromo[placa] = (198, 194, 176); cromo[letra] = (26, 34, 58)
        cromo[(np.abs(x - 64) < 9) & (np.abs(y - 53) < 4) & (z < -262)] = (232, 206, 150)
        return np.where((k == 7)[:, None], cromo, c)
    img, N = pele(P, F, UV, parte, campos, tinta, 2048)
    ordem = np.argsort(parte[F[:, 0]] == 6, kind="stable"); F, UV = F[ordem], UV[ordem]
    ossos = [("corpo", -1, (0, 60, 0), (0, 60, 100)), ("porta", 0, (-86, 100, -74), (-86, 100, 20))] + [(f"roda{i}", 0, (x * 80, 37, z), (x * 100, 37, z)) for i, (x, z) in enumerate((x, z) for x in (-1, 1) for z in EIXO)]
    o = np.where(parte >= 6, 0, parte)
    img = np.asarray(img); imagem("carro", img, 256); grava("carro", ossos, P, F, UV, N, o, o, np.zeros(len(P)), acesas=int((parte[F[:, 0]] == 6).sum()))


if __name__ == "__main__":
    if "--reduzir" in sys.argv: reduzir()
    else:
        for n in sys.argv[1:] or ("mao", "olho", "vulto"): globals()[n]()
