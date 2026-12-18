#!/usr/bin/env python3
"""Acrescenta apenas os recursos novos; nunca regenera as armas/skins de outras frentes."""
from pathlib import Path
from PIL import Image,ImageDraw
import io,json,zipfile,hashlib,math
ROOT=Path(__file__).resolve().parents[1]
ARQUIVO=ROOT/'src/main/resources/REINOS-pack.zip'
def json_bytes(obj): return (json.dumps(obj,ensure_ascii=False,indent=2)+'\n').encode()
def png(im):
    out=io.BytesIO();im.save(out,format='PNG');return out.getvalue()
def modelo(textura,dimensoes=(16,16,16)):
    w,h,d=dimensoes
    return {'textures':{'pele':textura,'particle':textura},'elements':[{'from':[8-w/2,8-h/2,8-d/2],'to':[8+w/2,8+h/2,8+d/2],'faces':{face:{'texture':'#pele','uv':[0,0,16,16]} for face in ['north','south','east','west','up','down']}}]}
novos={}
def add_model(chave,obj):
    novos['assets/reinos/models/'+chave+'.json']=json_bytes(obj)
    novos['assets/reinos/items/'+chave+'.json']=json_bytes({'model':{'type':'minecraft:model','model':'reinos:'+chave}})
cores={'SKELETON':((32,58,64),(159,231,218)), 'ZOMBIE':((42,58,42),(103,163,111)), 'WOLF':((24,62,69),(133,231,230)), 'BEE':((26,76,44),(183,229,124)), 'SNOW_GOLEM':((38,57,76),(128,207,239)), 'HORSE':((42,43,70),(208,169,92))}
metadados={}
for tipo,(escuro,claro) in cores.items():
    im=Image.new('RGBA',(16,16),escuro+(255,));d=ImageDraw.Draw(im)
    for y in range(16):
        for x in range(16):
            if (x*11+y*7)%13<3:d.point((x,y),fill=tuple(min(255,c+13) for c in escuro)+(255,))
    d.rectangle((1,1,14,14),outline=claro+(255,));d.line((8,3,8,12),fill=claro+(255,),width=2);d.line((4,6,11,6),fill=claro+(255,),width=2)
    tex='reinos:item/invocados/'+tipo.lower();novos['assets/reinos/textures/item/invocados/'+tipo.lower()+'.png']=png(im)
    if tipo in ('SKELETON','ZOMBIE'):
        partes=[('cabeca',(0,1.75,0),(8,8,8)),('corpo',(0,1.125,0),(8,12,4)),('braco_e',(-.375,1.125,0),(3 if tipo=='SKELETON' else 4,12,3 if tipo=='SKELETON' else 4)),('braco_d',(.375,1.125,0),(3 if tipo=='SKELETON' else 4,12,3 if tipo=='SKELETON' else 4)),('perna_e',(-.125,.375,0),(3,12,3)),('perna_d',(.125,.375,0),(3,12,3))]
    elif tipo=='WOLF':
        partes=[('corpo',(0,.55,0),(6,7,12)),('cabeca',(0,.8,.55),(8,8,8)),('focinho',(0,.7,.85),(4,4,4)),('cauda',(0,.8,-.6),(2,2,9))]+[(f'perna_{lado}{i}',(x,.2,z),(2,6,2)) for i,z in enumerate((-.3,.3)) for lado,x in [('e',-.18),('d',.18)]]
    elif tipo=='BEE':partes=[('corpo',(0,.3,0),(8,6,10)),('asa_e',(-.4,.6,0),(8,1,7)),('asa_d',(.4,.6,0),(8,1,7))]
    elif tipo=='SNOW_GOLEM':partes=[('corpo',(0,.35,0),(12,10,12)),('torre',(0,.9,0),(9,9,9)),('cabeca',(0,1.4,0),(9,8,9)),('braco_e',(-.5,.9,0),(8,2,2)),('braco_d',(.5,.9,0),(8,2,2))]
    else:partes=[('corpo',(0,1.1,0),(10,10,20)),('cabeca',(0,1.55,.8),(6,9,9)),('pescoco',(0,1.3,.55),(6,12,6))]+[(f'perna_{lado}{i}',(x,.4,z),(3,12,3)) for i,z in enumerate((-.4,.4)) for lado,x in [('e',-.25),('d',.25)]]
    metadados[tipo]=[]
    for nome,centro,dims in partes:
        chave='invocados/'+tipo.lower()+'/'+nome
        add_model(chave,modelo(tex,dims));metadados[tipo].append({'modelo':chave,'centro':centro,'papel':nome})
(ROOT/'src/main/resources/invocacoes.json').write_bytes(json_bytes(metadados))
# Textura animada do sangue: água real permanece azul no resto do mundo.
im=Image.new('RGBA',(16,64));d=ImageDraw.Draw(im)
for f in range(4):
    for y in range(16):
        for x in range(16):
            onda=math.sin((x+y+f*2)*.65)*9+math.sin((y-f*3)*.9)*6
            d.point((x,y+16*f),fill=(int(115+onda),int(9+max(0,onda)*.15),int(23+max(0,onda)*.3),255))
novos['assets/reinos/textures/block/sangue.png']=png(im)
novos['assets/reinos/textures/block/sangue.png.mcmeta']=json_bytes({'animation':{'frametime':8,'interpolate':True}})
add_model('fluidos/sangue',modelo('reinos:block/sangue'))
itens=json.loads((ROOT/'src/main/resources/sistemas.json').read_text())['itens']
for item in itens:
    im=Image.new('RGBA',(16,16),(0,0,0,0));d=ImageDraw.Draw(im)
    if item in ('frasco_sangue','balde_sangue'):
        d.polygon([(4,3),(12,3),(11,13),(5,13)],fill=(100,105,121),outline=(210,220,226));d.rectangle((5,6,10,12),fill=(143,10,31));d.line((5,2,10,2),fill=(214,220,226),width=2)
    else:
        d.rectangle((2,6,13,12),fill=(61,71,81),outline=(172,187,184));d.line((4,9,11,9),fill=(171,35,38),width=2)
        if item=='lente_camuflagem':d.ellipse((4,2,12,10),fill=(110,65,149),outline=(221,190,244))
        elif item=='armadilha_estacas':
            for x in (3,7,11):d.polygon([(x,2),(x-1,8),(x+2,8)],fill=(195,207,204))
        elif item=='armadilha_alarme':d.ellipse((5,2,11,8),fill=(201,141,59))
    novos['assets/reinos/textures/item/sistemas/'+item+'.png']=png(im)
    add_model('sistemas/'+item,{'parent':'minecraft:item/generated','textures':{'layer0':'reinos:item/sistemas/'+item}})
with zipfile.ZipFile(ARQUIVO) as z:
    existentes={i.filename:(i,z.read(i.filename)) for i in z.infolist()}
for nome in novos:
    if nome in existentes and existentes[nome][1]!=novos[nome] and not (nome.startswith('assets/reinos/models/invocados/') or nome.startswith('assets/reinos/items/invocados/') or nome.startswith('assets/reinos/textures/item/invocados/') or '/sistemas/' in nome or '/fluidos/sangue' in nome or '/block/sangue' in nome):raise RuntimeError('Recusa sobrescrever recurso alheio: '+nome)
alvo=ARQUIVO.with_suffix('.novo.zip')
with zipfile.ZipFile(alvo,'w',zipfile.ZIP_DEFLATED) as z:
    for nome,(info,conteudo) in existentes.items():z.writestr(info,novos.pop(nome,conteudo))
    for nome,conteudo in novos.items():z.writestr(nome,conteudo)
alvo.replace(ARQUIVO)
print('Pack SHA-1:',hashlib.sha1(ARQUIVO.read_bytes()).hexdigest())
