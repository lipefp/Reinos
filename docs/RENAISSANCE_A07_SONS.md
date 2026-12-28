# A07: sons

34 arquivos feitos por síntese em `arte/renaissance/A07/sons/gerar.py`, sem gravação nem amostra de terceiros. Desligado por padrão em `interface.sons.ativo`.

| Som | Quando toca | Controle no Minecraft |
| --- | --- | --- |
| Lenhador, fazendeiro, coletor, minerador, ferreiro, caçador | Durante a tarefa do cidadão, no lugar do som repetido do jogo | Criaturas Amigáveis |
| Pescador, construtor, mercador, guarda | Prontos no pack; ainda não há tarefa que os use | Criaturas Amigáveis |
| Registro e melhoria | Construção nova ou que subiu de nível | Blocos |
| Alerta | Ataque à vila, alarme e entrada em território inimigo | Criaturas Hostis |
| Clique | Botões do painel de construções | Volume geral |

Cada profissão tem três variantes e o cliente sorteia. Todos têm legenda.

## Frequência e volume

| Limite | Padrão |
| --- | --- |
| Mesmo cidadão | 3 s |
| Trabalho, por jogador | 0,9 s |
| Alerta, por jogador | 45 s |
| Alcance | 16 blocos |

O alerta ficou mais grave, com entrada lenta e pico de −17 dB, contra −11 dB da primeira amostra. Volume 0 desliga um tipo sem desligar os outros.

Quem recusou o pack ouve o som do jogo, com os mesmos limites. Com a chave desligada, tudo soa como antes.

## Pack

`python scripts/sons_a07.py --aplicar` acrescenta 39 arquivos em `assets/reinos_sons`, com 211 KB de áudio. Nada que existe muda. Conflito no zip se resolve rodando os scripts de novo.

**Não verificado:** como soa num cliente, com vários cidadãos trabalhando.
