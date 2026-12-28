# A07: marcadores de construção

Piloto, desligado por padrão. Liga com `interface.marcadores-huts: true`.

Cada construção registrada ganha, em cima do próprio atril, um modelo que mostra a função e o nível. Só visual: registro, clique, custo e permissão continuam em `MenuHuts` e `HutsJogo`, que não mudaram.

| Função | Símbolo |
| --- | --- |
| Sede | Brasão com coroa |
| Residência | Casinha com janela acesa |
| Lenhador | Tora com machado |
| Armazém | Caixote, saco e barril |
| Construtor | Muro em obra e martelo |

| Nível | O que acrescenta |
| --- | --- |
| 1 | Travessa de madeira, um cravo |
| 2 | Cantoneiras e pontas de ferro, dois cravos |
| 3 | Travessa larga com uma flâmula de cada lado, três cravos |
| 4 | Passadeira de pano no tampo e latão, quatro cravos |
| 5 | Lanternas acesas nas pontas e ouro, cinco cravos |

O número de cravos é o nível, então não depende de cor. O símbolo não muda.

## Identificadores

* `reinos:huts/hut_<função>_<nível>`: os 25 marcadores.
* `reinos:huts/hut_<função>`: o nível 1, com o nome já reservado em [RENAISSANCE_HUTS.md](RENAISSANCE_HUTS.md).
* `reinos:placas/placa_<função>`: placas de profissão. Encaixam na moldura do jogo, sem sistema novo. Ainda não há como o jogador obter.

Para Miguel: a função vem de `Hut.Tipo` em minúsculas. Tipo novo sem modelo faz `PackTest` falhar. Há modelos de nível 1 prontos para agricultor, minerador, pescador, ferreiro, guarda e mercador, fora do pack.

## Encaixe com os marcadores fabricáveis (PR #61)

O item de Miguel é um `minecraft:lectern` com `custom_model_data.strings[0] = reinos:marcador_<função>`. O pack ganhou `assets/minecraft/items/lectern.json`, que lê essa marca e mostra o modelo certo. Nenhum código muda dos dois lados.

* Atril sem marca, e atril de quem não tem o pack, continua com o modelo do jogo.
* No inventário aparece o ícone de 16 × 16 sobre uma tabuinha. Na mão, o modelo 3D do nível 1.
* `MarcadoresHuts` é a classe das receitas, no PR #61. A daqui se chama `SimbolosHuts` e só desenha em cima do atril registrado. O cenário de teste é `simbolos-huts`.

## Arquivos

`arte/renaissance/A07/marcadores`: `marcadores.py` (formas), `gerar.py` (modelos, texturas, `.bbmodel`, ícones, conferência), `previa.py`. Depois, `python scripts/marcadores_a07.py --aplicar`, sempre por último. O mesmo conteúdo gera o mesmo pack.

| Pack | Antes | Depois |
| --- | --- | --- |
| Arquivos | 3.226 | 3.344 |
| Tamanho | 3.533.643 bytes | 3.643.268 bytes |
| SHA-1 | `ad5eeef6f2fe4cf48cd147302168c3e7d9abcce0` | `ea7bdd338f8dce829e5fa591e6f28c302df7a83d` |

Os 3.226 arquivos antigos continuam iguais, byte a byte. O servidor usa o pack preso ao commit da release, então o merge não afeta quem joga.

## Custo e proteção

* Um `ItemDisplay` por construção em área carregada, conferido a cada dois segundos. Não fica gravado no mundo.
* Só aparece se o cliente recebe o pack deste JAR. Senão, fica o atril comum.
* Some quando o atril é quebrado, a construção é apagada ou a chave é desligada.

## Verificado

| Verificação | Resultado |
| --- | --- |
| Geometria e UV das 42 peças | sem erro, até 57 cubos cada, nenhuma face coincidente |
| JUnit | 155, sem falhas |
| Cenários em Paper 26.3 | 17 de 17. `simbolos-huts` tem 7 conferências, com reinício |

Orientação e escala conferidas por renderização: quatro lados do atril e interface de 1 a 4 (`marcadores-orientacao.png`, `marcadores-escala.png`).

**Não verificado:** cliente Minecraft. As imagens em `arte/renaissance/A07/previas` são renderizações. No jogo, conferir o lado da frente, a luz dentro do atril, a mão e a moldura.

**Limite:** o símbolo ocupa o bloco acima do atril. Do nível 3 em diante, a travessa passa seis pixels para cada lado. Com bloco sólido nesses lugares, parte do modelo fica escondida.
