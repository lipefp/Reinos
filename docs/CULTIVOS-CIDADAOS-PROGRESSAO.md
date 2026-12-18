# Cultivos, cidadãos e progressão por obras

Implementação de desenvolvimento na branch `codex/cultivos-cidadaos-progressao`, sobre
`integracao/racas-plantas-site` (`5d67472`), que já contém a main `9b700c5`.
O acabamento do site `def3862` foi preservado por cherry-pick (`7e6c15a`). Não é uma versão instalada.

## Evolução do reino

Por decisão expressa do usuário, a espera de 3/5/7/10 dias reais foi substituída por:
construções verificadas no território, objetivo do estágio, população e lealdade,
recursos e uma etapa de trabalho presencial dos cidadãos. Não modifica os relógios
de produção offline, família, proteção de novatos ou caravanas.

| Próximo estágio | Habitantes presentes | Lealdade | Serviços de obra |
| --- | ---: | ---: | ---: |
| Vila | 3 | 60 | 60 |
| Cidade | 5 | 65 | 120 |
| Fortaleza | 8 | 70 | 200 |
| Reino | 10 | 70 | 300 |

A população inclui cidadãos e guardas, respeitando o limite físico configurado no
servidor. Até dois cidadãos visitam entradas de casas reais, trabalham e contabilizam
serviços a cada 100 ticks. Só contam se estiverem próximos, no expediente e em habitat
adequado. A velocidade depende dos trajetos, do expediente e da disponibilidade dos
moradores; não há avanço offline sem entidades presentes, nem ganho ao repetir comandos.

No modo de construção dos jogadores, a etapa é de acabamento/vistoria: não substitui
blocos das casas nem inventa uma nova cidade. Obras de infraestrutura e cópia de moldes
continuam disponíveis nos comandos existentes. Se a aldeia automática estiver ligada,
a ampliação do projeto escolhido continua usando o Construtor após concluir a etapa.

`/reino evoluir` salva o pedido; `/reino requisitos` mostra a verificação;
`/reino obras` mostra o progresso. Materiais são cobrados uma vez ao iniciar a etapa,
no mesmo documento atômico que guarda seu alvo e progresso. Se faltarem construções,
lealdade ou moradores posteriormente, a etapa pausa e conserva o que já foi pago/feito.
Cada conclusão sobe um nível e encerra o pedido: não encadeia ampliações automaticamente.

Objetivos de pedidos, negócios, escoltas e salteadores recebem uma base ao concluir
cada etapa: feitos anteriores não completam automaticamente a próxima. Saves antigos
mantêm seus níveis e o crédito já existente para a etapa atual. Alianças continuam
condições do estado atual. A defesa pode ser comprovada por cinco patrulhas completas
dos guardas, além de invasão vencida nesta etapa ou cinco salteadores. Essa alternativa
evita depender da frequência em dias reais de raids/caravanas. Patrulhas não usam o
atalho de teleporte quando um caminho falha.

Antes da primeira gravação desta versão, um backup específico guarda `dados.yml`,
`eventos.yml`, `obras.yml`, `evolucao.yml` e `config.yml`, mesmo que a migração antiga
0.5.0 já tenha sido aplicada. Campos novos são aditivos.

## Trocas dos cidadãos

Uma troca por jogador com cada cidadão por dia do mundo (`fullTime / 24000`), renovada
no tick 0, o amanhecer. Dormir até o dia seguinte renova a cota. Pausar o relógio do
mundo pausa essa renovação; atrasá-lo não libera uma segunda troca.

O registro em `eventos.yml` usa jogador, mundo, reino e índice estável do cidadão.
Reiniciar ou recriar a entidade não libera outra cota. Outro jogador pode negociar
com o mesmo cidadão. Pedidos oficiais também consomem a cota de quem os entrega e
continuam sendo concluídos uma vez para o reino. Pedidos renovam por dia do Minecraft;
caravanas mantêm sua frequência anterior. Menus vencidos, cidadão ausente/distante,
arraste de itens e confirmações duplicadas são recusados.

## Habitat racial

Os corpos e skins existentes continuam ligados aos atores dos cidadãos. Vida e
velocidade passam a usar os valores da raça sem empilhar modificadores. Resistência
a fogo de Anões/Draconianos, respiração de Tritões/Mortos-vivos/Múmias, queda lenta
para Fadas e ofuscamento de Elfos Sombrios seguem as características já implementadas.
Isso não transforma a IA dos moradores num sistema completo de combate com todas as
ativas dos jogadores.

Vampiros e Mortos-vivos procuram cobertura durante o dia; exposição direta incendeia
o ator e o corpo visual. A rotina, o trabalho e os deslocamentos de obra respeitam a
busca de abrigo. Não recebem proteção solar gratuita por acessório decorativo. Sem
abrigo alcançável podem sofrer dano ou morrer. Chuva, noite, cobertura e água impedem
nova ignição solar; abrigo não apaga magicamente fogo de outras fontes.

Tritões nascem em água com espaço para corpo e cabeça. A navegação procura caminhos
em células submersas, contorna obstáculos e não usa o teleporte de recuperação das
tarefas de trabalho. Na terra buscam água e não trabalham. Na água deixam de usar a
IA vanilla que os fazia boiar. Gravidade/IA são devolvidas ao descarregar entidades ou
desligar o plugin. Postos inacessíveis ficam sem produção física; não há geração de
materiais apenas pela animação.

O soberano marca `/reino cultivo` dentro da água e do território: área 9×9 com até
seis blocos acima/abaixo do ponto. Fazendeiros e coletores Tritões colhem somente o
topo das algas, preservando a base e a água para crescer novamente. Mineradores usam
a pedreira marcada e ferreiros usam a forja, com posições de trabalho submersas.
Coleta/caça terrestre não é atribuída aos Tritões. Profissões sem posto adequado
podem ficar sem tarefa; esta rodada não cria versões aquáticas de todas as profissões.

## Texturas das plantações

Dois defeitos verificáveis foram corrigidos no gerador e no pack Mundo:

- Displays pedem `reinos_mundo:planta/tomate_0`, mas só existia a definição de item
  `planta_tomate_0`. Foram acrescentadas as definições por diretório, preservando as antigas.
- Faltava o atlas `assets/minecraft/atlases/blocks.json`, registrando as pastas próprias
  `planta`, `movel`, `criatura` e `rig` com seus prefixos.

As 485 entradas anteriores do ZIP foram preservadas byte por byte; acrescentadas
31 definições/atlas. Não houve regeneração ou substituição das ilustrações/modelos
das outras frentes. O teste cobre tomate, milho e uva nos três estágios. O servidor
embutido do pack calcula novo SHA-1 dos bytes; instalações com URL externa precisam
publicar o pack atualizado e configurar o SHA-1 correspondente na integração.

## Evidência e limites

- Acesso HTTP ao repositório Maven Paper confirmado (`200`, XML).
- `mvn -B -ntp test`, com Java 25 e a API Paper declarada no Maven: **101 testes, zero falhas/erros**.
- `mvn -f mundo/pom.xml compile`: aprovado, sem empacotar o plugin.
- Testes cobrem cobrança única, retomada de etapa após salvar/recarregar, preservação
  de estoque/nível, backup específico, cotas entre jogadores/dias, ofertas vencidas,
  caminhos aquáticos bloqueados e resolução dos modelos/atlas.
- As regras solares usam interfaces de mundo simuladas em JUnit. Isso não comprova
  dano, efeitos, poses ou pathfinding observados num servidor real.
- Nenhum mundo real foi alterado. Nenhum JAR final foi gerado ou instalado.

Antes de distribuir, validar em servidor descartável e cliente Java 26.3: aceitar o
pack, inspecionar as nove plantações sem quadriculado, trocar com dois jogadores,
reabrir o servidor, avançar ao amanhecer, expor/abrigar Vampiros, acompanhar Tritões
entre obstáculos e postos, concluir/pausar/retomar uma ampliação. Conferir também
casas inundadas com o detector existente (cama/teto/porta), que não foi redesenhado
nesta rodada. Não há capturas reais do jogo nem renderizações visuais desta alteração.
