# A07: auditoria e pilotos de cidadãos

28/12/2026. Base `2a076bc`. Os marcadores de construção estão em outro PR. Nada daqui entra no pack ou no servidor.

## Os dois packs

| Item | Reinos | Mundo |
| --- | --- | --- |
| Arquivos | 3.226 | 777 |
| Tamanho | 3,53 MB | 446 KB |
| Referência a modelo ou textura que não existe | nenhuma | nenhuma |
| Sons próprios | nenhum | nenhum |

O pack do Reinos traz: 48 peças de `/visual`, 60 armas raciais, 45 ícones de interface, 20 pets, 20 ícones de raça, 15 acessórios, 236 skins e 1.120 roupas de ofício.

Pontos encontrados:

1. **Cópia do Mundo dentro do Reinos.** 655 arquivos aparecem nos dois packs. Análise e proposta em [RENAISSANCE_A07_PACKS.md](RENAISSANCE_A07_PACKS.md).
2. **Marcadores da A01** quase iguais entre si por fora. Refeitos na A07.
3. **Frasco e balde de sangue** usam a mesma textura.
4. Nenhum identificador antigo precisa mudar.

## Cidadãos: skin individual funciona

O corpo do cidadão é um `Mannequin`, e o plugin já escolhe a textura pelo pack (`Corpos.perfilTextura`). Não precisa de assinatura da Mojang nem de trocar o sistema de NPCs. Só a skin que o **jogador** veste depende de assinatura.

| Parte | Situação |
| --- | --- |
| Raça, rosto e cabelo | 20 raças, homem e mulher, 4 variações. Coerentes entre si, sem motivo para refazer |
| Comum, lenhador, fazendeiro, minerador, caçador, ferreiro, coletor, mercador | No jogo |
| Guarda | No jogo, com farda e escudo por raça |
| Construtor, armazenista | Roupa e chapéu prontos desde a A02 e a A03. O ofício não existe no código |
| Pescador | **Roupa nova na A07.** O ofício não existe no código |
| Experiência | Não existe no código. **Sinais novos na A07** |

### Quanto custa cada caminho

| Caminho | Arquivos | Peso | Limite |
| --- | --- | --- | --- |
| Roupa pintada sobre a skin (atual) | 160 por ofício | cerca de 190 KB | Multiplica por raça. Três graduações em sete ofícios somariam 3.360 arquivos e 4 MB |
| Sinal como camada de equipamento (A07) | 3 no total | menos de 1 KB | Fica um pixel afastada do corpo. Não serve ao guarda, que já usa peitoral |
| Modelo montado com `ItemDisplay` | 6 ou mais entidades por cidadão | alto | Pesado no servidor e no cliente. Não recomendo |

Recomendação: ofício pela skin, graduação pela camada. Nenhum dos dois cria entidade nova.

Prova de conceito: `arte/renaissance/A07/cidadaos`, com prévia em `arte/renaissance/A07/previas/cidadaos.png`. A experiência aparece em roupa de trabalho, sem faixa no braço nem dragona:

| Graduação | Sinal |
| --- | --- |
| Aprendiz | Lenço claro no pescoço |
| Oficial | Lenço verde e bolsa de ferramentas no cinto |
| Mestre | Avental de couro com fivela e bolsos |

A silhueta muda em cada uma, então dá para distinguir sem depender da cor. Farda e escudo continuam só com a guarda.

## Interfaces

| Tela | Situação |
| --- | --- |
| Construções, detalhe e melhorias | No jogo, só consulta, desligadas (`interface.painel-huts`) |
| Painel, cidadãos, estoque, raças e classes, árvore, diplomacia, economia, histórico, permissões | Prancha da A06 |
| Residências, confirmação de ação sem volta | **Prancha nova na A07** (12 e 13) |

A confirmação já está programada em outro PR.

## Sons

Ficaram em um PR próprio, com variantes por profissão, volume e intervalo. A revisão do PR #44 está em [handoff/REVISAO_PR44.md](handoff/REVISAO_PR44.md).

## Bedrock

Pelo Geyser, o pack Java não vai para o jogador de Bedrock. Itens com `item_model`, `Mannequin` e `ItemDisplay` precisam de conversão e teste próprios. Nada foi testado. O jogo continua utilizável porque atril, baús e menus são do Minecraft.

## Próximas coleções

1. Sinais de experiência, quando Miguel tiver experiência por cidadão.
2. Pescador e construtor, quando os ofícios existirem.
