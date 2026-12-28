"""Sons A07, sintetizados do zero (sem gravação nem amostra de terceiros). Uso: python gerar.py [--amostra arquivo.mp3]
Gera OGG mono curto e manifest.json. Três variantes por profissão: o jogo sorteia uma, para a repetição cansar menos."""
import json, subprocess, sys, wave
from pathlib import Path
import numpy as np
A = Path(__file__).resolve().parent; T = 44100; rng = np.random.default_rng(7)
t = lambda s: np.arange(int(T * s)) / T
ruido = lambda n, m=1: np.convolve(rng.standard_normal(n), np.ones(m) / m ** .5, 'same')
janela = lambda x, d, a=.5: np.clip(np.sin(np.pi * np.clip(x / d, 0, 1) ** a), 0, 1) ** 2

def modos(f, dur, lista, estalo=0, m=6, corte=170):
    x = t(dur); return sum(a * np.sin(2 * np.pi * f * k * x + k) * np.exp(-x * d) for k, a, d in lista) + estalo * ruido(len(x), m) * np.exp(-x * corte)
madeira = lambda f, dur=.16, e=.25: modos(f, dur, ((1, 1, 34), (2.76, .45, 60), (5.4, .2, 95)), e)
metal = lambda f, dur=.5, q=9: modos(f, dur, ((1, 1, q), (2, .5, q * 1.5), (2.98, .3, q * 2.2), (4.2, .16, q * 3.4)))
bigorna = lambda f: modos(f, .42, ((1, .8, 13), (1.51, .7, 15), (2.43, .5, 22), (3.9, .25, 40)), .15, 3)
pedra = lambda f: modos(f, .15, ((1, .7, 60), (1.7, .5, 75), (3.3, .4, 110)), .5, 3, 80)
abafado = lambda f, dur=.2: modos(f, dur, ((1, 1, 26), (1.6, .3, 45)), .2, 24, 90)
def folha(dur, m=9):
    x = t(dur); n = ruido(len(x), 5); return (n - np.convolve(n, np.ones(m * 3) / (m * 3), "same")) * janela(x, dur) * (.7 + .3 * np.sin(2 * np.pi * 17 * x))
def gota(f, dur=.12):
    x = t(dur); return np.sin(2 * np.pi * (f * x + f * 2.2 * x ** 2)) * np.exp(-x * 30) * np.clip(x / .004, 0, 1)
def corda(f):
    x = t(.3); return sum(np.sin(2 * np.pi * f * k * x) / k * np.exp(-x * (14 + 6 * k)) for k in range(1, 6)) + .3 * folha(.3, 5)
def trompa(f, dur):
    """Trompa de caça ao longe: poucos harmônicos e entrada lenta."""
    x = t(dur); return sum(np.sin(2 * np.pi * f * k * x + .1 * np.sin(2 * np.pi * 4.5 * x)) / k ** 2.4 for k in range(1, 5)) * np.clip(x / .16, 0, 1) ** 1.5 * np.clip((dur - x) / .35, 0, 1)
def juntar(*p):
    o = np.zeros(max(int(i * T) + len(y) for i, y, _ in p) + int(.02 * T))
    for i, y, g in p: k = int(i * T); o[k:k + len(y)] += y / np.abs(y).max() * g
    return o

v = (.94, 1, 1.07)  # altura de cada variante
OFICIOS = {  # nome: (legenda, variante -> som)
    'lenhador': ('Machado na madeira', lambda k, i: juntar((0, madeira(170 * k, .2, .5), 1), (.06 + .02 * i, folha(.12), .18))),
    'fazendeiro': ('Enxada na terra', lambda k, i: juntar((0, abafado(110 * k), 1), (.03, folha(.2 + .03 * i, 14), .5))),
    'coletor': ('Folhas remexidas', lambda k, i: juntar((0, folha(.16), .8), (.13 + .02 * i, folha(.13, 6), .6), (.24, madeira(620 * k, .05, .1), .22))),
    'minerador': ('Picareta na pedra', lambda k, i: juntar((0, pedra(880 * k), 1), (.004, metal(2100 * k, .16, 30), .25), (.09 + .02 * i, pedra(520 * k), .22))),
    'ferreiro': ('Martelo na bigorna', lambda k, i: juntar((0, bigorna(740 * k), 1), (.17 + .02 * i, bigorna(740 * k), .35))),
    'cacador': ('Corda de arco', lambda k, i: juntar((0, corda(150 * k), 1), (.05, folha(.14 + .02 * i, 5), .3))),
    'pescador': ('Linha na água', lambda k, i: juntar((0, folha(.14, 4), .3), (.12, gota(420 * k), 1), (.2 + .03 * i, gota(610 * k), .5))),
    'construtor': ('Martelo na tábua', lambda k, i: juntar((0, madeira(330 * k, .12, .4), 1), (.15 + .02 * i, madeira(345 * k, .12, .4), .8))),
    'mercador': ('Moedas', lambda k, i: juntar(*((j * (.055 + .008 * i), metal(f * k, .16, 26), g) for j, (f, g) in enumerate(((2350, .8), (2790, 1), (2480, .6)))))),
    'guarda': ('Passo de armadura', lambda k, i: juntar((0, abafado(95 * k), 1), (.03, metal(1350 * k, .12, 34), .3), (.1 + .02 * i, metal(1620 * k, .1, 40), .16))),
}
GERAIS = {
    'registro': ('Construção registrada', -11, juntar((0, folha(.26, 18), .5), (.24, madeira(150, .2), 1), (.30, madeira(230, .12), .35))),
    'melhoria': ('Construção melhorada', -10, juntar((0, madeira(300), .7), (.17, madeira(330), .8), (.34, madeira(360), .9), (.52, metal(784, .9, 5), .4), (.64, metal(1046.5, 1.1, 5), .4))),
    'clique': ('Botão do menu', -18, madeira(520, .07, .1)),
    'alerta': ('Trompa de alerta ao longe', -17, juntar((0, trompa(146.8, .75), .8), (.6, trompa(196, 1.1), .8))),
}

def gravar(nome, y, db):
    y = y / np.abs(y).max() * 10 ** (db / 20); y[-400:] *= np.linspace(1, 0, 400); w = A / f'{nome}.wav'
    with wave.open(str(w), 'wb') as f: f.setnchannels(1); f.setsampwidth(2); f.setframerate(T); f.writeframes((y * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', w, '-c:a', 'libvorbis', '-q:a', '3', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', A / f'{nome}.ogg'], check=True); w.unlink()
    return y

ficha, faixa = {}, []
for nome, (legenda, som) in OFICIOS.items():
    nomes = [f'{nome}_{i + 1}' for i in range(3)]
    for i, n in enumerate(nomes): faixa += [gravar(n, som(v[i], i), -14), np.zeros(int(.25 * T))]
    ficha[f'trabalho.{nome}'] = {'legenda': legenda, 'arquivos': nomes}; faixa.append(np.zeros(int(.35 * T)))
for nome, (legenda, db, y) in GERAIS.items():
    faixa += [gravar(nome, y, db), np.zeros(int(.7 * T))]; ficha[nome] = {'legenda': legenda, 'arquivos': [nome]}
(A / 'manifest.json').write_text(json.dumps({'versao': 'A07', 'origem': 'autoral, sintetizado por gerar.py', 'sons': ficha}, ensure_ascii=False, indent=1) + '\n', 'utf-8')
if '--amostra' in sys.argv:
    y = np.concatenate(faixa); subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(T), '-ac', '1', '-i', '-', '-q:a', '3', sys.argv[sys.argv.index('--amostra') + 1]], input=(y * 32767).astype('<i2').tobytes(), check=True)
ogg = sorted(A.glob('*.ogg')); print(len(ogg), 'arquivos,', sum(p.stat().st_size for p in ogg), 'bytes')
