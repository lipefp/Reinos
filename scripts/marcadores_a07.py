#!/usr/bin/env python3
"""Coloca os marcadores e as placas da A07 no resource pack, sem mexer no que já existe.

  python scripts/marcadores_a07.py --saida /tmp/candidato.zip
  python scripts/marcadores_a07.py --aplicar      # grava em src/main/resources

Rode por último: depois de aplicar_renaissance.py e interface_a06.py. O mesmo conteúdo gera sempre o mesmo arquivo.
"""
import argparse, hashlib, json, zipfile
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[1]
PACK = RAIZ / 'src/main/resources/REINOS-pack.zip'
ARTE = RAIZ / 'arte/renaissance/A07/marcadores'
ATRIL = 'assets/minecraft/items/lectern.json'  # só o item; o bloco do jogo não muda
MEUS = (ATRIL, *(f'assets/reinos/{p}/' for p in ('items/huts', 'items/placas', 'models/item/huts', 'models/item/placas', 'textures/item/huts', 'textures/item/placas')))
FUNCOES = ('sede', 'residencia', 'lenhador', 'armazem', 'construtor')
js = lambda o: json.dumps(o, separators=(',', ':')).encode()
modelo = lambda m: {'type': 'minecraft:model', 'model': f'reinos:item/{m}'}

def arquivos():
    novo = {}
    for f in json.loads((ARTE / 'manifest.json').read_text('utf-8'))['pecas']:
        if f['uso'] != 'pack': continue
        assert f['ok'], f['id']
        pasta, nome = f['id'].removeprefix('reinos:').split('/')
        novo[f'assets/reinos/models/item/{pasta}/{nome}.json'] = js(json.loads((ARTE / f'models/{nome}.json').read_text('utf-8')))
        novo[f'assets/reinos/textures/item/{pasta}/{nome}.png'] = (ARTE / f'textures/{nome}.png').read_bytes()
        if pasta == 'placas':
            novo[f'assets/reinos/items/placas/{nome}.json'] = js({'model': modelo(f'placas/{nome}')}); continue
        gui = f'hut_{f["tipo"]}_gui'
        novo[f'assets/reinos/textures/item/huts/{gui}.png'] = (ARTE / f'icons/hut_{f["tipo"]}.png').read_bytes()
        novo[f'assets/reinos/models/item/huts/{gui}.json'] = js({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'reinos:item/huts/{gui}'}})
        item = js({'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui'], 'model': modelo(f'huts/{gui}')}], 'fallback': modelo(f'huts/{nome}')}})
        novo[f'assets/reinos/items/huts/{nome}.json'] = item
        if f['nivel'] == 1: novo[f'assets/reinos/items/huts/hut_{f["tipo"]}.json'] = item  # identificador já reservado em docs/RENAISSANCE_HUTS.md
    # Contrato do PR #61: os marcadores fabricáveis são atris com custom_model_data.strings[0] = reinos:marcador_<função>.
    novo[ATRIL] = js({'model': {'type': 'minecraft:select', 'property': 'minecraft:custom_model_data', 'index': 0,
        'cases': [{'when': f'reinos:marcador_{t}', 'model': json.loads(novo[f'assets/reinos/items/huts/hut_{t}.json'])['model']} for t in FUNCOES],
        'fallback': {'type': 'minecraft:model', 'model': 'minecraft:block/lectern'}}})
    return novo

def conferir(antes, depois, novo):
    with zipfile.ZipFile(antes) as a, zipfile.ZipFile(depois) as d:
        assert d.testzip() is None and len(d.namelist()) == len(set(d.namelist())), 'zip ruim'
        velhos = {n for n in a.namelist() if not n.endswith('/') and not n.startswith(MEUS)}
        assert set(d.namelist()) == velhos | novo.keys(), 'faltou ou sobrou arquivo'
        assert all(a.read(n) == d.read(n) for n in velhos), 'arquivo existente mudou'
        for n, b in novo.items():  # toda referência existe
            for r in __import__('re').findall(rb'"(reinos:item/[^"]+)"', b):
                r = r.decode().removeprefix('reinos:')
                assert f'assets/reinos/models/{r}.json' in novo or f'assets/reinos/textures/{r}.png' in novo, f'{n} -> {r}'
    return len(velhos)

def main():
    a = argparse.ArgumentParser(); g = a.add_mutually_exclusive_group(required=True)
    g.add_argument('--saida', type=Path); g.add_argument('--aplicar', action='store_true'); a = a.parse_args()
    novo = arquivos(); destino = PACK.with_suffix('.tmp') if a.aplicar else a.saida
    with zipfile.ZipFile(PACK) as z: antigos = [(i, z.read(i)) for i in z.infolist() if not i.is_dir() and not i.filename.startswith(MEUS)]
    with zipfile.ZipFile(destino, 'w', zipfile.ZIP_DEFLATED) as z:
        for i, b in antigos: z.writestr(i, b)
        for n, b in sorted(novo.items()):
            i = zipfile.ZipInfo(n, (2026, 12, 28, 0, 0, 0)); i.compress_type = zipfile.ZIP_DEFLATED; i.external_attr = 0o644 << 16; z.writestr(i, b)
    total = conferir(PACK, destino, novo)
    if a.aplicar: destino.replace(PACK); destino = PACK
    print(f'{destino}: {total} arquivos preservados, {len(novo)} da A07, {destino.stat().st_size} bytes\nSHA-1', hashlib.sha1(destino.read_bytes()).hexdigest())

if __name__ == '__main__': main()
