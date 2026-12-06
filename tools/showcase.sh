#!/usr/bin/env bash
# Compiles ewol and the Showcase (the lab of the widgets), then starts it.
#
#   ewol/tools/showcase.sh [--no-build] [SHOWCASE OPTIONS...]     (from any folder)
#
#   --no-build    start what is already compiled
#
# The options of the Showcase:
#   --theme=light|dark   start in this theme (the top bar switches it live)
#   --lang=en|fr         start in this language (the top bar switches it live)
#   --page=NAME|N        start on a page: buttons, form, dialogs, files, color, lists, popovers, shapes, images, text,
#                        motion, pages, keys, notes, small, more, cursors, resizable, dates, navigation, code, dragdrop,
#                        charts, progress, windows, media, formats, steps, radial, editor (or 1 to 30)
#   --start-dir=PATH     folder where the file chooser opens (default: the home folder)
#   --help               this help
#
#   ewol/tools/showcase.sh --theme=dark --lang=fr --page=form
#
# Maven runs offline and the tests are not run. The Showcase classes are compiled with javac against the
# classes of this ewol (target/classes), not against the ewol installed in ~/.m2: the working tree is what is
# shown, and nothing is installed. The JVM is capped at 512 MB (SHOWCASE_HEAP to change it).
# For a virtual display (screenshots, smoke tests): LAB_COMPILE_ONLY=1 only compiles, LAB_JAVA_OPTS adds
# JVM options (ege/tools/lab-smoke.sh uses both).
set -u

ROOT=$(cd "$(dirname "$0")/.." && pwd)

# java-home.sh is in the manifest folder of the project that holds ewol: found going up from here.
manifest=$ROOT
while [ "$manifest" != / ] && [ ! -r "$manifest/.island/manifest/java-home.sh" ]; do
	manifest=$(dirname "$manifest")
done
[ -r "$manifest/.island/manifest/java-home.sh" ] \
	|| { echo "showcase: .island/manifest/java-home.sh not found above $ROOT" >&2; exit 1; }
. "$manifest/.island/manifest/java-home.sh"
MVN=/usr/bin/mvn
# Maven is a JVM too: never without a ceiling.
export MAVEN_OPTS="${MAVEN_OPTS:--Xmx1g}"

build=1
app_args=()
help=
for arg in "$@"; do
	case "$arg" in
		--no-build) build= ;;
		-h|--help) help=1 ;;
		*) app_args+=("$arg") ;;
	esac
done
if [ -n "$help" ]; then
	awk 'NR > 1 && /^#/ { sub(/^# ?/, ""); print; next } NR > 1 { exit }' "$0"
	exit 0
fi

SAMPLES="$ROOT/samples"
CP_FILE="$ROOT/target/showcase-cp.txt"
CLASSES="$SAMPLES/target/showcase-classes"

# Something newer than a stamp file in a folder: the stamp is out of date.
newer() {
	[ -f "$1" ] || return 0
	[ -n "$(find "${@:2}" -type f -newer "$1" -print -quit 2> /dev/null)" ]
}

if [ -n "$build" ]; then
	# ewol: classes and the list of its libraries (offline: the libraries must be in ~/.m2).
	if [ ! -f "$CP_FILE" ] || [ "$ROOT/pom.xml" -nt "$CP_FILE" ] \
		|| newer "$ROOT/target/showcase-ewol.stamp" "$ROOT/src/main" "$ROOT/src/resources"; then
		echo "showcase: compiling ewol..." >&2
		(cd "$ROOT" && "$MVN" -o -q compile dependency:build-classpath -Dmdep.outputFile=target/showcase-cp.txt) \
			|| { echo "showcase: the build of ewol failed" >&2; exit 1; }
		touch "$ROOT/target/showcase-ewol.stamp"
	fi
	[ -f "$CP_FILE" ] || { echo "showcase: no classpath file, build without --no-build" >&2; exit 1; }
	# The Showcase: the sources of the samples it uses are found from its own (-sourcepath).
	if newer "$CLASSES/.stamp" "$SAMPLES/src/main" "$ROOT/target/showcase-ewol.stamp"; then
		echo "showcase: compiling the Showcase..." >&2
		rm -rf "$CLASSES" && mkdir -p "$CLASSES" \
			&& "$JAVA_HOME/bin/javac" -J-Xmx512m -proc:none -nowarn -d "$CLASSES" \
				-sourcepath "$SAMPLES/src/main" -cp "$ROOT/target/classes:$(cat "$CP_FILE")" \
				"$SAMPLES/src/main/sample/atriasoft/ewol/Showcase.java" \
			|| { rm -rf "$CLASSES"; echo "showcase: the Showcase does not compile" >&2; exit 1; }
		touch "$CLASSES/.stamp"
	fi
fi
[ -f "$CLASSES/.stamp" ] || { echo "showcase: nothing is compiled yet, run it once without --no-build" >&2; exit 1; }

[ -n "${LAB_COMPILE_ONLY:-}" ] && exit 0

# The classes of the Showcase first, then the resources of the samples (translations, test images), then ewol.
# The window class (WM_CLASS, what a taskbar groups the windows by) is set by reflection on the X11 toolkit of the JDK,
# which needs this --add-opens: only under Linux (X11), where it exists; Windows and macOS have no sun.awt.X11 package.
# SHOWCASE_ADD_OPENS=0 leaves it out: the class stays the JDK's, one line in the log.
OPENS=""
if [ "$(uname -s)" = "Linux" ] && [ "${SHOWCASE_ADD_OPENS:-1}" != "0" ]; then
	OPENS="--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED"
fi
# exec: the JVM is this process, whoever started the script can stop it.
# shellcheck disable=SC2086
exec "$JAVA_HOME/bin/java" "-Xmx${SHOWCASE_HEAP:-512m}" --enable-native-access=ALL-UNNAMED $OPENS \
	-Dslf4j.internal.verbosity=WARN -Dlogback.configurationFile=showcase-logback.xml ${LAB_JAVA_OPTS:-} \
	-cp "$CLASSES:$SAMPLES/src/resources:$ROOT/target/classes:$(cat "$CP_FILE")" \
	sample.atriasoft.ewol.Showcase ${app_args[@]+"${app_args[@]}"}
