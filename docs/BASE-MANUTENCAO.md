# Base de manutenção do REINOS

## Referência e alcance

A branch começa no commit `698ccc89b4646079db4e84c33e366df8e5cad62c`, da branch `felipe/subir-srv`. O JAR instalado deve ser comparado por hash antes de afirmar que veio desse commit. O plugin REINOS Mundo, dados, configurações, resource pack e mundos possuem ciclos próprios e devem ser preservados.

## Constatações

- O repositório possui testes em `src/test/java`, além de sondas e testes que alteram o mundo em outras pastas.
- O fluxo anterior `.github/workflows/jar.yml` executa `mvn package -DskipTests`, publica um artefato e cria uma pré-release para a branch de servidor. Uma compilação bem-sucedida nesse fluxo não comprova testes.
- O fluxo `verificar-reinos.yml` nesta branch executa `mvn verify` com Java 25 e guarda relatórios Surefire, sem publicar release nem instalar no servidor.
- `Comandos.java`, `ReinosPlugin.java`, `Vida.java`, `Trabalho.java` e `Evolucao.java` concentram responsabilidades e são pontos de atenção nas mudanças.

## Sequência

1. Observar o resultado do fluxo de testes e corrigir falhas em branch dedicada. Não tratar uma execução sem testes como sucesso de testes.
2. Identificar e registrar a versão real dos plugins e hashes no servidor sem copiar dados de jogadores para o Git.
3. Adicionar testes de contrato para proteção, comandos de reino, serialização dos dados, economia e limites das tarefas dos cidadãos. Executar operações que alteram mundo apenas em servidor descartável.
4. Extrair regras puras pequenas, uma por vez, mantendo assinaturas e formatos de dados. Comparar comportamento e executar a suíte a cada etapa.
5. Integrar os postos da Colônia depois da proteção e persistência estarem testadas. O patch piloto existente não equivale ao projeto completo.
6. Fazer backup verificável e testar atualização e retorno em cópia antes de atualizar produção.

## Limites

O servidor e os dados dos jogadores não foram modificados por esta branch. O trabalho de testes e refatoração em produção só deve avançar com evidência de compilação e teste adequados.
