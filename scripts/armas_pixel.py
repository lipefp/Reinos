#!/usr/bin/env python3
"""Armas raciais em pixel art 32x32 com peças em 3D (14 raças × 3 tiers; o arco do elfo continua vanilla).

Cada arma é um sprite 32x32 (o dobro do vanilla) pintado com relevo: a altura de cada pixel vem da
distância até a borda da peça e a luz vem de cima à esquerda, então lâmina tem quina, guarda tem borda e
cabo fica roliço. Por cima entram textura de material (riscos de forja, veio de madeira, couro trançado,
pedra rachada, faceta de gema), sombra puxando para o azul e luz para o amarelo, contorno da cor da peça.
O modelo é o sprite em blocos: cada trecho de fileira vira um elemento com a espessura da peça (lâmina
fina no fio, cabo médio, guarda/osso salientes, gema bem saltada); no tier III gemas e runas emitem luz.

Tiers: o I é a arma simples, o II ganha guarda trabalhada, detalhes em acento e incrustações, o III a forma
mais imponente, runas que brilham e gema.

Desenho: cada peça é uma forma no eixo da arma: u vai do pomo (0) à ponta (~37) na diagonal do sprite,
v é o lado (negativo = acima/esquerda, de onde vem a luz).

Uso: python3 scripts/armas_pixel.py [--previa /tmp/armas.png]
"""
from pathlib import Path
import colorsys, io, json, math, sys, zipfile
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from armas_racas import PALETA as _PALETA  # noqa: E402  (metal, cabo, acento, gema por raça e tier)

# as 5 raças do guia de 20 (metal, cabo, acento, gema) por tier
PALETA = dict(_PALETA)
PALETA.update({
    'saci': [((200, 190, 120), (176, 168, 88), (186, 40, 40), None),
             ((210, 205, 150), (170, 175, 90), (200, 45, 45), (240, 240, 245)),
             ((225, 225, 215), (160, 180, 95), (215, 50, 50), (255, 80, 70))],
    'anansi': [((156, 150, 168), (66, 52, 60), (222, 216, 230), None),
               ((168, 150, 196), (58, 44, 66), (232, 228, 242), (176, 96, 226)),
               ((118, 92, 160), (40, 30, 50), (238, 232, 252), (206, 116, 255))],
    'kitsune': [((196, 52, 40), (110, 40, 30), (240, 150, 60), None),
                ((206, 60, 44), (96, 32, 28), (250, 170, 70), (90, 180, 255)),
                ((220, 70, 50), (60, 24, 30), (255, 200, 90), (120, 220, 255))],
    'valhalla': [((170, 170, 176), (120, 84, 52), (196, 150, 60), None),
                 ((200, 200, 210), (110, 74, 46), (214, 170, 70), (120, 170, 230)),
                 ((236, 214, 150), (96, 62, 38), (240, 200, 90), (130, 200, 255))],
    'arboreo': [((120, 90, 60), (118, 86, 54), (90, 150, 60), (220, 150, 40)),
                ((120, 90, 60), (104, 76, 48), (100, 170, 70), (90, 210, 110)),
                ((120, 90, 60), (92, 68, 44), (120, 200, 90), (110, 255, 160))],
})

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / 'src/main/resources/REINOS-pack.zip'
S = 48          # resolução do sprite (o desenho é feito numa grade de 32 e ampliado)
K = S / 32
R2 = math.sqrt(2)

# ------------------------------------------------------------------ formas no eixo (u, v)

def R(u0, u1, v0, v1): return lambda u, v: u0 <= u <= u1 and v0 <= v <= v1
def E(uc, vc, ru, rv): return lambda u, v: ((u - uc) / ru) ** 2 + ((v - vc) / rv) ** 2 <= 1
def T(u0, u1, a0, b0, a1, b1):
    def f(u, v):
        if not u0 <= u <= u1: return False
        t = (u - u0) / (u1 - u0); return a0 + (a1 - a0) * t <= v <= b0 + (b1 - b0) * t
    return f
def P(*pts):
    def f(u, v):
        dentro, n = False, len(pts)
        for i in range(n):
            (u1, v1), (u2, v2) = pts[i], pts[(i + 1) % n]
            if (v1 > v) != (v2 > v) and u < (u2 - u1) * (v - v1) / (v2 - v1) + u1: dentro = not dentro
        return dentro
    return f
def C(u0, u1, centro, meia):
    """Lâmina curva: centro(u) e meia-largura(u) como funções."""
    return lambda u, v: u0 <= u <= u1 and abs(v - centro(u)) <= meia(u)
def U(*fs): return lambda u, v: any(f(u, v) for f in fs)
def M(a, b): return lambda u, v: a(u, v) and not b(u, v)

# ------------------------------------------------------------------ cores

def rampa(rgb):
    """contorno, escuro, médio, claro, brilho — com desvio de matiz."""
    r, g, b = (c / 255 for c in rgb); h, s, v = colorsys.rgb_to_hsv(r, g, b)
    def tom(dv, ds, dh):
        hh = (h + dh) % 1.0
        return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(hh, max(0, min(1, s + ds)), max(0, min(1, v * dv))))
    frio = 0.03 if 0.1 < h < 0.6 else -0.03     # sombra puxa para o azul/roxo
    return [tom(0.32, 0.15, frio * 1.5), tom(0.66, 0.08, frio), (round(r * 255), round(g * 255), round(b * 255)),
            tom(1.22, -0.10, -frio * 0.6), tom(1.5, -0.35, -frio)]

def mistura(a, b, t): return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))
def mul(c, f): return tuple(max(0, min(255, round(v * f))) for v in c)

# ------------------------------------------------------------------ desenhos

def desenho(raca, t):
    """Lista de (forma, material, tipo); materiais: metal, cabo, acento, gema, brilho, couro, pedra.
    tipo: lamina (luz por lado e fio), solido, faixa (listras), gema, luz (sem sombra)."""
    p = []
    add = lambda f, mat, tipo='solido': p.append((f, mat, tipo))
    gemas = []   # (u, v, raio) das peças 3D
    carimbos = []   # (u, v, desenho) pixel a pixel por cima
    if raca == 'humano':
        add(E(1.6, 0, 1.7, 1.7), 'acento')
        add(R(3, 8.6, -1.15, 1.15), 'couro', 'faixa')
        if t == 1: add(R(8.6, 10.4, -5.6, 5.6), 'metal')
        elif t == 2: add(U(R(8.6, 10.4, -6.2, 6.2), R(10.4, 11.9, -6.8, -5.2), R(10.4, 11.9, 5.2, 6.8)), 'acento')
        else: add(P((8.4, -7.6), (10.2, -9.2), (13.2, -7.4), (10.6, -2.2), (10.6, 2.2), (13.2, 7.4), (10.2, 9.2), (8.4, 7.6)), 'acento')
        larg = 2.2 if t < 3 else 2.5
        add(U(T(10.4, 33.5, -larg, larg, -1.6, 1.6), T(33.5, 37.2, -1.6, 1.6, 0, 0)), 'metal', 'lamina')
        if t == 1: add(R(12, 28, -.3, .3), 'metal', 'sulco')
        if t == 2: add(R(12, 29, -.3, .3), 'acento', 'luz')
        if t == 3: add(R(12, 31, -.35, .35), 'gema', 'luz'); gemas += [(9.6, 0, 1.4)]
        if t >= 2: add(E(1.6, 0, .9, .9), 'gema', 'gema'); gemas += [(1.6, 0, 1.2)]
    elif raca == 'anao':
        add(R(0, 26, -1.05, 1.05), 'cabo', 'faixa')
        add(U(R(3, 4.3, -1.4, 1.4), R(13, 14.3, -1.4, 1.4)), 'acento')
        g = 1.0 if t < 3 else 1.15
        cab = lambda f: (lambda u, v: f(27 + (u - 27) / g, v / g))
        add(cab(R(24.2, 29.8, 1.6, 6.8)), 'metal')                                         # martelo
        add(cab(R(23.6, 30.4, 6.8, 8.2)), 'acento' if t >= 2 else 'metal')                  # face de bater
        add(cab(P((24.6, -1.6), (29.4, -1.6), (28.2, -6.5), (27, -10.6))), 'metal', 'lamina')  # picareta
        add(cab(R(23.4, 30.6, -2, 2)), 'acento')                                            # colar
        if t >= 2: add(cab(U(R(26.4, 27.6, 2.4, 6.4), R(25, 29, 4, 4.9))), 'gema', 'luz')     # runa
        if t == 3: add(R(30.6, 34, -.9, .9), 'metal', 'lamina'); gemas += [(27, 0, 1.6)]
    elif raca == 'gnomo':
        add(R(0, 21, -.85, .85), 'cabo', 'faixa'); add(R(1, 7, -1.1, 1.1), 'couro', 'faixa')
        add(P((19.4, -10.2), (22.4, -11), (25, -3.4), (25, 3.4), (22.4, 11), (19.4, 10.2), (20.8, 3.4), (20.8, -3.4)), 'metal')
        add(R(20.6, 24.6, -1.7, 1.7), 'acento')
        mat = 'metal' if t == 1 else 'gema'
        add(T(24.6, 34.5 + t, -1.6, 1.6, 0, 0), mat, 'lamina')
        if t == 3:
            for (u0, v0) in ((21.5, -8), (22, 7.5), (27, -3.2), (27.5, 3)):
                add(T(u0, u0 + 3.2, v0 - .8, v0 + .8, v0, v0), 'gema', 'lamina')
            gemas += [(22.6, 0, 1.5)]
    elif raca == 'goblin':
        add(R(0, 9, -1.25, 1.25), 'couro', 'faixa'); add(R(0, 1.2, -.7, .7), 'metal')
        add(R(9, 10.6, -3.2, 3.2), 'metal')
        borda = 3.6 if t == 1 else 5
        dentes = [P((u, borda - .2), (u + .6, borda + 2.6), (u + 3, borda - .2)) for u in range(12, 27, 3)]
        add(U(P((10.6, -1.9), (30, -1.9), (33.2, -1.4), (29.5, borda), (10.6, borda)), *dentes), 'metal', 'lamina')
        if t == 1:
            for (u, v) in ((15, 0), (20, 2), (24, -0.4), (26.5, 2.4)): add(E(u, v, .7, .7), 'acento', 'solido')   # ferrugem
        if t >= 2:
            for u in range(12, 27, 3): add(E(u + .7, borda + 2.4, .6, .7), 'gema', 'luz')                     # veneno
        if t == 3: add(R(12, 28, -1, -.4), 'gema', 'luz'); gemas += [(9.8, 0, 1.2)]
    elif raca == 'elfo_sombrio':
        add(E(1.3, 0, 1.3, 1.3), 'gema', 'gema')
        add(R(2.6, 8.2, -.95, .95), 'couro', 'faixa')
        add(P((8, -4.6), (9.6, -4.6), (11.8, -6.4), (10.2, -1), (10.2, 1), (11.8, 6.4), (9.6, 4.6), (8, 4.6)), 'acento')
        fim = 30 if t < 3 else 33
        add(U(T(10.2, 19, -1.4, 1.4, -2.3, 2.3), T(19, fim, -2.3, 2.3, 0, 0)), 'metal', 'lamina')
        if t >= 2: add(T(11, fim - 1.5, -1.5, -1.0, -.3, 0), 'gema', 'luz')
        if t == 3: add(T(11, fim - 1.5, 1.0, 1.5, 0, .3), 'gema', 'luz'); gemas += [(1.3, 0, 1.3), (9.2, 0, 1.1)]
        else: gemas += [(1.3, 0, 1.1)]
    elif raca == 'fada':
        add(R(0, 25, -.8, .8), 'cabo', 'faixa')
        if t >= 2: add(P((18, .8), (21, 3.4), (22.5, 2.2), (20, .8)), 'acento'); add(P((14, -.8), (17, -3.4), (18.5, -2.2), (16, -.8)), 'acento')
        if t < 3:
            for (u, v, a, b) in ((31.6, 0, 2.2, 1.6), (29, 2.6, 1.6, 2.2), (29, -2.6, 1.6, 2.2), (26.8, 1.7, 1.4, 1.4), (26.8, -1.7, 1.4, 1.4)):
                add(E(u, v, a + (t - 1) * .4, b + (t - 1) * .4), 'acento')
            add(E(29, 0, 1.3, 1.3), 'gema', 'gema'); gemas += [(29, 0, 1.3)]
        else:
            add(P((29, -6.4), (30.1, -1.1), (35.6, 0), (30.1, 1.1), (29, 6.4), (27.9, 1.1), (22.6, 0), (27.9, -1.1)), 'gema', 'lamina')
            add(E(29, 0, 1.2, 1.2), 'brilho', 'luz')
            for (u, v) in ((24.5, -4.5), (33.5, 4.5), (25, 4.8)): add(E(u, v, .75, .75), 'brilho', 'luz')
            gemas += [(29, 0, 1.6)]
    elif raca == 'orc':
        add(R(0, 31, -1.15, 1.15), 'cabo', 'madeira'); add(R(2, 9, -1.4, 1.4), 'couro', 'couro')
        if t >= 2: add(R(10, 11.6, -1.35, 1.35), 'osso')
        k = 1.0 if t < 3 else 1.1
        cab = lambda pts: P(*[(18 + (u - 18) * k, v * k) for u, v in pts])
        frente = cab([(18, 1.1), (27, 1.1), (29.5, 5), (31, 9), (27, 10), (23, 9.4), (19, 10), (16.5, 9), (18, 5)])
        if t == 1: frente = M(frente, U(E(25.2, 10.2, .9, .9), E(30.2, 7.2, .8, .8), E(20.6, 10.4, .7, .7)))   # dentes de batalha
        add(frente, 'metal', 'lamina')
        if t >= 2: add(cab([(19, -1.1), (26, -1.1), (28, -4.5), (28.5, -7.4), (25, -6.8), (21, -7.4), (18, -4.5)]), 'metal', 'lamina')
        add(R(17.5, 27.5, -1.7, 1.7), 'ferro')                                       # alvado
        add(U(E(19.5, 3.4, .6, .6), E(24.5, 3.4, .6, .6), E(22, 6.6, .6, .6)), 'acento' if t == 1 else 'ferro')   # rebites
        add(T(31, 35.4, -1.3, 1.3, 0, 0), 'osso', 'lamina')                           # ponta de osso
        if t >= 2: add(cab([(21.6, 1.2), (23, 1.2), (24.4, 9.6), (23, 9.6)]), 'acento', 'pintura')   # pintura de guerra
        if t == 3:
            for u in (19.5, 23.5, 27.5): add(cab([(u, 9.8), (u + 1, 11), (u + 2, 9.8)]), 'metal', 'lamina')
            add(cab([(20.5, -2.2), (22, -2.2), (23.5, -6.4), (22, -6.4)]), 'gema', 'luz')
            carimbos.append((25.6 * 1.0, 5.6, 'caveira'))
            gemas += [(22.5, 0, 1.4)]
    elif raca == 'meio_gigante':
        if t == 1:
            add(R(0, 10, -1.35, 1.35), 'cabo', 'faixa')
            add(U(T(9, 31, -1.9, 1.9, -4.3, 4.3), E(31, 0, 3.2, 4.3)), 'cabo', 'veio')
            for (u, v) in ((17, -2.3), (21.5, 2.6), (26, -3.2), (29.5, 2.2), (32.5, -1)): add(E(u, v, .8, .8), 'metal')
        else:
            add(R(0, 22, -1.25, 1.25), 'cabo', 'faixa'); add(R(1.5, 7, -1.5, 1.5), 'couro', 'faixa')
            topo, larg = (33.5, 6) if t == 2 else (34.5, 6.6)
            add(R(20.5, topo, -larg, larg), 'pedra', 'pedra')
            add(U(R(20.5, 22, -larg - .4, larg + .4), R(topo - 1.5, topo, -larg - .4, larg + .4)), 'acento' if t == 3 else 'metal')
            if t == 3:
                add(U(R(24, 31, -3.6, -3), R(24, 31, 3, 3.6), R(24, 24.6, -3.6, 3.6), R(30.4, 31, -3.6, 3.6)), 'gema', 'luz')
                add(E(27.5, 0, 1.6, 1.6), 'gema', 'gema'); gemas += [(27.5, 0, 1.7)]
    elif raca == 'draconiano':
        add(R(0, 8, -1.05, 1.05), 'couro', 'faixa'); add(E(.9, 0, 1.2, 1.2), 'acento')
        add(P((8, -4.2), (10.2, -5.4), (9.8, -1), (9.8, 1), (10.2, 5.4), (8, 4.2)), 'acento')
        if t == 3:
            centro = lambda u: -0.007 * (u - 10) ** 2
            meia = lambda u: max(.3, 2.5 - .07 * (u - 10) + .55 * math.sin(u * 1.3))
        else:
            centro = lambda u: -0.008 * (u - 10) ** 2
            meia = lambda u: max(.3, 2.3 - .065 * (u - 10))
        add(C(9.8, 35, centro, meia), 'metal', 'lamina')
        if t >= 2: add(C(11, 31, lambda u: centro(u) + .2, lambda u: .32), 'gema', 'luz')
        if t >= 2:
            for u in (16, 21, 26): add(P((u, centro(u) - meia(u) + .2), (u + 1.6, centro(u) - meia(u) - 1.6), (u + 1.8, centro(u + 1.8) - meia(u + 1.8) + .2)), 'metal', 'lamina')
        gemas += [(9.1, 0, 1.2)] if t == 3 else []
    elif raca == 'morto_vivo':
        add(R(0, 28.5, -.9, .9), 'cabo', 'faixa' if t == 1 else 'osso')
        add(U(R(8, 10, -1.15, 1.15), R(18, 19.2, -1.15, 1.15)), 'couro', 'faixa')
        lam = P((26.5, -.9), (29.6, -.9), (30.2, -4), (28.6, -8.6), (25.6, -11.6), (21, -12.6), (23.6, -10.1), (25.6, -6.6), (26.1, -3))
        add(lam, 'metal', 'lamina')
        if t >= 2: add(P((24, -11.2), (26.8, -8.4), (28.2, -4.4), (27.6, -2.6), (27, -4.6), (25.7, -8.2), (23.2, -10.4)), 'gema', 'luz')
        if t == 3: add(E(28, 0, 1.7, 1.7), 'acento'); add(U(E(28.4, -.6, .5, .5), E(28.4, .6, .5, .5)), 'gema', 'luz'); gemas += [(28, 0, 1.5)]
    elif raca == 'tritao':
        add(R(0, 24, -.85, .85), 'cabo', 'faixa')
        add(R(23.5, 25.6, -5.6, 5.6), 'metal')
        for v0 in (-4.7, 0, 4.7):
            ext = 33 if v0 == 0 else 31
            add(U(R(25.6, ext, v0 - .85, v0 + .85), P((ext, v0 - 1.8), (ext + 3.4 - (0 if v0 == 0 else .6), v0), (ext, v0 + 1.8))), 'metal', 'lamina')
        if t >= 2: add(U(E(24.5, -5.8, .9, .9), E(24.5, 5.8, .9, .9), E(22.6, 0, 1, 1.4)), 'acento')
        if t == 3:
            for v0 in (-4.7, 0, 4.7): add(R(26, 30, v0 - .25, v0 + .25), 'gema', 'luz')
            add(E(24.5, 0, 1.3, 1.3), 'gema', 'gema'); gemas += [(24.5, 0, 1.4)]
    elif raca == 'licantropo':
        add(R(2, 11.5, -4.3, 4.3), 'couro', 'faixa')
        add(R(1.5, 4.5, -4.8, 4.8), 'metal'); add(R(11, 13.6, -4.9, 4.9), 'metal')
        for v0, fim in ((-3, 28 + t), (0, 30 + t), (3, 28 + t)):
            add(C(13.6, fim, lambda u, v0=v0: v0 + .011 * (u - 13.6) ** 2, lambda u, fim=fim: 1.35 * (1 - (u - 13.6) / (fim - 13.6)) + .2), 'metal', 'lamina')
        if t >= 2: add(U(E(12.3, -3, .6, .6), E(12.3, 0, .6, .6), E(12.3, 3, .6, .6)), 'acento')
        if t == 3: add(E(7.5, 0, 1.9, 1.9), 'gema', 'gema'); gemas += [(7.5, 0, 1.8)]
    elif raca == 'vampiro':
        add(E(1.3, 0, 1.3, 1.3), 'gema' if t >= 2 else 'acento', 'gema' if t >= 2 else 'solido')
        add(R(2.6, 8.3, -.8, .8), 'couro', 'faixa')
        add(P((2.4, 1.2), (3.2, 3.3), (5, 4.3), (7.5, 4.3), (9, 3.6), (9, 2.6), (7.5, 3.3), (5, 3.3), (3.8, 2.6), (3.3, 1.2)), 'acento')
        add(E(9.6, 0, 1.5, 3.9), 'acento')
        add(R(8.8, 9.9, -6.2, -1), 'acento')
        if t == 3: add(P((8.6, -6.2), (11.6, -8), (10.6, -5.6), (12.2, -5.8), (9.9, -3.6)), 'acento')
        add(U(R(10.6, 13, -1.1, 1.1), T(13, 37.3, -.9, .9, -.35, .35)), 'metal', 'lamina')
        if t >= 2: add(R(13, 30, -.18, .18), 'gema', 'luz')
        gemas += [(1.3, 0, 1.2)] if t >= 2 else []
    elif raca == 'saci':   # Bastão de Taquara: bambu com nós, fita vermelha; no III um redemoinho no topo
        add(R(0, 33, -1.05, 1.05), 'cabo', 'madeira')
        add(U(*[R(u, u + 1, -1.35, 1.35) for u in (5, 11, 17, 23, 30)]), 'ferro')               # nós da taquara
        add(U(R(26, 28, -1.3, 1.3), P((27, 1.2), (25, 4.2), (26.4, 4.6), (28, 1.2))), 'acento')   # fita amarrada
        if t >= 2: add(U(*[P((u, -1.2), (u + 1.2, -1.2), (u + 2.6, 1.2), (u + 1.4, 1.2)) for u in (2, 7, 13, 19)]), 'gema', 'pintura')
        if t == 3:
            for k, (du, rv) in enumerate(((0, 1.2), (1.6, 2), (3.2, 2.8))):   # redemoinho: funil de vento abrindo para cima
                add(M(E(33 + du, 0, .9, rv), E(33 + du, 0, .4, rv - .7)), 'brilho', 'luz')
            add(E(32, 0, 1.1, 1.1), 'gema', 'gema'); gemas += [(32, 0, 1.2)]
        else: add(T(33, 35.5, -1.05, 1.05, -.3, .3), 'cabo', 'madeira')
    elif raca == 'anansi':   # Agulha do Tecelão: agulha com olho, guarda de patas, cabo enrolado em teia
        add(R(0, 8.5, -.9, .9), 'cabo', 'madeira'); add(E(.8, 0, 1.2, 1.2), 'metal')
        add(U(*[P((u, -1), (u + .6, -1), (u + 1.6, 1), (u + 1, 1)) for u in (1.6, 3.6, 5.6)]), 'acento')   # teia no cabo
        for sg in (-1, 1):   # patas de aranha na guarda, dobradas para trás
            add(U(P((9.6, 1.2 * sg), (8.2, 3.6 * sg), (6.8, 4.8 * sg), (7.4, 5.4 * sg), (9, 4 * sg), (10.6, 1.2 * sg)),
                  P((10.4, 1.2 * sg), (10.6, 4.4 * sg), (9.8, 6.2 * sg), (10.6, 6.6 * sg), (11.6, 4.4 * sg), (11.4, 1.2 * sg))), 'metal')
        add(R(8.5, 10.8, -1.4, 1.4), 'metal')
        larg = 1.0 if t < 3 else 1.2
        add(M(T(10.8, 37, -larg, larg, -.15, .15), E(14, 0, .9, .35)), 'metal', 'lamina')       # olho da agulha
        if t >= 2: add(R(16, 33, -.15, .15), 'gema', 'luz')
        if t == 3:
            for u in (13, 18, 23, 28): add(P((u, -1.3), (u + .5, -3.2), (u + 1, -1.3)), 'acento', 'luz')
            add(E(9.6, 0, 1.3, 1.3), 'gema', 'gema'); gemas += [(9.6, 0, 1.4)]
    elif raca == 'kitsune':   # Leque das Chamas de Raposa: varetas laqueadas, papel com chamas
        add(R(0, 7.5, -.9, .9), 'cabo', 'madeira')
        abre = 40 if t == 1 else 46
        raio = 18.5 if t < 3 else 20
        def setor(r0, r1, a0, a1):
            return lambda u, v: r0 <= math.hypot(u - 7, v) <= r1 and a0 <= math.degrees(math.atan2(v, u - 7)) <= a1
        add(setor(6, raio, -abre, abre), 'metal', 'pintura')                                        # papel
        for k in range(-abre, abre + 1, 10):
            a = math.radians(k)
            add(lambda u, v, a=a: 0 <= (u - 7) * math.cos(a) + v * math.sin(a) <= raio + .4 and abs(-(u - 7) * math.sin(a) + v * math.cos(a)) <= .38, 'cabo')
        add(setor(raio - 2.2, raio + .4, -abre, abre), 'acento', 'pintura')                           # borda de chama
        for k in range(-abre + 5, abre, 10):
            a = math.radians(k); add(E(7 + (raio - 4.5) * math.cos(a), (raio - 4.5) * math.sin(a), 1.1, 1.1), 'acento', 'pintura')
        if t >= 2:
            for k in range(-abre + 5, abre, 20):
                a = math.radians(k); add(E(7 + (raio + 1) * math.cos(a), (raio + 1) * math.sin(a), .8, .8), 'gema', 'luz')
        add(E(7, 0, 1.4, 1.4), 'gema' if t == 3 else 'acento', 'gema' if t == 3 else 'solido')
        gemas += [(7, 0, 1.4)] if t == 3 else []
    elif raca == 'valhalla':   # Lança do Salão Dourado: haste com anéis de ouro, ponta em folha
        add(R(0, 27.5, -.85, .85), 'cabo', 'madeira')
        add(U(R(2, 3.2, -1.1, 1.1), R(12, 13.2, -1.1, 1.1), R(22, 23.2, -1.1, 1.1)), 'acento')
        add(T(25.5, 28.5, -1.3, 1.3, -1, 1), 'acento')                                              # alvado de ouro
        w = 2.4 if t < 3 else 2.8
        add(U(T(28.5, 31.5, -.9, .9, -w, w), T(31.5, 37.8, -w, w, 0, 0)), 'metal', 'lamina')
        if t >= 2: add(U(P((26, -1.2), (24.4, -4.2), (27.4, -1.2)), P((26, 1.2), (24.4, 4.2), (27.4, 1.2))), 'acento', 'lamina')   # asas
        if t >= 2: add(R(30, 35.5, -.25, .25), 'gema', 'luz')
        if t == 3: add(E(27, 0, 1.1, 1.1), 'gema', 'gema'); gemas += [(27, 0, 1.2)]
    elif raca == 'arboreo':   # Bastão de Seiva Viva: galho retorcido, raízes segurando a seiva, folhas
        onda = lambda u: .55 * math.sin(u * .42)
        add(C(0, 28.5, onda, lambda u: 1.15 - .15 * (u > 20)), 'cabo', 'madeira')
        add(M(E(32, 0, 3.6, 3.6), E(32, 0, 2.1, 2.1)), 'cabo', 'madeira')                             # raízes em anel
        add(U(P((29.6, -2.6), (35.6, -4.6), (34.6, -2.4)), P((29.6, 2.6), (35.6, 4.6), (34.6, 2.4))), 'cabo', 'madeira')
        add(E(32, 0, 1.9, 1.9), 'gema', 'gema'); gemas += [(32, 0, 1.6)]                               # seiva
        folhas = [(21, -2.2), (14, 2.1)] + ([(26.5, 2.6), (8, -2)] if t >= 2 else [])
        for (u, v) in folhas: add(E(u, v, 1.3, .8), 'acento', 'solido')
        if t == 3: add(U(*[R(u, u + 2.4, onda(u) - .2, onda(u) + .2) for u in (4, 10, 16, 22)]), 'gema', 'luz')   # seiva acesa
    elif raca == 'mumia':
        add(R(0, 9, -1.05, 1.05), 'couro' if t == 1 else 'cabo', 'faixa'); add(E(.8, 0, 1.2, 1.2), 'acento')
        if t >= 2:
            for u in (2.5, 5, 7.5): add(R(u, u + .9, -1.2, 1.2), 'acento')
        add(R(9, 10.4, -2.3, 2.3), 'acento')
        add(U(R(10.4, 20, -1.4, 1.4), P((20, -1.4), (24, -1.8), (28.5, -.5), (31, 2.5), (31.5, 6), (30, 8.6), (29, 7), (29.2, 4), (27.5, 1.8), (24, .6), (20, 1.4))), 'metal', 'lamina')
        if t >= 2: add(R(11, 19, -.25, .25), 'gema', 'luz')
        if t == 3: add(E(9.7, 0, 1.2, 1.2), 'gema', 'gema'); gemas += [(9.7, 0, 1.3)]
    if raca in ESPELHAR:   # fio e cabeça para o lado de cima do cabo, como nas ferramentas do jogo
        p = [((lambda f: (lambda u, v: f(u, -v)))(f), mat, tipo) for f, mat, tipo in p]
        gemas = [(u, -v, r) for u, v, r in gemas]
        carimbos = [(u, -v, n) for u, v, n in carimbos]
    return p, gemas, carimbos

# armas com lado: no jogo a cabeça do machado e o fio ficam acima do cabo (v negativo) e apontam para a frente na mão
ESPELHAR = {'orc', 'goblin', 'mumia', 'licantropo'}

CARIMBOS = {
    'caveira': ([" ### ", "#####", "#o#o#", "#####", " # # "], {'#': 'osso', 'o': 'luz'}),
}

# ------------------------------------------------------------------ pintura

def uv(x, y):
    a, b = (x + .5) / K - 2.5, 29.5 - (y + .5) / K
    return (a + b) / R2, (a - b) / R2

def px_de(u, v): return (2.5 + (u + v) / R2) * K, (29.5 - (u - v) / R2) * K

def ruido(x, y, sem=0):
    h = (x * 374761393 + y * 668265263 + sem * 2246822519) & 0xffffffff
    h = ((h ^ (h >> 13)) * 1274126177) & 0xffffffff
    return ((h ^ (h >> 16)) & 0xffff) / 0xffff

LUZ = (-0.62, -0.62, 0.48)   # de cima à esquerda, um pouco de frente

def pintar(raca, t):
    metal, cabo, acento, gema = PALETA[raca][t - 1]
    gema = gema or acento
    brilho = mistura(gema, (255, 255, 230), .45)
    pedra = (150, 146, 156) if t == 2 else (168, 152, 176)
    couro = tuple(max(0, c - 30) for c in cabo)
    cores = dict(metal=metal, cabo=cabo, acento=acento, gema=gema, brilho=brilho, couro=couro, pedra=pedra,
                 osso=(226, 214, 186), ferro=mul(metal, .62))
    rampas = {k: rampa(c) for k, c in cores.items()}
    partes, gemas, carimbos = desenho(raca, t)
    dono = {}
    for y in range(S):
        for x in range(S):
            u, v = uv(x, y)
            for i, (f, mat, tipo) in enumerate(partes):
                if f(u, v): dono[x, y] = i
    # relevo: distância até a borda da própria peça (lâmina: até a borda da silhueta da lâmina)
    def dist(x, y, i):
        for d in range(1, 6):
            for dx in range(-d, d + 1):
                for dy in range(-d, d + 1):
                    if max(abs(dx), abs(dy)) == d and dono.get((x + dx, y + dy)) != i: return d
        return 6
    alt = {}
    for (x, y), i in dono.items():
        f, mat, tipo = partes[i]
        teto = (2.2 if tipo in ('lamina', 'luz') else 3.0) * K
        alt[x, y] = min(dist(x, y, i), teto) / teto
    img = Image.new('RGBA', (S, S)); pxs = img.load()
    faixa_u = {}
    for (x, y), i in dono.items():
        u = uv(x, y)[0]; a0, a1 = faixa_u.get(i, (u, u)); faixa_u[i] = (min(a0, u), max(a1, u))
    fio_luz = set()
    lx, ly, lz = LUZ; ln = math.sqrt(lx * lx + ly * ly + lz * lz); lx, ly, lz = lx / ln, ly / ln, lz / ln
    for (x, y), i in dono.items():
        f, mat, tipo = partes[i]; r = rampas[mat]; u, v = uv(x, y)
        h = lambda a, b: alt.get((a, b), 0.0) if dono.get((a, b)) == i else 0.0
        gx = (h(x + 1, y) - h(x - 1, y)) * 1.6; gy = (h(x, y + 1) - h(x, y - 1)) * 1.6
        nx, ny, nz = -gx, -gy, 1.0; nn = math.sqrt(nx * nx + ny * ny + nz * nz)
        luz = (nx * lx + ny * ly + nz * lz) / nn            # plano = lz
        luz = .52 + (luz - lz) * .95                         # plano fica no tom médio
        if tipo == 'lamina':
            luz += .05 * (ruido(int(v * 2), 0, 7) - .5)        # riscos de forja ao longo da lâmina
            if ruido(x, y, 3) > .96: luz += .18
        elif tipo == 'madeira' or mat == 'cabo':
            luz += .11 * math.sin(v * 3.1 + .7 * math.sin(u * .55)) + .05 * (ruido(x, y, 5) - .5)
        elif tipo in ('couro', 'faixa'):
            if int(u * 1.25 + v * .7) % 3 == 0: luz -= .2
        elif tipo == 'pedra':
            luz += .16 * (ruido(x, y, 11) - .5)
            if (x - y) % 9 == 0 and ruido(x, y, 2) < .5: luz -= .3
        elif tipo == 'gema':
            luz += .14 if (u + v) % 2 < 1 else -.04
        elif tipo == 'pintura':
            luz += .1 * (ruido(x, y, 9) - .5)
        elif tipo == 'veio':
            luz += .12 * math.sin(v * 2.4 + u * .2) + .07 * (ruido(x, y, 4) - .5)
        if mat == 'osso': luz += .05
        if tipo == 'luz':
            c = r[4] if ruido(x, y, 1) > .45 else r[3]
        else:
            k = 1 if luz < .42 else 2 if luz < .6 else 3 if luz < .78 else 4
            if tipo == 'pintura': k = min(k, 3)
            c = r[k]
        if tipo == 'lamina' and mat in ('metal', 'gema'):
            a0, a1 = faixa_u[i]; tn = (u - a0) / max(.01, a1 - a0)
            c = mistura(c, rampas['brilho'][3] if t >= 2 else rampas[mat][4], (.5 if t == 3 else .32 if t == 2 else .16) * tn)   # degradê até a ponta
            borda = any((x + dx, y + dy) not in dono for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if t >= 2 and borda: c = rampas['brilho'][4 if (x + y) % 3 else 3]; fio_luz.add((x, y))   # fio luminoso
        pxs[x, y] = c + (255,)
    for (cu, cv, nome) in carimbos:
        linhas, pal = CARIMBOS[nome]; cx, cy = px_de(cu, cv)
        e2 = 1
        x0, y0 = round(cx) - len(linhas[0]) * e2 // 2, round(cy) - len(linhas) * e2 // 2
        for j, ln_ in enumerate(linhas):
            for k_, ch in enumerate(ln_):
                if ch == ' ': continue
                rr = rampas['osso'] if pal[ch] == 'osso' else rampas['brilho']
                tom = rr[4] if pal[ch] == 'luz' else (rr[3] if j < 2 else rr[2] if j < 4 else rr[1])
                for ax in range(e2):
                    for ay in range(e2):
                        q = (x0 + k_ * e2 + ax, y0 + j * e2 + ay)
                        pxs[q] = tom + (255,); dono[q] = dono.get(q, 0)
    vazio = lambda x, y: (x, y) not in dono
    for y in range(S):
        for x in range(S):
            if not vazio(x, y): continue
            viz = [dono[q] for q in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)) if q in dono]
            if viz:
                pxs[x, y] = rampas[partes[max(viz)][1]][0] + (255,)
    if t >= 2:   # reflexo na ponta
        ponta = max((q for q in dono if partes[dono[q]][2] == 'lamina'), key=lambda q: uv(*q)[0], default=None)
        if ponta: pxs[ponta] = (255, 252, 236, 255)
    espessura = {}
    for (x, y), i in dono.items():
        f, mat, tipo = partes[i]
        if mat == 'gema' and tipo == 'gema': e = 2.8
        elif tipo == 'luz': e = 1.3
        elif tipo == 'lamina': h = alt.get((x, y), 0); e = .6 if h < .4 else 1.0 if h < .8 else 1.5   # fio fino, quina grossa
        elif tipo == 'pedra' or tipo == 'veio': e = 2.4
        elif mat in ('acento', 'ferro', 'osso'): e = 1.8
        else: e = 1.4
        espessura[x, y] = e
    for y in range(S):        # o contorno acompanha a peça vizinha mais fina
        for x in range(S):
            if (x, y) in espessura or img.getpixel((x, y))[3] == 0: continue
            viz = [espessura[q] for q in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)) if q in espessura]
            espessura[x, y] = min(viz) if viz else 0.6
    emite = {q for q, i in dono.items() if t == 3 and (partes[i][2] == 'luz' or partes[i][1] == 'gema')} | fio_luz
    if t >= 2:   # faíscas soltas em volta da lâmina
        lam = [q for q, i in dono.items() if partes[i][2] == 'lamina']
        cand = sorted({(x + dx, y + dy) for (x, y) in lam for dx in (-4, 4) for dy in (-3, 3)
                       if 0 <= x + dx < S and 0 <= y + dy < S and img.getpixel((x + dx, y + dy))[3] == 0
                       and all(img.getpixel((min(S - 1, max(0, x + dx + a)), min(S - 1, max(0, y + dy + b))))[3] == 0 for a in (-1, 0, 1) for b in (-1, 0, 1))},
                      key=lambda q: ruido(q[0], q[1], 77))
        for q in cand[:6 if t == 2 else 12]:
            pxs[q] = rampas['brilho'][4] + (255,); espessura[q] = .5; emite.add(q)
    return img, gemas, rampas, espessura, emite

# ------------------------------------------------------------------ modelos

# tamanho na mão: todas 20% maiores que a espada do jogo; as armas pesadas ainda mais
BASE = 1.45
GRANDES = {'meio_gigante': 1.7, 'orc': 1.6, 'morto_vivo': 1.65, 'tritao': 1.6, 'anao': 1.55, 'valhalla': 1.6, 'arboreo': 1.55, 'saci': 1.5}

def display(raca):
    k = GRANDES.get(raca, BASE)
    s = lambda base: [round(base * k, 3)] * 3
    return {
        'thirdperson_righthand': {'rotation': [0, -90, 55], 'translation': [0, 4, .5], 'scale': s(.85)},
        'thirdperson_lefthand': {'rotation': [0, 90, -55], 'translation': [0, 4, .5], 'scale': s(.85)},
        'firstperson_righthand': {'rotation': [0, -90, 25], 'translation': [1.13, 3.2, 1.13], 'scale': s(.68)},
        'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [1.13, 3.2, 1.13], 'scale': s(.68)},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': s(.5)},
        'head': {'rotation': [0, 180, 0], 'translation': [0, 13, 7], 'scale': [1, 1, 1]},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': s(1)},
        'gui': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
    }

def modelo_voxel(chave, img, espessura, emite):
    """Sprite em blocos: cada trecho de uma fileira com a mesma espessura vira um elemento.
    Lâmina fina no fio e mais grossa no meio, cabo médio, guarda e osso salientes, gema bem saltada.
    1 px do sprite = 0,5 unidade do modelo; a frente e o verso usam o próprio sprite."""
    els = []
    for y in range(S):
        x = 0
        while x < S:
            if img.getpixel((x, y))[3] == 0: x += 1; continue
            e, luz = espessura.get((x, y), .6), (x, y) in emite
            x1 = x
            while x1 + 1 < S and img.getpixel((x1 + 1, y))[3] and espessura.get((x1 + 1, y), .6) == e and ((x1 + 1, y) in emite) == luz:
                x1 += 1
            P = 16 / S
            u0, u1, v0, v1 = round(x * P, 4), round((x1 + 1) * P, 4), round(y * P, 4), round((y + 1) * P, 4)
            el = {'from': [u0, 16 - v1, round(8 - e / 2, 3)], 'to': [u1, 16 - v0, round(8 + e / 2, 3)],
                  'faces': {'north': {'uv': [u1, v0, u0, v1], 'texture': '#0'}, 'south': {'uv': [u0, v0, u1, v1], 'texture': '#0'},
                            'up': {'uv': [u0, v0, u1, v1], 'texture': '#0'}, 'down': {'uv': [u0, v0, u1, v1], 'texture': '#0'},
                            'west': {'uv': [u0, v0, round(u0 + P, 4), v1], 'texture': '#0'}, 'east': {'uv': [round(u1 - P, 4), v0, u1, v1], 'texture': '#0'}}}
            if luz: el['light_emission'] = 12
            els.append(el)
            x = x1 + 1
    return {'textures': {'0': f'reinos:item/armas/{chave}', 'particle': f'reinos:item/armas/{chave}'},
            'gui_light': 'front', 'elements': els}

RACAS = ['humano', 'anao', 'gnomo', 'goblin', 'elfo_sombrio', 'fada', 'orc', 'meio_gigante', 'draconiano',
         'morto_vivo', 'tritao', 'licantropo', 'vampiro', 'mumia', 'saci', 'anansi', 'kitsune', 'valhalla', 'arboreo']

def main():
    with zipfile.ZipFile(PACK) as z: data = {n: z.read(n) for n in z.namelist() if not n.endswith('/')}
    for n in [n for n in data if '/armas/' in n and '_icone' in n]: del data[n]      # ícones 16 px da versão anterior
    imgs = []
    for raca in RACAS:
        for t in (1, 2, 3):
            k = f'{raca}_{t}'
            img, gemas, _, esp, emite = pintar(raca, t); imgs.append(img)
            buf = io.BytesIO(); img.save(buf, 'PNG')
            data[f'assets/reinos/textures/item/armas/{k}.png'] = buf.getvalue()
            m = modelo_voxel(k, img, esp, emite); m['display'] = display(raca)
            data[f'assets/reinos/models/item/armas/{k}.json'] = json.dumps(m, separators=(',', ':')).encode()
            data.pop(f'assets/reinos/models/item/armas/{k}_3d.json', None)
            data[f'assets/reinos/items/armas/{k}.json'] = json.dumps(
                {'model': {'type': 'minecraft:model', 'model': f'reinos:item/armas/{k}'}}, indent=1).encode()
    tmp = PACK.with_suffix('.tmp')
    with zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for n, b in sorted(data.items()): z.writestr(n, b)
    tmp.replace(PACK)
    print(f'Armas: {len(imgs)} armas {S}x{S} em blocos; pack com {PACK.stat().st_size // 1024} KB')
    if '--previa' in sys.argv:
        dest = sys.argv[sys.argv.index('--previa') + 1]
        esc = 4; cel = S * esc + 12
        prev = Image.new('RGBA', (len(RACAS) * cel + 12, 3 * cel + 12), (56, 52, 60, 255))
        for i, img in enumerate(imgs):
            prev.alpha_composite(img.resize((S * esc, S * esc), Image.NEAREST), (12 + (i // 3) * cel, 12 + (i % 3) * cel))
        prev.save(dest)

if __name__ == '__main__': main()
