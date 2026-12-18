#!/usr/bin/env python3
"""Wiki reproduzível a partir dos catálogos que registram as receitas. --check detecta divergência."""
import argparse,collections,hashlib,json,zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
NOMES={'AIR':'Vazio','STICK':'Graveto','BLAZE_POWDER':'Pó de blaze','BLAZE_ROD':'Vara de blaze','IRON_INGOT':'Barra de ferro','IRON_BLOCK':'Bloco de ferro','GOLD_INGOT':'Barra de ouro','DIAMOND':'Diamante','NETHERITE_INGOT':'Barra de netherita','AMETHYST_SHARD':'Fragmento de ametista','GLASS_PANE':'Vidraça','GLASS':'Vidro','ENDER_PEARL':'Pérola do ender','TRIPWIRE_HOOK':'Gancho de armadilha','STRING':'Linha','REDSTONE':'Pó de redstone','POINTED_DRIPSTONE':'Espeleotema pontiagudo','COPPER_INGOT':'Barra de cobre','LEATHER':'Couro','FEATHER':'Pena','PAPER':'Papel','BOOK':'Livro','BONE':'Osso','BONE_MEAL':'Farinha de osso','ROTTEN_FLESH':'Carne podre','BUCKET':'Balde','GLASS_BOTTLE':'Frasco de vidro','WATER_BUCKET':'Balde de água','MILK_BUCKET':'Balde de leite','WHEAT':'Trigo','SUGAR':'Açúcar','EGG':'Ovo','COAL':'Carvão','CHARCOAL':'Carvão vegetal','GUNPOWDER':'Pólvora','OAK_PLANKS':'Tábuas de carvalho','OAK_LOG':'Tronco de carvalho','SPRUCE_PLANKS':'Tábuas de pinheiro','SPRUCE_LOG':'Tronco de pinheiro','BIRCH_PLANKS':'Tábuas de bétula','DARK_OAK_PLANKS':'Tábuas de carvalho escuro','DARK_OAK_LOG':'Tronco de carvalho escuro','COBBLESTONE':'Pedregulho','STONE':'Pedra','SMOOTH_STONE':'Pedra lisa','DEEPSLATE':'Ardósia','DEEPSLATE_BRICKS':'Tijolos de ardósia','NETHER_BRICKS':'Tijolos do Nether','SANDSTONE':'Arenito','BASALT':'Basalto','PRISMARINE':'Prismarinho','QUARTZ_BLOCK':'Bloco de quartzo','BAMBOO':'Bambu','DIRT':'Terra','GLOWSTONE_DUST':'Pó de pedra luminosa','GLOWSTONE':'Pedra luminosa','QUARTZ':'Quartzo','PRISMARINE_SHARD':'Fragmento de prismarinho','PRISMARINE_CRYSTALS':'Cristais de prismarinho','BOWL':'Tigela','HONEY_BOTTLE':'Frasco de mel','HONEYCOMB':'Favo de mel','LAPIS_LAZULI':'Lápis-lazúli','EMERALD':'Esmeralda','BREAD':'Pão','APPLE':'Maçã','GOLDEN_APPLE':'Maçã dourada','POTATO':'Batata','CARROT':'Cenoura','BEETROOT':'Beterraba','GOLD_NUGGET':'Pepita de ouro','IRON_NUGGET':'Pepita de ferro','DIAMOND_SWORD':'Espada de diamante','IRON_SWORD':'Espada de ferro','STONE_SWORD':'Espada de pedra','SLIME_BALL':'Bola de slime','MAGMA_CREAM':'Creme de magma','FERMENTED_SPIDER_EYE':'Olho de aranha fermentado','SPIDER_EYE':'Olho de aranha','TURTLE_SCUTE':'Escama de tartaruga','SCUTE':'Escama','NAUTILUS_SHELL':'Concha de náutilo','HEART_OF_THE_SEA':'Coração do mar','NETHER_WART':'Fungo do Nether','OBSIDIAN':'Obsidiana','CRYING_OBSIDIAN':'Obsidiana chorona','SOUL_SAND':'Areia das almas','SOUL_SOIL':'Terra das almas','SAND':'Areia','FLINT':'Sílex','CHORUS_FRUIT':'Fruta do coro','PHANTOM_MEMBRANE':'Membrana de phantom','RABBIT_FOOT':'Pé de coelho','SWEET_BERRIES':'Bagas doces','CHAIN':'Corrente','IRON_CHAIN':'Corrente de ferro','GLOW_BERRIES':'Bagas luminosas','GLOW_INK_SAC':'Bolsa de tinta brilhante','INK_SAC':'Bolsa de tinta','MOSS_BLOCK':'Bloco de musgo','MOSS_CARPET':'Carpete de musgo','FLOWERING_AZALEA':'Azaleia florida','AZALEA':'Azaleia','LANTERN':'Lanterna','SOUL_LANTERN':'Lanterna das almas','TORCH':'Tocha','SOUL_TORCH':'Tocha das almas','BELL':'Sino','CLOCK':'Relógio','BARREL':'Barril','PACKED_ICE':'Gelo compactado','POLISHED_ANDESITE':'Andesito polido','WHITE_WOOL':'Lã branca','RED_WOOL':'Lã vermelha','BLUE_WOOL':'Lã azul','RED_CONCRETE':'Concreto vermelho','WHITE_CARPET':'Carpete branco','RED_CARPET':'Carpete vermelho','STONE_BRICKS':'Tijolos de pedra','IRON_BARS':'Grades de ferro'}
def gerar():
    mundo=json.loads((ROOT/'mundo/src/main/resources/catalogo.json').read_text());sistemas=json.loads((ROOT/'src/main/resources/sistemas.json').read_text())
    todos={**mundo['itens'],**sistemas['itens']};registros=[];arquivos={}
    def nome(chave):return todos.get(chave,{}).get('nome',NOMES.get(chave,chave.replace('_',' ').capitalize()))
    drops=collections.defaultdict(list)
    for k,c in mundo['criaturas'].items():
        for item,minimo,maximo,chance in c.get('drops',[]):drops[item].append(f"{c['nome']}: {minimo}–{maximo}, chance {chance*100:g}%")
    for planta,d in mundo['plantas'].items():drops[d['fruto']].append(f"Cultivo de {nome(d['semente'])}: {d['rende'][0]}–{d['rende'][1]} por colheita")
    for item in ['semente_tomate','semente_milho','semente_uva']:drops[item].append('Quebrando grama/ferns no Survival; chance configurada no servidor')
    drops['pote_vagalume'].append('Capture um Vagalume com frasco vazio (clique direito)')
    with zipfile.ZipFile(ROOT/'mundo/src/main/resources/mundo-pack.zip') as pack_mundo,zipfile.ZipFile(ROOT/'src/main/resources/REINOS-pack.zip') as pack_reinos:
        for fonte,itens,receitas,pack in [('Mundo',mundo['itens'],mundo['receitas'],pack_mundo),('Reinos',sistemas['itens'],{k:v['receita'] for k,v in sistemas['itens'].items() if 'receita' in v},pack_reinos)]:
            for chave,d in itens.items():
                r=receitas.get(chave);ingredientes=[];forma=[]
                if r:
                    forma=[linha.ljust(3) for linha in r['forma']]
                    contagem=collections.Counter(''.join(forma).replace(' ',''))
                    for simbolo,quantidade in contagem.items():
                        token=r['legenda'][simbolo]
                        if token==token.lower() and token not in todos:raise ValueError('Ingrediente ausente: '+token)
                        ingredientes.append({'simbolo':simbolo,'id':token,'nome':nome(token),'quantidade':quantidade,'custom':token in todos})
                namespace='reinos_mundo' if fonte=='Mundo' else 'reinos'
                candidatos=[f'assets/{namespace}/textures/item/{chave}.png',f'assets/{namespace}/textures/bloco/{chave}.png'] if fonte=='Mundo' else [f'assets/reinos/textures/item/sistemas/{chave}.png']
                imagem=None
                for textura in candidatos:
                    if textura in pack.namelist():
                        imagem=f'assets/catalogo/{fonte.lower()}-{chave}.png';arquivos[ROOT/'site'/imagem]=pack.read(textura);break
                ob=d.get('obtencao') or ' · '.join(drops.get(chave,[])) or ('Fabricado na bancada de trabalho' if r else 'Consulte a obtenção no servidor; não há receita registrada')
                dados={k:v for k,v in d.items() if k not in ('icone','receita')}
                registros.append({'id':chave,'nome':d['nome'],'fonte':fonte,'tipo':d.get('tipo','sistemas'),'imagem':imagem,'forma':forma,'ingredientes':ingredientes,'quantidade':r.get('quantidade',1) if r else 1,'obtencao':ob,'dados':dados})
    armas=(ROOT/'src/main/java/br/reinos/servico/ArmasRaciais.java').read_bytes()
    conteudo={'versao':'sangue-defesas','fontesSha256':{'mundo':hashlib.sha256((ROOT/'mundo/src/main/resources/catalogo.json').read_bytes()).hexdigest(),'sistemas':hashlib.sha256((ROOT/'src/main/resources/sistemas.json').read_bytes()).hexdigest(),'armas':hashlib.sha256(armas).hexdigest()},'materiais':NOMES,'receitas':sum(bool(i['forma']) for i in registros),'itens':registros,'criaturas':mundo['criaturas'],'plantas':mundo['plantas'],'biomas':mundo['biomas']}
    texto='// Gerado por scripts/exportar-compendio.py; não editar à mão.\nwindow.REINOS_CONTEUDO = '+json.dumps(conteudo,ensure_ascii=False,indent=2)+';\n'
    arquivos[ROOT/'site/data-conteudo.js']=texto.encode()
    return arquivos,conteudo
if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('--check',action='store_true');args=parser.parse_args()
    arquivos,dados=gerar();divergentes=[]
    for p,b in arquivos.items():
        if args.check:
            if not p.exists() or p.read_bytes()!=b:divergentes.append(str(p.relative_to(ROOT)))
        else:p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(b)
    if divergentes:raise SystemExit('Compêndio desatualizado: '+', '.join(divergentes))
    print(f"{len(dados['itens'])} itens; {dados['receitas']} receitas; {len(dados['criaturas'])} criaturas; {len(dados['plantas'])} cultivos; {len(dados['biomas'])} biomas")
