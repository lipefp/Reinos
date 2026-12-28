# Renaissance A06: interface do jogador

Segue a [identidade Vanilla+](RENAISSANCE_IDENTIDADE.md). Pranchas em `arte/renaissance-a06/pranchas`. Escopo e divisão com Miguel na [Issue #51](https://github.com/ZogaP/Reinos/issues/51).

## Piloto: consulta das Huts

`/reino hut painel`, ligado por `interface.painel-huts` (padrão `false`).

| Tela | Conteúdo |
| --- | --- |
| Construções | Nível, população, tesouro e total. Filtro por tipo, 27 por página, situação de cada uma |
| Detalhe | Benefício de agora e do próximo nível, nível exigido do reino, custo e saldo, o que falta, equipe, situação e atril. No Armazém, espaços livres, baús ao alcance e anexos |

* Só lê. Registrar, vincular, melhorar e apagar continuam no atril.
* Benefícios, requisitos, custo e capacidade vêm de `HutsJogo.progresso` (R0.5, PR #53). O painel não repete nenhuma conta. Tipo sem ganho definido mostra "Sem ganho por nível ainda".
* `MenuHuts` não mudou.
* "População" é a quantidade de vagas do nível. A dica mostra quantos cidadãos estão na vila.

## Arte e resource pack

`scripts/interface_a06.py` põe 45 ícones e o fundo da lista no pack. `--saida` cria um candidato e `--aplicar` grava no arquivo do projeto. Os 3.090 arquivos atuais ficam como estão, menos `font/gui.json`, que ganha o glifo `U+E008`.

Aplicado em 28/12/2026, com autorização de Felipe. SHA-1 do pack: `ad5eeef6f2fe4cf48cd147302168c3e7d9abcce0`. O script pode rodar de novo: o resultado é o mesmo arquivo.

O plugin escolhe sozinho. Se o cliente recebe o pack do próprio JAR e a arte está nele, mostra os ícones novos. Se não, mostra itens do jogo e o fundo antigo. Nenhum caso exige mod.

Ao aplicar, o SHA-1 do pack muda. `pack.url` e `pack.sha1` do servidor precisam apontar para o mesmo commit, senão os jogadores não entram.

Arquivos de produção: `PainelHuts.java`, `ResumoHuts.java`, duas linhas de registro e um campo em `ReinosPlugin`, uma linha em `HutsJogo.comando` e a chave em `config.yml`.

## Proteções

1. O slot tem só cópia de exibição. Todo clique e arraste é cancelado, inclusive no inventário de baixo.
2. Cada tela aceita uma ação. Cliques repetidos no mesmo tique são ignorados.
3. A ação roda no tique seguinte e confere tela aberta, reino e chave ligada.
4. O detalhe busca a construção de novo a cada abertura.
5. Quando o plugin desliga, as telas são fechadas.

## Próximas telas

Painel do reino, cidadãos, estoque, diplomacia e economia estão só em conceito. Cidadãos depende das regras de Miguel. O painel do reino mexe em `Comandos`, em uso no PR #50.

## Autorizações e histórico (preparação)

Pranchas `08-autorizacoes` e `11-historico`, com os ícones `chave`, `entrada` e `saida`. São desenho: não há comando, dado ou permissão nova. Para ligar as telas, o serviço de estoque precisará oferecer:

| Leitura | Campos |
| --- | --- |
| Regra do reino | regra atual, autorizados por UUID, limite |
| Movimentações, por página | hora, autor (jogador ou cidadão), item exato, quantidade, entrada ou saída, depósito |

O registro deve ser gravado junto da baixa. Se a tela montar o histórico por conta própria, ele vai divergir do saldo.

## A07: cidadãos e residências

Duas telas novas no painel de construções, atrás da mesma chave (`interface.painel-huts`, desligada). Só consulta: não vinculam, não cobram e não movem ninguém.

| Tela | Como chegar | O que mostra | De onde lê |
| --- | --- | --- | --- |
| Cidadãos | Ícone de população | Nome, ofício e posto de quem está na vila. Clicar em quem tem posto abre a construção | `Vida`, `RegistroHuts` |
| Residências | Cidadãos, ou o detalhe de uma residência | Camas prontas, moradores, limite do nível, cada motivo de recusa com o conserto | `Evolucao.resumoMoradias` do PR #62 |

O detalhe da construção passou a mostrar o nome dos trabalhadores no lugar do número. Quem está longe continua como "Cidadão #n", porque o nome fica no morador e não no cadastro.

Depende do PR #62. Entra depois dele.
