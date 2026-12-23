# REINOS · Colônia — candidato Fase 1A (postos)

Base: lipefp/Reinos / felipe/subir-srv / 698ccc89b4646079db4e84c33e366df8e5cad62c, descendente da main de ZogaP/Reinos. A build anterior foi publicada como srv-698ccc8; não voltar para main 123 commits atrás. Preservar ReinosMundo, resource pack, mundos e dados.

## Objetivo
Huts inspirados em sistemas de colônia: construir livremente, colocar blocos de posto em construções, contratar cidadãos e delimitar o trabalho. O castelo, casas, estoques e estruturas existentes não são apagados. Um módulo no plugin principal.

Este piloto opt-in NÃO é a fase 1 completa do PDF: comandos registram e ajustam áreas, clique no bloco abre prancheta para contratar/demitir. Usa profissões e estoque existentes. Paço, Armazém, Construtor, Cetro com itens marcados, partículas, migração automática e postos aquáticos ficam para etapas seguintes. Não gera esquemáticos automaticamente nem teleporta NPCs. As proteções do piloto atingem tarefas do módulo Trabalho e a geração de FazendaCidadao; outros módulos, como construção solicitada e produção abstrata, conservam suas regras.

## Teste em cópia
1. Backup dos mundos e plugins/Reinos. Compile com Java 25 e Paper 26.3 (mvn test e package sem -DskipTests). Não instalar enquanto houver falhas.
2. Em config.yml, habilite colonia.ativa: true (bloco colonia, campo ativa). Reinicie a cópia. Como soberano, /colonia ativar. Habilitar globalmente não muda reinos sem opt-in.
3. Postos desativam hortas e currais automáticos de FazendaCidadao apenas no reino piloto. Os existentes não são quebrados. Cidadão sem vaga não executa coleta física de Trabalho.
4. Coloque o bloco vanilla, aponte para ele e use /colonia posto <id> <tipo>. Não pode sobrepor outro posto nem sair do território.
5. Clique no bloco para abrir prancheta e contratar um cidadão compatível. /colonia cidadaos mostra índices e nomes. /colonia contratar <id> <indice> e /colonia demitir <id> são alternativas.
6. /colonia canto marca sua posição; vá ao segundo canto e use /colonia area <id> ou /colonia proibida <id>. /colonia liberar <id> remove zona proibida. A área do posto precisa conter o bloco, respeita tamanho máximo e inclui 8 blocos acima do Y maior.
7. /colonia remover <id> retira só o registro. /colonia desativar retoma comportamento antigo (inclusive fazendas se habilitadas). Não apagar colonia.yml.
8. Pá e picareta deixam de interceptar cliques direitos para escavação. Graveto e /escavar continuam se utilidades.escavar=true.

| Tipo | Bloco | Área padrão | Nível |
|---|---|---|---|
| lenhador | mesa de arco e flecha | 32x32 | 1 |
| fazenda | composteira | 16x16 | 1 |
| coleta | barril | 24x24 | 1 |
| pedreira | cortador de pedras | 16x16, profundidade 24 | 2 |
| caca | defumador | 48x48 | 2 |
| forja | mesa de ferraria | 9x9 | 3 |

## Aceite antes de distribuir
- Reino opt-in e outros reinos sem opt-in; só soberano registra e contrata.
- Contratar/demitir e reiniciar: índices persistem, sem vaga dupla, postos ausentes param, mudança de profissão verificada.
- Árvore natural dentro; troncos colocados, árvores proibidas e troncos fora da caixa não cortados.
- Hortas privadas/proibidas intactas, produção autorizada dentro do posto. Os currais existentes permanecem.
- Pedreira: não remover blocos do jogador, chunk descarregado, profundidade, desempenho. Caça: presa fora da área -> cancelar; animais nomeados e de curral protegidos pelos filtros existentes.
- Forja: somente bloco cadastrado. Remover zona/demitir/remover registro invalida tarefa anterior.
- Menu: recusar arrastar, shift-click e usuário sem soberania; não entregar itens.
- Testar casa, combate, /reino reunir sem reino, escavação, salvamento, rollback.
- Comparar limites com PDF e revisar pendências com Miguel.

## Próximos commits
1B: kit de blocos com PDC, Paço, Cetro, partículas, validar casa, recorte automático, migração roça/pedreira, proteger mutações de outros módulos; integrar convocação sem JAR independente.
2: Armazém e Almoxarife; transporte sem duplicação.
3: construtor existente com pedidos exatos por item e níveis 1–3.
4: níveis 4–5, estilos raciais, modelos próprios e progressão.
Balanceamento e Tritões dependem da aprovação do Miguel.

## Validação desta entrega
Teste puro de geometria e checagem de aplicação do patch na base capturada. Classes alteradas passaram por compilação parcial em Java 21 contra cópias das APIs/JAR, usando assinaturas auxiliares para dependências ausentes e cabeçalhos de classe adaptados só para checagem local. Isso não substitui compilação Maven/Java 25/Paper nem teste no jogo. Não houve geração de JAR final ou instalação.
