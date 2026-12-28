#!/usr/bin/env bash
# Coloca a decoração A07 e reinicia. Uso: rodar-decoracao.sh PAPER.jar PASTA_DOS_JARS DESTINO
set -euo pipefail
paper=$(realpath "$1"); jars=$(realpath "$2"); destino=$(realpath -m "$3"); fontes=$(cd "$(dirname "$0")" && pwd)
[ ! -e "$destino" ] || { echo "Escolha uma pasta que ainda não existe."; exit 2; }
mkdir -p "$destino"/{classes,plugins/bStats}; cd "$destino"
java -Dpaperclip.patchonly=true -jar "$paper" > preparo.log 2>&1
javac --release 21 -cp "$(find libraries versions -name '*.jar' -printf "$destino/%p:")" -d classes "$fontes/DecoracaoHomologacao.java"
cp "$fontes/decoracao-plugin.yml" classes/plugin.yml; jar cf plugins/Sonda.jar -C classes .
cp "$jars"/ReinosMundo-*.jar plugins/
printf 'enabled: false\n' > plugins/bStats/config.yml; printf 'eula=true\n' > eula.txt
printf '%s\n' server-ip=127.0.0.1 server-port=25643 online-mode=false pause-when-empty-seconds=-1 view-distance=4 level-name=cenario level-type=minecraft:flat > server.properties
for fase in novo reinicio; do
  timeout 240 java -Xms512m -Xmx1500m -Dterminal.jline=false -Dterminal.ansi=false -Dsonda.fase="$fase" -jar "$paper" --nogui < /dev/null > "$fase.log" 2>&1 || { tail -60 "$fase.log"; exit 1; }
  grep -E "DECORACAO (PASS|FAIL)|REINOS Mundo verificar" "$fase.log" || true
  grep -q "DECORACAO PASS $fase" "$fase.log" || { tail -80 "$fase.log"; exit 1; }
  if grep -E "REINOS Mundo verificar.*falhas|\[ReinosMundo\].*(Exception|SEVERE)" "$fase.log"; then exit 1; fi
done
