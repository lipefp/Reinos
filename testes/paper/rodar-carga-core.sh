#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 8 ]; then
  echo "Uso: bash rodar-carga-core.sh PAPER.jar API_CLASSPATH REINOS.jar PASTA_NOVA NPCS OBSTACULO BAU_CHEIO MINERACAO"
  exit 2
fi

paper=$(realpath "$1")
api="$2"
reinos=$(realpath "$3")
destino=$(realpath -m "$4")
npcs="$5"
obstaculo="$6"
cheio="$7"
mineracao="$8"
fontes=$(cd "$(dirname "$0")" && pwd)
jdk="${JAVA_HOME:?Defina JAVA_HOME apontando para o Java 25}"
porta="${PAPER_TEST_PORT:-25632}"
amostras="${PAPER_TEST_AMOSTRAS:-240}"
[[ "$amostras" =~ ^[0-9]{3,4}$ ]] && (( amostras >= 240 && amostras <= 6000 )) || exit 2

case "$npcs" in 1|10|25|50|100) ;; *) exit 2 ;; esac
for valor in "$obstaculo" "$cheio" "$mineracao"; do
  case "$valor" in true|false) ;; *) exit 2 ;; esac
done
if [ -e "$destino" ]; then
  echo "Escolha uma pasta que ainda não existe para o mundo descartável."
  exit 2
fi

mkdir -p "$destino"/{classes,plugins/{Reinos,bStats}}
if [ -n "${PAPER_TEST_RUNTIME:-}" ]; then
  runtime=$(realpath "$PAPER_TEST_RUNTIME")
  ln -s "$runtime/cache" "$destino/cache"
  ln -s "$runtime/libraries" "$destino/libraries"
  cp -a "$runtime/versions" "$destino/versions"
fi
"$jdk/bin/javac" --release 21 -cp "$reinos:$api" -d "$destino/classes" "$fontes/CargaCoreHomologacao.java"
cp "$fontes/carga-core-plugin.yml" "$destino/classes/plugin.yml"
"$jdk/bin/jar" cf "$destino/plugins/CargaCoreHomologacao.jar" -C "$destino/classes" .
cp "$reinos" "$destino/plugins/Reinos.jar"
unzip -p "$reinos" config.yml > "$destino/plugins/Reinos/config.yml"
# Sobrescreve os três valores de rede e geração do config distribuído para o mundo descartável.
sed -i '/^npc:/,/^[^ #]/s/^  gerar-automatico: true/  gerar-automatico: false/;
  /^discord:/,/^[^ #]/s/^  ativo: true/  ativo: false/;
  /^discord:/,/^[^ #]/s/^  webhook:.*/  webhook: ""/;
  /^pack:/,/^[^ #]/s/^  url:.*/  url: ""/;
  /^pack:/,/^[^ #]/s/^    ativo: true/    ativo: false/' "$destino/plugins/Reinos/config.yml"
printf 'enabled: false\n' > "$destino/plugins/bStats/config.yml"
printf 'eula=true\n' > "$destino/eula.txt"
cat > "$destino/server.properties" <<PROPS
server-ip=127.0.0.1
server-port=$porta
enable-rcon=false
enable-query=false
enable-jmx-monitoring=false
online-mode=false
pause-when-empty-seconds=-1
view-distance=5
simulation-distance=5
level-name=cenario
level-type=minecraft:flat
level-seed=20261224
PROPS

cd "$destino"
timeout "$((150 + amostras / 15))" "$jdk/bin/java" -Xms256m -Xmx950m -Dterminal.jline=false -Dterminal.ansi=false \
  -Dreinos.teste.npcs="$npcs" -Dreinos.teste.obstaculo="$obstaculo" -Dreinos.teste.estoqueCheio="$cheio" \
  -Dreinos.teste.rotinaCompleta="${PAPER_TEST_ROTINA_COMPLETA:-false}" -Dreinos.teste.amostras="$amostras" -Dreinos.teste.beneficiosHut="${PAPER_TEST_BENEFICIOS_HUT:-false}" \
  -Dreinos.teste.pedreiraSegura="${PAPER_TEST_PEDREIRA_SEGURA:-false}" \
  -Dreinos.teste.paredeFixa="${PAPER_TEST_PAREDE_FIXA:-false}" -Dreinos.teste.mineracao="$mineracao" -Dreinos.teste.misto="${PAPER_TEST_MISTO:-false}" -jar "$paper" --nogui < /dev/null > teste.log 2>&1
if ! rg 'CORE_CARGA ' teste.log; then
  tail -60 teste.log
  exit 1
fi
if [ "${PAPER_TEST_PEDREIRA_SEGURA:-false}" = true ]; then
  rg 'PEDREIRA_SEGURA_PASS' teste.log
fi

if [ "${PAPER_TEST_ROTINA_COMPLETA:-false}" = true ]; then
  rg 'ROTINA_COMPLETA_PASS' teste.log
fi
