# A07: arquivos repetidos entre os dois packs

Medido em `2a076bc` com `python scripts/auditar_packs.py`. A opção `--lista` mostra os 655 nomes. **Nada foi removido.**

| | Arquivos |
| --- | --- |
| Só no Reinos | 2.571 |
| Só no Mundo | 122 |
| Nos dois, iguais | 566 |
| Nos dois, diferentes | 89 |

Os 655 ocupam 242 KB dentro do zip do Reinos, cerca de 7% dele.

## Onde diferem

| Grupo | Repetidos | Diferentes |
| --- | --- | --- |
| Itens (`items`) | 234 | 13 |
| Móveis, modelo e textura | 66 | 54 |
| Partes do Rastejador de Cristal | 100 | 10 |
| Itens 3D, modelo e textura | 92 | 6 |
| Criaturas, modelo e textura | 20 | 4 |
| Texturas de partes | 15 | 1 |
| `pack.mcmeta` | 1 | 1 |
| Demais | 127 | 0 |

Quando diferem, a cópia do Reinos é a mais antiga: as melhorias dos móveis entraram só no pack do Mundo.

## O que acontece hoje

O ReinosMundo manda o pack dele depois do pack do Reinos e por cima. Quem aceita os dois vê sempre a versão do Mundo. A cópia só aparece para quem aceitou o do Reinos e ficou sem o do Mundo, por recusa ou falha no download. Para essa pessoa, ela é o que evita o cubo roxo e preto.

Nenhum arquivo próprio do Reinos cita um dos repetidos. Retirar não quebra modelo do Reinos.

## Proposta

1. **Não podem sair:** `pack.mcmeta`, `assets/minecraft/atlases` e `assets/minecraft/blockstates`. Cada pack precisa dos seus.
2. **Agora:** deixar como está. São 242 KB, baixados uma vez.
3. **Se quiser unir depois:** atualizar as 88 cópias antigas é mais seguro que remover. O jogador sem o pack do Mundo passa a ver a arte certa, e o tamanho quase não muda.
4. **Remover** só vale se o pack do Mundo virar obrigatório.

## Teste antes de qualquer mudança

Montar um pack candidato e entrar com um cliente em cada situação:

| Situação | Esperado |
| --- | --- |
| Aceita os dois | Igual a hoje |
| Aceita o Reinos, recusa o Mundo | Hoje: arte antiga. Atualizando: arte nova. Removendo: cubo roxo e preto |
| Recusa os dois | Itens do jogo |
| Sai e entra de novo com os dois em cache | Igual à primeira entrada |
| Troca do pack com o jogador conectado | Sem peça sem textura |

Em cada uma, conferir um móvel, o Rastejador de Cristal, um bloco racial, uma planta e um item na mão. **Nenhum desses testes foi feito ainda**; dependem de cliente real.
