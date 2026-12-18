# Mascotes raciais

`/mascote` chama ou guarda o mascote da sua raça (`/mascote info` mostra o bônus). Enquanto o mascote está a até `mascotes.distancia-bonus` blocos (16), o dono recebe o bônus da tabela.

O mascote segue o dono e é teleportado quando fica a mais de 14 blocos. Não morre, não ataca jogadores, não pode ser montado, alimentado ou laçado e não fica salvo no mundo: some quando o dono sai, morre, troca de mundo ou o servidor desliga. Cada jogador tem um só. Não entra no salão.

| Raça | Mascote | Bônus perto dele |
| --- | --- | --- |
| Humano | Cão de Guarda Real (lobo, coleira azul) | +10% de experiência; o lobo ataca monstros |
| Anão | Golem da Forja (golem de ferro, 40% do tamanho) | Pressa I; visão noturna abaixo de Y 50 |
| Gnomo | Lebre das Colinas (coelho) | Sorte I e Velocidade I |
| Elfo | Falcão Silvestre (papagaio verde) | Velocidade I; −25% de dano de queda |
| Elfo Sombrio | Pantera Umbral (gato preto) | Visão noturna; +8% de dano à noite |
| Goblin | Raposa Ladina (raposa) | Sorte I; +4 coroas por monstro abatido |
| Orc | Javali de Guerra (filhote de hoglin) | +6% de dano corpo a corpo |
| Gigante | Urso Titânico (filhote de urso polar) | Resistência I |
| Draconiano | Dragãozinho de Brasa (allay com chamas) | Resistência ao fogo; incendeia monstros a 3 blocos |
| Morto-vivo | Corcel Espectral (filhote de cavalo esqueleto) | Regeneração I à noite ou no escuro; +6% de dano à noite |
| Tritão | Axolote Atlante (axolote ciano) | Respiração aquática; Regeneração I na água |
| Licantropo | Lobo Alfa Sombrio (lobo, coleira vermelha) | Velocidade I e +8% de dano à noite |
| Fada | Abelhinha Feérica (abelha) | Queda lenta ao cair; Regeneração I fora de combate (8 s) |
| Múmia | Camelo das Dunas (filhote de camelo) | Resistência ao fogo; +4 coroas por monstro abatido |
| Vampiro | Morcego Carmesim (morcego com partículas vermelhas) | Ao acertar, recupera 1 de vida (no máximo a cada 5 s) |
| Saci | Arara do Redemoinho (papagaio vermelho) | Velocidade I e Pulo I |
| Anansi | Aranhinha Tecelã (aranha, 45% do tamanho) | Lentidão I no alvo; +6% de dano em alvo lento |
| Kitsune | Raposa Espiritual (raposa da neve) | Sorte I, Velocidade I e +10% de experiência |
| Valhalla | Corvo de Odin (papagaio cinza) | +6% de dano; Absorção I por 10 s ao abater |
| Arbóreo | Broto Farejador (filhote de sniffer) | Regeneração I pisando em grama, terra, musgo, lama ou folhas |

## Configuração (`config.yml`)

```yaml
mascotes:
  ativo: true
  distancia-bonus: 16
  recarga-segundos: 10
  bonus-dano-em-jogadores: false   # % de dano só contra criaturas
  coroas-por-abate: 4
```

## Para o Miguel decidir (balanceamento)

- **Múmia:** a ideia original dá resistência ao fogo, que anula a fraqueza da raça ("vulnerável ao fogo"). Sugestão: trocar por Resistência I no deserto ou Velocidade I na areia.
- **Gigante:** Resistência I constante corta 20% de todo dano, inclusive em guerra. É o bônus mais forte da tabela.
- **Redundâncias:** Anão e Draconiano já têm resistência ao fogo, e Elfo Sombrio já tem visão noturna. A parte repetida não soma nada, então o mascote fica mais fraco para essas raças.
- **Vampiro:** a ideia fala em "−15% de gasto de sangue", mas o plugin não tem recurso de sangue. Ficou só o roubo de vida.
- **Experiência (Humano e Kitsune):** vale para a experiência comum do jogo, não para a da aventura. Ligar na aventura precisa de um gancho em `Aventura`.
- **Dano em porcentagem** (Orc, Valhalla, Elfo Sombrio, Licantropo, Morto-vivo e Anansi) vale só contra criaturas. Para valer em PvP, use `bonus-dano-em-jogadores: true`.
- Regeneração é renovada só quando está acabando. Renovar a cada tique faria o efeito curar várias vezes mais rápido.
