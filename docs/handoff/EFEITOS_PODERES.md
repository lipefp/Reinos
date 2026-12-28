# Efeitos dos poderes: handoff da etapa 1

- **Data:** 28/12/2026
- **Responsável:** frente de Felipe, sessão Claude
- **Branch:** `feat/efeitos-poderes`, empilhada sobre `feat/painel-poderes` (PR 41)
- **Situação:** quatro efeitos prontos para Felipe ver: Sopro de Fogo (Draconiano), Investida, Grito provocador e Escudo de ferro (Guerreiro). Sem merge e sem instalação no servidor.

## O que mudou

Só partículas e sons. Dano, alcance, duração e recarga continuam em `Poderes` e `Habilidades`, sem alteração.

| Parte | Onde |
|---|---|
| Efeitos e sons | `servico/EfeitosPoderes.java` |
| Formas (cone, anel, corte) | `regras/FormasEfeito.java`, com testes |

Regras do estilo: forma e direção em vez de nuvem solta; o desenho mostra o alcance real; o que nasce em volta do jogador fica abaixo dos olhos; a animação para se a pessoa sair, morrer ou trocar de mundo. Só partículas e sons do próprio Minecraft, sem mudar o pack. Os três escudos são `ItemDisplay` não persistentes, retirados no fim e em `limpar()`.

## Verificado

- 149 de 149 testes no Windows.
- Cliente 26.3 com Paper descartável: os quatro efeitos vistos de fora (boneco) e por quem usa (poderes de verdade, disparados pelo console).
- Dano no husk: Sopro 20 → 16,1; Investida 20 → 14,1.
- Escudos: 3 durante o efeito, nenhum depois, nem ao trocar de mundo ou ao desligar o servidor no meio.

**Não verificado:** os sons não foram ouvidos (só tocados sem erro), vários jogadores ao mesmo tempo, terreno inclinado (o anel do grito fica na altura dos pés) e teclas reais.

## Próximo passo

1. OK de Felipe no estilo e nos sons.
2. Os outros 18 poderes raciais ativos, hoje todos sem som, e as outras 45 habilidades.
