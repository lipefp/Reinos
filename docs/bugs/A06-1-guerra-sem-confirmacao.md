# Guerra contra reino NPC sem confirmação

**Situação:** corrigido no código, à espera de instalação e de teste num cliente.

**O que era:** no menu do rei NPC, um clique na espada (slot 40) declarava guerra, tirava 30 de reputação e avisava o servidor. `/diplomacia guerra` também agia na hora. A central de `/diplomacia` pedia dois cliques no mesmo lugar, e um clique duplo passava.

**Agora:** os três caminhos abrem a mesma tela. Ela mostra o que muda, o que continua igual, um botão para voltar e outro com o nome da ação. Romper aliança também passa por ela.

| Regra | Como funciona |
| --- | --- |
| Clique duplo | O botão nasce travado e libera depois de 1 segundo |
| Desistir | "Voltar" ou fechar a tela. Nada muda |
| Situação mudou com a tela aberta | A ação é recusada. Vale para relação entre os reinos, troca de soberano e reino apagado |
| Trégua, casamento, guerra já aberta | A tela nem abre; o motivo aparece no chat |
| Sem o pack | Itens do jogo com os mesmos textos |

`menu/Confirmacao.java` serve para qualquer ação. Quem usa informa os textos, como conferir a situação e o que fazer.

**Teste:** `rodar-sonda.sh ... confirmacao`, em Paper, com jogador sintético.

**Próximas candidatas**, que hoje agem sem perguntar: `/casar divorciar`, `/reino sair` e a paz com tributo pelo menu, que tira coroas do tesouro.
