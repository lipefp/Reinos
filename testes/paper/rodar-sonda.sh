#!/usr/bin/env bash
# Roda uma sonda num Paper descartável. Uso: rodar-sonda.sh PAPER.jar REINOS.jar PASTA_NOVA CENARIO
set -euo pipefail
paper=$(realpath "$1"); reinos=$(realpath "$2"); destino=$(realpath -m "$3"); cenario="$4"
fontes=$(cd "$(dirname "$0")" && pwd)
depois=false; pontos=""; corte=false; partidas=1; proibido='(ESTOQUE_R031|HUNTS_PAGAMENTO|CORPOS_CICLO|HUT_MELHORAR) FAIL|HUNTS_FAIL|VEIN_FAIL'
limite=180; dia_normal=false
case "$cenario" in
  obras-hut) classe=ObrasHutHomologacao; yml=obras-hut; partidas=3; espera='OBRAS_HUT PASS'; total=3; proibido="$proibido|OBRAS_HUT FAIL" ;;
  hunts-abates) classe=CacadaContratoHomologacao; yml=cacada-contrato; partidas=3; pontos=teste-hunt; espera=HUNTS_PASS; total=3 ;;
  hunts-pagamento-antes) classe=PremioContratoHomologacao; yml=premio-contrato; partidas=3; pontos=reino-teste; corte=true; espera='HUNTS_PAGAMENTO PASS saldo=1640'; total=2 ;;
  hunts-pagamento-depois) classe=PremioContratoHomologacao; yml=premio-contrato; partidas=3; pontos=reino-teste; corte=true; depois=true; espera='HUNTS_PAGAMENTO PASS saldo=1615'; total=2 ;;
  estoque-antes) classe=EstoqueR031Homologacao; yml=estoque-r031; partidas=3; corte=true; espera='ESTOQUE_R031 PASS'; total=2 ;;
  estoque-depois) classe=EstoqueR031Homologacao; yml=estoque-r031; partidas=3; corte=true; depois=true; espera='ESTOQUE_R031 PASS'; total=2 ;;
  veinminer) classe=VeinMinerHomologacao; yml=veinminer; espera=VEIN_PASS; total=6 ;;
  rota-tritao) classe=RotaTritaoHomologacao; yml=rota-tritao; espera='ROTA_TRITAO PASS'; total=1; proibido="$proibido|ROTA_TRITAO FAIL" ;;
  corpos) classe=CorposCicloHomologacao; yml=corpos-ciclo; espera='CORPOS_CICLO PASS'; total=1 ;;
  experiencia-oficio) classe=ExperienciaOficioHomologacao; yml=experiencia-oficio; partidas=2; espera="OFICIO PASS"; total=2; proibido="$proibido|OFICIO FAIL" ;;
  marcadores-huts) classe=MarcadoresHutsHomologacao; yml=marcadores-huts; partidas=2; espera="MARCADORES_HUTS PASS"; total=2; proibido="$proibido|MARCADORES_HUTS FAIL" ;;
  hut-melhorar) classe=HutMelhorarHomologacao; yml=hut-melhorar; espera='HUT_MELHORAR PASS'; total=13 ;;
  construtor-nivel) classe=ConstrutorNivelHomologacao; yml=construtor-nivel; espera="CONSTRUTOR_NIVEL PASS"; total=1; proibido="$proibido|CONSTRUTOR_NIVEL FAIL" ;;
  menu-huts) classe=MenuHutsHomologacao; yml=menu-huts; partidas=2; espera='MENU_HUTS PASS'; total=5; proibido="$proibido|MENU_HUTS FAIL" ;;
  painel-huts) classe=PainelHutsHomologacao; yml=painel-huts; partidas=2; espera='PAINEL_HUTS PASS'; total=12; proibido="$proibido|PAINEL_HUTS FAIL" ;;
  efeitos) classe=EfeitosHomologacao; yml=efeitos; espera='EFEITOS PASS'; total=3; proibido="$proibido|EFEITOS FAIL" ;;
  confirmacao) classe=ConfirmacaoHomologacao; yml=confirmacao; espera='CONFIRMACAO PASS'; total=6; proibido="$proibido|CONFIRMACAO FAIL" ;;
  posto-longe) classe=PostoLongeHomologacao; yml=posto-longe; espera='POSTO_LONGE PASS'; total=3; proibido="$proibido|POSTO_LONGE FAIL"; limite=240 ;;
  sons) classe=SonsHomologacao; yml=sons; espera='SONS PASS'; total=5; proibido="$proibido|SONS FAIL" ;;
  simbolos-huts) classe=SimbolosHutsHomologacao; yml=simbolos-huts; partidas=2; espera='SIMBOLOS PASS'; total=7; proibido="$proibido|SIMBOLOS FAIL" ;;
  brasoes) classe=BrasoesHomologacao; yml=brasoes; partidas=2; espera='BRASOES PASS'; total=6; proibido="$proibido|BRASOES FAIL" ;;
  hut-beneficios) classe=HutBeneficiosHomologacao; yml=hut-beneficios; partidas=3; corte=true; espera='HUT_BENEFICIOS PASS'; total=2; proibido="$proibido|HUT_BENEFICIOS FAIL" ;;
  estoque-manual) classe=EstoqueManualHomologacao; yml=estoque-manual; partidas=4; corte=true; espera='ESTOQUE_MANUAL PASS'; total=3; proibido="$proibido|ESTOQUE_MANUAL FAIL" ;;
  dia-normal) classe=MoradiasHomologacao; yml=moradias; espera="DIA_NORMAL PASS"; total=1; proibido="$proibido|MORADIAS FAIL"; limite=1800; dia_normal=true ;;
  moradias) classe=MoradiasHomologacao; yml=moradias; partidas=2; espera="MORADIAS PASS"; total=2; proibido="$proibido|MORADIAS FAIL" ;;
  *) echo "Cenário desconhecido: $cenario"; exit 2 ;;
esac
[ ! -e "$destino" ] || { echo "Escolha uma pasta que ainda não existe."; exit 2; }
mkdir -p "$destino"/{classes,plugins/{Reinos,bStats}}
cd "$destino"
if [ -n "${PAPER_TEST_RUNTIME:-}" ]; then
  runtime=$(realpath "$PAPER_TEST_RUNTIME")
  ln -s "$runtime/cache" cache
  ln -s "$runtime/libraries" libraries
  cp -a "$runtime/versions" versions
fi
if [ "$cenario" = menu-huts ] || [ "$cenario" = hut-beneficios ] || [ "$cenario" = dia-normal ] || [ "$cenario" = posto-longe ]; then
  # Sem cliente conectado, mantenha os aldeões ativos para verificar a caminhada.
  printf '%s\n' 'world-settings:' '  default:' '    entity-activation-range:' '      villagers: 0' > spigot.yml
fi
java -Dpaperclip.patchonly=true -jar "$paper" > preparo.log 2>&1
cp_api=$(find -H libraries versions -name '*.jar' -printf "$destino/%p:")
javac --release 21 -cp "$cp_api$reinos" -d classes "$fontes/$classe.java"
cp "$fontes/$yml-plugin.yml" classes/plugin.yml
grep -q '^depend' classes/plugin.yml || printf '\ndepend: [Reinos]\n' >> classes/plugin.yml
jar cf plugins/Sonda.jar -C classes .
cp "$reinos" plugins/Reinos.jar
if [ "$cenario" = obras-hut ]; then
  printf '%s\n' 'world-settings:' '  default:' '    entity-activation-range:' '      villagers: 0' > spigot.yml
fi
unzip -p "$reinos" config.yml > plugins/Reinos/config.yml
sed -i '/^npc:/,/^[^ #]/s/^  gerar-automatico: true/  gerar-automatico: false/;
  /^discord:/,/^[^ #]/s/^  ativo: true/  ativo: false/;
  /^discord:/,/^[^ #]/s/^  webhook:.*/  webhook: ""/;
  /^pack:/,/^[^ #]/s/^  url:.*/  url: ""/;
  /^pack:/,/^[^ #]/s/^    ativo: true/    ativo: false/' plugins/Reinos/config.yml
if [ -n "$pontos" ]; then printf 'atual: CACADA\ninicioMs: %s000\npontos:\n  %s: 3\n' "$(date +%s)" "$pontos" > plugins/Reinos/contratos.yml; fi
printf 'enabled: false\n' > plugins/bStats/config.yml
printf 'eula=true\n' > eula.txt
printf '%s\n' server-ip=127.0.0.1 server-port="${PAPER_TEST_PORT:-25631}" online-mode=false pause-when-empty-seconds=-1 view-distance=4 simulation-distance=4 \
  level-name=cenario level-type=minecraft:flat level-seed=20261224 > server.properties
for i in $(seq 1 "$partidas"); do
  codigo=0
  timeout "$limite" java -Dreinos.teste.diaNormal="$dia_normal" -Xms256m -Xmx1500m -Dterminal.jline=false -Dterminal.ansi=false -Dreinos.teste.depoisDoCredito="$depois" \
    -jar "$paper" --nogui < /dev/null > "partida-$i.log" 2>&1 || codigo=$?
  esperado=0; if [ "$corte" = true ] && [ "$i" = 1 ]; then esperado=71; fi
  if [ "$cenario" = estoque-manual ] && [ "$i" = 3 ]; then esperado=71; fi
  echo "partida $i: código $codigo (esperado $esperado)"
  grep -hE 'PASS|FAIL|QUEDA' "partida-$i.log" | cut -c1-260 || true
  if [ "$codigo" != "$esperado" ]; then tail -80 "partida-$i.log"; exit 1; fi
done
if grep -hE -A15 "$proibido" partida-*.log; then exit 1; fi
if grep -hE -A12 '\[Reinos\].*(Exception|SEVERE)|Error occurred while enabling|Could not pass event' partida-*.log; then exit 1; fi
achados=$(awk "/$espera/ { print 1 }" partida-*.log | awk '{ total += $1 } END { print total + 0 }')
echo "$cenario: $achados aprovações (mínimo $total)"
[ "$achados" -ge "$total" ]
