#!/usr/bin/env bash
# Independent real Paper recipe, filter-conveyor and blocked-crafter QA.
set -euo pipefail
test "${RUN_PAPER_QA_EULA:-}" = true || { echo "Read https://www.minecraft.net/en-us/eula and set RUN_PAPER_QA_EULA=true only for your authorized isolated test server."; exit 2; }
mode="${1:-}"
case "$mode" in
  remainders) phases=(remainders remainders-restart); markers=(REMAINDERS REMAINDERS_RESTART) ;;
  filter-conveyor) phases=(filter-conveyor); markers=(FILTER_CONVEYOR) ;;
  craft-profile) phases=(craft-profile); markers=(CRAFT_PROFILE) ;;
  *) echo "Use remainders, filter-conveyor or craft-profile";exit 2 ;;
esac
root="$(cd "$(dirname "$0")/.." && pwd)"
qa="$(mktemp -d)"
if [[ -n "${PAPER_QA_LOG_DIR:-}" ]]; then
  mkdir -p "$PAPER_QA_LOG_DIR"
  log_dir="$(cd "$PAPER_QA_LOG_DIR" && pwd)"
  trap 'cp -f "$qa"/qa-*.log "$log_dir/" 2>/dev/null || true' EXIT
fi
echo "Isolated $mode QA directory: $qa"
mkdir -p "$qa/plugins"
if [[ -n "${PAPER_QA_PLUGIN_JAR:-}" ]]; then
  cp "$PAPER_QA_PLUGIN_JAR" "$qa/plugins/"
  sha256sum "$PAPER_QA_PLUGIN_JAR"
else
  jars=("$root"/build/libs/EXA-ChestFlow-1*.jar)
  test "${#jars[@]}" = 1
  cp "${jars[0]}" "$qa/plugins/"
  sha256sum "${jars[0]}"
fi
cp "$root"/build/libs/EXA-ChestFlow-QA.jar "$qa/plugins/"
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
port="${PAPER_QA_PORT:-25590}"
[[ "$port" =~ ^[0-9]{4,5}$ ]] && (( 10#$port >= 1024 && 10#$port <= 65535 )) || { echo "Invalid PAPER_QA_PORT"; exit 2; }
ticks="${PAPER_QA_PROFILE_TICKS:-2400}"
[[ "$ticks" =~ ^[1-9][0-9]{2,5}$ ]] && (( 10#$ticks >= 200 && 10#$ticks <= 360000 && 10#$ticks % 2 == 0 )) || { echo "Invalid PAPER_QA_PROFILE_TICKS"; exit 2; }
sample_ticks="${PAPER_QA_PROFILE_SAMPLE_TICKS:-0}"
[[ "$sample_ticks" =~ ^(0|[1-9][0-9]{2,4})$ ]] && (( sample_ticks == 0 || (sample_ticks >= 200 && sample_ticks < 10#$ticks && sample_ticks % 2 == 0 && 10#$ticks % sample_ticks == 0) )) || { echo "Invalid PAPER_QA_PROFILE_SAMPLE_TICKS"; exit 2; }
limit=180
if [[ "$mode" = craft-profile ]]; then
  limit=$((10#$ticks / 10 + 180))
  # The 5-hour profile allows 30 minutes for slower ticks and still returns
  # before the standard hosted runner execution limit.
  (( limit <= 19800 )) || limit=19800
fi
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
for i in "${!phases[@]}"; do
  phase="${phases[i]}"; marker="${markers[i]}"
  java_args=(-Dchestflow.qa.phase="$phase" -Dchestflow.qa.profile-ticks="$ticks" -Dchestflow.qa.profile-sample-ticks="$sample_ticks" -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole)
  if [[ "$mode" = craft-profile && "$sample_ticks" != 0 ]]; then
    # Stream bounded progress to the hosted job while retaining the complete log.
    timeout --kill-after=30s "$limit" java "${java_args[@]}" 2>&1 | tee "qa-$phase.log" | grep --line-buffered -E 'QA (PASS|COMPLETE|PROFILE)' || { tail -100 "qa-$phase.log";exit 1; }
  else
    timeout --kill-after=30s "$limit" java "${java_args[@]}" > "qa-$phase.log" 2>&1 || { tail -100 "qa-$phase.log";exit 1; }
    grep -E 'QA (PASS|COMPLETE|PROFILE)' "qa-$phase.log"
  fi
  grep -q "QA COMPLETE $marker" "qa-$phase.log"
  ! grep -q 'QA FAIL' "qa-$phase.log"
  test ! -e plugins/EXA-ChestFlow/state.running
done
