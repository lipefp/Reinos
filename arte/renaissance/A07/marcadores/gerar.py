"""Marcadores e placas A07. Uso: python gerar.py [--previa pasta]
Grava models, textures, sources (.bbmodel), icons e manifest.json, e confere cada modelo. Rodar de novo não muda nada."""
import hashlib, json, sys
from pathlib import Path
import numpy as np
from PIL import Image
import marcadores as M
from reinos_studio import exportar as X, paleta as PL, validar as V

A = Path(__file__).resolve().parent
ICONES = A.parents[2] / 'renaissance-a06/icones'
PLACAS = {'sede': 'coroa', 'residencia': 'casa', 'lenhador': 'machado', 'armazem': 'bau', 'construtor': 'martelo', 'agricultor': 'trigo',
          'minerador': 'picareta', 'pescador': 'peixe', 'ferreiro': 'bigorna', 'guarda': 'escudo', 'mercador': 'moeda'}

NO_ATRIL = {'cantoneira', 'passadeira', 'debrum', 'queda', 'queda_barra', 'brasao_tampo'}


def a07(o): return json.loads(json.dumps(o, ensure_ascii=False).replace('reinos_a02', 'reinos').replace('Renaissance A02', 'Renaissance A07').replace('item/a02', 'item/huts'))


def exibir(m):
    """Mão, chão e moldura. No mundo o plugin usa o modelo sem transformação."""
    lo, hi = m.limites(); c = (lo + hi) / 2; t = lambda s, y=0.0, x=0.0, z=0.0: [round(float(v), 3) for v in ((8 - c[0]) * s + x, (8 - c[1]) * s + y, (8 - c[2]) * s + z)]
    d = {k: {'rotation': [0, 0, 0], 'translation': t(.34, 5, 0, 1), 'scale': [.34] * 3} for k in ('thirdperson_righthand', 'thirdperson_lefthand')}
    d |= {k: {'rotation': [0, 0, 0], 'translation': t(.34, 2.6), 'scale': [.34] * 3} for k in ('firstperson_righthand', 'firstperson_lefthand')}
    s = min(1.0, 15 / max(hi - lo)); g = [round(float(v) * f, 3) for v, f in zip((8 - c) * s, (-1, 1, -1))]
    d['fixed'] = {'rotation': [0, 180, 0], 'translation': g, 'scale': [round(s, 3)] * 3}
    d['ground'] = {'rotation': [0, 0, 0], 'translation': t(.36, 4), 'scale': [.36] * 3}
    return d


def placa(tipo):
    """Tábua de 16 x 16 com o ícone da função em relevo. Cabe numa moldura do jogo, sem sistema novo."""
    m = M.Modelo('placa_' + tipo, nome='Placa: ' + {**M.NOMES, **M.PROPOSTAS}[tipo], raca='reino', familia='placa', raridade='decoracao', semente='placa')
    m.grupo('placa')
    m.caixa('tabua', (0, 0, 7), (16, 16, 8.4), 'carvalho')
    for x in (-1, 15.4): m.caixa('moldura', (x, -1, 6.8), (x + 1.6, 17, 9.2), 'ancestral', sem_id='mv')
    for y in (-1, 15.4): m.caixa('moldura_h', (-.8, y, 6.7), (16.8, y + 1.6, 9.1), 'ancestral', sem_id='mh')
    for x in (3, 12): m.caixa('gancho', (x, 16.6, 7.4), (x + 1, 19, 8.4), 'ferro', sem_id='ga')
    m.fechar()
    im = Image.open(ICONES / f'{PLACAS[tipo]}.png').convert('RGBA')
    e = next(e for e in m.el if e.nome == 'tabua'); f = e.faces['south']['img'].copy(); q = np.array(im); f[q[..., 3] > 0] = q[q[..., 3] > 0]
    e.faces['south']['img'] = f; m._atlas()
    return m


def icone(tipo):
    """16 x 16, nítido em qualquer escala da interface: o símbolo da função sobre uma tabuinha, para não parecer a ferramenta do jogo."""
    q = np.array(Image.open(ICONES / f'{PLACAS[tipo]}.png').convert('RGBA')); b = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            borda = x in (0, 15) or y in (0, 15)
            b[y, x] = PL.RAMPAS['ancestral'][2 if x + y > 15 else 3] if borda else PL.RAMPAS['carvalho'][(1, 2, 1, 1, 2)[(y // 3 + x // 6) % 5]]
    for x, y in ((0, 0), (15, 0), (0, 15), (15, 15)): b[y, x] = 0
    b[q[..., 3] > 0] = q[q[..., 3] > 0]; return b


def salvar(m, pasta):
    d = exibir(m); j = a07(X.mcjson(m, f'reinos:item/{pasta}/{m.id}', d))
    arq = {'models': A / f'models/{m.id}.json', 'textures': A / f'textures/{m.id}.png'}
    X.gravar(arq['models'], j); X.gravar(arq['textures'], X.png(m.tex))
    X.gravar(A / f'sources/{m.id}.bbmodel', a07(X.bbmodel(m, d)))
    v = V.validar(arq['models'], arq['textures'], conexao=False)
    # Cantoneiras e passadeira encostam no atril do jogo, não no mastro. Tudo o mais tem de estar preso ao marcador.
    presos = {**j, 'elements': [e for e in j['elements'] if e['name'] not in NO_ATRIL]}
    solto = V.soltos(presos)
    if solto: v['erros'].append('soltos: ' + ', '.join(solto)); v['ok'] = False
    return {'id': f'reinos:{pasta}/{m.id}', 'nome': m.meta['nome'], 'ok': v['ok'], 'erros': v['erros'], 'elementos': v['elementos'], 'textura': v['textura'], 'coplanares': v['coplanares']}


def main():
    fichas = []
    for tipo in [*M.NOMES, *M.PROPOSTAS]:
        for n in (1, 2, 3, 4, 5) if tipo in M.NOMES else (1,):
            m = M.fazer(tipo, n); fichas.append({**salvar(m, 'huts'), 'tipo': tipo, 'nivel': n, 'uso': 'pack' if tipo in M.NOMES else 'proposta'})
            if n == 1:
                X.gravar(A / f'icons/hut_{tipo}.png', X.png(icone(tipo)))
        fichas.append({**salvar(placa(tipo), 'placas'), 'tipo': tipo, 'uso': 'pack' if tipo in M.NOMES else 'proposta'})
    X.gravar(A / 'manifest.json', {'versao': 'A07', 'origem': 'autoral, REINOS', 'pecas': fichas})
    ruins = [f for f in fichas if not f['ok']]
    print(len(fichas), 'peças,', len(ruins), 'com erro, elementos no máximo', max(f['elementos'] for f in fichas), ', coplanares', sum(f['coplanares'] for f in fichas))
    for f in ruins: print(f['id'], f['erros'])
    if '--previa' in sys.argv: import previa; previa.tudo(Path(sys.argv[sys.argv.index('--previa') + 1]))
    return bool(ruins)


if __name__ == '__main__': sys.exit(main())
