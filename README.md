# REINOS — desenvolvimento compartilhado

[Acesso e instruções para o Cowork](docs/CONEXAO-GITHUB.md).

Plugin de fantasia medieval para Minecraft Java 26.3, Paper e Java 25. O mundo de produção fica fora deste repositório. Classes mudam habilidades; raças definem aparência, poderes e cultura. Atualizações devem preservar mundos e dados.

## Estado das frentes

| Branch | Base e situação |
| --- | --- |
| `main` | Código 0.4.1 reconstruído do JAR e validado na rodada anterior; referência comum |
| `claude/rotina-0.4.2` | Parte Claude 0.4.2 preservada, integrada na branch abaixo |
| `codex/aventura-0.5.0` | Missões, níveis, talentos, poderes, armas, materiais e arquitetura em desenvolvimento; não instalar |
| `integracao/0.5.0` | União das duas frentes, com rotina/eventos e aventura; validação automática em docs/VALIDACAO-INTEGRACAO.md; ainda não distribuir |
| `claude/mundo` | Integração + validação de jogabilidade + plugin REINOS Mundo |
| `claude/visual-felipe` (fork `lipefp/Reinos`) | Sobre `claude/mundo`: skins redesenhadas de todas as raças, acessórios 3D, proteção do território, chat do reino, painel, ranking e Discord; roteiro em docs/TESTE-FELIPE.md |
| `felipe/fase3-mapa-defesa`, `felipe/fase4-cerco` | Propostas sobre a anterior: torres de defesa, BlueMap e cerco; dependem do aval do Miguel |

O código original 0.4.0 não foi recebido como repositório: a base foi reconstruída do plugin e corrigida. A parte Claude 0.4.2 foi unida à aventura em `integracao/0.5.0`, preservando as duas branches de origem. Não chamar a 0.5.0 de pronta apenas porque compila.

## Compilar

Com Python, Java 25 e `libraries` de um Paper 26.3 inicializado:

```powershell
python compilar.py --java 'C:\caminho\java.exe' --libraries 'C:\caminho\servidor-teste\libraries'
```

O script usa ECJ e gera bytecode Java 21 contra a API do Paper. O resultado fica em `target`. O Maven também tem declaração das dependências; o caminho de build validado foi o script.

Os testes JUnit podem ser executados com `python testar.py --java <java25> --libraries <libraries-do-Paper>`. Esse comando compila o projeto e testa regras, dados e pack; não altera um mundo de servidor.

## Comandos novos da frente do Felipe

| Comando | O que faz |
| --- | --- |
| `/rc [mensagem]` | Chat só do reino; sem mensagem, liga e desliga o modo |
| `/ac [mensagem]` | Chat do reino com os aliados |
| `/reino painel` | Liga ou desliga o painel lateral |
| `/reino casa` | Volta ao centro do reino depois de 5 s parado (branch `felipe/mercado-e-casa`) |
| `/mercado [vender <preço>\|minhas]` | Mercado entre jogadores em coroas (branch `felipe/mercado-e-casa`) |
| `/perfil [jogador\|top <pvp\|monstros\|tempo\|vendas>]` | Estatísticas e ranking de jogadores (branch `felipe/mercado-e-casa`) |
| `/recompensa <jogador> <valor>`, `/recompensa lista` | Coroas pela cabeça de alguém (branch `felipe/mercado-e-casa`) |
| `/carta <jogador> <mensagem>`, `/cartas` | Correio entre jogadores, lido ao entrar (branch `felipe/mercado-e-casa`) |
| `/reino ranking [nivel\|populacao\|riqueza]` | Ranking dos reinos |
| `/reino torre`, `/reino torres` | Comprar e listar torres de defesa (Fase 3) |
| `/reino cerco` | Comprar o estandarte de cerco, em guerra (Fase 4) |

Configuração nova no `config.yml`: `protecao.*`, `painel.*`, `discord.*` e, nas fases 3 e 4, `torres.*`, `mapa.*` e `cerco.*`.
Arte: `scripts/skins_racas.py` gera todas as skins, `scripts/acessorios_racas.py` os acessórios e `scripts/assinar_skins.py` assina as de jogador no MineSkin.

## Trabalho conjunto

Use a pasta de trabalho correspondente à sua branch. Leia `AGENTS.md`, `CLAUDE.md` e `docs/INTEGRACAO.md`. O Git compartilha código e histórico; não compartilha automaticamente as conversas dos assistentes.

As alterações vão para a branch da frente e depois são integradas. Se dois assistentes modificarem o mesmo arquivo, a integração compara as mudanças e resolve o conflito. Não compilar enquanto outra frente escreve nos mesmos arquivos.

Não guardar aqui mundos, dados dos jogadores, tokens, Java instalado ou bibliotecas de servidor. O resource pack e as skins públicas assinadas em `src/main/resources` fazem parte do código e são versionados.

## Prévia e variações da base (frente Codex)

`/reino fundar <nome>` abre uma prévia no terreno antes de fundar e construir.
Novas aldeias usam arquitetura própria da raça e uma semente salva por assentamento.
Os botões no chat alternam três projetos com distribuições, proporções e detalhes
diferentes dentro da mesma cultura. Confirme ou cancele antes de iniciar a obra.
Aldeias antigas mantêm seus modelos, sem migração automática. Para um reino existente, use `/reino construir` perto do centro.
A escolha e o contexto do bioma ficam salvos para as ampliações. Taverna, torre de vigia
e santuário entram nos níveis 3, 4 e 5, com formatos próprios. Consulte [uso, validação e limitações](docs/PREVIA-BASE.md).

Teste de geometria sem servidor e sem gerar o JAR do plugin: `python3 testar-plantas.py`
(com JDK 21 ou superior). A compilação completa foi validada com Java 25 e a API
Paper declarada no Maven. A inspeção no cliente real e a integração 0.4.2/0.5.0
continuam necessárias antes de liberar a funcionalidade.

### Arquitetura das referências (gerador v2)

Novas fundações usam plantas refeitas: acampamento, vila, cidade, fortaleza e reino.
Casas têm beirais, fachadas enquadradas, alpendres, janelas e mobília; cidades ganham
oficina/taverna e os níveis maiores acrescentam salão principal, torres e defesas.
Terraços anões, plataformas élficas, palafitas goblins e pavilhões atlantes usam
composição própria. O campo `versaoProjeto` conserva o gerador de bases já salvas.
A aproximação às referências ainda exige revisão visual no Minecraft e adaptação
validada ao relevo real; as imagens de referência não são capturas do servidor.

### Revisão de composição v3

Novas bases selecionam `PlantaComposta`; os geradores anteriores ficam preservados
para saves existentes. Há entradas orientadas para o núcleo, variação de largura e
anexos, coberturas gnômicas plantadas, nervuras anãs, varandas e colunatas atlantes.
A prévia usa o mesmo plano de fundações e preservação da obra e solicita nova
confirmação quando esse plano muda. O encaixe completo em relevo/cavernas e a
validação no Minecraft ainda estão pendentes. Vistas técnicas reproduzíveis e limites
estão em [PREVIA-BASE.md](docs/PREVIA-BASE.md#revisão-v3-composição-e-plano-de-obra-compartilhado).

### Composição humana v4

Novas bases humanas usam `PlantaHumana`: praça aberta, térreas/sobrados, anexos,
oficina aberta, taverna em L, moinho e castelo separado da vila, com torres e muralha
poligonal. As outras raças permanecem na v3; saves construídos não migram. Para as
vistas técnicas dos cinco estágios, use `scripts/renderizar-plantas.py --humanos-v4`
após a compilação. A adaptação ao terreno e a inspeção real no Minecraft continuam
pendentes; não interpretar essas vistas como capturas do jogo.

## Progressão, cidadãos e cultivos — frente de desenvolvimento

A evolução do reino passa a exigir construções, objetivo da etapa, população/lealdade,
materiais e trabalho presencial dos cidadãos, sem bloqueio por dias reais. O pedido,
o pagamento e o progresso ficam salvos. `/reino requisitos` e `/reino obras` mostram
as condições; repetir `/reino evoluir` não acelera o trabalho.

As trocas têm uma cota por jogador e cidadão a cada dia do Minecraft, renovada ao
amanhecer. Vampiros procuram abrigo e queimam se expostos; Tritões recebem navegação
submersa e colhem algas em cultivo marcado com `/reino cultivo`. O pack Mundo corrige
as chaves dos displays e o atlas das plantações sem substituir a arte existente.
Detalhes e limites de validação: [CULTIVOS-CIDADAOS-PROGRESSAO.md](docs/CULTIVOS-CIDADAOS-PROGRESSAO.md).
