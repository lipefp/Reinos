# Mudanças

## Árvore inteira e vistoria com coordenada, 02/01/2027

- O lenhador derruba a árvore de tronco 2 × 2 inteira, mesmo acima da altura do posto, e replanta quatro mudas. Antes parava em 48 troncos e deixava o resto no ar. Árvore maior leva mais tempo. Tronco colocado por jogador continua protegido.
- A madeira guardada no baú é a da árvore cortada. Antes virava sempre carvalho. Se não houver espaço para aquele tipo, entra como carvalho.
- `/reino moradia` mostra a coordenada da cama recusada e dos vãos a fechar.
- Os packs não mudam.

## Morador chega ao posto, 02/01/2027

- Elfo, draconiano e orc passam pela porta de madeira. O corpo de colisão era mais largo que o vão da porta aberta e o morador ficava preso em casa. O tamanho visível não muda.
- Posto longe da casa funciona. O Minecraft não calcula rota de aldeão além de 48 blocos, e o trabalhador ficava parado. Agora ele anda em trechos, na ida e na entrega.
- Os packs não mudam.

## Correção da vistoria de moradia, 28/12/2026

- Atril, baú ou bancada ao lado de uma cama não invalida mais a casa. A vistoria tratava o topo da cama como abertura. Janela sem vidro e buraco no teto continuam recusados.
- Os packs não mudam.

## Renaissance A08, 28/12/2026

R0.6, R0.7 e A07.2 reunidas. Conteúdo em [INTEGRACAO_R07.md](docs/INTEGRACAO_R07.md), teste e ativação em [HOMOLOGACAO_CLIENTE_R07.md](docs/HOMOLOGACAO_CLIENTE_R07.md). Os dois packs mudam.

## Renaissance R0.5 + A06, 28/12/2026

Tag `renaissance-r0.5-a06`. A publicação não instala nada. O registro da instalação fica em `docs/handoff`. O número do plugin continua 0.5.0, porque a migração de dados usa esse texto. A versão instalada se confere pelo SHA-256.

### Para os jogadores

- **Construções com ganho por nível.** O lenhador corta até 20% mais rápido. O armazém aceita até quatro baús em anexo.
- **Transporte de verdade.** Pedra e minério vão com o cidadão até um depósito com espaço.
- **Lavouras.** Agricultura em terra e em cúpula submersa, com replantio e entrega.
- **Painel de poderes** ao lado da barra de itens. `/reino poderes` liga e desliga.
- **Painel de construções.** `/reino hut painel` mostra benefício, capacidade, exigência e custo. Só consulta, e nasce desligado no servidor.
- **Contratos.** A Caçada Imperial saiu. Quem estava nela começa o Grande Celeiro do zero.
- **Ícones e fundo novos** no painel de construções, em Minecraft Vanilla+. Quem estiver sem o pack vê itens do jogo.

### Correções

- Depositar e retirar materiais preserva o item exato. Item sem espaço no destino não é debitado.
- Melhoria interrompida por queda do servidor termina sem cobrar duas vezes.
- Tritões conferem o piso durante a travessia.
- Cidadãos tentam outros acessos quando a entrega terrestre trava.

### Dados novos na pasta do plugin

`melhoria-hut.yml` e `estoque-manual.yml` guardam operações em andamento. Entram no backup junto de `dados.yml`, `huts.yml` e do mundo.

### O que muda na rotina

- Pedra e minério só entram no estoque quando o cidadão chega a um depósito. Reino sem baú com espaço fica com o minerador parado e a carga guardada com ele. Resolve com `/reino estoque` ou um armazém.
- `/reino depositar` e `/reino retirar` gravam o mundo a cada uso, para não perder item numa queda. Em mundo grande pode haver uma travada curta.
