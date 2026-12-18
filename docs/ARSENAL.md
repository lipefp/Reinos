# Arsenal racial em Vanilla+ 3D

As armas raciais são modelos 3D em blocos (cuboides), no estilo das pranchas *Forjas e Bosques*, *Sombras e Guerra* e *Almas e Elementos*. As pranchas são conceito: a geometria e as texturas daqui são próprias, geradas por `scripts/armas_3d.py`.

## O que existe

| Raça | Tier 1 | Tier 2 | Tier 3 |
|---|---|---|---|
| Humano | espada simples | guarda de ouro com safira, canal azul | guarda alada, lâmina larga com faixa de ouro e safira |
| Anão | martelo de ferro | cabeça rúnica azul, cabo com faixas | cabeça maior com moldura de ouro e runas turquesa |
| Gnomo | picareta de ferro | cabeça de cristal azul, cristais no topo | ametista com gema e cacho de cristais |
| Goblin | faca dentada | cutelo enferrujado com furo | estripadora com fio tóxico que brilha e argola |
| Elfo | arco de madeira com folhas | arco de mithril com gemas | arco ancestral claro com cipós e gema |
| Elfo sombrio | adaga de obsidiana lascada | lâmina com canal roxo e guarda | presa com cristais roxos e guarda com chifres |
| Fada | varinha com estrela | cetro de flor com folhas | cajado de ouro com gema e asas de borboleta |
| Orc | machado de uma lâmina com dentes | machado duplo de ferro negro | devastador vermelho com ouro e rubi |
| Meio-gigante | clava de tronco com cintas | malho de granito com rebites | pilar dos titãs com runa espiral e cipó |
| Draconiano | cimitarra de escama | alabarda com rachaduras de magma | lâmina de fogo com guarda de asas |
| Morto-vivo | foice de madeira e ferro velho | caveira e lâmina de osso | olhos e lâmina turquesa que brilham |
| Tritão | arpão com coral | lança de jade com guarda | tridente dourado com pontas de jade |
| Licantropo | manopla de couro e ferro, 3 garras | manopla azul com lua | prata com gema e 4 garras |
| Vampiro | adaga de prata | espada de sangue com ganchos e rubi | lâmina escura com fio aceso e ganchos duplos |
| Múmia | gancho de arenito | ouro e lápis | ouro, turquesa e escaravelho alado |

As 5 raças do guia de 20 (Saci, Anansi, Kitsune, Valhalla, Arbóreo) também têm os três tiers em blocos, com desenho mais simples. Ainda não há prancha delas.

Cada arma tem:

- modelo da mão em `models/item/armas/<raça>_<tier>.json` (8 a 44 blocos), com textura de ladrilhos de material em `textures/item/armas/<raça>_<tier>.png`;
- ícone do inventário 32x32 em `textures/item/armas/<raça>_<tier>_gui.png`, tirado do próprio modelo;
- definição em `items/armas/<raça>_<tier>.json`: no inventário (`gui`) usa o ícone; na mão, no chão e na moldura usa o modelo 3D.

Os identificadores não mudaram (`reinos:armas/humano_1` etc.). Os estágios 1–4 do plugin continuam mapeados nos modelos 1–3 (`ArmasRaciais`, `modeloTier`).

## Animações

- **Arco do elfo:** a definição do item segue o arco do jogo (`using_item` + `use_duration`, limites 0,65 e 0,9): parado e três estados de puxada (`_puxando_0..2`), com a corda recuando e a flecha encaixada. Os quatro estados usam a mesma escala, para o arco não mudar de tamanho ao puxar. Mudança no Java: o arco passou a receber `item_model` como as outras armas (uma linha em `ArmasRaciais`).
- **Tridente do tritão:** ao carregar o arremesso usa `<tritao>_<tier>_carregando`, com a ponta virada para a frente em terceira pessoa. O tridente lançado é desenhado pelo próprio jogo (entidade), que não usa o modelo do item: em voo aparece o tridente comum.
- **Varinha da fada:** o item é `BLAZE_ROD`, que o jogo não marca como "em uso"; não há estado de uso para animar pelo pack. O efeito da habilidade continua no plugin.

## Editar

- Gerar de novo: `python3 scripts/armas_3d.py` (todas) ou `--racas humano,orc`; `--previa arquivo.png` desenha as armas em 3D.
- Conferir de todos os lados: `python3 scripts/render_modelos.py --todas --saida /tmp/armas.png` (ou só algumas: `armas/draconiano_1 armas/humano_3`). A folha mostra frente, 3/4, lado, trás, costas, cima, de baixo e as posições de inventário, primeira pessoa, terceira pessoa e chão. Arma que some de lado ou de cima está chata.
- Volume: `volume()` em `armas_3d.py` engrossa os desenhos antes de escalar. Lâminas ganham seção em losango (miolo na espessura toda, fio mais fino), cabos e pomos ficam mais grossos e incrustações continuam saltadas por cima do miolo. Os desenhos de `desenho()` continuam com espessura 1 nas lâminas; não engrosse à mão.
- Blockbench: *File › Open* no `.json` do modelo (formato Java Item Model). Ao salvar, copie a mudança de volta para `desenho()` em `scripts/armas_3d.py`; senão a próxima geração apaga o ajuste.
- `scripts/armas_pixel.py` e `armas_racas.py` ficam só como paleta; não rodam sem `--forcar`.

## Diferenças em relação ao catálogo

Os nomes das armas no plugin seguem o código atual, não o `catalogo.csv` do commit `4d055a1` (por exemplo, "Machado de Guerra do Clã" no lugar de "Machado de Guerra Serrilhado"). Nomes, dano, velocidade, alcance e passivas não foram alterados. O catálogo foi usado só para conferir as 45 famílias visuais.

## Verificado e pendente

Verificado aqui, sem cliente:

- todos os JSON do pack REINOS e do pack do Mundo carregam, e toda referência de modelo e textura existe (no pack ou no Minecraft 26.3);
- coordenadas dentro de −16..32, UV dentro de 0..16, rotação de 45°;
- as 45 armas do catálogo têm definição, modelo, textura e ícone; o arco tem os 3 estados e o tridente o modelo de carga;
- renders do modelo em 3D (não são capturas do jogo).

Pendente, precisa de servidor de teste e cliente 26.3:

- compilar e rodar os testes (`testar.py`): o repositório do Paper não está acessível desta máquina;
- conferir no jogo: inventário, barra, 1ª e 3ª pessoa, mão esquerda, chão, moldura, troca de tier;
- arco: parado, puxando e disparo; tridente: na mão, carregando e lançado;
- `light_emission` das gemas e runas: recurso recente, se o cliente não reconhecer, a peça só não brilha;
- conferir que passivas e regras de PvP não mudaram (nenhum número foi tocado).
