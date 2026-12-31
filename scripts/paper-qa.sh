#!/usr/bin/env bash
set -euo pipefail
test "${RUN_PAPER_QA_EULA:-}" = true || { echo "Read https://www.minecraft.net/en-us/eula and set RUN_PAPER_QA_EULA=true only if you agree."; exit 2; }
root="$(cd "$(dirname "$0")/.." && pwd)"
qa="$(mktemp -d)"
echo "Isolated QA server directory: $qa"
mkdir -p "$qa/plugins"
cp "$root"/build/libs/EXA-ChestFlow-*.jar "$qa/plugins/"
# Both the release and the QA harness are installed exclusively in this isolated directory.
cd "$qa"
curl -fsSL --retry 2 -A 'EXA-ChestFlow-QA/1.0 (https://github.com/Exadious/EXA-ChestFlow)' https://fill-data.papermc.io/v1/objects/4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80/paper-26.3-278.jar -o paper.jar
echo '4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80  paper.jar' | sha256sum -c -
printf 'eula=true\n' > eula.txt
cat > server.properties <<'PROPERTIES'
server-ip=127.0.0.1
server-port=25579
online-mode=false
enforce-secure-profile=false
enable-rcon=false
level-type=minecraft:flat
difficulty=peaceful
spawn-protection=0
view-distance=3
simulation-distance=3
PROPERTIES
# Specify a distinct loopback port if another isolated QA process is already running.
port="${PAPER_QA_PORT:-25579}"
[[ "$port" =~ ^[0-9]{4,5}$ ]] && (( 10#$port >= 1024 && 10#$port <= 65535 )) || { echo "Invalid PAPER_QA_PORT"; exit 2; }
sed -i "s/^server-port=25579$/server-port=$port/" server.properties
for phase in 1 2; do
  timeout 180 java -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > "qa-phase$phase.log" 2>&1 || { tail -100 "qa-phase$phase.log"; exit 1; }
  grep -E 'QA (PASS|COMPLETE|BENCHMARK)' "qa-phase$phase.log"
  grep -q "QA COMPLETE PHASE$phase" "qa-phase$phase.log"
  ! grep -q 'QA FAIL' "qa-phase$phase.log"
done
# The first two runs create spigot.yml. Always tick test mobs even with no logged-in player.
# Only this isolated world is modified.
sed -i '/    entity-activation-range:/,/      wake-up-inactive:/ s/^      \(animals\|monsters\|raiders\|misc\|water\|villagers\|flying-monsters\): [0-9][0-9]*$/      \1: 0/' spigot.yml
timeout 180 java -Dchestflow.qa.phase=golem -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-golem.log 2>&1 || { tail -100 qa-golem.log; exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-golem.log
grep -q 'QA COMPLETE GOLEM' qa-golem.log
! grep -q 'QA FAIL' qa-golem.log
timeout 180 java -Dchestflow.qa.phase=golem-multi -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-golem-multi.log 2>&1 || { tail -100 qa-golem-multi.log; exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-golem-multi.log
grep -q 'QA COMPLETE GOLEM_MULTI' qa-golem-multi.log
! grep -q 'QA FAIL' qa-golem-multi.log
timeout 180 java -Dchestflow.qa.phase=cart -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-cart.log 2>&1 || { tail -100 qa-cart.log; exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-cart.log
grep -q 'QA COMPLETE CART' qa-cart.log
! grep -q 'QA FAIL' qa-cart.log
timeout 180 java -Dchestflow.qa.phase=batch -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-batch.log 2>&1 || { tail -100 qa-batch.log; exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-batch.log
grep -q 'QA COMPLETE BATCH' qa-batch.log
! grep -q 'QA FAIL' qa-batch.log
timeout 180 java -Dchestflow.qa.phase=filter-overflow -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-filter-overflow.log 2>&1 || { tail -100 qa-filter-overflow.log; exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-filter-overflow.log
grep -q 'QA COMPLETE FILTER_OVERFLOW' qa-filter-overflow.log
! grep -q 'QA FAIL' qa-filter-overflow.log
timeout 180 java -Dchestflow.qa.phase=furnace -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-furnace.log 2>&1 || { tail -100 qa-furnace.log; exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-furnace.log
grep -q 'QA COMPLETE FURNACE' qa-furnace.log
! grep -q 'QA FAIL' qa-furnace.log
timeout 180 java -Dchestflow.qa.phase=pages -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-pages.log 2>&1 || { tail -100 qa-pages.log;exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-pages.log
grep -q 'QA COMPLETE PAGES' qa-pages.log
! grep -q 'QA FAIL' qa-pages.log
timeout 180 java -Dchestflow.qa.phase=boosted -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-boosted.log 2>&1 || { tail -100 qa-boosted.log;exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-boosted.log
grep -q 'QA COMPLETE BOOSTED' qa-boosted.log
! grep -q 'QA FAIL' qa-boosted.log
timeout 180 java -Dchestflow.qa.phase=variants -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-variants.log 2>&1 || { tail -100 qa-variants.log;exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-variants.log
grep -q 'QA COMPLETE VARIANTS' qa-variants.log
! grep -q 'QA FAIL' qa-variants.log
# All normal shutdowns must remove the dirty marker.
state=plugins/EXA-ChestFlow/state.yml
marker=plugins/EXA-ChestFlow/state.running
test -f "$state"
test ! -e "$marker"
# Deliberate abrupt termination of only this fresh loopback test server.
# Do not run these commands against a real server.
java -Dchestflow.qa.phase=abrupt-stop -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-abrupt-stop.log 2>&1 &
pid=$!
trap 'if kill -0 "$pid" 2>/dev/null; then kill "$pid" 2>/dev/null || true; fi' EXIT
for i in $(seq 1 180); do
  if grep -q 'QA READY FOR ABRUPT STOP' qa-abrupt-stop.log; then break; fi
  if ! kill -0 "$pid" 2>/dev/null; then tail -100 qa-abrupt-stop.log; exit 1; fi
  sleep 1
done
grep -q 'QA READY FOR ABRUPT STOP' qa-abrupt-stop.log || { tail -100 qa-abrupt-stop.log; exit 1; }
grep -E 'QA (PASS|READY)' qa-abrupt-stop.log
kill -KILL "$pid"
set +e
wait "$pid"
status=$?
set -e
trap - EXIT
test "$status" -eq 137
test -f "$marker"
sha256sum "$state" "$marker" > before-quarantine.sha256
timeout 180 java -Dchestflow.qa.phase=quarantine -Dterminal.jline=false -Dterminal.ansi=false -Xms512M -Xmx1500M -jar paper.jar --nogui --noconsole > qa-quarantine.log 2>&1 || { tail -100 qa-quarantine.log; exit 1; }
grep -E 'QA (PASS|COMPLETE)' qa-quarantine.log
grep -q 'QA COMPLETE QUARANTINE' qa-quarantine.log
! grep -q 'QA FAIL' qa-quarantine.log
sha256sum -c before-quarantine.sha256
