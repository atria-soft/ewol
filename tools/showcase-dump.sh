#!/usr/bin/env bash
# The layout of a Showcase page as text, without a screen: one line per widget, with the problems of the layout flagged
# (CUT, OUT, OVERLAP, TEXT, CONTRAST, FOCUS-HIDDEN: see LayoutDump, and "Checking a layout in text" in doc/GUIDE.md).
#
#   ewol/tools/showcase-dump.sh [--no-build] --page=NAME|N [--theme=T] [--lang=L] [--size=1280x900] [--problems]
#   ewol/tools/showcase-dump.sh [--no-build] --all [--ignore=FLAG[,FLAG]]
#
#   --page=NAME|N        the page: buttons, form, dialogs, files, color, lists, popovers, shapes, images, text, motion,
#                        pages, keys, notes, small, more, cursors, resizable, dates, navigation, code, dragdrop, charts,
#                        progress, windows, media, formats, steps, radial (or 1 to 29); default the first
#   --theme=light|dark|medieval   default light
#   --lang=en|fr         default en
#   --size=WxH           the size of the window, in logical pixels (default 1280x900)
#   --problems           only the widgets that have a flag, each with its path
#   --all                every page x theme (light, dark, medieval) x language (en, fr): prints only the problems, then
#                        "N pages, M problems" (not with --page, --theme, --lang)
#   --ignore=FLAG[,FLAG] leave kinds of problems out of the dump, the count and the exit code: CUT, OUT, OVERLAP, TEXT,
#                        CONTRAST, FOCUS-HIDDEN (for instance --ignore=CONTRAST)
#   --no-build           use what is already compiled
#
# Exit code: 0 when no problem is left, 1 when there are some, 2 for a wrong option (the usage goes to stderr).
#
# Maven runs offline and the tests are not run; the classes are compiled against the working tree of this ewol (as
# showcase.sh does). The JVM is capped at 1 GB (SHOWCASE_HEAP to change it).
set -u

ROOT=$(cd "$(dirname "$0")/.." && pwd)

# java-home.sh is in the manifest folder of the project that holds ewol: found going up from here.
manifest=$ROOT
while [ "$manifest" != / ] && [ ! -r "$manifest/.island/manifest/java-home.sh" ]; do
	manifest=$(dirname "$manifest")
done
[ -r "$manifest/.island/manifest/java-home.sh" ] \
	|| { echo "showcase-dump: .island/manifest/java-home.sh not found above $ROOT" >&2; exit 1; }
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
CLASSES="$SAMPLES/target/showcase-dump-classes"

# Something newer than a stamp file in a folder: the stamp is out of date.
newer() {
	[ -f "$1" ] || return 0
	[ -n "$(find "${@:2}" -type f -newer "$1" -print -quit 2> /dev/null)" ]
}

if [ -n "$build" ]; then
	# ewol: classes and the list of its libraries (offline: the libraries must be in ~/.m2).
	if [ ! -f "$CP_FILE" ] || [ "$ROOT/pom.xml" -nt "$CP_FILE" ] \
		|| newer "$ROOT/target/showcase-ewol.stamp" "$ROOT/src/main" "$ROOT/src/resources"; then
		echo "showcase-dump: compiling ewol..." >&2
		(cd "$ROOT" && "$MVN" -o -q compile dependency:build-classpath -Dmdep.outputFile=target/showcase-cp.txt) \
			|| { echo "showcase-dump: the build of ewol failed" >&2; exit 1; }
		touch "$ROOT/target/showcase-ewol.stamp"
	fi
	[ -f "$CP_FILE" ] || { echo "showcase-dump: no classpath file, build without --no-build" >&2; exit 1; }
	if newer "$CLASSES/.stamp" "$SAMPLES/src/main" "$ROOT/target/showcase-ewol.stamp"; then
		echo "showcase-dump: compiling the Showcase..." >&2
		rm -rf "$CLASSES" && mkdir -p "$CLASSES" \
			&& "$JAVA_HOME/bin/javac" -J-Xmx512m -proc:none -nowarn -d "$CLASSES" \
				-sourcepath "$SAMPLES/src/main" -cp "$ROOT/target/classes:$(cat "$CP_FILE")" \
				"$SAMPLES/src/main/sample/atriasoft/ewol/ShowcaseDump.java" \
			|| { rm -rf "$CLASSES"; echo "showcase-dump: the Showcase does not compile" >&2; exit 1; }
		touch "$CLASSES/.stamp"
	fi
fi
[ -f "$CLASSES/.stamp" ] || { echo "showcase-dump: nothing is compiled yet, run it once without --no-build" >&2; exit 1; }

# No screen: the headless context of ewol (HeadlessUi), the sound off. The file chooser page lists a fixed folder.
exec "$JAVA_HOME/bin/java" "-Xmx${SHOWCASE_HEAP:-1g}" --enable-native-access=ALL-UNNAMED \
	-Djava.awt.headless=true -Dorchestra.backend=null -Dewol.lang=en \
	-Dslf4j.internal.verbosity=WARN -Dlogback.configurationFile=showcase-logback.xml ${LAB_JAVA_OPTS:-} \
	-cp "$CLASSES:$SAMPLES/src/resources:$ROOT/target/classes:$(cat "$CP_FILE")" \
	sample.atriasoft.ewol.ShowcaseDump "--start-dir=$SAMPLES/src/resources" ${app_args[@]+"${app_args[@]}"}
