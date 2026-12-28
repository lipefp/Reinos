from PIL import Image, ImageDraw, ImageFont
import zipfile, io
Z=zipfile.ZipFile(__import__('pathlib').Path(__file__).resolve().parents[3]/'src/main/resources/REINOS-pack.zip')
GOLD=(224,176,74);WOOD=(54,38,28);PLANK=(46,32,23);SLOT=(32,23,17);DARK=(12,10,9);CREAM=(232,214,170)
BAND={'reino':(111,26,30),'obra':(96,66,34),'povo':(30,78,48),'estoque':(116,72,22),'origem':(78,36,96),'arvore':(24,86,92),'dip':(32,48,98),'eco':(110,62,18)}
FB='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf';FR='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
F=lambda s,b=True:ImageFont.truetype(FB if b else FR,s)
# ---------- ícones 16x16 autorais ----------
def icon(n,state=None):
    im=Image.new('RGBA',(16,16),(0,0,0,0));d=ImageDraw.Draw(im)
    G=(232,184,64);S=(176,184,196);W=(150,100,54);R=(186,52,48);V=(86,160,72);A=(74,128,200);P=(238,222,180);K=(60,44,34)
    r=d.rectangle;p=d.polygon;l=d.line;e=d.ellipse
    if n=='coroa':p([(2,12),(2,4),(5,7),(8,3),(11,7),(14,4),(14,12)],G);r([2,12,14,13],(180,130,40));r([7,8,8,9],R)
    elif n=='caneca':r([3,4,10,14],W);r([3,6,10,6],(110,110,120));r([3,12,10,12],(110,110,120));d.arc([9,6,14,12],270,90,W,2);r([2,2,11,4],P);r([4,1,8,2],P)
    elif n=='ferradura':d.arc([2,1,13,15],150,390,S,3);r([2,11,4,14],S);r([11,11,13,14],S);[d.point(q,K) for q in ((3,6),(4,4),(11,4),(12,6))]
    elif n=='carta':r([1,3,14,12],P);l([(1,3),(7,8)],W);l([(14,3),(8,8)],W);r([7,8,8,10],R)
    elif n=='frasco':r([6,1,9,2],W);r([6,3,9,5],S);p([(5,6),(10,6),(13,11),(11,14),(4,14),(2,11)],V);r([4,10,11,11],(130,206,110))
    elif n=='folha':p([(13,1),(14,8),(10,13),(4,13),(2,9),(6,4)],V);l([(12,3),(2,14)],(60,110,50))
    elif n=='morcego':p([(0,4),(4,5),(6,7),(6,3),(8,5),(9,3),(9,7),(11,5),(15,4),(14,11),(11,9),(8,14),(7,14),(4,9),(1,11)],(120,60,150));r([6,7,6,7],R);r([9,7,9,7],R)
    elif n=='chama':p([(8,0),(13,7),(12,13),(8,15),(4,13),(2,8),(5,5),(6,7)],(230,120,40));p([(8,6),(10,10),(8,13),(6,10)],G)
    elif n=='pata':e([4,7,11,13],P);e([1,4,4,8],P);e([4,1,7,5],P);e([8,1,11,5],P);e([11,4,14,8],P)
    elif n=='casa':p([(0,8),(8,1),(15,8)],R);r([2,8,13,14],P);r([7,10,9,14],W);r([4,10,5,11],A);r([11,3,12,6],(130,130,134))
    elif n=='povo':r([5,1,10,7],(222,170,128));r([5,1,10,2],(104,66,38));r([5,3,5,4],(104,66,38));r([10,3,10,4],(104,66,38));r([6,4,6,4],K);r([9,4,9,4],K);p([(2,14),(3,9),(12,9),(13,14)],V);r([7,9,8,14],P);r([2,12,13,12],W)
    elif n=='bau':r([2,5,13,13],W);r([2,8,13,8],K);r([7,7,8,10],G);r([3,3,12,5],W)
    elif n=='martelo':l([(2,14),(9,6)],W,2);p([(5,4),(9,0),(15,6),(11,10)],S);l([(8,3),(12,7)],(120,130,144))
    elif n=='espadas':l([(3,3),(12,12)],S,2);l([(12,3),(3,12)],S,2);l([(2,10),(5,13)],G);l([(13,10),(10,13)],G)
    elif n=='moeda':e([2,2,13,13],G);e([5,5,10,10],(180,130,40))
    elif n=='perg':r([3,3,12,13],P);r([2,2,13,3],(190,160,110));r([2,13,13,14],(190,160,110));[l([(5,y),(10,y)],K) for y in (6,8,10)]
    elif n=='voltar':p([(2,8),(7,3),(7,6),(13,6),(13,10),(7,10),(7,13)],P)
    elif n=='prox':p([(14,8),(9,3),(9,6),(3,6),(3,10),(9,10),(9,13)],P)
    elif n=='inicio':p([(2,7),(8,2),(14,7),(12,7),(12,13),(4,13),(4,7)],G);r([7,9,8,13],K)
    elif n=='fechar':p([(2,4),(4,2),(8,6),(12,2),(14,4),(10,8),(14,12),(12,14),(8,10),(4,14),(2,12),(6,8)],R)
    elif n=='mapa':p([(1,4),(5,2),(10,4),(14,2),(14,12),(10,14),(5,12),(1,14)],P);l([(5,3),(5,11)],W);l([(10,5),(10,13)],W);r([7,7,8,8],R)
    elif n=='machado':l([(3,14),(11,3)],W,2);p([(7,2),(10,0),(15,4),(14,10),(11,8),(10,5)],S);l([(14,4),(14,9)],(226,232,240))
    elif n=='cama':r([1,8,14,11],R);r([1,6,5,8],P);r([1,11,2,13],W);r([13,11,14,13],W)
    elif n=='sino':r([7,1,8,2],W);p([(3,11),(5,8),(5,5),(7,3),(8,3),(10,5),(10,8),(12,11)],G);r([2,11,13,12],(200,150,48));r([7,13,8,14],(120,84,30))
    elif n=='tijolo':[r([x,y,x+5,y+2],(170,80,56)) for x,y in ((2,4),(9,4),(5,8),(2,12),(9,12))]
    elif n=='livro':r([3,2,12,13],(120,50,110));r([4,12,12,13],P);r([6,5,9,8],G)
    elif n=='estrela':p([(8,0),(10,5),(15,6),(11,9),(12,15),(8,12),(4,15),(5,9),(1,6),(6,5)],G);r([7,6,9,9],(255,226,130))
    elif n=='cadeado':d.arc([4,2,11,10],180,360,S,2);r([3,7,12,13],(110,110,120));r([7,9,8,11],K)
    elif n=='ok':p([(1,8),(3,6),(6,9),(13,2),(15,4),(6,13)],V)
    elif n=='alerta':p([(8,2),(15,13),(1,13)],(230,160,40));r([7,6,8,9],K);r([7,11,8,12],K)
    elif n=='mais':r([7,3,9,13],V);r([3,7,13,9],V)
    elif n=='bandeira':r([3,1,4,15],W);p([(5,2),(14,2),(14,10),(11,8),(9,10),(5,10)],R);r([8,4,10,6],G)
    elif n=='pomba':p([(2,9),(7,7),(5,3),(10,7),(14,5),(12,10),(8,12),(4,12)],(236,236,236))
    elif n=='presente':r([2,6,13,13],R);r([7,4,8,13],G);r([2,6,13,7],G);r([5,3,6,5],G);r([9,3,10,5],G)
    elif n=='madeira':r([2,4,13,12],W);e([9,4,14,12],(196,150,96));e([11,7,12,9],W)
    elif n=='pedra':p([(3,13),(1,8),(5,4),(11,3),(14,8),(12,13)],(132,132,136));r([6,7,8,8],(170,170,174))
    elif n in('ferro','ouro'):
        c=S if n=='ferro' else G;p([(2,11),(5,6),(14,6),(11,11)],c);p([(2,11),(11,11),(11,13),(2,13)],tuple(int(v*.7) for v in c))
    elif n in('diamante','esmeralda'):
        c=(92,212,210) if n=='diamante' else (64,190,100);p([(4,3),(12,3),(15,7),(8,14),(1,7)],c);l([(4,7),(12,7)],P)
    elif n=='couro':p([(3,2),(6,4),(10,4),(13,2),(12,7),(14,13),(10,11),(6,11),(2,13),(4,7)],(166,100,60))
    elif n=='pao':e([1,5,14,12],(190,134,64));[l([(x,6),(x-1,9)],(130,84,36)) for x in (6,9,12)]
    elif n=='olho':e([1,5,14,11],P);e([6,6,9,10],A)
    elif n=='filtro':p([(2,3),(14,3),(9,9),(9,14),(7,12),(7,9)],S)
    elif n=='escudo':p([(3,2),(13,2),(13,8),(8,14),(3,8)],A);r([7,4,8,11],G)
    elif n=='gota':p([(8,2),(12,9),(4,9)],A);e([4,6,12,14],A)
    elif n=='chave':e([1,4,8,11],G);e([3,6,6,9],(0,0,0,0));r([8,7,14,8],G);r([11,9,12,11],G);r([14,9,14,10],G)
    elif n=='entrada':r([2,7,13,14],W);r([2,9,13,9],K);p([(8,8),(4,4),(7,4),(7,0),(9,0),(9,4),(12,4)],V)
    elif n=='saida':r([2,8,13,14],W);r([2,10,13,10],K);p([(8,0),(12,4),(9,4),(9,8),(7,8),(7,4),(4,4)],(230,160,40))
    elif n=='atril':p([(2,7),(12,1),(14,4),(4,10)],W);p([(3,6),(11,1),(13,3),(5,8)],P);r([7,8,9,12],W);r([4,13,12,14],W)
    elif n=='relogio':e([2,2,13,13],G);e([4,4,11,11],P);l([(8,5),(8,8)],K);l([(8,8),(10,8)],K)
    elif n=='barril':r([3,2,12,13],W);r([3,4,12,4],(110,110,120));r([3,11,12,11],(110,110,120));e([6,6,9,9],K)
    elif n=='bota':p([(5,2),(9,2),(9,9),(14,11),(14,13),(5,13)],W)
    elif n=='trigo':[(l([(8,14),(x,5)],(170,122,40)),r([x-1,y,x+1,y+5],G)) for x,y in ((4,3),(12,3),(8,1))];r([6,10,10,11],W)
    elif n=='picareta':l([(3,14),(11,5)],W,2);p([(3,3),(8,1),(13,3),(15,8),(14,12),(11,6),(6,4)],S)
    elif n=='peixe':e([1,4,11,12],A);p([(10,8),(15,3),(15,13)],A);r([3,10,8,11],P);r([3,6,4,7],K)
    elif n=='bigorna':p([(0,4),(15,4),(13,8),(10,8),(9,11),(13,14),(3,14),(6,11),(5,8),(2,7)],S)
    # luz do alto à esquerda, sombra embaixo à direita, contorno escuro da própria cor
    src=im.copy();sp=src.load();q=im.load()
    def same(x,y,c):return 0<=x<16 and 0<=y<16 and sp[x,y]==c
    for x in range(16):
        for y in range(16):
            c=sp[x,y]
            if c[3]==0 or sum(c[:3])<200:continue
            k=1.0
            if not same(x,y-1,c) or not same(x-1,y,c):k=1.22
            if not same(x,y+1,c) or not same(x+1,y,c):k=.74 if k==1.0 else 1.0
            q[x,y]=tuple(min(255,int(v*k)) for v in c[:3])+(255,)
    o=Image.new('RGBA',(16,16),(0,0,0,0));px=o.load()
    for x in range(16):
        for y in range(16):
            if sp[x,y][3]==0:
                v=[sp[x+i,y+j] for i,j in((1,0),(-1,0),(0,1),(0,-1)) if 0<=x+i<16 and 0<=y+j<16 and sp[x+i,y+j][3]]
                if v:px[x,y]=tuple(int(t*.26) for t in v[0][:3])+(255,)
    o.alpha_composite(im)
    if state=='off':
        g=o.convert('LA').convert('RGBA');g.putalpha(o.split()[3]);o=Image.blend(Image.new('RGBA',(16,16),(0,0,0,0)),g,.65)
        o.alpha_composite(icon('cadeado').resize((9,9),0),(7,7))
    return o
def pack_icon(path):
    im=Image.open(io.BytesIO(Z.read(path))).convert('RGBA');return im.resize((16,16),Image.NEAREST)
def xy(s):return 8+18*(s%9),18+18*(s//9)
PRI=(74,54,36)
FRAME={'pri':(255,214,110),'num':(120,92,52),'on':GOLD,'sel':(255,236,160),'off':(92,80,70),'warn':(236,150,40),'bad':(196,58,50),'ok':(90,170,80),'info':(150,120,70)}
def screen(band,title,items,links=(),faixas=(),cont={},simples=False):
    if simples:return pergaminho(title,items,cont)
    im=Image.new('RGBA',(176,222),WOOD+(255,));d=ImageDraw.Draw(im)
    for y in range(17,222,9):
        d.line([(0,y),(175,y)],PLANK)
        for x in range((y*7)%41,176,47):d.line([(x,y),(x,y+8)],PLANK)
    d.rectangle([0,0,175,15],BAND[band]);d.line([(0,16),(175,16)],GOLD);d.rectangle([0,0,175,221],outline=DARK);d.rectangle([1,1,174,220],outline=(150,104,46))
    for c in((1,1),(172,1),(1,218),(172,218)):d.rectangle([c,(c[0]+2,c[1]+2)],GOLD)
    d.line([(6,128),(169,128)],(150,104,46))
    for r in range(3):
        for c in range(9):d.rectangle([7+18*c,139+18*r,24+18*c,156+18*r],SLOT,(70,52,38))
    for c in range(9):d.rectangle([7+18*c,197,24+18*c,214],SLOT,(70,52,38))
    for linha,tom in faixas:
        d.rectangle([6,17+18*linha,169,34+18*linha],tom)
    for a,b,lit in links:
        ax,ay=xy(a);bx,by=xy(b);d.line([(ax+8,ay+8),(bx+8,ay+8),(bx+8,by+8)],GOLD if lit else (100,84,70),2)
    for s,(ic,st) in items.items():
        x,y=xy(s);d.rectangle([x-1,y-1,x+16,y+16],SLOT,FRAME[st])
        if st=='pri':d.rectangle([x-2,y-2,x+17,y+17],PRI,(150,104,46));d.rectangle([x-1,y-1,x+16,y+16],PRI,FRAME['pri'])
        if st=='sel':d.rectangle([x,y,x+15,y+15],outline=GOLD)
        i=pack_icon(ic) if '/' in ic else icon(ic,'off' if st=='off' else None)
        im.alpha_composite(i,(x,y))
        if st in('ok','warn','bad') and ic not in('ok','alerta','fechar','cadeado'):
            d.rectangle([x+11,y-1,x+16,y+4],{'ok':(90,190,80),'warn':(240,150,40),'bad':(206,58,50)}[st],DARK)
    big=im.resize((704,888),Image.NEAREST);D=ImageDraw.Draw(big)
    D.text((32,32),title,font=F(28),fill=(250,224,150),anchor='lm',stroke_width=2,stroke_fill=DARK)
    for s,n in cont.items():
        x,y=xy(s);D.text((x*4+68,y*4+68),str(n),font=F(30),fill='white',anchor='rs',stroke_width=3,stroke_fill=(40,34,30))
    return big
def pergaminho(title,items,cont):
    # tela secundária: o baú do próprio pack, sem moldura extra. Estado = um ponto no canto.
    im=Image.open(io.BytesIO(Z.read('assets/minecraft/textures/gui/container/generic_54.png'))).convert('RGBA').crop((0,0,176,222));d=ImageDraw.Draw(im)
    for s,(ic,st) in items.items():
        x,y=xy(s);im.alpha_composite(pack_icon(ic) if '/' in ic else icon(ic,'off' if st=='off' else None),(x,y))
        if st in('ok','warn','bad') and ic not in('ok','alerta','fechar'):d.rectangle([x+12,y,x+15,y+3],{'ok':(90,190,80),'warn':(240,150,40),'bad':(206,58,50)}[st],DARK)
    big=im.resize((704,888),Image.NEAREST);D=ImageDraw.Draw(big)
    D.text((32,40),title,font=F(28),fill=(64,48,34),anchor='lm')
    for s,n in cont.items():
        x,y=xy(s);D.text((x*4+68,y*4+68),str(n),font=F(30),fill='white',anchor='rs',stroke_width=3,stroke_fill=(40,34,30))
    return big
def tooltip(big,x,y,lines):
    D=ImageDraw.Draw(big);w=max(D.textlength(t,font=F(17,i==0)) for i,(t,c) in enumerate(lines))+28;h=len(lines)*25+18
    D.rectangle([x,y,x+w,y+h],(30,20,14),GOLD,3)
    for i,(t,c) in enumerate(lines):D.text((x+14,y+10+i*25),t,font=F(17,i==0),fill=c)
def board(name,band,title,items,rows,note,links=(),tip=None,faixas=(),cont={},simples=False):
    W,H=1440,960;b=Image.new('RGB',(W,H),(20,16,14));D=ImageDraw.Draw(b)
    sc=screen(band,title,items,links,faixas,cont,simples)
    D2=ImageDraw.Draw(sc)
    for s in items:
        x,y=xy(s);D2.text((x*4-3,y*4-3),str(s),font=F(12),fill=(255,255,255),stroke_width=2,stroke_fill=DARK)
    if tip:tooltip(sc,*tip)
    b.paste(sc,(32,40))
    D.text((776,40),name,font=F(34),fill=CREAM);y=104
    D.text((776,y),'Slot',font=F(15),fill=(140,130,120));D.text((892,y),'Elemento e ação',font=F(15),fill=(140,130,120));y+=26;D.line([(776,y),(1408,y)],(90,80,70));y+=10
    for s,t in rows:
        D.text((776,y),s,font=F(18),fill=GOLD)
        words=t.split();line=''
        for w in words:
            if D.textlength(line+w,font=F(18,False))>510:D.text((892,y),line,font=F(18,False),fill=(222,214,200));y+=26;line=''
            line+=w+' '
        D.text((892,y),line,font=F(18,False),fill=(222,214,200));y+=34
    y+=8;D.line([(776,y),(1408,y)],(90,80,70));y+=14;line=''
    for w in note.split():
        if D.textlength(line+w,font=F(17,False))>620:D.text((776,y),line,font=F(17,False),fill=(160,150,138));y+=25;line=''
        line+=w+' '
    D.text((776,y),line,font=F(17,False),fill=(160,150,138))
    assert y<930,name
    return b
