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

## Mercado e casa (branch `felipe/mercado-e-casa`)

- [ ] `/reino casa`: depois de 5 s parado, vai para o centro do reino. Andar ou levar dano no meio cancela. Em combate, recusa. Recarga de 5 min.
- [ ] `/mercado vender 50` com uma pilha na mão: a pilha some da mão e aparece em `/mercado`.
- [ ] Outro jogador com 50+ coroas clica e compra: recebe o item; o vendedor recebe 48 (taxa de 5% vai para o tesouro do reino dele), mesmo offline.
- [ ] Sem coroas ou com inventário cheio, a compra é recusada e o item continua à venda.
- [ ] `/mercado minhas`: clicar retira a oferta de volta. Mais de 10 ofertas é recusado.
- [ ] Reiniciar o servidor: as ofertas continuam (`mercado.yml`). Não dá para tirar itens da vitrine arrastando ou com shift.

## Perfil e recompensas (branch `felipe/mercado-e-casa`)

- [ ] `/perfil`: mostra abates PvP, mortes, monstros, tempo jogado, vendas e recompensas. `/perfil <outro>` também.
- [ ] Matar um zumbi soma em monstros; morrer soma em mortes; vender no mercado soma em vendas.
- [ ] `/perfil top pvp` e `/perfil top tempo` listam os 10 primeiros.
- [ ] `/recompensa <jogador> 100`: desconta do autor, anuncia para todos, aparece em `/recompensa lista`.
- [ ] Alguém de outro reino mata o alvo: recebe as 100 coroas e há anúncio. Alguém do mesmo reino do alvo mata: não recebe e a recompensa continua.
- [ ] Reiniciar: estatísticas e recompensas continuam (`perfil.yml`).

## Correio e dicas (branch `felipe/mercado-e-casa`)

- [ ] `/carta <jogador> oi`: se ele está online, recebe aviso; se offline, lê ao entrar. `/cartas` lista, `/cartas limpar` apaga.
- [ ] A cada 10 min aparece uma dica no chat; `dicas.ativo: false` desliga.

## Fundos dos menus (branch `felipe/menus`)

- [ ] Com o pack novo, abrir escolha de raça, classe, aparência, diplomacia com um NPC, `/mercado`, talentos e uma caravana: cada um tem faixa de cor e emblema próprios no topo.
- [ ] As molduras douradas caem exatamente em volta dos itens (nenhum item fora de moldura, nenhuma moldura vazia sobrando, salvo vagas de raça não liberadas).
- [ ] O título começa na borda esquerda da faixa e não encosta no emblema da direita.
- [ ] Se mudarem os espaços de um menu no Java, atualizar a lista em `scripts/fundos_menus.py` e rodar `python3 scripts/fundos_menus.py`.

## Telas do jogo e ícones das armas (branch `felipe/visual-pack`)

- [ ] Inventário (também o do criativo, com as abas), baú, bancada, fornalha, bigorna, aldeão: fundo de pergaminho, espaços no lugar de sempre, título legível.
- [ ] Botões do menu de pausa em madeira; descrição dos itens (passar o mouse) em madeira escura com borda dourada.
- [ ] Barra de atalhos em madeira, com o item escolhido em moldura dourada.
- [ ] Armas raciais (estilo 3D Weapons): desenho 48x48 com degradê até a ponta; a partir do tier II fio luminoso e faíscas soltas que brilham no escuro; na mão são blocos com quina grossa e fio fino, bem maiores que a espada do jogo.
- [ ] Na mão as armas ficam 20% maiores que a espada do jogo; malho, machado, foice, tridente e martelo de 30% a 45%. No inventário ocupam o espaço inteiro.

## Duelo e fuga (branch `felipe/jogabilidade-pvp`)

- [ ] Dois jogadores sem guerra (ou do mesmo reino): `/duelo <outro>`, o outro `/duelo aceitar`. Os dois conseguem se bater; anúncio para todos.
- [ ] O golpe que mataria deixa o perdedor com meio coração; os dois voltam à vida cheia, ninguém perde item; `/perfil` soma o duelo vencido.
- [ ] Um terceiro tenta bater em quem duela: o golpe é recusado.
- [ ] Afastar mais de 40 blocos, passar 5 min ou `/duelo desistir` encerram o duelo.
- [ ] Em guerra, A bate em B e B sai do servidor em menos de 15 s: B morre e solta os itens; anúncio de fuga. Saindo depois de 15 s, nada acontece.
