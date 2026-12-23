# Organização do desenvolvimento

- `main`: referência principal do repositório. No início desta organização, ela está 123 commits atrás de `felipe/subir-srv`. Não interpretar a branch atual como cópia verificada do servidor.
- `dev`: desenvolvimento integrado. Criada a partir do trabalho de refatoração baseado em `felipe/subir-srv`.
- `testes`: experimentos e verificações. Criada a partir da mesma base inicial que `dev`. As branches evoluem separadamente.
- `felipe/subir-srv`: referência histórica de build do servidor. Preservada para comparação e retorno.

As branches existentes continuam disponíveis. Atualizações de `dev` para `testes` ou para `main` precisam de integração consciente. Não presumir sincronização automática entre elas.

## Verificação

O fluxo `verificar-reinos.yml` executa `mvn verify` em Java 25 nas branches de trabalho e em pull requests. O fluxo antigo `jar.yml` publica release em pushes para `felipe/subir-srv` e pula os testes. Um resultado verde de compilação não substitui validação em cliente e em servidor de teste.

## Recursos 3D

- `src/main/resources/REINOS-pack.zip` contém o pack incorporado ao plugin principal.
- `mundo/src/main/resources/mundo-pack.zip` pertence ao REINOS Mundo.
- Os geradores em `scripts/armas_3d.py`, `scripts/acessorios_racas.py`, `scripts/animar_acessorios.py` e `scripts/pets_3d.py` são pontos de partida para novas artes.
- Testes de pack verificam referências e integridade. Conferir modelos também no cliente, nas mãos, no chão e na interface.
- Alterações de modelos devem preservar identificadores e recursos existentes, salvo migração planejada. Não reescrever o pack apenas para validar.
