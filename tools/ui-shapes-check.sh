#!/usr/bin/env bash
# The shapes, the images and the texts of ewol on the Vulkan device, the cheap check of lots R4.2c, R4.2d and R4.2e of gale/doc/RENDER_R4_EWOL.md (the
# whole window of ewol runs on Vulkan since lot R4.2f: tools/ui-reference-vulkan.sh; this one stays for what a window does not see: the
# pass of another owner, the off-screen pipelines, the label under a perspective and the bounds of the 4 samples). UiShapesRun (src/test/test/atriasoft/ewol/render, a gale application without a window of ewol) draws
# translucent rounded boxes, a circle, a line and an ellipse through UiFrame and CompositingGC, and the images (a picture with transparent
# bands, a theme image tiled and sampled by the nearest texel, icons, an SVG): the first widget, a second one that the window clips, the
# images in a third, then a pass of another owner (into which the shapes and an image are drawn once, the off-screen pipelines) that
# interrupts the window pass, and a last widget that reopens it with load. The texts (R4.2e): a plain one with glyphs out of the first atlas, one
# with shadows and an outline (the passes of the effects), a label under a perspective with the depth test (as the editors draw theirs), and the
# atlas that grows on the second frame; the texts and the effects are drawn into the off-screen target too. Three frames: on the second the overlay is regenerated with more
# vertices (a DYNAMIC buffer written while the frame before is in flight, and a bigger buffer made), the window is captured.
#
#   tools/ui-shapes-check.sh            OpenGL (llvmpipe, its own Xvfb), then Vulkan (lavapipe, no window, no X) four times
#
# What passes. OpenGL: two runs give the same picture to the pixel, and the alpha of the window is 255 everywhere. Vulkan on lavapipe
# only (VK_DRIVER_FILES, implicit layers off: never a real GPU, as gale's tools/render-api-check.sh --backend vulkan), with a window of
# 1 sample (-Dgale.vk.windowSamples=1: the window of Xvfb has 1) under -Dgale.debug=true (the validation layer with its synchronization
# validation: 0 message from the instance to its destruction) then without: the two pictures are equal to the pixel, and the alpha of the
# window is 255 everywhere (decision Q-R4-17: ONE, ONE_MINUS_SRC_ALPHA on the alpha of the window). Then with the default 4 samples
# (-Dgale.vk.windowSamples=4): the pass of the window is loaded and stored by each segment, the picture is the 1-sample one within
# the edges of the shapes (VK_4_SAMPLES_*). The 1-sample Vulkan picture is compared with the OpenGL one: a pixel differs when a channel
# differs at all, and none does by default (VK_EDGE_PIXELS, VK_EDGE_LEVELS: the arithmetic of the vertex and of the blend is the same).
# Needs a build of the module with its test classes (mvn -o test-compile), Xvfb, ImageMagick 7 (magick), lavapipe and the Khronos validation layer.
# Exit status: 0 when everything passed, 1 otherwise, 2 for a missing tool.
#
# Environment:
#   OUTDIR=DIR        where the pictures and the logs go (default target/ui-shapes-check)
#   GALE_VK_ICD=FILE  the lavapipe ICD file (default /usr/share/vulkan/icd.d/lvp_icd.json)
#   SHAPES_TIMEOUT=S  seconds a run may take before it is killed (default 120)
set -u
cd "$(dirname "$0")/.." || exit 2
[ -n "${JAVA_HOME:-}" ] || . ../.island/manifest/java-home.sh
command -v Xvfb > /dev/null || { echo "ui-shapes-check: 'Xvfb' is not installed" >&2; exit 2; }
command -v magick > /dev/null || { echo "ui-shapes-check: ImageMagick 7 ('magick') is not installed" >&2; exit 2; }
LAVAPIPE=${GALE_VK_ICD:-/usr/share/vulkan/icd.d/lvp_icd.json}
[ -f "$LAVAPIPE" ] || { echo "ui-shapes-check: $LAVAPIPE is missing (package vulkan-swrast)" >&2; exit 2; }
[[ "$(basename "$LAVAPIPE")" == lvp_icd* ]] || { echo "ui-shapes-check: $LAVAPIPE is not lavapipe's ICD: never a real GPU" >&2; exit 2; }
[ -f /usr/share/vulkan/explicit_layer.d/VkLayer_khronos_validation.json ] \
	|| { echo "ui-shapes-check: the validation layer is missing (package vulkan-validation-layers)" >&2; exit 2; }
[ -d target/test-classes/test/atriasoft/ewol/render ] || { echo "ui-shapes-check: the test classes are not built (mvn -o test-compile)" >&2; exit 2; }
if [ ! -f target/ui-shapes-cp.txt ] || [ pom.xml -nt target/ui-shapes-cp.txt ]; then
	MAVEN_OPTS="${MAVEN_OPTS:--Xmx512m}" /usr/bin/mvn -o -q dependency:build-classpath -Dmdep.outputFile=target/ui-shapes-cp.txt \
		-Dmdep.includeScope=test ${MAVEN_ARGS:-} || { echo "ui-shapes-check: the classpath could not be written" >&2; exit 2; }
fi
# bounds measured on lavapipe (gale/doc/RENDER_R4_EWOL.md section 10, R4.2c and R4.2d): 1 sample against OpenGL 0 pixel, 4 samples against 1: see section 10
VK_EDGE_PIXELS=${VK_EDGE_PIXELS:-0}
VK_EDGE_LEVELS=${VK_EDGE_LEVELS:-0}
VK_4_SAMPLES_PIXELS=${VK_4_SAMPLES_PIXELS:-500}
VK_4_SAMPLES_LEVELS=${VK_4_SAMPLES_LEVELS:-20}
# the label under a perspective (lot R4.2e, drawMatrix of the editors, a text magnified about twice and slanted in the box LABEL_BOX of the
# window, WxH+X+Y), drawn with the depth test that the editors have (LESS with the write of the depth, which hides the glyph quads that
# overlap each other: a pixel at a join of two glyphs is drawn by the first quad and refused to the second). Which pixels of the joins the
# depth test hides is not the same on llvmpipe and on lavapipe (the depth of the two quads at a shared edge): that is the 68 levels, not a
# filtering of the texture coordinates. Measured against OpenGL on lavapipe: with the depth test 280 pixels by 68 levels (4 samples against
# 1: 366 by 51); with the depth test off (ui.shapes.labelDepth=false, the same run) 269 pixels by 2 levels (4 samples against 1: 329 by 12).
# The bounds sit above the first and tell the second apart by their levels (a label whose depth no longer hides anything stays under 12
# levels: the check "the depth test acts" below fails first). Everywhere else the bounds above hold.
LABEL_BOX=${LABEL_BOX:-120x100+200+0}
VK_LABEL_PIXELS=${VK_LABEL_PIXELS:-300}
VK_LABEL_LEVELS=${VK_LABEL_LEVELS:-70}
VK_LABEL_4_SAMPLES_PIXELS=${VK_LABEL_4_SAMPLES_PIXELS:-385}
VK_LABEL_4_SAMPLES_LEVELS=${VK_LABEL_4_SAMPLES_LEVELS:-55}
# the depth test acts on the label: OpenGL with it and without it (same run, -Dui.shapes.labelDepth=false) differ inside the box only, by
# DEPTH_MIN_PIXELS to DEPTH_MAX_PIXELS pixels (measured 11 on OpenGL, 14 on Vulkan) of at least DEPTH_MIN_LEVELS levels (38 and 68)
DEPTH_MIN_PIXELS=${DEPTH_MIN_PIXELS:-3}
DEPTH_MAX_PIXELS=${DEPTH_MAX_PIXELS:-40}
DEPTH_MIN_LEVELS=${DEPTH_MIN_LEVELS:-20}
TIMEOUT=${SHAPES_TIMEOUT:-120}
OUT=${OUTDIR:-target/ui-shapes-check}
rm -rf "$OUT"
mkdir -p "$OUT"
OUT=$(cd "$OUT" && pwd)
JAVA=$JAVA_HOME/bin/java
export LC_ALL=C.UTF-8 LANG=C.UTF-8 TZ=UTC
unset LANGUAGE GDK_SCALE GDK_DPI_SCALE J2D_UISCALE JAVA_TOOL_OPTIONS _JAVA_OPTIONS JDK_JAVA_OPTIONS

XVFB_PID=
DISPLAY_FILE=
RUN_PID=
cleanup() {
	trap - EXIT INT TERM HUP
	if [ -n "$RUN_PID" ]; then
		kill -- "-$RUN_PID" 2> /dev/null
		sleep 1
		kill -9 -- "-$RUN_PID" 2> /dev/null
	fi
	[ -z "$XVFB_PID" ] || kill "$XVFB_PID" 2> /dev/null
	[ -z "$DISPLAY_FILE" ] || rm -f "$DISPLAY_FILE"
}
trap cleanup EXIT
trap 'exit 130' INT TERM HUP

FAILED=0
fail() {
	echo "FAIL     $*"
	FAILED=1
}

# run NAME FILE JAVA_OPTION...: draws the picture into FILE; 0 when it was drawn by llvmpipe or lavapipe without an error
run() {
	local name=$1 file=$2 log="$OUT/$1.log"
	shift 2
	rm -f "$file"
	setsid timeout -k 5 "$TIMEOUT" "$JAVA" -Xmx1g --enable-native-access=ALL-UNNAMED -Duser.home="$OUT/home" -Duser.language=en -Duser.country=US \
		-Duser.timezone=UTC -Dfile.encoding=UTF-8 -Dsun.java2d.uiScale=1 "$@" \
		-cp "target/test-classes:target/classes:$(cat target/ui-shapes-cp.txt)" test.atriasoft.ewol.render.UiShapesRun "$file" > "$log" 2>&1 &
	RUN_PID=$!
	wait "$RUN_PID"
	local status=$?
	kill -- "-$RUN_PID" 2> /dev/null
	RUN_PID=
	if [ "$status" -ne 0 ] || [ ! -s "$file" ]; then
		fail "$name: the run ended with the status $status (see $log)"
		return 1
	fi
	if ! grep -q "^ui-shapes-run: \(GL_RENDERER\|VK_DEVICE\)=.*llvmpipe" "$log"; then
		fail "$name: not drawn by llvmpipe or lavapipe ($(grep -m1 'ui-shapes-run: .*=' "$log" || echo 'no device line'))"
		return 1
	fi
	if grep -q "Exception\|Error:\|ERROR" "$log"; then
		fail "$name: errors in $log: $(grep -m1 'Exception\|Error:\|ERROR' "$log" | cut -c1-200)"
		return 1
	fi
	return 0
}

# differ A B: prints "COUNT LEVELS": the pixels of which a channel differs at all, and the largest difference of a channel in levels of 8 bits
differ() {
	local out
	out=$(magick \( "$1" -colorspace sRGB -alpha set -separate +append \) \( "$2" -colorspace sRGB -alpha set -separate +append \) \
		-compose difference -composite -crop 4x1@ +repage -evaluate-sequence max -precision 16 \
		-format 'levels=%[fx:round(maxima*255)]\n' -write info: -threshold 0 -format 'count=%[fx:round(mean*w*h)]\n' info: 2>&1) || { echo "? ?"; return 1; }
	echo "$(sed -n 's/^count=//p' <<< "$out") $(sed -n 's/^levels=//p' <<< "$out")"
}

# without A B: the picture A with the box of the label painted black into B; within A B: the box of the label alone
without() {
	local geometry=${LABEL_BOX%%+*} offset=${LABEL_BOX#*+}
	local width=${geometry%x*} height=${geometry#*x} x=${offset%%+*} y=${offset#*+}
	magick "$1" -fill black -draw "rectangle $x,$y $((x + width - 1)),$((y + height - 1))" "$2"
}
within() {
	magick "$1" -crop "$LABEL_BOX" +repage "$2"
}

# the pixels whose alpha is under 255
notopaque() {
	magick "$1" -alpha extract -threshold 99.9% -negate -format '%[fx:round(mean*w*h)]' info:
}

# --- OpenGL: llvmpipe in its own Xvfb ------------------------------------------------------------------------------------------------
DISPLAY_FILE=$(mktemp)
Xvfb -displayfd 3 -screen 0 "1280x720x24" -ac +extension GLX +render -noreset 3> "$DISPLAY_FILE" 2> "$OUT/xvfb.log" &
XVFB_PID=$!
for _ in $(seq 50); do
	[ -s "$DISPLAY_FILE" ] && break
	sleep 0.1
done
[ -s "$DISPLAY_FILE" ] || { echo "ui-shapes-check: Xvfb did not start (see $OUT/xvfb.log)" >&2; exit 2; }
export DISPLAY=":$(cat "$DISPLAY_FILE")"
unset WAYLAND_DISPLAY XMODIFIERS GTK_IM_MODULE QT_IM_MODULE SDL_IM_MODULE
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS=${LP_NUM_THREADS:-4}
mkdir -p "$OUT/xdg" && chmod 700 "$OUT/xdg" && XDG_RUNTIME_DIR=$(cd "$OUT/xdg" && pwd) && export XDG_RUNTIME_DIR
export DBUS_SESSION_BUS_ADDRESS="unix:path=$XDG_RUNTIME_DIR/nobus" NO_AT_BRIDGE=1
if run gl1 "$OUT/gl1.png" && run gl2 "$OUT/gl2.png"; then
	read -r count levels <<< "$(differ "$OUT/gl1.png" "$OUT/gl2.png")"
	if [ "$count" = 0 ]; then
		echo "PASS     opengl: two runs, 0 pixel differs"
	else
		fail "opengl: the two runs differ ($count pixels, $levels levels)"
	fi
	not=$(notopaque "$OUT/gl1.png")
	if [ "$not" = 0 ]; then
		echo "PASS     opengl: the alpha of the window is 255 everywhere"
	else
		fail "opengl: $not pixels with an alpha under 255"
	fi
	# the depth test acts on the label: the same run without it differs inside the box of the label, and only there
	if run gl-nodepth "$OUT/gl-nodepth.png" -Dui.shapes.labelDepth=false; then
		without "$OUT/gl1.png" "$OUT/gl1-out.png"; without "$OUT/gl-nodepth.png" "$OUT/gl-nodepth-out.png"
		within "$OUT/gl1.png" "$OUT/gl1-in.png"; within "$OUT/gl-nodepth.png" "$OUT/gl-nodepth-in.png"
		read -r count levels <<< "$(differ "$OUT/gl1-out.png" "$OUT/gl-nodepth-out.png")"
		[ "$count" = 0 ] && echo "PASS     opengl: the depth test of the label changes nothing outside the label" \
			|| fail "opengl: the depth test of the label changes $count pixels outside the label"
		read -r count levels <<< "$(differ "$OUT/gl1-in.png" "$OUT/gl-nodepth-in.png")"
		if [ "$count" != "?" ] && [ "$count" -ge "$DEPTH_MIN_PIXELS" ] && [ "$count" -le "$DEPTH_MAX_PIXELS" ] && [ "$levels" -ge "$DEPTH_MIN_LEVELS" ]; then
			echo "PASS     opengl: the depth test acts on the label: $count pixels differ without it ($DEPTH_MIN_PIXELS to $DEPTH_MAX_PIXELS), the largest by $levels levels (at least $DEPTH_MIN_LEVELS)"
		else
			fail "opengl: the depth test of the label does not act as the editors' has it: $count pixels differ without it ($DEPTH_MIN_PIXELS to $DEPTH_MAX_PIXELS), the largest by $levels levels (at least $DEPTH_MIN_LEVELS)"
		fi
	fi
fi
kill "$XVFB_PID" 2> /dev/null
XVFB_PID=

# --- Vulkan: lavapipe only, no X, the window is the device's own image ------------------------------------------------------------------
unset DISPLAY WAYLAND_DISPLAY VK_ICD_FILENAMES VK_ADD_DRIVER_FILES VK_INSTANCE_LAYERS VK_LOADER_LAYERS_ENABLE GALE_VK_ALLOW_GPU
export VK_DRIVER_FILES="$LAVAPIPE"
export VK_LOADER_LAYERS_DISABLE='~implicit~'
export VK_KHRONOS_VALIDATION_VALIDATE_SYNC=true
export LP_NUM_THREADS=${LP_NUM_THREADS:-4}
# vulkan SAMPLES DEBUG: the picture goes to vulkan-sSAMPLES-DEBUG.png
vulkan() {
	run "vulkan-s$1-$2" "$OUT/vulkan-s$1-$2.png" -Dgale.debug="$2" -Dgale.backend=vulkan -Dgale.window=headless -Dgale.vk.device=cpu \
		-Dgale.vk.windowSamples="$1" -Dgale.vk.pipelineCache=off
}
if [ -s "$OUT/gl1.png" ]; then
	if vulkan 1 true; then
		grep -q '^validation: 0 message' "$OUT/vulkan-s1-true.log" && echo "PASS     vulkan: 0 validation message (synchronization included)" \
			|| fail "vulkan: the validation layer is not reported clean (see $OUT/vulkan-s1-true.log)"
	fi
	if vulkan 1 false && [ -s "$OUT/vulkan-s1-true.png" ]; then
		read -r count levels <<< "$(differ "$OUT/vulkan-s1-true.png" "$OUT/vulkan-s1-false.png")"
		[ "$count" = 0 ] && echo "PASS     vulkan: debug and not draw the same picture, 0 pixel differs" \
			|| fail "vulkan: debug and not differ ($count pixels, $levels levels)"
	fi
	if [ -s "$OUT/vulkan-s1-false.png" ]; then
		not=$(notopaque "$OUT/vulkan-s1-false.png")
		[ "$not" = 0 ] && echo "PASS     vulkan: the alpha of the window is 255 everywhere (ONE, ONE_MINUS_SRC_ALPHA on the alpha)" \
			|| fail "vulkan: $not pixels with an alpha under 255"
		without "$OUT/gl1.png" "$OUT/gl1-out.png"; without "$OUT/vulkan-s1-false.png" "$OUT/vulkan-s1-false-out.png"
		within "$OUT/gl1.png" "$OUT/gl1-in.png"; within "$OUT/vulkan-s1-false.png" "$OUT/vulkan-s1-false-in.png"
		read -r count levels <<< "$(differ "$OUT/gl1-out.png" "$OUT/vulkan-s1-false-out.png")"
		if [ "$count" != "?" ] && [ "$count" -le "$VK_EDGE_PIXELS" ] && [ "$levels" -le "$VK_EDGE_LEVELS" ]; then
			echo "PASS     vulkan against opengl, all but the label: $count pixels differ (at most $VK_EDGE_PIXELS), the largest by $levels levels (at most $VK_EDGE_LEVELS)"
		else
			fail "vulkan against opengl, all but the label: $count pixels differ (at most $VK_EDGE_PIXELS), the largest by $levels levels (at most $VK_EDGE_LEVELS)"
		fi
		read -r count levels <<< "$(differ "$OUT/gl1-in.png" "$OUT/vulkan-s1-false-in.png")"
		if [ "$count" != "?" ] && [ "$count" -le "$VK_LABEL_PIXELS" ] && [ "$levels" -le "$VK_LABEL_LEVELS" ]; then
			echo "PASS     vulkan against opengl, the label under a perspective: $count pixels differ (at most $VK_LABEL_PIXELS), the largest by $levels levels (at most $VK_LABEL_LEVELS)"
		else
			fail "vulkan against opengl, the label under a perspective: $count pixels differ (at most $VK_LABEL_PIXELS), the largest by $levels levels (at most $VK_LABEL_LEVELS)"
		fi
	fi
	if vulkan 4 true && vulkan 4 false && [ -s "$OUT/vulkan-s1-false.png" ]; then
		grep -q '^validation: 0 message' "$OUT/vulkan-s4-true.log" && echo "PASS     vulkan, 4 samples: 0 validation message" \
			|| fail "vulkan, 4 samples: the validation layer is not reported clean (see $OUT/vulkan-s4-true.log)"
		read -r count levels <<< "$(differ "$OUT/vulkan-s4-true.png" "$OUT/vulkan-s4-false.png")"
		[ "$count" = 0 ] && echo "PASS     vulkan, 4 samples: debug and not draw the same picture, 0 pixel differs" \
			|| fail "vulkan, 4 samples: debug and not differ ($count pixels, $levels levels)"
		without "$OUT/vulkan-s4-false.png" "$OUT/vulkan-s4-false-out.png"; within "$OUT/vulkan-s4-false.png" "$OUT/vulkan-s4-false-in.png"
		read -r count levels <<< "$(differ "$OUT/vulkan-s1-false-out.png" "$OUT/vulkan-s4-false-out.png")"
		if [ "$count" != "?" ] && [ "$count" -le "$VK_4_SAMPLES_PIXELS" ] && [ "$levels" -le "$VK_4_SAMPLES_LEVELS" ]; then
			echo "PASS     vulkan, 4 samples against 1, all but the label: $count pixels differ (at most $VK_4_SAMPLES_PIXELS), the largest by $levels levels (at most $VK_4_SAMPLES_LEVELS)"
		else
			fail "vulkan, 4 samples against 1, all but the label: $count pixels differ (at most $VK_4_SAMPLES_PIXELS), the largest by $levels levels (at most $VK_4_SAMPLES_LEVELS)"
		fi
		read -r count levels <<< "$(differ "$OUT/vulkan-s1-false-in.png" "$OUT/vulkan-s4-false-in.png")"
		if [ "$count" != "?" ] && [ "$count" -le "$VK_LABEL_4_SAMPLES_PIXELS" ] && [ "$levels" -le "$VK_LABEL_4_SAMPLES_LEVELS" ]; then
			echo "PASS     vulkan, 4 samples against 1, the label: $count pixels differ (at most $VK_LABEL_4_SAMPLES_PIXELS), the largest by $levels levels (at most $VK_LABEL_4_SAMPLES_LEVELS)"
		else
			fail "vulkan, 4 samples against 1, the label: $count pixels differ (at most $VK_LABEL_4_SAMPLES_PIXELS), the largest by $levels levels (at most $VK_LABEL_4_SAMPLES_LEVELS)"
		fi
	fi
fi
exit "$FAILED"
