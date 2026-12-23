#!/bin/bash
# Opens the same saved world without and with the mod, in turns, and prints what stays in memory after a full GC.
# Usage: measure.sh <loader> <minecraft version> <mod jar>. Expects headlessmc.jar and run/saves from mc-runtime-test.
set -eu
loader=$1 mc=$2 jar=$3
rm -f run/mods/*.jar
mv run/saves/* run/saves/world
sed -i '/^renderDistance:/d; /^simulationDistance:/d' run/options.txt
printf 'renderDistance:12\nsimulationDistance:8\n' >> run/options.txt

play() { # <seconds> <name>
	xvfb-run -a "$HMC_JAVA" -jar headlessmc.jar launch --offline --no-backup --jvm "-Xmx3G $JVM_FLAGS" \
		--game "--quickPlaySingleplayer world" "$loader" "$mc" > "$2.log" 2>&1 &
	sleep "$1"
	pid=$(jcmd -l | grep -viE 'jcmd|headlessmc.jar' | cut -d' ' -f1 | head -1)
	grep -q 'joined the game' "$2.log" || { tail -50 "$2.log"; exit 1; }
	if [ "$2" != generate ]; then
		jcmd "$pid" GC.run > /dev/null
		sleep 3
		jcmd "$pid" GC.class_histogram > "$2.txt"
		tail -1 "$2.txt" | awk -v n="$2" '{printf "%-10s live heap: %.1f MB in %d objects\n", n, $3 / 1048576, $2}'
		jcmd "$pid" GC.heap_info | grep -E 'heap' | head -1
		grep -E 'VmRSS|VmHWM' "/proc/$pid/status" | tr '\n' ' '; echo
	fi
	kill "$pid"
	wait || true
}

JVM_FLAGS=
play 150 generate
cp -r run/saves/world world
for round in 1 2 3; do
	for name in without with; do
		rm -rf run/saves/world run/mods/*.jar
		cp -r world run/saves/world
		[ $name = without ] || cp "$jar" run/mods/
		play 75 $name-$round
	done
done
