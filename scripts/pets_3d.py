#!/usr/bin/env python3
"""Modelos 3D dos mascotes raciais (estilo Vanilla+ em cubos, como as armas).

Cada pet é desenhado com caixas numa grade de 0–16 (frente do bicho para +z, chão em y=0) e vira um
modelo de item com textura própria (um ladrilho 16×16 por cor, com borda clara em cima e escura embaixo).
Por enquanto gera só um pack de prévia e a folha de render; ligar no plugin (ItemDisplay em cima do pet)
é outro passo.

  python3 scripts/pets_3d.py --saida /tmp/pets.zip --folha /tmp/pets.png   (só prévia)
  python3 scripts/pets_3d.py --pack                                          (grava no REINOS-pack.zip)

No jogo, Pets.java deixa o bicho invisível e põe um ItemDisplay com o item_model reinos:pets/<raça>
na posição dele, girando junto. O modelo olha para +z (sul), com o chão em y=0.
"""
import argparse, io, json, math, random, sys, zipfile
from PIL import Image

NS = 'reinos'


class Pet:
    def __init__(self):
        self.p = []   # (from, to, cor, rot, luz)

    def b(self, x0, y0, z0, x1, y1, z1, cor, rot=None):
        luz = cor.endswith('+luz'); cor = cor.replace('+luz', '')
        a = (min(x0, x1), min(y0, y1), min(z0, z1)); c = (max(x0, x1), max(y0, y1), max(z0, z1))
        self.p.append((a, c, cor, rot, luz))

    def cx(self, x, y, z, w, h, d, cor, rot=None):
        """Caixa centrada em x/z, com a base em y."""
        self.b(x - w / 2, y, z - d / 2, x + w / 2, y + h, z + d / 2, cor, rot)

    def par(self, dx, y, z, w, h, d, cor, rot=None):
        """Duas caixas espelhadas em x em torno de 8 (patas, orelhas, olhos, asas)."""
        self.cx(8 + dx, y, z, w, h, d, cor, rot)
        r2 = None
        if rot:
            eixo, ang, o = rot
            r2 = (eixo, -ang if eixo in 'yz' else ang, (16 - o[0], o[1], o[2]))
        self.cx(8 - dx, y, z, w, h, d, cor, r2)

    def olhos(self, dx, y, z, cor='#101014', brilho=None, w=.9, h=.9):
        self.par(dx, y, z, w, h, .3, cor)
        if brilho: self.par(dx + .2, y + h * .55, z + .05, .35, .35, .32, brilho)

    def quadrupede(self, corpo, barriga, pata, L=8, W=5, H=4.5, ph=3, z0=4, largura_pata=1.6, cauda=None):
        self.cx(8, ph, z0 + L / 2, W, H, L, corpo)
        self.cx(8, ph - .01, z0 + L / 2, W - 1.2, .8, L - 1.4, barriga)
        for (dx, dz) in ((W / 2 - .9, z0 + 1.2), (W / 2 - .9, z0 + L - 1.2)):
            self.par(dx, 0, dz, largura_pata, ph + .4, largura_pata, pata)


def desenho(k):
    a = Pet(); b, cx, par = a.b, a.cx, a.par
    if k == 'humano':           # Cão de Guarda Real: caramelo, capa azul com barra dourada, coleira e medalha
        a.quadrupede('#c08850', '#f0dcc0', '#a87040', L=8, W=4.6, H=4.2, ph=3.2)
        cx(8, 5.6, 13.2, 4.2, 4.2, 4, '#c08850'); cx(8, 5.8, 15.6, 2.4, 2, 1.6, '#f0dcc0')   # cabeça e focinho
        cx(8, 7.2, 16.45, .9, .7, .3, '#202020')                                             # nariz
        a.olhos(1.1, 8, 15.25, brilho='#ffffff')
        par(1.6, 9.5, 12.6, 1.2, 2.2, 1, '#8a5a30')                                          # orelhas em pé
        cx(8, 5.3, 11.4, 4.8, 1, 1.4, '#2850c8'); cx(8, 4.6, 12.25, 1.2, 1.2, .3, '#f0c040')   # coleira e medalha
        cx(8, 7.5, 7.5, 5.2, .5, 6.4, '#2850c8'); cx(8, 7.45, 7.5, 5.4, .3, 6.6, '#f0c040')   # capa real
        par(2.65, 5.4, 7.5, .4, 2.2, 6.4, '#2850c8')
        cx(8, 6.6, 3.4, 1.2, 1.2, 3, '#c08850', ('x', 45, (8, 7.2, 4)))                       # cauda erguida
    elif k == 'anao':           # Golem da Forja: pedra e ferro, fornalha acesa no peito, barba de metal
        cx(8, 0, 9, 2.2, 3.2, 2.4, '#6a6a72'); par(2.2, 0, 9, 2.4, 3.4, 2.8, '#7a7a84')
        cx(8, 3.2, 9, 7, 5.6, 5, '#8a8a94'); cx(8, 4, 11.4, 3.4, 3, .4, '#3a3a40')           # tronco e boca da fornalha
        cx(8, 4.4, 11.55, 2.6, 2.2, .4, '#ff8020+luz'); cx(8, 5, 11.65, 1.4, 1, .4, '#ffe060+luz')
        par(4.3, 4.2, 9, 2.4, 5, 2.6, '#7a7a84'); par(4.3, 2.4, 9.2, 2.8, 2, 3, '#5a5a62')     # braços e punhos
        par(4.2, 8.4, 9, 3, 1.4, 3.4, '#b07038')                                              # ombreiras de cobre
        cx(8, 8.8, 9.2, 4.4, 3.8, 4, '#9a9aa4')                                               # cabeça
        a.olhos(1.1, 11, 11.2, cor='#ff9020+luz', w=1.1, h=.6)
        cx(8, 7.6, 11.2, 3.6, 2.2, .8, '#c8c8d0'); cx(8, 6.6, 11.3, 2, 1.2, .7, '#c8c8d0')   # barba de metal
        cx(8, 12.6, 9.2, 2.6, .8, 2.6, '#5a5a62'); cx(8, 13.4, 9.2, 1, 1.6, 1, '#ff8020+luz')  # chaminé com brasa
    elif k == 'gnomo':          # Lebre das Colinas: orelhonas, gorrinho vermelho de gnomo
        cx(8, 0, 8.5, 5, 4.6, 6.4, '#b89060'); cx(8, .01, 9.5, 3.4, 2.6, 4.6, '#f4e4c8')
        par(1.8, 0, 6, 1.8, 1.6, 3, '#a07c50'); par(1.6, 0, 11.2, 1.3, 2, 1.3, '#a07c50')
        cx(8, 3.6, 12, 4, 3.8, 3.8, '#b89060'); cx(8, 4, 13.95, 1.8, 1.4, .2, '#f4e4c8')
        cx(8, 5.2, 14, .8, .6, .3, '#e08090'); a.olhos(1.2, 5.8, 13.95, brilho='#ffffff')
        par(.9, 7.2, 11.4, 1.1, 5, .7, '#b89060'); par(.9, 7.6, 11.78, .6, 4, .2, '#f0b0b8')    # orelhas
        cx(8, 7.3, 11.8, 4.4, 1, 4.4, '#c83030'); cx(8, 8.3, 11.6, 3, 1.4, 3, '#c83030')       # gorro
        cx(8, 9.7, 11.2, 1.6, 1.4, 1.6, '#c83030'); cx(8, 11, 10.7, .9, .9, .9, '#f0f0f0')
        cx(8, 2.4, 5, 2, 2, 1.6, '#f8f8f8')                                                    # rabo de algodão
    elif k == 'elfo':           # Falcão Silvestre: verde-musgo, peito claro, crista de folha, asas recolhidas
        cx(8, 0, 9, 3.4, .8, 1.2, '#404030'); par(.9, .8, 9, .7, 1.4, .7, '#e0b040')            # poleiro e patas
        cx(8, 2.2, 8.8, 4.4, 6, 4.4, '#4a7a3a'); cx(8, 2.6, 10.8, 3, 4.6, .6, '#e8e0c0')
        for i in range(3): cx(8, 3.4 + i * 1.4, 11.15, 2.4 - i * .4, .4, .2, '#a09070')         # pintas do peito
        par(2.5, 2.6, 8.4, 1, 5, 4.4, '#3a6a2c'); par(2.55, 2.2, 6.6, .9, 2, 1.6, '#2a4a20')    # asas
        cx(8, 2.2, 5.8, 2.6, .8, 3.2, '#3a6a2c', ('x', -22.5, (8, 2.6, 7)))                     # cauda
        cx(8, 8.2, 9.4, 3.8, 3.4, 3.6, '#4a7a3a'); cx(8, 8.6, 11.3, 2.6, 1.6, .5, '#e8e0c0')
        cx(8, 9.2, 11.6, 1.2, 1, 1.4, '#e0b040'); cx(8, 8.8, 12.1, .8, .5, .6, '#e0b040')       # bico curvo
        a.olhos(1.3, 10.2, 11.25, cor='#ffd040', w=.9, h=.9); a.olhos(1.3, 10.4, 11.3, cor='#101010', w=.45, h=.45)
        cx(8, 11.6, 8.6, .9, 2, 1.8, '#68b040', ('x', -22.5, (8, 11.6, 9))); cx(8, 11.4, 7.6, .7, 1.6, 1.2, '#88d050', ('x', -45, (8, 11.4, 8)))
    elif k == 'elfo_sombrio':   # Pantera Umbral: preta, runas e olhos roxos que brilham
        a.quadrupede('#24222c', '#302c3a', '#1c1a22', L=9, W=4.2, H=3.8, ph=3, z0=3.5, largura_pata=1.5)
        cx(8, 4.8, 13.2, 3.8, 3.4, 3.4, '#24222c'); cx(8, 4.9, 15.2, 2.2, 1.6, 1, '#302c3a')
        cx(8, 6, 15.75, .7, .5, .2, '#6a4a80'); a.olhos(1, 7, 14.95, cor='#b060ff+luz', w=1, h=.6)
        par(1.3, 8.2, 12.6, 1, 1.2, .8, '#24222c')
        for (dx, z) in ((1.2, 5.5), (-1.4, 8), (1, 10.5)): cx(8 + dx, 6.81, z, 1.2, .2, .5, '#9a50e0+luz')   # runas
        cx(8, 5.6, 2.4, .9, .9, 2.4, '#24222c'); cx(8, 5.6, 1.2, .9, 3.4, .9, '#24222c')        # cauda em gancho
        cx(8, 9, 1.2, .9, .7, .9, '#9a50e0+luz')
    elif k == 'goblin':         # Raposa Ladina: laranja, máscara de lenço verde, bolsinha de moedas
        a.quadrupede('#e07828', '#f8ecd8', '#3a2418', L=7.4, W=4, H=3.6, ph=2.8, z0=4.4, largura_pata=1.3)
        cx(8, 4.6, 13, 3.8, 3.2, 3.2, '#e07828'); cx(8, 4.6, 15.2, 2, 1.4, 1.6, '#f8ecd8')
        cx(8, 5.7, 16, .7, .5, .2, '#202020')
        cx(8, 6.2, 14.65, 4, 1.2, .3, '#3a8a40'); a.olhos(1.05, 6.45, 14.82, cor='#ffd040', w=.8, h=.6)   # lenço-máscara
        par(1.3, 7.8, 12.6, 1.2, 1.8, .7, '#e07828'); par(1.3, 7.8, 12.98, .6, 1.2, .2, '#3a2418')
        cx(8, 3.2, 3, 2.4, 2.4, 4.6, '#e07828', ('x', -22.5, (8, 4, 4.6))); cx(8, 2, 1, 2.2, 2, 1.6, '#f8ecd8')
        par(2.4, 2.4, 8, .8, 2, 1.8, '#8a5a30'); par(2.9, 2.8, 8, .3, .8, .8, '#f0c040')        # bolsinhas
    elif k == 'orc':            # Javali de Guerra: pelo escuro, presas, crina, elmo de ferro com cravos e pintura
        a.quadrupede('#5a4030', '#6a5040', '#3a2a20', L=9, W=6, H=5, ph=2.6, z0=3.4, largura_pata=1.8)
        for z in range(5, 12, 2): cx(8, 7.6, z, 1.2, 1.4, 1.6, '#2a1c14')                       # crina eriçada
        cx(8, 3.2, 13.4, 5, 4.4, 3.6, '#5a4030'); cx(8, 3.4, 15.6, 3.2, 2.4, 1.4, '#8a6a58')    # cabeça e focinho
        cx(8, 4.4, 16.35, 2, 1, .2, '#2a1c14'); par(1.9, 3.8, 15.8, .7, 2.6, .7, '#f0ecd8')     # nariz e presas
        par(1.9, 6.1, 16, .5, .6, .5, '#f0ecd8')
        cx(8, 7.4, 13.4, 5.4, 1, 3.8, '#7a7e88'); cx(8, 8.4, 13.4, 1, 1.4, 1, '#b0b4bc')        # elmo e cravo
        a.olhos(1.6, 6.2, 15.25, cor='#ff3020+luz', w=.8, h=.5)
        par(2.55, 4.4, 14.9, .3, .4, 1, '#c82020')                                               # pintura de guerra
        cx(8, 7.5, 7.2, 6.4, .8, 3.4, '#7a7e88'); par(2, 8.3, 7.2, .8, 1.2, .8, '#b0b4bc')      # placa nas costas
        cx(8, 5.2, 2.8, .6, .6, 2, '#3a2a20', ('x', 45, (8, 5.5, 3.4)))
    elif k == 'meio_gigante':   # Urso Titânico: branco, ombreira de pedra com runa verde
        a.quadrupede('#e8e8ec', '#d0d0d8', '#c8c8d0', L=9.4, W=6.6, H=5.6, ph=2.8, z0=3, largura_pata=2.2)
        cx(8, 4.2, 13.6, 4.8, 4.2, 3.8, '#e8e8ec'); cx(8, 4.4, 15.8, 2.6, 1.8, 1.2, '#d0d0d8')
        cx(8, 5.6, 16.45, 1.2, .8, .2, '#202024'); a.olhos(1.3, 6.9, 15.55, brilho='#ffffff', w=.8, h=.8)
        par(1.9, 8.2, 13, 1.4, 1.2, 1, '#e8e8ec'); par(1.9, 8.3, 13.5, .7, .6, .2, '#9a9aa8')
        cx(8, 8.2, 8.4, 7.2, 1.4, 4.4, '#8a8478'); cx(8, 9.6, 8.4, 2.4, .4, 2.4, '#7a7468')    # sela de pedra
        cx(8, 9.0, 10.65, 1.6, .8, .2, '#40e890+luz'); par(3.65, 7.4, 8.4, .3, 1.4, 1.6, '#40e890+luz')
        cx(8, 5.4, 2.6, 1.6, 1.6, 1.4, '#e8e8ec')
    elif k == 'draconiano':     # Dragãozinho de Brasa: vermelho, barriga dourada, chifres, asas, brasas e chama na cauda
        cx(8, 0, 9.6, 1, .1, 1, '#a02018')
        par(1.6, 0, 10.4, 1.4, 2.6, 1.6, '#b82818'); par(1.6, 0, 6.4, 1.6, 2.8, 2, '#b82818')
        cx(8, 2.2, 8.4, 4.8, 4.4, 6, '#c83020'); cx(8, 2.4, 10.4, 3, 3.8, 2.4, '#f0b040')       # corpo e barriga
        for i in range(3): cx(8, 3 + i * 1.2, 11.62, 2.6, .3, .2, '#d89028')                      # placas da barriga
        cx(8, 5.6, 11.2, 2.6, 2.6, 2.6, '#c83020')                                               # pescoço
        cx(8, 7.4, 12.4, 4, 3.4, 4, '#c83020'); cx(8, 7.4, 14.8, 2.6, 1.8, 1.8, '#c83020')      # cabeça e focinho
        par(.6, 8.6, 15.75, .4, .3, .2, '#ff6020+luz'); a.olhos(1.2, 9.2, 14.45, cor='#ffd040+luz', w=.9, h=.7)
        par(1.4, 10.6, 11.2, .8, 2, .8, '#f0dcb0', ('x', -22.5, (8, 10.6, 11.2))); par(1.4, 12.2, 10.4, .6, 1, .6, '#f0dcb0')
        for z in (12.6, 9.6, 7.2): cx(8, 6.6 if z < 12 else 10.8, z, .8, 1, 1, '#f08030')         # espinhos
        par(4, 4.6, 7.4, .5, 5, 6, '#a02018', ('z', 22.5, (10.4, 6.2, 7.4)))                     # asas
        par(4.6, 6.4, 7.4, .4, 3.4, 4.4, '#f07030', ('z', 22.5, (10.4, 6.2, 7.4)))
        cx(8, 2.8, 4, 2.4, 2, 3, '#c83020'); cx(8, 2.6, 1.8, 1.6, 1.4, 2.2, '#c83020')          # cauda
        cx(8, 2.4, .4, 1.6, 2.2, 1.2, '#ff7020+luz'); cx(8, 3.4, .3, .8, 1.6, .7, '#ffd040+luz')
        par(1.9, 4.8, 6.2, .3, .5, .5, '#ff8020+luz')                                             # brasas no corpo
    elif k == 'morto_vivo':     # Corcel Espectral: potrinho de osso, costelas, crina de chama fantasma ciano
        for dx, z in ((1.6, 5), (1.6, 11)): par(dx, 0, z, 1.1, 4.4, 1.1, '#e8e4d0')
        par(1.6, 0, 5, 1.4, .8, 1.4, '#a8a490'); par(1.6, 0, 11, 1.4, .8, 1.4, '#a8a490')
        cx(8, 4.2, 8, 3.8, 1, 8.6, '#e8e4d0')                                                    # espinha
        for z in range(6, 12, 2): par(1.5, 2.4, z, .5, 2, .6, '#d8d4c0')                         # costelas
        cx(8, 2.6, 8.6, 1.6, 1.4, 5, '#1e2a30'); cx(8, 3.2, 8.6, .8, .8, .8, '#40f0e0+luz')      # alma no peito
        cx(8, 5, 12.4, 2.4, 4, 2.2, '#e8e4d0', ('x', 22.5, (8, 5, 12)))                          # pescoço
        cx(8, 8.4, 13.6, 2.6, 2.4, 4.4, '#f0ecd8'); cx(8, 8.2, 16, 2, 1.6, 1, '#e0dcc8')        # crânio
        a.olhos(.9, 9.4, 15.85, cor='#40f0e0+luz', w=.8, h=.7)
        par(.9, 10.8, 12.4, .7, 1.4, .6, '#e8e4d0')
        for i, z in enumerate((12.4, 11.2, 10)): cx(8, 9.6 - i * 1.2, z - .6, .9, 2.2, 1.2, '#40f0e0+luz')   # crina
        cx(8, 3.2, 3, .9, 3.4, 1.4, '#40f0e0+luz', ('x', 22.5, (8, 4.6, 3.6)))                   # cauda de chama
    elif k == 'tritao':         # Axolote Atlante: ciano, guelras rosadas, coroa de coral dourado
        par(2.4, 0, 6.4, 1.2, 1.4, 1.2, '#4ac8d0'); par(2.4, 0, 10.6, 1.2, 1.4, 1.2, '#4ac8d0')
        cx(8, 1, 8.4, 4.6, 3, 7.4, '#5ad8e0'); cx(8, .99, 8.6, 3.4, .6, 6, '#a8f0f0')
        cx(8, 1.4, 3.4, 1.4, 2.4, 3.6, '#5ad8e0'); cx(8, 1.2, 3, .4, 3.4, 4, '#3ab0c0')          # cauda e barbatana
        cx(8, 1.2, 13.4, 5.6, 3.4, 3.8, '#5ad8e0'); cx(8, 1.6, 15.35, 3, .3, .2, '#2a7a88')
        a.olhos(1.9, 3.2, 15.35)
        for i, y in enumerate((1.6, 2.8, 4)): par(3.4 + i * .1, y, 13, 1.4, .7, .7, '#f080b0', ('z', 22.5 * (1 - i), (11 + i * .1, y, 13)))
        cx(8, 4.6, 13.2, 3.4, .6, 2.6, '#e8b040'); par(1.2, 5.2, 13.2, .5, 1.2, .5, '#f07060'); cx(8, 5.2, 13.2, .5, 1.6, .5, '#f07060')
        cx(8, 6.8, 13.2, .5, .5, .5, '#80f0ff+luz')
    elif k == 'licantropo':     # Lobo Alfa Sombrio: cinza escuro, juba, coleira vermelha com cravos, olhos rubros
        a.quadrupede('#4a4a54', '#6a6a74', '#3a3a42', L=9, W=4.6, H=4.4, ph=3.4, z0=3.4, largura_pata=1.5)
        cx(8, 5.6, 11.4, 5.6, 4, 3, '#3a3a42')                                                    # juba
        cx(8, 6.4, 13.6, 4, 3.6, 3.6, '#4a4a54'); cx(8, 6.2, 16, 2.2, 1.8, 2, '#6a6a74')
        cx(8, 7.4, 17.05, .9, .7, .2, '#101010'); a.olhos(1.1, 8.6, 15.45, cor='#ff2030+luz', w=.9, h=.5)
        par(1.4, 10, 12.8, 1.2, 2.4, 1, '#4a4a54')
        cx(8, 5.2, 11.4, 5, 1, 3.4, '#b01c24'); par(2.65, 5.3, 11.4, .5, .8, .5, '#c8c8d0')
        cx(8, 6.2, 2.6, 1.6, 1.6, 4, '#4a4a54', ('x', 22.5, (8, 6.8, 4)))
    elif k == 'fada':           # Abelhinha Feérica: listras amarelo e lilás, asas de vidro, antenas que brilham
        cx(8, 3, 8, 5.4, 5, 7, '#f8d040')
        for z in (6.4, 9): cx(8, 2.95, z, 5.5, 5.1, 1.2, '#7a50a0')
        cx(8, 4.2, 3.9, 1, 1, 1.4, '#3a2a40')                                                    # ferrão
        cx(8, 3.4, 12.6, 4.6, 4.2, 2.6, '#f8d040'); a.olhos(1.3, 5, 13.95, brilho='#ffffff', w=1.2, h=1.4)
        cx(8, 4, 13.95, 1, .5, .2, '#e070a0')
        par(.9, 7.6, 12.6, .4, 2, .4, '#3a2a40', ('x', -22.5, (8, 7.6, 12.6))); par(.9, 9.4, 12, .8, .8, .8, '#ff90e0+luz')
        par(3.4, 8, 8.6, 4.4, .3, 3.6, '#e0f4ff', ('z', 22.5, (10.6, 8, 8.6)))                  # asas
        par(3, 7.8, 6.2, 3, .3, 2.4, '#c8e8ff', ('z', 22.5, (10.4, 7.8, 6.2)))
        par(1.6, 1.2, 9.4, .5, 1.8, .5, '#3a2a40'); par(1.6, 1.2, 7, .5, 1.8, .5, '#3a2a40')
        for (x, y, z) in ((3.4, 10.6, 9), (12.6, 11.2, 6.6), (8, 12.4, 7.8)): cx(x, y, z, .5, .5, .5, '#fff0a0+luz')   # pó de fada
    elif k == 'mumia':          # Camelo das Dunas: areia, faixas de linho, sela com escaravelho azul
        for dz in (5, 11): par(1.6, 0, dz, 1.3, 5, 1.3, '#d0b080')
        par(1.6, 1.4, 5, 1.5, .8, 1.5, '#f0e8d0'); par(1.6, 2.8, 11, 1.5, .8, 1.5, '#f0e8d0')     # faixas nas patas
        cx(8, 4.6, 8, 4.4, 3.6, 8, '#d0b080'); cx(8, 8.2, 8, 3.4, 1.6, 3.4, '#c8a470')            # corpo e corcova
        cx(8, 7.4, 8, 5, .6, 4.6, '#2060b0'); cx(8, 8, 8, 1.6, .8, 1.6, '#f0c040')                # sela e escaravelho
        cx(8, 8.8, 8, .8, .5, .8, '#40a0ff+luz')
        cx(8, 6.6, 12.6, 1.8, 4.6, 1.8, '#d0b080', ('x', 22.5, (8, 6.6, 12)))                    # pescoço
        cx(8, 10.6, 14.4, 2.4, 2, 3.4, '#d0b080'); cx(8, 10.4, 16.2, 1.8, 1.4, .8, '#c09868')
        a.olhos(1.05, 11.6, 15.55, w=.6, h=.5); par(.9, 12.6, 13.4, .6, .8, .5, '#c8a470')
        cx(8, 11.5, 14.4, 2.6, .5, 2.8, '#f0e8d0')                                                # faixa na testa
        cx(8, 5.2, 3.6, .6, 2.6, .6, '#c8a470', ('x', 22.5, (8, 7.6, 4)))
    elif k == 'vampiro':        # Morcego Carmesim: pelo escuro, asas abertas vermelhas, presas e olhos rubros
        cx(8, 5, 8, 3.6, 4.4, 3.4, '#2a1e24'); cx(8, 5.6, 9.75, 2.2, 3, .3, '#4a2a30')
        cx(8, 9.2, 8.2, 3.6, 3, 3.2, '#2a1e24'); a.olhos(.8, 10.6, 9.85, cor='#ff2030+luz', w=.7, h=.6)
        par(.5, 9.3, 9.9, .3, .6, .2, '#f0f0f0'); par(1.3, 12, 8, 1.2, 2.4, .6, '#2a1e24')
        for i, (dx, y, w, h) in enumerate(((3.4, 6, 3.4, 4.6), (6.2, 5, 2.6, 4.2), (7.8, 4, 1.6, 3.2))):
            par(dx, y, 8, w, h, .4, '#a01828' if i else '#801420')                               # asa em degraus
            par(dx, y + h - .4, 8, w, .5, .5, '#3a2228')                                          # osso da asa
        par(.9, 3.2, 8, .5, 1.8, .5, '#3a2228')
        for (x, y) in ((2, 3), (14, 4), (12.6, 2.2)): cx(x, y, 8, .4, .4, .4, '#ff3040+luz')     # gotas rubi
    elif k == 'saci':           # Arara do Redemoinho: vermelha, asas azul e amarelo, carapuça vermelha, redemoinho
        for i in range(4): cx(8, i * .6, 8.6, 3.6 - i * .6, .35, 3.6 - i * .6, '#d0d8e0')          # redemoinho
        par(.8, 2.2, 8.6, .6, 1.4, .6, '#404040')
        cx(8, 3.4, 8.4, 4, 5.6, 4, '#d82820')
        par(2.3, 3.6, 8, .9, 4.6, 4, '#2060d0'); par(2.35, 3.2, 6.4, .8, 1.6, 1.8, '#f0c020')
        cx(8, 1.6, 6.1, 1.6, 2.6, .8, '#d82820'); cx(8, .4, 5.9, 1.2, 1.4, .7, '#2060d0')        # cauda longa
        cx(8, 9, 8.8, 3.6, 3.2, 3.6, '#d82820'); cx(8, 9.6, 10.6, 2.4, 1.6, .2, '#f0f0f0')
        cx(8, 9.4, 11, 1.2, 1.8, 1.6, '#303030'); a.olhos(1.1, 10.4, 10.75, w=.6, h=.6)
        cx(8, 12.2, 8.6, 3.8, 1, 3.8, '#c01818'); cx(8, 13.2, 8.2, 2.6, 1.2, 2.6, '#c01818')      # carapuça
        cx(8, 14.2, 7.4, 1.4, 1.2, 1.4, '#c01818'); cx(8, 14.8, 6.4, .8, .8, .8, '#c01818')
    elif k == 'anansi':         # Aranhinha Tecelã: roxa com padrão dourado no abdômen, oito patas, fio de seda
        cx(8, 2.4, 6, 5.4, 4, 5.6, '#4a2a6a')
        for (z, w) in ((4.2, 3.6), (6, 4.4), (7.8, 3.6)): cx(8, 6.38, z, w, .1, .6, '#f0c040')
        cx(8, 6.39, 6, .6, .1, 4.8, '#f0c040'); cx(8, 4, 3.15, 2.4, 1.6, .2, '#f0c040')
        cx(8, 2.2, 10.4, 3.6, 2.8, 3.4, '#3a2054'); cx(8, 2.4, 12.4, 3, 2.4, 1.2, '#3a2054')
        for (dx, y) in ((.6, 4.2), (1.3, 4)): par(dx, y, 13.05, .5, .5, .2, '#ff4060+luz')
        par(.5, 3.4, 13.05, .3, .3, .2, '#ff4060+luz'); par(.6, 1.6, 13, .4, 1, .4, '#f0c040')   # olhos e quelíceras
        for i, z in enumerate((8.4, 9.6, 10.8, 12)):
            ang = (-22.5, -22.5, 22.5, 22.5)[i]
            par(3.6, 2.6, z, 3.4, .6, .6, '#2a1840', ('y', ang, (11.3, 2.9, z)))
            par(5.4, 0, z + (-.4 if i < 2 else .4), .6, 2.9, .6, '#2a1840')
        cx(8, 6.4, 6, .2, 6, .2, '#f0f0f8')                                                      # fio de seda
    elif k == 'kitsune':        # Raposa Espiritual: branca, marcas vermelhas, três caudas com fogo-fátuo azul
        a.quadrupede('#f4f4f8', '#ffffff', '#e0e0e8', L=7.4, W=4, H=3.6, ph=2.8, z0=5.4, largura_pata=1.3)
        cx(8, 4.6, 14, 3.8, 3.2, 3.2, '#f4f4f8'); cx(8, 4.6, 16.2, 2, 1.4, 1.6, '#ffffff')
        cx(8, 5.7, 17, .7, .5, .2, '#202020'); a.olhos(1.05, 6.4, 15.65, cor='#c02030', w=.9, h=.4)
        par(1.6, 6.3, 15.65, .6, .5, .2, '#d02838'); cx(8, 7.4, 15.65, .4, .8, .2, '#d02838')
        par(1.3, 7.8, 13.6, 1.2, 1.8, .7, '#f4f4f8'); par(1.3, 8.6, 13.98, .6, .8, .2, '#d02838')
        for (dx, alt) in ((-2, 4.4), (0, 5.4), (2, 4.4)):                                         # três caudas em leque
            r = ('x', -22.5, (8 + dx, 4.4, 4.6))
            cx(8 + dx, 4.4, 4, 1.5, alt, 1.5, '#f4f4f8', r)
            cx(8 + dx, 4.4 + alt, 4, 1.1, 1.3, 1.1, '#60c8ff+luz', r)
            cx(8 + dx, 4.4 + alt - 1, 4, 1.6, .9, 1.6, '#e0e0ec', r)
        cx(8, 6.41, 8.6, 1.2, .2, 2.6, '#d02838')
    elif k == 'valhalla':       # Corvo de Odin: preto azulado, elmo de prata com asinhas, runa dourada
        cx(8, 0, 9, 3, .6, 1.2, '#6a5a48'); par(.8, .6, 9, .6, 1.4, .6, '#202024')
        cx(8, 2, 8.6, 4.2, 5.4, 4.6, '#1e2028'); cx(8, 2.4, 10.95, 2.4, 3.4, .2, '#2a3040')
        par(2.4, 2.4, 8.2, .9, 4.6, 4.6, '#16181e'); cx(8, 1.4, 5.4, 3, .6, 3.4, '#16181e', ('x', -22.5, (8, 2, 7)))
        cx(8, 7.4, 9, 3.6, 3.2, 3.6, '#1e2028'); cx(8, 8, 11.6, 1.2, 1, 2, '#3a3a40'); cx(8, 7.8, 12.6, .8, .6, .6, '#3a3a40')
        a.olhos(1.2, 9, 10.85, cor='#e0e0f0', w=.6, h=.6)
        cx(8, 10.2, 9, 3.9, 1.2, 3.9, '#b8bcc8'); cx(8, 10.15, 11, 1, 1.4, .2, '#b8bcc8')         # elmo e nasal
        par(2.3, 10.6, 9, .3, 1.6, 2, '#e8e8f0', ('z', 22.5, (10.3, 10.6, 9)))                   # asinhas do elmo
        cx(8, 4.2, 11.08, 1, 1.4, .2, '#f0c040+luz')                                              # runa
    elif k == 'arboreo':        # Broto Farejador: corpo de musgo e casca, focinho de raiz, broto com flor no topo
        a.quadrupede('#5a8a3a', '#7a5a38', '#6a4a2c', L=8.4, W=6, H=4.4, ph=2.2, z0=3.6, largura_pata=1.9)
        for (dx, z) in ((-1.6, 6), (1.4, 8.6), (-.4, 10.6), (1.8, 5)): cx(8 + dx, 6.6, z, 1.6, .5, 1.6, '#7ab048')
        cx(8, 3, 13.4, 4.4, 3.6, 3.2, '#7a5a38'); cx(8, 2.6, 15.6, 2.4, 1.8, 2, '#6a4a2c')       # cabeça e focinho
        par(.6, 3, 16.65, .5, .5, .2, '#2a1e14'); a.olhos(1.3, 5.2, 15.05, cor='#f0e060', w=.7, h=.7)
        cx(8, 6.6, 13.2, .5, 2.6, .5, '#5a8a3a'); par(.8, 8.4, 13.2, 1.4, .3, 1, '#7ab048', ('z', 22.5, (8.8, 8.4, 13.2)))
        cx(8, 9.2, 13.2, 1.2, 1.2, 1.2, '#f080c0'); cx(8, 9.6, 13.2, .5, .5, 1.3, '#ffe060+luz')  # flor
        par(3.1, 3.4, 9, .2, 1.6, 4, '#7ab048')
        cx(8, 4, 3.2, 1.2, 1.2, 1.2, '#6a4a2c')
    return a


PETS = ['humano', 'anao', 'gnomo', 'elfo', 'elfo_sombrio', 'goblin', 'orc', 'meio_gigante', 'draconiano', 'morto_vivo',
        'tritao', 'licantropo', 'fada', 'mumia', 'vampiro', 'saci', 'anansi', 'kitsune', 'valhalla', 'arboreo']
NOMES = {'humano': 'Cão de Guarda Real', 'anao': 'Golem da Forja', 'gnomo': 'Lebre das Colinas', 'elfo': 'Falcão Silvestre',
         'elfo_sombrio': 'Pantera Umbral', 'goblin': 'Raposa Ladina', 'orc': 'Javali de Guerra', 'meio_gigante': 'Urso Titânico',
         'draconiano': 'Dragãozinho de Brasa', 'morto_vivo': 'Corcel Espectral', 'tritao': 'Axolote Atlante',
         'licantropo': 'Lobo Alfa Sombrio', 'fada': 'Abelhinha Feérica', 'mumia': 'Camelo das Dunas', 'vampiro': 'Morcego Carmesim',
         'saci': 'Arara do Redemoinho', 'anansi': 'Aranhinha Tecelã', 'kitsune': 'Raposa Espiritual', 'valhalla': 'Corvo de Odin',
         'arboreo': 'Broto Farejador'}


def hexrgb(h): h = h.lstrip('#'); return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def textura(cores, semente):
    """Atlas 128×128: 64 ladrilhos 16×16, um por cor, com leve ruído e borda clara/escura."""
    rnd = random.Random(semente)
    im = Image.new('RGBA', (128, 128), (0, 0, 0, 0)); px = im.load()
    for i, c in enumerate(cores):
        r0, g0, b0 = hexrgb(c); ox, oy = (i % 8) * 16, (i // 8) * 16
        for y in range(16):
            for x in range(16):
                f = 1 + rnd.uniform(-.05, .05)
                if y == 0 or x == 0: f *= 1.14
                elif y == 15 or x == 15: f *= .8
                px[ox + x, oy + y] = (min(255, int(r0 * f)), min(255, int(g0 * f)), min(255, int(b0 * f)), 255)
    return im


def modelo(k, pet):
    cores = []
    for (_, _, c, _, _) in pet.p:
        if c not in cores: cores.append(c)
    assert len(cores) <= 64, k
    els = []
    for (a, c, cor, rot, luz) in pet.p:
        i = cores.index(cor); u, v = (i % 8) * 2 + .02, (i // 8) * 2 + .02
        uv = [round(u, 3), round(v, 3), round(u + 1.96, 3), round(v + 1.96, 3)]
        e = {'from': [round(x, 3) for x in a], 'to': [round(x, 3) for x in c],
             'faces': {f: {'uv': uv, 'texture': '#0'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
        if rot: e['rotation'] = {'angle': rot[1], 'axis': rot[0], 'origin': [round(x, 3) for x in rot[2]]}
        if luz: e['light_emission'] = 12; e['shade'] = False
        els.append(e)
    m = {'textures': {'0': f'{NS}:item/pets/{k}', 'particle': f'{NS}:item/pets/{k}'}, 'elements': els,
         'gui_light': 'side',
         'display': {'gui': {'rotation': [25, 145, 0], 'scale': [.62, .62, .62]},
                     'ground': {'translation': [0, 2, 0], 'scale': [.5, .5, .5]},
                     'fixed': {'rotation': [0, 180, 0], 'scale': [.8, .8, .8]},
                     'head': {'translation': [0, 0, 0], 'scale': [1, 1, 1]}}}
    return m, textura(cores, k)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--saida', default='/tmp/pets_preview.zip')
    ap.add_argument('--folha', default='/tmp/Preview_pets_3d.png')
    ap.add_argument('--pack', action='store_true', help='grava os pets dentro de src/main/resources/REINOS-pack.zip')
    a = ap.parse_args()
    if a.pack:
        gravar_no_pack('src/main/resources/REINOS-pack.zip'); return
    with zipfile.ZipFile(a.saida, 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('pack.mcmeta', json.dumps({'pack': {'pack_format': 80, 'description': 'REINOS pets (prévia)'}}))
        for k in PETS:
            m, tex = modelo(k, desenho(k))
            for e in m['elements']:
                assert all(-16 <= v <= 32 for v in e['from'] + e['to']), (k, e)
                assert all(f < t for f, t in zip(e['from'], e['to'])), (k, e)
            z.writestr(f'assets/{NS}/models/item/pets/{k}.json', json.dumps(m, separators=(',', ':')))
            buf = io.BytesIO(); tex.save(buf, 'PNG'); z.writestr(f'assets/{NS}/textures/item/pets/{k}.png', buf.getvalue())
    print(a.saida, len(PETS), 'pets', 'elementos:', [len(desenho(k).p) for k in PETS])
    folha(a.saida, a.folha)


def arquivos():
    for k in PETS:
        m, tex = modelo(k, desenho(k))
        for e in m['elements']:
            assert all(-16 <= v <= 32 for v in e['from'] + e['to']), (k, e)
            assert all(f < t for f, t in zip(e['from'], e['to'])), (k, e)
        buf = io.BytesIO(); tex.save(buf, 'PNG')
        yield f'assets/{NS}/models/item/pets/{k}.json', json.dumps(m, separators=(',', ':')).encode()
        yield f'assets/{NS}/textures/item/pets/{k}.png', buf.getvalue()
        yield f'assets/{NS}/items/pets/{k}.json', json.dumps({'model': {'type': 'minecraft:model', 'model': f'{NS}:item/pets/{k}'}}).encode()


def gravar_no_pack(caminho):
    novos = dict(arquivos())
    with zipfile.ZipFile(caminho) as z:
        velhos = [(i, z.read(i.filename)) for i in z.infolist() if i.filename not in novos and not i.filename.startswith(f'assets/{NS}/models/item/pets/')
                  and not i.filename.startswith(f'assets/{NS}/textures/item/pets/') and not i.filename.startswith(f'assets/{NS}/items/pets/')]
    with zipfile.ZipFile(caminho, 'w', zipfile.ZIP_DEFLATED) as z:
        for i, dados in velhos: z.writestr(i, dados)
        for n, dados in sorted(novos.items()): z.writestr(n, dados)
    print(caminho, len(novos), 'arquivos de pets gravados')


def folha(pack, saida, T=170):
    sys.path.insert(0, 'scripts')
    import numpy as np, render_modelos as R
    from PIL import ImageDraw
    p = R.Pack(pack)
    vistas = [('3/4 frente', 35, 20), ('frente', 0, 8), ('lado', 90, 6), ('3/4 trás', 215, 20), ('cima', 30, 70)]
    cols = 2; linhas = math.ceil(len(PETS) / cols)
    bloco = len(vistas) * T + 20
    W, H = cols * bloco + 10, 40 + linhas * (T + 26)
    out = Image.new('RGB', (W, H), (20, 21, 26)); d = ImageDraw.Draw(out)
    d.text((12, 10), 'REINOS — mascotes raciais em 3D (prévia)   ·   ' + '  ·  '.join(v[0] for v in vistas), fill=(225, 225, 235), font=R.FONTE)
    for n, k in enumerate(PETS):
        c, l = n % cols, n // cols
        x0, y0 = 10 + c * bloco, 40 + l * (T + 26)
        d.text((x0 + 4, y0 + 2), f'{k.replace("_", " ").title()} — {NOMES[k]}', fill=(240, 200, 110), font=R.FONTE)
        faces, _ = R.faces_do_modelo(p, f'reinos:item/pets/{k}')
        zoom = None
        for i, (_, ya, pi) in enumerate(vistas):
            im, zz = R.render(faces, np.eye(3), np.zeros(3), R.camera(ya, pi), T, zoom, fundo=(62, 66, 78))
            zoom = zoom or zz * .92
            if i == 0: im, _ = R.render(faces, np.eye(3), np.zeros(3), R.camera(ya, pi), T, zoom, fundo=(62, 66, 78))
            out.paste(im, (x0 + i * T, y0 + 20))
    out.save(saida); print(saida, out.size)


if __name__ == '__main__':
    main()
