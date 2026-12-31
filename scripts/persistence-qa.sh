#!/usr/bin/env bash
set -euo pipefail
test "${RUN_PAPER_QA_EULA:-}" = true || { echo "Read https://www.minecraft.net/en-us/eula and set RUN_PAPER_QA_EULA=true only if you agree."; exit 2; }
root="$(cd "$(dirname "$0")/.." && pwd)"
qa="$(mktemp -d)"
echo "Isolated persistence QA root: $qa"
curl -fsSL --retry 2 -A 'EXA-ChestFlow-QA/1.0 (https://github.com/Exadious/EXA-ChestFlow)' https://fill-data.papermc.io/v1/objects/4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80/paper-26.3-278.jar -o "$qa/paper.jar"
echo "4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80  $qa/paper.jar" | sha256sum -c -
for phase in structural-failure periodic-failure fallback-failure; do
  run="$qa/$phase"
  mkdir -p "$run/plugins/bStats"; cp "$qa/paper.jar" "$run/paper.jar"
  cp "$root"/build/libs/EXA-ChestFlow-*.jar "$run/plugins/"
  echo 'enabled: false' >"$run/plugins/bStats/config.yml"
  printf 'eula=true\n' >"$run/eula.txt"
  cat >"$run/server.properties" <<PROPERTIES
server-ip=127.0.0.1
server-port=${PAPER_QA_PORT:-25584}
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
  (cd "$run"; timeout 180 java -Dchestflow.qa.phase="$phase" -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole >"qa-$phase.log" 2>&1) || { tail -100 "$run/qa-$phase.log";exit 1; }
  grep -E 'QA (PASS|COMPLETE)' "$run/qa-$phase.log"
  marker="$(printf '%s' "$phase" | tr '[:lower:]-' '[:upper:]_')"
  grep -q "QA COMPLETE $marker" "$run/qa-$phase.log"
  ! grep -q 'QA FAIL' "$run/qa-$phase.log"
  if [[ "$phase" != fallback-failure ]]; then
    grep -q 'Source: frozen in-memory catalog; may differ from the last durable state.yml.' "$run/qa-$phase.log"
  fi
  test -f "$run/plugins/EXA-ChestFlow/state.running"
  cmp "$run/plugins/EXA-ChestFlow/state.yml" "$run/plugins/EXA-ChestFlow-QA/last-durable.yml"
  echo "QA verified last-durable bytes and dirty marker after shutdown: $phase"
done
