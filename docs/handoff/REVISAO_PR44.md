# Revisão do PR #44: efeitos de Draconiano e Guerreiro

Lido em `640ed85`, contra a main `2a076bc`. Revisão de código. Os efeitos ainda não foram vistos nem ouvidos num cliente.

**Parecer:** pode entrar depois de um ajuste pequeno e de um teste em jogo. Não há conflito com a main nem com os PRs da A07.

## O que confere

| Ponto | Resultado |
| --- | --- |
| Dano, alcance, duração e recarga | Iguais. O cone e o raio dos efeitos usam os mesmos números do acerto |
| Pack | Não muda. Só partículas e sons do jogo |
| Limpeza | Os escudos não são salvos no mundo e saem ao desligar o plugin |
| Saída, morte ou troca de mundo | A animação para sozinha |
| Desenho do código | Geometria separada em `FormasEfeito`, com teste próprio |

## Ajustar antes

**Escudo entrega quem está invisível.** Os três escudos giram mesmo com o jogador invisível; a verificação só existe nas lascas que vêm depois. Sugestão: em `escudo`, não criar os `ItemDisplay` se `quem.isInvisible()`.

## Conferir em jogo

1. **Volume.** Rugido do grito e escudo saem em 1,0, e o sopro repete o som do blaze a cada três quadros. Os sons da A07 ficam entre 0,4 e 0,8. Sugestão: começar em 0,7 e 0,3.
2. **Partículas.** O sopro manda perto de 24 por tique durante meio segundo, uma mensagem cada. Medir com três ou mais Draconianos juntos.
3. **Visão em primeira pessoa** com o escudo e a investida.
4. **Investida interrompida.** O corte ainda sai 8 tiques depois se o jogador morrer no meio. O dano já era assim.

## Ordem de integração

1. Ajuste do escudo no próprio #44.
2. Trazer a main para a branch e rodar o CI, que é mais novo que ela.
3. Entrar antes dos sons da A07. Os dois mexem em `ReinosPlugin`, em trechos diferentes.
4. Teste em jogo junto com a homologação da A07. Sem instalar sozinho.

As outras raças e classes ficam para a etapa 2, depois do OK visual destas quatro.
