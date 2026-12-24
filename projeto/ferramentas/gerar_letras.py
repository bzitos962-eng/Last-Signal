"""A letra do celular: Inter (SIL Open Font License 1.1), de woff2 para ttf, que e o que o jogo le.
Uso: python gerar_letras.py pasta_com_inter-400.woff2_e_inter-600.woff2   (precisa do node, que sabe abrir brotli)"""
import json, pathlib, subprocess, sys, types
b = types.ModuleType("brotli")
b.decompress = lambda d: subprocess.run(["node", "-e", "const c=[];process.stdin.on('data',x=>c.push(x)).on('end',()=>process.stdout.write(require('zlib').brotliDecompressSync(Buffer.concat(c))))"], input=d, capture_output=True, check=True).stdout
b.error = Exception
b.Decompressor = type("Decompressor", (), {"process": lambda s, d, **k: b.decompress(d), "is_finished": lambda s: True, "can_accept_more_data": lambda s: False})
sys.modules["brotli"] = b
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
F = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/lastsignal/font"
F.mkdir(parents=True, exist_ok=True)
for peso, nomes in (("400", ("celular",)), ("600", ("celular_forte", "celular_grande"))):
    f = TTFont(pathlib.Path(sys.argv[1]) / f"inter-{peso}.woff2"); f.flavor = None; f = instancer.instantiateVariableFont(f, {e.axisTag: int(peso) if e.axisTag == 'wght' else e.defaultValue for e in f['fvar'].axes}) if 'fvar' in f else f; f.save(F / f"inter_{peso}.ttf")
    m = f.getBestCmap(); print(peso, len(m), "letras; faltam:", [c for c in "áàâãçéêíóôõúÁÃÇÉÓ…‹✓–'\"" if ord(c) not in m])
    for n in nomes:
        (F / f"{n}.json").write_text(json.dumps({"providers": [{"type": "ttf", "file": f"lastsignal:inter_{peso}.ttf", "size": 14, "oversample": 6 if "grande" in n else 2.5}, {"type": "reference", "id": "minecraft:default"}]}, indent=1))
(F / "licenca_inter.txt").write_text("Inter, Copyright 2016 The Inter Project Authors (https://github.com/rsms/inter)\nSIL Open Font License, Version 1.1: https://openfontlicense.org\n")
