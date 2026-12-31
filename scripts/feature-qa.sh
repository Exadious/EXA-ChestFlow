#!/usr/bin/env bash
# Disposable, local-only test of runtime configuration and ephemeral displays.
set -euo pipefail
test "${RUN_PAPER_QA_EULA:-}" = true || { echo "Read https://www.minecraft.net/en-us/eula and set RUN_PAPER_QA_EULA=true only if you agree."; exit 2; }
root="$(cd "$(dirname "$0")/.." && pwd)"
qa="$(mktemp -d)"
echo "Isolated feature lifecycle QA directory: $qa"
mkdir -p "$qa/plugins"
cp "$root"/build/libs/EXA-ChestFlow-*.jar "$qa/plugins/"
if [[ -n "${PAPER_QA_RUNTIME_CACHE:-}" ]]; then
  cp -a "$PAPER_QA_RUNTIME_CACHE/paper.jar" "$qa/"
  for part in libraries versions cache; do
    if [[ -d "$PAPER_QA_RUNTIME_CACHE/$part" ]]; then cp -a "$PAPER_QA_RUNTIME_CACHE/$part" "$qa/"; fi
  done
else
  curl -fsSL --retry 2 -A 'EXA-ChestFlow-QA/1.0 (https://github.com/Exadious/EXA-ChestFlow)' https://fill-data.papermc.io/v1/objects/4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80/paper-26.3-278.jar -o "$qa/paper.jar"
fi
cd "$qa"
echo '4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80  paper.jar' | sha256sum -c -
port="${PAPER_QA_PORT:-25586}"
[[ "$port" =~ ^[0-9]{4,5}$ ]] && (( 10#$port >= 1024 && 10#$port <= 65535 )) || { echo "Invalid PAPER_QA_PORT"; exit 2; }
printf 'eula=true\n' > eula.txt
cat > server.properties <<PROPERTIES
server-ip=127.0.0.1
server-port=$port
online-mode=false
enforce-secure-profile=false
enable-rcon=false
white-list=true
level-type=minecraft:flat
difficulty=peaceful
spawn-protection=0
view-distance=3
simulation-distance=3
PROPERTIES
timeout 180 java -Dchestflow.qa.phase=feature-lifecycle -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-feature.log 2>&1 || { tail -100 qa-feature.log;exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-feature.log
grep -q 'QA COMPLETE FEATURE_LIFECYCLE' qa-feature.log
! grep -q 'QA FAIL' qa-feature.log
test ! -e plugins/EXA-ChestFlow/state.running
