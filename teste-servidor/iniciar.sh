#!/usr/bin/env bash
# Servidor de teste do REINOS. Precisa do Java 25.
set -e
cd "$(dirname "$0")"
URL="https://fill-data.papermc.io/v1/objects/2279e4e07120679c8847eee24565b37494b8189b7fd9f33767a3757f2f041364/paper-26.3-273.jar"
SHA="2279e4e07120679c8847eee24565b37494b8189b7fd9f33767a3757f2f041364"
command -v java >/dev/null || { echo "Instale o Java 25: https://adoptium.net"; exit 1; }
if [ ! -f paper.jar ]; then
  echo "Baixando o Paper..."
  curl -fL "$URL" -o paper.tmp
  echo "$SHA  paper.tmp" | sha256sum -c
  mv paper.tmp paper.jar
fi
if ! grep -q '^eula=true' eula.txt 2>/dev/null; then
  read -r -p "Aceita a EULA do Minecraft (https://aka.ms/MinecraftEULA)? Digite sim: " r
  [ "$r" = "sim" ] || exit 1
  echo "eula=true" > eula.txt
fi
exec java -Xms2G -Xmx4G -jar paper.jar --nogui
