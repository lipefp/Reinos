# A07: decoração

Trinta peças novas para o ReinosMundo. Piloto, sem receita: por enquanto só um administrador entrega, com `/mundo dar`.

| Coleção | Peças |
| --- | --- |
| Placas de estabelecimento | Taverna, padaria, biblioteca, estábulo, correio, botica, ferraria, mercado. Penduram embaixo de um bloco e têm os dois lados |
| Caixotes | Simples, reforçado, de maçãs, de peixes. Só enfeite, não guardam item |
| Bandeiras e brasões | Humanos, orcs, elfos, anões, tritões, vampiros, kitsunes, fadas, licantropos |

Cada peça é um móvel comum do Mundo: colocar, girar e desmontar usam o código que já existe. Nenhuma classe mudou. As outras 11 raças entram com uma linha cada em `gerar.py`.

As placas de **profissão** são outra coleção e estão no PR dos marcadores.

## Arquivos

`arte/renaissance/A07/decoracao/gerar.py` faz modelos, texturas, `.bbmodel` e ícones de 16 × 16. `python scripts/decoracao_a07.py --aplicar` grava no catálogo e no pack. Só acrescenta, e o mesmo conteúdo gera os mesmos arquivos.

| Pack do Mundo | Antes | Depois |
| --- | --- | --- |
| Arquivos | 777 | 987 |
| Tamanho | 446.012 bytes | 565.302 bytes |
| SHA-1 | `cce15f831352f14ab613a1f4ab0893a4d4d8d48e` | `c2db7a13b1ed3f7992a5e903fb96033dc5ec9951` |

**Na instalação, a `url` e o `sha1` do pack do Mundo também mudam.** Até aqui só os do Reinos mudavam.

Ao voltar para uma versão anterior, peça já colocada fica sem modelo até alguém desmontar. Mundo e itens continuam.

## Decidir com Miguel e Felipe

1. Receitas. Sugestão: tábuas e uma tintura para bandeira e brasão, tábuas e corrente para placa.
2. Bandeira com a cor do **reino**, e não só da raça. Precisa de dado novo no reino.

**Sem o pack do Mundo**, a peça aparece como o cubo roxo e preto, como já acontece com todo móvel do Mundo. O nome no inventário continua legível.

`previas/decoracao-orientacao.png` mostra as quatro orientações e o ícone nas escalas 1 a 4. O teste em Paper coloca as 30 peças, uma em cada direção, e confere de novo depois do reinício.

**Não verificado:** cliente Minecraft. A prancha em `arte/renaissance/A07/previas/decoracao.png` é renderização.
