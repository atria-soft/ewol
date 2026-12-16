#!/usr/bin/env bash
# Makes the showcase site of ewol: a picture of every entry of the gallery (samples/.../gallery) in each theme (light and
# dark), a GIF for the entries that have a scenario, and the four pages (index.html: the components, concepts.html,
# ai.html: building an interface with an AI, examples.html: the examples of doc/GUIDE.md) with style.css, site.js and
# site.json.
#
#   ewol/tools/site-capture.sh [--no-build] [--only=ID[,ID]] [--theme=T[,T]] [--no-gif] [--page-only] [--ref=REF] [--version=V] [--out=DIR]   (from any folder)
#
#   --no-build        use what is already compiled (target/classes, samples/target/site-classes, target/showcase-cp.txt)
#   --only=ID[,ID]    only these entries (the others keep their pictures in DIR); the page lists every entry
#   --theme=T[,T]     only these themes: light, dark (default: both)
#   --no-gif          stills only
#   --page-only       write the pages again from the pictures already in DIR: no window, no Xvfb, no capture (seconds;
#                     what changed is compiled first unless --no-build; --only and --theme do not apply)
#   --ref=REF         the branch or tag the links to the docs of the repository point to (default: develop)
#   --version=V       the version the pages show (default: version.txt; a release gives its own)
#   --out=DIR         where the site is written (default: target/site)
#
# Without --page-only, the window (the SDL3 window of gale, with its own OpenGL context, one sample like the AWT canvas it replaced: tools/sdl-window-env.sh)
# opens in the virtual X server (Xvfb) this script starts for itself (-displayfd: a free display, safe next to other runs), never on
# your screen, with the software OpenGL of Mesa (llvmpipe): the same pictures on every machine.
# Needs Xvfb, xdotool (it parks the pointer outside the window), libSDL3, and ffmpeg for the GIF (without it the stills are made and the tool says so).
# The JVM is capped at 1 GB (SITE_CAPTURE_HEAP to change it) and killed after SITE_CAPTURE_TIMEOUT seconds (3600).
# Exit status: 0 when every picture is made, 1 when an entry failed (the others and the page are written), 2 when
# nothing could be run. To publish: tools/site-publish.sh.
set -u

ROOT=$(cd "$(dirname "$0")/.." && pwd)
manifest=$ROOT
while [ "$manifest" != / ] && [ ! -r "$manifest/.island/manifest/java-home.sh" ]; do
	manifest=$(dirname "$manifest")
done
if [ -r "$manifest/.island/manifest/java-home.sh" ]; then
	. "$manifest/.island/manifest/java-home.sh"
elif [ ! -x "${JAVA_HOME:-}/bin/java" ]; then
	echo "site-capture: .island/manifest/java-home.sh not found above $ROOT, and no JAVA_HOME set" >&2
	exit 2
fi
MVN=/usr/bin/mvn
# Maven is a JVM too: never without a ceiling.
export MAVEN_OPTS="${MAVEN_OPTS:--Xmx1g}"

build=1
page_only=
version=
app_args=()
out=$ROOT/target/site
for arg in "$@"; do
	case "$arg" in
		--no-build) build= ;;
		--out=*) out=${arg#--out=} ;;
		--version=*) version=${arg#--version=} ;;
		--page-only) page_only=1; app_args+=("$arg") ;;
		-h | --help)
			awk 'NR > 1 && /^#/ { sub(/^# ?/, ""); print; next } NR > 1 { exit }' "$0"
			exit 0
			;;
		*) app_args+=("$arg") ;;
	esac
done
if [ -z "$page_only" ]; then
	command -v Xvfb > /dev/null || { echo "site-capture: 'Xvfb' is not installed" >&2; exit 2; }
	. "$ROOT/tools/sdl-window-env.sh"
	sdl_window_require site-capture
fi
mkdir -p "$out" || exit 2
out=$(cd "$out" && pwd)

SAMPLES="$ROOT/samples"
CP_FILE="$ROOT/target/showcase-cp.txt"
CLASSES="$SAMPLES/target/site-classes"

# Something newer than a stamp file in a folder: the stamp is out of date.
newer() {
	[ -f "$1" ] || return 0
	[ -n "$(find "${@:2}" -type f -newer "$1" -print -quit 2> /dev/null)" ]
}

if [ -n "$build" ]; then
	# ewol: classes and the list of its libraries (offline: the libraries must be in ~/.m2).
	if [ ! -f "$CP_FILE" ] || [ "$ROOT/pom.xml" -nt "$CP_FILE" ] \
		|| newer "$ROOT/target/showcase-ewol.stamp" "$ROOT/src/main" "$ROOT/src/resources"; then
		echo "site-capture: compiling ewol..." >&2
		(cd "$ROOT" && "$MVN" -o -q compile dependency:build-classpath -Dmdep.outputFile=target/showcase-cp.txt) \
			|| { echo "site-capture: the build of ewol failed" >&2; exit 2; }
		touch "$ROOT/target/showcase-ewol.stamp"
	fi
	[ -f "$CP_FILE" ] || { echo "site-capture: no classpath file, build without --no-build" >&2; exit 2; }
	# the tool: the sources of the gallery it uses are found from its own (-sourcepath), as the Showcase does
	if newer "$CLASSES/.stamp" "$SAMPLES/src/main" "$ROOT/target/showcase-ewol.stamp"; then
		echo "site-capture: compiling the site tool..." >&2
		rm -rf "$CLASSES" && mkdir -p "$CLASSES" \
			&& "$JAVA_HOME/bin/javac" -J-Xmx512m -proc:none -nowarn -d "$CLASSES" \
				-sourcepath "$SAMPLES/src/main" -cp "$ROOT/target/classes:$(cat "$CP_FILE")" \
				"$SAMPLES/src/main/sample/atriasoft/ewol/site/SiteCapture.java" \
			|| { rm -rf "$CLASSES"; echo "site-capture: the site tool does not compile" >&2; exit 2; }
		touch "$CLASSES/.stamp"
	fi
fi
[ -f "$CLASSES/.stamp" ] || { echo "site-capture: nothing is compiled yet, run it once without --no-build" >&2; exit 2; }

VERSION=${version:-$(cat "$ROOT/version.txt" 2> /dev/null || echo unknown)}
CP="$CLASSES:$SAMPLES/src/resources:$SAMPLES/src/main:$ROOT/target/classes:$(cat "$CP_FILE")"
common=(-Dslf4j.internal.verbosity=WARN "-Dlogback.configurationFile=$SAMPLES/src/resources/showcase-logback.xml"
	"-Dsite.version=$VERSION" -Djava.awt.headless=true)

if [ -n "$page_only" ]; then
	# no window: the pages are written from the pictures that DIR holds
	"$JAVA_HOME/bin/java" "-Xmx${SITE_CAPTURE_HEAP:-1g}" --enable-native-access=ALL-UNNAMED "${common[@]}" -cp "$CP" \
		sample.atriasoft.ewol.site.SiteCapture "--out=$out" "--repo=$ROOT" ${app_args[@]+"${app_args[@]}"}
	status=$?
	[ "$status" = 0 ] && echo "site-capture: pages written: $out/index.html" || echo "site-capture: the pages could not be written" >&2
	exit "$status"
fi

# Xvfb picks a free display itself and writes its number
display_file=$(mktemp)
run_dir=$(mktemp -d)
Xvfb -displayfd 3 -screen 0 1280x1024x24 -ac +extension GLX +render -noreset -nolisten tcp 3> "$display_file" 2> /dev/null &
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
[ -s "$display_file" ] || { echo "site-capture: Xvfb did not start" >&2; exit 2; }
export DISPLAY=":$(cat "$display_file")"
unset WAYLAND_DISPLAY
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS="${LP_NUM_THREADS:-2}"
# the screen is 1280x1024: the pointer in its corner, outside the window
sdl_window_env site-capture "$run_dir" 1279 1023

setsid timeout -k 5 "${SITE_CAPTURE_TIMEOUT:-3600}" "$JAVA_HOME/bin/java" "-Xmx${SITE_CAPTURE_HEAP:-1g}" \
	--enable-native-access=ALL-UNNAMED -Dgale.backend=gl -Dgale.window=sdl -Dgale.gl.samples=1 "${common[@]}" -cp "$CP" \
	sample.atriasoft.ewol.site.SiteCapture "--out=$out" "--repo=$ROOT" ${app_args[@]+"${app_args[@]}"} &
java_pid=$!
wait "$java_pid"
status=$?
java_pid=
case "$status" in
	0) echo "site-capture: done: $out/index.html" ;;
	1) echo "site-capture: some entries failed (see above); the rest is in $out" ;;
	124) echo "site-capture: timeout" >&2; status=2 ;;
	*) echo "site-capture: no site was made (status $status)" >&2; status=2 ;;
esac
exit "$status"
