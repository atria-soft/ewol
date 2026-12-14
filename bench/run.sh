#!/usr/bin/env bash
# Run the hidden acceptance test of a bench task on the sources of an agent.
#
#   bench/run.sh TASK DIR        TASK = 1..10 (01, 02...), DIR = the work dir of the agent
#
# DIR/src/**/*.java      the sources (the screen of task NN is bench.TaskNN: DIR/src/bench/TaskNN.java)
# DIR/resources/         the resources of the classpath (translations, themes, images)
# DIR/.bench-build/      what this script builds (never anywhere else)
#
# Prints the compile errors (file:line: message, at most 30 lines), the failed assertions, then PASS or FAIL.
# Exit code 0 on PASS. One JVM at a time, heap capped (BENCH_XMX, 1g by default).
set -u

here=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
ewol=$(dirname "$here")

if [ $# -ne 2 ]; then
	echo "usage: $0 TASK DIR (TASK 1..10, DIR: your work dir holding src/ and resources/)" >&2
	exit 2
fi
num=$(printf '%02d' "$((10#$1))" 2> /dev/null) || { echo "TASK must be a number from 1 to 10" >&2; exit 2; }
dir=$(cd "$2" 2> /dev/null && pwd) || { echo "DIR $2 does not exist" >&2; exit 2; }
acceptance="$here/acceptance/$num"
[ -d "$acceptance" ] || { echo "no task $num (no $acceptance)" >&2; exit 2; }

# shellcheck disable=SC1091
. "$ewol/../.island/manifest/java-home.sh" || exit 2
xmx=${BENCH_XMX:-1g}
start=$(date +%s)
build="$dir/.bench-build"
rm -rf "$build"
mkdir -p "$build/classes" "$build/acc" "$build/mutants"

# ---- the classpath of ewol, cached in bench/.cp (not committed) ----
# The version ewol develops: its version.txt, '-dev' written '-SNAPSHOT' as in its pom.
version=$(sed 's/-dev$/-SNAPSHOT/' "$ewol/version.txt")
jar="$HOME/.m2/repository/org/atriasoft/ewol/$version/ewol-$version.jar"
if [ ! -f "$here/.cp" ]; then
	(
		cd "$ewol" || exit 1
		MAVEN_OPTS=-Xmx1g "${MVN:-/usr/bin/mvn}" -o -q dependency:build-classpath -Dmdep.outputFile="$here/.cp.deps" \
			-Dmdep.includeScope=test > "$here/.cp.log" 2>&1
	) || { echo "FAIL: could not compute the classpath (see bench/.cp.log)"; exit 2; }
	m2="$HOME/.m2/repository/org/junit"
	junit=6.1.0-M1
	{
		cat "$here/.cp.deps"
		echo ":$jar"
		echo ":$m2/jupiter/junit-jupiter-engine/$junit/junit-jupiter-engine-$junit.jar"
		echo ":$m2/platform/junit-platform-engine/$junit/junit-platform-engine-$junit.jar"
		echo ":$m2/platform/junit-platform-launcher/$junit/junit-platform-launcher-$junit.jar"
	} | tr -d '\n' > "$here/.cp"
	rm -f "$here/.cp.deps"
fi
cp=$(cat "$here/.cp")
if [ ! -f "$jar" ]; then
	echo "FAIL: ewol is not installed ($jar): in ewol/, mvn -o -q install -DskipTests" >&2
	exit 2
fi
if [ -n "$(find "$ewol/src/main" "$ewol/src/resources" -newer "$jar" -type f -print -quit 2> /dev/null)" ]; then
	echo "note: ewol's sources are newer than its installed jar (mvn -o -q install -DskipTests in ewol/ to test them)" >&2
fi

# javac errors, short: file:line: message (+ the symbol and location lines), at most 30 lines
short_errors() {
	local log=$1
	grep -E '(error:|^ +(symbol|location):)' "$log" | sed -E "s#^$dir/##; s#^src/##; s#: error:#:#" | head -n 30
	local total
	total=$(grep -c 'error:' "$log")
	if [ "$total" -gt 12 ]; then
		echo "... $total errors in all"
	fi
}

compile() { # out classpath sources...
	local out=$1 path=$2
	shift 2
	"$JAVA_HOME/bin/javac" -proc:none -Xlint:none -Xdiags:compact -encoding UTF-8 -d "$out" -cp "$path" "$@" > "$build/javac.log" 2>&1
}

finish() {
	local code=$1 label=$2
	echo "$label ($(($(date +%s) - start)) s)"
	exit "$code"
}

# ---- the sources of the agent (and what the task provides) ----
mapfile -t sources < <(find "$dir/src" -name '*.java' -not -path '*/.bench-build/*' 2> /dev/null | sort)
provided="$here/provided/$num"
if [ -d "$provided" ]; then
	mapfile -t given < <(find "$provided" -name '*.java' | sort)
	sources+=("${given[@]}")
fi
if [ ${#sources[@]} -eq 0 ]; then
	echo "no source: write src/bench/Task$num.java in $dir"
	finish 1 FAIL
fi
if ! compile "$build/classes" "$cp" "${sources[@]}"; then
	short_errors "$build/javac.log"
	finish 1 "FAIL: does not compile"
fi

# ---- the acceptance tests (hidden), the runner ----
mapfile -t tests < <(find "$here/support" "$here/runner" "$acceptance" -name '*.java' -not -path '*/mutants/*' | sort)
if ! compile "$build/acc" "$cp" "${tests[@]}"; then
	echo "the acceptance test does not compile (bench bug):"
	short_errors "$build/javac.log"
	finish 2 "ERROR"
fi

resources=""
[ -d "$dir/resources" ] && resources="$dir/resources:"
java_run() { # classpath-prefix args...
	local prefix=$1
	shift
	timeout "${BENCH_TIMEOUT:-240}" "$JAVA_HOME/bin/java" -Xmx"$xmx" -ea --enable-native-access=ALL-UNNAMED \
		-Djava.awt.headless=true -Dewol.lang=en -Dbench.src="$dir/src" -Dorg.slf4j.simpleLogger.defaultLogLevel=error \
		-cp "$prefix$build/acc:$build/classes:$resources$cp" "$@" 2>&1 \
		| grep -v -E '^Picked up JAVA_TOOL_OPTIONS|^[0-9]{2}:[0-9]{2}:[0-9]{2}\.[0-9]+ \['
	return "${PIPESTATUS[0]}"
}

if [ "$num" != 10 ]; then
	java_run "" bench.runner.BenchRunner "bench.acceptance.Task${num}Acceptance" | head -n 60
	code=${PIPESTATUS[0]}
	if [ "$code" -eq 0 ]; then finish 0 PASS; fi
	if [ "$code" -eq 124 ]; then echo "timeout (the test never ended)"; fi
	finish 1 FAIL
fi

# ---- task 10: the tests of the agent must pass on the screen, and fail on each mutant ----
echo "tests of the agent on the correct screen:"
java_run "" bench.runner.BenchRunner bench.Task10Test | head -n 40
code=${PIPESTATUS[0]}
if [ "$code" -ne 0 ]; then
	finish 1 "FAIL: your tests do not pass on the correct screen"
fi
missed=0
for mutant in "$acceptance"/mutants/*/; do
	name=$(basename "$mutant")
	mkdir -p "$build/mutants/$name"
	mapfile -t msrc < <(find "$mutant" -name '*.java')
	if ! compile "$build/mutants/$name" "$build/classes:$cp" "${msrc[@]}"; then
		echo "mutant $name does not compile (bench bug)"
		short_errors "$build/javac.log"
		finish 2 ERROR
	fi
	java_run "$build/mutants/$name:" bench.runner.BenchRunner --expect-fail bench.Task10Test > "$build/mutant.log"
	if [ $? -eq 0 ]; then
		echo "broken screen $name: caught"
	else
		missed=$((missed + 1))
		echo "broken screen $name: NOT caught (all your tests passed on it)"
	fi
done
if [ "$missed" -ne 0 ]; then
	finish 1 "FAIL: your tests did not catch $missed broken version(s) of the screen (a test that asserts nothing passes)"
fi
finish 0 PASS
