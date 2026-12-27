#!/usr/bin/env bash
# Run only on an isolated Linux test machine.
set -euo pipefail
core=$(realpath "$1")
lab=$(realpath "$2")
root=$(realpath -m "$3")
mkdir "$root"
cd "$(dirname "$0")/.."
bash build.sh "$core"
mkdir "$root/plugins"
mkdir -p "$root/plugins/PlaceholderAPI/expansions"
bash example/build.sh "$core" "$root/plugins/PlaceholderAPI/expansions/Welcome.jar"
cp dist/PlaceholderAPI-2.0.0.jar "$root/plugins/"
bash tests/probe.sh "$core" "$root/plugins/Probe.jar"
cp "$core" "$root/MOT-source.jar"
bash "$lab/plugin.sh" "$root"
cp "$root/MotPerf.jar" "$root/plugins/"
cp "$lab/../../distribution/nukkit-mot.yml" "$root/"
cp "$lab/local.properties.example" "$root/server.properties"
grep -qx 'server-ip=127.0.0.1' "$root/server.properties"
cp "$lab"/{go.mod,go.sum,main.go} "$root/"
patch -o "$root/client.go" "$root/main.go" < tests/client.patch
cd "$root"
go build -buildvcs=false -o client client.go
mkfifo console
exec 3<>console
java -XX:ActiveProcessorCount=2 -Xmx2400m -jar MOT-source.jar <&3 >server.log 2>&1 &
pid=$!
trap 'echo stop >&3' EXIT
for i in {1..60}; do grep -q 'Done (' server.log && break; sleep 1; done
grep -q 'Done (' server.log
sleep 2
./client 10 >clients.log 2>&1 &
bot=$!
echo -e 'papi list\nplaceholderapi info demo\npapi parse server %demo_OK% %unknown_value%' >&3
for i in {1..20}; do grep -q 'PASS player Active1$' server.log && break; sleep 1; done
echo 'papi parse Active1 %player_name% %player_world% %player_ping% %mot_limit% %player_radius%' >&3
f=plugins/PlaceholderAPI/constants.properties
cp "$f" orig
echo 'brand=Тест' >"$f"
echo -e 'papi reload\npapi parse server %custom_brand%' >&3
sleep 1
echo 'bad!=0' >"$f"
echo -e 'papi reload\npapi parse server %custom_brand%' >&3
sleep 1
cp orig "$f"
echo -e 'papi reload\npapi parse server %custom_brand%' >&3
wait "$bot"
echo stop >&3
wait "$pid"
trap - EXIT
grep -q 'PASS owner cleanup' server.log
grep -q 'PASS registry' server.log
grep -q 'value-OK %unknown_value%' server.log
grep -q 'Active1 world' server.log
grep -q 'сохранены предыдущие значения' server.log
test "$(grep -c 'Тест' server.log)" = 2
test "$(grep -c 'PASS player' server.log)" = 10
test "$(grep -c 'Нет права papi.reload' clients.log)" = 20
test "$(grep -c 'Нет права papi.others' clients.log)" = 10
for i in {1..10}; do grep -q "^$i PAPI=Active$i|world|[0-9]" clients.log; done
if grep -E 'ERROR|AssertionError' server.log; then exit 1; fi
echo "PASS: MOT + 10 clients"
grep -q 'PASS PvP' server.log
test "$(grep -c 'ASYNC Active' server.log)" = 10
java -XX:ActiveProcessorCount=2 -Xmx2400m -jar MOT-source.jar <&3 >restart.log 2>&1 &
pid=$!
trap 'echo stop >&3' EXIT
for i in {1..60}; do grep -q 'Done (' restart.log && break; sleep 1; done
echo -e 'papi skills Active1\npapi skils Active2\npapi offline Active1 OFFLINE=%skills_kills%/%skills_blocks_placed%/%skills_online%\npapi cloud list' >&3
sleep 1
echo stop >&3
wait "$pid"
trap - EXIT
grep -q 'Active1 | PvP: 1' restart.log
grep -q 'Active2 | PvP: 0 | Смерти: 1' restart.log
grep -q 'OFFLINE=1/1/false' restart.log
grep -q 'Каталог пуст' restart.log
if grep -E 'ERROR|AssertionError' restart.log; then exit 1; fi
echo "PASS: restart + offline stats"
