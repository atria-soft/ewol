#!/usr/bin/env bash
# Reference images of the interface of ewol: the safety net of the move of ewol onto the render API (gale/doc/RENDER_R4_EWOL.md,
# lot R4.2). Each scene is a window of 960x540 pixels with a fixed content, theme and scale, the animations off (the clock of the
# one scene that moves is frozen) and no focus (src/test/test/atriasoft/ewol/reference, UiReferenceApplication), drawn in its own
# virtual X server (Xvfb) with the software OpenGL of Mesa (llvmpipe): the same pictures on every machine, whatever the graphics
# card. Each scene is drawn twice in a run (three frames apart) and the two pictures must be the same, to the pixel.
#
#   tools/ui-reference.sh record  [SCENE...]   draws the scenes into the reference folder (the picture, the mask of its text
#                                              edges, the bounds); each is drawn twice more, in two runs, and the pictures must be equal
#   tools/ui-reference.sh compare [SCENE...]   draws them again into OUTDIR and compares each with its reference: PASS or FAIL per
#                                              scene, a diff image on failure
#   tools/ui-reference.sh selftest             checks the counts on synthetic pictures (ImageMagick alone)
#
# Without SCENE every scene is played (UI_SCENES narrows the list): buttons_light buttons_dark buttons_medieval form_light
# form_dark form_medieval text images lists popovers dialogs motion tooltip inspector scale_150 glyph author. A SCENE that is not
# one of them is refused before anything is deleted or launched.
#
# What passes. A pixel differs when one of its channels (red, green, blue, alpha) differs at all (fuzz 0), each counts once, however
# far apart. Not compare -metric AE: ImageMagick 7 weighs each pixel by its difference there (20 pixels one level apart give 0.026,
# printed as 0). The rule is the one of decision Q-R4-12 (c) of gale/doc/RENDER_R4_EWOL.md:
#   - everywhere but on the edges of the glyphs of a text: 0 pixel (UI_OUTSIDE_PIXELS=0, not to be raised without agreement);
#   - on the edges of the glyphs of a text, and only there: at most the pixels of the mask of the scene, each by at most UI_EDGE_LEVELS
#     levels of 8 bits (default 6, "a few"; UI_EDGE_LEVELS=0 asks 0 pixel there too, the check of the lots that must not move a pixel
#     of text). This is the room a change of the filtering of the text may use; a pixel of the glyphs that moves by more, or any
#     pixel elsewhere, fails and is shown.
# The mask is derived from the render itself, at record time: the scene is drawn once more with the atlas of the fonts turned into a
# black and white one (a texel of a glyph fully covered as soon as it is covered at all; --atlas=binary of the application); the
# pixels that differ from the normal picture are the edges of the glyphs (and of the shadows, outlines and glows built on them, which
# read the same atlas), grown by one pixel in every direction (a filtering that reads the next texel). The mask is a picture of the
# reference folder (masks/SCENE.png, white = edge) and its pixel count is written in text-edges.txt: a mask that no longer has its
# count fails. A scene without text has an empty mask, and the strict rule. The bounds are listed by every compare.
#
# Needs a build of the module with its test classes (mvn -o test-compile), Xvfb, ss (iproute2) and ImageMagick 7 (magick).
# Exit status: 0 when every scene passed (or was recorded), 1 otherwise, 2 for a wrong use or a missing tool.
#
# Environment:
#   REF_DIR=DIR       the reference folder (default tools/ui-reference, in the repository: they are committed)
#   OUTDIR=DIR        where compare draws, with the logs and the diff images (default target/ui-reference)
#   UI_EDGE_LEVELS=N  levels a pixel of the edges of the glyphs may differ by (default 6; 0: none)
#   UI_OUTSIDE_PIXELS=N  pixels that may differ outside the edges of the glyphs (default 0)
#   UI_TIMEOUT=S      seconds a scene may take before it is killed (default 120)
#   UI_HEAP           heap of the application (default 1g)
#   MAVEN_ARGS        given to the Maven call that writes the classpath (target/ui-reference-cp.txt), once
#   MAVEN_OPTS        the heap of that Maven call (-Xmx512m is added when it has none)
# The pictures do not depend on the machine nor on the session: the locale (C.UTF-8) and the language of the JVM (en, US, UTC) are
# fixed, GDK_SCALE, GDK_DPI_SCALE, J2D_UISCALE, JAVA_TOOL_OPTIONS, _JAVA_OPTIONS and JDK_JAVA_OPTIONS are cleared and the scale of
# Java 2D is 1 (-Dsun.java2d.uiScale=1).
# The application runs with an empty user folder (OUTDIR/home/SCENE), its own session of nothing: the X server is its own
# (-displayfd, never :99 or :101, checked with ss), there is no session bus (an address to a socket that does not exist), no input
# method, an empty runtime directory, and the software GL only.
# Heavy: run it as `lourd -c tools/ui-reference.sh compare`, its output in a file.
set -u

MODE=${1:-}
case "$MODE" in
	record | compare | selftest) shift ;;
	*)
		sed -n '2,/^set -u$/{/^set -u$/!p}' "$0" | sed 's/^# \{0,1\}//'
		exit 2
		;;
esac

# differ REFERENCE CURRENT DIFF: prints "COUNT LEVELS". COUNT is the number of pixels of which a channel (red, green, blue or alpha)
# differs at all, each pixel counted once however far apart; LEVELS is the largest difference of a channel, in levels of 8 bits.
# Writes DIFF (the reference faded, the different pixels in red). Returns 1 with the reason when the two pictures cannot be compared
# (unreadable, not the same size). Each picture is read as red, green, blue and alpha (a grey picture as red = green = blue, no alpha
# as opaque), its four channels side by side; the difference of the two is cut back into four, whose maximum is the largest
# difference of a channel of each pixel; the threshold keeps the pixels above 0, the mean of the mask times the area counts them.
differ() {
	local sizes out count levels
	sizes=$(magick identify -format '%wx%h ' "$1" "$2" 2>&1) || { echo "cannot compare: $(head -1 <<< "$sizes")"; return 1; }
	read -r -a sizes <<< "$sizes"
	if [ ${#sizes[@]} -ne 2 ] || [ "${sizes[0]}" != "${sizes[1]}" ]; then
		echo "cannot compare: the pictures are ${sizes[*]}"
		return 1
	fi
	out=$(magick \( "$1" -colorspace sRGB -alpha set -separate +append \) \
		\( "$2" -colorspace sRGB -alpha set -separate +append \) \
		-compose difference -composite -crop 4x1@ +repage -evaluate-sequence max -precision 16 \
		-format 'levels=%[fx:round(maxima*255)]\n' -write info: \
		-threshold 0 -format 'count=%[fx:round(mean*w*h)]\n' -write info: \
		-background red -alpha shape \( "$1" -colorspace sRGB -alpha off -fill white -colorize 75% \) +swap \
		-compose over -composite "$3" 2>&1) || { echo "cannot compare: $(head -1 <<< "$out")"; return 1; }
	count=$(sed -n 's/^count=\([0-9][0-9]*\)$/\1/p' <<< "$out")
	levels=$(sed -n 's/^levels=\([0-9][0-9]*\)$/\1/p' <<< "$out")
	if [ -z "$count" ] || [ -z "$levels" ]; then
		echo "cannot compare: $(head -1 <<< "$out")"
		return 1
	fi
	echo "$count $levels"
}

# diffmap REFERENCE CURRENT FILE: writes FILE (a MIFF picture of floats) of which each pixel is the largest difference of a channel
# of the two pictures, from 0 to 1 (levels / 255): what differ measures, kept to count the pixels by region.
# Returns 1 with the reason when the two pictures cannot be compared.
diffmap() {
	local sizes out
	sizes=$(magick identify -format '%wx%h ' "$1" "$2" 2>&1) || { echo "cannot compare: $(head -1 <<< "$sizes")"; return 1; }
	read -r -a sizes <<< "$sizes"
	if [ ${#sizes[@]} -ne 2 ] || [ "${sizes[0]}" != "${sizes[1]}" ]; then
		echo "cannot compare: the pictures are ${sizes[*]}"
		return 1
	fi
	out=$(magick \( "$1" -colorspace sRGB -alpha set -separate +append \) \
		\( "$2" -colorspace sRGB -alpha set -separate +append \) \
		-compose difference -composite -crop 4x1@ +repage -evaluate-sequence max "miff:$3" 2>&1) || { echo "cannot compare: $(head -1 <<< "$out")"; return 1; }
}

# count_in MAP MASK: how many pixels of the white of MASK (8-bit grey) differ at all in MAP (diffmap)
count_in() {
	magick "$1" "$2" -compose multiply -composite -threshold 0 -format '%[fx:round(mean*w*h)]' info:
}

# largest_in MAP MASK: the largest difference, in levels, in the white of MASK
largest_in() {
	magick "$1" "$2" -compose multiply -composite -format '%[fx:round(maxima*255)]' info:
}

# mask_pixels MASK: the number of white pixels of a mask
mask_pixels() {
	magick "$1" -colorspace Gray -threshold 50% -format '%[fx:round(mean*w*h)]' info:
}

# make_mask NORMAL BINARY FILE: writes FILE (8-bit grey, white = edge of a glyph): the pixels where the picture of the binary atlas
# differs from the normal one, grown by one pixel in every direction. Returns 1 with the reason when the pictures cannot be compared.
make_mask() {
	local work
	work=$(mktemp -d) || return 1
	if ! diffmap "$1" "$2" "$work/map.miff" > "$work/err"; then
		cat "$work/err"
		rm -rf "$work"
		return 1
	fi
	magick "$work/map.miff" -threshold 0 -colorspace Gray -morphology Dilate Square:1 -depth 8 "$3" || { rm -rf "$work"; return 1; }
	rm -rf "$work"
}

# verdict NAME REFERENCE CURRENT MASK CAP DIFF: prints PASS or FAIL with the counts, and writes DIFF on failure; 0 when passed.
#   outside the mask: at most OUTSIDE pixels differ (0); inside it: at most CAP pixels, each by at most EDGE levels.
# MASK may be "none" (no text: the strict rule everywhere).
verdict() {
	local name=$1 reference=$2 current=$3 mask=$4 cap=$5 diff=$6 work map result total largest inside outside outlevels inlevels status=0 note
	work=$(mktemp -d) || return 2
	if ! result=$(differ "$reference" "$current" "$diff"); then
		echo "FAIL     $name ($result)"
		rm -rf "$work"
		return 1
	fi
	read -r total largest <<< "$result"
	note="text edges: mask $cap px, at most $EDGE levels"
	if [ "$total" -eq 0 ]; then
		echo "PASS     $name (0 pixels differ; $note)"
		rm -f "$diff"
		rm -rf "$work"
		return 0
	fi
	map="$work/map.miff"
	diffmap "$reference" "$current" "$map" > /dev/null || { echo "FAIL     $name (the difference could not be measured)"; rm -rf "$work"; return 1; }
	if [ "$mask" = none ] || [ "$cap" -eq 0 ] || [ "$EDGE" -eq 0 ]; then
		echo "FAIL     $name ($total pixels differ, largest difference $largest levels, none allowed; $note): $diff"
		rm -rf "$work"
		return 1
	fi
	magick "$mask" -colorspace Gray -negate -depth 8 "$work/outside.png"
	inside=$(count_in "$map" "$mask")
	inlevels=$(largest_in "$map" "$mask")
	outside=$(count_in "$map" "$work/outside.png")
	outlevels=$(largest_in "$map" "$work/outside.png")
	if [ "$outside" -gt "$OUTSIDE" ]; then
		status=1
	fi
	if [ "$inside" -gt "$cap" ] || [ "$inlevels" -gt "$EDGE" ]; then
		status=1
	fi
	rm -rf "$work"
	if [ "$status" -eq 0 ]; then
		echo "PASS     $name ($total pixels differ: $inside on the text edges (at most $cap, $inlevels levels of $EDGE), $outside elsewhere (at most $OUTSIDE))"
		rm -f "$diff"
		return 0
	fi
	echo "FAIL     $name ($total pixels differ: $inside on the text edges (at most $cap, $inlevels levels of $EDGE), $outside elsewhere (at most $OUTSIDE, $outlevels levels)): $diff"
	return 1
}

# selftest: differ and verdict on synthetic pictures; 0 when every count is right.
selftest() {
	local dir failed=0 i
	dir=$(mktemp -d) || return 2
	EDGE=6
	OUTSIDE=0
	# selftest_case NAME REFERENCE CURRENT EXPECTED: EXPECTED is "COUNT LEVELS", or "cannot" for a refusal
	selftest_case() {
		local got
		got=$(differ "$dir/$2" "$dir/$3" "$dir/diff.png")
		if [ "$got" = "$4" ] || { [ "$4" = cannot ] && [[ "$got" == "cannot compare: "* ]]; }; then
			echo "ok    $1: $got"
		else
			echo "FAIL  $1: '$got', expected '$4'"
			failed=1
		fi
	}
	# selftest_verdict NAME EXPECTED REFERENCE CURRENT MASK CAP: EXPECTED is the status (0 or 1) of verdict, whose line is shown
	selftest_verdict() {
		local name=$1 expected=$2 got status mask=$5
		[ "$mask" = none ] || mask="$dir/$mask"
		got=$(verdict t "$dir/$3" "$dir/$4" "$mask" "$6" "$dir/vdiff.png")
		status=$?
		if [ "$status" -eq "$expected" ]; then
			echo "ok    $name: $got"
		else
			echo "FAIL  $name: status $status, expected $expected: $got"
			failed=1
		fi
	}
	(
		cd "$dir" || exit 1
		magick -size 64x32 xc:'#0080FE' base.png
		magick base.png +antialias -fill '#0180FE' -draw 'point 0,3 point 1,3 point 2,3' one3.png
		magick base.png +antialias -fill '#0A80FE' -draw 'point 1,3' ten1.png
		magick base.png +antialias -fill '#FF80FE' -draw 'point 1,1 point 2,2' far2.png
		magick base.png +antialias -fill '#0480FE' -draw 'point 40,20 point 41,20' edge4.png
		magick base.png +antialias -fill '#0480FE' -draw 'point 40,20 point 41,20 point 5,25' edge4_out.png
		magick base.png +antialias -fill '#0880FE' -draw 'point 40,20' edge8.png
		magick -size 64x32 xc:black -fill white -draw 'rectangle 38,18 43,22' -colorspace Gray -depth 8 mask.png
		magick -size 63x32 xc:'#0080FE' narrow.png
		magick -size 64x32 xc:'#808080' alpha128.png
		magick alpha128.png +antialias -fill '#818181' -draw 'point 0,0 point 1,0 point 2,0 point 3,0 point 4,0' alpha129.png
		magick base.png alpha128.png -alpha off -compose CopyAlpha -composite translucent.png
		magick base.png alpha129.png -alpha off -compose CopyAlpha -composite translucent5.png
		magick -size 64x32 xc:'#808080' -type grayscale grey.png
		magick -size 64x32 xc:'#808080' -type truecolor greyrgb.png
		magick -size 1500x1000 xc:'#0080FE' wide.png
		magick -size 1500x1000 xc:'#0080FF' wide1.png
		# the mask of the text edges: the normal picture, then the same with a few pixels that the binary atlas moved
		magick base.png +antialias -fill '#FFFFFF' -draw 'point 40,20 point 41,20' glyph_bin.png
	) || { echo "FAIL  the synthetic pictures could not be made"; rm -rf "$dir"; return 1; }
	selftest_case "the same picture" base.png base.png "0 0"
	selftest_case "3 pixels 1 level apart" base.png one3.png "3 1"
	selftest_case "1 pixel 10 levels apart" base.png ten1.png "1 10"
	selftest_case "2 pixels 255 levels apart" base.png far2.png "2 255"
	selftest_case "5 pixels 1 level apart in alpha" translucent.png translucent5.png "5 1"
	selftest_case "opaque against alpha 128" base.png translucent.png "2048 127"
	selftest_case "a grey picture against the same in colour" grey.png greyrgb.png "0 0"
	selftest_case "1500000 pixels 1 level apart" wide.png wide1.png "1500000 1"
	selftest_case "pictures of two sizes" base.png narrow.png cannot
	selftest_case "a missing picture" base.png missing.png cannot
	# the mask: the pixels where the binary picture differs from the normal one, grown by one
	if make_mask "$dir/base.png" "$dir/glyph_bin.png" "$dir/derived.png"; then
		i=$(mask_pixels "$dir/derived.png")
		if [ "$i" = 12 ]; then echo "ok    the mask of 2 pixels side by side grown by one: $i pixels"; else echo "FAIL  the mask has $i pixels, 12 expected"; failed=1; fi
	else
		echo "FAIL  the mask could not be made"
		failed=1
	fi
	# the rule: 0 pixel outside the mask, a few levels inside it, at most CAP pixels
	selftest_verdict "the same picture" 0 base.png base.png mask.png 30
	selftest_verdict "the same picture, no mask" 0 base.png base.png none 0
	selftest_verdict "3 pixels 1 level apart, no mask" 1 base.png one3.png none 0
	selftest_verdict "3 pixels 1 level apart, outside the mask" 1 base.png one3.png mask.png 30
	selftest_verdict "2 pixels 4 levels apart inside the mask" 0 base.png edge4.png mask.png 30
	selftest_verdict "the same, the mask allows 1 pixel only" 1 base.png edge4.png mask.png 1
	selftest_verdict "2 pixels 4 levels apart inside and 1 outside" 1 base.png edge4_out.png mask.png 30
	selftest_verdict "1 pixel 8 levels apart inside the mask (6 allowed)" 1 base.png edge8.png mask.png 30
	EDGE=0
	selftest_verdict "2 pixels 4 levels apart inside the mask, UI_EDGE_LEVELS=0" 1 base.png edge4.png mask.png 30
	EDGE=8
	selftest_verdict "1 pixel 8 levels apart inside the mask, 8 allowed" 0 base.png edge8.png mask.png 30
	EDGE=6
	selftest_verdict "pictures of two sizes" 1 base.png narrow.png mask.png 30
	# the diff image: red where the pixels differ, the faded reference elsewhere
	differ "$dir/base.png" "$dir/one3.png" "$dir/diff.png" > /dev/null
	i=$(magick "$dir/diff.png" -format '%[fx:p{0,3}.r==1 && p{0,3}.g==0 && p{0,3}.b==0 && p{20,3}.g>0.5 ? 1 : 0]' info: 2>&1)
	if [ "$i" = 1 ]; then echo "ok    the diff image"; else echo "FAIL  the diff image ($i)"; failed=1; fi
	rm -rf "$dir"
	[ "$failed" -eq 0 ] && echo "selftest: every count is right" || echo "selftest: FAILED"
	return "$failed"
}

command -v magick > /dev/null || { echo "ui-reference: 'magick' (ImageMagick 7) is not installed" >&2; exit 2; }
EDGE=${UI_EDGE_LEVELS:-6}
OUTSIDE=${UI_OUTSIDE_PIXELS:-0}
[[ "$EDGE" =~ ^[0-9]+$ ]] || { echo "ui-reference: UI_EDGE_LEVELS is a whole number of levels, not '$EDGE'" >&2; exit 2; }
[[ "$OUTSIDE" =~ ^[0-9]+$ ]] || { echo "ui-reference: UI_OUTSIDE_PIXELS is a whole number, not '$OUTSIDE'" >&2; exit 2; }
if [ "$MODE" = selftest ]; then
	selftest
	exit $?
fi
# The scenes of UiReferenceScenes: the only names that are ever launched, or used in a path.
KNOWN_SCENES="buttons_light buttons_dark buttons_medieval form_light form_dark form_medieval text images lists popovers dialogs motion tooltip inspector scale_150 glyph author"
SCENES=("$@")
[ ${#SCENES[@]} -gt 0 ] || read -r -a SCENES <<< "${UI_SCENES:-$KNOWN_SCENES}"
[ ${#SCENES[@]} -gt 0 ] || { echo "ui-reference: no scene to play" >&2; exit 2; }
for scene in "${SCENES[@]}"; do
	if ! [[ "$scene" =~ ^[a-z0-9_]+$ ]] || [[ " $KNOWN_SCENES " != *" $scene "* ]]; then
		echo "ui-reference: unknown scene '$scene' (scenes: $KNOWN_SCENES)" >&2
		exit 2
	fi
done
command -v Xvfb > /dev/null || { echo "ui-reference: 'Xvfb' is not installed" >&2; exit 2; }
# the display is checked to be ours with ss: without it nothing says that the server is not somebody else's
command -v ss > /dev/null || { echo "ui-reference: 'ss' (iproute2) is not installed: it proves that the X display is our own" >&2; exit 2; }

ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT" || exit 2
manifest=$ROOT
while [ "$manifest" != / ] && [ ! -r "$manifest/.island/manifest/java-home.sh" ]; do
	manifest=$(dirname "$manifest")
done
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
	:
elif [ -r "$manifest/.island/manifest/java-home.sh" ]; then
	. "$manifest/.island/manifest/java-home.sh"
else
	echo "ui-reference: no JAVA_HOME set, and .island/manifest/java-home.sh not found above $ROOT" >&2
	exit 2
fi
# Nothing of the machine or of the session reaches a picture: the locale and the language of the JVM are fixed, the scale of the
# screen is 1, and no option of the environment is added to the JVM (JAVA_TOOL_OPTIONS and the like).
export LC_ALL=C.UTF-8 LANG=C.UTF-8 TZ=UTC
unset LANGUAGE GDK_SCALE GDK_DPI_SCALE QT_SCALE_FACTOR QT_AUTO_SCREEN_SCALE_FACTOR J2D_UISCALE JAVA_TOOL_OPTIONS _JAVA_OPTIONS JDK_JAVA_OPTIONS
if [ ! -d target/test-classes/test/atriasoft/ewol/reference ]; then
	echo "ui-reference: the test classes are not built (mvn -o test-compile)" >&2
	exit 2
fi
CP_FILE=target/ui-reference-cp.txt
if [ ! -f "$CP_FILE" ] || [ pom.xml -nt "$CP_FILE" ]; then
	echo "ui-reference: writing the classpath ($CP_FILE)..." >&2
	# a heap for Maven: its own ceiling is added when MAVEN_OPTS has none
	case "${MAVEN_OPTS:-}" in
		*-Xmx* | *MaxRAMPercentage*) ;;
		*) export MAVEN_OPTS="${MAVEN_OPTS:-} -Xmx512m" ;;
	esac
	(/usr/bin/mvn -o -q dependency:build-classpath -Dmdep.outputFile="$CP_FILE" && touch "$CP_FILE") \
		|| { echo "ui-reference: the classpath could not be written" >&2; exit 2; }
fi
REF_DIR=${REF_DIR:-tools/ui-reference}
OUT=${OUTDIR:-target/ui-reference}
TIMEOUT=${UI_TIMEOUT:-120}
[[ "$TIMEOUT" =~ ^[0-9]+$ ]] || { echo "ui-reference: UI_TIMEOUT is a number of seconds, not '$TIMEOUT'" >&2; exit 2; }
mkdir -p "$REF_DIR/masks" "$OUT"
REF_DIR=$(cd "$REF_DIR" && pwd)
OUT=$(cd "$OUT" && pwd)
JAVA=$JAVA_HOME/bin/java
EDGES_FILE="$REF_DIR/text-edges.txt"

# Xvfb picks a free display itself and writes its number: safe for parallel runs, and never one of somebody else's (:99, :101).
DISPLAY_FILE=$(mktemp)
Xvfb -displayfd 3 -screen 0 "1280x720x24" -ac +extension GLX +render -noreset -nolisten tcp 3> "$DISPLAY_FILE" 2> "$OUT/xvfb.log" &
XVFB_PID=$!
RUN_PID=
cleanup() {
	trap - EXIT INT TERM HUP
	if [ -n "$RUN_PID" ]; then
		kill -- "-$RUN_PID" 2> /dev/null
		sleep 1
		kill -9 -- "-$RUN_PID" 2> /dev/null
	fi
	kill "$XVFB_PID" 2> /dev/null
	rm -f "$DISPLAY_FILE"
}
trap cleanup EXIT
trap 'exit 130' INT TERM HUP
for _ in $(seq 50); do
	[ -s "$DISPLAY_FILE" ] && break
	sleep 0.1
done
[ -s "$DISPLAY_FILE" ] || { echo "ui-reference: Xvfb did not start (see $OUT/xvfb.log)" >&2; exit 2; }
DISPLAY_NUMBER=$(tr -d '[:space:]' < "$DISPLAY_FILE")
case "$DISPLAY_NUMBER" in
	99 | 101) echo "ui-reference: Xvfb took the display :$DISPLAY_NUMBER, which is not ours to use" >&2; exit 2 ;;
esac
# the display is ours: its socket is held by the Xvfb we started
if ! ss -xlp 2> /dev/null | grep -F "/tmp/.X11-unix/X$DISPLAY_NUMBER " | grep -q "pid=$XVFB_PID,"; then
	echo "ui-reference: the socket of the display :$DISPLAY_NUMBER is not held by our Xvfb (pid $XVFB_PID)" >&2
	exit 2
fi
export DISPLAY=":$DISPLAY_NUMBER"
unset WAYLAND_DISPLAY
# The same pictures on every machine: the software OpenGL of Mesa, never the graphics card.
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS=${LP_NUM_THREADS:-4}
# Nothing of the session of the user is reached: no session bus, no input method, no accessibility bus. The session bus is also found at
# $XDG_RUNTIME_DIR/bus: a runtime directory of its own, empty. An unset address with DISPLAY set lets libdbus autolaunch a dbus-daemon
# (on this display), which may outlive the run: an address of its own, to a socket that does not exist, so that nothing connects and
# nothing is launched.
unset XMODIFIERS GTK_IM_MODULE QT_IM_MODULE SDL_IM_MODULE
mkdir -p "$OUT/xdg" && chmod 700 "$OUT/xdg" && XDG_RUNTIME_DIR=$(cd "$OUT/xdg" && pwd) && export XDG_RUNTIME_DIR
export DBUS_SESSION_BUS_ADDRESS="unix:path=$XDG_RUNTIME_DIR/nobus" DBUS_SYSTEM_BUS_ADDRESS="unix:path=$XDG_RUNTIME_DIR/nosystembus" NO_AT_BRIDGE=1

# draw SCENE FILE [--atlas=binary]: draws the scene into FILE (twice in the run, equal); 0 when it did.
draw() {
	local scene=$1 file=$2 log="$OUT/$1.log" home="$OUT/home/$1"
	shift 2
	rm -rf "$home" "$file"
	mkdir -p "$home"
	setsid timeout -k 5 "$TIMEOUT" "$JAVA" "-Xmx${UI_HEAP:-1g}" --enable-native-access=ALL-UNNAMED -Duser.home="$home" -Dewol.lang=en \
		-Duser.language=en -Duser.country=US -Duser.timezone=UTC -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -Dsun.java2d.uiScale=1 \
		-Dslf4j.internal.verbosity=WARN "-Dlogback.configurationFile=$ROOT/samples/src/resources/showcase-logback.xml" \
		-cp "target/test-classes:target/classes:$(cat "$CP_FILE")" \
		test.atriasoft.ewol.reference.UiReferenceApplication "$scene" "$file" "$@" > "$log" 2>&1 &
	RUN_PID=$!
	wait "$RUN_PID"
	local status=$?
	kill -- "-$RUN_PID" 2> /dev/null
	RUN_PID=
	if [ "$status" -ne 0 ]; then
		echo "  the scene ended with the status $status (see $log)" >&2
		grep -m1 "^FAIL" "$log" >&2
		return 1
	fi
	if [ ! -s "$file" ]; then
		echo "  no picture was written (see $log)" >&2
		return 1
	fi
	# the pictures are the ones of llvmpipe: a graphics card (or another driver) draws other pixels
	if ! grep -q "^ui-reference-run: GL_RENDERER=.*llvmpipe" "$log"; then
		echo "  the scene was not drawn by llvmpipe: $(grep -m1 '^ui-reference-run: GL_RENDERER=' "$log" || echo 'no GL_RENDERER line') (see $log)" >&2
		return 1
	fi
	if grep -q "Exception\|Error:\|ERROR" "$log"; then
		echo "  errors in $log:" >&2
		grep -n "Exception\|Error:\|ERROR" "$log" | head -3 >&2
		return 1
	fi
	return 0
}

# the bound of the text edges of a scene, "PIXELS", from text-edges.txt (0 when the scene is not listed)
recorded_edges() {
	[ -f "$EDGES_FILE" ] || { echo 0; return; }
	awk -v scene="$1" '$1 == scene { print $2; found = 1 } END { if (!found) print 0 }' "$EDGES_FILE"
}

# set_edges SCENE PIXELS: writes the line of the scene in text-edges.txt, in the order of the known scenes
set_edges() {
	local scene=$1 pixels=$2 tmp
	tmp=$(mktemp)
	{
		[ -f "$EDGES_FILE" ] && grep -v "^$scene " "$EDGES_FILE" | grep -v '^#'
		echo "$scene $pixels"
	} | LC_ALL=C sort -u > "$tmp.body"
	{
		echo "# The mask of the edges of the glyphs of each scene (masks/SCENE.png) and its number of white pixels: the most pixels of a scene"
		echo "# that tools/ui-reference.sh compare lets differ there, each by at most UI_EDGE_LEVELS (6) levels. Written by record."
		cat "$tmp.body"
	} > "$EDGES_FILE"
	rm -f "$tmp" "$tmp.body"
}

failed=0
echo "ui-reference: Xvfb :$DISPLAY_NUMBER (pid $XVFB_PID, its own), llvmpipe, no session bus; text edges: at most $EDGE levels, $OUTSIDE pixels elsewhere"
for scene in "${SCENES[@]}"; do
	if [ "$MODE" = record ]; then
		# Drawn aside: the committed reference stays until the new pictures exist. Two runs, each with its two draws: four pictures equal.
		first="$OUT/recorded-$scene-1.png"
		second="$OUT/recorded-$scene-2.png"
		binary="$OUT/recorded-$scene-binary.png"
		mask="$OUT/recorded-$scene-mask.png"
		if ! draw "$scene" "$first" || ! draw "$scene" "$second"; then
			echo "FAIL     $scene (not recorded)"
			failed=1
			continue
		fi
		result=$(differ "$first" "$second" "$OUT/diff-recorded-$scene.png") || { echo "FAIL     $scene ($result)"; failed=1; continue; }
		read -r count levels <<< "$result"
		if [ "$count" -ne 0 ]; then
			echo "FAIL     $scene (not recorded: two runs differ by $count pixels, up to $levels levels, see $OUT/diff-recorded-$scene.png)"
			failed=1
			continue
		fi
		rm -f "$OUT/diff-recorded-$scene.png"
		if ! draw "$scene" "$binary" --atlas=binary; then
			echo "FAIL     $scene (not recorded: the picture of the binary atlas was not drawn)"
			failed=1
			continue
		fi
		if ! result=$(make_mask "$first" "$binary" "$mask"); then
			echo "FAIL     $scene (not recorded: the mask of the text edges could not be made: $result)"
			failed=1
			continue
		fi
		pixels=$(mask_pixels "$mask")
		mv -f "$first" "$REF_DIR/$scene.png"
		mv -f "$mask" "$REF_DIR/masks/$scene.png"
		set_edges "$scene" "$pixels"
		rm -f "$second"
		echo "RECORDED $scene ($(stat -c %s "$REF_DIR/$scene.png") bytes, four draws equal; text edges: $pixels pixels)"
		continue
	fi
	reference="$REF_DIR/$scene.png"
	if [ ! -s "$reference" ]; then
		echo "FAIL     $scene (no reference: tools/ui-reference.sh record $scene)"
		failed=1
		continue
	fi
	current="$OUT/$scene.png"
	if ! draw "$scene" "$current"; then
		echo "FAIL     $scene (not drawn)"
		failed=1
		continue
	fi
	cap=$(recorded_edges "$scene")
	maskfile="$REF_DIR/masks/$scene.png"
	if [ ! -s "$maskfile" ]; then
		echo "FAIL     $scene (no mask of its text edges: tools/ui-reference.sh record $scene)"
		failed=1
		continue
	fi
	have=$(mask_pixels "$maskfile")
	if [ "$have" != "$cap" ]; then
		echo "FAIL     $scene (the mask masks/$scene.png has $have pixels, text-edges.txt says $cap: the mask was changed, record it again)"
		failed=1
		continue
	fi
	verdict "$scene" "$reference" "$current" "$maskfile" "$cap" "$OUT/diff-$scene.png" || failed=1
done
exit $failed
