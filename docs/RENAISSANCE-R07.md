# Renaissance R0.7 — Sociedade Viva

Base de preparação da integração: `2a076bccddd8feb9d7af48299b9e98f40506fd5b`, main do REINOS em 28/12/2026. Os PRs são independentes para revisão, com a exceção explícita da extensão de moradias sobre o #62. O conjunto foi montado em árvore descartável.

## Integração A07

- #59 tem o contrato de símbolo `reinos:huts/hut_<tipo>_<nível>` e seu próprio controle de `ItemDisplay`. O #61 mantém `reinos:marcador_hut` como PDC do item e bloco, `custom_model_data.strings[0]` como `reinos:marcador_<tipo>` e `minecraft:lectern` como bloco de fallback. As receitas entram pelo livro vanilla e dispensam atril e estante.
- O merge de teste entre #59 e #61 exigiu conciliar `ReinosPlugin.onDisable`. Preserve tanto `simbolosHuts.limpar()` quanto `MarcadoresHuts.removerReceitas()` e os dois registros independentes no enable. Ambos os casos `simbolos-huts` e `marcadores-huts` continuam em `rodar-sonda.sh`. Preserve os arquivos do pack e mantenha `interface.marcadores-huts` desligado por padrão.
- #60 contém assets de referência, sem ativação no jogo. Os modelos de equipamentos de aprendiz, oficial e mestre usam respectivamente `reinos:insignia_aprendiz`, `reinos:insignia_oficial` e `reinos:insignia_mestre`. A profissão continua definida pela skin e pelo estado de gameplay. Reserve as chaves `aprendiz`, `oficial`, `mestre` para a futura graduação. Exponha o enum à interface com fallback sem insígnia. Use a camada visual do corpo existente e evite nova entidade por cidadão. Guardas têm peitoral próprio.
- A experiência pode ser contabilizada por cidadão e por profissão em chave versionada. Conceda avanço em ação real concluída, com identificador do recibo quando houver entrega. Repetir o mesmo recibo, simular produção offline ou trocar de posto deve preservar o saldo de experiência. Graduação é inicialmente visual; limiares e benefícios precisam de calibração.

| Posto futuro | Reaproveitamento | Requisito antes de habilitar |
| --- | --- | --- |
| Agricultor | `FAZENDEIRO`, canteiros, replantio e carga existente | Vincular área e equipe sem retirar os direitos dos antigos. Usar solo, sementes e colheitas reais. |
| Minerador | `MINERADOR`, pedreira, proteção e entrega física | Restringir a propriedade da frente de trabalho e garantir esgotamento, retomada e exclusão de bloco colocado. |
| Ferreiro | `FERREIRO`, alvo de forja e rota | O comportamento legado concede ferro ocasionalmente em `Trabalho.FORJA`. Antes de ampliar ou premiar o posto, trocar por transformação que retire insumos físicos, produza lote rastreável e permita retomada idempotente. |
| Pescador | Arte do #60 e posto visual do #59 | Definir origem da captura, área, ferramenta e saldo. A roupa pode ficar disponível quando existir um ofício validado. |

O primeiro benefício novo é do Construtor. Uma vistoria física concluída pela equipe atribuída reduz o intervalo seguinte de 100 até 80 tiques em cinco níveis. O Anexo e a Madeira da R0.5 continuam segundo os contratos vigentes. Outros benefícios seguem em PR por tipo de Hut depois dos testes de renovação de vínculo e limites legados.

## Carga e motivos de abandono

Paper 26.3-273 e Java 25. A opção `PAPER_TEST_ROTINA_COMPLETA=true` percorre 24 mil tiques de relógio do mundo nas amostras. Mantém a rotina do plugin, avança o relógio a cada tique e exige as fases CASA, TRABALHO, PAUSA e LAZER. Os períodos absolutos de navegação e execução continuam medidos em tempo real. A sonda industrial não contém residência para todos os trabalhadores. Para sono real e recuperação do leito use a sonda residencial.

| Cidadãos | Tiques | TPS | MSPT médio | p95 ms | p99 ms | Pico heap MiB | Rotas | Sem rota | Fim do expediente |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 50 | 2400 | 19,99 | 5,17 | 12,24 | 25,61 | 613,89 | 2582 | 36 | 75 |
| 100 | 1200 | 19,98 | 10,69 | 22,88 | 52,17 | 613,51 | 3059 | 0 | 181 |

Carga mista, estoque cheio e abertura de passagem na metade, com JFR. Os saldos incluíram itens físicos, virtuais, em trânsito e reservados. Em 50 moradores fecharam 7 replantios, 27 madeiras e 9 minérios. Em 100 fecharam 4, 39 e 15. O pico permaneceu em quatro pedidos terrestres processados por tique. O zero de `SEM_ROTA` em 100 não representa correção: a janela de expediente é mais curta nesse ensaio comprimido e houve 181 encerramentos de expediente.

`Trabalho` marca caminho travado após mais de 10 segundos sem deslocamento ou 15 segundos sem aproximação líquida em área própria, 20 em área externa. Para humanoides terrestres há uma tentativa extra antes de abandonar, seguida de espera de oito segundos para o alvo. Um pedido de pathfinding pode tentar até três aproximações. Sair do expediente tem motivo próprio. O ensaio observou os dois desfechos separadamente.

O JFR registrou 1123 amostras da thread principal com 50 trabalhadores e 1301 com 100. Em amostras inclusivas e sobrepostas apareceram pilhas da simulação do Paper em 665/721, pathfinding em 133/210, `Trabalho` em 109/170 e `Rotina` em 23/53. O perfil inclui inicialização e desligamento. O caminho crítico observado envolve IA e navegação, incluindo busca de POI, `Brain`, `PathTypeCache` e cálculo de vizinhos. Esses números orientam o próximo ensaio e não isolam uma causa única. Antes de recomendar 100 cidadãos, repita com as mesmas janelas de dia, habitações completas, carga visual A07 no cliente e um mundo de homologação representativo.

Reprodução: use `rodar-carga-core.sh` com `PAPER_TEST_ROTINA_COMPLETA=true PAPER_TEST_MISTO=true PAPER_TEST_BENEFICIOS_HUT=true`, amostras 2400 ou 1200 e os argumentos `true true true`. O parâmetro de rotina fica desligado por padrão para as regressões anteriores.

## Roteiro de homologação da integração

Árvore descartável, Java 25, Paper 26.3-273. Compilação conjunta com #59, #60, #61, #62, leitos e Construtor. JUnit 163/163. As sondas do A07 aprovaram ativação pelo pack correto, persistência do tipo de marcador, descarte do símbolo no desligamento e troca do modelo de nível no mesmo display.

`rodar-atualizacao.sh` aprovou quatro boots da R0.5 + A06 para a candidata e de volta, com ReinosMundo carregado. A vila de fixture reproduz inventário em barril, item nomeado, depósito legado, morador contratado, lenhador de nível 3, tesouro e progresso de jogador. Preservou seis UUIDs, 80 variantes de armas, e o custo real da melhoria de um armazém. A reconstrução da cama sem a seção YAML é validada à parte com a sonda residencial. O cenário usa dados sintéticos com a estrutura da versão anterior. Não houve acesso a backup privado de produção.

Antes de integrar, revise #61 e #59 conjuntamente com cliente e pack, aplique a conciliação de desligamento descrita acima e integre #62 antes de retargetar o PR de leitos. Depois, valide o fluxo completo de trabalho e descanso em vila mais antiga, inclusive subida da escada pelo caminho do NPC e declives. O perfil de desempenho orienta melhoria de rotas e de IA em PR dedicado.
