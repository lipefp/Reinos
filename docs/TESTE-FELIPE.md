# Roteiro de teste da branch `claude/visual-felipe`

Só em servidor de teste, nunca no dos amigos. Precisa de dois jogadores (ou uma segunda conta) para as partes de reino.

## Antes

1. `python testar.py --java <java 25> --libraries <servidor-teste>/libraries` passa sem erro.
2. `python compilar.py ...` gera o jar; instale com o REINOS Mundo, como manda `mundo/README.md`.
3. No jogo, `/reinos verificar`: tudo OK, inclusive "181 texturas de skin".

## Acessórios e skins

- [ ] `/origem` como anão: barba na frente do rosto, tranças com argolas, virada para a frente.
- [ ] Meio-gigante: faixa na testa, pedras na frente, coque no alto. Conferir com a escala 1,5 da raça.
- [ ] Morto-vivo: flecha atravessando de um lado ao outro, musgo e cogumelo em cima.
- [ ] Múmia: faixas soltas, uma sobre o olho, pontas atrás.
- [ ] Vampiro: gola alta atrás da cabeça, forro vermelho por dentro e borda vermelha vista de trás.
- [ ] Com capacete, o acessório vai para o inventário (igual às outras raças).
- [ ] Jogador que já era anão antes da atualização recebe a barba uma vez ao entrar; jogando fora, não volta.
- [ ] Aldeia de múmia e de vampiro: moradores com as skins novas; rei múmia de faraó, com as abas caindo nos ombros.
- [ ] Moradores das outras raças com o realce (mais sombra, cabelo saltado), sem nada fora do lugar.

## Proteção do território (jogador B sem ser do reino de A)

- [ ] B acende TNT fora da fronteira encostada no território de A: a explosão não quebra blocos de A.
- [ ] Creeper explode dentro do território: blocos ficam.
- [ ] A acende TNT dentro do próprio território: quebra normalmente.
- [ ] B tenta balde de lava e de água no território de A: recusado, com aviso.
- [ ] B tenta isqueiro no território de A: recusado. Fogo vindo de fora não queima casas de A.
- [ ] Pistão de B fora da fronteira não empurra bloco para dentro de A.
- [ ] B não gira moldura, não mexe em suporte de armadura, não fere vaca de A. Criatura do Mundo dentro do território continua caçável.
- [ ] Aliado de A consegue fazer tudo isso no território de A.

## Chat

- [ ] `/rc oi`: só membros do reino veem. `/ac oi`: reino e aliados veem.
- [ ] `/rc` sem texto: liga o modo; o que digitar vai só para o reino; `/rc` de novo desliga.

## Painel, ranking e Discord

- [ ] Painel aparece à direita: reino, nível, tesouro, cidadãos, suas coroas, "Você está em".
- [ ] Atravessar a fronteira muda "Você está em" (seu, aliado, guerra, trégua, terras livres).
- [ ] `/reino painel` desliga; sair e voltar ao servidor mantém desligado.
- [ ] `/reino ranking`, `/reino ranking populacao`, `/reino ranking riqueza` listam os reinos.
- [ ] Com `discord.webhook` preenchido e `/reinos recarregar` (ou reinício), uma declaração de guerra aparece no canal em até 5 s.

Anote o que falhar com print e a mensagem do console.

## Fase 3 (branch `felipe/fase3-mapa-defesa`)

- [ ] Soberano com 400+ coroas no tesouro: `/reino torre` desconta e dá o bloco "Torre de defesa".
- [ ] Colocar fora do território é recusado; dentro, a torre é registrada. `/reino torres` lista.
- [ ] Reino nível 1 não compra a segunda torre (limite = nível).
- [ ] Zumbi a até 16 blocos leva flechas; aliado e membro não são alvo.
- [ ] Jogador de reino em guerra com o dono vira alvo; sem guerra, não.
- [ ] Invasão de bárbaros (`/reinos raid`) contra o reino: as torres atiram nos saqueadores.
- [ ] Quebrar a torre (dono) a desfaz; o servidor reinicia e as torres continuam lá (`torres.yml`).
- [ ] Com BlueMap instalado: cada reino aparece como círculo no mapa web, com nome e nível; reinos de jogadores em dourado. Sem BlueMap, nada no console além do normal.

## Fase 4 (branch `felipe/fase4-cerco`, inclui a Fase 3)

- [ ] Sem guerra, `/reino cerco` é recusado. Em guerra e com 300+ no tesouro, desconta e dá o estandarte.
- [ ] Fincar fora do território inimigo, ou num reino sem guerra, é recusado.
- [ ] Fincado: anúncio para todos, barra vermelha para os dois reinos com o tempo.
- [ ] Atacante sai de perto (mais de 12 blocos) por 30 s: cerco abandonado.
- [ ] Defensor quebra o estandarte: cerco falha, anúncio, barra some.
- [ ] Atacante segura 5 min: leva 20% do tesouro do defensor; o mesmo reino não pode ser sitiado por 12 h.
- [ ] Com o Discord ligado, os anúncios do cerco aparecem no canal.
