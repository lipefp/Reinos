#!/usr/bin/env python3
"""Coloca os sons da A07 no pack do Reinos.

  python scripts/sons_a07.py --aplicar

Rode depois de interface_a06.py. Só acrescenta arquivos, e o mesmo conteúdo gera sempre o mesmo pack.
As legendas ficam em reinos_sons/lang para não mexer nos idiomas que já existem.
"""
import hashlib, json, sys, zipfile
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[1]
PACK = RAIZ / 'src/main/resources/REINOS-pack.zip'
ARTE = RAIZ / 'arte/renaissance/A07/sons'
MEUS = ('assets/reinos_sons/',)

def main():
    if sys.argv[1:] != ['--aplicar']: raise SystemExit(__doc__)
    sons = json.loads((ARTE / 'manifest.json').read_text('utf-8'))['sons']
    novo = {f'assets/reinos_sons/sounds/{a}.ogg': (ARTE / f'{a}.ogg').read_bytes() for s in sons.values() for a in s['arquivos']}
    novo['assets/reinos_sons/sounds.json'] = json.dumps({n: {'subtitle': f'reinos_sons.{n}', 'sounds': [f'reinos_sons:{a}' for a in s['arquivos']]} for n, s in sons.items()}, indent=1).encode()
    legendas = json.dumps({f'reinos_sons.{n}': s['legenda'] for n, s in sons.items()}, ensure_ascii=False, indent=1).encode()
    for lingua in ('pt_br', 'pt_pt', 'en_us', 'es_es'): novo[f'assets/reinos_sons/lang/{lingua}.json'] = legendas
    assert all(b[:4] == b'OggS' for n, b in novo.items() if n.endswith('.ogg'))
    with zipfile.ZipFile(PACK) as z: velhos = [(i, z.read(i)) for i in z.infolist() if not i.is_dir() and not i.filename.startswith(MEUS)]
    tmp = PACK.with_suffix('.tmp')
    with zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED) as z:
        for i, b in velhos: z.writestr(i, b)
        for n, b in sorted(novo.items()):
            i = zipfile.ZipInfo(n, (2026, 12, 28, 0, 0, 0)); i.compress_type = zipfile.ZIP_DEFLATED; i.external_attr = 0o644 << 16; z.writestr(i, b)
    with zipfile.ZipFile(tmp) as d: assert d.testzip() is None and all(d.read(i.filename) == b for i, b in velhos)
    tmp.replace(PACK)
    print(f'{len(velhos)} arquivos preservados, {len(novo)} de som, {PACK.stat().st_size} bytes\nSHA-1', hashlib.sha1(PACK.read_bytes()).hexdigest())

if __name__ == '__main__': main()
