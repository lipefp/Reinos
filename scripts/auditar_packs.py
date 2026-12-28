#!/usr/bin/env python3
"""Compara o pack do Reinos com o do Mundo. Só lê; não altera nenhum dos dois. Uso: python scripts/auditar_packs.py [--lista]"""
import collections, json, re, sys, zipfile
from pathlib import Path
R = Path(__file__).resolve().parents[1]
abrir = lambda p: {i.filename: (z.read(i), i.compress_size) for z in [zipfile.ZipFile(R / p)] for i in z.infolist() if not i.is_dir()}
a, b = abrir('src/main/resources/REINOS-pack.zip'), abrir('mundo/src/main/resources/mundo-pack.zip')
comuns = sorted(a.keys() & b.keys()); dif = [n for n in comuns if a[n][0] != b[n][0]]
def tipo(n):
    p = n.split('/'); return '/'.join(p[1:4]) if len(p) > 4 else '/'.join(p[:3])
print(f'Reinos {len(a)} arquivos, Mundo {len(b)}, comuns {len(comuns)}: {len(comuns) - len(dif)} iguais e {len(dif)} diferentes; {sum(len(a[n][0]) for n in comuns)} bytes, {sum(a[n][1] for n in comuns)} no zip')
t, d = collections.Counter(map(tipo, comuns)), collections.Counter(map(tipo, dif))
for k, v in t.most_common(): print(f'  {k}: {v}, diferentes {d[k]}')
def refs(n, b):
    """Arquivos que um JSON do pack cita."""
    if not n.endswith(('.json', '.mcmeta')): return set()
    achou = set()
    for ns, c in re.findall(r'"([a-z0-9_.-]+):([a-z0-9_./-]+)"', b.decode('utf-8', 'ignore')):
        for pasta, ext in (('models', '.json'), ('textures', '.png'), ('textures', ''), ('items', '.json'), ('equipment', '.json')): achou.add(f'assets/{ns}/{pasta}/{c}{ext}')
        for camada in ('humanoid', 'humanoid_leggings'): achou.add(f'assets/{ns}/textures/entity/equipment/{camada}/{c}.png')
    return achou
c = set(comuns); quem = {n: refs(n, v[0]) & c for n, v in a.items() if n not in c}; quem = {n: r for n, r in quem.items() if r}
print(f'{len(quem)} arquivos só do Reinos citam {len(set().union(*quem.values()) if quem else ())} dos comuns')
for n, r in list(quem.items())[:8]: print('  ', n, '->', sorted(r)[:2])
if '--lista' in sys.argv:
    for n in comuns: print('diferente' if n in set(dif) else 'igual    ', n)
