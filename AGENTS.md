# Trabalho no REINOS

- Leia `README.md` e `docs/INTEGRACAO.md` antes de alterar o projeto.
- Preserve as alterações do usuário e da outra frente. Use a branch/pasta de trabalho designada; mantenha mudanças pequenas e commits descritivos.
- `main` é a referência 0.4.1. `codex/aventura-0.5.0` e `claude/rotina-0.4.2` são frentes separadas. A integração final ocorre em `integracao/0.5.0`.
- Arquivos compartilhados, especialmente ReinosPlugin, Comandos, Construtor, Vida, Trabalho, Corpos, config.yml e plugin.yml, devem ser comparados durante a integração. Nunca substituir uma frente inteira pela outra.
- Atualizações são aditivas: preservar dados, reinos e mundos. Fazer backup antes de migrações. Não copiar arquivos de um servidor real para o Git.
- Classes não impõem aparência nem arma. Armas raciais são tradicionais e opcionais. Por decisão do usuário, a evolução do reino usa construções, objetivos e obra presencial dos cidadãos, sem bloqueio por dias reais; preservar produção offline e os demais relógios já existentes.
- Aldeias e materiais dependem da raça. Tritões: assentamentos totalmente submersos, inspiração atlante. Não cortar árvores decorativas nem troncos de construções; cultivo/coleta em áreas próprias.
- Compilar e executar verificações pertinentes antes de integrar. Diferenciar compilação, teste automático e observação no cliente real.
- `autoteste`, `testevida` e `testerotina` alteram o mundo: executar somente em servidor de teste descartável. Não instalar artefatos de desenvolvimento no kit principal.
- Não gerar ou instalar um JAR final enquanto a integração 0.4.2/0.5.0 estiver pendente. O usuário pode mudar essa instrução explicitamente.
