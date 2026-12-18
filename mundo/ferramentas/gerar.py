# -*- coding: utf-8 -*-
"""
Gera os arquivos do REINOS Mundo a partir de catalogo.py:
  - src/main/resources/mundo-pack.zip  (resource pack: modelos de cubos, texturas, ícones)
  - src/main/resources/datapack/reinos_mundo/  (biomas)
  - src/main/resources/catalogo.json  (dados lidos pelo plugin)

Uso: python3 gerar.py --vanilla <pasta com data/minecraft/worldgen/biome> [--saida ../src/main/resources]
A pasta vanilla sai do jar do servidor: unzip versions/26.3/paper-26.3.jar 'data/minecraft/worldgen/biome/*'
"""
import argparse, copy, io, json, random, sys, zipfile
from pathlib import Path
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from catalogo import NS, MAT, BRILHAM, CRIATURAS, BIOMAS, ITENS, MOVEIS, PLANTAS, RECEITAS
from rig import construir
from rigs import RIGS
from blocos import BLOCOS, blockstate_note_block, modelo_bloco

FORMATO_PACK = 97
FORMATO_DADOS = 121


def hex_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def ruido(cor, var, rnd):
    r, g, b = hex_rgb(cor)
    d = rnd.randint(-var, var) if var else 0
    return (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), 255)


# ---------------------------------------------------------------- texturas de modelo (atlas de materiais)
def atlas(materiais, semente):
    """Uma célula 8x8 por material; devolve (imagem, {material: (u0,v0,u1,v1)} em unidades 0..16)."""
    lado = 4 if len(materiais) <= 16 else 8
    px = lado * 8
    img = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    rnd = random.Random(semente)
    uvs = {}
    passo = 16.0 / lado
    for i, m in enumerate(materiais):
        cor, var = MAT[m]
        cx, cy = (i % lado) * 8, (i // lado) * 8
        for x in range(8):
            for y in range(8):
                c = ruido(cor, var, rnd)
                # leve escurecimento nas bordas da célula: dá relevo aos cubos
                if x in (0, 7) or y in (0, 7):
                    c = (int(c[0] * .82), int(c[1] * .82), int(c[2] * .82), 255)
                img.putpixel((cx + x, cy + y), c)
        u0, v0 = (i % lado) * passo, (i // lado) * passo
        # recua meio pixel para não pegar a célula vizinha
        m_ = passo / 16
        uvs[m] = [round(u0 + m_, 4), round(v0 + m_, 4), round(u0 + passo - m_, 4), round(v0 + passo - m_, 4)]
    return img, uvs


DISPLAY_3D = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.35, 0.35, 0.35]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.35, 0.35, 0.35]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
}


def modelo_cubos(caixas, textura_id, materiais_uv, gui=True):
    elems = []
    for c in caixas:
        de, ate = list(c["de"]), list(c["ate"])
        for k in range(3):
            if not (-16 <= de[k] <= 32 and -16 <= ate[k] <= 32):
                raise ValueError(f"{textura_id}: caixa fora do limite -16..32: {c}")
            if de[k] > ate[k]:
                de[k], ate[k] = ate[k], de[k]
        uv = materiais_uv[c["mat"]]
        faces = {f: {"uv": uv, "texture": "#0"} for f in ("north", "south", "east", "west", "up", "down")}
        e = {"from": de, "to": ate, "faces": faces}
        if c["rot"]:
            eixo, ang, origem = c["rot"]
            if ang not in (-45, -22.5, 0, 22.5, 45):
                raise ValueError(f"{textura_id}: ângulo {ang} fora dos permitidos")
            e["rotation"] = {"angle": ang, "axis": eixo, "origin": origem}
        if c["mat"] in BRILHAM:
            e["light_emission"] = 15
        elems.append(e)
    m = {"textures": {"0": f"{NS}:{textura_id}", "particle": f"{NS}:{textura_id}"}, "elements": elems}
    if gui:
        m["display"] = DISPLAY_3D
    return m


# ---------------------------------------------------------------- ícones 16x16
def icone(forma, c1, c2, semente):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    a, b = hex_rgb(c1), hex_rgb(c2)
    esc = tuple(int(v * .55) for v in a)
    rnd = random.Random(semente)

    def p(x, y, cor):
        if 0 <= x < 16 and 0 <= y < 16:
            j = rnd.randint(-10, 10)
            img.putpixel((x, y), (max(0, min(255, cor[0] + j)), max(0, min(255, cor[1] + j)), max(0, min(255, cor[2] + j)), 255))

    def ret(x0, y0, x1, y1, cor):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                p(x, y, cor)

    def diag(x0, y0, n, cor, larg=1):
        for i in range(n):
            for w in range(larg):
                p(x0 + i + w, y0 - i, cor)

    def disco(cx, cy, r, cor):
        for x in range(16):
            for y in range(16):
                if (x - cx) ** 2 + (y - cy) ** 2 <= r * r:
                    p(x, y, cor)

    if forma in ("varinha", "cajado"):
        diag(2, 14, 10 if forma == "varinha" else 12, a, 2)
        g = 11 if forma == "varinha" else 13
        disco(g, 15 - g + 1 if forma == "varinha" else 3, 2, b)
    elif forma == "livro":
        ret(3, 2, 12, 13, a); ret(4, 3, 11, 12, esc); ret(6, 5, 9, 9, b); ret(3, 2, 3, 13, b)
    elif forma == "adaga":
        diag(3, 12, 3, b, 2); diag(5, 10, 7, a, 2); p(4, 10, esc); p(6, 12, esc)
    elif forma == "alabarda":
        diag(1, 15, 13, b, 1); ret(10, 1, 14, 3, a); ret(12, 3, 14, 6, a); p(13, 0, a)
    elif forma == "martelo":
        diag(2, 14, 9, b, 1); ret(8, 1, 14, 6, a); ret(9, 2, 13, 5, esc)
    elif forma == "foice":
        diag(3, 15, 10, b, 1); ret(5, 2, 13, 3, a); ret(4, 3, 6, 6, a); p(4, 7, a)
    elif forma == "chifre":
        diag(3, 13, 9, a, 2); diag(7, 9, 3, a, 1); ret(10, 2, 11, 5, b)
    elif forma == "carne":
        disco(8, 8, 5, a); disco(7, 7, 2, b); ret(11, 10, 14, 11, (240, 235, 220))
    elif forma in ("cristal", "estrela"):
        ret(7, 2, 9, 13, a); ret(5, 5, 11, 10, a); ret(7, 4, 8, 9, b)
        if forma == "estrela":
            ret(2, 7, 13, 8, b)
    elif forma == "pena":
        diag(3, 14, 10, b, 1); diag(5, 13, 8, a, 2); diag(4, 11, 6, a, 1)
    elif forma == "tora":
        ret(3, 4, 12, 13, a); ret(5, 6, 10, 11, esc); ret(3, 2, 12, 4, b)
    elif forma == "coroa":
        ret(2, 8, 13, 12, a); p(2, 6, a); p(2, 7, a); p(7, 5, a); p(7, 6, a); p(8, 5, a); p(13, 6, a); p(13, 7, a); ret(7, 9, 8, 10, b)
    elif forma == "orbe":
        disco(8, 8, 5, a); disco(6, 6, 2, b)
    elif forma == "pote":
        ret(5, 5, 10, 13, b); ret(6, 3, 9, 4, (139, 90, 43)); ret(6, 7, 9, 11, a)
    elif forma == "sementes":
        for (x, y) in ((4, 5), (8, 4), (11, 7), (5, 10), (9, 11), (12, 12)):
            ret(x, y, x + 1, y + 1, a)
        ret(7, 7, 8, 8, b)
    elif forma == "fruta":
        disco(8, 9, 5, a); ret(7, 2, 8, 4, b); ret(9, 3, 11, 4, b); p(6, 7, (255, 255, 255))
    elif forma == "milho":
        ret(6, 2, 10, 13, a); ret(3, 8, 5, 14, b); ret(11, 8, 13, 14, b)
    elif forma == "uva":
        for (x, y) in ((6, 5), (9, 5), (5, 8), (8, 8), (11, 8), (6, 11), (9, 11), (8, 14)):
            disco(x, y, 1.6, a)
        ret(7, 1, 8, 3, b)
    elif forma == "tigela":
        ret(2, 8, 13, 9, b); ret(3, 10, 12, 12, a); ret(5, 13, 10, 13, a)
    elif forma == "torta":
        ret(2, 7, 13, 12, a); ret(3, 6, 12, 7, b); ret(5, 8, 6, 9, b); ret(9, 9, 10, 10, b)
    elif forma == "garrafa":
        ret(5, 6, 10, 14, a); ret(7, 2, 8, 5, b); ret(6, 7, 7, 9, b)
    elif forma == "pao":
        ret(2, 6, 13, 12, b); ret(3, 5, 12, 6, a); ret(4, 8, 5, 9, a); ret(9, 8, 10, 9, a)
    elif forma == "cadeira":
        ret(4, 2, 6, 13, b); ret(4, 8, 12, 9, a); ret(11, 9, 12, 13, b)
    elif forma == "banco":
        ret(1, 7, 14, 8, a); ret(2, 9, 3, 13, b); ret(12, 9, 13, 13, b)
    elif forma == "mesa":
        ret(1, 5, 14, 7, a); ret(2, 8, 3, 14, b); ret(12, 8, 13, 14, b)
    elif forma == "barril":
        ret(4, 2, 11, 14, a); ret(3, 4, 12, 5, b); ret(3, 11, 12, 12, b)
    elif forma == "lustre":
        ret(7, 0, 8, 6, a); ret(2, 7, 13, 8, a); ret(2, 4, 3, 6, b); ret(12, 4, 13, 6, b); ret(7, 4, 8, 5, b)
    elif forma == "runa":
        ret(1, 9, 14, 13, a); ret(4, 10, 11, 11, b); ret(7, 9, 8, 12, b)
    elif forma == "capuz":
        disco(8, 8, 6, a); ret(4, 9, 11, 15, a); ret(5, 7, 10, 12, (20, 16, 26)); p(6, 9, b); p(9, 9, b)
    elif forma == "sombrinha":
        for x in range(1, 15):
            h = 6 - int(((x - 7.5) ** 2) / 10)
            for y in range(max(1, h), 7): p(x, y, a)
            if x % 4 == 1: p(x, 7, b)
        ret(7, 7, 8, 14, b); p(6, 14, b); p(5, 13, b)
    elif forma == "faixas":
        for k in range(4): ret(2 + k, 3 + 3 * k, 13 - k, 4 + 3 * k, a if k % 2 == 0 else b)
    elif forma == "po":
        for y in range(9, 15):
            w = (y - 8)
            ret(8 - w, y, 7 + w, y, a)
        for k in range(6): p(3 + (k * 5) % 10, 2 + (k * 3) % 7, b)
    elif forma == "cantil":
        disco(8, 10, 5, a); ret(7, 2, 8, 5, b); ret(6, 1, 9, 2, (120, 80, 50)); ret(4, 9, 11, 10, b)
    elif forma == "peitoral":
        ret(3, 2, 12, 13, a); ret(6, 2, 9, 4, (0, 0, 0)); ret(1, 2, 3, 7, a); ret(12, 2, 14, 7, a)
        for y in range(5, 13, 2):
            for x in range(4 + (y % 4) // 2, 12, 2): p(x, y, b)
    else:
        disco(8, 8, 5, a)
    # contorno escuro
    base = img.copy()
    for x in range(16):
        for y in range(16):
            if base.getpixel((x, y))[3] == 0 and any(
                    0 <= x + dx < 16 and 0 <= y + dy < 16 and base.getpixel((x + dx, y + dy))[3] > 0
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((x, y), (*esc, 255))
    return img


# ---------------------------------------------------------------- biomas
def gerar_bioma(chave, b, vanilla, formato=FORMATO_DADOS):
    fonte = json.loads((vanilla / f"{b['fonte']}.json").read_text())
    d = copy.deepcopy(fonte)
    cores = b["cores"]
    at = d.setdefault("attributes", {})
    at["minecraft:visual/sky_color"] = cores["ceu"]
    at["minecraft:visual/fog_color"] = cores["neblina"]
    at["minecraft:visual/water_fog_color"] = cores["neblina_agua"]
    if b.get("visibilidade_agua"):
        at["minecraft:visual/water_fog_end_distance"] = b["visibilidade_agua"]
    if b["particulas"]:
        lista = [{"particle": {"type": t}, "probability": pr} for t, pr in b["particulas"]]
        # 26.3 (formato 121) usa {argument, modifier}; o 26.1 dos testes usa a lista pura
        at["minecraft:visual/ambient_particles"] = {"argument": lista, "modifier": "append"} if formato >= 121 else lista
    if b["musica"]:
        at["minecraft:audio/background_music"] = {"default": {"max_delay": 24000, "min_delay": 12000, "sound": b["musica"]}}
    ef = d.setdefault("effects", {})
    ef["grass_color"] = cores["grama"]
    ef["foliage_color"] = cores["folhas"]
    ef["dry_foliage_color"] = cores["folhas"]
    ef["water_color"] = cores["agua"]
    ef.pop("grass_color_modifier", None)
    return d


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--vanilla", required=True, help="pasta que contém data/minecraft/worldgen/biome")
    ap.add_argument("--saida", default=str(Path(__file__).parent.parent / "src/main/resources"))
    ap.add_argument("--formato-dados", type=int, default=FORMATO_DADOS, help="só para testes em outra versão do servidor")
    a = ap.parse_args()
    vanilla = Path(a.vanilla) / "data/minecraft/worldgen/biome"
    saida = Path(a.saida)
    arquivos = {}  # caminho no zip -> bytes

    def png(caminho, img):
        b = io.BytesIO(); img.save(b, "PNG"); arquivos[caminho] = b.getvalue()

    def js(caminho, obj):
        arquivos[caminho] = json.dumps(obj, ensure_ascii=False, indent=1).encode("utf-8")

    def criar_modelo(grupo, ident, caixas, semente):
        mats = sorted({c["mat"] for c in caixas})
        img, uvs = atlas(mats, semente)
        png(f"assets/{NS}/textures/{grupo}/{ident}.png", img)
        js(f"assets/{NS}/models/{grupo}/{ident}.json", modelo_cubos(caixas, f"{grupo}/{ident}", uvs))
        js(f"assets/{NS}/items/{grupo}_{ident}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:{grupo}/{ident}"}})
        # ItemDisplay usa a chave com barra (planta/tomate_0). Conservar a chave
        # antiga com underscore para itens e displays já existentes.
        js(f"assets/{NS}/items/{grupo}/{ident}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:{grupo}/{ident}"}})

    semente = 1
    ossos_meta = {}
    for ident, c in CRIATURAS.items():
        if c.get("rig"):
            img, mods, meta = construir(c["rig"], RIGS[c["rig"]], semente=semente + 6); semente += 1
            png(f"assets/{NS}/textures/rig/{c['rig']}.png", img)
            for osso, m in mods.items():
                js(f"assets/{NS}/models/rig/{c['rig']}/{osso}.json", m)
                js(f"assets/{NS}/items/rig_{c['rig']}_{osso}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:rig/{c['rig']}/{osso}"}})
            ossos_meta[ident] = meta
            continue
        criar_modelo("criatura", ident, c["modelo"], semente); semente += 1
        if c.get("modelo_acordado"):
            criar_modelo("criatura", ident + "_acordado", c["modelo_acordado"], semente); semente += 1
    for ident, cx in MOVEIS.items():
        criar_modelo("movel", ident, cx, semente); semente += 1
    for ident, pl in PLANTAS.items():
        for k, cx in enumerate(pl["estagios"]):
            criar_modelo("planta", f"{ident}_{k}", cx, semente); semente += 1

    # O atlas vanilla só inclui block/ e item/. Os modelos 3D usam pastas
    # próprias; sem registrá-las os PNG existem, mas o cliente pinta roxo/preto.
    js("assets/minecraft/atlases/blocks.json", {"sources": [
        {"type": "minecraft:directory", "source": pasta, "prefix": pasta + "/"}
        for pasta in ("criatura", "movel", "planta", "rig")
    ]})

    # blocos novos (estados de note_block com instrument=custom_head)
    for ident, (nome, nota, pintor, luz, receita, qtd) in BLOCOS.items():
        png(f"assets/{NS}/textures/block/{ident}.png", pintor(random.Random(semente))); semente += 1
        js(f"assets/{NS}/models/block/{ident}.json", modelo_bloco(NS, ident, luz))
        js(f"assets/{NS}/items/{ident}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:block/{ident}"}})
        ITENS[ident] = dict(nome=nome, tipo="bloco", base="PAPER", nota=nota, luz=luz)
        RECEITAS[ident] = (receita[0], receita[1], qtd)
    js("assets/minecraft/blockstates/note_block.json", blockstate_note_block(NS))

    # itens: móveis usam o modelo 3D; o resto, ícone 2D
    for ident, it in ITENS.items():
        if it["tipo"] == "bloco":
            continue
        if it["tipo"] == "movel" and it.get("modelo"):
            js(f"assets/{NS}/items/{ident}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:movel/{it['modelo']}"}})
            continue
        forma, c1, c2 = it["icone"]
        png(f"assets/{NS}/textures/item/{ident}.png", icone(forma, c1, c2, semente)); semente += 1
        pai = "minecraft:item/handheld" if it["tipo"] in ("magia", "arma") else "minecraft:item/generated"
        js(f"assets/{NS}/models/item/{ident}.json", {"parent": pai, "textures": {"layer0": f"{NS}:item/{ident}"}})
        js(f"assets/{NS}/items/{ident}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/{ident}"}})

    # nomes em pt_br e en_us (aparecem se o item usar item_name traduzível)
    lang = {f"item.{NS}.{i}": it["nome"] for i, it in ITENS.items()}
    lang.update({f"entity.{NS}.{i}": c["nome"] for i, c in CRIATURAS.items()})
    lang.update({f"biome.{NS}.{i}": b["nome"] for i, b in BIOMAS.items()})
    for l in ("pt_br", "en_us", "pt_pt", "es_es"):
        js(f"assets/{NS}/lang/{l}.json", lang)

    # créditos dos modelos importados (CC-BY pede o nome do autor)
    esc = Path(__file__).parent / "importados" / "escolhidos.json"
    creditos = [c for c in (json.loads(esc.read_text(encoding="utf-8")) if esc.exists() else []) if c.get("importado")]
    linhas = ["REINOS Mundo — modelos de terceiros", ""] + [f"{c['nome']} — {c['autor']} — {c['licenca']} — {c['url']}" for c in creditos]
    linhas += ["", "Demais modelos, texturas e blocos: feitos para o REINOS Mundo."]
    arquivos["creditos.txt"] = "\n".join(linhas).encode("utf-8")
    js("pack.mcmeta", {"pack": {"description": "§2REINOS Mundo§r · criaturas, magia, móveis e plantas",
                                "min_format": FORMATO_PACK, "max_format": FORMATO_PACK}})
    pack = saida / "mundo-pack.zip"
    with zipfile.ZipFile(pack, "w", zipfile.ZIP_DEFLATED) as z:
        for caminho in sorted(arquivos):
            info = zipfile.ZipInfo(caminho, date_time=(2026, 1, 1, 0, 0, 0))   # zip reproduzível: mesmo sha1 se nada mudar
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, arquivos[caminho])

    # datapack de biomas (vai dentro do jar; o plugin registra no bootstrap)
    dp = saida / "datapack" / "reinos_mundo"
    if dp.exists():
        import shutil; shutil.rmtree(dp)
    (dp / f"data/{NS}/worldgen/biome").mkdir(parents=True)
    (dp / "pack.mcmeta").write_text(json.dumps({"pack": {"description": "REINOS Mundo: biomas das raças",
                                                          "min_format": a.formato_dados, "max_format": a.formato_dados}}, ensure_ascii=False, indent=1), encoding="utf-8")
    for ident, b in BIOMAS.items():
        (dp / f"data/{NS}/worldgen/biome/{ident}.json").write_text(json.dumps(gerar_bioma(ident, b, vanilla, a.formato_dados), indent=1), encoding="utf-8")

    # catálogo para o plugin (sem a geometria)
    cat = {
        "criaturas": {i: {k: v for k, v in c.items() if k not in ("modelo", "modelo_acordado")} | {"acordado": "modelo_acordado" in c}
                      | ({"ossos": ossos_meta[i]} if i in ossos_meta else {}) for i, c in CRIATURAS.items()},
        "biomas": {i: {k: v for k, v in b.items()} for i, b in BIOMAS.items()},
        "itens": ITENS, "plantas": {i: {k: v for k, v in p.items() if k != "estagios"} | {"estagios": len(p["estagios"])} for i, p in PLANTAS.items()},
        "creditos": creditos,
        "receitas": {i: {"forma": r[0], "legenda": r[1], "quantidade": r[2] if len(r) > 2 else 1} for i, r in RECEITAS.items()},
    }
    (saida / "catalogo.json").write_text(json.dumps(cat, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"pack: {pack} ({pack.stat().st_size // 1024} KB, {len(arquivos)} arquivos); biomas: {len(BIOMAS)}; "
          f"criaturas: {len(CRIATURAS)}; itens: {len(ITENS)}; móveis: {len(MOVEIS)}; plantas: {len(PLANTAS)}")


if __name__ == "__main__":
    main()
