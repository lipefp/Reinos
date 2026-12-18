#!/usr/bin/env python3
"""Renderiza modelos de item do pack (elementos em cubos) em vários ângulos, para conferir volume.

Uso:
  python3 scripts/render_modelos.py armas/draconiano_1 armas/humano_1 ... --saida /tmp/folha.png
  python3 scripts/render_modelos.py --todas-espadas --saida /tmp/espadas.png

Projeção ortográfica com z-buffer, textura amostrada por pixel e sombreado das faces como no jogo
(cima 1.0, baixo 0.5, norte/sul 0.8, leste/oeste 0.6). Não substitui o teste no cliente, mas mostra
se uma arma é chata, se tem buracos e como fica de lado e de cima.
"""
import argparse, io, json, math, sys, zipfile
import numpy as np
from PIL import Image, ImageDraw, ImageFont

try:
    FONTE = ImageFont.truetype('DejaVuSans.ttf', 12)
except OSError:
    FONTE = None

PACK = "src/main/resources/REINOS-pack.zip"
SOMBRA = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}


def cantos(f, t, face):
    x1, y1, z1 = f; x2, y2, z2 = t
    return {
        "north": [(x2, y2, z1), (x1, y2, z1), (x1, y1, z1), (x2, y1, z1)],
        "south": [(x1, y2, z2), (x2, y2, z2), (x2, y1, z2), (x1, y1, z2)],
        "east":  [(x2, y2, z2), (x2, y2, z1), (x2, y1, z1), (x2, y1, z2)],
        "west":  [(x1, y2, z1), (x1, y2, z2), (x1, y1, z2), (x1, y1, z1)],
        "up":    [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)],
        "down":  [(x1, y1, z2), (x2, y1, z2), (x2, y1, z1), (x1, y1, z1)],
    }[face]


def rot(eixo, graus):
    a = math.radians(graus); c, s = math.cos(a), math.sin(a)
    if eixo == "x": return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if eixo == "y": return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


class Pack:
    def __init__(self, caminho=PACK):
        self.z = zipfile.ZipFile(caminho)
        self.cache = {}

    def json(self, rl, pasta):
        ns, p = rl.split(":", 1) if ":" in rl else ("minecraft", rl)
        return json.loads(self.z.read(f"assets/{ns}/{pasta}/{p}.json"))

    def textura(self, rl):
        if rl not in self.cache:
            ns, p = rl.split(":", 1) if ":" in rl else ("minecraft", rl)
            self.cache[rl] = np.asarray(Image.open(io.BytesIO(self.z.read(f"assets/{ns}/textures/{p}.png"))).convert("RGBA"))
        return self.cache[rl]

    def modelo(self, rl):
        m = self.json(rl, "models")
        texs, display = dict(m.get("textures", {})), dict(m.get("display", {}))
        elems = m.get("elements")
        while "parent" in m and (elems is None or not display):
            pai = m["parent"]
            if pai.startswith("builtin") or pai.endswith("generated") or pai.endswith("handheld"):
                break
            m = self.json(pai, "models")
            for k, v in m.get("textures", {}).items(): texs.setdefault(k, v)
            for k, v in m.get("display", {}).items(): display.setdefault(k, v)
            elems = elems if elems is not None else m.get("elements")
        return elems or [], texs, display


def faces_do_modelo(pack, rl):
    elems, texs, display = pack.modelo(rl)
    def resolve(t):
        while t.startswith("#"): t = texs.get(t[1:], "")
        return t
    faces = []
    for e in elems:
        R = None
        if "rotation" in e:
            r = e["rotation"]; R = rot(r["axis"], r["angle"]); o = np.array(r["origin"], float)
        for nome, fd in e.get("faces", {}).items():
            pts = np.array(cantos(e["from"], e["to"], nome), float)
            if R is not None: pts = (pts - o) @ R.T + o
            tex = pack.textura(resolve(fd["texture"]))
            uv = fd.get("uv") or [0, 0, 16, 16]
            sh = 1.0 if e.get("shade", True) is False else SOMBRA[nome]
            luz = e.get("light_emission", 0)
            faces.append((pts, tex, uv, sh, luz))
    return faces, display


def matriz_display(d):
    M = np.eye(3)
    if d:
        rx, ry, rz = d.get("rotation", [0, 0, 0])
        M = rot("x", rx) @ rot("y", ry) @ rot("z", rz)
        M = M @ np.diag(d.get("scale", [1, 1, 1]))
    return M, np.array((d or {}).get("translation", [0, 0, 0]), float)


def render(faces, M, desloc, cam, tam=220, zoom=None, fundo=(32, 34, 40)):
    """cam: matriz de visão (linhas = eixos da tela x, y, profundidade)."""
    ss = 2; W = tam * ss
    todos = []
    for pts, *_ in faces:
        todos.append(((pts - 8) @ M.T + desloc) @ cam.T)
    tudo = np.concatenate(todos) if todos else np.zeros((1, 3))
    if zoom is None:
        ext = max(np.abs(tudo[:, :2]).max(), 1e-3)
        zoom = 0.45 * W / ext
    img = np.zeros((W, W, 3), float); img[:] = fundo
    zb = np.full((W, W), -1e9)
    for (pts, tex, uv, sh, luz), P in zip(faces, todos):
        sx = W / 2 + P[:, 0] * zoom; sy = W / 2 - P[:, 1] * zoom; sz = P[:, 2]
        a, b, d = np.array([sx[0], sy[0]]), np.array([sx[1], sy[1]]), np.array([sx[3], sy[3]])
        e1, e2 = b - a, d - a
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-6: continue
        x0, x1 = int(max(0, math.floor(sx.min()))), int(min(W - 1, math.ceil(sx.max())))
        y0, y1 = int(max(0, math.floor(sy.min()))), int(min(W - 1, math.ceil(sy.max())))
        if x1 < x0 or y1 < y0: continue
        X, Y = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
        px, py = X - a[0], Y - a[1]
        s = (px * e2[1] - py * e2[0]) / det
        t = (e1[0] * py - e1[1] * px) / det
        dentro = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1)
        if not dentro.any(): continue
        z = sz[0] + s * (sz[1] - sz[0]) + t * (sz[3] - sz[0])
        th, tw = tex.shape[:2]
        u = (uv[0] + s * (uv[2] - uv[0])) / 16 * tw
        v = (uv[1] + t * (uv[3] - uv[1])) / 16 * th
        ui = np.clip(u.astype(int), 0, tw - 1); vi = np.clip(v.astype(int), 0, th - 1)
        cor = tex[vi, ui]
        ok = dentro & (cor[..., 3] > 8)
        sub = zb[y0:y1 + 1, x0:x1 + 1]
        ok &= z > sub
        if not ok.any(): continue
        fator = 1.0 if luz else sh
        sub[ok] = z[ok]
        img[y0:y1 + 1, x0:x1 + 1][ok] = cor[..., :3][ok] * fator
    im = Image.fromarray(img.clip(0, 255).astype(np.uint8)).resize((tam, tam), Image.LANCZOS)
    return im, zoom


def camera(yaw, pitch):
    """Câmera orbital: yaw em torno de Y, pitch para cima. yaw 0 olha para -z (vê a face sul)."""
    R = rot("x", pitch) @ rot("y", -yaw)
    return R


VISTAS = [
    ("frente", 0, 0), ("3/4", 35, 20), ("lado", 90, 0), ("trás 3/4", 145, 20),
    ("costas", 180, 0), ("cima", 0, 89), ("de baixo", 30, -50),
]
CONTEXTOS = [("inventário", "gui"), ("1ª pessoa", "firstperson_righthand"), ("3ª pessoa", "thirdperson_righthand"), ("chão", "ground")]


def folha(pack, chaves, tam=170):
    cols = len(VISTAS) + len(CONTEXTOS)
    rotulo = 22; marg = 120
    W = marg + cols * tam; H = rotulo + len(chaves) * tam
    out = Image.new("RGB", (W, H), (20, 21, 26)); dr = ImageDraw.Draw(out)
    for i, (n, *_) in enumerate(VISTAS + CONTEXTOS):
        dr.text((marg + i * tam + 6, 5), n[0] if isinstance(n, tuple) else n, fill=(200, 200, 210), font=FONTE)
    for j, k in enumerate(chaves):
        y = rotulo + j * tam
        dr.text((6, y + tam // 2 - 6), k.split("/")[-1], fill=(230, 230, 230), font=FONTE)
        faces, display = faces_do_modelo(pack, "reinos:item/" + k)
        I = np.eye(3)
        zoom = None
        for i, (n, yaw, pitch) in enumerate(VISTAS):
            im, z = render(faces, I, np.zeros(3), camera(yaw, pitch), tam, zoom)
            zoom = zoom or z
            out.paste(im, (marg + i * tam, y))
        for i, (n, ctx) in enumerate(CONTEXTOS):
            M, t = matriz_display(display.get(ctx))
            cam = camera(0, 0)
            if ctx.startswith("firstperson"): cam = camera(-35, 10)
            if ctx.startswith("thirdperson"): cam = camera(60, 5)
            im, _ = render(faces, M, t, cam, tam, None if ctx.startswith('firstperson') else zoom)
            out.paste(im, (marg + (len(VISTAS) + i) * tam, y))
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("modelos", nargs="*")
    ap.add_argument("--pack", default=PACK)
    ap.add_argument("--todas", action="store_true", help="todas as armas raciais")
    ap.add_argument("--saida", default="/tmp/render_armas.png")
    ap.add_argument("--tam", type=int, default=150)
    a = ap.parse_args()
    pack = Pack(a.pack)
    chaves = list(a.modelos)
    if a.todas:
        nomes = sorted(n for n in pack.z.namelist() if n.startswith("assets/reinos/models/item/armas/") and n.endswith(".json")
                       and "_gui" not in n and "_puxando" not in n and "_carregando" not in n)
        chaves += [n.split("models/item/")[1][:-5] for n in nomes]
    folha(pack, chaves, a.tam).save(a.saida)
    print(a.saida, len(chaves), "modelos")


if __name__ == "__main__":
    main()
