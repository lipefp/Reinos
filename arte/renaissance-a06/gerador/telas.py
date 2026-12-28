from pathlib import Path
OUT=Path(__file__).resolve().parents[1]
from ui import *
W=(255,255,255);G=(170,170,170);Y=(250,224,150);Gn=(110,220,110);Rd=(240,110,100)
NAV=lambda **k:{45:('voltar','info'),49:('inicio','info'),53:('fechar','info'),**k}
boards={};SIMPLES=set()
def add(k,*a,**kw):
    if k in SIMPLES:kw['simples']=True;kw.pop('links',None)
    boards[k]=board(*a,**kw)

IND={1:('coroa','num'),3:('povo','num'),5:('moeda','num'),7:('casa','num')}
FX=[(0,(38,27,20))]
LI=('1 3 5 7','Indicadores fixos: nível, população, tesouro e construções. O valor completo fica na dica')
CT={1:2,3:6,7:5}
add('01-painel','Painel do reino','reino','Reino · Vila',
 {**IND,19:('martelo','pri'),21:('povo','pri'),23:('bau','pri'),25:('estrela','pri'),
  28:('bandeira','on'),30:('moeda','on'),32:('livro','on'),34:('escudo','on'),
  38:('alerta','warn'),40:('perg','info'),42:('mapa','info'),53:('fechar','info')},
 [LI,('19','Construções'),('21','Cidadãos e profissões'),('23','Estoque e produção'),('25','Progresso do reino'),
  ('28','Diplomacia'),('30','Economia'),('32','Árvore de habilidades'),('34','Raça e classe'),('38','Pendências, abre a tela que resolve'),('40','Obra em andamento'),('42','Território: borda e mapa')],
 'Três pesos: em cima, só leitura; no meio, o uso diário com fundo claro e moldura dupla; embaixo, consulta. Conceito, fora do piloto.',faixas=FX,cont=CT,
 tip=(330,560,[('2 pendências',(250,170,60)),('Falta um depósito para o lenhador',G),('Clique para resolver',Y)]))
add('02-construcoes','Construções (piloto)','obra','Construções · Todas',
 {**IND,10:('filtro','sel'),12:('sino','info'),13:('cama','info'),14:('machado','info'),15:('bau','info'),16:('tijolo','info'),
  18:('sino','ok'),19:('cama','ok'),20:('cama','ok'),21:('machado','warn'),22:('bau','ok'),46:('barril','on'),49:('relogio','info'),53:('fechar','info')},
 [LI,('10','Mostrar todas'),('12 a 16','Filtro: Sede, Residência, Lenhador, Armazém, Construtor'),('18 a 44','27 construções por página, com selo de estado no canto'),('46','Estoque do reino (tela atual do atril)'),('48 e 50','Página anterior e próxima, só quando existem'),('49','Página atual, clique atualiza'),('53','Fechar')],
 'Comportamento já programado. No piloto os ícones são itens do jogo; esta arte entra quando o pack for liberado. Só consulta.',faixas=FX,cont=CT,
 tip=(300,470,[('Lenhador · Nível 2',(250,170,60)),('Falta escolher um cidadão',G),('Clique para ver.',Y)]))
add('03-hut','Detalhe da construção (piloto)','obra','Armazém · Nível 2',
 {13:('bau','on'),20:('perg','on'),22:('barril','on'),24:('estrela','on'),29:('coroa','ok'),31:('madeira','warn'),33:('cadeado','on'),
  38:('povo','on'),40:('ok','on'),42:('atril','on'),45:('voltar','info'),53:('fechar','info')},
 [('13','Tipo, nível e terreno'),('20','Benefício de agora'),('22','Capacidade: espaços livres, baús ao alcance e anexos. Só no Armazém'),('24','Benefício do próximo nível, ou nível máximo'),
  ('29','Nível exigido do reino e o atual'),('31','Custo e o que há no estoque'),('33','Pronta para melhorar, ou a lista do que falta'),('38','Equipe'),('40','Situação. Clique relê tudo'),('42','Atril, onde o soberano melhora')],
 'Todos os números vêm de HutsJogo.progresso (R0.5). A tela não calcula custo nem benefício e não cobra nada.',simples=True,cont={13:2,24:3,29:3,31:32},
 tip=(330,430,[('Custa 32 de madeira',(250,170,60)),('No estoque: 20',G)]))

SIMPLES.add('04-cidadaos');add('04-cidadaos','Cidadãos e profissões','povo','Cidadãos · 14',
 {1:('filtro','sel'),3:('ok','info'),5:('cama','info'),7:('alerta','info'),
  10:('povo','ok'),11:('povo','ok'),12:('povo','on'),13:('povo','on'),14:('povo','warn'),15:('povo','off'),16:('povo','off'),19:('povo','on'),20:('povo','on'),**NAV()},
 [('1 / 3 / 5 / 7','Filtros: todos, trabalhando, sem posto, com problema'),('10 a 34','Cabeça com a skin da raça. Verde: trabalhando. Dourado: disponível. Laranja: problema. Cinza: fora de alcance'),('clique','Ficha: nome, ofício, posto, casa e estado'),('ficha','Atribuir a uma Hut (mesma regra da tela Equipe)'),('48 / 50','Paginação')],
 'Só lê o que o plugin já expõe (ofício, índice, posto). Ofícios e IA são do Miguel: estados novos entram quando ele publicar.',
 tip=(250,360,[('Cidadão #4',Y),('Ofício original: minerador',G),('Disponível',Gn),('Clique para ver a ficha',Y)]))

res=['madeira','pedra','ferro','ouro','diamante','esmeralda','couro','pao']
SIMPLES.add('05-estoque');add('05-estoque','Estoque e produção','estoque','Estoque e produção',
 {4:('bau','sel'),**{9+i:(n,'on') for i,n in enumerate(res)},**{18+i:(s[0],s[1]) for i,s in enumerate([('ok','ok'),('ok','ok'),('alerta','warn'),('ok','ok'),('ok','ok'),('ok','ok'),('alerta','warn'),('ok','ok')])},
  29:('mais','on'),33:('voltar','on'),37:('presente','ok'),39:('bau','on'),41:('perg','on'),43:('martelo','on'),**NAV()},
 [('4','Resumo: depósitos, espaços livres'),('9 a 16','Oito materiais. A dica separa baús, saldo pendente e produção pronta'),('18 a 25','Situação de cada material: em ordem ou em falta para a obra atual'),('29','Depositar do inventário (/reino depositar): confirma antes, porque leva todos os materiais'),('33','Retirar: material e quantidade em diálogo'),('37','Recolher produção pronta'),('39','Depósitos: lista os baús e a categoria de cada um'),('41','Pedidos dos cidadãos'),('43','Materiais da obra e do próximo nível')],
 'Os ícones são cópias de exibição: o slot nunca guarda item real. Botões que movem itens revalidam no servidor.')

R=[f'assets/reinos/textures/item/racas/{n}.png' for n in 'humano anao gnomo elfo elfo_sombrio goblin orc meio_gigante draconiano morto_vivo tritao licantropo fada mumia vampiro saci anansi kitsune valhalla arboreo'.split()]
slots=[10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33]
add('06-origem','Raças e classes','origem','Escolha sua raça',
 {**{s:(R[i],'sel' if i==6 else 'on') for i,s in enumerate(slots)},40:('livro','info'),49:('filtro','on'),53:('prox','ok')},
 [('10 a 33','As 20 raças, com os emblemas do pack. Todas com moldura (hoje as 5 últimas ficam sem)'),('40','Comparar: habilidades e limitação da raça marcada'),('49','Filtro por perfil'),('53','Continuar: provador de skin, depois classe'),('classes','16 classes em 10 a 16, 19 a 25, 28 e 29, mesma barra inferior')],
 'Fluxo atual preservado: raça, resumo, provador, classe. Nada é gravado antes da confirmação final.',
 tip=(150,590,[('Orc',Y),('+ Muita força e vida',Gn),('− Menor velocidade',Rd),('Clique para marcar',Y)]))

add('07-arvore','Árvore de habilidades','arvore','Árvore · Classe',
 {1:('povo','info'),3:('espadas','sel'),5:('escudo','info'),7:('coroa','info'),4:('estrela','on'),
  13:('espadas','ok'),21:('bota','ok'),23:('escudo','sel'),29:('gota','on'),31:('livro','off'),33:('mapa','off'),40:('estrela','off'),45:('voltar','info'),49:('inicio','info'),53:('fechar','info')},
 [('1 3 5 7','Abas: Raça, Classe, Combate, Império'),('4','Pontos livres e bônus somados'),('nós','Verde: comprado. Claro: pode comprar. Cinza com cadeado: falta o nó anterior'),('clique','Compra um nível. Nó final pede confirmação'),('linhas','Ligações desenhadas no fundo; dourado = caminho aberto')],
 'O desenho é o esquema. As posições finais vêm de ArvoreHabilidades (campo slot de cada nó), sem mudar custo ou efeito.',
 links=[(13,21,1),(13,23,1),(21,29,1),(23,31,0),(23,33,0),(31,40,0)],
 tip=(330,520,[('Guarda firme [1/3]',Y),('+1 de armadura por nível',G),('Custo: 1 ponto',G),('Clique para evoluir',Gn)]))

SIMPLES.add('09-diplomacia');add('09-diplomacia','Diplomacia','dip','Diplomacia',
 {4:('perg','sel'),10:('bandeira','warn'),11:('bandeira','ok'),12:('bandeira','bad'),13:('bandeira','info'),
  28:('pomba','info'),30:('ok','on'),32:('presente','on'),34:('espadas','bad'),**NAV()},
 [('4','Resumo: aliados, guerras, propostas'),('10 a 25','Reinos. Laranja: proposta recebida. Verde: aliado. Vermelho: guerra'),('28','Pedir paz'),('30','Propor ou aceitar aliança'),('32','Presente, missão e comércio com o rei NPC'),('34','Declarar guerra: sempre abre diálogo com o nome do reino'),('estado','Sem soberano: 28 a 34 bloqueados com o motivo')],
 'Junta a lista atual e o menu do rei NPC em uma só linguagem. Guerra com um clique deixa de existir.')

SIMPLES.add('10-economia');add('10-economia','Economia','eco','Economia do reino',
 {4:('moeda','sel'),11:('moeda','on'),13:('bau','on'),15:('perg','on'),29:('presente','on'),31:('povo','on'),33:('espadas','off'),**NAV()},
 [('4','Suas coroas e o tesouro do reino'),('11','Mercado entre jogadores'),('13','Mercador da vila'),('15','Cota e impostos (só soberano)'),('29','Depositar no tesouro: valor digitado em diálogo'),('31','Pagar um jogador: nome e valor em diálogo'),('33','Retirar do tesouro, bloqueado para membro')],
 'Toda cobrança revalida saldo no clique, debita antes de entregar e bloqueia clique duplo.')

add('08-autorizacoes','Autorizações de retirada (futuro)','estoque','Quem pode retirar',
 {4:('chave','on'),10:('povo','ok'),11:('povo','ok'),12:('povo','on'),13:('povo','on'),29:('perg','on'),31:('bau','on'),33:('coroa','on'),45:('voltar','info'),53:('fechar','info')},
 [('4','Regra atual do reino'),('10 a 25','Membros. Ponto verde: autorizado'),('clique','Soberano autoriza ou remove, com confirmação'),('29','Regra: todos os membros'),('31','Regra: só autorizados'),('33','Regra: só o soberano')],
 'Só desenho. Não há comando, dado ou permissão nova. Depende da Issue #54 e da sua decisão sobre a regra.',simples=True,
 tip=(300,560,[('Membro',Y),('Não autorizado',G),('Clique para autorizar',Gn)]))
add('11-historico','Movimentações (futuro)','estoque','Movimentações',
 {1:('filtro','on'),3:('entrada','on'),5:('saida','on'),7:('povo','on'),**{18+i:(k,'on') for i,k in enumerate(['saida','entrada','entrada','saida','entrada','saida','entrada','entrada','saida','entrada','entrada'])},45:('voltar','info'),48:('voltar','info'),50:('prox','info'),53:('fechar','info')},
 [('1','Todas'),('3 e 5','Só entradas, só saídas'),('7','Por membro'),('18 a 44','Uma movimentação por slot, da mais nova para a mais antiga'),('48 e 50','Páginas')],
 'Só desenho. O registro precisa nascer no serviço de estoque, junto da baixa, para nunca divergir do saldo.',simples=True,
 tip=(120,400,[('Saída: 16 toras',(250,170,60)),('Membro, hoje às 10h12',G),('Baú: armazém',G)]))

SIMPLES.add('12-residencias');add('12-residencias','Residências (A07, conceito)','povo','Residências',
 {4:('casa','sel'),10:('cama','ok'),11:('cama','ok'),12:('cama','warn'),13:('cama','ok'),14:('cama','bad'),28:('povo','on'),30:('mais','on'),32:('alerta','warn'),**NAV()},
 [('4','Resumo: moradias, camas e cidadãos sem casa'),('10 a 25','Uma moradia por espaço. O selo aparece também em palavras na dica: Em ordem, Sem cama livre, Sem cama'),('28','Moradores da casa marcada'),('30','Registrar outra moradia: abre a instrução do atril'),('32','Cidadãos sem casa, com o que falta')],
 'Conceito. Vincular morador a uma casa ainda não existe no jogo: é a R0.7, de Miguel. A tela só faz sentido depois dela.',
 tip=(260,360,[('Residência · Nível 2',Y),('Sem cama livre',G),('Moradores: 2 de 2',G),('Clique para ver',Y)]))
SIMPLES.add('13-confirmar');add('13-confirmar','Confirmação (A07, conceito)','obra','Apagar Lenhador?',
 {13:('machado','on'),22:('alerta','warn'),30:('fechar','info'),32:('ok','on')},
 [('13','O que vai mudar: nome, nível e lugar'),('22','O que se perde, em uma frase, e o que fica'),('30','Voltar, separado do confirmar por um espaço vazio'),('32','Confirmar. O nome do botão é a própria ação: Apagar construção')],
 'Padrão único para apagar construção, sair do reino, declarar guerra e gastar o tesouro. No 26.3 pode usar o diálogo nativo, com este baú como reserva. O servidor confere tudo de novo ao confirmar. Declarar guerra hoje não pede confirmação: ver docs/bugs/A06-1.',
 tip=(300,560,[('O que se perde',Y),('O nível 3 e a madeira paga',G),('Blocos e itens ficam no lugar',G)]))

for k,v in boards.items():v.save(OUT/'pranchas'/f'{k}.png')
# design system
b=Image.new('RGB',(1440,1100),(20,16,14));D=ImageDraw.Draw(b)
def t(x,y,s,f=18,c=(222,214,200),bold=False):D.text((x,y),s,font=F(f,bold),fill=c)
t(32,28,'REINOS · Carvalho e Ouro',38,CREAM,True);t(32,82,'Minecraft Vanilla+: pixel art 16 × 16, formas do jogo, luz do alto. Ouro só nas telas principais do reino.')
for i,(k,n) in enumerate(zip(BAND,['Reino','Construções','Cidadãos','Estoque','Origem','Habilidades','Diplomacia','Economia'])):
    x=32+i*172;D.rectangle([x,124,x+150,184],BAND[k],GOLD,2);t(x,194,n,18,CREAM,True);t(x,218,'#%02x%02x%02x'%BAND[k],15,(150,140,130))
t(32,262,'Estados de slot (cor + ícone ou texto, nunca só cor)',24,CREAM,True)
for i,(st,n,ic) in enumerate([('pri','Principal','martelo'),('on','Disponível','martelo'),('sel','Selecionado','martelo'),('ok','Em ordem','bau'),('warn','Pendência','machado'),('bad','Perigo','fechar'),('off','Bloqueado','martelo'),('info','Informação','perg')]):
    s=screen('reino','',{10:(ic,st)});x,y=xy(10);b.paste(s.crop((x*4-4,y*4-4,x*4+68,y*4+68)),(32+i*172,306));t(32+i*172,390,n,17)
t(32,436,'Ícones autorais 16 × 16',24,CREAM,True)
names='coroa casa povo bau martelo espadas moeda perg voltar prox inicio fechar mapa machado cama sino tijolo livro estrela cadeado ok alerta mais bandeira pomba presente madeira pedra ferro ouro diamante esmeralda couro pao olho filtro escudo gota bota atril relogio barril chave entrada saida'.split()
for i,n in enumerate(names):
    x=32+(i%14)*98;y=476+(i//14)*98;D.rectangle([x-4,y-4,x+68,y+68],SLOT,GOLD,2);ic=icon(n).resize((64,64),0);b.paste(ic,(x,y),ic);t(x-4,y+76,n,15)
t(32,866,'Regras de tela',24,CREAM,True)
for i,s in enumerate(['Linha 0: indicadores fixos em 1, 3, 5 e 7 (nível, população, tesouro, construções). Na árvore, abas.','Telas principais: Carvalho e Ouro. Telas secundárias: baú do pack, sem moldura e sem indicadores.','Linha 5: 45 Voltar · 48 Anterior · 49 Painel · 50 Próxima · 53 Fechar.','Dica de item: nome, estado, custo ou exigência, e por último o que o clique faz.','Confirmação de ação sem volta (guerra, apagar, gastar): diálogo nativo, nunca um clique.']):
    t(32,912+i*32,s)
b.save(OUT/'pranchas/00-design-system.png')
# fontes para o pack: só entram nele depois do acordo com o Miguel
for n in names:icon(n).save(OUT/'icones'/f'{n}.png')
def fundo(nome,slots,principal=()):
    s=screen('obra','',{},faixas=FX).resize((176,222),0);d=ImageDraw.Draw(s)
    for i in slots:
        x,y=xy(i)
        if i in principal:d.rectangle([x-2,y-2,x+17,y+17],PRI,(150,104,46))
        d.rectangle([x-1,y-1,x+16,y+16],PRI if i in principal else SLOT,FRAME['pri'] if i in principal else FRAME['num'] if i<9 else GOLD)
    for i in (*range(18,45),48,50):
        x,y=xy(i);d.rectangle([x-1,y-1,x+16,y+16],SLOT,(70,52,38))
    s.save(OUT/'fundos'/f'{nome}.png')
fundo('huts_lista',[1,3,5,7,10,*range(12,17),46,49,53])
