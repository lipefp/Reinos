"""Marcadores de construção A07. Uma unidade = um pixel. Centro do atril em x=z=8, chão em y=0, frente para +Z.

O marcador fica preso ao atril que já registra a construção: mastro atrás (z 0 a 2), travessa acima do tampo
(o ponto mais alto do atril é y=18,45) e o símbolo da função na altura dos olhos. Nada passa de y=32, o limite do jogo.
O nível só acrescenta acabamento. A silhueta é a do símbolo, igual do 1 ao 5."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / 'A03/equipamentos'))
from base import *  # noqa: F401,F403

Y = 22  # base do símbolo


def suporte(m, n):
    """Cada nível acrescenta uma peça grande, em lugar diferente, para dar para contar de longe:
    1 madeira crua, 2 ferragem nos cantos, 3 duas flâmulas, 4 passadeira no tampo, 5 ouro e lanternas acesas."""
    met = {1: 'ferro', 2: 'ferro', 3: 'ferro', 4: 'latao', 5: 'ouro'}[n]
    m.grupo('suporte')
    m.caixa('mastro', (7, 0, 0), (9, Y - 3, 2), 'ancestral')
    a, b = (-6, 22) if n >= 3 else (0, 16)  # do nível 3 em diante a travessa avança para pendurar as peças fora do tampo
    m.caixa('travessa', (a, Y - 3, 0), (b, Y, 3), 'carvalho')
    for i in range(n):
        x = 8 + (i - (n - 1) / 2) * 3
        m.caixa('cravo', (x - .5, Y - 2, 2.5), (x + .5, Y - 1, 3.5), met + ':chapado@4', sem_id='cv')
    if n >= 2:
        for x in (a, b - 2): m.caixa('ponteira', (x - .2, Y - 3.2, -.2), (x + 2.2, Y + .2, 3.2), met, sem_id='pt')
        m.caixa('cinta', (6.6, 9, -.2), (9.4, 11, 2.4), met)
        for x in (-.4, 13.4):
            for z in (-.4, 13.4): m.caixa('cantoneira', (x, 0, z), (x + 3, 3, z + 3), met, sem_id='ct')
    if n >= 3:  # uma flâmula de cada lado, para ver de qualquer ângulo
        for x in (-6, 18):
            m.caixa('flamula_barra', (x - .4, Y - 4, .6), (x + 4.4, Y - 3, 2.4), met + ':chapado@4', sem_id='fb')
            m.caixa('flamula', (x, Y - 13, 1), (x + 4, Y - 4, 2), 'pano_verm:chapado@3', sem_id='fl')
            m.caixa('flamula_lista', (x + 1.4, Y - 12, .6), (x + 2.6, Y - 5, 2.4), met + ':chapado@4', sem_id='fi')
            for d in (0, 3): m.caixa('flamula_ponta', (x + d, Y - 15, 1), (x + d + 1, Y - 13, 2), 'pano_verm:chapado@2', sem_id='fp')
    if n >= 4:
        with m.giro(22.5, 0, 0, em=(8, 8, 8)):  # passadeira deitada no tampo do atril
            m.caixa('passadeira', (4, 15.6, .2), (12, 16.4, 13.4), 'pano_verm:chapado@2')
            for x in (4, 11): m.caixa('debrum', (x, 15.7, .1), (x + 1, 16.6, 13.5), met + ':chapado@4', sem_id='db')
            m.caixa('queda', (4, 11, 13), (12, 16.3, 13.8), 'pano_verm:chapado@2')
            m.caixa('queda_barra', (4, 11, 13.2), (12, 12, 14), met + ':chapado@4')
    if n == 5:  # lanternas acesas nas pontas, friso e emblema de ouro
        for x in (a + 1, b - 1):
            m.caixa('lanterna_base', (x - 1.4, Y, .1), (x + 1.4, Y + 1, 2.9), 'ouro', sem_id='lb')
            m.caixa('lanterna', (x - 1, Y + 1, .5), (x + 1, Y + 4, 2.5), 'brasa:gema@4', brilho=12, sem_id='lz')
            m.caixa('lanterna_topo', (x - 1.4, Y + 4, .1), (x + 1.4, Y + 5, 2.9), 'ouro', sem_id='lt')
            m.caixa('lanterna_ponta', (x - .5, Y + 5, 1), (x + .5, Y + 6.4, 2), 'ouro:chapado@4', sem_id='lp')
        m.caixa('friso', (a + 2, Y - 3.4, 2.4), (b - 2, Y - 2.6, 3.4), 'ouro:chapado@3')
        with m.giro(22.5, 0, 0, em=(8, 8, 8)): m.cx('brasao_tampo', (8, 16.6, 7), (3, .6, 3), 'ouro:chapado@4', (0, 45, 0))
    m.grupo('simbolo')
    return met


def sede(m, met):
    """Brasão com coroa."""
    for x0, x1, y0, y1, t in ((3, 13, 3, 6.4, 3), (4, 12, 1.4, 3, 2.6), (6, 10, 0, 1.4, 2)):
        m.caixa('orla', (x0 - 1, Y + y0 - (.8 if y0 else 0), 1), (x1 + 1, Y + y1, 3), 'ouro', sem_id=f'or{y0}')
        m.caixa('campo', (x0, Y + y0, 2.4), (x1, Y + y1, 3.6), f'pano_verm:chapado@{t}', sem_id=f'ca{y0}')
    m.losango('emblema', (8, Y + 3.4, 3.7), 2.8, 1.2, 'ouro:chapado@4')
    m.caixa('aro', (4, Y + 6.8, .4), (12, Y + 8, 4), 'ouro')
    m.caixa('colo', (5, Y + 6.2, 1.2), (11, Y + 7, 3), 'pano_verm:chapado@1')
    for x, h in ((4, 9.4), (7, 9.9), (10, 9.4)): m.caixa('dente', (x, Y + 7.8, 1.4), (x + 2, Y + h, 3), 'ouro:chapado@4', sem_id='de')


def residencia(m, met):
    """Casinha de duas águas com porta e janela acesa."""
    m.caixa('parede', (3, Y, 0), (13, Y + 5, 6), 'pano_cru:chapado@4')
    for x in (3, 12): m.caixa('esteio', (x - .2, Y, 5.4), (x + 1.2, Y + 5, 6.4), 'ancestral', sem_id='es')
    m.caixa('porta', (4.6, Y, 5.6), (7.4, Y + 4, 6.6), 'ancestral:madeira@2')
    m.caixa('janela', (9, Y + 1.6, 5.6), (11.4, Y + 4, 6.4), 'brasa:gema@4', brilho=10)
    for i, (a, b) in enumerate(((1, 15), (3, 13), (5, 11))):
        m.caixa('telha', (a, Y + 5 + i * 1.4, -.6 + i * .02), (b, Y + 6.6 + i * 1.4, 7.2 - i * .02), 'laca:madeira@' + ('2.4', '2.9', '3.3')[i], sem_id=f'te{i}')
    m.caixa('cumeeira', (6.8, Y + 8.8, -.8), (9.2, Y + 9.8, 7.4), 'ancestral')


def lenhador(m, met):
    """Tora deitada com o machado cravado."""
    m.caixa('tora', (0, Y, 0), (16, Y + 4.6, 5), 'casca')
    for x in (-.6, 15): m.caixa('corte', (x, Y + .4, .4), (x + 1.6, Y + 4.2, 4.6), 'ancestral:chapado@4', sem_id='co')
    for x in (-.8, 16): m.caixa('anel', (x, Y + 1.4, 1.6), (x + .8, Y + 3.2, 3.4), 'ancestral:chapado@2', sem_id='an')
    with m.giro(0, 0, 40, em=(8, Y + 4, 5.4), mover=(-.6, -2.4, 0)):
        m.caixa('cabo', (7.2, Y - 1, 4.6), (8.8, Y + 9, 6.2), 'carvalho')
        m.caixa('punho', (7, Y - 1.2, 4.4), (9, Y + 1.6, 6.4), 'couro')
        m.caixa('olho', (6.4, Y + 5, 4.2), (9.6, Y + 8.2, 6.6), 'ferro:metal@2.4')
        m.caixa('nuca', (5.2, Y + 5.6, 4.5), (6.6, Y + 7.6, 6.3), 'ferro:metal@2')
        m.caixa('face', (9.4, Y + 4.6, 4.7), (11, Y + 8.4, 6.1), 'aco:chapado@2')
        m.caixa('face_larga', (10.8, Y + 3.8, 4.9), (12.2, Y + 8.8, 5.9), 'aco:chapado@3')
        m.caixa('fio', (12, Y + 2.8, 5), (13.2, Y + 9.4, 5.8), 'aco:chapado@5')


def armazem(m, met):
    """Caixote reforçado com um saco e um barril em cima."""
    m.caixa('caixote', (2, Y, 0), (14, Y + 5.6, 6), 'carvalho')
    for x in (1.6, 12.4): m.caixa('canto', (x, Y - .2, 5), (x + 2, Y + 5.8, 6.6), 'ferro', sem_id='ca')
    m.caixa('faixa', (1.8, Y + 2.2, 5.6), (14.2, Y + 3.6, 6.4), 'ferro:metal@2.2')
    m.caixa('fecho', (7, Y + 1.6, 6), (9, Y + 4.2, 7), 'latao')
    m.caixa('saco', (3, Y + 5.4, 1), (7, Y + 8.4, 5), 'linho')
    m.caixa('saco_boca', (4, Y + 8.2, 2), (6, Y + 9.6, 4), 'linho:chapado@4')
    m.caixa('barril', (8.6, Y + 5.4, 1), (12.6, Y + 9.6, 5), 'ancestral')
    for y in (6.4, 8.2): m.caixa('aro', (8.4, Y + y, .8), (12.8, Y + y + .8, 5.2), 'ferro', sem_id='ab')


def construtor(m, met):
    """Muro em obra com o martelo apoiado."""
    L = (((1, 5.6), (6, 10.6), (11, 15)), ((1, 3), (3.4, 8), (8.4, 13)), ((1, 5.6), (6, 10.6)))
    for i, fila in enumerate(L):
        m.caixa('massa', (fila[0][0] + .3, Y + i * 2.6, .3), (fila[-1][1] - .3, Y + 2.9 + i * 2.6, 3.7), 'pedra:chapado@3.6', sem_id=f'ma{i}')
        for k, (a, b) in enumerate(fila): m.caixa('tijolo', (a, Y + .3 + i * 2.6, 0), (b, Y + 2.5 + i * 2.6, 4), 'laca:chapado@' + ('2', '3', '2.4')[(i + k) % 3], sem_id=f'tj{i}{k}')
    with m.giro(0, 0, -36, em=(10.5, Y + 1, 5.5), mover=(-.6, -.2, 0)):
        m.caixa('cabo', (9.8, Y - .4, 3.8), (11.2, Y + 9.4, 5.4), 'carvalho')
        m.caixa('punho', (9.6, Y - .6, 3.6), (11.4, Y + 2, 5.6), 'couro')
        m.caixa('miolo', (9, Y + 6.4, 3.3), (12, Y + 8.8, 5.9), 'ferro:metal@2')
        for x in (6.8, 12): m.caixa('face', (x, Y + 6, 3), (x + 2.2, Y + 9.2, 6.2), 'aco:chapado@3', sem_id='fc')
        for x in (8.8, 11.6): m.caixa('anel', (x, Y + 6.2, 3.1), (x + .6, Y + 9, 6.1), 'latao:chapado@4', sem_id='al')


# ------------------------------------------------------------ propostas: ofício existe no jogo, construção ainda não
def agricultor(m, met):
    """Feixe de trigo amarrado."""
    for x, a, h in ((8, 0, 10), (5.6, 14, 9), (10.4, -14, 9), (3.8, 28, 8), (12.2, -28, 8)):
        with m.giro(0, 0, a, em=(8, Y, 3)):
            m.caixa('talo', (7.4, Y, 2.4), (8.6, Y + h - 3, 3.6), 'latao:chapado@2', sem_id=f'ta{x}')
            m.caixa('espiga', (6.8, Y + h - 5, 1.8), (9.2, Y + h, 4.2), 'latao:pelo@4', sem_id=f'ep{x}')
    m.caixa('laco', (5, Y + 1.4, 1.4), (11, Y + 3.2, 4.8), 'couro'); m.caixa('pe', (5.6, Y - .2, 1.8), (10.4, Y + 1.6, 4.4), 'latao:chapado@2')


def minerador(m, met):
    """Rocha com veio e picareta."""
    m.caixa('rocha', (1, Y, 0), (14, Y + 5, 5), 'pedra'); m.caixa('rocha_alta', (2, Y + 4.6, .4), (8, Y + 7.6, 4.6), 'pedra')
    for x, y in ((3, 1), (10.6, 1), (4, 5.4)): m.caixa('veio', (x, Y + y, 4.4), (x + 2, Y + y + 1.8, 5.4), 'turquesa:gema@4', sem_id='ve')
    with m.giro(0, 0, -30, em=(9, Y + 1, 6)):
        m.caixa('cabo', (8, Y - 1, 5), (10, Y + 8, 7), 'carvalho'); m.caixa('cabeca', (6, Y + 6.6, 4.8), (12, Y + 8.8, 7.2), 'ferro')
        for l in (-1, 1): m.caixa('ponta', (9 + l * 3, Y + 5.2, 5.2), (9 + l * 5.4, Y + 7.4, 6.8), 'ferro:metal@3.4', sem_id='po')


def pescador(m, met):
    """Peixe pendurado no anzol."""
    m.caixa('corpo', (3, Y + 2, 1), (11, Y + 6, 4), 'agua:chapado@2.6'); m.caixa('dorso', (4, Y + 5.6, 1.4), (10, Y + 7.4, 3.6), 'agua:chapado@1.6'); m.caixa('ventre', (4, Y + .8, 1.4), (10, Y + 2.4, 3.6), 'prata:chapado@4')
    m.caixa('cauda', (11, Y + 3, 1.8), (13, Y + 5, 3.2), 'agua:chapado@2'); m.caixa('cauda_alta', (13, Y + 4.6, 1.9), (15, Y + 7, 3.1), 'agua:chapado@2'); m.caixa('cauda_baixa', (13, Y + 1, 1.9), (15, Y + 3.6, 3.1), 'agua:chapado@2'); m.caixa('cauda_meio', (12.6, Y + 3, 2), (13.8, Y + 5, 3), 'agua:chapado@2')
    m.caixa('olho', (4.4, Y + 4, 3.4), (5.6, Y + 5.2, 4.4), 'vazio'); m.caixa('boia', (1, Y - .1, 1), (3.6, Y + 2.4, 4), 'pano_verm:chapado@3'); m.caixa('boia_topo', (1.2, Y + 2.2, 1.2), (3.4, Y + 3.4, 3.8), 'pano_cru:chapado@4')


def ferreiro(m, met):
    """Bigorna com o martelo em cima."""
    m.caixa('cepo', (5, Y, 0), (12, Y + 2, 5), 'ferro:metal@2'); m.caixa('gola', (6.6, Y + 1.8, .8), (10.4, Y + 4, 4.2), 'ferro:metal@2'); m.caixa('mesa', (3.6, Y + 3.8, 0), (14, Y + 6.6, 5), 'ferro')
    m.caixa('chifre', (1.6, Y + 4.4, 1), (3.8, Y + 6.4, 4), 'ferro'); m.caixa('chifre_ponta', (0, Y + 5, 1.6), (1.8, Y + 6.2, 3.4), 'ferro')
    m.caixa('cabo', (7.6, Y + 7.2, 1.8), (15, Y + 8.6, 3.2), 'carvalho'); m.caixa('cabeca', (5, Y + 6.4, .8), (8, Y + 9.6, 4.2), 'aco:metal@3.4'); m.caixa('brasa', (10, Y + 6.4, .8), (13, Y + 7.2, 4.4), 'brasa:gema@4', brilho=12)


def guarda(m, met):
    """Escudo com duas espadas cruzadas."""
    for l in (-1, 1):
        d = .5 * (l > 0)
        with m.giro(0, 0, l * 48, em=(8, Y + 3.6, 1)):
            m.caixa('lamina', (7, Y + 3, .2 + d), (9, Y + 9.6, 1 + d), 'aco:chapado@4', sem_id='la'); m.caixa('guarda', (5.4, Y - .8, 0 + d), (10.6, Y + .6, 1.4 + d), 'latao', sem_id='gu'); m.caixa('punho', (7.2, Y - 3.4, .1 + d), (8.8, Y - .6, 1.3 + d), 'couro', sem_id='pu')
    m.caixa('orla', (4.4, Y + 1.8, 1.4), (11.6, Y + 7.6, 2.8), 'ferro'); m.caixa('orla_baixo', (5.8, Y + .2, 1.4), (10.2, Y + 2, 2.8), 'ferro')
    m.caixa('campo', (5.2, Y + 2.4, 2.4), (10.8, Y + 7, 3.4), 'pano_azul:chapado@3'); m.caixa('campo_baixo', (6.6, Y + 1, 2.4), (9.4, Y + 2.6, 3.3), 'pano_azul:chapado@2'); m.losango('umbo', (8, Y + 4.4, 3.5), 2.4, 1.2, 'latao:chapado@4')


def mercador(m, met):
    """Balança com moedas."""
    m.caixa('pe', (5, Y, .6), (11, Y + 1.4, 4.4), 'latao'); m.caixa('haste', (7.2, Y + 1, 1.8), (8.8, Y + 9.4, 3.2), 'latao'); m.caixa('braco', (1.4, Y + 7.6, 2), (14.6, Y + 8.8, 3), 'latao')
    for x, y in ((3, 3), (13, 3)):
        m.caixa('fio', (x - .4, Y + y, 2.1), (x + .4, Y + 7.8, 2.9), 'ferro', sem_id='fi'); m.caixa('prato', (x - 2.6, Y + y - .8, .4), (x + 2.6, Y + y + .3, 4.6), 'latao', sem_id='pr')
    m.caixa('moeda', (1.4, Y + 3, 1), (4.6, Y + 4.8, 4), 'ouro:chapado@4'); m.caixa('fardo', (11.4, Y + 3, 1), (14.6, Y + 5.6, 4), 'violeta:pano@3')


NOMES = {'sede': 'Sede', 'residencia': 'Residência', 'lenhador': 'Lenhador', 'armazem': 'Armazém', 'construtor': 'Construtor'}
PROPOSTAS = {'agricultor': 'Agricultor', 'minerador': 'Minerador', 'pescador': 'Pescador', 'ferreiro': 'Ferreiro', 'guarda': 'Guarda', 'mercador': 'Mercador'}


def fazer(tipo, nivel):
    m = Modelo(f'hut_{tipo}_{nivel}', nome=f'{ {**NOMES, **PROPOSTAS}[tipo]} · Nível {nivel}', raca='reino', familia='marcador', raridade='construcao', semente=tipo)
    globals()[tipo](m, suporte(m, nivel)); m.fechar(); return m
