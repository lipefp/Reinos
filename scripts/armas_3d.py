#!/usr/bin/env python3
"""Armas raciais em estilo Vanilla+ 3D: cada peça é um bloco (cubóide) próprio, como no Blockbench.

A arma é montada de pé (y = comprimento, x = largura, z = espessura) com peças grossas e silhueta
limpa, e depois o modelo inteiro gira 45° no eixo z (rotação de elemento com a mesma origem para todos),
ficando na diagonal das ferramentas do jogo: cabo embaixo à esquerda, ponta em cima à direita, fio e
cabeça do lado de cima do cabo. O modelo é escalado para caber no quadrado 0–16, então as posições de
mão do jogo (item/handheld) servem sem ajuste; armas pesadas ganham um pouco de escala na mão.

Cada arma tem uma textura 64x64 com 16 ladrilhos de material (metal claro/médio/escuro, fio, cabo,
couro, acento, gema, brilho, osso, pedra, papel, ferro, preto); toda face usa um ladrilho inteiro, com
borda clara em cima e escura embaixo, e o sombreamento por face do próprio Minecraft completa o volume.
No tier III peças de gema e brilho emitem luz.

Tiers diferem na geometria, não só na cor: o II ganha peças (guarda trabalhada, asas, segunda lâmina,
anéis, espinhos) e o III fica maior e mais ornamentado (forma imponente, runas, gema saltada).

Os identificadores continuam os mesmos (reinos:armas/<raça>_<1..3>); atributos e habilidades ficam no
plugin e não mudam. O modelo abre no Blockbench (Java Item Model).

Uso: python3 scripts/armas_3d.py [--previa /tmp/armas3d.png] [--racas orc,humano]
"""
from pathlib import Path
import colorsys, io, json, math, sys, zipfile
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from armas_pixel import PALETA  # noqa: E402  (metal, cabo, acento, gema por raça e tier; inclui as 5 novas)

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / 'src/main/resources/REINOS-pack.zip'
RACAS = ['humano', 'anao', 'gnomo', 'goblin', 'elfo_sombrio', 'fada', 'orc', 'meio_gigante', 'draconiano',
         'morto_vivo', 'tritao', 'licantropo', 'vampiro', 'mumia', 'saci', 'anansi', 'kitsune', 'valhalla', 'arboreo']

# ------------------------------------------------------------------ peças

class Arma:
    def __init__(self): self.pecas = []
    def b(self, y0, y1, w, d=None, mat='metal', x=0.0, z=0.0):
        """Bloco de y0 a y1, largura w (centrado em x), espessura d (centrado em z)."""
        d = w if d is None else d
        self.pecas.append(((x - w / 2, y0, z - d / 2), (x + w / 2, y1, z + d / 2), mat))
        if abs(z) > .5:   # enfeite de frente vale para os dois lados da arma
            self.pecas.append(((x - w / 2, y0, -z - d / 2), (x + w / 2, y1, -z + d / 2), mat))
    def afina(self, y0, y1, w0, w1, d, mat, passos, x0=0.0, x1=None):
        """Lâmina que afina em degraus (cada degrau é um bloco)."""
        x1 = x0 if x1 is None else x1
        for i in range(passos):
            a, c = y0 + (y1 - y0) * i / passos, y0 + (y1 - y0) * (i + 1) / passos
            t = (i + .5) / passos
            self.b(a, c, w0 + (w1 - w0) * t, d, mat, x0 + (x1 - x0) * t)
    def cabo(self, y0, y1, w, faixas=(), mat='cabo', faixa='couro'):
        self.b(y0, y1, w, w, mat)
        for y in faixas: self.b(y, y + .6, w + .35, w + .35, faixa)

def desenho(raca, t):
    a = Arma(); b = a.b
    G = 1.0 + .12 * (t - 1)      # o tier III é maior
    if raca == 'humano':   # espada de milícia → espada real com safira → lâmina soberana alada
        ouro, safira, aco, aco2 = '#e8b040', '#2f6fe0', '#c8ccd4', '#9ca2ac'
        if t == 1:
            b(-1, 1, 2.2, 2.2, '#9a9ea8'); b(1, 7, 1.4, 1.4, '#6b4428')
            for y in (2, 4, 6): b(y, y + .5, 1.6, 1.6, '#4a2e1c')
            b(7, 8.4, 6.4, 1.8, '#9a9ea8')
            a.afina(8.4, 24, 3, 2.4, 1, aco, 4); a.afina(24, 28, 2.4, .3, 1, aco, 3); b(9, 23, .6, 1.1, aco2)
        elif t == 2:
            b(-1.2, 1, 2.4, 2.4, ouro); b(-.6, .6, 1.2, 2.6, safira)
            b(1, 7, 1.4, 1.4, '#6b4428')
            for y in (2.4, 4.6): b(y, y + .6, 1.7, 1.7, ouro)
            b(6.8, 8.6, 9, 2, ouro); b(6.4, 9, 2.6, 2.6, ouro); b(7.1, 8.3, 1.4, 2.8, safira + '+luz')
            for s_ in (-1, 1): b(8.6, 9.8, 1.4, 1.8, ouro, x=3.8 * s_); b(5.6, 6.8, 1.4, 1.8, ouro, x=3.8 * s_)
            a.afina(8.6, 27, 3.2, 2.6, 1, aco, 4); a.afina(27, 31, 2.6, .3, 1, aco, 3)
            b(9.6, 25, .9, 1.1, safira + '+luz')
        else:
            b(-1.4, 1, 2.8, 2.8, ouro); b(-.8, .6, 1.6, 3, safira + '+luz')
            b(1, 7.6, 1.6, 1.6, '#1f3c8a')
            for y in (2, 4, 6): b(y, y + .7, 1.9, 1.9, ouro)
            b(7.4, 9.4, 7, 2.2, ouro); b(6.8, 10, 3.2, 3, ouro); b(7.6, 9.2, 1.8, 3.2, safira + '+luz')
            for s_ in (-1, 1):   # asas de penas abertas para a lâmina
                for i, (y0, y1, w, x) in enumerate(((8.4, 9.8, 2.2, 4.6), (9.2, 11, 1.8, 6.2), (10.4, 12.6, 1.4, 7.4), (11.8, 14, 1, 8.2))):
                    b(y0, y1, w, 1.8 - .2 * i, ouro, x=x * s_)
                b(7, 8.4, 1.6, 1.8, ouro, x=4.4 * s_)
            a.afina(9.4, 29, 4.2, 3.2, 1.1, aco, 4); a.afina(29, 34, 3.2, .3, 1.1, aco, 4)
            b(10, 28, 1.8, 1.15, ouro); b(10.4, 27.6, 1, 1.2, safira + '+luz')
    elif raca == 'anao':   # martelo de forja → martelo rúnico → quebra-montanhas de oricalco
        ouro, runa = '#e8b040', ('#4aa8ff+luz' if t == 2 else '#3fe0d0+luz')
        cabeca = {1: ('#9a9ea8', '#7a7e88'), 2: ('#8a8e96', '#5e626a'), 3: ('#8a8e96', ouro)}[t]
        b(-1.2, 1, 2.4, 2.4, '#9a9ea8' if t < 3 else ouro)
        if t >= 2: b(-.6, .6, 1.2, 2.6, runa)
        b(1, 18, 1.8, 1.8, '#6b4428')
        for y in ((3, 9) if t == 1 else (2.5, 6, 9.5, 13)): b(y, y + .7, 2.1, 2.1, '#4a2e1c' if t == 1 else ('#2f6fe0' if t == 2 else ouro))
        W, H, D = {1: (9, 6, 5), 2: (10, 7, 6), 3: (12, 8, 7)}[t]
        y0 = 17
        b(y0, y0 + H, W, D, cabeca[0])
        for s_ in (-1, 1):
            b(y0 - .3, y0 + H + .3, 1.2, D + .6, cabeca[1], x=(W / 2 - .6) * s_)                       # faces de bater
            if t >= 2:
                b(y0 + 1.4, y0 + H - 1.4, .4, D - 2, runa, x=(W / 2 + .1) * s_)
                b(y0 + 2.2, y0 + H - 2.2, .45, D - 3.4, cabeca[0], x=(W / 2 + .15) * s_)
            if t == 3: b(y0 + H / 2 - .5, y0 + H / 2 + .5, W - 3, D + .4, ouro)
        b(y0 - .4, y0 + .8, 3, 3, cabeca[1]); b(y0 + H - .8, y0 + H + .4, 3, 3, cabeca[1])
        if t >= 2:
            for x in (-W / 4, W / 4): b(y0 + 1.8, y0 + H - 1.8, 2, .4, runa, x=x, z=D / 2 + .1)
    elif raca == 'gnomo':   # picareta de garimpo → pico de cristal → sonda de ametista
        crist, crist2 = {1: ('#9a9ea8', '#7a7e88'), 2: ('#8fe0ff', '#4ab0e0'), 3: ('#b070f0', '#7a40c0')}[t]
        a.afina(-2.4, 0, .3, 1.4, 1.4, '#9a9ea8' if t == 1 else ('#4ab0e0' if t == 2 else '#b070f0'), 2)
        b(0, 17, 1.4, 1.4, '#6b4428')
        for y in ((4, 9) if t == 1 else (2, 5, 8, 11)): b(y, y + .6, 1.7, 1.7, '#9a9ea8' if t < 3 else '#e8b040')
        b(16, 20, 3, 2.6, '#9a9ea8' if t < 3 else '#e8b040')
        if t >= 2: b(17, 19, 1.6, 2.8, ('#2f8ae0' if t == 2 else '#a040ff') + '+luz')
        for s_ in (-1, 1):   # cabeça curva para os dois lados
            for i, (y0, y1, w, x) in enumerate(((16.6, 19.4, 2.4, 2.6), (16, 18.8, 2.2, 4.6), (15, 17.6, 1.8, 6.4), (13.6, 16.2, 1.4, 7.8), (12.2, 14.4, 1, 8.8))):
                b(y0, y1, w, 1.8 - .2 * i, crist if i % 2 == 0 else crist2, x=x * s_)
        if t >= 2:   # cristais no topo
            for (x, h, w) in ((0, 5 if t == 3 else 3.6, 1.4), (-1.4, 3.2 if t == 3 else 0, 1), (1.3, 3.6 if t == 3 else 0, 1)):
                if h: a.afina(20, 20 + h, w, .3, w, crist, 3, x0=x)
    elif raca == 'goblin':   # faca de sucata → cutelo enferrujado → estripadora tóxica
        lam = {1: '#b8bcc4', 2: '#9a6a4a', 3: '#8a6a40'}[t]
        b(-1, .8, 1.8, 1.8, '#7a7e88')
        b(.8, 7, 1.6, 1.6, '#6b4428' if t < 3 else '#5aa030')
        for y in (1.8, 3.6, 5.4): b(y, y + .5, 1.8, 1.8, '#4a2e1c' if t < 3 else '#7ad040')
        if t == 2: b(4.2, 5, 1.9, 1.9, '#c4202c')
        b(7, 8.4, 3.6, 2, '#7a7e88')
        L, W = {1: (19, 4), 2: (19, 6), 3: (21, 7)}[t]
        b(8.4, L, W, 1, lam, x=(W - 4) / 2 * -1 + .6)
        if t == 1: a.afina(L, L + 3, W, .6, 1, lam, 3, x0=.6, x1=1.4)
        else: b(L, L + 1.6, W - .6, 1, lam, x=(W - 4) / 2 * -1 + .9)
        xb = (W - 4) / 2 * -1 + .6 + W / 2                                   # fio dentado do lado +x
        for y in range(9, int(L), 2): b(y, y + 1.1, 1, .9, lam, x=xb + .4)
        for (y, x) in ((9.4, -.4), (9.4, 1.4)): b(y, y + .8, .8, 1.2, '#c8ccd4', x=x)    # rebites
        if t == 2:
            b(15, 16.4, 1.2, 1.05, '#18181c', x=-1.6)                                       # furo do cutelo
            for (y, x) in ((11, .4), (14, -1), (17, 1.2)): b(y, y + 1.6, 1.6, 1.06, '#6a3a20', x=x)
        if t == 3:
            for y in range(9, int(L), 2): b(y - .4, y + 1.4, 1.4, 1.1, '#7ad040+luz', x=xb + .9)
            b(10, L - 1, 1, 1.08, '#5aa030', x=xb - .6)
            for (y, x) in ((12, -.6), (16, .8)): b(y, y + 1, .9, 1.2, '#c88a30', x=x)
            b(-3.4, -1, 1.8, .5, '#e8b040'); b(-3.4, -2.8, 1.8, .5, '#e8b040', x=0); b(-3.4, -1, .5, .5, '#e8b040', x=-.7); b(-3.4, -1, .5, .5, '#e8b040', x=.7)
    elif raca == 'elfo_sombrio':   # adaga de obsidiana → lâmina crepuscular → presa do abismo
        obs, roxo = '#4a4458', '#a040ff+luz'
        b(-1, 1, 2, 2, obs); b(-.4, .4, 1, 2.2, roxo)
        b(1, 6.4, 1.3, 1.3, '#3a3040')
        for y in (2, 3.6, 5.2): b(y, y + .5, 1.5, 1.5, '#5a4a66')
        if t == 1: b(6.4, 7.6, 3.6, 1.8, obs)
        else:
            b(6.2, 8, 6 + 2 * (t - 2), 1.9, obs); b(6, 8.2, 2.2, 2.4, obs); b(6.6, 7.6, 1, 2.6, roxo)
            if t == 3:
                for s_ in (-1, 1): b(7.6, 9.6, 1, 1.6, obs, x=3.8 * s_); b(9.6, 10.8, .8, 1.4, obs, x=4.4 * s_); b(4.6, 6.2, .9, 1.4, obs, x=3.4 * s_)
        L = {1: 17, 2: 22, 3: 25}[t]
        a.afina(7.6, L, 2.8 + .4 * (t - 1), 2, 1, obs, 4); a.afina(L, L + 3.4, 2, .3, 1, obs, 3)
        b(8.4, L, .5, 1.04, '#6a6280', x=-.6)                                                  # nervura
        for y in range(9, int(L), 2): b(y, y + 1.2, .7, 1.02, '#cfc8dc' if t == 1 else '#b070f0', x=1.5 + .2 * (t - 1) + (.3 if y % 4 == 1 else 0))   # fio lascado
        if t >= 2: b(8.6, L - 1, 1, 1.12, roxo)
        if t == 3:
            for y in range(10, int(L), 3): b(y, y + 1.6, 1.2, 1, '#b070f0', x=-1.6 - (.3 if y % 2 else 0))
    elif raca == 'fada':   # varinha da estrela → cetro de flor → cajado da rainha com asas
        madeira = '#7a4a2a' if t < 3 else '#6a3a6a'
        b(-1.2, .8, 2, 2, '#e8b040' if t != 2 else '#5a3a22')
        if t == 3: b(-.6, .4, 1, 2.2, '#a040ff')
        b(.8, 17, 1.2, 1.2, madeira)
        for y in ((5,) if t == 1 else (3, 7, 11)): b(y, y + .6, 1.5, 1.5, '#e8b040' if t != 2 else '#5aa030')
        if t >= 2:
            for (y, x) in ((6, -1.3), (9.6, 1.3), (13, -1.3)): b(y, y + 1.2, 1.6, .6, '#5aa030', x=x)
        if t == 3:
            for (y, x) in ((8, 1.6), (12, -1.6)): b(y, y + 1.2, 1.2, 1.2, '#f08ac0', x=x); b(y + .3, y + .9, .5, 1.3, '#f0d040', x=x)
        if t == 1:
            b(17, 20.6, 1.2, 1.2, '#f0d040'); b(18.2, 19.4, 3.6, 1.2, '#f0d040')
            b(17.2, 18, .9, 1.2, '#f0d040', x=-1.4); b(17.2, 18, .9, 1.2, '#f0d040', x=1.4); b(18.6, 19, .5, 1.3, '#fff0a0')
        elif t == 2:
            for (dy, x) in ((2.4, 0), (-.4, 0), (1, -1.6), (1, 1.6)): b(18 + dy, 19.6 + dy, 1.8, 1, '#f08ac0', x=x)
            for (dy, x) in ((2, -1.2), (2, 1.2), (0, -1.2), (0, 1.2)): b(18 + dy, 19.2 + dy, 1.2, .9, '#f8b0d8', x=x)
            b(18.6, 19.8, 1.2, 1.3, '#f0d040')
        else:
            b(17, 22, 3.4, 2, '#e8b040'); b(18, 21, 2.2, 2.6, '#a040ff+luz'); b(22, 23.4, 1.4, 1.4, '#e8b040')
            for s_ in (-1, 1):   # asas de borboleta
                b(19.2, 23.6, 2.8, .6, '#c0b8f8', x=3 * s_); b(20.4, 24.6, 2, .6, '#d8d0ff', x=4.8 * s_)
                b(16.4, 19.2, 2.2, .6, '#a8a0f0', x=2.8 * s_); b(16.6, 18.4, 1.2, .6, '#c0b8f8', x=4.2 * s_)
                b(18.6, 19.4, 1, 2.2, '#e8b040', x=2.1 * s_)
    elif raca == 'orc':   # Machado de Guerra do Clã: barbado serrilhado → duplo de ferro negro com pontas → devastador vermelho
        lam, lam2, borda = {1: ('#8e8a88', '#a8a4a0', '#dcd8d0'), 2: ('#4a4652', '#5c5864', '#c8c4cc'), 3: ('#a01c24', '#c42a2c', '#e0dcd8')}[t]
        metal = '#8a8e96' if t < 3 else '#e8b040'
        b(-1.4, .8, 2.6, 2.6, metal); b(-.9, .3, 1.4, 2.8, '#5a5e66' if t < 3 else '#c4202c+luz')      # pomo com rebite
        cabo = '#7a4a28' if t == 1 else ('#5a3a22' if t == 2 else '#8a1c24')
        b(.8, 22, 1.8, 1.8, cabo)
        for y in ((1.4, 6, 12) if t < 3 else (1.4, 5, 8.6, 12.2)): b(y, y + 1, 2.2, 2.2, '#6a6e76' if t < 3 else '#e8b040')
        H = 15.5 if t == 1 else 15
        Hc = H + 3.2
        b(H, H + 6.4, 3.2, 3.2, metal)                                             # olho do machado
        b(H + 2.4, H + 4, 1.2, 3.5, '#5a5e66' if t < 3 else '#c4202c+luz')         # rebite / gema
        b(H + 6.4, H + 7.4, 2, 2, metal)                                           # tampa
        if t == 3: a.afina(H + 7.4, H + 10, 1.6, .3, 1.6, '#e8b040', 3)             # ponta de ouro
        def crescente(lado, alc, k_cima, k_baixo, gancho):
            n = int(alc / 1.05)
            for i in range(n):
                u = 1.6 + i * 1.05; f = max(0.0, u - 3.2)
                topo = Hc + 1.4 + k_cima * f * f
                base = Hc - 1.4 - k_baixo * f * f
                ult = i == n - 1
                d = 1.35 - .5 * i / max(1, n - 1)
                cor = borda if ult else (lam if i % 2 == 0 else lam2)
                if ult: b(base, topo, 1.12, d, cor, x=lado * u); continue
                b(base + .55, topo - .55, 1.12, d, cor, x=lado * u)
                b(topo - .55, topo, 1.12, d * .8, borda, x=lado * u)               # fio claro em cima e embaixo da barba
                b(base, base + .55, 1.12, d * .8, borda, x=lado * u)
            ue = 1.6 + (n - 1) * 1.05
            fe = ue - 3.2
            topo, base = Hc + 1.4 + k_cima * fe * fe, Hc - 1.4 - k_baixo * fe * fe
            if gancho:                                                             # pontas recurvadas para trás
                b(topo, topo + 1.4, 1.2, .8, borda, x=lado * (ue - .6)); b(topo + 1, topo + 2.2, 1, .7, borda, x=lado * (ue - 1.5))
                b(base - 1.4, base, 1.2, .8, borda, x=lado * (ue - .6)); b(base - 2.2, base - 1, 1, .7, borda, x=lado * (ue - 1.5))
            return topo, base, ue
        if t == 1:
            topo, base, ue = crescente(-1, 8.4, .06, .14, False)
            for y in (base + 1.2, base + 3.4, Hc - .2, Hc + 2.2):                  # serrilha do fio
                b(y, y + 1, .8, .7, borda, x=-(ue + .9))
            b(Hc - 1.2, Hc + 1.2, 2.2, 2.4, metal, x=2.4)                           # martelo de trás
        elif t == 2:
            crescente(-1, 8.4, .11, .11, True); crescente(1, 7.4, .11, .11, True)
            for x in (-1, 1): b(H + 6.4, H + 7.6, .9, 1.4, '#c8c4cc', x=.9 * x)     # cravos no topo
        else:
            topo, base, ue = crescente(-1, 9.5, .12, .13, True)
            crescente(1, 8.4, .12, .13, True)
            for s_ in (-1, 1):                                                    # chama clara riscando a lâmina
                for (y, x) in ((Hc - 2.6, 4.6), (Hc + 1.8, 5.8), (Hc - .4, 7.2)): b(y, y + .9, 1.1, 1.4, '#ff6a40+luz', x=s_ * x)
            b(H + 1.4, H + 5, 3.6, 3.4, '#e8b040'); b(H + 2.4, H + 4, 1.4, 3.7, '#ff3020+luz')
    elif raca == 'meio_gigante':   # clava de tronco → malho de granito → pilar dos titãs
        if t == 1:
            b(-1.2, 1, 2.6, 2.6, '#7a7e88'); b(1, 9, 2.2, 2.2, '#6b4428')
            a.afina(9, 24, 3, 5.4, 5, '#7a4a2a', 5); b(24, 25.6, 5.2, 4.8, '#8a5a34')
            for y in (12, 19.6):
                b(y, y + 1.4, 4.6 + (y - 9) * .16, 5.6, '#6e7078')
                b(y + .3, y + 1.1, .8, 6, '#a8acb4', x=-(2.4 + (y - 9) * .08)); b(y + .3, y + 1.1, .8, 6, '#a8acb4', x=2.4 + (y - 9) * .08)
        else:
            b(-1.4, 1, 3, 3, '#7a7e88'); b(1, 15, 2.2, 2.2, '#6b4428')
            for y in ((4, 9) if t == 2 else (3, 6, 9, 12)): b(y, y + .7, 2.5, 2.5, '#6e7078' if t == 2 else '#e8b040')
            W, H, D = (10, 9, 8) if t == 2 else (12, 11, 9)
            b(15, 15 + H, W, D, '#8a8478' if t == 2 else '#9a968c')
            for y in (15.4, 15 + H - 1.6):
                b(y, y + 1.2, W + .4, D + .4, '#6e7078')
                for x in (-W / 3, 0, W / 3): b(y + .2, y + 1, .8, D + .8, '#a8acb4', x=x)
            if t == 3:   # runa espiral e cipó
                for (y0, y1, w, x) in ((18, 19, 5, 0), (18, 23, 1, 2), (22, 23, 4, .5), (20, 23, 1, -1), (20, 21, 2, 0)):
                    b(y0, y1, w, .5, '#c8c4b8', x=x, z=D / 2 + .1)
                for (y0, y1, w, x) in ((15.6, 25.6, .9, -W / 2 + 1), (24.4, 25.4, W - 3, -1), (16.4, 20.4, .9, W / 2 - 1.2), (19.6, 20.6, 3, W / 2 - 2.4)):
                    b(y0, y1, w, .5, '#6aa030', x=x, z=D / 2 + .15)                                # cipó na frente e atrás
                b(19.5, 21.5, 2, .6, '#3fe0d0+luz', z=D / 2 + .2)
    elif raca == 'draconiano':   # cimitarra de escama → alabarda de magma → lâmina do sopro ancestral
        if t == 1:
            # cimitarra larga: barriga para o lado do fio (+x, embaixo na diagonal) e ponta virando para cima
            b(-1.2, 1, 2.4, 2.4, '#e8b040'); b(1, 6, 1.6, 1.6, '#7a2a1c')
            for y in (2.2, 4): b(y, y + .6, 1.9, 1.9, '#4a1a12')
            b(6, 7.6, 5.2, 2, '#e8b040'); b(5.7, 7.9, 2.4, 2.4, '#e8b040'); b(6.3, 7.3, 1, 2.6, '#c83020')
            larg = [3.4, 3.8, 4.3, 4.7, 5.0, 5.0, 4.7, 4.1, 3.3]
            desv = [0, .15, .3, .35, .3, .1, -.3, -.9, -1.6]
            cores = ['#d8602a', '#e06a2c', '#e8742e', '#ee7e30', '#f28832', '#f49236', '#f69c3a', '#f8a63e', '#f8b044']
            for i, (w, x) in enumerate(zip(larg, desv)):
                y0 = 7.6 + i * 2.1
                b(y0, y0 + 2.3, w, 1, cores[i], x=x)
                b(y0, y0 + 2.3, .8, 1.02, '#fde2b0', x=x + w / 2 - .4)        # fio claro
                b(y0, y0 + 2.3, .7, 1.02, '#b8481c', x=x - w / 2 + .35)       # costas mais escuras
            a.afina(26.5, 30, 2.6, .4, 1, '#f8b044', 3, x0=-2.3, x1=-3.4)
            b(26.5, 28.2, .7, 1.02, '#fde2b0', x=-1.3)
        elif t == 2:
            b(-1, 1, 2, 2, '#e8b040'); b(1, 21, 1.6, 1.6, '#4a2e1c')
            for y in (3, 9, 15): b(y, y + .6, 1.9, 1.9, '#a02c20')
            b(18, 22, 3, 3, '#3a3440'); b(19.2, 20.8, 1.6, 3.2, '#ff8a20+luz')
            for (y0, y1, w, x) in ((18.4, 21.6, 2.6, -2.6), (17.4, 22.6, 2.2, -4.6), (16.6, 23.4, 1.6, -6.2)):
                b(y0, y1, w, 1.2, '#3a3440', x=x)
            b(17.8, 22.2, .6, 1.25, '#ff7a20+luz', x=-4.6); b(19, 21, .6, 1.25, '#ffb040+luz', x=-2.8)
            b(16.2, 23.8, .8, 1.25, '#c8ccd4', x=-7.2)
            b(19, 21, 2.4, 1, '#3a3440', x=2.4); a.afina(19.4, 20.6, 1, .3, .9, '#3a3440', 2, x0=4)
            a.afina(22, 27, 1.6, .3, 1.2, '#3a3440', 3)
        else:
            b(-1, 1, 2.2, 2.2, '#e8b040'); b(1, 7, 1.5, 1.5, '#6a1018')
            b(7, 8.6, 6, 2, '#2a1418'); b(6.8, 9, 2.2, 2.4, '#2a1418'); b(7.2, 8.4, 1.2, 2.6, '#ff3020+luz')
            for s_ in (-1, 1):   # guarda de asas de dragão
                b(8.6, 10.2, 1.2, 1.6, '#a01c24', x=3 * s_); b(10, 11.8, 1, 1.4, '#a01c24', x=3.8 * s_); b(5.4, 7, 1, 1.4, '#a01c24', x=3.2 * s_)
            for i in range(10):
                y0 = 8.6 + i * 2.2; w = 4.2 - .2 * i
                b(y0, y0 + 2.3, w, 1.1, '#a01c24')
                b(y0, y0 + 2.3, .9, 1.16, '#ffb030+luz' if i % 2 else '#ff6a20+luz', x=.4 * math.sin(i * 1.3))
                if i % 2 == 0: b(y0 + .4, y0 + 1.6, 1, 1, '#a01c24', x=-(w / 2 + .5)); b(y0 + 1.2, y0 + 2.2, 1, 1, '#c82c28', x=w / 2 + .5)
            a.afina(30.6, 34, 2.4, .3, 1.1, '#a01c24', 3)
    elif raca == 'morto_vivo':   # foice: madeira e ferro velho → caveira → caveira de olhos acesos e lâmina espectral
        haste = {1: '#6b4428', 2: '#3a2a22', 3: '#24242c'}[t]
        faixa = {1: '#a8a8a8', 2: '#e0c890', 3: '#3fe0d0+luz'}[t]
        suporte = {1: '#8a4a2a', 2: '#2a2a30', 3: '#2a2a30'}[t]
        lamina, sombra = {1: ('#e8dcc0', '#c4b48e'), 2: ('#e8dcc0', '#b8a47c'), 3: ('#5ff0e0+luz', '#1f8a86')}[t]
        b(-1, 1.2, 2.8, 2.8, '#5e3320' if t == 1 else '#2a2a30')
        if t == 3: b(-.6, .8, 3, 1.2, '#3fe0d0+luz')
        b(1.2, 25, 1.8, 1.8, haste)
        for y in ((7, 10) if t == 1 else (4, 7, 10, 13, 16)): b(y, y + .8, 2.15, 2.15, faixa)
        b(23.5, 28, 3.6, 3.6, suporte); b(28, 29, 2.8, 2.8, suporte)
        if t >= 2:
            for (x, y) in ((-2.4, 27.4), (2.4, 27.4), (-2.2, 24), (0, 29.4)): b(y, y + 1.2, 1, 1, suporte if t == 2 else '#3fe0d0', x=x)
            b(24.6, 28.6, 4.2, 4, 'osso', z=.2)                                                   # caveira
            olho = '#18181c' if t == 2 else '#3fe0d0+luz'
            b(26.6, 27.6, 1, .5, olho, x=-1, z=2.3); b(26.6, 27.6, 1, .5, olho, x=1, z=2.3)
            b(25.3, 26, .6, .5, '#18181c', z=2.3); b(24, 24.8, 3, 3.4, 'osso')                     # nariz e queixo
        seg = ((25.5, 28.6, 3.2, 3.0), (25, 28.2, 5.6, 2.6), (23.6, 27, 7.6, 2.2), (21.6, 25.4, 9.0, 2.0), (19.2, 23, 9.9, 1.8),
               (16.6, 20.6, 10.2, 1.6), (14.2, 17.6, 10.0, 1.4), (12.4, 15, 9.5, 1.1))
        k = 1.0 + .08 * (t - 1)
        for i, (y0, y1, x, w) in enumerate(seg):
            b(y0 * k - 2 * (k - 1) * 10, y1 * k - 2 * (k - 1) * 10, w, 1.3, lamina, x=x * k)
            b(y0 * k - 2 * (k - 1) * 10, y1 * k - 2 * (k - 1) * 10, .5, 1.36, sombra, x=x * k - w / 2 + .25)          # fio interno
    elif raca == 'tritao':   # lança com coral → lança de jade com guarda → tridente dourado
        haste = {1: '#7a4a2a', 2: '#2f8a84', 3: '#2f8a84'}[t]
        ouro, jade, jade2 = '#e8b040', '#7fe0b8', '#4fb894'
        b(-1, 1.2, 2.4, 2.4, {1: '#5a3a22', 2: jade, 3: ouro}[t])
        if t == 3: b(-.4, .6, 1, 2.6, '#3fe0d0+luz')
        b(1.2, 24, 1.5, 1.5, haste)
        if t >= 2:
            for y in (2, 9, 16): b(y, y + .7, 1.8, 1.8, ouro if t == 3 else jade2)
        if t == 1:   # coral vermelho enrolado na haste
            for (y0, y1, w, x) in ((8.4, 9.4, 4.6, 0), (7.4, 8.4, .9, -2), (9.4, 11, .9, 2), (10.2, 11, 2.2, -1.6), (6.4, 7.4, .9, 1.6),
                                   (11, 12.2, .9, -2.4), (9.6, 10.4, 1.6, 2.8)):
                b(y0, y1, w, .9, '#d8443c', x=x)
        if t == 1:
            b(23.5, 25.5, 2, 2, '#5a5a60')
            a.afina(25.5, 28.5, 1.2, 4, 1.2, '#9aa0a8', 2); a.afina(28.5, 35, 4, .3, 1.2, '#9aa0a8', 5)
            b(26, 32, .6, 1.3, '#70767e')
        elif t == 2:
            b(22.6, 24.6, 7, 1.6, haste); b(23, 24.2, 1.8, 1.8, jade, x=-4); b(23, 24.2, 1.8, 1.8, jade, x=4)
            b(22.4, 25.2, 2.6, 2.6, ouro); b(23.2, 24.4, 1.2, 2.8, '#3fe0d0')
            a.afina(25.2, 28.4, 1.4, 4.6, 1.3, jade, 2); a.afina(28.4, 36, 4.6, .3, 1.3, jade, 5)
            b(26, 33, .6, 1.4, jade2)
        else:
            b(21.6, 23.8, 10, 1.9, ouro); b(21.2, 24.2, 3, 2.6, ouro); b(22, 23.4, 1.4, 2.8, '#3fe0d0+luz')
            for x in (-4.2, 0, 4.2):
                top = 32 if x == 0 else 29.5
                b(23.8, top, 1.4, 1.4, jade, x=x); a.afina(top, top + 3, 2.4, .3, 1.4, jade, 2, x0=x)
                b(top - 1.6, top - .6, 1, 1.2, jade2, x=x + (1 if x >= 0 else -1))
                b(top + .6, top + 2.4, .5, 1.5, '#a8fff0+luz', x=x)
            for s_ in (-1, 1): b(22, 26, .9, 1.6, ouro, x=5.1 * s_); b(26, 27, 1.8, 1.6, ouro, x=4.6 * s_)   # volutas de ouro
    elif raca == 'licantropo':   # manopla: couro e ferro → azul com lua → prata com gema e quatro garras
        corpo = {1: '#6a4028', 2: '#2a3c7a', 3: '#2a3c7a'}[t]
        moldura = {1: '#6e7078', 2: '#6e7078', 3: '#b8bcc8'}[t]
        W, D = (6, 4) if t < 3 else (7, 4.6)
        b(0, 7, W, D, corpo)
        b(-.6, 1, W + .6, D + .6, moldura); b(6, 7.8, W + .6, D + .6, moldura)
        b(0, 7, .8, D + .4, moldura, x=-W / 2); b(0, 7, .8, D + .4, moldura, x=W / 2)
        for x in (-W / 2, W / 2):
            for y in (-.2, 6.6): b(y, y + .8, .9, D + .9, '#a8acb4', x=x)                         # rebites
        if t == 2:
            b(2, 5.4, 3.6, .4, '#1a2550', z=D / 2 + .1)
            b(2.6, 4.8, .8, .5, '#f0e090', x=-.9, z=D / 2 + .3); b(2.2, 2.9, 1.4, .5, '#f0e090', x=-.2, z=D / 2 + .3); b(4.5, 5.2, 1.4, .5, '#f0e090', x=-.2, z=D / 2 + .3)
        if t == 3:
            b(1.6, 5.8, 4.2, .6, '#b8bcc8', z=D / 2 + .1); b(2.2, 5.2, 3, 1.2, '#4a7cf0+luz', z=D / 2 + .4); b(4.2, 5, 1, 1.3, '#cfe0ff+luz', x=-.6, z=D / 2 + .5)
        garras = (-2, 0, 2) if t < 3 else (-2.7, -.9, .9, 2.7)
        L = {1: 9.5, 2: 11.5, 3: 13}[t]
        for x in garras:
            b(7.8, 9, 1.6, 1.6, moldura, x=x)
            a.afina(9, 9 + L, 1.4, .2, 1.1, '#c8ccd4', 5, x0=x, x1=x - .6)
            b(9, 9 + L * .7, .4, 1.15, '#9a9ea8', x=x + .35)
    elif raca == 'vampiro':   # adaga de prata → espada de sangue com ganchos → lâmina escura com ganchos duplos
        prata, rubi = '#b8b8c0', '#e02030'
        b(-1.2, 1, 2.2, 2.2, prata if t == 1 else rubi)
        if t >= 2: b(.8, 1.6, 1.6, 1.6, prata)
        b(1, 6, 1.4, 1.4, '#7a3a30' if t == 1 else '#3a3036'); 
        for y in (2, 3.6, 5): b(y, y + .5, 1.6, 1.6, '#4a2420')
        G = 1.0 + .1 * (t - 1)
        b(6, 7.6, 8 * G, 1.6, prata)
        if t == 1:
            for s_ in (-1, 1): b(6.2, 7.4, .8, 1.7, '#c4202c', x=3 * s_)
        else:
            b(5.8, 8, 2.2, 2.4, rubi)
            for s_ in (-1, 1):
                b(4.4, 6, 1, 1.2, prata, x=4.2 * G * s_); b(3.6, 4.4, 2, 1.2, prata, x=3.6 * G * s_)          # gancho de baixo
                b(7.6, 9.2, 1, 1.2, prata, x=4.6 * G * s_); b(9.2, 10, 1.8, 1.2, prata, x=4.1 * G * s_)       # gancho de cima
                if t == 3:
                    b(4.6, 7.6, .8, 1, '#2a2a30', x=5.6 * s_); b(4, 4.8, 1.6, 1, '#2a2a30', x=6.1 * s_)
                    b(9.6, 11, .9, 1.1, prata, x=2.4 * s_)
        L = {1: 22, 2: 28, 3: 31}[t]
        cor, fio = {1: ('#a8aab0', '#c4202c'), 2: ('#c4202c', '#7a1018'), 3: ('#6a0a14', '#ff3040+luz')}[t]
        a.afina(7.6, L, 2.6 * G, 1.9 * G, .8, cor, 4); a.afina(L, L + 4, 1.9 * G, .2, .8, cor, 3)
        b(8.6, L - 1, .5, .9, fio)
        if t >= 2:
            for s_ in (-1, 1): b(9, L - 1, .3, .85, fio if t == 3 else '#ff5060', x=s_ * 1.05 * G)
    elif raca == 'mumia':   # gancho de arenito → ouro e lápis → ouro, turquesa e escaravelho alado
        lamina, inlay = {1: ('#d8b880', '#a88a58'), 2: ('#e8b040', '#2850b0'), 3: ('#e8b040', '#38c8b0+luz')}[t]
        b(-1.2, 1, 2.6, 2.6, '#d8b880' if t == 1 else '#e8b040')
        if t >= 2: b(-.6, .4, 1.2, 2.8, '#2850b0' if t == 2 else '#38c8b0')
        b(1, 10, 1.8, 1.8, '#6b4428' if t == 1 else '#2850b0')
        for y in ((3, 6) if t == 1 else (2, 3.6, 5.2, 6.8, 8.4)): b(y, y + .8, 2.1, 2.1, '#d8b880' if t == 1 else '#e8b040')
        b(9.6, 12.2, 3, 3, '#d8b880' if t == 1 else '#e8b040')
        if t >= 2: b(10.4, 11.4, 1, 3.2, '#2850b0' if t == 2 else '#38c8b0')
        b(12.2, 20, 3, 1.6, lamina); b(12.6, 19.6, .8, 1.66, inlay, x=-.8)
        gancho = ((20, 23, .6, 3.2), (22.6, 25.2, 2.0, 3.2), (24.4, 26.6, 3.8, 3.0), (25.4, 27.2, 5.8, 2.8), (25.4, 27, 7.8, 2.4),
                  (24.4, 26.2, 9.4, 2.0), (22.8, 24.8, 10.4, 1.6), (21.4, 23.2, 10.8, 1.2))
        k = 1.0 + .07 * (t - 1)
        for (y0, y1, x, w) in gancho:
            b(y0, y1, w * k, 1.6, lamina, x=x * k)
            b(y0 + .1, y1 - .1, .7, 1.66, inlay, x=x * k - w * k / 2 + .45)
        if t == 3:   # escaravelho alado na guarda
            b(10, 13, 2.6, 1.8, '#3050c0', z=1.6); b(12.6, 13.4, 1.4, 1.6, '#3050c0', z=1.6)
            for s_ in (-1, 1):
                b(10.4, 12.6, 2.6, .5, '#f0f0f0', x=2.6 * s_, z=1.2); b(10.8, 12.2, 1.8, .5, '#7fb0f0', x=4.4 * s_, z=1.2)
                b(11.2, 11.9, 1.2, .5, '#2850b0', x=5.6 * s_, z=1.2)
    elif raca == 'saci':
        L = 28 * G
        a.cabo(0, L, 1.6, [y for y in (5, 10, 15, 20, 25) if y < L], faixa='no')
        b(22, 23.2, 2.1, 2.1, 'acento'); b(18.6, 22, .5, .4, 'acento', x=1.3); b(19.4, 22, .5, .4, 'acento', x=1.9)
        if t >= 2:
            for y in (3, 8, 13, 18): b(y, y + .5, 1.9, 1.9, 'branco')
        if t == 3:
            for i, w in enumerate((2, 3, 4, 5.2)): b(L + i * 1.1, L + i * 1.1 + 1, w, w * .6, 'luz', x=.3 * (i % 2))
            b(L + 4.4, L + 5.4, 1.4, 1.4, 'gema')
        else: b(L, L + 1, 1.8, 1.8, 'no')
    elif raca == 'anansi':
        a.cabo(0, 6, 1.2, (1, 2.4, 3.8, 5.2), faixa='acento'); b(-.6, .4, 1.6, 1.6, 'metal')
        b(6, 8.4, 2.6, 2.6, 'gema' if t >= 2 else 'metal')
        for s in (-1, 1):
            for j, yy in enumerate((6.4, 7.6)):
                b(yy, yy + .5, 2.8, .5, 'metal', x=2.6 * s); b(yy - 1.8 + j * .6, yy + .5, .5, .5, 'metal', x=4 * s)
        L = 30 * G
        a.afina(8.4, L, 1.2, .8, 1, 'metal', 3); a.afina(L, L + 3, .8, .2, 1, 'metal', 2)
        b(10, 11.6, .5, 1.05, 'preto')                                               # olho da agulha
        if t >= 2: b(12, L - 2, .35, 1.1, 'luz')
        if t == 3:
            for y in (13, 18, 23): b(y, y + .5, 4, .4, 'acento'); b(y + .5, y + 1.6, .4, .4, 'luz', x=-2)
    elif raca == 'kitsune':
        a.cabo(0, 6, 1.4, (1.5, 3.5), faixa='acento'); b(5.6, 7, 2, 2, 'acento' if t < 3 else 'gema')
        topo = 19 if t < 3 else 21
        for i, y in enumerate(range(7, topo)):
            f = (y - 7) / (topo - 7)
            w = 2 + 15 * math.sin(f * math.pi / 2 * .95)
            b(y, y + 1, w, .6, 'papel')
        b(topo, topo + 1, 15, .7, 'acento'); b(topo - 1.4, topo - .4, 16, .65, 'acento')
        for x in (-6, -3, 0, 3, 6): b(8.5 + abs(x) * .4, topo, .4, .8, 'cabo', x=x)
        for x in (-4.5, 1.5, 4.5): b(topo - 5, topo - 3.6, 1.4, .7, 'acento', x=x)
        if t >= 2:
            for x in (-6.5, -2, 2.5, 6.8): b(topo + 1, topo + 2.2, .9, .9, 'luz', x=x)
    elif raca == 'valhalla':
        L = 24 * G
        a.cabo(0, L, 1.3, (2, 12, 22), faixa='acento'); b(-.6, .4, 1.8, 1.8, 'acento')
        b(L - 1, L + 1.2, 1.9, 1.9, 'acento')
        W = 3.4 if t < 3 else 4
        a.afina(L + 1.2, L + 3.4, 1.2, W, 1, 'metal', 2); a.afina(L + 3.4, L + 10 * G, W, .4, 1, 'metal', 5)
        if t >= 2:
            for s in (-1, 1): b(L - .5, L + .5, 2, 1, 'acento', x=1.9 * s); b(L + .5, L + 1.8, .8, .9, 'acento', x=2.6 * s)
            b(L + 3, L + 8, .35, 1.1, 'luz')
        if t == 3: b(L - .8, L + 1, 1.3, 2.4, 'gema')
    elif raca == 'arboreo':
        for i in range(12):
            y = i * 2.1; b(y, y + 2.3, 1.9 - .03 * i, 1.9 - .03 * i, 'cabo', x=.7 * math.sin(i * .9))
        top = 25.2
        b(top, top + 1.2, 5.2, 2.2, 'cabo')
        for s in (-1, 1): b(top + 1.2, top + 4.8, 1.1, 2, 'cabo', x=2.1 * s); b(top + 4.8, top + 6, 1.4, 1.6, 'cabo', x=1.4 * s)
        b(top + 1.2, top + 4.6, 2.8, 2.8, 'gema')
        folhas = [(14, -1.8), (20, 1.9)] + ([(8, 1.8), (23, -2)] if t >= 2 else [])
        for (y, x) in folhas: b(y, y + 1.2, 2, .5, 'folha', x=x)
        if t == 3:
            for i in range(0, 11, 2): b(i * 2.1 + .5, i * 2.1 + 1.5, .4, 2.0, 'luz', x=.7 * math.sin(i * .9))
            b(top + 6, top + 7, .8, .8, 'folha', x=-1.5); b(top + 6.2, top + 7.2, .8, .8, 'folha', x=1.6)
    return a

# ------------------------------------------------------------------ textura

def mul(c, f): return tuple(max(0, min(255, round(v * f))) for v in c)
def mistura(a, b, t): return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))

LADRILHOS = ['metal', 'fio', 'ferro', 'cabo', 'couro', 'acento', 'gema', 'luz', 'osso', 'pedra', 'papel', 'preto', 'folha', 'no', 'branco', 'ferrugem']

def ruido(x, y, s):
    h = (x * 374761393 + y * 668265263 + s * 2246822519) & 0xffffffff
    h = ((h ^ (h >> 13)) * 1274126177) & 0xffffffff
    return ((h ^ (h >> 16)) & 0xffff) / 0xffff

def textura(raca, t, extras=()):
    metal, cabo, acento, gema = PALETA.get(raca, PALETA['humano'])[t - 1]
    gema = gema or acento
    cores = dict(metal=metal, fio=mistura(metal, (255, 255, 245), .55), ferro=mul(metal, .62), cabo=cabo,
                 couro=mul(cabo, .72), acento=acento, gema=gema, luz=mistura(gema, (255, 255, 235), .45),
                 osso=(226, 214, 186), pedra=(150, 146, 156) if t < 3 else (172, 156, 182), papel=mul(metal, 1.05),
                 preto=(28, 24, 30), folha=(96, 168, 70) if t < 3 else (120, 210, 96), no=mul(cabo, .78),
                 branco=(236, 236, 236), ferrugem=(150, 84, 46))
    nomes = LADRILHOS + [e for e in extras if e not in LADRILHOS]
    for e in nomes:
        if e.startswith('#'): cores[e] = tuple(int(e[i:i + 2], 16) for i in (1, 3, 5))   # cor própria da peça
    cols = 4 if len(nomes) <= 16 else 8
    img = Image.new('RGBA', (cols * 16, cols * 16))
    px = img.load()
    for i, nome in enumerate(nomes):
        c = cores[nome]; ox, oy = (i % cols) * 16, (i // cols) * 16
        for y in range(16):
            for x in range(16):
                f = 1.0 + (.06 if nome in ('metal', 'fio', 'gema', 'luz') or nome.startswith('#') else .1) * (ruido(x, y, i) - .5)
                if nome in ('cabo', 'no') and (x * 3 + y // 5) % 7 == 0: f *= .9          # veio
                if nome == 'couro' and (x + y) % 5 == 0: f *= .86                          # trama
                if nome == 'pedra' and ruido(x, y, 9) > .9: f *= .8
                if nome == 'papel' and (x - y) % 6 == 0: f *= .9
                if y == 0 or x == 0: f *= 1.16                                            # borda iluminada
                elif y == 15 or x == 15: f *= .78                                          # borda de sombra
                px[ox + x, oy + y] = mul(c, f) + (255,)
    return img

def uv_ladrilho(mat, nomes):
    cols = 4 if len(nomes) <= 16 else 8; tam = 16 / cols
    i = nomes.index(mat); ox, oy = (i % cols) * tam, (i // cols) * tam
    return [round(ox + .05, 3), round(oy + .05, 3), round(ox + tam - .05, 3), round(oy + tam - .05, 3)]

def materiais(arma):
    extras = []
    for (_, _, mat) in arma.pecas:
        m = mat.split('+')[0]
        if m not in LADRILHOS and m not in extras: extras.append(m)
    return LADRILHOS + extras

# ------------------------------------------------------------------ modelo

BASE = 1.15
GRANDES = {'meio_gigante': 1.35, 'orc': 1.3, 'morto_vivo': 1.3, 'tritao': 1.3, 'anao': 1.25, 'valhalla': 1.3, 'arboreo': 1.25, 'saci': 1.2}

def lado_do_fio(m):
    """Média do deslocamento em x das peças fora do cabo: < −0,3 quer dizer lâmina/cabeça no lado −x."""
    sx = sv = 0
    for el in m['elements']:
        (x0, y0, z0), (x1, y1, z1) = el['from'], el['to']
        if x1 - x0 <= 2.3 and abs((x0 + x1) / 2 - 8) < .6: continue
        v = (x1 - x0) * (y1 - y0) * (z1 - z0); sx += v * ((x0 + x1) / 2 - 8); sv += v
    return sx / sv if sv else 0

def display(raca, fio_neg=False):
    # Os modelos são feitos em pé (cabo embaixo, ponta em cima); a espada vanilla é desenhada na diagonal.
    # Calibrado no jogo: 1ª pessoa [0, 90, 70] (Teste F, fio para a frente) e menor para ficar menos colada;
    # 3ª pessoa com o mesmo giro de 180° no eixo da lâmina.
    # A mão esquerda é o espelho da direita (y e z com sinal trocado).
    k = GRANDES.get(raca, BASE); s = lambda v: [round(v * k, 3)] * 3
    g = 90 if fio_neg else -90
    return {
        # lâmina no lado −x (machados, khopesh): gira 180° no eixo do cabo para o fio ficar para a frente
        'thirdperson_righthand': {'rotation': [0, -g, 10], 'translation': [0, 4, .5], 'scale': s(.85)},
        'thirdperson_lefthand': {'rotation': [0, g, -10], 'translation': [0, 4, .5], 'scale': s(.85)},
        'firstperson_righthand': {'rotation': [0, -g, 70], 'translation': [1.13, 3.2, 1.13], 'scale': s(.56)},
        'firstperson_lefthand': {'rotation': [0, g, -70], 'translation': [1.13, 3.2, 1.13], 'scale': s(.56)},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': s(.5)},
        'head': {'rotation': [0, 180, 0], 'translation': [0, 13, 7], 'scale': [1, 1, 1]},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
        'gui': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
    }

C45 = math.cos(math.radians(45))

# ------------------------------------------------------------------ volume
# Os desenhos foram feitos com lâminas de espessura 1 numa arma de ~30 de comprimento; depois de escalar
# para 16 isso dá meio pixel: de lado e de cima a arma some, e na mão parece um recorte 2D. Esta passada
# engrossa tudo de forma coerente (a ordem das profundidades não muda, então enfeites continuam por cima):
#   • profundidade: g(p) multiplica por ESP até ESP_LIM e depois soma 1:1 (cabeças grossas não explodem);
#   • cabos, faixas e pomos redondos ficam ~30% mais grossos nos dois eixos;
#   • lâminas largas viram seção em losango: miolo estreito na espessura toda e abas a 55% (fio mais fino);
#   • frisos estreitos na borda de uma lâmina acompanham a espessura do fio, não a do miolo.
ESP, ESP_LIM, REDONDO, ABA = 2.4, .75, 1.3, .55

def _g(p):
    a = abs(p); v = ESP * a if a <= ESP_LIM else ESP * ESP_LIM + (a - ESP_LIM)
    return math.copysign(v, p)

def volume(pecas):
    info = []
    for (a, b_, mat) in pecas:
        w, d, h = b_[0] - a[0], b_[2] - a[2], b_[1] - a[1]
        cx, cz = (a[0] + b_[0]) / 2, (a[2] + b_[2]) / 2
        redondo = abs(w - d) < .3 and abs(cz) < .05 and 1.2 <= w <= 3.2
        lamina = not redondo and w >= 1.8 and d <= 1.3 and h >= .9
        info.append((a, b_, mat, w, d, h, cx, cz, redondo, lamina))
    lams = []   # (x0, x1, y0, y1, d original, meia espessura do miolo, x do miolo)
    for (a, b_, mat, w, d, h, cx, cz, r, l) in info:
        if l: lams.append((a[0], b_[0], a[1], b_[1], d, (_g(b_[2]) - _g(a[2])) / 2, cx, w * .25))
    out = []
    for (a, b_, mat, w, d, h, cx, cz, redondo, lamina) in info:
        if redondo:
            hw = w / 2 * REDONDO
            out.append(((cx - hw, a[1], -hw), (cx + hw, b_[1], hw), mat)); continue
        z0, z1 = _g(a[2]), _g(b_[2])
        if lamina:
            meio = (z1 - z0) / 2; mz = (z0 + z1) / 2
            out.append(((a[0], a[1], mz - meio * ABA), (b_[0], b_[1], mz + meio * ABA), mat))   # abas (fio)
            q = w * .25
            out.append(((cx - q, a[1], z0), (cx + q, b_[1], z1), mat))                          # miolo
            continue
        if w < 1.2 and abs(cz) < .05:   # friso ou incrustação sobre uma lâmina
            ym = (a[1] + b_[1]) / 2
            for (x0, x1, y0, y1, dd, meio_l, mx, q) in lams:
                if not (y0 - .2 <= ym <= y1 + .2 and x0 - .7 <= cx <= x1 + .7): continue
                if abs(cx - mx) <= q + .1:            # em cima do miolo: sempre saltado
                    if d >= dd - .05: m = max(z1, meio_l + .2); z0, z1 = -m, m
                elif d <= dd + .25:                   # na aba (borda): fino como o fio
                    m = meio_l * ABA + .12; z0, z1 = -m, m
                break
        out.append(((a[0], a[1], z0), (b_[0], b_[1], z1), mat))
    return out

def modelo(chave, arma, tier, ajuste=None, nomes_fixos=None):
    nomes = nomes_fixos or materiais(arma); cols = 4 if len(nomes) <= 16 else 8
    """Escala a arma para caber no quadrado 0–16 depois de girar −45° em z e grava os elementos."""
    if not getattr(arma, 'com_volume', False):
        arma.pecas = volume(arma.pecas); arma.com_volume = True
    pts = []
    for (a, b_, _) in arma.pecas:
        for x in (a[0], b_[0]):
            for y in (a[1], b_[1]): pts.append(((x + y) * C45, (-x + y) * C45))   # giro de −45°
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    if ajuste: s, tx, ty = ajuste       # mesma escala e posição entre estados (arco puxando)
    else:
        s = 15.4 / max(max(xs) - min(xs), max(ys) - min(ys))
        cx, cy = (max(xs) + min(xs)) / 2 * s, (max(ys) + min(ys)) / 2 * s
        tx, ty = 8 - (cx * C45 - cy * C45), 8 - (cx * C45 + cy * C45)     # inverso do giro, para centrar em (8, 8)
    els = []
    for (a, b_, mat) in arma.pecas:
        f = [round(a[0] * s + tx, 3), round(a[1] * s + ty, 3), round(8 + a[2] * s, 3)]
        tt = [round(b_[0] * s + tx, 3), round(b_[1] * s + ty, 3), round(8 + b_[2] * s, 3)]
        luz_propria = mat.endswith('+luz'); mat = mat.split('+')[0]
        uv = uv_ladrilho(mat, nomes)
        el = {'from': f, 'to': tt, 'rotation': {'angle': -45, 'axis': 'z', 'origin': [8, 8, 8]},
              'faces': {fc: {'uv': uv, 'texture': '#0'} for fc in ('north', 'east', 'south', 'west', 'up', 'down')}}
        if (tier == 3 and mat in ('gema', 'luz')) or luz_propria: el['light_emission'] = 12
        if mat == 'luz' or luz_propria: el['shade'] = False
        els.append(el)
    modelo.ajuste = (s, tx, ty)
    return {'credit': 'REINOS · scripts/armas_3d.py', 'texture_size': [cols * 16, cols * 16],
            'textures': {'0': f'reinos:item/armas/{chave}', 'particle': f'reinos:item/armas/{chave}'},
            'gui_light': 'front', 'elements': els}

# ------------------------------------------------------------------ arco do elfo

def desenho_arco(t, puxada):
    """Arco do elfo de pé: corda no eixo y, arco curvado para −x (vira cima/esquerda, como o arco do jogo).
    puxada 0 = parado; 1–3 = estados de puxar (a corda recua para +x e a flecha aparece)."""
    a = Arma(); b = a.b
    madeira, ponta, gema = {1: ('#7a4a2a', '#5aa030', None), 2: ('#c8d0dc', '#4aa8ff+luz', '#4aa8ff+luz'),
                            3: ('#e8e0cc', '#5aa030', '#3fd060+luz')}[t]
    L, c = 26.0, 13.0
    A = 4.6 + .45 * puxada
    n = 13
    for i in range(n):
        y0, y1 = L * i / n, L * (i + 1) / n
        ym = (y0 + y1) / 2
        x = -A * (1 - ((ym - c) / c) ** 2)
        w = 1.5 if t < 3 else 1.6
        b(y0, y1 + .2, w, 1.4, madeira, x=x)
        if t == 2 and i in (2, 10): b(y0, y1, w + .5, 1.6, '#8a96a8', x=x)          # placas de mithril
    b(c - 2.2, c + 2.2, 2.4, 2, '#5a3a22' if t == 1 else ('#6a7a90' if t == 2 else '#c8bca0'), x=-A)   # empunhadura
    if gema: b(c - .9, c + .9, 1.4, 2.4, gema, x=-A - .2)
    for y in (0, L):   # pontas
        if t == 1: b(y - .6, y + .6, 1.6, .6, ponta, x=-.9); b(y - .4, y + .8, .8, .6, ponta, x=-1.8)
        elif t == 2: b(y - .7, y + .7, 1, 1.6, ponta, x=-.2)
        else: b(y - .6, y + .6, 1.4, .6, ponta, x=-1); b(y - .8, y + .4, 1, 1.5, '#e8e0cc', x=.2)
    if t == 3:   # cipós
        for (y, x) in ((5, -3), (8.5, -4.2), (17.5, -4.2), (21, -3)): b(y, y + 1.2, 1.2, .6, '#5aa030', x=x)
    d = (0, 1.6, 3.2, 4.6)[puxada]
    m = 8
    for i in range(m):   # corda
        y0, y1 = L * i / m, L * (i + 1) / m
        ym = (y0 + y1) / 2
        b(y0, y1, .35 + d * (L / m) / c, .35, '#e8e0c8', x=d * (1 - abs(ym - c) / c))    # largura cobre o desvio, sem vão
    if puxada:   # flecha encaixada
        comp = A + 2.6 + d
        b(c - .25, c + .25, comp, .35, '#8a6a40', x=(d - (A + 2.6)) / 2)
        b(c - .7, c + .7, 1.2, .4, '#c8ccd4', x=-(A + 2.6) - .4)
        b(c - .6, c + .6, 1.2, .3, '#f0f0f0', x=d - .4)
    return a

ARCO_DISPLAY = {
    'thirdperson_righthand': {'rotation': [-80, 260, -85], 'translation': [-1, -2, 2.5], 'scale': [1.05] * 3},
    'thirdperson_lefthand': {'rotation': [-80, -280, 85], 'translation': [-1, -2, 2.5], 'scale': [1.05] * 3},
    'firstperson_righthand': {'rotation': [0, 90, 70], 'translation': [1.13, 3.2, 1.13], 'scale': [.68] * 3},
    'firstperson_lefthand': {'rotation': [0, -90, -70], 'translation': [1.13, 3.2, 1.13], 'scale': [.68] * 3},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [.5] * 3},
    'head': {'rotation': [0, 180, 0], 'translation': [0, 13, 7], 'scale': [1] * 3},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [1] * 3},
    'gui': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1] * 3},
}

# ------------------------------------------------------------------ ícone do inventário

def icone(m, tex):
    """Ícone 32x32 em pixel art tirado do próprio modelo, visto de frente: cada pixel pega a peça mais à
    frente, com luz na borda de cima/esquerda, sombra na de baixo/direita e contorno escuro."""
    S = 32
    els = []
    tw = tex.width
    for e in m['elements']:
        (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
        u = e['faces']['south']['uv']
        cor = tex.getpixel((int((u[0] + u[2]) / 2 * tw / 16), int((u[1] + u[3]) / 2 * tw / 16)))[:3]
        if x1 - x0 < .55: x0, x1 = (x0 + x1) / 2 - .28, (x0 + x1) / 2 + .28     # peça fina (corda) não some no ícone
        if y1 - y0 < .55: y0, y1 = (y0 + y1) / 2 - .28, (y0 + y1) / 2 + .28
        els.append((x0, y0, x1, y1, z1, cor))
    img = Image.new('RGBA', (S, S)); px = img.load()
    for py in range(S):
        for pxx in range(S):
            X, Y = (pxx + .5) / 2, 16 - (py + .5) / 2
            dx, dy = X - 8, Y - 8                                    # desfaz o giro de −45° em volta de (8, 8)
            lx, ly = 8 + dx * C45 - dy * C45, 8 + dx * C45 + dy * C45
            melhor = None
            for (x0, y0, x1, y1, z1, cor) in els:
                if x0 <= lx <= x1 and y0 <= ly <= y1 and (melhor is None or z1 > melhor[0]):
                    melhor = (z1, cor, x0, y0, x1, y1)
            if melhor:
                z1, cor, x0, y0, x1, y1 = melhor
                borda = .45
                f = 1.0
                if ly > y1 - borda or lx < x0 + borda: f = 1.18
                if ly < y0 + borda or lx > x1 - borda: f = .78
                px[pxx, py] = mul(cor, f) + (255,)
    cont = img.copy(); cp = cont.load()
    for py in range(S):
        for pxx in range(S):
            if px[pxx, py][3]: continue
            viz = [px[q] for q in ((pxx + 1, py), (pxx - 1, py), (pxx, py + 1), (pxx, py - 1)) if 0 <= q[0] < S and 0 <= q[1] < S and px[q][3]]
            if viz: cp[pxx, py] = mul(min(viz, key=lambda c: sum(c[:3]))[:3], .35) + (255,)
    return cont

def modelo_ref(k): return {'type': 'minecraft:model', 'model': f'reinos:item/armas/{k}'}

def com_icone(k, resto):
    """Inventário usa o ícone 2D; mão, chão e moldura usam o modelo 3D."""
    return {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context',
                      'cases': [{'when': ['gui'], 'model': modelo_ref(k + '_gui')}], 'fallback': resto}}

def gravar_png(data, caminho, img):
    buf = io.BytesIO(); img.save(buf, 'PNG'); data[caminho] = buf.getvalue()

def main():
    so = None
    if '--racas' in sys.argv: so = sys.argv[sys.argv.index('--racas') + 1].split(',')
    with zipfile.ZipFile(PACK) as z: data = {n: z.read(n) for n in z.namelist() if not n.endswith('/')}
    gerados = []
    base = 'assets/reinos/'
    for raca in RACAS + ['elfo']:
        if so and raca not in so: continue
        for t in (1, 2, 3):
            k = f'{raca}_{t}'
            if raca == 'elfo':
                estados = [desenho_arco(t, p) for p in range(4)]
                tudo = Arma(); [tudo.pecas.extend(e.pecas) for e in estados]
                tex = textura(raca, t, materiais(tudo)[len(LADRILHOS):])
                gravar_png(data, f'{base}textures/item/armas/{k}.png', tex)
                aj = None
                for p, arma in enumerate(estados):
                    # todos os estados usam a mesma grade de materiais (a do conjunto inteiro)
                    m = modelo(k if p == 0 else f'{k}_puxando_{p - 1}', arma, t, aj, materiais(tudo)); aj = aj or modelo.ajuste
                    m['textures'] = {'0': f'reinos:item/armas/{k}', 'particle': f'reinos:item/armas/{k}'}
                    m['display'] = ARCO_DISPLAY
                    nome = k if p == 0 else f'{k}_puxando_{p - 1}'
                    data[f'{base}models/item/armas/{nome}.json'] = json.dumps(m, separators=(',', ':')).encode()
                    if p == 0: m0 = m
                    gerados.append((nome, len(m['elements'])))
                maos = {'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_false': modelo_ref(k),
                        'on_true': {'type': 'minecraft:range_dispatch', 'property': 'minecraft:use_duration', 'scale': 0.05,
                                    'entries': [{'threshold': 0.65, 'model': modelo_ref(f'{k}_puxando_1')},
                                                {'threshold': 0.9, 'model': modelo_ref(f'{k}_puxando_2')}],
                                    'fallback': modelo_ref(f'{k}_puxando_0')}}
            else:
                arma = desenho(raca, t); tex = textura(raca, t, materiais(arma)[len(LADRILHOS):])
                gravar_png(data, f'{base}textures/item/armas/{k}.png', tex)
                m0 = modelo(k, arma, t); m0['display'] = display(raca, lado_do_fio(m0) < -.3)
                data[f'{base}models/item/armas/{k}.json'] = json.dumps(m0, separators=(',', ':')).encode()
                gerados.append((k, len(m0['elements'])))
                maos = modelo_ref(k)
                if raca == 'tritao':   # tridente: ao carregar o arremesso a ponta vira para a frente
                    mt = dict(m0); disp = json.loads(json.dumps(m0['display']))
                    disp['thirdperson_righthand']['rotation'] = [0, 90, -170]; disp['thirdperson_lefthand']['rotation'] = [0, -90, 170]
                    mt['display'] = disp
                    data[f'{base}models/item/armas/{k}_carregando.json'] = json.dumps(mt, separators=(',', ':')).encode()
                    maos = {'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_false': modelo_ref(k), 'on_true': modelo_ref(f'{k}_carregando')}
            gravar_png(data, f'{base}textures/item/armas/{k}_gui.png', icone(m0, tex))
            data[f'{base}models/item/armas/{k}_gui.json'] = json.dumps({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'reinos:item/armas/{k}_gui'}}).encode()
            data[f'{base}items/armas/{k}.json'] = json.dumps(com_icone(k, maos), indent=1).encode()
    tmp = PACK.with_suffix('.tmp')
    with zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for n, b in sorted(data.items()): z.writestr(n, b)
    tmp.replace(PACK)
    n = [g[1] for g in gerados]
    print(f'Armas 3D: {len(gerados)} modelos, {min(n)}–{max(n)} blocos (média {sum(n) // len(n)}); pack com {PACK.stat().st_size // 1024} KB')
    if '--previa' in sys.argv: previa(sys.argv[sys.argv.index('--previa') + 1], [g[0] for g in gerados if '_puxando' not in g[0]], data)

def previa(dest, chaves, data):
    from previa_3d import faces_modelo, desenhar
    W = 230; racas = sorted({k.rsplit('_', 1)[0] for k in chaves}, key=(RACAS + ['elfo']).index)
    out = Image.new('RGB', (W * len(racas), W * 3), (66, 70, 84))
    for i, r in enumerate(racas):
        for t in (1, 2, 3):
            k = f'{r}_{t}'
            m = json.loads(data[f'assets/reinos/models/item/armas/{k}.json'])
            tex = Image.open(io.BytesIO(data[f'assets/reinos/textures/item/armas/{k}.png'])).convert('RGBA')
            img = Image.new('RGB', (W, W), (66, 70, 84))
            desenhar(img, faces_modelo(m, tex, lambda x, y, z: (x - 8, y - 8, z - 8)), math.radians(28), math.radians(-16), 12.5, W / 2, W / 2)
            out.paste(img, (i * W, (t - 1) * W))
    out.save(dest)

if __name__ == '__main__': main()
