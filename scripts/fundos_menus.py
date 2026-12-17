#!/usr/bin/env python3
"""Fundos dos menus do REINOS (fonte reinos:gui), desenhados pixel a pixel.

Cada menu tem cor de faixa e emblema próprios e moldura só nos espaços que o código usa como botão.
O fundo é um glifo de 176 px de largura que o título desenha por cima da textura do baú:
  54 espaços -> 176x222, 27 espaços -> 176x168 (mesma geometria do baú vanilla).

Uso: python3 scripts/fundos_menus.py [--previa /tmp/menus.png]
Os glifos ficam em \\ue000.. na ordem de MENUS; Menus.GLIFO no Java segue a mesma ordem.
"""
from pathlib import Path
import io, json, random, sys, zipfile
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / 'src/main/resources/REINOS-pack.zip'

def faixa(a, b): return list(range(a, b + 1))

# nome, linhas do baú, cor da faixa, emblema, espaços usados (None = grade inteira)
MENUS = [
    ('escolha_raca',   6, (112, 26, 30),  'coroa',   faixa(10, 16) + faixa(19, 25) + [28]),
    ('escolha_classe', 6, (34, 50, 96),   'espadas', faixa(10, 16) + faixa(19, 25) + [28, 29, 45]),
    ('escolha_reino',  6, (26, 76, 48),   'escudo',  [4] + faixa(10, 16) + faixa(19, 22) + [28, 30, 32, 34, 40]),
    ('confirmacao',    6, (72, 36, 94),   'espelho', faixa(11, 14) + faixa(20, 23) + [40, 45]),
    ('perfil',         6, (22, 74, 80),   'estrela', None),
    ('mercado',        6, (112, 64, 20),  'moeda',   faixa(0, 44) + [45, 49, 53]),
    ('talentos',       3, (30, 32, 78),   'livro',   [4, 10, 13, 16, 18, 21, 23, 26]),
    ('caravana',       3, (98, 74, 40),   'roda',    [10, 12, 14, 16, 22]),
]

OURO = (224, 176, 74); OURO_ESC = (150, 106, 40); BORDA = (18, 13, 10)

EMBLEMAS = {  # 11x11, '#' ouro, '+' ouro escuro
    'coroa':   ["           ", "           ", " #   #   # ", " ## ### ## ", " ######### ", " #+#+#+#+# ", " ######### ", " ######### ", "           ", "           ", "           "],
    'espadas': ["#         #", "##       ##", " ##     ## ", "  ##   ##  ", "   ## ##   ", "    ###    ", "   ## ##   ", "  ++   ++  ", " ++     ++ ", "++       ++", "           "],
    'escudo':  [" ######### ", " #+++#+++# ", " #+++#+++# ", " ######### ", " #+++#+++# ", " #+++#+++# ", "  #++#++#  ", "   #+#+#   ", "    ###    ", "     #     ", "           "],
    'espelho': ["   #####   ", "  #+++++#  ", " #+++++++# ", " #++   ++# ", " #+++++++# ", "  #+++++#  ", "   #####   ", "     #     ", "     #     ", "   #####   ", "           "],
    'estrela': ["     #     ", "     #     ", "    ###    ", "###########", " ##+++++## ", "  #+++++#  ", "  ##+++##  ", " ###   ### ", " ##     ## ", " #       # ", "           "],
    'moeda':   ["   #####   ", "  #+++++#  ", " #++###++# ", " #+#+++++# ", " #++###++# ", " #+++++#+# ", " #++###++# ", "  #+++++#  ", "   #####   ", "           ", "           "],
    'livro':   [" ####+#### ", " #++#+#++# ", " #++#+#++# ", " #++#+#++# ", " #++#+#++# ", " #++#+#++# ", " #########+", "  +++++++++", "           ", "           ", "           "],
    'roda':    ["   #####   ", "  #+ # +#  ", " #+ +#+ +# ", " # + # + # ", " ##########", " # + # + # ", " #+ +#+ +# ", "  #+ # +#  ", "   #####   ", "           ", "           "],
}

def mistura(c, d, t): return tuple(round(c[i] + (d[i] - c[i]) * t) for i in range(3))
def escurecer(c, f): return tuple(max(0, min(255, round(v * f))) for v in c)

def madeira(img, x0, y0, x1, y1, rnd, base=(52, 37, 27)):
    """Tábuas horizontais de 9 px com veios e emendas desencontradas."""
    px = img.load()
    for y in range(y0, y1):
        tabua = (y - y0) // 9
        tom = 0.92 + 0.12 * ((tabua * 7) % 5) / 4
        emenda = 23 + (tabua * 61) % 120
        for x in range(x0, x1):
            f = tom * (0.95 + 0.06 * rnd.random())
            if (x * 3 + tabua * 11 + (y // 2)) % 17 == 0: f *= 0.9            # veio
            c = escurecer(base, f)
            if (y - y0) % 9 == 8: c = escurecer(base, 0.62)                  # junta entre tábuas
            elif x == x0 + emenda: c = escurecer(base, 0.7)                   # emenda
            px[x, y] = c + (255,)

def moldura(img, x0, y0, x1, y1):
    px = img.load()
    for x in range(x0, x1 + 1):
        for y in (y0, y1): px[x, y] = BORDA + (255,)
    for y in range(y0, y1 + 1):
        for x in (x0, x1): px[x, y] = BORDA + (255,)
    for x in range(x0 + 1, x1):
        px[x, y0 + 1] = OURO + (255,); px[x, y1 - 1] = OURO_ESC + (255,)
    for y in range(y0 + 1, y1):
        px[x0 + 1, y] = OURO + (255,); px[x1 - 1, y] = OURO_ESC + (255,)
    for cx, cy in ((x0 + 2, y0 + 2), (x1 - 4, y0 + 2), (x0 + 2, y1 - 4), (x1 - 4, y1 - 4)):   # rebites
        for dx in range(3):
            for dy in range(3):
                px[cx + dx, cy + dy] = (OURO if dx + dy < 2 else OURO_ESC) + (255,)

def espaco(img, x, y, nobre):
    """Espaço 18x18 com o canto de cima (x,y); o item fica em x+1,y+1."""
    px = img.load()
    aro = OURO_ESC if nobre else (40, 30, 23)
    for i in range(18):
        for j in range(18):
            if i in (0, 17) or j in (0, 17): c = aro
            elif i == 1 or j == 1: c = (12, 10, 9)
            elif i == 16 or j == 16: c = (74, 60, 46)
            else: c = (28, 23, 20)
            px[x + i, y + j] = c + (255,)
    if nobre:   # cantos dourados
        for (i, j) in ((0, 0), (17, 0), (0, 17), (17, 17)): px[x + i, y + j] = OURO + (255,)

def faixa_titulo(img, cor, emblema):
    px = img.load()
    for y in range(3, 16):
        for x in range(3, 173):
            px[x, y] = mistura(escurecer(cor, 1.18), escurecer(cor, 0.72), (y - 3) / 12) + (255,)
    for x in range(3, 173):
        px[x, 16] = OURO_ESC + (255,)
    # ponta de flâmula na direita, emblema logo antes
    for i, linha in enumerate(EMBLEMAS[emblema]):
        for j, ch in enumerate(linha):
            if ch != ' ': px[156 + j, 4 + i] = (OURO if ch == '#' else OURO_ESC) + (255,)

def fundo(nome, linhas, cor, emblema, usados):
    alto = 114 + linhas * 18
    img = Image.new('RGBA', (176, alto))
    rnd = random.Random(nome)
    madeira(img, 0, 0, 176, alto, rnd)
    moldura(img, 0, 0, 175, alto - 1)
    faixa_titulo(img, cor, emblema)
    usados = set(range(linhas * 9)) if usados is None else set(usados)
    for s in range(linhas * 9):
        if s in usados: espaco(img, 7 + (s % 9) * 18, 17 + (s // 9) * 18, True)
    # divisa entre o menu e o inventário: corda dourada
    yd = 17 + linhas * 18 + 6
    px = img.load()
    for x in range(6, 170):
        px[x, yd] = (OURO if (x // 2) % 2 == 0 else OURO_ESC) + (255,)
        px[x, yd + 1] = escurecer(OURO_ESC, 0.6) + (255,)
    # inventário do jogador (3 linhas) e barra de atalhos
    yi = 18 + linhas * 18 + 13
    for lin in range(3):
        for col in range(9): espaco(img, 7 + col * 18, yi - 1 + lin * 18, False)
    for col in range(9): espaco(img, 7 + col * 18, yi + 57, False)
    return img

def main():
    with zipfile.ZipFile(PACK) as z: data = {n: z.read(n) for n in z.namelist() if not n.endswith('/')}
    fonte = json.loads(data['assets/reinos/font/gui.json'])
    espacos = [p for p in fonte['providers'] if p.get('type') == 'space']
    provs, imgs = [], []
    for i, (nome, linhas, cor, emb, usados) in enumerate(MENUS):
        img = fundo(nome, linhas, cor, emb, usados)
        buf = io.BytesIO(); img.save(buf, 'PNG')
        data[f'assets/reinos/textures/font/gui/{nome}.png'] = buf.getvalue()
        provs.append({'type': 'bitmap', 'file': f'reinos:font/gui/{nome}.png', 'ascent': 13, 'height': img.height, 'chars': [chr(0xE000 + i)]})
        imgs.append(img)
    fonte['providers'] = provs + espacos
    data['assets/reinos/font/gui.json'] = json.dumps(fonte, ensure_ascii=False, indent=2).encode()
    tmp = PACK.with_suffix('.tmp')
    with zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED) as z:
        for n, b in sorted(data.items()): z.writestr(n, b)
    tmp.replace(PACK)
    print('Fundos:', ', '.join(m[0] for m in MENUS))
    if '--previa' in sys.argv:
        dest = sys.argv[sys.argv.index('--previa') + 1]
        W = sum(i.width + 8 for i in imgs); prev = Image.new('RGBA', (W, 222), (30, 30, 30, 255)); x = 0
        for im in imgs: prev.alpha_composite(im, (x, 0)); x += im.width + 8
        prev.resize((prev.width * 2, prev.height * 2), Image.NEAREST).save(dest)

if __name__ == '__main__': main()
