#!/usr/bin/env python3
"""Coloca a decoração A07 no ReinosMundo: catálogo e pack. Só acrescenta; nada que existe muda.

  python scripts/decoracao_a07.py --aplicar

Rode depois de mundo/ferramentas/gerar.py e de aplicar_renaissance.py, que recriam o pack do Mundo. O mesmo conteúdo gera sempre os mesmos arquivos.
"""
import hashlib, json, sys, zipfile
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[1]
PACK = RAIZ / 'mundo/src/main/resources/mundo-pack.zip'
CATALOGO = RAIZ / 'mundo/src/main/resources/catalogo.json'
ARTE = RAIZ / 'arte/renaissance/A07/decoracao'
BASE = {'placa': 'OAK_SIGN', 'caixote': 'BARREL', 'bandeira': 'WHITE_BANNER', 'brasao': 'SHIELD'}
js = lambda o: json.dumps(o, separators=(',', ':')).encode()

def main():
    if sys.argv[1:] != ['--aplicar']: raise SystemExit(__doc__)
    pecas = json.loads((ARTE / 'manifest.json').read_text('utf-8'))['pecas']; novo = {}; P = 'assets/reinos_mundo'
    texto = CATALOGO.read_text('utf-8'); cat = json.loads(texto); antes = {k: v for k, v in cat['itens'].items() if v.get('colecao') != 'A07'}; itens = dict(antes)
    for f in pecas:
        assert f['ok'] and f['id'] not in antes, f['id']; k = f['id']
        itens[k] = {'nome': f['nome'], 'tipo': 'movel', 'base': BASE[f['tipo']], 'modelo': k, 'colecao': 'A07', **({'teto': True} if f['teto'] else {})}
        novo[f'{P}/models/movel/{k}.json'] = js(json.loads((ARTE / f'models/{k}.json').read_text('utf-8')))
        novo[f'{P}/textures/movel/{k}.png'] = (ARTE / f'textures/{k}.png').read_bytes()
        novo[f'{P}/textures/movel/{k}_gui.png'] = (ARTE / f'icons/{k}.png').read_bytes()
        novo[f'{P}/models/movel/{k}_gui.json'] = js({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'reinos_mundo:movel/{k}_gui'}})
        m = lambda x: {'type': 'minecraft:model', 'model': f'reinos_mundo:movel/{x}'}
        item = js({'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui'], 'model': m(k + '_gui')}], 'fallback': m(k)}})
        for n in (k, f'movel/{k}', f'movel_{k}'): novo[f'{P}/items/{n}.json'] = item  # os três nomes que o Mundo já usa
    with zipfile.ZipFile(PACK) as z: velhos = [(i, z.read(i)) for i in z.infolist() if not i.is_dir() and i.filename not in novo]
    tmp = PACK.with_suffix('.tmp')
    with zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED) as z:
        for i, b in velhos: z.writestr(i, b)
        for n, b in sorted(novo.items()):
            i = zipfile.ZipInfo(n, (2026, 12, 28, 0, 0, 0)); i.compress_type = zipfile.ZIP_DEFLATED; i.external_attr = 0o644 << 16; z.writestr(i, b)
    with zipfile.ZipFile(tmp) as d:
        assert d.testzip() is None and set(d.namelist()) == {i.filename for i, _ in velhos} | novo.keys() and all(d.read(i.filename) == b for i, b in velhos)
    tmp.replace(PACK); cat['itens'] = itens
    CATALOGO.write_text(json.dumps(cat, ensure_ascii=False, indent=2) + ('\n' if texto.endswith('\n') else ''), 'utf-8')
    print(f'{len(velhos)} arquivos preservados, {len(novo)} da A07, {PACK.stat().st_size} bytes, {len(pecas)} peças\nSHA-1', hashlib.sha1(PACK.read_bytes()).hexdigest())

if __name__ == '__main__': main()
