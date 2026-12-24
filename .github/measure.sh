#!/bin/bash
# Runs the same game without and with the mod, in turns, and prints what both cost.
# Usage: measure.sh <loader> <minecraft version> <mod jar> [worlds] [memory] [idle] [features]
# Expects headlessmc.jar and run/ as mc-runtime-test leaves them: with its test mod and a small world.
set -eu
trap 'kill $(jobs -p) 2> /dev/null || true' EXIT # after an error a game would keep this step open forever
loader=$1 mc=$2 jar=$3
shift 3
config=run/config/$([ "$loader" = forge ] && echo pureforgerust || echo fabricrust).properties
flags=
mkdir -p test run/config
mv run/mods/mc-runtime-test-*.jar test/
mv run/saves/* world
sed -i '/^renderDistance:/d; /^simulationDistance:/d' run/options.txt
printf 'renderDistance:12\nsimulationDistance:8\n' >> run/options.txt
# The game writes this line when it saves the options. Without it, it converts them like very old ones.
python3 -c "
import gzip, struct
level = gzip.open('world/level.dat').read()
print('version:%d' % struct.unpack_from('>i', level, level.index(b'DataVersion') + 11))
" | tee -a run/options.txt

launch() { # <name> <options for headlessmc>...
	local name=$1
	shift
	xvfb-run -a -s '-screen 0 1280x720x24 +extension GLX +render -noreset' \
		"$HMC_JAVA" -jar headlessmc.jar launch --offline --jvm "-Xmx3G -Xlog:gc,gc+periodic=debug:file=$PWD/$name.gc.txt$flags" "$@" "$loader" "$mc" > "$name.log" 2>&1
}

mods() { # <without|with> [other jars]
	rm -rf run/mods
	mkdir run/mods
	[ "$1" = without ] || cp "$jar" run/mods/
	shift
	[ $# = 0 ] || cp "$@" run/mods/
}

# Time to create a world. The test mod creates it, waits for its chunks and quits.
worlds() {
	for round in 1 2 3; do
		for name in without with; do
			rm -rf run/saves
			mods $name test/*.jar
			launch "new-$name-$round" || echo "exit code $?"
			echo "new world, $name: $(grep -o 'Time elapsed: .*' "new-$name-$round.log")"
		done
	done
}

# Opens the world, or only the title screen before 1.20, and prints what is in memory after some seconds.
open() { # <without|with> <seconds> <name>
	rm -rf run/saves
	mkdir run/saves
	cp -r world run/saves/world
	mods "$1"
	case $mc in
		1.18.2 | 1.19.2) launch "$3" & ;;
		*) launch "$3" --game '--quickPlaySingleplayer world' & ;;
	esac
	sleep "$2"
	pid=$(jcmd -l | grep -viE 'jcmd|headlessmc' | cut -d' ' -f1 | head -1)
	[ -n "$pid" ] || { echo "$3: the game did not start"; return 1; }
	echo "$3: cpu $(ps -o cputimes= -p "$pid") s, process $(($(ps -o rss= -p "$pid") / 1024)) MB, $(grep -o 'Time elapsed: .*' "$3.log" || true)"
	jcmd "$pid" GC.heap_info | sed -n 2p
}

# Loads the world with every optimization on, with all of them off, and with one off at a time.
features() {
	local off key keys
	open with 60 warmup
	kill "$pid"
	wait || true
	keys=$(grep -oE '^[a-z-]+=' $config | tr -d = | grep -v '^native$')
	for round in 1 2; do
		for off in nothing everything $keys; do
			for key in $keys; do
				if [ $off = $key ] || [ $off = everything ]; then echo "$key=false"; fi
			done > $config
			open with 60 "off-$off-$round"
			kill "$pid"
			wait || true
		done
	done
}

# Time to open the world, GAMES times: in turns by chance with every optimization on, with all of them off, or with a
# random half off. A regression over many games shows what each of them adds, which is far less than the difference
# between two games.
opening() {
	local key keys off part
	open with 60 warmup
	kill "$pid"
	wait || true
	keys=$(grep -oE '^[a-z-]+=' $config | tr -d = | grep -v '^native$')
	for game in $(seq "$GAMES"); do
		off=
		part=$((RANDOM % 3)) # 0 is everything on, 1 everything off
		for key in $keys; do
			[ $part = 0 ] || { [ $part = 2 ] && [ $((RANDOM % 2)) = 0 ]; } || off="$off $key"
		done
		printf '%s=false\n' $off > $config
		# Forge saves its settings while it starts and reads them again. A game that asks for one just then ends at once.
		open with 20 opening || continue
		for second in $(seq 60); do
			! grep -q 'Time elapsed' opening.log || break
			sleep 1
		done
		echo "opening: $(grep -o 'Time elapsed: .*' opening.log || true) off:$off"
		kill "$pid"
		wait || true
	done
}

close() { # <name>
	jcmd "$pid" GC.class_histogram > "$1.txt" # collects all garbage first
	sleep 2
	tail -1 "$1.txt" | awk '{printf "  after a full collection: %.1f MB in %d objects, ", $3 / 1048576, $2}'
	echo "process $(($(ps -o rss= -p "$pid") / 1024)) MB, $(awk '$4 ~ /(\.LevelChunk|class_2818)$/ {print $2}' "$1.txt") chunks"
	kill "$pid"
	wait || true
}

memory() {
	open without 150 explore # fills the world up to the render distance
	kill "$pid"
	wait || true
	rm -rf world
	mv run/saves/world world
	for round in 1 2 3; do
		for name in without with; do
			open $name 75 "$name-$round"
			close "$name-$round"
		done
	done
}

# What the process keeps when nobody asks the garbage collector for anything, and how often G1 stops the game.
# GAMES can add with-big-heap, without that optimization, and with-<number>, with another MaxHeapFreeRatio.
idle() {
	local name start cpu game=0
	for name in ${GAMES:-without with}; do
		rm -f $config
		flags=
		case $name in
			with-big-heap) echo shrink-heap=false > $config ;;
			with-*) flags=" -XX:MaxHeapFreeRatio=${name#with-}" ;;
		esac
		open "${name%%-*}" 90 "idle-$name"
		start=$(wc -l < "idle-$name.gc.txt") cpu=$(ps -o cputimes= -p "$pid")
		for minute in $(seq "${MINUTES:-5}"); do
			sleep 60
			echo "  +$minute min: process $(($(ps -o rss= -p "$pid") / 1024)) MB, $(jcmd "$pid" GC.heap_info | sed -n 2p)"
		done
		tail -n "+$((start + 1))" "idle-$name.gc.txt" | awk -v cpu=$(($(ps -o cputimes= -p "$pid") - cpu)) '/Pause/ {
			ms = $NF + 0; count++; total += ms; if (ms > longest) longest = ms
		} END { printf "  in this time: cpu %d s, %d pauses, %.0f ms in total, longest %.0f ms\n", cpu, count, total, longest }'
		echo "  $(jcmd "$pid" System.trim_native_heap | tail -1)"
		close "idle-$name"
		mv "idle-$name.gc.txt" "idle-$name-$((++game)).gc.txt" # the next game may have the same name
	done
}

for what in "$@"; do
	$what
done
