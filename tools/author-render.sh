#!/usr/bin/env bash
# Draws, for real, the widgets of an application author (src/test/test/atriasoft/ewol/author/AuthorWidgets.java: a widget
# that draws, a container that places and draws its child, a widget that replaces the system drawing as the 3D scene
# of ege does) in a window of OpenGL, then reads the picture of a frame back and checks its pixels at known places
# (AuthorRender). The same widgets are checked without any graphic API by AuthorWidgetTest, in the normal test run.
#
#   ewol/tools/author-render.sh [--no-build] [OUT.png]     (from any folder)
#
#   --no-build   use what is already compiled (target/classes, target/test-classes, target/showcase-cp.txt)
#   OUT.png      where to write the picture (default: target/author-render/author.png)
#
# The window (the SDL3 window of gale, with its own OpenGL context, one sample like the AWT canvas it replaced: tools/sdl-window-env.sh)
# opens in the virtual X server (Xvfb) this script starts for itself (-displayfd: a free display, safe next to other runs), never on
# your screen, with the software OpenGL of Mesa (llvmpipe): the same picture on every machine.
# Needs Xvfb, xdotool (it parks the pointer outside the window) and libSDL3. Exit status: 0 when every pixel is right, 1 when one is wrong, 2 when nothing could be run.
# The JVM is capped at 512 MB (AUTHOR_RENDER_HEAP to change it) and killed after AUTHOR_RENDER_TIMEOUT seconds (60). The log
# shows warnings and errors only; AUTHOR_RENDER_LOGBACK=FILE gives another logback configuration.
set -u

ROOT=$(cd "$(dirname "$0")/.." && pwd)
manifest=$ROOT
while [ "$manifest" != / ] && [ ! -r "$manifest/.island/manifest/java-home.sh" ]; do
	manifest=$(dirname "$manifest")
done
if [ -r "$manifest/.island/manifest/java-home.sh" ]; then
	. "$manifest/.island/manifest/java-home.sh"
elif [ ! -x "${JAVA_HOME:-}/bin/java" ]; then
	echo "author-render: .island/manifest/java-home.sh not found above $ROOT, and no JAVA_HOME set" >&2
	exit 2
fi
command -v Xvfb > /dev/null || { echo "author-render: 'Xvfb' is not installed" >&2; exit 2; }
. "$ROOT/tools/sdl-window-env.sh"
sdl_window_require author-render
export MAVEN_OPTS="${MAVEN_OPTS:--Xmx1g}"

build=1
out=
for arg in "$@"; do
	case "$arg" in
		--no-build) build= ;;
		-h | --help)
			awk 'NR > 1 && /^#/ { sub(/^# ?/, ""); print; next } NR > 1 { exit }' "$0"
			exit 0
			;;
		*) out=$arg ;;
	esac
done
out=${out:-$ROOT/target/author-render/author.png}
mkdir -p "$(dirname "$out")" || exit 2

CP_FILE="$ROOT/target/showcase-cp.txt"
if [ -n "$build" ]; then
	# compiled classes and the list of the libraries (offline: they must be in ~/.m2)
	(cd "$ROOT" && /usr/bin/mvn -o -q test-compile dependency:build-classpath -Dmdep.outputFile=target/showcase-cp.txt) \
		|| { echo "author-render: the build failed" >&2; exit 2; }
fi
[ -f "$CP_FILE" ] && [ -d "$ROOT/target/test-classes" ] || { echo "author-render: nothing is compiled, run it without --no-build" >&2; exit 2; }

# Xvfb picks a free display itself and writes its number
display_file=$(mktemp)
run_dir=$(mktemp -d)
Xvfb -displayfd 3 -screen 0 1280x720x24 -ac +extension GLX +render -noreset -nolisten tcp 3> "$display_file" 2> /dev/null &
xvfb_pid=$!
java_pid=
cleanup() {
	trap - EXIT INT TERM HUP
	[ -n "$java_pid" ] && kill -- "-$java_pid" 2> /dev/null
	sleep 0.5
	[ -n "$java_pid" ] && kill -9 -- "-$java_pid" 2> /dev/null
	kill "$xvfb_pid" 2> /dev/null
	rm -rf "$display_file" "$run_dir"
}
trap cleanup EXIT
trap 'exit 130' INT TERM HUP
for _ in $(seq 50); do
	[ -s "$display_file" ] && break
	sleep 0.1
done
[ -s "$display_file" ] || { echo "author-render: Xvfb did not start" >&2; exit 2; }
export DISPLAY=":$(cat "$display_file")"
unset WAYLAND_DISPLAY
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS="${LP_NUM_THREADS:-2}"
# the screen is 1280x720: the pointer in its corner, outside the window
sdl_window_env author-render "$run_dir" 1279 719

setsid timeout -k 5 "${AUTHOR_RENDER_TIMEOUT:-60}" "$JAVA_HOME/bin/java" "-Xmx${AUTHOR_RENDER_HEAP:-512m}" \
	--enable-native-access=ALL-UNNAMED -Djava.awt.headless=true -Dgale.backend=gl -Dgale.window=sdl -Dgale.gl.samples=1 -Dslf4j.internal.verbosity=WARN "-Dlogback.configurationFile=${AUTHOR_RENDER_LOGBACK:-$ROOT/samples/src/resources/showcase-logback.xml}" \
	-cp "$ROOT/target/test-classes:$ROOT/target/classes:$(cat "$CP_FILE")" \
	test.atriasoft.ewol.author.AuthorRender "$out" &
java_pid=$!
wait "$java_pid"
status=$?
java_pid=
case "$status" in
	0) echo "author-render: PASS (picture: $out)" ;;
	1) echo "author-render: FAIL (picture: $out)" ;;
	*) echo "author-render: no check was made (status $status; 124: no frame was captured in time)"; status=2 ;;
esac
exit "$status"
