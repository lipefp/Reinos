# Renaissance R0.6 — Fundação e Sociedade

Base auditada em 28/12/2026, `2a076bccddd8feb9d7af48299b9e98f40506fd5b`. A integração do PR #56 já reúne R0.4, R0.5, A06 e a correção da Issue #54. Os PRs #57 e #58 documentam a release e sua instalação anterior pelo integrador. O PR #50 encerrou a frente Hunts. O PR #44 permanece fora deste escopo.

## Sistemas que a R0.6 reaproveita

| Área | Situação na base | Evolução |
| --- | --- | --- |
| Fundação e casas | `Reinos.validarFundacao` protege território e identidade do reino. `Evolucao` lê snapshots e antes agrupava camas e portas por proximidade. | Nome opcional. A vistoria usa cama completa, altura livre, piso, teto e passagem de porta. Conta separadamente cômodos e camas. A capacidade por nível continua vigente. |
| Moradores e horários | `Vida` grava índice e profissão. `Rotina` troca o destino segundo a hora e o habitat. `HabitatCidadao` e a navegação tritã tratam particularidades raciais. | Primeiro morador nasce perto do leito. A revistoria preserva moradores existentes. O próximo passo é persistir o vínculo individual por coordenada da cama e reatribuí-lo quando indisponível. |
| Alimentação e descanso | `NecessidadesVila` já trata necessidades coletivas. A rotina tem descanso e abrigo diurno para raças noturnas. | Expor ao jogador o estado da vila e o motivo de pausa. Manter comida em nível coletivo. Avaliar experiência profissional como avanço leve por tarefa válida concluída, sem penalizar quem fica offline. |
| Trabalho físico | `Trabalho` executa colheita, replantio, corte, pedreira e entrega. Tem fila de rotas terrestres e diagnóstico por motivo. `Construtor` e `MateriaisObras` coordenam obras e entregas. | Priorizar feedback de ferramenta, material, caminho e estoque. Retomar a tarefa a partir da carga preservada e de alvos disponíveis, com espera crescente para destinos bloqueados. |
| Estoque | `EstoqueBau` lida com inventários físicos, baús duplos, anexos e reserva. `EstoqueManual` controla transferências e recuperação com recibo. | Separar no painel espaço livre acessível, anexos em chunks indisponíveis, estoque virtual e cargas em trânsito. Preservar autorização e recibos atuais. Um histórico visível de movimentações pode usar eventos do serviço, com ator, destino, quantidade e resultado. |
| Huts e painel | `RegistroHuts` e `ArquivoHuts` persistem identificadores. `ProgressoHut` é o contrato da A06 para custos, requisitos e benefícios. | Marcadores próprios abrem a confirmação A06. Moradias podem ser lidas por `Evolucao.resumoMoradias`. A apresentação visual fica sob coordenação da Issue #51. |

A wiki oficial do MineColonies descreve [fundação](https://minecolonies.com/wiki/tutorials/getting-started/), [moradia](https://minecolonies.com/wiki/buildings/residence/), [sede](https://minecolonies.com/wiki/buildings/townhall/), [construtor](https://minecolonies.com/wiki/buildings/builder/), [armazém](https://minecolonies.com/wiki/buildings/warehouse/) e [transportador](https://minecolonies.com/wiki/buildings/deliveryman/). O REINOS adota a leitura de moradias feitas com blocos vanilla, profissão integrada à rotina racial e entregas lastreadas pelos inventários. A construção inicial do jogador serve de ponto de partida. A wiki também detalha [alimentação individual](https://minecolonies.com/wiki/needs/food/) e [pedidos de materiais](https://minecolonies.com/wiki/systems/request/). Para o REINOS, a prioridade é tornar visível o motivo de espera e usar a alimentação coletiva para reduzir o microgerenciamento.

## Benefícios por nível

Lenhador e armazém refletem regras vigentes. As demais linhas são propostas para homologação. Novas vagas dependem do limite populacional, de leitos válidos e do posto real. Os percentuais de obra reduzem a espera por etapa e preservam todos os materiais exigidos.

| Construção | Nível 1 | Nível 2 | Nível 3 | Nível 4 | Nível 5 |
| --- | --- | --- | --- | --- | --- |
| Sede | 2 postos ativos | 4 postos | 6 postos | 8 postos | 10 postos |
| Residência | Até 2 camas válidas vinculadas | 3 camas | 4 camas | 5 camas | 6 camas |
| Lenhador | Tempo base | Tempo de corte −5% | 10% | 15% | 20% |
| Armazém | Recipiente principal | 1 anexo | 2 anexos | 3 anexos | 4 anexos |
| Construtor | Tempo base | 5% menos espera por etapa | 10% | 15% | 20% |
| Agricultura | 1 zona cultivada | 2 zonas | 3 zonas | 4 zonas | 5 zonas |
| Mineração | 1 frente demarcada | 2 frentes | 3 frentes | 4 frentes | 5 frentes |

Os limites propostos valem para adesões e vínculos novos. A implantação exigiria uma política de transição que mantenha legadas as atribuições existentes. As zonas e frentes usam blocos reais, permitem alternar alvos enquanto outra área está bloqueada e preservam proteção, replantio e exaustão de minério. Com o armazém cheio, o trabalho aguarda capacidade ou mantém a carga em trânsito segundo a regra existente.

Agricultor e minerador já têm tarefas e podem receber postos próprios reaproveitando limites de área e rotas. Pescador precisa primeiro de uma regra de origem e balanço para o pescado, com atividade de pesca observável. Ferreiro precisa de insumos físicos, saída e recibo de transformação. Guarda já possui comportamento pelo sistema de NPCs e pode receber área de patrulha quando o posto estiver pronto. Um transportador futuro deve ter reserva de espaço, retirada com recibo, carga persistida e entrega idempotente. A chave da carga deve impedir que outro morador retire o mesmo lote enquanto a rota aguarda.

## Fluxo de entrada e limites

1. Sobreviva e construa um cômodo com cama inteira, piso, teto e porta transitável.
2. Use `/reino fundar`; um nome explícito continua aceito.
3. Use `/reino moradia` para consultar contagem e motivo de recusa. Camas num mesmo cômodo dão vagas individuais. Uma parede e uma porta podem definir outro cômodo.
4. Crie na bancada um marcador da construção e coloque-o no local desejado. A interação abre a confirmação A06. Os atris comuns continuam abrindo a seleção de construção.

A vistoria por cama usa a área territorial e as permissões já existentes. O componente visitável aceita desníveis de um bloco e tem limite de 256 células, com teto a até oito blocos. Ambientes maiores podem usar portas para delimitar alas. Escadas verticais, alçapões como único acesso e geometrias incomuns merecem homologação específica. A verificação de porta avalia a passagem no entorno imediato. Caminhos longos, terreno externo, ocupação concorrente de um leito ou acesso após mudanças no mundo ainda dependem da rotina. As regressões de carga medem os trabalhadores em bancada sintética.

## Contratos

- Marcador item `minecraft:lectern`. PDC `reinos:marcador_hut` do tipo string com um dos valores `sede`, `residencia`, `lenhador`, `armazem`, `construtor`. `custom_model_data.strings[0]` igual a `reinos:marcador_<tipo>`. O atril vanilla é o fallback visual. O tipo é gravado no bloco. A Hut conserva seu UUID e as permissões atuais.
- `Evolucao.resumoMoradias(reino)` retorna números de residências e camas, mapa de motivos enumerados e indicador de vistoria. A interface pode usar os dados sem interpretar mensagens de chat. Sem snapshot local ainda, a capacidade exibida é a última gravada.
- `ProgressoHut` segue fornecendo os benefícios e pré-requisitos da R0.5. A confirmação de ações continua no serviço da A06.

## Homologação descartável

Java 25, Paper 26.3 build 273. Os dados sintéticos ficam fora do Git. As sondas de moradias e marcadores passaram em dois boots cada. A moradia do teste nasce com um leito, aceita ampliação para dois na mesma residência e conserva o UUID do primeiro cidadão. O marcador preserva o tipo no bloco e no item recuperado. A suíte JUnit da integração teve 160 aprovações. A sonda da A06 teve 10 aprovações. A sonda #54 passou por reinício, repetição e duas interrupções induzidas com recuperação de depósito e retirada. Cobre anexo duplo, entradas inválidas, permissões, inventários cheios e conservação de materiais. A sonda de rota tritã aprovou retirada e reposição do piso, ida ao seco e volta à água. A sonda adicional de pedreira em cenário misto verificou proteção inicial e durante a tarefa, esgotamento, chunk descarregado e conservação com baú cheio. A atualização/rollback com Reinos e ReinosMundo passou em quatro boots de dados sintéticos, preservando seis cidadãos e 80 armas de fixture.

| Presentes | Tiques | TPS | MSPT médio | p95 (ms) | Heap pico (MiB) | Tentativas de rota | Colheitas / saldo | Toras / saldo | Minérios / saldo |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 240 | 19,91 | 5,29 | 10,02 | 525,43 | 3 | 1 / 1 | 0 / 0 | 0 / 0 |
| 10 | 240 | 19,83 | 8,96 | 22,45 | 541,27 | 77 | 2 / 2 | 6 / 6 | 2 / 2 |
| 50 | 1800 | 19,98 | 5,91 | 17,07 | 578,30 | 2339 | 26 / 26 | 27 / 27 | 9 / 9 |
| 100 | 240 | 18,32 | 37,21 | 97,84 | 579,84 | 902 | 4 / 4 | 51 / 51 | 17 / 17 |

Cenário de 1 morador com agricultura. Demais cenários com agricultura, corte, mineração, baú cheio e abertura de passagem durante o teste. Os saldos incluem material no estoque, carregado e reservado. Pico de até 4 rotas terrestres processadas por tique. Aos 50, houve 51 abandonos por rota no cenário com obstáculos. A medição de 1800 tiques usou o JAR final das duas frentes, SHA-256 `2e9780e70bf12c4214a5bb6129a883936fe6b4f78f0d4fbe05ac3f860d10e3cd`. As medições de 1, 10 e 100 usaram a primeira compilação conjunta no mesmo ambiente. O ensaio de 100 compartilhou máquina com outras sondas e teve p99 de 299,78 ms. Serve como avaliação de estresse, com degradação observada, e deve ser repetido em host dedicado antes de propor aumento de capacidade.

Para reproduzir, use `testes/paper/rodar-sonda.sh` com `moradias` ou `marcadores-huts` nas respectivas branches. Execute `rodar-carga-core.sh` com o JAR da integração e `PAPER_TEST_MISTO=true PAPER_TEST_BENEFICIOS_HUT=true PAPER_TEST_AMOSTRAS=1800` para o cenário de 50. O ensaio mede trabalho físico em bancada e desativa rotina completa, como faz o teste original. Para dimensionar um mundo vivo, falta medir carga com rotina ativa, domos, vizinhanças e clientes simultâneos.
