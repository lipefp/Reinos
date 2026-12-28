"""Decoração A07: placas de estabelecimento, caixotes, bandeiras e brasões. Uso: python gerar.py [--previa pasta]

Cada peça é um móvel do ReinosMundo: entra no catálogo e no pack do Mundo por scripts/decoracao_a07.py, sem código novo.
Centro do bloco em x=z=8, chão em y=0, frente para +Z. As placas penduram embaixo de um bloco (teto em y=16)."""
import json, sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
A = Path(__file__).resolve().parent
sys.path.insert(0, str(A.parents[1] / 'A03/equipamentos'))
from base import *  # noqa: E402,F401,F403
from reinos_studio import exportar as X, paleta as PAL, render as R, validar as V  # noqa: E402
ICONES = A.parents[2] / 'renaissance-a06/icones'
ic = lambda n: np.array(Image.open(ICONES / f'{n}.png').convert('RGBA'))

PLACAS = {'taverna': ('Taverna', 'caneca'), 'padaria': ('Padaria', 'pao'), 'biblioteca': ('Biblioteca', 'livro'), 'estabulo': ('Estábulo', 'ferradura'),
          'correio': ('Correio', 'carta'), 'botica': ('Botica', 'frasco'), 'ferraria': ('Ferraria', 'ferro'), 'mercado': ('Mercado', 'moeda')}
CAIXOTES = {'tabuas': 'Caixote', 'reforcado': 'Caixote Reforçado', 'macas': 'Caixote de Maçãs', 'peixes': 'Caixote de Peixes'}
# raça: nome, pano, detalhe, símbolo. As outras 11 raças entram com uma linha cada.
RACAS = {'humano': ('dos Humanos', 'pano_azul', 'ouro', 'coroa'), 'orc': ('dos Orcs', 'pano_verm', 'ferro', 'espadas'), 'elfo': ('dos Elfos', 'folha', 'prata', 'folha'),
         'anao': ('dos Anões', 'pedra', 'bronze', 'martelo'), 'tritao': ('dos Tritões', 'mare', 'perola', 'gota'), 'vampiro': ('dos Vampiros', 'pano_negro', 'sangue', 'morcego'),
         'kitsune': ('dos Kitsunes', 'pano_cru', 'laca', 'chama'), 'fada': ('das Fadas', 'petala', 'ouro', 'estrela'), 'licantropo': ('dos Licantropos', 'pelo', 'osso', 'pata')}


def pintar(m, nome, faces, icone, dy=0):
    """Desenha o ícone 16 x 16 no meio da face, pixel por pixel, na densidade do jogo."""
    e = next(e for e in m.el if e.nome == nome)
    for f in faces:
        im = e.faces[f]['img'].copy(); h, w = im.shape[:2]; q = ic(icone); y0, x0 = (h - 16) // 2 + dy, (w - 16) // 2
        for y in range(16):
            for x in range(16):
                if q[y, x, 3] and 0 <= y + y0 < h and 0 <= x + x0 < w: im[y + y0, x + x0] = q[y, x]
        e.faces[f]['img'] = im
    m._atlas(); return m


def placa(k):
    m = Modelo('placa_' + k, nome='Placa de ' + PLACAS[k][0], raca='mundo', familia='movel', raridade='decoracao', semente='placa'); m.grupo('placa')
    m.caixa('trave', (-1, 14.4, 7), (17, 16, 9), 'ferro')
    for x in (2, 13): m.caixa('elo', (x, 11.6, 7.6), (x + 1, 14.6, 8.4), 'ferro:metal@3', sem_id='el')
    m.caixa('tabua', (0, -6, 7.2), (16, 10.4, 8.8), 'carvalho')
    for y in (-7.2, 10.2): m.caixa('moldura', (-1, y, 6.8), (17, y + 1.6, 9.2), 'ancestral', sem_id='mo')
    for x in (-1.2, 15.6): m.caixa('moldura_v', (x, -7, 6.7), (x + 1.6, 11.4, 9.3), 'ancestral', sem_id='mv')
    m.fechar(); return pintar(m, 'tabua', ('south', 'north'), PLACAS[k][1])


def caixote(k):
    m = Modelo('caixote_' + k, nome=CAIXOTES[k], raca='mundo', familia='movel', raridade='decoracao', semente='caixote'); m.grupo('caixote')
    aberto = k in ('macas', 'peixes'); h = 9 if aberto else 13
    m.caixa('fundo', (2, 0, 2), (14, 1.4, 14), 'ancestral')
    n = 2 if aberto else 3
    for i in range(n):
        y = .6 + i * (h / n)
        for z in (1, 13.6): m.caixa('ripa', (1, y, z), (15, y + h / n - .8, z + 1.4), 'carvalho', sem_id=f'rp{i}')
        for x in (1, 13.6): m.caixa('ripa_l', (x, y + .02, 1.2), (x + 1.4, y + h / n - .82, 14.8), 'carvalho', sem_id=f'rl{i}')
    for x in (.4, 13):
        for z in (.4, 13): m.caixa('canto', (x, 0, z), (x + 2.6, h + .4, z + 2.6), 'ferro' if k == 'reforcado' else 'ancestral', sem_id='cn')
    if not aberto:
        m.caixa('miolo', (2, 1, 2), (14, h + .2, 14), 'ancestral:madeira@1.6')
        for i in range(3): m.caixa('tampa', (.8 + i * 4.9, h, .8), (5.4 + i * 4.9, h + 1.4, 15.2), 'carvalho:madeira@' + ('3.2', '2.7', '3')[i], sem_id=f'tp{i}')
    if k == 'reforcado':
        m.caixa('cinta', (.2, 5.4, .2), (15.8, 7, 15.8), 'ferro:metal@2.4'); m.caixa('fecho', (6.6, 4.4, 15), (9.4, 8, 16.4), 'latao')
    if k == 'macas':
        m.caixa('leito', (2, 1, 2), (14, 7, 14), 'linho:cinta@2')
        for i, (x, z) in enumerate(((4, 4), (8, 3.6), (12, 4.2), (3.8, 8), (8.2, 8), (12, 8.2), (4.2, 12), (8, 12.2), (12, 12))):
            y = 8 + (.9 if i % 2 else 0); m.cx('maca', (x, y, z), (3.6, 3.2, 3.6), 'pano_verm:gema@' + ('3', '2.6', '3.3')[i % 3], sem_id=f'mc{i % 3}'); m.cx('cabinho', (x, y + 2, z), (.8, 1, .8), 'couro', sem_id='cb')
    if k == 'peixes':
        m.caixa('gelo', (2, 1, 2), (14, 7.4, 14), 'prata:chapado@4')
        for i, (x, z, a, c) in enumerate(((5.4, 5, 12, 'mare'), (10.6, 7.6, -14, 'agua'), (6, 11, 8, 'coral'))):
            with m.giro(0, a, 0, em=(x, 8, z)):
                m.caixa('peixe', (x - 3.4, 7, z - 1.2), (x + 2.4, 9.2, z + 1.2), c + ':chapado@3', sem_id=f'px{i}'); m.caixa('cauda', (x + 2.2, 6.8, z - .9), (x + 4, 9.6, z + .9), c + ':chapado@2', sem_id=f'cd{i}'); m.caixa('olho', (x - 2.8, 8.2, z - 1.4), (x - 1.8, 9, z + 1.4), 'vazio', sem_id='ol')
    m.fechar(); return m


def bandeira(k):
    n, pano, det, sim = RACAS[k]
    m = Modelo('bandeira_' + k, nome='Bandeira ' + n, raca=k, familia='movel', raridade='decoracao', semente='bandeira'); m.grupo('bandeira')
    m.caixa('pe', (4, 0, 4), (12, 1.6, 12), 'ancestral'); m.caixa('pe2', (5.6, 1.4, 5.6), (10.4, 3, 10.4), 'ancestral:madeira@3.4')
    m.caixa('mastro', (7.2, 2.6, 7.2), (8.8, 29, 8.8), 'ancestral'); m.caixa('travessa', (-2, 27, 7.4), (18, 28.6, 9), 'carvalho'); m.losango('ponta', (8, 30, 8), 2.2, 2, det + ':chapado@4')
    for x in (-2.6, 17): m.caixa('ponteira', (x, 26.6, 7), (x + 1.6, 29, 9.4), det, sem_id='pt')
    m.caixa('pano', (-1, 7, 9), (17, 27.4, 9.8), pano + ':chapado@2.6'); m.caixa('barra', (-1, 6, 8.9), (17, 7.4, 9.9), det + ':chapado@3')
    for x in (-1, 5, 11): m.caixa('franja', (x, 3.4, 9), (x + 6, 6.2, 9.8), pano + ':chapado@' + ('2', '3', '2')[(x + 1) // 6], sem_id=f'fj{x}')
    m.fechar(); return pintar(m, 'pano', ('south', 'north'), sim)


def brasao(k):
    n, pano, det, sim = RACAS[k]
    m = Modelo('brasao_' + k, nome='Brasão ' + n, raca=k, familia='movel', raridade='decoracao', semente='brasao'); m.grupo('brasao')
    for x in (2, 12): m.caixa('pe', (x, 0, 4), (x + 2, 1.6, 12), 'ancestral', sem_id='pe'); m.caixa('montante', (x + .3, 1.4, 6.4), (x + 1.7, 9, 7.8), 'ancestral', sem_id='mt')
    m.caixa('trava', (2, 3, 6.6), (14, 4.4, 7.6), 'carvalho')
    m.caixa('campo', (-1, 6, 8), (17, 23, 9.4), pano + ':chapado@2.6'); m.caixa('campo2', (2, 3.6, 8.1), (14, 6.2, 9.3), pano + ':chapado@2'); m.caixa('campo3', (5.4, 1.8, 8.2), (10.6, 3.8, 9.2), pano + ':chapado@2')
    m.caixa('orla_topo', (-2, 22.6, 7.6), (18, 24.2, 9.9), det)
    for x in (-2, 16.6): m.caixa('orla', (x, 6, 7.6), (x + 1.4, 22.8, 9.9), det, sem_id='or')
    for l in (-1, 1): m.caixa('orla2', (8 + l * 8 - 2, 4.6, 7.7), (8 + l * 8 + 1 - (l > 0), 6.2, 9.8), det, sem_id='o2'); m.caixa('orla3', (8 + l * 4.4 - 2, 2.6, 7.7), (8 + l * 4.4 + 2, 4, 9.8), det, sem_id='o3')
    m.caixa('orla_ponta', (5.4, .9, 7.7), (10.6, 2.2, 9.8), det)
    m.fechar(); return pintar(m, 'campo', ('south',), sim)


def icone_item(m, k, tipo):
    """Ícone de inventário 16 x 16."""
    b = np.zeros((16, 16, 4), np.uint8); P = lambda r, i: PAL.RAMPAS[r][i]
    if tipo == 'caixote':
        b[2:15, 1:15] = P('carvalho', 3); b[2:15, [1, 14]] = b[[2, 14], 1:15] = P('ancestral', 1)
        for y in (6, 10): b[y, 2:14] = P('carvalho', 1)
        if k == 'reforcado': b[8, 1:15] = P('ferro', 3); b[7:10, 7:9] = P('latao', 3)
        if k in ('macas', 'peixes'):
            for x in (2, 6, 10): b[1:5, x:x + 4] = P('pano_verm' if k == 'macas' else 'mare', 3); b[1, x] = b[1, x + 3] = 0; b[2, x + 1] = P('pano_verm' if k == 'macas' else 'mare', 5)
        return b
    q = ic(PLACAS[k][1] if tipo == 'placa' else RACAS[k][3])
    fundo, orla = ('carvalho', 'ancestral') if tipo == 'placa' else RACAS[k][1:3]
    b[:, :] = P(fundo, 2); b[0], b[:, 0] = P(orla, 4), P(orla, 4); b[15], b[:, 15] = P(orla, 2), P(orla, 2)
    if tipo == 'bandeira': b[14:, [2, 3, 4, 7, 8, 11, 12, 13]] = 0; b[0] = P('carvalho', 3)
    if tipo == 'brasao':
        for y, n in ((15, 6), (14, 4), (13, 2), (12, 1)): b[y, :n] = b[y, 16 - n:] = 0
    vis = b[..., 3] > 0; q = q.copy(); q[~vis] = 0
    b[q[..., 3] > 0] = q[q[..., 3] > 0]; return b


PECAS = [('placa', placa, PLACAS), ('caixote', caixote, CAIXOTES), ('bandeira', bandeira, RACAS), ('brasao', brasao, RACAS)]


def main():
    fichas = []; sem_a02 = lambda o: json.loads(json.dumps(o, ensure_ascii=False).replace('reinos_a02', 'reinos_mundo').replace('Renaissance A02', 'Renaissance A07').replace('item/a02', 'movel'))
    for tipo, fazer, lista in PECAS:
        for k in lista:
            m = fazer(k); lo, hi = m.limites(); s = round(min(.5, 15 / max(hi - lo)), 3); c = (lo + hi) / 2; t = lambda f, y=0: [round(float(v), 3) for v in ((8 - c[0]) * f, (8 - c[1]) * f + y, (8 - c[2]) * f)]
            d = {'ground': {'rotation': [0, 0, 0], 'translation': t(.3, 4), 'scale': [.3] * 3}, 'fixed': {'rotation': [0, 180, 0], 'translation': [round(-v, 3) if i != 1 else v for i, v in enumerate(t(s))], 'scale': [s] * 3},
                 **{f'thirdperson_{l}hand': {'rotation': [0, 0, 0], 'translation': t(.32, 5), 'scale': [.32] * 3} for l in ('right', 'left')}, **{f'firstperson_{l}hand': {'rotation': [0, 0, 0], 'translation': t(.32, 2.6), 'scale': [.32] * 3} for l in ('right', 'left')}}
            X.gravar(A / f'models/{m.id}.json', sem_a02(X.mcjson(m, f'reinos_mundo:movel/{m.id}', d))); X.gravar(A / f'textures/{m.id}.png', X.png(m.tex)); X.gravar(A / f'sources/{m.id}.bbmodel', sem_a02(X.bbmodel(m, d))); X.gravar(A / f'icons/{m.id}.png', X.png(icone_item(m, k, tipo)))
            v = V.validar(A / f'models/{m.id}.json', A / f'textures/{m.id}.png'); fichas.append({'id': m.id, 'nome': m.meta['nome'], 'tipo': tipo, 'teto': tipo == 'placa', 'ok': v['ok'], 'erros': v['erros'], 'elementos': v['elementos'], 'coplanares': v['coplanares']})
    X.gravar(A / 'manifest.json', {'versao': 'A07', 'origem': 'autoral, REINOS', 'pecas': fichas}); ruins = [f for f in fichas if not f['ok']]
    print(len(fichas), 'peças,', len(ruins), 'com erro, até', max(f['elementos'] for f in fichas), 'cubos, coplanares', sum(f['coplanares'] for f in fichas))
    for f in ruins: print(f['id'], f['erros'])
    if '--previa' in sys.argv: previa(Path(sys.argv[sys.argv.index('--previa') + 1]))
    return bool(ruins)


def previa(pasta):
    F = lambda s: ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', s); W, H = 150, 210; linhas = []
    for tipo, _, lista in PECAS:
        l = []
        for k in lista:
            q = R.carregar(A / f'models/{tipo}_{k}.json', A / f'textures/{tipo}_{k}.png')
            f = R.desenhar(q, (W, H), R.camera(-26, 14), ss=2, foco=(8, {'placa': 5, 'caixote': 8, 'bandeira': 15, 'brasao': 12}[tipo], 8), escala={'placa': 6.2, 'caixote': 6.2, 'bandeira': 5.2, 'brasao': 5.6}[tipo], fundo=('7d9a6b', '5a7350')).convert('RGB')
            s = Image.open(A / f'icons/{tipo}_{k}.png').convert('RGBA').resize((32, 32), 0); f.paste((139, 139, 139), (4, 4, 38, 38)); f.paste(s, (5, 5), s); ImageDraw.Draw(f).text((W // 2, H - 10), {**PLACAS, **RACAS}.get(k, (CAIXOTES.get(k),))[0], font=F(10), fill='white', anchor='mm'); l.append(np.array(f))
        l += [np.full((H, W, 3), (38, 32, 28), np.uint8)] * (9 - len(l)); linhas.append(np.hstack(l))
    c = np.vstack(linhas); im = Image.new('RGB', (c.shape[1], c.shape[0] + 48), (38, 32, 28)); im.paste(Image.fromarray(c), (0, 48)); d = ImageDraw.Draw(im); d.text((12, 6), 'Decoração A07', font=F(18), fill=(240, 206, 130)); d.text((12, 30), 'Renderização dos modelos e, no canto, o ícone de inventário. Não é captura do Minecraft.', font=F(11), fill=(190, 178, 160)); pasta.mkdir(parents=True, exist_ok=True); im.save(pasta / 'decoracao.png')
    ex = [('placa', 'padaria', 5, 5.4), ('caixote', 'peixes', 6, 6), ('bandeira', 'elfo', 15, 4.6), ('brasao', 'tritao', 12, 5)]; L = []
    for tipo, k, fy, esc in ex:
        q = R.carregar(A / f'models/{tipo}_{k}.json', A / f'textures/{tipo}_{k}.png')
        f = [np.array(R.desenhar(q, (W, 190), R.camera(yaw, 16), ss=2, foco=(8, fy, 8), escala=esc, fundo=('7d9a6b', '5a7350')).convert('RGB')) for yaw in (0, 90, 180, 270)]
        g = Image.new('RGB', (200, 190), (38, 32, 28)); s = Image.open(A / f'icons/{tipo}_{k}.png').convert('RGBA'); x = 8
        for n in (1, 2, 3, 4): b = 18 * n; g.paste((139, 139, 139), (x, 100 - b // 2, x + b, 100 - b // 2 + b)); t = s.resize((16 * n, 16 * n), 0); g.paste(t, (x + n, 100 - b // 2 + n), t); x += b + 4
        L.append(np.hstack([*f, np.array(g)]))
    c = np.vstack(L); im = Image.new('RGB', (c.shape[1], c.shape[0] + 48), (38, 32, 28)); im.paste(Image.fromarray(c), (0, 48)); d = ImageDraw.Draw(im); d.text((12, 6), 'Quatro orientações e ícone nas escalas 1 a 4 da interface', font=F(16), fill=(240, 206, 130)); d.text((12, 30), 'Renderização. Não é captura do Minecraft.', font=F(11), fill=(190, 178, 160)); im.save(pasta / 'decoracao-orientacao.png')


if __name__ == '__main__': sys.exit(main())
