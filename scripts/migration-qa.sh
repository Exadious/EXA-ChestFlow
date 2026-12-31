#!/usr/bin/env bash
set -euo pipefail
test "${RUN_PAPER_QA_EULA:-}" = true || { echo "Read https://www.minecraft.net/en-us/eula and set RUN_PAPER_QA_EULA=true only if you agree."; exit 2; }
root="$(cd "$(dirname "$0")/.." && pwd)"
qa="$(mktemp -d)"
echo "Isolated migration QA directory: $qa"
mkdir -p "$qa/plugins/bStats"
cp "$root"/build/libs/EXA-ChestFlow-*.jar "$qa/plugins/"
echo 'enabled: false' > "$qa/plugins/bStats/config.yml"
cd "$qa"
if [[ -n "${PAPER_QA_RUNTIME_CACHE:-}" ]]; then
  cp -a "$PAPER_QA_RUNTIME_CACHE/paper.jar" .
  for part in cache libraries versions; do
    if [[ -d "$PAPER_QA_RUNTIME_CACHE/$part" ]]; then cp -a "$PAPER_QA_RUNTIME_CACHE/$part" .; fi
  done
else
  curl -fsSL --retry 2 -A 'EXA-ChestFlow-QA/1.0 (https://github.com/Exadious/EXA-ChestFlow)' https://fill-data.papermc.io/v1/objects/4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80/paper-26.3-278.jar -o paper.jar
fi
echo '4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80  paper.jar' | sha256sum -c -
printf 'eula=true\n' >eula.txt
cat >server.properties <<PROPERTIES
server-ip=127.0.0.1
server-port=${PAPER_QA_PORT:-25583}
online-mode=false
enforce-secure-profile=false
white-list=true
enable-rcon=false
level-type=minecraft:flat
difficulty=peaceful
spawn-protection=0
view-distance=3
simulation-distance=3
PROPERTIES
case "${1:-single}" in
  single) phases=(migration migration-restart);;
  pair) phases=(migration-pair migration-pair-restart);;
  *) echo "Use single or pair" >&2; exit 2;;
esac
for phase in "${phases[@]}"; do
  timeout 180 java -Dchestflow.qa.phase="$phase" -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole >"qa-$phase.log" 2>&1 || { tail -100 "qa-$phase.log";exit 1; }
  grep -E 'QA (PASS|COMPLETE)' "qa-$phase.log"
  marker="$(printf '%s' "$phase" | tr '[:lower:]-' '[:upper:]_')"
  grep -q "QA COMPLETE $marker" "qa-$phase.log"
  ! grep -q 'QA FAIL' "qa-$phase.log"
done
test ! -e plugins/EXA-ChestFlow/state.running
